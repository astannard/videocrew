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
}
