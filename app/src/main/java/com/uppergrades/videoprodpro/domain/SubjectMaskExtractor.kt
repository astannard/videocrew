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
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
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
 * Multi-frame empty-room background reference model capturing both the per-pixel mean color
 * (`meanRgb`) and the per-pixel natural background motion/flicker range (`maxDev`) across up to
 * [maxFrames] empty lead-in frames.
 *
 * Recording per-pixel variance lets tripod outdoor shots ignore swaying tree branches/leaves
 * locally without disabling static background rescue for clothing (hats, caps, dark trousers).
 */
class EmptyRoomBackgroundModel(
    private val maxFrames: Int = DEFAULT_MAX_FRAMES,
) {
    private var width: Int = 0
    private var height: Int = 0
    private var sumR: IntArray? = null
    private var sumG: IntArray? = null
    private var sumB: IntArray? = null
    private var minR: IntArray? = null
    private var maxR: IntArray? = null
    private var minG: IntArray? = null
    private var maxG: IntArray? = null
    private var minB: IntArray? = null
    private var maxB: IntArray? = null
    private var meanRgb: IntArray? = null
    private var maxDev: FloatArray? = null

    var sampleCount: Int = 0
        private set

    fun addEmptyFrame(frameRgb: IntArray, width: Int, height: Int) {
        val total = width * height
        if (width <= 0 || height <= 0 || frameRgb.size < total) return
        if (sampleCount >= maxFrames && this.width == width && this.height == height) return

        if (sampleCount == 0 || this.width != width || this.height != height) {
            this.width = width
            this.height = height
            sumR = IntArray(total)
            sumG = IntArray(total)
            sumB = IntArray(total)
            minR = IntArray(total) { 255 }
            maxR = IntArray(total)
            minG = IntArray(total) { 255 }
            maxG = IntArray(total)
            minB = IntArray(total) { 255 }
            maxB = IntArray(total)
            meanRgb = IntArray(total)
            maxDev = FloatArray(total)
            sampleCount = 0
        }

        val sR = sumR!!
        val sG = sumG!!
        val sB = sumB!!
        val loR = minR!!
        val hiR = maxR!!
        val loG = minG!!
        val hiG = maxG!!
        val loB = minB!!
        val hiB = maxB!!
        val mean = meanRgb!!
        val dev = maxDev!!

        sampleCount++
        val count = sampleCount
        for (i in 0 until total) {
            val px = frameRgb[i]
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF
            sR[i] += r
            sG[i] += g
            sB[i] += b
            if (r < loR[i]) loR[i] = r
            if (r > hiR[i]) hiR[i] = r
            if (g < loG[i]) loG[i] = g
            if (g > hiG[i]) hiG[i] = g
            if (b < loB[i]) loB[i] = b
            if (b > hiB[i]) hiB[i] = b

            mean[i] = (0xFF shl 24) or
                ((sR[i] / count) shl 16) or
                ((sG[i] / count) shl 8) or
                (sB[i] / count)
            val dr = (hiR[i] - loR[i]).toFloat()
            val dg = (hiG[i] - loG[i]).toFloat()
            val db = (hiB[i] - loB[i]).toFloat()
            dev[i] = (0.30f * dr + 0.59f * dg + 0.11f * db) + max(dr, max(dg, db)) * 0.35f
        }
    }

    fun readyMeanRgb(width: Int, height: Int): IntArray? =
        if (sampleCount > 0 && this.width == width && this.height == height) meanRgb else null

    /**
     * Returns the per-pixel background motion envelope once at least 2 empty lead-in frames have
     * been observed (or `null` when only a single static plate exists).
     */
    fun readyMaxDev(width: Int, height: Int): FloatArray? =
        if (sampleCount >= 2 && this.width == width && this.height == height) maxDev else null

    companion object {
        const val DEFAULT_MAX_FRAMES = 24
    }
}

/** Inclusive pixel-space bounding box `[leftPx..rightPx] x [topPx..bottomPx]` for Pass-2 zoomed segmentation. */
data class PersonCropBox(
    val leftPx: Int,
    val topPx: Int,
    val rightPx: Int,
    val bottomPx: Int,
) {
    val widthPx: Int get() = (rightPx - leftPx + 1).coerceAtLeast(1)
    val heightPx: Int get() = (bottomPx - topPx + 1).coerceAtLeast(1)
}

/**
 * Pure-JVM image masking math used by the zero-shader Behind-Person 3D Depth Cutout.
 */
object SubjectMaskMath {
    const val DEFAULT_EDGE_LOW = 0.36f
    const val DEFAULT_EDGE_HIGH = 0.62f
    const val DEFAULT_TEMPORAL_WEIGHT = 0.68f
    const val DEFAULT_ATTACK_WEIGHT = 0.85f
    const val DEFAULT_DECAY_WEIGHT = 0.62f
    const val MIN_PERSON_COVERAGE_FRACTION = 0.012f

    /** Returns `true` when [confidence] contains fewer than [minCoverageFraction] strong person pixels. */
    fun isEmptyRoom(
        confidence: FloatArray,
        strongThreshold: Float = 0.45f,
        minCoverageFraction: Float = MIN_PERSON_COVERAGE_FRACTION,
    ): Boolean {
        if (confidence.isEmpty()) return true
        var strongPixels = 0
        for (v in confidence) {
            if (v >= strongThreshold) strongPixels++
        }
        return (strongPixels.toFloat() / confidence.size.toFloat()) < minCoverageFraction
    }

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
     * Person-shape gate against segmenter hallucinations.
     *
     * The selfie model can fire at full confidence on person-coloured background (e.g. an orange
     * beech hedge plus leaf litter) while the room is empty, which bites flickering holes out of a
     * behind-person title before anyone walks in. Real speakers are tall, upright blobs, or (in a
     * close-up) blobs cut off by the bottom of the frame, or tall blobs cut off by a side edge. This returns a `0/1` keep mask covering
     * only components that look like a person, grown by [growRadius] px so their soft edges survive;
     * everything else is cleared. Returns all zeros when nobody plausible is in frame.
     */
    fun personShapeKeepMask(
        confidence: FloatArray,
        width: Int,
        height: Int,
        threshold: Float = 0.5f,
        minAreaFraction: Float = 0.004f,
        minUprightAspect: Float = 1.3f,
        minUprightHeightFraction: Float = 0.28f,
        growRadius: Int = 6,
    ): FloatArray {
        val n = width * height
        val keep = FloatArray(n)
        if (n == 0 || confidence.size < n) return keep
        val labels = IntArray(n)
        val queue = IntArray(n)
        var nextLabel = 0
        var anyKept = false
        for (start in 0 until n) {
            if (labels[start] != 0 || confidence[start] <= threshold) continue
            nextLabel++
            labels[start] = nextLabel
            var head = 0
            var tail = 0
            queue[tail++] = start
            var minX = width
            var maxX = -1
            var minY = height
            var maxY = -1
            while (head < tail) {
                val cur = queue[head++]
                val cx = cur % width
                val cy = cur / width
                if (cx < minX) minX = cx
                if (cx > maxX) maxX = cx
                if (cy < minY) minY = cy
                if (cy > maxY) maxY = cy
                for (dy in -1..1) {
                    val ny = cy + dy
                    if (ny < 0 || ny >= height) continue
                    for (dx in -1..1) {
                        val nx = cx + dx
                        if (nx < 0 || nx >= width) continue
                        val ni = ny * width + nx
                        if (labels[ni] == 0 && confidence[ni] > threshold) {
                            labels[ni] = nextLabel
                            queue[tail++] = ni
                        }
                    }
                }
            }
            val area = tail
            val compW = (maxX - minX + 1).toFloat()
            val compH = (maxY - minY + 1).toFloat()
            val touchesBottom = maxY >= height - 2
            val upright = compH >= compW * minUprightAspect && compH >= height * minUprightHeightFraction
            // Speaker half in/out of shot at the left or right edge during a walk-in / walk-out
            val enteringFromSide = (minX <= 1 || maxX >= width - 2) &&
                compH >= compW && compH >= height * 0.2f
            if (area >= n * minAreaFraction && (upright || touchesBottom || enteringFromSide)) {
                anyKept = true
                for (k in 0 until tail) keep[queue[k]] = 1f
            }
        }
        if (!anyKept) return keep
        return separableExtreme(keep, width, height, growRadius, takeMax = true)
    }

    /**
     * Edge-band temporal stabilisation for the live export mask ("instant attack, eased release
     * only at the edge").
     *
     * Each frame is segmented independently, so the silhouette edge shimmers by a few pixels
     * frame-to-frame, which reads as flicker where the title meets the speaker. Wherever the mask
     * grows the new value is taken immediately (the title is never drawn over the person). Where it
     * shrinks *within [bandRadius] px of the current silhouette* it eases out by [releaseWeight]
     * per frame, which damps that shimmer. Anywhere further away it clears immediately, so a
     * speaker walking off never leaves a trailing hole in the title.
     */
    fun stabilizeMaskTemporally(
        previous: FloatArray?,
        current: FloatArray,
        width: Int,
        height: Int,
        releaseWeight: Float = 0.25f,
        bandRadius: Int = 2,
    ): FloatArray {
        if (previous == null || previous.size != current.size || current.size != width * height) {
            return current
        }
        val solid = FloatArray(current.size) { if (current[it] > 0.5f) 1f else 0f }
        val nearEdge = separableExtreme(solid, width, height, bandRadius, takeMax = true)
        val out = FloatArray(current.size)
        for (i in current.indices) {
            val c = current[i]
            val p = previous[i]
            out[i] = when {
                c >= p -> c
                nearEdge[i] > 0.5f -> p + (c - p) * releaseWeight
                else -> c
            }
        }
        return out
    }

    /**
     * Background-subtraction veto for segmenter hallucinations on a tripod shot.
     *
     * Next to a dark jacket the selfie model can be fully confident about sky/branches/ivy beside
     * the speaker's shoulder, punching a visible hole in a behind-person title. That background was
     * already visible before the speaker walked in ([plateRgb], learned from person-free frames), so:
     *  - pixels whose neighbourhood clearly differs from the plate ("changed", after removing the
     *    camera's global exposure drift and allowing for per-pixel flutter [plateMaxDev]) are the
     *    real speaker; a [changedGrow]-px band around them is always kept;
     *  - outside that band, mask pixels whose colour still matches the empty plate are removed;
     *  - unsure mask pixels (< [sureThreshold]) that match the plate are faded even inside the band.
     */
    fun suppressEmptyBackgroundMatches(
        mask: FloatArray,
        maskW: Int,
        maskH: Int,
        frameRgb: IntArray,
        plateRgb: IntArray,
        plateMaxDev: FloatArray?,
        rawCoarse: FloatArray,
        rgbW: Int,
        rgbH: Int,
        sureThreshold: Float = 0.85f,
        diffLow: Float = 15f,
        diffHigh: Float = 40f,
        changedThreshold: Float = 40f,
        changedBlur: Int = 2,
        changedGrow: Int = 1,
    ): FloatArray {
        val n = rgbW * rgbH
        if (mask.size != maskW * maskH || frameRgb.size < n || plateRgb.size < n || rawCoarse.size < n) {
            return mask
        }
        // Global exposure / white-balance drift from pixels that are certainly background. The
        // phone's auto-exposure darkens the shot once the speaker is in frame (≈15% on bright sky),
        // which is multiplicative, so fit gain + offset per channel (least squares) rather than a
        // plain offset — otherwise bright sky beside the shoulder looks "changed" and survives.
        val sumP = DoubleArray(3)
        val sumF = DoubleArray(3)
        val sumPP = DoubleArray(3)
        val sumPF = DoubleArray(3)
        var bgCount = 0
        for (i in 0 until n) {
            if (rawCoarse[i] >= 0.02f) continue
            val f = frameRgb[i]
            val p = plateRgb[i]
            for (c in 0 until 3) {
                val shift = 16 - 8 * c
                val pv = ((p ushr shift) and 0xFF).toDouble()
                val fv = ((f ushr shift) and 0xFF).toDouble()
                sumP[c] += pv; sumF[c] += fv; sumPP[c] += pv * pv; sumPF[c] += pv * fv
            }
            bgCount++
        }
        if (bgCount < n / 20) return mask
        val gain = FloatArray(3)
        val offset = FloatArray(3)
        for (c in 0 until 3) {
            val cnt = bgCount.toDouble()
            val den = cnt * sumPP[c] - sumP[c] * sumP[c]
            val g = if (den > 1e-6) ((cnt * sumPF[c] - sumP[c] * sumF[c]) / den) else 1.0
            val gc = g.coerceIn(0.6, 1.6)
            gain[c] = gc.toFloat()
            offset[c] = ((sumF[c] - gc * sumP[c]) / cnt).toFloat()
        }
        val diff = FloatArray(n)
        for (i in 0 until n) {
            val f = frameRgb[i]
            val p = plateRgb[i]
            var d = 0f
            for (c in 0 until 3) {
                val shift = 16 - 8 * c
                val pred = ((p ushr shift) and 0xFF) * gain[c] + offset[c]
                d += abs(((f ushr shift) and 0xFF) - pred)
            }
            val flutter = plateMaxDev?.getOrNull(i) ?: 0f
            diff[i] = d - 0.5f * flutter
        }
        val blurred = boxMean(diff, rgbW, rgbH, changedBlur)
        val changed = FloatArray(n) { if (blurred[it] > changedThreshold) 1f else 0f }
        val band = separableExtreme(changed, rgbW, rgbH, changedGrow, takeMax = true)

        val out = mask.copyOf()
        val sx = rgbW.toFloat() / maskW
        val sy = rgbH.toFloat() / maskH
        for (y in 0 until maskH) {
            val fy = ((y + 0.5f) * sy - 0.5f).coerceIn(0f, (rgbH - 1).toFloat())
            val y0 = fy.toInt()
            val y1 = min(y0 + 1, rgbH - 1)
            val ty = fy - y0
            for (x in 0 until maskW) {
                val i = y * maskW + x
                val m = out[i]
                if (m <= 0.01f) continue
                val fx = ((x + 0.5f) * sx - 0.5f).coerceIn(0f, (rgbW - 1).toFloat())
                val x0 = fx.toInt()
                val x1 = min(x0 + 1, rgbW - 1)
                val tx = fx - x0
                fun bl(a: FloatArray): Float {
                    val t = a[y0 * rgbW + x0] + (a[y0 * rgbW + x1] - a[y0 * rgbW + x0]) * tx
                    val bt = a[y1 * rgbW + x0] + (a[y1 * rgbW + x1] - a[y1 * rgbW + x0]) * tx
                    return t + (bt - t) * ty
                }
                val matchFade = smoothstep(diffLow, diffHigh, bl(diff))
                var v = m * max(bl(band), matchFade)
                if (v > 0.01f && v < sureThreshold) v *= matchFade
                out[i] = v
            }
        }
        return out
    }

    private fun boxMean(src: FloatArray, w: Int, h: Int, r: Int): FloatArray {
        if (r <= 0) return src.copyOf()
        val tmp = FloatArray(src.size)
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                var sum = 0f
                var cnt = 0
                for (k in (x - r).coerceAtLeast(0)..(x + r).coerceAtMost(w - 1)) { sum += src[row + k]; cnt++ }
                tmp[row + x] = sum / cnt
            }
        }
        val out = FloatArray(src.size)
        for (x in 0 until w) {
            for (y in 0 until h) {
                var sum = 0f
                var cnt = 0
                for (k in (y - r).coerceAtLeast(0)..(y + r).coerceAtMost(h - 1)) { sum += tmp[k * w + x]; cnt++ }
                out[y * w + x] = sum / cnt
            }
        }
        return out
    }

    /** Separable min (`takeMax = false`) or max filter with square radius [r]. */
    fun separableExtreme(src: FloatArray, w: Int, h: Int, r: Int, takeMax: Boolean): FloatArray {
        if (r <= 0) return src.copyOf()
        val tmp = FloatArray(src.size)
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                var m = if (takeMax) Float.NEGATIVE_INFINITY else Float.POSITIVE_INFINITY
                for (k in (x - r).coerceAtLeast(0)..(x + r).coerceAtMost(w - 1)) {
                    val v = src[row + k]
                    if (takeMax) { if (v > m) m = v } else if (v < m) m = v
                }
                tmp[row + x] = m
            }
        }
        val out = FloatArray(src.size)
        for (x in 0 until w) {
            for (y in 0 until h) {
                var m = if (takeMax) Float.NEGATIVE_INFINITY else Float.POSITIVE_INFINITY
                for (k in (y - r).coerceAtLeast(0)..(y + r).coerceAtMost(h - 1)) {
                    val v = tmp[k * w + x]
                    if (takeMax) { if (v > m) m = v } else if (v < m) m = v
                }
                out[y * w + x] = m
            }
        }
        return out
    }

    /**
     * Color-safe joint-bilateral RGB edge refinement for uncertain foreground boundaries.
     *
     * Snaps sleeve/shirt pixels that match adjacent solid foreground colors cleanly into solid
     * foreground, and suppresses dark/contrasting wall halos cleanly to `0f`—while NEVER eroding
     * a bright white sleeve into background when the wall behind it happens to be a similar bright
     * cream/off-white color.
     */
    fun refineMaskWithRgbEdges(
        confidence: FloatArray,
        rgbPixels: IntArray?,
        width: Int,
        height: Int,
        radius: Int = 2,
        colorSigma: Float = 26f,
    ): FloatArray {
        val total = width * height
        if (rgbPixels == null || width < 3 || height < 3 ||
            confidence.size < total || rgbPixels.size < total
        ) {
            return confidence
        }
        val out = confidence.copyOf()
        val invTwoSigmaSq = 1f / (2f * colorSigma * colorSigma)
        val safeRadius = radius.coerceIn(1, 3)

        for (y in 0 until height) {
            val row = y * width
            val yMin = (y - safeRadius).coerceAtLeast(0)
            val yMax = (y + safeRadius).coerceAtMost(height - 1)
            for (x in 0 until width) {
                val idx = row + x
                val centerConf = confidence[idx]
                if (centerConf <= 0.08f || centerConf >= 0.92f) continue

                val cPx = rgbPixels[idx]
                val cR = (cPx ushr 16) and 0xFF
                val cG = (cPx ushr 8) and 0xFF
                val cB = cPx and 0xFF

                val xMin = (x - safeRadius).coerceAtLeast(0)
                val xMax = (x + safeRadius).coerceAtMost(width - 1)

                var weightedSum = centerConf * 0.35f
                var weightTotal = 0.35f
                var fgSupport = 0f
                var bgSupport = 0f

                for (ny in yMin..yMax) {
                    val nRow = ny * width
                    for (nx in xMin..xMax) {
                        if (nx == x && ny == y) continue
                        val nIdx = nRow + nx
                        val nConf = confidence[nIdx]
                        val certainty = abs(nConf - 0.5f) * 2f
                        if (certainty < 0.25f) continue

                        val nPx = rgbPixels[nIdx]
                        val dr = ((nPx ushr 16) and 0xFF) - cR
                        val dg = ((nPx ushr 8) and 0xFF) - cG
                        val db = (nPx and 0xFF) - cB
                        val distSq = 0.30f * dr * dr + 0.59f * dg * dg + 0.11f * db * db
                        val colorWeight = exp(-distSq * invTwoSigmaSq)
                        val w = colorWeight * (0.25f + 0.75f * certainty)
                        weightedSum += nConf * w
                        weightTotal += w
                        if (nConf >= 0.55f) {
                            fgSupport += colorWeight
                        } else if (nConf <= 0.20f) {
                            bgSupport += colorWeight
                        }
                    }
                }

                if (weightTotal > 0.36f) {
                    val proposed = (weightedSum / weightTotal).coerceIn(0f, 1f)
                    // Protect white-on-white sleeves: only allow RGB refinement to pull a pixel
                    // DOWN toward background when nearby background color decisively dominates over
                    // nearby foreground color (e.g., a wall halo next to a contrasting shirt).
                    out[idx] = if (proposed < centerConf && fgSupport > 0.18f && bgSupport <= fgSupport * 2.2f) {
                        centerConf
                    } else {
                        proposed
                    }
                }
            }
        }
        return out
    }

    /**
     * Computes a padded person bounding box for Pass-2 high-resolution zoomed segmentation when
     * the speaker is distant / full-body (covering `< 68%` of the frame). Returns `null` on empty
     * rooms or close-up portraits where full-frame segmentation already has plenty of resolution.
     */
    fun computePersonCropBox(
        confidence: FloatArray,
        width: Int,
        height: Int,
        threshold: Float = 0.45f,
    ): PersonCropBox? {
        val total = width * height
        if (width < 16 || height < 16 || confidence.size < total) return null
        var minX = width
        var maxX = -1
        var minY = height
        var maxY = -1
        var count = 0
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                if (confidence[row + x] >= threshold) {
                    count++
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (count < (total * MIN_PERSON_COVERAGE_FRACTION).roundToInt().coerceAtLeast(12)) {
            return null
        }
        val boxW = (maxX - minX + 1).coerceAtLeast(1)
        val boxH = (maxY - minY + 1).coerceAtLeast(1)
        val padX = (boxW * 0.30f).roundToInt().coerceAtLeast(8)
        // Extra headroom above detected face so baseball caps/hats are comfortably inside Pass-2 crop
        val padTop = (boxH * 0.42f).roundToInt().coerceAtLeast(12)
        val padBottom = (boxH * 0.30f).roundToInt().coerceAtLeast(8)

        val left = (minX - padX).coerceAtLeast(0)
        val right = (maxX + padX).coerceAtMost(width - 1)
        val top = (minY - padTop).coerceAtLeast(0)
        val bottom = (maxY + padBottom).coerceAtMost(height - 1)

        val cropArea = (right - left + 1).toFloat() * (bottom - top + 1).toFloat()
        if (cropArea / total.toFloat() >= 0.68f) {
            return null
        }
        return PersonCropBox(leftPx = left, topPx = top, rightPx = right, bottomPx = bottom)
    }

    /**
     * Seamlessly merges a Pass-2 zoomed-in segmentation mask back into [fullConfidence] across
     * [cropBox] using bilinear sampling and a soft 6% border feather.
     */
    fun mergeZoomedCropConfidence(
        fullConfidence: FloatArray,
        fullWidth: Int,
        fullHeight: Int,
        cropBox: PersonCropBox,
        cropConfidence: FloatArray,
        cropWidth: Int,
        cropHeight: Int,
    ): FloatArray {
        val fullTotal = fullWidth * fullHeight
        val cropTotal = cropWidth * cropHeight
        if (fullConfidence.size < fullTotal || cropConfidence.size < cropTotal ||
            cropWidth < 4 || cropHeight < 4
        ) {
            return fullConfidence
        }
        var strongCropPx = 0
        for (i in 0 until cropTotal) {
            if (cropConfidence[i] >= 0.45f) strongCropPx++
        }
        // Guard against a failed Pass-2 crop erasing a valid Pass-1 detection
        if (strongCropPx.toFloat() / cropTotal.toFloat() < 0.03f) {
            return fullConfidence
        }

        val out = fullConfidence.copyOf()
        val boxW = cropBox.widthPx.toFloat()
        val boxH = cropBox.heightPx.toFloat()
        val maxCropX = cropWidth - 1
        val maxCropY = cropHeight - 1
        val feather = 0.06f

        fun borderWeight(t: Float): Float {
            val edgeDist = minOf(t, 1f - t)
            return if (edgeDist >= feather) 1f else (edgeDist / feather).coerceIn(0f, 1f)
        }

        val y0Clamped = cropBox.topPx.coerceIn(0, fullHeight - 1)
        val y1Clamped = cropBox.bottomPx.coerceIn(y0Clamped, fullHeight - 1)
        val x0Clamped = cropBox.leftPx.coerceIn(0, fullWidth - 1)
        val x1Clamped = cropBox.rightPx.coerceIn(x0Clamped, fullWidth - 1)

        for (y in y0Clamped..y1Clamped) {
            val cv = ((y - cropBox.topPx + 0.5f) / boxH).coerceIn(0f, 1f)
            val wy = borderWeight(cv)
            val fy = (cv * maxCropY).coerceIn(0f, maxCropY.toFloat())
            val sy0 = floor(fy).toInt()
            val sy1 = ceil(fy).toInt().coerceAtMost(maxCropY)
            val ty = fy - sy0
            val fullRow = y * fullWidth
            val cropRow0 = sy0 * cropWidth
            val cropRow1 = sy1 * cropWidth

            for (x in x0Clamped..x1Clamped) {
                val cu = ((x - cropBox.leftPx + 0.5f) / boxW).coerceIn(0f, 1f)
                val wx = borderWeight(cu)
                val w = minOf(wx, wy)
                val fx = (cu * maxCropX).coerceIn(0f, maxCropX.toFloat())
                val sx0 = floor(fx).toInt()
                val sx1 = ceil(fx).toInt().coerceAtMost(maxCropX)
                val tx = fx - sx0

                val c00 = cropConfidence[cropRow0 + sx0]
                val c10 = cropConfidence[cropRow0 + sx1]
                val c01 = cropConfidence[cropRow1 + sx0]
                val c11 = cropConfidence[cropRow1 + sx1]
                val topVal = c00 + (c10 - c00) * tx
                val botVal = c01 + (c11 - c01) * tx
                val zoomed = (topVal + (botVal - topVal) * ty).coerceIn(0f, 1f)

                val idx = fullRow + x
                out[idx] = if (w >= 0.99f) {
                    zoomed
                } else {
                    (fullConfidence[idx] * (1f - w) + zoomed * w).coerceIn(0f, 1f)
                }
            }
        }
        return out
    }

    /**
     * Fuses ML Kit person segmentation with a clean empty-room background reference plate when the
     * camera is static (e.g., tripod walk-in shots).
     *
     * - Automatically compensates for BOTH multiplicative outdoor auto-exposure gain and additive
     *   white-balance shifts, and safely becomes a no-op if the camera panned/moved (`medianBgDiff > 14`).
     * - When [backgroundMaxDev] (from [EmptyRoomBackgroundModel]) is provided, adapts per-pixel
     *   thresholds to natural outdoor wind/foliage movement instead of aborting the whole frame.
     * - Runs decoupled Head/Cap and Body/Legs geodesic BFS rescues anchored to ML Kit's confident
     *   person core while rejecting low-chroma cast ground/wall shadows (including deep sunlit dirt
     *   shadows) and disconnected background motion (e.g., a playing TV).
     */
    fun fuseWithEmptyRoomBackground(
        confidence: FloatArray,
        frameRgb: IntArray?,
        backgroundRgb: IntArray?,
        width: Int,
        height: Int,
        backgroundMaxDev: FloatArray? = null,
    ): FloatArray {
        val total = width * height
        if (frameRgb == null || backgroundRgb == null ||
            width < 4 || height < 4 ||
            confidence.size < total || frameRgb.size < total || backgroundRgb.size < total
        ) {
            return confidence
        }

        val maxDev = backgroundMaxDev?.takeIf { it.size >= total }

        // 1a. Estimate robust multiplicative auto-exposure ratio over confident background pixels
        var bgCount = 0
        val histFgLuma = IntArray(256)
        val histBgLuma = IntArray(256)
        for (i in 0 until total) {
            if (confidence[i] < 0.04f) {
                val fPx = frameRgb[i]
                val bPx = backgroundRgb[i]
                val fL = (0.30f * ((fPx ushr 16) and 0xFF) + 0.59f * ((fPx ushr 8) and 0xFF) + 0.11f * (fPx and 0xFF))
                    .roundToInt().coerceIn(0, 255)
                val bL = (0.30f * ((bPx ushr 16) and 0xFF) + 0.59f * ((bPx ushr 8) and 0xFF) + 0.11f * (bPx and 0xFF))
                    .roundToInt().coerceIn(0, 255)
                histFgLuma[fL]++
                histBgLuma[bL]++
                bgCount++
            }
        }
        if (bgCount < (total * 0.15f).roundToInt().coerceAtLeast(16)) {
            return confidence
        }
        fun medianBin(hist: IntArray, count: Int): Float {
            val half = count / 2
            var acc = 0
            for (bin in hist.indices) {
                acc += hist[bin]
                if (acc >= half) return bin.toFloat()
            }
            return 0f
        }
        val medFgLuma = medianBin(histFgLuma, bgCount)
        val medBgLuma = medianBin(histBgLuma, bgCount)
        val lumaScale = if (medBgLuma >= 24f && abs(medFgLuma - medBgLuma) >= 4f) {
            (medFgLuma / medBgLuma).coerceIn(0.75f, 1.35f)
        } else {
            1f
        }

        // 1b. Estimate residual per-channel white-balance offset after multiplicative exposure scale
        val histDr = IntArray(511)
        val histDg = IntArray(511)
        val histDb = IntArray(511)
        for (i in 0 until total) {
            if (confidence[i] < 0.04f) {
                val fPx = frameRgb[i]
                val bPx = backgroundRgb[i]
                val bR = (((bPx ushr 16) and 0xFF) * lumaScale).coerceIn(0f, 255f)
                val bG = (((bPx ushr 8) and 0xFF) * lumaScale).coerceIn(0f, 255f)
                val bB = ((bPx and 0xFF) * lumaScale).coerceIn(0f, 255f)
                val dr = (((fPx ushr 16) and 0xFF) - bR).roundToInt().coerceIn(-255, 255)
                val dg = (((fPx ushr 8) and 0xFF) - bG).roundToInt().coerceIn(-255, 255)
                val db = ((fPx and 0xFF) - bB).roundToInt().coerceIn(-255, 255)
                histDr[dr + 255]++
                histDg[dg + 255]++
                histDb[db + 255]++
            }
        }
        fun medianShift(hist: IntArray, count: Int): Float {
            val half = count / 2
            var acc = 0
            for (bin in 0..510) {
                acc += hist[bin]
                if (acc >= half) return (bin - 255).toFloat()
            }
            return 0f
        }
        val gainDr = medianShift(histDr, bgCount).coerceIn(-40f, 40f)
        val gainDg = medianShift(histDg, bgCount).coerceIn(-40f, 40f)
        val gainDb = medianShift(histDb, bgCount).coerceIn(-40f, 40f)

        // 2. Compute exposure-compensated per-pixel diff and check camera stability
        val diffFromBg = FloatArray(total)
        val hist = IntArray(256)
        val quietHist = if (maxDev != null) IntArray(256) else null
        var quietBgCount = 0
        for (i in 0 until total) {
            val fPx = frameRgb[i]
            val bPx = backgroundRgb[i]
            val expR = (((bPx ushr 16) and 0xFF) * lumaScale + gainDr).coerceIn(0f, 255f)
            val expG = (((bPx ushr 8) and 0xFF) * lumaScale + gainDg).coerceIn(0f, 255f)
            val expB = ((bPx and 0xFF) * lumaScale + gainDb).coerceIn(0f, 255f)
            val dr = abs(((fPx ushr 16) and 0xFF) - expR)
            val dg = abs(((fPx ushr 8) and 0xFF) - expG)
            val db = abs((fPx and 0xFF) - expB)
            val d = (0.30f * dr + 0.59f * dg + 0.11f * db) + max(dr, max(dg, db)) * 0.35f
            diffFromBg[i] = d
            if (confidence[i] < 0.04f) {
                val bin = d.roundToInt().coerceIn(0, 255)
                hist[bin]++
                if (quietHist != null && maxDev != null && maxDev[i] <= 18f) {
                    quietHist[bin]++
                    quietBgCount++
                }
            }
        }
        var acc = 0
        var medianBgDiff = 255
        var p85BgDiff = 255
        val halfBg = bgCount / 2
        val p85Bg = (bgCount * 85) / 100
        for (bin in 0..255) {
            acc += hist[bin]
            if (medianBgDiff == 255 && acc >= halfBg) {
                medianBgDiff = bin
            }
            if (p85BgDiff == 255 && acc >= p85Bg) {
                p85BgDiff = bin
                break
            }
        }
        // Camera panned/shifted -> always bail out
        if (medianBgDiff > 14) {
            return confidence
        }
        if (maxDev != null) {
            // Confirm static parts of the outdoor/indoor scene stayed locked on tripod
            if (quietHist != null && quietBgCount >= 16) {
                var qAcc = 0
                var quietMedian = 255
                val qHalf = quietBgCount / 2
                for (bin in 0..255) {
                    qAcc += quietHist[bin]
                    if (qAcc >= qHalf) {
                        quietMedian = bin
                        break
                    }
                }
                if (quietMedian > 14) return confidence
            }
        } else if (p85BgDiff > 22) {
            // Single-frame plate without wind-variance map -> bail out on windy outdoor scenes
            return confidence
        }

        val out = confidence.copyOf()

        // 3. Rule A: Boost weak/moderate ML Kit person pixels strongly confirmed by background diff.
        //    Rule C: Suppress faint ML Kit halo pixels that still match the unchanged empty room.
        for (i in 0 until total) {
            val c = out[i]
            val d = diffFromBg[i]
            val noiseFloor = if (maxDev != null) {
                (maxDev[i] * 2.2f + 16f).coerceAtLeast(26f)
            } else {
                26f
            }
            if (c >= 0.12f && c < 0.88f && d >= noiseFloor) {
                val boost = 0.46f + 0.48f * smoothstep(noiseFloor, noiseFloor + 26f, d)
                if (boost > c) out[i] = boost.coerceIn(0f, 0.95f)
            } else if (c > 0.02f && c < 0.52f && d < 10f) {
                out[i] = (c * 0.15f).coerceIn(0f, 1f)
            }
        }

        // 4. Rule B: Short-range (3px) color-contiguous sleeve/wrist/hand rescue connected to
        //    confident person pixels. Bridges bites ML Kit drops on outstretched white sleeves
        //    without bleeding outward into outdoor shadows or textured walls.
        val maxColorDistSq = 28f * 28f
        val dxs = intArrayOf(-1, 0, 1, -1, 1, -1, 0, 1)
        val dys = intArrayOf(-1, -1, -1, 0, 0, 1, 1, 1)
        repeat(3) {
            var changed = false
            val snapshot = out.copyOf()
            for (y in 1 until height - 1) {
                val row = y * width
                for (x in 1 until width - 1) {
                    val idx = row + x
                    if (snapshot[idx] >= 0.65f) continue
                    val d = diffFromBg[idx]
                    val minDiff = if (maxDev != null) {
                        max(28f, maxDev[idx] * 2.2f + 18f)
                    } else {
                        28f
                    }
                    if (d < minDiff) continue

                    val cPx = frameRgb[idx]
                    val cR = (cPx ushr 16) and 0xFF
                    val cG = (cPx ushr 8) and 0xFF
                    val cB = cPx and 0xFF
                    var bestNeighbor = 0f
                    for (k in 0 until 8) {
                        val nIdx = (y + dys[k]) * width + (x + dxs[k])
                        val nConf = snapshot[nIdx]
                        if (nConf < 0.62f) continue
                        val nPx = frameRgb[nIdx]
                        val dr = ((nPx ushr 16) and 0xFF) - cR
                        val dg = ((nPx ushr 8) and 0xFF) - cG
                        val db = (nPx and 0xFF) - cB
                        val distSq = 0.30f * dr * dr + 0.59f * dg * dg + 0.11f * db * db
                        if (distSq <= maxColorDistSq && nConf > bestNeighbor) {
                            bestNeighbor = nConf
                        }
                    }
                    if (bestNeighbor >= 0.62f) {
                        val rescued = (0.78f + 0.14f * smoothstep(minDiff, minDiff + 30f, d)).coerceAtMost(0.92f)
                        if (rescued > out[idx]) {
                            out[idx] = rescued
                            changed = true
                        }
                    }
                }
            }
            if (!changed) return@repeat
        }

        // 5. Rule D: Decoupled Geodesic Connected-Component Person Rescue (Zone 1 Head/Cap + Zone 2 Body/Legs).
        var coreMinX = width
        var coreMaxX = -1
        var coreMinY = height
        var coreMaxY = -1
        var coreCount = 0
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                if (confidence[row + x] >= 0.72f) {
                    coreCount++
                    if (x < coreMinX) coreMinX = x
                    if (x > coreMaxX) coreMaxX = x
                    if (y < coreMinY) coreMinY = y
                    if (y > coreMaxY) coreMaxY = y
                }
            }
        }
        if (coreCount < 12) return out

        val coreW = (coreMaxX - coreMinX + 1).coerceAtLeast(1)
        val coreH = (coreMaxY - coreMinY + 1).coerceAtLeast(1)

        // Rejects low-chroma darkened cast shadows (including deep sunlit dirt/moss shadows up to
        // diff ~130) while preserving dark trousers (lumaRatio < 0.34 or blue/grey chromatic shift)
        // and hats/caps against sky (strong chromaticity shift).
        fun isLikelyCastShadow(idx: Int, d: Float): Boolean {
            if (confidence[idx] >= 0.20f || d >= 130f) return false
            val fPx = frameRgb[idx]
            val bPx = backgroundRgb[idx]
            val fR = ((fPx ushr 16) and 0xFF).toFloat()
            val fG = ((fPx ushr 8) and 0xFF).toFloat()
            val fB = (fPx and 0xFF).toFloat()
            val expR = (((bPx ushr 16) and 0xFF) * lumaScale + gainDr).coerceIn(0f, 255f)
            val expG = (((bPx ushr 8) and 0xFF) * lumaScale + gainDg).coerceIn(0f, 255f)
            val expB = ((bPx and 0xFF) * lumaScale + gainDb).coerceIn(0f, 255f)
            val bgLuma = 0.30f * expR + 0.59f * expG + 0.11f * expB
            val fgLuma = 0.30f * fR + 0.59f * fG + 0.11f * fB
            if (bgLuma <= 14f || fgLuma >= bgLuma - 8f) return false
            val lumaRatio = fgLuma / bgLuma
            if (lumaRatio < 0.34f || lumaRatio > 0.92f) return false
            val chromaDiff = 0.30f * abs(fR - expR * lumaRatio) +
                0.59f * abs(fG - expG * lumaRatio) +
                0.11f * abs(fB - expB * lumaRatio)
            return chromaDiff < 16f
        }

        val queue = IntArray(total)

        // Zone 1: Dedicated Head / Baseball Cap / Hat Rescue directly above the speaker's face.
        // Runs in a tight head-sized box so lower-body ground shadows can NEVER revert cap rescue.
        val headSampleBottomY = (coreMinY + (coreH * 0.18f).roundToInt().coerceAtLeast(3))
            .coerceAtMost(coreMaxY)
        var headMinX = width
        var headMaxX = -1
        for (y in coreMinY..headSampleBottomY) {
            val row = y * width
            for (x in coreMinX..coreMaxX) {
                if (confidence[row + x] >= 0.68f) {
                    if (x < headMinX) headMinX = x
                    if (x > headMaxX) headMaxX = x
                }
            }
        }
        if (headMaxX >= headMinX) {
            val headW = (headMaxX - headMinX + 1).coerceAtLeast(4)
            val capPadX = (headW * 0.55f).roundToInt().coerceAtLeast(4)
            val capMinX = (headMinX - capPadX).coerceAtLeast(0)
            val capMaxX = (headMaxX + capPadX).coerceAtMost(width - 1)
            val capMinY = (coreMinY - (headW * 0.95f).roundToInt().coerceAtLeast(6)).coerceAtLeast(0)
            val capMaxY = (coreMinY + (headW * 0.45f).roundToInt().coerceAtLeast(4)).coerceAtMost(height - 1)

            val capVisited = BooleanArray(total)
            var capHead = 0
            var capTail = 0
            for (y in capMinY..capMaxY) {
                val row = y * width
                for (x in capMinX..capMaxX) {
                    val idx = row + x
                    if (out[idx] >= 0.55f) {
                        capVisited[idx] = true
                        queue[capTail++] = idx
                    }
                }
            }
            val capBoxArea = (capMaxX - capMinX + 1) * (capMaxY - capMinY + 1)
            val capMaxRescued = (capBoxArea * 0.72f).roundToInt().coerceAtLeast(24)
            val preCapSnapshot = out.copyOf()
            var capRescued = 0
            var capOverflow = false
            while (capHead < capTail) {
                val cur = queue[capHead++]
                val cx = cur % width
                val cy = cur / width
                for (k in 0 until 8) {
                    val nx = cx + dxs[k]
                    val ny = cy + dys[k]
                    if (nx < capMinX || nx > capMaxX || ny < capMinY || ny > capMaxY) continue
                    val nIdx = ny * width + nx
                    if (capVisited[nIdx]) continue

                    val d = diffFromBg[nIdx]
                    val localFloor = if (maxDev != null) {
                        val dev = maxDev[nIdx]
                        if (dev > 45f) {
                            dev * 2.6f + 24f
                        } else {
                            max(28f, dev * 2.0f + 16f)
                        }
                    } else {
                        30f
                    }
                    if (d < localFloor || isLikelyCastShadow(nIdx, d)) continue

                    capVisited[nIdx] = true
                    capRescued++
                    if (capRescued > capMaxRescued) {
                        capOverflow = true
                        break
                    }
                    val rescued = (0.86f + 0.10f * smoothstep(localFloor, localFloor + 26f, d)).coerceAtMost(0.96f)
                    if (rescued > out[nIdx]) {
                        out[nIdx] = rescued
                    }
                    queue[capTail++] = nIdx
                }
                if (capOverflow) break
            }
            if (capOverflow) {
                preCapSnapshot.copyInto(out)
            }
        }

        // Zone 2: Torso / Arms / Dark Trousers Rescue anchored to confident body pixels.
        val padX = (coreW * 0.42f).roundToInt().coerceAtLeast(4)
        val padTop = (coreH * 0.30f).roundToInt().coerceAtLeast(4)
        val roiMinX = (coreMinX - padX).coerceAtLeast(0)
        val roiMaxX = (coreMaxX + padX).coerceAtMost(width - 1)
        val roiMinY = (coreMinY - padTop).coerceAtLeast(0)
        val roiMaxY = (coreMaxY + (coreH * 0.65f).roundToInt().coerceAtLeast(6)).coerceAtMost(height - 1)

        val visited = BooleanArray(total)
        var head = 0
        var tail = 0
        for (y in roiMinY..roiMaxY) {
            val row = y * width
            for (x in roiMinX..roiMaxX) {
                val idx = row + x
                if (out[idx] >= 0.72f) {
                    visited[idx] = true
                    queue[tail++] = idx
                }
            }
        }

        val preBodyBfsSnapshot = out.copyOf()
        val maxRescuedPixels = (total * 0.25f).roundToInt().coerceAtLeast(64)
        var rescuedPixels = 0

        while (head < tail) {
            val cur = queue[head++]
            val cx = cur % width
            val cy = cur / width
            for (k in 0 until 8) {
                val nx = cx + dxs[k]
                val ny = cy + dys[k]
                if (nx < roiMinX || nx > roiMaxX || ny < roiMinY || ny > roiMaxY) continue
                val nIdx = ny * width + nx
                if (visited[nIdx]) continue

                val d = diffFromBg[nIdx]
                val localFloor = if (maxDev != null) {
                    val dev = maxDev[nIdx]
                    if (dev > 42f) {
                        dev * 2.8f + 28f
                    } else {
                        max(36f, dev * 2.4f + 22f)
                    }
                } else {
                    38f
                }
                if (d < localFloor || isLikelyCastShadow(nIdx, d)) continue

                visited[nIdx] = true
                rescuedPixels++
                if (rescuedPixels > maxRescuedPixels) {
                    // Safety ceiling: revert Zone 2 only while preserving Zone 1 cap rescue
                    return preBodyBfsSnapshot
                }
                val rescued = (0.82f + 0.12f * smoothstep(localFloor, localFloor + 30f, d)).coerceAtMost(0.94f)
                if (rescued > out[nIdx]) {
                    out[nIdx] = rescued
                }
                queue[tail++] = nIdx
            }
        }

        return out
    }

    /**
     * Heals small backlit or bright-white-clothing confidence dips inside the person's
     * head/torso/sleeves—including narrow bites across thin outstretched forearms—without bleeding
     * outward into empty background walls or curtains.
     */
    fun fillBacklitForegroundHoles(
        confidence: FloatArray,
        width: Int,
        height: Int,
        neighborThreshold: Float = 0.38f,
        passes: Int = 2,
    ): FloatArray {
        if (width < 3 || height < 3 || confidence.size < width * height) {
            return confidence
        }
        val safePasses = passes.coerceIn(1, 3)
        var current = confidence
        repeat(safePasses) {
            val out = current.copyOf()
            for (y in 1 until height - 1) {
                val row = y * width
                val rowAbove = row - width
                val rowBelow = row + width
                for (x in 1 until width - 1) {
                    val idx = row + x
                    val center = current[idx]
                    if (center >= 0.78f) continue
                    var strongCount = 0
                    var sum = 0f
                    val n0 = current[rowAbove + x - 1]
                    val n1 = current[rowAbove + x]
                    val n2 = current[rowAbove + x + 1]
                    val n3 = current[row + x - 1]
                    val n4 = current[row + x + 1]
                    val n5 = current[rowBelow + x - 1]
                    val n6 = current[rowBelow + x]
                    val n7 = current[rowBelow + x + 1]
                    if (n0 >= neighborThreshold) { strongCount++; sum += n0 }
                    if (n1 >= neighborThreshold) { strongCount++; sum += n1 }
                    if (n2 >= neighborThreshold) { strongCount++; sum += n2 }
                    if (n3 >= neighborThreshold) { strongCount++; sum += n3 }
                    if (n4 >= neighborThreshold) { strongCount++; sum += n4 }
                    if (n5 >= neighborThreshold) { strongCount++; sum += n5 }
                    if (n6 >= neighborThreshold) { strongCount++; sum += n6 }
                    if (n7 >= neighborThreshold) { strongCount++; sum += n7 }

                    // Also bridge narrow 1-3px bites across thin sleeves/wrists where confident
                    // foreground sits on opposite sides (left+right or top+bottom).
                    val leftStrong = max(n3, if (x >= 2) current[row + x - 2] else 0f)
                    val rightStrong = max(n4, if (x + 2 < width) current[row + x + 2] else 0f)
                    val upStrong = max(n1, if (y >= 2) current[rowAbove - width + x] else 0f)
                    val downStrong = max(n6, if (y + 2 < height) current[rowBelow + width + x] else 0f)
                    val horizBridge = leftStrong >= 0.48f && rightStrong >= 0.48f
                    val vertBridge = upStrong >= 0.48f && downStrong >= 0.48f

                    if (strongCount >= 4) {
                        val healed = (sum / strongCount.toFloat()) * 0.94f
                        if (healed > center) {
                            out[idx] = healed.coerceIn(0f, 1f)
                        }
                    } else if (horizBridge || vertBridge) {
                        val bridgeVal = when {
                            horizBridge && vertBridge -> max(
                                (leftStrong + rightStrong) * 0.48f,
                                (upStrong + downStrong) * 0.48f,
                            )
                            horizBridge -> (leftStrong + rightStrong) * 0.46f
                            else -> (upStrong + downStrong) * 0.46f
                        }
                        if (bridgeVal > center) {
                            out[idx] = bridgeVal.coerceIn(0f, 1f)
                        }
                    }
                }
            }
            current = out
        }
        return current
    }

    /**
     * Sharpens bilinearly upscaled occlusion values right at full video resolution so curved
     * silhouette edges remain smoothly anti-aliased (zero stair-stepping) while preserving
     * outstretched arms and keeping white-clothing borders crisp.
     */
    fun sharpenCutoutOcclusion(rawOcclusion: Float): Float =
        smoothstep(0.30f, 0.70f, rawOcclusion)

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

    private class BlurredMaskCache(val source: ByteArray, val radius: Int, val blurred: FloatArray)

    private val blurredMaskCache = ThreadLocal<BlurredMaskCache?>()

    /** Worker threads for the per-frame title cut-out (the export's slowest CPU step). */
    private val cutoutThreads: Int = (Runtime.getRuntime().availableProcessors() - 2).coerceIn(1, 6)

    private val cutoutPool: java.util.concurrent.ExecutorService by lazy {
        java.util.concurrent.Executors.newFixedThreadPool(cutoutThreads) { r ->
            Thread(r, "title-cutout").apply { isDaemon = true }
        }
    }

    /**
     * Gaussian-like (3x box) blur of a mask's alpha, cached per mask so the cast shadow costs one
     * blur per video frame no matter how many title pixels sample it.
     */
    fun blurredMaskFor(mask: SubjectMaskFrame, radius: Int): FloatArray {
        val cached = blurredMaskCache.get()
        if (cached != null && cached.source === mask.alphaBytes && cached.radius == radius) return cached.blurred
        val w = mask.width
        val h = mask.height
        var buf = FloatArray(w * h) { (mask.alphaBytes[it].toInt() and 0xFF) / 255f }
        if (radius > 0) {
            // Three box passes ≈ Gaussian with sigma ≈ radius
            val r = (radius / 1.73f).roundToInt().coerceAtLeast(1)
            repeat(3) { buf = boxBlurSeparable(buf, w, h, r) }
        }
        blurredMaskCache.set(BlurredMaskCache(mask.alphaBytes, radius, buf))
        return buf
    }

    private fun boxBlurSeparable(src: FloatArray, w: Int, h: Int, r: Int): FloatArray {
        val tmp = FloatArray(w * h)
        val out = FloatArray(w * h)
        val norm = 1f / (2 * r + 1)
        for (y in 0 until h) {
            val row = y * w
            var acc = 0f
            for (k in -r..r) acc += src[row + k.coerceIn(0, w - 1)]
            for (x in 0 until w) {
                tmp[row + x] = acc * norm
                acc += src[row + (x + r + 1).coerceAtMost(w - 1)] - src[row + (x - r).coerceAtLeast(0)]
            }
        }
        for (x in 0 until w) {
            var acc = 0f
            for (k in -r..r) acc += tmp[k.coerceIn(0, h - 1) * w + x]
            for (y in 0 until h) {
                out[y * w + x] = acc * norm
                acc += tmp[(y + r + 1).coerceAtMost(h - 1) * w + x] - tmp[(y - r).coerceAtLeast(0) * w + x]
            }
        }
        return out
    }

    private fun sampleBilinear(a: FloatArray, w: Int, h: Int, u: Float, v: Float): Float {
        if (w <= 0 || h <= 0 || u < 0f || u > 1f || v < 0f || v > 1f) return 0f
        val fx = u * (w - 1)
        val fy = v * (h - 1)
        val x0 = fx.toInt()
        val y0 = fy.toInt()
        val x1 = min(x0 + 1, w - 1)
        val y1 = min(y0 + 1, h - 1)
        val tx = fx - x0
        val ty = fy - y0
        val top = a[y0 * w + x0] + (a[y0 * w + x1] - a[y0 * w + x0]) * tx
        val bot = a[y1 * w + x0] + (a[y1 * w + x1] - a[y1 * w + x0]) * tx
        return top + (bot - top) * ty
    }

    /**
     * Optional directional cast-shadow configuration that projects a soft shadow from the
     * foreground person's silhouette onto the 3D title letters behind them.
     */
    data class SubjectCastShadowConfig(
        val offsetU: Float,
        val offsetV: Float,
        val blurRadiusU: Float = 0.013f,
        val blurRadiusV: Float = 0.010f,
        val maxDarken: Float = 0.46f,
        val shadowFloorArgb: Int = 0xFF141820.toInt(),
        /**
         * When true, [offsetU]/[offsetV]/[blurRadiusU] are in frame-WIDTH units (isotropic in
         * pixels) and the shadow is a properly blurred projection of the matte; when false the
         * legacy 5-tap sampler is used.
         */
        val isotropic: Boolean = false,
    ) {
        companion object {
            /**
             * Cast shadow from the user's title settings. Direction is [HookTitleConfig.castShadowAngleDeg]
             * or, when automatic, away from the detected key light; the penumbra widens with
             * distance like a real shadow falling on a wall behind the speaker.
             */
            fun forTitle(config: HookTitleConfig, lighting: RoomLightingProfile?): SubjectCastShadowConfig {
                val angle = config.castShadowAngleDeg
                var dx: Float
                var dy: Float
                if (angle != null) {
                    val rad = Math.toRadians(angle.toDouble())
                    dx = kotlin.math.cos(rad).toFloat()
                    dy = kotlin.math.sin(rad).toFloat()
                } else if (lighting != null && (abs(lighting.keyLightX) + abs(lighting.keyLightY)) > 0.08f) {
                    dx = -lighting.keyLightX
                    dy = -lighting.keyLightY
                } else {
                    dx = 0.55f
                    dy = 0.83f
                }
                val len = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(1e-3f)
                dx /= len
                dy /= len
                val distance = config.castShadowDistance.coerceIn(0f, 1f)
                val softness = config.castShadowSoftness.coerceIn(0f, 1f)
                val strength = config.castShadowStrength.coerceIn(0f, 1f)
                val dist = 0.004f + distance.toDouble().pow(1.3).toFloat() * 0.14f
                val blur = 0.002f + softness * 0.018f + dist * (0.10f + 0.30f * softness)
                return SubjectCastShadowConfig(
                    offsetU = dx * dist,
                    offsetV = dy * dist,
                    blurRadiusU = blur,
                    blurRadiusV = blur,
                    maxDarken = 0.12f + strength * 0.73f,
                    shadowFloorArgb = config.shadowColorArgb?.toInt()
                        ?: lighting?.shadowFloorArgb
                        ?: 0xFF141820.toInt(),
                    isotropic = true,
                )
            }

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
        /** False runs the plain single-threaded full scan (reference for tests). */
        optimize: Boolean = true,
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
        val isotropic = hasShadow && shadowConfig?.isotropic == true
        // Isotropic mode: offsets/blur are in frame-width units → convert V by the frame aspect
        val aspect = if (mask.height > 0) mask.width.toFloat() / mask.height else 1f
        val isoOffU = if (isotropic) shOffU else 0f
        val isoOffV = if (isotropic) shOffV * aspect else 0f
        val blurredShadow = if (isotropic) {
            blurredMaskFor(mask, (shBlurU * mask.width).roundToInt().coerceIn(0, mask.width / 4))
        } else {
            null
        }
        val isoAoU = if (isotropic) 0.004f else aoRadU
        val isoAoV = if (isotropic) 0.004f * aspect else aoRadV

        // Only pixels whose samples can touch the person (cut-out, contact shade or cast
        // shadow) need the full computation; every other pixel is left exactly as drawn.
        var minX = Int.MAX_VALUE; var maxX = -1; var minY = Int.MAX_VALUE; var maxY = -1
        if (optimize) {
            val mw = mask.width
            val bytesA = mask.alphaBytes
            for (my in 0 until mask.height) {
                val row = my * mw
                var rowMin = -1
                var rowMax = -1
                for (mx in 0 until mw) {
                    if (bytesA[row + mx].toInt() != 0) {
                        if (rowMin < 0) rowMin = mx
                        rowMax = mx
                    }
                }
                if (rowMin >= 0) {
                    if (rowMin < minX) minX = rowMin
                    if (rowMax > maxX) maxX = rowMax
                    if (my < minY) minY = my
                    maxY = my
                }
            }
        }
        val texU = 1f / (mask.width - 1).coerceAtLeast(1)
        val texV = 1f / (mask.height - 1).coerceAtLeast(1)
        var actU0 = 0f; var actU1 = -1f; var actV0 = 0f; var actV1 = -1f
        if (optimize && maxX >= 0) {
            val lo0U = (minX - 2) * texU; val hi0U = (maxX + 2) * texU
            val lo0V = (minY - 2) * texV; val hi0V = (maxY + 2) * texV
            actU0 = lo0U; actU1 = hi0U; actV0 = lo0V; actV1 = hi0V
            if (hasShadow) {
                val blurTex = if (blurredShadow != null) {
                    val radius = (shBlurU * mask.width).roundToInt().coerceIn(0, mask.width / 4)
                    if (radius > 0) 3 * ((radius / 1.73f).roundToInt().coerceAtLeast(1)) + 2 else 2
                } else 0
                val sU0: Float; val sU1: Float; val sV0: Float; val sV1: Float
                if (blurredShadow != null) {
                    sU0 = lo0U - blurTex * texU + isoOffU; sU1 = hi0U + blurTex * texU + isoOffU
                    sV0 = lo0V - blurTex * texV + isoOffV; sV1 = hi0V + blurTex * texV + isoOffV
                } else {
                    sU0 = lo0U + shOffU - shBlurU; sU1 = hi0U + shOffU + shBlurU
                    sV0 = lo0V + shOffV - shBlurV; sV1 = hi0V + shOffV + shBlurV
                }
                actU0 = minOf(actU0, sU0, lo0U - isoAoU); actU1 = maxOf(actU1, sU1, hi0U + isoAoU)
                actV0 = minOf(actV0, sV0, lo0V - isoAoV); actV1 = maxOf(actV1, sV1, hi0V + isoAoV)
            }
        }

        fun copyRange(rowOffset: Int, x0: Int, x1: Int) {
            for (x in x0 until x1) {
                val pixel = basePixels[rowOffset + x]
                outPixels[rowOffset + x] = if ((pixel ushr 24) == 0) 0 else pixel
            }
        }

        fun processRows(yStart: Int, yEnd: Int) {
        for (y in yStart until yEnd) {
            val v = overlayRect.top + (y + 0.5f) * invH * spanV
            val rowOffset = y * overlayWidth
            var xFrom = 0
            var xTo = overlayWidth
            if (optimize) {
                if (actU1 < actU0 || v < actV0 || v > actV1 || spanU <= 0f) {
                    copyRange(rowOffset, 0, overlayWidth)
                    continue
                }
                val pxPerU = overlayWidth / spanU
                xFrom = (((actU0 - overlayRect.left) * pxPerU) - 1.5f).toInt().coerceIn(0, overlayWidth)
                xTo = (((actU1 - overlayRect.left) * pxPerU) + 1.5f).toInt().coerceIn(xFrom, overlayWidth)
                copyRange(rowOffset, 0, xFrom)
                copyRange(rowOffset, xTo, overlayWidth)
            }
            for (x in xFrom until xTo) {
                val idx = rowOffset + x
                val pixel = basePixels[idx]
                val baseAlpha = (pixel ushr 24) and 0xFF
                if (baseAlpha == 0) {
                    outPixels[idx] = 0
                    continue
                }
                val u = overlayRect.left + (x + 0.5f) * invW * spanU
                val occlusion = sharpenCutoutOcclusion(mask.sampleBilinearNormalized(u, v))
                if (occlusion >= 0.985f) {
                    outPixels[idx] = pixel and 0x00FFFFFF
                    continue
                }
                val newAlpha = if (occlusion <= 0.008f) {
                    baseAlpha
                } else {
                    (baseAlpha * (1f - occlusion)).roundToInt().coerceIn(0, 255)
                }

                if (!hasShadow) {
                    outPixels[idx] = (newAlpha shl 24) or (pixel and 0x00FFFFFF)
                } else {
                    // Directional cast shadow: sample mask shifted back toward the key light
                    val dirShadow = if (blurredShadow != null) {
                        sampleBilinear(blurredShadow, mask.width, mask.height, u - isoOffU, v - isoOffV)
                    } else {
                        val su = u - shOffU
                        val sv = v - shOffV
                        mask.sampleBilinearNormalized(su, sv) * 0.32f +
                            mask.sampleBilinearNormalized(su - shBlurU, sv) * 0.17f +
                            mask.sampleBilinearNormalized(su + shBlurU, sv) * 0.17f +
                            mask.sampleBilinearNormalized(su, sv - shBlurV) * 0.17f +
                            mask.sampleBilinearNormalized(su, sv + shBlurV) * 0.17f
                    }

                    // Subtle contact ambient occlusion immediately hugging the silhouette rim,
                    // tapered off across semi-transparent transition pixels so cutout edges stay
                    // crisp instead of picking up a muddy dark-grey rim.
                    val edgeClear = (1f - occlusion).coerceIn(0f, 1f)
                    val aoShadow = (
                        mask.sampleBilinearNormalized(u - isoAoU, v) +
                            mask.sampleBilinearNormalized(u + isoAoU, v) +
                            mask.sampleBilinearNormalized(u, v - isoAoV) +
                            mask.sampleBilinearNormalized(u, v + isoAoV)
                        ) * 0.25f * edgeClear

                    val shadowFactor = if (isotropic) {
                        (dirShadow * 0.92f + aoShadow * 0.10f).coerceIn(0f, 1f) * shMaxDarken
                    } else {
                        ((dirShadow * 0.80f + aoShadow * 0.16f).coerceIn(0f, 1f)) * shMaxDarken
                    }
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

        val workers = cutoutThreads
        if (!optimize || workers <= 1 || count < 60_000) {
            processRows(0, overlayHeight)
            return
        }
        val chunks = workers * 2
        val rowsPer = (overlayHeight + chunks - 1) / chunks
        val futures = (0 until chunks).mapNotNull { c ->
            val y0 = c * rowsPer
            val y1 = minOf(overlayHeight, y0 + rowsPer)
            if (y0 >= y1) null else cutoutPool.submit { processRows(y0, y1) }
        }
        futures.forEach { it.get() }
    }
}

enum class WalkOutDirection(val label: String) {
    NONE("End of shot"),
    LEFT("Walking left"),
    RIGHT("Walking right"),
    BACK("Stepping back"),
}

data class SubjectPresenceSample(
    val timeMs: Long,
    val coverageFraction: Float,
    val centroidXNorm: Float,
    val leftEdgeTouchFraction: Float,
    val rightEdgeTouchFraction: Float,
)

data class WalkOutDetectionResult(
    val walkOutStartMs: Long?,
    val direction: WalkOutDirection,
    val confidence: Float,
    val clipDurationMs: Long,
) {
    val detected: Boolean
        get() = walkOutStartMs != null && direction != WalkOutDirection.NONE
}

/**
 * Pure-JVM motion/presence analyzer that detects the exact moment the speaker begins walking out
 * of frame at the end of Shot 1 so the 3D Hook Title holds steady while speaking and collapses
 * right as they step out of scene.
 */
object WalkOutMath {
    private const val FOREGROUND_THRESHOLD = 0.50f
    private const val PRESENT_COVERAGE_MIN = 0.06f
    private const val EMPTY_COVERAGE_MAX = 0.045f

    fun extractSample(
        timeMs: Long,
        confidence: FloatArray,
        width: Int,
        height: Int,
    ): SubjectPresenceSample {
        val total = width * height
        if (width <= 0 || height <= 0 || confidence.size < total) {
            return SubjectPresenceSample(timeMs, 0f, 0.5f, 0f, 0f)
        }
        val edgeBandCols = max(2, (width * 0.07f).roundToInt())
        var fgCount = 0
        var sumX = 0.0
        var leftTouchCount = 0
        var rightTouchCount = 0
        val edgeBandTotal = edgeBandCols * height

        for (y in 0 until height) {
            val rowOff = y * width
            for (x in 0 until width) {
                if (confidence[rowOff + x] >= FOREGROUND_THRESHOLD) {
                    fgCount++
                    sumX += x.toDouble()
                    if (x < edgeBandCols) leftTouchCount++
                    if (x >= width - edgeBandCols) rightTouchCount++
                }
            }
        }

        val coverage = (fgCount.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        val centroidX = if (fgCount > 0) {
            ((sumX / fgCount.toDouble()) / width.toDouble()).toFloat().coerceIn(0f, 1f)
        } else {
            0.5f
        }
        val leftTouch = (leftTouchCount.toFloat() / edgeBandTotal.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
        val rightTouch = (rightTouchCount.toFloat() / edgeBandTotal.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
        return SubjectPresenceSample(
            timeMs = timeMs,
            coverageFraction = coverage,
            centroidXNorm = centroidX,
            leftEdgeTouchFraction = leftTouch,
            rightEdgeTouchFraction = rightTouch,
        )
    }

    fun detectWalkOut(
        samples: List<SubjectPresenceSample>,
        clipDurationMs: Long,
    ): WalkOutDetectionResult {
        if (samples.size < 5 || clipDurationMs < 1_500L) {
            return WalkOutDetectionResult(null, WalkOutDirection.NONE, 0f, clipDurationMs)
        }
        val ordered = samples.sortedBy { it.timeMs }
        val firstPresentIdx = ordered.indexOfFirst { it.coverageFraction >= PRESENT_COVERAGE_MIN }
        if (firstPresentIdx < 0 || firstPresentIdx >= ordered.size - 3) {
            return WalkOutDetectionResult(null, WalkOutDirection.NONE, 0f, clipDurationMs)
        }

        // Establish the speaker's steady-state baseline from the core speaking segment
        // (after walk-in, excluding the final 30% where walk-out normally happens).
        val coreEndIdx = max(firstPresentIdx + 2, ((ordered.size - 1) * 0.68f).roundToInt())
            .coerceAtMost(ordered.size - 2)
        val baselineSamples = ordered.subList(firstPresentIdx, coreEndIdx + 1)
            .filter { it.coverageFraction >= PRESENT_COVERAGE_MIN }
        if (baselineSamples.size < 2) {
            return WalkOutDetectionResult(null, WalkOutDirection.NONE, 0f, clipDurationMs)
        }

        val sortedCov = baselineSamples.map { it.coverageFraction }.sorted()
        val sortedCx = baselineSamples.map { it.centroidXNorm }.sorted()
        val baseCoverage = sortedCov[sortedCov.size / 2]
        val baseCentroidX = sortedCx[sortedCx.size / 2]
        if (baseCoverage < PRESENT_COVERAGE_MIN) {
            return WalkOutDetectionResult(null, WalkOutDirection.NONE, 0f, clipDurationMs)
        }

        // Confirm an actual walk-out happens toward the tail of the shot
        val tailStartIdx = max(firstPresentIdx + 2, (ordered.size * 0.55f).roundToInt())
            .coerceAtMost(ordered.size - 1)
        var exitConfirmIdx = -1
        var bestExitStrength = 0f
        var exitDeltaXSum = 0f
        var exitDeltaXCount = 0
        var maxLeftTouch = 0f
        var maxRightTouch = 0f

        for (i in tailStartIdx until ordered.size) {
            val s = ordered[i]
            val covDropFrac = ((baseCoverage - s.coverageFraction) / baseCoverage).coerceIn(0f, 1f)
            val dx = s.centroidXNorm - baseCentroidX
            val absDx = abs(dx)
            val isEmpty = s.coverageFraction <= EMPTY_COVERAGE_MAX
            val strongDrop = covDropFrac >= 0.36f
            val strongShift = absDx >= 0.16f && covDropFrac >= 0.18f

            if (isEmpty || strongDrop || strongShift) {
                val strength = (covDropFrac * 0.72f + (absDx / 0.35f).coerceIn(0f, 1f) * 0.28f).coerceIn(0f, 1f)
                if (strength > bestExitStrength) {
                    bestExitStrength = strength
                    exitConfirmIdx = i
                }
            }
            if (s.coverageFraction >= EMPTY_COVERAGE_MAX && absDx >= 0.06f) {
                exitDeltaXSum += dx
                exitDeltaXCount++
            }
            if (s.leftEdgeTouchFraction > maxLeftTouch) maxLeftTouch = s.leftEdgeTouchFraction
            if (s.rightEdgeTouchFraction > maxRightTouch) maxRightTouch = s.rightEdgeTouchFraction
        }

        // Verify the tail truly departs (at least 2 of the last 4 samples stay departed)
        if (exitConfirmIdx < 0) {
            return WalkOutDetectionResult(null, WalkOutDirection.NONE, 0f, clipDurationMs)
        }
        val finalSlice = ordered.takeLast(minOf(4, ordered.size))
        val departedEndCount = finalSlice.count { s ->
            val covDrop = ((baseCoverage - s.coverageFraction) / baseCoverage)
            s.coverageFraction <= EMPTY_COVERAGE_MAX ||
                covDrop >= 0.34f ||
                (abs(s.centroidXNorm - baseCentroidX) >= 0.15f && covDrop >= 0.15f)
        }
        if (departedEndCount < 2) {
            return WalkOutDetectionResult(null, WalkOutDirection.NONE, 0f, clipDurationMs)
        }

        // Determine dominant exit direction
        val avgDeltaX = if (exitDeltaXCount > 0) exitDeltaXSum / exitDeltaXCount.toFloat() else 0f
        val direction = when {
            avgDeltaX <= -0.07f || (maxLeftTouch > maxRightTouch + 0.10f && avgDeltaX <= -0.03f) ->
                WalkOutDirection.LEFT
            avgDeltaX >= 0.07f || (maxRightTouch > maxLeftTouch + 0.10f && avgDeltaX >= 0.03f) ->
                WalkOutDirection.RIGHT
            else -> WalkOutDirection.BACK
        }

        // Trace backward from exitConfirmIdx to find the exact onset frame where movement/drop begins
        val minOnsetIdx = (firstPresentIdx + 2).coerceAtMost(exitConfirmIdx)
        var onsetIdx = exitConfirmIdx
        for (i in exitConfirmIdx downTo minOnsetIdx) {
            val s = ordered[i]
            val covDrop = (baseCoverage - s.coverageFraction) / baseCoverage
            val dx = s.centroidXNorm - baseCentroidX
            val movingTowardExit = when (direction) {
                WalkOutDirection.LEFT -> dx <= -0.065f || s.leftEdgeTouchFraction >= 0.18f
                WalkOutDirection.RIGHT -> dx >= 0.065f || s.rightEdgeTouchFraction >= 0.18f
                else -> covDrop >= 0.16f
            }
            val stillExiting = s.coverageFraction <= EMPTY_COVERAGE_MAX || covDrop >= 0.18f || movingTowardExit
            if (stillExiting) {
                onsetIdx = i
            } else {
                break
            }
        }

        val earliestAllowedMs = (ordered[firstPresentIdx].timeMs + 700L).coerceAtLeast(1_000L)
        val rawOnsetMs = (ordered[onsetIdx].timeMs - 100L).coerceIn(
            earliestAllowedMs,
            (clipDurationMs - 300L).coerceAtLeast(earliestAllowedMs),
        )
        return WalkOutDetectionResult(
            walkOutStartMs = rawOnsetMs,
            direction = direction,
            confidence = bestExitStrength.coerceIn(0.35f, 1f),
            clipDurationMs = clipDurationMs,
        )
    }

    fun resolveFallbackTriggerMs(
        clipDurationMs: Long,
        collapseDurationMs: Long = 1_350L,
    ): Long {
        if (clipDurationMs <= 0L) return HookTitleConfig.DEFAULT_DURATION_MS
        return (clipDurationMs - collapseDurationMs).coerceAtLeast(
            minOf(1_500L, (clipDurationMs * 0.55f).roundToInt().toLong().coerceAtLeast(500L)),
        )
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
        maxDurationMs: Long = HookTitleConfig.MAX_DURATION_MS,
        onProgress: (Float) -> Unit = {},
    ): SubjectMaskSequence? = withContext(Dispatchers.Default) {
        if (!videoFile.exists() || videoFile.length() <= 0L) return@withContext null

        val safeDurationMs = hookDurationMs.coerceIn(
            HookTitleConfig.MIN_DURATION_MS,
            maxDurationMs.coerceAtLeast(HookTitleConfig.MAX_DURATION_MS),
        )
        val maxFrames = if (safeDurationMs > HookTitleConfig.MAX_DURATION_MS) {
            MAX_WALK_OUT_SAMPLED_FRAMES
        } else {
            MAX_SAMPLED_FRAMES
        }
        val frameIntervalMs = max(
            TARGET_FRAME_INTERVAL_MS,
            ceil(safeDurationMs.toDouble() / (maxFrames - 1).toDouble()).toLong(),
        )
        val frameCount = ((safeDurationMs / frameIntervalMs).toInt() + 1).coerceIn(1, maxFrames)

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

        // Multi-frame empty-room background plate & wind-variance accumulator
        val emptyRoomModel = EmptyRoomBackgroundModel()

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
                    var mlKitCompleted = false
                    try {
                        val inputImage = InputImage.fromBitmap(scaledFrame, 0)
                        val segMask = segmenter.process(inputImage).await()
                        mlKitCompleted = true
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
                            val empty = SubjectMaskMath.isEmptyRoom(rawConfidence)
                            if (empty &&
                                !scaledFrame.isRecycled &&
                                scaledFrame.width == maskW && scaledFrame.height == maskH
                            ) {
                                val framePx = IntArray(expectedPixels)
                                scaledFrame.getPixels(framePx, 0, maskW, 0, 0, maskW, maskH)
                                emptyRoomModel.addEmptyFrame(framePx, maskW, maskH)
                            }
                            val activeBgPlate = if (!empty) emptyRoomModel.readyMeanRgb(maskW, maskH) else null
                            val activeBgMaxDev = if (!empty) emptyRoomModel.readyMaxDev(maskW, maskH) else null
                            nextConf = refineSegmentedConfidence(
                                rawConfidence = rawConfidence,
                                sourceFrame = scaledFrame,
                                maskW = maskW,
                                maskH = maskH,
                                emptyRoomPlateRgb = activeBgPlate,
                                emptyRoomMaxDev = activeBgMaxDev,
                            )
                            nextW = maskW
                            nextH = maskH
                        }
                    } finally {
                        // Never recycle a bitmap while ML Kit's executor thread may still be reading
                        // it after coroutine cancellation (causes native HWUI SIGABRT).
                        if (mlKitCompleted && !scaledFrame.isRecycled) {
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
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Log.w(TAG, "Behind-person selfie mask extraction fell back to standard 3D title", t)
            null
        } finally {
            runCatching { retriever.release() }
            runCatching { segmenter.close() }
        }
    }

    /**
     * Fast single-frame person mask extraction for immediate WYSIWYG Behind-Person + Shadow
     * preview inside Assembly Studio before the full preview sequence finishes loading.
     */
    suspend fun extractSinglePreviewMask(
        videoFile: File,
        timeMs: Long,
        maxDimensionPx: Int = PREVIEW_MASK_DIMENSION_PX,
    ): SubjectMaskFrame? = withContext(Dispatchers.Default) {
        if (!videoFile.exists() || videoFile.length() <= 0L) return@withContext null
        val options = SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
            .build()
        val segmenter = try {
            Segmentation.getClient(options)
        } catch (t: Throwable) {
            Log.w(TAG, "Preview SelfieSegmentation unavailable", t)
            return@withContext null
        }
        val retriever = MediaMetadataRetriever()
        val bitmapParams = MediaMetadataRetriever.BitmapParams().apply {
            preferredConfig = Bitmap.Config.ARGB_8888
        }
        try {
            retriever.setDataSource(videoFile.absolutePath)
            val totalMs = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?: 0L
            val maxSeekMs = if (totalMs > 30L) totalMs - 16L else Long.MAX_VALUE
            val safeTimeUs = timeMs.coerceIn(0L, maxSeekMs) * 1_000L
            val scaledFrame = retriever.getScaledFrameAtTime(
                safeTimeUs,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                maxDimensionPx,
                maxDimensionPx,
                bitmapParams,
            ) ?: retriever.getFrameAtTime(
                safeTimeUs,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
            )?.let { full ->
                val resized = scaleToMaxDimension(full, maxDimensionPx)
                if (resized !== full && !full.isRecycled) full.recycle()
                resized
            } ?: return@withContext null

            var mlKitCompleted = false
            try {
                val segMask = segmenter.process(InputImage.fromBitmap(scaledFrame, 0)).await()
                mlKitCompleted = true
                val maskW = segMask.width
                val maskH = segMask.height
                val expectedPixels = maskW * maskH
                val byteBuffer = segMask.buffer
                byteBuffer.order(ByteOrder.nativeOrder())
                byteBuffer.rewind()
                val floatBuffer = byteBuffer.asFloatBuffer()
                if (expectedPixels <= 0 || floatBuffer.remaining() < expectedPixels) {
                    return@withContext null
                }
                val rawConfidence = FloatArray(expectedPixels)
                floatBuffer.get(rawConfidence)
                val healed = refineSegmentedConfidence(
                    rawConfidence = rawConfidence,
                    sourceFrame = scaledFrame,
                    maskW = maskW,
                    maskH = maskH,
                )
                SubjectMaskFrame(
                    width = maskW,
                    height = maskH,
                    alphaBytes = SubjectMaskMath.quantizeFeatheredMask(healed),
                )
            } finally {
                if (mlKitCompleted && !scaledFrame.isRecycled) scaledFrame.recycle()
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Log.w(TAG, "Single preview mask failed", t)
            null
        } finally {
            runCatching { retriever.release() }
            runCatching { segmenter.close() }
        }
    }

    /**
     * Lightweight preview mask sequence spanning the clip evenly so Assembly Studio's looping
     * video preview displays live Behind-Person occlusion & directional shadows while playing.
     */
    suspend fun extractPreviewSequence(
        videoFile: File,
        maxFrames: Int = PREVIEW_MAX_FRAMES,
        maxDimensionPx: Int = PREVIEW_MASK_DIMENSION_PX,
    ): SubjectMaskSequence? = withContext(Dispatchers.Default) {
        if (!videoFile.exists() || videoFile.length() <= 0L) return@withContext null
        val options = SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
            .build()
        val segmenter = try {
            Segmentation.getClient(options)
        } catch (t: Throwable) {
            Log.w(TAG, "Preview sequence SelfieSegmentation unavailable", t)
            return@withContext null
        }
        val retriever = MediaMetadataRetriever()
        val bitmapParams = MediaMetadataRetriever.BitmapParams().apply {
            preferredConfig = Bitmap.Config.ARGB_8888
        }
        try {
            retriever.setDataSource(videoFile.absolutePath)
            val totalMs = (retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?: 4_000L).coerceAtLeast(500L)
            val clampedMaxFrames = maxFrames.coerceIn(6, 200)
            val intervalMs = max(
                PREVIEW_MIN_INTERVAL_MS,
                ceil(totalMs.toDouble() / (clampedMaxFrames - 1).toDouble()).toLong(),
            )
            val frameCount = ((totalMs / intervalMs).toInt() + 1).coerceIn(1, clampedMaxFrames)
            val maxSeekMs = (totalMs - 16L).coerceAtLeast(0L)
            val masks = ArrayList<SubjectMaskFrame>(frameCount)

            val previewBgModel = EmptyRoomBackgroundModel()

            for (i in 0 until frameCount) {
                ensureActive()
                val targetMs = (i * intervalMs).coerceAtMost(maxSeekMs)
                val scaledFrame = retriever.getScaledFrameAtTime(
                    targetMs * 1_000L,
                    MediaMetadataRetriever.OPTION_CLOSEST,
                    maxDimensionPx,
                    maxDimensionPx,
                    bitmapParams,
                ) ?: retriever.getFrameAtTime(
                    targetMs * 1_000L,
                    MediaMetadataRetriever.OPTION_CLOSEST,
                )?.let { full ->
                    val resized = scaleToMaxDimension(full, maxDimensionPx)
                    if (resized !== full && !full.isRecycled) full.recycle()
                    resized
                }
                if (scaledFrame != null) {
                    var mlKitCompleted = false
                    try {
                        val segMask = segmenter.process(InputImage.fromBitmap(scaledFrame, 0)).await()
                        mlKitCompleted = true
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
                            val empty = SubjectMaskMath.isEmptyRoom(rawConfidence)
                            if (empty &&
                                !scaledFrame.isRecycled &&
                                scaledFrame.width == maskW && scaledFrame.height == maskH
                            ) {
                                val px = IntArray(expectedPixels)
                                scaledFrame.getPixels(px, 0, maskW, 0, 0, maskW, maskH)
                                previewBgModel.addEmptyFrame(px, maskW, maskH)
                            }
                            val activePlate = if (!empty) previewBgModel.readyMeanRgb(maskW, maskH) else null
                            val activeMaxDev = if (!empty) previewBgModel.readyMaxDev(maskW, maskH) else null
                            val healed = refineSegmentedConfidence(
                                rawConfidence = rawConfidence,
                                sourceFrame = scaledFrame,
                                maskW = maskW,
                                maskH = maskH,
                                emptyRoomPlateRgb = activePlate,
                                emptyRoomMaxDev = activeMaxDev,
                            )
                            masks += SubjectMaskFrame(
                                width = maskW,
                                height = maskH,
                                alphaBytes = SubjectMaskMath.quantizeFeatheredMask(healed),
                            )
                        }
                    } finally {
                        if (mlKitCompleted && !scaledFrame.isRecycled) scaledFrame.recycle()
                    }
                } else if (masks.isNotEmpty()) {
                    masks += masks.last()
                }
            }

            if (masks.isEmpty()) {
                null
            } else {
                SubjectMaskSequence(
                    frames = masks,
                    frameIntervalMs = intervalMs,
                    durationMs = totalMs,
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Log.w(TAG, "Preview mask sequence extraction failed", t)
            null
        } finally {
            runCatching { retriever.release() }
            runCatching { segmenter.close() }
        }
    }

    /**
     * Scans Shot 1 at ~5 fps using lightweight Selfie Segmentation to detect the exact timestamp
     * (relative to [clipTrimStartMs]) when the speaker begins walking out of scene.
     */
    suspend fun detectWalkOut(
        videoFile: File,
        clipTrimStartMs: Long = 0L,
        clipTrimEndMs: Long? = null,
    ): WalkOutDetectionResult = withContext(Dispatchers.Default) {
        if (!videoFile.exists() || videoFile.length() <= 0L) {
            return@withContext WalkOutDetectionResult(null, WalkOutDirection.NONE, 0f, 0L)
        }
        val options = SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
            .build()
        val segmenter = try {
            Segmentation.getClient(options)
        } catch (t: Throwable) {
            Log.w(TAG, "Walk-out SelfieSegmentation unavailable", t)
            return@withContext WalkOutDetectionResult(null, WalkOutDirection.NONE, 0f, 0L)
        }
        val retriever = MediaMetadataRetriever()
        val bitmapParams = MediaMetadataRetriever.BitmapParams().apply {
            preferredConfig = Bitmap.Config.ARGB_8888
        }
        try {
            retriever.setDataSource(videoFile.absolutePath)
            val totalMs = (retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?: 0L).coerceAtLeast(0L)
            val safeStart = clipTrimStartMs.coerceIn(0L, totalMs)
            val safeEnd = (clipTrimEndMs ?: totalMs).coerceIn(safeStart, totalMs)
            val windowMs = (safeEnd - safeStart).coerceAtLeast(0L)
            if (windowMs < 1_500L) {
                return@withContext WalkOutDetectionResult(null, WalkOutDirection.NONE, 0f, windowMs)
            }

            val intervalMs = max(
                WALK_OUT_SCAN_INTERVAL_MS,
                ceil(windowMs.toDouble() / (WALK_OUT_MAX_SCAN_FRAMES - 1).toDouble()).toLong(),
            )
            val sampleCount = ((windowMs / intervalMs).toInt() + 1).coerceIn(5, WALK_OUT_MAX_SCAN_FRAMES)
            val maxSeekMs = (totalMs - 20L).coerceAtLeast(0L)
            val samples = ArrayList<SubjectPresenceSample>(sampleCount)

            for (i in 0 until sampleCount) {
                ensureActive()
                val relMs = (i * intervalMs).coerceAtMost(windowMs)
                val seekMs = (safeStart + relMs).coerceAtMost(maxSeekMs)
                val frame = retriever.getScaledFrameAtTime(
                    seekMs * 1_000L,
                    MediaMetadataRetriever.OPTION_CLOSEST,
                    WALK_OUT_SCAN_DIM_PX,
                    WALK_OUT_SCAN_DIM_PX,
                    bitmapParams,
                ) ?: retriever.getFrameAtTime(
                    seekMs * 1_000L,
                    MediaMetadataRetriever.OPTION_CLOSEST,
                )?.let { full ->
                    val resized = scaleToMaxDimension(full, WALK_OUT_SCAN_DIM_PX)
                    if (resized !== full && !full.isRecycled) full.recycle()
                    resized
                }
                if (frame != null) {
                    var mlKitCompleted = false
                    try {
                        val segMask = segmenter.process(InputImage.fromBitmap(frame, 0)).await()
                        mlKitCompleted = true
                        val maskW = segMask.width
                        val maskH = segMask.height
                        val expected = maskW * maskH
                        val buf = segMask.buffer
                        buf.order(ByteOrder.nativeOrder())
                        buf.rewind()
                        val floatBuf = buf.asFloatBuffer()
                        if (expected > 0 && floatBuf.remaining() >= expected) {
                            val raw = FloatArray(expected)
                            floatBuf.get(raw)
                            val gated = SubjectMaskMath.applyEmptyRoomGate(raw)
                            samples += WalkOutMath.extractSample(
                                timeMs = relMs,
                                confidence = gated,
                                width = maskW,
                                height = maskH,
                            )
                        }
                    } finally {
                        if (mlKitCompleted && !frame.isRecycled) frame.recycle()
                    }
                }
            }
            WalkOutMath.detectWalkOut(samples = samples, clipDurationMs = windowMs)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Log.w(TAG, "Walk-out detection failed; falling back to end-of-shot trigger", t)
            WalkOutDetectionResult(null, WalkOutDirection.NONE, 0f, 0L)
        } finally {
            runCatching { retriever.release() }
            runCatching { segmenter.close() }
        }
    }

    private fun scaleToMaxDimension(source: Bitmap, maxDimPx: Int = MAX_MASK_DIMENSION_PX): Bitmap {
        val w = source.width
        val h = source.height
        val longest = max(w, h)
        if (longest <= maxDimPx || w <= 0 || h <= 0) return source
        val scale = maxDimPx.toFloat() / longest.toFloat()
        val targetW = (w * scale).roundToInt().coerceAtLeast(32)
        val targetH = (h * scale).roundToInt().coerceAtLeast(32)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    companion object {
        private const val TAG = "SubjectMaskExtractor"
        /** ~30 fps up to 8s (and adaptive beyond) so fast walk-ins track frame-for-frame. */
        private const val TARGET_FRAME_INTERVAL_MS = 33L
        private const val MAX_SAMPLED_FRAMES = 250
        private const val MAX_WALK_OUT_SAMPLED_FRAMES = 320
        /** 480px gives RGB edge refinement ~2.25x sharper silhouette snapping without extra ML Kit cost. */
        internal const val MAX_MASK_DIMENSION_PX = 480
        private const val PREVIEW_MIN_INTERVAL_MS = 66L
        private const val PREVIEW_MAX_FRAMES = 150
        private const val PREVIEW_MASK_DIMENSION_PX = 224
        private const val WALK_OUT_SCAN_INTERVAL_MS = 200L
        private const val WALK_OUT_MAX_SCAN_FRAMES = 95
        private const val WALK_OUT_SCAN_DIM_PX = 192

        internal fun refineSegmentedConfidence(
            rawConfidence: FloatArray,
            sourceFrame: Bitmap,
            maskW: Int,
            maskH: Int,
            emptyRoomPlateRgb: IntArray? = null,
            emptyRoomMaxDev: FloatArray? = null,
        ): FloatArray {
            val gated = SubjectMaskMath.applyEmptyRoomGate(rawConfidence)
            val rgbPixels = if (!sourceFrame.isRecycled && sourceFrame.width == maskW && sourceFrame.height == maskH) {
                IntArray(maskW * maskH).also { px ->
                    sourceFrame.getPixels(px, 0, maskW, 0, 0, maskW, maskH)
                }
            } else {
                null
            }
            val plateFused = if (emptyRoomPlateRgb != null) {
                SubjectMaskMath.fuseWithEmptyRoomBackground(
                    confidence = gated,
                    frameRgb = rgbPixels,
                    backgroundRgb = emptyRoomPlateRgb,
                    width = maskW,
                    height = maskH,
                    backgroundMaxDev = emptyRoomMaxDev,
                )
            } else {
                gated
            }
            val edgeRefined = SubjectMaskMath.refineMaskWithRgbEdges(
                confidence = plateFused,
                rgbPixels = rgbPixels,
                width = maskW,
                height = maskH,
            )
            val filled = SubjectMaskMath.fillBacklitForegroundHoles(
                confidence = edgeRefined,
                width = maskW,
                height = maskH,
            )
            // Clear segmenter hallucinations on person-coloured background (not person-shaped)
            val keep = SubjectMaskMath.personShapeKeepMask(rawConfidence, maskW, maskH)
            for (i in filled.indices) filled[i] *= keep[i]
            return filled
        }
    }
}
