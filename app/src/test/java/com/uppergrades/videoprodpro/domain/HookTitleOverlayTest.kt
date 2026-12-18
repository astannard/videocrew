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
            hookTitleExitTransitionKey = HookTitleExitTransition.UNSTICK_DROP.key,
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
        assertThat(HookTitleExitTransition.fromKey(null)).isEqualTo(HookTitleExitTransition.FADE)
        assertThat(HookTitleExitTransition.fromKey("unknown")).isEqualTo(HookTitleExitTransition.FADE)
        assertThat(HookTitleExitTransition.fromKey("UNSTICK_DROP"))
            .isEqualTo(HookTitleExitTransition.UNSTICK_DROP)
    }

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
}
