package com.uppergrades.videoprodpro.data

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class SceneRepositoryAssembledVideoTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `save, mark exported, replace, and delete assembled video manages local files cleanly`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val dbFile = tempFolder.newFile("scenes_assembled_test.json").apply { delete() }
        val repo = SceneRepository(dbFile = dbFile, ioDispatcher = dispatcher)
        repo.load()

        val shot1 = repo.createScene(title = "Shot 1", rawScript = "Line one.")
        val shot2 = repo.createScene(title = "Shot 2", rawScript = "Line two.")
        val sceneIds = listOf(shot1.id, shot2.id)

        val mp4v1 = tempFolder.newFile("assembled_v1.mp4").apply { writeBytes(ByteArray(128)) }
        val srtv1 = tempFolder.newFile("assembled_v1.srt").apply { writeText("1\n00:00:00,000 --> 00:00:01,000\nHi\n") }

        val recordV1 = AssembledVideoRecord(
            filePath = mp4v1.absolutePath,
            displayName = mp4v1.name,
            sceneTitle = "Demo Scene",
            durationMs = 15_000L,
            fileSizeBytes = mp4v1.length(),
            clipCount = 2,
            createdAtEpochMs = 1_000L,
            srtFilePath = srtv1.absolutePath,
            srtDisplayName = srtv1.name,
            captionCount = 1,
        )

        repo.saveAssembledVideo(sceneIds, recordV1)
        assertThat(repo.scenes.value.first { it.id == shot1.id }.assembledVideo).isEqualTo(recordV1)
        assertThat(repo.scenes.value.first { it.id == shot2.id }.assembledVideo).isEqualTo(recordV1)

        // Mark exported to Photos
        repo.markAssembledVideoExported(sceneIds, "content://media/external/video/media/42")
        val exported = repo.scenes.value.first { it.id == shot1.id }.assembledVideo
        assertThat(exported?.isExportedToPhotos).isTrue()
        assertThat(exported?.exportedMediaStoreUri).isEqualTo("content://media/external/video/media/42")

        // Replacing with a re-assembled video removes old local files
        val mp4v2 = tempFolder.newFile("assembled_v2.mp4").apply { writeBytes(ByteArray(256)) }
        val recordV2 = recordV1.copy(
            filePath = mp4v2.absolutePath,
            displayName = mp4v2.name,
            fileSizeBytes = mp4v2.length(),
            createdAtEpochMs = 2_000L,
            srtFilePath = null,
            srtDisplayName = null,
        )
        repo.saveAssembledVideo(sceneIds, recordV2)
        assertThat(mp4v1.exists()).isFalse()
        assertThat(srtv1.exists()).isFalse()
        assertThat(mp4v2.exists()).isTrue()

        // Explicit delete removes local file & clears metadata across the group
        repo.deleteAssembledVideo(sceneIds)
        assertThat(mp4v2.exists()).isFalse()
        assertThat(repo.scenes.value.first { it.id == shot1.id }.assembledVideo).isNull()
        assertThat(repo.scenes.value.first { it.id == shot2.id }.assembledVideo).isNull()
    }

    @Test
    fun `deleting a scene group removes associated assembled video and srt files`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val dbFile = tempFolder.newFile("scenes_delete_cleanup_test.json").apply { delete() }
        val repo = SceneRepository(dbFile = dbFile, ioDispatcher = dispatcher)
        repo.load()

        val shot1 = repo.createScene(title = "Shot 1", rawScript = "Line one.")
        val shot2 = repo.createScene(title = "Shot 2", rawScript = "Line two.")
        val mp4 = tempFolder.newFile("group_assembled.mp4").apply { writeBytes(ByteArray(64)) }
        val srt = tempFolder.newFile("group_assembled.srt").apply { writeText("1\n00:00:00,000 --> 00:00:01,000\nHi\n") }

        repo.saveAssembledVideo(
            sceneIds = listOf(shot1.id, shot2.id),
            record = AssembledVideoRecord(
                filePath = mp4.absolutePath,
                displayName = mp4.name,
                sceneTitle = "Group Scene",
                durationMs = 10_000L,
                fileSizeBytes = mp4.length(),
                clipCount = 2,
                createdAtEpochMs = 5_000L,
                srtFilePath = srt.absolutePath,
                srtDisplayName = srt.name,
            ),
        )

        // Deleting only shot1 should keep the file alive because shot2 still references it
        repo.deleteScene(shot1.id)
        assertThat(mp4.exists()).isTrue()
        assertThat(srt.exists()).isTrue()

        // Deleting the last shot in the group should clean up both files
        repo.deleteScene(shot2.id)
        assertThat(mp4.exists()).isFalse()
        assertThat(srt.exists()).isFalse()
    }
}
