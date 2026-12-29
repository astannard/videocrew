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

enum class CaptionStyle(
    val key: String,
    val label: String,
    val subtitle: String,
) {
    BOLD_POP("BOLD_POP", "Bold Pop", "Active word highlight · high impact"),
    MINIMAL_SHADOW("MINIMAL_SHADOW", "Minimal", "Crisp bold text · no box"),
    CLEAN_BOX("CLEAN_BOX", "Clean Box", "Classic dark pill background"),
    ;

    companion object {
        fun fromKey(key: String?): CaptionStyle =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: BOLD_POP
    }
}

enum class CaptionExportMode(
    val key: String,
    val label: String,
    val subtitle: String,
) {
    OFF(
        key = "OFF",
        label = "Off",
        subtitle = "No burned captions or subtitle file",
    ),
    FILE_ONLY(
        key = "FILE_ONLY",
        label = "File Only",
        subtitle = "Clean video + timed .SRT / .VTT file for CapCut, YouTube & editors",
    ),
    BURNED_AND_FILE(
        key = "BURNED_AND_FILE",
        label = "Burned + File",
        subtitle = "Animated captions on video + companion .SRT / .VTT file",
    ),
    ;

    val burnsIntoVideo: Boolean get() = this == BURNED_AND_FILE
    val exportsCaptionFile: Boolean get() = this != OFF

    companion object {
        fun fromKey(key: String?): CaptionExportMode? =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) }

        fun resolve(modeKey: String?, burnCaptions: Boolean): CaptionExportMode =
            fromKey(modeKey) ?: if (burnCaptions) BURNED_AND_FILE else OFF
    }
}

enum class CaptionPosition(
    val key: String,
    val label: String,
    val ndcAnchorY: Float,
) {
    SOCIAL_SAFE("SOCIAL_SAFE", "Social Safe", -0.54f),
    CLASSIC_BOTTOM("CLASSIC_BOTTOM", "Bottom", -0.76f),
    ;

    companion object {
        fun fromKey(key: String?): CaptionPosition =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: SOCIAL_SAFE
    }
}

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

    /** Captions show 3-4 words at a time; short sentences and long words can make a cue shorter. */
    const val DEFAULT_MAX_WORDS_PER_CUE = 4
    const val DEFAULT_MAX_CHARS_PER_CUE = 30
    private const val MIN_CUE_MS = 350L

    fun generateCues(
        segments: List<CaptionSegmentInput>,
        maxWordsPerCue: Int = DEFAULT_MAX_WORDS_PER_CUE,
        maxCharsPerCue: Int = DEFAULT_MAX_CHARS_PER_CUE,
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

            // Hold each cue long enough to read, but never squeeze later cues out of a fast shot
            val minCueMs = (activeSpan / chunks.size).coerceAtMost(MIN_CUE_MS)

            var cursorMs = activeStart
            chunks.forEachIndexed { idx, chunk ->
                val isLast = idx == chunks.lastIndex
                val cueEnd = if (isLast) {
                    activeEnd
                } else {
                    val share = ((weights[idx] / totalWeight) * activeSpan.toDouble()).toLong()
                    val reservedMs = minCueMs * (chunks.lastIndex - idx)
                    (cursorMs + share.coerceAtLeast(minCueMs)).coerceAtMost(activeEnd - reservedMs)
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

    /**
     * Resolves the 0-based active spoken word index inside [cue] at [timeMs] using
     * character-weighted timing so creator-style Bold Pop captions highlight each word naturally.
     */
    fun resolveActiveWordIndex(
        cue: CaptionCue,
        timeMs: Long,
    ): Int {
        val words = cue.text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.size <= 1) return 0
        val spanMs = (cue.endMs - cue.startMs).coerceAtLeast(1L)
        val progress = ((timeMs - cue.startMs).toDouble() / spanMs.toDouble()).coerceIn(0.0, 0.9999)
        val weights = words.map { w -> (w.length.coerceAtLeast(2) + 1).toDouble() }
        val totalWeight = weights.sum().coerceAtLeast(1.0)
        val targetWeight = progress * totalWeight
        var accum = 0.0
        for (idx in words.indices) {
            accum += weights[idx]
            if (targetWeight < accum) return idx
        }
        return words.lastIndex
    }

    internal fun splitIntoCaptionChunks(
        text: String,
        maxWordsPerCue: Int = DEFAULT_MAX_WORDS_PER_CUE,
        maxCharsPerCue: Int = DEFAULT_MAX_CHARS_PER_CUE,
    ): List<String> {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()

        // Break at sentence ends, and at clause ends once there are enough words to stand alone
        val phrases = mutableListOf<List<String>>()
        var current = mutableListOf<String>()
        for (word in words) {
            current += word
            val endsSentence = word.endsWith(".") || word.endsWith("!") || word.endsWith("?")
            val endsClause = word.endsWith(",") || word.endsWith(";") || word.endsWith(":") || word.endsWith("—")
            if (endsSentence || (endsClause && current.size >= 3)) {
                phrases += current
                current = mutableListOf()
            }
        }
        if (current.isNotEmpty()) phrases += current

        return phrases.flatMap { splitPhraseEvenly(it, maxWordsPerCue.coerceAtLeast(1), maxCharsPerCue) }
    }

    /**
     * Splits one phrase into the fewest similar-sized cues that fit both limits, so five words
     * become 3 + 2 rather than 4 and a stray single word.
     */
    private fun splitPhraseEvenly(
        words: List<String>,
        maxWords: Int,
        maxChars: Int,
    ): List<String> {
        var cueCount = (words.size + maxWords - 1) / maxWords
        while (true) {
            val baseSize = words.size / cueCount
            val largerCues = words.size % cueCount
            var from = 0
            val cues = List(cueCount) { i ->
                val size = baseSize + if (i < largerCues) 1 else 0
                words.subList(from, from + size).joinToString(" ").also { from += size }
            }
            if (cueCount >= words.size || cues.all { it.length <= maxChars }) return cues
            cueCount++
        }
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

    fun formatVtt(cues: List<CaptionCue>): String {
        if (cues.isEmpty()) return ""
        val sb = StringBuilder(cues.size * 64 + 16)
        sb.append("WEBVTT\n\n")
        cues.forEach { cue ->
            sb.append(formatVttTimestamp(cue.startMs))
                .append(" --> ")
                .append(formatVttTimestamp(cue.endMs))
                .append('\n')
            sb.append(cue.text).append("\n\n")
        }
        return sb.toString()
    }

    fun formatVttTimestamp(timeMs: Long): String {
        val clamped = timeMs.coerceAtLeast(0L)
        val hours = clamped / 3_600_000L
        val minutes = (clamped % 3_600_000L) / 60_000L
        val seconds = (clamped % 60_000L) / 1_000L
        val millis = clamped % 1_000L
        return String.format(Locale.US, "%02d:%02d:%02d.%03d", hours, minutes, seconds, millis)
    }

    private val srtTimestampArrowRegex =
        Regex("""^(\d{2}:\d{2}:\d{2}),(\d{3})\s*-->\s*(\d{2}:\d{2}:\d{2}),(\d{3})(.*)$""")

    /**
     * Converts an existing `.srt` file's contents into standard WebVTT (`.vtt`) format so
     * already-assembled videos can export `.vtt` for YouTube, Vimeo, and browser editors without
     * re-assembling.
     */
    fun convertSrtToVtt(srtContent: String): String {
        val normalized = srtContent.replace("\r\n", "\n").trim()
        if (normalized.isEmpty()) return ""
        val sb = StringBuilder(normalized.length + 16)
        sb.append("WEBVTT\n\n")
        val blocks = normalized.split(Regex("""\n{2,}"""))
        blocks.forEach { rawBlock ->
            val lines = rawBlock.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
            if (lines.isEmpty()) return@forEach
            val timeIdx = lines.indexOfFirst { srtTimestampArrowRegex.matches(it.trim()) }
            if (timeIdx < 0) return@forEach
            val vttTimeLine = srtTimestampArrowRegex.replace(lines[timeIdx].trim()) { m ->
                "${m.groupValues[1]}.${m.groupValues[2]} --> ${m.groupValues[3]}.${m.groupValues[4]}${m.groupValues[5]}"
            }
            val textLines = lines.drop(timeIdx + 1)
            if (textLines.isEmpty()) return@forEach
            sb.append(vttTimeLine).append('\n')
            textLines.forEach { sb.append(it).append('\n') }
            sb.append('\n')
        }
        return sb.toString()
    }

    /**
     * Extracts a clean plain-text transcript from `.srt` content (stripping cue numbers and
     * timestamps) for quick copy-paste into YouTube descriptions, LinkedIn posts, or social apps.
     */
    fun extractPlainTranscriptFromSrt(srtContent: String): String {
        val normalized = srtContent.replace("\r\n", "\n").trim()
        if (normalized.isEmpty()) return ""
        val linesOut = mutableListOf<String>()
        val blocks = normalized.split(Regex("""\n{2,}"""))
        blocks.forEach { rawBlock ->
            val lines = rawBlock.lines().map { it.trim() }.filter { it.isNotBlank() }
            val timeIdx = lines.indexOfFirst { srtTimestampArrowRegex.matches(it) }
            if (timeIdx >= 0) {
                val cueText = lines.drop(timeIdx + 1).joinToString(" ").trim()
                if (cueText.isNotBlank()) linesOut.add(cueText)
            }
        }
        return linesOut.joinToString(" ").replace(Regex("""\s+"""), " ").trim()
    }
}

/**
 * Fast, cached GPU [BitmapOverlay] that burns creator-style captions into the assembled Media3
 * video timeline. Supports [CaptionStyle.BOLD_POP] (word-by-word active gold highlight + thick
 * outline), [CaptionStyle.MINIMAL_SHADOW] (clean shadow without box), and [CaptionStyle.CLEAN_BOX],
 * anchored to either [CaptionPosition.SOCIAL_SAFE] or [CaptionPosition.CLASSIC_BOTTOM].
 */
@OptIn(UnstableApi::class)
class TimedCaptionBitmapOverlay(
    private val cues: List<CaptionCue>,
    videoWidth: Int,
    videoHeight: Int,
    private val style: CaptionStyle = CaptionStyle.BOLD_POP,
    position: CaptionPosition = CaptionPosition.SOCIAL_SAFE,
) : BitmapOverlay() {

    private val frameWidth = videoWidth.coerceAtLeast(480)
    private val frameHeight = videoHeight.coerceAtLeast(480)
    private var emptyBitmap: Bitmap? = null
    private val overlaySettings: StaticOverlaySettings = StaticOverlaySettings.Builder()
        .setBackgroundFrameAnchor(0f, position.ndcAnchorY)
        .setOverlayFrameAnchor(0f, 0f)
        .build()

    // Keyed by (cueIndex shl 16) or activeWordIndex; evicts previous cues as timeline advances
    private val renderedCache = HashMap<Long, Bitmap>()
    private var activeCueIndex = -1
    private var lastCueSearchIdx = 0

    override fun getBitmap(presentationTimeUs: Long): Bitmap {
        val timeMs = presentationTimeUs / 1_000L
        val cue = findCueAt(timeMs) ?: return ensureEmptyBitmap()
        val activeWordIdx = if (style == CaptionStyle.BOLD_POP) {
            SubtitleGenerator.resolveActiveWordIndex(cue, timeMs)
        } else {
            0
        }
        val cacheKey = (cue.index.toLong() shl 16) or (activeWordIdx.toLong() and 0xFFFFL)
        val cached = renderedCache[cacheKey]
        if (cached != null && !cached.isRecycled) {
            return cached
        }
        // Evict stale bitmaps from earlier cues so GPU texture memory stays bounded
        if (activeCueIndex != -1 && activeCueIndex != cue.index && renderedCache.size > 8) {
            val staleKeys = renderedCache.keys.filter { (it ushr 16).toInt() != cue.index }
            for (k in staleKeys) {
                renderedCache.remove(k)?.let { bmp ->
                    if (!bmp.isRecycled) bmp.recycle()
                }
            }
        }
        activeCueIndex = cue.index
        val rendered = when (style) {
            CaptionStyle.BOLD_POP -> renderBoldPopBitmap(cue.text, activeWordIdx)
            CaptionStyle.MINIMAL_SHADOW -> renderMinimalShadowBitmap(cue.text)
            CaptionStyle.CLEAN_BOX -> renderCleanBoxBitmap(cue.text)
        }
        renderedCache[cacheKey] = rendered
        return rendered
    }

    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings = overlaySettings

    override fun release() {
        super.release()
        renderedCache.values.forEach { bmp ->
            if (!bmp.isRecycled) bmp.recycle()
        }
        renderedCache.clear()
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

    private fun renderBoldPopBitmap(text: String, activeWordIndex: Int): Bitmap {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return ensureEmptyBitmap()

        val displayWords = words.map { it.uppercase(Locale.getDefault()) }
        val minDim = minOf(frameWidth, frameHeight)
        val textSizePx = (minDim * 0.056f).coerceIn(30f, 76f)
        val maxLineWidthPx = (frameWidth * 0.86f).coerceAtLeast(320f)
        val boldTypeface = Typeface.create("sans-serif-black", Typeface.BOLD)

        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = textSizePx
            typeface = boldTypeface
            color = Color.WHITE
            letterSpacing = 0.02f
        }
        val activeFillPaint = Paint(basePaint).apply {
            color = Color.rgb(255, 214, 79) // Creator warm gold highlight
            textSize = textSizePx * 1.08f
        }
        val strokePaint = Paint(basePaint).apply {
            style = Paint.Style.STROKE
            strokeWidth = (textSizePx * 0.19f).coerceIn(5f, 15f)
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            color = Color.argb(242, 10, 12, 18)
            setShadowLayer(textSizePx * 0.16f, 0f, textSizePx * 0.08f, Color.argb(210, 0, 0, 0))
        }
        val activeStrokePaint = Paint(strokePaint).apply {
            textSize = activeFillPaint.textSize
            strokeWidth = (activeFillPaint.textSize * 0.20f).coerceIn(6f, 16f)
        }
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(195, 16, 18, 28)
            style = Paint.Style.FILL
        }

        val spaceW = basePaint.measureText(" ") * 1.15f

        data class IndexedWord(val idx: Int, val text: String, val width: Float)
        val lines = mutableListOf<MutableList<IndexedWord>>()
        var currentLine = mutableListOf<IndexedWord>()
        var currentW = 0f

        for (i in displayWords.indices) {
            val wText = displayWords[i]
            val p = if (i == activeWordIndex) activeFillPaint else basePaint
            val wPx = p.measureText(wText)
            val projected = if (currentLine.isEmpty()) wPx else currentW + spaceW + wPx
            if (currentLine.isNotEmpty() && projected > maxLineWidthPx) {
                lines += currentLine
                currentLine = mutableListOf()
                currentW = 0f
            }
            currentLine += IndexedWord(i, wText, wPx)
            currentW = if (currentLine.size == 1) wPx else currentW + spaceW + wPx
        }
        if (currentLine.isNotEmpty()) lines += currentLine

        val fm = activeFillPaint.fontMetrics
        val lineHeightPx = (fm.descent - fm.ascent) * 1.18f
        val padH = (textSizePx * 0.55f).roundToInt()
        val padV = (textSizePx * 0.42f).roundToInt()

        val lineWidths = lines.map { line ->
            line.sumOf { it.width.toDouble() }.toFloat() +
                spaceW * (line.size - 1).coerceAtLeast(0)
        }
        val maxContentW = lineWidths.maxOrNull() ?: 120f
        val rawW = (maxContentW.roundToInt() + padH * 2).coerceIn(120, frameWidth)
        val rawH = ((lineHeightPx * lines.size).roundToInt() + padV * 2).coerceAtLeast(56)
        val bmpW = if (rawW % 2 == 0) rawW else rawW + 1
        val bmpH = if (rawH % 2 == 0) rawH else rawH + 1

        val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        lines.forEachIndexed { lineIdx, line ->
            val lineW = lineWidths[lineIdx]
            var x = (bmpW - lineW) / 2f
            val baselineY = padV.toFloat() + lineIdx * lineHeightPx - fm.ascent

            for (word in line) {
                val isActive = word.idx == activeWordIndex
                if (isActive) {
                    val pillPadX = textSizePx * 0.18f
                    val pillPadY = textSizePx * 0.10f
                    val pillRect = RectF(
                        x - pillPadX,
                        baselineY + fm.ascent - pillPadY,
                        x + word.width + pillPadX,
                        baselineY + fm.descent + pillPadY * 0.6f,
                    )
                    canvas.drawRoundRect(pillRect, textSizePx * 0.24f, textSizePx * 0.24f, pillPaint)
                    canvas.drawText(word.text, x, baselineY, activeStrokePaint)
                    canvas.drawText(word.text, x, baselineY, activeFillPaint)
                } else {
                    canvas.drawText(word.text, x, baselineY, strokePaint)
                    canvas.drawText(word.text, x, baselineY, basePaint)
                }
                x += word.width + spaceW
            }
        }
        return bitmap
    }

    private fun renderMinimalShadowBitmap(text: String): Bitmap {
        val minDim = minOf(frameWidth, frameHeight)
        val textSizePx = (minDim * 0.048f).coerceIn(28f, 66f)
        val maxTextWidthPx = (frameWidth * 0.86f).roundToInt().coerceAtLeast(320)
        val padH = (textSizePx * 0.45f).roundToInt()
        val padV = (textSizePx * 0.35f).roundToInt()

        val boldTypeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        val strokePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 0, 0, 0)
            textSize = textSizePx
            typeface = boldTypeface
            style = Paint.Style.STROKE
            strokeWidth = (textSizePx * 0.12f).coerceIn(3f, 9f)
            strokeJoin = Paint.Join.ROUND
            setShadowLayer(textSizePx * 0.18f, 0f, textSizePx * 0.08f, Color.argb(225, 0, 0, 0))
        }
        val fillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = textSizePx
            typeface = boldTypeface
        }

        val strokeLayout = StaticLayout.Builder
            .obtain(text, 0, text.length, strokePaint, maxTextWidthPx)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(4f, 1.12f)
            .setIncludePad(false)
            .build()
        val fillLayout = StaticLayout.Builder
            .obtain(text, 0, text.length, fillPaint, maxTextWidthPx)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(4f, 1.12f)
            .setIncludePad(false)
            .build()

        var maxLineW = 0f
        for (i in 0 until fillLayout.lineCount) {
            maxLineW = max(maxLineW, fillLayout.getLineWidth(i))
        }
        val boxW = (maxLineW.roundToInt() + padH * 2).coerceIn(120, frameWidth)
        val boxH = (fillLayout.height + padV * 2).coerceAtLeast(48)
        val bmpW = if (boxW % 2 == 0) boxW else boxW + 1
        val bmpH = if (boxH % 2 == 0) boxH else boxH + 1

        val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val dx = (bmpW - fillLayout.width) / 2f
        val dy = padV.toFloat()
        canvas.save()
        canvas.translate(dx, dy)
        strokeLayout.draw(canvas)
        fillLayout.draw(canvas)
        canvas.restore()
        return bitmap
    }

    private fun renderCleanBoxBitmap(text: String): Bitmap {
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
