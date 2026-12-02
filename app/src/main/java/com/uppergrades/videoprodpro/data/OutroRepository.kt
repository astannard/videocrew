package com.uppergrades.videoprodpro.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * Stores reusable user-uploaded outro video clips in app-private storage so they can be picked
 * on demand during scene assembly and appended cleanly without altering original brand colors.
 */
class OutroRepository(private val context: Context) {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val mutex = Mutex()
    private val dbFile: File
        get() = File(context.filesDir, "outros_db.json")
    private val outrosDir: File
        get() = File(context.filesDir, "outros").apply { mkdirs() }

    private val _outros = MutableStateFlow<List<OutroClip>>(emptyList())
    val outros: StateFlow<List<OutroClip>> = _outros.asStateFlow()

    suspend fun load() = mutex.withLock {
        val loaded = withContext(Dispatchers.IO) {
            if (!dbFile.exists()) return@withContext emptyList()
            runCatching {
                val raw = dbFile.readText()
                json.decodeFromString(OutroLibraryDatabase.serializer(), raw).outros
            }.getOrDefault(emptyList())
        }
        val valid = loaded.filter { File(it.filePath).let { f -> f.exists() && f.length() > 0L } }
        _outros.value = valid
        if (valid.size != loaded.size) {
            persistLocked(valid)
        }
    }

    suspend fun importOutro(uri: Uri, rawDisplayName: String?): Result<OutroClip> =
        withContext(Dispatchers.IO) {
            runCatching {
                val id = UUID.randomUUID().toString()
                val ext = rawDisplayName
                    ?.substringAfterLast('.', "")
                    ?.lowercase()
                    ?.takeIf { it in setOf("mp4", "mov", "m4v", "mkv", "webm") }
                    ?: "mp4"
                val destFile = File(outrosDir, "$id.$ext")

                val input = context.contentResolver.openInputStream(uri)
                    ?: error("Unable to open selected video file")
                input.use { src ->
                    destFile.outputStream().use { dst ->
                        src.copyTo(dst)
                    }
                }
                if (!destFile.exists() || destFile.length() == 0L) {
                    runCatching { destFile.delete() }
                    error("Selected video file is empty")
                }

                val durationMs = extractDurationMs(destFile)
                val cleanName = sanitizeDisplayName(rawDisplayName, fallbackIndex = _outros.value.size + 1)

                val clip = OutroClip(
                    id = id,
                    name = cleanName,
                    filePath = destFile.absolutePath,
                    durationMs = durationMs,
                    addedAtEpochMs = System.currentTimeMillis(),
                )

                mutex.withLock {
                    val updated = _outros.value + clip
                    _outros.value = updated
                    persistLocked(updated)
                }
                clip
            }
        }

    suspend fun deleteOutro(outroId: String) = mutex.withLock {
        val target = _outros.value.firstOrNull { it.id == outroId } ?: return@withLock
        withContext(Dispatchers.IO) {
            runCatching { File(target.filePath).delete() }
        }
        val updated = _outros.value.filterNot { it.id == outroId }
        _outros.value = updated
        persistLocked(updated)
    }

    private suspend fun persistLocked(items: List<OutroClip>) {
        withContext(Dispatchers.IO) {
            val tmp = File(context.filesDir, "outros_db.json.tmp")
            val serialized = json.encodeToString(
                OutroLibraryDatabase.serializer(),
                OutroLibraryDatabase(outros = items),
            )
            tmp.writeText(serialized)
            if (!tmp.renameTo(dbFile)) {
                dbFile.writeText(serialized)
                runCatching { tmp.delete() }
            }
        }
    }

    private fun extractDurationMs(file: File): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    companion object {
        internal fun sanitizeDisplayName(rawDisplayName: String?, fallbackIndex: Int): String {
            val base = rawDisplayName
                ?.substringAfterLast('/')
                ?.substringBeforeLast('.')
                ?.replace('_', ' ')
                ?.replace(Regex("\\s+"), " ")
                ?.trim()
                .orEmpty()
            return base.ifBlank { "Outro $fallbackIndex" }
        }
    }
}
