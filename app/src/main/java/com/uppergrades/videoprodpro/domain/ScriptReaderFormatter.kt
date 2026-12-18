package com.uppergrades.videoprodpro.domain

import com.uppergrades.videoprodpro.data.AssembledVideoRecord
import com.uppergrades.videoprodpro.data.Scene
import com.uppergrades.videoprodpro.data.TimelineAction
import com.uppergrades.videoprodpro.data.TimelineActionType

sealed interface ScriptReadSegment {
    data class SpokenText(val text: String) : ScriptReadSegment
    data class InlineCue(
        val label: String,
        val isZoom: Boolean,
        val zoomRatio: Float? = null,
    ) : ScriptReadSegment
}

data class SceneScriptGroup(
    val title: String,
    val topic: String?,
    val shots: List<Scene>,
    val focusedShotIndex: Int? = null,
) {
    val totalWords: Int
        get() = shots.sumOf { it.wordCount }

    val filmedShotCount: Int
        get() = shots.count { it.takes.isNotEmpty() }

    val nextFilmShot: Scene?
        get() = shots.firstOrNull { it.takes.isEmpty() } ?: shots.firstOrNull()

    val latestAssembledVideo: AssembledVideoRecord?
        get() = shots.mapNotNull { it.assembledVideo }.maxByOrNull { it.createdAtEpochMs }

    val hasNewerTakesThanAssembly: Boolean
        get() {
            val assembledAt = latestAssembledVideo?.createdAtEpochMs ?: return false
            return shots.any { shot ->
                shot.takes.any { take -> take.createdAtEpochMs > assembledAt }
            }
        }
}

sealed interface SceneListEntry {
    val stableKey: String

    data class MultiShotScene(
        override val stableKey: String,
        val title: String,
        val topic: String?,
        val firstShotId: String,
        val shots: List<Scene>,
    ) : SceneListEntry {
        val filmedCount: Int get() = shots.count { it.takes.isNotEmpty() }
        val totalWords: Int get() = shots.sumOf { it.wordCount }
        val totalTakes: Int get() = shots.sumOf { it.takes.size }
        val latestAssembledVideo: AssembledVideoRecord?
            get() = shots.mapNotNull { it.assembledVideo }.maxByOrNull { it.createdAtEpochMs }
        val hasNewerTakesThanAssembly: Boolean
            get() {
                val assembledAt = latestAssembledVideo?.createdAtEpochMs ?: return false
                return shots.any { shot ->
                    shot.takes.any { take -> take.createdAtEpochMs > assembledAt }
                }
            }
    }

    data class SingleScene(
        val scene: Scene,
        val flatIndex: Int,
    ) : SceneListEntry {
        override val stableKey: String get() = scene.id
    }
}

object ScriptReaderFormatter {

    private val wordRegex = Regex("\\S+")
    private val leadingShotPrefixRegex = Regex(
        "^Shot\\s+[A-Za-z0-9_.-]+(?:\\s*[:\\-–—·|]\\s*|\\s*$)",
        RegexOption.IGNORE_CASE,
    )
    private val leadingSeparatorRegex = Regex("^[\\s·:\\-–—|]+")

    /**
     * Strips redundant parent scene title and generic "Shot N" prefixes so multi-shot cards
     * only show a distinct shot subtitle when one actually exists (returning null otherwise).
     */
    fun distinctShotLabel(
        sceneTitle: String,
        parentSceneTitle: String?,
    ): String? {
        var candidate = sceneTitle.trim()
        if (candidate.isEmpty()) return null

        val parent = parentSceneTitle?.trim().orEmpty()
        if (parent.isNotEmpty()) {
            if (candidate.equals(parent, ignoreCase = true)) return null
            if (candidate.startsWith(parent, ignoreCase = true)) {
                val afterParent = candidate.substring(parent.length)
                if (afterParent.isEmpty() || leadingSeparatorRegex.containsMatchIn(afterParent)) {
                    candidate = leadingSeparatorRegex.replaceFirst(afterParent, "").trim()
                }
            }
        }

        candidate = leadingShotPrefixRegex.replaceFirst(candidate, "").trim()
        return candidate.ifEmpty { null }
    }

    /**
     * Collapses multi-shot scenes into a single top-level [SceneListEntry.MultiShotScene] entry
     * while keeping standalone scenes as [SceneListEntry.SingleScene] entries.
     */
    fun buildTopLevelEntries(scenes: List<Scene>): List<SceneListEntry> {
        if (scenes.isEmpty()) return emptyList()
        val entries = mutableListOf<SceneListEntry>()
        var index = 0
        while (index < scenes.size) {
            val current = scenes[index]
            if (!current.parentSceneTitle.isNullOrBlank()) {
                val group = contiguousGroupAt(scenes, index)
                if (group.size > 1) {
                    entries.add(
                        SceneListEntry.MultiShotScene(
                            stableKey = "group_${group.first().id}",
                            title = current.parentSceneTitle,
                            topic = group.firstNotNullOfOrNull { it.topic },
                            firstShotId = group.first().id,
                            shots = group,
                        ),
                    )
                    index += group.size
                    continue
                }
            }
            entries.add(SceneListEntry.SingleScene(scene = current, flatIndex = index))
            index++
        }
        return entries
    }

    /**
     * Returns true if [scenes] at [index] begins a new multi-shot scene group header.
     * Handles both separated groups and back-to-back re-imports (e.g. Shot 20 followed by Shot 1).
     */
    fun isGroupHeaderAt(scenes: List<Scene>, index: Int): Boolean {
        val current = scenes.getOrNull(index) ?: return false
        val parentTitle = current.parentSceneTitle
        if (parentTitle.isNullOrBlank()) return false
        val prev = scenes.getOrNull(index - 1) ?: return true
        if (prev.parentSceneTitle != parentTitle) return true
        val prevShot = prev.shotNumber
        val currShot = current.shotNumber
        return prevShot != null && currShot != null && currShot <= prevShot
    }

    /**
     * Returns the contiguous multi-shot scene group containing [anchorIndex].
     * Stops at boundaries where `parentSceneTitle` changes or a new back-to-back import starts.
     */
    fun contiguousGroupAt(scenes: List<Scene>, anchorIndex: Int): List<Scene> {
        val anchor = scenes.getOrNull(anchorIndex) ?: return emptyList()
        val parentTitle = anchor.parentSceneTitle
        if (parentTitle.isNullOrBlank()) return listOf(anchor)

        var start = anchorIndex
        while (start > 0 && !isGroupHeaderAt(scenes, start)) {
            start--
        }

        var end = anchorIndex
        while (end + 1 < scenes.size) {
            val next = scenes[end + 1]
            if (next.parentSceneTitle != parentTitle || isGroupHeaderAt(scenes, end + 1)) {
                break
            }
            end++
        }

        return scenes.subList(start, end + 1)
    }

    /**
     * Returns the immediately preceding shot in the same multi-shot scene group as [sceneId],
     * or null if [sceneId] is a standalone scene or the first shot in its group.
     */
    fun previousShotInGroup(scenes: List<Scene>, sceneId: String?): Scene? {
        if (sceneId.isNullOrBlank()) return null
        val index = scenes.indexOfFirst { it.id == sceneId }
        if (index <= 0) return null
        val group = contiguousGroupAt(scenes, index)
        val indexInGroup = group.indexOfFirst { it.id == sceneId }
        return if (indexInGroup > 0) group[indexInGroup - 1] else null
    }

    /**
     * Resolves which shots belong together in the shot-by-shot script reader.
     * - When [focusSceneId] is null, returns all scenes in order.
     * - When the focused scene belongs to a multi-shot group (`parentSceneTitle != null`),
     *   returns only the contiguous shots in that group and records [SceneScriptGroup.focusedShotIndex].
     * - Otherwise returns just the single standalone scene.
     */
    fun resolveSceneGroup(
        allScenes: List<Scene>,
        focusSceneId: String?,
    ): SceneScriptGroup {
        if (allScenes.isEmpty()) {
            return SceneScriptGroup(
                title = "Script",
                topic = null,
                shots = emptyList(),
                focusedShotIndex = null,
            )
        }
        if (focusSceneId == null) {
            val sharedParent = allScenes.mapNotNull { it.parentSceneTitle }.distinct()
            val groupTitle = if (sharedParent.size == 1 && allScenes.all { it.parentSceneTitle == sharedParent.first() }) {
                sharedParent.first()
            } else {
                "Full Script (${allScenes.size} ${if (allScenes.size == 1) "Scene" else "Scenes"})"
            }
            return SceneScriptGroup(
                title = groupTitle,
                topic = allScenes.firstNotNullOfOrNull { it.topic },
                shots = allScenes,
                focusedShotIndex = null,
            )
        }

        val focusedGlobalIndex = allScenes.indexOfFirst { it.id == focusSceneId }
        if (focusedGlobalIndex < 0) {
            return SceneScriptGroup(
                title = "Script",
                topic = null,
                shots = emptyList(),
                focusedShotIndex = null,
            )
        }

        val focused = allScenes[focusedGlobalIndex]
        val parentTitle = focused.parentSceneTitle
        if (!parentTitle.isNullOrBlank()) {
            val groupShots = contiguousGroupAt(allScenes, focusedGlobalIndex)
            val focusedIndexInGroup = groupShots.indexOfFirst { it.id == focusSceneId }
                .takeIf { it >= 0 }
            return SceneScriptGroup(
                title = parentTitle,
                topic = focused.topic ?: groupShots.firstNotNullOfOrNull { it.topic },
                shots = groupShots,
                focusedShotIndex = focusedIndexInGroup,
            )
        }

        return SceneScriptGroup(
            title = focused.title,
            topic = focused.topic,
            shots = listOf(focused),
            focusedShotIndex = 0,
        )
    }

    /**
     * Interleaves inline [TimelineAction] cues directly into [spokenScript] at each action's
     * [TimelineAction.wordIndex] while preserving paragraph spacing and punctuation.
     */
    fun buildInlineSegments(
        spokenScript: String,
        timelineActions: List<TimelineAction>,
    ): List<ScriptReadSegment> {
        val inlineActions = timelineActions.filter { !it.endOfClip && it.label.isNotBlank() }
        val trimmedSpoken = spokenScript.trim()
        if (trimmedSpoken.isEmpty()) {
            return inlineActions.map { action ->
                ScriptReadSegment.InlineCue(
                    label = action.label,
                    isZoom = action.type == TimelineActionType.ZOOM || action.zoomRatio != null,
                    zoomRatio = action.zoomRatio,
                )
            }
        }
        if (inlineActions.isEmpty()) {
            return listOf(ScriptReadSegment.SpokenText(trimmedSpoken))
        }

        val wordMatches = wordRegex.findAll(spokenScript).toList()
        val actionsByWordIndex = inlineActions.groupBy { action ->
            action.wordIndex.coerceIn(0, wordMatches.size)
        }

        val segments = mutableListOf<ScriptReadSegment>()
        var lastCharOffset = 0

        for (insertWordIndex in actionsByWordIndex.keys.sorted()) {
            val cutCharOffset = if (insertWordIndex < wordMatches.size) {
                wordMatches[insertWordIndex].range.first
            } else {
                spokenScript.length
            }
            if (cutCharOffset > lastCharOffset) {
                val slice = spokenScript.substring(lastCharOffset, cutCharOffset).trim()
                if (slice.isNotEmpty()) {
                    segments.add(ScriptReadSegment.SpokenText(slice))
                }
            }
            actionsByWordIndex[insertWordIndex].orEmpty().forEach { action ->
                segments.add(
                    ScriptReadSegment.InlineCue(
                        label = action.label,
                        isZoom = action.type == TimelineActionType.ZOOM || action.zoomRatio != null,
                        zoomRatio = action.zoomRatio,
                    ),
                )
            }
            lastCharOffset = cutCharOffset
        }

        if (lastCharOffset < spokenScript.length) {
            val trailing = spokenScript.substring(lastCharOffset).trim()
            if (trailing.isNotEmpty()) {
                segments.add(ScriptReadSegment.SpokenText(trailing))
            }
        }

        return segments
    }
}
