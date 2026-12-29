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

    @Test
    fun `shows three or four words at a time without stray single words`() {
        assertEquals(
            listOf("Today we are building", "something awesome for", "your YouTube channel."),
            SubtitleGenerator.splitIntoCaptionChunks(
                "Today we are building something awesome for your YouTube channel.",
            ),
        )
        assertEquals(
            listOf("We filmed this", "last week."),
            SubtitleGenerator.splitIntoCaptionChunks("We filmed this last week."),
        )
        // Every sentence length keeps to the limit, loses no words and leaves no orphan
        for (count in 2..40) {
            val words = (1..count).map { "word$it" }
            val chunks = SubtitleGenerator.splitIntoCaptionChunks(words.joinToString(" "))
            assertEquals(words, chunks.flatMap { it.split(" ") })
            assertTrue("$count words gave $chunks", chunks.all { it.split(" ").size in 2..4 })
        }
    }

    @Test
    fun `splits long words into shorter cues`() {
        val chunks = SubtitleGenerator.splitIntoCaptionChunks(
            "Understanding international communication strategies",
        )
        assertEquals(listOf("Understanding international", "communication strategies"), chunks)
    }

    @Test
    fun `fast speech in a short shot keeps every word`() {
        val script = (1..30).joinToString(" ") { if (it % 3 == 0) "go." else "extraordinarily" }
        val cues = SubtitleGenerator.generateCues(
            listOf(CaptionSegmentInput(spokenScript = script, timelineStartMs = 0L, durationMs = 2_000L)),
        )
        assertEquals(script, cues.joinToString(" ") { it.text })
        assertTrue(cues.last().endMs <= 2_000L)
        for (i in 1 until cues.size) assertEquals(cues[i - 1].endMs, cues[i].startMs)
    }

    @Test
    fun `resolves active word index monotonically across cue duration using character weights`() {
        val cue = CaptionCue(
            index = 1,
            startMs = 1_000L,
            endMs = 3_000L,
            text = "Hi everyone building videos",
        )
        assertEquals(0, SubtitleGenerator.resolveActiveWordIndex(cue, 1_000L))
        val midIdx = SubtitleGenerator.resolveActiveWordIndex(cue, 2_000L)
        assertTrue("Midpoint should land on word 1 or 2, got $midIdx", midIdx in 1..2)
        assertEquals(3, SubtitleGenerator.resolveActiveWordIndex(cue, 2_950L))
        // Clamps safely outside bounds
        assertEquals(0, SubtitleGenerator.resolveActiveWordIndex(cue, 500L))
        assertEquals(3, SubtitleGenerator.resolveActiveWordIndex(cue, 5_000L))
    }

    @Test
    fun `caption style and position keys round-trip and social safe sits higher than classic bottom`() {
        assertEquals(CaptionStyle.BOLD_POP, CaptionStyle.fromKey("BOLD_POP"))
        assertEquals(CaptionStyle.MINIMAL_SHADOW, CaptionStyle.fromKey("minimal_shadow"))
        assertEquals(CaptionStyle.CLEAN_BOX, CaptionStyle.fromKey("CLEAN_BOX"))
        assertEquals(CaptionStyle.BOLD_POP, CaptionStyle.fromKey("unknown"))

        assertEquals(CaptionPosition.SOCIAL_SAFE, CaptionPosition.fromKey("SOCIAL_SAFE"))
        assertEquals(CaptionPosition.CLASSIC_BOTTOM, CaptionPosition.fromKey("CLASSIC_BOTTOM"))
        assertEquals(CaptionPosition.SOCIAL_SAFE, CaptionPosition.fromKey(null))
        assertTrue(
            "Social safe NDC anchor should sit higher (less negative) than classic bottom",
            CaptionPosition.SOCIAL_SAFE.ndcAnchorY > CaptionPosition.CLASSIC_BOTTOM.ndcAnchorY,
        )
    }

    @Test
    fun `formats WebVTT directly and converts existing SRT cleanly to WebVTT and plain transcript`() {
        val cues = listOf(
            CaptionCue(index = 1, startMs = 1_250L, endMs = 3_500L, text = "Welcome to VideoCrew."),
            CaptionCue(index = 2, startMs = 3_600L, endMs = 6_009L, text = "Export crisp captions!"),
        )

        assertEquals("00:00:01.250", SubtitleGenerator.formatVttTimestamp(1_250L))
        val vttDirect = SubtitleGenerator.formatVtt(cues)
        assertTrue(vttDirect.startsWith("WEBVTT\n\n"))
        assertTrue(vttDirect.contains("00:00:01.250 --> 00:00:03.500\nWelcome to VideoCrew."))
        assertTrue(vttDirect.contains("00:00:03.600 --> 00:00:06.009\nExport crisp captions!"))

        val srt = SubtitleGenerator.formatSrt(cues)
        val vttConverted = SubtitleGenerator.convertSrtToVtt(srt)
        assertEquals(vttDirect, vttConverted)

        val transcript = SubtitleGenerator.extractPlainTranscriptFromSrt(srt)
        assertEquals("Welcome to VideoCrew. Export crisp captions!", transcript)
    }

    @Test
    fun `caption export mode resolves cleanly and gates file-only mode as Pro polish`() {
        assertEquals(CaptionExportMode.OFF, CaptionExportMode.resolve(null, burnCaptions = false))
        assertEquals(CaptionExportMode.BURNED_AND_FILE, CaptionExportMode.resolve(null, burnCaptions = true))
        assertEquals(CaptionExportMode.FILE_ONLY, CaptionExportMode.resolve("FILE_ONLY", burnCaptions = false))

        val fileOnlyPro = com.uppergrades.videoprodpro.billing.ProTrialPolicy.evaluateAssemblyProPolish(
            matchColorAcrossShots = false,
            includedShotCount = 1,
            skinRednessReduction = 0f,
            warmth = 0f,
            matchAudioLoudness = false,
            windFilterEnabled = false,
            hasMusic = false,
            burnCaptions = false,
            exportCaptionFile = true,
            hasIntro = false,
            hasOutro = false,
        )
        assertTrue(fileOnlyPro.hasProPolish)
        assertTrue(fileOnlyPro.enabledFeatures.any { it.contains(".SRT") })
    }
}
