package com.uppergrades.videoprodpro.domain

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioEnhancerProcessorTest {

    @Test
    fun `85 Hz high-pass filter strongly attenuates 35 Hz wind rumble while preserving 400 Hz voice`() {
        val sampleRate = 48_000
        val numSamples = sampleRate / 2 // 0.5 seconds

        fun measureOutputRms(freqHz: Double): Double {
            val hpf = BiquadHighPassFilter(
                cutoffHz = ClipAudioAnalyzer.WIND_FILTER_CUTOFF_HZ,
                sampleRateHz = sampleRate,
                channelCount = 1,
            )
            var sumSq = 0.0
            var count = 0
            for (i in 0 until numSamples) {
                val input = sin(2.0 * PI * freqHz * i / sampleRate)
                val out = hpf.processSample(0, input)
                // Ignore initial transient
                if (i >= numSamples / 4) {
                    sumSq += out * out
                    count++
                }
            }
            return sqrt(sumSq / count)
        }

        val windRms = measureOutputRms(35.0)
        val voiceRms = measureOutputRms(400.0)
        val unitySineRms = 1.0 / sqrt(2.0)

        assertTrue("Expected 35 Hz wind rumble to be attenuated below 30%, got ${windRms / unitySineRms}", windRms < unitySineRms * 0.30)
        assertTrue("Expected 400 Hz voice to pass above 95%, got ${voiceRms / unitySineRms}", voiceRms > unitySineRms * 0.95)
    }

    @Test
    fun `loudness normalization boosts quiet speech and attenuates loud speech within safe bounds`() {
        val quietGain = ClipAudioAnalyzer.computeLoudnessGain(0.05f)
        val loudGain = ClipAudioAnalyzer.computeLoudnessGain(0.45f)
        val silentGain = ClipAudioAnalyzer.computeLoudnessGain(0.001f)
        val ultraQuietGain = ClipAudioAnalyzer.computeLoudnessGain(0.005f)

        assertTrue("Quiet speech should be boosted (>2x), got $quietGain", quietGain > 2.5f)
        assertTrue("Loud speech should be attenuated (<0.5x), got $loudGain", loudGain < 0.5f)
        assertEquals("Silent clip should keep unity gain", 1.0f, silentGain, 0.001f)
        assertEquals("Very quiet speech gain should be clamped to MAX_GAIN_LINEAR", ClipAudioAnalyzer.MAX_GAIN_LINEAR, ultraQuietGain, 0.001f)
    }

    @Test
    fun `soft limiter passes normal samples unchanged and prevents clipping on loud peaks`() {
        assertEquals(0.42, ClipAudioAnalyzer.softLimit(0.42), 1e-6)
        assertEquals(-0.70, ClipAudioAnalyzer.softLimit(-0.70), 1e-6)

        val limitedPos = ClipAudioAnalyzer.softLimit(3.5)
        val limitedNeg = ClipAudioAnalyzer.softLimit(-3.5)
        assertTrue("Positive peak must stay below 1.0, got $limitedPos", limitedPos in 0.90..0.985)
        assertTrue("Negative peak must stay above -1.0, got $limitedNeg", limitedNeg in -0.985..-0.90)
    }

    @Test
    fun `micro fade ramps smoothly from zero at start and back to zero at end`() {
        val fadeFrames = 1440L // 30ms @ 48kHz
        val totalFrames = 48_000L

        assertEquals(0.0, ClipAudioAnalyzer.computeMicroFadeGain(0L, totalFrames, fadeFrames), 1e-6)
        assertEquals(0.5, ClipAudioAnalyzer.computeMicroFadeGain(fadeFrames / 2L, totalFrames, fadeFrames), 0.01)
        assertEquals(1.0, ClipAudioAnalyzer.computeMicroFadeGain(10_000L, totalFrames, fadeFrames), 1e-6)
        assertEquals(0.0, ClipAudioAnalyzer.computeMicroFadeGain(totalFrames - 1L, totalFrames, fadeFrames), 1e-6)
    }

    @Test
    fun `ducking music gain lowers under speech, swells in gaps, and fades at end`() {
        val speechWindows = listOf(2_000L..6_000L)
        val introGain = ClipAudioAnalyzer.computeDuckingTargetGain(
            timeMs = 500L,
            baseVolume = 0.30f,
            duckRatio = 0.30f,
            speechIntervalsMs = speechWindows,
            totalDurationMs = 10_000L,
        )
        val speechGain = ClipAudioAnalyzer.computeDuckingTargetGain(
            timeMs = 3_500L,
            baseVolume = 0.30f,
            duckRatio = 0.30f,
            speechIntervalsMs = speechWindows,
            totalDurationMs = 10_000L,
        )
        val outroFadeGain = ClipAudioAnalyzer.computeDuckingTargetGain(
            timeMs = 9_900L,
            baseVolume = 0.30f,
            duckRatio = 0.30f,
            speechIntervalsMs = speechWindows,
            totalDurationMs = 10_000L,
        )

        assertEquals(0.30, introGain, 0.005)
        assertEquals(0.09, speechGain, 0.005)
        assertTrue("End of video should fade nearly to zero, got $outroFadeGain", abs(outroFadeGain) < 0.02)
    }
}
