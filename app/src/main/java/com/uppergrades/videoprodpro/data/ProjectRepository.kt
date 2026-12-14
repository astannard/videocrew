package com.uppergrades.videoprodpro.data

import android.content.Context
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * Persists user-created and Google Drive-discovered [VideoProject] workspaces in app-private JSON.
 * Guarantees that the default "My Videos" project always exists as the first item.
 */
class ProjectRepository(
    private val dbFile: File,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    constructor(
        context: Context,
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    ) : this(
        dbFile = File(context.filesDir, "projects_db.json"),
        ioDispatcher = ioDispatcher,
    )

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val mutex = Mutex()
    private val _projects = MutableStateFlow(listOf(VideoProject.defaultProject()))
    val projects: StateFlow<List<VideoProject>> = _projects.asStateFlow()

    suspend fun load() {
        mutex.withLock {
            val loaded = withContext(ioDispatcher) {
                if (!dbFile.exists()) return@withContext emptyList()
                runCatching {
                    val raw = dbFile.readText()
                    json.decodeFromString(ProjectsDatabase.serializer(), raw).projects
                }.getOrDefault(emptyList())
            }
            _projects.value = ensureDefaultFirst(loaded)
        }
    }

    fun resolveProject(projectId: String?): VideoProject {
        val cleaned = projectId?.trim().orEmpty()
        return _projects.value.firstOrNull { it.id == cleaned }
            ?: _projects.value.firstOrNull { it.isDefaultProject }
            ?: VideoProject.defaultProject()
    }

    suspend fun createProject(
        name: String,
        category: String = "",
        accentColorHex: String? = null,
        driveFolderId: String? = null,
        driveFolderName: String? = null,
        defaultVoiceId: String? = null,
        defaultIntroId: String? = null,
        defaultOutroId: String? = null,
        defaultMusicId: String? = null,
    ): VideoProject {
        val cleanedName = name.trim().ifBlank { "Untitled Project" }
        val now = System.currentTimeMillis()
        var created: VideoProject? = null
        mutateAndPersist { current ->
            val pickedAccent = accentColorHex?.takeIf { it.isNotBlank() }
                ?: nextAccentColor(current)
            val project = VideoProject(
                id = UUID.randomUUID().toString(),
                name = cleanedName,
                category = category.trim(),
                accentColorHex = pickedAccent,
                driveFolderId = driveFolderId?.trim()?.takeIf { it.isNotBlank() },
                driveFolderName = driveFolderName?.trim()?.takeIf { it.isNotBlank() },
                defaultVoiceId = defaultVoiceId?.trim()?.takeIf { it.isNotBlank() },
                defaultIntroId = defaultIntroId?.trim()?.takeIf { it.isNotBlank() },
                defaultOutroId = defaultOutroId?.trim()?.takeIf { it.isNotBlank() },
                defaultMusicId = defaultMusicId?.trim()?.takeIf { it.isNotBlank() },
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
            )
            created = project
            current + project
        }
        return created!!
    }

    suspend fun updateProject(updated: VideoProject): VideoProject {
        val now = System.currentTimeMillis()
        val normalized = updated.copy(
            name = if (updated.isDefaultProject) {
                updated.name.trim().ifBlank { VideoProject.DEFAULT_PROJECT_NAME }
            } else {
                updated.name.trim().ifBlank { "Untitled Project" }
            },
            category = updated.category.trim(),
            accentColorHex = updated.accentColorHex.ifBlank { VideoProject.DEFAULT_ACCENT_HEX },
            driveFolderId = updated.driveFolderId?.trim()?.takeIf { it.isNotBlank() },
            driveFolderName = updated.driveFolderName?.trim()?.takeIf { it.isNotBlank() },
            defaultVoiceId = updated.defaultVoiceId?.trim()?.takeIf { it.isNotBlank() },
            defaultIntroId = updated.defaultIntroId?.trim()?.takeIf { it.isNotBlank() },
            defaultOutroId = updated.defaultOutroId?.trim()?.takeIf { it.isNotBlank() },
            defaultMusicId = updated.defaultMusicId?.trim()?.takeIf { it.isNotBlank() },
            updatedAtEpochMs = now,
        )
        mutateAndPersist { current ->
            if (current.any { it.id == normalized.id }) {
                current.map { if (it.id == normalized.id) normalized else it }
            } else {
                current + normalized
            }
        }
        return normalized
    }

    suspend fun deleteProject(projectId: String): Boolean {
        if (projectId == VideoProject.DEFAULT_PROJECT_ID) return false
        var deleted = false
        mutateAndPersist { current ->
            val filtered = current.filterNot { it.id == projectId }
            deleted = filtered.size != current.size
            filtered
        }
        return deleted
    }

    /**
     * Finds an existing project matching a Google Drive subfolder (by [driveFolderId] first,
     * then case-insensitive [driveFolderName]), or creates a new project automatically.
     */
    suspend fun findOrCreateDriveProject(
        driveFolderId: String?,
        driveFolderName: String,
    ): VideoProject {
        val cleanedName = driveFolderName.trim().ifBlank { "Drive Scripts" }
        val cleanedId = driveFolderId?.trim()?.takeIf { it.isNotBlank() }
        val now = System.currentTimeMillis()
        var resolved: VideoProject? = null

        mutateAndPersist { current ->
            val byId = cleanedId?.let { id -> current.firstOrNull { it.driveFolderId == id } }
            val byName = current.firstOrNull {
                !it.isDefaultProject && it.name.equals(cleanedName, ignoreCase = true)
            } ?: current.firstOrNull {
                !it.isDefaultProject && it.driveFolderName.equals(cleanedName, ignoreCase = true)
            }
            val matched = byId ?: byName
            if (matched != null) {
                val updated = matched.copy(
                    driveFolderId = cleanedId ?: matched.driveFolderId,
                    driveFolderName = cleanedName,
                    updatedAtEpochMs = now,
                )
                resolved = updated
                current.map { if (it.id == updated.id) updated else it }
            } else {
                val created = VideoProject(
                    id = UUID.randomUUID().toString(),
                    name = cleanedName,
                    accentColorHex = nextAccentColor(current),
                    driveFolderId = cleanedId,
                    driveFolderName = cleanedName,
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now,
                )
                resolved = created
                current + created
            }
        }
        return resolved!!
    }

    private suspend fun mutateAndPersist(transform: (List<VideoProject>) -> List<VideoProject>) {
        mutex.withLock {
            val updated = ensureDefaultFirst(transform(_projects.value))
            _projects.value = updated
            withContext(ioDispatcher) {
                dbFile.parentFile?.mkdirs()
                val encoded = json.encodeToString(
                    ProjectsDatabase.serializer(),
                    ProjectsDatabase(projects = updated),
                )
                dbFile.writeText(encoded)
            }
        }
    }

    private fun ensureDefaultFirst(list: List<VideoProject>): List<VideoProject> {
        val existingDefault = list.firstOrNull { it.isDefaultProject }
            ?: VideoProject.defaultProject()
        val others = list.filterNot { it.isDefaultProject }
        return listOf(existingDefault) + others
    }

    private fun nextAccentColor(current: List<VideoProject>): String {
        val palette = VideoProject.PRESET_ACCENT_COLORS
        return palette[current.size % palette.size]
    }
}
