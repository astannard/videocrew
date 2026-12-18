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
}
