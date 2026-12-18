package com.uppergrades.videoprodpro.domain

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.annotation.OptIn
import androidx.media3.common.OverlaySettings
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.StaticOverlaySettings
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

data class CaptionCue(
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val text: String,
)

data class CaptionSegmentInput(
    val spokenScript: String,
    val timelineStartMs: Long,
    val durationMs: Long,
    val leadInPadMs: Long = 100L,
    val tailPadMs: Long = 220L,
)

/**
 * Generates clean, well-paced subtitle cues from each shot's spoken script aligned to the
 * exact assembled video timeline, formats standard `.srt` files for YouTube/CapCut/Premiere,
 * and provides a fast cached GPU [TimedCaptionBitmapOverlay] for optional burned-in captions.
 */
object SubtitleGenerator {

    fun generateCues(
        segments: List<CaptionSegmentInput>,
        maxWordsPerCue: Int = 7,
        maxCharsPerCue: Int = 44,
    ): List<CaptionCue> {
        val result = mutableListOf<CaptionCue>()
        var nextIndex = 1

        for (seg in segments) {
            val cleaned = seg.spokenScript
                .replace(Regex("\\s+"), " ")
                .replace(Regex("\\s+([,.;:!?])"), "$1")
                .trim()
            if (cleaned.isBlank() || seg.durationMs <= 200L) continue

            val chunks = splitIntoCaptionChunks(
                text = cleaned,
                maxWordsPerCue = maxWordsPerCue,
                maxCharsPerCue = maxCharsPerCue,
            ).map { chunk ->
                chunk.trimStart(',', ';', ':', ' ').trim()
            }.filter { it.isNotBlank() }
            if (chunks.isEmpty()) continue

            // Reserve trim padding inside the shot only if the clip is long enough
            val safeLead = seg.leadInPadMs.coerceIn(0L, seg.durationMs / 6L)
            val safeTail = seg.tailPadMs.coerceIn(0L, seg.durationMs / 5L)
            val activeStart = seg.timelineStartMs + safeLead
            val activeEnd = (seg.timelineStartMs + seg.durationMs - safeTail)
                .coerceAtLeast(activeStart + 250L)
            val activeSpan = (activeEnd - activeStart).coerceAtLeast(250L)

            val weights = chunks.map { chunk ->
                // Weight by spoken characters + a slight pause boost for sentence endings
                val baseWeight = chunk.length.coerceAtLeast(4).toDouble()
                val punctBoost = if (chunk.endsWith(".") || chunk.endsWith("!") || chunk.endsWith("?")) {
                    4.0
                } else if (chunk.endsWith(",") || chunk.endsWith(";") || chunk.endsWith(":")) {
                    2.0
                } else {
                    0.0
                }
                baseWeight + punctBoost
            }
            val totalWeight = weights.sum().coerceAtLeast(1.0)

            var cursorMs = activeStart
            chunks.forEachIndexed { idx, chunk ->
                val isLast = idx == chunks.lastIndex
                val cueEnd = if (isLast) {
                    activeEnd
                } else {
                    val share = ((weights[idx] / totalWeight) * activeSpan.toDouble()).toLong()
                    (cursorMs + share.coerceAtLeast(350L)).coerceAtMost(activeEnd)
                }
                if (cueEnd > cursorMs) {
                    result += CaptionCue(
                        index = nextIndex++,
                        startMs = cursorMs,
                        endMs = cueEnd,
                        text = chunk,
                    )
                    cursorMs = cueEnd
                }
            }
        }
        return result
    }

    internal fun splitIntoCaptionChunks(
        text: String,
        maxWordsPerCue: Int = 7,
        maxCharsPerCue: Int = 44,
    ): List<String> {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()

        val chunks = mutableListOf<String>()
        val current = mutableListOf<String>()
        var currentLen = 0

        fun flush() {
            if (current.isNotEmpty()) {
                chunks += current.joinToString(" ")
                current.clear()
                currentLen = 0
            }
        }

        for (word in words) {
            val projectedLen = if (current.isEmpty()) word.length else currentLen + 1 + word.length
            val exceedsLimits = current.isNotEmpty() &&
                (current.size >= maxWordsPerCue || projectedLen > maxCharsPerCue)
            if (exceedsLimits) {
                flush()
            }
            current += word
            currentLen = if (current.size == 1) word.length else currentLen + 1 + word.length

            val endsSentence = word.endsWith(".") || word.endsWith("!") || word.endsWith("?")
            val endsClause = word.endsWith(",") || word.endsWith(";") || word.endsWith(":") || word.endsWith("—")
            if (endsSentence || (endsClause && current.size >= 4)) {
                flush()
            }
        }
        flush()

        // Avoid tiny orphan 1-word trailing cue when it can comfortably merge with the previous chunk
        if (chunks.size >= 2) {
            val lastWords = chunks.last().split(" ")
            val prev = chunks[chunks.lastIndex - 1]
            if (lastWords.size == 1 && prev.length + 1 + chunks.last().length <= maxCharsPerCue + 6) {
                chunks[chunks.lastIndex - 1] = "$prev ${chunks.last()}"
                chunks.removeAt(chunks.lastIndex)
            }
        }
        return chunks
    }

    fun formatSrt(cues: List<CaptionCue>): String {
        if (cues.isEmpty()) return ""
        val sb = StringBuilder(cues.size * 64)
        cues.forEachIndexed { idx, cue ->
            sb.append(idx + 1).append('\n')
            sb.append(formatSrtTimestamp(cue.startMs))
                .append(" --> ")
                .append(formatSrtTimestamp(cue.endMs))
                .append('\n')
            sb.append(cue.text).append("\n\n")
        }
        return sb.toString()
    }

    fun formatSrtTimestamp(timeMs: Long): String {
        val clamped = timeMs.coerceAtLeast(0L)
        val hours = clamped / 3_600_000L
        val minutes = (clamped % 3_600_000L) / 60_000L
        val seconds = (clamped % 60_000L) / 1_000L
        val millis = clamped % 1_000L
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", hours, minutes, seconds, millis)
    }
}

/**
 * Fast, cached GPU [BitmapOverlay] that burns crisp lower-third caption pills into the
 * assembled Media3 video timeline. Renders each caption cue to a Bitmap only once and
 * reuses the exact same [Bitmap] instance across all frames of that cue so OpenGL skips
 * redundant texture uploads.
 */
@OptIn(UnstableApi::class)
class TimedCaptionBitmapOverlay(
    private val cues: List<CaptionCue>,
    videoWidth: Int,
    videoHeight: Int,
) : BitmapOverlay() {

    private val frameWidth = videoWidth.coerceAtLeast(480)
    private val frameHeight = videoHeight.coerceAtLeast(480)
    private var emptyBitmap: Bitmap? = null
    private val overlaySettings: StaticOverlaySettings = StaticOverlaySettings.Builder()
        .setBackgroundFrameAnchor(0f, -0.76f)
        .setOverlayFrameAnchor(0f, 0f)
        .build()

    private val renderedByCueIndex = HashMap<Int, Bitmap>()
    private var lastCueSearchIdx = 0

    override fun getBitmap(presentationTimeUs: Long): Bitmap {
        val timeMs = presentationTimeUs / 1_000L
        val cue = findCueAt(timeMs) ?: return ensureEmptyBitmap()
        val cached = renderedByCueIndex[cue.index]
        if (cached != null && !cached.isRecycled) {
            return cached
        }
        return renderCaptionBitmap(cue.text).also { renderedByCueIndex[cue.index] = it }
    }

    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings = overlaySettings

    override fun release() {
        super.release()
        renderedByCueIndex.values.forEach { bmp ->
            if (!bmp.isRecycled) bmp.recycle()
        }
        renderedByCueIndex.clear()
        emptyBitmap?.let { bmp ->
            if (!bmp.isRecycled) bmp.recycle()
        }
        emptyBitmap = null
    }

    private fun ensureEmptyBitmap(): Bitmap {
        val current = emptyBitmap
        if (current != null && !current.isRecycled) return current
        return Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888).also { emptyBitmap = it }
    }

    private fun findCueAt(timeMs: Long): CaptionCue? {
        if (cues.isEmpty()) return null
        // Fast monotonic scan starting from last match
        var idx = lastCueSearchIdx.coerceIn(0, cues.lastIndex)
        if (timeMs < cues[idx].startMs) {
            idx = 0
        }
        while (idx < cues.size) {
            val cue = cues[idx]
            if (timeMs < cue.startMs) return null
            if (timeMs in cue.startMs..cue.endMs) {
                lastCueSearchIdx = idx
                return cue
            }
            idx++
        }
        return null
    }

    private fun renderCaptionBitmap(text: String): Bitmap {
        val minDim = minOf(frameWidth, frameHeight)
        val textSizePx = (minDim * 0.046f).coerceIn(26f, 64f)
        val maxTextWidthPx = (frameWidth * 0.84f).roundToInt().coerceAtLeast(320)
        val padH = (textSizePx * 0.65f).roundToInt()
        val padV = (textSizePx * 0.38f).roundToInt()

        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = textSizePx
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(4f, 0f, 2f, Color.argb(190, 0, 0, 0))
        }

        val layout = StaticLayout.Builder
            .obtain(text, 0, text.length, textPaint, maxTextWidthPx)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(4f, 1.12f)
            .setIncludePad(false)
            .build()

        var maxLineW = 0f
        for (i in 0 until layout.lineCount) {
            maxLineW = max(maxLineW, layout.getLineWidth(i))
        }
        val boxW = (maxLineW.roundToInt() + padH * 2).coerceIn(120, frameWidth)
        val boxH = (layout.height + padV * 2).coerceAtLeast(48)

        // Ensure even dimensions for clean GL texture sampling
        val bmpW = if (boxW % 2 == 0) boxW else boxW + 1
        val bmpH = if (boxH % 2 == 0) boxH else boxH + 1

        val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(185, 12, 14, 20)
            style = Paint.Style.FILL
        }
        val cornerRadius = textSizePx * 0.36f
        canvas.drawRoundRect(
            RectF(0f, 0f, bmpW.toFloat(), bmpH.toFloat()),
            cornerRadius,
            cornerRadius,
            bgPaint,
        )

        val dx = (bmpW - layout.width) / 2f
        val dy = padV.toFloat()
        canvas.save()
        canvas.translate(dx, dy)
        layout.draw(canvas)
        canvas.restore()

        return bitmap
    }
}
