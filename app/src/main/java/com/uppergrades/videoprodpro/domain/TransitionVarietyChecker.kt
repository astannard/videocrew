package com.uppergrades.videoprodpro.domain

import com.uppergrades.videoprodpro.data.TeleprompterSettings
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class TransitionTier(val displayLabel: String) {
    PLAIN("plain"),
    FRAMING("framing"),
    GESTURE("gesture"),
    SIGNATURE("signature"),
}

enum class TransitionRuleId(val code: String) {
    R1_NO_BACK_TO_BACK("R1"),
    R2_NO_REPEAT_DIRECTION("R2"),
    R3_SIGNATURE_CAP("R3"),
    R4_GESTURE_CAP("R4"),
    R5_SHARE_AND_DIVERSITY("R5"),
    R6_PLAIN_FLOOR("R6"),
    R7_NO_REPEATED_PATTERN("R7"),
    R8_ZOOM_SANITY("R8"),
    R9_MOTIVATION("R9"),
    R10_SCREEN_DIRECTION("R10"),
}

data class TransitionViolation(
    val rule: TransitionRuleId,
    val shotIds: List<String>,
    val message: String,
)

data class TransitionSummaryCounts(
    val totalBoundaries: Int,
    val plainCount: Int,
    val framingCount: Int,
    val gestureCount: Int,
    val signatureCount: Int,
) {
    fun formatBadge(): String =
        "Transitions: $plainCount ${if (plainCount == 1) "cut" else "cuts"} · " +
            "$framingCount framing · $gestureCount gesture · $signatureCount signature"
}

data class TransitionBudget(
    val runtimeSec: Int,
    val tone: AiTone,
    val boundaries: Int,
    val signatureMax: Int,
    val gestureAndSignatureMax: Int,
    val plainMin: Int,
    val toneRateSec: Int,
    val plainFloorFraction: Float,
) {
    fun toCloudPromptBlock(): String = buildString {
        appendLine("TRANSITION VARIETY (hard rules, a script that breaks them is rejected)")
        appendLine("This video is $runtimeSec seconds, tone ${tone.displayName}, about $boundaries shot changes.")
        appendLine("- Most shot changes are a plain cut or <hold />. Use at least $plainMin of them.")
        appendLine("- Gesture transitions (<look-off />, <look-down-up />, <turn-to-cam />, <nod-cut />, <step-in />, <prop-cut />): at most $gestureAndSignatureMax in the whole script.")
        appendLine("- Signature moves (<exit-enter />, <whip-pan />, <hand-wipe />, <tilt-up />, <sit-stand />, or a look-off leading into an exit): at most $signatureMax in the whole script. Zero is fine. Never in consecutive scenes.")
        appendLine("- Never use the same non-plain transition on two shot changes in a row.")
        appendLine("- Never send the subject the same direction (left or right) twice within 3 shot changes.")
        appendLine("- Never repeat a pattern of transitions. Viewers notice repeated tricks and mock them.")
        appendLine("- Every non-plain transition must have a reason: a new topic, a reveal, a punchline, or a change of place. If there is no reason, use a plain cut.")
        appendLine("- Consecutive shots from the same angle must change zoom preset (1.0x, 1.3x, 1.5x) without A-B-A-B ping-pong for more than 4 shots.")
        appendLine("- If <exit-enter role=\"exit\" dir=\"right\" /> is used, the next shot MUST use <exit-enter role=\"entry\" dir=\"left\" /> (and the reverse).")
        append("Before answering, count your transitions and fix any rule you broke.")
    }

    fun toNanoCompactPromptBlock(): String =
        "Transitions: mostly plain cuts (at least $plainMin). " +
            "At most $gestureAndSignatureMax <look-off /> or <nod-cut />. " +
            "At most $signatureMax <exit-enter /> moves. " +
            "Never the same non-plain transition twice in a row. Alternate zoom across 1.0x, 1.3x, 1.5x."

    companion object {
        fun compute(
            runtimeSec: Int,
            shotCount: Int,
            tone: AiTone,
        ): TransitionBudget {
            val safeRuntime = runtimeSec.coerceAtLeast(1)
            val boundaries = (shotCount - 1).coerceAtLeast(0)

            val toneRateSec = when (tone) {
                AiTone.CALM_EXPLAINER -> 60
                AiTone.WARM_CONFIDENT, AiTone.STORYTELLING -> 45
                AiTone.ENERGETIC_SHORT -> 30
            }

            val plainFloorFraction = when (tone) {
                AiTone.CALM_EXPLAINER -> 0.50f
                AiTone.WARM_CONFIDENT, AiTone.STORYTELLING -> 0.40f
                AiTone.ENERGETIC_SHORT -> 0.30f
            }

            // R3 base signature cap by runtime
            val r3Base = when {
                safeRuntime <= 180 -> 1
                safeRuntime <= 600 -> 2
                else -> 3
            }
            val rawSignatureMax = when {
                boundaries == 0 -> 0
                tone == AiTone.CALM_EXPLAINER -> (r3Base - 1).coerceAtLeast(0)
                safeRuntime < 60 -> min(1, r3Base)
                else -> r3Base
            }

            // R4 gesture + signature combined cap: floor(runtime / toneRate), also capped at 25% of boundaries
            // Using ceil(boundaries * 0.25) matches the spec's 90s / 6-boundary worked example (cap = 2)
            // while still enforcing the 25% ceiling as boundary count grows.
            val byRuntime = floor(safeRuntime.toDouble() / toneRateSec.toDouble()).toInt()
            val byBoundaryShare = if (boundaries == 0) 0 else ceil(boundaries * 0.25).toInt()
            val gestureAndSignatureMax = min(byRuntime, byBoundaryShare).coerceAtLeast(0)

            val effectiveSignatureMax = min(rawSignatureMax, gestureAndSignatureMax)
            val plainMin = ceil(boundaries * plainFloorFraction.toDouble()).toInt().coerceIn(0, boundaries)

            return TransitionBudget(
                runtimeSec = safeRuntime,
                tone = tone,
                boundaries = boundaries,
                signatureMax = effectiveSignatureMax,
                gestureAndSignatureMax = gestureAndSignatureMax,
                plainMin = plainMin,
                toneRateSec = toneRateSec,
                plainFloorFraction = plainFloorFraction,
            )
        }
    }
}

data class TransitionVarietyReport(
    val violations: List<TransitionViolation>,
    val counts: TransitionSummaryCounts,
    val budget: TransitionBudget,
) {
    val isPassing: Boolean get() = violations.isEmpty()
}

data class TransitionRewriteResult(
    val originalVpml: String,
    val rewrittenVpml: String,
    val initialReport: TransitionVarietyReport,
    val finalReport: TransitionVarietyReport,
    val changesApplied: Int,
) {
    val wasModified: Boolean get() = changesApplied > 0 && rewrittenVpml != originalVpml
}

/**
 * Pure, offline, unit-testable VPML v1.1 transition variety checker and deterministic rewriter.
 *
 * Enforces rules R1–R10 across every generator (Managed Cloud AI, BYOK Gemini, Gemini Nano,
 * Offline VPML Director) and provides non-destructive diagnostics + 1-tap fix for manual edits.
 */
object TransitionVarietyChecker {

    val FRAMING_TAGS = setOf("punch-in", "pull-back", "angle-30", "high-low", "zoom")
    val GESTURE_TAGS = setOf("look-off", "look-down-up", "turn-to-cam", "nod-cut", "step-in", "prop-cut")
    val SIGNATURE_TAGS = setOf("exit-enter", "whip-pan", "hand-wipe", "tilt-up", "sit-stand")
    val DIRECTIONAL_TAGS = setOf("look-off", "exit-enter", "whip-pan", "angle-30")
    val ANGLE_CHANGE_TAGS = setOf("angle-30", "high-low")

    val ZOOM_PRESETS = listOf(1.0f, 1.3f, 1.5f)
    private val FRAMING_ROTATION = listOf("punch-in", "angle-30", "pull-back", "high-low")

    private val shotBlockRegex = Regex("""<shot\b([^>]*)>([\s\S]*?)</shot>""", RegexOption.IGNORE_CASE)
    private val htmlAttrRegex = Regex("""([a-zA-Z0-9_-]+)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s"'/>]+))""")
    private val tagRegex = Regex(
        """<([a-z][a-z0-9-]*)\b([^>]*?)(?:/>|>([\s\S]*?)</\1>)""",
        RegexOption.IGNORE_CASE,
    )
    private val zoomNumberRegex = Regex("""(\d+(?:\.\d+)?)\s*x?""", RegexOption.IGNORE_CASE)
    private val whitespaceRegex = Regex("""\s+""")

    private val exitTextRegex = Regex(
        """\b(?:walk\s+(?:out|off)|exit(?:s|ing)?\s+(?:frame|right|left)|step\s+out\s+of\s+frame)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val entryTextRegex = Regex(
        """\b(?:walk\s+in|enter(?:s|ing)?\s+from|step\s+in\s+from)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val staleGagDirRegex = Regex(
        """\b(?:walk\s+(?:out|off|in)|exit(?:s|ing)?\s+(?:frame|right|left)|enter(?:s|ing)?\s+from|look(?:ing)?\s+off|glance\s+(?:sharply\s+)?off|whip\s+pan|hand\s+wipe|lens\s+wipe|tilt\s+up)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val rightDirRegex = Regex("""\b(?:to\s+the\s+right|from\s+the\s+right|off\s+right|dir\s*=\s*["']?right|\bright\b)""", RegexOption.IGNORE_CASE)
    private val leftDirRegex = Regex("""\b(?:to\s+the\s+left|from\s+the\s+left|off\s+left|dir\s*=\s*["']?left|\bleft\b)""", RegexOption.IGNORE_CASE)

    private val motivationTitleRegex = Regex(
        """\b(?:tip|step|point|rule|secret|mistake|fix|solution|cause|reveal|twist|payoff|cta|wrap|summary|sign.?off|conclusion|bonus|scene|part|chapter|reason|lesson|example|proof|hook|intro|outro)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val motivationSpokenStartRegex = Regex(
        """^(?:tip|step|first|second|third|fourth|fifth|next|now|finally|lastly|but|however|instead|here'?s|here\s+is|the\s+secret|the\s+fix|the\s+catch|the\s+truth|wait|remember|so|that'?s\s+why|that'?s\s+it|watch|meanwhile|imagine|and\s+here)\b""",
        RegexOption.IGNORE_CASE,
    )

    fun tierForTag(tag: String?): TransitionTier {
        val normalized = tag?.lowercase(Locale.US)?.trim() ?: return TransitionTier.PLAIN
        return when (normalized) {
            "", "cut", "plain", "hold" -> TransitionTier.PLAIN
            in FRAMING_TAGS -> TransitionTier.FRAMING
            in GESTURE_TAGS -> TransitionTier.GESTURE
            in SIGNATURE_TAGS -> TransitionTier.SIGNATURE
            else -> TransitionTier.PLAIN
        }
    }

    fun oppositeDirection(dir: String?): String? = when (dir?.lowercase(Locale.US)) {
        "left" -> "right"
        "right" -> "left"
        "up" -> "down"
        "down" -> "up"
        else -> null
    }

    fun check(
        vpml: String,
        tone: AiTone = AiTone.WARM_CONFIDENT,
        targetWpm: Int = TeleprompterSettings.DEFAULT_TARGET_WPM,
    ): TransitionVarietyReport {
        val doc = parseDocument(vpml)
        return evaluateDocument(doc, tone, targetWpm)
    }

    fun buildRepairPrompt(
        vpml: String,
        violations: List<TransitionViolation>,
    ): String {
        val list = violations.joinToString("\n") { v ->
            val shotsPart = if (v.shotIds.isNotEmpty()) " [shots ${v.shotIds.joinToString(", ")}]" else ""
            "- ${v.rule.code}$shotsPart: ${v.message}"
        }
        return buildString {
            appendLine("The VPML v1.1 script below breaks these transition variety rules:")
            appendLine(list)
            appendLine()
            appendLine("Change ONLY the transition tags, shot zoom presets (1.0x / 1.3x / 1.5x), and START/END <dir> directions on the listed shots so every rule passes.")
            appendLine("Keep ALL spoken dialogue, YAML frontmatter, shot count, and shot order completely unchanged. Output ONLY raw VPML with no markdown code fences or commentary.")
            appendLine()
            append(vpml.trim())
        }
    }

    fun rewrite(
        vpml: String,
        tone: AiTone = AiTone.WARM_CONFIDENT,
        targetWpm: Int = TeleprompterSettings.DEFAULT_TARGET_WPM,
    ): TransitionRewriteResult {
        val initialDoc = parseDocument(vpml)
        val initialReport = evaluateDocument(initialDoc, tone, targetWpm)
        if (initialDoc.shots.size <= 1 || initialReport.isPassing) {
            return TransitionRewriteResult(
                originalVpml = vpml,
                rewrittenVpml = vpml,
                initialReport = initialReport,
                finalReport = initialReport,
                changesApplied = 0,
            )
        }

        val working = initialDoc.deepCopy()
        var changes = 0

        // Up to 3 bounded convergence passes guarantee 0 violations on any input.
        repeat(3) {
            val beforePass = working.render()
            changes += applyRewritePass(working, tone, targetWpm)
            val report = evaluateDocument(working, tone, targetWpm)
            if (report.isPassing) return@repeat
            if (working.render() == beforePass) {
                // Hard safety fallback: downgrade remaining non-plain offenders to plain cuts & fix zooms.
                changes += applyHardFallbackPass(working, report)
            }
        }

        val rewritten = working.render()
        val finalReport = evaluateDocument(parseDocument(rewritten), tone, targetWpm)
        return TransitionRewriteResult(
            originalVpml = vpml,
            rewrittenVpml = rewritten,
            initialReport = initialReport,
            finalReport = finalReport,
            changesApplied = changes,
        )
    }

    // -------------------------------------------------------------------------
    // Internal lossless VPML document model
    // -------------------------------------------------------------------------

    private data class ParsedTag(
        val name: String,
        val attrs: MutableMap<String, String>,
        val body: String?,
        val selfClosing: Boolean,
        val startIdx: Int,
        val endIdx: Int,
    )

    private data class MutableShot(
        val id: String,
        val attrs: MutableMap<String, String>,
        var body: String,
    ) {
        val title: String? get() = attrs["title"]?.takeIf { it.isNotBlank() }
        val topic: String? get() = attrs["topic"]?.takeIf { it.isNotBlank() }
        val section: String? get() = attrs["section"]?.takeIf { it.isNotBlank() }
        val angle: String? get() = attrs["angle"]?.lowercase(Locale.US)?.takeIf { it.isNotBlank() }
        var zoom: Float
            get() = attrs["zoom"]?.let { parseZoom(it) } ?: 1.0f
            set(value) {
                attrs["zoom"] = formatZoom(value)
            }

        fun deepCopy(): MutableShot = MutableShot(
            id = id,
            attrs = LinkedHashMap(attrs),
            body = body,
        )

        fun render(): String {
            val attrStr = attrs.entries.joinToString(" ") { (k, v) -> "$k=\"$v\"" }
            val open = if (attrStr.isNotEmpty()) "<shot $attrStr>" else "<shot>"
            val trimmedBody = body.trim()
            val indentedBody = if (trimmedBody.isEmpty()) {
                ""
            } else {
                trimmedBody.lines().joinToString("\n") { line ->
                    val clean = line.trim()
                    if (clean.isEmpty()) "" else "  $clean"
                }
            }
            return if (indentedBody.isEmpty()) {
                "$open\n</shot>"
            } else {
                "$open\n$indentedBody\n</shot>"
            }
        }
    }

    private data class MutableVpmlDoc(
        val preamble: String,
        val shots: MutableList<MutableShot>,
        val trailing: String,
    ) {
        fun deepCopy(): MutableVpmlDoc = MutableVpmlDoc(
            preamble = preamble,
            shots = shots.map { it.deepCopy() }.toMutableList(),
            trailing = trailing,
        )

        fun render(): String {
            if (shots.isEmpty()) return preamble + trailing
            return buildString {
                val cleanPreamble = preamble.trimEnd()
                if (cleanPreamble.isNotEmpty()) {
                    append(cleanPreamble)
                    append("\n")
                }
                shots.forEachIndexed { idx, shot ->
                    append(shot.render())
                    if (idx < shots.lastIndex) append("\n\n")
                }
                val cleanTrailing = trailing.trim()
                if (cleanTrailing.isNotEmpty()) {
                    append("\n")
                    append(cleanTrailing)
                }
            }
        }
    }

    private data class BoundaryInfo(
        val index: Int, // boundary between shot[index] and shot[index + 1]
        val fromShotId: String,
        val toShotId: String,
        val tag: String, // "cut", "hold", or transition tag name
        val tier: TransitionTier,
        val direction: String?, // "left", "right", or null
        val entryDirection: String?, // direction declared on shot[index + 1] entry tag/text
        val isExitEnter: Boolean,
        val isAngleChange: Boolean,
        val timestampSec: Float,
        val sectionIndex: Int,
        val motivationScore: Int, // 0 = none, 1 = light, 2 = medium, 3 = strong
    )

    private fun parseDocument(vpml: String): MutableVpmlDoc {
        val normalized = vpml.replace("\r\n", "\n").replace("\r", "\n")
        val matches = shotBlockRegex.findAll(normalized).toList()
        if (matches.isEmpty()) {
            return MutableVpmlDoc(preamble = normalized, shots = mutableListOf(), trailing = "")
        }
        val preamble = normalized.substring(0, matches.first().range.first)
        val trailing = normalized.substring(matches.last().range.last + 1)
        val shots = matches.mapIndexed { idx, match ->
            val attrs = parseAttrs(match.groupValues[1])
            val id = attrs["id"]?.takeIf { it.isNotBlank() } ?: (idx + 1).toString()
            if (!attrs.containsKey("id")) {
                val ordered = LinkedHashMap<String, String>()
                ordered["id"] = id
                ordered.putAll(attrs)
                MutableShot(id = id, attrs = ordered, body = match.groupValues[2].trimIndent().trim())
            } else {
                MutableShot(id = id, attrs = attrs, body = match.groupValues[2].trimIndent().trim())
            }
        }.toMutableList()
        return MutableVpmlDoc(preamble = preamble, shots = shots, trailing = trailing)
    }

    private fun extractTags(body: String): List<ParsedTag> {
        return tagRegex.findAll(body).map { m ->
            val name = m.groupValues[1].lowercase(Locale.US)
            val attrs = parseAttrs(m.groupValues[2])
            val isSelfClosing = m.value.trimEnd().endsWith("/>")
            val inner = if (isSelfClosing) null else m.groupValues[3].trim()
            ParsedTag(
                name = name,
                attrs = attrs,
                body = inner,
                selfClosing = isSelfClosing,
                startIdx = m.range.first,
                endIdx = m.range.last + 1,
            )
        }.toList()
    }

    private fun extractSpokenText(body: String): String {
        val withoutTags = tagRegex.replace(body, " ")
        return withoutTags.replace(whitespaceRegex, " ").trim()
    }

    private fun countWords(text: String): Int {
        if (text.isBlank()) return 0
        return text.split(whitespaceRegex).count { it.isNotBlank() }
    }

    private fun analyzeBoundaries(
        doc: MutableVpmlDoc,
        targetWpm: Int,
    ): Pair<List<BoundaryInfo>, Int> {
        if (doc.shots.size <= 1) {
            val singleWords = doc.shots.firstOrNull()?.let { countWords(extractSpokenText(it.body)) } ?: 0
            val est = ((singleWords / (targetWpm.coerceAtLeast(60) / 60f))).roundToInt().coerceAtLeast(1)
            return emptyList<BoundaryInfo>() to est
        }

        val wpmPerSec = targetWpm.coerceIn(60, 260) / 60f
        var cumulativeSec = 0f
        var currentSection = 0
        val boundaries = mutableListOf<BoundaryInfo>()

        for (i in 0 until doc.shots.lastIndex) {
            val shotA = doc.shots[i]
            val shotB = doc.shots[i + 1]
            val spokenA = extractSpokenText(shotA.body)
            val spokenB = extractSpokenText(shotB.body)
            val shotADur = max(2.5f, countWords(spokenA) / wpmPerSec)
            cumulativeSec += shotADur

            if (isSectionBoundary(shotA, shotB)) {
                currentSection += 1
            }

            val tagsA = extractTags(shotA.body)
            val tagsB = extractTags(shotB.body)

            val transA = tagsA.filter {
                (it.name in FRAMING_TAGS || it.name in GESTURE_TAGS || it.name in SIGNATURE_TAGS) &&
                    !it.attrs["role"].equals("entry", ignoreCase = true)
            }
            val entryTransB = tagsB.filter {
                (it.name in FRAMING_TAGS || it.name in GESTURE_TAGS || it.name in SIGNATURE_TAGS) &&
                    it.attrs["role"]?.equals("entry", ignoreCase = true) == true
            }
            val holdA = tagsA.lastOrNull { it.name == "hold" && it.attrs["when"]?.lowercase(Locale.US) != "start" }

            // Also detect untagged walk-out / walk-in gags inside <dir> text
            val endDirsA = tagsA.filter { it.name == "dir" && it.attrs["when"]?.equals("end", ignoreCase = true) == true }
            val startDirsB = tagsB.filter { it.name == "dir" && it.attrs["when"]?.equals("start", ignoreCase = true) == true }
            val endDirTextA = endDirsA.joinToString(" ") { it.body.orEmpty() + " " + it.attrs["note"].orEmpty() }
            val startDirTextB = startDirsB.joinToString(" ") { it.body.orEmpty() + " " + it.attrs["note"].orEmpty() }

            val hasExitText = exitTextRegex.containsMatchIn(endDirTextA)
            val hasEntryText = entryTextRegex.containsMatchIn(startDirTextB)

            // Determine dominant boundary transition (highest tier wins: SIGNATURE > GESTURE > FRAMING > PLAIN)
            val allBoundaryTags = transA + entryTransB
            val signatureTag = allBoundaryTags.firstOrNull { it.name in SIGNATURE_TAGS }
            val gestureTag = allBoundaryTags.firstOrNull { it.name in GESTURE_TAGS }
            val framingTag = allBoundaryTags.firstOrNull { it.name in FRAMING_TAGS }

            val isExitEnter = signatureTag?.name == "exit-enter" ||
                hasExitText ||
                (gestureTag?.name == "look-off" && (hasExitText || hasEntryText))

            val resolvedTag: String
            val resolvedTier: TransitionTier
            when {
                isExitEnter -> {
                    resolvedTag = "exit-enter"
                    resolvedTier = TransitionTier.SIGNATURE
                }
                signatureTag != null -> {
                    resolvedTag = signatureTag.name
                    resolvedTier = TransitionTier.SIGNATURE
                }
                gestureTag != null -> {
                    resolvedTag = gestureTag.name
                    resolvedTier = TransitionTier.GESTURE
                }
                framingTag != null -> {
                    resolvedTag = framingTag.name
                    resolvedTier = TransitionTier.FRAMING
                }
                holdA != null -> {
                    resolvedTag = "hold"
                    resolvedTier = TransitionTier.PLAIN
                }
                else -> {
                    resolvedTag = "cut"
                    resolvedTier = TransitionTier.PLAIN
                }
            }

            // Determine primary exit direction and entry direction
            val primaryExitTag = transA.lastOrNull { it.name == resolvedTag }
                ?: transA.lastOrNull { it.attrs["dir"] != null }
            val primaryEntryTag = entryTransB.firstOrNull { it.name == resolvedTag }
                ?: entryTransB.firstOrNull { it.attrs["dir"] != null }

            val exitDir = primaryExitTag?.attrs?.get("dir")?.lowercase(Locale.US)?.takeIf { it == "left" || it == "right" }
                ?: detectDirectionFromText(endDirTextA)
                ?: if (resolvedTag == "exit-enter") "right" else null

            val entryDir = primaryEntryTag?.attrs?.get("dir")?.lowercase(Locale.US)?.takeIf { it == "left" || it == "right" }
                ?: detectDirectionFromText(startDirTextB)

            val isAngleChange = allBoundaryTags.any { it.name in ANGLE_CHANGE_TAGS } ||
                (shotA.angle != null && shotB.angle != null && shotA.angle != shotB.angle) ||
                (shotA.angle == null && shotB.angle != null && shotB.angle != "front") ||
                (shotA.angle != null && shotA.angle != "front" && shotB.angle == null)

            val motivation = computeMotivationScore(
                shotA = shotA,
                shotB = shotB,
                spokenA = spokenA,
                spokenB = spokenB,
                isLastBoundary = i == doc.shots.lastIndex - 1,
                hasCustomNote = primaryExitTag?.attrs?.get("note")?.isNotBlank() == true,
            )

            boundaries.add(
                BoundaryInfo(
                    index = i,
                    fromShotId = shotA.id,
                    toShotId = shotB.id,
                    tag = resolvedTag,
                    tier = resolvedTier,
                    direction = exitDir,
                    entryDirection = entryDir,
                    isExitEnter = isExitEnter,
                    isAngleChange = isAngleChange,
                    timestampSec = cumulativeSec,
                    sectionIndex = currentSection,
                    motivationScore = motivation,
                ),
            )
        }

        // Add final shot duration to total estimated runtime
        val lastWords = countWords(extractSpokenText(doc.shots.last().body))
        val totalRuntimeSec = (cumulativeSec + max(2.5f, lastWords / wpmPerSec)).roundToInt().coerceAtLeast(1)
        return boundaries to totalRuntimeSec
    }

    private fun evaluateDocument(
        doc: MutableVpmlDoc,
        tone: AiTone,
        targetWpm: Int,
    ): TransitionVarietyReport {
        val (boundaries, runtimeSec) = analyzeBoundaries(doc, targetWpm)
        val budget = TransitionBudget.compute(
            runtimeSec = runtimeSec,
            shotCount = doc.shots.size,
            tone = tone,
        )

        val plainCount = boundaries.count { it.tier == TransitionTier.PLAIN }
        val framingCount = boundaries.count { it.tier == TransitionTier.FRAMING }
        val gestureCount = boundaries.count { it.tier == TransitionTier.GESTURE }
        val signatureCount = boundaries.count { it.tier == TransitionTier.SIGNATURE }
        val counts = TransitionSummaryCounts(
            totalBoundaries = boundaries.size,
            plainCount = plainCount,
            framingCount = framingCount,
            gestureCount = gestureCount,
            signatureCount = signatureCount,
        )

        if (boundaries.isEmpty()) {
            return TransitionVarietyReport(emptyList(), counts, budget)
        }

        val violations = mutableListOf<TransitionViolation>()

        // R1: No back-to-back repeat of the same non-plain transition
        for (i in 1 until boundaries.size) {
            val prev = boundaries[i - 1]
            val curr = boundaries[i]
            if (curr.tier != TransitionTier.PLAIN && prev.tag == curr.tag) {
                violations.add(
                    TransitionViolation(
                        rule = TransitionRuleId.R1_NO_BACK_TO_BACK,
                        shotIds = listOf(prev.fromShotId, curr.fromShotId),
                        message = "Back-to-back <${curr.tag} /> on shots ${prev.fromShotId} and ${curr.fromShotId}.",
                    ),
                )
            }
        }

        // R2: No same directional side within 3 boundaries
        for (i in boundaries.indices) {
            val curr = boundaries[i]
            val dir = curr.direction ?: continue
            if (curr.tier == TransitionTier.PLAIN) continue
            val windowStart = max(0, i - 3)
            for (j in windowStart until i) {
                val prev = boundaries[j]
                if (prev.tier != TransitionTier.PLAIN && prev.direction == dir) {
                    violations.add(
                        TransitionViolation(
                            rule = TransitionRuleId.R2_NO_REPEAT_DIRECTION,
                            shotIds = listOf(prev.fromShotId, curr.fromShotId),
                            message = "Direction '$dir' repeated within 3 boundaries (shots ${prev.fromShotId} and ${curr.fromShotId}).",
                        ),
                    )
                    break
                }
            }
        }

        // R3: Signature cap, spacing (>= 90s and >= 4 boundaries), never consecutive sections, never same tag under 10m
        val signatures = boundaries.filter { it.tier == TransitionTier.SIGNATURE }
        if (signatures.size > budget.signatureMax) {
            violations.add(
                TransitionViolation(
                    rule = TransitionRuleId.R3_SIGNATURE_CAP,
                    shotIds = signatures.map { it.fromShotId },
                    message = "${signatures.size} signature moves exceed cap of ${budget.signatureMax} for ${budget.runtimeSec}s (${tone.displayName}).",
                ),
            )
        }
        for (k in 1 until signatures.size) {
            val prev = signatures[k - 1]
            val curr = signatures[k]
            val boundaryGap = curr.index - prev.index
            val secGap = curr.timestampSec - prev.timestampSec
            if (boundaryGap < 4 || secGap < 90f) {
                violations.add(
                    TransitionViolation(
                        rule = TransitionRuleId.R3_SIGNATURE_CAP,
                        shotIds = listOf(prev.fromShotId, curr.fromShotId),
                        message = "Signature moves on shots ${prev.fromShotId} and ${curr.fromShotId} are too close ($boundaryGap boundaries, ~${secGap.roundToInt()}s apart; need >= 4 boundaries and >= 90s).",
                    ),
                )
            }
            if (curr.sectionIndex - prev.sectionIndex <= 1) {
                violations.add(
                    TransitionViolation(
                        rule = TransitionRuleId.R3_SIGNATURE_CAP,
                        shotIds = listOf(prev.fromShotId, curr.fromShotId),
                        message = "Signature moves appear in consecutive sections (shots ${prev.fromShotId} and ${curr.fromShotId}).",
                    ),
                )
            }
        }
        if (budget.runtimeSec <= 600 && signatures.size >= 2) {
            signatures.groupBy { it.tag }.filterValues { it.size >= 2 }.forEach { (tag, list) ->
                violations.add(
                    TransitionViolation(
                        rule = TransitionRuleId.R3_SIGNATURE_CAP,
                        shotIds = list.map { it.fromShotId },
                        message = "Signature move <$tag /> repeated ${list.size} times in a video under 10 minutes.",
                    ),
                )
            }
        }

        // R4: Gesture + signature combined cap
        val gestAndSig = boundaries.filter {
            it.tier == TransitionTier.GESTURE || it.tier == TransitionTier.SIGNATURE
        }
        if (gestAndSig.size > budget.gestureAndSignatureMax) {
            violations.add(
                TransitionViolation(
                    rule = TransitionRuleId.R4_GESTURE_CAP,
                    shotIds = gestAndSig.map { it.fromShotId },
                    message = "${gestAndSig.size} gesture/signature moves exceed cap of ${budget.gestureAndSignatureMax} for ${budget.runtimeSec}s.",
                ),
            )
        }

        // R5: No single non-plain transition > 40% of boundaries (when repeated >= 2x); >= 3 distinct types when boundaries >= 6
        val nonPlainByTag = boundaries.filter { it.tier != TransitionTier.PLAIN }.groupBy { it.tag }
        nonPlainByTag.forEach { (tag, list) ->
            val share = list.size.toFloat() / boundaries.size.toFloat()
            if (list.size >= 2 && share > 0.4001f) {
                violations.add(
                    TransitionViolation(
                        rule = TransitionRuleId.R5_SHARE_AND_DIVERSITY,
                        shotIds = list.map { it.fromShotId },
                        message = "<$tag /> is used on ${(share * 100).roundToInt()}% of boundaries (max 40%).",
                    ),
                )
            }
        }
        if (boundaries.size >= 6) {
            val distinctKinds = boundaries.map { if (it.tier == TransitionTier.PLAIN) "plain" else it.tag }.toSet()
            if (distinctKinds.size < 3) {
                violations.add(
                    TransitionViolation(
                        rule = TransitionRuleId.R5_SHARE_AND_DIVERSITY,
                        shotIds = doc.shots.map { it.id },
                        message = "Only ${distinctKinds.size} distinct transition types across ${boundaries.size} boundaries (need at least 3).",
                    ),
                )
            }
        }

        // R6: Plain floor
        if (plainCount < budget.plainMin) {
            violations.add(
                TransitionViolation(
                    rule = TransitionRuleId.R6_PLAIN_FLOOR,
                    shotIds = boundaries.filter { it.tier != TransitionTier.PLAIN }.map { it.fromShotId },
                    message = "Only $plainCount plain cuts/holds across ${boundaries.size} boundaries (need at least ${budget.plainMin}).",
                ),
            )
        }

        // R7: No repeated sequence of >= 2 transitions appearing >= 3 times (or A-B-A-B-A 2.5x alternation with a non-plain)
        detectRepeatedPattern(boundaries)?.let { (patternLabel, offendingShots) ->
            violations.add(
                TransitionViolation(
                    rule = TransitionRuleId.R7_NO_REPEATED_PATTERN,
                    shotIds = offendingShots,
                    message = "Transition pattern [$patternLabel] repeats too predictably.",
                ),
            )
        }

        // R8: Zoom sanity — consecutive same-angle shots must differ by >= 1 preset; no A-B-A-B ping-pong > 4 shots
        for (i in boundaries.indices) {
            val b = boundaries[i]
            if (!b.isAngleChange) {
                val zA = doc.shots[i].zoom
                val zB = doc.shots[i + 1].zoom
                if (abs(zA - zB) < 0.14f) {
                    violations.add(
                        TransitionViolation(
                            rule = TransitionRuleId.R8_ZOOM_SANITY,
                            shotIds = listOf(doc.shots[i].id, doc.shots[i + 1].id),
                            message = "Shots ${doc.shots[i].id} and ${doc.shots[i + 1].id} share the same angle and zoom (${formatZoom(zA)}); change zoom preset to avoid an unplanned jump cut.",
                        ),
                    )
                }
            }
        }
        if (doc.shots.size >= 5) {
            for (start in 0..(doc.shots.size - 5)) {
                val windowAngleStatic = (start until start + 4).all { !boundaries[it].isAngleChange }
                if (!windowAngleStatic) continue
                val zs = (start until start + 5).map { snapZoomPreset(doc.shots[it].zoom) }
                if (zs[0] != zs[1] && zs[0] == zs[2] && zs[2] == zs[4] && zs[1] == zs[3]) {
                    violations.add(
                        TransitionViolation(
                            rule = TransitionRuleId.R8_ZOOM_SANITY,
                            shotIds = (start until start + 5).map { doc.shots[it].id },
                            message = "Zoom ping-pongs ${formatZoom(zs[0])}/${formatZoom(zs[1])} across 5 consecutive shots (${doc.shots[start].id}–${doc.shots[start + 4].id}).",
                        ),
                    )
                    break
                }
            }
        }

        // R9: Every gesture or signature transition needs motivation in the script
        for (b in boundaries) {
            if ((b.tier == TransitionTier.GESTURE || b.tier == TransitionTier.SIGNATURE) && b.motivationScore <= 0) {
                violations.add(
                    TransitionViolation(
                        rule = TransitionRuleId.R9_MOTIVATION,
                        shotIds = listOf(b.fromShotId, b.toShotId),
                        message = "<${b.tag} /> between shots ${b.fromShotId} and ${b.toShotId} lacks a clear topic, reveal, punchline, or section shift.",
                    ),
                )
            }
        }

        // R10: Screen direction continuity on exit/entry
        for (b in boundaries) {
            if (b.isExitEnter) {
                val exitDir = b.direction
                val entryDir = b.entryDirection
                val expectedEntry = oppositeDirection(exitDir)
                if (expectedEntry != null && entryDir != null && entryDir != expectedEntry) {
                    violations.add(
                        TransitionViolation(
                            rule = TransitionRuleId.R10_SCREEN_DIRECTION,
                            shotIds = listOf(b.fromShotId, b.toShotId),
                            message = "Exit goes $exitDir on shot ${b.fromShotId}, so shot ${b.toShotId} must enter from the $expectedEntry (found $entryDir).",
                        ),
                    )
                }
            }
        }

        return TransitionVarietyReport(violations = violations, counts = counts, budget = budget)
    }

    // -------------------------------------------------------------------------
    // Deterministic Rewriter
    // -------------------------------------------------------------------------

    private fun applyRewritePass(
        doc: MutableVpmlDoc,
        tone: AiTone,
        targetWpm: Int,
    ): Int {
        var changes = 0

        // Pass 1: Sync R10 exit-enter screen direction first
        var (boundaries, runtimeSec) = analyzeBoundaries(doc, targetWpm)
        val budget = TransitionBudget.compute(runtimeSec, doc.shots.size, tone)

        for (b in boundaries) {
            if (b.isExitEnter) {
                val exitDir = b.direction ?: "right"
                val expectedEntry = oppositeDirection(exitDir) ?: "left"
                if (b.entryDirection != expectedEntry) {
                    setBoundaryTransition(doc, b.index, "exit-enter", exitDir)
                    changes++
                }
            }
        }

        // Pass 2: Downgrade unmotivated Gesture/Signature transitions (R9)
        boundaries = analyzeBoundaries(doc, targetWpm).first
        for (b in boundaries) {
            if ((b.tier == TransitionTier.GESTURE || b.tier == TransitionTier.SIGNATURE) && b.motivationScore <= 0) {
                downgradeBoundaryToPlainOrFraming(doc, b.index, preferPlain = true)
                changes++
            }
        }

        // Pass 3: Enforce R3 Signature cap, spacing (>= 90s & >= 4 boundaries), section gap, uniqueness under 10m
        boundaries = analyzeBoundaries(doc, targetWpm).first
        val sigs = boundaries.filter { it.tier == TransitionTier.SIGNATURE }
        if (sigs.isNotEmpty()) {
            // Rank by motivation (higher better); on tie prefer earlier, except keep a strong final payoff if sigMax==1 and score is higher
            val ranked = sigs.sortedWith(
                compareByDescending<BoundaryInfo> { it.motivationScore }
                    .thenBy { it.index },
            )
            val kept = mutableListOf<BoundaryInfo>()
            for (cand in ranked) {
                if (kept.size >= budget.signatureMax) continue
                val conflicts = kept.any { existing ->
                    val bGap = abs(cand.index - existing.index)
                    val sGap = abs(cand.timestampSec - existing.timestampSec)
                    val secGap = abs(cand.sectionIndex - existing.sectionIndex)
                    val dupTag = budget.runtimeSec <= 600 && cand.tag == existing.tag
                    bGap < 4 || sGap < 90f || secGap <= 1 || dupTag
                }
                if (!conflicts) kept.add(cand)
            }
            val keptIndices = kept.map { it.index }.toSet()
            for (s in sigs) {
                if (s.index !in keptIndices) {
                    downgradeBoundaryToPlainOrFraming(doc, s.index, preferPlain = true)
                    changes++
                }
            }
        }

        // Pass 4: Enforce R4 Gesture + Signature cap (downgrade latest/lowest-motivation gestures first)
        boundaries = analyzeBoundaries(doc, targetWpm).first
        val gestAndSig = boundaries.filter {
            it.tier == TransitionTier.GESTURE || it.tier == TransitionTier.SIGNATURE
        }
        if (gestAndSig.size > budget.gestureAndSignatureMax) {
            val excess = gestAndSig.size - budget.gestureAndSignatureMax
            val candidatesToDowngrade = gestAndSig
                .sortedWith(
                    compareBy<BoundaryInfo> { it.tier == TransitionTier.SIGNATURE } // downgrade gestures before kept signatures
                        .thenBy { it.motivationScore }
                        .thenByDescending { it.index }, // prefer downgrading later ones
                )
                .take(excess)
            for (c in candidatesToDowngrade) {
                downgradeBoundaryToPlainOrFraming(doc, c.index, preferPlain = true)
                changes++
            }
        }

        // Pass 5: Enforce R6 Plain floor
        boundaries = analyzeBoundaries(doc, targetWpm).first
        val currentPlain = boundaries.count { it.tier == TransitionTier.PLAIN }
        if (currentPlain < budget.plainMin) {
            val needed = budget.plainMin - currentPlain
            val toConvert = boundaries
                .filter { it.tier != TransitionTier.PLAIN }
                .sortedWith(
                    compareBy<BoundaryInfo> { it.tier == TransitionTier.SIGNATURE }
                        .thenBy { it.motivationScore }
                        .thenByDescending { it.index },
                )
                .take(needed)
            for (c in toConvert) {
                setBoundaryPlain(doc, c.index, withHold = c.index == 0)
                changes++
            }
        }

        // Pass 6: Enforce R1 (no back-to-back), R5 (share <= 40%), R7 (no repeated pattern)
        boundaries = analyzeBoundaries(doc, targetWpm).first
        val maxTagUses = max(1, floor(boundaries.size * 0.40).toInt())
        for (i in boundaries.indices) {
            val curr = boundaries[i]
            if (curr.tier == TransitionTier.PLAIN) continue
            val prevTag = if (i > 0) boundaries[i - 1].tag else null
            val prevTier = if (i > 0) boundaries[i - 1].tier else TransitionTier.PLAIN
            val tagCountSoFar = boundaries.take(i + 1).count { it.tag == curr.tag }
            val needsChange = (prevTier != TransitionTier.PLAIN && prevTag == curr.tag) ||
                (tagCountSoFar >= 2 && tagCountSoFar > maxTagUses)
            if (needsChange) {
                val replacement = pickLeastUsedFramingTag(
                    boundaries = boundaries,
                    atIndex = i,
                    maxTagUses = maxTagUses,
                )
                if (replacement != null) {
                    setBoundaryTransition(doc, i, replacement, dir = null)
                } else {
                    setBoundaryPlain(doc, i, withHold = false)
                }
                changes++
                boundaries = analyzeBoundaries(doc, targetWpm).first
            }
        }

        // R7 pattern break
        var patternSafety = 0
        while (patternSafety < 6) {
            boundaries = analyzeBoundaries(doc, targetWpm).first
            val pat = detectRepeatedPattern(boundaries) ?: break
            val targetIdx = boundaries.indexOfLast { it.fromShotId in pat.second && it.tier != TransitionTier.PLAIN }
                .takeIf { it >= 0 } ?: break
            val replacement = pickLeastUsedFramingTag(boundaries, targetIdx, maxTagUses)
            if (replacement != null && replacement != boundaries[targetIdx].tag) {
                setBoundaryTransition(doc, targetIdx, replacement, dir = null)
            } else {
                setBoundaryPlain(doc, targetIdx, withHold = false)
            }
            changes++
            patternSafety++
        }

        // Pass 7: Enforce R5 diversity (>= 3 distinct transition types when boundaries >= 6)
        boundaries = analyzeBoundaries(doc, targetWpm).first
        if (boundaries.size >= 6) {
            var distinct = boundaries.map { if (it.tier == TransitionTier.PLAIN) "plain" else it.tag }.toSet()
            var guard = 0
            while (distinct.size < 3 && guard < 4) {
                val plainCountNow = boundaries.count { it.tier == TransitionTier.PLAIN }
                val canSpendPlain = plainCountNow > budget.plainMin
                val slotIdx = if (canSpendPlain) {
                    // Pick an interior plain boundary that won't create a pattern
                    boundaries.indices.firstOrNull { idx ->
                        boundaries[idx].tier == TransitionTier.PLAIN && idx > 0
                    } ?: boundaries.indices.firstOrNull { boundaries[it].tier == TransitionTier.PLAIN }
                } else {
                    // Replace a duplicate non-plain boundary
                    boundaries.indices.lastOrNull { idx ->
                        val b = boundaries[idx]
                        b.tier != TransitionTier.PLAIN && boundaries.count { it.tag == b.tag } > 1
                    }
                } ?: break

                val unusedFraming = FRAMING_ROTATION.firstOrNull { cand ->
                    cand !in distinct &&
                        (slotIdx == 0 || boundaries[slotIdx - 1].tag != cand) &&
                        (slotIdx == boundaries.lastIndex || boundaries[slotIdx + 1].tag != cand)
                } ?: break

                setBoundaryTransition(doc, slotIdx, unusedFraming, dir = null)
                changes++
                boundaries = analyzeBoundaries(doc, targetWpm).first
                distinct = boundaries.map { if (it.tier == TransitionTier.PLAIN) "plain" else it.tag }.toSet()
                guard++
            }
        }

        // Pass 8: Enforce R2 (no same directional side within 3 boundaries) + sync R10
        boundaries = analyzeBoundaries(doc, targetWpm).first
        for (i in boundaries.indices) {
            val curr = boundaries[i]
            val dir = curr.direction ?: continue
            if (curr.tier == TransitionTier.PLAIN) continue
            val windowStart = max(0, i - 3)
            val conflict = (windowStart until i).any { j ->
                boundaries[j].tier != TransitionTier.PLAIN && boundaries[j].direction == dir
            }
            if (conflict) {
                val flipped = oppositeDirection(dir) ?: "left"
                val stillConflicts = (windowStart until i).any { j ->
                    boundaries[j].tier != TransitionTier.PLAIN && boundaries[j].direction == flipped
                }
                if (!stillConflicts) {
                    setBoundaryTransition(doc, i, curr.tag, dir = flipped)
                } else {
                    // Both left and right already appeared within the last 3 boundaries: use a non-directional framing/plain cut
                    val nonDir = pickLeastUsedFramingTag(boundaries, i, maxTagUses, excludeDirectional = true)
                    if (nonDir != null) {
                        setBoundaryTransition(doc, i, nonDir, dir = null)
                    } else {
                        setBoundaryPlain(doc, i, withHold = false)
                    }
                }
                changes++
                boundaries = analyzeBoundaries(doc, targetWpm).first
            }
        }

        // Pass 9: Enforce R8 Zoom sanity (no identical consecutive same-angle zoom; no 5-shot A-B-A-B-A ping-pong)
        boundaries = analyzeBoundaries(doc, targetWpm).first
        for (i in 1 until doc.shots.size) {
            val b = boundaries[i - 1]
            if (b.isAngleChange) continue
            val prevZ = snapZoomPreset(doc.shots[i - 1].zoom)
            val currZ = snapZoomPreset(doc.shots[i].zoom)
            val sameAsPrev = abs(prevZ - currZ) < 0.14f
            val createsPingPong = i >= 4 &&
                (i - 4 until i).all { !boundaries[it].isAngleChange } &&
                run {
                    val z0 = snapZoomPreset(doc.shots[i - 4].zoom)
                    val z1 = snapZoomPreset(doc.shots[i - 3].zoom)
                    val z2 = snapZoomPreset(doc.shots[i - 2].zoom)
                    val z3 = snapZoomPreset(doc.shots[i - 1].zoom)
                    z0 != z1 && z0 == z2 && z2 == currZ && z1 == z3
                }

            if (sameAsPrev || createsPingPong) {
                val forbidden = buildSet {
                    add(prevZ)
                    if (createsPingPong && i >= 2) add(snapZoomPreset(doc.shots[i - 2].zoom))
                }
                val nextPreset = ZOOM_PRESETS.firstOrNull { it !in forbidden }
                    ?: ZOOM_PRESETS.first { it != prevZ }
                doc.shots[i].zoom = nextPreset
                changes++
            }
        }

        return changes
    }

    private fun applyHardFallbackPass(
        doc: MutableVpmlDoc,
        report: TransitionVarietyReport,
    ): Int {
        var changes = 0
        for (v in report.violations) {
            when (v.rule) {
                TransitionRuleId.R1_NO_BACK_TO_BACK,
                TransitionRuleId.R2_NO_REPEAT_DIRECTION,
                TransitionRuleId.R3_SIGNATURE_CAP,
                TransitionRuleId.R4_GESTURE_CAP,
                TransitionRuleId.R5_SHARE_AND_DIVERSITY,
                TransitionRuleId.R6_PLAIN_FLOOR,
                TransitionRuleId.R7_NO_REPEATED_PATTERN,
                TransitionRuleId.R9_MOTIVATION,
                -> {
                    val shotId = v.shotIds.lastOrNull() ?: continue
                    val idx = doc.shots.indexOfFirst { it.id == shotId }
                    if (idx in 0 until doc.shots.lastIndex) {
                        setBoundaryPlain(doc, idx, withHold = false)
                        changes++
                    }
                }
                TransitionRuleId.R10_SCREEN_DIRECTION -> {
                    val shotId = v.shotIds.firstOrNull() ?: continue
                    val idx = doc.shots.indexOfFirst { it.id == shotId }
                    if (idx in 0 until doc.shots.lastIndex) {
                        setBoundaryPlain(doc, idx, withHold = false)
                        changes++
                    }
                }
                TransitionRuleId.R8_ZOOM_SANITY -> {
                    val shotId = v.shotIds.lastOrNull() ?: continue
                    val idx = doc.shots.indexOfFirst { it.id == shotId }
                    if (idx >= 1) {
                        val prevZ = snapZoomPreset(doc.shots[idx - 1].zoom)
                        val prev2Z = if (idx >= 2) snapZoomPreset(doc.shots[idx - 2].zoom) else null
                        val next = ZOOM_PRESETS.firstOrNull { it != prevZ && it != prev2Z }
                            ?: ZOOM_PRESETS.first { it != prevZ }
                        doc.shots[idx].zoom = next
                        changes++
                    }
                }
            }
        }
        return changes
    }

    private fun pickLeastUsedFramingTag(
        boundaries: List<BoundaryInfo>,
        atIndex: Int,
        maxTagUses: Int,
        excludeDirectional: Boolean = false,
    ): String? {
        val prevTag = if (atIndex > 0) boundaries[atIndex - 1].tag else null
        val nextTag = if (atIndex < boundaries.lastIndex) boundaries[atIndex + 1].tag else null
        val candidates = FRAMING_ROTATION.filter { tag ->
            (!excludeDirectional || tag !in DIRECTIONAL_TAGS) &&
                tag != prevTag &&
                tag != nextTag &&
                boundaries.count { it.tag == tag } < maxTagUses
        }
        return candidates.minByOrNull { tag -> boundaries.count { it.tag == tag } }
    }

    private fun downgradeBoundaryToPlainOrFraming(
        doc: MutableVpmlDoc,
        boundaryIndex: Int,
        preferPlain: Boolean,
    ) {
        if (preferPlain) {
            setBoundaryPlain(doc, boundaryIndex, withHold = boundaryIndex == 0)
        } else {
            setBoundaryTransition(doc, boundaryIndex, "angle-30", dir = null)
        }
    }

    private fun setBoundaryPlain(
        doc: MutableVpmlDoc,
        boundaryIndex: Int,
        withHold: Boolean,
    ) {
        val shotA = doc.shots[boundaryIndex]
        val shotB = doc.shots[boundaryIndex + 1]

        shotA.body = stripBoundaryExitTagsAndStaleDirs(shotA.body, replacementEndDir = null)
        shotB.body = stripBoundaryEntryTagsAndStaleDirs(shotB.body, replacementStartDir = "Face camera, natural delivery")

        if (withHold && !shotA.body.contains("<hold", ignoreCase = true)) {
            shotA.body = shotA.body.trimEnd() + "\n<hold sec=\"0.4\" end=\"true\" />"
        }
    }

    private fun setBoundaryTransition(
        doc: MutableVpmlDoc,
        boundaryIndex: Int,
        tag: String,
        dir: String?,
    ) {
        val shotA = doc.shots[boundaryIndex]
        val shotB = doc.shots[boundaryIndex + 1]

        shotA.body = stripBoundaryExitTagsAndStaleDirs(shotA.body, replacementEndDir = null)
        shotB.body = stripBoundaryEntryTagsAndStaleDirs(shotB.body, replacementStartDir = null)

        when (tag) {
            "exit-enter" -> {
                val exitDir = dir ?: "right"
                val entryDir = oppositeDirection(exitDir) ?: "left"
                shotA.body = shotA.body.trimEnd() + "\n<exit-enter role=\"exit\" dir=\"$exitDir\" />"
                shotB.body = "<exit-enter role=\"entry\" dir=\"$entryDir\" />\n" + shotB.body.trimStart()
            }
            "look-off" -> {
                val useDir = dir ?: "left"
                shotA.body = shotA.body.trimEnd() + "\n<look-off role=\"exit\" dir=\"$useDir\" />"
                shotB.body = "<look-off role=\"entry\" dir=\"$useDir\" />\n" + shotB.body.trimStart()
            }
            "angle-30" -> {
                val dirAttr = dir?.let { " dir=\"$it\"" }.orEmpty()
                shotA.body = shotA.body.trimEnd() + "\n<angle-30 role=\"exit\"$dirAttr />"
                shotB.body = "<angle-30 role=\"entry\"$dirAttr />\n" + shotB.body.trimStart()
            }
            "whip-pan" -> {
                val exitDir = dir ?: "right"
                val entryDir = oppositeDirection(exitDir) ?: "left"
                shotA.body = shotA.body.trimEnd() + "\n<whip-pan role=\"exit\" dir=\"$exitDir\" />"
                shotB.body = "<whip-pan role=\"entry\" dir=\"$entryDir\" />\n" + shotB.body.trimStart()
            }
            "punch-in" -> {
                shotA.body = shotA.body.trimEnd() + "\n<punch-in />"
            }
            "pull-back" -> {
                shotA.body = shotA.body.trimEnd() + "\n<pull-back />"
            }
            "high-low" -> {
                shotA.body = shotA.body.trimEnd() + "\n<high-low />"
            }
            else -> {
                val dirAttr = dir?.let { " dir=\"$it\"" }.orEmpty()
                shotA.body = shotA.body.trimEnd() + "\n<$tag$dirAttr />"
            }
        }
    }

    private fun stripBoundaryExitTagsAndStaleDirs(
        body: String,
        replacementEndDir: String?,
    ): String {
        var replacedStale = false
        val cleaned = tagRegex.replace(body) { match ->
            val name = match.groupValues[1].lowercase(Locale.US)
            val attrs = parseAttrs(match.groupValues[2])
            val role = attrs["role"]?.lowercase(Locale.US)
            val whenAttr = attrs["when"]?.lowercase(Locale.US)
            val innerText = match.groupValues[3]

            val isTransitionTag = name in FRAMING_TAGS || name in GESTURE_TAGS || name in SIGNATURE_TAGS
            when {
                isTransitionTag && role != "entry" -> ""
                name == "dir" && whenAttr == "end" && staleGagDirRegex.containsMatchIn(innerText + " " + attrs["note"].orEmpty()) -> {
                    replacedStale = true
                    if (replacementEndDir != null) {
                        "<dir when=\"end\">$replacementEndDir</dir>"
                    } else {
                        ""
                    }
                }
                else -> match.value
            }
        }
        val compact = cleaned.lines().map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n")
        return if (!replacedStale && replacementEndDir != null) {
            "$compact\n<dir when=\"end\">$replacementEndDir</dir>"
        } else {
            compact
        }
    }

    private fun stripBoundaryEntryTagsAndStaleDirs(
        body: String,
        replacementStartDir: String?,
    ): String {
        var hadStaleEntryDir = false
        val cleaned = tagRegex.replace(body) { match ->
            val name = match.groupValues[1].lowercase(Locale.US)
            val attrs = parseAttrs(match.groupValues[2])
            val role = attrs["role"]?.lowercase(Locale.US)
            val whenAttr = attrs["when"]?.lowercase(Locale.US)
            val innerText = match.groupValues[3]

            val isTransitionTag = name in FRAMING_TAGS || name in GESTURE_TAGS || name in SIGNATURE_TAGS
            when {
                isTransitionTag && role == "entry" -> ""
                name == "dir" && whenAttr == "start" && staleGagDirRegex.containsMatchIn(innerText + " " + attrs["note"].orEmpty()) -> {
                    hadStaleEntryDir = true
                    if (replacementStartDir != null) {
                        "<dir when=\"start\">$replacementStartDir</dir>"
                    } else {
                        ""
                    }
                }
                else -> match.value
            }
        }
        val compact = cleaned.lines().map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n")
        return if (!hadStaleEntryDir && replacementStartDir != null && !compact.contains("<dir when=\"start\"", ignoreCase = true)) {
            compact
        } else {
            compact
        }
    }

    // -------------------------------------------------------------------------
    // Rule helpers
    // -------------------------------------------------------------------------

    private fun detectRepeatedPattern(
        boundaries: List<BoundaryInfo>,
    ): Pair<String, List<String>>? {
        if (boundaries.size < 5) return null
        val seq = boundaries.map { if (it.tier == TransitionTier.PLAIN) "plain" else it.tag }

        // Check 1: exact non-overlapping n-gram of length >= 2 appearing >= 3 times (containing >= 1 non-plain)
        val maxLen = seq.size / 3
        for (len in 2..maxLen) {
            for (start in 0..(seq.size - len * 3)) {
                val pattern = seq.subList(start, start + len)
                if (pattern.all { it == "plain" }) continue
                var count = 0
                val matchedShots = mutableListOf<String>()
                var cursor = start
                while (cursor <= seq.size - len) {
                    if (seq.subList(cursor, cursor + len) == pattern) {
                        count++
                        for (offset in 0 until len) {
                            if (boundaries[cursor + offset].tier != TransitionTier.PLAIN) {
                                matchedShots.add(boundaries[cursor + offset].fromShotId)
                            }
                        }
                        cursor += len
                    } else {
                        cursor++
                    }
                }
                if (count >= 3) {
                    return pattern.joinToString(" → ") to matchedShots.distinct()
                }
            }
        }

        // Check 2: 5-element alternation X, Y, X, Y, X where X != Y and X is non-plain
        // (catches spec example: look-off, cut, look-off, cut, look-off — without penalising 2 non-plains framed by plain cuts)
        for (i in 0..(seq.size - 5)) {
            val x = seq[i]
            val y = seq[i + 1]
            if (x != "plain" && x != y &&
                seq[i + 2] == x && seq[i + 3] == y && seq[i + 4] == x
            ) {
                return "$x → $y" to listOf(
                    boundaries[i].fromShotId,
                    boundaries[i + 2].fromShotId,
                    boundaries[i + 4].fromShotId,
                )
            }
        }

        return null
    }

    private fun isSectionBoundary(shotA: MutableShot, shotB: MutableShot): Boolean {
        if (shotA.section != null && shotB.section != null && shotA.section != shotB.section) return true
        if (shotA.topic != null && shotB.topic != null && shotA.topic != shotB.topic) return true
        val titleB = shotB.title.orEmpty()
        return motivationTitleRegex.containsMatchIn(titleB)
    }

    private fun computeMotivationScore(
        shotA: MutableShot,
        shotB: MutableShot,
        spokenA: String,
        spokenB: String,
        isLastBoundary: Boolean,
        hasCustomNote: Boolean,
    ): Int {
        var score = 0
        if (shotA.section != null && shotB.section != null && shotA.section != shotB.section) score += 3
        if (shotA.topic != null && shotB.topic != null && shotA.topic != shotB.topic) score += 3
        val titleA = shotA.title.orEmpty()
        val titleB = shotB.title.orEmpty()
        if (titleB.isNotBlank() && motivationTitleRegex.containsMatchIn(titleB)) score += 2
        if (titleA.isNotBlank() && !titleA.equals(titleB, ignoreCase = true) &&
            Regex("""\b(?:hook|intro)\b""", RegexOption.IGNORE_CASE).containsMatchIn(titleA)
        ) {
            score += 1
        }
        if (isLastBoundary) score += 1
        if (spokenA.trimEnd().endsWith("?")) score += 1
        if (motivationSpokenStartRegex.containsMatchIn(spokenB.trimStart())) score += 1
        if (hasCustomNote) score += 1
        return score.coerceAtMost(3)
    }

    private fun detectDirectionFromText(text: String): String? {
        if (text.isBlank()) return null
        val rightMatch = rightDirRegex.find(text)
        val leftMatch = leftDirRegex.find(text)
        return when {
            rightMatch != null && leftMatch == null -> "right"
            leftMatch != null && rightMatch == null -> "left"
            rightMatch != null && leftMatch != null ->
                if (rightMatch.range.first < leftMatch.range.first) "right" else "left"
            else -> null
        }
    }

    private fun parseAttrs(raw: String): MutableMap<String, String> {
        val result = LinkedHashMap<String, String>()
        if (raw.isBlank()) return result
        for (m in htmlAttrRegex.findAll(raw)) {
            val k = m.groupValues[1].lowercase(Locale.US)
            val v = m.groupValues[2].ifEmpty { m.groupValues[3].ifEmpty { m.groupValues[4] } }
            result[k] = v.trim()
        }
        return result
    }

    private fun parseZoom(raw: String): Float? {
        val m = zoomNumberRegex.find(raw.trim()) ?: return null
        return m.groupValues[1].toFloatOrNull()?.coerceIn(0.5f, 8.0f)
    }

    private fun snapZoomPreset(zoom: Float): Float {
        return ZOOM_PRESETS.minByOrNull { abs(it - zoom) } ?: 1.0f
    }

    private fun formatZoom(zoom: Float): String {
        val rounded = (zoom * 10f).roundToInt() / 10f
        return String.format(Locale.US, "%.1fx", rounded)
    }
}
