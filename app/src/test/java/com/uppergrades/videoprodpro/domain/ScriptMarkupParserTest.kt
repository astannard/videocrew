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

    @Test
    fun parse_supportsLegacyBinaryAdditionTrapFormatWithTargetFileAndStageDirections() {
        val raw = """
            === THE BINARY ADDITION TRAP ===
            Topic: AQA/OCR Paper 1 — Binary Addition Rules & Overflow
            Target Video File: hook-binary-addition.mp4
            ==================================================

            [LOOK DIRECTLY INTO THE CAMERA LENS — CONFIDENT, ENGAGING]

            If you see one plus one in a GCSE binary addition question, DO NOT write two.

            [QUICK 45° HEAD SNAP TO YOUR LEFT (SCREEN-RIGHT) + POINT FINGER]

            Here is the exact rule the examiner is looking for...

            [CRITICAL: HOLD FINGER POINT AND GAZE FOR 0.5s BEFORE STOPPING RECORDING]

            [END OF CLIP - HOLD FINAL POSE 0.5s]
        """.trimIndent()

        val parsed = ScriptMarkupParser.parse(raw)

        assertThat(parsed.title).isEqualTo("The Binary Addition Trap")
        assertThat(parsed.topic).isEqualTo("AQA/OCR Paper 1 — Binary Addition Rules & Overflow")
        assertThat(parsed.targetFileName).isEqualTo("hook-binary-addition.mp4")
        assertThat(parsed.endHoldSeconds).isWithin(0.01f).of(0.5f)

        assertThat(parsed.startDirections).isNotEmpty()
        assertThat(parsed.startDirections.first()).contains("LOOK DIRECTLY INTO THE CAMERA LENS")
        assertThat(parsed.cueMarkers).hasSize(1)
        assertThat(parsed.cueMarkers.first().text).contains("HEAD SNAP")
        assertThat(parsed.endDirections).isNotEmpty()

        // Ensure no headers or stage directions leak into spoken teleprompter text
        assertThat(parsed.spokenScript).doesNotContain("Topic:")
        assertThat(parsed.spokenScript).doesNotContain("Target Video File:")
        assertThat(parsed.spokenScript).doesNotContain("====")
        assertThat(parsed.spokenScript).doesNotContain("HEAD SNAP")
        assertThat(parsed.spokenScript).doesNotContain("END OF CLIP")
        assertThat(parsed.spokenScript).contains("DO NOT write two.")
        assertThat(parsed.spokenScript).contains("Here is the exact rule the examiner is looking for...")
    }

    @Test
    fun parse_supportsVpmlHtmlLikeTagsWithPunchCutZoomAndTransitions() {
        val raw = """
            ---
            title: The Binary Addition Trap
            topic: AQA/OCR Paper 1 — Binary Addition Rules & Overflow
            output: hook-binary-addition.mp4
            camera: front
            zoom: 1.0x
            wpm: 150
            ---
            <dir when="start" tone="confident">Look directly into the camera lens</dir>

            If you see one plus one in a GCSE binary addition question, DO NOT write two.

            <punch-in />
            <look-off dir="left">Quick 45° head snap left + point finger</look-off>

            Here is the exact rule the examiner is looking for...

            <zoom to="1.4x" over="1.5s" />
            Watch the carry bit carefully!

            <hold sec="0.5" end="true">Hold finger point and gaze</hold>
        """.trimIndent()

        val parsed = ScriptMarkupParser.parse(raw)

        assertThat(parsed.title).isEqualTo("The Binary Addition Trap")
        assertThat(parsed.topic).isEqualTo("AQA/OCR Paper 1 — Binary Addition Rules & Overflow")
        assertThat(parsed.targetFileName).isEqualTo("hook-binary-addition.mp4")
        assertThat(parsed.initialCameraFront).isTrue()
        assertThat(parsed.initialZoomRatio).isWithin(0.01f).of(1.0f)
        assertThat(parsed.targetWpmOverride).isEqualTo(150)
        assertThat(parsed.endHoldSeconds).isWithin(0.01f).of(0.5f)

        // Verify instant punch-cut zoom from <punch-in />
        val punchIn = parsed.timelineActions.firstOrNull { it.transitionTag == "punch-in" }
        assertThat(punchIn).isNotNull()
        assertThat(punchIn!!.zoomRatio).isWithin(0.01f).of(1.5f)
        assertThat(punchIn.durationMs).isEqualTo(0L)

        // Verify smooth zoom from <zoom to="1.4x" over="1.5s" />
        val smoothZoom = parsed.timelineActions.firstOrNull {
            it.type == com.uppergrades.videoprodpro.data.TimelineActionType.ZOOM && it.transitionTag == null
        }
        assertThat(smoothZoom).isNotNull()
        assertThat(smoothZoom!!.zoomRatio).isWithin(0.01f).of(1.4f)
        assertThat(smoothZoom.durationMs).isEqualTo(1500L)

        // Verify transition <look-off dir="left">
        val lookOff = parsed.timelineActions.firstOrNull { it.transitionTag == "look-off" }
        assertThat(lookOff).isNotNull()
        assertThat(lookOff!!.direction).isEqualTo("left")
        assertThat(lookOff.label).contains("head snap")

        // Verify spoken script has zero XML/HTML tags
        assertThat(parsed.spokenScript).doesNotContain("<punch-in")
        assertThat(parsed.spokenScript).doesNotContain("<look-off")
        assertThat(parsed.spokenScript).doesNotContain("<zoom")
        assertThat(parsed.spokenScript).doesNotContain("<hold")
        assertThat(parsed.spokenScript).contains("DO NOT write two.")
        assertThat(parsed.spokenScript).contains("Watch the carry bit carefully!")
    }

    @Test
    fun parseMultiShot_splitsSingleSceneFileIntoIndependentSequentialShots() {
        val raw = """
            ---
            title: Parent CS Intro
            topic: AQA/OCR Parent Guide
            output: parent-intro.mp4
            camera: front
            zoom: 1.0x
            wpm: 140
            ---

            <shot id="1" title="Hook" zoom="1.0x" camera="front">
              <dir when="start" icon="camera" tone="warm, reassuring">
                Direct to camera, warm and reassuring tone
              </dir>

              If your child is revising for Computer Science, it’s easy to feel completely out of your depth.

              <look-off role="exit" dir="left" note="Quick knowing glance left on 'depth'" />
            </shot>

            <shot id="2" title="The Reassurance" zoom="1.5x" camera="rear" output="custom-reassurance.mp4">
              <look-off role="entry" dir="left" />

              You don't need to know a single line of Python.

              <punch-in to="1.8x" />
              Here is how to help tonight.

              <hold sec="0.5" end="true" note="Warm smile and hold" />
            </shot>
        """.trimIndent()

        val shots = ScriptMarkupParser.parseMultiShot(raw)

        assertThat(shots).hasSize(2)

        val shot1 = shots[0]
        assertThat(shot1.shotId).isEqualTo("1")
        assertThat(shot1.shotNumber).isEqualTo(1)
        assertThat(shot1.totalShots).isEqualTo(2)
        assertThat(shot1.parentSceneTitle).isEqualTo("Parent CS Intro")
        assertThat(shot1.displayTitle).isEqualTo("Parent CS Intro · Shot 1: Hook")
        assertThat(shot1.parsedScript.targetFileName).isEqualTo("parent-intro-shot-01.mp4")
        assertThat(shot1.parsedScript.topic).isEqualTo("AQA/OCR Parent Guide")
        assertThat(shot1.parsedScript.initialCameraFront).isTrue()
        assertThat(shot1.parsedScript.initialZoomRatio).isWithin(0.01f).of(1.0f)
        assertThat(shot1.parsedScript.targetWpmOverride).isEqualTo(140)
        assertThat(shot1.parsedScript.startDirections).containsExactly("Direct to camera, warm and reassuring tone")
        assertThat(shot1.parsedScript.endDirections).containsExactly("Quick knowing glance left on 'depth'")
        assertThat(shot1.parsedScript.spokenScript).isEqualTo(
            "If your child is revising for Computer Science, it’s easy to feel completely out of your depth.",
        )

        val shot2 = shots[1]
        assertThat(shot2.shotId).isEqualTo("2")
        assertThat(shot2.shotNumber).isEqualTo(2)
        assertThat(shot2.displayTitle).isEqualTo("Parent CS Intro · Shot 2: The Reassurance")
        assertThat(shot2.parsedScript.targetFileName).isEqualTo("custom-reassurance.mp4")
        assertThat(shot2.parsedScript.initialCameraFront).isFalse()
        assertThat(shot2.parsedScript.initialZoomRatio).isWithin(0.01f).of(1.5f)
        assertThat(shot2.parsedScript.endHoldSeconds).isWithin(0.01f).of(0.5f)
        assertThat(shot2.parsedScript.startDirections).isNotEmpty()
        assertThat(shot2.parsedScript.timelineActions.any { it.transitionTag == "punch-in" && it.zoomRatio == 1.8f }).isTrue()

        // Re-parsing the standalone raw script must preserve every field cleanly across app restarts
        val reparsedShot1 = ScriptMarkupParser.parse(shot1.standaloneRawScript)
        assertThat(reparsedShot1.targetFileName).isEqualTo("parent-intro-shot-01.mp4")
        assertThat(reparsedShot1.initialZoomRatio).isWithin(0.01f).of(1.0f)
        assertThat(reparsedShot1.spokenScript).isEqualTo(shot1.parsedScript.spokenScript)
    }

    @Test
    fun parseMultiShot_exitZoomTransitionDoesNotZoomShotAAndPreservesExactZoomPrecision() {
        val raw = """
            ---
            title: Parent CS Guide
            output: parent-cs.mp4
            ---
            <shot id="4" title="Passive Revision" zoom="1.0x">
              The biggest mistake students make is passive revision.
              <punch-in role="exit" to="1.5x" note="Hold steady for tight emphasis cut" />
            </shot>
            <shot id="6" title="Strict Exam Boards" zoom="1.75x">
              <step-in role="entry" to="1.75x" note="Settled tight close-up for emphasis" />
              Exam boards are notoriously strict.
            </shot>
        """.trimIndent()

        val shots = ScriptMarkupParser.parseMultiShot(raw)
        assertThat(shots).hasSize(2)

        // Shot 4 keeps steady 1.0x framing; exit punch-in is an END direction only (no end-frame zoom)
        val shot4 = shots[0]
        assertThat(shot4.parsedScript.initialZoomRatio).isWithin(0.001f).of(1.0f)
        assertThat(shot4.parsedScript.endDirections).containsExactly("Hold steady for tight emphasis cut")
        assertThat(shot4.parsedScript.timelineActions.any { it.zoomRatio != null }).isFalse()

        // Shot 6 preserves exact 1.75x precision even after re-parsing standaloneRawScript
        val shot6 = shots[1]
        assertThat(shot6.parsedScript.initialZoomRatio).isWithin(0.001f).of(1.75f)
        val reparsedShot6 = ScriptMarkupParser.parse(shot6.standaloneRawScript)
        assertThat(reparsedShot6.initialZoomRatio).isWithin(0.001f).of(1.75f)
    }

    @Test
    fun parseMultiShot_supportsSilentEstablishingShotAndStartHoldLeadIn() {
        val raw = """
            ---
            title: Outdoor Walk Intro
            output: outdoor-intro.mp4
            ---
            <shot id="1" title="Establishing Pan" silence="keep" camera="rear">
              <dir when="start">Slow 3 second pan across the park before speaking</dir>
            </shot>
            <shot id="2" title="Opening Line" camera="front">
              <hold when="start" sec="2.0" note="Let the background settle for 2s" />
              Welcome back to the channel!
              <hold sec="0.8" end="true" />
            </shot>
        """.trimIndent()

        val shots = ScriptMarkupParser.parseMultiShot(raw)
        assertThat(shots).hasSize(2)

        val shot1 = shots[0]
        assertThat(shot1.parsedScript.preserveSilence).isTrue()
        assertThat(shot1.parsedScript.spokenScript).isEmpty()
        assertThat(ScriptMarkupParser.parse(shot1.standaloneRawScript).preserveSilence).isTrue()

        val shot2 = shots[1]
        assertThat(shot2.parsedScript.preserveSilence).isFalse()
        assertThat(shot2.parsedScript.startHoldSeconds).isWithin(0.01f).of(2.0f)
        assertThat(shot2.parsedScript.endHoldSeconds).isWithin(0.01f).of(0.8f)
        assertThat(shot2.parsedScript.spokenScript).isEqualTo("Welcome back to the channel!")
        assertThat(ScriptMarkupParser.parse(shot2.standaloneRawScript).startHoldSeconds).isWithin(0.01f).of(2.0f)
    }

    @Test
    fun parse_supportsFrontmatterCropFalseForSilentScene() {
        val raw = """
            ---
            title: Quiet Location Establishing
            crop: false
            ---
            <dir when="start">Hold steady wide frame for 4 seconds</dir>
        """.trimIndent()

        val parsed = ScriptMarkupParser.parse(raw)
        assertThat(parsed.preserveSilence).isTrue()
    }

    @Test
    fun decodeHtmlEntities_decodesAmpersandQuotesAndSinglePass() {
        assertThat("Smile &amp; look at camera".decodeHtmlEntities())
            .isEqualTo("Smile & look at camera")
        assertThat("Rock & roll".decodeHtmlEntities())
            .isEqualTo("Rock & roll")
        assertThat("&amp;lt;".decodeHtmlEntities())
            .isEqualTo("&lt;")
        assertThat("Say &quot;hi&quot;".decodeHtmlEntities())
            .isEqualTo("Say \"hi\"")
        assertThat("Don&#39;t pause &apos;now&apos;".decodeHtmlEntities())
            .isEqualTo("Don't pause 'now'")
    }

    @Test
    fun parseMultiShot_decodesHtmlEntitiesInDirectionsTitlesAndSpokenLines() {
        val raw = """
            ---
            title: Lighting &amp; Sound
            camera: front
            ---
            <shot id="1" title="Setup &amp; Check" zoom="1.0x">
              <dir when="start">Smile &amp; look at camera</dir>
              Keep your audio &amp; framing clean.
              <dir when="end">Pause &amp; hold</dir>
            </shot>
        """.trimIndent()

        val shots = ScriptMarkupParser.parseMultiShot(raw)
        assertThat(shots).hasSize(1)
        val shot = shots.first()
        assertThat(shot.parentSceneTitle).isEqualTo("Lighting & Sound")
        assertThat(shot.shotTitle).isEqualTo("Setup & Check")
        assertThat(shot.parsedScript.startDirections).containsExactly("Smile & look at camera")
        assertThat(shot.parsedScript.endDirections).containsExactly("Pause & hold")
        assertThat(shot.parsedScript.spokenScript).isEqualTo("Keep your audio & framing clean.")
    }

    @Test
    fun parseMultiShot_parsesFrontmatterVoiceIdAndPropagatesToStandaloneShots() {
        val raw = """
            ---
            title: Quarterly Update
            voice: professional_business
            camera: front
            ---
            <shot id="1" title="Headline" zoom="1.0x">
              Three operational changes cut onboarding time in half.
            </shot>
            <shot id="2" title="Breakdown" zoom="1.3x">
              First, we removed manual approvals from day one.
            </shot>
        """.trimIndent()

        val singleParsed = ScriptMarkupParser.parse(raw)
        assertThat(singleParsed.voiceId).isEqualTo("professional_business")

        val shots = ScriptMarkupParser.parseMultiShot(raw)
        assertThat(shots).hasSize(2)
        assertThat(shots[0].parsedScript.voiceId).isEqualTo("professional_business")
        assertThat(shots[1].parsedScript.voiceId).isEqualTo("professional_business")

        // Round-tripping each standalone shot preserves the shared scene voice
        assertThat(ScriptMarkupParser.parse(shots[0].standaloneRawScript).voiceId)
            .isEqualTo("professional_business")
        assertThat(ScriptMarkupParser.parse(shots[1].standaloneRawScript).voiceId)
            .isEqualTo("professional_business")
    }

    @Test
    fun parseMultiShot_parsesFrontmatterHookTitleAndPropagatesToStandaloneShots() {
        val raw = """
            ---
            title: Lighting Tips
            hook_title: STOP FLAT VIDEO
            camera: front
            ---
            <shot id="1" title="Hook" zoom="1.0x">
              Face a window instead of sitting beneath harsh ceiling bulbs.
            </shot>
            <shot id="2" title="Payoff" zoom="1.3x">
              Soft side light gives instant cinema contrast.
            </shot>
        """.trimIndent()

        val singleParsed = ScriptMarkupParser.parse(raw)
        assertThat(singleParsed.defaultHookText).isEqualTo("STOP FLAT VIDEO")

        val shots = ScriptMarkupParser.parseMultiShot(raw)
        assertThat(shots).hasSize(2)
        assertThat(shots[0].parsedScript.defaultHookText).isEqualTo("STOP FLAT VIDEO")
        assertThat(shots[1].parsedScript.defaultHookText).isEqualTo("STOP FLAT VIDEO")
        assertThat(ScriptMarkupParser.parse(shots[0].standaloneRawScript).defaultHookText)
            .isEqualTo("STOP FLAT VIDEO")
    }
}
