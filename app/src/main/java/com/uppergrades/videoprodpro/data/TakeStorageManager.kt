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

    fun createAssembledOutputFile(baseName: String): File {
        val assembledDir = File(context.filesDir, "assembled")
        if (!assembledDir.exists()) {
            assembledDir.mkdirs()
        }
        val cleanBase = baseName
            .replace(Regex("""[\\/:*?"<>|]"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .ifBlank { "Assembled Video" }
            .removeSuffix(".mp4")
        val fileName = "$cleanBase - Full Video.mp4"
        val outFile = File(assembledDir, fileName)
        if (outFile.exists()) {
            runCatching { outFile.delete() }
        }
        return outFile
    }

    suspend fun exportTakeToPhotos(take: Take): Result<Uri> =
        exportFileToPhotos(File(take.filePath), take.displayName)

    suspend fun exportFileToPhotos(sourceFile: File, displayName: String): Result<Uri> = withContext(Dispatchers.IO) {
        if (!sourceFile.exists()) {
            return@withContext Result.failure(IllegalStateException("Video file not found"))
        }

        val resolver = context.contentResolver
        val contentValues = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(
                MediaStore.Video.Media.RELATIVE_PATH,
                "${Environment.DIRECTORY_MOVIES}/VideoCrew",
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

    /**
     * Saves a companion subtitle file (`.srt` or `.vtt`) to public `Downloads/VideoCrew/` via
     * [MediaStore.Downloads] so creators can immediately pick it from CapCut, YouTube Studio,
     * Chrome, Premiere, or the Files app with zero extra storage permissions.
     */
    suspend fun exportTextFileToDownloads(
        content: String,
        displayName: String,
        mimeType: String = "text/plain",
    ): Result<Uri> = withContext(Dispatchers.IO) {
        if (content.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Captions file is empty"))
        }

        val resolver = context.contentResolver
        val contentValues = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, displayName)
            put(MediaStore.Downloads.MIME_TYPE, mimeType)
            put(
                MediaStore.Downloads.RELATIVE_PATH,
                "${Environment.DIRECTORY_DOWNLOADS}/VideoCrew",
            )
            put(MediaStore.Downloads.IS_PENDING, 1)
        }

        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
            ?: return@withContext Result.failure(IllegalStateException("Could not create Downloads entry"))

        try {
            resolver.openOutputStream(uri)?.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: throw IllegalStateException("Could not open Downloads output stream")

            val publishValues = ContentValues().apply {
                put(MediaStore.Downloads.IS_PENDING, 0)
            }
            resolver.update(uri, publishValues, null, null)
            Result.success(uri)
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            Result.failure(e)
        }
    }

    /**
     * Writes [content] into the FileProvider-backed `cache/share/` folder and returns a share
     * chooser Intent using `text/plain` MIME so third-party transfer/editing apps (LocalSend,
     * Quick Share, Drive, CapCut, Gmail) reliably accept `.srt` and `.vtt` files.
     */
    fun createShareIntentForTextContent(
        content: String,
        fileName: String,
        mimeType: String = "text/plain",
    ): Intent? {
        if (content.isBlank()) return null
        val shareDir = File(context.cacheDir, "share").apply { mkdirs() }
        val safeName = fileName
            .replace(Regex("""[\\/:*?"<>|]"""), "")
            .trim()
            .ifBlank { "subtitles.srt" }
        val outFile = File(shareDir, safeName)
        runCatching { outFile.writeText(content, Charsets.UTF_8) }.onFailure { return null }
        return createShareIntentForFile(
            file = outFile,
            displayName = safeName,
            mimeType = mimeType,
        )
    }

    /**
     * Shares both the assembled `.mp4` video and its companion `.srt` captions file together in a
     * single `ACTION_SEND_MULTIPLE` transfer (ideal for sending both files side-by-side to a
     * desktop editor via LocalSend / Quick Share / Drive).
     */
    fun createVideoAndCaptionsBundleShareIntent(
        videoFile: File,
        videoDisplayName: String,
        preferredVideoMediaStoreUri: String?,
        captionFile: File,
        captionDisplayName: String,
    ): Intent? {
        val videoUri = resolveShareUri(
            file = videoFile,
            displayName = videoDisplayName,
            preferredMediaStoreUri = preferredVideoMediaStoreUri,
        ) ?: return null
        val captionUri = resolveShareUri(
            file = captionFile,
            displayName = captionDisplayName,
        ) ?: return null

        val uris = arrayListOf(videoUri, captionUri)
        val clipData = ClipData.newUri(context.contentResolver, videoDisplayName, videoUri).apply {
            addItem(ClipData.Item(captionUri))
        }
        val sendIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "*/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            putExtra(Intent.EXTRA_SUBJECT, videoDisplayName)
            this.clipData = clipData
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, "Share Video + Captions").apply {
            this.clipData = clipData
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun createShareIntent(take: Take): Intent? =
        createShareIntentForFile(
            file = File(take.filePath),
            displayName = take.displayName,
            preferredMediaStoreUri = take.exportedMediaStoreUri,
        )

    fun createShareIntentForFile(
        file: File,
        displayName: String,
        mimeType: String = "video/mp4",
        preferredMediaStoreUri: String? = null,
    ): Intent? {
        val uri = resolveShareUri(
            file = file,
            displayName = displayName,
            preferredMediaStoreUri = preferredMediaStoreUri,
        ) ?: return null

        val clipData = ClipData.newUri(context.contentResolver, displayName, uri)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TITLE, displayName)
            putExtra(Intent.EXTRA_SUBJECT, displayName)
            this.clipData = clipData
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, "Share $displayName").apply {
            this.clipData = clipData
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun createMultiShareIntent(takes: List<Take>): Intent? {
        val existingTakes = takes.filter { File(it.filePath).exists() }
        if (existingTakes.isEmpty()) return null
        if (existingTakes.size == 1) return createShareIntent(existingTakes.first())

        val uris = ArrayList<Uri>(existingTakes.size)
        var clipData: ClipData? = null
        for (take in existingTakes) {
            val uri = resolveShareUri(
                file = File(take.filePath),
                displayName = take.displayName,
                preferredMediaStoreUri = take.exportedMediaStoreUri,
            ) ?: continue
            uris.add(uri)
            if (clipData == null) {
                clipData = ClipData.newUri(context.contentResolver, take.displayName, uri)
            } else {
                clipData.addItem(ClipData.Item(uri))
            }
        }
        if (uris.isEmpty()) return null

        val sendIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "video/mp4"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            this.clipData = clipData
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, "Share ${uris.size} takes").apply {
            this.clipData = clipData
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun resolveShareUri(
        file: File,
        displayName: String,
        preferredMediaStoreUri: String? = null,
    ): Uri? {
        // Prefer an existing public MediaStore URI if already saved to Photos (some share
        // receivers such as LocalSend handle MediaStore URIs more reliably than sandboxed FileProvider URIs).
        if (!preferredMediaStoreUri.isNullOrBlank()) {
            val mediaUri = runCatching { Uri.parse(preferredMediaStoreUri) }.getOrNull()
            if (mediaUri != null && canReadUri(mediaUri)) {
                return mediaUri
            }
        }
        if (!file.exists()) return null

        // Use the clean 3-arg FileProvider URI (no `?displayName=...` query string) whenever
        // the file's on-disk name already matches displayName, avoiding URI-parsing errors in
        // third-party share receivers (e.g. LocalSend).
        return if (file.name == displayName) {
            FileProvider.getUriForFile(context, authority, file)
        } else {
            FileProvider.getUriForFile(context, authority, file, displayName)
        }
    }

    private fun canReadUri(uri: Uri): Boolean = runCatching {
        context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
    }.getOrDefault(false)
}
