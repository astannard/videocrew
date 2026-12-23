package com.uppergrades.videoprodpro.domain

import com.google.common.truth.Truth.assertThat
import com.uppergrades.videoprodpro.billing.ProTrialPolicy
import org.junit.Test

class HookTitleOverlayTest {

    @Test
    fun `default config uses warm off-white, subtle 3D style, upper position, and starts disabled`() {
        val config = HookTitleConfig()

        assertThat(config.enabled).isFalse()
        assertThat(config.isActive).isFalse()
        assertThat(config.textColorArgb).isEqualTo(HookTitleConfig.DEFAULT_OFF_WHITE_ARGB)
        assertThat(HookTitleConfig.colorNameFor(config.textColorArgb)).isEqualTo("Off-White")
        assertThat(config.style).isEqualTo(HookTitleStyle.SUBTLE_3D)
        assertThat(config.position).isEqualTo(HookTitlePosition.UPPER)
        assertThat(config.durationMs).isEqualTo(3_000L)
    }

    @Test
    fun `isActive requires both enabled flag and non-blank text`() {
        assertThat(HookTitleConfig(enabled = true, text = "   ").isActive).isFalse()
        assertThat(HookTitleConfig(enabled = false, text = "STOP DOING THIS").isActive).isFalse()
        assertThat(HookTitleConfig(enabled = true, text = "  STOP DOING THIS  ").isActive).isTrue()
        assertThat(HookTitleConfig(enabled = true, text = "  STOP DOING THIS  ").trimmedText)
            .isEqualTo("STOP DOING THIS")
    }

    @Test
    fun `luminance detection distinguishes light colors from dark charcoal`() {
        assertThat(HookTitleConfig.isDarkColor(HookTitleConfig.DEFAULT_OFF_WHITE_ARGB)).isFalse()
        assertThat(HookTitleConfig.isDarkColor(0xFFFFFFFFL)).isFalse()
        assertThat(HookTitleConfig.isDarkColor(0xFFFFD166L)).isFalse()
        assertThat(HookTitleConfig.isDarkColor(0xFF14171DL)).isTrue()
    }

    @Test
    fun `3D Block cinema style, Top position, 8s duration, and Cool Silver swatch resolve cleanly`() {
        assertThat(HookTitleStyle.fromKey("CINEMA_3D")).isEqualTo(HookTitleStyle.CINEMA_3D)
        assertThat(HookTitleStyle.fromKey("unknown")).isEqualTo(HookTitleStyle.CINEMA_3D)
        assertThat(HookTitleConfig.colorNameFor(0xFFD4DBE4L)).isEqualTo("Cool Silver")
        assertThat(HookTitlePosition.fromKey("TOP")).isEqualTo(HookTitlePosition.TOP)
        assertThat(HookTitlePosition.TOP.ndcAnchorY).isGreaterThan(HookTitlePosition.UPPER.ndcAnchorY)
        assertThat(HookTitleConfig.DURATION_PRESETS_MS).contains(8_000L)

        // Animator stays visible through the full 8-second walk-in reveal window
        val midWalkIn = HookTitleAnimator.evaluate(
            presentationTimeMs = 7_000L,
            startTimeMs = 0L,
            durationMs = 8_000L,
        )
        assertThat(midWalkIn.visible).isTrue()
        assertThat(midWalkIn.alpha).isEqualTo(1f)
    }

    @Test
    fun `animator hides title before startTimeMs and after end, and ramps smoothly in and out`() {
        val startMs = 2_000L // e.g., after a 2s branded intro
        val durationMs = 3_000L

        assertThat(HookTitleAnimator.evaluate(1_999L, startMs, durationMs).visible).isFalse()

        val enterMid = HookTitleAnimator.evaluate(startMs + 150L, startMs, durationMs)
        assertThat(enterMid.visible).isTrue()
        assertThat(enterMid.alpha).isGreaterThan(0f)
        assertThat(enterMid.alpha).isLessThan(1f)
        assertThat(enterMid.scale).isLessThan(1f)

        val holdMid = HookTitleAnimator.evaluate(startMs + 1_500L, startMs, durationMs)
        assertThat(holdMid.visible).isTrue()
        assertThat(holdMid.alpha).isEqualTo(1f)
        assertThat(holdMid.scale).isAtLeast(1f)

        val exitNearEnd = HookTitleAnimator.evaluate(startMs + durationMs - 100L, startMs, durationMs)
        assertThat(exitNearEnd.visible).isTrue()
        assertThat(exitNearEnd.alpha).isLessThan(0.5f)

        assertThat(HookTitleAnimator.evaluate(startMs + durationMs + 1L, startMs, durationMs).visible).isFalse()
    }

    @Test
    fun `ProTrialPolicy gates Opening Hook Title behind VideoCrew Pro`() {
        val freeCut = ProTrialPolicy.evaluateAssemblyProPolish(
            matchColorAcrossShots = false,
            includedShotCount = 1,
            skinRednessReduction = 0f,
            warmth = 0f,
            matchAudioLoudness = false,
            windFilterEnabled = false,
            hasMusic = false,
            burnCaptions = false,
            hasIntro = false,
            hasOutro = false,
            hasHookTitle = false,
        )
        assertThat(freeCut.hasProPolish).isFalse()

        val withHookTitle = ProTrialPolicy.evaluateAssemblyProPolish(
            matchColorAcrossShots = false,
            includedShotCount = 1,
            skinRednessReduction = 0f,
            warmth = 0f,
            matchAudioLoudness = false,
            windFilterEnabled = false,
            hasMusic = false,
            burnCaptions = false,
            hasIntro = false,
            hasOutro = false,
            hasHookTitle = true,
        )
        assertThat(withHookTitle.hasProPolish).isTrue()
        assertThat(withHookTitle.enabledFeatures).contains("Opening Hook Title (3D)")
    }

    @Test
    fun `SavedAssemblySettings serializes and deserializes per-video hook title and trim settings`() {
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        val original = com.uppergrades.videoprodpro.data.SavedAssemblySettings(
            autoCropSilence = false,
            cutTightnessKey = "TIGHT",
            skinRednessReduction = 0.25f,
            warmth = 0.15f,
            matchColorAcrossShots = false,
            selectedIntroId = "intro-1",
            selectedOutroId = "outro-2",
            selectedMusicId = "music-3",
            musicVolume = 0.35f,
            matchAudioLoudness = true,
            windFilterEnabled = true,
            burnCaptions = true,
            hookTitleEnabled = true,
            hookTitleText = "HARVARD UNIVERSITY",
            hookTitleColorArgb = 0xFFD4DBE4L,
            hookTitleStyleKey = HookTitleStyle.CINEMA_3D.key,
            hookTitlePositionKey = HookTitlePosition.TOP.key,
            hookTitleDurationMs = 8_000L,
            hookTitleFontSizeScale = 2.0f,
            hookTitleBehindPerson = true,
            hookTitleCastSubjectShadow = false,
            hookTitleEntranceTransitionKey = HookTitleEntranceTransition.WALL_SNAP.key,
            hookTitleExitTransitionKey = HookTitleExitTransition.UNSTICK_DROP.key,
            hookTitleDropMotionBlur = false,
            hookTitleMatchRoomLighting = false,
            excludedSceneIds = listOf("s2"),
            customTrimsByTakeId = mapOf(
                "take-1" to com.uppergrades.videoprodpro.data.SavedShotTrim(1_200L, 9_500L),
            ),
        )
        val encoded = json.encodeToString(
            com.uppergrades.videoprodpro.data.SavedAssemblySettings.serializer(),
            original,
        )
        val decoded = json.decodeFromString(
            com.uppergrades.videoprodpro.data.SavedAssemblySettings.serializer(),
            encoded,
        )
        assertThat(decoded).isEqualTo(original)
    }

    @Test
    fun `exit transition defaults to Soft Fade and round-trips Peel and Drop key`() {
        assertThat(HookTitleConfig().exitTransition).isEqualTo(HookTitleExitTransition.FADE)
        assertThat(HookTitleConfig().entranceTransition).isEqualTo(HookTitleEntranceTransition.SOFT_FADE)
        assertThat(HookTitleConfig().dropMotionBlur).isTrue()
        assertThat(HookTitleConfig().castSubjectShadow).isTrue()
        assertThat(HookTitleConfig().matchRoomLighting).isTrue()
        assertThat(HookTitleEntranceTransition.fromKey(null)).isEqualTo(HookTitleEntranceTransition.SOFT_FADE)
        assertThat(HookTitleEntranceTransition.fromKey("WALL_SNAP")).isEqualTo(HookTitleEntranceTransition.WALL_SNAP)
        assertThat(HookTitleEntranceTransition.fromKey("WORD_POP")).isEqualTo(HookTitleEntranceTransition.WORD_POP)
        assertThat(HookTitleExitTransition.fromKey(null)).isEqualTo(HookTitleExitTransition.FADE)
        assertThat(HookTitleExitTransition.fromKey("unknown")).isEqualTo(HookTitleExitTransition.FADE)
        assertThat(HookTitleExitTransition.fromKey("UNSTICK_DROP"))
            .isEqualTo(HookTitleExitTransition.UNSTICK_DROP)
    }

    @Test
    fun `Gigantic size preset reaches 2x Chunky scale and Quick Looks preserve text`() {
        val chunky = HookTitleConfig.SIZE_PRESETS.first { it.label == "Chunky" }
        val gigantic = HookTitleConfig.SIZE_PRESETS.first { it.label == "Gigantic" }
        assertThat(gigantic.scale).isWithin(0.001f).of(chunky.scale * 2f)
        assertThat(HookTitleConfig.MAX_FONT_SIZE_SCALE).isAtLeast(gigantic.scale)

        val base = HookTitleConfig(enabled = true, text = "STOP DOING THIS")
        val applied = HookTitleLookPreset.GIGANTIC_POSTER.applyTo(base)
        assertThat(applied.enabled).isTrue()
        assertThat(applied.text).isEqualTo("STOP DOING THIS")
        assertThat(applied.fontSizeScale).isWithin(0.001f).of(4.0f)
        assertThat(applied.placeBehindPerson).isTrue()
        assertThat(applied.castSubjectShadow).isTrue()
        assertThat(HookTitleLookPreset.GIGANTIC_POSTER.matches(applied)).isTrue()
        assertThat(HookTitleLookPreset.CLEAN_EDITORIAL.matches(applied)).isFalse()
    }

    @Test
    fun `RoomLightingAnalyzer detects top-left warm lamp direction, bounce tint, black floor, and backlight wrap`() {
        val w = 96
        val h = 128
        val pixels = IntArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                // Warm bright lamp in upper-left quadrant, warm beige wall in upper half, deep charcoal shadows below
                val px = when {
                    x < 28 && y < 34 -> packRgb(255, 224, 170) // warm bright tungsten lamp
                    y < 76 -> packRgb(138, 118, 96) // warm indoor wall bounce
                    x > 64 && y > 96 -> packRgb(24, 22, 26) // realistic lifted camera dark shadow
                    else -> packRgb(74, 68, 64)
                }
                pixels[y * w + x] = px
            }
        }

        val profile = RoomLightingAnalyzer.analyzeRgbPixels(pixels, w, h)
        assertThat(profile).isNotNull()
        profile!!

        // Key light should point toward top-left (negative X, negative Y)
        assertThat(profile.keyLightX).isLessThan(-0.25f)
        assertThat(profile.keyLightY).isLessThan(-0.25f)
        assertThat(profile.keyLightStrength).isGreaterThan(0.5f)

        // Key highlight tint should be warm (red channel clearly higher than blue)
        val keyR = (profile.keyTintArgb ushr 16) and 0xFF
        val keyB = profile.keyTintArgb and 0xFF
        assertThat(keyR).isGreaterThan(keyB + 40)

        // Ambient bounce should preserve warm wall tint
        val bounceR = (profile.ambientBounceArgb ushr 16) and 0xFF
        val bounceB = profile.ambientBounceArgb and 0xFF
        assertThat(bounceR).isGreaterThan(bounceB + 15)

        // Shadow floor should be lifted above pure #000000 yet clamped to dark shadow range
        val shadowR = (profile.shadowFloorArgb ushr 16) and 0xFF
        assertThat(shadowR).isAtLeast(12)
        assertThat(shadowR).isAtMost(54)

        // Bright lamp in upper-left should trigger backlight light-wrap positioned on the left
        assertThat(profile.backlightWrapStrength).isGreaterThan(0.3f)
        assertThat(profile.backlightWrapXNorm).isLessThan(0.35f)
        assertThat(profile.backlightWrapYNorm).isLessThan(0.35f)

        // Dim indoor room should gently dial back peak highlight exposure below 1.0
        assertThat(profile.exposureScale).isLessThan(0.98f)
        assertThat(profile.exposureScale).isAtLeast(0.87f)
    }

    @Test
    fun `RoomLightingAnalyzer detects cool right-side daylight window and suppresses wrap when no hot lamp`() {
        val w = 96
        val h = 128
        val pixels = IntArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val noise = if (((x * 17 + y * 31) and 1) == 0) 4 else -4
                val px = if (x > 64 && y < 60) {
                    packRgb(150 + noise, 175 + noise, 205 + noise) // cool daylight window (below 0.85 bloom cutoff)
                } else {
                    packRgb(64 + noise, 70 + noise, 78 + noise)
                }
                pixels[y * w + x] = px
            }
        }

        val profile = RoomLightingAnalyzer.analyzeRgbPixels(pixels, w, h)
        assertThat(profile).isNotNull()
        profile!!

        assertThat(profile.keyLightX).isGreaterThan(0.25f)
        assertThat(profile.keyLightY).isLessThan(0f)
        val keyR = (profile.keyTintArgb ushr 16) and 0xFF
        val keyB = profile.keyTintArgb and 0xFF
        assertThat(keyB).isGreaterThan(keyR + 30)
        assertThat(profile.backlightWrapStrength).isEqualTo(0f)
        assertThat(profile.sensorGrainAmount).isGreaterThan(0.01f)
    }

    private fun packRgb(r: Int, g: Int, b: Int): Int =
        (0xFF shl 24) or ((r.coerceIn(0, 255)) shl 16) or ((g.coerceIn(0, 255)) shl 8) or b.coerceIn(0, 255)

    @Test
    fun `Peel and Drop physics staggers letters deterministically, tips forward, and clears bottom of frame`() {
        val scheduleA = HookTitleDropPhysics.buildSchedule("THE HOOK", glyphCount = 7)
        val scheduleB = HookTitleDropPhysics.buildSchedule("THE HOOK", glyphCount = 7)
        assertThat(scheduleA).isEqualTo(scheduleB)
        assertThat(scheduleA).hasSize(7)

        // First letter detaches immediately at 0.0, others stagger across the exit window
        assertThat(scheduleA.minOf { it.startFraction }).isEqualTo(0f)
        assertThat(scheduleA.map { it.startFraction }.distinct().size).isGreaterThan(4)

        // Every letter starts completely still at exitProgress = 0, tips forward during peel,
        // accelerates off-screen past y = 1.20 by exitProgress = 1.0, and lights its exposed top slab
        val startY = 0.18f // TOP position
        for (timing in scheduleA) {
            val rest = HookTitleDropPhysics.evaluateGlyph(timing, exitProgress = 0f, startYNorm = startY)
            assertThat(rest.visible).isTrue()
            assertThat(rest.detached).isFalse()
            assertThat(rest.offsetYNorm).isEqualTo(0f)
            assertThat(rest.pitchXDeg).isEqualTo(0f)

            val peelMid = HookTitleDropPhysics.evaluateGlyph(
                timing = timing,
                exitProgress = timing.startFraction + timing.durationFraction * 0.20f,
                startYNorm = startY,
            )
            assertThat(peelMid.detached).isTrue()
            assertThat(peelMid.pitchXDeg).isLessThan(-5f) // tips forward toward camera
            assertThat(peelMid.topLightBoost).isGreaterThan(0f)
            assertThat(peelMid.frontDarken).isGreaterThan(0f)

            val plungeEnd = HookTitleDropPhysics.evaluateGlyph(
                timing = timing,
                exitProgress = 1.0f,
                startYNorm = startY,
            )
            assertThat(startY + plungeEnd.offsetYNorm).isGreaterThan(1.20f)
            assertThat(plungeEnd.visible).isFalse()
            assertThat(plungeEnd.pitchXDeg).isLessThan(-65f)
        }
    }

    @Test
    fun `animator keeps full opacity and steady wall-mounted hold scale during Peel and Drop`() {
        val hold = HookTitleAnimator.evaluate(
            presentationTimeMs = 4_000L,
            startTimeMs = 0L,
            durationMs = 8_000L,
            exitTransition = HookTitleExitTransition.UNSTICK_DROP,
        )
        assertThat(hold.visible).isTrue()
        assertThat(hold.alpha).isEqualTo(1f)
        assertThat(hold.scale).isEqualTo(1f)
        assertThat(hold.exitProgress).isEqualTo(0f)

        val dropMid = HookTitleAnimator.evaluate(
            presentationTimeMs = 7_500L,
            startTimeMs = 0L,
            durationMs = 8_000L,
            exitTransition = HookTitleExitTransition.UNSTICK_DROP,
        )
        assertThat(dropMid.visible).isTrue()
        assertThat(dropMid.alpha).isEqualTo(1f) // never fades out during Peel & Drop
        assertThat(dropMid.exitProgress).isGreaterThan(0.5f)
        assertThat(dropMid.exitProgress).isLessThan(1.0f)
    }

    @Test
    fun `entrance physics lands WALL_SNAP and staggers WORD_POP in reading order`() {
        val schedule = HookTitleDropPhysics.buildSchedule("BIG NEWS", glyphCount = 7)
        assertThat(schedule).hasSize(7)

        // WALL_SNAP: every glyph finishes fully landed at entranceProgress = 1.0
        for (timing in schedule) {
            val end = HookTitleEntrancePhysics.evaluateGlyph(
                timing = timing,
                wordIndex = 0,
                wordCount = 2,
                entranceProgress = 1.0f,
                transition = HookTitleEntranceTransition.WALL_SNAP,
            )
            assertThat(end.visible).isTrue()
            assertThat(end.landed).isTrue()
            assertThat(end.alpha).isEqualTo(1f)
            assertThat(end.pitchXDeg).isEqualTo(0f)
        }

        // WORD_POP: word 0 appears immediately while word 1 waits for its cue
        val earlyWord0 = HookTitleEntrancePhysics.evaluateGlyph(
            timing = schedule[0],
            wordIndex = 0,
            wordCount = 2,
            entranceProgress = 0.25f,
            transition = HookTitleEntranceTransition.WORD_POP,
        )
        val earlyWord1 = HookTitleEntrancePhysics.evaluateGlyph(
            timing = schedule[3],
            wordIndex = 1,
            wordCount = 2,
            entranceProgress = 0.25f,
            transition = HookTitleEntranceTransition.WORD_POP,
        )
        assertThat(earlyWord0.visible).isTrue()
        assertThat(earlyWord0.alpha).isGreaterThan(0.5f)
        assertThat(earlyWord1.visible).isFalse()

        // Animator reports enterProgress < 1 during WALL_SNAP and steady 1.0 hold scale afterward
        val enterFrame = HookTitleAnimator.evaluate(
            presentationTimeMs = 200L,
            startTimeMs = 0L,
            durationMs = 4_000L,
            entranceTransition = HookTitleEntranceTransition.WALL_SNAP,
        )
        assertThat(enterFrame.visible).isTrue()
        assertThat(enterFrame.enterProgress).isGreaterThan(0f)
        assertThat(enterFrame.enterProgress).isLessThan(1f)
        assertThat(enterFrame.scale).isEqualTo(1f)
    }

    @Test
    fun `SubjectMaskMath casts directional shadow from foreground silhouette onto behind-person title pixels`() {
        val w = 100
        val h = 100
        // Solid white title across the full test region
        val basePixels = IntArray(w * h) { packRgb(240, 240, 240) }
        val outPixels = IntArray(w * h)
        // Person occupies x in [30..50], y in [20..80]
        val maskBytes = ByteArray(w * h)
        for (y in 20..80) {
            for (x in 30..50) {
                maskBytes[y * w + x] = 255.toByte()
            }
        }
        val mask = SubjectMaskFrame(w, h, maskBytes)
        // Key light from the left -> shadow casts rightward (+offsetU) onto x in [51..56]
        val shadowConfig = SubjectMaskMath.SubjectCastShadowConfig(
            offsetU = 0.04f,
            offsetV = 0.0f,
            blurRadiusU = 0.015f,
            blurRadiusV = 0.015f,
            maxDarken = 0.55f,
            shadowFloorArgb = packRgb(20, 20, 24),
        )

        SubjectMaskMath.applySubjectCutoutToTitlePixels(
            basePixels = basePixels,
            outPixels = outPixels,
            overlayWidth = w,
            overlayHeight = h,
            mask = mask,
            overlayRect = NormalizedOverlayRect(0f, 0f, 1f, 1f),
            shadowConfig = shadowConfig,
        )

        // Inside person silhouette -> erased transparent
        val insidePersonAlpha = (outPixels[50 * w + 40] ushr 24) and 0xFF
        assertThat(insidePersonAlpha).isEqualTo(0)

        // Just right of person (shadow side) -> visible AND darkened noticeably
        val shadowSidePx = outPixels[50 * w + 53]
        assertThat((shadowSidePx ushr 24) and 0xFF).isEqualTo(255)
        val shadowSideR = (shadowSidePx ushr 16) and 0xFF
        assertThat(shadowSideR).isLessThan(190)

        // Far right (well outside person & shadow) -> untouched bright white
        val farPx = outPixels[50 * w + 88]
        assertThat((farPx ushr 16) and 0xFF).isEqualTo(240)
    }

    @Test
    fun `WordStackPlanner splits words, honors manual newlines, equalizes widths, and caps tiny words`() {
        assertThat(WordStackPlanner.splitIntoLines("STOP DOING THIS"))
            .containsExactly("STOP", "DOING", "THIS")
            .inOrder()
        assertThat(WordStackPlanner.splitIntoLines("3 TIPS\nFOR\nBETTER VIDEO"))
            .containsExactly("3 TIPS", "FOR", "BETTER VIDEO")
            .inOrder()
        assertThat(WordStackPlanner.splitIntoLines("ONE TWO THREE FOUR FIVE SIX SEVEN", maxLines = 4))
            .containsExactly("ONE", "TWO", "THREE", "FOUR FIVE SIX SEVEN")
            .inOrder()

        // Synthetic proportional font metric: width = 0.60 * refSize * chars, visual height = 0.72 * refSize
        val plan = WordStackPlanner.plan(
            lines = listOf("I", "STOP", "RECORDING"),
            targetWidthPx = 900f,
            maxHeightPx = 1200f,
            maxSingleLineHeightPx = 300f,
            minFontSizePx = 24f,
        ) { text, refSize ->
            WordStackGlyphMetrics(
                widthPx = text.length * refSize * 0.60f,
                topPx = -refSize * 0.72f,
                bottomPx = 0f,
            )
        }
        assertThat(plan.lines).hasSize(3)
        // "STOP" and "RECORDING" both scale to span the full 900px target width despite different lengths
        val stopLine = plan.lines[1]
        val recordingLine = plan.lines[2]
        assertThat(stopLine.fontSizePx).isGreaterThan(recordingLine.fontSizePx * 1.8f)
        assertThat(stopLine.measuredWidthPx).isWithin(5f).of(recordingLine.measuredWidthPx)
        // Single-letter "I" is capped by maxSingleLineHeightPx rather than blowing up to 1500px tall
        assertThat(plan.lines[0].visualHeightPx).isAtMost(301f)
        // Total height obeys vertical budget and bottom of last line equals totalHeightPx
        assertThat(plan.totalHeightPx).isAtMost(1201f)
        val lastLine = plan.lines.last()
        assertThat(lastLine.baselineY + lastLine.glyphBottomPx).isWithin(1f).of(plan.totalHeightPx)
    }

    @Test
    fun `HorizonLineMath detects strong horizontal wall edge and ignores foreground person edges`() {
        val w = 160
        val h = 120
        val luma = ByteArray(w * h)
        val wallRow = 72 // 0.60 * h
        for (y in 0 until h) {
            for (x in 0 until w) {
                // Bright sky above wallRow, dark wall below wallRow
                val base = if (y < wallRow) 210 else 45
                luma[y * w + x] = base.toByte()
            }
        }
        // Add a strong horizontal shirt collar strictly inside the center person silhouette at y = 42
        val collarRow = 42
        val maskBytes = ByteArray(w * h)
        for (y in 20..115) {
            for (x in 52..108) {
                maskBytes[y * w + x] = 255.toByte()
                if (y >= collarRow && y < wallRow) {
                    luma[y * w + x] = 20.toByte()
                }
            }
        }
        val personMask = SubjectMaskFrame(w, h, maskBytes)

        val candidates = HorizonLineMath.detectCandidates(
            lumaBytes = luma,
            width = w,
            height = h,
            personMask = personMask,
            maxCandidates = 3,
        )
        assertThat(candidates).isNotEmpty()
        // Strongest candidate should lock onto the background wall at y = 0.60, not the shirt collar at 0.35
        assertThat(candidates.first().yFraction).isWithin(0.03f).of(0.60f)
        assertThat(candidates.first().label).isEqualTo("Line 1")
    }

    @Test
    fun `HookTitleRenderer aligns HORIZON bottom edge flush onto horizonLineYFraction`() {
        val frameH = 1000
        val overlayH = 260
        val config = HookTitleConfig(
            enabled = true,
            text = "WALL LINE",
            position = HookTitlePosition.HORIZON,
            horizonLineYFraction = 0.65f,
        )
        val ndcY = HookTitleRenderer.resolveSafeAnchorY(
            config = config,
            overlayHeightPx = overlayH,
            frameHeightPx = frameH,
        )
        val centerY = frameH * (1f - ndcY) * 0.5f
        val bottomInset = HookTitleRenderer.horizonBottomInsetPx(overlayH)
        val actualLettersBottomY = centerY + overlayH * 0.5f - bottomInset
        assertThat(actualLettersBottomY).isWithin(1.5f).of(650f)
    }

    @Test
    fun `HorizonLineMath detects tilted tabletop surface band and seats onto surface instead of far edge`() {
        val w = 200
        val h = 200
        val luma = ByteArray(w * h)
        // Simulate a bright ironing board / tabletop sloped upward left-to-right (~ -3.5 deg),
        // with far edge centered at y = 112 (56%) and near edge centered at y = 124 (62%)
        val slope = kotlin.math.tan(Math.toRadians(-3.5)).toFloat()
        val centerX = w * 0.5f
        for (y in 0 until h) {
            for (x in 0 until w) {
                val farEdge = 112f + (x - centerX) * slope
                val nearEdge = 124f + (x - centerX) * slope
                val v = if (y >= farEdge && y <= nearEdge) 225 else 35
                luma[y * w + x] = v.toByte()
            }
        }

        val candidates = HorizonLineMath.detectCandidates(
            lumaBytes = luma,
            width = w,
            height = h,
            personMask = null,
            maxCandidates = 3,
        )
        assertThat(candidates).isNotEmpty()
        val top = candidates.first()
        // Should detect the slight negative tilt (~ -3.5 deg)
        assertThat(top.tiltDeg).isWithin(1.2f).of(-3.5f)
        // Should detect the flat tabletop band and seat onto the middle (~59%) rather than perched on the far lip (56%)
        assertThat(top.isSurfaceBand).isTrue()
        assertThat(top.yFraction).isGreaterThan(0.575f)
        assertThat(top.yFraction).isLessThan(0.615f)
    }

    @Test
    fun `HookTitleRenderer aligns tilted HORIZON pivot and adapts 3D pitch for lower tabletop surfaces`() {
        val frameH = 1200
        val overlayW = 600
        val overlayH = 360
        val tiltedConfig = HookTitleConfig(
            enabled = true,
            text = "GETTING MOCK READY",
            style = HookTitleStyle.CINEMA_3D,
            position = HookTitlePosition.HORIZON,
            horizonLineYFraction = 0.60f,
            horizonLineTiltDeg = -4.0f,
            clipBehindHorizonLine = false,
        )
        val ndcY = HookTitleRenderer.resolveSafeAnchorY(
            config = tiltedConfig,
            overlayHeightPx = overlayH,
            frameHeightPx = frameH,
            overlayWidthPx = overlayW,
        )
        val centerY = frameH * (1f - ndcY) * 0.5f
        val bottomInset = HookTitleRenderer.horizonBottomInsetPx(overlayH, tiltedConfig, overlayW)
        val pivotY = centerY + overlayH * 0.5f - bottomInset
        assertThat(pivotY).isWithin(1.5f).of(720f)
        // Seated ON a lower-half surface -> negative pitch so top face catches room light
        assertThat(HookTitleRenderer.resolveSurfaceAwareBasePitchDeg(tiltedConfig)).isLessThan(-3.5f)
        // Tucked behind a wall -> keeps upright billboard pitch
        val tuckedConfig = tiltedConfig.copy(clipBehindHorizonLine = true)
        assertThat(HookTitleRenderer.resolveSurfaceAwareBasePitchDeg(tuckedConfig)).isGreaterThan(3.5f)
    }

    @Test
    fun `WalkOutMath detects walk-out onset and direction while ignoring stationary speakers`() {
        // Stationary speaker across 10s -> no false positive walk-out
        val stationary = (0..50).map { i ->
            SubjectPresenceSample(
                timeMs = i * 200L,
                coverageFraction = 0.28f + (if (i % 2 == 0) 0.01f else -0.01f),
                centroidXNorm = 0.50f,
                leftEdgeTouchFraction = 0f,
                rightEdgeTouchFraction = 0f,
            )
        }
        val noExit = WalkOutMath.detectWalkOut(stationary, clipDurationMs = 10_000L)
        assertThat(noExit.detected).isFalse()
        assertThat(noExit.walkOutStartMs).isNull()

        // Speaker talks steadily 0..6.4s, then walks out to the right from 6.4s..8.2s
        val walkOutRight = (0..45).map { i ->
            val tMs = i * 200L
            when {
                tMs < 6_400L -> SubjectPresenceSample(tMs, 0.30f, 0.50f, 0f, 0f)
                tMs < 7_200L -> {
                    val p = (tMs - 6_400L) / 800f
                    SubjectPresenceSample(tMs, 0.30f - 0.14f * p, 0.50f + 0.28f * p, 0f, 0.35f * p)
                }
                else -> SubjectPresenceSample(tMs, 0.01f, 0.92f, 0f, 0.05f)
            }
        }
        val detected = WalkOutMath.detectWalkOut(walkOutRight, clipDurationMs = 9_000L)
        assertThat(detected.detected).isTrue()
        assertThat(detected.direction).isEqualTo(WalkOutDirection.RIGHT)
        assertThat(detected.walkOutStartMs).isNotNull()
        assertThat(detected.walkOutStartMs!!).isIn(5_900L..6_800L)
    }

    @Test
    fun `Walk-Out animator holds title past 10s and collapses at exact walkOutTriggerMs`() {
        val config = HookTitleConfig(
            enabled = true,
            text = "WAIT FOR IT",
            layoutMode = HookTitleLayoutMode.WORD_STACK,
            exitTrigger = HookTitleExitTrigger.ON_WALK_OUT,
            exitTransition = HookTitleExitTransition.UNSTICK_DROP,
            walkOutTriggerMs = 14_000L,
        )
        val exitStart = config.resolveExitStartMs(clipKeptDurationMs = 18_000L)
        val effDur = config.resolveEffectiveDurationMs(clipKeptDurationMs = 18_000L)
        assertThat(exitStart).isEqualTo(14_000L)
        assertThat(effDur).isGreaterThan(15_000L)

        // At 12.0s (well beyond standard 10s cap), title is still holding rock-solid
        val holdingAt12s = HookTitleAnimator.evaluate(
            presentationTimeMs = 12_000L,
            startTimeMs = 0L,
            durationMs = effDur,
            exitTransition = HookTitleExitTransition.UNSTICK_DROP,
            explicitExitStartMs = exitStart,
            maxDurationMs = HookTitleConfig.MAX_WALK_OUT_DURATION_MS,
        )
        assertThat(holdingAt12s.visible).isTrue()
        assertThat(holdingAt12s.exitProgress).isEqualTo(0f)
        assertThat(holdingAt12s.alpha).isEqualTo(1f)

        // At 14.6s (600ms after walk-out onset), Peel & Drop collapse is actively running
        val collapsing = HookTitleAnimator.evaluate(
            presentationTimeMs = 14_600L,
            startTimeMs = 0L,
            durationMs = effDur,
            exitTransition = HookTitleExitTransition.UNSTICK_DROP,
            explicitExitStartMs = exitStart,
            maxDurationMs = HookTitleConfig.MAX_WALK_OUT_DURATION_MS,
        )
        assertThat(collapsing.visible).isTrue()
        assertThat(collapsing.exitProgress).isGreaterThan(0.3f)
        assertThat(collapsing.exitProgress).isLessThan(0.95f)

        // Poster Stack Quick Look enables Word Stack cleanly
        val poster = HookTitleLookPreset.POSTER_STACK.applyTo(HookTitleConfig(enabled = true, text = "STOP NOW"))
        assertThat(poster.layoutMode).isEqualTo(HookTitleLayoutMode.WORD_STACK)
        assertThat(HookTitleLookPreset.POSTER_STACK.matches(poster)).isTrue()
    }

    @Test
    fun `DROP_IN entrance falls from above frame, lands bottom-line first, bounces above floor, and settles at zero`() {
        assertThat(HookTitleEntranceTransition.fromKey("DROP_IN"))
            .isEqualTo(HookTitleEntranceTransition.DROP_IN)
        val schedule = HookTitleDropPhysics.buildSchedule("DROP IN", glyphCount = 6)
        val startY = 0.58f

        // Early in fall: letters start well above resting position (negative offsetYNorm)
        val midFallBottomLine = HookTitleEntrancePhysics.evaluateGlyph(
            timing = schedule[0],
            wordIndex = 0,
            wordCount = 2,
            entranceProgress = 0.25f,
            transition = HookTitleEntranceTransition.DROP_IN,
            startYNorm = startY,
            lineIndex = 1,
            lineCount = 2,
        )
        assertThat(midFallBottomLine.visible).isTrue()
        assertThat(midFallBottomLine.offsetYNorm).isLessThan(-0.10f)

        // Bottom line (lineIndex = 1) begins falling earlier than top line (lineIndex = 0)
        val topLineAtSameTime = HookTitleEntrancePhysics.evaluateGlyph(
            timing = schedule[0],
            wordIndex = 0,
            wordCount = 2,
            entranceProgress = 0.25f,
            transition = HookTitleEntranceTransition.DROP_IN,
            startYNorm = startY,
            lineIndex = 0,
            lineCount = 2,
        )
        if (topLineAtSameTime.visible) {
            assertThat(topLineAtSameTime.offsetYNorm).isLessThan(midFallBottomLine.offsetYNorm)
        }

        // Throughout the entire fall + bounce, offsetYNorm never penetrates below the resting line (> 0)
        for (step in 0..100) {
            val p = step / 100f
            val pose = HookTitleEntrancePhysics.evaluateGlyph(
                timing = schedule[0],
                wordIndex = 0,
                wordCount = 1,
                entranceProgress = p,
                transition = HookTitleEntranceTransition.DROP_IN,
                startYNorm = startY,
                lineIndex = 0,
                lineCount = 1,
            )
            if (pose.visible) {
                assertThat(pose.offsetYNorm).isAtMost(0.001f)
            }
        }

        // At entranceProgress = 1.0, every glyph is cleanly landed with 0px offset & 0° tilt
        for (timing in schedule) {
            val landed = HookTitleEntrancePhysics.evaluateGlyph(
                timing = timing,
                wordIndex = 0,
                wordCount = 2,
                entranceProgress = 1.0f,
                transition = HookTitleEntranceTransition.DROP_IN,
                startYNorm = startY,
                lineIndex = 0,
                lineCount = 2,
            )
            assertThat(landed.visible).isTrue()
            assertThat(landed.landed).isTrue()
            assertThat(landed.offsetYNorm).isEqualTo(0f)
            assertThat(landed.pitchXDeg).isEqualTo(0f)
            assertThat(landed.alpha).isEqualTo(1f)
        }

        // Animator reports enterProgress < 1 during DROP_IN window
        val animFrame = HookTitleAnimator.evaluate(
            presentationTimeMs = 300L,
            startTimeMs = 0L,
            durationMs = 4_000L,
            entranceTransition = HookTitleEntranceTransition.DROP_IN,
        )
        assertThat(animFrame.visible).isTrue()
        assertThat(animFrame.enterProgress).isGreaterThan(0f)
        assertThat(animFrame.enterProgress).isLessThan(1f)
    }

    @Test
    fun horizonHandleMath_roundTripsEndpointsAndSnapsNearLevel() {
        val w = 360f
        val h = 640f

        // Positive tilt round-trip on 9:16 portrait preview
        val endpoints = HorizonHandleMath.endpointsFromLine(
            yFraction = 0.62f,
            tiltDeg = 4.5f,
            frameWidthPx = w,
            frameHeightPx = h,
        )
        assertThat(endpoints.rightYFraction).isGreaterThan(endpoints.leftYFraction)

        val (resolvedY, resolvedTilt) = HorizonHandleMath.lineFromEndpoints(
            leftYFraction = endpoints.leftYFraction,
            rightYFraction = endpoints.rightYFraction,
            frameWidthPx = w,
            frameHeightPx = h,
        )
        assertThat(resolvedY).isWithin(0.002f).of(0.62f)
        assertThat(resolvedTilt).isWithin(0.15f).of(4.5f)

        // Near-level tiny tilt magnetically snaps cleanly to 0°
        val nearLevel = HorizonHandleMath.endpointsFromLine(
            yFraction = 0.55f,
            tiltDeg = 0.25f,
            frameWidthPx = w,
            frameHeightPx = h,
        )
        val (_, snappedTilt) = HorizonHandleMath.lineFromEndpoints(
            leftYFraction = nearLevel.leftYFraction,
            rightYFraction = nearLevel.rightYFraction,
            frameWidthPx = w,
            frameHeightPx = h,
        )
        assertThat(snappedTilt).isEqualTo(0f)

        // Vertical whole-line shift preserves tilt and clamps safely inside valid range
        val (shiftedY, shiftedTilt) = HorizonHandleMath.shiftLineVertically(
            yFraction = 0.58f,
            deltaYFraction = 0.10f,
            tiltDeg = -3.2f,
        )
        assertThat(shiftedY).isWithin(0.0001f).of(0.68f)
        assertThat(shiftedTilt).isWithin(0.0001f).of(-3.2f)
    }

    @Test
    fun horizonHandleMath_hitTestsLeftRightHandlesAndCenterLine() {
        val leftX = 50f
        val leftY = 300f
        val rightX = 310f
        val rightY = 320f

        assertThat(
            HorizonHandleMath.hitTestHandle(54f, 304f, leftX, leftY, rightX, rightY, 26f, 18f),
        ).isEqualTo(HorizonDragTarget.LEFT_HANDLE)

        assertThat(
            HorizonHandleMath.hitTestHandle(306f, 318f, leftX, leftY, rightX, rightY, 26f, 18f),
        ).isEqualTo(HorizonDragTarget.RIGHT_HANDLE)

        assertThat(
            HorizonHandleMath.hitTestHandle(180f, 312f, leftX, leftY, rightX, rightY, 26f, 18f),
        ).isEqualTo(HorizonDragTarget.CENTER_LINE)

        assertThat(
            HorizonHandleMath.hitTestHandle(180f, 100f, leftX, leftY, rightX, rightY, 26f, 18f),
        ).isEqualTo(HorizonDragTarget.NONE)
    }

    @Test
    fun horizonPerspectiveMath_shrinksRecedingSideAndAnchorsTrapezoidToSurfaceLine() {
        val focal = HorizonPerspectiveMath.resolveFocalPx(1080, 1920)
        assertThat(focal).isGreaterThan(900f)

        // Flat (0°): uniform 1.0 scale everywhere
        assertThat(HorizonPerspectiveMath.scaleAtOffsetX(-300f, 0f, focal)).isWithin(0.0001f).of(1f)
        assertThat(HorizonPerspectiveMath.scaleAtOffsetX(300f, 0f, focal)).isWithin(0.0001f).of(1f)
        assertThat(HorizonPerspectiveMath.nearSideScale(600f, 0f, focal)).isWithin(0.0001f).of(1f)
        assertThat(HorizonPerspectiveMath.nearToFarRatio(600f, 0f, focal)).isWithin(0.0001f).of(1f)

        // Positive yaw (+28°): right side recedes away (shrinks < 1), left side comes closer (> 1)
        val leftScalePos = HorizonPerspectiveMath.scaleAtOffsetX(-300f, 28f, focal)
        val centerScalePos = HorizonPerspectiveMath.scaleAtOffsetX(0f, 28f, focal)
        val rightScalePos = HorizonPerspectiveMath.scaleAtOffsetX(300f, 28f, focal)
        assertThat(leftScalePos).isGreaterThan(centerScalePos)
        assertThat(centerScalePos).isWithin(0.001f).of(1f)
        assertThat(rightScalePos).isLessThan(centerScalePos)
        assertThat(HorizonPerspectiveMath.nearSideScale(600f, 28f, focal)).isWithin(0.001f).of(leftScalePos)
        assertThat(HorizonPerspectiveMath.nearToFarRatio(600f, 28f, focal)).isGreaterThan(1.15f)

        // Negative yaw (-28°): left side recedes away (shrinks < 1), right side comes closer (> 1)
        val leftScaleNeg = HorizonPerspectiveMath.scaleAtOffsetX(-300f, -28f, focal)
        val rightScaleNeg = HorizonPerspectiveMath.scaleAtOffsetX(300f, -28f, focal)
        assertThat(leftScaleNeg).isLessThan(1f)
        assertThat(rightScaleNeg).isGreaterThan(1f)
        assertThat(leftScaleNeg).isWithin(0.001f).of(rightScalePos)

        // Trapezoid guide anchored on a tilted surface line: far edge is strictly shorter than near edge
        val guide = HorizonPerspectiveMath.projectTrapezoidGuide(
            leftX = 80f,
            leftY = 600f,
            rightX = 680f,
            rightY = 540f,
            baseGuideHeightPx = 100f,
            yawDeg = 30f,
            focalPx = focal,
        )
        assertThat(guide.bottomLeftX).isEqualTo(80f)
        assertThat(guide.bottomLeftY).isEqualTo(600f)
        assertThat(guide.bottomRightX).isEqualTo(680f)
        assertThat(guide.bottomRightY).isEqualTo(540f)
        val nearEdgeLen = kotlin.math.hypot(
            (guide.topLeftX - guide.bottomLeftX).toDouble(),
            (guide.topLeftY - guide.bottomLeftY).toDouble(),
        )
        val farEdgeLen = kotlin.math.hypot(
            (guide.topRightX - guide.bottomRightX).toDouble(),
            (guide.topRightY - guide.bottomRightY).toDouble(),
        )
        assertThat(nearEdgeLen).isGreaterThan(100.0)
        assertThat(farEdgeLen).isLessThan(100.0)
        assertThat(nearEdgeLen / farEdgeLen).isGreaterThan(1.15)
    }

    @Test
    fun hookTitleConfig_resolvesHorizonPerspectiveYawOnlyWhenHorizonAlignedAndClampsRange() {
        val nonHorizon = HookTitleConfig(
            enabled = true,
            text = "TABLE SHOT",
            position = HookTitlePosition.UPPER,
            horizonPerspectiveYawDeg = 25f,
        )
        assertThat(nonHorizon.resolvedHorizonPerspectiveYawDeg).isEqualTo(0f)

        val alignedPositive = nonHorizon.copy(
            position = HookTitlePosition.HORIZON,
            horizonPerspectiveYawDeg = 99f,
        )
        assertThat(alignedPositive.resolvedHorizonPerspectiveYawDeg)
            .isEqualTo(HookTitleConfig.MAX_HORIZON_PERSPECTIVE_YAW_DEG)

        val alignedNegative = nonHorizon.copy(
            position = HookTitlePosition.HORIZON,
            horizonPerspectiveYawDeg = -99f,
        )
        assertThat(alignedNegative.resolvedHorizonPerspectiveYawDeg)
            .isEqualTo(HookTitleConfig.MIN_HORIZON_PERSPECTIVE_YAW_DEG)
    }

    @Test
    fun roomLightingAnalyzer_samplesWarmWoodVsCoolSlateSurfaceShadowTintBelowHorizon() {
        val w = 48
        val h = 64
        val wallColor = (0xFF shl 24) or (170 shl 16) or (172 shl 8) or 175
        val warmWood = (0xFF shl 24) or (188 shl 16) or (118 shl 8) or 58
        val coolSlate = (0xFF shl 24) or (74 shl 16) or (122 shl 8) or 184

        fun buildFrame(surfaceColor: Int): IntArray {
            val px = IntArray(w * h)
            val splitY = (h * 0.60f).toInt()
            for (y in 0 until h) {
                val c = if (y < splitY) wallColor else surfaceColor
                for (x in 0 until w) {
                    px[y * w + x] = c
                }
            }
            return px
        }

        val woodProfile = RoomLightingAnalyzer.analyzeRgbPixels(
            pixels = buildFrame(warmWood),
            width = w,
            height = h,
            horizonYFraction = 0.60f,
        )
        val slateProfile = RoomLightingAnalyzer.analyzeRgbPixels(
            pixels = buildFrame(coolSlate),
            width = w,
            height = h,
            horizonYFraction = 0.60f,
        )
        assertThat(woodProfile).isNotNull()
        assertThat(slateProfile).isNotNull()

        val woodShadowR = (woodProfile!!.surfaceShadowTintArgb ushr 16) and 0xFF
        val woodShadowB = woodProfile.surfaceShadowTintArgb and 0xFF
        assertThat(woodShadowR).isGreaterThan(woodShadowB)

        val slateShadowR = (slateProfile!!.surfaceShadowTintArgb ushr 16) and 0xFF
        val slateShadowB = slateProfile.surfaceShadowTintArgb and 0xFF
        assertThat(slateShadowB).isGreaterThan(slateShadowR)

        // Surface bounce light also preserves the table hue
        val woodBounceR = (woodProfile.surfaceBounceArgb ushr 16) and 0xFF
        val woodBounceB = woodProfile.surfaceBounceArgb and 0xFF
        assertThat(woodBounceR).isGreaterThan(woodBounceB)

        val slateBounceR = (slateProfile.surfaceBounceArgb ushr 16) and 0xFF
        val slateBounceB = slateProfile.surfaceBounceArgb and 0xFF
        assertThat(slateBounceB).isGreaterThan(slateBounceR)
    }

    @Test
    fun `Walk-Out exit clamps early enough on short clips so Peel and Drop completes before video ends`() {
        val clipDurationMs = 5_200L
        val config = HookTitleConfig(
            enabled = true,
            text = "ARE YOU EXAM READY",
            exitTrigger = HookTitleExitTrigger.ON_WALK_OUT,
            exitTransition = HookTitleExitTransition.UNSTICK_DROP,
            walkOutTriggerMs = 4_600L, // Late walk-out leaving only 600ms if unclamped
        )

        val exitStart = config.resolveExitStartMs(clipKeptDurationMs = clipDurationMs)!!
        val effectiveDuration = config.resolveEffectiveDurationMs(clipKeptDurationMs = clipDurationMs)

        // Exit must finish cleanly BEFORE clip ends (5,200ms) with full collapse room
        assertThat(effectiveDuration).isLessThan(clipDurationMs)
        assertThat(effectiveDuration - exitStart).isAtLeast(1_200L)

        // Evaluate animator right at effectiveDuration -> full exit reached, then hidden before clip end
        val atFinish = HookTitleAnimator.evaluate(
            presentationTimeMs = effectiveDuration,
            startTimeMs = 0L,
            durationMs = effectiveDuration,
            exitTransition = config.exitTransition,
            entranceTransition = config.entranceTransition,
            explicitExitStartMs = exitStart,
            maxDurationMs = HookTitleConfig.MAX_WALK_OUT_DURATION_MS,
        )
        assertThat(atFinish.exitProgress).isAtLeast(0.99f)

        val atClipEnd = HookTitleAnimator.evaluate(
            presentationTimeMs = clipDurationMs,
            startTimeMs = 0L,
            durationMs = effectiveDuration,
            exitTransition = config.exitTransition,
            entranceTransition = config.entranceTransition,
            explicitExitStartMs = exitStart,
            maxDurationMs = HookTitleConfig.MAX_WALK_OUT_DURATION_MS,
        )
        assertThat(atClipEnd.visible).isFalse()
    }

    @Test
    fun `fixed-timer hook clamps to clip duration so exit animation completes before cut`() {
        val clipDurationMs = 4_800L
        val config = HookTitleConfig(
            enabled = true,
            text = "ARE YOU EXAM READY",
            durationMs = 6_000L,
            exitTrigger = HookTitleExitTrigger.FIXED_TIMER,
            exitTransition = HookTitleExitTransition.UNSTICK_DROP,
        )

        val effectiveDuration = config.resolveEffectiveDurationMs(clipKeptDurationMs = clipDurationMs)
        assertThat(effectiveDuration).isLessThan(clipDurationMs)

        val atFinish = HookTitleAnimator.evaluate(
            presentationTimeMs = effectiveDuration,
            startTimeMs = 0L,
            durationMs = effectiveDuration,
            exitTransition = config.exitTransition,
            entranceTransition = config.entranceTransition,
        )
        assertThat(atFinish.exitProgress).isAtLeast(0.99f)
    }
}
