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
    private val transitionCatalogProvider: () -> TransitionCatalog? = {
        runCatching { TransitionCatalog.loadFromAssets(context) }.getOrNull()
    },
) {
    private val dbFile = File(context.filesDir, "scenes_db.json")
    private val transitionCatalog: TransitionCatalog? by lazy { transitionCatalogProvider() }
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
                            val reparsed = ScriptMarkupParser.parse(scene.rawScript, transitionCatalog)
                            // Prune takes whose backing files no longer exist and refresh parsed script
                            scene.copy(
                                spokenScript = reparsed.spokenScript,
                                topic = reparsed.topic,
                                targetFileName = reparsed.targetFileName,
                                initialCameraFront = reparsed.initialCameraFront,
                                initialZoomRatio = reparsed.initialZoomRatio,
                                targetWpmOverride = reparsed.targetWpmOverride,
                                startHoldSeconds = reparsed.startHoldSeconds,
                                endHoldSeconds = reparsed.endHoldSeconds,
                                preserveSilence = scene.preserveSilence || reparsed.preserveSilence,
                                startDirections = reparsed.startDirections,
                                endDirections = reparsed.endDirections,
                                cueMarkers = reparsed.cueMarkers,
                                timelineActions = reparsed.timelineActions,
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
        val parsed = ScriptMarkupParser.parse(rawScript, transitionCatalog)
        val resolvedTitle = title.trim().ifBlank { parsed.title ?: "Untitled Scene" }
        val newScene = Scene(
            id = UUID.randomUUID().toString(),
            title = resolvedTitle,
            rawScript = rawScript,
            spokenScript = parsed.spokenScript,
            topic = parsed.topic,
            targetFileName = parsed.targetFileName,
            initialCameraFront = parsed.initialCameraFront,
            initialZoomRatio = parsed.initialZoomRatio,
            targetWpmOverride = parsed.targetWpmOverride,
            startHoldSeconds = parsed.startHoldSeconds,
            endHoldSeconds = parsed.endHoldSeconds,
            preserveSilence = parsed.preserveSilence,
            startDirections = parsed.startDirections,
            endDirections = parsed.endDirections,
            cueMarkers = parsed.cueMarkers,
            timelineActions = parsed.timelineActions,
            sortOrder = (_scenes.value.maxOfOrNull { it.sortOrder } ?: -1) + 1,
            createdAtEpochMs = System.currentTimeMillis(),
        )
        mutateAndPersist { current -> current + newScene }
        return newScene
    }

    suspend fun createScenesFromInput(title: String, rawScript: String): List<Scene> {
        val multiShots = ScriptMarkupParser.parseMultiShot(
            rawInput = rawScript,
            fallbackSceneTitle = title.trim().ifBlank { null },
            transitionCatalog = transitionCatalog,
        )
        if (multiShots.isNotEmpty()) {
            val drafts = multiShots.map { shot ->
                ImportedSceneDraft(
                    title = shot.displayTitle,
                    rawScript = shot.standaloneRawScript,
                    parsedScript = shot.parsedScript,
                    sourceFileName = "manual",
                    parentSceneTitle = shot.parentSceneTitle,
                    shotId = shot.shotId,
                    shotNumber = shot.shotNumber,
                    totalShotsInScene = shot.totalShots,
                )
            }
            return addImportedScenes(drafts)
        }
        return listOf(createScene(title, rawScript))
    }

    suspend fun addImportedScenes(drafts: List<ImportedSceneDraft>): List<Scene> {
        if (drafts.isEmpty()) return emptyList()
        var created = emptyList<Scene>()
        mutateAndPersist { current ->
            var nextOrder = (current.maxOfOrNull { it.sortOrder } ?: -1) + 1
            val now = System.currentTimeMillis()
            created = drafts.mapIndexed { index, draft ->
                val p = draft.parsedScript
                Scene(
                    id = UUID.randomUUID().toString(),
                    title = draft.title,
                    rawScript = draft.rawScript,
                    spokenScript = p.spokenScript,
                    topic = p.topic,
                    targetFileName = p.targetFileName,
                    initialCameraFront = p.initialCameraFront,
                    initialZoomRatio = p.initialZoomRatio,
                    targetWpmOverride = p.targetWpmOverride,
                    startHoldSeconds = p.startHoldSeconds,
                    endHoldSeconds = p.endHoldSeconds,
                    preserveSilence = p.preserveSilence,
                    startDirections = p.startDirections,
                    endDirections = p.endDirections,
                    cueMarkers = p.cueMarkers,
                    timelineActions = p.timelineActions,
                    sortOrder = nextOrder++,
                    createdAtEpochMs = now + index,
                    parentSceneTitle = draft.parentSceneTitle,
                    shotId = draft.shotId,
                    shotNumber = draft.shotNumber,
                    totalShotsInScene = draft.totalShotsInScene,
                )
            }
            current + created
        }
        return created
    }

    suspend fun updateScene(sceneId: String, title: String, rawScript: String) {
        val parsed = ScriptMarkupParser.parse(rawScript, transitionCatalog)
        val resolvedTitle = title.trim().ifBlank { parsed.title ?: "Untitled Scene" }
        mutateAndPersist { current ->
            current.map { scene ->
                if (scene.id == sceneId) {
                    scene.copy(
                        title = resolvedTitle,
                        rawScript = rawScript,
                        spokenScript = parsed.spokenScript,
                        topic = parsed.topic,
                        targetFileName = parsed.targetFileName,
                        initialCameraFront = parsed.initialCameraFront,
                        initialZoomRatio = parsed.initialZoomRatio,
                        targetWpmOverride = parsed.targetWpmOverride,
                        startHoldSeconds = parsed.startHoldSeconds,
                        endHoldSeconds = parsed.endHoldSeconds,
                        preserveSilence = parsed.preserveSilence,
                        startDirections = parsed.startDirections,
                        endDirections = parsed.endDirections,
                        cueMarkers = parsed.cueMarkers,
                        timelineActions = parsed.timelineActions,
                    )
                } else {
                    scene
                }
            }
        }
    }

    /**
     * Applies an updated multi-shot VPML document back onto an existing saved scene group
     * **in place**, matching shots by `shotId` / `shotNumber` / position so recorded [Take]s
     * are preserved on untouched and edited shots alike.
     */
    suspend fun updateMultiShotSceneFromVpml(
        existingShots: List<Scene>,
        fallbackSceneTitle: String,
        updatedVpml: String,
    ): Int {
        if (existingShots.isEmpty()) return 0
        val parsedShots = ScriptMarkupParser.parseMultiShot(
            rawInput = updatedVpml,
            fallbackSceneTitle = fallbackSceneTitle.trim().ifBlank { null },
            transitionCatalog = transitionCatalog,
        )
        if (parsedShots.isEmpty()) {
            // Single-shot fallback: update first shot in place
            updateScene(existingShots.first().id, fallbackSceneTitle, updatedVpml)
            return 1
        }

        val existingIds = existingShots.map { it.id }.toSet()
        val remainingExisting = existingShots.toMutableList()
        val now = System.currentTimeMillis()

        val updatedGroup = parsedShots.mapIndexed { idx, parsedShot ->
            val matched = remainingExisting.firstOrNull {
                it.shotId != null && it.shotId == parsedShot.shotId
            } ?: remainingExisting.firstOrNull {
                it.shotNumber != null && it.shotNumber == parsedShot.shotNumber
            } ?: remainingExisting.getOrNull(0)?.takeIf {
                idx < existingShots.size && existingShots[idx] in remainingExisting
            }

            if (matched != null) {
                remainingExisting.remove(matched)
            }

            val p = parsedShot.parsedScript
            if (matched != null) {
                matched.copy(
                    title = parsedShot.displayTitle,
                    rawScript = parsedShot.standaloneRawScript,
                    spokenScript = p.spokenScript,
                    topic = p.topic,
                    targetFileName = p.targetFileName,
                    initialCameraFront = p.initialCameraFront,
                    initialZoomRatio = p.initialZoomRatio,
                    targetWpmOverride = p.targetWpmOverride,
                    startHoldSeconds = p.startHoldSeconds,
                    endHoldSeconds = p.endHoldSeconds,
                    preserveSilence = matched.preserveSilence || p.preserveSilence,
                    startDirections = p.startDirections,
                    endDirections = p.endDirections,
                    cueMarkers = p.cueMarkers,
                    timelineActions = p.timelineActions,
                    parentSceneTitle = parsedShot.parentSceneTitle,
                    shotId = parsedShot.shotId,
                    shotNumber = parsedShot.shotNumber,
                    totalShotsInScene = parsedShot.totalShots,
                )
            } else {
                Scene(
                    id = UUID.randomUUID().toString(),
                    title = parsedShot.displayTitle,
                    rawScript = parsedShot.standaloneRawScript,
                    spokenScript = p.spokenScript,
                    topic = p.topic,
                    targetFileName = p.targetFileName,
                    initialCameraFront = p.initialCameraFront,
                    initialZoomRatio = p.initialZoomRatio,
                    targetWpmOverride = p.targetWpmOverride,
                    startHoldSeconds = p.startHoldSeconds,
                    endHoldSeconds = p.endHoldSeconds,
                    preserveSilence = p.preserveSilence,
                    startDirections = p.startDirections,
                    endDirections = p.endDirections,
                    cueMarkers = p.cueMarkers,
                    timelineActions = p.timelineActions,
                    sortOrder = idx,
                    createdAtEpochMs = now + idx,
                    parentSceneTitle = parsedShot.parentSceneTitle,
                    shotId = parsedShot.shotId,
                    shotNumber = parsedShot.shotNumber,
                    totalShotsInScene = parsedShot.totalShots,
                )
            }
        }

        // Preserve any removed shot that already has filmed takes so recordings are never silently lost
        val preservedFilmedRemovals = remainingExisting.filter { it.takes.isNotEmpty() }
        val finalGroup = updatedGroup + preservedFilmedRemovals

        mutateAndPersist { current ->
            val firstGroupIndex = current.indexOfFirst { it.id in existingIds }.takeIf { it >= 0 } ?: current.size
            val withoutOld = current.filterNot { it.id in existingIds }.toMutableList()
            withoutOld.addAll(firstGroupIndex.coerceAtMost(withoutOld.size), finalGroup)
            withoutOld.mapIndexed { order, s -> s.copy(sortOrder = order) }
        }
        return updatedGroup.size
    }

    suspend fun updatePreserveSilenceFlags(flagsBySceneId: Map<String, Boolean>) {
        if (flagsBySceneId.isEmpty()) return
        mutateAndPersist { current ->
            current.map { scene ->
                val updated = flagsBySceneId[scene.id]
                if (updated != null && updated != scene.preserveSilence) {
                    scene.copy(preserveSilence = updated)
                } else {
                    scene
                }
            }
        }
    }

    suspend fun deleteScene(sceneId: String) {
        deleteScenes(listOf(sceneId))
    }

    suspend fun deleteScenes(sceneIds: List<String>) {
        if (sceneIds.isEmpty()) return
        val idSet = sceneIds.toSet()
        val filesToDelete = mutableListOf<File>()
        mutateAndPersist { current ->
            current.filter { it.id in idSet }.forEach { scene ->
                scene.takes.forEach { take ->
                    filesToDelete.add(File(take.filePath))
                }
            }
            current.filterNot { it.id in idSet }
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

    suspend fun toggleFavoriteTake(sceneId: String, takeId: String) {
        mutateAndPersist { current ->
            current.map { scene ->
                if (scene.id == sceneId) {
                    val alreadyFavorite = scene.takes.find { it.id == takeId }?.isFavorite == true
                    scene.copy(
                        takes = scene.takes.map { take ->
                            take.copy(isFavorite = if (alreadyFavorite) false else take.id == takeId)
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
