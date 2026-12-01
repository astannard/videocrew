package com.uppergrades.videoprodpro.camera

import android.media.AudioManager
import android.media.ToneGenerator

class CountdownBeeper {

    private var toneGenerator: ToneGenerator? = null

    private fun ensureGenerator(): ToneGenerator? {
        if (toneGenerator == null) {
            toneGenerator = runCatching {
                ToneGenerator(AudioManager.STREAM_MUSIC, 85)
            }.getOrNull()
        }
        return toneGenerator
    }

    fun playCountdownTick() {
        runCatching {
            ensureGenerator()?.startTone(ToneGenerator.TONE_PROP_BEEP, 85)
        }
    }

    fun playStartBeep() {
        runCatching {
            ensureGenerator()?.startTone(ToneGenerator.TONE_PROP_ACK, 140)
        }
    }

    fun release() {
        runCatching { toneGenerator?.release() }
        toneGenerator = null
    }
}
