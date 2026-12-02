package com.uppergrades.videoprodpro.data

import org.junit.Assert.assertEquals
import org.junit.Test

class TeleprompterSettingsTest {

    @Test
    fun defaultPacingTargetsAreSensible() {
        val defaults = TeleprompterSettings()
        assertEquals(140, defaults.targetWordsPerMinute)
        assertEquals(4.0f, defaults.targetSecondsPerCut, 0.001f)
    }

    @Test
    fun targetWordsPerCutComputesExpectedAverage() {
        val settings = TeleprompterSettings(
            targetWordsPerMinute = 150,
            targetSecondsPerCut = 4.0f,
        )
        assertEquals(10.0f, settings.targetWordsPerCut, 0.001f)
    }

    @Test
    fun estimatedDurationAndCutCountScaleWithWordCount() {
        val settings = TeleprompterSettings(
            targetWordsPerMinute = 120, // 2 words/sec
            targetSecondsPerCut = 5.0f,
        )
        assertEquals(0f, settings.estimatedDurationSeconds(0), 0.001f)
        assertEquals(0, settings.estimatedCutCount(0))

        // 30 words at 120 WPM = 15.0 seconds -> 3 cuts at 5.0s/cut
        assertEquals(15.0f, settings.estimatedDurationSeconds(30), 0.001f)
        assertEquals(3, settings.estimatedCutCount(30))

        // 32 words at 120 WPM = 16.0 seconds -> 4 cuts (ceil(16 / 5))
        assertEquals(16.0f, settings.estimatedDurationSeconds(32), 0.001f)
        assertEquals(4, settings.estimatedCutCount(32))
    }
}
