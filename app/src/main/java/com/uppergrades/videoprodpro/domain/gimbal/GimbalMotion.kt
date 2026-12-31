package com.uppergrades.videoprodpro.domain.gimbal

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sign

/*
 * Pure-Kotlin gimbal movement: plans, the steering loop and a simulated gimbal. Angles are in
 * degrees and "unwrapped" (they keep counting past 360), pan positive = right, tilt positive =
 * up. Real angles come from the phone's motion sensor, because the Osmo Mobile 6 doesn't report
 * its own.
 */

enum class PanDirection { LEFT, RIGHT }

/** One point the camera should pass through: when (ms from the move's start) and where. */
data class GimbalKeyframe(val timeMs: Long, val panDeg: Double, val tiltDeg: Double? = null)

/**
 * A move as data. A pan is two keyframes; later moves (tilt, several points, loops) are more.
 * Between keyframes the camera eases in and out if [eased], so it never jerks into motion.
 * [leadInMs] is a still pause before the first keyframe starts moving.
 */
data class GimbalMove(
    val keyframes: List<GimbalKeyframe>,
    val eased: Boolean = true,
    val leadInMs: Long = 0L,
) {
    init {
        require(keyframes.isNotEmpty()) { "a move needs at least one keyframe" }
        require(keyframes.zipWithNext().all { (a, b) -> b.timeMs >= a.timeMs }) { "keyframes must be in time order" }
    }

    val durationMs: Long get() = leadInMs + keyframes.last().timeMs

    /** Where the camera should point [elapsedMs] after the move started. */
    fun targetAt(elapsedMs: Long): Target {
        val t = elapsedMs - leadInMs
        val first = keyframes.first()
        if (t <= first.timeMs) return Target(first.panDeg, first.tiltDeg)
        val last = keyframes.last()
        if (t >= last.timeMs) return Target(last.panDeg, last.tiltDeg)
        val i = keyframes.indexOfLast { it.timeMs <= t }
        val a = keyframes[i]
        val b = keyframes[i + 1]
        val span = (b.timeMs - a.timeMs).coerceAtLeast(1L)
        val raw = (t - a.timeMs).toDouble() / span
        val f = if (eased) ease(raw) else raw
        val tilt = if (a.tiltDeg != null && b.tiltDeg != null) a.tiltDeg + (b.tiltDeg - a.tiltDeg) * f else b.tiltDeg ?: a.tiltDeg
        return Target(a.panDeg + (b.panDeg - a.panDeg) * f, tilt)
    }

    data class Target(val panDeg: Double, val tiltDeg: Double?)

    companion object {
        /** Cosine ease: zero speed at both ends, peak speed π/2 × the average in the middle. */
        fun ease(x: Double): Double = (1.0 - cos(PI * x.coerceIn(0.0, 1.0))) / 2.0

        const val EASED_PEAK_FACTOR = PI / 2.0

        /** A comfortable move from where the camera is to a point, e.g. "back to start". */
        fun goTo(fromPan: Double, fromTilt: Double?, toPan: Double, toTilt: Double?, degPerSec: Double = 20.0): GimbalMove {
            val distance = maxOf(abs(toPan - fromPan), abs((toTilt ?: 0.0) - (fromTilt ?: 0.0)))
            val ms = (distance / degPerSec * 1000.0 * EASED_PEAK_FACTOR).toLong().coerceIn(300L, 20_000L)
            return GimbalMove(
                keyframes = listOf(
                    GimbalKeyframe(0L, fromPan, if (toTilt != null) fromTilt ?: toTilt else null),
                    GimbalKeyframe(ms, toPan, toTilt),
                ),
            )
        }
    }
}

/** A planned pan shot, with the numbers the setup sheet shows. */
data class PanPlan(
    val move: GimbalMove,
    val totalDeg: Double,
    val averageDegPerSec: Double,
    val peakDegPerSec: Double,
    val warnings: List<Warning>,
) {
    enum class Warning(val message: String) {
        TOO_FAST("That's a fast pan; the footage may look jerky. Try a longer time."),
        VERY_SLOW("That's a very slow pan; it may move in small steps. Try a shorter time or a wider pan."),
        TOO_SMALL("The start and end points are almost the same."),
    }
}

object PanPlanner {
    const val MIN_SECONDS = 2.0
    const val MAX_SECONDS = 60.0
    const val MAX_LONG_WAY_DEG = 300.0
    const val FAST_DEG_PER_SEC = 30.0
    const val SLOW_DEG_PER_SEC = 0.6

    /** Which way the person moved from start to end. */
    fun naturalDirection(startPan: Double, endPan: Double): PanDirection =
        if (endPan >= startPan) PanDirection.RIGHT else PanDirection.LEFT

    /** Whether going the other way round is allowed (it must stay under [MAX_LONG_WAY_DEG]). */
    fun canGoLongWay(startPan: Double, endPan: Double): Boolean = 360.0 - abs(endPan - startPan) <= MAX_LONG_WAY_DEG

    fun plan(
        startPan: Double,
        endPan: Double,
        direction: PanDirection,
        seconds: Double,
        eased: Boolean = true,
        leadInMs: Long = 500L,
        tiltDeg: Double? = null,
    ): PanPlan {
        val natural = endPan - startPan
        val wanted = if (direction == PanDirection.RIGHT) 1.0 else -1.0
        val delta = when {
            natural == 0.0 -> 0.0
            sign(natural) == wanted -> natural
            canGoLongWay(startPan, endPan) -> natural - sign(natural) * 360.0
            else -> natural
        }
        val secs = seconds.coerceIn(MIN_SECONDS, MAX_SECONDS)
        val ms = (secs * 1000.0).toLong()
        val move = GimbalMove(
            keyframes = listOf(GimbalKeyframe(0L, startPan, tiltDeg), GimbalKeyframe(ms, startPan + delta, tiltDeg)),
            eased = eased,
            leadInMs = leadInMs,
        )
        val total = abs(delta)
        val average = total / secs
        val peak = if (eased) average * GimbalMove.EASED_PEAK_FACTOR else average
        val warnings = buildList {
            if (total < 2.0) add(PanPlan.Warning.TOO_SMALL)
            if (peak > FAST_DEG_PER_SEC) add(PanPlan.Warning.TOO_FAST)
            if (total >= 2.0 && average < SLOW_DEG_PER_SEC) add(PanPlan.Warning.VERY_SLOW)
        }
        return PanPlan(move, total, average, peak, warnings)
    }
}

/**
 * The steering loop. Call [tick] about 25 times a second with the phone's measured angles; send
 * the returned speeds to the gimbal. Planned speed plus a correction towards where the camera
 * should be, limited in speed and in how quickly the speed changes.
 */
class MoveFollower(
    private val move: GimbalMove,
    private val gainPerSec: Double = 2.5,
    private val maxDegPerSec: Double = 60.0,
    private val maxAccelDegPerSec2: Double = 90.0,
    private val toleranceDeg: Double = 0.4,
    private val settleTimeoutMs: Long = 2_500L,
    private val stallAfterMs: Long = 1_200L,
) {
    sealed interface Result {
        data class Move(val panDegPerSec: Double, val tiltDegPerSec: Double) : Result
        data object Done : Result
        data class Stopped(val reason: StopReason) : Result
    }

    enum class StopReason(val message: String) {
        STALLED("The gimbal isn't turning. Check nothing is blocking it and the phone is held firmly."),
        DIDNT_SETTLE("The gimbal didn't reach the end point."),
    }

    private var lastElapsed: Long? = null
    private var lastPan = 0.0
    private var lastTilt = 0.0
    private var cmdPan = 0.0
    private var cmdTilt = 0.0
    private var stallSinceMs: Long? = null
    private var stallPanStart = 0.0
    private var stallTiltStart = 0.0

    /** Largest gap between where the camera was and where it should have been, for testing. */
    var worstErrorDeg = 0.0
        private set

    fun tick(elapsedMs: Long, measuredPan: Double, measuredTilt: Double?): Result {
        val dtSec = ((elapsedMs - (lastElapsed ?: elapsedMs)).coerceIn(0L, 200L)) / 1000.0
        val target = move.targetAt(elapsedMs)
        val ahead = move.targetAt(elapsedMs + 40L)
        val panError = target.panDeg - measuredPan
        val tiltError = if (target.tiltDeg != null && measuredTilt != null) target.tiltDeg - measuredTilt else 0.0
        if (elapsedMs >= move.leadInMs) worstErrorDeg = maxOf(worstErrorDeg, abs(panError), abs(tiltError))

        val finished = elapsedMs >= move.durationMs
        if (finished && abs(panError) <= toleranceDeg && abs(tiltError) <= toleranceDeg) {
            reset(elapsedMs, measuredPan, measuredTilt)
            return Result.Done
        }
        if (finished && elapsedMs - move.durationMs > settleTimeoutMs) {
            return Result.Stopped(StopReason.DIDNT_SETTLE)
        }

        val ffPan = (ahead.panDeg - target.panDeg) / 0.04
        val ffTilt = if (ahead.tiltDeg != null && target.tiltDeg != null) (ahead.tiltDeg - target.tiltDeg) / 0.04 else 0.0
        val wantPan = (ffPan + gainPerSec * panError).coerceIn(-maxDegPerSec, maxDegPerSec)
        val wantTilt = (ffTilt + gainPerSec * tiltError).coerceIn(-maxDegPerSec, maxDegPerSec)
        val step = if (lastElapsed == null) maxAccelDegPerSec2 * 0.04 else maxAccelDegPerSec2 * dtSec
        cmdPan = approach(cmdPan, wantPan, step)
        cmdTilt = approach(cmdTilt, wantTilt, step)

        val stalled = checkStall(elapsedMs, measuredPan, measuredTilt ?: 0.0)
        lastElapsed = elapsedMs
        lastPan = measuredPan
        lastTilt = measuredTilt ?: 0.0
        if (stalled) return Result.Stopped(StopReason.STALLED)
        return Result.Move(cmdPan, cmdTilt)
    }

    private fun checkStall(nowMs: Long, pan: Double, tilt: Double): Boolean {
        val pushing = abs(cmdPan) > 4.0 || abs(cmdTilt) > 4.0
        if (!pushing) {
            stallSinceMs = null
            return false
        }
        val since = stallSinceMs
        if (since == null) {
            stallSinceMs = nowMs
            stallPanStart = pan
            stallTiltStart = tilt
            return false
        }
        if (abs(pan - stallPanStart) > 1.0 || abs(tilt - stallTiltStart) > 1.0) {
            stallSinceMs = nowMs
            stallPanStart = pan
            stallTiltStart = tilt
            return false
        }
        return nowMs - since > stallAfterMs
    }

    private fun reset(nowMs: Long, pan: Double, tilt: Double?) {
        cmdPan = 0.0
        cmdTilt = 0.0
        lastElapsed = nowMs
        lastPan = pan
        lastTilt = tilt ?: 0.0
    }

    private fun approach(current: Double, wanted: Double, step: Double): Double =
        if (abs(wanted - current) <= step) wanted else current + step * sign(wanted - current)
}

/**
 * A fake gimbal for tests and the no-gimbal demo: follows speed commands with a little lag and a
 * top speed, and stops when a command's time runs out, like the real one.
 */
class SimulatedGimbal(
    var panDeg: Double = 0.0,
    var tiltDeg: Double = 0.0,
    private val lagMs: Double = 80.0,
    private val topDegPerSec: Double = 120.0,
    /** How much of the commanded speed the motors actually achieve. */
    var speedGain: Double = 1.0,
    /** When true the gimbal is jammed and doesn't move at all. */
    var blocked: Boolean = false,
) {
    private var wantPan = 0.0
    private var wantTilt = 0.0
    private var expiresInMs = 0.0
    private var panSpeed = 0.0
    private var tiltSpeed = 0.0

    fun command(panDegPerSec: Double, tiltDegPerSec: Double, seconds: Double = 0.2) {
        wantPan = panDegPerSec.coerceIn(-topDegPerSec, topDegPerSec)
        wantTilt = tiltDegPerSec.coerceIn(-topDegPerSec, topDegPerSec)
        expiresInMs = seconds * 1000.0
    }

    fun step(dtMs: Double) {
        expiresInMs -= dtMs
        val targetPan = if (expiresInMs > 0) wantPan * speedGain else 0.0
        val targetTilt = if (expiresInMs > 0) wantTilt * speedGain else 0.0
        val k = 1.0 - exp(-dtMs / lagMs)
        panSpeed += (targetPan - panSpeed) * k
        tiltSpeed += (targetTilt - tiltSpeed) * k
        if (!blocked) {
            panDeg += panSpeed * dtMs / 1000.0
            tiltDeg += tiltSpeed * dtMs / 1000.0
        }
    }
}
