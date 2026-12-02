package com.uppergrades.videoprodpro.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleGeneratorTest {

    @Test
    fun `formats SRT timestamps accurately`() {
        assertEquals("00:00:00,000", SubtitleGenerator.formatSrtTimestamp(0L))
        assertEquals("00:00:04,350", SubtitleGenerator.formatSrtTimestamp(4_350L))
        assertEquals("01:02:03,009", SubtitleGenerator.formatSrtTimestamp(3_723_009L))
    }

    @Test
    fun `generates sequential non-overlapping cues aligned to shot timeline and skips silent segments`() {
        val segments = listOf(
            // Intro / silent clip -> skipped
            CaptionSegmentInput(spokenScript = "", timelineStartMs = 0L, durationMs = 2_000L),
            CaptionSegmentInput(
                spokenScript = "Welcome back! Today we are building something awesome for your channel.",
                timelineStartMs = 2_000L,
                durationMs = 4_000L,
            ),
            CaptionSegmentInput(
                spokenScript = "Let's dive right in.",
                timelineStartMs = 6_000L,
                durationMs = 2_000L,
            ),
        )

        val cues = SubtitleGenerator.generateCues(segments)
        assertTrue("Expected at least 3 cues, got ${cues.size}", cues.size >= 3)

        // All cues start after the 2s intro and stay within total 8s timeline
        assertTrue(cues.first().startMs >= 2_000L)
        assertTrue(cues.last().endMs <= 8_000L)

        // Strictly monotonic non-overlapping
        for (i in 1 until cues.size) {
            assertTrue(
                "Cue ${cues[i].index} start (${cues[i].startMs}) < previous end (${cues[i - 1].endMs})",
                cues[i].startMs >= cues[i - 1].endMs,
            )
        }

        val srt = SubtitleGenerator.formatSrt(cues)
        assertTrue(srt.contains("1\n00:00:02,"))
        assertTrue(srt.contains(" --> "))
        assertTrue(srt.contains("Let's dive right in."))
    }

    @Test
    fun `respects sentence boundaries when splitting caption chunks`() {
        val chunks = SubtitleGenerator.splitIntoCaptionChunks(
            "Short sentence. Another short sentence here!",
        )
        assertEquals(listOf("Short sentence.", "Another short sentence here!"), chunks)
    }
}
