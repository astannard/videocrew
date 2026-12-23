package com.uppergrades.videoprodpro.domain

import kotlin.math.sqrt

/**
 * Fills short digital dropouts in recorded audio: runs of *exactly zero* samples on every channel
 * (a capture glitch, e.g. a mic route change; real microphone audio is never bit-exact silence).
 * The hole is filled with room tone: a ping-pong loop of the last [HISTORY_SECONDS] of audio,
 * played backward from the last good sample so the join is continuous, eased down to the
 * recent noise floor (so any speech in the history isn't audibly repeated), then crossfaded back
 * into the real audio when it resumes.
 *
 * Silence longer than [MAX_FILL_SECONDS] is treated as intentional (e.g. a silent clip) and faded
 * back to zero. Streaming and causal: feed frames in order with [process]; samples are -1..1.
 */
class AudioDropoutConcealer(sampleRateHz: Int, private val channels: Int) {

    private val historyFrames = (sampleRateHz * HISTORY_SECONDS).toInt().coerceAtLeast(64)
    private val detectFrames = (sampleRateHz * DETECT_SECONDS).toInt().coerceAtLeast(4)
    private val maxFillFrames = (sampleRateHz * MAX_FILL_SECONDS).toInt()
    private val crossfadeFrames = (sampleRateHz * CROSSFADE_SECONDS).toInt().coerceAtLeast(8)
    private val gainRampFrames = (sampleRateHz * GAIN_RAMP_SECONDS).toInt().coerceAtLeast(8)
    private val blockFrames = (sampleRateHz * 0.02).toInt().coerceAtLeast(16)

    private val history = Array(channels) { DoubleArray(historyFrames) }
    private var historyPos = 0
    private var historyCount = 0

    private var zeroRun = 0
    private var filling = false
    private var fillIdx = 0
    private var fillGain = 1.0
    private var snapshot: Array<DoubleArray>? = null
    private var outroLeft = 0
    private val lastFill = DoubleArray(channels)

    /** Number of frames that were synthesised (for logging/tests). */
    var concealedFrames: Long = 0L
        private set

    fun reset() {
        historyPos = 0
        historyCount = 0
        zeroRun = 0
        filling = false
        snapshot = null
        outroLeft = 0
    }

    /** Processes one interleaved frame in place. */
    fun process(frame: DoubleArray) {
        var isZero = true
        for (ch in 0 until channels) if (frame[ch] != 0.0) { isZero = false; break }

        if (!isZero) {
            if (filling || outroLeft > 0) {
                if (filling) {
                    filling = false
                    outroLeft = crossfadeFrames
                }
                // Crossfade from the synthetic room tone back into the real audio
                val t = 1.0 - outroLeft.toDouble() / crossfadeFrames
                val fill = nextFillFrame()
                for (ch in 0 until channels) {
                    lastFill[ch] = fill[ch]
                }
                val real = frame.copyOf()
                for (ch in 0 until channels) frame[ch] = real[ch] * t + lastFill[ch] * (1.0 - t)
                outroLeft--
                if (outroLeft <= 0) snapshot = null
                pushHistory(real)
            } else {
                pushHistory(frame)
            }
            zeroRun = 0
            return
        }

        zeroRun++
        if (!filling) {
            if (zeroRun == detectFrames && historyCount >= historyFrames / 2) startFill()
            if (!filling) return
        }
        if (fillIdx >= maxFillFrames + crossfadeFrames) {
            // Long silence: treat as intentional, stay silent
            filling = false
            snapshot = null
            return
        }
        val fill = nextFillFrame()
        val endFade = if (fillIdx > maxFillFrames) 1.0 - (fillIdx - maxFillFrames).toDouble() / crossfadeFrames else 1.0
        for (ch in 0 until channels) frame[ch] = fill[ch] * endFade.coerceIn(0.0, 1.0)
        concealedFrames++
    }

    private fun startFill() {
        // Copy history oldest → newest
        val n = historyCount
        val snap = Array(channels) { DoubleArray(n) }
        val start = (historyPos - n + historyFrames) % historyFrames
        for (ch in 0 until channels) {
            for (i in 0 until n) snap[ch][i] = history[ch][(start + i) % historyFrames]
        }
        // Overall vs noise-floor (quietest 20 ms block) level → target gain for the room tone
        var total = 0.0
        var minBlock = Double.MAX_VALUE
        var b = 0
        while (b + blockFrames <= n) {
            var e = 0.0
            for (ch in 0 until channels) for (i in b until b + blockFrames) e += snap[ch][i] * snap[ch][i]
            total += e
            minBlock = minOf(minBlock, e / (blockFrames * channels))
            b += blockFrames
        }
        val overallRms = sqrt(total / (n.coerceAtLeast(1) * channels))
        if (overallRms < 1e-5) return // history is itself (near) silent: nothing sensible to fill
        val floorRms = sqrt(minBlock.coerceAtLeast(0.0))
        fillGain = (floorRms * 1.4 / overallRms).coerceIn(0.08, 1.0)
        snapshot = snap
        // Skip the frames already emitted as zeros so the loop stays time-aligned
        fillIdx = zeroRun
        filling = true
    }

    private val fillFrame = DoubleArray(channels)

    private fun nextFillFrame(): DoubleArray {
        val snap = snapshot
        if (snap == null || snap[0].size < 2) {
            fillFrame.fill(0.0)
            return fillFrame
        }
        val n = snap[0].size
        val period = 2 * (n - 1)
        val k = fillIdx % period
        // Backward from the newest sample first (continuous join), then forward again
        val idx = if (k < n) n - 1 - k else k - (n - 1)
        val ramp = (fillIdx.toDouble() / gainRampFrames).coerceIn(0.0, 1.0)
        val g = 1.0 + (fillGain - 1.0) * ramp
        for (ch in 0 until channels) fillFrame[ch] = snap[ch][idx] * g
        fillIdx++
        return fillFrame
    }

    private fun pushHistory(frame: DoubleArray) {
        for (ch in 0 until channels) history[ch][historyPos] = frame[ch]
        historyPos = (historyPos + 1) % historyFrames
        if (historyCount < historyFrames) historyCount++
    }

    companion object {
        const val HISTORY_SECONDS = 0.30
        const val DETECT_SECONDS = 0.001
        const val MAX_FILL_SECONDS = 1.5
        const val CROSSFADE_SECONDS = 0.010
        const val GAIN_RAMP_SECONDS = 0.040
    }
}
