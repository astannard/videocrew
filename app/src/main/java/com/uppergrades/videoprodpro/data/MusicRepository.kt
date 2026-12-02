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
 * Stores reusable user-uploaded background music tracks (MP3/M4A/AAC/WAV/OGG) in app-private
 * storage so they can be picked on demand during scene assembly and mixed with auto-ducking.
 */
class MusicRepository(private val context: Context) {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val mutex = Mutex()
    private val dbFile: File
        get() = File(context.filesDir, "music_db.json")
    private val musicDir: File
        get() = File(context.filesDir, "music").apply { mkdirs() }

    private val _tracks = MutableStateFlow<List<MusicTrack>>(emptyList())
    val tracks: StateFlow<List<MusicTrack>> = _tracks.asStateFlow()

    suspend fun load() = mutex.withLock {
        val loaded = withContext(Dispatchers.IO) {
            if (!dbFile.exists()) return@withContext emptyList()
            runCatching {
                val raw = dbFile.readText()
                json.decodeFromString(MusicLibraryDatabase.serializer(), raw).tracks
            }.getOrDefault(emptyList())
        }
        val valid = loaded.filter { File(it.filePath).let { f -> f.exists() && f.length() > 0L } }
        _tracks.value = valid
        if (valid.size != loaded.size) {
            persistLocked(valid)
        }
    }

    suspend fun importTrack(uri: Uri, rawDisplayName: String?): Result<MusicTrack> =
        withContext(Dispatchers.IO) {
            runCatching {
                val id = UUID.randomUUID().toString()
                val ext = rawDisplayName
                    ?.substringAfterLast('.', "")
                    ?.lowercase()
                    ?.takeIf { it in setOf("mp3", "m4a", "aac", "wav", "ogg", "flac", "opus") }
                    ?: "mp3"
                val destFile = File(musicDir, "$id.$ext")

                val input = context.contentResolver.openInputStream(uri)
                    ?: error("Unable to open selected audio file")
                input.use { src ->
                    destFile.outputStream().use { dst ->
                        src.copyTo(dst)
                    }
                }
                if (!destFile.exists() || destFile.length() == 0L) {
                    runCatching { destFile.delete() }
                    error("Selected audio file is empty")
                }

                val durationMs = extractDurationMs(destFile)
                val cleanName = sanitizeDisplayName(rawDisplayName, fallbackIndex = _tracks.value.size + 1)

                val track = MusicTrack(
                    id = id,
                    name = cleanName,
                    filePath = destFile.absolutePath,
                    durationMs = durationMs,
                    addedAtEpochMs = System.currentTimeMillis(),
                )

                mutex.withLock {
                    val updated = _tracks.value + track
                    _tracks.value = updated
                    persistLocked(updated)
                }
                track
            }
        }

    suspend fun deleteTrack(trackId: String) = mutex.withLock {
        val target = _tracks.value.firstOrNull { it.id == trackId } ?: return@withLock
        withContext(Dispatchers.IO) {
            runCatching { File(target.filePath).delete() }
        }
        val updated = _tracks.value.filterNot { it.id == trackId }
        _tracks.value = updated
        persistLocked(updated)
    }

    private suspend fun persistLocked(items: List<MusicTrack>) {
        withContext(Dispatchers.IO) {
            val tmp = File(context.filesDir, "music_db.json.tmp")
            val serialized = json.encodeToString(
                MusicLibraryDatabase.serializer(),
                MusicLibraryDatabase(tracks = items),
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
            return base.ifBlank { "Music $fallbackIndex" }
        }
    }
}
