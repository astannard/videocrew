package com.uppergrades.videoprodpro.domain

import com.uppergrades.videoprodpro.data.CueMarker
import com.uppergrades.videoprodpro.data.ShotTransition
import com.uppergrades.videoprodpro.data.TimelineAction
import com.uppergrades.videoprodpro.data.TimelineActionType
import com.uppergrades.videoprodpro.data.TransitionCatalog
import kotlin.math.max
import kotlin.math.roundToLong

data class ParsedScript(
    val title: String?,
    val spokenScript: String,
    val startDirections: List<String>,
    val endDirections: List<String>,
    val cueMarkers: List<CueMarker>,
    val topic: String? = null,
    val targetFileName: String? = null,
    val initialCameraFront: Boolean? = null,
    val initialZoomRatio: Float? = null,
    val targetWpmOverride: Int? = null,
    val startHoldSeconds: Float = 0f,
    val endHoldSeconds: Float = 0f,
    val preserveSilence: Boolean = false,
    val timelineActions: List<TimelineAction> = emptyList(),
    val voiceId: String? = null,
    val defaultHookText: String? = null,
    /** AI-written on-screen hook title options (frontmatter `hook_titles: A | B | C`). */
    val hookTitleOptions: List<String> = emptyList(),
    /** AI's view on whether this opening suits an on-screen title (`hook_title_fit: yes|no`). */
    val hookTitleFit: Boolean? = null,
)

data class ParsedShot(
    val shotId: String,
    val shotNumber: Int,
    val totalShots: Int,
    val parentSceneTitle: String?,
    val shotTitle: String?,
    val displayTitle: String,
    val standaloneRawScript: String,
    val parsedScript: ParsedScript,
)

object ScriptMarkupParser {

    private val frontmatterRegex = Regex("""^\s*---\s*\r?\n([\s\S]*?)\r?\n---\s*(?:\r?\n|$)""")
    private val bannerTitleRegex = Regex("""^\s*={3,}\s*(.+?)\s*={3,}\s*$""")
    private val bannerDividerRegex = Regex("""^\s*={5,}\s*$""")
    private val headerKeyValueRegex = Regex("""^\s*(Topic|Target\s+Video\s+File|Output|Camera|Zoom|WPM|Title|Scene)\s*:\s*(.+?)\s*$""", RegexOption.IGNORE_CASE)

    private val dashedSectionHeaderRegex = Regex(
        """(?m)^[ \t]*-{5,}[ \t]*\n[ \t]*([^\n]+?)[ \t]*\n[ \t]*-{5,}[ \t]*(?:\n|$)""",
    )

    private val h1Regex = Regex("""^\s*#\s+(.+?)\s*#*\s*$""")
    private val mdHeadingPrefixRegex = Regex("""^\s*#{1,6}\s+""")
    private val mdBlockquoteRegex = Regex("""^\s*>\s?""")
    private val mdBoldItalicRegex = Regex("""(\*\*\*|___)(.+?)\1""")
    private val mdBoldRegex = Regex("""(\*\*|__)(.+?)\1""")
    private val mdItalicRegex = Regex("""(?<!\w)([*_])(.+?)\1(?!\w)""")
    private val mdInlineCodeRegex = Regex("""`([^`]+)`""")
    private val mdLinkRegex = Regex("""\[([^\]]+)]\([^)]+\)""")

    // Unified scanner for:
    // 1) Self-closing (<tag ... />) or paired (<tag ...>body</tag>) VPML HTML-like tags
    // 2) Explicit legacy <!-- START|END|CUE|DIR|DIRECTION: ... -->
    // 3) Explicit legacy [START|END|CUE|DIR|DIRECTION: ...]
    // 4) Standalone/bare bracketed stage directions [LOOK DIRECTLY INTO THE CAMERA...] (not Markdown links)
    private val unifiedTagRegex = Regex(
        """<([a-z][a-z0-9-]*)\b([^>]*?)(?:/>|>([\s\S]*?)</\1>)""" +
            """|<!--\s*(START|END|CUE|DIR|DIRECTION)\s*:\s*([\s\S]*?)\s*-->""" +
            """|\[\s*(START|END|CUE|DIR|DIRECTION)\s*:\s*([^\]]+?)\s*]""" +
            """|\[([^\]]+?)\](?!\s*\()""",
        RegexOption.IGNORE_CASE,
    )

    private val shotBlockRegex = Regex(
        """<shot\b([^>]*)>([\s\S]*?)</shot>""",
        RegexOption.IGNORE_CASE,
    )
    private val shotTagStripRegex = Regex("""</?shot\b[^>]*>""", RegexOption.IGNORE_CASE)

    private val htmlAttributeRegex = Regex("""([a-zA-Z0-9_-]+)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s"'/>]+))""")
    private val durationSecondsRegex = Regex("""(\d+(?:\.\d+)?)\s*(?:s|sec|secs|second|seconds)\b""", RegexOption.IGNORE_CASE)
    private val zoomNumberRegex = Regex("""(\d+(?:\.\d+)?)\s*x?""", RegexOption.IGNORE_CASE)

    private val knownSpecialHtmlTags = setOf("zoom", "camera", "hold", "dir", "gimbal", "shot")

    private val builtInTransitions: Map<String, ShotTransition> = listOf(
        ShotTransition("punch-in", "punch-in", "<punch-in />", "The 20% Punch-In", listOf("20% Punch-In", "Zoom In"), "Hold steady at 1x (or 1.5x).", "Cut directly to 1.5x–2x on the same axis.", "Emphasis, punchlines, or mid-sentence splits."),
        ShotTransition("pull-back", "pull-back", "<pull-back />", "The Context Pull-Back", listOf("Context Pull-Back", "Zoom Out"), "End tight (Close-Up) or lean back slightly.", "Cut to Wide (0.5x) or Medium (1x).", "Resetting visual energy or introducing a new idea."),
        ShotTransition("angle-30", "angle-30", "<angle-30 />", "Angle Change (30° Rule)", listOf("30-Degree Rule", "Angle Cut", "Angle Change"), "Keep looking into the lens right to the last word.", "Camera setup: move the camera round to one side (about a big step sideways if it's 2 m away) and aim it back at you. Then just look into the lens as normal.", "Stops the cut looking like a glitchy jump between two near-identical shots."),
        ShotTransition("high-low", "high-low", "<high-low />", "High-to-Low Angle Shift", listOf("High-to-Low", "Angle Shift", "Hero Angle"), "End at eye-level.", "Cut to a slightly lower (hero) or higher angle.", "Shifting tone or authority."),
        ShotTransition("look-off", "look-off", "<look-off />", "Look-Off Cut", listOf("Look-Off Cut", "Glance Cut"), "Glance sharply off-camera left or right.", "Start filmed from that exact side, looking into the lens.", "Conversational asides, contrasts, or quick pivots."),
        ShotTransition("look-down-up", "look-down-up", "<look-down-up />", "The Look Down / Up", listOf("Look Down", "Look Up"), "Look down (at a desk, phone, or notes).", "Start from a new angle looking back up into the lens.", "Transitioning from a problem to a solution."),
        ShotTransition("turn-to-cam", "turn-to-cam", "<turn-to-cam />", "Turn-to-Camera", listOf("Turn-to-Camera", "Shoulder Turn"), "Turn shoulders 45°–90° away from the lens.", "Start positioned facing the new angle, turning head to meet the lens.", "Shifting to a new step or key point."),
        ShotTransition("nod-cut", "nod-cut", "<nod-cut />", "The Nod Reset", listOf("Nod Reset", "Nod"), "Give a single deliberate nod on the final word.", "Clean cut to a new framing/angle with a relaxed expression.", "Wrapping up a point warmly without a jarring cut."),
        ShotTransition("step-in", "step-in", "<step-in />", "The Step-In / Lean-In", listOf("Lean-In", "Step-In"), "Take one step or lean toward the camera.", "Start already settled in a tighter framing (e.g., 1.5x).", "Calls to action or drawing the viewer in."),
        ShotTransition("exit-enter", "exit-enter", "<exit-enter />", "Frame Exit / Entry", listOf("Frame Exit", "Walk Out Walk In"), "Walk out of frame to the right.", "Start with an empty frame (0.5s), then walk in from the left.", "High-energy pacing or location changes."),
        ShotTransition("prop-cut", "prop-cut", "<prop-cut />", "Prop / Gesture Interaction", listOf("Prop Interaction", "Gesture Cut"), "Pick up, put down, or point to an object (or mime an action like setting a phone aside).", "Start mid-action or from a closer angle on the gesture/prop.", "Demonstrating physical steps or instructions."),
        ShotTransition("sit-stand", "sit-stand", "<sit-stand />", "Sit / Stand Transition", listOf("Sit / Stand", "Stand Up"), "Begin standing up or sitting down on the final word.", "Complete the motion from a new angle/framing.", "Major section changes in longer videos."),
        ShotTransition("hand-wipe", "hand-wipe", "<hand-wipe />", "Hand / Object Wipe", listOf("Object Wipe", "Lens Wipe"), "Move your palm (or an object) across the lens to black out the frame.", "Pull your hand away from the lens to reveal a new angle or framing.", "Moving from the hook into the main body, or big topic shifts."),
        ShotTransition("whip-pan", "whip-pan", "<whip-pan />", "Whip Pan", listOf("Swish Pan"), "Quickly pan the camera left or right on the final word.", "Start with a fast pan from the opposite direction, landing on your face.", "Fast-paced handheld or gimbal vlogs."),
        ShotTransition("tilt-up", "tilt-up", "<tilt-up />", "Tilt-to-Sky / Ceiling", listOf("Tilt-to-Sky", "Tilt to Ceiling", "Sky Tilt"), "Tilt the camera up to the ceiling or sky.", "Start tilted up, then tilt down to reveal yourself in a new spot.", "Changing locations or introducing a product/brand reveal."),
    ).associateBy { it.tag }

    private data class PendingTimelineEvent(
        val rawOffset: Int,
        val wordIndex: Int,
        val type: TimelineActionType,
        val label: String,
        val transitionTag: String? = null,
        val transitionRole: String? = null,
        val direction: String? = null,
        val iconHint: String? = null,
        val zoomRatio: Float? = null,
        val durationMs: Long = 0L,
        val easeInOut: Boolean = true,
        val tone: String? = null,
        val endOfClip: Boolean = false,
        val alsoCueText: String? = null,
        val bareStageDirection: Boolean = false,
    )

    /**
     * Parses a VPML v1.1 multi-shot scene file containing one or more `<shot ...>...</shot>` sections.
     * Returns an empty list if the document does not contain any `<shot>` sections (callers should
     * then treat the document as a standard single-shot scene via [parse]).
     */
    fun parseMultiShot(
        rawInput: String,
        fallbackSceneTitle: String? = null,
        transitionCatalog: TransitionCatalog? = null,
    ): List<ParsedShot> {
        val normalized = rawInput.replace("\r\n", "\n").replace("\r", "\n")
        val shotMatches = shotBlockRegex.findAll(normalized).toList()
        if (shotMatches.isEmpty()) return emptyList()

        // Extract scene-level header metadata from the preamble before the first <shot>
        val preamble = normalized.substring(0, shotMatches.first().range.first)
        val sceneHeader = parse(preamble, transitionCatalog)
        val resolvedSceneTitle = sceneHeader.title?.takeIf { it.isNotBlank() }
            ?: fallbackSceneTitle?.takeIf { it.isNotBlank() }
        val totalShots = shotMatches.size

        return shotMatches.mapIndexed { idx, match ->
            val shotNumber = idx + 1
            val attrs = parseAttributes(match.groupValues[1])
            val innerBody = match.groupValues[2].trimIndent().trim()

            val shotId = attrs["id"]?.takeIf { it.isNotBlank() } ?: shotNumber.toString()
            val shotTitle = attrs["title"]?.takeIf { it.isNotBlank() }
            val shotTopic = attrs["topic"]?.takeIf { it.isNotBlank() } ?: sceneHeader.topic
            val shotCameraFront = (attrs["camera"] ?: attrs["lens"])?.let(::parseCameraLens)
                ?: sceneHeader.initialCameraFront
            val shotZoom = (attrs["zoom"] ?: attrs["initial_zoom"])?.let(::parseZoomRatio)
                ?: sceneHeader.initialZoomRatio
            val shotWpm = (attrs["wpm"] ?: attrs["target_wpm"])?.toIntOrNull()
                ?: sceneHeader.targetWpmOverride
            val shotPreserveSilence = parsePreserveSilenceAttr(attrs) ?: sceneHeader.preserveSilence

            val explicitOutput = (attrs["output"] ?: attrs["file"] ?: attrs["target_file"])
                ?.takeIf { it.isNotBlank() }
            val resolvedOutput = explicitOutput?.let(::ensureMp4Extension)
                ?: deriveSequentialShotFileName(
                    parentOutputFileName = sceneHeader.targetFileName,
                    shotId = shotId,
                    shotNumber = shotNumber,
                )

            val displayTitle = buildString {
                if (resolvedSceneTitle != null) {
                    append(resolvedSceneTitle)
                    append(" · ")
                }
                append("Shot ")
                append(shotId)
                if (shotTitle != null) {
                    append(": ")
                    append(shotTitle)
                }
            }

            val standaloneRaw = buildStandaloneShotRawScript(
                title = displayTitle,
                topic = shotTopic,
                outputFileName = resolvedOutput,
                cameraFront = shotCameraFront,
                zoomRatio = shotZoom,
                wpm = shotWpm,
                preserveSilence = shotPreserveSilence,
                voiceId = sceneHeader.voiceId,
                defaultHookText = sceneHeader.defaultHookText,
                hookTitleOptions = sceneHeader.hookTitleOptions,
                hookTitleFit = sceneHeader.hookTitleFit,
                body = innerBody,
            )
            val parsedShot = parse(standaloneRaw, transitionCatalog)

            ParsedShot(
                shotId = shotId,
                shotNumber = shotNumber,
                totalShots = totalShots,
                parentSceneTitle = resolvedSceneTitle,
                shotTitle = shotTitle,
                displayTitle = displayTitle,
                standaloneRawScript = standaloneRaw,
                parsedScript = parsedShot,
            )
        }
    }

    fun parse(
        rawInput: String,
        transitionCatalog: TransitionCatalog? = null,
    ): ParsedScript {
        var remaining = rawInput.replace("\r\n", "\n").replace("\r", "\n")
        // Strip stray <shot> wrapper tags if a multi-shot file is ever passed into single-shot parse()
        if (shotTagStripRegex.containsMatchIn(remaining)) {
            remaining = shotTagStripRegex.replace(remaining, "\n")
        }
        var title: String? = null
        var topic: String? = null
        var targetFileName: String? = null
        var initialCameraFront: Boolean? = null
        var initialZoomRatio: Float? = null
        var targetWpmOverride: Int? = null
        var startHoldSeconds = 0f
        var endHoldSeconds = 0f
        var preserveSilence = false
        var voiceId: String? = null
        var defaultHookText: String? = null
        var hookTitleOptions: List<String> = emptyList()
        var hookTitleFit: Boolean? = null

        val startDirections = mutableListOf<String>()
        val endDirections = mutableListOf<String>()

        // 1. Parse optional YAML frontmatter block
        val fmMatch = frontmatterRegex.find(remaining)
        if (fmMatch != null) {
            val fmBody = fmMatch.groupValues[1]
            for (line in fmBody.lines()) {
                val idx = line.indexOf(':')
                if (idx <= 0) continue
                val key = line.substring(0, idx).trim().lowercase()
                val value = line.substring(idx + 1).trim().trim('"', '\'').decodeHtmlEntities()
                if (value.isBlank()) continue
                when (key) {
                    "title", "scene" -> if (title == null) title = value
                    "topic", "subject" -> if (topic == null) topic = value
                    "voice", "voice_id", "script_voice" -> if (voiceId == null) voiceId = value
                    "hook_titles", "hook-titles", "hook_title_options" -> {
                        if (hookTitleOptions.isEmpty()) {
                            hookTitleOptions = value.split('|')
                                .map { it.trim().trim('"', '\'').take(HookTitleConfig.MAX_CHARS).trim() }
                                .filter { it.isNotBlank() }
                                .distinct()
                                .take(4)
                        }
                    }
                    "hook_title_fit", "hook-title-fit" -> {
                        hookTitleFit = when (value.lowercase()) {
                            "yes", "true", "y" -> true
                            "no", "false", "n" -> false
                            else -> hookTitleFit
                        }
                    }
                    "hook_title", "hook-title", "hook_text", "hook-text", "hook" -> {
                        if (defaultHookText == null) {
                            defaultHookText = value.take(HookTitleConfig.MAX_CHARS).trim()
                        }
                    }
                    "output", "target_file", "target_video_file", "target video file", "file" -> {
                        if (targetFileName == null) targetFileName = value
                    }
                    "camera", "lens" -> initialCameraFront = parseCameraLens(value)
                    "zoom", "initial_zoom" -> initialZoomRatio = parseZoomRatio(value)
                    "wpm", "target_wpm" -> targetWpmOverride = value.toIntOrNull()
                    "silence", "keep_silence", "keep-silence", "preserve_silence" -> {
                        parseKeepSilenceValue(value)?.let { preserveSilence = it }
                    }
                    "crop", "auto_crop", "auto-crop" -> {
                        parseBooleanFlag(value)?.let { preserveSilence = !it }
                    }
                    "start", "start_direction", "start_directions" -> startDirections.add(value)
                    "end", "end_direction", "end_directions" -> endDirections.add(value)
                }
            }
            remaining = remaining.substring(fmMatch.range.last + 1)
        }

        // 2. Parse optional legacy `=== TITLE ===` / `Topic:` / `Target Video File:` / `=====` header block
        val remainingLines = remaining.lines().toMutableList()
        var headerScanIdx = 0
        while (headerScanIdx < remainingLines.size && remainingLines[headerScanIdx].isBlank()) {
            headerScanIdx++
        }
        if (headerScanIdx < remainingLines.size &&
            (bannerTitleRegex.matches(remainingLines[headerScanIdx]) ||
                headerKeyValueRegex.matches(remainingLines[headerScanIdx]))
        ) {
            val consumedIndices = mutableSetOf<Int>()
            var i = headerScanIdx
            while (i < remainingLines.size) {
                val line = remainingLines[i]
                val trimmed = line.trim()
                if (trimmed.isEmpty()) {
                    if (consumedIndices.isNotEmpty()) break
                    i++
                    continue
                }
                val bannerMatch = bannerTitleRegex.matchEntire(trimmed)
                val kvMatch = headerKeyValueRegex.matchEntire(trimmed)
                when {
                    bannerMatch != null -> {
                        if (title == null) {
                            title = cleanBannerTitle(bannerMatch.groupValues[1])
                        }
                        consumedIndices.add(i)
                    }
                    bannerDividerRegex.matches(trimmed) -> {
                        consumedIndices.add(i)
                        break
                    }
                    kvMatch != null -> {
                        val key = kvMatch.groupValues[1].trim().lowercase()
                        val value = kvMatch.groupValues[2].trim()
                        when (key) {
                            "title", "scene" -> if (title == null) title = value
                            "topic" -> if (topic == null) topic = value
                            "target video file", "output" -> if (targetFileName == null) targetFileName = value
                            "camera" -> initialCameraFront = parseCameraLens(value)
                            "zoom" -> initialZoomRatio = parseZoomRatio(value)
                            "wpm" -> targetWpmOverride = value.toIntOrNull()
                        }
                        consumedIndices.add(i)
                    }
                    else -> break
                }
                i++
            }
            if (consumedIndices.isNotEmpty()) {
                val kept = remainingLines.filterIndexed { idx, _ -> idx !in consumedIndices }
                remaining = kept.joinToString("\n")
            }
        }

        // 3. Check for structured dashed sections (e.g. SPEAK THIS / VISUAL / FRAMING NOTE)
        val sectionMatches = dashedSectionHeaderRegex.findAll(remaining).toList()
        val hasSpeakSection = sectionMatches.any { isSpeakSectionHeader(it.groupValues[1]) }

        if (hasSpeakSection) {
            val spokenParts = mutableListOf<String>()
            for (i in sectionMatches.indices) {
                val match = sectionMatches[i]
                val header = match.groupValues[1].trim()
                val bodyStart = match.range.last + 1
                val bodyEnd = if (i + 1 < sectionMatches.size) {
                    sectionMatches[i + 1].range.first
                } else {
                    remaining.length
                }
                val body = remaining.substring(bodyStart, bodyEnd).trim()
                if (body.isEmpty()) continue

                when {
                    isSpeakSectionHeader(header) -> spokenParts.add(body)
                    isEndDirectionHeader(header) -> endDirections.add(normalizeSingleBlock(body))
                    isStartOrVisualDirectionHeader(header) -> startDirections.add(normalizeSingleBlock(body))
                }
            }
            remaining = spokenParts.joinToString("\n\n")
        } else {
            // 4. Extract optional Markdown H1 title if the first non-blank, non-tag line is `# Title`
            val lines = remaining.lines().toMutableList()
            val firstContentIdx = lines.indexOfFirst { line ->
                val trimmed = line.trim()
                trimmed.isNotEmpty() && !isPureTagLine(trimmed)
            }
            if (firstContentIdx >= 0) {
                val h1Match = h1Regex.matchEntire(lines[firstContentIdx])
                if (h1Match != null) {
                    if (title == null) {
                        title = cleanInlineMarkdown(h1Match.groupValues[1]).trim()
                    }
                    lines.removeAt(firstContentIdx)
                }
            }
            remaining = lines.joinToString("\n")
        }

        // 5. Scan HTML-like VPML tags, explicit legacy tags, and bare stage directions
        val pendingEvents = mutableListOf<PendingTimelineEvent>()
        val rawCueOffsets = mutableListOf<Pair<String, Int>>()
        val spokenBuilder = StringBuilder()
        var cursor = 0

        for (match in unifiedTagRegex.findAll(remaining)) {
            val textSegment = remaining.substring(cursor, match.range.first)
            spokenBuilder.append(cleanTextSegment(textSegment))

            val currentOffset = spokenBuilder.length
            val currentWordIdx = countWords(spokenBuilder.toString())
            val hasSpokenBefore = currentWordIdx > 0

            val htmlTagName = match.groups[1]?.value?.lowercase()
            val htmlTagAttrs = match.groups[2]?.value
            val htmlTagBody = match.groups[3]?.value
            val commentTagType = match.groups[4]?.value?.uppercase()
            val commentTagValue = match.groups[5]?.value?.trim()
            val bracketTagType = match.groups[6]?.value?.uppercase()
            val bracketTagValue = match.groups[7]?.value?.trim()
            val bareBracketText = match.groups[8]?.value?.trim()

            when {
                // VPML HTML-like tag: self-closing (<punch-in />) or paired (<dir>...</dir>, <look-off>...</look-off>)
                htmlTagName != null -> {
                    val transition = resolveTransition(htmlTagName, transitionCatalog)
                    val isKnown = htmlTagName in knownSpecialHtmlTags || transition != null
                    if (!isKnown) {
                        // Not a VPML tag — keep original literal text intact
                        spokenBuilder.append(match.value)
                    } else {
                        val attrs = parseAttributes(htmlTagAttrs.orEmpty())
                        val bodyText = htmlTagBody?.let(::normalizeSingleBlock)?.takeIf { it.isNotEmpty() }
                        when {
                            htmlTagName == "camera" -> {
                                attrs["lens"]?.let { lens ->
                                    initialCameraFront = parseCameraLens(lens)
                                }
                            }
                            htmlTagName == "gimbal" || htmlTagName == "shot" -> {
                                // Reserved/container tag; stripped cleanly from spoken script
                            }
                            htmlTagName == "dir" -> {
                                val text = bodyText ?: attrs["text"] ?: attrs["note"] ?: ""
                                val whenAttr = attrs["when"]?.lowercase()
                                val iconHint = attrs["icon"]?.lowercase()
                                val tone = attrs["tone"]
                                val holdSec = attrs["hold"]?.let(::parseDurationSeconds)
                                if (holdSec != null && whenAttr == "end") {
                                    endHoldSeconds = max(endHoldSeconds, holdSec)
                                }
                                if (text.isNotBlank()) {
                                    when (whenAttr) {
                                        "start" -> startDirections.add(text)
                                        "end" -> endDirections.add(text)
                                        "cue", "inline" -> {
                                            rawCueOffsets.add(text to currentOffset)
                                            pendingEvents.add(
                                                PendingTimelineEvent(
                                                    rawOffset = currentOffset,
                                                    wordIndex = currentWordIdx,
                                                    type = TimelineActionType.DIRECTION,
                                                    label = text,
                                                    iconHint = iconHint,
                                                    tone = tone,
                                                    durationMs = ((holdSec ?: 0f) * 1000f).roundToLong(),
                                                ),
                                            )
                                        }
                                        else -> {
                                            pendingEvents.add(
                                                PendingTimelineEvent(
                                                    rawOffset = currentOffset,
                                                    wordIndex = currentWordIdx,
                                                    type = TimelineActionType.DIRECTION,
                                                    label = text,
                                                    iconHint = iconHint,
                                                    tone = tone,
                                                    durationMs = ((holdSec ?: 0f) * 1000f).roundToLong(),
                                                    bareStageDirection = true,
                                                ),
                                            )
                                        }
                                    }
                                }
                            }
                            htmlTagName == "zoom" -> {
                                val isReset = attrs["reset"].equals("true", ignoreCase = true)
                                val ratio = if (isReset) 1.0f else parseZoomRatio(attrs["to"] ?: attrs["ratio"])
                                val overMs = attrs["over"]?.let(::parseDurationSeconds)?.let { (it * 1000f).roundToLong() } ?: 0L
                                val easeInOut = !attrs["ease"].equals("linear", ignoreCase = true)
                                if (ratio != null) {
                                    if (!hasSpokenBefore && overMs == 0L && initialZoomRatio == null) {
                                        initialZoomRatio = ratio
                                    } else {
                                        val label = bodyText ?: attrs["note"] ?: if (isReset) {
                                            "Zoom Reset (1.0x)"
                                        } else {
                                            "Zoom ${formatZoomLabel(ratio)}"
                                        }
                                        pendingEvents.add(
                                            PendingTimelineEvent(
                                                rawOffset = currentOffset,
                                                wordIndex = currentWordIdx,
                                                type = TimelineActionType.ZOOM,
                                                label = label,
                                                zoomRatio = ratio,
                                                durationMs = overMs,
                                                easeInOut = easeInOut,
                                            ),
                                        )
                                    }
                                }
                            }
                            htmlTagName == "hold" -> {
                                val sec = attrs["sec"]?.let(::parseDurationSeconds)
                                    ?: attrs["seconds"]?.let(::parseDurationSeconds)
                                    ?: attrs["duration"]?.let(::parseDurationSeconds)
                                    ?: 0.5f
                                val whenAttr = attrs["when"]?.lowercase()
                                val isStart = whenAttr == "start" || attrs["start"].equals("true", ignoreCase = true)
                                val isEnd = whenAttr == "end" || attrs["end"].equals("true", ignoreCase = true)
                                val note = bodyText
                                    ?: attrs["note"]?.takeIf { it.isNotBlank() }
                                    ?: "Hold pose for ${formatHoldSeconds(sec)}"
                                if (isStart || (!isEnd && currentWordIdx == 0)) {
                                    startHoldSeconds = max(startHoldSeconds, sec)
                                    startDirections.add(note)
                                } else if (isEnd) {
                                    endHoldSeconds = max(endHoldSeconds, sec)
                                    endDirections.add(note)
                                }
                                if (!isStart && (isEnd || currentWordIdx > 0)) {
                                    pendingEvents.add(
                                        PendingTimelineEvent(
                                            rawOffset = currentOffset,
                                            wordIndex = currentWordIdx,
                                            type = TimelineActionType.HOLD,
                                            label = note,
                                            iconHint = "hold",
                                            durationMs = (sec * 1000f).roundToLong(),
                                            endOfClip = isEnd,
                                        ),
                                    )
                                }
                            }
                            transition != null -> {
                                val role = attrs["role"]?.lowercase() ?: "inline"
                                val dir = attrs["dir"]?.lowercase()
                                val customNote = bodyText ?: attrs["note"]?.takeIf { it.isNotBlank() }
                                val overMs = attrs["over"]?.let(::parseDurationSeconds)?.let { (it * 1000f).roundToLong() } ?: 0L
                                val explicitZoom = parseZoomRatio(attrs["to"])
                                val defaultZoom = when (transition.tag) {
                                    "punch-in" -> explicitZoom ?: 1.5f
                                    "pull-back" -> explicitZoom ?: 1.0f
                                    else -> explicitZoom
                                }
                                val resolvedCue = buildTransitionCueLabel(
                                    transition = transition,
                                    role = role,
                                    dir = dir,
                                    customNote = customNote,
                                    zoomRatio = defaultZoom,
                                )

                                when (role) {
                                    "entry" -> {
                                        startDirections.add(resolvedCue)
                                        if (defaultZoom != null && !hasSpokenBefore) {
                                            initialZoomRatio = defaultZoom
                                        }
                                    }
                                    "exit" -> {
                                        // Exit transitions describe how to finish Shot A cleanly before cutting
                                        // to Shot B (whose own `zoom="..."` sets the next shot's framing), so do
                                        // not trigger an automated zoom on the final frame of Shot A.
                                        endDirections.add(resolvedCue)
                                    }
                                    else -> {
                                        rawCueOffsets.add(resolvedCue to currentOffset)
                                        pendingEvents.add(
                                            PendingTimelineEvent(
                                                rawOffset = currentOffset,
                                                wordIndex = currentWordIdx,
                                                type = TimelineActionType.TRANSITION,
                                                label = resolvedCue,
                                                transitionTag = transition.tag,
                                                transitionRole = role,
                                                direction = dir,
                                                zoomRatio = defaultZoom,
                                                durationMs = overMs,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Explicit legacy <!-- START|END|CUE|DIR|DIRECTION: ... --> or [START|...: ...]
                commentTagType != null || bracketTagType != null -> {
                    val tagType = (commentTagType ?: bracketTagType).orEmpty()
                    val tagValue = (commentTagValue ?: bracketTagValue).orEmpty()
                    if (tagValue.isNotEmpty()) {
                        when (tagType) {
                            "START" -> startDirections.add(tagValue)
                            "END" -> {
                                endDirections.add(tagValue)
                                parseDurationSeconds(tagValue)?.let { sec ->
                                    endHoldSeconds = max(endHoldSeconds, sec)
                                }
                            }
                            "CUE", "DIR", "DIRECTION" -> {
                                rawCueOffsets.add(tagValue to currentOffset)
                                pendingEvents.add(
                                    PendingTimelineEvent(
                                        rawOffset = currentOffset,
                                        wordIndex = currentWordIdx,
                                        type = TimelineActionType.DIRECTION,
                                        label = tagValue,
                                    ),
                                )
                            }
                        }
                    }
                }

                // Legacy bare bracketed stage direction e.g. [LOOK DIRECTLY INTO THE CAMERA LENS...]
                bareBracketText != null -> {
                    if (looksLikeStageDirection(bareBracketText)) {
                        val cleaned = bareBracketText
                            .replace(Regex("""^(CRITICAL|NOTE|END\s+OF\s+CLIP)\s*[:\-–—]\s*""", RegexOption.IGNORE_CASE), "")
                            .trim()
                            .ifBlank { bareBracketText }
                        val isExplicitEnd = isLegacyEndDirectionText(bareBracketText)
                        val holdSec = parseDurationSeconds(bareBracketText)
                        if (isExplicitEnd) {
                            endDirections.add(cleaned)
                            if (holdSec != null) {
                                endHoldSeconds = max(endHoldSeconds, holdSec)
                            }
                        } else {
                            pendingEvents.add(
                                PendingTimelineEvent(
                                    rawOffset = currentOffset,
                                    wordIndex = currentWordIdx,
                                    type = TimelineActionType.DIRECTION,
                                    label = cleaned,
                                    durationMs = ((holdSec ?: 0f) * 1000f).roundToLong(),
                                    bareStageDirection = true,
                                ),
                            )
                        }
                    } else {
                        // Keep literal bracketed text (e.g. [1], [x])
                        spokenBuilder.append(match.value)
                    }
                }
            }
            cursor = match.range.last + 1
        }
        if (cursor < remaining.length) {
            spokenBuilder.append(cleanTextSegment(remaining.substring(cursor)))
        }

        // 6. Normalize spoken script and map offsets to 0f..1f fractions
        val preTrimText = spokenBuilder.toString()
        val leadingWhitespaceCount = preTrimText.indexOfFirst { !it.isWhitespace() }.let {
            if (it == -1) preTrimText.length else it
        }
        val lastNonWhitespaceIndex = preTrimText.indexOfLast { !it.isWhitespace() }
        val normalizedSpoken = normalizeParagraphSpacing(preTrimText)
        val totalLen = normalizedSpoken.length.coerceAtLeast(1)

        val resolvedTimeline = mutableListOf<TimelineAction>()
        val extraCueOffsets = mutableListOf<Pair<String, Int>>()

        pendingEvents.forEachIndexed { index, evt ->
            if (evt.bareStageDirection) {
                val beforeSpeech = evt.rawOffset <= leadingWhitespaceCount
                val afterSpeech = lastNonWhitespaceIndex >= 0 && evt.rawOffset > lastNonWhitespaceIndex
                when {
                    beforeSpeech -> {
                        startDirections.add(evt.label)
                        return@forEachIndexed
                    }
                    afterSpeech -> {
                        endDirections.add(evt.label)
                        if (evt.durationMs > 0L) {
                            endHoldSeconds = max(endHoldSeconds, evt.durationMs / 1000f)
                        }
                        return@forEachIndexed
                    }
                    else -> {
                        extraCueOffsets.add(evt.label to evt.rawOffset)
                    }
                }
            }

            val adjustedOffset = (evt.rawOffset - leadingWhitespaceCount).coerceIn(0, totalLen)
            val fraction = if (evt.endOfClip) {
                1f
            } else {
                (adjustedOffset.toFloat() / totalLen.toFloat()).coerceIn(0f, 1f)
            }

            resolvedTimeline.add(
                TimelineAction(
                    id = "act_${index}_${evt.type.name.lowercase()}",
                    type = evt.type,
                    positionFraction = fraction,
                    wordIndex = evt.wordIndex,
                    label = evt.label,
                    transitionTag = evt.transitionTag,
                    transitionRole = evt.transitionRole,
                    direction = evt.direction,
                    iconHint = evt.iconHint,
                    zoomRatio = evt.zoomRatio,
                    durationMs = evt.durationMs,
                    easeInOut = evt.easeInOut,
                    tone = evt.tone,
                    endOfClip = evt.endOfClip,
                ),
            )
        }

        val allCueOffsets = (rawCueOffsets + extraCueOffsets).sortedBy { it.second }
        val cueMarkers = allCueOffsets.map { (cueText, rawOffset) ->
            val adjustedOffset = (rawOffset - leadingWhitespaceCount).coerceIn(0, totalLen)
            val fraction = (adjustedOffset.toFloat() / totalLen.toFloat()).coerceIn(0f, 1f)
            CueMarker(text = cueText, positionFraction = fraction)
        }

        return ParsedScript(
            title = title?.takeIf { it.isNotBlank() },
            spokenScript = normalizedSpoken,
            startDirections = startDirections.distinct(),
            endDirections = endDirections.distinct(),
            cueMarkers = cueMarkers,
            topic = topic?.takeIf { it.isNotBlank() },
            targetFileName = targetFileName?.takeIf { it.isNotBlank() },
            initialCameraFront = initialCameraFront,
            initialZoomRatio = initialZoomRatio,
            targetWpmOverride = targetWpmOverride,
            startHoldSeconds = startHoldSeconds,
            endHoldSeconds = endHoldSeconds,
            preserveSilence = preserveSilence,
            timelineActions = resolvedTimeline,
            voiceId = voiceId?.takeIf { it.isNotBlank() },
            defaultHookText = (defaultHookText ?: hookTitleOptions.firstOrNull())?.takeIf { it.isNotBlank() },
            hookTitleOptions = hookTitleOptions,
            hookTitleFit = hookTitleFit,
        )
    }

    /** Built-in transition for a markup tag name (e.g. "punch-in"), for friendly labels. */
    fun builtInTransitionForTag(tagName: String): ShotTransition? = builtInTransitions[tagName.lowercase()]

    /** All built-in transitions, in catalogue order. */
    fun builtInTransitionList(): List<ShotTransition> = builtInTransitions.values.toList()

    private fun resolveTransition(tagName: String, catalog: TransitionCatalog?): ShotTransition? {
        return catalog?.findByMarkup(tagName) ?: builtInTransitions[tagName.lowercase()]
    }

    private fun buildTransitionCueLabel(
        transition: ShotTransition,
        role: String,
        dir: String?,
        customNote: String?,
        zoomRatio: Float?,
    ): String {
        if (!customNote.isNullOrBlank()) return customNote
        val dirSuffix = dir?.let { " ($it)" }.orEmpty()
        return when (role) {
            "entry" -> when (transition.tag) {
                "exit-enter" -> if (dir != null) {
                    "Frame Entry ($dir) — Start with an empty frame (0.5s), then walk in from the $dir."
                } else {
                    "${transition.title} — ${transition.entryCue}"
                }
                "look-off" -> if (dir != null) {
                    "Look-Off Entry ($dir) — Start framed from the $dir, looking into the lens."
                } else {
                    "${transition.title} — ${transition.entryCue}"
                }
                "whip-pan" -> if (dir != null) {
                    "Whip Pan Entry ($dir) — Fast pan in from the $dir, landing on your face."
                } else {
                    "${transition.title} — ${transition.entryCue}"
                }
                "angle-30" -> if (dir != null) {
                    "Angle Change ($dir) — Camera setup: move the camera round to your $dir (about a big step sideways if it's 2 m away) and aim it back at you. Then just look into the lens as normal."
                } else {
                    "${transition.title} — ${transition.entryCue}"
                }
                else -> "${transition.title}$dirSuffix — ${transition.entryCue}"
            }
            "exit" -> when (transition.tag) {
                "exit-enter" -> if (dir != null) {
                    "Frame Exit ($dir) — Walk out of frame to the $dir."
                } else {
                    "${transition.title} — ${transition.exitCue}"
                }
                "look-off" -> if (dir != null) {
                    "Look-Off Exit ($dir) — Glance sharply off-camera to the $dir."
                } else {
                    "${transition.title} — ${transition.exitCue}"
                }
                "whip-pan" -> if (dir != null) {
                    "Whip Pan Exit ($dir) — Quickly pan the camera $dir on the final word."
                } else {
                    "${transition.title} — ${transition.exitCue}"
                }
                else -> "${transition.title}$dirSuffix — ${transition.exitCue}"
            }
            else -> when (transition.tag) {
                "punch-in" -> "Punch-In ${formatZoomLabel(zoomRatio ?: 1.5f)}"
                "pull-back" -> "Pull-Back ${formatZoomLabel(zoomRatio ?: 1.0f)}"
                "look-off" -> if (dir != null) "Look $dir off-camera" else transition.exitCue
                "whip-pan" -> if (dir != null) "Whip pan $dir" else transition.exitCue
                "exit-enter" -> if (dir != null) "Walk out of frame to the $dir" else transition.exitCue
                else -> "${transition.title}$dirSuffix — ${transition.exitCue}"
            }
        }
    }

    private fun parseAttributes(rawAttrs: String): Map<String, String> {
        if (rawAttrs.isBlank()) return emptyMap()
        val result = LinkedHashMap<String, String>()
        for (m in htmlAttributeRegex.findAll(rawAttrs)) {
            val key = m.groupValues[1].lowercase()
            val value = m.groupValues[2].ifEmpty { m.groupValues[3].ifEmpty { m.groupValues[4] } }
            result[key] = value.trim().decodeHtmlEntities()
        }
        return result
    }

    private fun parseCameraLens(value: String): Boolean? = when (value.trim().lowercase()) {
        "front", "selfie" -> true
        "rear", "back", "main" -> false
        else -> null
    }

    private fun parseZoomRatio(value: String?): Float? {
        if (value.isNullOrBlank()) return null
        val match = zoomNumberRegex.find(value.trim()) ?: return null
        return match.groupValues[1].toFloatOrNull()?.coerceIn(0.5f, 8.0f)
    }

    private fun parseDurationSeconds(value: String): Float? {
        val match = durationSecondsRegex.find(value)
        if (match != null) {
            return match.groupValues[1].toFloatOrNull()?.coerceIn(0f, 30f)
        }
        return value.trim().toFloatOrNull()?.coerceIn(0f, 30f)
    }

    private fun formatZoomLabel(ratio: Float): String {
        val formatted = String.format(java.util.Locale.US, "%.2f", ratio)
            .trimEnd('0')
            .let { if (it.endsWith(".")) "${it}0" else it }
        return "${formatted}x"
    }

    private fun formatHoldSeconds(sec: Float): String {
        return String.format(java.util.Locale.US, "%.1fs", sec)
    }

    private fun cleanBannerTitle(raw: String): String {
        val trimmed = raw.trim()
        // If ALL CAPS banner like "THE BINARY ADDITION TRAP", convert to clean Title Case
        val letters = trimmed.filter { it.isLetter() }
        if (letters.isNotEmpty() && letters.all { it.isUpperCase() }) {
            return trimmed.lowercase().split(Regex("\\s+")).joinToString(" ") { word ->
                word.replaceFirstChar { it.titlecase() }
            }
        }
        return trimmed
    }

    private fun looksLikeStageDirection(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.length < 3) return false
        val letters = trimmed.filter { it.isLetter() }
        if (letters.isEmpty()) return false
        val upperRatio = letters.count { it.isUpperCase() }.toFloat() / letters.length.toFloat()
        if (upperRatio >= 0.7f && trimmed.contains(' ')) return true
        val lower = trimmed.lowercase()
        val cueKeywords = listOf(
            "look", "camera", "lens", "head", "snap", "point", "finger", "hold",
            "pose", "end of clip", "before stopping", "smile", "nod", "pause",
            "gesture", "zoom", "punch", "cut", "wipe", "pan", "tilt", "lean", "step",
        )
        return cueKeywords.any { lower.contains(it) }
    }

    private fun ensureMp4Extension(rawName: String): String {
        val cleaned = rawName.trim()
        return if (cleaned.endsWith(".mp4", ignoreCase = true)) cleaned else "$cleaned.mp4"
    }

    private fun deriveSequentialShotFileName(
        parentOutputFileName: String?,
        shotId: String,
        shotNumber: Int,
    ): String? {
        val parent = parentOutputFileName?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val dotIdx = parent.lastIndexOf('.')
        val stem = if (dotIdx > 0) parent.substring(0, dotIdx) else parent
        val ext = if (dotIdx > 0) parent.substring(dotIdx) else ".mp4"

        val numericId = shotId.toIntOrNull()
        val suffix = when {
            numericId != null -> String.format(java.util.Locale.US, "%02d", numericId)
            shotId.isNotBlank() -> shotId.replace(Regex("[^A-Za-z0-9_-]"), "")
                .ifBlank { String.format(java.util.Locale.US, "%02d", shotNumber) }
            else -> String.format(java.util.Locale.US, "%02d", shotNumber)
        }
        return "$stem-shot-$suffix$ext"
    }

    private fun parsePreserveSilenceAttr(attrs: Map<String, String>): Boolean? {
        attrs["silence"]?.let { parseKeepSilenceValue(it)?.let { keep -> return keep } }
        (attrs["keep-silence"] ?: attrs["keep_silence"] ?: attrs["preserve_silence"])
            ?.let { parseKeepSilenceValue(it)?.let { keep -> return keep } }
        (attrs["crop"] ?: attrs["auto-crop"] ?: attrs["auto_crop"])
            ?.let { parseBooleanFlag(it)?.let { crop -> return !crop } }
        return null
    }

    private fun parseKeepSilenceValue(value: String): Boolean? = when (value.trim().lowercase()) {
        "keep", "preserve", "full", "true", "yes", "on", "1" -> true
        "crop", "trim", "auto", "false", "no", "off", "0" -> false
        else -> null
    }

    private fun parseBooleanFlag(value: String): Boolean? = when (value.trim().lowercase()) {
        "true", "yes", "on", "1" -> true
        "false", "no", "off", "0" -> false
        else -> null
    }

    private fun buildStandaloneShotRawScript(
        title: String,
        topic: String?,
        outputFileName: String?,
        cameraFront: Boolean?,
        zoomRatio: Float?,
        wpm: Int?,
        preserveSilence: Boolean = false,
        voiceId: String? = null,
        defaultHookText: String? = null,
        hookTitleOptions: List<String> = emptyList(),
        hookTitleFit: Boolean? = null,
        body: String,
    ): String {
        val fm = buildList {
            add("title: $title")
            defaultHookText?.takeIf { it.isNotBlank() }?.let { add("hook_title: $it") }
            if (hookTitleOptions.isNotEmpty()) add("hook_titles: ${hookTitleOptions.joinToString(" | ")}")
            hookTitleFit?.let { add("hook_title_fit: ${if (it) "yes" else "no"}") }
            topic?.takeIf { it.isNotBlank() }?.let { add("topic: $it") }
            voiceId?.takeIf { it.isNotBlank() }?.let { add("voice: $it") }
            outputFileName?.takeIf { it.isNotBlank() }?.let { add("output: $it") }
            cameraFront?.let { add("camera: ${if (it) "front" else "rear"}") }
            zoomRatio?.let { add("zoom: ${formatZoomLabel(it)}") }
            wpm?.let { add("wpm: $it") }
            if (preserveSilence) add("silence: keep")
        }
        return buildString {
            appendLine("---")
            fm.forEach { appendLine(it) }
            appendLine("---")
            if (body.isNotEmpty()) {
                appendLine()
                append(body)
            }
        }
    }

    private fun isLegacyEndDirectionText(text: String): Boolean {
        val lower = text.lowercase()
        return lower.contains("end of clip") ||
            lower.contains("before stopping") ||
            lower.contains("final pose") ||
            lower.contains("stop recording")
    }

    private fun isPureTagLine(trimmed: String): Boolean {
        return unifiedTagRegex.matchEntire(trimmed) != null
    }

    private fun countWords(text: String): Int {
        return text.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    }

    private fun isSpeakSectionHeader(header: String): Boolean {
        val upper = header.uppercase()
        return upper.contains("SPEAK THIS") ||
            upper.startsWith("SCRIPT") ||
            upper.startsWith("SPOKEN") ||
            upper.startsWith("TELEPROMPTER")
    }

    private fun isEndDirectionHeader(header: String): Boolean {
        val upper = header.uppercase()
        return upper.contains("END DIRECTION") ||
            upper.contains("END NOTE") ||
            upper.contains("CLOSING") ||
            upper.contains("OUTRO DIRECTION")
    }

    private fun isStartOrVisualDirectionHeader(header: String): Boolean {
        val upper = header.uppercase()
        return upper.contains("VISUAL") ||
            upper.contains("FRAMING") ||
            upper.contains("START DIRECTION") ||
            upper.contains("STAGE DIRECTION") ||
            upper.contains("DIRECTION") ||
            upper.contains("ACTION")
    }

    private fun normalizeSingleBlock(text: String): String {
        return text.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(" ")
            .decodeHtmlEntities()
    }

    private fun cleanTextSegment(segment: String): String {
        return segment.lines().joinToString("\n") { line ->
            val withoutHeading = mdHeadingPrefixRegex.replace(line, "")
            val withoutQuote = mdBlockquoteRegex.replace(withoutHeading, "")
            cleanInlineMarkdown(withoutQuote)
        }
    }

    private fun cleanInlineMarkdown(line: String): String {
        var result = line
        result = mdLinkRegex.replace(result, "$1")
        result = mdInlineCodeRegex.replace(result, "$1")
        result = mdBoldItalicRegex.replace(result, "$2")
        result = mdBoldRegex.replace(result, "$2")
        result = mdItalicRegex.replace(result, "$2")
        return result.decodeHtmlEntities()
    }

    private fun normalizeParagraphSpacing(text: String): String {
        val cleanedLines = text.lines().map { it.trimEnd() }
        val result = StringBuilder()
        var consecutiveBlank = 0
        for (line in cleanedLines) {
            if (line.isBlank()) {
                consecutiveBlank++
                if (consecutiveBlank <= 1 && result.isNotEmpty()) {
                    result.append("\n")
                }
            } else {
                consecutiveBlank = 0
                if (result.isNotEmpty()) {
                    result.append("\n")
                }
                result.append(line.trimStart())
            }
        }
        return result.toString().trim()
    }
}

private val HTML_NAMED_ENTITIES = mapOf(
    "&lt;" to "<",
    "&gt;" to ">",
    "&quot;" to "\"",
    "&#39;" to "'",
    "&apos;" to "'",
    "&nbsp;" to " ",
)

private val HTML_DECIMAL_ENTITY_REGEX = Regex("&#(\\d+);")
private val HTML_HEX_ENTITY_REGEX = Regex("&#[xX]([0-9a-fA-F]+);")

/**
 * Decodes common HTML/XML entities once at parse time (pure JVM-safe so unit tests run
 * without Android framework dependencies). Decodes `&amp;` last so `&amp;lt;` becomes `&lt;`.
 */
fun String.decodeHtmlEntities(): String {
    if ('&' !in this) return this
    var s = HTML_DECIMAL_ENTITY_REGEX.replace(this) { m ->
        val code = m.groupValues[1].toIntOrNull()
        if (code != null && code in 0..0xFFFF) code.toChar().toString() else m.value
    }
    s = HTML_HEX_ENTITY_REGEX.replace(s) { m ->
        val code = m.groupValues[1].toIntOrNull(16)
        if (code != null && code in 0..0xFFFF) code.toChar().toString() else m.value
    }
    for ((entity, replacement) in HTML_NAMED_ENTITIES) {
        if (entity in s) s = s.replace(entity, replacement)
    }
    return s.replace("&amp;", "&")
}
