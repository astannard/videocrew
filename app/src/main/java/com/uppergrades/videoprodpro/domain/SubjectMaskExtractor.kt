package com.uppergrades.videoprodpro.domain

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.util.Log
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import java.io.File
import java.nio.ByteOrder
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Compact 8-bit foreground subject occlusion mask (`0` = background, `255` = solid foreground person)
 * for a single sampled video frame.
 */
data class SubjectMaskFrame(
    val width: Int,
    val height: Int,
    val alphaBytes: ByteArray,
) {
    fun sampleBilinearNormalized(u: Float, v: Float): Float {
        if (width <= 0 || height <= 0 || alphaBytes.size < width * height) return 0f
        if (u < 0f || u > 1f || v < 0f || v > 1f) return 0f

        val fx = (u * (width - 1)).coerceIn(0f, (width - 1).toFloat())
        val fy = (v * (height - 1)).coerceIn(0f, (height - 1).toFloat())
        val x0 = floor(fx).toInt()
        val y0 = floor(fy).toInt()
        val x1 = ceil(fx).toInt().coerceAtMost(width - 1)
        val y1 = ceil(fy).toInt().coerceAtMost(height - 1)
        val tx = fx - x0
        val ty = fy - y0

        val a00 = (alphaBytes[y0 * width + x0].toInt() and 0xFF) / 255f
        val a10 = (alphaBytes[y0 * width + x1].toInt() and 0xFF) / 255f
        val a01 = (alphaBytes[y1 * width + x0].toInt() and 0xFF) / 255f
        val a11 = (alphaBytes[y1 * width + x1].toInt() and 0xFF) / 255f

        val top = a00 + (a10 - a00) * tx
        val bottom = a01 + (a11 - a01) * tx
        return (top + (bottom - top) * ty).coerceIn(0f, 1f)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SubjectMaskFrame) return false
        return width == other.width &&
            height == other.height &&
            alphaBytes.contentEquals(other.alphaBytes)
    }

    override fun hashCode(): Int {
        var result = width
        result = 31 * result + height
        result = 31 * result + alphaBytes.contentHashCode()
        return result
    }
}

/**
 * Time-indexed sequence of foreground person masks spanning only the opening hook title window.
 */
data class SubjectMaskSequence(
    val frames: List<SubjectMaskFrame>,
    val frameIntervalMs: Long,
    val durationMs: Long,
) {
    val isEmpty: Boolean get() = frames.isEmpty()

    fun frameIndexAt(elapsedMs: Long): Int {
        if (frames.isEmpty()) return -1
        val safeInterval = frameIntervalMs.coerceAtLeast(1L)
        val clamped = elapsedMs.coerceAtLeast(0L)
        // Nearest-frame lookup (rounded instead of floored) eliminates half-step lag during walk-ins
        return ((clamped + safeInterval / 2L) / safeInterval).toInt().coerceIn(0, frames.lastIndex)
    }

    fun frameAt(elapsedMs: Long): SubjectMaskFrame? {
        val idx = frameIndexAt(elapsedMs)
        return if (idx in frames.indices) frames[idx] else null
    }
}

/**
 * Normalized `[0..1]` top-down video-space bounding rectangle where an overlay bitmap is drawn.
 */
data class NormalizedOverlayRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

/**
 * Pure-JVM image masking math used by the zero-shader Behind-Person 3D Depth Cutout.
 */
object SubjectMaskMath {
    const val DEFAULT_EDGE_LOW = 0.22f
    const val DEFAULT_EDGE_HIGH = 0.52f
    const val DEFAULT_TEMPORAL_WEIGHT = 0.68f
    const val DEFAULT_ATTACK_WEIGHT = 0.85f
    const val DEFAULT_DECAY_WEIGHT = 0.62f
    const val MIN_PERSON_COVERAGE_FRACTION = 0.012f

    /**
     * Suppresses tiny noise specks on empty-room frames (curtains/walls/lamps before the speaker
     * walks in) while passing any frame containing a real person through untouched.
     */
    fun applyEmptyRoomGate(
        confidence: FloatArray,
        strongThreshold: Float = 0.45f,
        minCoverageFraction: Float = MIN_PERSON_COVERAGE_FRACTION,
    ): FloatArray {
        if (confidence.isEmpty()) return confidence
        var strongPixels = 0
        for (v in confidence) {
            if (v >= strongThreshold) strongPixels++
        }
        val coverage = strongPixels.toFloat() / confidence.size.toFloat()
        return if (coverage < minCoverageFraction) {
            FloatArray(confidence.size)
        } else {
            confidence
        }
    }

    /** Hermite smoothstep mapping [x] across `[edge0, edge1]` into `[0f, 1f]`. */
    fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        if (edge1 <= edge0) return if (x >= edge1) 1f else 0f
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    /**
     * Temporally smooths raw foreground confidence buffers across consecutive sampled frames.
     * Supports asymmetric attack/decay so entering the frame snaps in quickly while brief
     * backlit glare dips on hair/forehead never pop the 3D text back in front of the speaker.
     */
    fun blendTemporalConfidence(
        previous: FloatArray?,
        current: FloatArray,
        currentWeight: Float = DEFAULT_TEMPORAL_WEIGHT,
        decayWeight: Float = currentWeight,
    ): FloatArray {
        val riseW = currentWeight.coerceIn(0f, 1f)
        val fallW = decayWeight.coerceIn(0f, 1f)
        if (previous == null || previous.size != current.size) {
            return current.copyOf()
        }
        val blended = FloatArray(current.size)
        for (i in current.indices) {
            val prev = previous[i]
            val curr = current[i]
            val w = if (curr >= prev) riseW else fallW
            blended[i] = (curr * w + prev * (1f - w)).coerceIn(0f, 1f)
        }
        return blended
    }

    /**
     * Zero-lag 3-frame centered anti-flicker filter for offline video assembly.
     *
     * Unlike causal IIR smoothing (which lags behind a fast walk-in by 1-2 frames), this passes
     * genuine entry and exit motion through with zero lag while healing single-frame backlit
     * glare dips (where both `previous` and `next` confirm the speaker is present) and damping
     * isolated single-frame noise spikes in an empty room.
     */
    fun stabilizeThreeFrame(
        previous: FloatArray?,
        current: FloatArray,
        next: FloatArray?,
        confirmThreshold: Float = 0.45f,
    ): FloatArray {
        if (previous == null || next == null || previous.size != current.size || next.size != current.size) {
            return current.copyOf()
        }
        val out = FloatArray(current.size)
        for (i in current.indices) {
            val prev = previous[i]
            val curr = current[i]
            val nxt = next[i]
            val bothStrong = if (prev < nxt) prev else nxt
            val eitherStrong = if (prev > nxt) prev else nxt
            out[i] = when {
                // Single-frame backlit glare dip while speaker is solidly present before & after
                bothStrong >= confirmThreshold && curr < bothStrong -> {
                    max(curr, bothStrong * 0.92f).coerceIn(0f, 1f)
                }
                // Isolated single-frame transient noise spike surrounded by empty background
                eitherStrong <= 0.12f && curr < 0.65f -> {
                    (curr * 0.45f).coerceIn(0f, 1f)
                }
                // Genuine motion (walk-in or walk-out) -> pass straight through with zero lag
                else -> curr.coerceIn(0f, 1f)
            }
        }
        return out
    }

    /**
     * Heals small backlit confidence dips inside the person's head/shoulders (e.g. ceiling lamp
     * flare) without bleeding into empty background walls or curtains.
     */
    fun fillBacklitForegroundHoles(
        confidence: FloatArray,
        width: Int,
        height: Int,
        neighborThreshold: Float = 0.40f,
    ): FloatArray {
        if (width < 3 || height < 3 || confidence.size < width * height) {
            return confidence
        }
        val out = confidence.copyOf()
        for (y in 1 until height - 1) {
            val row = y * width
            val rowAbove = row - width
            val rowBelow = row + width
            for (x in 1 until width - 1) {
                val idx = row + x
                val center = confidence[idx]
                if (center >= 0.75f) continue
                var strongCount = 0
                var sum = 0f
                val n0 = confidence[rowAbove + x - 1]
                val n1 = confidence[rowAbove + x]
                val n2 = confidence[rowAbove + x + 1]
                val n3 = confidence[row + x - 1]
                val n4 = confidence[row + x + 1]
                val n5 = confidence[rowBelow + x - 1]
                val n6 = confidence[rowBelow + x]
                val n7 = confidence[rowBelow + x + 1]
                if (n0 >= neighborThreshold) { strongCount++; sum += n0 }
                if (n1 >= neighborThreshold) { strongCount++; sum += n1 }
                if (n2 >= neighborThreshold) { strongCount++; sum += n2 }
                if (n3 >= neighborThreshold) { strongCount++; sum += n3 }
                if (n4 >= neighborThreshold) { strongCount++; sum += n4 }
                if (n5 >= neighborThreshold) { strongCount++; sum += n5 }
                if (n6 >= neighborThreshold) { strongCount++; sum += n6 }
                if (n7 >= neighborThreshold) { strongCount++; sum += n7 }
                // Only heal pixels surrounded on multiple sides by strong foreground
                if (strongCount >= 4) {
                    val healed = (sum / strongCount.toFloat()) * 0.94f
                    if (healed > center) {
                        out[idx] = healed.coerceIn(0f, 1f)
                    }
                }
            }
        }
        return out
    }

    /** Quantizes a smoothed `[0..1]` foreground confidence mask into soft-feathered 8-bit bytes. */
    fun quantizeFeatheredMask(
        confidence: FloatArray,
        edgeLow: Float = DEFAULT_EDGE_LOW,
        edgeHigh: Float = DEFAULT_EDGE_HIGH,
    ): ByteArray {
        val bytes = ByteArray(confidence.size)
        for (i in confidence.indices) {
            val soft = smoothstep(edgeLow, edgeHigh, confidence[i])
            bytes[i] = (soft * 255f).roundToInt().coerceIn(0, 255).toByte()
        }
        return bytes
    }

    /**
     * Maps Media3's OpenGL NDC anchor (`ndcAnchorX`, `ndcAnchorY` where `+1` is top) and scale
     * into top-down `[0..1]` video UV coordinates for the overlay bitmap.
     */
    fun computeOverlayNormalizedRect(
        overlayWidth: Int,
        overlayHeight: Int,
        videoWidth: Int,
        videoHeight: Int,
        ndcAnchorX: Float,
        ndcAnchorY: Float,
        scale: Float,
    ): NormalizedOverlayRect {
        val safeVideoW = videoWidth.coerceAtLeast(1).toFloat()
        val safeVideoH = videoHeight.coerceAtLeast(1).toFloat()
        val safeScale = scale.coerceAtLeast(0.01f)
        val centerU = (ndcAnchorX + 1f) * 0.5f
        val centerV = (1f - ndcAnchorY) * 0.5f
        val halfW = (overlayWidth * safeScale) / (2f * safeVideoW)
        val halfH = (overlayHeight * safeScale) / (2f * safeVideoH)
        return NormalizedOverlayRect(
            left = centerU - halfW,
            top = centerV - halfH,
            right = centerU + halfW,
            bottom = centerV + halfH,
        )
    }

    /**
     * Optional directional cast-shadow configuration that projects a soft shadow from the
     * foreground person's silhouette onto the 3D title letters behind them.
     */
    data class SubjectCastShadowConfig(
        val offsetU: Float,
        val offsetV: Float,
        val blurRadiusU: Float = 0.018f,
        val blurRadiusV: Float = 0.014f,
        val maxDarken: Float = 0.56f,
        val shadowFloorArgb: Int = 0xFF141820.toInt(),
    ) {
        companion object {
            fun fromRoomLighting(lighting: RoomLightingProfile?): SubjectCastShadowConfig {
                if (lighting == null) {
                    return SubjectCastShadowConfig(
                        offsetU = 0.012f,
                        offsetV = 0.016f,
                        shadowFloorArgb = 0xFF141820.toInt(),
                    )
                }
                val strength = lighting.keyLightStrength.coerceIn(0.20f, 1f)
                val offU = (-lighting.keyLightX * 0.028f * strength).coerceIn(-0.032f, 0.032f)
                val offV = (-lighting.keyLightY * 0.022f * strength + 0.008f).coerceIn(-0.014f, 0.028f)
                return SubjectCastShadowConfig(
                    offsetU = offU,
                    offsetV = offV,
                    shadowFloorArgb = lighting.shadowFloorArgb,
                )
            }
        }
    }

    /**
     * Zero-shader `DST_OUT` cutout: erases title ARGB pixels wherever [mask] reports foreground
     * subject pixels, letting the real video pixels of the person show cleanly in front of the
     * 3D text. When [shadowConfig] is supplied, also casts a soft directional shadow from the
     * person's head/shoulders onto the visible title letters behind them.
     */
    fun applySubjectCutoutToTitlePixels(
        basePixels: IntArray,
        outPixels: IntArray,
        overlayWidth: Int,
        overlayHeight: Int,
        mask: SubjectMaskFrame,
        overlayRect: NormalizedOverlayRect,
        shadowConfig: SubjectCastShadowConfig? = null,
    ) {
        val count = overlayWidth * overlayHeight
        if (overlayWidth <= 0 || overlayHeight <= 0 || basePixels.size < count || outPixels.size < count) {
            return
        }
        val spanU = overlayRect.right - overlayRect.left
        val spanV = overlayRect.bottom - overlayRect.top
        val invW = 1f / overlayWidth.toFloat()
        val invH = 1f / overlayHeight.toFloat()

        val hasShadow = shadowConfig != null && shadowConfig.maxDarken > 0.01f
        val shOffU = shadowConfig?.offsetU ?: 0f
        val shOffV = shadowConfig?.offsetV ?: 0f
        val shBlurU = shadowConfig?.blurRadiusU ?: 0.018f
        val shBlurV = shadowConfig?.blurRadiusV ?: 0.014f
        val shMaxDarken = shadowConfig?.maxDarken?.coerceIn(0f, 0.85f) ?: 0f
        val shFloorR = if (shadowConfig != null) (shadowConfig.shadowFloorArgb ushr 16) and 0xFF else 20
        val shFloorG = if (shadowConfig != null) (shadowConfig.shadowFloorArgb ushr 8) and 0xFF else 24
        val shFloorB = if (shadowConfig != null) shadowConfig.shadowFloorArgb and 0xFF else 32
        val aoRadU = shBlurU * 0.55f
        val aoRadV = shBlurV * 0.55f

        for (y in 0 until overlayHeight) {
            val v = overlayRect.top + (y + 0.5f) * invH * spanV
            val rowOffset = y * overlayWidth
            for (x in 0 until overlayWidth) {
                val idx = rowOffset + x
                val pixel = basePixels[idx]
                val baseAlpha = (pixel ushr 24) and 0xFF
                if (baseAlpha == 0) {
                    outPixels[idx] = 0
                    continue
                }
                val u = overlayRect.left + (x + 0.5f) * invW * spanU
                val occlusion = mask.sampleBilinearNormalized(u, v)
                if (occlusion >= 0.996f) {
                    outPixels[idx] = pixel and 0x00FFFFFF
                    continue
                }
                val newAlpha = if (occlusion <= 0.004f) {
                    baseAlpha
                } else {
                    (baseAlpha * (1f - occlusion)).roundToInt().coerceIn(0, 255)
                }

                if (!hasShadow) {
                    outPixels[idx] = (newAlpha shl 24) or (pixel and 0x00FFFFFF)
                } else {
                    // Directional cast shadow: sample mask shifted back toward the key light
                    val su = u - shOffU
                    val sv = v - shOffV
                    val dirShadow = mask.sampleBilinearNormalized(su, sv) * 0.32f +
                        mask.sampleBilinearNormalized(su - shBlurU, sv) * 0.17f +
                        mask.sampleBilinearNormalized(su + shBlurU, sv) * 0.17f +
                        mask.sampleBilinearNormalized(su, sv - shBlurV) * 0.17f +
                        mask.sampleBilinearNormalized(su, sv + shBlurV) * 0.17f

                    // Subtle contact ambient occlusion immediately hugging the silhouette rim
                    val aoShadow = (
                        mask.sampleBilinearNormalized(u - aoRadU, v) +
                            mask.sampleBilinearNormalized(u + aoRadU, v) +
                            mask.sampleBilinearNormalized(u, v - aoRadV) +
                            mask.sampleBilinearNormalized(u, v + aoRadV)
                        ) * 0.25f

                    val shadowFactor = ((dirShadow * 0.78f + aoShadow * 0.30f).coerceIn(0f, 1f)) * shMaxDarken
                    if (shadowFactor <= 0.01f) {
                        outPixels[idx] = (newAlpha shl 24) or (pixel and 0x00FFFFFF)
                    } else {
                        val r = (pixel ushr 16) and 0xFF
                        val g = (pixel ushr 8) and 0xFF
                        val b = pixel and 0xFF
                        val outR = (r + (shFloorR - r) * shadowFactor).roundToInt().coerceIn(0, 255)
                        val outG = (g + (shFloorG - g) * shadowFactor).roundToInt().coerceIn(0, 255)
                        val outB = (b + (shFloorB - b) * shadowFactor).roundToInt().coerceIn(0, 255)
                        outPixels[idx] = (newAlpha shl 24) or (outR shl 16) or (outG shl 8) or outB
                    }
                }
            }
        }
    }
}

/**
 * Extracts on-device **person-only** foreground masks across the opening hook title window
 * of Shot 1 using ML Kit Selfie Segmentation (`SINGLE_IMAGE_MODE`).
 *
 * Uses `SINGLE_IMAGE_MODE` (zero internal temporal drag during fast walk-ins) sampled at ~30 fps
 * with a zero-lag 3-frame centered anti-flicker filter so 3D text stays 100% unobstructed in an
 * empty room and tracks the speaker's head/shoulders frame-for-frame as they step in.
 */
class SubjectMaskExtractor(private val context: Context) {

    suspend fun extractForHookWindow(
        videoFile: File,
        clipTrimStartMs: Long,
        hookDurationMs: Long,
        onProgress: (Float) -> Unit = {},
    ): SubjectMaskSequence? = withContext(Dispatchers.Default) {
        if (!videoFile.exists() || videoFile.length() <= 0L) return@withContext null

        val safeDurationMs = hookDurationMs.coerceIn(
            HookTitleConfig.MIN_DURATION_MS,
            HookTitleConfig.MAX_DURATION_MS,
        )
        val frameIntervalMs = max(
            TARGET_FRAME_INTERVAL_MS,
            ceil(safeDurationMs.toDouble() / (MAX_SAMPLED_FRAMES - 1).toDouble()).toLong(),
        )
        val frameCount = ((safeDurationMs / frameIntervalMs).toInt() + 1).coerceIn(1, MAX_SAMPLED_FRAMES)

        val options = SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
            .build()
        val segmenter = try {
            Segmentation.getClient(options)
        } catch (t: Throwable) {
            Log.w(TAG, "ML Kit SelfieSegmentation client unavailable; falling back to front title", t)
            return@withContext null
        }

        val retriever = MediaMetadataRetriever()
        val bitmapParams = MediaMetadataRetriever.BitmapParams().apply {
            preferredConfig = Bitmap.Config.ARGB_8888
        }
        val masks = ArrayList<SubjectMaskFrame>(frameCount)

        // 3-frame rolling window for zero-lag centered anti-flicker stabilization
        var prevConf: FloatArray? = null
        var currConf: FloatArray? = null
        var currW = 0
        var currH = 0

        fun emitStabilized(prev: FloatArray?, curr: FloatArray, next: FloatArray?, w: Int, h: Int) {
            val stabilized = SubjectMaskMath.stabilizeThreeFrame(
                previous = prev,
                current = curr,
                next = next,
            )
            masks += SubjectMaskFrame(
                width = w,
                height = h,
                alphaBytes = SubjectMaskMath.quantizeFeatheredMask(stabilized),
            )
        }

        try {
            retriever.setDataSource(videoFile.absolutePath)
            val totalVideoDurationMs = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?: 0L
            val maxSeekMs = if (totalVideoDurationMs > 30L) totalVideoDurationMs - 16L else Long.MAX_VALUE

            for (i in 0 until frameCount) {
                ensureActive()
                val targetMs = (clipTrimStartMs + i * frameIntervalMs).coerceAtMost(maxSeekMs)
                val targetUs = targetMs * 1_000L
                val scaledFrame = retriever.getScaledFrameAtTime(
                    targetUs,
                    MediaMetadataRetriever.OPTION_CLOSEST,
                    MAX_MASK_DIMENSION_PX,
                    MAX_MASK_DIMENSION_PX,
                    bitmapParams,
                ) ?: retriever.getFrameAtTime(
                    targetUs,
                    MediaMetadataRetriever.OPTION_CLOSEST,
                )?.let { full ->
                    val resized = scaleToMaxDimension(full)
                    if (resized !== full && !full.isRecycled) full.recycle()
                    resized
                }

                var nextConf: FloatArray? = null
                var nextW = currW
                var nextH = currH

                if (scaledFrame != null) {
                    try {
                        val inputImage = InputImage.fromBitmap(scaledFrame, 0)
                        val segMask = segmenter.process(inputImage).await()
                        val maskW = segMask.width
                        val maskH = segMask.height
                        val expectedPixels = maskW * maskH
                        val byteBuffer = segMask.buffer
                        byteBuffer.order(ByteOrder.nativeOrder())
                        byteBuffer.rewind()
                        val floatBuffer = byteBuffer.asFloatBuffer()

                        if (expectedPixels > 0 && floatBuffer.remaining() >= expectedPixels) {
                            val rawConfidence = FloatArray(expectedPixels)
                            floatBuffer.get(rawConfidence)
                            val gated = SubjectMaskMath.applyEmptyRoomGate(rawConfidence)
                            nextConf = SubjectMaskMath.fillBacklitForegroundHoles(
                                confidence = gated,
                                width = maskW,
                                height = maskH,
                            )
                            nextW = maskW
                            nextH = maskH
                        }
                    } finally {
                        if (!scaledFrame.isRecycled) {
                            scaledFrame.recycle()
                        }
                    }
                }

                // Fallback to previous confidence if a single frame decode failed
                if (nextConf == null && currConf != null) {
                    nextConf = currConf.copyOf()
                }

                if (nextConf != null) {
                    if (currConf != null) {
                        emitStabilized(prevConf, currConf, nextConf, currW, currH)
                    }
                    prevConf = currConf
                    currConf = nextConf
                    currW = nextW
                    currH = nextH
                }

                onProgress((i + 1).toFloat() / frameCount.toFloat())
            }

            // Flush final buffered frame
            if (currConf != null) {
                emitStabilized(prevConf, currConf, null, currW, currH)
            }

            if (masks.isEmpty()) {
                null
            } else {
                SubjectMaskSequence(
                    frames = masks,
                    frameIntervalMs = frameIntervalMs,
                    durationMs = safeDurationMs,
                )
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Behind-person selfie mask extraction fell back to standard 3D title", t)
            null
        } finally {
            runCatching { retriever.release() }
            runCatching { segmenter.close() }
        }
    }

    private fun scaleToMaxDimension(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        val longest = max(w, h)
        if (longest <= MAX_MASK_DIMENSION_PX || w <= 0 || h <= 0) return source
        val scale = MAX_MASK_DIMENSION_PX.toFloat() / longest.toFloat()
        val targetW = (w * scale).roundToInt().coerceAtLeast(32)
        val targetH = (h * scale).roundToInt().coerceAtLeast(32)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    companion object {
        private const val TAG = "SubjectMaskExtractor"
        /** ~30 fps up to 8s (and adaptive beyond) so fast walk-ins track frame-for-frame. */
        private const val TARGET_FRAME_INTERVAL_MS = 33L
        private const val MAX_SAMPLED_FRAMES = 250
        private const val MAX_MASK_DIMENSION_PX = 320
    }
}
