package com.uppergrades.videoprodpro.domain

import android.graphics.Bitmap
import android.graphics.Camera
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.annotation.OptIn
import androidx.media3.common.OverlaySettings
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.StaticOverlaySettings
import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToInt

data class HookTitleColorSwatch(
    val name: String,
    val argb: Long,
)

enum class HookTitleStyle(val key: String, val label: String) {
    CINEMA_3D("CINEMA_3D", "3D Block"),
    SUBTLE_3D("SUBTLE_3D", "Subtle 3D"),
    FLAT_BOLD("FLAT_BOLD", "Bold"),
    CINEMATIC_PILL("CINEMATIC_PILL", "Cinema Card"),
    ;

    companion object {
        fun fromKey(key: String?): HookTitleStyle =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: CINEMA_3D
    }
}

enum class HookTitlePosition(val key: String, val label: String, val ndcAnchorY: Float) {
    TOP("TOP", "Top", 0.66f),
    UPPER("UPPER", "Upper Third", 0.42f),
    CENTER("CENTER", "Center", 0.08f),
    ;

    companion object {
        fun fromKey(key: String?): HookTitlePosition =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: UPPER
    }
}

data class HookTitleSizePreset(
    val label: String,
    val scale: Float,
)

data class HookTitleConfig(
    val enabled: Boolean = false,
    val text: String = "",
    val textColorArgb: Long = DEFAULT_OFF_WHITE_ARGB,
    val style: HookTitleStyle = HookTitleStyle.SUBTLE_3D,
    val position: HookTitlePosition = HookTitlePosition.UPPER,
    val durationMs: Long = DEFAULT_DURATION_MS,
    val fontSizeScale: Float = DEFAULT_FONT_SIZE_SCALE,
    val placeBehindPerson: Boolean = false,
) {
    val trimmedText: String
        get() = text.trim()

    val isActive: Boolean
        get() = enabled && trimmedText.isNotEmpty()

    companion object {
        /** Warm high-contrast editorial off-white default. */
        const val DEFAULT_OFF_WHITE_ARGB: Long = 0xFFF5F2EBL
        const val DEFAULT_DURATION_MS: Long = 3_000L
        const val MIN_DURATION_MS: Long = 1_500L
        const val MAX_DURATION_MS: Long = 10_000L
        const val DEFAULT_FONT_SIZE_SCALE: Float = 1.0f
        const val MIN_FONT_SIZE_SCALE: Float = 0.75f
        const val MAX_FONT_SIZE_SCALE: Float = 2.10f
        const val MAX_CHARS: Int = 64

        val DURATION_PRESETS_MS: List<Long> = listOf(2_000L, 3_000L, 4_000L, 6_000L, 8_000L)

        val SIZE_PRESETS: List<HookTitleSizePreset> = listOf(
            HookTitleSizePreset("Normal", 1.0f),
            HookTitleSizePreset("Big", 1.30f),
            HookTitleSizePreset("Huge", 1.65f),
            HookTitleSizePreset("Chunky", 2.0f),
        )

        val COLOR_SWATCHES: List<HookTitleColorSwatch> = listOf(
            HookTitleColorSwatch("Off-White", DEFAULT_OFF_WHITE_ARGB),
            HookTitleColorSwatch("Cool Silver", 0xFFD4DBE4L),
            HookTitleColorSwatch("White", 0xFFFFFFFFL),
            HookTitleColorSwatch("Warm Gold", 0xFFFFD166L),
            HookTitleColorSwatch("Soft Yellow", 0xFFFEF08AL),
            HookTitleColorSwatch("Cyan", 0xFF67E8F9L),
            HookTitleColorSwatch("Mint", 0xFF6EE7B7L),
            HookTitleColorSwatch("Coral", 0xFFFF7B72L),
            HookTitleColorSwatch("Charcoal", 0xFF14171DL),
        )

        /** Relative luminance check (0..1) used to pick dark vs light contrast stroke/extrusion. */
        fun isDarkColor(argb: Long): Boolean {
            val r = ((argb shr 16) and 0xFF) / 255f
            val g = ((argb shr 8) and 0xFF) / 255f
            val b = (argb and 0xFF) / 255f
            val luminance = 0.2126f * r + 0.7152f * g + 0.0722f * b
            return luminance < 0.32f
        }

        fun colorNameFor(argb: Long): String =
            COLOR_SWATCHES.firstOrNull { it.argb == argb }?.name ?: "Custom"
    }
}

data class HookTitleFrameState(
    val visible: Boolean,
    val alpha: Float,
    val scale: Float,
    val anchorYOffset: Float,
) {
    companion object {
        val HIDDEN = HookTitleFrameState(
            visible = false,
            alpha = 0f,
            scale = 1f,
            anchorYOffset = 0f,
        )
    }
}

/**
 * Pure animation timeline for the opening hook title (entrance pop-in, subtle hold drift, exit fade).
 */
object HookTitleAnimator {
    private const val ENTER_DURATION_MS = 380L
    private const val EXIT_DURATION_MS = 450L

    fun evaluate(
        presentationTimeMs: Long,
        startTimeMs: Long,
        durationMs: Long,
    ): HookTitleFrameState {
        val clampedDuration = durationMs.coerceIn(
            HookTitleConfig.MIN_DURATION_MS,
            HookTitleConfig.MAX_DURATION_MS,
        )
        val elapsed = presentationTimeMs - startTimeMs
        if (elapsed < 0L || elapsed > clampedDuration) {
            return HookTitleFrameState.HIDDEN
        }

        val enterEnd = ENTER_DURATION_MS.coerceAtMost(clampedDuration / 3L)
        val exitStart = (clampedDuration - EXIT_DURATION_MS).coerceAtLeast(enterEnd)

        return when {
            elapsed < enterEnd -> {
                val t = (elapsed.toFloat() / enterEnd.coerceAtLeast(1L)).coerceIn(0f, 1f)
                val eased = 1f - (1f - t).pow(3)
                HookTitleFrameState(
                    visible = true,
                    alpha = eased,
                    scale = 0.90f + 0.10f * eased,
                    anchorYOffset = (1f - eased) * -0.035f,
                )
            }
            elapsed > exitStart -> {
                val exitSpan = (clampedDuration - exitStart).coerceAtLeast(1L)
                val t = ((elapsed - exitStart).toFloat() / exitSpan).coerceIn(0f, 1f)
                val eased = t * t * (3f - 2f * t)
                HookTitleFrameState(
                    visible = true,
                    alpha = (1f - eased).coerceIn(0f, 1f),
                    scale = 1.025f + 0.025f * eased,
                    anchorYOffset = 0.01f * eased,
                )
            }
            else -> {
                val holdSpan = (exitStart - enterEnd).coerceAtLeast(1L)
                val holdProgress = ((elapsed - enterEnd).toFloat() / holdSpan).coerceIn(0f, 1f)
                HookTitleFrameState(
                    visible = true,
                    alpha = 1f,
                    scale = 1.0f + 0.025f * holdProgress,
                    anchorYOffset = 0f,
                )
            }
        }
    }
}

/**
 * GPU-cached Media3 [BitmapOverlay] rendering a large, high-contrast sans-serif opening hook title
 * with optional subtle 3D depth extrusion + perspective tilt.
 *
 * Renders the title bitmap only once and animates entrance, gentle drift, and exit fade purely via
 * per-frame GPU [OverlaySettings] (zero redundant texture uploads).
 */
@OptIn(UnstableApi::class)
class HookTitleBitmapOverlay(
    private val config: HookTitleConfig,
    private val startTimeMs: Long = 0L,
    videoWidth: Int,
    videoHeight: Int,
    private val subjectMasks: SubjectMaskSequence? = null,
) : BitmapOverlay() {

    private val frameWidth = videoWidth.coerceAtLeast(480)
    private val frameHeight = videoHeight.coerceAtLeast(480)
    private var emptyBitmap: Bitmap? = null
    private var titleBitmap: Bitmap? = null
    private var baseTitlePixels: IntArray? = null
    private var maskedPixels: IntArray? = null
    private var maskedBitmapA: Bitmap? = null
    private var maskedBitmapB: Bitmap? = null
    private var useBufferA: Boolean = true
    private var lastMaskFrameIndex: Int = -2
    private var lastActiveMaskedBitmap: Bitmap? = null

    private val hiddenSettings: StaticOverlaySettings = StaticOverlaySettings.Builder()
        .setAlphaScale(0f)
        .setBackgroundFrameAnchor(0f, config.position.ndcAnchorY)
        .setOverlayFrameAnchor(0f, 0f)
        .build()

    override fun getBitmap(presentationTimeUs: Long): Bitmap {
        if (!config.isActive) return ensureEmptyBitmap()
        val timeMs = presentationTimeUs / 1_000L
        val frame = HookTitleAnimator.evaluate(
            presentationTimeMs = timeMs,
            startTimeMs = startTimeMs,
            durationMs = config.durationMs,
        )
        if (!frame.visible) return ensureEmptyBitmap()

        val baseBitmap = ensureTitleBitmap()
        val masks = subjectMasks
        if (!config.placeBehindPerson || masks == null || masks.isEmpty) {
            return baseBitmap
        }

        val elapsedMs = (timeMs - startTimeMs).coerceAtLeast(0L)
        val maskIdx = masks.frameIndexAt(elapsedMs)
        val maskFrame = masks.frames.getOrNull(maskIdx) ?: return baseBitmap

        // Reuse the previous masked buffer when multiple video frames share the same mask step
        val cached = lastActiveMaskedBitmap
        if (maskIdx == lastMaskFrameIndex && cached != null && !cached.isRecycled) {
            return cached
        }

        val bmpW = baseBitmap.width
        val bmpH = baseBitmap.height
        val pixelCount = bmpW * bmpH
        val basePixels = baseTitlePixels?.takeIf { it.size == pixelCount }
            ?: IntArray(pixelCount).also {
                baseBitmap.getPixels(it, 0, bmpW, 0, 0, bmpW, bmpH)
                baseTitlePixels = it
            }
        val outPixels = maskedPixels?.takeIf { it.size == pixelCount }
            ?: IntArray(pixelCount).also { maskedPixels = it }

        val anchorY = resolveSafeAnchorY(frame, bmpH)
        val overlayRect = SubjectMaskMath.computeOverlayNormalizedRect(
            overlayWidth = bmpW,
            overlayHeight = bmpH,
            videoWidth = frameWidth,
            videoHeight = frameHeight,
            ndcAnchorX = 0f,
            ndcAnchorY = anchorY,
            scale = frame.scale,
        )
        SubjectMaskMath.applySubjectCutoutToTitlePixels(
            basePixels = basePixels,
            outPixels = outPixels,
            overlayWidth = bmpW,
            overlayHeight = bmpH,
            mask = maskFrame,
            overlayRect = overlayRect,
        )

        // Alternate between two pre-allocated buffers so Media3 BitmapOverlay sees a new Bitmap
        // instance reference and uploads the updated masked cutout texture to OpenGL cleanly.
        val targetBitmap = obtainNextMaskedBuffer(bmpW, bmpH)
        targetBitmap.setPixels(outPixels, 0, bmpW, 0, 0, bmpW, bmpH)
        lastMaskFrameIndex = maskIdx
        lastActiveMaskedBitmap = targetBitmap
        return targetBitmap
    }

    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
        if (!config.isActive) return hiddenSettings
        val timeMs = presentationTimeUs / 1_000L
        val frame = HookTitleAnimator.evaluate(
            presentationTimeMs = timeMs,
            startTimeMs = startTimeMs,
            durationMs = config.durationMs,
        )
        if (!frame.visible) return hiddenSettings
        val baseBitmap = ensureTitleBitmap()
        val anchorY = resolveSafeAnchorY(frame, baseBitmap.height)
        return StaticOverlaySettings.Builder()
            .setBackgroundFrameAnchor(0f, anchorY)
            .setOverlayFrameAnchor(0f, 0f)
            .setScale(frame.scale, frame.scale)
            .setAlphaScale(frame.alpha)
            .build()
    }

    private fun resolveSafeAnchorY(frame: HookTitleFrameState, overlayHeightPx: Int): Float {
        // Keep Top-positioned titles (including Huge/Chunky multi-line text) safely inside top edge
        val halfNdcHeight = (overlayHeightPx * frame.scale) / frameHeight.toFloat()
        val maxSafeAnchorY = (0.98f - halfNdcHeight).coerceAtLeast(0f)
        return (config.position.ndcAnchorY + frame.anchorYOffset).coerceIn(-0.9f, maxSafeAnchorY)
    }

    override fun release() {
        super.release()
        titleBitmap?.let { bmp -> if (!bmp.isRecycled) bmp.recycle() }
        titleBitmap = null
        maskedBitmapA?.let { bmp -> if (!bmp.isRecycled) bmp.recycle() }
        maskedBitmapA = null
        maskedBitmapB?.let { bmp -> if (!bmp.isRecycled) bmp.recycle() }
        maskedBitmapB = null
        lastActiveMaskedBitmap = null
        baseTitlePixels = null
        maskedPixels = null
        emptyBitmap?.let { bmp -> if (!bmp.isRecycled) bmp.recycle() }
        emptyBitmap = null
    }

    private fun obtainNextMaskedBuffer(width: Int, height: Int): Bitmap {
        useBufferA = !useBufferA
        return if (useBufferA) {
            val current = maskedBitmapA
            if (current != null && !current.isRecycled && current.width == width && current.height == height) {
                current
            } else {
                current?.let { if (!it.isRecycled) it.recycle() }
                Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { maskedBitmapA = it }
            }
        } else {
            val current = maskedBitmapB
            if (current != null && !current.isRecycled && current.width == width && current.height == height) {
                current
            } else {
                current?.let { if (!it.isRecycled) it.recycle() }
                Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { maskedBitmapB = it }
            }
        }
    }

    private fun ensureEmptyBitmap(): Bitmap {
        val current = emptyBitmap
        if (current != null && !current.isRecycled) return current
        return Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888).also { emptyBitmap = it }
    }

    private fun ensureTitleBitmap(): Bitmap {
        val current = titleBitmap
        if (current != null && !current.isRecycled) return current
        return HookTitleRenderer.renderBitmap(
            config = config,
            videoWidth = frameWidth,
            videoHeight = frameHeight,
        ).also { titleBitmap = it }
    }
}

/**
 * Shared resolution-independent bitmap renderer used by both:
 * - [HookTitleBitmapOverlay] during Media3 MP4 export, and
 * - Assembly Studio's live preview stage so preview and export match pixel-for-pixel.
 */
object HookTitleRenderer {
    fun renderBitmap(
        config: HookTitleConfig,
        videoWidth: Int,
        videoHeight: Int,
    ): Bitmap {
        val frameWidth = videoWidth.coerceAtLeast(360)
        val frameHeight = videoHeight.coerceAtLeast(360)
        val rawText = config.trimmedText.take(HookTitleConfig.MAX_CHARS)
        val isCinema3D = config.style == HookTitleStyle.CINEMA_3D
        val displayText = if (isCinema3D) rawText.uppercase(Locale.getDefault()) else rawText
        val minDim = minOf(frameWidth, frameHeight)
        val sizeMultiplier = config.fontSizeScale.coerceIn(
            HookTitleConfig.MIN_FONT_SIZE_SCALE,
            HookTitleConfig.MAX_FONT_SIZE_SCALE,
        )
        val isChunkySize = sizeMultiplier >= 1.35f
        val baseSizeScale = when {
            displayText.length <= 16 -> 0.088f
            displayText.length <= 32 -> 0.074f
            else -> 0.062f
        }
        // Proportional sizing across 720p, 1080p, and 4K, scaled smoothly up to huge chunky poster text
        val textSizePx = (minDim * baseSizeScale * sizeMultiplier).coerceIn(30f, minDim * 0.28f)
        val cinemaExtrusionPx = if (isCinema3D) {
            (textSizePx * (if (isChunkySize) 0.28f else 0.25f)).coerceAtLeast(10f)
        } else {
            0f
        }
        val subtleExtrusionPx = if (config.style == HookTitleStyle.SUBTLE_3D) {
            (textSizePx * (if (isChunkySize) 0.125f else 0.11f)).roundToInt().coerceAtLeast(3)
        } else {
            0
        }
        val padH = if (isCinema3D) {
            (textSizePx * 0.42f + cinemaExtrusionPx * 1.15f).roundToInt()
        } else {
            (textSizePx * 0.48f).roundToInt() + subtleExtrusionPx
        }
        val padV = if (isCinema3D) {
            (textSizePx * 0.38f + cinemaExtrusionPx * 0.70f).roundToInt()
        } else {
            (textSizePx * 0.42f).roundToInt() + subtleExtrusionPx
        }
        val maxTextWidthPx = if (isCinema3D) {
            (frameWidth - padH * 2).coerceIn(220, (frameWidth * 0.88f).roundToInt())
        } else {
            (frameWidth * (if (isChunkySize) 0.92f else 0.86f)).roundToInt().coerceAtLeast(240)
        }
        val lineSpacingMultiplier = when {
            isCinema3D -> if (isChunkySize) 0.92f else 0.98f
            isChunkySize -> 0.94f
            else -> 1.04f
        }

        // Ultra-bold / Black weight 900 on API 28+ gives true chunky poster-style & architectural headlines
        val sansHeavy = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val weight = if (isChunkySize) 900 else 800
            Typeface.create(Typeface.SANS_SERIF, weight, false)
        } else {
            Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val isDarkText = HookTitleConfig.isDarkColor(config.textColorArgb)
        val fillColorInt = config.textColorArgb.toInt()
        val strokeColorInt = if (isDarkText) Color.argb(235, 245, 242, 235) else Color.argb(235, 14, 17, 24)
        val extrusionColorInt = if (isDarkText) Color.argb(190, 210, 206, 198) else Color.argb(215, 18, 22, 32)
        val shadowColorInt = if (isDarkText) Color.argb(165, 255, 255, 255) else Color.argb(210, 0, 0, 0)

        val measurePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = textSizePx
            typeface = sansHeavy
            letterSpacing = when {
                isCinema3D -> if (isChunkySize) 0.03f else 0.055f
                isChunkySize -> -0.035f
                else -> -0.02f
            }
            isFakeBoldText = isChunkySize && !isCinema3D
        }

        val layout = StaticLayout.Builder
            .obtain(displayText, 0, displayText.length, measurePaint, maxTextWidthPx)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setIncludePad(false)
            .setLineSpacing(0f, lineSpacingMultiplier)
            .setMaxLines(3)
            .build()

        var maxLineW = 0f
        for (i in 0 until layout.lineCount) {
            maxLineW = maxOf(maxLineW, layout.getLineWidth(i))
        }
        val textBlockWidth = maxLineW.roundToInt().coerceIn(64, maxTextWidthPx)
        val textBlockHeight = layout.height.coerceAtLeast(36)

        val bmpW = (textBlockWidth + padH * 2).coerceAtMost(frameWidth)
        val bmpH = (textBlockHeight + padV * 2).coerceAtMost((frameHeight * 0.78f).roundToInt())

        val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val textOriginX = (bmpW - layout.width) / 2f
        val textOriginY = (bmpH - textBlockHeight) / 2f

        if (isCinema3D) {
            renderCinema3DBlockTitle(
                canvas = canvas,
                displayText = displayText,
                measurePaint = measurePaint,
                layoutWidth = layout.width,
                textBlockHeight = textBlockHeight,
                lineSpacingMultiplier = lineSpacingMultiplier,
                textOriginX = textOriginX,
                textOriginY = textOriginY,
                bmpW = bmpW,
                bmpH = bmpH,
                textSizePx = textSizePx,
                totalExtrusionPx = cinemaExtrusionPx,
                fillColorInt = fillColorInt,
                isDarkText = isDarkText,
            )
            return bitmap
        }

        // Subtle 3D perspective camera transform for SUBTLE_3D style
        if (config.style == HookTitleStyle.SUBTLE_3D) {
            val camera = Camera()
            val matrix = Matrix()
            camera.save()
            camera.setLocation(0f, 0f, -14f)
            camera.rotateX(4.0f)
            camera.rotateY(-4.5f)
            camera.getMatrix(matrix)
            camera.restore()
            matrix.preTranslate(-bmpW / 2f, -bmpH / 2f)
            matrix.postTranslate(bmpW / 2f, bmpH / 2f)
            canvas.save()
            canvas.concat(matrix)
        }

        // Optional frosted cinema card behind the title
        if (config.style == HookTitleStyle.CINEMATIC_PILL) {
            val cardPadH = textSizePx * 0.44f
            val cardPadV = textSizePx * 0.28f
            val cardLeft = ((bmpW - textBlockWidth) / 2f - cardPadH).coerceAtLeast(10f)
            val cardRight = ((bmpW + textBlockWidth) / 2f + cardPadH).coerceAtMost(bmpW - 10f)
            val cardTop = (textOriginY - cardPadV).coerceAtLeast(10f)
            val cardBottom = (textOriginY + textBlockHeight + cardPadV).coerceAtMost(bmpH - 10f)
            val cardRect = RectF(cardLeft, cardTop, cardRight, cardBottom)
            val cornerRadius = textSizePx * 0.30f

            val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isDarkText) Color.argb(215, 245, 242, 235) else Color.argb(188, 12, 16, 24)
                setShadowLayer(textSizePx * 0.28f, 0f, textSizePx * 0.12f, Color.argb(160, 0, 0, 0))
            }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = (textSizePx * 0.03f).coerceAtLeast(1.5f)
                color = if (isDarkText) Color.argb(90, 20, 23, 29) else Color.argb(72, 255, 255, 255)
            }
            canvas.drawRoundRect(cardRect, cornerRadius, cornerRadius, cardPaint)
            canvas.drawRoundRect(cardRect, cornerRadius, cornerRadius, borderPaint)
        }

        // Helper to render the aligned text block with a given paint & offset
        fun drawLayoutWith(paint: TextPaint, dx: Float, dy: Float) {
            val styledLayout = StaticLayout.Builder
                .obtain(displayText, 0, displayText.length, paint, layout.width)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setIncludePad(false)
                .setLineSpacing(0f, lineSpacingMultiplier)
                .setMaxLines(3)
                .build()
            canvas.save()
            canvas.translate(textOriginX + dx, textOriginY + dy)
            styledLayout.draw(canvas)
            canvas.restore()
        }

        // 1. Soft diffused drop shadow behind everything
        val dropShadowPaint = TextPaint(measurePaint).apply {
            style = Paint.Style.FILL
            color = Color.TRANSPARENT
            setShadowLayer(
                textSizePx * 0.24f,
                subtleExtrusionPx * 0.55f,
                textSizePx * 0.14f + subtleExtrusionPx * 0.7f,
                shadowColorInt,
            )
        }
        drawLayoutWith(dropShadowPaint, 0f, 0f)

        // 2. Layered 3D depth extrusion slices (SUBTLE_3D)
        if (config.style == HookTitleStyle.SUBTLE_3D && subtleExtrusionPx > 0) {
            val steps = 7
            for (step in steps downTo 1) {
                val frac = step.toFloat() / steps.toFloat()
                val sliceAlpha = ((1f - frac * 0.35f) * Color.alpha(extrusionColorInt)).roundToInt().coerceIn(40, 235)
                val sliceColor = Color.argb(
                    sliceAlpha,
                    Color.red(extrusionColorInt),
                    Color.green(extrusionColorInt),
                    Color.blue(extrusionColorInt),
                )
                val slicePaint = TextPaint(measurePaint).apply {
                    style = Paint.Style.FILL_AND_STROKE
                    strokeWidth = (textSizePx * 0.055f).coerceAtLeast(2f)
                    strokeJoin = Paint.Join.ROUND
                    color = sliceColor
                }
                drawLayoutWith(
                    paint = slicePaint,
                    dx = subtleExtrusionPx * 0.55f * frac,
                    dy = subtleExtrusionPx * 0.90f * frac,
                )
            }
        }

        // 3. High-contrast crisp edge stroke
        val strokePaint = TextPaint(measurePaint).apply {
            style = Paint.Style.STROKE
            strokeWidth = (textSizePx * 0.075f).coerceAtLeast(2.5f)
            strokeJoin = Paint.Join.ROUND
            color = strokeColorInt
        }
        drawLayoutWith(strokePaint, 0f, 0f)

        // 4. Crisp front face fill
        val fillPaint = TextPaint(measurePaint).apply {
            style = Paint.Style.FILL
            color = fillColorInt
        }
        drawLayoutWith(fillPaint, 0f, 0f)

        if (config.style == HookTitleStyle.SUBTLE_3D) {
            canvas.restore()
        }

        return bitmap
    }

    /**
     * Renders architectural 3D extruded floating block letters (Fringe / Panic Room aesthetic):
     * - Real Z-axis 3D perspective camera projection per extrusion slice
     * - 32 dense shaded metallic/stone side-wall slices with directional sky-to-shadow gradient
     * - Sharp machined bevel rim + sculpted metallic front face gradient
     */
    private fun renderCinema3DBlockTitle(
        canvas: Canvas,
        displayText: String,
        measurePaint: TextPaint,
        layoutWidth: Int,
        textBlockHeight: Int,
        lineSpacingMultiplier: Float,
        textOriginX: Float,
        textOriginY: Float,
        bmpW: Int,
        bmpH: Int,
        textSizePx: Float,
        totalExtrusionPx: Float,
        fillColorInt: Int,
        isDarkText: Boolean,
    ) {
        val focalPx = maxOf(bmpW, bmpH) * 2.15f
        val camZUnits = -(focalPx / 72f)
        val pivotX = bmpW * 0.36f
        val pivotY = bmpH * 0.48f
        val sliceCamera = Camera()
        val sliceMatrix = Matrix()

        // Slight leftward shift so the deep right-hand extrusion balances visually in the frame
        val baseOriginX = textOriginX - totalExtrusionPx * 0.28f
        val baseOriginY = textOriginY - totalExtrusionPx * 0.08f

        fun drawProjectedSlice(
            paint: TextPaint,
            dx: Float,
            dy: Float,
            zDepthPx: Float,
        ) {
            sliceCamera.save()
            sliceCamera.setLocation(0f, 0f, camZUnits)
            sliceCamera.rotateY(9.5f)
            sliceCamera.rotateX(3.8f)
            sliceCamera.translate(0f, 0f, zDepthPx)
            sliceCamera.getMatrix(sliceMatrix)
            sliceCamera.restore()
            sliceMatrix.preTranslate(-pivotX, -pivotY)
            sliceMatrix.postTranslate(pivotX, pivotY)

            val styledLayout = StaticLayout.Builder
                .obtain(displayText, 0, displayText.length, paint, layoutWidth)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setIncludePad(false)
                .setLineSpacing(0f, lineSpacingMultiplier)
                .setMaxLines(3)
                .build()

            canvas.save()
            canvas.concat(sliceMatrix)
            canvas.translate(baseOriginX + dx, baseOriginY + dy)
            styledLayout.draw(canvas)
            canvas.restore()
        }

        // 1. Soft atmospheric ambient shadow behind the back face
        val backShadowPaint = TextPaint(measurePaint).apply {
            style = Paint.Style.FILL
            color = Color.TRANSPARENT
            setShadowLayer(
                textSizePx * 0.28f,
                totalExtrusionPx * 0.18f,
                textSizePx * 0.14f,
                Color.argb(190, 0, 0, 0),
            )
        }
        drawProjectedSlice(
            paint = backShadowPaint,
            dx = totalExtrusionPx * 0.72f,
            dy = totalExtrusionPx * 0.24f,
            zDepthPx = totalExtrusionPx * 1.25f,
        )

        // 2. Solid 32-slice architectural 3D extrusion walls with depth + vertical sky-to-ground lighting
        val slices = 32
        val sideStrokeW = (textSizePx * 0.022f).coerceAtLeast(1.25f)
        val slicePaint = TextPaint(measurePaint).apply {
            style = Paint.Style.FILL_AND_STROKE
            strokeWidth = sideStrokeW
            strokeJoin = Paint.Join.MITER
            strokeMiter = 4f
        }
        val blockH = textBlockHeight.toFloat().coerceAtLeast(1f)
        for (step in slices downTo 1) {
            val t = step.toFloat() / slices.toFloat() // 1.0 = back wall, 0.0 = front face
            val depthShade = if (isDarkText) {
                0.34f - 0.22f * t
            } else {
                0.44f - 0.34f * t
            }
            val topWallColor = if (isDarkText) {
                val v = ((depthShade * 1.30f) * 255f).roundToInt().coerceIn(22, 130)
                Color.rgb(v, (v * 1.02f).roundToInt().coerceAtMost(255), (v * 1.08f).roundToInt().coerceAtMost(255))
            } else {
                scaleRgbCool(fillColorInt, depthShade * 1.24f)
            }
            val bottomWallColor = if (isDarkText) {
                val v = ((depthShade * 0.70f) * 255f).roundToInt().coerceIn(12, 90)
                Color.rgb(v, v, (v * 1.06f).roundToInt().coerceAtMost(255))
            } else {
                scaleRgbCool(fillColorInt, depthShade * 0.72f)
            }
            slicePaint.shader = LinearGradient(
                0f,
                0f,
                0f,
                blockH,
                topWallColor,
                bottomWallColor,
                Shader.TileMode.CLAMP,
            )
            drawProjectedSlice(
                paint = slicePaint,
                dx = totalExtrusionPx * 0.70f * t,
                dy = totalExtrusionPx * 0.22f * t,
                zDepthPx = totalExtrusionPx * 1.25f * t,
            )
        }

        // 3. Crisp physical crease stroke right where the front face meets the 3D side wall
        val edgeCreasePaint = TextPaint(measurePaint).apply {
            style = Paint.Style.STROKE
            strokeWidth = (textSizePx * 0.026f).coerceAtLeast(1.6f)
            strokeJoin = Paint.Join.MITER
            strokeMiter = 4f
            color = if (isDarkText) Color.argb(180, 210, 216, 226) else Color.argb(215, 16, 20, 28)
        }
        drawProjectedSlice(paint = edgeCreasePaint, dx = 0f, dy = 0f, zDepthPx = 0f)

        // 4. Machined top-left specular bevel rim (peeks cleanly from behind the front face)
        val bevelShift = (textSizePx * 0.011f).coerceAtLeast(1f)
        val bevelRimPaint = TextPaint(measurePaint).apply {
            style = Paint.Style.FILL
            color = if (isDarkText) {
                Color.argb(150, 175, 184, 198)
            } else {
                Color.argb(175, 255, 255, 255)
            }
        }
        drawProjectedSlice(
            paint = bevelRimPaint,
            dx = -bevelShift,
            dy = -bevelShift,
            zDepthPx = 0f,
        )

        // 5. Sculpted metallic / stone front face gradient
        val topFace = if (isDarkText) {
            blendToward(fillColorInt, Color.rgb(92, 100, 114), 0.35f)
        } else {
            blendToward(fillColorInt, Color.WHITE, 0.22f)
        }
        val midFace = fillColorInt
        val lowerMidFace = if (isDarkText) {
            scaleRgbCool(fillColorInt, 0.85f)
        } else {
            scaleRgbCool(fillColorInt, 0.86f)
        }
        val bottomFace = if (isDarkText) {
            scaleRgbCool(fillColorInt, 0.68f)
        } else {
            scaleRgbCool(fillColorInt, 0.72f)
        }
        val frontFacePaint = TextPaint(measurePaint).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                0f,
                0f,
                0f,
                blockH,
                intArrayOf(topFace, midFace, lowerMidFace, bottomFace),
                floatArrayOf(0f, 0.40f, 0.74f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        drawProjectedSlice(paint = frontFacePaint, dx = 0f, dy = 0f, zDepthPx = 0f)
    }

    private fun scaleRgbCool(colorInt: Int, factor: Float): Int {
        val r = (Color.red(colorInt) * factor * 0.96f).roundToInt().coerceIn(8, 255)
        val g = (Color.green(colorInt) * factor * 0.99f).roundToInt().coerceIn(10, 255)
        val b = (Color.blue(colorInt) * factor * 1.06f).roundToInt().coerceIn(14, 255)
        return Color.rgb(r, g, b)
    }

    private fun blendToward(baseColorInt: Int, targetColorInt: Int, fraction: Float): Int {
        val t = fraction.coerceIn(0f, 1f)
        val r = (Color.red(baseColorInt) + (Color.red(targetColorInt) - Color.red(baseColorInt)) * t).roundToInt().coerceIn(0, 255)
        val g = (Color.green(baseColorInt) + (Color.green(targetColorInt) - Color.green(baseColorInt)) * t).roundToInt().coerceIn(0, 255)
        val b = (Color.blue(baseColorInt) + (Color.blue(targetColorInt) - Color.blue(baseColorInt)) * t).roundToInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }
}
