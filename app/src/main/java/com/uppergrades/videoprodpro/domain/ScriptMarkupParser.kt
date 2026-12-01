package com.uppergrades.videoprodpro.domain

import com.uppergrades.videoprodpro.data.CueMarker

data class ParsedScript(
    val title: String?,
    val spokenScript: String,
    val startDirections: List<String>,
    val endDirections: List<String>,
    val cueMarkers: List<CueMarker>,
)

object ScriptMarkupParser {

    private val frontmatterRegex = Regex("""^\s*---\s*\r?\n([\s\S]*?)\r?\n---\s*(?:\r?\n|$)""")
    private val directionTagRegex = Regex(
        """(?:\[\s*(START|END|CUE|DIR|DIRECTION)\s*:\s*([^\]]+?)\s*]|<!--\s*(START|END|CUE|DIR|DIRECTION)\s*:\s*([\s\S]*?)\s*-->)""",
        RegexOption.IGNORE_CASE,
    )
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

    fun parse(rawInput: String): ParsedScript {
        var remaining = rawInput.replace("\r\n", "\n").replace("\r", "\n")
        var title: String? = null
        val startDirections = mutableListOf<String>()
        val endDirections = mutableListOf<String>()

        // 1. Parse optional YAML-like frontmatter block
        val fmMatch = frontmatterRegex.find(remaining)
        if (fmMatch != null) {
            val fmBody = fmMatch.groupValues[1]
            for (line in fmBody.lines()) {
                val idx = line.indexOf(':')
                if (idx <= 0) continue
                val key = line.substring(0, idx).trim().lowercase()
                val value = line.substring(idx + 1).trim().trim('"', '\'')
                if (value.isBlank()) continue
                when (key) {
                    "title", "scene" -> if (title == null) title = value
                    "start", "start_direction", "start_directions" -> startDirections.add(value)
                    "end", "end_direction", "end_directions" -> endDirections.add(value)
                }
            }
            remaining = remaining.substring(fmMatch.range.last + 1)
        }

        // 2. Check for structured dashed sections (e.g. SPEAK THIS / VISUAL / FRAMING NOTE)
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
            // Only parse the spoken section body for inline tags/text, discarding header metadata
            remaining = spokenParts.joinToString("\n\n")
        } else {
            // 3. Extract optional Markdown H1 title if the first non-blank, non-tag line is `# Title`
            val lines = remaining.lines().toMutableList()
            val firstContentIdx = lines.indexOfFirst { line ->
                val trimmed = line.trim()
                trimmed.isNotEmpty() && !directionTagRegex.matches(trimmed)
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

        // 4. Scan direction tags while building clean spoken text and recording cue offsets
        val rawCueOffsets = mutableListOf<Pair<String, Int>>()
        val spokenBuilder = StringBuilder()
        var cursor = 0

        for (match in directionTagRegex.findAll(remaining)) {
            val textSegment = remaining.substring(cursor, match.range.first)
            spokenBuilder.append(cleanTextSegment(textSegment))

            val tagType = (match.groupValues[1].ifEmpty { match.groupValues[3] }).uppercase()
            val tagValue = (match.groupValues[2].ifEmpty { match.groupValues[4] }).trim()

            if (tagValue.isNotEmpty()) {
                when (tagType) {
                    "START" -> startDirections.add(tagValue)
                    "END" -> endDirections.add(tagValue)
                    "CUE", "DIR", "DIRECTION" -> {
                        rawCueOffsets.add(tagValue to spokenBuilder.length)
                    }
                }
            }
            cursor = match.range.last + 1
        }
        if (cursor < remaining.length) {
            spokenBuilder.append(cleanTextSegment(remaining.substring(cursor)))
        }

        // 5. Normalize extra blank lines and map cue offsets to 0f..1f progress fractions
        val preTrimText = spokenBuilder.toString()
        val leadingWhitespaceCount = preTrimText.indexOfFirst { !it.isWhitespace() }.let {
            if (it == -1) preTrimText.length else it
        }
        val normalizedSpoken = normalizeParagraphSpacing(preTrimText)
        val totalLen = normalizedSpoken.length.coerceAtLeast(1)

        val cueMarkers = rawCueOffsets.map { (cueText, rawOffset) ->
            val adjustedOffset = (rawOffset - leadingWhitespaceCount).coerceIn(0, totalLen)
            val fraction = (adjustedOffset.toFloat() / totalLen.toFloat()).coerceIn(0f, 1f)
            CueMarker(text = cueText, positionFraction = fraction)
        }

        return ParsedScript(
            title = title?.takeIf { it.isNotBlank() },
            spokenScript = normalizedSpoken,
            startDirections = startDirections,
            endDirections = endDirections,
            cueMarkers = cueMarkers,
        )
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
        return result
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
