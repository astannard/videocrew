package com.uppergrades.videoprodpro.data

import com.google.common.truth.Truth.assertThat
import com.uppergrades.videoprodpro.billing.AiQuotaSnapshot
import com.uppergrades.videoprodpro.billing.ProTrialPolicy
import com.uppergrades.videoprodpro.billing.SubscriptionTier
import com.uppergrades.videoprodpro.billing.UserEntitlement
import java.io.File
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProjectRepositoryTest {

    @Test
    fun `default My Videos project is always first and cannot be deleted`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val dbFile = File.createTempFile("projects_default_test", ".json")
        dbFile.delete()
        dbFile.deleteOnExit()

        val repo = ProjectRepository(dbFile = dbFile, ioDispatcher = dispatcher)
        repo.load()

        assertThat(repo.projects.value).hasSize(1)
        assertThat(repo.projects.value.first().id).isEqualTo(VideoProject.DEFAULT_PROJECT_ID)
        assertThat(repo.projects.value.first().name).isEqualTo("My Videos")

        val deleted = repo.deleteProject(VideoProject.DEFAULT_PROJECT_ID)
        assertThat(deleted).isFalse()
        assertThat(repo.projects.value).hasSize(1)
    }

    @Test
    fun `create, update brand defaults, persist, reload, and delete project`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val dbFile = File.createTempFile("projects_crud_test", ".json")
        dbFile.delete()
        dbFile.deleteOnExit()

        val repo = ProjectRepository(dbFile = dbFile, ioDispatcher = dispatcher)
        repo.load()

        val created = repo.createProject(
            name = "uppergrades.com",
            category = "Education",
            accentColorHex = "#34D399",
            driveFolderName = "uppergrades.com",
            defaultVoiceId = "voice-teacher",
            defaultIntroId = "intro-ug",
            defaultOutroId = "outro-ug",
            defaultMusicId = "music-lofi",
        )
        assertThat(created.name).isEqualTo("uppergrades.com")
        assertThat(created.category).isEqualTo("Education")
        assertThat(created.defaultOutroId).isEqualTo("outro-ug")
        assertThat(repo.projects.value).hasSize(2)
        assertThat(repo.projects.value[0].isDefaultProject).isTrue()

        val updated = repo.updateProject(
            created.copy(
                defaultOutroId = "outro-ug-v2",
                defaultMusicId = null,
            ),
        )
        assertThat(updated.defaultOutroId).isEqualTo("outro-ug-v2")
        assertThat(updated.defaultMusicId).isNull()

        // Reload in a fresh repository instance to verify JSON persistence
        val reloaded = ProjectRepository(dbFile = dbFile, ioDispatcher = dispatcher)
        reloaded.load()
        assertThat(reloaded.projects.value).hasSize(2)
        val loadedProject = reloaded.resolveProject(created.id)
        assertThat(loadedProject.name).isEqualTo("uppergrades.com")
        assertThat(loadedProject.defaultIntroId).isEqualTo("intro-ug")
        assertThat(loadedProject.defaultOutroId).isEqualTo("outro-ug-v2")
        assertThat(loadedProject.defaultVoiceId).isEqualTo("voice-teacher")

        assertThat(reloaded.deleteProject(created.id)).isTrue()
        assertThat(reloaded.projects.value).hasSize(1)
        assertThat(reloaded.resolveProject(created.id).id).isEqualTo(VideoProject.DEFAULT_PROJECT_ID)
    }

    @Test
    fun `findOrCreateDriveProject reuses existing project by folder id or case-insensitive name`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val dbFile = File.createTempFile("projects_drive_test", ".json")
        dbFile.delete()
        dbFile.deleteOnExit()

        val repo = ProjectRepository(dbFile = dbFile, ioDispatcher = dispatcher)
        repo.load()

        // First sync creates a project for uppergrades.com
        val first = repo.findOrCreateDriveProject(
            driveFolderId = "drive-folder-ug",
            driveFolderName = "uppergrades.com",
        )
        assertThat(first.name).isEqualTo("uppergrades.com")
        assertThat(first.driveFolderId).isEqualTo("drive-folder-ug")

        // Second sync with same Drive folder ID reuses the same project even if renamed in Drive
        val matchedById = repo.findOrCreateDriveProject(
            driveFolderId = "drive-folder-ug",
            driveFolderName = "UpperGrades.com",
        )
        assertThat(matchedById.id).isEqualTo(first.id)
        assertThat(repo.projects.value).hasSize(2)

        // Manually created project without Drive ID gets matched by name on Drive sync
        val manual = repo.createProject(name = "videocrew.app", category = "Promo")
        val matchedByName = repo.findOrCreateDriveProject(
            driveFolderId = "drive-folder-vc",
            driveFolderName = "VideoCrew.app",
        )
        assertThat(matchedByName.id).isEqualTo(manual.id)
        assertThat(matchedByName.driveFolderId).isEqualTo("drive-folder-vc")
        assertThat(repo.projects.value).hasSize(3)
    }

    @Test
    fun `SceneRepository scopes scenes by project, handles legacy null projectId, and moves or reassigns cleanly`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val dbFile = File.createTempFile("scenes_project_test", ".json")
        dbFile.delete()
        dbFile.deleteOnExit()

        val repo = SceneRepository(dbFile = dbFile, ioDispatcher = dispatcher)

        val defaultScene = repo.createScene(
            title = "Default Scene",
            rawScript = "Hello My Videos.",
            projectId = VideoProject.DEFAULT_PROJECT_ID,
        )
        val ugScene = repo.createScene(
            title = "UG Lesson 1",
            rawScript = "Algebra made simple.",
            projectId = "proj-ug",
        )
        val vcScene = repo.createScene(
            title = "VideoCrew Promo",
            rawScript = "Film twice as fast.",
            projectId = "proj-vc",
        )

        // Legacy scene with null projectId resolves to default My Videos
        val legacyScene = Scene(id = "legacy", title = "Legacy", rawScript = "Old", spokenScript = "Old", projectId = null)
        assertThat(legacyScene.resolvedProjectId).isEqualTo(VideoProject.DEFAULT_PROJECT_ID)

        // Move ugScene into proj-vc
        repo.moveScenesToProject(listOf(ugScene.id), "proj-vc")
        assertThat(repo.scenes.value.first { it.id == ugScene.id }.resolvedProjectId).isEqualTo("proj-vc")

        // Delete scenes only in proj-vc
        repo.deleteScenesForProject("proj-vc")
        assertThat(repo.scenes.value.map { it.id }).containsExactly(defaultScene.id)

        // Reassign project scenes back to default when deleting a project while keeping scenes
        val promo2 = repo.createScene(
            title = "Promo 2",
            rawScript = "Keep me.",
            projectId = "proj-vc",
        )
        repo.reassignProjectScenes(fromProjectId = "proj-vc", toProjectId = VideoProject.DEFAULT_PROJECT_ID)
        assertThat(repo.scenes.value.first { it.id == promo2.id }.resolvedProjectId)
            .isEqualTo(VideoProject.DEFAULT_PROJECT_ID)
        assertThat(vcScene.title).isEqualTo("VideoCrew Promo")
    }

    @Test
    fun `ProTrialPolicy canAccessProjects gates projects to Pro or debug preview`() {
        val freeEntitlement = UserEntitlement(
            tier = SubscriptionTier.FREE,
            quota = AiQuotaSnapshot(tier = SubscriptionTier.FREE, used = 0, limit = 5),
        )
        val proEntitlement = UserEntitlement(tier = SubscriptionTier.STUDIO)

        val defaultSettings = TeleprompterSettings()
        val debugPreviewSettings = TeleprompterSettings(debugProPreviewEnabled = true)

        assertThat(ProTrialPolicy.canAccessProjects(freeEntitlement, defaultSettings, isDebugBuild = false)).isFalse()
        assertThat(ProTrialPolicy.canAccessProjects(freeEntitlement, debugPreviewSettings, isDebugBuild = false)).isFalse()
        assertThat(ProTrialPolicy.canAccessProjects(freeEntitlement, debugPreviewSettings, isDebugBuild = true)).isTrue()
        assertThat(ProTrialPolicy.canAccessProjects(proEntitlement, defaultSettings, isDebugBuild = false)).isTrue()
    }
}
