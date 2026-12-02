package com.uppergrades.videoprodpro.domain

import kotlin.math.max

sealed interface SilenceAutoStopResult {
    /** Not armed yet (earlier in the clip than the expected end window). */
    data object Idle : SilenceAutoStopResult

    /** Armed and actively listening; user is currently speaking (or just paused briefly). */
    data object ArmedListening : SilenceAutoStopResult

    /** Armed and user has gone silent; counting down to auto-stop. */
    data class CountingDown(
        val remainingMs: Long,
        val progress: Float,
    ) : SilenceAutoStopResult

    /** Silence exceeded threshold around/after scheduled clip end — stop recording now. */
    data object ShouldStop : SilenceAutoStopResult
}

/**
 * Monitors live recording audio amplitude and triggers an automatic stop once the speaker
 * goes silent for [requiredSilenceMs] (default 2s) around or after the clip's scheduled duration.
 *
 * Example: If a script is scheduled for 15s and the speaker keeps talking until 19s, the detector
 * remains armed without interrupting, then stops cleanly at 21s after 2.0s of silence.
 */
class SilenceAutoStopDetector(
    private val expectedDurationMs: Long,
    private val requiredSilenceMs: Long = 2_000L,
    private val baseSpeechThreshold: Double = 0.045,
) {
    private val armWindowStartMs: Long = when {
        expectedDurationMs <= 0L -> 2_000L
        else -> max(2_000L, (expectedDurationMs * 0.70f).toLong())
    }

    private var ambientNoiseFloor: Double = 0.012
    private var hasDetectedSpeech: Boolean = false
    private var silenceStartedAtMs: Long? = null
    private var triggeredStop: Boolean = false

    fun reset() {
        ambientNoiseFloor = 0.012
        hasDetectedSpeech = false
        silenceStartedAtMs = null
        triggeredStop = false
    }

    fun onAudioSample(
        recordingDurationMs: Long,
        audioAmplitude: Double,
        scriptReachedEnd: Boolean,
    ): SilenceAutoStopResult {
        if (triggeredStop) return SilenceAutoStopResult.ShouldStop

        val amp = audioAmplitude.coerceIn(0.0, 1.0)
        val effectiveThreshold = max(baseSpeechThreshold, ambientNoiseFloor * 2.4).coerceAtMost(0.12)
        val isSpeaking = amp >= effectiveThreshold

        if (isSpeaking) {
            hasDetectedSpeech = true
            silenceStartedAtMs = null
        } else {
            // Gently track ambient room noise on quiet frames
            ambientNoiseFloor = (ambientNoiseFloor * 0.92 + amp * 0.08).coerceIn(0.006, 0.045)
        }

        val isArmed = (recordingDurationMs >= armWindowStartMs) || scriptReachedEnd
        if (!isArmed) {
            silenceStartedAtMs = null
            return SilenceAutoStopResult.Idle
        }

        // Wait until speech has occurred at least once so silent B-roll / pre-roll isn't cut short
        // unless we are well past expected duration + grace window.
        val pastFallbackGrace = expectedDurationMs > 0L &&
            recordingDurationMs >= expectedDurationMs + requiredSilenceMs
        if (!hasDetectedSpeech && !pastFallbackGrace) {
            return SilenceAutoStopResult.ArmedListening
        }

        if (isSpeaking) {
            return SilenceAutoStopResult.ArmedListening
        }

        val started = silenceStartedAtMs ?: recordingDurationMs.also { silenceStartedAtMs = it }
        val silentForMs = (recordingDurationMs - started).coerceAtLeast(0L)
        val targetSilenceMs = requiredSilenceMs.coerceAtLeast(500L)

        if (silentForMs >= targetSilenceMs) {
            triggeredStop = true
            return SilenceAutoStopResult.ShouldStop
        }

        return if (silentForMs >= 250L) {
            SilenceAutoStopResult.CountingDown(
                remainingMs = (targetSilenceMs - silentForMs).coerceAtLeast(0L),
                progress = (silentForMs.toFloat() / targetSilenceMs.toFloat()).coerceIn(0f, 1f),
            )
        } else {
            SilenceAutoStopResult.ArmedListening
        }
    }
}
