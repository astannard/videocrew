package com.uppergrades.videoprodpro.domain

import com.uppergrades.videoprodpro.data.Take

object TakeFileNameGenerator {

    private val illegalCharsRegex = Regex("""[/\\:*?"<>|\r\n\t]+""")
    private val multiSpaceRegex = Regex("""\s{2,}""")

    fun sanitizeTitle(title: String): String {
        val cleaned = title
            .replace(illegalCharsRegex, " ")
            .replace(multiSpaceRegex, " ")
            .trim()
            .trim('.')
            .take(80)
            .trim()
        return cleaned.ifBlank { "Untitled Scene" }
    }

    fun nextTakeNumber(existingTakes: List<Take>): Int {
        return (existingTakes.maxOfOrNull { it.takeNumber } ?: 0) + 1
    }

    fun sanitizeBaseFileName(rawFileName: String): String {
        val withoutPath = rawFileName.replace('\\', '/').substringAfterLast('/')
        val withoutExt = withoutPath.replace(Regex("""\.(mp4|mov|mkv|webm)$""", RegexOption.IGNORE_CASE), "")
        return sanitizeTitle(withoutExt)
    }

    fun generateFileName(
        sceneTitle: String,
        takeNumber: Int,
        existingFileNames: Set<String> = emptySet(),
        targetFileName: String? = null,
    ): String {
        val base = if (!targetFileName.isNullOrBlank()) {
            sanitizeBaseFileName(targetFileName)
        } else {
            sanitizeTitle(sceneTitle)
        }
        val normalizedExisting = existingFileNames.map { it.lowercase() }.toSet()

        var candidateTake = takeNumber.coerceAtLeast(1)
        while (true) {
            val candidateName = if (candidateTake == 1) {
                "$base.mp4"
            } else {
                "$base - Take $candidateTake.mp4"
            }
            if (candidateName.lowercase() !in normalizedExisting) {
                return candidateName
            }
            candidateTake++
        }
    }
}
