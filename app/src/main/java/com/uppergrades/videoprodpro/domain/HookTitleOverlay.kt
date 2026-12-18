package com.uppergrades.videoprodpro.domain

import android.graphics.Bitmap
import android.graphics.Camera
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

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

enum class HookTitleExitTransition(val key: String, val label: String) {
    FADE("FADE", "Soft Fade"),
    UNSTICK_DROP("UNSTICK_DROP", "Peel & Drop"),
    ;

    companion object {
        fun fromKey(key: String?): HookTitleExitTransition =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: FADE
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
    val exitTransition: HookTitleExitTransition = HookTitleExitTransition.FADE,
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
    val exitProgress: Float = 0f,
) {
    companion object {
        val HIDDEN = HookTitleFrameState(
            visible = false,
            alpha = 0f,
            scale = 1f,
            anchorYOffset = 0f,
            exitProgress = 0f,
        )
    }
}

/**
 * Per-letter deterministic choreography parameters for the physical "Peel & Drop" exit.
 */
data class GlyphDropTiming(
    val glyphIndex: Int,
    val startFraction: Float,
    val durationFraction: Float,
    val cornerSign: Float,
    val driftXSign: Float,
    val yawDir: Float,
    val wobbleAmpDeg: Float,
    val maxRollDeg: Float,
    val maxPitchDeg: Float,
)

/**
 * Pure-JVM 3D physical pose for a single solid letter during the "Peel & Drop" exit.
 */
data class GlyphDropPose(
    val visible: Boolean,
    val detached: Boolean,
    val localProgress: Float,
    val offsetXNorm: Float,
    val offsetYNorm: Float,
    val pitchXDeg: Float,
    val yawYDeg: Float,
    val rollZDeg: Float,
    val shadowSeparation: Float,
    val frontDarken: Float,
    val topLightBoost: Float,
)

/**
 * Pure-JVM physics engine for the solid 3D "Peel & Drop" exit animation.
 *
 * Each letter detaches at a staggered, organic time as if the glue holding it to the room wall
 * gave out: first leaning forward on one bottom corner hinge while its wall shadow pulls away,
 * then shearing free and tumbling forward under gravity straight out the bottom of the frame.
 */
object HookTitleDropPhysics {
    private const val PEEL_PHASE_END = 0.24f

    /** Exit duration scaled cleanly so 2s titles still hold visibly while 3s–8s titles breathe. */
    fun exitDurationMs(hookDurationMs: Long): Long {
        val clamped = hookDurationMs.coerceIn(
            HookTitleConfig.MIN_DURATION_MS,
            HookTitleConfig.MAX_DURATION_MS,
        )
        return when {
            clamped <= 2_000L -> (clamped * 0.48f).roundToInt().toLong().coerceIn(750L, 960L)
            clamped < 3_000L -> 1_150L
            else -> 1_350L
        }
    }

    /**
     * Builds a deterministic, irregular stagger schedule seeded from [displayText] so live
     * preview and exported MP4 share the exact same organic drop choreography.
     */
    fun buildSchedule(displayText: String, glyphCount: Int): List<GlyphDropTiming> {
        if (glyphCount <= 0) return emptyList()
        var seed = 0x5F3759DFL xor displayText.hashCode().toLong()
        fun nextUnit(): Float {
            seed = (seed * 6364136223846793005L + 1442695040888963407L)
            val bits = ((seed ushr 33) and 0x7FFFFFFFL).toFloat()
            return (bits / 0x7FFFFFFFL.toFloat()).coerceIn(0f, 0.9999f)
        }

        // Deterministic Fisher-Yates permutation so letters pop loose organically (not dominoes)
        val order = IntArray(glyphCount) { it }
        for (i in glyphCount - 1 downTo 1) {
            val j = floor(nextUnit() * (i + 1)).toInt().coerceIn(0, i)
            val tmp = order[i]
            order[i] = order[j]
            order[j] = tmp
        }

        val maxStart = if (glyphCount == 1) 0f else 0.46f
        val timings = arrayOfNulls<GlyphDropTiming>(glyphCount)
        for (rank in 0 until glyphCount) {
            val glyphIdx = order[rank]
            val baseRankFrac = if (glyphCount == 1) 0f else rank.toFloat() / (glyphCount - 1).toFloat()
            // First letter loosens immediately (0.0); middle letters scatter organically; last lingers slightly
            val rawStart = when (rank) {
                0 -> 0f
                glyphCount - 1 -> (maxStart * (0.90f + nextUnit() * 0.10f)).coerceAtMost(maxStart)
                else -> {
                    val jitter = (nextUnit() - 0.5f) * (0.12f / glyphCount.coerceAtLeast(3).toFloat())
                    (baseRankFrac * maxStart * 0.92f + 0.04f + jitter).coerceIn(0.04f, maxStart - 0.03f)
                }
            }
            val durationFrac = (1f - rawStart).coerceIn(0.48f, 0.62f)
            val cornerSign = if ((glyphIdx + rank) % 2 == 0) 1f else -1f
            val driftXSign = if (nextUnit() >= 0.5f) 1f else -1f
            val yawDir = if (nextUnit() >= 0.5f) 1f else -1f
            val wobbleAmp = 7f + nextUnit() * 7f // 7..14 deg corner peel wobble
            val maxRoll = cornerSign * (14f + nextUnit() * 16f) // 14..30 deg tumble roll
            val maxPitch = -(74f + nextUnit() * 10f) // -74..-84 deg forward solid tip

            timings[glyphIdx] = GlyphDropTiming(
                glyphIndex = glyphIdx,
                startFraction = rawStart,
                durationFraction = durationFrac,
                cornerSign = cornerSign,
                driftXSign = driftXSign,
                yawDir = yawDir,
                wobbleAmpDeg = wobbleAmp,
                maxRollDeg = maxRoll,
                maxPitchDeg = maxPitch,
            )
        }
        return timings.filterNotNull()
    }

    /** Evaluates a single solid letter's 3D pose at normalized [exitProgress] in `[0f, 1f]`. */
    fun evaluateGlyph(
        timing: GlyphDropTiming,
        exitProgress: Float,
        startYNorm: Float,
    ): GlyphDropPose {
        val clampedExit = exitProgress.coerceIn(0f, 1f)
        if (clampedExit <= timing.startFraction) {
            return GlyphDropPose(
                visible = true,
                detached = false,
                localProgress = 0f,
                offsetXNorm = 0f,
                offsetYNorm = 0f,
                pitchXDeg = 0f,
                yawYDeg = 0f,
                rollZDeg = 0f,
                shadowSeparation = 0f,
                frontDarken = 0f,
                topLightBoost = 0f,
            )
        }

        val u = ((clampedExit - timing.startFraction) / timing.durationFraction.coerceAtLeast(0.05f))
            .coerceIn(0f, 1f)
        val peelEndRoll = timing.cornerSign * timing.wobbleAmpDeg * sin(0.75 * PI).toFloat()

        val offsetXNorm: Float
        val offsetYNorm: Float
        val pitchXDeg: Float
        val yawYDeg: Float
        val rollZDeg: Float
        val shadowSep: Float

        if (u <= PEEL_PHASE_END) {
            val p = (u / PEEL_PHASE_END).coerceIn(0f, 1f)
            val p2 = p * p
            offsetXNorm = 0f
            offsetYNorm = 0.008f * p2
            pitchXDeg = -26f * p2
            yawYDeg = timing.yawDir * 5f * p2
            rollZDeg = timing.cornerSign * timing.wobbleAmpDeg * sin(p * 0.75 * PI).toFloat()
            shadowSep = p2
        } else {
            val f = ((u - PEEL_PHASE_END) / (1f - PEEL_PHASE_END)).coerceIn(0f, 1f)
            val dropDistanceNorm = (1.30f - startYNorm).coerceAtLeast(0.55f)
            offsetXNorm = timing.driftXSign * 0.032f * f * f
            offsetYNorm = 0.008f + dropDistanceNorm * (0.14f * f + 0.86f * f * f)
            val pitchEase = 1f - (1f - f).pow(1.65f)
            pitchXDeg = -26f + (timing.maxPitchDeg - (-26f)) * pitchEase
            yawYDeg = timing.yawDir * (5f + 16f * f)
            rollZDeg = peelEndRoll + (timing.maxRollDeg - peelEndRoll) * f
            shadowSep = 1f + f * 2.5f
        }

        val tiltFrac = (-pitchXDeg / 84f).coerceIn(0f, 1f)
        val visible = (startYNorm + offsetYNorm) < 1.24f

        return GlyphDropPose(
            visible = visible,
            detached = true,
            localProgress = u,
            offsetXNorm = offsetXNorm,
            offsetYNorm = offsetYNorm,
            pitchXDeg = pitchXDeg,
            yawYDeg = yawYDeg,
            rollZDeg = rollZDeg,
            shadowSeparation = shadowSep,
            frontDarken = tiltFrac * 0.28f,
            topLightBoost = tiltFrac * 0.55f,
        )
    }
}

/**
 * Pure animation timeline for the opening hook title (entrance pop-in, subtle hold drift, and
 * either soft exit fade or physical solid-letter "Peel & Drop").
 */
object HookTitleAnimator {
    private const val ENTER_DURATION_MS = 380L
    private const val EXIT_DURATION_MS = 450L

    fun evaluate(
        presentationTimeMs: Long,
        startTimeMs: Long,
        durationMs: Long,
        exitTransition: HookTitleExitTransition = HookTitleExitTransition.FADE,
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
        val exitDuration = when (exitTransition) {
            HookTitleExitTransition.FADE -> EXIT_DURATION_MS
            HookTitleExitTransition.UNSTICK_DROP -> HookTitleDropPhysics.exitDurationMs(clampedDuration)
        }
        val exitStart = (clampedDuration - exitDuration).coerceAtLeast(enterEnd)

        return when {
            elapsed < enterEnd -> {
                val t = (elapsed.toFloat() / enterEnd.coerceAtLeast(1L)).coerceIn(0f, 1f)
                val eased = 1f - (1f - t).pow(3)
                HookTitleFrameState(
                    visible = true,
                    alpha = eased,
                    scale = 0.90f + 0.10f * eased,
                    anchorYOffset = (1f - eased) * -0.035f,
                    exitProgress = 0f,
                )
            }
            elapsed > exitStart -> {
                val exitSpan = (clampedDuration - exitStart).coerceAtLeast(1L)
                val t = ((elapsed - exitStart).toFloat() / exitSpan).coerceIn(0f, 1f)
                when (exitTransition) {
                    HookTitleExitTransition.FADE -> {
                        val eased = t * t * (3f - 2f * t)
                        HookTitleFrameState(
                            visible = true,
                            alpha = (1f - eased).coerceIn(0f, 1f),
                            scale = 1.025f + 0.025f * eased,
                            anchorYOffset = 0.01f * eased,
                            exitProgress = t,
                        )
                    }
                    HookTitleExitTransition.UNSTICK_DROP -> {
                        // Solid falling letters never fade out — they tumble all the way off-screen
                        HookTitleFrameState(
                            visible = true,
                            alpha = 1f,
                            scale = 1f,
                            anchorYOffset = 0f,
                            exitProgress = t,
                        )
                    }
                }
            }
            else -> {
                val holdSpan = (exitStart - enterEnd).coerceAtLeast(1L)
                val holdProgress = ((elapsed - enterEnd).toFloat() / holdSpan).coerceIn(0f, 1f)
                val holdScale = if (exitTransition == HookTitleExitTransition.UNSTICK_DROP) {
                    1.0f
                } else {
                    1.0f + 0.025f * holdProgress
                }
                HookTitleFrameState(
                    visible = true,
                    alpha = 1f,
                    scale = holdScale,
                    anchorYOffset = 0f,
                    exitProgress = 0f,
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

    // Volumetric solid-letter Peel & Drop scene + capped-resolution double buffer
    private var volumetricScene: HookTitleVolumetricDropScene? = null
    private var dropBitmapA: Bitmap? = null
    private var dropBitmapB: Bitmap? = null
    private var useDropBufferA: Boolean = true
    private var dropPixelsIn: IntArray? = null
    private var dropPixelsOut: IntArray? = null

    private val dropCanvasDims: Pair<Int, Int> = run {
        val longest = maxOf(frameWidth, frameHeight)
        if (longest <= MAX_DROP_CANVAS_DIM_PX) {
            frameWidth to frameHeight
        } else {
            val ratio = MAX_DROP_CANVAS_DIM_PX.toFloat() / longest.toFloat()
            (frameWidth * ratio).roundToInt().coerceAtLeast(240) to
                (frameHeight * ratio).roundToInt().coerceAtLeast(240)
        }
    }

    private val hiddenSettings: StaticOverlaySettings = StaticOverlaySettings.Builder()
        .setAlphaScale(0f)
        .setBackgroundFrameAnchor(0f, config.position.ndcAnchorY)
        .setOverlayFrameAnchor(0f, 0f)
        .build()

    private fun isVolumetricDropPhase(frame: HookTitleFrameState): Boolean =
        config.exitTransition == HookTitleExitTransition.UNSTICK_DROP && frame.exitProgress > 0f

    override fun getBitmap(presentationTimeUs: Long): Bitmap {
        if (!config.isActive) return ensureEmptyBitmap()
        val timeMs = presentationTimeUs / 1_000L
        val frame = HookTitleAnimator.evaluate(
            presentationTimeMs = timeMs,
            startTimeMs = startTimeMs,
            durationMs = config.durationMs,
            exitTransition = config.exitTransition,
        )
        if (!frame.visible) return ensureEmptyBitmap()

        // Volumetric solid-letter "Peel & Drop" exit phase (full-frame tumbling 3D letters)
        if (isVolumetricDropPhase(frame)) {
            val scene = ensureVolumetricScene()
            val (dropW, dropH) = dropCanvasDims
            val targetBitmap = obtainNextDropBuffer(dropW, dropH)
            targetBitmap.eraseColor(Color.TRANSPARENT)
            val canvas = Canvas(targetBitmap)
            scene.drawDropFrame(canvas, frame.exitProgress)

            val masks = subjectMasks
            if (config.placeBehindPerson && masks != null && !masks.isEmpty) {
                val elapsedMs = (timeMs - startTimeMs).coerceAtLeast(0L)
                val maskFrame = masks.frameAt(elapsedMs)
                if (maskFrame != null) {
                    val count = dropW * dropH
                    val inBuf = dropPixelsIn?.takeIf { it.size == count }
                        ?: IntArray(count).also { dropPixelsIn = it }
                    val outBuf = dropPixelsOut?.takeIf { it.size == count }
                        ?: IntArray(count).also { dropPixelsOut = it }
                    targetBitmap.getPixels(inBuf, 0, dropW, 0, 0, dropW, dropH)
                    SubjectMaskMath.applySubjectCutoutToTitlePixels(
                        basePixels = inBuf,
                        outPixels = outBuf,
                        overlayWidth = dropW,
                        overlayHeight = dropH,
                        mask = maskFrame,
                        overlayRect = FULL_FRAME_RECT,
                    )
                    targetBitmap.setPixels(outBuf, 0, dropW, 0, 0, dropW, dropH)
                }
            }
            return targetBitmap
        }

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
            exitTransition = config.exitTransition,
        )
        if (!frame.visible) return hiddenSettings

        if (isVolumetricDropPhase(frame)) {
            val (dropW, dropH) = dropCanvasDims
            val scaleX = frameWidth.toFloat() / dropW.toFloat()
            val scaleY = frameHeight.toFloat() / dropH.toFloat()
            return StaticOverlaySettings.Builder()
                .setBackgroundFrameAnchor(0f, 0f)
                .setOverlayFrameAnchor(0f, 0f)
                .setScale(scaleX, scaleY)
                .setAlphaScale(1f)
                .build()
        }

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
        dropBitmapA?.let { bmp -> if (!bmp.isRecycled) bmp.recycle() }
        dropBitmapA = null
        dropBitmapB?.let { bmp -> if (!bmp.isRecycled) bmp.recycle() }
        dropBitmapB = null
        volumetricScene = null
        lastActiveMaskedBitmap = null
        baseTitlePixels = null
        maskedPixels = null
        dropPixelsIn = null
        dropPixelsOut = null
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

    private fun obtainNextDropBuffer(width: Int, height: Int): Bitmap {
        useDropBufferA = !useDropBufferA
        return if (useDropBufferA) {
            val current = dropBitmapA
            if (current != null && !current.isRecycled && current.width == width && current.height == height) {
                current
            } else {
                current?.let { if (!it.isRecycled) it.recycle() }
                Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { dropBitmapA = it }
            }
        } else {
            val current = dropBitmapB
            if (current != null && !current.isRecycled && current.width == width && current.height == height) {
                current
            } else {
                current?.let { if (!it.isRecycled) it.recycle() }
                Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { dropBitmapB = it }
            }
        }
    }

    private fun ensureVolumetricScene(): HookTitleVolumetricDropScene {
        val current = volumetricScene
        if (current != null) return current
        val (dropW, dropH) = dropCanvasDims
        return HookTitleRenderer.createVolumetricDropScene(
            config = config,
            canvasWidth = dropW,
            canvasHeight = dropH,
        ).also { volumetricScene = it }
    }

    private fun ensureEmptyBitmap(): Bitmap {
        val current = emptyBitmap
        if (current != null && !current.isRecycled) return current
        return Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888).also { emptyBitmap = it }
    }

    private fun ensureTitleBitmap(): Bitmap {
        val current = titleBitmap
        if (current != null && !current.isRecycled) return current
        return if (config.exitTransition == HookTitleExitTransition.UNSTICK_DROP) {
            // Render the resting frame using the exact same volumetric solid-glyph geometry
            // so the handoff at exitStart has a literal 0-pixel seam.
            HookTitleRenderer.renderVolumetricRestingBitmap(
                config = config,
                videoWidth = frameWidth,
                videoHeight = frameHeight,
            ).also { titleBitmap = it }
        } else {
            HookTitleRenderer.renderBitmap(
                config = config,
                videoWidth = frameWidth,
                videoHeight = frameHeight,
            ).also { titleBitmap = it }
        }
    }

    companion object {
        private const val MAX_DROP_CANVAS_DIM_PX = 1280
        private val FULL_FRAME_RECT = NormalizedOverlayRect(0f, 0f, 1f, 1f)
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

    internal fun scaleRgbCool(colorInt: Int, factor: Float): Int {
        val r = (Color.red(colorInt) * factor * 0.96f).roundToInt().coerceIn(8, 255)
        val g = (Color.green(colorInt) * factor * 0.99f).roundToInt().coerceIn(10, 255)
        val b = (Color.blue(colorInt) * factor * 1.06f).roundToInt().coerceIn(14, 255)
        return Color.rgb(r, g, b)
    }

    internal fun blendToward(baseColorInt: Int, targetColorInt: Int, fraction: Float): Int {
        val t = fraction.coerceIn(0f, 1f)
        val r = (Color.red(baseColorInt) + (Color.red(targetColorInt) - Color.red(baseColorInt)) * t).roundToInt().coerceIn(0, 255)
        val g = (Color.green(baseColorInt) + (Color.green(targetColorInt) - Color.green(baseColorInt)) * t).roundToInt().coerceIn(0, 255)
        val b = (Color.blue(baseColorInt) + (Color.blue(targetColorInt) - Color.blue(baseColorInt)) * t).roundToInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    /**
     * Builds a cached per-glyph volumetric 3D scene sized for [canvasWidth] × [canvasHeight].
     * Used by both Media3 export and Assembly Studio's live preview for 100% matching physics.
     */
    fun createVolumetricDropScene(
        config: HookTitleConfig,
        canvasWidth: Int,
        canvasHeight: Int,
    ): HookTitleVolumetricDropScene = HookTitleVolumetricDropScene.create(
        config = config,
        canvasWidth = canvasWidth,
        canvasHeight = canvasHeight,
    )

    /**
     * Renders the resting (t = 0) tight-cropped bitmap using the exact same volumetric solid-letter
     * geometry as [createVolumetricDropScene] so transitioning from hold to drop has a 0px seam.
     */
    fun renderVolumetricRestingBitmap(
        config: HookTitleConfig,
        videoWidth: Int,
        videoHeight: Int,
    ): Bitmap {
        val scene = createVolumetricDropScene(
            config = config,
            canvasWidth = videoWidth.coerceAtLeast(360),
            canvasHeight = videoHeight.coerceAtLeast(360),
        )
        return scene.renderRestingTightBitmap()
    }
}

/**
 * Cached volumetric 3D solid-letter scene for the "Peel & Drop" exit transition.
 *
 * Each character's vector [Path] is extracted once and extruded across multiple rigid 3D Z-slices
 * projected through [android.graphics.Camera], so as a letter's glue fails and it tips forward
 * toward the viewer (`rotateX` 0° -> -82°), its thick metallic top/side slab physically rotates
 * into view with dynamic overhead lighting instead of flattening like a 2D sticker.
 */
class HookTitleVolumetricDropScene private constructor(
    private val config: HookTitleConfig,
    val canvasWidth: Int,
    val canvasHeight: Int,
    private val tightWidth: Int,
    private val tightHeight: Int,
    private val tightOriginX: Float,
    private val tightOriginY: Float,
    private val textSizePx: Float,
    private val solidDepthPx: Float,
    private val sliceCount: Int,
    private val baseYawDeg: Float,
    private val basePitchDeg: Float,
    private val fillColorInt: Int,
    private val strokeColorInt: Int,
    private val isDarkText: Boolean,
    private val cardRect: RectF?,
    private val cardCornerRadius: Float,
    private val glyphs: List<SolidGlyph>,
) {
    private data class SolidGlyph(
        val glyphIndex: Int,
        val lineIndex: Int,
        val charIndexInLine: Int,
        val path: Path,
        val boundsTop: Float,
        val boundsBottom: Float,
        val restingPivotX: Float,
        val restingPivotY: Float,
        val startYNorm: Float,
        val timing: GlyphDropTiming,
    )

    private val camera = Camera()
    private val matrix = Matrix()
    private val slicePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val frontPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val creasePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.MITER
        strokeMiter = 4f
    }
    private val bevelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    private val focalPx: Float = maxOf(canvasWidth, canvasHeight) * 1.95f
    private val camZUnits: Float = -(focalPx / 72f)
    private val isCinema3D: Boolean = config.style == HookTitleStyle.CINEMA_3D

    // Resting order: top line first, right-to-left within each line when baseYaw > 0 so rightward
    // 3D extrusion walls sit cleanly behind the neighboring letter's front face.
    private val restingGlyphOrder: List<SolidGlyph> = glyphs.sortedWith(
        compareBy<SolidGlyph> { it.lineIndex }
            .thenBy { if (baseYawDeg >= 0f) -it.charIndexInLine else it.charIndexInLine },
    )

    /** Renders the resting (t = 0) tight bitmap matching the exact hold bounding box. */
    fun renderRestingTightBitmap(): Bitmap {
        val bmp = Bitmap.createBitmap(tightWidth, tightHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.save()
        canvas.translate(-tightOriginX, -tightOriginY)
        drawDropFrame(canvas, exitProgress = 0f)
        canvas.restore()
        return bmp
    }

    /**
     * Renders all solid 3D letters at normalized [exitProgress] (`0f` = fully glued, `1f` = all
     * letters fallen out of frame) into full-frame [canvasWidth] × [canvasHeight] [canvas].
     */
    fun drawDropFrame(canvas: Canvas, exitProgress: Float) {
        val clampedExit = exitProgress.coerceIn(0f, 1f)

        // For Cinema Card style, gently fade the frosted backing card as letters begin peeling off
        if (cardRect != null) {
            val cardAlphaFactor = (1f - (clampedExit / 0.36f)).coerceIn(0f, 1f)
            if (cardAlphaFactor > 0.01f) {
                val baseBgAlpha = if (isDarkText) 215 else 188
                val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (isDarkText) {
                        Color.argb((baseBgAlpha * cardAlphaFactor).roundToInt(), 245, 242, 235)
                    } else {
                        Color.argb((baseBgAlpha * cardAlphaFactor).roundToInt(), 12, 16, 24)
                    }
                    setShadowLayer(
                        textSizePx * 0.24f,
                        0f,
                        textSizePx * 0.10f,
                        Color.argb((150 * cardAlphaFactor).roundToInt(), 0, 0, 0),
                    )
                }
                val borderAlpha = ((if (isDarkText) 90 else 72) * cardAlphaFactor).roundToInt()
                val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = (textSizePx * 0.03f).coerceAtLeast(1.5f)
                    color = if (isDarkText) {
                        Color.argb(borderAlpha, 20, 23, 29)
                    } else {
                        Color.argb(borderAlpha, 255, 255, 255)
                    }
                }
                canvas.drawRoundRect(cardRect, cardCornerRadius, cardCornerRadius, cardBgPaint)
                canvas.drawRoundRect(cardRect, cardCornerRadius, cardCornerRadius, cardBorderPaint)
            }
        }

        // Evaluate poses once; render still-glued letters first, then detaching/falling letters
        // sorted by forward tip angle so closer letters naturally overlap letters behind them.
        val detaching = ArrayList<Pair<SolidGlyph, GlyphDropPose>>(glyphs.size)
        for (glyph in restingGlyphOrder) {
            val pose = HookTitleDropPhysics.evaluateGlyph(
                timing = glyph.timing,
                exitProgress = clampedExit,
                startYNorm = glyph.startYNorm,
            )
            if (!pose.visible) continue
            if (!pose.detached) {
                drawSolidGlyph(canvas, glyph, pose)
            } else {
                detaching += glyph to pose
            }
        }
        if (detaching.isNotEmpty()) {
            detaching.sortBy { abs(it.second.pitchXDeg) }
            for ((glyph, pose) in detaching) {
                drawSolidGlyph(canvas, glyph, pose)
            }
        }
    }

    private fun drawSolidGlyph(
        canvas: Canvas,
        glyph: SolidGlyph,
        pose: GlyphDropPose,
    ) {
        val pivotX = glyph.restingPivotX + pose.offsetXNorm * canvasWidth.toFloat()
        val pivotY = glyph.restingPivotY + pose.offsetYNorm * canvasHeight.toFloat()
        val totalYaw = baseYawDeg + pose.yawYDeg
        val totalPitch = basePitchDeg + pose.pitchXDeg
        val totalRoll = pose.rollZDeg

        fun drawProjectedPath(
            paint: Paint,
            zDepthPx: Float,
            extraDx: Float = 0f,
            extraDy: Float = 0f,
        ) {
            camera.save()
            camera.setLocation(0f, 0f, camZUnits)
            camera.rotateY(totalYaw)
            camera.rotateX(totalPitch)
            camera.rotateZ(totalRoll)
            camera.translate(0f, 0f, zDepthPx)
            camera.getMatrix(matrix)
            camera.restore()
            matrix.postTranslate(pivotX + extraDx, pivotY + extraDy)

            canvas.save()
            canvas.concat(matrix)
            canvas.drawPath(glyph.path, paint)
            canvas.restore()
        }

        // 1. Ambient wall shadow that softens and separates as the glue releases
        val shadowFade = (1f - pose.shadowSeparation * 0.42f).coerceIn(0f, 1f)
        if (shadowFade > 0.04f) {
            val shadowAlpha = ((if (isDarkText) 125 else 195) * shadowFade).roundToInt().coerceIn(0, 220)
            shadowPaint.color = Color.TRANSPARENT
            shadowPaint.setShadowLayer(
                textSizePx * (0.20f + 0.14f * pose.shadowSeparation.coerceAtMost(1.5f)),
                solidDepthPx * 0.14f,
                textSizePx * (0.10f + 0.12f * pose.shadowSeparation.coerceAtMost(1.5f)),
                if (isDarkText) {
                    Color.argb(shadowAlpha, 255, 255, 255)
                } else {
                    Color.argb(shadowAlpha, 0, 0, 0)
                },
            )
            drawProjectedPath(
                paint = shadowPaint,
                zDepthPx = solidDepthPx * 1.05f,
            )
        }

        // 2. Rigid multi-slice solid 3D extrusion walls (drawn back-to-front in local Z)
        // As the letter pitches forward, the newly exposed top slab catches overhead light!
        val sideStrokeW = (textSizePx * (if (isCinema3D) 0.024f else 0.036f)).coerceAtLeast(1.4f)
        slicePaint.style = Paint.Style.FILL_AND_STROKE
        slicePaint.strokeWidth = sideStrokeW
        slicePaint.strokeJoin = Paint.Join.MITER
        slicePaint.strokeMiter = 4f

        val topY = glyph.boundsTop
        val botY = glyph.boundsBottom.coerceAtLeast(topY + 1f)
        val topLight = pose.topLightBoost

        for (step in sliceCount downTo 1) {
            val t = step.toFloat() / sliceCount.toFloat() // 1.0 = back face, 0.0 = front face
            val baseShade = if (isDarkText) {
                0.36f - 0.20f * t
            } else if (isCinema3D) {
                0.48f - 0.30f * t
            } else {
                0.38f - 0.22f * t
            }

            // Brighten the top/near-front slices dynamically as the letter pitches forward into ceiling light
            val topWallBase = if (isDarkText) {
                val v = ((baseShade * 1.38f + topLight * 0.24f) * 255f).roundToInt().coerceIn(28, 175)
                Color.rgb(v, (v * 1.02f).roundToInt().coerceAtMost(255), (v * 1.07f).roundToInt().coerceAtMost(255))
            } else {
                val lit = HookTitleRenderer.scaleRgbCool(fillColorInt, baseShade * 1.28f)
                HookTitleRenderer.blendToward(lit, Color.WHITE, (topLight * (0.48f - 0.20f * t)).coerceIn(0f, 0.55f))
            }
            val bottomWallBase = if (isDarkText) {
                val v = ((baseShade * 0.72f) * 255f).roundToInt().coerceIn(14, 105)
                Color.rgb(v, v, (v * 1.06f).roundToInt().coerceAtMost(255))
            } else {
                HookTitleRenderer.scaleRgbCool(fillColorInt, baseShade * 0.76f)
            }

            slicePaint.shader = LinearGradient(
                0f,
                topY,
                0f,
                botY,
                topWallBase,
                bottomWallBase,
                Shader.TileMode.CLAMP,
            )
            drawProjectedPath(
                paint = slicePaint,
                zDepthPx = solidDepthPx * t,
            )
        }

        // 3. Crisp physical crease stroke right where the front face meets the solid extruded edge
        creasePaint.strokeWidth = (textSizePx * (if (isCinema3D) 0.026f else 0.060f)).coerceAtLeast(1.6f)
        creasePaint.color = if (isCinema3D) {
            if (isDarkText) Color.argb(185, 210, 216, 226) else Color.argb(220, 16, 20, 28)
        } else {
            strokeColorInt
        }
        drawProjectedPath(paint = creasePaint, zDepthPx = 0f)

        // 4. Machined specular bevel rim for 3D Block
        if (isCinema3D) {
            val bevelShift = (textSizePx * 0.011f).coerceAtLeast(1f)
            bevelPaint.color = if (isDarkText) {
                Color.argb(150, 175, 184, 198)
            } else {
                Color.argb(180, 255, 255, 255)
            }
            drawProjectedPath(
                paint = bevelPaint,
                zDepthPx = 0f,
                extraDx = -bevelShift,
                extraDy = -bevelShift,
            )
        }

        // 5. Front face fill — subtly darkens as the letter pitches downward away from overhead light
        val darken = pose.frontDarken.coerceIn(0f, 0.40f)
        val litFactor = 1f - darken
        if (isCinema3D) {
            val topFace = HookTitleRenderer.scaleRgbCool(
                if (isDarkText) {
                    HookTitleRenderer.blendToward(fillColorInt, Color.rgb(92, 100, 114), 0.35f)
                } else {
                    HookTitleRenderer.blendToward(fillColorInt, Color.WHITE, 0.22f)
                },
                litFactor,
            )
            val midFace = HookTitleRenderer.scaleRgbCool(fillColorInt, litFactor)
            val lowerMidFace = HookTitleRenderer.scaleRgbCool(fillColorInt, 0.86f * litFactor)
            val bottomFace = HookTitleRenderer.scaleRgbCool(fillColorInt, 0.72f * litFactor)
            frontPaint.shader = LinearGradient(
                0f,
                topY,
                0f,
                botY,
                intArrayOf(topFace, midFace, lowerMidFace, bottomFace),
                floatArrayOf(0f, 0.40f, 0.74f, 1f),
                Shader.TileMode.CLAMP,
            )
        } else {
            frontPaint.shader = null
            frontPaint.color = if (darken > 0.01f) {
                HookTitleRenderer.scaleRgbCool(fillColorInt, litFactor)
            } else {
                fillColorInt
            }
        }
        drawProjectedPath(paint = frontPaint, zDepthPx = 0f)
    }

    companion object {
        fun create(
            config: HookTitleConfig,
            canvasWidth: Int,
            canvasHeight: Int,
        ): HookTitleVolumetricDropScene {
            val frameWidth = canvasWidth.coerceAtLeast(360)
            val frameHeight = canvasHeight.coerceAtLeast(360)
            val rawText = config.trimmedText.take(HookTitleConfig.MAX_CHARS)
            val isCinema3D = config.style == HookTitleStyle.CINEMA_3D
            val isSubtle3D = config.style == HookTitleStyle.SUBTLE_3D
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
            val textSizePx = (minDim * baseSizeScale * sizeMultiplier).coerceIn(30f, minDim * 0.28f)
            val cinemaExtrusionPx = if (isCinema3D) {
                (textSizePx * (if (isChunkySize) 0.28f else 0.25f)).coerceAtLeast(10f)
            } else {
                0f
            }
            val subtleExtrusionPx = if (isSubtle3D) {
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
            val sansHeavy = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val weight = if (isChunkySize) 900 else 800
                Typeface.create(Typeface.SANS_SERIF, weight, false)
            } else {
                Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val isDarkText = HookTitleConfig.isDarkColor(config.textColorArgb)
            val fillColorInt = config.textColorArgb.toInt()
            val strokeColorInt = if (isDarkText) Color.argb(235, 245, 242, 235) else Color.argb(235, 14, 17, 24)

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
            val tightBmpW = (textBlockWidth + padH * 2).coerceAtMost(frameWidth)
            val tightBmpH = (textBlockHeight + padV * 2).coerceAtMost((frameHeight * 0.78f).roundToInt())

            // Exact same safe vertical placement as HookTitleBitmapOverlay.resolveSafeAnchorY
            val halfNdcHeight = tightBmpH.toFloat() / frameHeight.toFloat()
            val maxSafeAnchorY = (0.98f - halfNdcHeight).coerceAtLeast(0f)
            val safeAnchorY = config.position.ndcAnchorY.coerceIn(-0.9f, maxSafeAnchorY)
            val centerY = frameHeight * (1f - safeAnchorY) * 0.5f
            val tightOriginX = (frameWidth - tightBmpW) * 0.5f
            val tightOriginY = centerY - tightBmpH * 0.5f

            val textOriginX = tightOriginX + (tightBmpW - layout.width) * 0.5f -
                (if (isCinema3D) cinemaExtrusionPx * 0.22f else 0f)
            val textOriginY = tightOriginY + (tightBmpH - textBlockHeight) * 0.5f -
                (if (isCinema3D) cinemaExtrusionPx * 0.06f else 0f)

            // Collect all non-whitespace glyph descriptors in reading order
            data class RawGlyph(
                val lineIndex: Int,
                val charIndexInLine: Int,
                val charIndex: Int,
                val xLeft: Float,
                val baselineY: Float,
            )
            val rawGlyphs = ArrayList<RawGlyph>(displayText.length)
            for (lineIdx in 0 until layout.lineCount) {
                val start = layout.getLineStart(lineIdx)
                val end = layout.getLineEnd(lineIdx)
                val baseline = textOriginY + layout.getLineBaseline(lineIdx).toFloat()
                for (c in start until end) {
                    if (displayText[c].isWhitespace()) continue
                    val xLeft = textOriginX + layout.getPrimaryHorizontal(c)
                    rawGlyphs += RawGlyph(
                        lineIndex = lineIdx,
                        charIndexInLine = c - start,
                        charIndex = c,
                        xLeft = xLeft,
                        baselineY = baseline,
                    )
                }
            }

            val schedule = HookTitleDropPhysics.buildSchedule(displayText, rawGlyphs.size)
            val tempBounds = RectF()
            val solidGlyphs = rawGlyphs.mapIndexed { idx, raw ->
                val timing = schedule[idx]
                val path = Path()
                measurePaint.getTextPath(displayText, raw.charIndex, raw.charIndex + 1, 0f, 0f, path)
                path.computeBounds(tempBounds, true)
                if (tempBounds.isEmpty) {
                    val adv = measurePaint.measureText(displayText, raw.charIndex, raw.charIndex + 1)
                    tempBounds.set(0f, -textSizePx * 0.72f, adv.coerceAtLeast(8f), 0f)
                }
                // Place (0, 0) at the lower corner adhesive hinge so top tips cleanly toward camera
                val localPivotX = tempBounds.centerX() + timing.cornerSign * tempBounds.width() * 0.26f
                val localPivotY = tempBounds.bottom
                path.offset(-localPivotX, -localPivotY)

                val restingPivotX = raw.xLeft + localPivotX
                val restingPivotY = raw.baselineY + localPivotY
                SolidGlyph(
                    glyphIndex = idx,
                    lineIndex = raw.lineIndex,
                    charIndexInLine = raw.charIndexInLine,
                    path = path,
                    boundsTop = tempBounds.top - localPivotY,
                    boundsBottom = tempBounds.bottom - localPivotY,
                    restingPivotX = restingPivotX,
                    restingPivotY = restingPivotY,
                    startYNorm = (restingPivotY / frameHeight.toFloat()).coerceIn(0.05f, 0.95f),
                    timing = timing,
                )
            }

            // Physical solid depth and resting 3D orientation per style
            val solidDepthPx = when (config.style) {
                HookTitleStyle.CINEMA_3D -> (cinemaExtrusionPx * 1.75f).coerceAtLeast(18f)
                HookTitleStyle.SUBTLE_3D -> (subtleExtrusionPx * 1.75f).coerceAtLeast(10f)
                HookTitleStyle.FLAT_BOLD, HookTitleStyle.CINEMATIC_PILL -> (textSizePx * 0.11f).coerceAtLeast(7f)
            }
            val sliceCount = when (config.style) {
                HookTitleStyle.CINEMA_3D -> 20
                HookTitleStyle.SUBTLE_3D -> 14
                HookTitleStyle.FLAT_BOLD, HookTitleStyle.CINEMATIC_PILL -> 10
            }
            val baseYawDeg = when (config.style) {
                HookTitleStyle.CINEMA_3D -> 15.5f
                HookTitleStyle.SUBTLE_3D -> -6.5f
                HookTitleStyle.FLAT_BOLD, HookTitleStyle.CINEMATIC_PILL -> 0f
            }
            val basePitchDeg = when (config.style) {
                HookTitleStyle.CINEMA_3D -> 4.2f
                HookTitleStyle.SUBTLE_3D -> 4.0f
                HookTitleStyle.FLAT_BOLD, HookTitleStyle.CINEMATIC_PILL -> 0f
            }

            val cardRect = if (config.style == HookTitleStyle.CINEMATIC_PILL) {
                val cardPadH = textSizePx * 0.44f
                val cardPadV = textSizePx * 0.28f
                val cardLeft = (tightOriginX + (tightBmpW - textBlockWidth) * 0.5f - cardPadH)
                    .coerceAtLeast(tightOriginX + 10f)
                val cardRight = (tightOriginX + (tightBmpW + textBlockWidth) * 0.5f + cardPadH)
                    .coerceAtMost(tightOriginX + tightBmpW - 10f)
                val cardTop = (textOriginY - cardPadV).coerceAtLeast(tightOriginY + 10f)
                val cardBottom = (textOriginY + textBlockHeight + cardPadV)
                    .coerceAtMost(tightOriginY + tightBmpH - 10f)
                RectF(cardLeft, cardTop, cardRight, cardBottom)
            } else {
                null
            }

            return HookTitleVolumetricDropScene(
                config = config,
                canvasWidth = frameWidth,
                canvasHeight = frameHeight,
                tightWidth = tightBmpW,
                tightHeight = tightBmpH,
                tightOriginX = tightOriginX,
                tightOriginY = tightOriginY,
                textSizePx = textSizePx,
                solidDepthPx = solidDepthPx,
                sliceCount = sliceCount,
                baseYawDeg = baseYawDeg,
                basePitchDeg = basePitchDeg,
                fillColorInt = fillColorInt,
                strokeColorInt = strokeColorInt,
                isDarkText = isDarkText,
                cardRect = cardRect,
                cardCornerRadius = textSizePx * 0.30f,
                glyphs = solidGlyphs,
            )
        }
    }
}
