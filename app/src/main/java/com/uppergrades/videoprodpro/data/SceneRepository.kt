package com.uppergrades.videoprodpro.data

import android.content.Context
import com.uppergrades.videoprodpro.domain.ImportedSceneDraft
import com.uppergrades.videoprodpro.domain.ScriptMarkupParser
import com.uppergrades.videoprodpro.domain.ScriptReaderFormatter
import com.uppergrades.videoprodpro.domain.ShotSplitMergeHelper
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

data class SplitShotOutcome(
    val firstShot: Scene,
    val secondShot: Scene,
    val totalShotsInScene: Int,
)

data class MergeShotOutcome(
    val mergedShot: Scene,
    val removedShotId: String,
    val remainingShotsInScene: Int,
)

class SceneRepository(
    private val dbFile: File,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val transitionCatalogProvider: () -> TransitionCatalog? = { null },
) {
    constructor(
        context: Context,
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
        transitionCatalogProvider: () -> TransitionCatalog? = {
            runCatching { TransitionCatalog.loadFromAssets(context) }.getOrNull()
        },
    ) : this(
        dbFile = File(context.filesDir, "scenes_db.json"),
        ioDispatcher = ioDispatcher,
        transitionCatalogProvider = transitionCatalogProvider,
    )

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
                                voiceId = reparsed.voiceId ?: scene.voiceId,
                                takes = scene.takes.filter { File(it.filePath).exists() },
                            )
                        }
                        .sortedBy { it.sortOrder }
                }.getOrDefault(emptyList())
            }
            _scenes.value = loaded
        }
    }

    suspend fun createScene(
        title: String,
        rawScript: String,
        voiceId: String? = null,
        voiceName: String? = null,
    ): Scene {
        val parsed = ScriptMarkupParser.parse(rawScript, transitionCatalog)
        val resolvedTitle = title.trim().ifBlank { parsed.title ?: "Untitled Scene" }
        val resolvedVoiceId = voiceId?.takeIf { it.isNotBlank() } ?: parsed.voiceId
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
            voiceId = resolvedVoiceId,
            voiceName = voiceName?.takeIf { it.isNotBlank() },
        )
        mutateAndPersist { current -> current + newScene }
        return newScene
    }

    suspend fun createScenesFromInput(
        title: String,
        rawScript: String,
        voiceId: String? = null,
        voiceName: String? = null,
    ): List<Scene> {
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
            return addImportedScenes(drafts, voiceId = voiceId, voiceName = voiceName)
        }
        return listOf(createScene(title, rawScript, voiceId = voiceId, voiceName = voiceName))
    }

    suspend fun addImportedScenes(
        drafts: List<ImportedSceneDraft>,
        voiceId: String? = null,
        voiceName: String? = null,
    ): List<Scene> {
        if (drafts.isEmpty()) return emptyList()
        var created = emptyList<Scene>()
        mutateAndPersist { current ->
            var nextOrder = (current.maxOfOrNull { it.sortOrder } ?: -1) + 1
            val now = System.currentTimeMillis()
            created = drafts.mapIndexed { index, draft ->
                val p = draft.parsedScript
                val resolvedVoiceId = voiceId?.takeIf { it.isNotBlank() } ?: p.voiceId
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
                    voiceId = resolvedVoiceId,
                    voiceName = voiceName?.takeIf { it.isNotBlank() },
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
                        voiceId = parsed.voiceId ?: scene.voiceId,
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
     *
     * Enforces a maximum of one Script Voice across all shots in the scene.
     */
    suspend fun updateMultiShotSceneFromVpml(
        existingShots: List<Scene>,
        fallbackSceneTitle: String,
        updatedVpml: String,
        voiceId: String? = null,
        voiceName: String? = null,
    ): Int {
        if (existingShots.isEmpty()) return 0
        val parsedShots = ScriptMarkupParser.parseMultiShot(
            rawInput = updatedVpml,
            fallbackSceneTitle = fallbackSceneTitle.trim().ifBlank { null },
            transitionCatalog = transitionCatalog,
        )
        val groupVoiceId = voiceId?.takeIf { it.isNotBlank() }
            ?: parsedShots.firstOrNull()?.parsedScript?.voiceId
            ?: existingShots.firstNotNullOfOrNull { it.voiceId }
        val groupVoiceName = voiceName?.takeIf { it.isNotBlank() }
            ?: existingShots.firstNotNullOfOrNull { it.voiceName }

        if (parsedShots.isEmpty()) {
            // Single-shot fallback: update first shot in place and apply scene voice
            val targetId = existingShots.first().id
            updateScene(targetId, fallbackSceneTitle, updatedVpml)
            if (groupVoiceId != null || groupVoiceName != null) {
                mutateAndPersist { current ->
                    current.map { s ->
                        if (s.id == targetId) s.copy(voiceId = groupVoiceId, voiceName = groupVoiceName) else s
                    }
                }
            }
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
                    voiceId = groupVoiceId,
                    voiceName = groupVoiceName,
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
                    voiceId = groupVoiceId,
                    voiceName = groupVoiceName,
                )
            }
        }

        // Preserve any removed shot that already has filmed takes so recordings are never silently lost
        val preservedFilmedRemovals = remainingExisting
            .filter { it.takes.isNotEmpty() }
            .map { it.copy(voiceId = groupVoiceId, voiceName = groupVoiceName) }
        val finalGroup = updatedGroup + preservedFilmedRemovals

        mutateAndPersist { current ->
            val firstGroupIndex = current.indexOfFirst { it.id in existingIds }.takeIf { it >= 0 } ?: current.size
            val withoutOld = current.filterNot { it.id in existingIds }.toMutableList()
            withoutOld.addAll(firstGroupIndex.coerceAtMost(withoutOld.size), finalGroup)
            withoutOld.mapIndexed { order, s -> s.copy(sortOrder = order) }
        }
        return updatedGroup.size
    }

    /**
     * Splits an existing scene or shot at [caretIndex] into two consecutive shots in the same
     * scene group.
     * - Existing takes on the shot remain safely attached to the first half.
     * - Standalone scenes are automatically promoted into a 2-shot scene group.
     * - All shots in the scene group are renumbered `1..N` with consistent `parentSceneTitle`
     *   and shared `voiceId`/`voiceName`.
     */
    suspend fun splitShotAtCaret(
        sceneId: String,
        titleOverride: String? = null,
        rawScriptOverride: String? = null,
        caretIndex: Int,
    ): SplitShotOutcome? {
        var outcome: SplitShotOutcome? = null
        mutateAndPersist { current ->
            val targetIdx = current.indexOfFirst { it.id == sceneId }
            if (targetIdx < 0) return@mutateAndPersist current

            val target = current[targetIdx]
            val effectiveRaw = rawScriptOverride ?: target.rawScript
            val effectiveTitle = titleOverride?.trim()?.ifBlank { null } ?: target.title

            val group = ScriptReaderFormatter.contiguousGroupAt(current, targetIdx)
            val groupStartIdx = current.indexOfFirst { it.id == group.first().id }
            val indexInGroup = group.indexOfFirst { it.id == sceneId }.coerceAtLeast(0)

            val baseSceneTitle = if (!target.parentSceneTitle.isNullOrBlank()) {
                target.parentSceneTitle
            } else {
                ShotSplitMergeHelper.stripShotTitleSuffix(effectiveTitle)
                    .ifBlank { ShotSplitMergeHelper.cleanBaseSceneTitle(target) }
            }

            val firstNumber = indexInGroup + 1
            val secondNumber = indexInGroup + 2
            val newTotal = group.size + 1

            val existingFirstCustomSuffix = ShotSplitMergeHelper.extractCustomShotSuffix(effectiveTitle)
            val firstDisplayTitle = ShotSplitMergeHelper.formatShotDisplayTitle(
                baseSceneTitle = baseSceneTitle,
                shotNumber = firstNumber,
                customSuffix = existingFirstCustomSuffix,
            )
            val secondDisplayTitle = ShotSplitMergeHelper.formatShotDisplayTitle(
                baseSceneTitle = baseSceneTitle,
                shotNumber = secondNumber,
                customSuffix = null,
            )

            val splitResult = ShotSplitMergeHelper.splitRawScriptAtCaret(
                rawScript = effectiveRaw,
                caretIndex = caretIndex,
                firstTitle = firstDisplayTitle,
                secondTitle = secondDisplayTitle,
            ) ?: return@mutateAndPersist current

            val groupVoiceId = target.voiceId ?: group.firstNotNullOfOrNull { it.voiceId }
            val groupVoiceName = target.voiceName ?: group.firstNotNullOfOrNull { it.voiceName }

            val parsedFirst = ScriptMarkupParser.parse(splitResult.firstRawScript, transitionCatalog)
            val parsedSecond = ScriptMarkupParser.parse(splitResult.secondRawScript, transitionCatalog)

            val updatedFirst = target.copy(
                title = firstDisplayTitle,
                rawScript = splitResult.firstRawScript,
                spokenScript = parsedFirst.spokenScript,
                topic = parsedFirst.topic ?: target.topic,
                targetFileName = parsedFirst.targetFileName,
                initialCameraFront = parsedFirst.initialCameraFront ?: target.initialCameraFront,
                initialZoomRatio = parsedFirst.initialZoomRatio,
                targetWpmOverride = parsedFirst.targetWpmOverride ?: target.targetWpmOverride,
                startHoldSeconds = parsedFirst.startHoldSeconds,
                endHoldSeconds = parsedFirst.endHoldSeconds,
                preserveSilence = parsedFirst.preserveSilence,
                startDirections = parsedFirst.startDirections,
                endDirections = parsedFirst.endDirections,
                cueMarkers = parsedFirst.cueMarkers,
                timelineActions = parsedFirst.timelineActions,
                parentSceneTitle = baseSceneTitle,
                shotId = firstNumber.toString(),
                shotNumber = firstNumber,
                totalShotsInScene = newTotal,
                voiceId = parsedFirst.voiceId ?: groupVoiceId,
                voiceName = groupVoiceName,
            )

            val newSecond = Scene(
                id = UUID.randomUUID().toString(),
                title = secondDisplayTitle,
                rawScript = splitResult.secondRawScript,
                spokenScript = parsedSecond.spokenScript,
                topic = parsedSecond.topic ?: target.topic,
                targetFileName = parsedSecond.targetFileName,
                initialCameraFront = parsedSecond.initialCameraFront ?: target.initialCameraFront,
                initialZoomRatio = parsedSecond.initialZoomRatio,
                targetWpmOverride = parsedSecond.targetWpmOverride ?: target.targetWpmOverride,
                startHoldSeconds = parsedSecond.startHoldSeconds,
                endHoldSeconds = parsedSecond.endHoldSeconds,
                preserveSilence = parsedSecond.preserveSilence,
                startDirections = parsedSecond.startDirections,
                endDirections = parsedSecond.endDirections,
                cueMarkers = parsedSecond.cueMarkers,
                timelineActions = parsedSecond.timelineActions,
                createdAtEpochMs = System.currentTimeMillis(),
                parentSceneTitle = baseSceneTitle,
                shotId = secondNumber.toString(),
                shotNumber = secondNumber,
                totalShotsInScene = newTotal,
                voiceId = parsedSecond.voiceId ?: groupVoiceId,
                voiceName = groupVoiceName,
            )

            val rebuiltGroup = buildList {
                group.forEachIndexed { idx, existingShot ->
                    when {
                        idx < indexInGroup -> {
                            val num = idx + 1
                            add(
                                renumberShotInGroup(
                                    shot = existingShot,
                                    baseSceneTitle = baseSceneTitle,
                                    shotNumber = num,
                                    totalShots = newTotal,
                                    voiceId = groupVoiceId,
                                    voiceName = groupVoiceName,
                                ),
                            )
                        }
                        idx == indexInGroup -> {
                            add(updatedFirst)
                            add(newSecond)
                        }
                        else -> {
                            val num = idx + 2
                            add(
                                renumberShotInGroup(
                                    shot = existingShot,
                                    baseSceneTitle = baseSceneTitle,
                                    shotNumber = num,
                                    totalShots = newTotal,
                                    voiceId = groupVoiceId,
                                    voiceName = groupVoiceName,
                                ),
                            )
                        }
                    }
                }
            }

            outcome = SplitShotOutcome(
                firstShot = updatedFirst,
                secondShot = newSecond,
                totalShotsInScene = newTotal,
            )

            val updatedList = current.toMutableList()
            repeat(group.size) {
                updatedList.removeAt(groupStartIdx)
            }
            updatedList.addAll(groupStartIdx, rebuiltGroup)
            updatedList.mapIndexed { order, s -> s.copy(sortOrder = order) }
        }
        return outcome
    }

    /**
     * Creates a new scene from unsaved editor input and immediately splits it at [caretIndex].
     * Validates splitability first so no orphan scene is created if the caret cannot split.
     */
    suspend fun createAndSplitSceneAtCaret(
        title: String,
        rawScript: String,
        caretIndex: Int,
        voiceId: String? = null,
        voiceName: String? = null,
    ): SplitShotOutcome? {
        if (!ShotSplitMergeHelper.canSplitAtCaret(rawScript, caretIndex)) return null
        val created = createScene(
            title = title,
            rawScript = rawScript,
            voiceId = voiceId,
            voiceName = voiceName,
        )
        return splitShotAtCaret(
            sceneId = created.id,
            titleOverride = title.trim().ifBlank { created.title },
            rawScriptOverride = rawScript,
            caretIndex = caretIndex,
        )
    }

    /**
     * Merges the shot identified by [sceneId] back into the immediately preceding shot in its
     * scene group.
     * - Recorded takes on the preceding shot are preserved; takes on the removed shot are deleted.
     * - If only 1 shot remains in the group, cleanly converts it back to a standalone scene.
     */
    suspend fun mergeShotWithPrevious(
        sceneId: String,
        currentRawScriptOverride: String? = null,
    ): MergeShotOutcome? {
        var outcome: MergeShotOutcome? = null
        val filesToDelete = mutableListOf<File>()
        mutateAndPersist { current ->
            val targetIdx = current.indexOfFirst { it.id == sceneId }
            if (targetIdx < 0) return@mutateAndPersist current

            val group = ScriptReaderFormatter.contiguousGroupAt(current, targetIdx)
            val indexInGroup = group.indexOfFirst { it.id == sceneId }
            if (indexInGroup <= 0) return@mutateAndPersist current

            val groupStartIdx = current.indexOfFirst { it.id == group.first().id }
            val previousShot = group[indexInGroup - 1]
            val currentShot = group[indexInGroup]
            val baseSceneTitle = ShotSplitMergeHelper.cleanBaseSceneTitle(previousShot)
            val remainingTotal = group.size - 1

            val mergedDisplayTitle = if (remainingTotal == 1) {
                baseSceneTitle
            } else {
                ShotSplitMergeHelper.formatShotDisplayTitle(
                    baseSceneTitle = baseSceneTitle,
                    shotNumber = indexInGroup,
                    customSuffix = ShotSplitMergeHelper.extractCustomShotSuffix(previousShot.title),
                )
            }

            val mergedRaw = ShotSplitMergeHelper.mergeRawScripts(
                previousRawScript = previousShot.rawScript,
                currentRawScript = currentRawScriptOverride ?: currentShot.rawScript,
                mergedTitle = mergedDisplayTitle,
            )
            val parsedMerged = ScriptMarkupParser.parse(mergedRaw, transitionCatalog)
            val groupVoiceId = previousShot.voiceId ?: currentShot.voiceId ?: parsedMerged.voiceId
            val groupVoiceName = previousShot.voiceName ?: currentShot.voiceName

            val updatedMergedShot = previousShot.copy(
                title = mergedDisplayTitle,
                rawScript = mergedRaw,
                spokenScript = parsedMerged.spokenScript,
                topic = parsedMerged.topic ?: previousShot.topic,
                targetFileName = parsedMerged.targetFileName,
                initialCameraFront = parsedMerged.initialCameraFront ?: previousShot.initialCameraFront,
                initialZoomRatio = parsedMerged.initialZoomRatio,
                targetWpmOverride = parsedMerged.targetWpmOverride ?: previousShot.targetWpmOverride,
                startHoldSeconds = parsedMerged.startHoldSeconds,
                endHoldSeconds = parsedMerged.endHoldSeconds,
                preserveSilence = parsedMerged.preserveSilence,
                startDirections = parsedMerged.startDirections,
                endDirections = parsedMerged.endDirections,
                cueMarkers = parsedMerged.cueMarkers,
                timelineActions = parsedMerged.timelineActions,
                parentSceneTitle = if (remainingTotal == 1) null else baseSceneTitle,
                shotId = if (remainingTotal == 1) null else indexInGroup.toString(),
                shotNumber = if (remainingTotal == 1) null else indexInGroup,
                totalShotsInScene = if (remainingTotal == 1) null else remainingTotal,
                voiceId = groupVoiceId,
                voiceName = groupVoiceName,
            )

            currentShot.takes.forEach { take ->
                filesToDelete.add(File(take.filePath))
            }

            val rebuiltGroup = buildList {
                var nextNum = 1
                group.forEachIndexed { idx, existingShot ->
                    when (idx) {
                        indexInGroup - 1 -> {
                            add(updatedMergedShot)
                            nextNum++
                        }
                        indexInGroup -> Unit // removed (merged into previous)
                        else -> {
                            val num = nextNum++
                            add(
                                renumberShotInGroup(
                                    shot = existingShot,
                                    baseSceneTitle = baseSceneTitle,
                                    shotNumber = num,
                                    totalShots = remainingTotal,
                                    voiceId = groupVoiceId,
                                    voiceName = groupVoiceName,
                                ),
                            )
                        }
                    }
                }
            }

            outcome = MergeShotOutcome(
                mergedShot = updatedMergedShot,
                removedShotId = currentShot.id,
                remainingShotsInScene = remainingTotal,
            )

            val updatedList = current.toMutableList()
            repeat(group.size) {
                updatedList.removeAt(groupStartIdx)
            }
            updatedList.addAll(groupStartIdx, rebuiltGroup)
            updatedList.mapIndexed { order, s -> s.copy(sortOrder = order) }
        }

        if (filesToDelete.isNotEmpty()) {
            withContext(ioDispatcher) {
                filesToDelete.forEach { file -> runCatching { file.delete() } }
            }
        }
        return outcome
    }

    private fun renumberShotInGroup(
        shot: Scene,
        baseSceneTitle: String,
        shotNumber: Int,
        totalShots: Int,
        voiceId: String?,
        voiceName: String?,
    ): Scene {
        val customSuffix = ShotSplitMergeHelper.extractCustomShotSuffix(shot.title)
        val newTitle = ShotSplitMergeHelper.formatShotDisplayTitle(
            baseSceneTitle = baseSceneTitle,
            shotNumber = shotNumber,
            customSuffix = customSuffix,
        )
        val updatedRaw = ShotSplitMergeHelper.updateFrontmatterTitleIfPresent(shot.rawScript, newTitle)
        return shot.copy(
            title = newTitle,
            rawScript = updatedRaw,
            parentSceneTitle = baseSceneTitle,
            shotId = shotNumber.toString(),
            shotNumber = shotNumber,
            totalShotsInScene = totalShots,
            voiceId = shot.voiceId ?: voiceId,
            voiceName = shot.voiceName ?: voiceName,
        )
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
