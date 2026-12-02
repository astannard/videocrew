package com.uppergrades.videoprodpro.domain

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.SingleColorLut
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Post-filming color adjustments applied during scene assembly and live ExoPlayer preview.
 *
 * @param skinRednessReduction Selective skin-tone redness reduction in `[0f, 1f]` (`0f` = off).
 * @param warmth Color temperature shift in `[-1f, 1f]` (`-1f` = cooler, `0f` = neutral, `+1f` = warmer).
 */
data class VideoColorGrade(
    val skinRednessReduction: Float = 0f,
    val warmth: Float = 0f,
) {
    val clampedSkinRedness: Float
        get() = skinRednessReduction.coerceIn(0f, 1f)

    val clampedWarmth: Float
        get() = warmth.coerceIn(-1f, 1f)

    val isIdentity: Boolean
        get() = clampedSkinRedness < 0.005f && abs(clampedWarmth) < 0.005f

    fun summaryLabel(): String? {
        if (isIdentity) return null
        val parts = buildList {
            val rednessPct = (clampedSkinRedness * 100f).roundToInt()
            if (rednessPct > 0) add("Redness -$rednessPct%")
            val warmthPct = (clampedWarmth * 100f).roundToInt()
            if (warmthPct != 0) {
                val sign = if (warmthPct > 0) "+" else ""
                add("Warmth $sign$warmthPct%")
            }
        }
        return parts.takeIf { it.isNotEmpty() }?.joinToString(" • ")
    }

    companion object {
        const val PRESET_OFF = 0f
        const val PRESET_SUBTLE = 0.30f
        const val PRESET_MEDIUM = 0.55f
        const val PRESET_STRONG = 0.80f
    }
}

/**
 * Builds a 3D Color LUT (`SingleColorLut`) for selective skin-tone redness reduction and
 * luminance-preserving warmth/coolness tint.
 *
 * Works identically on the GPU in both `ExoPlayer.setVideoEffects` (live before/after preview)
 * and `Media3 Transformer` (`Composition.Builder.setEffects`) during final export.
 */
object SkinToneColorLut {

    const val PREVIEW_LUT_SIZE = 17
    const val EXPORT_LUT_SIZE = 33

    @OptIn(UnstableApi::class)
    fun createMedia3Effect(
        grade: VideoColorGrade,
        shotCorrection: ShotColorCorrection = ShotColorCorrection.IDENTITY,
        lutSize: Int = EXPORT_LUT_SIZE,
    ): SingleColorLut? {
        if (grade.isIdentity && shotCorrection.isIdentity) return null
        return SingleColorLut.createFromCube(buildCube(grade, shotCorrection, lutSize))
    }

    /**
     * Generates an `N x N x N` ARGB_8888 LUT cube indexed as `cube[r][g][b]` matching
     * Media3's [SingleColorLut.createFromCube] specification.
     */
    fun buildCube(
        grade: VideoColorGrade,
        shotCorrection: ShotColorCorrection = ShotColorCorrection.IDENTITY,
        size: Int = EXPORT_LUT_SIZE,
    ): Array<Array<IntArray>> {
        require(size >= 2) { "LUT size must be >= 2" }
        val maxIdx = (size - 1).toFloat()
        val scratchRgb = FloatArray(3)
        return Array(size) { rIdx ->
            val rIn = rIdx / maxIdx
            Array(size) { gIdx ->
                val gIn = gIdx / maxIdx
                IntArray(size) { bIdx ->
                    val bIn = bIdx / maxIdx
                    transformRgbInto(rIn, gIn, bIn, grade, shotCorrection, scratchRgb)
                    val rByte = (scratchRgb[0].coerceIn(0f, 1f) * 255f).roundToInt()
                    val gByte = (scratchRgb[1].coerceIn(0f, 1f) * 255f).roundToInt()
                    val bByte = (scratchRgb[2].coerceIn(0f, 1f) * 255f).roundToInt()
                    (0xFF shl 24) or (rByte shl 16) or (gByte shl 8) or bByte
                }
            }
        }
    }

    /**
     * Pure JVM-testable RGB (`0f..1f`) transform applying:
     * 1. Optional per-shot white balance & exposure alignment ([shotCorrection]).
     * 2. Selective Hue-vs-Hue + Hue-vs-Sat + subtle luminance balance on flushed red/pink skin tones.
     * 3. Luminance-preserving global Warmth / Coolness balance with shadow & highlight protection.
     */
    fun transformRgb(
        r: Float,
        g: Float,
        b: Float,
        grade: VideoColorGrade,
        shotCorrection: ShotColorCorrection = ShotColorCorrection.IDENTITY,
    ): FloatArray {
        val out = FloatArray(3)
        transformRgbInto(r, g, b, grade, shotCorrection, out)
        return out
    }

    private fun transformRgbInto(
        rIn: Float,
        gIn: Float,
        bIn: Float,
        grade: VideoColorGrade,
        shotCorrection: ShotColorCorrection,
        out: FloatArray,
    ) {
        var r = rIn.coerceIn(0f, 1f)
        var g = gIn.coerceIn(0f, 1f)
        var b = bIn.coerceIn(0f, 1f)

        // Step 1: Per-shot color & exposure normalization (protects pure blacks & specular whites)
        if (!shotCorrection.isIdentity) {
            val lum = 0.2126f * r + 0.7152f * g + 0.0722f * b
            val protection = smoothstep(0.0f, 0.10f, lum) * (1f - smoothstep(0.90f, 1.0f, lum))
            if (protection > 0.0001f) {
                val effRGain = 1f + (shotCorrection.rGain - 1f) * protection
                val effGGain = 1f + (shotCorrection.gGain - 1f) * protection
                val effBGain = 1f + (shotCorrection.bGain - 1f) * protection
                val effOffset = shotCorrection.lumaOffset * protection
                r = (r * effRGain + effOffset).coerceIn(0f, 1f)
                g = (g * effGGain + effOffset).coerceIn(0f, 1f)
                b = (b * effBGain + effOffset).coerceIn(0f, 1f)
            }
        }

        val redness = grade.clampedSkinRedness
        val warmth = grade.clampedWarmth

        if (redness >= 0.005f) {
            val maxC = max(r, max(g, b))
            val minC = min(r, min(g, b))
            val delta = maxC - minC
            val lum = (maxC + minC) * 0.5f

            if (delta > 0.0001f) {
                val sat = if (lum <= 0.5f) {
                    delta / (maxC + minC)
                } else {
                    delta / (2f - maxC - minC)
                }

                var hue = when (maxC) {
                    r -> 60f * (((g - b) / delta) % 6f)
                    g -> 60f * (((b - r) / delta) + 2f)
                    else -> 60f * (((r - g) / delta) + 4f)
                }
                if (hue < 0f) hue += 360f

                // Signed hue around 0° (pure red): [-180°, +180°)
                val signedHue = if (hue > 180f) hue - 360f else hue

                // Smooth mask targeting flushed pink/red skin tones (~332°..360° and 0°..32°)
                // Leaves blues, greens, yellows, neutrals, deep shadows, and bright whites untouched.
                val hueWeight = if (signedHue < 0f) {
                    smoothstep(-28f, -8f, signedHue)
                } else {
                    1f - smoothstep(10f, 32f, signedHue)
                }
                val satWeight = smoothstep(0.08f, 0.22f, sat) * (1f - 0.35f * smoothstep(0.85f, 0.98f, sat))
                val lumWeight = smoothstep(0.12f, 0.26f, lum) * (1f - smoothstep(0.86f, 0.96f, lum))

                val effect = hueWeight * satWeight * lumWeight * redness
                if (effect > 0.0001f) {
                    // Gently shift flushed red/magenta toward warm natural peach (~25°) without overshooting
                    val targetSkinHue = 25f
                    val hueGap = (targetSkinHue - signedHue).coerceIn(0f, 22f)
                    val newHue = (hue + hueGap * effect * 0.85f).let { h ->
                        val mod = h % 360f
                        if (mod < 0f) mod + 360f else mod
                    }
                    // Calm excess crimson/pink saturation while keeping healthy skin warmth
                    val newSat = (sat * (1f - 0.25f * effect)).coerceIn(0f, 1f)
                    // Subtle luminance lift so flushed dark-red patches blend smoothly
                    val newLum = (lum + 0.03f * effect * (1f - lum)).coerceIn(0f, 1f)

                    hslToRgbInto(newHue, newSat, newLum, out)
                    r = out[0]
                    g = out[1]
                    b = out[2]
                }
            }
        }

        if (abs(warmth) >= 0.005f) {
            val lum = 0.2126f * r + 0.7152f * g + 0.0722f * b
            // Protect pure blacks & specular whites from picking up artificial color cast
            val tonalProtection = smoothstep(0.0f, 0.12f, lum) * (1f - smoothstep(0.88f, 1.0f, lum))
            if (tonalProtection > 0.0001f) {
                val rShift = 0.085f * warmth * tonalProtection
                val gShift = 0.015f * warmth * tonalProtection
                val bShift = -0.095f * warmth * tonalProtection

                val rW = (r + rShift).coerceIn(0f, 1f)
                val gW = (g + gShift).coerceIn(0f, 1f)
                val bW = (b + bShift).coerceIn(0f, 1f)

                // Preserve overall exposure so warmth adjustment doesn't brighten/darken the shot
                val lumAfter = 0.2126f * rW + 0.7152f * gW + 0.0722f * bW
                val lumCorrection = (lum - lumAfter) * 0.75f
                r = (rW + lumCorrection).coerceIn(0f, 1f)
                g = (gW + lumCorrection).coerceIn(0f, 1f)
                b = (bW + lumCorrection).coerceIn(0f, 1f)
            }
        }

        out[0] = r
        out[1] = g
        out[2] = b
    }

    private fun hslToRgbInto(h: Float, s: Float, l: Float, out: FloatArray) {
        val c = (1f - abs(2f * l - 1f)) * s
        val hPrime = h / 60f
        val x = c * (1f - abs((hPrime % 2f) - 1f))
        val m = l - c * 0.5f

        val (r1, g1, b1) = when {
            hPrime < 1f -> Triple(c, x, 0f)
            hPrime < 2f -> Triple(x, c, 0f)
            hPrime < 3f -> Triple(0f, c, x)
            hPrime < 4f -> Triple(0f, x, c)
            hPrime < 5f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        out[0] = (r1 + m).coerceIn(0f, 1f)
        out[1] = (g1 + m).coerceIn(0f, 1f)
        out[2] = (b1 + m).coerceIn(0f, 1f)
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        if (edge0 == edge1) return if (x < edge0) 0f else 1f
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}
