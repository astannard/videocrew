package com.uppergrades.videoprodpro.domain

import com.uppergrades.videoprodpro.data.Scene

data class SplitScriptResult(
    val firstRawScript: String,
    val secondRawScript: String,
)

/**
 * Pure JVM helper for manual caret-based shot splitting and merging.
 * Handles YAML frontmatter preservation, inline VPML/bracket tag boundary safety,
 * and clean shot title normalization so manual splitting never corrupts markup.
 */
object ShotSplitMergeHelper {

    private val frontmatterRegex = Regex("""\A---\s*\n([\s\S]*?)\n---\s*(?:\n|$)""")
    private val shotTitleSuffixRegex = Regex("""\s*[·—-]\s*Shot\s+\d+(?::\s*(.*))?$""", RegexOption.IGNORE_CASE)

    /**
     * Frontmatter keys that belong to the whole scene and should be carried onto
     * the newly created second shot when splitting a shot that has YAML frontmatter.
     */
    private val inheritedSceneFrontmatterKeys = setOf(
        "topic",
        "subject",
        "voice",
        "voice_id",
        "script_voice",
        "camera",
        "lens",
        "wpm",
        "target_wpm",
    )

    /**
     * Returns true when [rawScript] can be cleanly split into two non-empty shots at [caretIndex].
     * Returns false when [caretIndex] is inside leading YAML frontmatter or when either half
     * would contain no text.
     */
    fun canSplitAtCaret(rawScript: String, caretIndex: Int): Boolean {
        return computeSplitBodies(rawScript, caretIndex) != null
    }

    /**
     * Splits [rawScript] at [caretIndex] into two standalone raw scripts.
     * - If [rawScript] has no YAML frontmatter, both outputs remain clean plain scripts.
     * - If [rawScript] has YAML frontmatter, the first shot keeps its frontmatter (with optional
     *   [firstTitle]) and the second shot inherits scene-level metadata (voice, topic, camera, wpm)
     *   with [secondTitle].
     * - If [caretIndex] lands inside an inline `<...>` or `[...]` tag, nudges to the start of that
     *   tag so tags are never sliced in half.
     */
    fun splitRawScriptAtCaret(
        rawScript: String,
        caretIndex: Int,
        firstTitle: String? = null,
        secondTitle: String? = null,
    ): SplitScriptResult? {
        val parts = computeSplitBodies(rawScript, caretIndex) ?: return null
        val firstRaw = if (parts.frontmatterLines != null) {
            val updatedFirstFm = replaceOrInsertFrontmatterTitle(
                lines = parts.frontmatterLines,
                newTitle = firstTitle,
            )
            formatWithFrontmatter(updatedFirstFm, parts.beforeBody)
        } else {
            parts.beforeBody
        }

        val secondRaw = if (parts.frontmatterLines != null) {
            val inheritedLines = buildList {
                secondTitle?.trim()?.takeIf { it.isNotBlank() }?.let { add("title: $it") }
                for (line in parts.frontmatterLines) {
                    val colonIdx = line.indexOf(':')
                    if (colonIdx <= 0) continue
                    val key = line.substring(0, colonIdx).trim().lowercase()
                    if (key in inheritedSceneFrontmatterKeys) {
                        add(line.trim())
                    }
                }
            }
            if (inheritedLines.isNotEmpty()) {
                formatWithFrontmatter(inheritedLines, parts.afterBody)
            } else {
                parts.afterBody
            }
        } else {
            parts.afterBody
        }

        return SplitScriptResult(
            firstRawScript = firstRaw,
            secondRawScript = secondRaw,
        )
    }

    /**
     * Merges [currentRawScript] onto the end of [previousRawScript].
     * Strips any duplicate YAML frontmatter from [currentRawScript] so metadata never
     * leaks into the middle of the combined spoken script.
     */
    fun mergeRawScripts(
        previousRawScript: String,
        currentRawScript: String,
        mergedTitle: String? = null,
    ): String {
        val prevNormalized = previousRawScript.replace("\r\n", "\n").replace("\r", "\n")
        val currNormalized = currentRawScript.replace("\r\n", "\n").replace("\r", "\n")

        val prevFm = frontmatterRegex.find(prevNormalized)
        val prevFmLines = prevFm?.groupValues?.get(1)?.lines()?.filter { it.isNotBlank() }
        val prevBody = if (prevFm != null) {
            prevNormalized.substring(prevFm.range.last + 1).trim()
        } else {
            prevNormalized.trim()
        }

        val currFm = frontmatterRegex.find(currNormalized)
        val currBody = if (currFm != null) {
            currNormalized.substring(currFm.range.last + 1).trim()
        } else {
            currNormalized.trim()
        }

        val combinedBody = listOf(prevBody, currBody)
            .filter { it.isNotBlank() }
            .joinToString("\n\n")

        return if (prevFmLines != null) {
            val updatedFm = replaceOrInsertFrontmatterTitle(prevFmLines, mergedTitle)
            formatWithFrontmatter(updatedFm, combinedBody)
        } else {
            combinedBody
        }
    }

    /**
     * Updates the `title:` line in leading YAML frontmatter if present; leaves plain scripts unchanged.
     */
    fun updateFrontmatterTitleIfPresent(rawScript: String, newTitle: String): String {
        val normalized = rawScript.replace("\r\n", "\n").replace("\r", "\n")
        val fm = frontmatterRegex.find(normalized) ?: return rawScript
        val fmLines = fm.groupValues[1].lines().filter { it.isNotBlank() }
        val body = normalized.substring(fm.range.last + 1).trim()
        val updatedFm = replaceOrInsertFrontmatterTitle(fmLines, newTitle)
        return formatWithFrontmatter(updatedFm, body)
    }

    /**
     * Extracts the base scene title without any `" · Shot N"` or `" · Shot N: Suffix"` tail.
     */
    fun cleanBaseSceneTitle(scene: Scene): String {
        val parent = scene.parentSceneTitle?.trim()
        if (!parent.isNullOrBlank()) return parent
        return stripShotTitleSuffix(scene.title).ifBlank { "Untitled Scene" }
    }

    fun stripShotTitleSuffix(title: String): String {
        return shotTitleSuffixRegex.replace(title.trim(), "").trim()
    }

    /**
     * Extracts an optional custom shot label (e.g. `"Hook"` from `"Lighting Tips · Shot 1: Hook"`),
     * or null when the title only uses generic numbering (`"Lighting Tips · Shot 1"`).
     */
    fun extractCustomShotSuffix(title: String): String? {
        val match = shotTitleSuffixRegex.find(title.trim()) ?: return null
        return match.groupValues.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
    }

    fun formatShotDisplayTitle(
        baseSceneTitle: String,
        shotNumber: Int,
        customSuffix: String? = null,
    ): String {
        val cleanBase = baseSceneTitle.trim().ifBlank { "Untitled Scene" }
        val cleanSuffix = customSuffix?.trim()?.takeIf { it.isNotBlank() }
        return if (cleanSuffix != null) {
            "$cleanBase · Shot $shotNumber: $cleanSuffix"
        } else {
            "$cleanBase · Shot $shotNumber"
        }
    }

    private data class SplitBodyParts(
        val frontmatterLines: List<String>?,
        val beforeBody: String,
        val afterBody: String,
    )

    private fun computeSplitBodies(rawScript: String, rawCaretIndex: Int): SplitBodyParts? {
        if (rawScript.isBlank()) return null
        val normalized = rawScript.replace("\r\n", "\n").replace("\r", "\n")
        val fmMatch = frontmatterRegex.find(normalized)
        val bodyStartOffset = if (fmMatch != null) fmMatch.range.last + 1 else 0
        val clampedCaret = rawCaretIndex.coerceIn(0, normalized.length)

        // Do not allow splitting inside YAML frontmatter
        if (fmMatch != null && clampedCaret < bodyStartOffset) {
            return null
        }

        val adjustedCaret = snapOutOfInlineTag(normalized, clampedCaret, bodyStartOffset)
        val beforeBody = normalized.substring(bodyStartOffset, adjustedCaret).trim()
        val afterBody = normalized.substring(adjustedCaret).trim()
        if (beforeBody.isEmpty() || afterBody.isEmpty()) {
            return null
        }

        val fmLines = fmMatch?.groupValues?.get(1)?.lines()?.filter { it.isNotBlank() }
        return SplitBodyParts(
            frontmatterLines = fmLines,
            beforeBody = beforeBody,
            afterBody = afterBody,
        )
    }

    /**
     * If [caret] falls strictly inside a `<...>` or `[...]` tag on the same line, snaps it to
     * the opening delimiter so the tag remains intact in the second shot.
     */
    private fun snapOutOfInlineTag(text: String, caret: Int, minOffset: Int): Int {
        val lineStart = text.lastIndexOf('\n', (caret - 1).coerceAtLeast(0))
            .let { if (it < 0) 0 else it + 1 }
            .coerceAtLeast(minOffset)
        val lineEnd = text.indexOf('\n', caret).let { if (it < 0) text.length else it }

        for ((openChar, closeChar) in listOf('<' to '>', '[' to ']')) {
            val lastOpen = text.lastIndexOf(openChar, (caret - 1).coerceAtLeast(0))
            if (lastOpen >= lineStart) {
                val closeAfterOpen = text.indexOf(closeChar, lastOpen + 1)
                if (closeAfterOpen in caret until lineEnd) {
                    return lastOpen.coerceAtLeast(minOffset)
                }
            }
        }
        return caret
    }

    private fun replaceOrInsertFrontmatterTitle(
        lines: List<String>,
        newTitle: String?,
    ): List<String> {
        val cleanedTitle = newTitle?.trim()?.takeIf { it.isNotBlank() } ?: return lines
        var replaced = false
        val updated = lines.map { line ->
            val colonIdx = line.indexOf(':')
            if (colonIdx > 0 && line.substring(0, colonIdx).trim().lowercase() == "title") {
                replaced = true
                "title: $cleanedTitle"
            } else {
                line
            }
        }
        return if (replaced) updated else listOf("title: $cleanedTitle") + updated
    }

    private fun formatWithFrontmatter(frontmatterLines: List<String>, body: String): String {
        return buildString {
            appendLine("---")
            frontmatterLines.forEach { appendLine(it.trim()) }
            appendLine("---")
            if (body.isNotBlank()) {
                appendLine()
                append(body.trim())
            }
        }.trimEnd()
    }
}
