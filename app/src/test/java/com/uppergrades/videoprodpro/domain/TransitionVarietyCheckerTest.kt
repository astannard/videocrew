package com.uppergrades.videoprodpro.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class TransitionVarietyCheckerTest {

    // -------------------------------------------------------------------------
    // Budget scaling & tone calibration
    // -------------------------------------------------------------------------

    @Test
    fun budget_computesExpectedCapsForWorked90SecExample() {
        val budget = TransitionBudget.compute(
            runtimeSec = 90,
            shotCount = 7,
            tone = AiTone.WARM_CONFIDENT,
        )
        assertEquals(6, budget.boundaries)
        assertEquals(1, budget.signatureMax)
        assertEquals(2, budget.gestureAndSignatureMax)
        assertEquals(3, budget.plainMin)
    }

    @Test
    fun budget_scalesWithToneAndShortForm() {
        val calmShort = TransitionBudget.compute(runtimeSec = 90, shotCount = 7, tone = AiTone.CALM_EXPLAINER)
        assertEquals(0, calmShort.signatureMax) // R3 minus 1 = 0 under 3 min
        assertEquals(1, calmShort.gestureAndSignatureMax) // 90 / 60 = 1
        assertEquals(3, calmShort.plainMin) // 50% of 6 = 3

        val energeticShort = TransitionBudget.compute(runtimeSec = 45, shotCount = 7, tone = AiTone.ENERGETIC_SHORT)
        assertEquals(1, energeticShort.signatureMax) // Under 60s capped at 1
        assertEquals(1, energeticShort.gestureAndSignatureMax) // floor(45/30) = 1
        assertEquals(2, energeticShort.plainMin) // ceil(6 * 0.30) = 2

        val longForm = TransitionBudget.compute(runtimeSec = 720, shotCount = 25, tone = AiTone.WARM_CONFIDENT)
        assertEquals(3, longForm.signatureMax)
    }

    // -------------------------------------------------------------------------
    // Individual rules R1–R10
    // -------------------------------------------------------------------------

    @Test
    fun r1_detectsAndFixesBackToBackNonPlainTransition() {
        val vpml = """
            ---
            title: R1 Test
            camera: front
            ---
            <shot id="1" title="Hook" zoom="1.0x">
              Why does your audio sound hollow in a normal bedroom?
              <punch-in />
            </shot>
            <shot id="2" title="Reason" zoom="1.3x">
              Bare walls bounce your voice straight back into the mic.
              <punch-in />
            </shot>
            <shot id="3" title="Fix" zoom="1.5x">
              Record facing a soft curtain or open wardrobe instead.
            </shot>
            <shot id="4" title="Wrap" zoom="1.0x">
              Try it on your next take and hear the instant difference.
              <hold sec="0.5" end="true" />
            </shot>
        """.trimIndent()

        val report = TransitionVarietyChecker.check(vpml, AiTone.WARM_CONFIDENT)
        assertTrue(
            "Expected R1 violation, got ${report.violations}",
            report.violations.any { it.rule == TransitionRuleId.R1_NO_BACK_TO_BACK },
        )

        val rewritten = TransitionVarietyChecker.rewrite(vpml, AiTone.WARM_CONFIDENT)
        assertTrue(
            "Expected passing rewrite, got ${rewritten.finalReport.violations}",
            rewritten.finalReport.isPassing,
        )
        assertSpokenPreserved(vpml, rewritten.rewrittenVpml)
    }

    @Test
    fun r2_detectsAndFixesRepeatedDirectionWithinThreeBoundaries() {
        val vpml = """
            ---
            title: R2 Test
            camera: front
            ---
            <shot id="1" title="Hook" zoom="1.0x">
              Ever notice how one small glance changes the rhythm of an edit?
              <look-off role="exit" dir="left" />
            </shot>
            <shot id="2" title="Point 1" zoom="1.3x">
              <look-off role="entry" dir="left" />
              First, keep your eyeline steady while you finish the sentence.
              <angle-30 role="exit" dir="left" />
            </shot>
            <shot id="3" title="Point 2" zoom="1.5x">
              <angle-30 role="entry" dir="left" />
              Second, switch your camera angle cleanly on the next beat.
            </shot>
            <shot id="4" title="Point 3" zoom="1.0x">
              Third, let plain cuts carry most of the pacing naturally.
            </shot>
            <shot id="5" title="Wrap" zoom="1.3x">
              That keeps the viewer focused on your message instead of the tricks.
              <hold sec="0.5" end="true" />
            </shot>
        """.trimIndent()

        val report = TransitionVarietyChecker.check(vpml, AiTone.WARM_CONFIDENT)
        assertTrue(
            "Expected R2 violation, got ${report.violations}",
            report.violations.any { it.rule == TransitionRuleId.R2_NO_REPEAT_DIRECTION },
        )

        val rewritten = TransitionVarietyChecker.rewrite(vpml, AiTone.WARM_CONFIDENT)
        assertTrue(
            "Expected passing rewrite, got ${rewritten.finalReport.violations}",
            rewritten.finalReport.isPassing,
        )
        assertSpokenPreserved(vpml, rewritten.rewrittenVpml)
    }

    @Test
    fun r3_detectsAndFixesExcessSignatureMoves() {
        val vpml = """
            ---
            title: R3 Test
            camera: front
            ---
            <shot id="1" title="Hook" zoom="1.0x">
              Here are two camera moves that people overuse every single week.
              <exit-enter role="exit" dir="right" />
            </shot>
            <shot id="2" title="Move 1" zoom="1.3x">
              <exit-enter role="entry" dir="left" />
              Walking out of frame works once as a sharp visual punchline.
              <whip-pan dir="left" />
            </shot>
            <shot id="3" title="Move 2" zoom="1.5x">
              A whip pan right afterwards makes the viewer dizzy and distracted.
            </shot>
            <shot id="4" title="Better Way" zoom="1.0x">
              Stick to plain cuts and framing shifts for the bulk of your video.
            </shot>
            <shot id="5" title="Wrap" zoom="1.3x">
              Save the big signature gag for one unforgettable moment.
              <hold sec="0.5" end="true" />
            </shot>
        """.trimIndent()

        val report = TransitionVarietyChecker.check(vpml, AiTone.WARM_CONFIDENT)
        assertTrue(
            "Expected R3 violation, got ${report.violations}",
            report.violations.any { it.rule == TransitionRuleId.R3_SIGNATURE_CAP },
        )

        val rewritten = TransitionVarietyChecker.rewrite(vpml, AiTone.WARM_CONFIDENT)
        assertTrue(
            "Expected passing rewrite, got ${rewritten.finalReport.violations}",
            rewritten.finalReport.isPassing,
        )
        assertTrue(rewritten.finalReport.counts.signatureCount <= rewritten.finalReport.budget.signatureMax)
        assertSpokenPreserved(vpml, rewritten.rewrittenVpml)
    }

    @Test
    fun r4_detectsAndFixesExcessGestureTransitions() {
        val vpml = """
            ---
            title: R4 Test
            camera: front
            ---
            <shot id="1" title="Hook" zoom="1.0x">
              Watch what happens when every shot boundary uses a gesture gag.
              <look-off role="exit" dir="left" />
            </shot>
            <shot id="2" title="Step 1" zoom="1.3x">
              <look-off role="entry" dir="left" />
              First you nod on the cut to push into the next sentence.
              <nod-cut />
            </shot>
            <shot id="3" title="Step 2" zoom="1.5x">
              Next you turn back to camera with another dramatic gesture.
              <turn-to-cam />
            </shot>
            <shot id="4" title="Step 3" zoom="1.0x">
              Then you step into frame again even though nothing changed.
              <step-in />
            </shot>
            <shot id="5" title="Wrap" zoom="1.3x">
              Viewers start counting your gestures instead of listening to you.
              <hold sec="0.5" end="true" />
            </shot>
        """.trimIndent()

        val report = TransitionVarietyChecker.check(vpml, AiTone.WARM_CONFIDENT)
        assertTrue(
            "Expected R4 violation, got ${report.violations}",
            report.violations.any { it.rule == TransitionRuleId.R4_GESTURE_CAP },
        )

        val rewritten = TransitionVarietyChecker.rewrite(vpml, AiTone.WARM_CONFIDENT)
        assertTrue(
            "Expected passing rewrite, got ${rewritten.finalReport.violations}",
            rewritten.finalReport.isPassing,
        )
        assertTrue(
            rewritten.finalReport.counts.gestureCount + rewritten.finalReport.counts.signatureCount <=
                rewritten.finalReport.budget.gestureAndSignatureMax,
        )
        assertSpokenPreserved(vpml, rewritten.rewrittenVpml)
    }

    @Test
    fun r5AndR6_detectsLowDiversityAndLowPlainFloor() {
        val vpml = """
            ---
            title: R5 R6 Test
            camera: front
            ---
            <shot id="1" title="Beat 1" zoom="1.0x">
              First point about setting your phone at eye level before filming.
              <punch-in />
            </shot>
            <shot id="2" title="Beat 2" zoom="1.3x">
              Second point about locking focus and exposure with a long press.
              <pull-back />
            </shot>
            <shot id="3" title="Beat 3" zoom="1.5x">
              Third point about wiping your front camera lens with a cloth.
              <punch-in />
            </shot>
            <shot id="4" title="Beat 4" zoom="1.0x">
              Fourth point about leaving a quiet beat after your last word.
              <pull-back />
            </shot>
            <shot id="5" title="Beat 5" zoom="1.3x">
              Fifth point about recording near a bright soft window.
              <punch-in />
            </shot>
            <shot id="6" title="Beat 6" zoom="1.5x">
              Sixth point about monitoring your audio peaks before starting.
              <pull-back />
            </shot>
            <shot id="7" title="Wrap" zoom="1.0x">
              Those six habits instantly make solo shoots feel effortless.
              <hold sec="0.5" end="true" />
            </shot>
        """.trimIndent()

        val report = TransitionVarietyChecker.check(vpml, AiTone.WARM_CONFIDENT)
        assertTrue(
            "Expected R5 violation, got ${report.violations}",
            report.violations.any { it.rule == TransitionRuleId.R5_SHARE_AND_DIVERSITY },
        )
        assertTrue(
            "Expected R6 violation, got ${report.violations}",
            report.violations.any { it.rule == TransitionRuleId.R6_PLAIN_FLOOR },
        )
        assertTrue(
            "Expected R7 repeated pattern violation, got ${report.violations}",
            report.violations.any { it.rule == TransitionRuleId.R7_NO_REPEATED_PATTERN },
        )

        val rewritten = TransitionVarietyChecker.rewrite(vpml, AiTone.WARM_CONFIDENT)
        assertTrue(
            "Expected passing rewrite, got ${rewritten.finalReport.violations}",
            rewritten.finalReport.isPassing,
        )
        assertTrue(rewritten.finalReport.counts.plainCount >= rewritten.finalReport.budget.plainMin)
        assertSpokenPreserved(vpml, rewritten.rewrittenVpml)
    }

    @Test
    fun r7_detectsThreeTimeRepeatedTwoStepPattern() {
        val vpml = """
            ---
            title: R7 Pattern Test
            camera: front
            ---
            <shot id="1" title="One" zoom="1.0x">
              Line one introduces the core framing idea clearly.
              <punch-in />
            </shot>
            <shot id="2" title="Two" zoom="1.3x">
              Line two continues smoothly on a straight cut.
            </shot>
            <shot id="3" title="Three" zoom="1.5x">
              Line three punches in again right on cue.
              <punch-in />
            </shot>
            <shot id="4" title="Four" zoom="1.0x">
              Line four does another straight cut.
            </shot>
            <shot id="5" title="Five" zoom="1.3x">
              Line five repeats the exact same punch-in pattern a third time.
              <punch-in />
            </shot>
            <shot id="6" title="Six" zoom="1.5x">
              Line six finishes the alternating pattern cleanly.
            </shot>
            <shot id="7" title="Seven" zoom="1.0x">
              Line seven wraps up the clip.
              <hold sec="0.5" end="true" />
            </shot>
        """.trimIndent()

        val report = TransitionVarietyChecker.check(vpml, AiTone.WARM_CONFIDENT)
        assertTrue(
            "Expected R7 violation, got ${report.violations}",
            report.violations.any { it.rule == TransitionRuleId.R7_NO_REPEATED_PATTERN },
        )

        val rewritten = TransitionVarietyChecker.rewrite(vpml, AiTone.WARM_CONFIDENT)
        assertTrue(
            "Expected passing rewrite, got ${rewritten.finalReport.violations}",
            rewritten.finalReport.isPassing,
        )
        assertSpokenPreserved(vpml, rewritten.rewrittenVpml)
    }

    @Test
    fun r8_detectsSameAngleJumpCutAndZoomPingPong() {
        val vpml = """
            ---
            title: R8 Zoom Test
            camera: front
            ---
            <shot id="1" title="Shot 1" zoom="1.0x">
              First shot starts at one-x framing.
            </shot>
            <shot id="2" title="Shot 2" zoom="1.0x">
              Second shot stays at one-x with no angle change — unplanned jump cut!
            </shot>
            <shot id="3" title="Shot 3" zoom="1.5x">
              Third shot jumps to one-point-five-x.
            </shot>
            <shot id="4" title="Shot 4" zoom="1.0x">
              Fourth shot bounces right back to one-x.
            </shot>
            <shot id="5" title="Shot 5" zoom="1.5x">
              Fifth shot bounces to one-point-five-x again.
            </shot>
            <shot id="6" title="Shot 6" zoom="1.0x">
              Sixth shot bounces to one-x again — five-shot ping-pong!
              <hold sec="0.5" end="true" />
            </shot>
        """.trimIndent()

        val report = TransitionVarietyChecker.check(vpml, AiTone.WARM_CONFIDENT)
        val r8Violations = report.violations.filter { it.rule == TransitionRuleId.R8_ZOOM_SANITY }
        assertTrue("Expected at least 2 R8 violations (jump cut + ping-pong), got $r8Violations", r8Violations.size >= 2)

        val rewritten = TransitionVarietyChecker.rewrite(vpml, AiTone.WARM_CONFIDENT)
        assertTrue(
            "Expected passing rewrite, got ${rewritten.finalReport.violations}",
            rewritten.finalReport.isPassing,
        )
        assertSpokenPreserved(vpml, rewritten.rewrittenVpml)
    }

    @Test
    fun r9_detectsAndDowngradesUnmotivatedGesture() {
        val vpml = """
            ---
            title: R9 Motivation Test
            camera: front
            ---
            <shot id="1" title="Setup" zoom="1.0x">
              Lighting makes a huge difference to every solo phone recording you film at home.
            </shot>
            <shot id="2" title="Lighting" zoom="1.3x">
              Facing a bright window gives you soft even light across both sides of your face.
              <nod-cut />
            </shot>
            <shot id="3" title="Lighting" zoom="1.5x">
              Staying about an arm's length from the window keeps the shadows smooth and natural.
            </shot>
            <shot id="4" title="Wrap" zoom="1.0x">
              Try standing near a window on your next video and compare the footage right away.
              <hold sec="0.5" end="true" />
            </shot>
        """.trimIndent()

        val report = TransitionVarietyChecker.check(vpml, AiTone.ENERGETIC_SHORT)
        assertTrue(
            "Expected R9 unmotivated gesture violation, got ${report.violations}",
            report.violations.any { it.rule == TransitionRuleId.R9_MOTIVATION },
        )

        val rewritten = TransitionVarietyChecker.rewrite(vpml, AiTone.ENERGETIC_SHORT)
        assertTrue(
            "Expected passing rewrite, got ${rewritten.finalReport.violations}",
            rewritten.finalReport.isPassing,
        )
        assertSpokenPreserved(vpml, rewritten.rewrittenVpml)
    }

    @Test
    fun r10_detectsAndFixesExitEnterScreenDirectionMismatch() {
        val vpml = """
            ---
            title: R10 Screen Direction Test
            camera: front
            ---
            <shot id="1" title="Hook" zoom="1.0x">
              Wait until you see what happens when we move across the studio!
            </shot>
            <shot id="2" title="Setup" zoom="1.3x">
              First, keep your camera locked on a tripod so the background stays steady.
            </shot>
            <shot id="3" title="Location Change" zoom="1.5x">
              Now let's step over to the desk setup for the reveal!
              <exit-enter role="exit" dir="right" />
            </shot>
            <shot id="4" title="The Reveal" zoom="1.0x">
              <exit-enter role="entry" dir="right" />
              Here is the clean overhead angle that makes your product demos pop.
              <hold sec="0.5" end="true" />
            </shot>
        """.trimIndent()

        val report = TransitionVarietyChecker.check(vpml, AiTone.ENERGETIC_SHORT)
        assertTrue(
            "Expected R10 screen direction violation, got ${report.violations}",
            report.violations.any { it.rule == TransitionRuleId.R10_SCREEN_DIRECTION },
        )

        val rewritten = TransitionVarietyChecker.rewrite(vpml, AiTone.ENERGETIC_SHORT)
        assertTrue(
            "Expected passing rewrite, got ${rewritten.finalReport.violations}",
            rewritten.finalReport.isPassing,
        )
        // If exit-enter survived, entry must be flipped to left
        if (rewritten.rewrittenVpml.contains("""<exit-enter role="exit" dir="right"""")) {
            assertTrue(
                "Expected entry dir to be flipped to left:\n${rewritten.rewrittenVpml}",
                rewritten.rewrittenVpml.contains("""<exit-enter role="entry" dir="left""""),
            )
        }
        assertSpokenPreserved(vpml, rewritten.rewrittenVpml)
    }

    // -------------------------------------------------------------------------
    // Regression test: Andy's real-world 7-shot repeated walk-off gag script
    // -------------------------------------------------------------------------

    @Test
    fun regression_threeTipsRepeatedWalkOffGag_isFlaggedAndRewrittenCleanly() {
        val repeatedGagScript = """
            ---
            title: 3 Tips for Better Phone Video
            camera: front
            ---
            <shot id="1" title="Hook" zoom="1.0x">
              Want your phone videos to look like a real studio shoot without buying expensive gear?
              <look-off role="exit" dir="right" />
              <exit-enter role="exit" dir="right" />
            </shot>
            <shot id="2" title="Tip 1 - Window Light" zoom="1.0x">
              <exit-enter role="entry" dir="left" />
              Tip one: always face a bright window instead of standing under harsh ceiling bulbs.
              <look-off role="exit" dir="right" />
              <exit-enter role="exit" dir="right" />
            </shot>
            <shot id="3" title="Tip 1 - Detail" zoom="1.0x">
              <exit-enter role="entry" dir="left" />
              Soft natural light from the front smooths out shadows and makes skin tones look balanced.
              <look-off role="exit" dir="right" />
              <exit-enter role="exit" dir="right" />
            </shot>
            <shot id="4" title="Tip 2 - Exposure Lock" zoom="1.0x">
              <exit-enter role="entry" dir="left" />
              Tip two: tap and hold on your face to lock exposure before you hit record.
              <look-off role="exit" dir="right" />
              <exit-enter role="exit" dir="right" />
            </shot>
            <shot id="5" title="Tip 2 - Detail" zoom="1.0x">
              <exit-enter role="entry" dir="left" />
              That stops the brightness from flickering every time you move your hands while talking.
              <look-off role="exit" dir="right" />
              <exit-enter role="exit" dir="right" />
            </shot>
            <shot id="6" title="Tip 3 - Eye Level" zoom="1.0x">
              <exit-enter role="entry" dir="left" />
              Tip three: raise your phone to eye level so you speak straight into the lens.
              <look-off role="exit" dir="right" />
              <exit-enter role="exit" dir="right" />
            </shot>
            <shot id="7" title="Wrap" zoom="1.0x">
              <exit-enter role="entry" dir="left" />
              Try all three on your very next take and watch the difference immediately.
              <hold sec="0.6" end="true" />
            </shot>
        """.trimIndent()

        val initial = TransitionVarietyChecker.check(repeatedGagScript, AiTone.WARM_CONFIDENT)
        assertFalse("Repeated walk-off gag must fail checker", initial.isPassing)
        val rules = initial.violations.map { it.rule }.toSet()
        assertTrue("Expected R1, got $rules", TransitionRuleId.R1_NO_BACK_TO_BACK in rules)
        assertTrue("Expected R2, got $rules", TransitionRuleId.R2_NO_REPEAT_DIRECTION in rules)
        assertTrue("Expected R3, got $rules", TransitionRuleId.R3_SIGNATURE_CAP in rules)
        assertTrue("Expected R4, got $rules", TransitionRuleId.R4_GESTURE_CAP in rules)
        assertTrue("Expected R6, got $rules", TransitionRuleId.R6_PLAIN_FLOOR in rules)
        assertTrue("Expected R8, got $rules", TransitionRuleId.R8_ZOOM_SANITY in rules)

        val rewrite = TransitionVarietyChecker.rewrite(repeatedGagScript, AiTone.WARM_CONFIDENT)
        assertTrue("Expected rewrite to modify script", rewrite.wasModified)
        assertTrue(
            "Expected rewritten script to pass all rules, got ${rewrite.finalReport.violations}\n${rewrite.rewrittenVpml}",
            rewrite.finalReport.isPassing,
        )
        assertTrue(
            "Signature count must be <= 1, was ${rewrite.finalReport.counts.signatureCount}",
            rewrite.finalReport.counts.signatureCount <= 1,
        )
        assertTrue(
            "Plain cuts must meet floor >= 3, was ${rewrite.finalReport.counts.plainCount}",
            rewrite.finalReport.counts.plainCount >= 3,
        )
        assertSpokenPreserved(repeatedGagScript, rewrite.rewrittenVpml)
    }

    // -------------------------------------------------------------------------
    // Offline VPML Director zero-violation guarantee across all tones & lengths
    // -------------------------------------------------------------------------

    @Test
    fun offlineDirector_producesZeroViolationsAcrossAllTonesAndShotCounts() {
        val bulletPool = listOf(
            "Face a bright window so your skin tones stay soft and natural",
            "Tap and hold on your face to lock exposure before hitting record",
            "Raise the lens to eye level instead of filming from your desk",
            "Keep every beat under four seconds so your edit feels crisp",
            "Leave a half-second breath at the end of each shot for clean cuts",
            "Wipe your camera lens with a microfibre cloth before every shoot",
            "Place your microphone an arm's length away pointing at your chest",
            "Step two feet off the back wall to add instant depth to the frame",
            "Use a simple three-point outline so you never lose your thread",
            "Review your first take quickly to check headroom and background clutter",
        )

        for (tone in AiTone.entries) {
            for (pointCount in 2..10) {
                val notes = bulletPool.take(pointCount).joinToString("\n") { "- $it" }
                val durationSec = (pointCount + 2) * 8
                val req = AiScriptRequest(
                    action = AiScriptAction.GENERATE_FROM_IDEA,
                    topicOrTitle = "Solo Creator Checklist ($tone / $pointCount pts)",
                    notesOrScript = notes,
                    targetDurationSec = durationSec,
                    tone = tone,
                )
                val result = OfflineVpmlDirector.run(req)
                val check = TransitionVarietyChecker.check(result.vpmlScript, tone = tone)
                assertTrue(
                    "OfflineDirector violated variety rules for tone=$tone, points=$pointCount: ${check.violations}\n${result.vpmlScript}",
                    check.isPassing,
                )
            }
        }

        // Also test autoDirectIntoShots across all tones
        val draftParagraph = bulletPool.joinToString(". ") + "."
        for (tone in AiTone.entries) {
            val vpml = OfflineVpmlDirector.autoDirectIntoShots(
                title = "Auto Direct $tone",
                rawScript = draftParagraph,
                tone = tone,
                targetWpm = 140,
                targetSecondsPerCut = 4.0f,
            )
            val check = TransitionVarietyChecker.check(vpml, tone = tone)
            assertTrue(
                "OfflineDirector.autoDirectIntoShots violated rules for tone=$tone: ${check.violations}\n$vpml",
                check.isPassing,
            )
        }
    }

    // -------------------------------------------------------------------------
    // Property test: 1,000 randomized scripts always rewrite to 0 violations
    // -------------------------------------------------------------------------

    @Test
    fun propertyTest_1000RandomScripts_alwaysRewriteToPassingAndPreserveDialogue() {
        val rng = Random(20261204L)
        val allNonPlainTags = listOf(
            "punch-in", "pull-back", "angle-30", "high-low", "zoom",
            "look-off", "look-down-up", "turn-to-cam", "nod-cut", "step-in", "prop-cut",
            "exit-enter", "whip-pan", "hand-wipe", "tilt-up", "sit-stand",
        )
        val pairedTags = setOf("look-off", "exit-enter", "angle-30")
        val directionalTags = setOf("look-off", "exit-enter", "whip-pan", "angle-30")
        val zooms = listOf("1.0x", "1.3x", "1.5x")
        val tones = AiTone.entries
        val sampleLines = listOf(
            "Here is the first thing every creator gets wrong on day one.",
            "Have you ever wondered why your edits still feel slightly stiff?",
            "Step two is locking your exposure before you speak a single word.",
            "Now watch what happens when you shift framing on the punchline!",
            "Plain cuts keep the viewer locked onto your story instead of gimmicks.",
            "Save the big visual gag for the one moment that actually earns it.",
            "Next up we move to the desk setup for a quick lighting reveal.",
            "Finally leave a calm breath at the end so every cut lands cleanly.",
        )

        for (trial in 1..1000) {
            val shotCount = 2 + rng.nextInt(13) // 2..14 shots
            val tone = tones[rng.nextInt(tones.size)]
            val titles = List(shotCount) { idx ->
                when {
                    idx == 0 -> "Hook"
                    idx == shotCount - 1 -> "Wrap"
                    rng.nextBoolean() -> "Tip ${idx}"
                    else -> "Body"
                }
            }

            // Pick a random boundary transition for each boundary
            val boundaryTags = List(shotCount - 1) {
                when (rng.nextInt(10)) {
                    0, 1 -> "cut"
                    2 -> "hold"
                    else -> allNonPlainTags[rng.nextInt(allNonPlainTags.size)]
                }
            }
            val boundaryDirs = List(shotCount - 1) { bIdx ->
                if (boundaryTags[bIdx] in directionalTags) {
                    if (rng.nextBoolean()) "left" else "right"
                } else {
                    null
                }
            }

            val vpml = buildString {
                appendLine("---")
                appendLine("title: Random Script $trial")
                appendLine("camera: front")
                appendLine("---")
                for (i in 0 until shotCount) {
                    val zoom = zooms[rng.nextInt(zooms.size)]
                    appendLine("""<shot id="${i + 1}" title="${titles[i]}" zoom="$zoom">""")
                    if (i > 0) {
                        val inTag = boundaryTags[i - 1]
                        if (inTag in pairedTags) {
                            // Deliberately inject occasional R10 mismatches too
                            val entryDir = if (inTag == "exit-enter" && rng.nextBoolean()) {
                                boundaryDirs[i - 1]
                            } else {
                                boundaryDirs[i - 1]?.let { TransitionVarietyChecker.oppositeDirection(it) }
                            }
                            val dirAttr = entryDir?.let { """ dir="$it"""" }.orEmpty()
                            appendLine("""  <$inTag role="entry"$dirAttr />""")
                        }
                    }
                    if (rng.nextInt(3) == 0) {
                        appendLine("""  <dir when="start" tone="${tone.directionTone}">Natural delivery</dir>""")
                    }
                    appendLine("  ${sampleLines[(trial + i) % sampleLines.size]} (shot ${i + 1})")
                    if (i < shotCount - 1) {
                        val outTag = boundaryTags[i]
                        val outDir = boundaryDirs[i]
                        when {
                            outTag == "cut" -> Unit
                            outTag == "hold" -> appendLine("""  <hold sec="0.4" end="true" />""")
                            outTag in pairedTags -> {
                                val dirAttr = outDir?.let { """ dir="$it"""" }.orEmpty()
                                appendLine("""  <$outTag role="exit"$dirAttr />""")
                            }
                            outDir != null -> appendLine("""  <$outTag dir="$outDir" />""")
                            else -> appendLine("""  <$outTag />""")
                        }
                    } else {
                        appendLine("""  <hold sec="0.5" end="true" />""")
                    }
                    appendLine("</shot>")
                }
            }.trimEnd()

            val rewritten = TransitionVarietyChecker.rewrite(vpml, tone = tone)
            assertTrue(
                "Trial #$trial (shots=$shotCount, tone=$tone) failed after rewrite: " +
                    "${rewritten.finalReport.violations}\n--- REWRITTEN ---\n${rewritten.rewrittenVpml}",
                rewritten.finalReport.isPassing,
            )
            assertSpokenPreserved(vpml, rewritten.rewrittenVpml, context = "Trial #$trial")
        }
    }

    // -------------------------------------------------------------------------
    // Direction-aware ScriptMarkupParser cue labels (R10 teleprompter/Wear parity)
    // -------------------------------------------------------------------------

    @Test
    fun scriptMarkupParser_rendersDirectionAwareExitEnterAndLookOffCues() {
        val vpml = """
            ---
            title: Direction Cues
            camera: front
            ---
            <shot id="1" title="Exit Left" zoom="1.0x">
              First line walking off to the left.
              <exit-enter role="exit" dir="left" />
            </shot>
            <shot id="2" title="Enter Right" zoom="1.3x">
              <exit-enter role="entry" dir="right" />
              Second line entering from the right.
              <look-off role="exit" dir="right" />
            </shot>
            <shot id="3" title="Look Back" zoom="1.5x">
              <look-off role="entry" dir="right" />
              Third line back to camera.
              <hold sec="0.5" end="true" />
            </shot>
        """.trimIndent()

        val shots = ScriptMarkupParser.parseMultiShot(vpml)
        assertEquals(3, shots.size)

        val shot1Ends = shots[0].parsedScript.endDirections.joinToString(" ").lowercase()
        assertTrue("Expected 'left' in exit cue, got: $shot1Ends", shot1Ends.contains("left"))
        assertFalse("Did not expect hardcoded 'right' in exit-left cue, got: $shot1Ends", shot1Ends.contains("right"))

        val shot2Starts = shots[1].parsedScript.startDirections.joinToString(" ").lowercase()
        assertTrue("Expected 'right' in entry cue, got: $shot2Starts", shot2Starts.contains("right"))
        assertFalse("Did not expect hardcoded 'left' in enter-right cue, got: $shot2Starts", shot2Starts.contains("left"))

        val shot2Ends = shots[1].parsedScript.endDirections.joinToString(" ").lowercase()
        assertTrue("Expected 'right' in look-off exit cue, got: $shot2Ends", shot2Ends.contains("right"))
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private fun assertSpokenPreserved(
        originalVpml: String,
        rewrittenVpml: String,
        context: String = "",
    ) {
        val before = ScriptMarkupParser.parseMultiShot(originalVpml)
        val after = ScriptMarkupParser.parseMultiShot(rewrittenVpml)
        assertEquals("$context Shot count changed", before.size, after.size)
        for (i in before.indices) {
            val expectedSpoken = before[i].parsedScript.spokenScript.replace(Regex("\\s+"), " ").trim()
            val actualSpoken = after[i].parsedScript.spokenScript.replace(Regex("\\s+"), " ").trim()
            assertEquals("$context Spoken dialogue changed on shot ${i + 1}", expectedSpoken, actualSpoken)
        }
    }
}
