package com.uppergrades.videoprodpro.domain

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.util.Log
import java.io.File
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.tan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A detected prominent horizontal line in the video frame (e.g., horizon, top of a wall,
 * balustrade, desk/counter/tabletop surface, or architectural moulding) expressed in normalized
 * top-to-bottom frame coordinates (`0f` = top edge, `1f` = bottom edge) along with its subtle
 * perspective angle ([tiltDeg], where negative slopes upward left-to-right and positive slopes
 * downward left-to-right).
 */
data class DetectedHorizontalLine(
    val yFraction: Float,
    val strength: Float,
    val label: String,
    val tiltDeg: Float = 0f,
    val isSurfaceBand: Boolean = false,
)

/**
 * Pure-JVM math for detecting dominant horizontal structural lines and flat tabletop/ledge
 * surfaces in a video frame while suppressing foreground person edges so Snap-to-Line locks onto
 * real room/outdoor geometry.
 */
object HorizonLineMath {
    const val MIN_SCAN_Y_FRACTION = 0.18f
    const val MAX_SCAN_Y_FRACTION = 0.82f
    private const val MIN_SEPARATION_FRACTION = 0.09f
    private const val CONTINUITY_EDGE_THRESHOLD = 0.055f
    private const val MAX_AUTO_TILT_DEG = 10f
    private const val AUTO_TILT_STEP_DEG = 0.5f

    /**
     * Analyzes an 8-bit grayscale luma buffer (`width * height`) and returns up to [maxCandidates]
     * distinct horizontal line / tabletop surface candidates ordered strongest-first.
     */
    fun detectCandidates(
        lumaBytes: ByteArray,
        width: Int,
        height: Int,
        personMask: SubjectMaskFrame? = null,
        maxCandidates: Int = 3,
    ): List<DetectedHorizontalLine> {
        if (width < 12 || height < 12 || lumaBytes.size < width * height || maxCandidates <= 0) {
            return emptyList()
        }

        val yStart = (height * MIN_SCAN_Y_FRACTION).roundToInt().coerceIn(2, height - 3)
        val yEnd = (height * MAX_SCAN_Y_FRACTION).roundToInt().coerceIn(yStart, height - 3)
        val xStart = (width * 0.04f).roundToInt().coerceIn(1, width - 2)
        val xEnd = (width * 0.96f).roundToInt().coerceIn(xStart + 1, width - 2)

        val horizEnergyGrid = FloatArray(width * height)
        val bgWeightGrid = FloatArray(width * height)
        val rawScores = FloatArray(height)
        val invNorm = 1f / (4f * 255f)

        val mask = personMask?.takeIf { it.width > 0 && it.height > 0 && it.alphaBytes.size >= it.width * it.height }

        val gridYStart = max(1, yStart - (height * 0.08f).roundToInt())
        val gridYEnd = min(height - 2, yEnd + (height * 0.12f).roundToInt())
        for (y in gridYStart..gridYEnd) {
            val rowAbove = (y - 1) * width
            val rowCurr = y * width
            val rowBelow = (y + 1) * width
            val maskRowOffset = if (mask != null) {
                val my = ((y.toFloat() / height.toFloat()) * mask.height).toInt().coerceIn(0, mask.height - 1)
                my * mask.width
            } else {
                0
            }

            var weightedEnergySum = 0f
            var weightSum = 0f
            var continuousWeight = 0f
            var currentRunWeight = 0f
            var bestRunWeight = 0f

            for (x in xStart..xEnd) {
                val bgWeight = if (mask != null) {
                    val mx = ((x.toFloat() / width.toFloat()) * mask.width).toInt().coerceIn(0, mask.width - 1)
                    val personAlpha = (mask.alphaBytes[maskRowOffset + mx].toInt() and 0xFF) / 255f
                    (1f - 0.88f * personAlpha).coerceIn(0.12f, 1f)
                } else {
                    1f
                }

                val tl = lumaBytes[rowAbove + x - 1].toInt() and 0xFF
                val tc = lumaBytes[rowAbove + x].toInt() and 0xFF
                val tr = lumaBytes[rowAbove + x + 1].toInt() and 0xFF
                val ml = lumaBytes[rowCurr + x - 1].toInt() and 0xFF
                val mr = lumaBytes[rowCurr + x + 1].toInt() and 0xFF
                val bl = lumaBytes[rowBelow + x - 1].toInt() and 0xFF
                val bc = lumaBytes[rowBelow + x].toInt() and 0xFF
                val br = lumaBytes[rowBelow + x + 1].toInt() and 0xFF

                val gy = abs((bl + 2 * bc + br) - (tl + 2 * tc + tr)) * invNorm
                val gx = abs((tr + 2 * mr + br) - (tl + 2 * ml + bl)) * invNorm
                // Reward clean horizontal/gently-sloped edges while suppressing vertical noise
                val horizEnergy = (gy - 0.48f * gx).coerceAtLeast(0f)

                val idx = rowCurr + x
                horizEnergyGrid[idx] = horizEnergy
                bgWeightGrid[idx] = bgWeight

                if (y in yStart..yEnd) {
                    weightedEnergySum += horizEnergy * bgWeight
                    weightSum += bgWeight
                    if (horizEnergy >= CONTINUITY_EDGE_THRESHOLD) {
                        continuousWeight += bgWeight
                        currentRunWeight += bgWeight
                        if (currentRunWeight > bestRunWeight) bestRunWeight = currentRunWeight
                    } else {
                        currentRunWeight = 0f
                    }
                }
            }

            if (y in yStart..yEnd && weightSum > 0.001f) {
                val meanEnergy = weightedEnergySum / weightSum
                val continuityFrac = (continuousWeight / weightSum).coerceIn(0f, 1f)
                val longestSpanFrac = (bestRunWeight / weightSum).coerceIn(0f, 1f)
                rawScores[y] = meanEnergy * (0.25f + 0.45f * continuityFrac + 0.30f * longestSpanFrac)
            }
        }

        fun scoreSlopedLine(centerY: Float, tiltDeg: Float): Float {
            val slope = tan(Math.toRadians(tiltDeg.toDouble())).toFloat()
            val centerX = width * 0.5f
            var weightedEnergySum = 0f
            var weightSum = 0f
            var continuousWeight = 0f
            var currentRunWeight = 0f
            var bestRunWeight = 0f
            for (x in xStart..xEnd) {
                val sy = (centerY + (x - centerX) * slope).roundToInt()
                if (sy < gridYStart || sy > gridYEnd) continue
                val idx = sy * width + x
                val e = horizEnergyGrid[idx]
                val w = bgWeightGrid[idx]
                weightedEnergySum += e * w
                weightSum += w
                if (e >= CONTINUITY_EDGE_THRESHOLD) {
                    continuousWeight += w
                    currentRunWeight += w
                    if (currentRunWeight > bestRunWeight) bestRunWeight = currentRunWeight
                } else {
                    currentRunWeight = 0f
                }
            }
            if (weightSum <= 0.001f) return 0f
            val meanEnergy = weightedEnergySum / weightSum
            val continuityFrac = (continuousWeight / weightSum).coerceIn(0f, 1f)
            val longestSpanFrac = (bestRunWeight / weightSum).coerceIn(0f, 1f)
            return meanEnergy * (0.25f + 0.45f * continuityFrac + 0.30f * longestSpanFrac)
        }

        // 3-row gentle smoothing to merge 1px aliased double-edges into a single crisp peak
        val smoothed = FloatArray(height)
        for (y in yStart..yEnd) {
            smoothed[y] = 0.25f * rawScores[y - 1] + 0.50f * rawScores[y] + 0.25f * rawScores[y + 1]
        }

        // Collect local maxima above a minimal signal floor
        val peaks = ArrayList<Pair<Int, Float>>()
        for (y in yStart..yEnd) {
            val s = smoothed[y]
            if (s <= 0.004f) continue
            if (s >= smoothed[y - 1] && s >= smoothed[y + 1]) {
                peaks += y to s
            }
        }
        if (peaks.isEmpty()) return emptyList()
        peaks.sortByDescending { it.second }

        val minSeparationPx = max(6, (height * MIN_SEPARATION_FRACTION).roundToInt())
        val selected = ArrayList<Pair<Int, Float>>(maxCandidates)
        for (candidate in peaks) {
            if (selected.size >= maxCandidates) break
            val tooClose = selected.any { abs(it.first - candidate.first) < minSeparationPx }
            if (!tooClose) {
                selected += candidate
            }
        }

        data class RefinedCandidate(
            val yPx: Float,
            val score: Float,
            val tiltDeg: Float,
            val isSurfaceBand: Boolean,
        )

        val refined = selected.map { (rowY, _) ->
            val levelScore = scoreSlopedLine(rowY.toFloat(), 0f)
            var bestY = rowY.toFloat()
            var bestTilt = 0f
            var bestScore = levelScore
            val steps = (MAX_AUTO_TILT_DEG / AUTO_TILT_STEP_DEG).roundToInt()
            for (s in -steps..steps) {
                val deg = s * AUTO_TILT_STEP_DEG
                if (abs(deg) < 0.01f) continue
                for (dy in -1..1) {
                    val testY = (rowY + dy).toFloat()
                    val sc = scoreSlopedLine(testY, deg)
                    // Require a clear improvement over level 0° so truly horizontal walls stay 0.0°
                    if (sc > bestScore && sc > levelScore * 1.06f) {
                        bestScore = sc
                        bestTilt = deg
                        bestY = testY
                    }
                }
            }

            // Detect tabletop / ironing-board / shelf flat surface bands: a strong far edge at
            // `bestY` followed 2%..10% lower by a parallel near edge with a calmer flat surface
            // between them. Seat the title ~55% onto the flat surface instead of perched on the far lip.
            val minBandPx = max(3, (height * 0.020f).roundToInt())
            val maxBandPx = max(minBandPx + 2, (height * 0.105f).roundToInt())
            var bestNearY: Int? = null
            var bestNearScore = 0f
            val farScore = bestScore.coerceAtLeast(0.0001f)
            for (band in minBandPx..maxBandPx) {
                val ny = bestY + band
                if (ny > height - 3f) break
                val nearScore = scoreSlopedLine(ny, bestTilt)
                if (nearScore >= farScore * 0.36f && nearScore > bestNearScore) {
                    // Verify the interior between far edge and near edge is calmer (a flat surface)
                    var interiorSum = 0f
                    var interiorCount = 0
                    val innerStart = max(1, (band * 0.28f).roundToInt())
                    val innerEnd = min(band - 1, (band * 0.72f).roundToInt())
                    for (off in innerStart..innerEnd) {
                        interiorSum += scoreSlopedLine(bestY + off, bestTilt)
                        interiorCount++
                    }
                    val interiorMean = if (interiorCount > 0) interiorSum / interiorCount else farScore
                    if (interiorMean < min(farScore, nearScore) * 0.58f) {
                        bestNearScore = nearScore
                        bestNearY = (bestY + band).roundToInt()
                    }
                }
            }

            val seatedY = if (bestNearY != null) {
                bestY + (bestNearY - bestY) * 0.55f
            } else {
                bestY
            }
            RefinedCandidate(
                yPx = seatedY,
                score = bestScore,
                tiltDeg = bestTilt,
                isSurfaceBand = bestNearY != null,
            )
        }.sortedByDescending { it.score }

        val maxScore = refined.firstOrNull()?.score?.coerceAtLeast(0.0001f) ?: 1f
        return refined.mapIndexed { idx, item ->
            val yFrac = (item.yPx / height.toFloat()).coerceIn(
                HookTitleConfig.MIN_HORIZON_Y_FRACTION,
                HookTitleConfig.MAX_HORIZON_Y_FRACTION,
            )
            DetectedHorizontalLine(
                yFraction = yFrac,
                strength = (item.score / maxScore).coerceIn(0f, 1f),
                label = "Line ${idx + 1}",
                tiltDeg = item.tiltDeg.coerceIn(
                    HookTitleConfig.MIN_HORIZON_TILT_DEG,
                    HookTitleConfig.MAX_HORIZON_TILT_DEG,
                ),
                isSurfaceBand = item.isSurfaceBand,
            )
        }
    }
}

enum class HorizonDragTarget {
    NONE,
    LEFT_HANDLE,
    RIGHT_HANDLE,
    CENTER_LINE,
}

data class HorizonLineEndpoints(
    val leftYFraction: Float,
    val rightYFraction: Float,
)

/**
 * Pure-JVM geometry & hit-testing math for the interactive **2-Point Drag Handles** on the
 * "Snap to Line" preview overlay. Keeps handles inset at `16%` and `84%` width so dragging them
 * never fights Android's system back-edge swipe gesture, and converts screen-space drags cleanly
 * into `(horizonLineYFraction, horizonLineTiltDeg)` matching [HookTitleRenderer] pixel-for-pixel.
 */
object HorizonHandleMath {
    const val LEFT_HANDLE_X_FRACTION = 0.16f
    const val RIGHT_HANDLE_X_FRACTION = 0.84f
    const val LEVEL_SNAP_THRESHOLD_DEG = 0.45f

    /** Computes the normalized Y fractions of the left and right handles for a given line pose. */
    fun endpointsFromLine(
        yFraction: Float,
        tiltDeg: Float,
        frameWidthPx: Float,
        frameHeightPx: Float,
    ): HorizonLineEndpoints {
        val safeW = frameWidthPx.coerceAtLeast(1f)
        val safeH = frameHeightPx.coerceAtLeast(1f)
        val clampedY = yFraction.coerceIn(
            HookTitleConfig.MIN_HORIZON_Y_FRACTION,
            HookTitleConfig.MAX_HORIZON_Y_FRACTION,
        )
        val clampedTilt = tiltDeg.coerceIn(
            HookTitleConfig.MIN_HORIZON_TILT_DEG,
            HookTitleConfig.MAX_HORIZON_TILT_DEG,
        )
        val halfSpanXFraction = (RIGHT_HANDLE_X_FRACTION - LEFT_HANDLE_X_FRACTION) * 0.5f
        val dyPx = (halfSpanXFraction * safeW) * tan(Math.toRadians(clampedTilt.toDouble())).toFloat()
        val dyFrac = dyPx / safeH
        return HorizonLineEndpoints(
            leftYFraction = (clampedY - dyFrac).coerceIn(0.05f, 0.95f),
            rightYFraction = (clampedY + dyFrac).coerceIn(0.05f, 0.95f),
        )
    }

    /**
     * Converts dragged `(leftYFraction, rightYFraction)` endpoints back into clamped
     * `(yFraction, tiltDeg)` with a gentle magnetic snap to `0°` when nearly level.
     */
    fun lineFromEndpoints(
        leftYFraction: Float,
        rightYFraction: Float,
        frameWidthPx: Float,
        frameHeightPx: Float,
    ): Pair<Float, Float> {
        val safeW = frameWidthPx.coerceAtLeast(1f)
        val safeH = frameHeightPx.coerceAtLeast(1f)
        val centerY = ((leftYFraction + rightYFraction) * 0.5f).coerceIn(
            HookTitleConfig.MIN_HORIZON_Y_FRACTION,
            HookTitleConfig.MAX_HORIZON_Y_FRACTION,
        )
        val dxPx = (RIGHT_HANDLE_X_FRACTION - LEFT_HANDLE_X_FRACTION) * safeW
        val dyPx = (rightYFraction - leftYFraction) * safeH
        val rawDeg = Math.toDegrees(atan2(dyPx.toDouble(), dxPx.toDouble())).toFloat()
        val snappedDeg = if (abs(rawDeg) < LEVEL_SNAP_THRESHOLD_DEG) {
            0f
        } else {
            rawDeg.coerceIn(
                HookTitleConfig.MIN_HORIZON_TILT_DEG,
                HookTitleConfig.MAX_HORIZON_TILT_DEG,
            )
        }
        return centerY to snappedDeg
    }

    /** Shifts the whole line vertically while preserving its exact angle. */
    fun shiftLineVertically(
        yFraction: Float,
        deltaYFraction: Float,
        tiltDeg: Float,
    ): Pair<Float, Float> {
        val nextY = (yFraction + deltaYFraction).coerceIn(
            HookTitleConfig.MIN_HORIZON_Y_FRACTION,
            HookTitleConfig.MAX_HORIZON_Y_FRACTION,
        )
        val clampedTilt = tiltDeg.coerceIn(
            HookTitleConfig.MIN_HORIZON_TILT_DEG,
            HookTitleConfig.MAX_HORIZON_TILT_DEG,
        )
        return nextY to clampedTilt
    }

    /**
     * Determines whether a touch at `(touchX, touchY)` grabbed the left handle, right handle,
     * the middle line segment, or missed.
     */
    fun hitTestHandle(
        touchX: Float,
        touchY: Float,
        leftPtX: Float,
        leftPtY: Float,
        rightPtX: Float,
        rightPtY: Float,
        handleHitRadiusPx: Float,
        lineHitTolerancePx: Float,
    ): HorizonDragTarget {
        val distLeft = hypot(touchX - leftPtX, touchY - leftPtY)
        val distRight = hypot(touchX - rightPtX, touchY - rightPtY)
        if (distLeft <= handleHitRadiusPx || distRight <= handleHitRadiusPx) {
            return if (distLeft <= distRight) {
                HorizonDragTarget.LEFT_HANDLE
            } else {
                HorizonDragTarget.RIGHT_HANDLE
            }
        }
        // Check perpendicular distance to the line segment between handles
        val dx = rightPtX - leftPtX
        val dy = rightPtY - leftPtY
        val lenSq = dx * dx + dy * dy
        if (lenSq > 1f) {
            val t = (((touchX - leftPtX) * dx + (touchY - leftPtY) * dy) / lenSq).coerceIn(0f, 1f)
            val projX = leftPtX + t * dx
            val projY = leftPtY + t * dy
            if (hypot(touchX - projX, touchY - projY) <= lineHitTolerancePx) {
                return HorizonDragTarget.CENTER_LINE
            }
        }
        return HorizonDragTarget.NONE
    }
}

/**
 * Extracts dominant horizontal lines (horizon, wall top, railing, counter) from a video clip
 * on-device so [HookTitlePosition.HORIZON] can automatically seat hook titles flush on real
 * scene geometry.
 */
object HorizonLineDetector {
    private const val TAG = "HorizonLineDetector"
    private const val TARGET_MAX_DIM_PX = 320

    suspend fun detectFromVideo(
        videoFile: File,
        sampleTimeMs: Long = 0L,
        personMask: SubjectMaskFrame? = null,
        maxCandidates: Int = 3,
    ): List<DetectedHorizontalLine> = withContext(Dispatchers.Default) {
        if (!videoFile.exists() || videoFile.length() <= 0L) return@withContext emptyList()
        val retriever = MediaMetadataRetriever()
        val bitmapParams = MediaMetadataRetriever.BitmapParams().apply {
            preferredConfig = Bitmap.Config.ARGB_8888
        }
        var frame: Bitmap? = null
        try {
            retriever.setDataSource(videoFile.absolutePath)
            val totalMs = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?: 0L
            val safeMs = if (totalMs > 40L) {
                sampleTimeMs.coerceIn(0L, totalMs - 20L)
            } else {
                0L
            }
            val targetUs = safeMs * 1_000L
            frame = retriever.getScaledFrameAtTime(
                targetUs,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                TARGET_MAX_DIM_PX,
                TARGET_MAX_DIM_PX,
                bitmapParams,
            ) ?: retriever.getFrameAtTime(
                targetUs,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
            )?.let { full ->
                val longest = max(full.width, full.height).coerceAtLeast(1)
                if (longest <= TARGET_MAX_DIM_PX) {
                    full
                } else {
                    val scale = TARGET_MAX_DIM_PX.toFloat() / longest.toFloat()
                    val tw = (full.width * scale).roundToInt().coerceAtLeast(32)
                    val th = (full.height * scale).roundToInt().coerceAtLeast(32)
                    val scaled = Bitmap.createScaledBitmap(full, tw, th, true)
                    if (scaled !== full && !full.isRecycled) full.recycle()
                    scaled
                }
            }
            val bmp = frame ?: return@withContext emptyList()
            val w = bmp.width
            val h = bmp.height
            val pixels = IntArray(w * h)
            bmp.getPixels(pixels, 0, w, 0, 0, w, h)
            val luma = ByteArray(w * h)
            for (i in pixels.indices) {
                val px = pixels[i]
                val r = (px ushr 16) and 0xFF
                val g = (px ushr 8) and 0xFF
                val b = px and 0xFF
                val y = ((77 * r + 150 * g + 29 * b) ushr 8).coerceIn(0, 255)
                luma[i] = y.toByte()
            }
            HorizonLineMath.detectCandidates(
                lumaBytes = luma,
                width = w,
                height = h,
                personMask = personMask,
                maxCandidates = maxCandidates,
            )
        } catch (t: Throwable) {
            Log.w(TAG, "Horizon line detection failed; using default line", t)
            emptyList()
        } finally {
            frame?.let { if (!it.isRecycled) it.recycle() }
            runCatching { retriever.release() }
        }
    }
}
