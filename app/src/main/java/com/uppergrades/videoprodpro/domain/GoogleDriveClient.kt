package com.uppergrades.videoprodpro.domain

import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

data class DriveFolder(
    val id: String,
    val name: String,
    val parents: List<String> = emptyList(),
    val modifiedTime: String? = null,
    val isInMyDriveRoot: Boolean = false,
)

data class DriveRemoteItem(
    val id: String,
    val name: String,
    val mimeType: String,
    val modifiedTime: String? = null,
    val sizeBytes: Long? = null,
    val parents: List<String> = emptyList(),
) {
    val isFolder: Boolean
        get() = mimeType == GoogleDriveMimeTypes.FOLDER
}

data class DriveScriptFile(
    val id: String,
    val name: String,
    val mimeType: String,
    val modifiedTime: String? = null,
    val sizeBytes: Long? = null,
    val relativeFolderPath: String = "",
    val projectFolderId: String? = null,
    val projectFolderName: String? = null,
) {
    val relativePath: String
        get() = if (relativeFolderPath.isBlank()) name else "$relativeFolderPath/$name"

    val isGoogleDoc: Boolean
        get() = mimeType == GoogleDriveMimeTypes.GOOGLE_DOC

    val isZip: Boolean
        get() = mimeType == GoogleDriveMimeTypes.ZIP ||
            mimeType == GoogleDriveMimeTypes.X_ZIP ||
            name.endsWith(".zip", ignoreCase = true)

    val fileTypeBadge: String
        get() = when {
            isGoogleDoc -> "Google Doc"
            isZip -> "ZIP"
            name.endsWith(".md", ignoreCase = true) ||
                mimeType == GoogleDriveMimeTypes.MARKDOWN -> "MD"
            else -> "TXT"
        }
}

object GoogleDriveMimeTypes {
    const val FOLDER = "application/vnd.google-apps.folder"
    const val GOOGLE_DOC = "application/vnd.google-apps.document"
    const val PLAIN_TEXT = "text/plain"
    const val MARKDOWN = "text/markdown"
    const val ZIP = "application/zip"
    const val X_ZIP = "application/x-zip-compressed"
}

class DriveApiException(
    val statusCode: Int,
    override val message: String,
) : Exception(message)

interface GoogleDriveClient {
    suspend fun findFoldersByName(accessToken: String, folderName: String): List<DriveFolder>
    suspend fun listChildren(accessToken: String, folderId: String): List<DriveRemoteItem>
    suspend fun downloadFileBytes(
        accessToken: String,
        fileId: String,
        maxBytes: Int = DEFAULT_MAX_DOWNLOAD_BYTES,
    ): ByteArray

    suspend fun exportGoogleDocAsText(
        accessToken: String,
        fileId: String,
        maxBytes: Int = DEFAULT_MAX_TEXT_BYTES,
    ): String

    companion object {
        const val DEFAULT_MAX_TEXT_BYTES = 2 * 1024 * 1024 // 2 MB
        const val DEFAULT_MAX_DOWNLOAD_BYTES = 8 * 1024 * 1024 // 8 MB (supports multi-script ZIP packs)
    }
}

/**
 * Lightweight Google Drive REST API v3 client built directly on [HttpURLConnection] and
 * `kotlinx.serialization.json` so we avoid heavy Java API client dependencies.
 */
class HttpGoogleDriveClient : GoogleDriveClient {

    override suspend fun findFoldersByName(
        accessToken: String,
        folderName: String,
    ): List<DriveFolder> = withContext(Dispatchers.IO) {
        val cleanedName = folderName.trim().ifBlank { "VideoCrew" }
        val rootFolderId = fetchMyDriveRootId(accessToken)
        val escaped = escapeDriveQueryLiteral(cleanedName)
        val query = "mimeType = '${GoogleDriveMimeTypes.FOLDER}' and trashed = false and name = '$escaped'"
        val fields = "nextPageToken,files(id,name,parents,modifiedTime)"

        val folders = mutableListOf<DriveFolder>()
        var pageToken: String? = null
        var pages = 0
        while (pages < MAX_PAGES) {
            val url = buildString {
                append("$DRIVE_API_BASE/files?q=")
                append(urlEncode(query))
                append("&fields=")
                append(urlEncode(fields))
                append("&orderBy=modifiedTime%20desc")
                append("&pageSize=50")
                append("&includeItemsFromAllDrives=true&supportsAllDrives=true")
                if (!pageToken.isNullOrBlank()) {
                    append("&pageToken=")
                    append(urlEncode(pageToken))
                }
            }
            val body = executeGetText(accessToken, url)
            val parsed = parseFoldersPage(body, myDriveRootId = rootFolderId)
            folders.addAll(parsed.items)
            pageToken = parsed.nextPageToken
            pages++
            if (pageToken.isNullOrBlank()) break
        }

        // Prioritize exact My Drive root folders first, then most recently modified
        folders.sortedWith(
            compareByDescending<DriveFolder> { it.isInMyDriveRoot }
                .thenByDescending { it.modifiedTime.orEmpty() }
                .thenBy { it.name.lowercase() },
        )
    }

    override suspend fun listChildren(
        accessToken: String,
        folderId: String,
    ): List<DriveRemoteItem> = withContext(Dispatchers.IO) {
        val escapedId = escapeDriveQueryLiteral(folderId.trim())
        val query = "'$escapedId' in parents and trashed = false"
        val fields = "nextPageToken,files(id,name,mimeType,modifiedTime,size,parents)"

        val items = mutableListOf<DriveRemoteItem>()
        var pageToken: String? = null
        var pages = 0
        while (pages < MAX_PAGES) {
            val url = buildString {
                append("$DRIVE_API_BASE/files?q=")
                append(urlEncode(query))
                append("&fields=")
                append(urlEncode(fields))
                append("&pageSize=200")
                append("&includeItemsFromAllDrives=true&supportsAllDrives=true")
                if (!pageToken.isNullOrBlank()) {
                    append("&pageToken=")
                    append(urlEncode(pageToken))
                }
            }
            val body = executeGetText(accessToken, url)
            val parsed = parseChildrenPage(body)
            items.addAll(parsed.items)
            pageToken = parsed.nextPageToken
            pages++
            if (pageToken.isNullOrBlank()) break
        }
        items
    }

    override suspend fun downloadFileBytes(
        accessToken: String,
        fileId: String,
        maxBytes: Int,
    ): ByteArray = withContext(Dispatchers.IO) {
        val encodedId = urlEncode(fileId.trim())
        val url = "$DRIVE_API_BASE/files/$encodedId?alt=media&supportsAllDrives=true"
        executeGetBytes(accessToken, url, maxBytes)
    }

    override suspend fun exportGoogleDocAsText(
        accessToken: String,
        fileId: String,
        maxBytes: Int,
    ): String = withContext(Dispatchers.IO) {
        val encodedId = urlEncode(fileId.trim())
        val url = "$DRIVE_API_BASE/files/$encodedId/export?mimeType=${urlEncode(GoogleDriveMimeTypes.PLAIN_TEXT)}"
        val bytes = executeGetBytes(accessToken, url, maxBytes)
        bytes.toString(StandardCharsets.UTF_8).removePrefix("\uFEFF")
    }

    private fun fetchMyDriveRootId(accessToken: String): String? {
        return runCatching {
            val body = executeGetText(accessToken, "$DRIVE_API_BASE/files/root?fields=id")
            val jsonObj = json.parseToJsonElement(body).jsonObject
            jsonObj["id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private fun executeGetText(accessToken: String, urlString: String): String {
        val bytes = executeGetBytes(accessToken, urlString, MAX_METADATA_BYTES)
        return bytes.toString(StandardCharsets.UTF_8)
    }

    private fun executeGetBytes(
        accessToken: String,
        urlString: String,
        maxBytes: Int,
    ): ByteArray {
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Authorization", "Bearer $accessToken")
            setRequestProperty("Accept", "application/json, text/plain, */*")
        }

        try {
            val status = connection.responseCode
            if (status in 200..299) {
                return connection.inputStream.use { readBoundedBytes(it, maxBytes) }
            }
            val errBody = connection.errorStream?.use { stream ->
                BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8)).readText()
            }.orEmpty()
            throw DriveApiException(
                statusCode = status,
                message = parseDriveErrorMessage(status, errBody),
            )
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private const val DRIVE_API_BASE = "https://www.googleapis.com/drive/v3"
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 25_000
        private const val MAX_PAGES = 10
        private const val MAX_METADATA_BYTES = 2 * 1024 * 1024

        private val json = Json { ignoreUnknownKeys = true }

        internal data class PagedResult<T>(
            val items: List<T>,
            val nextPageToken: String? = null,
        )

        internal fun escapeDriveQueryLiteral(raw: String): String =
            raw.replace("\\", "\\\\").replace("'", "\\'")

        internal fun parseFoldersPage(
            responseBody: String,
            myDriveRootId: String? = null,
        ): PagedResult<DriveFolder> {
            val rootObj = json.parseToJsonElement(responseBody).jsonObject
            val nextPageToken = rootObj["nextPageToken"]?.jsonPrimitive?.contentOrNull
                ?.takeIf { it.isNotBlank() }
            val files = rootObj["files"]?.jsonArray.orEmpty().mapNotNull { elem ->
                val obj = runCatching { elem.jsonObject }.getOrNull() ?: return@mapNotNull null
                val id = obj["id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                    ?: return@mapNotNull null
                val name = obj["name"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                    ?: return@mapNotNull null
                val parents = obj["parents"]?.jsonArray.orEmpty()
                    .mapNotNull { it.jsonPrimitive.contentOrNull }
                val modifiedTime = obj["modifiedTime"]?.jsonPrimitive?.contentOrNull
                val isInRoot = parents.any { parent ->
                    parent == "root" || (!myDriveRootId.isNullOrBlank() && parent == myDriveRootId)
                }
                DriveFolder(
                    id = id,
                    name = name,
                    parents = parents,
                    modifiedTime = modifiedTime,
                    isInMyDriveRoot = isInRoot,
                )
            }
            return PagedResult(items = files, nextPageToken = nextPageToken)
        }

        internal fun parseChildrenPage(responseBody: String): PagedResult<DriveRemoteItem> {
            val rootObj = json.parseToJsonElement(responseBody).jsonObject
            val nextPageToken = rootObj["nextPageToken"]?.jsonPrimitive?.contentOrNull
                ?.takeIf { it.isNotBlank() }
            val files = rootObj["files"]?.jsonArray.orEmpty().mapNotNull { elem ->
                val obj = runCatching { elem.jsonObject }.getOrNull() ?: return@mapNotNull null
                val id = obj["id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                    ?: return@mapNotNull null
                val name = obj["name"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                    ?: return@mapNotNull null
                val mimeType = obj["mimeType"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val modifiedTime = obj["modifiedTime"]?.jsonPrimitive?.contentOrNull
                val sizeBytes = obj["size"]?.jsonPrimitive?.contentOrNull?.toLongOrNull()
                    ?: obj["size"]?.jsonPrimitive?.longOrNull
                val parents = obj["parents"]?.jsonArray.orEmpty()
                    .mapNotNull { it.jsonPrimitive.contentOrNull }
                DriveRemoteItem(
                    id = id,
                    name = name,
                    mimeType = mimeType,
                    modifiedTime = modifiedTime,
                    sizeBytes = sizeBytes,
                    parents = parents,
                )
            }
            return PagedResult(items = files, nextPageToken = nextPageToken)
        }

        internal fun parseDriveErrorMessage(statusCode: Int, rawBody: String): String {
            val parsedMessage = runCatching {
                val obj = json.parseToJsonElement(rawBody).jsonObject
                val errorObj: JsonObject? = obj["error"]?.jsonObject
                errorObj?.get("message")?.jsonPrimitive?.contentOrNull
            }.getOrNull()?.takeIf { it.isNotBlank() }

            return when (statusCode) {
                401 -> "Google Drive session expired. Reconnecting…"
                403 -> parsedMessage
                    ?: "Google Drive access was denied. Check that Google Drive API is enabled for your project."
                404 -> parsedMessage ?: "The selected Google Drive folder or file could not be found."
                429 -> "Google Drive rate limit reached. Please wait a moment and try again."
                else -> parsedMessage ?: "Google Drive request failed (HTTP $statusCode)."
            }
        }

        private fun urlEncode(value: String): String =
            URLEncoder.encode(value, StandardCharsets.UTF_8.name())

        private fun readBoundedBytes(input: InputStream, maxBytes: Int): ByteArray {
            val buffer = ByteArray(8192)
            val out = ByteArrayOutputStream()
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                val allowed = minOf(read, maxBytes - total)
                if (allowed > 0) {
                    out.write(buffer, 0, allowed)
                    total += allowed
                }
                if (total >= maxBytes) break
            }
            return out.toByteArray()
        }
    }
}
