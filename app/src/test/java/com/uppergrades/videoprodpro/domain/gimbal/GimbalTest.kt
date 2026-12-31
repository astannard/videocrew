package com.uppergrades.videoprodpro.domain.gimbal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class DumlCodecTest {
    private fun hex(s: String) = s.replace(" ", "").chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    private fun ByteArray.toHex() = joinToString(" ") { "%02X".format(it) }

    @Test
    fun speedCommandMatchesTheFrameThatTurnedARealOm6Left() {
        // Sent to a real OM6 in the write-up: yaw +30 °/s for 0.2 s, and it turned left.
        val expected = "55 15 04 A9 02 04 01 00 00 04 0C 2C 01 00 00 00 00 80 02 23 DE"
        assertEquals(expected, DumlCodec.speedCommand(panDegPerSec = -30.0, tiltDegPerSec = 0.0, seq = 1).toHex())
    }

    @Test
    fun checksumsMatchFramesReceivedFromTheGimbal() {
        listOf(
            "551504A92702D20D4004570000000001000000025A",
            "551504A92702AA2240045780FF000001000000C81D",
            "553504682702C202400506640A2200000000000000000000000000F2104011000000000000000000000000AF0B0000000000009B7A",
        ).forEach { assertNotNull(it, DumlCodec.parse(hex(it))) }
        val broken = hex("551504A92702D20D4004570000000001000000025B")
        assertNull(DumlCodec.parse(broken))
    }

    @Test
    fun decodesJoystickAndBattery() {
        val left = DumlCodec.decodeEvent(DumlCodec.parse(hex("551504A92702AA2240045780FF000001000000C81D"))!!) as DumlCodec.Event.Handle
        assertTrue(left.input.joystickX < -0.15)
        assertEquals(0f, left.input.joystickY, 0.001f)
        val up = DumlCodec.decodeEvent(DumlCodec.parse(hex("551504A927026E2040045700001800010000009B8A"))!!) as DumlCodec.Event.Handle
        assertTrue(up.input.joystickY > 0f)
        val battery = DumlCodec.decodeEvent(
            DumlCodec.parse(hex("553504682702C202400506640A2200000000000000000000000000F2104011000000000000000000000000AF0B0000000000009B7A"))!!,
        ) as DumlCodec.Event.Battery
        assertEquals(100, battery.percent)
    }

    @Test
    fun parseAllSplitsJoinedFrames() {
        val joined = hex("551504A92702D20D4004570000000001000000025A" + "551504A92702D30D4004570000000001000000AF5F")
        assertEquals(2, DumlCodec.parseAll(joined).size)
    }

    @Test
    fun rightPanIsNegativeYawOnTheWire() {
        val frame = DumlCodec.parse(DumlCodec.speedCommand(10.0, 0.0, seq = 7))!!
        val yaw = ((frame.payload[0].toInt() and 0xFF) or (frame.payload[1].toInt() shl 8)).toShort().toInt()
        assertEquals(-100, yaw)
        assertEquals(7, frame.seq)
    }
}

class GimbalMotionTest {
    /** Runs a move against the simulated gimbal at 25 Hz; returns the final result and gimbal. */
    private fun run(
        move: GimbalMove,
        gimbal: SimulatedGimbal = SimulatedGimbal(panDeg = move.keyframes.first().panDeg),
        limitMs: Long = 120_000L,
        speeds: MutableList<Double>? = null,
    ): Pair<MoveFollower.Result, MoveFollower> {
        val follower = MoveFollower(move)
        var t = 0L
        while (t < limitMs) {
            when (val r = follower.tick(t, gimbal.panDeg, gimbal.tiltDeg)) {
                is MoveFollower.Result.Move -> {
                    gimbal.command(r.panDegPerSec, r.tiltDegPerSec)
                    speeds?.add(r.panDegPerSec)
                }
                else -> return r to follower
            }
            repeat(4) { gimbal.step(10.0) }
            t += 40L
        }
        error("move never finished")
    }

    @Test
    fun fortyDegreePanOverTenSecondsLandsWithinOneDegree() {
        val plan = PanPlanner.plan(startPan = 0.0, endPan = 40.0, direction = PanDirection.RIGHT, seconds = 10.0)
        val gimbal = SimulatedGimbal()
        val (result, follower) = run(plan.move, gimbal)
        assertEquals(MoveFollower.Result.Done, result)
        assertEquals(40.0, gimbal.panDeg, 1.0)
        assertTrue("tracked within ${follower.worstErrorDeg}", follower.worstErrorDeg < 1.5)
    }

    @Test
    fun weakMotorsAreCorrectedByTheLoop() {
        val plan = PanPlanner.plan(0.0, -30.0, PanDirection.LEFT, seconds = 8.0)
        val gimbal = SimulatedGimbal(speedGain = 0.7)
        val (result, _) = run(plan.move, gimbal)
        assertEquals(MoveFollower.Result.Done, result)
        assertEquals(-30.0, gimbal.panDeg, 1.0)
    }

    @Test
    fun easedPanHasNoSuddenSpeedJumps() {
        val plan = PanPlanner.plan(0.0, 30.0, PanDirection.RIGHT, seconds = 10.0)
        val speeds = mutableListOf<Double>()
        run(plan.move, speeds = speeds)
        val biggestJump = speeds.zipWithNext().maxOf { (a, b) -> abs(b - a) }
        assertTrue("jump $biggestJump °/s between ticks", biggestJump < 4.0)
    }

    @Test
    fun aJammedGimbalStops() {
        val plan = PanPlanner.plan(0.0, 40.0, PanDirection.RIGHT, seconds = 5.0, leadInMs = 0L)
        val (result, _) = run(plan.move, SimulatedGimbal(blocked = true))
        assertEquals(MoveFollower.Result.Stopped(MoveFollower.StopReason.STALLED), result)
    }

    @Test
    fun longWayRoundAndPastOneEighty() {
        val plan = PanPlanner.plan(startPan = 170.0, endPan = 200.0, direction = PanDirection.LEFT, seconds = 30.0)
        // The long way would be 330°, more than the limit, so it stays the short way.
        assertEquals(30.0, plan.totalDeg, 0.001)
        val allowed = PanPlanner.plan(startPan = 0.0, endPan = 90.0, direction = PanDirection.LEFT, seconds = 30.0)
        assertEquals(270.0, allowed.totalDeg, 0.001)
        assertEquals(-270.0, allowed.move.keyframes.last().panDeg, 0.001)
        val gimbal = SimulatedGimbal(panDeg = 170.0)
        val (result, _) = run(PanPlanner.plan(170.0, 210.0, PanDirection.RIGHT, 10.0).move, gimbal)
        assertEquals(MoveFollower.Result.Done, result)
        assertEquals(210.0, gimbal.panDeg, 1.0)
    }

    @Test
    fun warningsForFastSlowAndTiny() {
        assertTrue(PanPlanner.plan(0.0, 90.0, PanDirection.RIGHT, 2.0).warnings.contains(PanPlan.Warning.TOO_FAST))
        assertTrue(PanPlanner.plan(0.0, 10.0, PanDirection.RIGHT, 60.0).warnings.contains(PanPlan.Warning.VERY_SLOW))
        assertTrue(PanPlanner.plan(0.0, 1.0, PanDirection.RIGHT, 10.0).warnings.contains(PanPlan.Warning.TOO_SMALL))
        assertTrue(PanPlanner.plan(0.0, 30.0, PanDirection.RIGHT, 10.0).warnings.isEmpty())
    }

    @Test
    fun durationIsClampedToTwoToSixtySeconds() {
        assertEquals(2_000L + 500L, PanPlanner.plan(0.0, 10.0, PanDirection.RIGHT, 0.5).move.durationMs)
        assertEquals(60_000L + 500L, PanPlanner.plan(0.0, 10.0, PanDirection.RIGHT, 600.0).move.durationMs)
    }

    @Test
    fun goToReachesAPointWithTilt() {
        val gimbal = SimulatedGimbal(panDeg = 25.0, tiltDeg = 5.0)
        val (result, _) = run(GimbalMove.goTo(25.0, 5.0, 0.0, -3.0), gimbal)
        assertEquals(MoveFollower.Result.Done, result)
        assertEquals(0.0, gimbal.panDeg, 0.5)
        assertEquals(-3.0, gimbal.tiltDeg, 0.5)
    }
}

class FramingMathTest {
    private val view = CameraView(horizontalFovDeg = 50.0, verticalFovDeg = 80.0)

    @Test
    fun eyesOnTargetNeedNoMove() {
        val f = ShotFraming.MEDIUM
        val c = FramingMath.correction(FaceInFrame(f.eyesAcross, f.eyesFromTop, f.headHeight), f, view)
        assertEquals(0.0, c.panDeg, 1e-9)
        assertEquals(0.0, c.tiltDeg, 1e-9)
        assertEquals(1.0, c.zoomFactor, 1e-9)
        assertTrue(c.isGoodEnough)
        assertNull(c.advice)
    }

    @Test
    fun personLeftOfCentreMeansTurnLeft() {
        val c = FramingMath.correction(FaceInFrame(0.3, 0.33, 0.15), ShotFraming.MEDIUM, view)
        assertTrue(c.panDeg < 0)
        assertEquals(0.0, c.tiltDeg, 1e-9)
    }

    @Test
    fun eyesTooLowMeansTiltDownOnTheBackCameraAndUpOnTheFront() {
        val face = FaceInFrame(0.5, 0.5, 0.15)
        assertTrue(FramingMath.correction(face, ShotFraming.MEDIUM, view).tiltDeg < 0)
        assertTrue(FramingMath.correction(face, ShotFraming.MEDIUM, view.copy(frontCamera = true)).tiltDeg > 0)
    }

    @Test
    fun zoomingInMeansSmallerAngles() {
        val face = FaceInFrame(0.2, 0.33, 0.15)
        val wide = FramingMath.correction(face, ShotFraming.MEDIUM, view)
        val zoomed = FramingMath.correction(face, ShotFraming.MEDIUM, view.copy(zoom = 2.0))
        assertTrue(abs(zoomed.panDeg) < abs(wide.panDeg))
    }

    @Test
    fun smallHeadZoomsUpToTwiceThenSaysStepCloser() {
        val c = FramingMath.correction(FaceInFrame(0.5, 0.40, 0.10), ShotFraming.CLOSE_UP, view)
        assertEquals(2.0, c.zoomFactor, 1e-9)
        assertEquals(FramingCorrection.Advice.STEP_CLOSER, c.advice)
        val noZoom = FramingMath.correction(FaceInFrame(0.5, 0.40, 0.25), ShotFraming.CLOSE_UP, view, allowZoom = false)
        assertEquals(1.0, noZoom.zoomFactor, 1e-9)
    }

    @Test
    fun bigHeadSaysStepBack() {
        val c = FramingMath.correction(FaceInFrame(0.5, 0.30, 0.20), ShotFraming.WIDE, view)
        assertEquals(FramingCorrection.Advice.STEP_BACK, c.advice)
    }

    @Test
    fun interviewFramingPutsThePersonOffCentre() {
        val c = FramingMath.correction(FaceInFrame(0.5, 0.35, 0.18), ShotFraming.INTERVIEW_LEFT, view)
        // Person is centred but should be at 36% across: the camera turns right.
        assertTrue(c.panDeg > 0)
    }
}
