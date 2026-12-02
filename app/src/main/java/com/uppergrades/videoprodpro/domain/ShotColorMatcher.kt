package com.uppergrades.videoprodpro.domain

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.util.Log
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Robust per-shot color & exposure statistics sampled from representative video frames.
 * Separates overall midtone balance from skin-tone region balance so multi-shot talking-head
 * scenes stay consistent even when camera Auto White Balance (AWB) or framing changes between cuts.
 */
data class ShotColorProfile(
    val meanR: Float,
    val meanG: Float,
    val meanB: Float,
    val meanLuma: Float,
    val skinMeanR: Float,
    val skinMeanG: Float,
    val skinMeanB: Float,
    val skinPixelRatio: Float,
) {
    val hasReliableSkin: Boolean
        get() = skinPixelRatio >= MIN_SKIN_PIXEL_RATIO

    companion object {
        const val MIN_SKIN_PIXEL_RATIO = 0.025f
    }
}

/**
 * Conservative per-shot linear RGB gain + luma offset used to align a shot's white balance and
 * exposure with the scene consensus before applying shared skin-tone / warmth grading.
 */
data class ShotColorCorrection(
    val rGain: Float = 1f,
    val gGain: Float = 1f,
    val bGain: Float = 1f,
    val lumaOffset: Float = 0f,
) {
    val isIdentity: Boolean
        get() = abs(rGain - 1f) < 0.005f &&
            abs(gGain - 1f) < 0.005f &&
            abs(bGain - 1f) < 0.005f &&
            abs(lumaOffset) < 0.005f

    companion object {
        val IDENTITY = ShotColorCorrection()
    }
}

/**
 * Computes conservative shot-to-shot color & exposure matching transforms across clips in a scene.
 */
object ShotColorMatcher {

    private const val TAG = "ShotColorMatcher"
    private const val SAMPLE_WIDTH = 128
    private const val SAMPLE_HEIGHT = 72
    private const val MIN_GAIN = 0.85f
    private const val MAX_GAIN = 1.18f
    private const val MAX_LUMA_OFFSET = 0.06f
    private const val DEFAULT_MATCH_STRENGTH = 0.80f
    private const val BROLL_MATCH_STRENGTH = 0.35f

    /**
     * Samples 3 small frames (25%, 50%, 75%) from [file] and computes its [ShotColorProfile].
     */
    fun analyzeVideoFile(file: File): ShotColorProfile? {
        if (!file.exists() || file.length() <= 0L) return null
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceAtLeast(0L)
                ?: return null
            if (durationMs <= 0L) return null

            val sampleFractions = floatArrayOf(0.25f, 0.50f, 0.75f)
            val bitmaps = mutableListOf<Bitmap>()
            try {
                for (frac in sampleFractions) {
                    val timeUs = (durationMs * frac).toLong() * 1_000L
                    val bmp = retriever.getScaledFrameAtTime(
                        timeUs,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                        SAMPLE_WIDTH,
                        SAMPLE_HEIGHT,
                    )
                    if (bmp != null) bitmaps.add(bmp)
                }
                if (bitmaps.isEmpty()) return null
                analyzeBitmaps(bitmaps)
            } finally {
                bitmaps.forEach { runCatching { it.recycle() } }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to analyze color profile for ${file.name}: ${e.localizedMessage}")
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun analyzeBitmaps(bitmaps: List<Bitmap>): ShotColorProfile? {
        val pixelsPerFrame = bitmaps.firstOrNull()?.let { it.width * it.height } ?: return null
        val allPixels = IntArray(pixelsPerFrame * bitmaps.size)
        var offset = 0
        for (bmp in bitmaps) {
            val w = bmp.width
            val h = bmp.height
            val count = w * h
            if (offset + count <= allPixels.size) {
                bmp.getPixels(allPixels, offset, w, 0, 0, w, h)
                offset += count
            }
        }
        if (offset == 0) return null
        val slice = if (offset == allPixels.size) allPixels else allPixels.copyOf(offset)
        return analyzeArgbPixels(slice)
    }

    /**
     * Pure JVM-testable pixel analyzer over ARGB_8888 pixel arrays.
     */
    fun analyzeArgbPixels(pixels: IntArray): ShotColorProfile? {
        if (pixels.isEmpty()) return null

        var midCount = 0
        var sumR = 0.0
        var sumG = 0.0
        var sumB = 0.0
        var sumLuma = 0.0

        var skinCount = 0
        var skinSumR = 0.0
        var skinSumG = 0.0
        var skinSumB = 0.0

        for (argb in pixels) {
            val r = ((argb shr 16) and 0xFF) / 255f
            val g = ((argb shr 8) and 0xFF) / 255f
            val b = (argb and 0xFF) / 255f

            val luma = 0.2126f * r + 0.7152f * g + 0.0722f * b
            // Ignore crushed blacks and blown-out sky/specular highlights
            if (luma in 0.08f..0.92f) {
                sumR += r
                sumG += g
                sumB += b
                sumLuma += luma
                midCount++
            }

            if (isBroadSkinTone(r, g, b)) {
                skinSumR += r
                skinSumG += g
                skinSumB += b
                skinCount++
            }
        }

        if (midCount == 0) return null

        val meanR = (sumR / midCount).toFloat()
        val meanG = (sumG / midCount).toFloat()
        val meanB = (sumB / midCount).toFloat()
        val meanLuma = (sumLuma / midCount).toFloat()
        val skinRatio = skinCount.toFloat() / pixels.size.toFloat()

        val skinMeanR = if (skinCount > 0) (skinSumR / skinCount).toFloat() else meanR
        val skinMeanG = if (skinCount > 0) (skinSumG / skinCount).toFloat() else meanG
        val skinMeanB = if (skinCount > 0) (skinSumB / skinCount).toFloat() else meanB

        return ShotColorProfile(
            meanR = meanR,
            meanG = meanG,
            meanB = meanB,
            meanLuma = meanLuma,
            skinMeanR = skinMeanR,
            skinMeanG = skinMeanG,
            skinMeanB = skinMeanB,
            skinPixelRatio = skinRatio,
        )
    }

    /**
     * Computes per-shot corrections aligning every clip gently toward the scene's consensus
     * color balance & exposure.
     *
     * When multiple clips contain skin tones, the consensus emphasizes skin-region color balance
     * (65% skin + 35% overall midtones) so faces stay consistent across wide/tight cuts and
     * outdoor Auto White Balance shifts. Silent/B-roll clips without faces receive a gentle
     * damped midtone match so scenery is never distorted.
     */
    fun computeCorrections(
        profilesById: Map<String, ShotColorProfile>,
        strength: Float = DEFAULT_MATCH_STRENGTH,
    ): Map<String, ShotColorCorrection> {
        if (profilesById.size < 2 || strength <= 0.005f) {
            return profilesById.keys.associateWith { ShotColorCorrection.IDENTITY }
        }

        val clampedStrength = strength.coerceIn(0f, 1f)
        val allProfiles = profilesById.values.toList()
        val skinProfiles = allProfiles.filter { it.hasReliableSkin }
        val anchorProfiles = if (skinProfiles.size >= 2) skinProfiles else allProfiles

        val targetMidR = anchorProfiles.map { it.meanR }.average().toFloat()
        val targetMidG = anchorProfiles.map { it.meanG }.average().toFloat()
        val targetMidB = anchorProfiles.map { it.meanB }.average().toFloat()
        val targetLuma = anchorProfiles.map { it.meanLuma }.average().toFloat()

        val hasSkinTarget = skinProfiles.size >= 2
        val targetSkinR = if (hasSkinTarget) skinProfiles.map { it.skinMeanR }.average().toFloat() else targetMidR
        val targetSkinG = if (hasSkinTarget) skinProfiles.map { it.skinMeanG }.average().toFloat() else targetMidG
        val targetSkinB = if (hasSkinTarget) skinProfiles.map { it.skinMeanB }.average().toFloat() else targetMidB

        return profilesById.mapValues { (_, profile) ->
            val useSkinBlend = hasSkinTarget && profile.hasReliableSkin
            val effectiveStrength = if (useSkinBlend || !hasSkinTarget) {
                clampedStrength
            } else {
                // Non-face establishing/B-roll shot inside a talking-head scene: damp correction
                min(clampedStrength, BROLL_MATCH_STRENGTH)
            }

            val midRGain = safeRatio(targetMidR, profile.meanR)
            val midGGain = safeRatio(targetMidG, profile.meanG)
            val midBGain = safeRatio(targetMidB, profile.meanB)

            val rawRGain: Float
            val rawGGain: Float
            val rawBGain: Float
            if (useSkinBlend) {
                val skinRGain = safeRatio(targetSkinR, profile.skinMeanR)
                val skinGGain = safeRatio(targetSkinG, profile.skinMeanG)
                val skinBGain = safeRatio(targetSkinB, profile.skinMeanB)
                rawRGain = skinRGain * 0.65f + midRGain * 0.35f
                rawGGain = skinGGain * 0.65f + midGGain * 0.35f
                rawBGain = skinBGain * 0.65f + midBGain * 0.35f
            } else {
                rawRGain = midRGain
                rawGGain = midGGain
                rawBGain = midBGain
            }

            // Blend gently toward 1.0 and clamp conservatively so cuts match without color cast
            val rGain = (1f + (rawRGain - 1f) * effectiveStrength).coerceIn(MIN_GAIN, MAX_GAIN)
            val gGain = (1f + (rawGGain - 1f) * effectiveStrength).coerceIn(MIN_GAIN, MAX_GAIN)
            val bGain = (1f + (rawBGain - 1f) * effectiveStrength).coerceIn(MIN_GAIN, MAX_GAIN)

            // Small exposure alignment on top of RGB gain (avoiding double-counting gain's luma shift)
            val gainAdjustedLuma = 0.2126f * (profile.meanR * rGain) +
                0.7152f * (profile.meanG * gGain) +
                0.0722f * (profile.meanB * bGain)
            val residualLumaDelta = (targetLuma - gainAdjustedLuma) * effectiveStrength * 0.5f
            val lumaOffset = residualLumaDelta.coerceIn(-MAX_LUMA_OFFSET, MAX_LUMA_OFFSET)

            ShotColorCorrection(
                rGain = rGain,
                gGain = gGain,
                bGain = bGain,
                lumaOffset = lumaOffset,
            )
        }
    }

    private fun safeRatio(target: Float, current: Float): Float {
        if (current < 0.04f || target < 0.04f) return 1f
        return (target / current).coerceIn(MIN_GAIN, MAX_GAIN)
    }

    private fun isBroadSkinTone(r: Float, g: Float, b: Float): Boolean {
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val delta = maxC - minC
        if (delta < 0.04f) return false
        val lum = (maxC + minC) * 0.5f
        if (lum < 0.20f || lum > 0.86f) return false
        val sat = if (lum <= 0.5f) delta / (maxC + minC) else delta / (2f - maxC - minC)
        if (sat < 0.12f || sat > 0.78f) return false

        var hue = when (maxC) {
            r -> 60f * (((g - b) / delta) % 6f)
            g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }
        if (hue < 0f) hue += 360f
        val signedHue = if (hue > 180f) hue - 360f else hue
        return signedHue in -25f..42f
    }
}
