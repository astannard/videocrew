package com.uppergrades.videoprodpro.domain

import kotlin.math.abs
import kotlin.math.min

/** Gallery filter chips. Some are worked out from the style itself, the rest come from tags. */
enum class HookStyleFilter(val label: String) {
    THREE_D("3D"),
    BEHIND_YOU("Behind you"),
    MINIMAL("Minimal"),
    BOLD("Bold"),
    PLAYFUL("Playful"),
    ELEGANT("Elegant"),
    RETRO("Retro"),
    STACKED("Stacked"),
    LIGHT("Light"),
    DARK("Dark"),
    COLOURFUL("Colourful"),
}

/**
 * One complete look from the style gallery: colours, font, title style, layout, size, position
 * and movement, applied together. [key] is stable (favourites and recents store it).
 */
data class HookTitleGalleryStyle(
    val key: String,
    val name: String,
    val description: String,
    val tags: Set<String>,
    val scheme: HookTitleColorScheme,
    val font: HookTitleFont,
    val style: HookTitleStyle,
    val layoutMode: HookTitleLayoutMode = HookTitleLayoutMode.STANDARD,
    val position: HookTitlePosition = HookTitlePosition.UPPER,
    val fontSizeScale: Float = 1.65f,
    val entrance: HookTitleEntranceTransition = HookTitleEntranceTransition.SOFT_FADE,
    val exit: HookTitleExitTransition = HookTitleExitTransition.FADE,
    val behindYou: Boolean = false,
    /** Colours of a look the person saved themselves; catalogue styles use [scheme] instead. */
    val savedFace: Long? = null,
    val savedSide: Long? = null,
    val savedOutline: Long? = null,
    val savedShadow: Long? = null,
    val isSavedLook: Boolean = false,
) {
    val faceArgb: Long get() = savedFace ?: scheme.faceArgb

    private fun applyColours(current: HookTitleConfig): HookTitleConfig =
        if (savedFace != null) {
            current.copy(
                textColorArgb = savedFace,
                sideColorArgb = savedSide,
                outlineColorArgb = savedOutline,
                shadowColorArgb = savedShadow,
            )
        } else {
            scheme.applyTo(current)
        }

    private fun coloursMatch(config: HookTitleConfig): Boolean =
        if (savedFace != null) {
            config.textColorArgb == savedFace && config.sideColorArgb == savedSide &&
                config.outlineColorArgb == savedOutline && config.shadowColorArgb == savedShadow
        } else {
            scheme.matches(config)
        }

    val filters: Set<HookStyleFilter> by lazy {
        buildSet {
            if (style == HookTitleStyle.CINEMA_3D || style == HookTitleStyle.SUBTLE_3D) add(HookStyleFilter.THREE_D)
            if (behindYou) add(HookStyleFilter.BEHIND_YOU)
            if (layoutMode == HookTitleLayoutMode.WORD_STACK) add(HookStyleFilter.STACKED)
            if ("minimal" in tags) add(HookStyleFilter.MINIMAL)
            if ("bold" in tags) add(HookStyleFilter.BOLD)
            if ("playful" in tags) add(HookStyleFilter.PLAYFUL)
            if ("elegant" in tags) add(HookStyleFilter.ELEGANT)
            if ("retro" in tags) add(HookStyleFilter.RETRO)
            if ("colourful" in tags) add(HookStyleFilter.COLOURFUL)
            add(if (HookTitleConfig.isDarkColor(faceArgb)) HookStyleFilter.DARK else HookStyleFilter.LIGHT)
        }
    }

    /** Applies the look but keeps the words, timing and on/off state the person already set. */
    fun applyTo(current: HookTitleConfig): HookTitleConfig = applyColours(current).copy(
        font = font,
        style = style,
        layoutMode = layoutMode,
        position = position,
        fontSizeScale = fontSizeScale.coerceIn(HookTitleConfig.MIN_FONT_SIZE_SCALE, HookTitleConfig.MAX_FONT_SIZE_SCALE),
        entranceTransition = entrance,
        exitTransition = exit,
        placeBehindPerson = if (behindYou) true else current.placeBehindPerson,
        castSubjectShadow = if (behindYou) true else current.castSubjectShadow,
    )

    fun matches(config: HookTitleConfig): Boolean =
        coloursMatch(config) &&
            config.font == font &&
            config.style == style &&
            config.layoutMode == layoutMode &&
            config.entranceTransition == entrance &&
            config.exitTransition == exit &&
            abs(config.fontSizeScale - fontSizeScale) < 0.08f

    /** Every word search looks at: name, description, tags, colour and font names. */
    internal val searchWords: List<String> by lazy {
        (listOf(name, description, if (isSavedLook) "" else scheme.label, font.label) + tags)
            .flatMap { HookTitleStyleSearch.tokenize(it) }
            .distinct()
    }
}

object HookTitleStyleCatalog {
    private val C3 = HookTitleStyle.CINEMA_3D
    private val S3 = HookTitleStyle.SUBTLE_3D
    private val FLAT = HookTitleStyle.FLAT_BOLD
    private val PILL = HookTitleStyle.CINEMATIC_PILL
    private val STACK = HookTitleLayoutMode.WORD_STACK
    private val FADE_IN = HookTitleEntranceTransition.SOFT_FADE
    private val DROP = HookTitleEntranceTransition.DROP_IN
    private val SNAP = HookTitleEntranceTransition.WALL_SNAP
    private val POP = HookTitleEntranceTransition.WORD_POP
    private val PEEL = HookTitleExitTransition.UNSTICK_DROP
    private val FADE_OUT = HookTitleExitTransition.FADE

    private fun s(
        key: String,
        name: String,
        description: String,
        tags: String,
        scheme: HookTitleColorScheme,
        font: HookTitleFont,
        style: HookTitleStyle,
        layout: HookTitleLayoutMode = HookTitleLayoutMode.STANDARD,
        position: HookTitlePosition = HookTitlePosition.UPPER,
        size: Float = 1.65f,
        entrance: HookTitleEntranceTransition = FADE_IN,
        exit: HookTitleExitTransition = FADE_OUT,
        behind: Boolean = false,
    ) = HookTitleGalleryStyle(
        key = key,
        name = name,
        description = description,
        tags = tags.split(' ').filter { it.isNotBlank() }.toSet(),
        scheme = scheme,
        font = font,
        style = style,
        layoutMode = layout,
        position = position,
        fontSizeScale = size,
        entrance = entrance,
        exit = exit,
        behindYou = behind,
    )

    val all: List<HookTitleGalleryStyle> = listOf(
        // Behind-you 3D looks
        s("behind_wall", "Behind the Wall", "Cream 3D letters standing behind you", "bold cinematic classic", HookTitleColorScheme.CLASSIC_CREAM, HookTitleFont.HEAVY_SANS, C3, size = 2.0f, entrance = SNAP, exit = PEEL, behind = true),
        s("giant_poster", "Giant Poster", "Huge white words filling the wall behind you", "bold loud big poster", HookTitleColorScheme.PURE_WHITE, HookTitleFont.ANTON, C3, position = HookTitlePosition.CENTER, size = 3.2f, entrance = POP, exit = PEEL, behind = true),
        s("poster_stack", "Poster Stack", "Stacked full-width words behind you", "bold poster loud", HookTitleColorScheme.PURE_WHITE, HookTitleFont.BEBAS, C3, layout = STACK, position = HookTitlePosition.CENTER, entrance = POP, exit = PEEL, behind = true),
        s("exam_alert", "Exam Alert", "White and red warning-style 3D block", "exam school revision test warning bold loud", HookTitleColorScheme.EXAM_RED, HookTitleFont.ARCHIVO_BLACK, C3, size = 2.0f, entrance = SNAP, exit = PEEL, behind = true),
        s("gold_block", "Gold Block", "Warm gold 3D letters with a heavy drop", "premium luxury cinematic bold", HookTitleColorScheme.GOLD_RUSH, HookTitleFont.ANTON, C3, size = 2.2f, entrance = DROP, exit = PEEL, behind = true),
        s("chrome_wall", "Chrome Wall", "Brushed silver 3D behind you", "metal tech cinematic sleek", HookTitleColorScheme.SILVER_CHROME, HookTitleFont.RUSSO, C3, size = 2.0f, entrance = SNAP, exit = PEEL, behind = true),
        s("hazard_stack", "Hazard Stack", "Yellow and black stacked warning", "warning loud bold attention", HookTitleColorScheme.HAZARD, HookTitleFont.ANTON, C3, layout = STACK, position = HookTitlePosition.CENTER, entrance = POP, exit = PEEL, behind = true),
        s("royal_wall", "Royal Wall", "White on deep blue 3D", "bold trust corporate", HookTitleColorScheme.ROYAL_BLUE, HookTitleFont.POPPINS_BLACK, C3, size = 1.9f, entrance = SNAP, exit = PEEL, behind = true),
        s("forest_wall", "Forest Wall", "Pale green 3D on deep green", "nature calm outdoors", HookTitleColorScheme.FOREST, HookTitleFont.ARCHIVO_BLACK, C3, size = 1.9f, entrance = SNAP, exit = PEEL, behind = true),
        s("fire_drop", "Fire Drop", "Red 3D letters that drop in", "loud bold urgent", HookTitleColorScheme.FIRE_TRUCK, HookTitleFont.BEBAS, C3, size = 2.4f, entrance = DROP, exit = PEEL, behind = true),

        // Front 3D looks
        s("cinema_drop", "Cinema Drop", "Gold 3D that lands and peels away", "cinematic movie trailer warm", HookTitleColorScheme.GOLD_RUSH, HookTitleFont.HEAVY_SANS, C3, entrance = SNAP, exit = PEEL),
        s("arcade", "Arcade", "Yellow and blue game-style 3D", "game playful retro colourful fun", HookTitleColorScheme.ARCADE, HookTitleFont.BUNGEE, C3, size = 1.6f, entrance = POP, exit = PEEL),
        s("retro_80s", "Retro 80s", "Pink and cyan synthwave block", "retro 80s colourful neon synthwave", HookTitleColorScheme.RETRO_80S, HookTitleFont.MONOTON, C3, size = 1.5f, entrance = SNAP),
        s("comic_pop", "Comic Pop", "Comic-book yellow with blue depth", "playful comic fun colourful kids", HookTitleColorScheme.ARCADE, HookTitleFont.BANGERS, C3, size = 1.9f, entrance = POP, exit = PEEL),
        s("bubblegum", "Bubblegum", "Pink rounded 3D letters", "playful fun cute colourful", HookTitleColorScheme.BUBBLEGUM, HookTitleFont.TITAN, C3, size = 1.7f, entrance = POP, exit = PEEL),
        s("toxic", "Toxic", "Acid green on purple depth", "playful gaming loud colourful", HookTitleColorScheme.TOXIC, HookTitleFont.LUCKIEST, C3, size = 1.8f, entrance = POP, exit = PEEL),
        s("tangerine_pop", "Tangerine Pop", "Bright orange chunky 3D", "playful warm colourful fun", HookTitleColorScheme.TANGERINE, HookTitleFont.TITAN, C3, size = 1.7f, entrance = DROP, exit = PEEL),
        s("military", "Stencil Ops", "Steel stencil letters", "army tough gaming action bold", HookTitleColorScheme.STEEL, HookTitleFont.BLACK_OPS, C3, size = 1.7f, entrance = SNAP, exit = PEEL),
        s("ocean_deep", "Ocean Deep", "Sky blue with deep sea depth", "calm cool water travel", HookTitleColorScheme.OCEAN, HookTitleFont.RIGHTEOUS, S3, size = 1.6f),
        s("ice_cold", "Ice Cold", "Frosty white-blue 3D", "cool winter clean", HookTitleColorScheme.ICE, HookTitleFont.RUSSO, C3, size = 1.7f, entrance = SNAP),
        s("grape_soda", "Grape Soda", "Lilac letters with purple depth", "playful colourful sweet", HookTitleColorScheme.GRAPE, HookTitleFont.SHRIKHAND, C3, size = 1.6f, entrance = POP),
        s("copper_slab", "Copper Slab", "Copper slab serif with warm depth", "vintage warm rustic", HookTitleColorScheme.COPPER, HookTitleFont.ALFA_SLAB, C3, size = 1.6f, entrance = DROP, exit = PEEL),

        // Clean and subtle
        s("clean_editorial", "Clean Editorial", "Crisp cream text with a soft edge", "minimal clean calm professional", HookTitleColorScheme.CLASSIC_CREAM, HookTitleFont.HEAVY_SANS, S3, size = 1.3f),
        s("plain_white", "Plain White", "Simple white text, nothing extra", "minimal clean simple calm", HookTitleColorScheme.PURE_WHITE, HookTitleFont.POPPINS_BLACK, FLAT, size = 1.3f),
        s("ink", "Ink", "Black text for bright, light backgrounds", "minimal clean dark simple", HookTitleColorScheme.INK_BLACK, HookTitleFont.ARCHIVO_BLACK, FLAT, size = 1.3f),
        s("condensed_news", "Newsroom", "Tall condensed headline", "news minimal serious professional", HookTitleColorScheme.PURE_WHITE, HookTitleFont.BEBAS, S3, size = 1.6f),
        s("midnight_card", "Midnight Card", "Navy card with crisp white type", "minimal clean professional calm", HookTitleColorScheme.MIDNIGHT, HookTitleFont.HEAVY_SANS, PILL, size = 1.2f),
        s("mono_code", "Terminal", "Monospace text like code on a screen", "tech coding computer minimal", HookTitleColorScheme.LIME_PUNCH, HookTitleFont.RUBIK_MONO, FLAT, size = 1.1f),
        s("steel_card", "Steel Card", "Slate card, condensed caps", "minimal professional serious", HookTitleColorScheme.STEEL, HookTitleFont.CONDENSED, PILL, size = 1.3f),
        s("mint_clean", "Mint Clean", "Fresh mint with a light edge", "calm fresh clean minimal", HookTitleColorScheme.MINT_FRESH, HookTitleFont.RIGHTEOUS, S3, size = 1.4f),

        // Teacher and school
        s("chalkboard", "Chalkboard", "Chalk-white letters on green", "teacher school exam classroom education", HookTitleColorScheme.CHALKBOARD, HookTitleFont.MARKER, S3, size = 1.6f),
        s("marker_notes", "Marker Notes", "Hand-written marker look", "teacher school handwritten notes revision", HookTitleColorScheme.PURE_WHITE, HookTitleFont.MARKER, FLAT, size = 1.5f, entrance = POP),
        s("revision_red", "Revision Red", "Bold red and white exam headline", "exam school test revision teacher bold", HookTitleColorScheme.EXAM_RED, HookTitleFont.POPPINS_BLACK, S3, size = 1.6f, entrance = SNAP),
        s("study_card", "Study Card", "Calm blue card for lesson titles", "teacher school lesson calm education", HookTitleColorScheme.ROYAL_BLUE, HookTitleFont.HEAVY_SANS, PILL, size = 1.3f),

        // Elegant and script
        s("luxury_serif", "Luxury Serif", "Gold fashion-magazine serif", "elegant luxury fashion premium", HookTitleColorScheme.GOLD_RUSH, HookTitleFont.ABRIL, S3, size = 1.6f),
        s("rose_script", "Rose Script", "Rose gold flowing script", "elegant wedding beauty soft romantic", HookTitleColorScheme.ROSE_GOLD, HookTitleFont.PACIFICO, S3, size = 1.5f),
        s("vintage_sign", "Vintage Sign", "Old shop-sign script on paper tones", "retro vintage rustic warm", HookTitleColorScheme.VINTAGE_PAPER, HookTitleFont.LOBSTER, C3, size = 1.6f, entrance = DROP),
        s("coffee_house", "Coffee House", "Warm latte serif", "cosy cafe food warm calm vintage", HookTitleColorScheme.COFFEE, HookTitleFont.ALFA_SLAB, S3, size = 1.5f),
        s("brush_lavender", "Lavender Brush", "Soft brush lettering", "calm soft handwritten elegant", HookTitleColorScheme.LAVENDER, HookTitleFont.BRUSH, S3, size = 1.6f),
        s("sunset_script", "Sunset Script", "Peach and orange retro script", "retro warm summer travel", HookTitleColorScheme.SUNSET, HookTitleFont.SHRIKHAND, C3, size = 1.6f, entrance = DROP),

        // Neon and loud
        s("neon_sign", "Neon Sign", "Cyan and magenta glow", "neon glow night electric colourful", HookTitleColorScheme.NEON_POP, HookTitleFont.MONOTON, S3, size = 1.5f),
        s("neon_block", "Neon Block", "Electric cyan block letters", "neon loud gaming electric colourful bold", HookTitleColorScheme.NEON_POP, HookTitleFont.BUNGEE, C3, size = 1.7f, entrance = POP, exit = PEEL),
        s("hot_pink_stack", "Hot Pink Stack", "White words stacked on hot pink depth", "loud bold colourful poster", HookTitleColorScheme.HOT_PINK, HookTitleFont.ANTON, C3, layout = STACK, position = HookTitlePosition.CENTER, entrance = POP, exit = PEEL),
        s("blood_orange", "Blood Orange", "Fiery orange with dark red depth", "loud bold dramatic warm", HookTitleColorScheme.BLOOD_ORANGE, HookTitleFont.ARCHIVO_BLACK, C3, size = 1.9f, entrance = DROP, exit = PEEL),
        s("lime_shout", "Lime Shout", "Lime green chunky shout", "loud bold colourful fresh", HookTitleColorScheme.LIME_PUNCH, HookTitleFont.LUCKIEST, C3, size = 1.9f, entrance = POP, exit = PEEL),
    )

    fun byKey(key: String?): HookTitleGalleryStyle? = all.firstOrNull { it.key == key }

    fun matching(config: HookTitleConfig): HookTitleGalleryStyle? = all.firstOrNull { it.matches(config) }
}

/** Offline search over the gallery: everyday words, synonyms and small typos. */
object HookTitleStyleSearch {
    private val SYNONYMS: Map<String, List<String>> = mapOf(
        "loud" to listOf("bold", "big", "poster", "shout"),
        "big" to listOf("bold", "poster", "giant", "loud"),
        "punchy" to listOf("bold", "loud"),
        "strong" to listOf("bold"),
        "calm" to listOf("minimal", "clean", "soft"),
        "quiet" to listOf("minimal", "calm", "soft"),
        "simple" to listOf("minimal", "clean", "plain"),
        "subtle" to listOf("minimal", "clean", "soft"),
        "plain" to listOf("minimal", "simple"),
        "teacher" to listOf("school", "exam", "classroom", "education", "lesson"),
        "teaching" to listOf("teacher", "school", "lesson"),
        "school" to listOf("teacher", "exam", "classroom"),
        "exam" to listOf("school", "test", "revision"),
        "exams" to listOf("exam"),
        "study" to listOf("revision", "school", "lesson"),
        "maths" to listOf("school", "exam"),
        "neon" to listOf("glow", "electric"),
        "glow" to listOf("neon"),
        "fun" to listOf("playful"),
        "funny" to listOf("playful", "comic"),
        "cute" to listOf("playful"),
        "kids" to listOf("playful", "comic"),
        "fancy" to listOf("elegant", "luxury"),
        "classy" to listOf("elegant", "luxury"),
        "posh" to listOf("elegant", "luxury"),
        "luxury" to listOf("elegant", "gold", "premium"),
        "handwritten" to listOf("marker", "brush", "script"),
        "handwriting" to listOf("handwritten"),
        "script" to listOf("handwritten", "elegant"),
        "old" to listOf("vintage", "retro"),
        "80s" to listOf("retro", "synthwave"),
        "eighties" to listOf("80s", "retro"),
        "gaming" to listOf("game", "arcade"),
        "game" to listOf("gaming", "arcade"),
        "tech" to listOf("coding", "computer"),
        "business" to listOf("professional", "corporate"),
        "serious" to listOf("professional", "news"),
        "movie" to listOf("cinematic", "trailer"),
        "film" to listOf("cinematic", "movie"),
        "warning" to listOf("hazard", "alert"),
        "urgent" to listOf("warning", "alert"),
        "colorful" to listOf("colourful"),
        "bright" to listOf("colourful", "neon"),
        "3d" to listOf("cinematic"),
        "behind" to listOf("wall"),
        "grey" to listOf("silver", "steel", "slate"),
        "gray" to listOf("grey"),
        "purple" to listOf("grape", "lavender", "lilac"),
        "pink" to listOf("bubblegum", "rose"),
        "orange" to listOf("tangerine", "sunset", "copper"),
        "yellow" to listOf("hazard", "gold", "arcade"),
        "blue" to listOf("ocean", "royal", "ice", "sky", "navy"),
        "green" to listOf("forest", "lime", "mint", "chalkboard"),
        "black" to listOf("ink"),
        "brown" to listOf("coffee", "copper"),
    )

    private val STOP_WORDS = setOf("and", "the", "a", "an", "with", "of", "on", "in", "for", "to", "style", "look", "text")

    fun tokenize(text: String): List<String> =
        text.lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.isNotBlank() && it !in STOP_WORDS }

    /**
     * Styles ranked by how well they match [query]. Every word has to match something (a
     * synonym or a near spelling counts); if no style matches every word, the best partial
     * matches are returned instead so the grid is never empty for a typo-heavy search.
     */
    fun search(
        query: String,
        styles: List<HookTitleGalleryStyle> = HookTitleStyleCatalog.all,
    ): List<HookTitleGalleryStyle> {
        val words = tokenize(query)
        if (words.isEmpty()) return styles
        val scored = styles.map { style ->
            val perWord = words.map { wordScore(it, style) }
            Triple(style, perWord.count { it > 0.0 }, perWord.sum())
        }
        val full = scored.filter { it.second == words.size }
        val pool = if (full.isNotEmpty()) full else scored.filter { it.second > 0 }
        return pool.sortedWith(compareByDescending<Triple<HookTitleGalleryStyle, Int, Double>> { it.second }.thenByDescending { it.third })
            .map { it.first }
    }

    private fun wordScore(word: String, style: HookTitleGalleryStyle): Double {
        val nameWords = tokenize(style.name)
        val direct = bestMatch(word, style, nameWords)
        if (direct > 0.0) return direct
        val synonyms = SYNONYMS[word].orEmpty()
        return synonyms.maxOfOrNull { bestMatch(it, style, nameWords) * 0.5 } ?: 0.0
    }

    private fun bestMatch(word: String, style: HookTitleGalleryStyle, nameWords: List<String>): Double {
        var best = 0.0
        for (candidate in style.searchWords) {
            val quality = when {
                candidate == word -> 1.0
                word.length >= 3 && candidate.startsWith(word) -> 0.6
                word.length >= 4 && editDistance(word, candidate) <= (if (word.length >= 7) 2 else 1) -> 0.3
                else -> 0.0
            }
            if (quality > 0.0) {
                val weight = when {
                    candidate in nameWords -> 3.0
                    candidate in style.tags -> 2.0
                    else -> 1.0
                }
                best = maxOf(best, quality * weight)
            }
        }
        return best
    }

    internal fun editDistance(a: String, b: String): Int {
        if (abs(a.length - b.length) > 2) return 3
        val prev = IntArray(b.length + 1) { it }
        val cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = min(min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
            }
            System.arraycopy(cur, 0, prev, 0, cur.size)
        }
        return prev[b.length]
    }
}
