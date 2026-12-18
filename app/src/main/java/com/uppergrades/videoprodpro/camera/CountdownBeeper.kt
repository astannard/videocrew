package com.uppergrades.videoprodpro.camera

import android.media.AudioManager
import android.media.ToneGenerator

class CountdownBeeper {

    private var countdownGenerator: ToneGenerator? = null
    private var cueGenerator: ToneGenerator? = null

    private fun ensureCountdownGenerator(): ToneGenerator? {
        if (countdownGenerator == null) {
            countdownGenerator = runCatching {
                ToneGenerator(AudioManager.STREAM_MUSIC, 62)
            }.getOrNull()
        }
        return countdownGenerator
    }

    private fun ensureCueGenerator(): ToneGenerator? {
        if (cueGenerator == null) {
            cueGenerator = runCatching {
                ToneGenerator(AudioManager.STREAM_MUSIC, 56)
            }.getOrNull()
        }
        return cueGenerator
    }

    fun playCountdownTick() {
        runCatching {
            ensureCountdownGenerator()?.startTone(ToneGenerator.TONE_PROP_BEEP, 75)
        }
    }

    fun playStartBeep() {
        runCatching {
            ensureCountdownGenerator()?.startTone(ToneGenerator.TONE_PROP_ACK, 120)
        }
    }

    /** Gentler audible cue used while the recording mic is momentarily muted during walk-in. */
    fun playWalkInCueBeep() {
        runCatching {
            ensureCueGenerator()?.startTone(ToneGenerator.TONE_PROP_BEEP, 110)
        }
    }

    fun release() {
        runCatching { countdownGenerator?.release() }
        runCatching { cueGenerator?.release() }
        countdownGenerator = null
        cueGenerator = null
    }
}
