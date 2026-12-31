package com.uppergrades.videoprodpro.domain

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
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
import android.graphics.Rect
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
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

data class HookTitleColorSwatch(
    val name: String,
    val argb: Long,
)

/**
 * Display font for the hook title. System families need no files; the rest are bundled
 * Google Fonts (OFL / Apache 2.0) in `assets/fonts/`, loaded through [HookTitleFontAssets].
 * Keys are stored in saved scenes, so never rename one.
 */
enum class HookTitleFont(
    val key: String,
    val label: String,
    private val family: String,
    private val assetFile: String? = null,
) {
    HEAVY_SANS("HEAVY_SANS", "Heavy Sans", "sans-serif"),
    CONDENSED("CONDENSED", "Condensed", "sans-serif-condensed"),
    SERIF("SERIF", "Serif", "serif"),
    MONO("MONO", "Mono", "monospace"),
    CASUAL("CASUAL", "Casual", "casual"),
    SCRIPT("SCRIPT", "Script", "cursive"),
    ANTON("ANTON", "Anton", "sans-serif-condensed", "anton.ttf"),
    BEBAS("BEBAS", "Bebas Neue", "sans-serif-condensed", "bebasneue.ttf"),
    ARCHIVO_BLACK("ARCHIVO_BLACK", "Archivo Black", "sans-serif", "archivoblack.ttf"),
    POPPINS_BLACK("POPPINS_BLACK", "Poppins Black", "sans-serif", "poppins_black.ttf"),
    RUSSO("RUSSO", "Russo One", "sans-serif", "russoone.ttf"),
    RUBIK_MONO("RUBIK_MONO", "Rubik Mono", "monospace", "rubikmonoone.ttf"),
    BUNGEE("BUNGEE", "Bungee", "sans-serif", "bungee.ttf"),
    TITAN("TITAN", "Titan One", "sans-serif", "titanone.ttf"),
    LUCKIEST("LUCKIEST", "Luckiest Guy", "casual", "luckiestguy.ttf"),
    BANGERS("BANGERS", "Bangers", "casual", "bangers.ttf"),
    RIGHTEOUS("RIGHTEOUS", "Righteous", "sans-serif", "righteous.ttf"),
    BLACK_OPS("BLACK_OPS", "Black Ops", "sans-serif", "blackopsone.ttf"),
    MONOTON("MONOTON", "Monoton", "sans-serif", "monoton.ttf"),
    ABRIL("ABRIL", "Abril Fatface", "serif", "abrilfatface.ttf"),
    ALFA_SLAB("ALFA_SLAB", "Alfa Slab", "serif", "alfaslabone.ttf"),
    SHRIKHAND("SHRIKHAND", "Shrikhand", "serif", "shrikhand.ttf"),
    LOBSTER("LOBSTER", "Lobster", "cursive", "lobster.ttf"),
    PACIFICO("PACIFICO", "Pacifico", "cursive", "pacifico.ttf"),
    MARKER("MARKER", "Permanent Marker", "casual", "permanentmarker.ttf"),
    BRUSH("BRUSH", "Caveat Brush", "cursive", "caveatbrush.ttf"),
    ;

    /** True for fonts that ship in the app (they have one fixed weight). */
    val isBundled: Boolean get() = assetFile != null

    /**
     * Heavy weight where the family supports it (API 28+), bold otherwise. Bundled fonts are
     * already display weight, so they are returned as drawn; if one can't be loaded the
     * system family stands in.
     */
    fun typeface(weight: Int): Typeface {
        assetFile?.let { file -> HookTitleFontAssets.load(file)?.let { return it } }
        val base = Typeface.create(family, Typeface.NORMAL)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val w = if (this == HEAVY_SANS || assetFile != null) weight else weight.coerceAtMost(700)
            Typeface.create(base, w, false)
        } else {
            Typeface.create(base, Typeface.BOLD)
        }
    }

    companion object {
        fun fromKey(key: String?): HookTitleFont =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: HEAVY_SANS
    }
}

/** Loads and caches the bundled title fonts. [init] is called once from the Application. */
object HookTitleFontAssets {
    @Volatile
    private var assets: android.content.res.AssetManager? = null
    private val cache = java.util.concurrent.ConcurrentHashMap<String, Typeface>()
    private val failed = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    fun init(context: android.content.Context) {
        assets = context.applicationContext.assets
    }

    fun load(file: String): Typeface? {
        cache[file]?.let { return it }
        if (file in failed) return null
        val manager = assets ?: return null
        val typeface = runCatching { Typeface.createFromAsset(manager, "fonts/$file") }.getOrNull()
        if (typeface == null) failed += file else cache[file] = typeface
        return typeface
    }
}

/**
 * A complete hook-title colour scheme: front face, 3D side/depth walls, outline and the title's
 * own drop shadow. `null` parts mean "automatic" (derived from the face colour + room lighting).
 */
enum class HookTitleColorScheme(
    val key: String,
    val label: String,
    val faceArgb: Long,
    val sideArgb: Long?,
    val outlineArgb: Long?,
    val shadowArgb: Long?,
) {
    CLASSIC_CREAM("CLASSIC_CREAM", "Classic Cream", HookTitleConfig.DEFAULT_OFF_WHITE_ARGB, null, null, null),
    SILVER_CHROME("SILVER_CHROME", "Silver Chrome", 0xFFE6EBF2L, 0xFF7C8796L, 0xFF1B2029L, 0xFF0B0E14L),
    EXAM_RED("EXAM_RED", "Exam Red", 0xFFF2F2F2L, 0xFFD62828L, 0xFF5C0A0AL, 0xFF2A0505L),
    GOLD_RUSH("GOLD_RUSH", "Gold Rush", 0xFFFFD166L, 0xFFB7791FL, 0xFF3D2604L, 0xFF1F1402L),
    NEON_POP("NEON_POP", "Neon Pop", 0xFF67E8F9L, 0xFFD946EFL, 0xFF1E0B3AL, 0xFF3B0764L),
    CHALKBOARD("CHALKBOARD", "Chalkboard", 0xFFF8FAFCL, 0xFF2F5D50L, 0xFF0F2A22L, 0xFF06140FL),
    MIDNIGHT("MIDNIGHT", "Midnight", 0xFF1E293BL, 0xFF94A3B8L, 0xFFF1F5F9L, 0xFFFFFFFFL),
    SUNSET("SUNSET", "Sunset", 0xFFFFB86BL, 0xFFE4572EL, 0xFF3B1205L, 0xFF2B0A02L),
    PURE_WHITE("PURE_WHITE", "Pure White", 0xFFFFFFFFL, 0xFF9CA3AFL, 0xFF111827L, 0xFF050608L),
    INK_BLACK("INK_BLACK", "Ink Black", 0xFF111111L, 0xFF4B5563L, 0xFFFFFFFFL, 0xFFF3F4F6L),
    HAZARD("HAZARD", "Hazard Yellow", 0xFFFDE047L, 0xFF1F2937L, 0xFF0B0F17L, 0xFF050608L),
    FIRE_TRUCK("FIRE_TRUCK", "Fire Truck", 0xFFEF4444L, 0xFF7F1D1DL, 0xFFFFFFFFL, 0xFF2A0505L),
    OCEAN("OCEAN", "Ocean", 0xFF7DD3FCL, 0xFF0369A1L, 0xFF082F49L, 0xFF04131EL),
    ROYAL_BLUE("ROYAL_BLUE", "Royal Blue", 0xFFFFFFFFL, 0xFF1D4ED8L, 0xFF0B1A4AL, 0xFF050B21L),
    FOREST("FOREST", "Forest", 0xFFBBF7D0L, 0xFF15803DL, 0xFF052E16L, 0xFF021409L),
    LIME_PUNCH("LIME_PUNCH", "Lime Punch", 0xFFBEF264L, 0xFF4D7C0FL, 0xFF1A2E05L, 0xFF0B1402L),
    BUBBLEGUM("BUBBLEGUM", "Bubblegum", 0xFFF9A8D4L, 0xFFDB2777L, 0xFF500724L, 0xFF2A0413L),
    HOT_PINK("HOT_PINK", "Hot Pink", 0xFFFFFFFFL, 0xFFEC4899L, 0xFF500724L, 0xFF2A0413L),
    GRAPE("GRAPE", "Grape", 0xFFE9D5FFL, 0xFF7E22CEL, 0xFF2E1065L, 0xFF14072EL),
    TANGERINE("TANGERINE", "Tangerine", 0xFFFDBA74L, 0xFFEA580CL, 0xFF431407L, 0xFF220A03L),
    MINT_FRESH("MINT_FRESH", "Mint Fresh", 0xFF6EE7B7L, 0xFF0F766EL, 0xFF042F2EL, 0xFF021716L),
    ROSE_GOLD("ROSE_GOLD", "Rose Gold", 0xFFFBCFE8L, 0xFFB76E79L, 0xFF4A2329L, 0xFF241114L),
    COPPER("COPPER", "Copper", 0xFFFDBA8CL, 0xFF9A3412L, 0xFF3B1306L, 0xFF1E0903L),
    ICE("ICE", "Ice", 0xFFE0F2FEL, 0xFF60A5FAL, 0xFF1E3A8AL, 0xFF0B1638L),
    ARCADE("ARCADE", "Arcade", 0xFFFACC15L, 0xFF2563EBL, 0xFF172554L, 0xFF0A1128L),
    RETRO_80S("RETRO_80S", "Retro 80s", 0xFFF472B6L, 0xFF06B6D4L, 0xFF1E1B4BL, 0xFF0E0C24L),
    VINTAGE_PAPER("VINTAGE_PAPER", "Vintage Paper", 0xFFF5E6C8L, 0xFF8B5E34L, 0xFF3B2414L, 0xFF1C110AL),
    COFFEE("COFFEE", "Coffee", 0xFFE7D3B8L, 0xFF6F4E37L, 0xFF2B1D14L, 0xFF140D09L),
    STEEL("STEEL", "Steel", 0xFFCBD5E1L, 0xFF475569L, 0xFF0F172AL, 0xFF070B14L),
    LAVENDER("LAVENDER", "Lavender", 0xFFDDD6FEL, 0xFF8B5CF6L, 0xFF2E1065L, 0xFF14072EL),
    TOXIC("TOXIC", "Toxic", 0xFFA3E635L, 0xFF7C3AEDL, 0xFF1A0B3AL, 0xFF0B0518L),
    BLOOD_ORANGE("BLOOD_ORANGE", "Blood Orange", 0xFFFB923CL, 0xFF991B1BL, 0xFF2A0505L, 0xFF140202L),
    ;

    fun applyTo(current: HookTitleConfig): HookTitleConfig = current.copy(
        textColorArgb = faceArgb,
        sideColorArgb = sideArgb,
        outlineColorArgb = outlineArgb,
        shadowColorArgb = shadowArgb,
    )

    fun matches(config: HookTitleConfig): Boolean =
        config.textColorArgb == faceArgb &&
            config.sideColorArgb == sideArgb &&
            config.outlineColorArgb == outlineArgb &&
            config.shadowColorArgb == shadowArgb

    companion object {
        fun fromKey(key: String?): HookTitleColorScheme? =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) }
    }
}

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

enum class HookTitleLayoutMode(val key: String, val label: String) {
    STANDARD("STANDARD", "Standard"),
    WORD_STACK("WORD_STACK", "Word Stack"),
    ;

    companion object {
        fun fromKey(key: String?): HookTitleLayoutMode =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: STANDARD
    }
}

enum class HookTitleExitTrigger(val key: String, val label: String) {
    FIXED_TIMER("FIXED_TIMER", "Timed"),
    ON_WALK_OUT("ON_WALK_OUT", "Walk-Out"),
    ;

    companion object {
        fun fromKey(key: String?): HookTitleExitTrigger =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: FIXED_TIMER
    }
}

enum class HookTitlePosition(val key: String, val label: String, val ndcAnchorY: Float) {
    TOP("TOP", "Top", 0.66f),
    UPPER("UPPER", "Upper Third", 0.42f),
    CENTER("CENTER", "Center", 0.08f),
    HORIZON("HORIZON", "Snap to Line", 0.0f),
    ;

    companion object {
        fun fromKey(key: String?): HookTitlePosition =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: UPPER
    }
}

enum class HookTitleEntranceTransition(val key: String, val label: String) {
    SOFT_FADE("SOFT_FADE", "Soft Fade"),
    DROP_IN("DROP_IN", "Drop & Land"),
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

enum class HookTitleLookPreset(
    val label: String,
    val subtitle: String,
    val textColorArgb: Long,
    val style: HookTitleStyle,
    val layoutMode: HookTitleLayoutMode,
    val position: HookTitlePosition,
    val durationMs: Long,
    val fontSizeScale: Float,
    val placeBehindPerson: Boolean,
    val castSubjectShadow: Boolean,
    val entranceTransition: HookTitleEntranceTransition,
    val exitTransition: HookTitleExitTransition,
    val dropMotionBlur: Boolean,
    val matchRoomLighting: Boolean,
) {
    BEHIND_WALL_3D(
        label = "Behind Wall 3D",
        subtitle = "3D depth + shadow + drop",
        textColorArgb = HookTitleConfig.DEFAULT_OFF_WHITE_ARGB,
        style = HookTitleStyle.CINEMA_3D,
        layoutMode = HookTitleLayoutMode.STANDARD,
        position = HookTitlePosition.UPPER,
        durationMs = 4_000L,
        fontSizeScale = 2.0f,
        placeBehindPerson = true,
        castSubjectShadow = true,
        entranceTransition = HookTitleEntranceTransition.WALL_SNAP,
        exitTransition = HookTitleExitTransition.UNSTICK_DROP,
        dropMotionBlur = true,
        matchRoomLighting = true,
    ),
    POSTER_STACK(
        label = "Poster Stack",
        subtitle = "Full-width stacked words",
        textColorArgb = 0xFFFFFFFFL,
        style = HookTitleStyle.CINEMA_3D,
        layoutMode = HookTitleLayoutMode.WORD_STACK,
        position = HookTitlePosition.CENTER,
        durationMs = 4_000L,
        fontSizeScale = 1.65f,
        placeBehindPerson = true,
        castSubjectShadow = true,
        entranceTransition = HookTitleEntranceTransition.WORD_POP,
        exitTransition = HookTitleExitTransition.UNSTICK_DROP,
        dropMotionBlur = true,
        matchRoomLighting = true,
    ),
    GIGANTIC_POSTER(
        label = "Gigantic Poster",
        subtitle = "400% bold behind person",
        textColorArgb = 0xFFFFFFFFL,
        style = HookTitleStyle.CINEMA_3D,
        layoutMode = HookTitleLayoutMode.STANDARD,
        position = HookTitlePosition.CENTER,
        durationMs = 4_000L,
        fontSizeScale = 4.0f,
        placeBehindPerson = true,
        castSubjectShadow = true,
        entranceTransition = HookTitleEntranceTransition.WORD_POP,
        exitTransition = HookTitleExitTransition.UNSTICK_DROP,
        dropMotionBlur = true,
        matchRoomLighting = true,
    ),
    CLEAN_EDITORIAL(
        label = "Clean Editorial",
        subtitle = "Crisp subtle 3D fade",
        textColorArgb = HookTitleConfig.DEFAULT_OFF_WHITE_ARGB,
        style = HookTitleStyle.SUBTLE_3D,
        layoutMode = HookTitleLayoutMode.STANDARD,
        position = HookTitlePosition.UPPER,
        durationMs = 3_000L,
        fontSizeScale = 1.30f,
        placeBehindPerson = false,
        castSubjectShadow = true,
        entranceTransition = HookTitleEntranceTransition.SOFT_FADE,
        exitTransition = HookTitleExitTransition.FADE,
        dropMotionBlur = true,
        matchRoomLighting = true,
    ),
    CINEMA_DROP(
        label = "Cinema Drop",
        subtitle = "Warm gold 3D + Peel & Drop",
        textColorArgb = 0xFFFFD166L,
        style = HookTitleStyle.CINEMA_3D,
        layoutMode = HookTitleLayoutMode.STANDARD,
        position = HookTitlePosition.UPPER,
        durationMs = 4_000L,
        fontSizeScale = 1.65f,
        placeBehindPerson = false,
        castSubjectShadow = true,
        entranceTransition = HookTitleEntranceTransition.WALL_SNAP,
        exitTransition = HookTitleExitTransition.UNSTICK_DROP,
        dropMotionBlur = true,
        matchRoomLighting = true,
    ),
    ;

    fun applyTo(current: HookTitleConfig): HookTitleConfig = current.copy(
        textColorArgb = textColorArgb,
        style = style,
        layoutMode = layoutMode,
        position = position,
        durationMs = durationMs,
        fontSizeScale = fontSizeScale.coerceIn(
            HookTitleConfig.MIN_FONT_SIZE_SCALE,
            HookTitleConfig.MAX_FONT_SIZE_SCALE,
        ),
        placeBehindPerson = placeBehindPerson,
        castSubjectShadow = castSubjectShadow,
        entranceTransition = entranceTransition,
        exitTransition = exitTransition,
        dropMotionBlur = dropMotionBlur,
        matchRoomLighting = matchRoomLighting,
    )

    fun matches(config: HookTitleConfig): Boolean =
        config.textColorArgb == textColorArgb &&
            config.style == style &&
            config.layoutMode == layoutMode &&
            config.position == position &&
            config.durationMs == durationMs &&
            abs(config.fontSizeScale - fontSizeScale) < 0.08f &&
            config.placeBehindPerson == placeBehindPerson &&
            config.entranceTransition == entranceTransition &&
            config.exitTransition == exitTransition &&
            config.matchRoomLighting == matchRoomLighting
}

data class HookTitleConfig(
    val enabled: Boolean = false,
    val text: String = "",
    val textColorArgb: Long = DEFAULT_OFF_WHITE_ARGB,
    val style: HookTitleStyle = HookTitleStyle.SUBTLE_3D,
    val layoutMode: HookTitleLayoutMode = HookTitleLayoutMode.STANDARD,
    val position: HookTitlePosition = HookTitlePosition.UPPER,
    val horizonLineYFraction: Float? = null,
    val horizonLineTiltDeg: Float = 0f,
    val horizonPerspectiveYawDeg: Float = 0f,
    val clipBehindHorizonLine: Boolean = false,
    val durationMs: Long = DEFAULT_DURATION_MS,
    val exitTrigger: HookTitleExitTrigger = HookTitleExitTrigger.FIXED_TIMER,
    val walkOutTriggerMs: Long? = null,
    val fontSizeScale: Float = DEFAULT_FONT_SIZE_SCALE,
    val placeBehindPerson: Boolean = false,
    val castSubjectShadow: Boolean = true,
    val entranceTransition: HookTitleEntranceTransition = HookTitleEntranceTransition.SOFT_FADE,
    val exitTransition: HookTitleExitTransition = HookTitleExitTransition.FADE,
    val dropMotionBlur: Boolean = true,
    val matchRoomLighting: Boolean = true,
    val soundFxEnabled: Boolean = true,
    /** 3D side/depth wall colour; null = automatic (derived from the face colour). */
    val sideColorArgb: Long? = null,
    /** Letter outline colour; null = automatic contrast. */
    val outlineColorArgb: Long? = null,
    /** The title's own drop-shadow colour; null = automatic (room shadow floor). */
    val shadowColorArgb: Long? = null,
    val font: HookTitleFont = HookTitleFont.HEAVY_SANS,
    /** How dark the speaker's cast shadow on the letters is (0..1). */
    val castShadowStrength: Float = DEFAULT_CAST_SHADOW_STRENGTH,
    /** How far the cast shadow falls from the speaker (0 = touching, 1 = far wall). */
    val castShadowDistance: Float = DEFAULT_CAST_SHADOW_DISTANCE,
    /** Penumbra softness (0 = crisp sun, 1 = soft overcast). */
    val castShadowSoftness: Float = DEFAULT_CAST_SHADOW_SOFTNESS,
    /** Screen direction the shadow falls toward (0° = right, 90° = down); null = automatic from lighting. */
    val castShadowAngleDeg: Float? = null,
) {
    val trimmedText: String
        get() = text.trim()

    val isActive: Boolean
        get() = enabled && trimmedText.isNotEmpty()

    val resolvedHorizonLineYFraction: Float
        get() = (horizonLineYFraction ?: DEFAULT_HORIZON_Y_FRACTION)
            .coerceIn(MIN_HORIZON_Y_FRACTION, MAX_HORIZON_Y_FRACTION)

    val resolvedHorizonLineTiltDeg: Float
        get() = if (isHorizonAligned) {
            horizonLineTiltDeg.coerceIn(MIN_HORIZON_TILT_DEG, MAX_HORIZON_TILT_DEG)
        } else {
            0f
        }

    val resolvedHorizonPerspectiveYawDeg: Float
        get() = if (isHorizonAligned) {
            horizonPerspectiveYawDeg.coerceIn(MIN_HORIZON_PERSPECTIVE_YAW_DEG, MAX_HORIZON_PERSPECTIVE_YAW_DEG)
        } else {
            0f
        }

    val isHorizonAligned: Boolean
        get() = position == HookTitlePosition.HORIZON

    val shouldClipBehindHorizon: Boolean
        get() = isHorizonAligned && clipBehindHorizonLine

    val usesWalkOutExit: Boolean
        get() = exitTrigger == HookTitleExitTrigger.ON_WALK_OUT

    /**
     * Returns the exact exit onset timestamp (relative to Shot 1 start) when [usesWalkOutExit]
     * is active, or `null` for standard fixed-timer titles.
     *
     * When [clipKeptDurationMs] is supplied, guarantees enough remaining clip time so the full
     * exit animation (Peel & Drop or Soft Fade) completes cleanly before the video cuts out.
     */
    fun resolveExitStartMs(clipKeptDurationMs: Long? = null): Long? {
        if (!usesWalkOutExit) return null
        val exitDur = when (exitTransition) {
            HookTitleExitTransition.FADE -> 450L
            HookTitleExitTransition.UNSTICK_DROP -> HookTitleDropPhysics.exitDurationMs(
                (clipKeptDurationMs ?: MAX_DURATION_MS).coerceAtLeast(MIN_DURATION_MS),
            )
        }
        val endBufferMs = 120L
        val explicit = walkOutTriggerMs
        if (explicit != null) {
            if (clipKeptDurationMs != null && clipKeptDurationMs > 0L) {
                val minStart = minOf(1_000L, (clipKeptDurationMs * 0.35f).toLong().coerceAtLeast(400L))
                val maxStart = (clipKeptDurationMs - exitDur - endBufferMs).coerceAtLeast(minStart)
                return explicit.coerceIn(minStart, maxStart)
            }
            return explicit.coerceIn(1_000L, MAX_WALK_OUT_DURATION_MS - exitDur)
        }
        return if (clipKeptDurationMs != null && clipKeptDurationMs > 0L) {
            WalkOutMath.resolveFallbackTriggerMs(clipKeptDurationMs, exitDur + endBufferMs)
        } else {
            durationMs.coerceIn(MIN_DURATION_MS, MAX_DURATION_MS)
        }
    }

    /**
     * Total visible duration of the hook title (entrance + hold + exit). For fixed timers this
     * is clamped to `1.5s..10s` (and fitted cleanly inside [clipKeptDurationMs] when shorter);
     * for Walk-Out mode it holds until the creator walks out + collapse, finishing cleanly before
     * the clip ends.
     */
    fun resolveEffectiveDurationMs(clipKeptDurationMs: Long? = null): Long {
        val safeClipCap = clipKeptDurationMs
            ?.takeIf { it > 0L }
            ?.let { (it - 80L).coerceAtLeast(minOf(MIN_DURATION_MS, it)) }
        if (!usesWalkOutExit) {
            val base = durationMs.coerceIn(MIN_DURATION_MS, MAX_DURATION_MS)
            return if (safeClipCap != null) base.coerceAtMost(safeClipCap) else base
        }
        val exitStart = resolveExitStartMs(clipKeptDurationMs) ?: durationMs
        val exitDur = when (exitTransition) {
            HookTitleExitTransition.FADE -> 450L
            HookTitleExitTransition.UNSTICK_DROP -> HookTitleDropPhysics.exitDurationMs(
                exitStart.coerceAtLeast(MIN_DURATION_MS),
            )
        }
        val maxAllowed = safeClipCap?.coerceAtMost(MAX_WALK_OUT_DURATION_MS)
            ?: MAX_WALK_OUT_DURATION_MS
        val minAllowed = minOf(MIN_DURATION_MS, maxAllowed)
        return (exitStart + exitDur).coerceIn(minAllowed, maxAllowed)
    }

    companion object {
        /** Warm high-contrast editorial off-white default. */
        const val DEFAULT_OFF_WHITE_ARGB: Long = 0xFFF5F2EBL
        const val DEFAULT_DURATION_MS: Long = 3_000L
        const val MIN_DURATION_MS: Long = 1_500L
        const val MAX_DURATION_MS: Long = 10_000L
        const val MAX_WALK_OUT_DURATION_MS: Long = 60_000L
        const val DEFAULT_FONT_SIZE_SCALE: Float = 1.0f
        const val MIN_FONT_SIZE_SCALE: Float = 0.75f
        const val MAX_FONT_SIZE_SCALE: Float = 4.20f
        const val MAX_CHARS: Int = 64
        const val DEFAULT_HORIZON_Y_FRACTION: Float = 0.56f
        const val MIN_HORIZON_Y_FRACTION: Float = 0.15f
        const val MAX_HORIZON_Y_FRACTION: Float = 0.90f
        const val MIN_HORIZON_TILT_DEG: Float = -15f
        const val MAX_HORIZON_TILT_DEG: Float = 15f
        const val MIN_HORIZON_PERSPECTIVE_YAW_DEG: Float = -42f
        const val MAX_HORIZON_PERSPECTIVE_YAW_DEG: Float = 42f

        val DURATION_PRESETS_MS: List<Long> = listOf(2_000L, 3_000L, 4_000L, 6_000L, 8_000L)

        val SIZE_PRESETS: List<HookTitleSizePreset> = listOf(
            HookTitleSizePreset("Normal", 1.0f),
            HookTitleSizePreset("Big", 1.30f),
            HookTitleSizePreset("Huge", 1.65f),
            HookTitleSizePreset("Chunky", 2.0f),
            HookTitleSizePreset("Massive", 3.0f),
            HookTitleSizePreset("Gigantic", 4.0f),
        )

        const val DEFAULT_CAST_SHADOW_STRENGTH = 0.55f
        const val DEFAULT_CAST_SHADOW_DISTANCE = 0.30f
        const val DEFAULT_CAST_SHADOW_SOFTNESS = 0.45f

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
            HookTitleColorSwatch("Hazard Yellow", 0xFFFDE047L),
            HookTitleColorSwatch("Lime", 0xFFBEF264L),
            HookTitleColorSwatch("Sky", 0xFF7DD3FCL),
            HookTitleColorSwatch("Ice Blue", 0xFFE0F2FEL),
            HookTitleColorSwatch("Royal Blue", 0xFF3B82F6L),
            HookTitleColorSwatch("Lavender", 0xFFDDD6FEL),
            HookTitleColorSwatch("Purple", 0xFFA855F7L),
            HookTitleColorSwatch("Pink", 0xFFF9A8D4L),
            HookTitleColorSwatch("Hot Pink", 0xFFEC4899L),
            HookTitleColorSwatch("Red", 0xFFEF4444L),
            HookTitleColorSwatch("Orange", 0xFFFB923CL),
            HookTitleColorSwatch("Peach", 0xFFFDBA74L),
            HookTitleColorSwatch("Cream Paper", 0xFFF5E6C8L),
            HookTitleColorSwatch("Latte", 0xFFE7D3B8L),
            HookTitleColorSwatch("Green", 0xFF22C55EL),
            HookTitleColorSwatch("Teal", 0xFF14B8A6L),
            HookTitleColorSwatch("Slate", 0xFF64748BL),
            HookTitleColorSwatch("Black", 0xFF000000L),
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

/**
 * Pure-JVM layout planner for **Word Stack** (poster typography) mode where each word gets its
 * own stacked line scaled independently to fill almost the full safe width of the video frame.
 */
data class WordStackGlyphMetrics(
    val widthPx: Float,
    val topPx: Float,
    val bottomPx: Float,
)

data class WordStackLineSpec(
    val text: String,
    val fontSizePx: Float,
    val measuredWidthPx: Float,
    val glyphTopPx: Float,
    val glyphBottomPx: Float,
    val visualHeightPx: Float,
    val lineTopY: Float,
    val baselineY: Float,
)

data class WordStackPlan(
    val lines: List<WordStackLineSpec>,
    val totalWidthPx: Float,
    val totalHeightPx: Float,
    val averageFontSizePx: Float,
)

object WordStackPlanner {
    const val DEFAULT_MAX_LINES = 6
    private const val REFERENCE_FONT_SIZE_PX = 100f

    /**
     * Splits [rawText] into stacked poster lines.
     * - If the user entered manual `\n` line breaks, preserves each non-blank trimmed line so they
     *   can deliberately group short words (e.g., `"3 TIPS\nFOR\nVIDEO"`).
     * - Otherwise places each word on its own stacked line (overflow beyond [maxLines] is joined
     *   onto the final line so no words are ever dropped).
     */
    fun splitIntoLines(
        rawText: String,
        maxLines: Int = DEFAULT_MAX_LINES,
    ): List<String> {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return emptyList()
        val limit = maxLines.coerceAtLeast(1)

        if (trimmed.contains('\n')) {
            val manualLines = trimmed
                .split('\n')
                .map { it.trim().replace(Regex("\\s+"), " ") }
                .filter { it.isNotEmpty() }
            if (manualLines.size <= limit) return manualLines
            val head = manualLines.take(limit - 1)
            val tail = manualLines.drop(limit - 1).joinToString(" ")
            return head + tail
        }

        val words = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.size <= limit) return words
        val head = words.take(limit - 1)
        val tail = words.drop(limit - 1).joinToString(" ")
        return head + tail
    }

    /**
     * Computes exact per-line font sizes and tight visual vertical stacking so every line spans
     * [targetWidthPx] edge-to-edge while preventing 1–2 character words from blowing up vertically
     * and guaranteeing the full stack fits cleanly inside [maxHeightPx].
     */
    fun plan(
        lines: List<String>,
        targetWidthPx: Float,
        maxHeightPx: Float,
        maxSingleLineHeightPx: Float,
        minFontSizePx: Float = 26f,
        gapRatio: Float = 0.14f,
        measureLineAtRef: (text: String, refSizePx: Float) -> WordStackGlyphMetrics,
    ): WordStackPlan {
        if (lines.isEmpty()) {
            return WordStackPlan(emptyList(), 0f, 0f, minFontSizePx)
        }
        val safeTargetW = targetWidthPx.coerceAtLeast(64f)
        val safeMaxH = maxHeightPx.coerceAtLeast(64f)
        val safeSingleMaxH = maxSingleLineHeightPx.coerceAtLeast(36f)
        val safeMinFont = minFontSizePx.coerceAtLeast(14f)

        data class RawLine(
            val text: String,
            val fontSizePx: Float,
            val widthPx: Float,
            val topPx: Float,
            val bottomPx: Float,
            val visualHeightPx: Float,
        )

        val rawLines = lines.map { lineText ->
            val ref = measureLineAtRef(lineText, REFERENCE_FONT_SIZE_PX)
            val refW = ref.widthPx.coerceAtLeast(1f)
            val refVisualH = (ref.bottomPx - ref.topPx).coerceAtLeast(REFERENCE_FONT_SIZE_PX * 0.45f)

            val sizeForWidth = REFERENCE_FONT_SIZE_PX * (safeTargetW / refW)
            val sizeForHeightCap = REFERENCE_FONT_SIZE_PX * (safeSingleMaxH / refVisualH)
            val fontSize = min(sizeForWidth, sizeForHeightCap).coerceAtLeast(safeMinFont)
            val scale = fontSize / REFERENCE_FONT_SIZE_PX

            val scaledTop = ref.topPx * scale
            val scaledBottom = ref.bottomPx * scale
            val scaledVisualH = (scaledBottom - scaledTop).coerceAtLeast(fontSize * 0.45f)
            RawLine(
                text = lineText,
                fontSizePx = fontSize,
                widthPx = refW * scale,
                topPx = scaledTop,
                bottomPx = scaledBottom,
                visualHeightPx = scaledVisualH,
            )
        }

        val avgVisualH = rawLines.map { it.visualHeightPx }.average().toFloat().coerceAtLeast(24f)
        val rawGap = (avgVisualH * gapRatio).coerceIn(5f, 32f)
        val rawTotalH = rawLines.sumOf { it.visualHeightPx.toDouble() }.toFloat() +
            rawGap * (rawLines.size - 1).coerceAtLeast(0)

        // Uniformly shrink the entire stack if tall so relative word widths stay flush & balanced
        val budgetScale = if (rawTotalH > safeMaxH && rawTotalH > 1f) {
            safeMaxH / rawTotalH
        } else {
            1f
        }
        val finalGap = rawGap * budgetScale

        var cursorY = 0f
        val specs = ArrayList<WordStackLineSpec>(rawLines.size)
        var maxW = 0f
        var fontSum = 0f
        for (idx in rawLines.indices) {
            val rl = rawLines[idx]
            val fSize = (rl.fontSizePx * budgetScale).coerceAtLeast(16f)
            val w = rl.widthPx * budgetScale
            val top = rl.topPx * budgetScale
            val bottom = rl.bottomPx * budgetScale
            val visH = rl.visualHeightPx * budgetScale
            val baselineY = cursorY - top
            specs += WordStackLineSpec(
                text = rl.text,
                fontSizePx = fSize,
                measuredWidthPx = w,
                glyphTopPx = top,
                glyphBottomPx = bottom,
                visualHeightPx = visH,
                lineTopY = cursorY,
                baselineY = baselineY,
            )
            if (w > maxW) maxW = w
            fontSum += fSize
            cursorY += visH
            if (idx < rawLines.lastIndex) {
                cursorY += finalGap
            }
        }

        return WordStackPlan(
            lines = specs,
            totalWidthPx = maxW,
            totalHeightPx = cursorY.coerceAtLeast(24f),
            averageFontSizePx = (fontSum / specs.size.coerceAtLeast(1)).coerceAtLeast(16f),
        )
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
 * - [HookTitleEntranceTransition.DROP_IN]: solid 3D letters drop from above the frame under
 *   gravity (bottom line landing first so stacked words pile cleanly onto a ledge/horizon) and
 *   settle with a weighty impact bounce.
 * - [HookTitleEntranceTransition.WALL_SNAP]: letters swing onto the wall magnetically one-by-one
 *   with a subtle damped physical settle.
 * - [HookTitleEntranceTransition.WORD_POP]: whole words punch onto the room wall in reading order
 *   with crisp 3D depth settle.
 */
object HookTitleEntrancePhysics {
    private const val DROP_IMPACT_PHASE = 0.64f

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
            HookTitleEntranceTransition.DROP_IN -> 920L
            HookTitleEntranceTransition.WALL_SNAP -> 680L
            HookTitleEntranceTransition.WORD_POP -> 760L
        }
        return raw.coerceAtMost((clamped * 0.48f).roundToInt().toLong().coerceAtLeast(320L))
    }

    fun evaluateGlyph(
        timing: GlyphDropTiming,
        wordIndex: Int,
        wordCount: Int,
        entranceProgress: Float,
        transition: HookTitleEntranceTransition,
        startYNorm: Float = 0.35f,
        lineIndex: Int = 0,
        lineCount: Int = 1,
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
            HookTitleEntranceTransition.DROP_IN -> {
                // Bottom-to-top line cascade so lower lines land on the floor/horizon first,
                // then upper lines drop cleanly on top, with organic per-letter variation.
                val safeLines = lineCount.coerceAtLeast(1)
                val bottomRank = (safeLines - 1 - lineIndex.coerceIn(0, safeLines - 1))
                val lineStagger = if (safeLines > 1) {
                    (bottomRank.toFloat() / (safeLines - 1).toFloat()) * 0.24f
                } else {
                    0f
                }
                val letterStagger = (timing.startFraction * 0.36f).coerceIn(0f, 0.16f)
                val startFrac = (lineStagger + letterStagger).coerceIn(0f, 0.40f)
                val span = (1f - startFrac).coerceIn(0.48f, 0.72f)
                if (clamped <= startFrac) {
                    return hiddenEntrancePose()
                }
                val u = ((clamped - startFrac) / span).coerceIn(0f, 1f)
                val dropStartOffsetY = -(startYNorm.coerceIn(0.08f, 0.92f) + 0.24f)

                val offsetY: Float
                val pitchX: Float
                val yawY: Float
                val rollZ: Float
                val shadowSep: Float
                val alpha: Float

                if (u <= DROP_IMPACT_PHASE) {
                    // Phase 1: gravity-accelerated free-fall straight into the resting line
                    val f = (u / DROP_IMPACT_PHASE).coerceIn(0f, 1f)
                    val invQuad = 1f - f * f
                    offsetY = dropStartOffsetY * invQuad
                    pitchX = -22f * invQuad
                    yawY = timing.yawDir * 7f * (1f - f)
                    rollZ = timing.cornerSign * 8f * (1f - f)
                    shadowSep = 1.55f * (1f - f)
                    alpha = (f / 0.12f).coerceIn(0f, 1f)
                } else {
                    // Phase 2: weighty impact rebound strictly >= resting floor (offsetY <= 0)
                    // so letters never clip beneath a Horizon / Wall line when they land!
                    val b = ((u - DROP_IMPACT_PHASE) / (1f - DROP_IMPACT_PHASE)).coerceIn(0f, 1f)
                    val bounceUp = if (b < 0.62f) {
                        val phase1 = b / 0.62f
                        -0.028f * sin(phase1 * PI).toFloat()
                    } else {
                        val phase2 = (b - 0.62f) / 0.38f
                        -0.007f * sin(phase2 * PI).toFloat()
                    }
                    val damp = (1f - b).pow(1.6f)
                    val rock = sin(b * PI * 2.0).toFloat() * damp
                    offsetY = bounceUp
                    pitchX = 11f * rock
                    yawY = 0f
                    rollZ = -timing.cornerSign * 3.5f * rock
                    shadowSep = (abs(bounceUp) * 14f).coerceIn(0f, 0.45f)
                    alpha = 1f
                }

                val tiltFrac = (abs(pitchX) / 48f).coerceIn(0f, 1f)
                GlyphEntrancePose(
                    visible = (startYNorm + offsetY) > -0.26f,
                    landed = u >= 0.995f,
                    alpha = alpha,
                    scale = 1f,
                    offsetXNorm = 0f,
                    offsetYNorm = offsetY,
                    pitchXDeg = pitchX,
                    yawYDeg = yawY,
                    rollZDeg = rollZ,
                    shadowSeparation = shadowSep,
                    frontDarken = tiltFrac * 0.14f,
                    topLightBoost = tiltFrac * 0.32f,
                )
            }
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
        explicitExitStartMs: Long? = null,
        maxDurationMs: Long = HookTitleConfig.MAX_DURATION_MS,
    ): HookTitleFrameState {
        val safeMaxDuration = maxDurationMs.coerceAtLeast(HookTitleConfig.MAX_DURATION_MS)
        val clampedDuration = if (explicitExitStartMs != null) {
            val exitDur = when (exitTransition) {
                HookTitleExitTransition.FADE -> EXIT_DURATION_MS
                HookTitleExitTransition.UNSTICK_DROP -> HookTitleDropPhysics.exitDurationMs(
                    explicitExitStartMs.coerceAtLeast(HookTitleConfig.MIN_DURATION_MS),
                )
            }
            val naturalEnd = (explicitExitStartMs.coerceAtLeast(400L) + exitDur)
                .coerceIn(HookTitleConfig.MIN_DURATION_MS, safeMaxDuration)
            // Never overshoot caller-supplied durationMs when it already leaves room for the exit
            if (durationMs >= explicitExitStartMs + 250L) {
                naturalEnd.coerceAtMost(durationMs.coerceIn(HookTitleConfig.MIN_DURATION_MS, safeMaxDuration))
            } else {
                naturalEnd
            }
        } else {
            durationMs.coerceIn(HookTitleConfig.MIN_DURATION_MS, safeMaxDuration)
        }
        val elapsed = presentationTimeMs - startTimeMs
        if (elapsed < 0L || elapsed > clampedDuration) {
            return HookTitleFrameState.HIDDEN
        }

        val enterEnd = HookTitleEntrancePhysics.entranceDurationMs(
            clampedDuration.coerceAtMost(HookTitleConfig.MAX_DURATION_MS),
            entranceTransition,
        )
        val exitDuration = when (exitTransition) {
            HookTitleExitTransition.FADE -> EXIT_DURATION_MS
            HookTitleExitTransition.UNSTICK_DROP -> HookTitleDropPhysics.exitDurationMs(
                clampedDuration.coerceAtMost(HookTitleConfig.MAX_DURATION_MS),
            )
        }
        val exitStart = explicitExitStartMs?.coerceIn(enterEnd, clampedDuration)
            ?: (clampedDuration - exitDuration).coerceAtLeast(enterEnd)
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
                    HookTitleEntranceTransition.DROP_IN,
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
    private val liveMaskHolder: LiveSubjectMaskHolder? = null,
    private val roomLighting: RoomLightingProfile? = null,
    private val clipKeptDurationMs: Long? = null,
) : BitmapOverlay() {

    private val activeRoomLighting: RoomLightingProfile?
        get() = if (config.matchRoomLighting) roomLighting else null

    private val activeSubjectShadowConfig: SubjectMaskMath.SubjectCastShadowConfig? by lazy {
        if (config.placeBehindPerson && config.castSubjectShadow) {
            SubjectMaskMath.SubjectCastShadowConfig.forTitle(config, activeRoomLighting)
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
    private var lastMaskCacheKey: Long = Long.MIN_VALUE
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

    private val resolvedEffectiveDurationMs: Long = config.resolveEffectiveDurationMs(clipKeptDurationMs)
    private val resolvedExitStartMs: Long? = config.resolveExitStartMs(clipKeptDurationMs)
    private val resolvedMaxDurationMs: Long = if (config.usesWalkOutExit) {
        HookTitleConfig.MAX_WALK_OUT_DURATION_MS
    } else {
        HookTitleConfig.MAX_DURATION_MS
    }

    private fun evaluateAt(timeMs: Long): HookTitleFrameState = HookTitleAnimator.evaluate(
        presentationTimeMs = timeMs,
        startTimeMs = startTimeMs,
        durationMs = resolvedEffectiveDurationMs,
        exitTransition = config.exitTransition,
        entranceTransition = config.entranceTransition,
        explicitExitStartMs = resolvedExitStartMs,
        maxDurationMs = resolvedMaxDurationMs,
    )

    private fun resolveMaskForFrame(
        presentationTimeUs: Long,
        elapsedMs: Long,
    ): Pair<Long, SubjectMaskFrame?> {
        val live = liveMaskHolder
        if (live != null) {
            return presentationTimeUs to live.get(presentationTimeUs)
        }
        val seq = subjectMasks
        if (seq != null && !seq.isEmpty) {
            val idx = seq.frameIndexAt(elapsedMs)
            return idx.toLong() to seq.frames.getOrNull(idx)
        }
        return Long.MIN_VALUE to null
    }

    private var statFrames = 0
    private var statMs = 0L
    private var statMaxMs = 0L

    override fun getBitmap(presentationTimeUs: Long): Bitmap {
        val t0 = android.os.SystemClock.elapsedRealtime()
        try {
            return getBitmapUntimed(presentationTimeUs)
        } finally {
            val ms = android.os.SystemClock.elapsedRealtime() - t0
            statFrames++
            statMs += ms
            if (ms > statMaxMs) statMaxMs = ms
            if (statFrames == 30) {
                android.util.Log.i("HookTitleOverlay", "title overlay avg=${statMs / 30}ms max=${statMaxMs}ms per frame")
                statFrames = 0; statMs = 0; statMaxMs = 0
            }
        }
    }

    private fun getBitmapUntimed(presentationTimeUs: Long): Bitmap {
        if (!config.isActive) return ensureEmptyBitmap()
        val timeMs = presentationTimeUs / 1_000L
        val frame = evaluateAt(timeMs)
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

            if (config.placeBehindPerson) {
                val elapsedMs = (timeMs - startTimeMs).coerceAtLeast(0L)
                val (_, maskFrame) = resolveMaskForFrame(presentationTimeUs, elapsedMs)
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
        val hasMaskSource = liveMaskHolder != null || (subjectMasks != null && !subjectMasks.isEmpty)
        if (!config.placeBehindPerson || !hasMaskSource) {
            return baseBitmap
        }

        val elapsedMs = (timeMs - startTimeMs).coerceAtLeast(0L)
        val (maskCacheKey, maskFrame) = resolveMaskForFrame(presentationTimeUs, elapsedMs)
        if (maskFrame == null) return baseBitmap

        // Reuse the previous masked buffer when multiple video frames share the same mask key
        val cached = lastActiveMaskedBitmap
        if (maskCacheKey == lastMaskCacheKey && cached != null && !cached.isRecycled) {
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

        val anchorY = resolveSafeAnchorY(frame, bmpH, bmpW)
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
        lastMaskCacheKey = maskCacheKey
        lastActiveMaskedBitmap = targetBitmap
        return targetBitmap
    }

    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
        if (!config.isActive) return hiddenSettings
        val timeMs = presentationTimeUs / 1_000L
        val frame = evaluateAt(timeMs)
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
        val anchorY = resolveSafeAnchorY(frame, baseBitmap.height, baseBitmap.width)
        return StaticOverlaySettings.Builder()
            .setBackgroundFrameAnchor(0f, anchorY)
            .setOverlayFrameAnchor(0f, 0f)
            .setScale(frame.scale, frame.scale)
            .setAlphaScale(frame.alpha)
            .build()
    }

    private fun resolveSafeAnchorY(
        frame: HookTitleFrameState,
        overlayHeightPx: Int,
        overlayWidthPx: Int = 0,
    ): Float =
        HookTitleRenderer.resolveSafeAnchorY(
            config = config,
            overlayHeightPx = overlayHeightPx,
            frameHeightPx = frameHeight,
            scale = frame.scale,
            anchorYOffset = frame.anchorYOffset,
            overlayWidthPx = overlayWidthPx,
        )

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
internal data class HookTitleLayoutMetrics(
    val textSizePx: Float,
    val cinemaExtrusionPx: Float,
    val subtleExtrusionPx: Int,
    val padH: Int,
    val padV: Int,
    val maxTextWidthPx: Int,
    val lineSpacingMultiplier: Float,
    val isChunkySize: Boolean,
    val typeface: Typeface,
    val measurePaint: TextPaint,
)

data class PerspectiveTrapezoidGuide(
    val bottomLeftX: Float,
    val bottomLeftY: Float,
    val bottomRightX: Float,
    val bottomRightY: Float,
    val topLeftX: Float,
    val topLeftY: Float,
    val topRightX: Float,
    val topRightY: Float,
)

/**
 * Pure-JVM perspective projection math for anchoring 3D titles onto a horizontal surface that
 * recedes away from the camera.
 *
 * Sign convention:
 * - `yawDeg == 0f`: flat / parallel to camera
 * - `yawDeg > 0f`: right side recedes deeper into the room (left letters larger, right letters smaller)
 * - `yawDeg < 0f`: left side recedes deeper into the room (right letters larger, left letters smaller)
 *
 * Because the perspective pivot sits directly on `y == horizonY`, every point along the baseline
 * remains strictly collinear on the surface line after perspective projection while letter height
 * foreshortens realistically in `1/z`.
 */
object HorizonPerspectiveMath {
    /**
     * Smartphone wide-lens (~26mm equiv.) perspective focal distance in pixels so receding
     * tables, counters, and walls exhibit authentic foreshortening in both 9:16 and 16:9.
     */
    fun resolveFocalPx(frameWidth: Int, frameHeight: Int): Float =
        maxOf(
            minOf(frameWidth, frameHeight).coerceAtLeast(320).toFloat() * 1.35f,
            maxOf(frameWidth, frameHeight).coerceAtLeast(320).toFloat() * 0.76f,
        )

    /**
     * Exact perspective vertical/horizontal scale factor at horizontal offset [xOffsetPx] from the
     * baseline center (`xOffsetPx < 0` is left, `xOffsetPx > 0` is right).
     */
    fun scaleAtOffsetX(
        xOffsetPx: Float,
        yawDeg: Float,
        focalPx: Float,
    ): Float {
        if (abs(yawDeg) < 0.05f || focalPx <= 1f) return 1f
        val rad = Math.toRadians(yawDeg.toDouble())
        val zDepth = (xOffsetPx * sin(rad)).toFloat()
        val denom = (focalPx + zDepth).coerceAtLeast(focalPx * 0.42f)
        return (focalPx / denom).coerceIn(0.45f, 1.85f)
    }

    /** Scale multiplier at the enlarged near edge of a title of width [spanWidthPx]. */
    fun nearSideScale(
        spanWidthPx: Float,
        yawDeg: Float,
        focalPx: Float,
    ): Float {
        if (abs(yawDeg) < 0.05f || spanWidthPx <= 1f) return 1f
        val nearOffset = if (yawDeg > 0f) -spanWidthPx * 0.5f else spanWidthPx * 0.5f
        return scaleAtOffsetX(nearOffset, yawDeg, focalPx).coerceAtLeast(1f)
    }

    /** Ratio of near-edge letter height to far-edge letter height (`>= 1f`). */
    fun nearToFarRatio(
        spanWidthPx: Float,
        yawDeg: Float,
        focalPx: Float,
    ): Float {
        if (abs(yawDeg) < 0.05f || spanWidthPx <= 1f) return 1f
        val leftScale = scaleAtOffsetX(-spanWidthPx * 0.5f, yawDeg, focalPx)
        val rightScale = scaleAtOffsetX(spanWidthPx * 0.5f, yawDeg, focalPx)
        val hi = maxOf(leftScale, rightScale)
        val lo = minOf(leftScale, rightScale).coerceAtLeast(0.01f)
        return hi / lo
    }

    /**
     * Projects a subtle visual trapezoid guide directly above the aligned surface line in preview
     * pixel coordinates so creators can match receding walls/tables at a glance.
     */
    fun projectTrapezoidGuide(
        leftX: Float,
        leftY: Float,
        rightX: Float,
        rightY: Float,
        baseGuideHeightPx: Float,
        yawDeg: Float,
        focalPx: Float,
    ): PerspectiveTrapezoidGuide {
        val dx = rightX - leftX
        val dy = rightY - leftY
        val span = hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
        // Outward unit normal pointing upward from the surface line (screen Y grows downward)
        val upNx = dy / span
        val upNy = -dx / span
        val leftH = baseGuideHeightPx * scaleAtOffsetX(-span * 0.5f, yawDeg, focalPx)
        val rightH = baseGuideHeightPx * scaleAtOffsetX(span * 0.5f, yawDeg, focalPx)
        return PerspectiveTrapezoidGuide(
            bottomLeftX = leftX,
            bottomLeftY = leftY,
            bottomRightX = rightX,
            bottomRightY = rightY,
            topLeftX = leftX + upNx * leftH,
            topLeftY = leftY + upNy * leftH,
            topRightX = rightX + upNx * rightH,
            topRightY = rightY + upNy * rightH,
        )
    }

    /**
     * Builds an Android [Matrix] applying true 3D Y-axis receding perspective around
     * `(pivotX, horizonY)` matching [scaleAtOffsetX] pixel-for-pixel.
     */
    fun buildPlanePerspectiveMatrix(
        yawDeg: Float,
        pivotX: Float,
        horizonY: Float,
        focalPx: Float,
        outMatrix: Matrix = Matrix(),
    ): Matrix {
        outMatrix.reset()
        if (abs(yawDeg) < 0.05f) return outMatrix
        val cam = Camera()
        cam.save()
        // Android Camera units are 1/72 px; negative Z places the viewer in front of the plane.
        // Passing `-yawDeg` makes positive yaw push the right side (`+X`) into `+Z` (further/smaller).
        cam.setLocation(0f, 0f, -(focalPx.coerceAtLeast(320f) / 72f))
        cam.rotateY(-yawDeg)
        cam.getMatrix(outMatrix)
        cam.restore()
        outMatrix.preTranslate(-pivotX, -horizonY)
        outMatrix.postTranslate(pivotX, horizonY)
        return outMatrix
    }
}

object HookTitleRenderer {
    /**
     * Predictable bottom margin inside a Horizon-aligned bitmap reserved for grounded tabletop
     * contact shadows (and downward clearance when tilted or receding) so both static and
     * volumetric pipelines agree to the exact pixel on the baseline position.
     */
    fun horizonBottomInsetPx(
        overlayHeightPx: Int,
        config: HookTitleConfig? = null,
        overlayWidthPx: Int = 0,
    ): Float {
        val baseInset = (overlayHeightPx * 0.165f).coerceIn(18f, 82f)
        val tiltDeg = config?.resolvedHorizonLineTiltDeg ?: 0f
        val yawDeg = config?.resolvedHorizonPerspectiveYawDeg ?: 0f
        if ((abs(tiltDeg) < 0.05f && abs(yawDeg) < 0.05f) || overlayWidthPx <= 0) return baseInset
        val tiltRad = Math.toRadians(abs(tiltDeg).toDouble())
        val tiltExtra = (overlayWidthPx * 0.5f * sin(tiltRad)).toFloat()
        val yawScaleExtra = if (abs(yawDeg) >= 0.05f) {
            val focal = maxOf(overlayWidthPx, overlayHeightPx).coerceAtLeast(320) * 1.45f
            val nearScale = HorizonPerspectiveMath.nearSideScale(overlayWidthPx.toFloat(), yawDeg, focal)
            baseInset * (nearScale - 1f).coerceAtLeast(0f)
        } else {
            0f
        }
        return (baseInset + tiltExtra + yawScaleExtra).coerceAtMost(overlayHeightPx * 0.45f)
    }

    fun resolveSafeAnchorY(
        position: HookTitlePosition,
        overlayHeightPx: Int,
        frameHeightPx: Int,
        scale: Float = 1f,
        anchorYOffset: Float = 0f,
    ): Float {
        val safeFrameH = frameHeightPx.coerceAtLeast(1).toFloat()
        val halfNdcHeight = (overlayHeightPx * scale) / safeFrameH
        val maxSafeAnchorY = (0.98f - halfNdcHeight).coerceAtLeast(0f)
        val minSafeAnchorY = (-0.98f + halfNdcHeight).coerceAtMost(0f)
        return (position.ndcAnchorY + anchorYOffset).coerceIn(minSafeAnchorY, maxSafeAnchorY)
    }

    fun resolveSafeAnchorY(
        config: HookTitleConfig,
        overlayHeightPx: Int,
        frameHeightPx: Int,
        scale: Float = 1f,
        anchorYOffset: Float = 0f,
        overlayWidthPx: Int = 0,
    ): Float {
        if (!config.isHorizonAligned) {
            return resolveSafeAnchorY(
                position = config.position,
                overlayHeightPx = overlayHeightPx,
                frameHeightPx = frameHeightPx,
                scale = scale,
                anchorYOffset = anchorYOffset,
            )
        }
        val safeFrameH = frameHeightPx.coerceAtLeast(1).toFloat()
        val bottomInset = horizonBottomInsetPx(overlayHeightPx, config, overlayWidthPx)
        val horizonY = config.resolvedHorizonLineYFraction * safeFrameH
        val centerY = horizonY - (overlayHeightPx * 0.5f - bottomInset) * scale
        val rawNdcY = 1f - 2f * (centerY / safeFrameH)
        val halfNdcHeight = (overlayHeightPx * scale) / safeFrameH
        val maxSafeAnchorY = (0.98f - halfNdcHeight).coerceAtLeast(0f)
        val minSafeAnchorY = (-0.98f + halfNdcHeight).coerceAtMost(0f)
        return (rawNdcY + anchorYOffset).coerceIn(minSafeAnchorY, maxSafeAnchorY)
    }

    /**
     * Computes realistic camera pitch angle for 3D letters. When resting ON a horizontal surface
     * below eye level (`HORIZON` with `clipBehindHorizonLine == false` and `y >= 0.46`), gently
     * tilts pitch negative so the top rim catches room light and the back 3D slab recedes back
     * onto the tabletop instead of poking downward off the front edge.
     */
    internal fun resolveSurfaceAwareBasePitchDeg(config: HookTitleConfig): Float {
        val defaultPitch = when (config.style) {
            HookTitleStyle.CINEMA_3D -> 4.2f
            HookTitleStyle.SUBTLE_3D -> 4.0f
            HookTitleStyle.FLAT_BOLD, HookTitleStyle.CINEMATIC_PILL -> 0f
        }
        if (defaultPitch == 0f || !config.isHorizonAligned || config.clipBehindHorizonLine) {
            return defaultPitch
        }
        val yFrac = config.resolvedHorizonLineYFraction
        val t = ((yFrac - 0.34f) / 0.28f).coerceIn(0f, 1f)
        val lowSurfacePitch = if (config.style == HookTitleStyle.CINEMA_3D) -5.2f else -4.6f
        return defaultPitch + (lowSurfacePitch - defaultPitch) * t
    }

    internal fun buildWordStackPlan(
        config: HookTitleConfig,
        displayText: String,
        frameWidth: Int,
        frameHeight: Int,
        baseMetrics: HookTitleLayoutMetrics,
    ): WordStackPlan {
        val lines = WordStackPlanner.splitIntoLines(displayText)
        val isCinema3D = config.style == HookTitleStyle.CINEMA_3D
        val minDim = minOf(frameWidth, frameHeight).toFloat()
        // Keep ~90% of safe frame width for dramatic edge-to-edge poster stacks
        val targetWidthFraction = when {
            isCinema3D -> 0.84f
            config.style == HookTitleStyle.CINEMATIC_PILL -> 0.80f
            else -> 0.90f
        }
        val sizeBoost = (config.fontSizeScale / HookTitleConfig.DEFAULT_FONT_SIZE_SCALE)
            .coerceIn(0.75f, 1.45f)
        val targetWidthPx = (frameWidth * targetWidthFraction).coerceAtLeast(220f)
        val maxHeightBudgetFrac = when {
            config.isHorizonAligned -> (config.resolvedHorizonLineYFraction - 0.08f).coerceIn(0.28f, 0.74f)
            else -> (0.58f + (sizeBoost - 1f) * 0.24f).coerceIn(0.50f, 0.78f)
        }
        val maxHeightPx = (frameHeight * maxHeightBudgetFrac).coerceAtLeast(140f)
        // Prevent 1-2 character words ("A", "I", "TO") from becoming comically taller than the frame
        val maxSingleLineHeightPx = minOf(
            frameHeight * 0.30f,
            minDim * (0.38f + (sizeBoost - 1f) * 0.16f).coerceIn(0.32f, 0.52f),
        )
        val probePaint = TextPaint(baseMetrics.measurePaint)
        val bounds = Rect()
        return WordStackPlanner.plan(
            lines = lines,
            targetWidthPx = targetWidthPx,
            maxHeightPx = maxHeightPx,
            maxSingleLineHeightPx = maxSingleLineHeightPx,
            minFontSizePx = 28f,
            gapRatio = if (isCinema3D) 0.16f else 0.13f,
        ) { lineText, refSizePx ->
            probePaint.textSize = refSizePx
            val advW = probePaint.measureText(lineText)
            probePaint.getTextBounds(lineText, 0, lineText.length, bounds)
            val width = maxOf(advW, bounds.width().toFloat()).coerceAtLeast(1f)
            val top = if (!bounds.isEmpty) bounds.top.toFloat() else -refSizePx * 0.76f
            val bottom = if (!bounds.isEmpty) bounds.bottom.toFloat() else refSizePx * 0.08f
            WordStackGlyphMetrics(widthPx = width, topPx = top, bottomPx = bottom)
        }
    }

    internal fun drawHorizonContactShadow(
        canvas: Canvas,
        leftX: Float,
        rightX: Float,
        horizonY: Float,
        thicknessPx: Float,
        alphaFactor: Float,
        lighting: RoomLightingProfile?,
    ) {
        val clampedAlpha = alphaFactor.coerceIn(0f, 1f)
        if (clampedAlpha <= 0.02f || rightX <= leftX + 4f) return
        val shadowBase = lighting?.surfaceShadowTintArgb ?: lighting?.shadowFloorArgb ?: Color.BLACK
        val sr = Color.red(shadowBase)
        val sg = Color.green(shadowBase)
        val sb = Color.blue(shadowBase)
        val spanW = (rightX - leftX).coerceAtLeast(12f)
        val centerX = (leftX + rightX) * 0.5f
        val lightShiftX = if (lighting != null) {
            -lighting.keyLightX * thicknessPx * 0.70f * lighting.keyLightStrength
        } else {
            thicknessPx * 0.16f
        }

        // Layer 1: Soft ambient tabletop occlusion bed bridging between individual letter shadows
        val castRadiusX = (spanW * 0.54f).coerceAtLeast(10f)
        val castRadiusY = (thicknessPx * 1.15f).coerceIn(5f, 34f)
        val castCenterY = horizonY + castRadiusY * 0.36f
        val castAlpha = (82f * clampedAlpha).roundToInt().coerceIn(0, 108)
        canvas.save()
        canvas.translate(centerX + lightShiftX, castCenterY)
        canvas.scale(1f, (castRadiusY / castRadiusX).coerceIn(0.03f, 1f))
        val castPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                0f,
                0f,
                castRadiusX,
                intArrayOf(
                    Color.argb(castAlpha, sr, sg, sb),
                    Color.argb((castAlpha * 0.44f).roundToInt(), sr, sg, sb),
                    Color.TRANSPARENT,
                ),
                floatArrayOf(0f, 0.54f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawCircle(0f, 0f, castRadiusX, castPaint)
        canvas.restore()

        // Layer 2: Crisp dark contact seam directly where the letter bases touch the surface
        val aoRadiusX = (spanW * 0.50f).coerceAtLeast(8f)
        val aoRadiusY = (thicknessPx * 0.34f).coerceIn(2.2f, 11f)
        val aoAlpha = (148f * clampedAlpha).roundToInt().coerceIn(0, 175)
        canvas.save()
        canvas.translate(centerX + lightShiftX * 0.20f, horizonY + aoRadiusY * 0.14f)
        canvas.scale(1f, (aoRadiusY / aoRadiusX).coerceIn(0.02f, 1f))
        val aoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                0f,
                0f,
                aoRadiusX,
                intArrayOf(
                    Color.argb(aoAlpha, sr, sg, sb),
                    Color.argb((aoAlpha * 0.50f).roundToInt(), sr, sg, sb),
                    Color.TRANSPARENT,
                ),
                floatArrayOf(0f, 0.62f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawCircle(0f, 0f, aoRadiusX, aoPaint)
        canvas.restore()
    }

    /**
     * Projects actual letter silhouettes flat onto the horizontal surface plane below [horizonY]
     * in two progressive penumbra passes (tight dark umbra near feet + softer stretched penumbra
     * skewed opposite [RoomLightingProfile.keyLightX]), masked with a smooth distance falloff so
     * letters cast real character-shaped shadows across tables, counters, and ledges.
     */
    internal fun drawProjectedSurfaceGlyphShadow(
        canvas: Canvas,
        horizonY: Float,
        letterHeightPx: Float,
        alphaFactor: Float,
        lighting: RoomLightingProfile?,
        drawSilhouettes: (Canvas, Paint) -> Unit,
    ) {
        val clampedAlpha = alphaFactor.coerceIn(0f, 1f)
        if (clampedAlpha <= 0.02f || letterHeightPx <= 8f) return
        val shadowBase = lighting?.surfaceShadowTintArgb ?: lighting?.shadowFloorArgb ?: Color.BLACK
        val sr = Color.red(shadowBase)
        val sg = Color.green(shadowBase)
        val sb = Color.blue(shadowBase)

        val skewX = if (lighting != null) {
            (-lighting.keyLightX * 0.58f * lighting.keyLightStrength).coerceIn(-0.62f, 0.62f)
        } else {
            0.18f
        }
        val maxCastDepth = (letterHeightPx * 0.42f).coerceIn(14f, 140f)
        val layerBounds = RectF(
            -canvas.width.toFloat() * 0.25f,
            horizonY - 6f,
            canvas.width.toFloat() * 1.25f,
            horizonY + maxCastDepth + 24f,
        )

        val layerSave = canvas.saveLayer(layerBounds, null)
        try {
            // Pass 1 (Penumbra): Longer, softer stretched cast shadow across the tabletop
            val penumbraBlur = (letterHeightPx * 0.14f).coerceIn(4f, 22f)
            val penumbraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.argb((84f * clampedAlpha).roundToInt().coerceIn(0, 115), sr, sg, sb)
                maskFilter = BlurMaskFilter(penumbraBlur, BlurMaskFilter.Blur.NORMAL)
            }
            canvas.save()
            canvas.translate(0f, horizonY)
            canvas.skew(skewX, 0f)
            canvas.scale(1f, -0.36f)
            canvas.translate(0f, -horizonY)
            drawSilhouettes(canvas, penumbraPaint)
            canvas.restore()

            // Pass 2 (Umbra): Tight, crisper dark shadow immediately next to each letter's feet
            val umbraBlur = (letterHeightPx * 0.045f).coerceIn(1.5f, 8f)
            val umbraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.argb((148f * clampedAlpha).roundToInt().coerceIn(0, 178), sr, sg, sb)
                maskFilter = BlurMaskFilter(umbraBlur, BlurMaskFilter.Blur.NORMAL)
            }
            canvas.save()
            canvas.translate(0f, horizonY)
            canvas.skew(skewX * 0.65f, 0f)
            canvas.scale(1f, -0.17f)
            canvas.translate(0f, -horizonY)
            drawSilhouettes(canvas, umbraPaint)
            canvas.restore()

            // Natural distance fade-out mask from horizonY (solid) -> horizonY + maxCastDepth (0)
            val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
                shader = LinearGradient(
                    0f,
                    horizonY - 2f,
                    0f,
                    horizonY + maxCastDepth,
                    intArrayOf(
                        Color.argb(255, 0, 0, 0),
                        Color.argb(175, 0, 0, 0),
                        Color.argb(45, 0, 0, 0),
                        Color.TRANSPARENT,
                    ),
                    floatArrayOf(0f, 0.30f, 0.72f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(layerBounds, maskPaint)
        } finally {
            canvas.restoreToCount(layerSave)
        }
    }

    /**
     * Measures exact bottom-22% foot contact spans for every non-whitespace character on a
     * static bottom line and draws tight per-letter ambient occlusion footprints directly onto
     * [horizonY] (matching the volumetric drop pipeline pixel-for-pixel).
     */
    internal fun drawStaticBottomLineFootprints(
        canvas: Canvas,
        lineText: String,
        lineLeftX: Float,
        textPaint: TextPaint,
        horizonY: Float,
        lighting: RoomLightingProfile?,
    ) {
        if (lineText.isBlank()) return
        val fontSize = textPaint.textSize.coerceAtLeast(16f)
        val thickness = (fontSize * 0.145f).coerceIn(7f, 30f)
        val glyphPath = Path()
        val fullBounds = RectF()
        val footRect = RectF()
        val clippedPath = Path()
        val widths = FloatArray(lineText.length)
        textPaint.getTextWidths(lineText, widths)

        var cursorX = lineLeftX
        for (i in lineText.indices) {
            val ch = lineText[i]
            val adv = widths[i]
            if (!ch.isWhitespace() && adv > 1f) {
                glyphPath.reset()
                textPaint.getTextPath(lineText, i, i + 1, cursorX, horizonY, glyphPath)
                glyphPath.computeBounds(fullBounds, true)
                if (!fullBounds.isEmpty && fullBounds.width() > 1f) {
                    val h = fullBounds.height().coerceAtLeast(1f)
                    footRect.set(
                        fullBounds.left - 2f,
                        fullBounds.bottom - h * 0.22f,
                        fullBounds.right + 2f,
                        fullBounds.bottom + 2f,
                    )
                    clippedPath.reset()
                    clippedPath.addRect(footRect, Path.Direction.CW)
                    val ok = clippedPath.op(glyphPath, Path.Op.INTERSECT)
                    val footBounds = RectF()
                    if (ok) clippedPath.computeBounds(footBounds, true)
                    val fl = if (ok && !footBounds.isEmpty && footBounds.width() > 1f) footBounds.left else fullBounds.left
                    val fr = if (ok && !footBounds.isEmpty && footBounds.width() > 1f) footBounds.right else fullBounds.right
                    drawGlyphSurfaceFootprint(
                        canvas = canvas,
                        footLeftX = fl,
                        footRightX = fr,
                        horizonY = horizonY,
                        thicknessPx = thickness,
                        alphaFactor = 1f,
                        liftSpreadFraction = 0f,
                        lighting = lighting,
                    )
                }
            }
            cursorX += adv
        }
    }

    /**
     * Draws a per-letter ambient-occlusion contact footprint right beneath an individual bottom-row
     * letter's physical base on a tabletop/ledge surface (e.g. narrow under `Y`'s stem, wide under `E`).
     */
    internal fun drawGlyphSurfaceFootprint(
        canvas: Canvas,
        footLeftX: Float,
        footRightX: Float,
        horizonY: Float,
        thicknessPx: Float,
        alphaFactor: Float,
        liftSpreadFraction: Float,
        lighting: RoomLightingProfile?,
    ) {
        val clampedAlpha = alphaFactor.coerceIn(0f, 1f)
        if (clampedAlpha <= 0.02f) return
        val shadowBase = lighting?.surfaceShadowTintArgb ?: lighting?.shadowFloorArgb ?: Color.BLACK
        val sr = Color.red(shadowBase)
        val sg = Color.green(shadowBase)
        val sb = Color.blue(shadowBase)
        val spread = 1f + liftSpreadFraction.coerceIn(0f, 1.5f) * 0.55f
        val baseHalfW = ((footRightX - footLeftX) * 0.5f).coerceAtLeast(thicknessPx * 0.65f)
        val radiusX = (baseHalfW * 1.18f * spread).coerceAtLeast(6f)
        val radiusY = (thicknessPx * 0.40f * spread).coerceIn(2.4f, 16f)
        val centerX = (footLeftX + footRightX) * 0.5f
        val lightShiftX = if (lighting != null) {
            -lighting.keyLightX * thicknessPx * 0.30f * lighting.keyLightStrength
        } else {
            thicknessPx * 0.08f
        }
        val aoAlpha = (212f * clampedAlpha / (1f + liftSpreadFraction.coerceIn(0f, 1.5f) * 0.9f))
            .roundToInt()
            .coerceIn(0, 226)
        canvas.save()
        canvas.translate(centerX + lightShiftX, horizonY + radiusY * 0.18f)
        canvas.scale(1f, (radiusY / radiusX).coerceIn(0.03f, 1f))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                0f,
                0f,
                radiusX,
                intArrayOf(
                    Color.argb(aoAlpha, sr, sg, sb),
                    Color.argb((aoAlpha * 0.54f).roundToInt(), sr, sg, sb),
                    Color.TRANSPARENT,
                ),
                floatArrayOf(0f, 0.58f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawCircle(0f, 0f, radiusX, paint)
        canvas.restore()
    }

    internal fun computeLayoutMetrics(
        config: HookTitleConfig,
        displayText: String,
        frameWidth: Int,
        frameHeight: Int,
    ): HookTitleLayoutMetrics {
        val isCinema3D = config.style == HookTitleStyle.CINEMA_3D
        val isSubtle3D = config.style == HookTitleStyle.SUBTLE_3D
        val minDim = minOf(frameWidth, frameHeight)
        val sizeMultiplier = config.fontSizeScale.coerceIn(
            HookTitleConfig.MIN_FONT_SIZE_SCALE,
            HookTitleConfig.MAX_FONT_SIZE_SCALE,
        )
        val isChunkySize = sizeMultiplier >= 1.35f
        val isGiganticSize = sizeMultiplier >= 2.35f
        val baseSizeScale = when {
            displayText.length <= 16 -> 0.088f
            displayText.length <= 32 -> 0.074f
            else -> 0.062f
        }
        // Scales smoothly from 75% up to Gigantic 420% (2x Chunky) across 720p, 1080p, and 4K
        var textSizePx = (minDim * baseSizeScale * sizeMultiplier).coerceIn(30f, minDim * 0.58f)
        val sansHeavy = config.font.typeface(if (isChunkySize) 900 else 800)
        val letterSpacing = when {
            isCinema3D -> when {
                isGiganticSize -> 0.015f
                isChunkySize -> 0.03f
                else -> 0.055f
            }
            isGiganticSize -> -0.045f
            isChunkySize -> -0.035f
            else -> -0.02f
        }
        val tentativeCinemaExt = if (isCinema3D) {
            (textSizePx * (if (isChunkySize) 0.28f else 0.25f)).coerceIn(10f, minDim * 0.115f)
        } else {
            0f
        }
        val tentativeSubtleExt = if (isSubtle3D) {
            (textSizePx * (if (isChunkySize) 0.125f else 0.11f)).roundToInt()
                .coerceIn(3, (minDim * 0.055f).roundToInt())
        } else {
            0
        }
        val tentativePadH = if (isCinema3D) {
            (textSizePx * 0.42f + tentativeCinemaExt * 1.15f).roundToInt()
                .coerceAtMost((frameWidth * 0.14f).roundToInt())
        } else {
            ((textSizePx * 0.48f).roundToInt() + tentativeSubtleExt)
                .coerceAtMost((frameWidth * 0.10f).roundToInt())
        }
        val maxTextWidthPx = if (isCinema3D) {
            val widthFrac = if (isGiganticSize) 0.94f else 0.88f
            (frameWidth - tentativePadH * 2).coerceIn(220, (frameWidth * widthFrac).roundToInt())
        } else {
            val widthFrac = when {
                isGiganticSize -> 0.94f
                isChunkySize -> 0.92f
                else -> 0.86f
            }
            (frameWidth * widthFrac).roundToInt().coerceAtLeast(240)
        }

        val measurePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = textSizePx
            typeface = sansHeavy
            this.letterSpacing = letterSpacing
            isFakeBoldText = isChunkySize && !isCinema3D
        }
        // Prevent gigantic single words from breaking awkwardly mid-letter while keeping short
        // punchy words (e.g. "STOP", "WAIT", "3 TIPS") at full gigantic poster scale.
        val longestWordWidth = displayText
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .maxOfOrNull { measurePaint.measureText(it) }
            ?: 0f
        if (longestWordWidth > maxTextWidthPx.toFloat() && longestWordWidth > 1f) {
            val fitScale = (maxTextWidthPx.toFloat() / longestWordWidth) * 0.98f
            textSizePx = (textSizePx * fitScale).coerceAtLeast(30f)
            measurePaint.textSize = textSizePx
        }

        val cinemaExtrusionPx = if (isCinema3D) {
            (textSizePx * (if (isChunkySize) 0.28f else 0.25f)).coerceIn(10f, minDim * 0.115f)
        } else {
            0f
        }
        val subtleExtrusionPx = if (isSubtle3D) {
            (textSizePx * (if (isChunkySize) 0.125f else 0.11f)).roundToInt()
                .coerceIn(3, (minDim * 0.055f).roundToInt())
        } else {
            0
        }
        val padH = if (isCinema3D) {
            (textSizePx * 0.42f + cinemaExtrusionPx * 1.15f).roundToInt()
                .coerceAtMost((frameWidth * 0.14f).roundToInt())
        } else {
            ((textSizePx * 0.48f).roundToInt() + subtleExtrusionPx)
                .coerceAtMost((frameWidth * 0.10f).roundToInt())
        }
        val padV = if (isCinema3D) {
            (textSizePx * 0.38f + cinemaExtrusionPx * 0.70f).roundToInt()
                .coerceAtMost((frameHeight * 0.09f).roundToInt())
        } else {
            ((textSizePx * 0.42f).roundToInt() + subtleExtrusionPx)
                .coerceAtMost((frameHeight * 0.08f).roundToInt())
        }
        val lineSpacingMultiplier = when {
            isCinema3D -> when {
                isGiganticSize -> 0.88f
                isChunkySize -> 0.92f
                else -> 0.98f
            }
            isGiganticSize -> 0.90f
            isChunkySize -> 0.94f
            else -> 1.04f
        }
        return HookTitleLayoutMetrics(
            textSizePx = textSizePx,
            cinemaExtrusionPx = cinemaExtrusionPx,
            subtleExtrusionPx = subtleExtrusionPx,
            padH = padH,
            padV = padV,
            maxTextWidthPx = maxTextWidthPx,
            lineSpacingMultiplier = lineSpacingMultiplier,
            isChunkySize = isChunkySize,
            typeface = sansHeavy,
            measurePaint = measurePaint,
        )
    }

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
        val metrics = computeLayoutMetrics(
            config = config,
            displayText = displayText,
            frameWidth = frameWidth,
            frameHeight = frameHeight,
        )
        val textSizePx = metrics.textSizePx
        val cinemaExtrusionPx = metrics.cinemaExtrusionPx
        val subtleExtrusionPx = metrics.subtleExtrusionPx
        val padH = metrics.padH
        val padV = metrics.padV
        val maxTextWidthPx = metrics.maxTextWidthPx
        val lineSpacingMultiplier = metrics.lineSpacingMultiplier
        val measurePaint = metrics.measurePaint
        val isDarkText = HookTitleConfig.isDarkColor(config.textColorArgb)
        val rawFillInt = config.textColorArgb.toInt()
        val fillColorInt = harmonizeFrontColor(rawFillInt, isDarkText, lighting)
        val autoStrokeColorInt = if (isDarkText) {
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
        val autoExtrusionColorInt = if (isDarkText) {
            val base = Color.rgb(210, 206, 198)
            val tinted = if (lighting != null) blendToward(base, lighting.ambientBounceArgb, 0.28f) else base
            Color.argb(190, Color.red(tinted), Color.green(tinted), Color.blue(tinted))
        } else if (lighting != null) {
            val side = blendToward(lighting.shadowFloorArgb, lighting.ambientBounceArgb, 0.26f)
            Color.argb(215, Color.red(side), Color.green(side), Color.blue(side))
        } else {
            Color.argb(215, 18, 22, 32)
        }
        val autoShadowColorInt = if (isDarkText) {
            Color.argb(165, 255, 255, 255)
        } else if (lighting != null) {
            Color.argb(195, Color.red(lighting.shadowFloorArgb), Color.green(lighting.shadowFloorArgb), Color.blue(lighting.shadowFloorArgb))
        } else {
            Color.argb(210, 0, 0, 0)
        }
        // User colour scheme overrides (null parts stay automatic)
        val strokeColorInt = config.outlineColorArgb?.let { withAlpha(it.toInt(), 235) } ?: autoStrokeColorInt
        val extrusionColorInt = config.sideColorArgb?.let { withAlpha(it.toInt(), 215) } ?: autoExtrusionColorInt
        val shadowColorInt = config.shadowColorArgb?.let { withAlpha(it.toInt(), 200) } ?: autoShadowColorInt
        val sideOverrideInt = config.sideColorArgb?.toInt()

        if (config.layoutMode == HookTitleLayoutMode.WORD_STACK) {
            return renderWordStackBitmap(
                config = config,
                displayText = displayText,
                metrics = metrics,
                frameWidth = frameWidth,
                frameHeight = frameHeight,
                fillColorInt = fillColorInt,
                strokeColorInt = strokeColorInt,
                extrusionColorInt = extrusionColorInt,
                shadowColorInt = shadowColorInt,
                isDarkText = isDarkText,
                lighting = lighting,
            )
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

        val horizonTiltDeg = config.resolvedHorizonLineTiltDeg
        val horizonPerspectiveYawDeg = config.resolvedHorizonPerspectiveYawDeg
        val perspectiveFocalPx = HorizonPerspectiveMath.resolveFocalPx(frameWidth, frameHeight)
        val perspectiveNearScale = HorizonPerspectiveMath.nearSideScale(
            spanWidthPx = textBlockWidth.toFloat(),
            yawDeg = horizonPerspectiveYawDeg,
            focalPx = perspectiveFocalPx,
        )
        val perspectiveExtraPadV = ceil(textBlockHeight * (perspectiveNearScale - 1f).coerceAtLeast(0f)).toInt()
        val perspectiveExtraPadH = ceil(textBlockWidth * 0.25f * (perspectiveNearScale - 1f).coerceAtLeast(0f)).toInt()
        val tiltSin = sin(Math.toRadians(abs(horizonTiltDeg).toDouble())).toFloat()
        val tiltExtraPadH = if (tiltSin > 0.001f) ceil(textBlockHeight * tiltSin).toInt() else 0
        val tiltExtraPadV = if (tiltSin > 0.001f) ceil(textBlockWidth * 0.5f * tiltSin).toInt() else 0

        val bmpW = (textBlockWidth + (padH + tiltExtraPadH + perspectiveExtraPadH) * 2).coerceAtMost(frameWidth)
        val bmpH = (textBlockHeight + (padV + tiltExtraPadV + perspectiveExtraPadV) * 2).coerceAtMost((frameHeight * 0.92f).roundToInt())

        val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val textOriginX = (bmpW - layout.width) / 2f
        val horizonBottomInset = if (config.isHorizonAligned) horizonBottomInsetPx(bmpH, config, bmpW) else 0f
        val horizonYInBmp = (bmpH - horizonBottomInset).coerceAtLeast(1f)
        val textOriginY = if (config.isHorizonAligned) {
            (horizonYInBmp - textBlockHeight).coerceAtLeast(4f)
        } else {
            (bmpH - textBlockHeight) / 2f
        }

        // Compute resting bitmap placement in video frame for accurate backlight wrap projection
        val safeAnchorY = resolveSafeAnchorY(
            config = config,
            overlayHeightPx = bmpH,
            frameHeightPx = frameHeight,
            overlayWidthPx = bmpW,
        )
        val bmpOriginXInFrame = (frameWidth - bmpW) * 0.5f
        val bmpOriginYInFrame = frameHeight * (1f - safeAnchorY) * 0.5f - bmpH * 0.5f

        val horizonPlaneSave = if (abs(horizonTiltDeg) > 0.05f || abs(horizonPerspectiveYawDeg) > 0.05f) {
            canvas.save().also {
                if (abs(horizonTiltDeg) > 0.05f) {
                    canvas.rotate(horizonTiltDeg, bmpW * 0.5f, horizonYInBmp)
                }
                if (abs(horizonPerspectiveYawDeg) > 0.05f) {
                    val perspMat = HorizonPerspectiveMath.buildPlanePerspectiveMatrix(
                        yawDeg = horizonPerspectiveYawDeg,
                        pivotX = bmpW * 0.5f,
                        horizonY = horizonYInBmp,
                        focalPx = perspectiveFocalPx,
                    )
                    canvas.concat(perspMat)
                }
            }
        } else {
            -1
        }
        val horizonClipSave = if (config.shouldClipBehindHorizon) {
            canvas.save().also {
                canvas.clipRect(0f, 0f, bmpW.toFloat(), horizonYInBmp)
            }
        } else {
            -1
        }
        val isSeatedOnSurface = config.isHorizonAligned && !config.clipBehindHorizonLine
        if (isSeatedOnSurface) {
            val lastLineIdx = (layout.lineCount - 1).coerceAtLeast(0)
            val lastLineW = layout.getLineWidth(lastLineIdx).coerceAtLeast(24f)
            val lastLineStart = layout.getLineStart(lastLineIdx)
            val lastLineEnd = layout.getLineEnd(lastLineIdx)
            val lastLineText = displayText.substring(lastLineStart, lastLineEnd).trimEnd()
            val lastLineLeft = textOriginX + layout.getLineLeft(lastLineIdx)

            // 1. Real letter-shaped projected cast shadow across the horizontal surface
            drawProjectedSurfaceGlyphShadow(
                canvas = canvas,
                horizonY = horizonYInBmp,
                letterHeightPx = textSizePx,
                alphaFactor = 1f,
                lighting = lighting,
            ) { shadowCanvas, shadowPaint ->
                val tp = TextPaint(measurePaint).apply {
                    set(shadowPaint)
                    textSize = measurePaint.textSize
                    typeface = measurePaint.typeface
                    letterSpacing = measurePaint.letterSpacing
                }
                val shLayout = StaticLayout.Builder
                    .obtain(displayText, 0, displayText.length, tp, layout.width)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .setIncludePad(false)
                    .setLineSpacing(0f, lineSpacingMultiplier)
                    .setMaxLines(3)
                    .build()
                shadowCanvas.save()
                shadowCanvas.translate(textOriginX, textOriginY)
                shLayout.draw(shadowCanvas)
                shadowCanvas.restore()
            }
            // 2. Soft ambient contact bed + crisp per-letter contact footprints under each letter's feet
            drawHorizonContactShadow(
                canvas = canvas,
                leftX = bmpW * 0.5f - lastLineW * 0.5f,
                rightX = bmpW * 0.5f + lastLineW * 0.5f,
                horizonY = horizonYInBmp,
                thicknessPx = (textSizePx * 0.135f).coerceIn(7f, 28f),
                alphaFactor = 1f,
                lighting = lighting,
            )
            drawStaticBottomLineFootprints(
                canvas = canvas,
                lineText = lastLineText,
                lineLeftX = lastLineLeft,
                textPaint = measurePaint,
                horizonY = horizonYInBmp,
                lighting = lighting,
            )
        }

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
                isSeatedOnSurface = isSeatedOnSurface,
                sideColorOverrideInt = sideOverrideInt,
                outlineColorOverrideInt = config.outlineColorArgb?.toInt(),
                shadowColorOverrideInt = config.shadowColorArgb?.toInt(),
                horizonPerspectiveYawDeg = horizonPerspectiveYawDeg,
            )
            if (horizonClipSave >= 0) {
                canvas.restoreToCount(horizonClipSave)
            }
            if (horizonPlaneSave >= 0) {
                canvas.restoreToCount(horizonPlaneSave)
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

        // 1. Soft diffused drop shadow behind everything (suppressed when seated on a surface
        //    so the real projected tabletop shadow anchors the letters cleanly instead of a halo)
        if (!isSeatedOnSurface) {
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
        }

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

        if (horizonClipSave >= 0) {
            canvas.restoreToCount(horizonClipSave)
        }
        if (horizonPlaneSave >= 0) {
            canvas.restoreToCount(horizonPlaneSave)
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
     * Renders **Word Stack** (poster typography) titles where each stacked line is scaled
     * independently to fill the full safe frame width across all styles (`CINEMA_3D`, `SUBTLE_3D`,
     * `FLAT_BOLD`, `CINEMATIC_PILL`), with full Horizon alignment and Tucked-Behind-Wall clipping.
     */
    private fun renderWordStackBitmap(
        config: HookTitleConfig,
        displayText: String,
        metrics: HookTitleLayoutMetrics,
        frameWidth: Int,
        frameHeight: Int,
        fillColorInt: Int,
        strokeColorInt: Int,
        extrusionColorInt: Int,
        shadowColorInt: Int,
        isDarkText: Boolean,
        lighting: RoomLightingProfile?,
    ): Bitmap {
        val plan = buildWordStackPlan(
            config = config,
            displayText = displayText,
            frameWidth = frameWidth,
            frameHeight = frameHeight,
            baseMetrics = metrics,
        )
        val isCinema3D = config.style == HookTitleStyle.CINEMA_3D
        val isSubtle3D = config.style == HookTitleStyle.SUBTLE_3D
        val avgSize = plan.averageFontSizePx.coerceAtLeast(28f)
        val minDim = minOf(frameWidth, frameHeight)
        val cinemaExtPx = if (isCinema3D) {
            (avgSize * 0.24f).coerceIn(10f, minDim * 0.105f)
        } else {
            0f
        }
        val subtleExtPx = if (isSubtle3D) {
            (avgSize * 0.11f).roundToInt().coerceIn(3, (minDim * 0.05f).roundToInt())
        } else {
            0
        }
        val padH = if (isCinema3D) {
            (avgSize * 0.28f + cinemaExtPx * 1.05f).roundToInt().coerceAtMost((frameWidth * 0.10f).roundToInt())
        } else {
            (avgSize * 0.28f + subtleExtPx).roundToInt().coerceAtMost((frameWidth * 0.08f).roundToInt())
        }
        val padV = if (isCinema3D) {
            (avgSize * 0.26f + cinemaExtPx * 0.60f).roundToInt().coerceAtMost((frameHeight * 0.08f).roundToInt())
        } else {
            (avgSize * 0.28f + subtleExtPx).roundToInt().coerceAtMost((frameHeight * 0.07f).roundToInt())
        }
        val blockW = plan.totalWidthPx.roundToInt().coerceIn(64, (frameWidth - padH * 2).coerceAtLeast(64))
        val blockH = plan.totalHeightPx.roundToInt().coerceAtLeast(36)
        val horizonTiltDeg = config.resolvedHorizonLineTiltDeg
        val horizonPerspectiveYawDeg = config.resolvedHorizonPerspectiveYawDeg
        val perspectiveFocalPx = HorizonPerspectiveMath.resolveFocalPx(frameWidth, frameHeight)
        val perspectiveNearScale = HorizonPerspectiveMath.nearSideScale(
            spanWidthPx = blockW.toFloat(),
            yawDeg = horizonPerspectiveYawDeg,
            focalPx = perspectiveFocalPx,
        )
        val perspectiveExtraPadV = ceil(blockH * (perspectiveNearScale - 1f).coerceAtLeast(0f)).toInt()
        val perspectiveExtraPadH = ceil(blockW * 0.25f * (perspectiveNearScale - 1f).coerceAtLeast(0f)).toInt()
        val tiltSin = sin(Math.toRadians(abs(horizonTiltDeg).toDouble())).toFloat()
        val tiltExtraPadH = if (tiltSin > 0.001f) ceil(blockH * tiltSin).toInt() else 0
        val tiltExtraPadV = if (tiltSin > 0.001f) ceil(blockW * 0.5f * tiltSin).toInt() else 0
        val bmpW = (blockW + (padH + tiltExtraPadH + perspectiveExtraPadH) * 2).coerceAtMost(frameWidth)
        val bmpH = (blockH + (padV + tiltExtraPadV + perspectiveExtraPadV) * 2).coerceAtMost((frameHeight * 0.94f).roundToInt())

        val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val horizonBottomInset = if (config.isHorizonAligned) horizonBottomInsetPx(bmpH, config, bmpW) else 0f
        val horizonYInBmp = (bmpH - horizonBottomInset).coerceAtLeast(1f)
        val stackOriginY = if (config.isHorizonAligned) {
            (horizonYInBmp - plan.totalHeightPx).coerceAtLeast(4f)
        } else {
            (bmpH - plan.totalHeightPx) * 0.5f
        }

        val safeAnchorY = resolveSafeAnchorY(
            config = config,
            overlayHeightPx = bmpH,
            frameHeightPx = frameHeight,
            overlayWidthPx = bmpW,
        )
        val bmpOriginXInFrame = (frameWidth - bmpW) * 0.5f
        val bmpOriginYInFrame = frameHeight * (1f - safeAnchorY) * 0.5f - bmpH * 0.5f

        val horizonPlaneSave = if (abs(horizonTiltDeg) > 0.05f || abs(horizonPerspectiveYawDeg) > 0.05f) {
            canvas.save().also {
                if (abs(horizonTiltDeg) > 0.05f) {
                    canvas.rotate(horizonTiltDeg, bmpW * 0.5f, horizonYInBmp)
                }
                if (abs(horizonPerspectiveYawDeg) > 0.05f) {
                    val perspMat = HorizonPerspectiveMath.buildPlanePerspectiveMatrix(
                        yawDeg = horizonPerspectiveYawDeg,
                        pivotX = bmpW * 0.5f,
                        horizonY = horizonYInBmp,
                        focalPx = perspectiveFocalPx,
                    )
                    canvas.concat(perspMat)
                }
            }
        } else {
            -1
        }
        val horizonClipSave = if (config.shouldClipBehindHorizon) {
            canvas.save().also {
                canvas.clipRect(0f, 0f, bmpW.toFloat(), horizonYInBmp)
            }
        } else {
            -1
        }

        val drawPaint = TextPaint(metrics.measurePaint).apply {
            textAlign = Paint.Align.CENTER
        }
        val extDir = if (horizonPerspectiveYawDeg < -1.5f) -1f else 1f
        val centerX = bmpW * 0.5f - if (isCinema3D) extDir * cinemaExtPx * 0.24f else 0f

        val isSeatedOnSurface = config.isHorizonAligned && !config.clipBehindHorizonLine
        if (isSeatedOnSurface) {
            val bottomSpec = plan.lines.lastOrNull()
            val bottomLineW = bottomSpec?.measuredWidthPx ?: blockW.toFloat()
            val bottomFontSize = bottomSpec?.fontSizePx ?: avgSize

            drawProjectedSurfaceGlyphShadow(
                canvas = canvas,
                horizonY = horizonYInBmp,
                letterHeightPx = bottomFontSize,
                alphaFactor = 1f,
                lighting = lighting,
            ) { shadowCanvas, shadowPaint ->
                val tp = TextPaint(metrics.measurePaint).apply {
                    set(shadowPaint)
                    typeface = metrics.measurePaint.typeface
                    letterSpacing = metrics.measurePaint.letterSpacing
                    textAlign = Paint.Align.CENTER
                }
                for (line in plan.lines) {
                    tp.textSize = line.fontSizePx
                    shadowCanvas.drawText(line.text, centerX, stackOriginY + line.baselineY, tp)
                }
            }
            drawHorizonContactShadow(
                canvas = canvas,
                leftX = centerX - bottomLineW * 0.5f,
                rightX = centerX + bottomLineW * 0.5f,
                horizonY = horizonYInBmp,
                thicknessPx = (bottomFontSize * 0.135f).coerceIn(7f, 28f),
                alphaFactor = 1f,
                lighting = lighting,
            )
            if (bottomSpec != null) {
                val footPaint = TextPaint(metrics.measurePaint).apply {
                    textSize = bottomSpec.fontSizePx
                }
                drawStaticBottomLineFootprints(
                    canvas = canvas,
                    lineText = bottomSpec.text,
                    lineLeftX = centerX - bottomLineW * 0.5f,
                    textPaint = footPaint,
                    horizonY = horizonYInBmp,
                    lighting = lighting,
                )
            }
        }

        fun drawAllLines(configurePaint: (TextPaint, WordStackLineSpec) -> Unit, dx: Float, dy: Float) {
            for (line in plan.lines) {
                drawPaint.reset()
                drawPaint.set(metrics.measurePaint)
                drawPaint.textAlign = Paint.Align.CENTER
                drawPaint.textSize = line.fontSizePx
                configurePaint(drawPaint, line)
                canvas.drawText(line.text, centerX + dx, stackOriginY + line.baselineY + dy, drawPaint)
            }
        }

        if (isCinema3D) {
            val focalPx = maxOf(bmpW, bmpH) * 2.15f
            val camZUnits = -(focalPx / 72f)
            val pivotX = if (extDir >= 0f) bmpW * 0.36f else bmpW * 0.64f
            val pivotY = bmpH * 0.48f
            val sliceCam = Camera()
            val sliceMat = Matrix()
            val sliceYawDeg = extDir * 9.5f

            fun drawProjectedLines(
                dx: Float,
                dy: Float,
                zDepthPx: Float,
                configurePaint: (TextPaint, WordStackLineSpec) -> Unit,
            ) {
                sliceCam.save()
                sliceCam.setLocation(0f, 0f, camZUnits)
                sliceCam.rotateY(sliceYawDeg)
                sliceCam.rotateX(3.8f)
                sliceCam.translate(0f, 0f, zDepthPx)
                sliceCam.getMatrix(sliceMat)
                sliceCam.restore()
                sliceMat.preTranslate(-pivotX, -pivotY)
                sliceMat.postTranslate(pivotX, pivotY)
                canvas.save()
                canvas.concat(sliceMat)
                drawAllLines(configurePaint, dx, dy)
                canvas.restore()
            }

            // 1. Two-layer physical wall shadow when floating/wall-mounted; suppressed on open
            //    horizontal surfaces where the projected tabletop cast shadow grounds the letters.
            if (!isSeatedOnSurface) {
                val shadowBase = lighting?.shadowFloorArgb ?: Color.BLACK
                val keyDx = if (lighting != null) {
                    extDir * cinemaExtPx * 0.14f - lighting.keyLightX * avgSize * 0.10f * lighting.keyLightStrength
                } else {
                    extDir * cinemaExtPx * 0.16f
                }
                val keyDy = if (lighting != null) {
                    avgSize * (0.11f - lighting.keyLightY * 0.05f * lighting.keyLightStrength)
                } else {
                    avgSize * 0.12f
                }
                // Wide soft ambient penumbra
                drawProjectedLines(
                    dx = extDir * cinemaExtPx * 0.72f,
                    dy = cinemaExtPx * 0.24f,
                    zDepthPx = cinemaExtPx * 1.25f,
                ) { paint, line ->
                    paint.style = Paint.Style.FILL
                    paint.color = Color.TRANSPARENT
                    paint.setShadowLayer(
                        line.fontSizePx * 0.28f,
                        keyDx * 1.15f,
                        keyDy * 1.15f,
                        Color.argb(135, Color.red(shadowBase), Color.green(shadowBase), Color.blue(shadowBase)),
                    )
                }
                // Crisp near-wall contact core
                drawProjectedLines(
                    dx = extDir * cinemaExtPx * 0.72f,
                    dy = cinemaExtPx * 0.24f,
                    zDepthPx = cinemaExtPx * 1.25f,
                ) { paint, line ->
                    paint.style = Paint.Style.FILL
                    paint.color = Color.TRANSPARENT
                    paint.setShadowLayer(
                        line.fontSizePx * 0.08f,
                        keyDx * 0.38f,
                        keyDy * 0.38f,
                        Color.argb(170, Color.red(shadowBase), Color.green(shadowBase), Color.blue(shadowBase)),
                    )
                }
            }

            // 2. Solid architectural extrusion slices
            val slices = 28
            for (step in slices downTo 1) {
                val t = step.toFloat() / slices.toFloat()
                val depthShade = if (isDarkText) 0.34f - 0.22f * t else 0.44f - 0.34f * t
                val sideOverride = config.sideColorArgb?.toInt()
                val rawTop = if (sideOverride != null) {
                    sideWallShade(sideOverride, depthShade * 1.24f)
                } else if (isDarkText) {
                    val v = (depthShade * 1.30f * 255f).roundToInt().coerceIn(22, 130)
                    Color.rgb(v, v, (v * 1.06f).roundToInt().coerceAtMost(255))
                } else {
                    scaleRgbCool(fillColorInt, depthShade * 1.24f)
                }
                val rawBot = if (sideOverride != null) {
                    sideWallShade(sideOverride, depthShade * 0.72f)
                } else if (isDarkText) {
                    val v = (depthShade * 0.70f * 255f).roundToInt().coerceIn(12, 90)
                    Color.rgb(v, v, (v * 1.06f).roundToInt().coerceAtMost(255))
                } else {
                    scaleRgbCool(fillColorInt, depthShade * 0.72f)
                }
                val topWall = if (lighting != null) {
                    blendToward(blendToward(rawTop, lighting.ambientBounceArgb, 0.26f), lighting.keyTintArgb, 0.12f * (1f - t))
                } else {
                    rawTop
                }
                val botWallBase = if (lighting != null) {
                    blendToward(blendToward(rawBot, lighting.ambientBounceArgb, 0.20f), lighting.shadowFloorArgb, 0.28f * t)
                } else {
                    rawBot
                }
                val botWall = if (isSeatedOnSurface && lighting != null) {
                    blendToward(botWallBase, lighting.surfaceBounceArgb, 0.16f)
                } else {
                    botWallBase
                }
                drawProjectedLines(
                    dx = extDir * cinemaExtPx * 0.70f * t,
                    dy = cinemaExtPx * 0.22f * t,
                    zDepthPx = cinemaExtPx * 1.25f * t,
                ) { paint, line ->
                    paint.style = Paint.Style.FILL_AND_STROKE
                    paint.strokeWidth = (line.fontSizePx * 0.022f).coerceAtLeast(1.25f)
                    paint.strokeJoin = Paint.Join.MITER
                    paint.shader = LinearGradient(
                        0f,
                        stackOriginY + line.lineTopY,
                        0f,
                        stackOriginY + line.lineTopY + line.visualHeightPx,
                        topWall,
                        botWall,
                        Shader.TileMode.CLAMP,
                    )
                }
            }

            // 3. Physical crease + bevel + metallic front face
            val creaseBase = lighting?.shadowFloorArgb ?: Color.rgb(16, 20, 28)
            drawProjectedLines(0f, 0f, 0f) { paint, line ->
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = (line.fontSizePx * 0.026f).coerceAtLeast(1.6f)
                paint.strokeJoin = Paint.Join.MITER
                paint.color = if (isDarkText) {
                    Color.argb(180, 210, 216, 226)
                } else {
                    Color.argb(210, Color.red(creaseBase), Color.green(creaseBase), Color.blue(creaseBase))
                }
            }
            val highlightTarget = if (lighting != null) blendToward(Color.WHITE, lighting.keyTintArgb, 0.35f) else Color.WHITE
            val topFace = if (isDarkText) {
                blendToward(fillColorInt, Color.rgb(92, 100, 114), 0.35f)
            } else {
                blendToward(fillColorInt, highlightTarget, 0.22f)
            }
            val bottomFaceBase = scaleRgbCool(fillColorInt, if (isDarkText) 0.68f else 0.72f).let {
                if (lighting != null) blendToward(it, lighting.ambientBounceArgb, 0.20f) else it
            }
            val bottomFace = if (isSeatedOnSurface && lighting != null) {
                blendToward(bottomFaceBase, lighting.surfaceBounceArgb, 0.14f)
            } else {
                bottomFaceBase
            }
            drawProjectedLines(0f, 0f, 0f) { paint, line ->
                paint.style = Paint.Style.FILL
                paint.shader = LinearGradient(
                    0f,
                    stackOriginY + line.lineTopY,
                    0f,
                    stackOriginY + line.lineTopY + line.visualHeightPx,
                    intArrayOf(topFace, fillColorInt, bottomFace),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
        } else {
            if (isSubtle3D) {
                val cam = Camera()
                val mat = Matrix()
                cam.save()
                cam.setLocation(0f, 0f, -14f)
                cam.rotateX(4.0f)
                cam.rotateY(-4.5f)
                cam.getMatrix(mat)
                cam.restore()
                mat.preTranslate(-bmpW / 2f, -bmpH / 2f)
                mat.postTranslate(bmpW / 2f, bmpH / 2f)
                canvas.save()
                canvas.concat(mat)
            }
            if (config.style == HookTitleStyle.CINEMATIC_PILL) {
                val cardPadH = avgSize * 0.32f
                val cardPadV = avgSize * 0.22f
                val cardRect = RectF(
                    ((bmpW - blockW) * 0.5f - cardPadH).coerceAtLeast(8f),
                    (stackOriginY - cardPadV).coerceAtLeast(8f),
                    ((bmpW + blockW) * 0.5f + cardPadH).coerceAtMost(bmpW - 8f),
                    (stackOriginY + plan.totalHeightPx + cardPadV).coerceAtMost(bmpH - 8f),
                )
                val cornerRadius = (avgSize * 0.24f).coerceIn(14f, 44f)
                val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (isDarkText) Color.argb(215, 245, 242, 235) else Color.argb(188, 12, 16, 24)
                    setShadowLayer(avgSize * 0.22f, 0f, avgSize * 0.10f, Color.argb(160, 0, 0, 0))
                }
                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = (avgSize * 0.025f).coerceAtLeast(1.5f)
                    color = if (isDarkText) Color.argb(90, 20, 23, 29) else Color.argb(72, 255, 255, 255)
                }
                canvas.drawRoundRect(cardRect, cornerRadius, cornerRadius, cardPaint)
                canvas.drawRoundRect(cardRect, cornerRadius, cornerRadius, borderPaint)
            }

            // 1. Drop shadow (suppressed when seated on a horizontal surface)
            if (!isSeatedOnSurface) {
                drawAllLines({ paint, line ->
                    paint.style = Paint.Style.FILL
                    paint.color = Color.TRANSPARENT
                    paint.setShadowLayer(
                        line.fontSizePx * 0.22f,
                        subtleExtPx * 0.55f,
                        line.fontSizePx * 0.12f + subtleExtPx * 0.65f,
                        shadowColorInt,
                    )
                }, 0f, 0f)
            }

            // 2. Subtle 3D extrusion slices
            if (isSubtle3D && subtleExtPx > 0) {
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
                    drawAllLines({ paint, line ->
                        paint.style = Paint.Style.FILL_AND_STROKE
                        paint.strokeWidth = (line.fontSizePx * 0.055f).coerceAtLeast(2f)
                        paint.strokeJoin = Paint.Join.ROUND
                        paint.color = sliceColor
                    }, subtleExtPx * 0.55f * frac, subtleExtPx * 0.90f * frac)
                }
            }

            // 3. Crisp outline + front face
            drawAllLines({ paint, line ->
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = (line.fontSizePx * 0.070f).coerceAtLeast(2.4f)
                paint.strokeJoin = Paint.Join.ROUND
                paint.color = strokeColorInt
            }, 0f, 0f)
            drawAllLines({ paint, _ ->
                paint.style = Paint.Style.FILL
                paint.color = fillColorInt
            }, 0f, 0f)

            if (isSubtle3D) {
                canvas.restore()
            }
        }

        if (horizonClipSave >= 0) {
            canvas.restoreToCount(horizonClipSave)
        }
        if (horizonPlaneSave >= 0) {
            canvas.restoreToCount(horizonPlaneSave)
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
        isSeatedOnSurface: Boolean = false,
        horizonPerspectiveYawDeg: Float = 0f,
        sideColorOverrideInt: Int? = null,
        outlineColorOverrideInt: Int? = null,
        shadowColorOverrideInt: Int? = null,
    ) {
        val focalPx = maxOf(bmpW, bmpH) * 2.15f
        val camZUnits = -(focalPx / 72f)
        val extDir = if (horizonPerspectiveYawDeg < -1.5f) -1f else 1f
        val pivotX = if (extDir >= 0f) bmpW * 0.36f else bmpW * 0.64f
        val pivotY = bmpH * 0.48f
        val sliceYawDeg = extDir * 9.5f
        val sliceCamera = Camera()
        val sliceMatrix = Matrix()

        // Slight counter-shift so the deep side extrusion balances visually in the frame
        val baseOriginX = textOriginX - extDir * totalExtrusionPx * 0.28f
        val baseOriginY = textOriginY - totalExtrusionPx * 0.08f

        fun drawProjectedSlice(
            paint: TextPaint,
            dx: Float,
            dy: Float,
            zDepthPx: Float,
        ) {
            sliceCamera.save()
            sliceCamera.setLocation(0f, 0f, camZUnits)
            sliceCamera.rotateY(sliceYawDeg)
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

        // 1. Two-layer physical wall shadow opposite the detected room key light.
        //    Suppressed when seated on an open horizontal surface so letters don't cast a floating
        //    mid-air halo behind them above the table.
        if (!isSeatedOnSurface) {
            val shadowBase = shadowColorOverrideInt ?: lighting?.shadowFloorArgb ?: Color.rgb(0, 0, 0)
            val shadowDx = if (lighting != null) {
                extDir * totalExtrusionPx * 0.14f - lighting.keyLightX * textSizePx * 0.11f * lighting.keyLightStrength
            } else {
                extDir * totalExtrusionPx * 0.18f
            }
            val shadowDy = if (lighting != null) {
                textSizePx * (0.12f - lighting.keyLightY * 0.06f * lighting.keyLightStrength)
            } else {
                textSizePx * 0.14f
            }
            // Wide soft ambient penumbra
            val penumbraPaint = TextPaint(measurePaint).apply {
                style = Paint.Style.FILL
                color = Color.TRANSPARENT
                setShadowLayer(
                    textSizePx * 0.30f,
                    shadowDx * 1.15f,
                    shadowDy * 1.15f,
                    Color.argb(if (lighting != null) 132 else 142, Color.red(shadowBase), Color.green(shadowBase), Color.blue(shadowBase)),
                )
            }
            drawProjectedSlice(
                paint = penumbraPaint,
                dx = extDir * totalExtrusionPx * 0.72f,
                dy = totalExtrusionPx * 0.24f,
                zDepthPx = totalExtrusionPx * 1.25f,
            )
            // Tight crisp near-wall contact core
            val corePaint = TextPaint(measurePaint).apply {
                style = Paint.Style.FILL
                color = Color.TRANSPARENT
                setShadowLayer(
                    textSizePx * 0.085f,
                    shadowDx * 0.36f,
                    shadowDy * 0.36f,
                    Color.argb(if (lighting != null) 168 else 178, Color.red(shadowBase), Color.green(shadowBase), Color.blue(shadowBase)),
                )
            }
            drawProjectedSlice(
                paint = corePaint,
                dx = extDir * totalExtrusionPx * 0.72f,
                dy = totalExtrusionPx * 0.24f,
                zDepthPx = totalExtrusionPx * 1.25f,
            )
        }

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
            val rawTopWall = if (sideColorOverrideInt != null) {
                sideWallShade(sideColorOverrideInt, depthShade * 1.24f)
            } else if (isDarkText) {
                val v = ((depthShade * 1.30f) * 255f).roundToInt().coerceIn(22, 130)
                Color.rgb(v, (v * 1.02f).roundToInt().coerceAtMost(255), (v * 1.08f).roundToInt().coerceAtMost(255))
            } else {
                scaleRgbCool(fillColorInt, depthShade * 1.24f)
            }
            val rawBottomWall = if (sideColorOverrideInt != null) {
                sideWallShade(sideColorOverrideInt, depthShade * 0.72f)
            } else if (isDarkText) {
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
                val shadowed = blendToward(bounced, lighting.shadowFloorArgb, 0.28f * t)
                if (isSeatedOnSurface) blendToward(shadowed, lighting.surfaceBounceArgb, 0.16f) else shadowed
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
                dx = extDir * totalExtrusionPx * 0.70f * t,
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
            color = if (outlineColorOverrideInt != null) {
                withAlpha(outlineColorOverrideInt, 225)
            } else if (isDarkText) {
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
            val base = if (lighting != null) blendToward(it, lighting.ambientBounceArgb, 0.20f) else it
            if (isSeatedOnSurface && lighting != null) blendToward(base, lighting.surfaceBounceArgb, 0.14f) else base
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

    /**
     * Shade for a user-chosen side colour: the wall slices pass small factors (~0.1-0.55) tuned
     * for deriving dark walls from a light face, so rescale them so the near slices read as the
     * chosen colour and the deep slices fall off into its shadow.
     */
    internal fun sideWallShade(sideColorInt: Int, factor: Float): Int {
        val f = (factor * 1.85f).coerceIn(0.18f, 1.05f)
        val r = (Color.red(sideColorInt) * f).roundToInt().coerceIn(0, 255)
        val g = (Color.green(sideColorInt) * f).roundToInt().coerceIn(0, 255)
        val b = (Color.blue(sideColorInt) * f).roundToInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    internal fun withAlpha(colorInt: Int, alpha: Int): Int =
        Color.argb(alpha, Color.red(colorInt), Color.green(colorInt), Color.blue(colorInt))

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
    private val horizonYInCanvas: Float,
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
        val footLeftLocal: Float,
        val footRightLocal: Float,
        val restingPivotX: Float,
        val restingPivotY: Float,
        val startYNorm: Float,
        val glyphTextSizePx: Float,
        val glyphSolidDepthPx: Float,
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
    private val horizonTiltDeg: Float = config.resolvedHorizonLineTiltDeg
    private val horizonPerspectiveYawDeg: Float = config.resolvedHorizonPerspectiveYawDeg
    private val horizonPivotX: Float = canvasWidth * 0.5f
    private val planeFocalPx: Float = HorizonPerspectiveMath.resolveFocalPx(canvasWidth, canvasHeight)
    private val planePerspectiveMatrix: Matrix = Matrix()
    private val maxLineIndex: Int = glyphs.maxOfOrNull { it.lineIndex } ?: 0
    private val bottomRowGlyphs: List<SolidGlyph> = glyphs.filter { it.lineIndex == maxLineIndex }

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

    private fun drawHorizonGroundShadowIfNeeded(
        canvas: Canvas,
        alphaFactor: Float,
        bottomGlyphStates: List<Triple<SolidGlyph, Float, Float>>? = null,
    ) {
        if (!config.isHorizonAligned || config.clipBehindHorizonLine || alphaFactor <= 0.02f) return
        if (bottomRowGlyphs.isEmpty()) return
        val bottomFontSize = bottomRowGlyphs.maxOf { it.glyphTextSizePx }
        val shadowThickness = (bottomFontSize * 0.145f).coerceIn(7f, 30f)
        val minX = bottomRowGlyphs.minOf { it.restingPivotX + it.footLeftLocal }
        val maxX = bottomRowGlyphs.maxOf { it.restingPivotX + it.footRightLocal }

        // 1. Real letter-shaped projected tabletop cast shadow across the horizontal surface
        HookTitleRenderer.drawProjectedSurfaceGlyphShadow(
            canvas = canvas,
            horizonY = horizonYInCanvas,
            letterHeightPx = bottomFontSize,
            alphaFactor = alphaFactor,
            lighting = roomLighting,
        ) { shadowCanvas, sPaint ->
            if (bottomGlyphStates != null) {
                val baseA = sPaint.alpha
                for ((g, gAlpha, _) in bottomGlyphStates) {
                    if (gAlpha <= 0.02f) continue
                    val rel = (gAlpha / alphaFactor.coerceAtLeast(0.05f)).coerceIn(0f, 1.3f)
                    sPaint.alpha = (baseA * rel).roundToInt().coerceIn(0, 255)
                    shadowCanvas.save()
                    shadowCanvas.translate(g.restingPivotX, g.restingPivotY)
                    shadowCanvas.drawPath(g.path, sPaint)
                    shadowCanvas.restore()
                }
                sPaint.alpha = baseA
            } else {
                for (g in bottomRowGlyphs) {
                    shadowCanvas.save()
                    shadowCanvas.translate(g.restingPivotX, g.restingPivotY)
                    shadowCanvas.drawPath(g.path, sPaint)
                    shadowCanvas.restore()
                }
            }
        }

        // 2. Broad soft tabletop contact bed across the seated base
        HookTitleRenderer.drawHorizonContactShadow(
            canvas = canvas,
            leftX = minX,
            rightX = maxX,
            horizonY = horizonYInCanvas,
            thicknessPx = shadowThickness,
            alphaFactor = alphaFactor * 0.88f,
            lighting = roomLighting,
        )
        // Per-letter crisp contact occlusion footprints hugging each bottom letter's true feet
        if (bottomGlyphStates != null) {
            for ((g, gAlpha, liftSpread) in bottomGlyphStates) {
                if (gAlpha <= 0.02f) continue
                HookTitleRenderer.drawGlyphSurfaceFootprint(
                    canvas = canvas,
                    footLeftX = g.restingPivotX + g.footLeftLocal,
                    footRightX = g.restingPivotX + g.footRightLocal,
                    horizonY = horizonYInCanvas,
                    thicknessPx = (g.glyphTextSizePx * 0.145f).coerceIn(7f, 30f),
                    alphaFactor = gAlpha,
                    liftSpreadFraction = liftSpread,
                    lighting = roomLighting,
                )
            }
        } else {
            for (g in bottomRowGlyphs) {
                HookTitleRenderer.drawGlyphSurfaceFootprint(
                    canvas = canvas,
                    footLeftX = g.restingPivotX + g.footLeftLocal,
                    footRightX = g.restingPivotX + g.footRightLocal,
                    horizonY = horizonYInCanvas,
                    thicknessPx = (g.glyphTextSizePx * 0.145f).coerceIn(7f, 30f),
                    alphaFactor = alphaFactor,
                    liftSpreadFraction = 0f,
                    lighting = roomLighting,
                )
            }
        }
    }

    /**
     * Renders volumetric 3D entrance transitions ([HookTitleEntranceTransition.DROP_IN],
     * [HookTitleEntranceTransition.WALL_SNAP], and [HookTitleEntranceTransition.WORD_POP]) at
     * normalized [entranceProgress] (`0f..1f`).
     */
    fun drawEntranceFrame(
        canvas: Canvas,
        entranceProgress: Float,
        transition: HookTitleEntranceTransition,
        applyOpticalWrap: Boolean = true,
    ) {
        val clamped = entranceProgress.coerceIn(0f, 1f)
        val totalLines = (maxLineIndex + 1).coerceAtLeast(1)
        val planeSave = if (abs(horizonTiltDeg) > 0.05f || abs(horizonPerspectiveYawDeg) > 0.05f) {
            canvas.save().also {
                if (abs(horizonTiltDeg) > 0.05f) {
                    canvas.rotate(horizonTiltDeg, horizonPivotX, horizonYInCanvas)
                }
                if (abs(horizonPerspectiveYawDeg) > 0.05f) {
                    HorizonPerspectiveMath.buildPlanePerspectiveMatrix(
                        yawDeg = horizonPerspectiveYawDeg,
                        pivotX = horizonPivotX,
                        horizonY = horizonYInCanvas,
                        focalPx = planeFocalPx,
                        outMatrix = planePerspectiveMatrix,
                    )
                    canvas.concat(planePerspectiveMatrix)
                }
            }
        } else {
            -1
        }
        val clipSave = if (config.shouldClipBehindHorizon) {
            canvas.save().also {
                canvas.clipRect(0f, 0f, canvasWidth.toFloat(), horizonYInCanvas)
            }
        } else {
            -1
        }
        drawCinemaCard(canvas, (clamped / 0.35f).coerceIn(0f, 1f))
        if (config.isHorizonAligned && !config.clipBehindHorizonLine) {
            val bottomStates = ArrayList<Triple<SolidGlyph, Float, Float>>(bottomRowGlyphs.size)
            var overallShadowAlpha = 0f
            for (g in bottomRowGlyphs) {
                val pose = HookTitleEntrancePhysics.evaluateGlyph(
                    timing = g.timing,
                    wordIndex = g.wordIndex,
                    wordCount = wordCount,
                    entranceProgress = clamped,
                    transition = transition,
                    startYNorm = g.startYNorm,
                    lineIndex = g.lineIndex,
                    lineCount = totalLines,
                )
                if (!pose.visible || pose.alpha <= 0.01f) continue
                val liftDist = abs(pose.offsetYNorm) * 4.5f
                val proxAlpha = (1f - liftDist * 0.45f).coerceIn(0f, 1f) * pose.alpha
                bottomStates += Triple(g, proxAlpha, liftDist)
                overallShadowAlpha += proxAlpha
            }
            val meanAlpha = if (bottomRowGlyphs.isNotEmpty()) {
                (overallShadowAlpha / bottomRowGlyphs.size.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
            drawHorizonGroundShadowIfNeeded(canvas, meanAlpha, bottomStates)
        }

        val enableDropInBlur = transition == HookTitleEntranceTransition.DROP_IN && config.dropMotionBlur
        for (glyph in restingGlyphOrder) {
            val pose = HookTitleEntrancePhysics.evaluateGlyph(
                timing = glyph.timing,
                wordIndex = glyph.wordIndex,
                wordCount = wordCount,
                entranceProgress = clamped,
                transition = transition,
                startYNorm = glyph.startYNorm,
                lineIndex = glyph.lineIndex,
                lineCount = totalLines,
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
            if (enableDropInBlur && !pose.landed && clamped > 0.03f) {
                val shutterDt = 0.024f
                val prevPose = HookTitleEntrancePhysics.evaluateGlyph(
                    timing = glyph.timing,
                    wordIndex = glyph.wordIndex,
                    wordCount = wordCount,
                    entranceProgress = (clamped - shutterDt).coerceAtLeast(0f),
                    transition = transition,
                    startYNorm = glyph.startYNorm,
                    lineIndex = glyph.lineIndex,
                    lineCount = totalLines,
                )
                if (prevPose.visible) {
                    val dyPx = (pose.offsetYNorm - prevPose.offsetYNorm) * canvasHeight.toFloat()
                    val speedPx = abs(dyPx)
                    if (speedPx >= 6f) {
                        val intensity = ((speedPx - 6f) / 28f).coerceIn(0.25f, 1f)
                        val oldCompat = GlyphDropPose(
                            visible = true,
                            detached = true,
                            localProgress = clamped,
                            offsetXNorm = prevPose.offsetXNorm,
                            offsetYNorm = prevPose.offsetYNorm,
                            pitchXDeg = prevPose.pitchXDeg,
                            yawYDeg = prevPose.yawYDeg,
                            rollZDeg = prevPose.rollZDeg,
                            shadowSeparation = prevPose.shadowSeparation,
                            frontDarken = prevPose.frontDarken,
                            topLightBoost = prevPose.topLightBoost,
                        )
                        val midPose = HookTitleEntrancePhysics.evaluateGlyph(
                            timing = glyph.timing,
                            wordIndex = glyph.wordIndex,
                            wordCount = wordCount,
                            entranceProgress = (clamped - shutterDt * 0.5f).coerceAtLeast(0f),
                            transition = transition,
                            startYNorm = glyph.startYNorm,
                            lineIndex = glyph.lineIndex,
                            lineCount = totalLines,
                        )
                        val midCompat = oldCompat.copy(
                            offsetXNorm = midPose.offsetXNorm,
                            offsetYNorm = midPose.offsetYNorm,
                            pitchXDeg = midPose.pitchXDeg,
                            yawYDeg = midPose.yawYDeg,
                            rollZDeg = midPose.rollZDeg,
                        )
                        drawSolidGlyphMotionGhost(canvas, glyph, oldCompat, 0.14f * intensity)
                        drawSolidGlyphMotionGhost(canvas, glyph, midCompat, 0.24f * intensity)
                    }
                }
            }
            drawSolidGlyph(
                canvas = canvas,
                glyph = glyph,
                pose = compatPose,
                alphaScale = pose.alpha,
                uniformScale = pose.scale,
            )
        }

        if (clipSave >= 0) {
            canvas.restoreToCount(clipSave)
        }
        if (planeSave >= 0) {
            canvas.restoreToCount(planeSave)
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
        val planeSave = if (abs(horizonTiltDeg) > 0.05f || abs(horizonPerspectiveYawDeg) > 0.05f) {
            canvas.save().also {
                if (abs(horizonTiltDeg) > 0.05f) {
                    canvas.rotate(horizonTiltDeg, horizonPivotX, horizonYInCanvas)
                }
                if (abs(horizonPerspectiveYawDeg) > 0.05f) {
                    HorizonPerspectiveMath.buildPlanePerspectiveMatrix(
                        yawDeg = horizonPerspectiveYawDeg,
                        pivotX = horizonPivotX,
                        horizonY = horizonYInCanvas,
                        focalPx = planeFocalPx,
                        outMatrix = planePerspectiveMatrix,
                    )
                    canvas.concat(planePerspectiveMatrix)
                }
            }
        } else {
            -1
        }
        val clipSave = if (config.shouldClipBehindHorizon) {
            canvas.save().also {
                canvas.clipRect(0f, 0f, canvasWidth.toFloat(), horizonYInCanvas)
            }
        } else {
            -1
        }
        drawCinemaCard(canvas, (1f - (clampedExit / 0.36f)).coerceIn(0f, 1f))
        if (config.isHorizonAligned && !config.clipBehindHorizonLine) {
            if (clampedExit <= 0.001f) {
                drawHorizonGroundShadowIfNeeded(canvas, 1f)
            } else {
                val bottomStates = ArrayList<Triple<SolidGlyph, Float, Float>>(bottomRowGlyphs.size)
                var sumAlpha = 0f
                for (g in bottomRowGlyphs) {
                    val pose = HookTitleDropPhysics.evaluateGlyph(
                        timing = g.timing,
                        exitProgress = clampedExit,
                        startYNorm = g.startYNorm,
                    )
                    if (!pose.visible) continue
                    val detachFade = if (!pose.detached) {
                        1f
                    } else {
                        (1f - pose.shadowSeparation * 1.15f).coerceIn(0f, 1f)
                    }
                    bottomStates += Triple(g, detachFade, pose.shadowSeparation)
                    sumAlpha += detachFade
                }
                val meanAlpha = if (bottomRowGlyphs.isNotEmpty()) {
                    (sumAlpha / bottomRowGlyphs.size.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
                drawHorizonGroundShadowIfNeeded(canvas, meanAlpha, bottomStates)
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

        if (clipSave >= 0) {
            canvas.restoreToCount(clipSave)
        }
        if (planeSave >= 0) {
            canvas.restoreToCount(planeSave)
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
        val gDepth = glyph.glyphSolidDepthPx

        val sideColor = config.sideColorArgb?.let { HookTitleRenderer.sideWallShade(it.toInt(), 0.42f) }
            ?: HookTitleRenderer.scaleRgbCool(fillColorInt, 0.42f)
        val ghostSlices = arrayOf(
            gDepth to Color.argb((alphaByte * 0.65f).roundToInt(), Color.red(sideColor), Color.green(sideColor), Color.blue(sideColor)),
            (gDepth * 0.5f) to Color.argb((alphaByte * 0.80f).roundToInt(), Color.red(sideColor), Color.green(sideColor), Color.blue(sideColor)),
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
        val gTextSize = glyph.glyphTextSizePx
        val gDepth = glyph.glyphSolidDepthPx
        val pivotX = glyph.restingPivotX + pose.offsetXNorm * canvasWidth.toFloat()
        val pivotY = glyph.restingPivotY + pose.offsetYNorm * canvasHeight.toFloat()
        val totalYaw = baseYawDeg + pose.yawYDeg
        val totalPitch = basePitchDeg + pose.pitchXDeg
        val totalRoll = pose.rollZDeg

        // Keep multi-slice 3D extrusion visually solid while fading opacity in during entrances
        val needsLayerAlpha = alphaScale < 0.99f
        val layerSaveCount = if (needsLayerAlpha) {
            val pad = (gTextSize * 1.6f + gDepth * 2f).coerceAtLeast(80f)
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

        // 1. Two-layer physical wall shadow using the room's real black-level floor & key-light
        //    opposite offset. For letters seated on an open horizontal surface, suppress the
        //    floating mid-air back-wall halo so the projected tabletop cast shadow & footprints
        //    anchor the letters cleanly onto the plane.
        val isSeatedBottomGlyph = config.isHorizonAligned && !config.clipBehindHorizonLine &&
            glyph.lineIndex == maxLineIndex && !pose.detached
        val isSeatedAnyGlyph = config.isHorizonAligned && !config.clipBehindHorizonLine && !pose.detached
        val shadowFade = (1f - pose.shadowSeparation * 0.42f).coerceIn(0f, 1f) *
            (if (isSeatedAnyGlyph) 0.16f else 1f)
        if (shadowFade > 0.04f) {
            val extSign = if (baseYawDeg < 0f) -1f else 1f
            val shadowDx = if (lighting != null) {
                -lighting.keyLightX * gDepth * 0.28f * lighting.keyLightStrength + extSign * gDepth * 0.10f
            } else {
                extSign * gDepth * 0.14f
            }
            val baseDyScale = if (isSeatedAnyGlyph) 0.028f else 0.10f
            val shadowDy = gTextSize * (baseDyScale + 0.12f * pose.shadowSeparation.coerceAtMost(1.5f)) +
                if (lighting != null) -lighting.keyLightY * gTextSize * 0.04f * lighting.keyLightStrength else 0f
            val shadowBaseColor = config.shadowColorArgb?.toInt() ?: lighting?.shadowFloorArgb ?: Color.BLACK
            shadowPaint.color = Color.TRANSPARENT

            // Pass A: Wide soft ambient penumbra
            val penumbraAlpha = ((if (isDarkText) 90 else 135) * shadowFade).roundToInt().coerceIn(0, 180)
            shadowPaint.setShadowLayer(
                gTextSize * ((if (isSeatedAnyGlyph) 0.09f else 0.24f) + 0.14f * pose.shadowSeparation.coerceAtMost(1.5f)),
                shadowDx * 1.15f,
                shadowDy * 1.15f,
                if (isDarkText) {
                    Color.argb(penumbraAlpha, 255, 255, 255)
                } else {
                    Color.argb(
                        penumbraAlpha,
                        Color.red(shadowBaseColor),
                        Color.green(shadowBaseColor),
                        Color.blue(shadowBaseColor),
                    )
                },
            )
            drawProjectedPath(
                paint = shadowPaint,
                zDepthPx = gDepth * 1.05f,
            )

            // Pass B: Tight dark near-wall contact core (only for wall-mounted/floating letters)
            if (!isSeatedAnyGlyph) {
                val coreAlpha = ((if (isDarkText) 115 else 172) * shadowFade).roundToInt().coerceIn(0, 210)
                shadowPaint.setShadowLayer(
                    gTextSize * (0.075f + 0.06f * pose.shadowSeparation.coerceAtMost(1.5f)),
                    shadowDx * 0.36f,
                    shadowDy * 0.36f,
                    if (isDarkText) {
                        Color.argb(coreAlpha, 255, 255, 255)
                    } else {
                        Color.argb(
                            coreAlpha,
                            Color.red(shadowBaseColor),
                            Color.green(shadowBaseColor),
                            Color.blue(shadowBaseColor),
                        )
                    },
                )
                drawProjectedPath(
                    paint = shadowPaint,
                    zDepthPx = gDepth * 1.05f,
                )
            }
        }

        // 2. Rigid multi-slice solid 3D extrusion walls (drawn back-to-front in local Z)
        // Side & top walls pick up room bounced wall color + key light warmth as the letter tips forward!
        val sideStrokeW = (gTextSize * (if (isCinema3D) 0.024f else 0.036f)).coerceAtLeast(1.4f)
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
            val sideOverride = config.sideColorArgb?.toInt()
            val topWallRaw = if (sideOverride != null) {
                val lit = HookTitleRenderer.sideWallShade(sideOverride, baseShade * 1.28f)
                HookTitleRenderer.blendToward(lit, highlightTarget, (topLight * (0.48f - 0.20f * t)).coerceIn(0f, 0.55f))
            } else if (isDarkText) {
                val v = ((baseShade * 1.38f + topLight * 0.24f) * 255f).roundToInt().coerceIn(28, 175)
                Color.rgb(v, (v * 1.02f).roundToInt().coerceAtMost(255), (v * 1.07f).roundToInt().coerceAtMost(255))
            } else {
                val lit = HookTitleRenderer.scaleRgbCool(fillColorInt, baseShade * 1.28f)
                HookTitleRenderer.blendToward(lit, highlightTarget, (topLight * (0.48f - 0.20f * t)).coerceIn(0f, 0.55f))
            }
            val bottomWallRaw = if (sideOverride != null) {
                HookTitleRenderer.sideWallShade(sideOverride, baseShade * 0.76f)
            } else if (isDarkText) {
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
                val shadowed = HookTitleRenderer.blendToward(bounced, lighting.shadowFloorArgb, 0.18f * t)
                if (isSeatedBottomGlyph) {
                    HookTitleRenderer.blendToward(shadowed, lighting.surfaceBounceArgb, 0.16f)
                } else {
                    shadowed
                }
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
                zDepthPx = gDepth * t,
            )
        }

        // 3. Crisp physical crease stroke right where the front face meets the solid extruded edge
        creasePaint.strokeWidth = (gTextSize * (if (isCinema3D) 0.026f else 0.060f)).coerceAtLeast(1.6f)
        creasePaint.color = if (isCinema3D) {
            val outlineOverride = config.outlineColorArgb?.toInt()
            if (outlineOverride != null) {
                HookTitleRenderer.withAlpha(outlineOverride, 225)
            } else if (isDarkText) {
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
            val bevelShift = (gTextSize * 0.011f).coerceAtLeast(1f)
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
                val base = if (lighting != null) HookTitleRenderer.blendToward(it, lighting.ambientBounceArgb, 0.20f) else it
                if (isSeatedBottomGlyph && lighting != null) {
                    HookTitleRenderer.blendToward(base, lighting.surfaceBounceArgb, 0.14f)
                } else {
                    base
                }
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
            val displayText = if (isCinema3D) rawText.uppercase(Locale.getDefault()) else rawText
            val metrics = HookTitleRenderer.computeLayoutMetrics(
                config = config,
                displayText = displayText,
                frameWidth = frameWidth,
                frameHeight = frameHeight,
            )
            val textSizePx = metrics.textSizePx
            val cinemaExtrusionPx = metrics.cinemaExtrusionPx
            val subtleExtrusionPx = metrics.subtleExtrusionPx
            val padH = metrics.padH
            val padV = metrics.padV
            val maxTextWidthPx = metrics.maxTextWidthPx
            val lineSpacingMultiplier = metrics.lineSpacingMultiplier
            val isChunkySize = metrics.isChunkySize
            val measurePaint = metrics.measurePaint
            val isDarkText = HookTitleConfig.isDarkColor(config.textColorArgb)
            val fillColorInt = HookTitleRenderer.harmonizeFrontColor(
                rawColorInt = config.textColorArgb.toInt(),
                isDarkText = isDarkText,
                lighting = roomLighting,
            )
            val strokeColorInt = config.outlineColorArgb?.let { HookTitleRenderer.withAlpha(it.toInt(), 235) }
                ?: if (isDarkText) {
                    Color.argb(235, 245, 242, 235)
                } else {
                    val base = roomLighting?.shadowFloorArgb ?: Color.rgb(14, 17, 24)
                    Color.argb(230, Color.red(base), Color.green(base), Color.blue(base))
                }

            val isWordStack = config.layoutMode == HookTitleLayoutMode.WORD_STACK
            val minDim = minOf(frameWidth, frameHeight)

            fun depthForGlyphSize(gSize: Float): Float = when (config.style) {
                HookTitleStyle.CINEMA_3D -> {
                    val ext = (gSize * (if (isChunkySize) 0.26f else 0.24f)).coerceIn(9f, minDim * 0.11f)
                    (ext * 1.75f).coerceAtLeast(16f)
                }
                HookTitleStyle.SUBTLE_3D -> {
                    val ext = (gSize * (if (isChunkySize) 0.12f else 0.11f)).coerceIn(3f, minDim * 0.055f)
                    (ext * 1.75f).coerceAtLeast(10f)
                }
                HookTitleStyle.FLAT_BOLD, HookTitleStyle.CINEMATIC_PILL -> (gSize * 0.11f).coerceAtLeast(7f)
            }

            // Collect all non-whitespace glyph descriptors in reading order, grouped by word index
            data class RawGlyph(
                val lineIndex: Int,
                val charIndexInLine: Int,
                val wordIndex: Int,
                val lineText: String,
                val charIndexInLineText: Int,
                val lineFontSizePx: Float,
                val xLeft: Float,
                val baselineY: Float,
            )

            val rawGlyphs = ArrayList<RawGlyph>(displayText.length)
            val textBlockWidth: Int
            val textBlockHeight: Int
            val tightBmpW: Int
            val tightBmpH: Int
            val tightOriginX: Float
            val tightOriginY: Float
            val textOriginY: Float
            val sceneTextSizePx: Float

            val tiltSin = sin(Math.toRadians(abs(config.resolvedHorizonLineTiltDeg).toDouble())).toFloat()
            val horizonPerspectiveYawDeg = config.resolvedHorizonPerspectiveYawDeg
            val perspectiveFocalPx = HorizonPerspectiveMath.resolveFocalPx(frameWidth, frameHeight)
            val extSign = if (horizonPerspectiveYawDeg < -1.5f) -1f else 1f
            val resolvedHorizonYInCanvas: Float
            if (isWordStack) {
                val plan = HookTitleRenderer.buildWordStackPlan(
                    config = config,
                    displayText = displayText,
                    frameWidth = frameWidth,
                    frameHeight = frameHeight,
                    baseMetrics = metrics,
                )
                sceneTextSizePx = plan.averageFontSizePx.coerceAtLeast(28f)
                val stackCinemaExt = if (isCinema3D) (sceneTextSizePx * 0.24f).coerceIn(10f, minDim * 0.105f) else 0f
                val stackPadH = if (isCinema3D) {
                    (sceneTextSizePx * 0.28f + stackCinemaExt * 1.05f).roundToInt().coerceAtMost((frameWidth * 0.10f).roundToInt())
                } else {
                    (sceneTextSizePx * 0.28f + subtleExtrusionPx).roundToInt().coerceAtMost((frameWidth * 0.08f).roundToInt())
                }
                val stackPadV = if (isCinema3D) {
                    (sceneTextSizePx * 0.26f + stackCinemaExt * 0.60f).roundToInt().coerceAtMost((frameHeight * 0.08f).roundToInt())
                } else {
                    (sceneTextSizePx * 0.28f + subtleExtrusionPx).roundToInt().coerceAtMost((frameHeight * 0.07f).roundToInt())
                }
                textBlockWidth = plan.totalWidthPx.roundToInt().coerceIn(64, (frameWidth - stackPadH * 2).coerceAtLeast(64))
                textBlockHeight = plan.totalHeightPx.roundToInt().coerceAtLeast(36)
                val perspectiveNearScale = HorizonPerspectiveMath.nearSideScale(
                    spanWidthPx = textBlockWidth.toFloat(),
                    yawDeg = horizonPerspectiveYawDeg,
                    focalPx = perspectiveFocalPx,
                )
                val perspPadV = ceil(textBlockHeight * (perspectiveNearScale - 1f).coerceAtLeast(0f)).toInt()
                val perspPadH = ceil(textBlockWidth * 0.25f * (perspectiveNearScale - 1f).coerceAtLeast(0f)).toInt()
                val tiltPadH = if (tiltSin > 0.001f) ceil(textBlockHeight * tiltSin).toInt() else 0
                val tiltPadV = if (tiltSin > 0.001f) ceil(textBlockWidth * 0.5f * tiltSin).toInt() else 0
                tightBmpW = (textBlockWidth + (stackPadH + tiltPadH + perspPadH) * 2).coerceAtMost(frameWidth)
                tightBmpH = (textBlockHeight + (stackPadV + tiltPadV + perspPadV) * 2).coerceAtMost((frameHeight * 0.94f).roundToInt())

                val safeAnchorY = HookTitleRenderer.resolveSafeAnchorY(
                    config = config,
                    overlayHeightPx = tightBmpH,
                    frameHeightPx = frameHeight,
                    overlayWidthPx = tightBmpW,
                )
                val centerY = frameHeight * (1f - safeAnchorY) * 0.5f
                tightOriginX = (frameWidth - tightBmpW) * 0.5f
                tightOriginY = centerY - tightBmpH * 0.5f
                val horizonInset = if (config.isHorizonAligned) {
                    HookTitleRenderer.horizonBottomInsetPx(tightBmpH, config, tightBmpW)
                } else {
                    0f
                }
                resolvedHorizonYInCanvas = if (config.isHorizonAligned) {
                    tightOriginY + tightBmpH - horizonInset
                } else {
                    config.resolvedHorizonLineYFraction * frameHeight.toFloat()
                }
                textOriginY = if (config.isHorizonAligned) {
                    tightOriginY + (tightBmpH - horizonInset - plan.totalHeightPx).coerceAtLeast(4f)
                } else {
                    tightOriginY + (tightBmpH - plan.totalHeightPx) * 0.5f - (if (isCinema3D) stackCinemaExt * 0.05f else 0f)
                }

                val linePaint = TextPaint(measurePaint)
                var currentWordIdx = 0
                var inWord = false
                for (lineIdx in plan.lines.indices) {
                    val spec = plan.lines[lineIdx]
                    linePaint.textSize = spec.fontSizePx
                    val fullLineW = linePaint.measureText(spec.text)
                    val lineLeftX = tightOriginX + (tightBmpW - fullLineW) * 0.5f -
                        (if (isCinema3D) extSign * stackCinemaExt * 0.22f else 0f)
                    val baseline = textOriginY + spec.baselineY
                    if (inWord) {
                        currentWordIdx++
                        inWord = false
                    }
                    for (c in spec.text.indices) {
                        if (spec.text[c].isWhitespace()) {
                            if (inWord) {
                                currentWordIdx++
                                inWord = false
                            }
                            continue
                        }
                        inWord = true
                        val advanceBefore = if (c == 0) 0f else linePaint.measureText(spec.text, 0, c)
                        rawGlyphs += RawGlyph(
                            lineIndex = lineIdx,
                            charIndexInLine = c,
                            wordIndex = currentWordIdx,
                            lineText = spec.text,
                            charIndexInLineText = c,
                            lineFontSizePx = spec.fontSizePx,
                            xLeft = lineLeftX + advanceBefore,
                            baselineY = baseline,
                        )
                    }
                }
            } else {
                sceneTextSizePx = textSizePx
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
                textBlockWidth = maxLineW.roundToInt().coerceIn(64, maxTextWidthPx)
                textBlockHeight = layout.height.coerceAtLeast(36)
                val perspectiveNearScale = HorizonPerspectiveMath.nearSideScale(
                    spanWidthPx = textBlockWidth.toFloat(),
                    yawDeg = horizonPerspectiveYawDeg,
                    focalPx = perspectiveFocalPx,
                )
                val perspPadV = ceil(textBlockHeight * (perspectiveNearScale - 1f).coerceAtLeast(0f)).toInt()
                val perspPadH = ceil(textBlockWidth * 0.25f * (perspectiveNearScale - 1f).coerceAtLeast(0f)).toInt()
                val tiltPadH = if (tiltSin > 0.001f) ceil(textBlockHeight * tiltSin).toInt() else 0
                val tiltPadV = if (tiltSin > 0.001f) ceil(textBlockWidth * 0.5f * tiltSin).toInt() else 0
                tightBmpW = (textBlockWidth + (padH + tiltPadH + perspPadH) * 2).coerceAtMost(frameWidth)
                tightBmpH = (textBlockHeight + (padV + tiltPadV + perspPadV) * 2).coerceAtMost((frameHeight * 0.92f).roundToInt())

                val safeAnchorY = HookTitleRenderer.resolveSafeAnchorY(
                    config = config,
                    overlayHeightPx = tightBmpH,
                    frameHeightPx = frameHeight,
                    overlayWidthPx = tightBmpW,
                )
                val centerY = frameHeight * (1f - safeAnchorY) * 0.5f
                tightOriginX = (frameWidth - tightBmpW) * 0.5f
                tightOriginY = centerY - tightBmpH * 0.5f

                val textOriginX = tightOriginX + (tightBmpW - layout.width) * 0.5f -
                    (if (isCinema3D) extSign * cinemaExtrusionPx * 0.22f else 0f)
                val horizonInset = if (config.isHorizonAligned) {
                    HookTitleRenderer.horizonBottomInsetPx(tightBmpH, config, tightBmpW)
                } else {
                    0f
                }
                resolvedHorizonYInCanvas = if (config.isHorizonAligned) {
                    tightOriginY + tightBmpH - horizonInset
                } else {
                    config.resolvedHorizonLineYFraction * frameHeight.toFloat()
                }
                textOriginY = if (config.isHorizonAligned) {
                    tightOriginY + (tightBmpH - horizonInset - textBlockHeight).coerceAtLeast(4f)
                } else {
                    tightOriginY + (tightBmpH - textBlockHeight) * 0.5f -
                        (if (isCinema3D) cinemaExtrusionPx * 0.06f else 0f)
                }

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
                            lineText = displayText,
                            charIndexInLineText = c,
                            lineFontSizePx = textSizePx,
                            xLeft = xLeft,
                            baselineY = baseline,
                        )
                    }
                }
            }
            val totalWordCount = (rawGlyphs.maxOfOrNull { it.wordIndex }?.plus(1) ?: 1).coerceAtLeast(1)

            val schedule = HookTitleDropPhysics.buildSchedule(displayText, rawGlyphs.size)
            val tempBounds = RectF()
            val glyphPaint = TextPaint(measurePaint)
            var solidGlyphs = rawGlyphs.mapIndexed { idx, raw ->
                val timing = schedule[idx]
                glyphPaint.textSize = raw.lineFontSizePx
                val path = Path()
                glyphPaint.getTextPath(
                    raw.lineText,
                    raw.charIndexInLineText,
                    raw.charIndexInLineText + 1,
                    0f,
                    0f,
                    path,
                )
                path.computeBounds(tempBounds, true)
                if (tempBounds.isEmpty) {
                    val adv = glyphPaint.measureText(
                        raw.lineText,
                        raw.charIndexInLineText,
                        raw.charIndexInLineText + 1,
                    )
                    tempBounds.set(0f, -raw.lineFontSizePx * 0.72f, adv.coerceAtLeast(8f), 0f)
                }
                // Place (0, 0) at the lower corner adhesive hinge so top tips cleanly toward camera
                val localPivotX = tempBounds.centerX() + timing.cornerSign * tempBounds.width() * 0.26f
                val localPivotY = tempBounds.bottom
                path.offset(-localPivotX, -localPivotY)

                val localTop = tempBounds.top - localPivotY
                val localBottom = tempBounds.bottom - localPivotY
                // Measure the true bottom 22% contact footprint of the glyph path so letters like
                // 'Y', 'T', 'P' cast tight shadows directly under their stem rather than empty air.
                var footMinX = Float.POSITIVE_INFINITY
                var footMaxX = Float.NEGATIVE_INFINITY
                val footCutoffY = localTop * 0.22f
                val approx = runCatching { path.approximate(1.5f) }.getOrNull()
                if (approx != null && approx.size >= 3) {
                    var i = 0
                    while (i + 2 < approx.size) {
                        val px = approx[i + 1]
                        val py = approx[i + 2]
                        if (py >= footCutoffY) {
                            if (px < footMinX) footMinX = px
                            if (px > footMaxX) footMaxX = px
                        }
                        i += 3
                    }
                }
                if (!footMinX.isFinite() || !footMaxX.isFinite() || footMaxX <= footMinX) {
                    footMinX = tempBounds.left - localPivotX
                    footMaxX = tempBounds.right - localPivotX
                }

                val restingPivotX = raw.xLeft + localPivotX
                val restingPivotY = raw.baselineY + localPivotY
                SolidGlyph(
                    glyphIndex = idx,
                    lineIndex = raw.lineIndex,
                    charIndexInLine = raw.charIndexInLine,
                    wordIndex = raw.wordIndex,
                    path = path,
                    boundsTop = localTop,
                    boundsBottom = localBottom,
                    footLeftLocal = footMinX,
                    footRightLocal = footMaxX,
                    restingPivotX = restingPivotX,
                    restingPivotY = restingPivotY,
                    startYNorm = (restingPivotY / frameHeight.toFloat()).coerceIn(0.05f, 0.95f),
                    glyphTextSizePx = raw.lineFontSizePx,
                    glyphSolidDepthPx = depthForGlyphSize(raw.lineFontSizePx),
                    timing = timing,
                )
            }

            // Fine-snap the true vector bottom of the bottom-most letters flush onto the horizon line
            if (config.isHorizonAligned && solidGlyphs.isNotEmpty()) {
                val actualMaxBottom = solidGlyphs.maxOf { it.restingPivotY }
                val deltaY = (resolvedHorizonYInCanvas - actualMaxBottom)
                    .coerceIn(-sceneTextSizePx * 0.45f, sceneTextSizePx * 0.45f)
                if (abs(deltaY) > 0.5f) {
                    solidGlyphs = solidGlyphs.map { g ->
                        val nextY = g.restingPivotY + deltaY
                        g.copy(
                            restingPivotY = nextY,
                            startYNorm = (nextY / frameHeight.toFloat()).coerceIn(0.05f, 0.95f),
                        )
                    }
                }
            }

            // Physical solid depth and resting 3D orientation per style
            val solidDepthPx = depthForGlyphSize(sceneTextSizePx)
            val sliceCount = when (config.style) {
                HookTitleStyle.CINEMA_3D -> 20
                HookTitleStyle.SUBTLE_3D -> 14
                HookTitleStyle.FLAT_BOLD, HookTitleStyle.CINEMATIC_PILL -> 10
            }
            val baseYawDeg = when (config.style) {
                HookTitleStyle.CINEMA_3D -> extSign * 15.5f
                HookTitleStyle.SUBTLE_3D -> if (abs(horizonPerspectiveYawDeg) > 1.5f) extSign * 6.5f else -6.5f
                HookTitleStyle.FLAT_BOLD, HookTitleStyle.CINEMATIC_PILL -> 0f
            }
            val basePitchDeg = HookTitleRenderer.resolveSurfaceAwareBasePitchDeg(config)

            val cardRect = if (config.style == HookTitleStyle.CINEMATIC_PILL) {
                val cardPadH = sceneTextSizePx * 0.40f
                val cardPadV = sceneTextSizePx * 0.24f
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
                horizonYInCanvas = resolvedHorizonYInCanvas,
                textSizePx = sceneTextSizePx,
                solidDepthPx = solidDepthPx,
                sliceCount = sliceCount,
                baseYawDeg = baseYawDeg,
                basePitchDeg = basePitchDeg,
                fillColorInt = fillColorInt,
                strokeColorInt = strokeColorInt,
                isDarkText = isDarkText,
                cardRect = cardRect,
                cardCornerRadius = sceneTextSizePx * 0.28f,
                glyphs = solidGlyphs,
                wordCount = totalWordCount,
                roomLighting = roomLighting,
            )
        }
    }
}
