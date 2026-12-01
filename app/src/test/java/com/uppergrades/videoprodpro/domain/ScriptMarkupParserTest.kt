package com.uppergrades.videoprodpro.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class ScriptMarkupParserTest {

    @Test
    fun parse_stripsBracketDirectionsAndExtractsTitle() {
        val raw = """
            # Opening Hook
            [START: Look left, then smile at camera]

            Welcome back to **VideoProdPro**! Today we shoot cleanly.

            [CUE: Point toward the camera]

            Thanks for watching everyone.

            [END: Look right and hold for 2 seconds]
        """.trimIndent()

        val parsed = ScriptMarkupParser.parse(raw)

        assertThat(parsed.title).isEqualTo("Opening Hook")
        assertThat(parsed.startDirections).containsExactly("Look left, then smile at camera")
        assertThat(parsed.endDirections).containsExactly("Look right and hold for 2 seconds")
        assertThat(parsed.cueMarkers).hasSize(1)
        assertThat(parsed.cueMarkers[0].text).isEqualTo("Point toward the camera")
        assertThat(parsed.cueMarkers[0].positionFraction).isGreaterThan(0.2f)
        assertThat(parsed.cueMarkers[0].positionFraction).isLessThan(0.9f)

        // Ensure directions are never part of the scrolling spoken script
        assertThat(parsed.spokenScript).doesNotContain("START")
        assertThat(parsed.spokenScript).doesNotContain("Look left")
        assertThat(parsed.spokenScript).doesNotContain("Look right")
        assertThat(parsed.spokenScript).doesNotContain("Point toward")
        assertThat(parsed.spokenScript).contains("Welcome back to VideoProdPro!")
        assertThat(parsed.spokenScript).contains("Thanks for watching everyone.")
    }

    @Test
    fun parse_supportsFrontmatterAndHtmlCommentDirections() {
        val raw = """
            ---
            title: Product Demo
            start: Look down at desk, then look up
            end: Smile and look left
            ---
            <!-- CUE: Hold up DJI Mic -->
            Here is how the microphone sounds in real time.
        """.trimIndent()

        val parsed = ScriptMarkupParser.parse(raw)

        assertThat(parsed.title).isEqualTo("Product Demo")
        assertThat(parsed.startDirections).containsExactly("Look down at desk, then look up")
        assertThat(parsed.endDirections).containsExactly("Smile and look left")
        assertThat(parsed.cueMarkers).hasSize(1)
        assertThat(parsed.cueMarkers[0].text).isEqualTo("Hold up DJI Mic")
        assertThat(parsed.spokenScript).isEqualTo("Here is how the microphone sounds in real time.")
    }

    @Test
    fun parse_extractsSpeakThisSectionAndVisualFramingNote() {
        val raw = """
            === AVATAR INTRO 01: DATA COMPRESSION ===

            Boards:       AQA
            Covers:       aqa-gcse-computer-science-data-compression
            Est. Length:  ~8s (21 words)
            Inbox Drop:   apps/VideoAutomation/inbox/

            -----------------------------------------------
            SPEAK THIS (STOP AT THE END):
            -----------------------------------------------

            Hi, I'm Andy. Ever wondered why a whole film can fit into a file small enough to send in a message?

            -----------------------------------------------
            VISUAL / FRAMING NOTE:
            -----------------------------------------------
            Andy sits at a kitchen table with a coat on, then looks up at the camera with a grin.
        """.trimIndent()

        val parsed = ScriptMarkupParser.parse(raw)

        assertThat(parsed.spokenScript).isEqualTo(
            "Hi, I'm Andy. Ever wondered why a whole film can fit into a file small enough to send in a message?",
        )
        assertThat(parsed.startDirections).containsExactly(
            "Andy sits at a kitchen table with a coat on, then looks up at the camera with a grin.",
        )
        assertThat(parsed.spokenScript).doesNotContain("Boards:")
        assertThat(parsed.spokenScript).doesNotContain("VISUAL / FRAMING NOTE")
    }
}
