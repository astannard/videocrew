package com.uppergrades.videoprodpro.domain

import com.google.common.truth.Truth.assertThat
import com.uppergrades.videoprodpro.billing.AiQuotaSnapshot
import com.uppergrades.videoprodpro.billing.ProTrialPolicy
import com.uppergrades.videoprodpro.billing.SubscriptionTier
import com.uppergrades.videoprodpro.billing.UserEntitlement
import com.uppergrades.videoprodpro.data.Scene
import com.uppergrades.videoprodpro.data.SceneRepository
import com.uppergrades.videoprodpro.data.Take
import com.uppergrades.videoprodpro.data.TeleprompterSettings
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GoogleDriveScriptImporterTest {

    private class FakeGoogleDriveClient(
        private val folders: List<DriveFolder> = emptyList(),
        private val childrenByFolderId: Map<String, List<DriveRemoteItem>> = emptyMap(),
        private val fileBytesById: Map<String, ByteArray> = emptyMap(),
        private val exportedDocsById: Map<String, String> = emptyMap(),
    ) : GoogleDriveClient {
        override suspend fun findFoldersByName(
            accessToken: String,
            folderName: String,
        ): List<DriveFolder> = folders.filter { it.name.equals(folderName, ignoreCase = true) }

        override suspend fun listChildren(
            accessToken: String,
            folderId: String,
        ): List<DriveRemoteItem> = childrenByFolderId[folderId].orEmpty()

        override suspend fun downloadFileBytes(
            accessToken: String,
            fileId: String,
            maxBytes: Int,
        ): ByteArray = fileBytesById[fileId] ?: error("Missing bytes for $fileId")

        override suspend fun exportGoogleDocAsText(
            accessToken: String,
            fileId: String,
            maxBytes: Int,
        ): String = exportedDocsById[fileId] ?: error("Missing doc export for $fileId")
    }

    @Test
    fun `discoverAndScan recursively scans subfolders, ignores unsupported files, and prevents cycles`() = runTest {
        val rootFolder = DriveFolder(id = "vc-root", name = "VideoCrew", isInMyDriveRoot = true)
        val fakeClient = FakeGoogleDriveClient(
            folders = listOf(rootFolder),
            childrenByFolderId = mapOf(
                "vc-root" to listOf(
                    DriveRemoteItem("readme-1", "README.md", GoogleDriveMimeTypes.MARKDOWN, "2026-12-10T10:00:00Z"),
                    DriveRemoteItem("dot-1", ".hidden.md", GoogleDriveMimeTypes.MARKDOWN, "2026-12-10T10:00:00Z"),
                    DriveRemoteItem("img-1", "thumbnail.png", "image/png", "2026-12-10T10:00:00Z"),
                    DriveRemoteItem("root-md", "01_intro.md", GoogleDriveMimeTypes.MARKDOWN, "2026-12-12T10:00:00Z"),
                    DriveRemoteItem("ep1-dir", "Episode 1", GoogleDriveMimeTypes.FOLDER),
                ),
                "ep1-dir" to listOf(
                    DriveRemoteItem("ep1-doc", "Main Script", GoogleDriveMimeTypes.GOOGLE_DOC, "2026-12-13T12:00:00Z"),
                    DriveRemoteItem("ep1-sub", "Shorts", GoogleDriveMimeTypes.FOLDER),
                    // Cycle pointing back to root folder
                    DriveRemoteItem("vc-root", "LoopBack", GoogleDriveMimeTypes.FOLDER),
                ),
                "ep1-sub" to listOf(
                    DriveRemoteItem("short-zip", "hooks_pack.zip", GoogleDriveMimeTypes.ZIP, "2026-12-14T08:00:00Z"),
                ),
            ),
        )

        val existingScenes = listOf(
            Scene(
                id = "scene-1",
                title = "Intro",
                rawScript = "Old intro",
                spokenScript = "Old intro",
                driveFileId = "root-md",
                driveModifiedTime = "2026-12-12T10:00:00Z",
            ),
            Scene(
                id = "scene-2",
                title = "Main Script",
                rawScript = "Old main",
                spokenScript = "Old main",
                driveFileId = "ep1-doc",
                driveModifiedTime = "2026-12-11T09:00:00Z",
            ),
        )

        val importer = GoogleDriveScriptImporter(fakeClient)
        val result = importer.discoverAndScan(
            accessToken = "token-123",
            folderName = "videocrew",
            existingScenes = existingScenes,
        )

        assertThat(result).isNotNull()
        assertThat(result!!.scannedSubfolderCount).isEqualTo(2)
        assertThat(result.detectedProjectFolders.map { it.name }).containsExactly("Episode 1")
        assertThat(result.candidates.map { it.file.relativePath }).containsExactly(
            "01_intro.md",
            "Episode 1/Main Script",
            "Episode 1/Shorts/hooks_pack.zip",
        ).inOrder()
        val projectNameById = result.candidates.associate { it.file.id to it.file.projectFolderName }
        assertThat(projectNameById["root-md"]).isNull()
        assertThat(projectNameById["ep1-doc"]).isEqualTo("Episode 1")
        assertThat(projectNameById["short-zip"]).isEqualTo("Episode 1")

        val statusById = result.candidates.associate { it.file.id to it.status }
        assertThat(statusById["root-md"]).isEqualTo(DriveSyncItemStatus.IMPORTED)
        assertThat(statusById["ep1-doc"]).isEqualTo(DriveSyncItemStatus.UPDATED)
        assertThat(statusById["short-zip"]).isEqualTo(DriveSyncItemStatus.NEW)
    }

    @Test
    fun `downloadAndParseFiles imports VPML multi-shot scripts, Google Docs, and ZIP packs`() = runTest {
        val vpmlMultiShot = """
            # Morning Routine

            <shot id="1">
              <dir>Walk into frame</dir>
              Here is the fastest way to film your opening shot.
            </shot>
            <shot id="2">
              <dir>Close up</dir>
              Keep every shot under five seconds for natural pacing.
            </shot>
        """.trimIndent()

        val zipBytes = buildZipBytes(
            mapOf(
                "01_zip_hook.txt" to "Quick tip from a ZIP bundle.",
            ),
        )

        val fakeClient = FakeGoogleDriveClient(
            fileBytesById = mapOf(
                "vpml-md" to vpmlMultiShot.toByteArray(StandardCharsets.UTF_8),
                "zip-1" to zipBytes,
            ),
            exportedDocsById = mapOf(
                "gdoc-1" to "Today we test Google Drive sync straight into VideoCrew.",
            ),
        )

        val importer = GoogleDriveScriptImporter(fakeClient)
        val files = listOf(
            DriveScriptFile(
                id = "vpml-md",
                name = "morning_routine.md",
                mimeType = GoogleDriveMimeTypes.MARKDOWN,
                modifiedTime = "2026-12-14T10:00:00Z",
                relativeFolderPath = "Episode 1",
            ),
            DriveScriptFile(
                id = "gdoc-1",
                name = "Drive Sync Notes",
                mimeType = GoogleDriveMimeTypes.GOOGLE_DOC,
                modifiedTime = "2026-12-14T11:00:00Z",
            ),
            DriveScriptFile(
                id = "zip-1",
                name = "extras.zip",
                mimeType = GoogleDriveMimeTypes.ZIP,
                modifiedTime = "2026-12-14T12:00:00Z",
            ),
        )

        val batch = importer.downloadAndParseFiles("token-abc", files)

        assertThat(batch.failedFiles).isEmpty()
        assertThat(batch.importedFiles).hasSize(3)
        // 2 shots from VPML + 1 Google Doc + 1 file inside ZIP = 4 drafts
        assertThat(batch.drafts).hasSize(4)

        val vpmlDrafts = batch.drafts.filter { it.driveFileId == "vpml-md" }
        assertThat(vpmlDrafts).hasSize(2)
        assertThat(vpmlDrafts[0].shotNumber).isEqualTo(1)
        assertThat(vpmlDrafts[1].shotNumber).isEqualTo(2)
        assertThat(vpmlDrafts[0].parentSceneTitle).isEqualTo("Morning Routine")
        assertThat(vpmlDrafts[0].driveRelativePath).isEqualTo("Episode 1/morning_routine.md")

        val docDraft = batch.drafts.single { it.driveFileId == "gdoc-1" }
        assertThat(docDraft.title).isEqualTo("Drive Sync Notes")
        assertThat(docDraft.parsedScript.spokenScript).contains("Google Drive sync")
    }

    @Test
    fun `upsertDriveImportedScenes preserves recorded takes when updating an existing Drive script`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val tempFile = File.createTempFile("scenes_drive_test", ".json")
        tempFile.deleteOnExit()
        val repo = SceneRepository(dbFile = tempFile, ioDispatcher = dispatcher)

        val initialDraft = ZipScriptImporter.importTextFile(
            fileName = "01_hook.md",
            rawContent = "Original script line.",
        ).single().copy(
            driveFileId = "drive-100",
            driveModifiedTime = "2026-12-12T08:00:00Z",
            driveFileName = "01_hook.md",
            driveRelativePath = "Episode 1/01_hook.md",
        )

        val firstSummary = repo.upsertDriveImportedScenes(listOf(initialDraft))
        assertThat(firstSummary.addedScenesCount).isEqualTo(1)
        assertThat(firstSummary.updatedScenesCount).isEqualTo(0)

        val createdSceneId = repo.scenes.value.single().id
        val fakeTake = Take(
            id = "take-1",
            sceneId = createdSceneId,
            takeNumber = 1,
            displayName = "Take 1",
            filePath = "/tmp/take1.mp4",
            durationMs = 4200L,
            fileSizeBytes = 1024L,
            createdAtEpochMs = 1_700_000_000_000L,
        )
        repo.addTake(createdSceneId, fakeTake)

        val updatedDraft = ZipScriptImporter.importTextFile(
            fileName = "01_hook.md",
            rawContent = "Revised sharper opening line from Google Drive.",
        ).single().copy(
            driveFileId = "drive-100",
            driveModifiedTime = "2026-12-14T15:30:00Z",
            driveFileName = "01_hook.md",
            driveRelativePath = "Episode 1/01_hook.md",
        )

        val updateSummary = repo.upsertDriveImportedScenes(listOf(updatedDraft))
        assertThat(updateSummary.addedScenesCount).isEqualTo(0)
        assertThat(updateSummary.updatedScenesCount).isEqualTo(1)

        val finalScenes = repo.scenes.value
        assertThat(finalScenes).hasSize(1)
        val updatedScene = finalScenes.single()
        assertThat(updatedScene.id).isEqualTo(createdSceneId)
        assertThat(updatedScene.spokenScript).isEqualTo("Revised sharper opening line from Google Drive.")
        assertThat(updatedScene.driveModifiedTime).isEqualTo("2026-12-14T15:30:00Z")
        assertThat(updatedScene.takes).containsExactly(fakeTake)
    }

    @Test
    fun `canAccessGoogleDriveSync gates strictly behind paid Pro in release and allows debug preview only in debug`() {
        val freeWithUnusedTrial = UserEntitlement(
            tier = SubscriptionTier.FREE,
            quota = AiQuotaSnapshot(tier = SubscriptionTier.FREE, used = 0, limit = 5),
        )
        val paidPro = UserEntitlement(tier = SubscriptionTier.STUDIO)
        val defaultSettings = TeleprompterSettings(debugProPreviewEnabled = false)
        val debugPreviewSettings = TeleprompterSettings(debugProPreviewEnabled = true)

        assertThat(
            ProTrialPolicy.canAccessGoogleDriveSync(freeWithUnusedTrial, defaultSettings, isDebugBuild = false),
        ).isFalse()
        assertThat(
            ProTrialPolicy.canAccessGoogleDriveSync(freeWithUnusedTrial, debugPreviewSettings, isDebugBuild = false),
        ).isFalse()
        assertThat(
            ProTrialPolicy.canAccessGoogleDriveSync(freeWithUnusedTrial, debugPreviewSettings, isDebugBuild = true),
        ).isTrue()
        assertThat(
            ProTrialPolicy.canAccessGoogleDriveSync(paidPro, defaultSettings, isDebugBuild = false),
        ).isTrue()
    }

    private fun buildZipBytes(entries: Map<String, String>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            for ((name, content) in entries) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(StandardCharsets.UTF_8))
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }
}
