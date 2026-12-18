package com.uppergrades.videoprodpro.domain

import android.graphics.Bitmap
import android.graphics.Camera
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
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
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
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

enum class HookTitleEntranceTransition(val key: String, val label: String) {
    SOFT_FADE("SOFT_FADE", "Soft Fade"),
    WALL_SNAP("WALL_SNAP", "3D Wall Snap"),
    WORD_POP("WORD_POP", "Word Pop"),
    ;

    companion object {
        fun fromKey(key: String?): HookTitleEntranceTransition =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: SOFT_FADE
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
    val castSubjectShadow: Boolean = true,
    val entranceTransition: HookTitleEntranceTransition = HookTitleEntranceTransition.SOFT_FADE,
    val exitTransition: HookTitleExitTransition = HookTitleExitTransition.FADE,
    val dropMotionBlur: Boolean = true,
    val matchRoomLighting: Boolean = true,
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
    val enterProgress: Float = 1f,
    val exitProgress: Float = 0f,
) {
    companion object {
        val HIDDEN = HookTitleFrameState(
            visible = false,
            alpha = 0f,
            scale = 1f,
            anchorYOffset = 0f,
            enterProgress = 0f,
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
 * Pure-JVM 3D physical pose for a single solid letter during volumetric entrance animations
 * (`WALL_SNAP` and `WORD_POP`).
 */
data class GlyphEntrancePose(
    val visible: Boolean,
    val landed: Boolean,
    val alpha: Float,
    val scale: Float,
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
 * Pure-JVM physics engine for tactile volumetric 3D entrance animations:
 * - [HookTitleEntranceTransition.WALL_SNAP]: letters swing onto the wall magnetically one-by-one
 *   with a subtle damped physical settle.
 * - [HookTitleEntranceTransition.WORD_POP]: whole words punch onto the room wall in reading order
 *   with crisp 3D depth settle.
 */
object HookTitleEntrancePhysics {
    fun entranceDurationMs(
        hookDurationMs: Long,
        transition: HookTitleEntranceTransition,
    ): Long {
        val clamped = hookDurationMs.coerceIn(
            HookTitleConfig.MIN_DURATION_MS,
            HookTitleConfig.MAX_DURATION_MS,
        )
        val raw = when (transition) {
            HookTitleEntranceTransition.SOFT_FADE -> 380L
            HookTitleEntranceTransition.WALL_SNAP -> 680L
            HookTitleEntranceTransition.WORD_POP -> 760L
        }
        return raw.coerceAtMost((clamped * 0.44f).roundToInt().toLong().coerceAtLeast(320L))
    }

    fun evaluateGlyph(
        timing: GlyphDropTiming,
        wordIndex: Int,
        wordCount: Int,
        entranceProgress: Float,
        transition: HookTitleEntranceTransition,
    ): GlyphEntrancePose {
        val clamped = entranceProgress.coerceIn(0f, 1f)
        if (clamped >= 1f || transition == HookTitleEntranceTransition.SOFT_FADE) {
            return GlyphEntrancePose(
                visible = true,
                landed = true,
                alpha = 1f,
                scale = 1f,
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

        return when (transition) {
            HookTitleEntranceTransition.WALL_SNAP -> {
                // Organic per-letter stagger across the first 42% of entrance window
                val startFrac = (timing.startFraction * 0.88f).coerceIn(0f, 0.42f)
                val span = (1f - startFrac).coerceIn(0.45f, 0.68f)
                if (clamped <= startFrac) {
                    return hiddenEntrancePose()
                }
                val u = ((clamped - startFrac) / span).coerceIn(0f, 1f)
                // Crisp damped spring: swings cleanly up against wall and settles with tiny weight
                val decay = (1f - u).pow(2.4f)
                val spring = 1f - decay * cos(u * PI * 1.35).toFloat()
                val remaining = (1f - spring).coerceIn(-0.14f, 1f)
                val alpha = (u / 0.28f).coerceIn(0f, 1f)
                val pitchX = -54f * remaining
                val yawY = timing.yawDir * 11f * remaining
                val rollZ = timing.cornerSign * 9f * remaining
                val offsetY = 0.026f * remaining.coerceAtLeast(0f)
                val shadowSep = (1.55f * (1f - u).pow(1.6f)).coerceAtLeast(0f)
                val tiltFrac = (abs(pitchX) / 60f).coerceIn(0f, 1f)
                GlyphEntrancePose(
                    visible = true,
                    landed = u >= 0.995f,
                    alpha = alpha,
                    scale = 1f + 0.04f * remaining.coerceAtLeast(0f),
                    offsetXNorm = 0f,
                    offsetYNorm = offsetY,
                    pitchXDeg = pitchX,
                    yawYDeg = yawY,
                    rollZDeg = rollZ,
                    shadowSeparation = shadowSep,
                    frontDarken = tiltFrac * 0.18f,
                    topLightBoost = tiltFrac * 0.36f,
                )
            }
            HookTitleEntranceTransition.WORD_POP -> {
                val safeWords = wordCount.coerceAtLeast(1)
                val startFrac = if (safeWords == 1) {
                    0f
                } else {
                    (wordIndex.coerceIn(0, safeWords - 1).toFloat() / (safeWords - 1).toFloat()) * 0.48f
                }
                val span = (1f - startFrac).coerceIn(0.42f, 0.65f)
                if (clamped <= startFrac) {
                    return hiddenEntrancePose()
                }
                val u = ((clamped - startFrac) / span).coerceIn(0f, 1f)
                // Tactile elastic pop onto the wall (0.74 -> 1.05 -> 1.00)
                val decay = (1f - u).pow(2.6f)
                val spring = 1f - decay * cos(u * PI * 1.45).toFloat()
                val remaining = (1f - spring).coerceIn(-0.16f, 1f)
                val alpha = (u / 0.24f).coerceIn(0f, 1f)
                val scale = (0.74f + 0.26f * spring).coerceIn(0.70f, 1.08f)
                val pitchX = -30f * remaining
                val offsetY = 0.022f * remaining
                val shadowSep = (1.35f * (1f - u).pow(1.7f)).coerceAtLeast(0f)
                val tiltFrac = (abs(pitchX) / 50f).coerceIn(0f, 1f)
                GlyphEntrancePose(
                    visible = true,
                    landed = u >= 0.995f,
                    alpha = alpha,
                    scale = scale,
                    offsetXNorm = 0f,
                    offsetYNorm = offsetY,
                    pitchXDeg = pitchX,
                    yawYDeg = 0f,
                    rollZDeg = 0f,
                    shadowSeparation = shadowSep,
                    frontDarken = tiltFrac * 0.14f,
                    topLightBoost = tiltFrac * 0.28f,
                )
            }
            HookTitleEntranceTransition.SOFT_FADE -> hiddenEntrancePose()
        }
    }

    private fun hiddenEntrancePose() = GlyphEntrancePose(
        visible = false,
        landed = false,
        alpha = 0f,
        scale = 0.85f,
        offsetXNorm = 0f,
        offsetYNorm = 0f,
        pitchXDeg = -54f,
        yawYDeg = 0f,
        rollZDeg = 0f,
        shadowSeparation = 1.6f,
        frontDarken = 0.18f,
        topLightBoost = 0.35f,
    )
}

/**
 * Pure animation timeline for the opening hook title (entrance pop-in or volumetric 3D snap,
 * subtle hold drift, and either soft exit fade or physical solid-letter "Peel & Drop").
 */
object HookTitleAnimator {
    private const val EXIT_DURATION_MS = 450L

    fun evaluate(
        presentationTimeMs: Long,
        startTimeMs: Long,
        durationMs: Long,
        exitTransition: HookTitleExitTransition = HookTitleExitTransition.FADE,
        entranceTransition: HookTitleEntranceTransition = HookTitleEntranceTransition.SOFT_FADE,
    ): HookTitleFrameState {
        val clampedDuration = durationMs.coerceIn(
            HookTitleConfig.MIN_DURATION_MS,
            HookTitleConfig.MAX_DURATION_MS,
        )
        val elapsed = presentationTimeMs - startTimeMs
        if (elapsed < 0L || elapsed > clampedDuration) {
            return HookTitleFrameState.HIDDEN
        }

        val enterEnd = HookTitleEntrancePhysics.entranceDurationMs(clampedDuration, entranceTransition)
        val exitDuration = when (exitTransition) {
            HookTitleExitTransition.FADE -> EXIT_DURATION_MS
            HookTitleExitTransition.UNSTICK_DROP -> HookTitleDropPhysics.exitDurationMs(clampedDuration)
        }
        val exitStart = (clampedDuration - exitDuration).coerceAtLeast(enterEnd)
        val usesVolumetricPipeline = exitTransition == HookTitleExitTransition.UNSTICK_DROP ||
            entranceTransition != HookTitleEntranceTransition.SOFT_FADE

        return when {
            elapsed < enterEnd -> {
                val t = (elapsed.toFloat() / enterEnd.coerceAtLeast(1L)).coerceIn(0f, 1f)
                when (entranceTransition) {
                    HookTitleEntranceTransition.SOFT_FADE -> {
                        val eased = 1f - (1f - t).pow(3)
                        HookTitleFrameState(
                            visible = true,
                            alpha = eased,
                            scale = 0.90f + 0.10f * eased,
                            anchorYOffset = (1f - eased) * -0.035f,
                            enterProgress = t,
                            exitProgress = 0f,
                        )
                    }
                    HookTitleEntranceTransition.WALL_SNAP,
                    HookTitleEntranceTransition.WORD_POP,
                    -> {
                        HookTitleFrameState(
                            visible = true,
                            alpha = 1f,
                            scale = 1f,
                            anchorYOffset = 0f,
                            enterProgress = t,
                            exitProgress = 0f,
                        )
                    }
                }
            }
            elapsed > exitStart -> {
                val exitSpan = (clampedDuration - exitStart).coerceAtLeast(1L)
                val t = ((elapsed - exitStart).toFloat() / exitSpan).coerceIn(0f, 1f)
                when (exitTransition) {
                    HookTitleExitTransition.FADE -> {
                        val eased = t * t * (3f - 2f * t)
                        val baseHoldEndScale = if (usesVolumetricPipeline) 1.0f else 1.025f
                        HookTitleFrameState(
                            visible = true,
                            alpha = (1f - eased).coerceIn(0f, 1f),
                            scale = baseHoldEndScale + 0.025f * eased,
                            anchorYOffset = 0.01f * eased,
                            enterProgress = 1f,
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
                            enterProgress = 1f,
                            exitProgress = t,
                        )
                    }
                }
            }
            else -> {
                val holdSpan = (exitStart - enterEnd).coerceAtLeast(1L)
                val holdProgress = ((elapsed - enterEnd).toFloat() / holdSpan).coerceIn(0f, 1f)
                val holdScale = if (usesVolumetricPipeline) {
                    1.0f
                } else {
                    1.0f + 0.025f * holdProgress
                }
                HookTitleFrameState(
                    visible = true,
                    alpha = 1f,
                    scale = holdScale,
                    anchorYOffset = 0f,
                    enterProgress = 1f,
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
    private val roomLighting: RoomLightingProfile? = null,
) : BitmapOverlay() {

    private val activeRoomLighting: RoomLightingProfile?
        get() = if (config.matchRoomLighting) roomLighting else null

    private val activeSubjectShadowConfig: SubjectMaskMath.SubjectCastShadowConfig? by lazy {
        if (config.placeBehindPerson && config.castSubjectShadow) {
            SubjectMaskMath.SubjectCastShadowConfig.fromRoomLighting(activeRoomLighting)
        } else {
            null
        }
    }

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

    // Volumetric solid-letter scene + capped-resolution double buffer (used by Peel & Drop & 3D entrances)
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

    private fun isVolumetricEntrancePhase(frame: HookTitleFrameState): Boolean =
        config.entranceTransition != HookTitleEntranceTransition.SOFT_FADE && frame.enterProgress < 1f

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
            entranceTransition = config.entranceTransition,
        )
        if (!frame.visible) return ensureEmptyBitmap()

        // Volumetric solid-letter entrance (3D Wall Snap / Word Pop) OR Peel & Drop exit phase
        val inVolumetricEntrance = isVolumetricEntrancePhase(frame)
        val inVolumetricDrop = isVolumetricDropPhase(frame)
        if (inVolumetricEntrance || inVolumetricDrop) {
            val scene = ensureVolumetricScene()
            val (dropW, dropH) = dropCanvasDims
            val targetBitmap = obtainNextDropBuffer(dropW, dropH)
            targetBitmap.eraseColor(Color.TRANSPARENT)
            val canvas = Canvas(targetBitmap)
            if (inVolumetricEntrance) {
                scene.drawEntranceFrame(
                    canvas = canvas,
                    entranceProgress = frame.enterProgress,
                    transition = config.entranceTransition,
                )
            } else {
                scene.drawDropFrame(canvas, frame.exitProgress)
            }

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
                        shadowConfig = activeSubjectShadowConfig,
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
            shadowConfig = activeSubjectShadowConfig,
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
            entranceTransition = config.entranceTransition,
        )
        if (!frame.visible) return hiddenSettings

        if (isVolumetricEntrancePhase(frame) || isVolumetricDropPhase(frame)) {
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
            roomLighting = activeRoomLighting,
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
        val usesVolumetricPipeline = config.exitTransition == HookTitleExitTransition.UNSTICK_DROP ||
            config.entranceTransition != HookTitleEntranceTransition.SOFT_FADE
        return if (usesVolumetricPipeline) {
            // Render the resting frame using the exact same volumetric solid-glyph geometry
            // so handoffs at entrance end & exit start have a literal 0-pixel seam.
            HookTitleRenderer.renderVolumetricRestingBitmap(
                config = config,
                videoWidth = frameWidth,
                videoHeight = frameHeight,
                roomLighting = activeRoomLighting,
            ).also { titleBitmap = it }
        } else {
            HookTitleRenderer.renderBitmap(
                config = config,
                videoWidth = frameWidth,
                videoHeight = frameHeight,
                roomLighting = activeRoomLighting,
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
        roomLighting: RoomLightingProfile? = null,
    ): Bitmap {
        val lighting = if (config.matchRoomLighting) roomLighting else null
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
        val rawFillInt = config.textColorArgb.toInt()
        val fillColorInt = harmonizeFrontColor(rawFillInt, isDarkText, lighting)
        val strokeColorInt = if (isDarkText) {
            if (lighting != null) {
                val tinted = blendToward(Color.rgb(245, 242, 235), lighting.keyTintArgb, 0.22f)
                Color.argb(235, Color.red(tinted), Color.green(tinted), Color.blue(tinted))
            } else {
                Color.argb(235, 245, 242, 235)
            }
        } else if (lighting != null) {
            Color.argb(230, Color.red(lighting.shadowFloorArgb), Color.green(lighting.shadowFloorArgb), Color.blue(lighting.shadowFloorArgb))
        } else {
            Color.argb(235, 14, 17, 24)
        }
        val extrusionColorInt = if (isDarkText) {
            val base = Color.rgb(210, 206, 198)
            val tinted = if (lighting != null) blendToward(base, lighting.ambientBounceArgb, 0.28f) else base
            Color.argb(190, Color.red(tinted), Color.green(tinted), Color.blue(tinted))
        } else if (lighting != null) {
            val side = blendToward(lighting.shadowFloorArgb, lighting.ambientBounceArgb, 0.26f)
            Color.argb(215, Color.red(side), Color.green(side), Color.blue(side))
        } else {
            Color.argb(215, 18, 22, 32)
        }
        val shadowColorInt = if (isDarkText) {
            Color.argb(165, 255, 255, 255)
        } else if (lighting != null) {
            Color.argb(195, Color.red(lighting.shadowFloorArgb), Color.green(lighting.shadowFloorArgb), Color.blue(lighting.shadowFloorArgb))
        } else {
            Color.argb(210, 0, 0, 0)
        }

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

        // Compute resting bitmap placement in video frame for accurate backlight wrap projection
        val halfNdcH = bmpH.toFloat() / frameHeight.toFloat()
        val safeAnchorY = config.position.ndcAnchorY.coerceIn(-0.9f, (0.98f - halfNdcH).coerceAtLeast(0f))
        val bmpOriginXInFrame = (frameWidth - bmpW) * 0.5f
        val bmpOriginYInFrame = frameHeight * (1f - safeAnchorY) * 0.5f - bmpH * 0.5f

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
                lighting = lighting,
            )
            if (lighting != null) {
                applyRoomOpticalIntegration(
                    bitmap = bitmap,
                    canvas = canvas,
                    bitmapOriginXInFrame = bmpOriginXInFrame,
                    bitmapOriginYInFrame = bmpOriginYInFrame,
                    frameWidth = frameWidth,
                    frameHeight = frameHeight,
                    lighting = lighting,
                    applyGrain = true,
                )
            }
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

        if (lighting != null) {
            applyRoomOpticalIntegration(
                bitmap = bitmap,
                canvas = canvas,
                bitmapOriginXInFrame = bmpOriginXInFrame,
                bitmapOriginYInFrame = bmpOriginYInFrame,
                frameWidth = frameWidth,
                frameHeight = frameHeight,
                lighting = lighting,
                applyGrain = true,
            )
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
        lighting: RoomLightingProfile? = null,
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

        // 1. Soft atmospheric ambient shadow cast opposite the detected room key light
        val shadowBase = lighting?.shadowFloorArgb ?: Color.rgb(0, 0, 0)
        val shadowDx = if (lighting != null) {
            totalExtrusionPx * 0.14f - lighting.keyLightX * textSizePx * 0.11f * lighting.keyLightStrength
        } else {
            totalExtrusionPx * 0.18f
        }
        val shadowDy = if (lighting != null) {
            textSizePx * (0.12f - lighting.keyLightY * 0.06f * lighting.keyLightStrength)
        } else {
            textSizePx * 0.14f
        }
        val backShadowPaint = TextPaint(measurePaint).apply {
            style = Paint.Style.FILL
            color = Color.TRANSPARENT
            setShadowLayer(
                textSizePx * 0.28f,
                shadowDx,
                shadowDy,
                Color.argb(if (lighting != null) 180 else 190, Color.red(shadowBase), Color.green(shadowBase), Color.blue(shadowBase)),
            )
        }
        drawProjectedSlice(
            paint = backShadowPaint,
            dx = totalExtrusionPx * 0.72f,
            dy = totalExtrusionPx * 0.24f,
            zDepthPx = totalExtrusionPx * 1.25f,
        )

        // 2. Solid 32-slice architectural 3D extrusion walls reflecting the room's ambient bounce & black floor
        val slices = 32
        val sideStrokeW = (textSizePx * 0.022f).coerceAtLeast(1.25f)
        val slicePaint = TextPaint(measurePaint).apply {
            style = Paint.Style.FILL_AND_STROKE
            strokeWidth = sideStrokeW
            strokeJoin = Paint.Join.MITER
            strokeMiter = 4f
        }
        val blockH = textBlockHeight.toFloat().coerceAtLeast(1f)
        val blockW = layoutWidth.toFloat().coerceAtLeast(1f)
        for (step in slices downTo 1) {
            val t = step.toFloat() / slices.toFloat() // 1.0 = back wall, 0.0 = front face
            val depthShade = if (isDarkText) {
                0.34f - 0.22f * t
            } else {
                0.44f - 0.34f * t
            }
            val rawTopWall = if (isDarkText) {
                val v = ((depthShade * 1.30f) * 255f).roundToInt().coerceIn(22, 130)
                Color.rgb(v, (v * 1.02f).roundToInt().coerceAtMost(255), (v * 1.08f).roundToInt().coerceAtMost(255))
            } else {
                scaleRgbCool(fillColorInt, depthShade * 1.24f)
            }
            val rawBottomWall = if (isDarkText) {
                val v = ((depthShade * 0.70f) * 255f).roundToInt().coerceIn(12, 90)
                Color.rgb(v, v, (v * 1.06f).roundToInt().coerceAtMost(255))
            } else {
                scaleRgbCool(fillColorInt, depthShade * 0.72f)
            }
            val topWallColor = if (lighting != null) {
                val bounced = blendToward(rawTopWall, lighting.ambientBounceArgb, 0.26f)
                blendToward(bounced, lighting.keyTintArgb, 0.12f * (1f - t))
            } else {
                rawTopWall
            }
            val bottomWallColor = if (lighting != null) {
                val bounced = blendToward(rawBottomWall, lighting.ambientBounceArgb, 0.20f)
                blendToward(bounced, lighting.shadowFloorArgb, 0.28f * t)
            } else {
                rawBottomWall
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

        // 3. Crisp physical crease stroke lifted to match the room's real camera shadow floor
        val creaseBase = lighting?.shadowFloorArgb ?: Color.rgb(16, 20, 28)
        val edgeCreasePaint = TextPaint(measurePaint).apply {
            style = Paint.Style.STROKE
            strokeWidth = (textSizePx * 0.026f).coerceAtLeast(1.6f)
            strokeJoin = Paint.Join.MITER
            strokeMiter = 4f
            color = if (isDarkText) {
                Color.argb(180, 210, 216, 226)
            } else {
                Color.argb(210, Color.red(creaseBase), Color.green(creaseBase), Color.blue(creaseBase))
            }
        }
        drawProjectedSlice(paint = edgeCreasePaint, dx = 0f, dy = 0f, zDepthPx = 0f)

        // 4. Machined bevel rim angled toward the room's detected key light & tinted with its color temp
        val bevelShift = (textSizePx * 0.012f).coerceAtLeast(1f)
        val bevelDx = if (lighting != null) lighting.keyLightX * bevelShift * 1.15f else -bevelShift
        val bevelDy = if (lighting != null) lighting.keyLightY * bevelShift * 1.15f else -bevelShift
        val bevelTint = if (lighting != null) {
            blendToward(Color.WHITE, lighting.keyTintArgb, 0.42f)
        } else {
            Color.WHITE
        }
        val bevelRimPaint = TextPaint(measurePaint).apply {
            style = Paint.Style.FILL
            color = if (isDarkText) {
                Color.argb(150, 175, 184, 198)
            } else {
                Color.argb(178, Color.red(bevelTint), Color.green(bevelTint), Color.blue(bevelTint))
            }
        }
        drawProjectedSlice(
            paint = bevelRimPaint,
            dx = bevelDx,
            dy = bevelDy,
            zDepthPx = 0f,
        )

        // 5. Sculpted metallic front face gradient angled along the detected key light vector
        val highlightTarget = if (lighting != null) {
            blendToward(Color.WHITE, lighting.keyTintArgb, 0.35f)
        } else {
            Color.WHITE
        }
        val topFace = if (isDarkText) {
            blendToward(fillColorInt, Color.rgb(92, 100, 114), 0.35f)
        } else {
            blendToward(fillColorInt, highlightTarget, 0.22f)
        }
        val midFace = fillColorInt
        val lowerMidFace = scaleRgbCool(fillColorInt, 0.86f).let {
            if (lighting != null) blendToward(it, lighting.ambientBounceArgb, 0.14f) else it
        }
        val bottomFace = scaleRgbCool(fillColorInt, if (isDarkText) 0.68f else 0.72f).let {
            if (lighting != null) blendToward(it, lighting.ambientBounceArgb, 0.20f) else it
        }
        val gradStartX = if (lighting != null) blockW * (0.5f + lighting.keyLightX * 0.38f * lighting.keyLightStrength) else 0f
        val gradStartY = if (lighting != null) blockH * (0.5f + lighting.keyLightY * 0.50f * lighting.keyLightStrength).coerceIn(0f, 0.45f) else 0f
        val gradEndX = if (lighting != null) blockW * (0.5f - lighting.keyLightX * 0.38f * lighting.keyLightStrength) else 0f
        val gradEndY = if (lighting != null) blockH * (0.5f - lighting.keyLightY * 0.50f * lighting.keyLightStrength).coerceIn(0.60f, 1f) else blockH

        val frontFacePaint = TextPaint(measurePaint).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                gradStartX,
                gradStartY,
                gradEndX,
                gradEndY,
                intArrayOf(topFace, midFace, lowerMidFace, bottomFace),
                floatArrayOf(0f, 0.40f, 0.74f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        drawProjectedSlice(paint = frontFacePaint, dx = 0f, dy = 0f, zDepthPx = 0f)
    }

    /**
     * Gently harmonizes a graphic swatch color with the room's key-light color temperature and
     * ambient exposure so pure digital white/silver sits naturally inside dim/warm rooms.
     */
    internal fun harmonizeFrontColor(
        rawColorInt: Int,
        isDarkText: Boolean,
        lighting: RoomLightingProfile?,
    ): Int {
        if (lighting == null) return rawColorInt
        val tinted = if (isDarkText) {
            blendToward(rawColorInt, lighting.shadowFloorArgb, 0.25f)
        } else {
            val keyWarm = blendToward(rawColorInt, lighting.keyTintArgb, 0.16f)
            blendToward(keyWarm, lighting.ambientBounceArgb, 0.08f)
        }
        val exp = lighting.exposureScale.coerceIn(0.86f, 1.0f)
        val r = (Color.red(tinted) * exp).roundToInt().coerceIn(0, 255)
        val g = (Color.green(tinted) * exp).roundToInt().coerceIn(0, 255)
        val b = (Color.blue(tinted) * exp).roundToInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    /**
     * Applies optical room integration strictly INSIDE existing letter alpha (`SRC_ATOP`):
     * 1. Directional backlight "light wrap" from bright lamps/windows adjacent to the title
     * 2. Ultra-subtle camera sensor grain matching indoor ISO texture (static/resting bitmaps)
     */
    internal fun applyRoomOpticalIntegration(
        bitmap: Bitmap?,
        canvas: Canvas,
        bitmapOriginXInFrame: Float,
        bitmapOriginYInFrame: Float,
        frameWidth: Int,
        frameHeight: Int,
        lighting: RoomLightingProfile,
        applyGrain: Boolean,
    ) {
        val w = canvas.width
        val h = canvas.height
        if (w <= 0 || h <= 0) return

        // 1. Directional backlight light-wrap strictly masked to existing letter pixels (SRC_ATOP)
        if (lighting.backlightWrapStrength > 0.08f) {
            val lampX = lighting.backlightWrapXNorm * frameWidth.toFloat() - bitmapOriginXInFrame
            val lampY = lighting.backlightWrapYNorm * frameHeight.toFloat() - bitmapOriginYInFrame
            val radius = (maxOf(frameWidth, frameHeight) * 0.42f).coerceAtLeast(120f)
            val wrapAlpha = (lighting.backlightWrapStrength * 52f).roundToInt().coerceIn(10, 56)
            val wrapColor = blendToward(Color.WHITE, lighting.keyTintArgb, 0.35f)
            val centerColor = Color.argb(wrapAlpha, Color.red(wrapColor), Color.green(wrapColor), Color.blue(wrapColor))
            val midColor = Color.argb((wrapAlpha * 0.40f).roundToInt(), Color.red(wrapColor), Color.green(wrapColor), Color.blue(wrapColor))
            val wrapPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
                shader = RadialGradient(
                    lampX,
                    lampY,
                    radius,
                    intArrayOf(centerColor, midColor, Color.TRANSPARENT),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), wrapPaint)
        }

        // 2. Subtle camera sensor grain on resting/static title pixels so texture matches phone video
        if (applyGrain && bitmap != null && lighting.sensorGrainAmount > 0.006f) {
            val count = w * h
            val pixels = IntArray(count)
            bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
            val amp = (lighting.sensorGrainAmount * 210f).roundToInt().coerceIn(2, 10)
            var state = 0x9E3779B9L
            for (i in 0 until count) {
                val px = pixels[i]
                val a = (px ushr 24) and 0xFF
                if (a < 24) continue
                state = state * 1664525L + 1013904223L
                val noise = ((((state ushr 16) and 0xFFL).toInt() - 128) * amp) shr 7
                val r = (((px ushr 16) and 0xFF) + noise).coerceIn(0, 255)
                val g = (((px ushr 8) and 0xFF) + noise).coerceIn(0, 255)
                val b = ((px and 0xFF) + noise).coerceIn(0, 255)
                pixels[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
            }
            bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
        }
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
        roomLighting: RoomLightingProfile? = null,
    ): HookTitleVolumetricDropScene = HookTitleVolumetricDropScene.create(
        config = config,
        canvasWidth = canvasWidth,
        canvasHeight = canvasHeight,
        roomLighting = if (config.matchRoomLighting) roomLighting else null,
    )

    /**
     * Renders the resting (t = 0) tight-cropped bitmap using the exact same volumetric solid-letter
     * geometry as [createVolumetricDropScene] so transitioning from hold to drop has a 0px seam.
     */
    fun renderVolumetricRestingBitmap(
        config: HookTitleConfig,
        videoWidth: Int,
        videoHeight: Int,
        roomLighting: RoomLightingProfile? = null,
    ): Bitmap {
        val scene = createVolumetricDropScene(
            config = config,
            canvasWidth = videoWidth.coerceAtLeast(360),
            canvasHeight = videoHeight.coerceAtLeast(360),
            roomLighting = roomLighting,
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
    private val wordCount: Int,
    private val roomLighting: RoomLightingProfile?,
) {
    private data class SolidGlyph(
        val glyphIndex: Int,
        val lineIndex: Int,
        val charIndexInLine: Int,
        val wordIndex: Int,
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
    private val ghostPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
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
        drawDropFrame(canvas, exitProgress = 0f, applyOpticalWrap = false)
        canvas.restore()
        if (roomLighting != null) {
            HookTitleRenderer.applyRoomOpticalIntegration(
                bitmap = bmp,
                canvas = canvas,
                bitmapOriginXInFrame = tightOriginX,
                bitmapOriginYInFrame = tightOriginY,
                frameWidth = canvasWidth,
                frameHeight = canvasHeight,
                lighting = roomLighting,
                applyGrain = true,
            )
        }
        return bmp
    }

    private fun drawCinemaCard(canvas: Canvas, cardAlphaFactor: Float) {
        val rect = cardRect ?: return
        if (cardAlphaFactor <= 0.01f) return
        val baseBgAlpha = if (isDarkText) 215 else 188
        val cardShadowBase = roomLighting?.shadowFloorArgb ?: Color.BLACK
        val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDarkText) {
                val c = if (roomLighting != null) {
                    HookTitleRenderer.blendToward(Color.rgb(245, 242, 235), roomLighting.keyTintArgb, 0.14f)
                } else {
                    Color.rgb(245, 242, 235)
                }
                Color.argb((baseBgAlpha * cardAlphaFactor).roundToInt(), Color.red(c), Color.green(c), Color.blue(c))
            } else {
                val c = if (roomLighting != null) {
                    HookTitleRenderer.blendToward(Color.rgb(12, 16, 24), roomLighting.shadowFloorArgb, 0.45f)
                } else {
                    Color.rgb(12, 16, 24)
                }
                Color.argb((baseBgAlpha * cardAlphaFactor).roundToInt(), Color.red(c), Color.green(c), Color.blue(c))
            }
            setShadowLayer(
                textSizePx * 0.24f,
                0f,
                textSizePx * 0.10f,
                Color.argb(
                    (150 * cardAlphaFactor).roundToInt(),
                    Color.red(cardShadowBase),
                    Color.green(cardShadowBase),
                    Color.blue(cardShadowBase),
                ),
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
        canvas.drawRoundRect(rect, cardCornerRadius, cardCornerRadius, cardBgPaint)
        canvas.drawRoundRect(rect, cardCornerRadius, cardCornerRadius, cardBorderPaint)
    }

    /**
     * Renders volumetric 3D entrance transitions ([HookTitleEntranceTransition.WALL_SNAP] and
     * [HookTitleEntranceTransition.WORD_POP]) at normalized [entranceProgress] (`0f..1f`).
     */
    fun drawEntranceFrame(
        canvas: Canvas,
        entranceProgress: Float,
        transition: HookTitleEntranceTransition,
        applyOpticalWrap: Boolean = true,
    ) {
        val clamped = entranceProgress.coerceIn(0f, 1f)
        drawCinemaCard(canvas, (clamped / 0.35f).coerceIn(0f, 1f))

        for (glyph in restingGlyphOrder) {
            val pose = HookTitleEntrancePhysics.evaluateGlyph(
                timing = glyph.timing,
                wordIndex = glyph.wordIndex,
                wordCount = wordCount,
                entranceProgress = clamped,
                transition = transition,
            )
            if (!pose.visible || pose.alpha <= 0.01f) continue
            val compatPose = GlyphDropPose(
                visible = true,
                detached = !pose.landed,
                localProgress = clamped,
                offsetXNorm = pose.offsetXNorm,
                offsetYNorm = pose.offsetYNorm,
                pitchXDeg = pose.pitchXDeg,
                yawYDeg = pose.yawYDeg,
                rollZDeg = pose.rollZDeg,
                shadowSeparation = pose.shadowSeparation,
                frontDarken = pose.frontDarken,
                topLightBoost = pose.topLightBoost,
            )
            drawSolidGlyph(
                canvas = canvas,
                glyph = glyph,
                pose = compatPose,
                alphaScale = pose.alpha,
                uniformScale = pose.scale,
            )
        }

        if (applyOpticalWrap && roomLighting != null) {
            HookTitleRenderer.applyRoomOpticalIntegration(
                bitmap = null,
                canvas = canvas,
                bitmapOriginXInFrame = 0f,
                bitmapOriginYInFrame = 0f,
                frameWidth = canvasWidth,
                frameHeight = canvasHeight,
                lighting = roomLighting,
                applyGrain = false,
            )
        }
    }

    /**
     * Renders all solid 3D letters at normalized [exitProgress] (`0f` = fully glued, `1f` = all
     * letters fallen out of frame) into full-frame [canvasWidth] × [canvasHeight] [canvas].
     */
    fun drawDropFrame(
        canvas: Canvas,
        exitProgress: Float,
        applyOpticalWrap: Boolean = true,
    ) {
        val clampedExit = exitProgress.coerceIn(0f, 1f)
        drawCinemaCard(canvas, (1f - (clampedExit / 0.36f)).coerceIn(0f, 1f))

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
            val enableMotionBlur = config.dropMotionBlur
            for ((glyph, pose) in detaching) {
                if (enableMotionBlur && pose.localProgress > 0.24f) {
                    val shutterDt = 0.024f
                    val tOld = (clampedExit - shutterDt).coerceAtLeast(glyph.timing.startFraction)
                    val oldPose = HookTitleDropPhysics.evaluateGlyph(
                        timing = glyph.timing,
                        exitProgress = tOld,
                        startYNorm = glyph.startYNorm,
                    )
                    val dxPx = (pose.offsetXNorm - oldPose.offsetXNorm) * canvasWidth.toFloat()
                    val dyPx = (pose.offsetYNorm - oldPose.offsetYNorm) * canvasHeight.toFloat()
                    val speedPx = hypot(dxPx.toDouble(), dyPx.toDouble()).toFloat()
                    if (speedPx >= 6f) {
                        val intensity = ((speedPx - 6f) / 28f).coerceIn(0.25f, 1f)
                        val tMid = (clampedExit - shutterDt * 0.5f).coerceAtLeast(glyph.timing.startFraction)
                        val midPose = HookTitleDropPhysics.evaluateGlyph(
                            timing = glyph.timing,
                            exitProgress = tMid,
                            startYNorm = glyph.startYNorm,
                        )
                        drawSolidGlyphMotionGhost(canvas, glyph, oldPose, 0.16f * intensity)
                        drawSolidGlyphMotionGhost(canvas, glyph, midPose, 0.28f * intensity)
                    }
                }
                drawSolidGlyph(canvas, glyph, pose)
            }
        }

        // Apply directional backlight wrap strictly inside drawn letter pixels (skip grain per-frame for speed)
        if (applyOpticalWrap && roomLighting != null) {
            HookTitleRenderer.applyRoomOpticalIntegration(
                bitmap = null,
                canvas = canvas,
                bitmapOriginXInFrame = 0f,
                bitmapOriginYInFrame = 0f,
                frameWidth = canvasWidth,
                frameHeight = canvasHeight,
                lighting = roomLighting,
                applyGrain = false,
            )
        }
    }

    /** Fast 3-slice 180°-shutter motion-blur ghost drawn behind fast-falling solid 3D letters. */
    private fun drawSolidGlyphMotionGhost(
        canvas: Canvas,
        glyph: SolidGlyph,
        pose: GlyphDropPose,
        ghostAlpha: Float,
    ) {
        val alphaByte = (ghostAlpha * 255f).roundToInt().coerceIn(0, 120)
        if (alphaByte <= 2) return
        val pivotX = glyph.restingPivotX + pose.offsetXNorm * canvasWidth.toFloat()
        val pivotY = glyph.restingPivotY + pose.offsetYNorm * canvasHeight.toFloat()
        val totalYaw = baseYawDeg + pose.yawYDeg
        val totalPitch = basePitchDeg + pose.pitchXDeg
        val totalRoll = pose.rollZDeg

        val sideColor = HookTitleRenderer.scaleRgbCool(fillColorInt, 0.42f)
        val ghostSlices = arrayOf(
            solidDepthPx to Color.argb((alphaByte * 0.65f).roundToInt(), Color.red(sideColor), Color.green(sideColor), Color.blue(sideColor)),
            (solidDepthPx * 0.5f) to Color.argb((alphaByte * 0.80f).roundToInt(), Color.red(sideColor), Color.green(sideColor), Color.blue(sideColor)),
            0f to Color.argb(alphaByte, Color.red(fillColorInt), Color.green(fillColorInt), Color.blue(fillColorInt)),
        )
        for ((zDepth, color) in ghostSlices) {
            camera.save()
            camera.setLocation(0f, 0f, camZUnits)
            camera.rotateY(totalYaw)
            camera.rotateX(totalPitch)
            camera.rotateZ(totalRoll)
            camera.translate(0f, 0f, zDepth)
            camera.getMatrix(matrix)
            camera.restore()
            matrix.postTranslate(pivotX, pivotY)

            ghostPaint.color = color
            canvas.save()
            canvas.concat(matrix)
            canvas.drawPath(glyph.path, ghostPaint)
            canvas.restore()
        }
    }

    private fun drawSolidGlyph(
        canvas: Canvas,
        glyph: SolidGlyph,
        pose: GlyphDropPose,
        alphaScale: Float = 1f,
        uniformScale: Float = 1f,
    ) {
        val lighting = roomLighting
        val pivotX = glyph.restingPivotX + pose.offsetXNorm * canvasWidth.toFloat()
        val pivotY = glyph.restingPivotY + pose.offsetYNorm * canvasHeight.toFloat()
        val totalYaw = baseYawDeg + pose.yawYDeg
        val totalPitch = basePitchDeg + pose.pitchXDeg
        val totalRoll = pose.rollZDeg

        // Keep multi-slice 3D extrusion visually solid while fading opacity in during entrances
        val needsLayerAlpha = alphaScale < 0.99f
        val layerSaveCount = if (needsLayerAlpha) {
            val pad = (textSizePx * 1.6f + solidDepthPx * 2f).coerceAtLeast(80f)
            canvas.saveLayerAlpha(
                pivotX - pad,
                pivotY - pad,
                pivotX + pad,
                pivotY + pad,
                (alphaScale * 255f).roundToInt().coerceIn(0, 255),
            )
        } else {
            -1
        }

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
            if (abs(uniformScale - 1f) > 0.002f) {
                matrix.preScale(uniformScale, uniformScale)
            }
            matrix.postTranslate(pivotX + extraDx, pivotY + extraDy)

            canvas.save()
            canvas.concat(matrix)
            canvas.drawPath(glyph.path, paint)
            canvas.restore()
        }

        // 1. Ambient wall shadow using the room's real black-level floor & key-light opposite offset
        val shadowFade = (1f - pose.shadowSeparation * 0.42f).coerceIn(0f, 1f)
        if (shadowFade > 0.04f) {
            val shadowAlpha = ((if (isDarkText) 125 else 195) * shadowFade).roundToInt().coerceIn(0, 220)
            val shadowDx = if (lighting != null) {
                -lighting.keyLightX * solidDepthPx * 0.28f * lighting.keyLightStrength + solidDepthPx * 0.10f
            } else {
                solidDepthPx * 0.14f
            }
            val shadowDy = textSizePx * (0.10f + 0.12f * pose.shadowSeparation.coerceAtMost(1.5f)) +
                if (lighting != null) -lighting.keyLightY * textSizePx * 0.05f * lighting.keyLightStrength else 0f
            val shadowBaseColor = lighting?.shadowFloorArgb ?: Color.BLACK
            shadowPaint.color = Color.TRANSPARENT
            shadowPaint.setShadowLayer(
                textSizePx * (0.20f + 0.14f * pose.shadowSeparation.coerceAtMost(1.5f)),
                shadowDx,
                shadowDy,
                if (isDarkText) {
                    Color.argb(shadowAlpha, 255, 255, 255)
                } else {
                    Color.argb(
                        shadowAlpha,
                        Color.red(shadowBaseColor),
                        Color.green(shadowBaseColor),
                        Color.blue(shadowBaseColor),
                    )
                },
            )
            drawProjectedPath(
                paint = shadowPaint,
                zDepthPx = solidDepthPx * 1.05f,
            )
        }

        // 2. Rigid multi-slice solid 3D extrusion walls (drawn back-to-front in local Z)
        // Side & top walls pick up room bounced wall color + key light warmth as the letter tips forward!
        val sideStrokeW = (textSizePx * (if (isCinema3D) 0.024f else 0.036f)).coerceAtLeast(1.4f)
        slicePaint.style = Paint.Style.FILL_AND_STROKE
        slicePaint.strokeWidth = sideStrokeW
        slicePaint.strokeJoin = Paint.Join.MITER
        slicePaint.strokeMiter = 4f

        val topY = glyph.boundsTop
        val botY = glyph.boundsBottom.coerceAtLeast(topY + 1f)
        val topLight = pose.topLightBoost
        val highlightTarget = if (lighting != null) {
            HookTitleRenderer.blendToward(Color.WHITE, lighting.keyTintArgb, 0.35f)
        } else {
            Color.WHITE
        }

        for (step in sliceCount downTo 1) {
            val t = step.toFloat() / sliceCount.toFloat() // 1.0 = back face, 0.0 = front face
            val baseShade = if (isDarkText) {
                0.36f - 0.20f * t
            } else if (isCinema3D) {
                0.48f - 0.30f * t
            } else {
                0.38f - 0.22f * t
            }

            // Brighten the top/near-front slices dynamically as the letter pitches forward into room light
            val topWallRaw = if (isDarkText) {
                val v = ((baseShade * 1.38f + topLight * 0.24f) * 255f).roundToInt().coerceIn(28, 175)
                Color.rgb(v, (v * 1.02f).roundToInt().coerceAtMost(255), (v * 1.07f).roundToInt().coerceAtMost(255))
            } else {
                val lit = HookTitleRenderer.scaleRgbCool(fillColorInt, baseShade * 1.28f)
                HookTitleRenderer.blendToward(lit, highlightTarget, (topLight * (0.48f - 0.20f * t)).coerceIn(0f, 0.55f))
            }
            val bottomWallRaw = if (isDarkText) {
                val v = ((baseShade * 0.72f) * 255f).roundToInt().coerceIn(14, 105)
                Color.rgb(v, v, (v * 1.06f).roundToInt().coerceAtMost(255))
            } else {
                HookTitleRenderer.scaleRgbCool(fillColorInt, baseShade * 0.76f)
            }

            val topWallBase = if (lighting != null) {
                val keyLit = HookTitleRenderer.blendToward(topWallRaw, lighting.keyTintArgb, if (isDarkText) 0.14f else 0.18f)
                HookTitleRenderer.blendToward(keyLit, lighting.ambientBounceArgb, 0.24f)
            } else {
                topWallRaw
            }
            val bottomWallBase = if (lighting != null) {
                val bounced = HookTitleRenderer.blendToward(bottomWallRaw, lighting.ambientBounceArgb, 0.26f)
                HookTitleRenderer.blendToward(bounced, lighting.shadowFloorArgb, 0.18f * t)
            } else {
                bottomWallRaw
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
            if (isDarkText) {
                Color.argb(185, 210, 216, 226)
            } else {
                val creaseBase = lighting?.shadowFloorArgb ?: Color.rgb(16, 20, 28)
                Color.argb(215, Color.red(creaseBase), Color.green(creaseBase), Color.blue(creaseBase))
            }
        } else {
            strokeColorInt
        }
        drawProjectedPath(paint = creasePaint, zDepthPx = 0f)

        // 4. Machined specular bevel rim angled toward the room's dominant key light
        if (isCinema3D) {
            val bevelShift = (textSizePx * 0.011f).coerceAtLeast(1f)
            val bevelDx = if (lighting != null) {
                (lighting.keyLightX * bevelShift * 1.4f).coerceIn(-bevelShift * 1.5f, bevelShift * 1.5f)
            } else {
                -bevelShift
            }
            val bevelDy = if (lighting != null) {
                (lighting.keyLightY * bevelShift * 1.4f).coerceIn(-bevelShift * 1.5f, bevelShift * 1.5f)
            } else {
                -bevelShift
            }
            val bevelColor = if (isDarkText) {
                val base = Color.rgb(175, 184, 198)
                val tinted = if (lighting != null) HookTitleRenderer.blendToward(base, lighting.keyTintArgb, 0.25f) else base
                Color.argb(155, Color.red(tinted), Color.green(tinted), Color.blue(tinted))
            } else {
                val tinted = if (lighting != null) HookTitleRenderer.blendToward(Color.WHITE, lighting.keyTintArgb, 0.40f) else Color.WHITE
                Color.argb(185, Color.red(tinted), Color.green(tinted), Color.blue(tinted))
            }
            bevelPaint.color = bevelColor
            drawProjectedPath(
                paint = bevelPaint,
                zDepthPx = 0f,
                extraDx = bevelDx,
                extraDy = bevelDy,
            )
        }

        // 5. Front face fill — subtly darkens as the letter pitches downward away from room light
        val darken = pose.frontDarken.coerceIn(0f, 0.40f)
        val litFactor = 1f - darken
        if (isCinema3D) {
            val topFace = HookTitleRenderer.scaleRgbCool(
                if (isDarkText) {
                    HookTitleRenderer.blendToward(fillColorInt, Color.rgb(92, 100, 114), 0.35f)
                } else {
                    HookTitleRenderer.blendToward(fillColorInt, highlightTarget, 0.22f)
                },
                litFactor,
            )
            val midFace = HookTitleRenderer.scaleRgbCool(fillColorInt, litFactor)
            val lowerMidFace = HookTitleRenderer.scaleRgbCool(fillColorInt, 0.86f * litFactor).let {
                if (lighting != null) HookTitleRenderer.blendToward(it, lighting.ambientBounceArgb, 0.14f) else it
            }
            val bottomFace = HookTitleRenderer.scaleRgbCool(fillColorInt, 0.72f * litFactor).let {
                if (lighting != null) HookTitleRenderer.blendToward(it, lighting.ambientBounceArgb, 0.20f) else it
            }
            val gradShiftX = if (lighting != null) (botY - topY) * 0.22f * lighting.keyLightX * lighting.keyLightStrength else 0f
            frontPaint.shader = LinearGradient(
                gradShiftX,
                topY,
                -gradShiftX,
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
        if (layerSaveCount >= 0) {
            canvas.restoreToCount(layerSaveCount)
        }
    }

    companion object {
        fun create(
            config: HookTitleConfig,
            canvasWidth: Int,
            canvasHeight: Int,
            roomLighting: RoomLightingProfile? = null,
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
            val fillColorInt = HookTitleRenderer.harmonizeFrontColor(
                rawColorInt = config.textColorArgb.toInt(),
                isDarkText = isDarkText,
                lighting = roomLighting,
            )
            val strokeColorInt = if (isDarkText) {
                Color.argb(235, 245, 242, 235)
            } else {
                val base = roomLighting?.shadowFloorArgb ?: Color.rgb(14, 17, 24)
                Color.argb(230, Color.red(base), Color.green(base), Color.blue(base))
            }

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

            // Collect all non-whitespace glyph descriptors in reading order, grouped by word index
            data class RawGlyph(
                val lineIndex: Int,
                val charIndexInLine: Int,
                val wordIndex: Int,
                val charIndex: Int,
                val xLeft: Float,
                val baselineY: Float,
            )
            val rawGlyphs = ArrayList<RawGlyph>(displayText.length)
            var currentWordIdx = 0
            var inWord = false
            for (lineIdx in 0 until layout.lineCount) {
                val start = layout.getLineStart(lineIdx)
                val end = layout.getLineEnd(lineIdx)
                val baseline = textOriginY + layout.getLineBaseline(lineIdx).toFloat()
                if (inWord) {
                    currentWordIdx++
                    inWord = false
                }
                for (c in start until end) {
                    if (displayText[c].isWhitespace()) {
                        if (inWord) {
                            currentWordIdx++
                            inWord = false
                        }
                        continue
                    }
                    inWord = true
                    val xLeft = textOriginX + layout.getPrimaryHorizontal(c)
                    rawGlyphs += RawGlyph(
                        lineIndex = lineIdx,
                        charIndexInLine = c - start,
                        wordIndex = currentWordIdx,
                        charIndex = c,
                        xLeft = xLeft,
                        baselineY = baseline,
                    )
                }
            }
            val totalWordCount = (rawGlyphs.maxOfOrNull { it.wordIndex }?.plus(1) ?: 1).coerceAtLeast(1)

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
                    wordIndex = raw.wordIndex,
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
                wordCount = totalWordCount,
                roomLighting = roomLighting,
            )
        }
    }
}
