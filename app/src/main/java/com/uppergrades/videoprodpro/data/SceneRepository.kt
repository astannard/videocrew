package com.uppergrades.videoprodpro.data

import android.content.Context
import com.uppergrades.videoprodpro.domain.ImportedSceneDraft
import com.uppergrades.videoprodpro.domain.ScriptMarkupParser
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

class SceneRepository(
    context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val dbFile = File(context.filesDir, "scenes_db.json")
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val mutex = Mutex()

    private val _scenes = MutableStateFlow<List<Scene>>(emptyList())
    val scenes: StateFlow<List<Scene>> = _scenes.asStateFlow()

    suspend fun load() {
        mutex.withLock {
            val loaded = withContext(ioDispatcher) {
                if (!dbFile.exists()) return@withContext emptyList<Scene>()
                runCatching {
                    val decoded = json.decodeFromString<ScenesDatabase>(dbFile.readText())
                    decoded.scenes
                        .map { scene ->
                            val reparsed = ScriptMarkupParser.parse(scene.rawScript)
                            // Prune takes whose backing files no longer exist and refresh parsed script
                            scene.copy(
                                spokenScript = reparsed.spokenScript,
                                startDirections = reparsed.startDirections,
                                endDirections = reparsed.endDirections,
                                cueMarkers = reparsed.cueMarkers,
                                takes = scene.takes.filter { File(it.filePath).exists() },
                            )
                        }
                        .sortedBy { it.sortOrder }
                }.getOrDefault(emptyList())
            }
            _scenes.value = loaded
        }
    }

    suspend fun createScene(title: String, rawScript: String): Scene {
        val parsed = ScriptMarkupParser.parse(rawScript)
        val resolvedTitle = title.trim().ifBlank { parsed.title ?: "Untitled Scene" }
        val newScene = Scene(
            id = UUID.randomUUID().toString(),
            title = resolvedTitle,
            rawScript = rawScript,
            spokenScript = parsed.spokenScript,
            startDirections = parsed.startDirections,
            endDirections = parsed.endDirections,
            cueMarkers = parsed.cueMarkers,
            sortOrder = (_scenes.value.maxOfOrNull { it.sortOrder } ?: -1) + 1,
            createdAtEpochMs = System.currentTimeMillis(),
        )
        mutateAndPersist { current -> current + newScene }
        return newScene
    }

    suspend fun addImportedScenes(drafts: List<ImportedSceneDraft>): List<Scene> {
        if (drafts.isEmpty()) return emptyList()
        var created = emptyList<Scene>()
        mutateAndPersist { current ->
            var nextOrder = (current.maxOfOrNull { it.sortOrder } ?: -1) + 1
            val now = System.currentTimeMillis()
            created = drafts.mapIndexed { index, draft ->
                Scene(
                    id = UUID.randomUUID().toString(),
                    title = draft.title,
                    rawScript = draft.rawScript,
                    spokenScript = draft.parsedScript.spokenScript,
                    startDirections = draft.parsedScript.startDirections,
                    endDirections = draft.parsedScript.endDirections,
                    cueMarkers = draft.parsedScript.cueMarkers,
                    sortOrder = nextOrder++,
                    createdAtEpochMs = now + index,
                )
            }
            current + created
        }
        return created
    }

    suspend fun updateScene(sceneId: String, title: String, rawScript: String) {
        val parsed = ScriptMarkupParser.parse(rawScript)
        val resolvedTitle = title.trim().ifBlank { parsed.title ?: "Untitled Scene" }
        mutateAndPersist { current ->
            current.map { scene ->
                if (scene.id == sceneId) {
                    scene.copy(
                        title = resolvedTitle,
                        rawScript = rawScript,
                        spokenScript = parsed.spokenScript,
                        startDirections = parsed.startDirections,
                        endDirections = parsed.endDirections,
                        cueMarkers = parsed.cueMarkers,
                    )
                } else {
                    scene
                }
            }
        }
    }

    suspend fun deleteScene(sceneId: String) {
        val filesToDelete = mutableListOf<File>()
        mutateAndPersist { current ->
            current.find { it.id == sceneId }?.takes?.forEach { take ->
                filesToDelete.add(File(take.filePath))
            }
            current.filterNot { it.id == sceneId }
                .mapIndexed { idx, scene -> scene.copy(sortOrder = idx) }
        }
        withContext(ioDispatcher) {
            filesToDelete.forEach { file -> runCatching { file.delete() } }
        }
    }

    suspend fun deleteAllScenes() {
        val filesToDelete = mutableListOf<File>()
        mutateAndPersist { current ->
            current.forEach { scene ->
                scene.takes.forEach { take -> filesToDelete.add(File(take.filePath)) }
            }
            emptyList()
        }
        withContext(ioDispatcher) {
            filesToDelete.forEach { file -> runCatching { file.delete() } }
        }
    }

    suspend fun moveScene(sceneId: String, moveUp: Boolean) {
        mutateAndPersist { current ->
            val list = current.toMutableList()
            val index = list.indexOfFirst { it.id == sceneId }
            if (index == -1) return@mutateAndPersist current
            val targetIndex = if (moveUp) index - 1 else index + 1
            if (targetIndex !in list.indices) return@mutateAndPersist current
            val item = list.removeAt(index)
            list.add(targetIndex, item)
            list.mapIndexed { idx, scene -> scene.copy(sortOrder = idx) }
        }
    }

    suspend fun addTake(sceneId: String, take: Take) {
        mutateAndPersist { current ->
            current.map { scene ->
                if (scene.id == sceneId) {
                    scene.copy(takes = scene.takes + take)
                } else {
                    scene
                }
            }
        }
    }

    suspend fun markTakeExported(sceneId: String, takeId: String, mediaStoreUri: String) {
        mutateAndPersist { current ->
            current.map { scene ->
                if (scene.id == sceneId) {
                    scene.copy(
                        takes = scene.takes.map { take ->
                            if (take.id == takeId) {
                                take.copy(
                                    isExportedToPhotos = true,
                                    exportedMediaStoreUri = mediaStoreUri,
                                )
                            } else {
                                take
                            }
                        },
                    )
                } else {
                    scene
                }
            }
        }
    }

    suspend fun deleteTake(sceneId: String, takeId: String) {
        var fileToDelete: File? = null
        mutateAndPersist { current ->
            current.map { scene ->
                if (scene.id == sceneId) {
                    fileToDelete = scene.takes.find { it.id == takeId }?.let { File(it.filePath) }
                    scene.copy(takes = scene.takes.filterNot { it.id == takeId })
                } else {
                    scene
                }
            }
        }
        fileToDelete?.let { file ->
            withContext(ioDispatcher) {
                runCatching { file.delete() }
            }
        }
    }

    suspend fun loadSampleScenes() {
        val sample1 = """
            # Scene 1 - Channel Intro
            [START: Look left off-camera, then turn and smile into the lens]

            Hey everyone, welcome back to the studio! Today we are testing out a brand new way to shoot clean, confident talking-head videos without memorizing a single paragraph.

            [CUE: Gesture slightly toward the camera]

            Notice how the script sits right beneath the selfie camera lens, keeping your eye line natural from start to finish. You can adjust the scroll speed live using the slider at the bottom, and plug in your DJI Mic via USB-C or Bluetooth for crisp audio.

            [END: Look right and hold a relaxed smile for 2 seconds]
        """.trimIndent()

        val sample2 = """
            # Scene 2 - Call To Action
            [START: Start framed center with calm energy]

            Once you wrap a take, tap stop and review it right inside the scene list. Want another run? Hit record again and it automatically saves as Take 2, Take 3, and beyond.

            When you're happy with your favorite take, export it straight to Photos or hit Share to beam it to your PC over LocalSend.

            [END: Nod once and hold eye contact before cutting]
        """.trimIndent()

        createScene("Scene 1 - Channel Intro", sample1)
        createScene("Scene 2 - Call To Action", sample2)
    }

    private suspend fun mutateAndPersist(transform: (List<Scene>) -> List<Scene>) {
        mutex.withLock {
            val updated = transform(_scenes.value)
            _scenes.value = updated
            withContext(ioDispatcher) {
                val tmpFile = File(dbFile.parentFile, "${dbFile.name}.tmp")
                tmpFile.writeText(json.encodeToString(ScenesDatabase(updated)))
                if (!tmpFile.renameTo(dbFile)) {
                    dbFile.writeText(tmpFile.readText())
                    tmpFile.delete()
                }
            }
        }
    }
}
