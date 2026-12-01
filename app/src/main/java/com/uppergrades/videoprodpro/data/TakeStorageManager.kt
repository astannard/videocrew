package com.uppergrades.videoprodpro.data

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class TakeStorageManager(private val context: Context) {

    private val authority = "${context.packageName}.fileprovider"

    fun createTakeFile(sceneId: String, fileName: String): File {
        val sceneDir = File(File(context.filesDir, "takes"), sceneId)
        if (!sceneDir.exists()) {
            sceneDir.mkdirs()
        }
        return File(sceneDir, fileName)
    }

    suspend fun extractDurationMs(file: File): Long = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun exportTakeToPhotos(take: Take): Result<Uri> = withContext(Dispatchers.IO) {
        val sourceFile = File(take.filePath)
        if (!sourceFile.exists()) {
            return@withContext Result.failure(IllegalStateException("Take video file not found"))
        }

        val resolver = context.contentResolver
        val contentValues = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, take.displayName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(
                MediaStore.Video.Media.RELATIVE_PATH,
                "${Environment.DIRECTORY_MOVIES}/VideoProdPro",
            )
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }

        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, contentValues)
            ?: return@withContext Result.failure(IllegalStateException("Could not create MediaStore entry"))

        try {
            resolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { input ->
                    input.copyTo(out)
                }
            } ?: throw IllegalStateException("Could not open MediaStore output stream")

            val publishValues = ContentValues().apply {
                put(MediaStore.Video.Media.IS_PENDING, 0)
            }
            resolver.update(uri, publishValues, null, null)
            Result.success(uri)
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            Result.failure(e)
        }
    }

    fun createShareIntent(take: Take): Intent? {
        val file = File(take.filePath)
        if (!file.exists()) return null

        val uri = FileProvider.getUriForFile(context, authority, file, take.displayName)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TITLE, take.displayName)
            putExtra(Intent.EXTRA_SUBJECT, take.displayName)
            clipData = ClipData.newRawUri(take.displayName, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, "Share ${take.displayName}")
    }

    fun createMultiShareIntent(takes: List<Take>): Intent? {
        val existingTakes = takes.filter { File(it.filePath).exists() }
        if (existingTakes.isEmpty()) return null
        if (existingTakes.size == 1) return createShareIntent(existingTakes.first())

        val uris = ArrayList<Uri>(existingTakes.size)
        var clipData: ClipData? = null
        for (take in existingTakes) {
            val uri = FileProvider.getUriForFile(context, authority, File(take.filePath), take.displayName)
            uris.add(uri)
            if (clipData == null) {
                clipData = ClipData.newRawUri(take.displayName, uri)
            } else {
                clipData.addItem(ClipData.Item(uri))
            }
        }

        val sendIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "video/mp4"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            this.clipData = clipData
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, "Share ${existingTakes.size} takes")
    }
}
