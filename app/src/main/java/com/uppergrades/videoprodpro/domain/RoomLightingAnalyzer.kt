package com.uppergrades.videoprodpro.domain

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.util.Log
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Sampled lighting & optical environment of Shot 1 used to composite 3D hook titles physically
 * into the room instead of looking like a flat graphic overlay.
 */
data class RoomLightingProfile(
    /** Dominant key-light horizontal direction: `-1f` = left, `0f` = centered, `+1f` = right. */
    val keyLightX: Float,
    /** Dominant key-light vertical direction: `-1f` = top, `0f` = middle, `+1f` = bottom. */
    val keyLightY: Float,
    /** Directional contrast strength `[0f..1f]` (higher when a clear lamp/window dominates). */
    val keyLightStrength: Float,
    /** Normalized highlight color temperature of the primary light source (ARGB). */
    val keyTintArgb: Int,
    /** Average bounced midtone color of walls/curtains behind the title region (ARGB). */
    val ambientBounceArgb: Int,
    /** Real camera shadow floor (5th-percentile dark tone, ARGB) to avoid harsh CG `#000000`. */
    val shadowFloorArgb: Int,
    /** Strength `[0f..1f]` of bright adjacent backlight/lamp bloom for subtle edge light-wrap. */
    val backlightWrapStrength: Float,
    /** Normalized `[0..1]` horizontal location of the hottest backlight source in frame. */
    val backlightWrapXNorm: Float,
    /** Normalized `[0..1]` vertical location of the hottest backlight source in frame. */
    val backlightWrapYNorm: Float,
    /** Estimated indoor sensor grain `[0f..0.055f]` to harmonize vector edges with camera noise. */
    val sensorGrainAmount: Float,
    /** Gentle highlight exposure harmony `[0.86f..1.0f]` so bright text doesn't glow in dim rooms. */
    val exposureScale: Float,
    /** Chromatic dark shadow tone sampled from the horizontal surface below the aligned horizon. */
    val surfaceShadowTintArgb: Int = shadowFloorArgb,
    /** Midtone bounced surface color sampled just below the aligned horizon for bottom-edge bounce. */
    val surfaceBounceArgb: Int = ambientBounceArgb,
)

/**
 * Fast (~5–20 ms) on-device room-lighting sampler for Opening Hook Titles.
 *
 * All pixel math lives in pure-JVM [analyzeRgbPixels] for deterministic unit testing.
 */
object RoomLightingAnalyzer {
    private const val TAG = "RoomLightingAnalyzer"
    private const val SAMPLE_MAX_DIM_PX = 160

    suspend fun extractFromVideo(
        videoFile: File,
        sampleTimeMs: Long = 0L,
        horizonYFraction: Float? = null,
    ): RoomLightingProfile? = withContext(Dispatchers.Default) {
        if (!videoFile.exists() || videoFile.length() <= 0L) return@withContext null
        val retriever = MediaMetadataRetriever()
        val bitmapParams = MediaMetadataRetriever.BitmapParams().apply {
            preferredConfig = Bitmap.Config.ARGB_8888
        }
        try {
            retriever.setDataSource(videoFile.absolutePath)
            val totalDurMs = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?: 0L
            val targetMs = if (totalDurMs > 40L) {
                sampleTimeMs.coerceIn(0L, totalDurMs - 20L)
            } else {
                sampleTimeMs.coerceAtLeast(0L)
            }
            val targetUs = targetMs * 1_000L
            val frame = retriever.getScaledFrameAtTime(
                targetUs,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                SAMPLE_MAX_DIM_PX,
                SAMPLE_MAX_DIM_PX,
                bitmapParams,
            ) ?: retriever.getFrameAtTime(targetUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: return@withContext null

            val sampleBitmap = if (maxOf(frame.width, frame.height) > SAMPLE_MAX_DIM_PX) {
                val ratio = SAMPLE_MAX_DIM_PX.toFloat() / maxOf(frame.width, frame.height).toFloat()
                val w = (frame.width * ratio).roundToInt().coerceAtLeast(16)
                val h = (frame.height * ratio).roundToInt().coerceAtLeast(16)
                Bitmap.createScaledBitmap(frame, w, h, true).also {
                    if (it !== frame && !frame.isRecycled) frame.recycle()
                }
            } else {
                frame
            }

            try {
                val w = sampleBitmap.width
                val h = sampleBitmap.height
                if (w <= 0 || h <= 0) return@withContext null
                val pixels = IntArray(w * h)
                sampleBitmap.getPixels(pixels, 0, w, 0, 0, w, h)
                analyzeRgbPixels(pixels, w, h, horizonYFraction = horizonYFraction)
            } finally {
                if (!sampleBitmap.isRecycled) sampleBitmap.recycle()
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Room lighting analysis fell back to default neutral title lighting", t)
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    /**
     * Pure-JVM room lighting analysis over ARGB pixel array [pixels] of size [width] × [height].
     * When [horizonYFraction] is supplied, samples the horizontal surface strip directly below
     * the horizon line to compute physically plausible surface-tinted cast shadows & bounce light.
     */
    fun analyzeRgbPixels(
        pixels: IntArray,
        width: Int,
        height: Int,
        horizonYFraction: Float? = null,
    ): RoomLightingProfile? {
        val count = width * height
        if (width < 4 || height < 4 || pixels.size < count) return null

        val luma = FloatArray(count)
        val hist = IntArray(256)
        var totalLuma = 0.0

        // Pass 1: per-pixel luminance + histogram for robust percentiles
        for (i in 0 until count) {
            val px = pixels[i]
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF
            val y = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f
            luma[i] = y
            totalLuma += y
            val bin = (y * 255f).roundToInt().coerceIn(0, 255)
            hist[bin]++
        }

        val meanLuma = (totalLuma / count.toDouble()).toFloat().coerceIn(0f, 1f)
        val p05Luma = percentileFromHistogram(hist, count, 0.05f)
        val p88Luma = percentileFromHistogram(hist, count, 0.88f)

        // Pass 2: 6x8 spatial grid for dominant key light direction, plus highlight/bounce/shadow tints
        val gridCols = 6
        val gridRows = 8
        val cellLumaSum = FloatArray(gridCols * gridRows)
        val cellCount = IntArray(gridCols * gridRows)

        var keyR = 0.0
        var keyG = 0.0
        var keyB = 0.0
        var keyCount = 0

        var bounceR = 0.0
        var bounceG = 0.0
        var bounceB = 0.0
        var bounceCount = 0

        var shadowR = 0.0
        var shadowG = 0.0
        var shadowB = 0.0
        var shadowCount = 0

        var wrapSumW = 0.0
        var wrapSumX = 0.0
        var wrapSumY = 0.0
        var wrapPixels = 0

        val upperLimitY = (height * 0.60f).roundToInt().coerceIn(1, height)
        val shadowCut = (p05Luma + 0.03f).coerceAtMost(0.24f)
        val keyCut = p88Luma.coerceAtLeast(meanLuma + 0.08f).coerceAtMost(0.96f)

        for (y in 0 until height) {
            val rowOffset = y * width
            val gy = ((y * gridRows) / height).coerceIn(0, gridRows - 1)
            val vNorm = (y + 0.5f) / height.toFloat()
            val inUpperZone = y < upperLimitY

            for (x in 0 until width) {
                val idx = rowOffset + x
                val px = pixels[idx]
                val r = (px ushr 16) and 0xFF
                val g = (px ushr 8) and 0xFF
                val b = px and 0xFF
                val yVal = luma[idx]

                val gx = ((x * gridCols) / width).coerceIn(0, gridCols - 1)
                val cellIdx = gy * gridCols + gx
                cellLumaSum[cellIdx] += yVal
                cellCount[cellIdx]++

                if (yVal >= keyCut) {
                    keyR += r
                    keyG += g
                    keyB += b
                    keyCount++
                }

                if (inUpperZone && yVal in 0.14f..0.82f) {
                    bounceR += r
                    bounceG += g
                    bounceB += b
                    bounceCount++
                }

                if (yVal <= shadowCut) {
                    shadowR += r
                    shadowG += g
                    shadowB += b
                    shadowCount++
                }

                // Bright backlight / lamp bloom detection in the upper title zone
                if (inUpperZone && yVal >= 0.85f) {
                    val weight = ((yVal - 0.85f) / 0.15f).coerceIn(0.05f, 1f).toDouble()
                    val uNorm = (x + 0.5f) / width.toFloat()
                    wrapSumW += weight
                    wrapSumX += uNorm * weight
                    wrapSumY += vNorm * weight
                    wrapPixels++
                }
            }
        }

        // Compute directional key-light vector from brightest grid cells
        var maxCellLuma = 0f
        var minCellLuma = 1f
        val cellAvg = FloatArray(gridCols * gridRows)
        for (i in cellAvg.indices) {
            val avg = if (cellCount[i] > 0) cellLumaSum[i] / cellCount[i].toFloat() else meanLuma
            cellAvg[i] = avg
            if (avg > maxCellLuma) maxCellLuma = avg
            if (avg < minCellLuma) minCellLuma = avg
        }

        val brightCellThreshold = meanLuma + (maxCellLuma - meanLuma) * 0.45f
        var dirSumW = 0f
        var dirSumX = 0f
        var dirSumY = 0f
        for (gy in 0 until gridRows) {
            val ny = ((gy + 0.5f) / gridRows.toFloat()) * 2f - 1f
            for (gx in 0 until gridCols) {
                val avg = cellAvg[gy * gridCols + gx]
                if (avg >= brightCellThreshold) {
                    val nx = ((gx + 0.5f) / gridCols.toFloat()) * 2f - 1f
                    val w = ((avg - brightCellThreshold) + 0.02f).let { it * it }
                    dirSumW += w
                    dirSumX += nx * w
                    dirSumY += ny * w
                }
            }
        }

        val rawDirX = if (dirSumW > 0f) (dirSumX / dirSumW).coerceIn(-1f, 1f) else 0f
        val rawDirY = if (dirSumW > 0f) (dirSumY / dirSumW).coerceIn(-1f, 1f) else -0.6f
        val dirLen = hypot(rawDirX.toDouble(), rawDirY.toDouble()).toFloat()
        val keyLightX = if (dirLen > 1f) rawDirX / dirLen else rawDirX
        val keyLightY = if (dirLen > 1f) rawDirY / dirLen else rawDirY
        val keyLightStrength = ((maxCellLuma - minCellLuma) / 0.65f).coerceIn(0.15f, 1f)

        // Normalize key highlight tint to full brightness so we extract clean color temperature
        val keyTintArgb = if (keyCount > 0) {
            val avgR = (keyR / keyCount).toFloat()
            val avgG = (keyG / keyCount).toFloat()
            val avgB = (keyB / keyCount).toFloat()
            val peak = maxOf(avgR, avgG, avgB).coerceAtLeast(1f)
            val normR = ((avgR / peak) * 255f).roundToInt().coerceIn(140, 255)
            val normG = ((avgG / peak) * 255f).roundToInt().coerceIn(140, 255)
            val normB = ((avgB / peak) * 255f).roundToInt().coerceIn(140, 255)
            packRgb(normR, normG, normB)
        } else {
            packRgb(255, 250, 242)
        }

        val ambientBounceArgb = if (bounceCount > 0) {
            val r = (bounceR / bounceCount).roundToInt().coerceIn(24, 240)
            val g = (bounceG / bounceCount).roundToInt().coerceIn(24, 240)
            val b = (bounceB / bounceCount).roundToInt().coerceIn(24, 240)
            packRgb(r, g, b)
        } else {
            packRgb(128, 128, 134)
        }

        // Camera black floor: lift harsh #000000 slightly toward the room's real dark tone
        // while capping luminance so text edges and 3D creases always retain crisp contrast
        val shadowFloorArgb = if (shadowCount > 0) {
            val rawR = (shadowR / shadowCount).toFloat()
            val rawG = (shadowG / shadowCount).toFloat()
            val rawB = (shadowB / shadowCount).toFloat()
            val shadowLuma = (0.2126f * rawR + 0.7152f * rawG + 0.0722f * rawB) / 255f
            val clampScale = if (shadowLuma > 0.16f) 0.16f / shadowLuma else 1f
            val r = (rawR * clampScale).roundToInt().coerceIn(12, 54)
            val g = (rawG * clampScale).roundToInt().coerceIn(12, 54)
            val b = (rawB * clampScale).roundToInt().coerceIn(12, 54)
            packRgb(r, g, b)
        } else {
            packRgb(18, 20, 26)
        }

        val upperPixelCount = (upperLimitY * width).coerceAtLeast(1)
        val wrapCoverage = wrapPixels.toFloat() / upperPixelCount.toFloat()
        val backlightWrapStrength = if (wrapCoverage >= 0.008f && wrapSumW > 0.0) {
            ((wrapCoverage / 0.10f).coerceIn(0f, 1f) * 0.85f + 0.15f).coerceIn(0f, 1f)
        } else {
            0f
        }
        val backlightWrapXNorm = if (wrapSumW > 0.0) (wrapSumX / wrapSumW).toFloat().coerceIn(0f, 1f) else 0.5f
        val backlightWrapYNorm = if (wrapSumW > 0.0) (wrapSumY / wrapSumW).toFloat().coerceIn(0f, 0.65f) else 0.15f

        // Estimate indoor camera grain via local Laplacian residual on smooth midtone patches
        var grainSum = 0.0
        var grainSamples = 0
        for (y in 1 until height - 1 step 2) {
            val row = y * width
            for (x in 1 until width - 1 step 2) {
                val c = luma[row + x]
                if (c < 0.12f || c > 0.85f) continue
                val nAvg = (luma[row + x - 1] + luma[row + x + 1] + luma[row - width + x] + luma[row + width + x]) * 0.25f
                val diff = abs(c - nAvg)
                // Ignore hard object edges (> 0.07); sample smooth wall/skin grain
                if (diff < 0.07f) {
                    grainSum += diff
                    grainSamples++
                }
            }
        }
        val meanResidual = if (grainSamples > 0) (grainSum / grainSamples).toFloat() else 0.01f
        val sensorGrainAmount = (meanResidual * 1.45f).coerceIn(0.010f, 0.045f)

        // Exposure harmony: gently dial back peak brightness in dim indoor rooms so text sits naturally
        val exposureScale = (0.87f + (meanLuma / 0.60f).coerceIn(0f, 1f) * 0.13f).coerceIn(0.87f, 1.0f)

        val (surfaceShadowTintArgb, surfaceBounceArgb) = sampleSurfaceStripColors(
            pixels = pixels,
            width = width,
            height = height,
            horizonYFraction = horizonYFraction,
            fallbackShadowArgb = shadowFloorArgb,
            fallbackBounceArgb = ambientBounceArgb,
        )

        return RoomLightingProfile(
            keyLightX = keyLightX,
            keyLightY = keyLightY,
            keyLightStrength = keyLightStrength,
            keyTintArgb = keyTintArgb,
            ambientBounceArgb = ambientBounceArgb,
            shadowFloorArgb = shadowFloorArgb,
            backlightWrapStrength = backlightWrapStrength,
            backlightWrapXNorm = backlightWrapXNorm,
            backlightWrapYNorm = backlightWrapYNorm,
            sensorGrainAmount = sensorGrainAmount,
            exposureScale = exposureScale,
            surfaceShadowTintArgb = surfaceShadowTintArgb,
            surfaceBounceArgb = surfaceBounceArgb,
        )
    }

    /**
     * Samples the horizontal surface band directly below [horizonYFraction] (or the lower third
     * when no horizon is provided) to derive:
     * 1. A darkened chromatic shadow tint matching the surface material (warm walnut on wood,
     *    cool slate on marble/concrete) rather than flat neutral gray.
     * 2. A soft surface bounce color for subtle light reflection onto the bottom of 3D letters.
     */
    internal fun sampleSurfaceStripColors(
        pixels: IntArray,
        width: Int,
        height: Int,
        horizonYFraction: Float?,
        fallbackShadowArgb: Int,
        fallbackBounceArgb: Int,
    ): Pair<Int, Int> {
        val anchorY = (horizonYFraction ?: 0.68f).coerceIn(0.15f, 0.92f)
        val yStart = ((anchorY + 0.012f) * height).roundToInt().coerceIn(0, height - 1)
        val yEnd = ((anchorY + 0.095f) * height).roundToInt().coerceIn(yStart + 1, height)
        val xStart = (width * 0.18f).roundToInt().coerceIn(0, width - 1)
        val xEnd = (width * 0.82f).roundToInt().coerceIn(xStart + 1, width)

        var sumR = 0.0
        var sumG = 0.0
        var sumB = 0.0
        var n = 0
        for (y in yStart until yEnd) {
            val row = y * width
            for (x in xStart until xEnd) {
                val px = pixels[row + x]
                sumR += (px ushr 16) and 0xFF
                sumG += (px ushr 8) and 0xFF
                sumB += px and 0xFF
                n++
            }
        }
        if (n <= 0) return fallbackShadowArgb to fallbackBounceArgb

        val avgR = (sumR / n).toFloat()
        val avgG = (sumG / n).toFloat()
        val avgB = (sumB / n).toFloat()

        // Preserve chromatic hue of the surface while compressing luminance into a deep shadow range
        val surfaceLuma = (0.2126f * avgR + 0.7152f * avgG + 0.0722f * avgB) / 255f
        val targetShadowLuma = 0.085f + (surfaceLuma * 0.045f)
        val darkenRatio = if (surfaceLuma > 0.01f) (targetShadowLuma / surfaceLuma).coerceIn(0.10f, 0.42f) else 0.25f

        val fbR = (fallbackShadowArgb ushr 16) and 0xFF
        val fbG = (fallbackShadowArgb ushr 8) and 0xFF
        val fbB = fallbackShadowArgb and 0xFF
        // Blend 65% surface-darkened hue + 35% global camera black floor for natural indoor shadows
        val shR = (avgR * darkenRatio * 0.65f + fbR * 0.35f).roundToInt().coerceIn(8, 62)
        val shG = (avgG * darkenRatio * 0.65f + fbG * 0.35f).roundToInt().coerceIn(8, 62)
        val shB = (avgB * darkenRatio * 0.65f + fbB * 0.35f).roundToInt().coerceIn(8, 62)

        val bounceR = avgR.roundToInt().coerceIn(24, 240)
        val bounceG = avgG.roundToInt().coerceIn(24, 240)
        val bounceB = avgB.roundToInt().coerceIn(24, 240)

        return packRgb(shR, shG, shB) to packRgb(bounceR, bounceG, bounceB)
    }

    private fun percentileFromHistogram(hist: IntArray, totalCount: Int, fraction: Float): Float {
        val target = (totalCount * fraction.coerceIn(0f, 1f)).roundToInt().coerceIn(0, totalCount)
        var acc = 0
        for (bin in 0..255) {
            acc += hist[bin]
            if (acc >= target) return bin / 255f
        }
        return 1f
    }

    private fun packRgb(r: Int, g: Int, b: Int): Int =
        (0xFF shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)
}
