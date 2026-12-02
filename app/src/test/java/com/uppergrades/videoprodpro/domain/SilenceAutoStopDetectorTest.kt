package com.uppergrades.videoprodpro.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class SilenceAutoStopDetectorTest {

    @Test
    fun speakerTalksPastScheduled15sTo19s_stopsAt21sAfterTwoSecondsSilence() {
        val detector = SilenceAutoStopDetector(
            expectedDurationMs = 15_000L,
            requiredSilenceMs = 2_000L,
        )

        // 0s..19s: speaker is talking (sampled every 250ms)
        var lastResult: SilenceAutoStopResult = SilenceAutoStopResult.Idle
        for (ms in 250L..19_000L step 250L) {
            lastResult = detector.onAudioSample(
                recordingDurationMs = ms,
                audioAmplitude = 0.28,
                scriptReachedEnd = ms >= 15_000L,
            )
            assertThat(lastResult).isNotEqualTo(SilenceAutoStopResult.ShouldStop)
        }
        assertThat(lastResult).isEqualTo(SilenceAutoStopResult.ArmedListening)

        // 19.25s..20.75s: speaker goes silent -> counting down without stopping yet
        detector.onAudioSample(
            recordingDurationMs = 19_250L,
            audioAmplitude = 0.008,
            scriptReachedEnd = true,
        )
        val midSilence = detector.onAudioSample(
            recordingDurationMs = 20_000L,
            audioAmplitude = 0.008,
            scriptReachedEnd = true,
        )
        assertThat(midSilence).isInstanceOf(SilenceAutoStopResult.CountingDown::class.java)
        val counting = midSilence as SilenceAutoStopResult.CountingDown
        assertThat(counting.remainingMs).isGreaterThan(0L)

        // Still under 2s of silence at 21_000ms (silence started at 19_250ms -> 1_750ms elapsed)
        val almostDone = detector.onAudioSample(
            recordingDurationMs = 21_000L,
            audioAmplitude = 0.008,
            scriptReachedEnd = true,
        )
        assertThat(almostDone).isInstanceOf(SilenceAutoStopResult.CountingDown::class.java)

        // 2.0s after silence began (19_250ms + 2_000ms = 21_250ms) -> ShouldStop
        val stop = detector.onAudioSample(
            recordingDurationMs = 21_250L,
            audioAmplitude = 0.008,
            scriptReachedEnd = true,
        )
        assertThat(stop).isEqualTo(SilenceAutoStopResult.ShouldStop)
    }

    @Test
    fun midScriptPauseBeforeArmWindow_doesNotTriggerStop() {
        val detector = SilenceAutoStopDetector(
            expectedDurationMs = 20_000L, // arm window starts at 14s
            requiredSilenceMs = 2_000L,
        )

        // Speak briefly at 1s
        detector.onAudioSample(1_000L, audioAmplitude = 0.25, scriptReachedEnd = false)

        // Dramatic 4s pause from 2s..6s well before expected end -> stays Idle
        for (ms in 2_000L..6_000L step 500L) {
            val result = detector.onAudioSample(ms, audioAmplitude = 0.005, scriptReachedEnd = false)
            assertThat(result).isEqualTo(SilenceAutoStopResult.Idle)
        }
    }

    @Test
    fun resumingSpeechCancelsSilenceCountdown() {
        val detector = SilenceAutoStopDetector(
            expectedDurationMs = 10_000L,
            requiredSilenceMs = 2_000L,
        )

        detector.onAudioSample(8_000L, audioAmplitude = 0.30, scriptReachedEnd = false)
        // Silent from 8.5s to 9.75s (1.25s silence) -> CountingDown
        detector.onAudioSample(8_500L, audioAmplitude = 0.005, scriptReachedEnd = false)
        val counting = detector.onAudioSample(9_750L, audioAmplitude = 0.005, scriptReachedEnd = false)
        assertThat(counting).isInstanceOf(SilenceAutoStopResult.CountingDown::class.java)

        // Speaker starts talking again at 10.0s -> countdown resets
        val resumed = detector.onAudioSample(10_000L, audioAmplitude = 0.26, scriptReachedEnd = false)
        assertThat(resumed).isEqualTo(SilenceAutoStopResult.ArmedListening)

        // Brief silence at 10.5s does NOT stop immediately
        val freshSilence = detector.onAudioSample(10_500L, audioAmplitude = 0.005, scriptReachedEnd = true)
        assertThat(freshSilence).isNotEqualTo(SilenceAutoStopResult.ShouldStop)
    }
}
