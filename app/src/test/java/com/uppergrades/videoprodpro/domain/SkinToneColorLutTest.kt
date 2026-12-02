package com.uppergrades.videoprodpro.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class SkinToneColorLutTest {

    @Test
    fun identityGrade_leavesAllColorsUnchanged() {
        val grade = VideoColorGrade(skinRednessReduction = 0f, warmth = 0f)
        assertThat(grade.isIdentity).isTrue()
        assertThat(grade.summaryLabel()).isNull()

        val cube = SkinToneColorLut.buildCube(grade, size = 5)
        // Spot-check corners and mid-cube for exact identity
        assertThat(cube[0][0][0]).isEqualTo(0xFF000000.toInt())
        assertThat(cube[4][4][4]).isEqualTo(0xFFFFFFFF.toInt())
        assertThat(cube[4][0][0]).isEqualTo(0xFFFF0000.toInt())
        assertThat(cube[0][4][0]).isEqualTo(0xFF00FF00.toInt())
        assertThat(cube[0][0][4]).isEqualTo(0xFF0000FF.toInt())
        assertThat(cube[2][2][2]).isEqualTo(0xFF808080.toInt())
    }

    @Test
    fun rednessReduction_neutralizesFlushedRedSkinTowardNaturalWarmPeach() {
        // Flushed reddish outdoor cheek pixel: RGB (220, 145, 138)
        val r = 220f / 255f
        val g = 145f / 255f
        val b = 138f / 255f

        val out = SkinToneColorLut.transformRgb(
            r = r,
            g = g,
            b = b,
            grade = VideoColorGrade(skinRednessReduction = VideoColorGrade.PRESET_MEDIUM),
        )

        val redExcessBefore = r - g
        val redExcessAfter = out[0] - out[1]

        // Green lifts relative to red (shifting crimson-pink toward peach) and red excess drops clearly
        assertThat(redExcessAfter).isLessThan(redExcessBefore - 0.05f)
        assertThat(out[1]).isGreaterThan(g + 0.04f)
        // Still clearly warm skin (R > G > B), never turning green or grey
        assertThat(out[0]).isGreaterThan(out[1])
        assertThat(out[1]).isGreaterThan(out[2])
    }

    @Test
    fun rednessReduction_leavesNeutralsBlueSkyAndGreenFoliageUntouched() {
        val strongRedness = VideoColorGrade(skinRednessReduction = 1.0f, warmth = 0f)

        // Neutral grey wall
        val grey = SkinToneColorLut.transformRgb(0.65f, 0.65f, 0.65f, strongRedness)
        assertThat(grey[0]).isWithin(0.001f).of(0.65f)
        assertThat(grey[1]).isWithin(0.001f).of(0.65f)
        assertThat(grey[2]).isWithin(0.001f).of(0.65f)

        // Blue sky
        val sky = SkinToneColorLut.transformRgb(95f / 255f, 165f / 255f, 235f / 255f, strongRedness)
        assertThat(sky[0]).isWithin(0.001f).of(95f / 255f)
        assertThat(sky[1]).isWithin(0.001f).of(165f / 255f)
        assertThat(sky[2]).isWithin(0.001f).of(235f / 255f)

        // Green trees / grass
        val foliage = SkinToneColorLut.transformRgb(85f / 255f, 155f / 255f, 70f / 255f, strongRedness)
        assertThat(foliage[0]).isWithin(0.001f).of(85f / 255f)
        assertThat(foliage[1]).isWithin(0.001f).of(155f / 255f)
        assertThat(foliage[2]).isWithin(0.001f).of(70f / 255f)
    }

    @Test
    fun warmthAndCoolness_shiftTemperatureWhilePreservingBlackWhiteAndExposure() {
        val warmer = SkinToneColorLut.transformRgb(0.5f, 0.5f, 0.5f, VideoColorGrade(warmth = 0.6f))
        assertThat(warmer[0]).isGreaterThan(warmer[2] + 0.05f)
        val warmerLum = 0.2126f * warmer[0] + 0.7152f * warmer[1] + 0.0722f * warmer[2]
        assertThat(warmerLum).isWithin(0.02f).of(0.5f)

        val cooler = SkinToneColorLut.transformRgb(0.5f, 0.5f, 0.5f, VideoColorGrade(warmth = -0.6f))
        assertThat(cooler[2]).isGreaterThan(cooler[0] + 0.05f)
        val coolerLum = 0.2126f * cooler[0] + 0.7152f * cooler[1] + 0.0722f * cooler[2]
        assertThat(coolerLum).isWithin(0.02f).of(0.5f)

        // Pure black and pure white remain protected from artificial color cast
        val black = SkinToneColorLut.transformRgb(0f, 0f, 0f, VideoColorGrade(warmth = 1.0f))
        assertThat(black[0]).isWithin(0.001f).of(0f)
        assertThat(black[1]).isWithin(0.001f).of(0f)
        assertThat(black[2]).isWithin(0.001f).of(0f)

        val white = SkinToneColorLut.transformRgb(1f, 1f, 1f, VideoColorGrade(warmth = -1.0f))
        assertThat(white[0]).isWithin(0.001f).of(1f)
        assertThat(white[1]).isWithin(0.001f).of(1f)
        assertThat(white[2]).isWithin(0.001f).of(1f)
    }

    @Test
    fun summaryLabel_formatsActiveAdjustmentsCleanly() {
        val grade = VideoColorGrade(skinRednessReduction = 0.55f, warmth = -0.20f)
        assertThat(grade.summaryLabel()).isEqualTo("Redness -55% • Warmth -20%")
    }
}
