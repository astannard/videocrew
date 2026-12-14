package com.uppergrades.videoprodpro.domain

import com.uppergrades.videoprodpro.data.TransitionCatalog
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipInputStream

data class ImportedSceneDraft(
    val title: String,
    val rawScript: String,
    val parsedScript: ParsedScript,
    val sourceFileName: String,
    val parentSceneTitle: String? = null,
    val shotId: String? = null,
    val shotNumber: Int? = null,
    val totalShotsInScene: Int? = null,
    val driveFileId: String? = null,
    val driveModifiedTime: String? = null,
    val driveFileName: String? = null,
    val driveRelativePath: String? = null,
    val projectId: String? = null,
)

object ZipScriptImporter {

    private const val MAX_ENTRY_BYTES = 2 * 1024 * 1024 // 2 MB per script
    private val leadingOrderPrefixRegex = Regex("""^\d+[\s._-]+""")
    private val naturalChunkRegex = Regex("""(\d+|\D+)""")
    private val indexFileBaseNames = setOf("readme", "index", "summary", "toc", "overview", "manifest")

    fun importFromZip(
        inputStream: InputStream,
        transitionCatalog: TransitionCatalog? = null,
    ): List<ImportedSceneDraft> {
        val entries = mutableListOf<Pair<String, String>>()

        ZipInputStream(inputStream).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val entryName = entry.name
                if (!entry.isDirectory && isSupportedScriptEntry(entryName)) {
                    val content = readBoundedUtf8(zip)
                    if (content.isNotBlank()) {
                        entries.add(entryName to content)
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        // Skip README / index summary files when actual script files are present in the ZIP
        val nonIndexEntries = entries.filterNot { (name, _) -> isIndexOrReadmeFile(name) }
        val selectedEntries = if (nonIndexEntries.isNotEmpty()) nonIndexEntries else entries

        return selectedEntries
            .sortedWith { a, b -> naturalCompare(a.first, b.first) }
            .flatMap { (entryName, content) ->
                importTextFile(
                    fileName = entryName,
                    rawContent = content,
                    transitionCatalog = transitionCatalog,
                )
            }
    }

    /**
     * Imports a single text/markdown script file.
     * - If the file contains VPML v1.1 `<shot>` sections, returns one [ImportedSceneDraft] per shot in order.
     * - Otherwise returns a single-element list for the whole scene.
     */
    fun importTextFile(
        fileName: String,
        rawContent: String,
        transitionCatalog: TransitionCatalog? = null,
    ): List<ImportedSceneDraft> {
        val cleanFallbackTitle = cleanTitleFromFileName(fileName)
        val sourceName = fileName.substringAfterLast('/')
        val multiShots = ScriptMarkupParser.parseMultiShot(
            rawInput = rawContent,
            fallbackSceneTitle = cleanFallbackTitle,
            transitionCatalog = transitionCatalog,
        )
        if (multiShots.isNotEmpty()) {
            return multiShots.map { shot ->
                ImportedSceneDraft(
                    title = shot.displayTitle,
                    rawScript = shot.standaloneRawScript,
                    parsedScript = shot.parsedScript,
                    sourceFileName = sourceName,
                    parentSceneTitle = shot.parentSceneTitle,
                    shotId = shot.shotId,
                    shotNumber = shot.shotNumber,
                    totalShotsInScene = shot.totalShots,
                )
            }
        }

        val parsed = ScriptMarkupParser.parse(rawContent, transitionCatalog)
        val title = parsed.title ?: cleanFallbackTitle
        return listOf(
            ImportedSceneDraft(
                title = title,
                rawScript = rawContent,
                parsedScript = parsed,
                sourceFileName = sourceName,
            ),
        )
    }

    fun importSingleText(
        fileName: String,
        rawContent: String,
        transitionCatalog: TransitionCatalog? = null,
    ): ImportedSceneDraft = importTextFile(fileName, rawContent, transitionCatalog).first()

    fun isIndexOrReadmeFile(entryName: String): Boolean {
        val base = entryName
            .replace('\\', '/')
            .substringAfterLast('/')
            .substringBeforeLast('.')
            .lowercase()
            .trim()
        val stripped = leadingOrderPrefixRegex.replace(base, "").trim()
        return base in indexFileBaseNames || stripped in indexFileBaseNames
    }

    fun isSupportedScriptEntry(entryName: String): Boolean {
        if (entryName.contains("..")) return false
        val normalized = entryName.replace('\\', '/')
        val segments = normalized.split('/')
        if (segments.any { it.equals("__MACOSX", ignoreCase = true) || it.startsWith(".") }) {
            return false
        }
        val lower = segments.lastOrNull()?.lowercase() ?: return false
        return lower.endsWith(".txt") || lower.endsWith(".md")
    }

    fun cleanTitleFromFileName(fileName: String): String {
        val baseName = fileName
            .replace('\\', '/')
            .substringAfterLast('/')
            .substringBeforeLast('.')
        val withoutPrefix = leadingOrderPrefixRegex.replace(baseName, "").ifBlank { baseName }
        return withoutPrefix
            .replace('_', ' ')
            .replace(Regex("""\s{2,}"""), " ")
            .trim()
            .ifBlank { "Untitled Scene" }
    }

    fun naturalCompare(a: String, b: String): Int {
        val chunksA = naturalChunkRegex.findAll(a.lowercase()).map { it.value }.toList()
        val chunksB = naturalChunkRegex.findAll(b.lowercase()).map { it.value }.toList()
        val minSize = minOf(chunksA.size, chunksB.size)

        for (i in 0 until minSize) {
            val partA = chunksA[i]
            val partB = chunksB[i]
            if (partA == partB) continue

            val numA = partA.toBigIntegerOrNull()
            val numB = partB.toBigIntegerOrNull()
            val cmp = if (numA != null && numB != null) {
                numA.compareTo(numB)
            } else {
                partA.compareTo(partB)
            }
            if (cmp != 0) return cmp
        }
        return chunksA.size.compareTo(chunksB.size)
    }

    private fun readBoundedUtf8(input: InputStream): String {
        val buffer = ByteArray(8192)
        val out = ByteArrayOutputStream()
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            val allowed = minOf(read, MAX_ENTRY_BYTES - total)
            if (allowed > 0) {
                out.write(buffer, 0, allowed)
                total += allowed
            }
            if (total >= MAX_ENTRY_BYTES) break
        }
        return out.toString(StandardCharsets.UTF_8.name())
    }
}
