package com.uppergrades.videoprodpro.domain

import com.uppergrades.videoprodpro.data.Scene
import com.uppergrades.videoprodpro.data.TransitionCatalog
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets

enum class DriveSyncItemStatus {
    NEW,
    UPDATED,
    IMPORTED,
}

data class DriveScriptCandidate(
    val file: DriveScriptFile,
    val status: DriveSyncItemStatus,
    val existingSceneCount: Int = 0,
)

data class DriveFolderScanResult(
    val folder: DriveFolder,
    val matchingFolders: List<DriveFolder>,
    val candidates: List<DriveScriptCandidate>,
    val scannedSubfolderCount: Int,
    val detectedProjectFolders: List<DriveFolder> = emptyList(),
)

data class DriveImportBatchResult(
    val drafts: List<ImportedSceneDraft>,
    val importedFiles: List<DriveScriptFile>,
    val skippedFiles: List<String>,
    val failedFiles: List<Pair<String, String>>,
)

/**
 * Discovers the user's `VideoCrew` folder (and nested subfolders) in Google Drive,
 * maps 1st-level subfolders (e.g. `uppergrades.com`, `videocrew.app`) as Drive project folders,
 * matches files against locally imported scenes to detect New / Updated / Imported scripts,
 * and downloads + parses `.md`, `.txt`, Google Docs, and `.zip` script packs via [ZipScriptImporter].
 */
class GoogleDriveScriptImporter(
    private val client: GoogleDriveClient,
    private val transitionCatalog: TransitionCatalog? = null,
) {

    suspend fun discoverAndScan(
        accessToken: String,
        folderName: String,
        preferredFolderId: String? = null,
        existingScenes: List<Scene> = emptyList(),
    ): DriveFolderScanResult? {
        val matchingFolders = client.findFoldersByName(accessToken, folderName)
        if (matchingFolders.isEmpty()) return null

        val chosenFolder = matchingFolders.firstOrNull {
            !preferredFolderId.isNullOrBlank() && it.id == preferredFolderId
        } ?: matchingFolders.first()

        return scanSpecificFolder(
            accessToken = accessToken,
            folder = chosenFolder,
            matchingFolders = matchingFolders,
            existingScenes = existingScenes,
        )
    }

    suspend fun scanSpecificFolder(
        accessToken: String,
        folder: DriveFolder,
        matchingFolders: List<DriveFolder> = listOf(folder),
        existingScenes: List<Scene> = emptyList(),
    ): DriveFolderScanResult {
        data class QueueEntry(
            val folderId: String,
            val relativePath: String,
            val depth: Int,
            val topProjectFolderId: String? = null,
            val topProjectFolderName: String? = null,
        )

        val visitedFolderIds = mutableSetOf<String>()
        val queue = ArrayDeque<QueueEntry>()
        queue.addLast(QueueEntry(folderId = folder.id, relativePath = "", depth = 0))
        visitedFolderIds.add(folder.id)

        val discoveredFiles = mutableListOf<DriveScriptFile>()
        val detectedProjectFolders = mutableListOf<DriveFolder>()
        var scannedSubfolders = 0

        while (queue.isNotEmpty() && visitedFolderIds.size <= MAX_FOLDERS_SCANNED) {
            val current = queue.removeFirst()
            val children = client.listChildren(accessToken, current.folderId)

            val subFolders = mutableListOf<DriveRemoteItem>()
            for (child in children) {
                if (child.name.startsWith(".")) continue
                if (child.isFolder) {
                    if (current.depth < MAX_SUBFOLDER_DEPTH &&
                        visitedFolderIds.size < MAX_FOLDERS_SCANNED &&
                        visitedFolderIds.add(child.id)
                    ) {
                        subFolders.add(child)
                    }
                } else if (isSupportedDriveScriptFile(child)) {
                    discoveredFiles.add(
                        DriveScriptFile(
                            id = child.id,
                            name = child.name,
                            mimeType = child.mimeType,
                            modifiedTime = child.modifiedTime,
                            sizeBytes = child.sizeBytes,
                            relativeFolderPath = current.relativePath,
                            projectFolderId = current.topProjectFolderId,
                            projectFolderName = current.topProjectFolderName,
                        ),
                    )
                }
            }

            subFolders
                .sortedWith { a, b -> ZipScriptImporter.naturalCompare(a.name, b.name) }
                .forEach { sub ->
                    scannedSubfolders++
                    val nextPath = if (current.relativePath.isBlank()) {
                        sub.name
                    } else {
                        "${current.relativePath}/${sub.name}"
                    }
                    val projectId = if (current.depth == 0) sub.id else current.topProjectFolderId
                    val projectName = if (current.depth == 0) sub.name else current.topProjectFolderName
                    if (current.depth == 0) {
                        detectedProjectFolders.add(
                            DriveFolder(
                                id = sub.id,
                                name = sub.name,
                                parents = sub.parents,
                                modifiedTime = sub.modifiedTime,
                                isInMyDriveRoot = false,
                            ),
                        )
                    }
                    queue.addLast(
                        QueueEntry(
                            folderId = sub.id,
                            relativePath = nextPath,
                            depth = current.depth + 1,
                            topProjectFolderId = projectId,
                            topProjectFolderName = projectName,
                        ),
                    )
                }
        }

        // Skip README / index summary files when actual script files are present
        val nonIndexFiles = discoveredFiles.filterNot { file ->
            !file.isZip && ZipScriptImporter.isIndexOrReadmeFile(file.name)
        }
        val selectedFiles = if (nonIndexFiles.isNotEmpty()) nonIndexFiles else discoveredFiles

        val sortedFiles = selectedFiles.sortedWith { a, b ->
            val folderCmp = ZipScriptImporter.naturalCompare(a.relativeFolderPath, b.relativeFolderPath)
            if (folderCmp != 0) folderCmp else ZipScriptImporter.naturalCompare(a.name, b.name)
        }

        val existingByDriveId = existingScenes
            .filter { !it.driveFileId.isNullOrBlank() }
            .groupBy { it.driveFileId!! }

        val candidates = sortedFiles.map { file ->
            val matchedScenes = existingByDriveId[file.id].orEmpty()
            val status = computeSyncStatus(file, matchedScenes)
            DriveScriptCandidate(
                file = file,
                status = status,
                existingSceneCount = matchedScenes.size,
            )
        }

        return DriveFolderScanResult(
            folder = folder,
            matchingFolders = matchingFolders,
            candidates = candidates,
            scannedSubfolderCount = scannedSubfolders,
            detectedProjectFolders = detectedProjectFolders,
        )
    }

    suspend fun downloadAndParseFiles(
        accessToken: String,
        files: List<DriveScriptFile>,
    ): DriveImportBatchResult {
        val allDrafts = mutableListOf<ImportedSceneDraft>()
        val importedFiles = mutableListOf<DriveScriptFile>()
        val skippedFiles = mutableListOf<String>()
        val failedFiles = mutableListOf<Pair<String, String>>()

        for (file in files) {
            val outcome = runCatching {
                val parsedDrafts = when {
                    file.isGoogleDoc -> {
                        val exported = client.exportGoogleDocAsText(accessToken, file.id)
                        if (exported.isBlank()) {
                            emptyList()
                        } else {
                            ZipScriptImporter.importTextFile(
                                fileName = "${file.name}.md",
                                rawContent = exported,
                                transitionCatalog = transitionCatalog,
                            )
                        }
                    }
                    file.isZip -> {
                        val bytes = client.downloadFileBytes(accessToken, file.id)
                        ByteArrayInputStream(bytes).use { stream ->
                            ZipScriptImporter.importFromZip(stream, transitionCatalog)
                        }
                    }
                    else -> {
                        val bytes = client.downloadFileBytes(
                            accessToken = accessToken,
                            fileId = file.id,
                            maxBytes = GoogleDriveClient.DEFAULT_MAX_TEXT_BYTES,
                        )
                        val raw = bytes.toString(StandardCharsets.UTF_8).removePrefix("\uFEFF")
                        if (raw.isBlank()) {
                            emptyList()
                        } else {
                            ZipScriptImporter.importTextFile(
                                fileName = file.name,
                                rawContent = raw,
                                transitionCatalog = transitionCatalog,
                            )
                        }
                    }
                }

                parsedDrafts.map { draft ->
                    draft.copy(
                        driveFileId = file.id,
                        driveModifiedTime = file.modifiedTime,
                        driveFileName = file.name,
                        driveRelativePath = file.relativePath,
                    )
                }
            }

            outcome.onSuccess { drafts ->
                if (drafts.isEmpty()) {
                    skippedFiles.add(file.relativePath)
                } else {
                    allDrafts.addAll(drafts)
                    importedFiles.add(file)
                }
            }.onFailure { err ->
                if (err is DriveApiException && err.statusCode == 401) {
                    throw err
                }
                failedFiles.add(file.relativePath to (err.localizedMessage ?: "Download failed"))
            }
        }

        return DriveImportBatchResult(
            drafts = allDrafts,
            importedFiles = importedFiles,
            skippedFiles = skippedFiles,
            failedFiles = failedFiles,
        )
    }

    companion object {
        const val MAX_SUBFOLDER_DEPTH = 4
        const val MAX_FOLDERS_SCANNED = 60

        fun isSupportedDriveScriptFile(item: DriveRemoteItem): Boolean {
            if (item.isFolder) return false
            val lowerName = item.name.lowercase()
            val mime = item.mimeType.lowercase()
            return when {
                mime == GoogleDriveMimeTypes.GOOGLE_DOC -> true
                mime == GoogleDriveMimeTypes.ZIP ||
                    mime == GoogleDriveMimeTypes.X_ZIP ||
                    lowerName.endsWith(".zip") -> true
                lowerName.endsWith(".md") ||
                    lowerName.endsWith(".txt") ||
                    mime == GoogleDriveMimeTypes.MARKDOWN ||
                    mime == GoogleDriveMimeTypes.PLAIN_TEXT -> true
                else -> false
            }
        }

        fun computeSyncStatus(
            file: DriveScriptFile,
            existingScenesForFile: List<Scene>,
        ): DriveSyncItemStatus {
            if (existingScenesForFile.isEmpty()) return DriveSyncItemStatus.NEW
            val remoteModified = file.modifiedTime?.trim().orEmpty()
            if (remoteModified.isBlank()) return DriveSyncItemStatus.IMPORTED
            val storedModified = existingScenesForFile
                .mapNotNull { it.driveModifiedTime?.trim()?.takeIf { value -> value.isNotBlank() } }
                .maxOrNull()
            return if (storedModified == null || remoteModified > storedModified) {
                DriveSyncItemStatus.UPDATED
            } else {
                DriveSyncItemStatus.IMPORTED
            }
        }
    }
}
