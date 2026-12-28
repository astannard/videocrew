package com.uppergrades.videoprodpro.wear.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.uppergrades.videoprodpro.shared.WearCommand
import com.uppergrades.videoprodpro.shared.WearCommandResult
import com.uppergrades.videoprodpro.shared.WearRecordingPhase
import com.uppergrades.videoprodpro.shared.WearSceneSummary
import com.uppergrades.videoprodpro.shared.WearTeleprompterState
import com.uppergrades.videoprodpro.wear.data.PlayServicesWearRemoteGateway
import com.uppergrades.videoprodpro.wear.data.WearRemoteGateway
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Lightweight persistence for the creator's last active shot on the watch so the Home
 * "Continue Shoot" hero action immediately jumps back to where they left off.
 */
interface WatchResumeStore {
    fun getLastSceneId(): String?
    fun setLastSceneId(sceneId: String)
}

class InMemoryWatchResumeStore(
    private var lastId: String? = null,
) : WatchResumeStore {
    override fun getLastSceneId(): String? = lastId
    override fun setLastSceneId(sceneId: String) {
        lastId = sceneId
    }
}

class SharedPreferencesWatchResumeStore(context: Context) : WatchResumeStore {
    private val prefs = context.applicationContext.getSharedPreferences(
        "videocrew_wear_resume",
        Context.MODE_PRIVATE,
    )

    override fun getLastSceneId(): String? = prefs.getString(KEY_LAST_SCENE_ID, null)

    override fun setLastSceneId(sceneId: String) {
        prefs.edit().putString(KEY_LAST_SCENE_ID, sceneId).apply()
    }

    companion object {
        private const val KEY_LAST_SCENE_ID = "last_scene_id"
    }
}

data class WearSceneGroup(
    val groupTitle: String?,
    val shots: List<WearSceneSummary>,
) {
    val completedCount: Int
        get() = shots.count { it.takeCount > 0 }
}

/** Why the last tap on the watch did nothing. */
enum class WatchWarning(val text: String, val canOpenPhone: Boolean = false) {
    UNREACHABLE("Phone not reachable. Check it's nearby with Bluetooth on."),
    PHONE_APP_CLOSED("VideoCrew isn't open on your phone.", canOpenPhone = true),
    NO_REPLY("No answer from your phone. Check VideoCrew is open.", canOpenPhone = true),
    DIFFERENT_SHOT("Your phone is on this shot now. Check it, then try again."),
    CAMERA_OPENING("Your phone is opening the camera. Try again in a moment."),
    PHONE_BUSY("Your phone can't do that right now."),
    TAKE_KEPT("Couldn't delete the take. It's still on your phone."),
}

/** A take that will be deleted unless Undo is tapped. */
data class PendingDiscard(val sceneId: String, val takeId: String)

data class WearUiState(
    val isPhoneConnected: Boolean = false,
    val scenes: List<WearSceneSummary> = emptyList(),
    val selectedSceneId: String? = null,
    val lastResumeSceneId: String? = null,
    val teleprompterState: WearTeleprompterState = WearTeleprompterState(),
    val showTakeCompleted: Boolean = false,
    val lastHandledTakeId: String? = null,
    val warning: WatchWarning? = null,
    val pendingDiscard: PendingDiscard? = null,
) {
    val activeSceneId: String?
        get() = selectedSceneId
            ?: teleprompterState.activeSceneId?.takeIf { id -> scenes.any { it.id == id } }
            ?: lastResumeSceneId?.takeIf { id -> scenes.any { it.id == id } }
            ?: scenes.firstOrNull { it.takeCount == 0 }?.id
            ?: scenes.firstOrNull()?.id

    val activeScene: WearSceneSummary?
        get() = scenes.find { it.id == activeSceneId }

    val activeSceneIndex: Int
        get() = scenes.indexOfFirst { it.id == activeSceneId }

    /**
     * Primary "Continue Shoot" target on Watch Home:
     * 1. Explicit selected/paused shot on the watch
     * 2. Active shot synced from the phone
     * 3. Last persisted shot from previous session
     * 4. First unrecorded shot, or first shot overall
     */
    val resumeScene: WearSceneSummary?
        get() = activeScene

    /**
     * Groups contiguous shots sharing the same [WearSceneSummary.parentSceneTitle] so Watch Home
     * can display clean scene headers while scrolling down to pick any shot.
     */
    val sceneGroups: List<WearSceneGroup>
        get() {
            if (scenes.isEmpty()) return emptyList()
            val groups = mutableListOf<WearSceneGroup>()
            for (shot in scenes) {
                val title = shot.parentSceneTitle?.trim()?.takeIf { it.isNotBlank() }
                val last = groups.lastOrNull()
                if (last != null && title != null && last.groupTitle == title) {
                    groups[groups.lastIndex] = last.copy(shots = last.shots + shot)
                } else {
                    groups.add(WearSceneGroup(groupTitle = title, shots = listOf(shot)))
                }
            }
            return groups
        }

    /**
     * Shots belonging to the active shot's scene (or all shots in a flat standalone list when
     * no [WearSceneSummary.parentSceneTitle] is set).
     */
    val currentSceneShots: List<WearSceneSummary>
        get() {
            val active = activeScene ?: return emptyList()
            val groupTitle = active.parentSceneTitle?.trim()?.takeIf { it.isNotBlank() }
            return if (groupTitle != null) {
                scenes.filter { it.parentSceneTitle?.trim() == groupTitle }
            } else {
                scenes
            }
        }

    val activeSceneGroupTitle: String?
        get() = activeScene?.parentSceneTitle?.trim()?.takeIf { it.isNotBlank() }

    /** 1-based `(shotNumber, totalShotsInScene)` for the active shot. */
    val shotPositionInScene: Pair<Int, Int>
        get() {
            val active = activeScene ?: return 0 to 0
            val group = currentSceneShots
            val idx = group.indexOfFirst { it.id == active.id }
            val num = active.shotNumber ?: (if (idx >= 0) idx + 1 else 1)
            val total = active.totalShotsInScene?.coerceAtLeast(group.size) ?: group.size.coerceAtLeast(1)
            return num to total
        }

    val completedShotsInCurrentScene: Int
        get() = currentSceneShots.count { it.takeCount > 0 }

    /** Next shot strictly inside the SAME scene; `null` once the final shot of the scene is done. */
    val nextShotInSameScene: WearSceneSummary?
        get() {
            val active = activeScene ?: return null
            val group = currentSceneShots
            val idx = group.indexOfFirst { it.id == active.id }
            return if (idx >= 0 && idx + 1 < group.size) group[idx + 1] else null
        }

    /** First shot of the NEXT scene (if another scene exists after the current one). */
    val nextSceneFirstShot: WearSceneSummary?
        get() {
            val group = currentSceneShots
            val lastInGroup = group.lastOrNull() ?: return null
            val lastGlobalIdx = scenes.indexOfFirst { it.id == lastInGroup.id }
            return if (lastGlobalIdx >= 0 && lastGlobalIdx + 1 < scenes.size) {
                scenes[lastGlobalIdx + 1]
            } else {
                null
            }
        }

    val hasNextShotInScene: Boolean
        get() = nextShotInSameScene != null

    val hasNextScene: Boolean
        get() = activeSceneIndex >= 0 && activeSceneIndex < scenes.lastIndex

    val hasPrevScene: Boolean
        get() = activeSceneIndex > 0

    val nextSceneTitle: String?
        get() = nextShotInSameScene?.title
            ?: if (hasNextScene) scenes[activeSceneIndex + 1].title else null
}

class WearRemoteViewModel(
    private val gateway: WearRemoteGateway,
    private val resumeStore: WatchResumeStore = InMemoryWatchResumeStore(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        WearUiState(lastResumeSceneId = resumeStore.getLastSceneId()),
    )
    val uiState: StateFlow<WearUiState> = _uiState.asStateFlow()

    val previewFrameBytes: StateFlow<ByteArray?> = gateway.previewFrameBytes
    val reviewFrames: StateFlow<List<ByteArray>> = gateway.reviewFrames

    private var discardJob: Job? = null

    /** A shot picked on the watch that the phone hasn't confirmed yet. */
    private var pendingSelection: String? = null

    /** The phone's shot last time it reported, to notice when the phone changes shot. */
    private var lastPhoneSceneId: String? = null

    /** Set by Cancel Take, so only a take cancelled here, now, is ever deleted. */
    private var isAwaitingCancelledTake = false
    private var lastCancelledTakeId: String? = null

    init {
        gateway.start()
        viewModelScope.launch {
            combine(
                gateway.isPhoneConnected,
                gateway.scenes,
                gateway.teleprompterState,
            ) { connected, scenes, remoteState ->
                Triple(connected, scenes, remoteState)
            }.collect { (connected, scenes, remoteState) ->
                val current = _uiState.value
                val phoneSceneId = remoteState.activeSceneId?.takeIf { id -> scenes.any { it.id == id } }
                if (phoneSceneId == pendingSelection) pendingSelection = null
                val phoneChangedShot = phoneSceneId != null && phoneSceneId != lastPhoneSceneId
                if (phoneSceneId != null) lastPhoneSceneId = phoneSceneId
                val followPhone = phoneChangedShot && pendingSelection == null

                val isPhoneRolling = remoteState.isRolling
                val isNewCompletedTake = remoteState.phase == WearRecordingPhase.TAKE_COMPLETED &&
                    !remoteState.lastSavedTakeId.isNullOrBlank() &&
                    remoteState.lastSavedTakeId != current.lastHandledTakeId

                val resolvedSelectedId = when {
                    remoteState.activeSceneId != null &&
                        scenes.any { it.id == remoteState.activeSceneId } &&
                        (current.selectedSceneId == null ||
                            followPhone ||
                            isPhoneRolling ||
                            isNewCompletedTake) -> {
                        remoteState.activeSceneId
                    }
                    current.selectedSceneId != null &&
                        scenes.any { it.id == current.selectedSceneId } -> {
                        current.selectedSceneId
                    }
                    current.lastResumeSceneId != null &&
                        scenes.any { it.id == current.lastResumeSceneId } -> {
                        current.lastResumeSceneId
                    }
                    remoteState.activeSceneId != null &&
                        scenes.any { it.id == remoteState.activeSceneId } -> {
                        remoteState.activeSceneId
                    }
                    else -> scenes.firstOrNull { it.takeCount == 0 }?.id ?: scenes.firstOrNull()?.id
                }

                if (resolvedSelectedId != null && resolvedSelectedId != current.lastResumeSceneId) {
                    resumeStore.setLastSceneId(resolvedSelectedId)
                }

                if (remoteState.phase == WearRecordingPhase.RECORDING ||
                    remoteState.phase == WearRecordingPhase.COUNTDOWN
                ) {
                    gateway.clearReviewFrames()
                }

                val nextShowCompleted = when {
                    isNewCompletedTake -> true
                    remoteState.phase == WearRecordingPhase.COUNTDOWN ||
                        remoteState.phase == WearRecordingPhase.RECORDING -> false
                    remoteState.phase != WearRecordingPhase.TAKE_COMPLETED -> false
                    else -> current.showTakeCompleted
                }

                val nextHandledTakeId = if (isNewCompletedTake) {
                    remoteState.lastSavedTakeId
                } else {
                    current.lastHandledTakeId
                }

                val warning = when (current.warning) {
                    WatchWarning.UNREACHABLE -> current.warning.takeIf { !connected }
                    WatchWarning.PHONE_APP_CLOSED, WatchWarning.NO_REPLY ->
                        current.warning.takeIf {
                            !remoteState.isPhoneAppOpen || current.teleprompterState.isPhoneAppOpen
                        }
                    else -> current.warning
                }

                _uiState.value = current.copy(
                    isPhoneConnected = connected,
                    scenes = scenes,
                    selectedSceneId = resolvedSelectedId,
                    lastResumeSceneId = resolvedSelectedId ?: current.lastResumeSceneId,
                    teleprompterState = remoteState,
                    showTakeCompleted = nextShowCompleted,
                    lastHandledTakeId = nextHandledTakeId,
                    warning = warning,
                )

                deleteCancelledTakeIfAsked(remoteState)
            }
        }
    }

    private fun deleteCancelledTakeIfAsked(remoteState: WearTeleprompterState) {
        if (remoteState.phase == WearRecordingPhase.COUNTDOWN) isAwaitingCancelledTake = false
        val takeId = remoteState.cancelledTakeId ?: return
        val sceneId = remoteState.activeSceneId ?: return
        if (takeId == lastCancelledTakeId) return
        lastCancelledTakeId = takeId
        if (!isAwaitingCancelledTake) return
        isAwaitingCancelledTake = false
        discardWithUndo(sceneId, takeId)
    }

    fun selectScene(sceneId: String) {
        // Already on the phone's shot: there is no change to wait for
        pendingSelection = sceneId.takeIf { it != lastPhoneSceneId }
        resumeStore.setLastSceneId(sceneId)
        gateway.clearReviewFrames()
        _uiState.value = _uiState.value.copy(
            selectedSceneId = sceneId,
            lastResumeSceneId = sceneId,
            showTakeCompleted = false,
            warning = null,
        )
        sendCommand(WearCommand.SelectScene(sceneId))
    }

    fun toggleRecord() {
        sendCommand(WearCommand.RecordToggle)
    }

    /** Stops the take. During recording the phone saves it first, so it can still be undone. */
    fun cancelRecording() {
        isAwaitingCancelledTake =
            _uiState.value.teleprompterState.phase == WearRecordingPhase.RECORDING
        gateway.clearReviewFrames()
        _uiState.update { it.copy(showTakeCompleted = false) }
        sendCommand(WearCommand.CancelRecording)
    }

    /**
     * Returns to Step 1 (Briefing) for the SAME shot and deletes the reviewed take, unless Undo
     * is tapped there first.
     */
    fun retakeDiscard(sceneId: String, takeId: String) {
        gateway.clearReviewFrames()
        _uiState.update { it.copy(showTakeCompleted = false) }
        sendCommand(WearCommand.KeepAndRetake)
        discardWithUndo(sceneId, takeId)
    }

    /**
     * Keeps the just-recorded take as a safety take and returns to Step 1 (Briefing) for the
     * SAME shot so the creator can re-read lines and re-check framing for the next take.
     */
    fun retakeKeep() {
        gateway.clearReviewFrames()
        _uiState.update { it.copy(showTakeCompleted = false) }
        sendCommand(WearCommand.KeepAndRetake)
    }

    /**
     * Advances to the next shot inside the CURRENT scene (returning its id), or returns `null`
     * when the creator has just completed the final shot of the scene.
     */
    fun advanceToNextShotInScene(): String? {
        val nextShot = _uiState.value.nextShotInSameScene ?: return null
        selectScene(nextShot.id)
        return nextShot.id
    }

    /** Jumps to the first shot of the next scene (from the Scene Complete screen). */
    fun startNextScene(): String? {
        val nextFirst = _uiState.value.nextSceneFirstShot ?: return null
        selectScene(nextFirst.id)
        return nextFirst.id
    }

    fun requestReviewReplay() {
        sendCommand(WearCommand.RequestReviewReplay)
    }

    fun endShoot() {
        gateway.clearReviewFrames()
        _uiState.update { it.copy(showTakeCompleted = false) }
        sendCommand(WearCommand.EndShoot)
    }

    fun reshoot() {
        gateway.clearReviewFrames()
        _uiState.update { it.copy(showTakeCompleted = false) }
        sendCommand(WearCommand.Reshoot)
    }

    fun nextScene(): String? {
        val state = _uiState.value
        val nextIndex = state.activeSceneIndex + 1
        if (state.activeSceneIndex < 0 || nextIndex !in state.scenes.indices) return null
        val target = state.scenes[nextIndex]
        resumeStore.setLastSceneId(target.id)
        gateway.clearReviewFrames()
        _uiState.value = state.copy(
            selectedSceneId = target.id,
            lastResumeSceneId = target.id,
            showTakeCompleted = false,
            warning = null,
        )
        sendCommand(WearCommand.NextScene)
        return target.id
    }

    fun prevScene(): String? {
        val state = _uiState.value
        val prevIndex = state.activeSceneIndex - 1
        if (prevIndex !in state.scenes.indices) return null
        val target = state.scenes[prevIndex]
        resumeStore.setLastSceneId(target.id)
        gateway.clearReviewFrames()
        _uiState.value = state.copy(
            selectedSceneId = target.id,
            lastResumeSceneId = target.id,
            showTakeCompleted = false,
            warning = null,
        )
        sendCommand(WearCommand.PrevScene)
        return target.id
    }

    fun dismissCompleted() {
        _uiState.update { it.copy(showTakeCompleted = false) }
    }

    fun requestSync() {
        sendCommand(WearCommand.RequestSync)
    }

    fun startPreview() {
        sendCommand(WearCommand.StartPreview)
    }

    fun stopPreview() {
        sendCommand(WearCommand.StopPreview)
    }

    fun flipCamera() {
        sendCommand(WearCommand.FlipCamera)
    }

    fun phoneCouldNotBeOpened() {
        _uiState.update { it.copy(warning = WatchWarning.UNREACHABLE) }
    }

    fun undoDiscard() {
        discardJob?.cancel()
        discardJob = null
        _uiState.update { it.copy(pendingDiscard = null) }
    }

    /**
     * Deletes the take after [UNDO_MS] unless [undoDiscard] is called. The wait is on the watch, so if
     * the watch app closes or loses the phone, the footage is kept.
     */
    private fun discardWithUndo(sceneId: String, takeId: String) {
        val previous = _uiState.value.pendingDiscard
        discardJob?.cancel()
        if (previous != null && previous.takeId != takeId) {
            sendCommand(WearCommand.DiscardTake(previous.sceneId, previous.takeId))
        }
        val discard = PendingDiscard(sceneId, takeId)
        _uiState.update { it.copy(pendingDiscard = discard) }
        discardJob = viewModelScope.launch {
            delay(UNDO_MS)
            _uiState.update { if (it.pendingDiscard == discard) it.copy(pendingDiscard = null) else it }
            sendCommand(WearCommand.DiscardTake(sceneId, takeId))
        }
    }

    private fun sendCommand(command: WearCommand) {
        val shotOnWatch = _uiState.value.activeSceneId
        viewModelScope.launch {
            val result = gateway.sendCommand(command, shotOnWatch)
            // Sent on the way out of a screen: nobody is waiting for these
            if (command == WearCommand.StopPreview || command == WearCommand.EndShoot) return@launch

            if (command is WearCommand.SelectScene && result != WearCommandResult.DONE &&
                pendingSelection == command.sceneId
            ) {
                pendingSelection = null
            }
            _uiState.update { state ->
                val phoneShot = state.teleprompterState.activeSceneId
                    ?.takeIf { id -> state.scenes.any { it.id == id } }
                val followPhone = result == WearCommandResult.DIFFERENT_SHOT ||
                    (command is WearCommand.SelectScene && result == WearCommandResult.BUSY)
                state.copy(
                    warning = warningFor(command, result),
                    selectedSceneId = if (followPhone) phoneShot ?: state.selectedSceneId else state.selectedSceneId,
                )
            }
        }
    }

    private fun warningFor(command: WearCommand, result: WearCommandResult): WatchWarning? =
        if (command is WearCommand.DiscardTake && result != WearCommandResult.DONE) {
            WatchWarning.TAKE_KEPT
        } else {
            when (result) {
                WearCommandResult.DONE -> null
                WearCommandResult.PHONE_APP_CLOSED -> WatchWarning.PHONE_APP_CLOSED
                WearCommandResult.DIFFERENT_SHOT -> WatchWarning.DIFFERENT_SHOT
                WearCommandResult.CAMERA_OPENING -> WatchWarning.CAMERA_OPENING
                WearCommandResult.BUSY -> WatchWarning.PHONE_BUSY
                WearCommandResult.UNREACHABLE -> WatchWarning.UNREACHABLE
                WearCommandResult.NO_REPLY -> WatchWarning.NO_REPLY
            }
        }

    override fun onCleared() {
        super.onCleared()
        gateway.stop()
    }

    companion object {
        const val UNDO_MS = 6_000L

        fun factory(application: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return WearRemoteViewModel(
                        gateway = PlayServicesWearRemoteGateway(application),
                        resumeStore = SharedPreferencesWatchResumeStore(application),
                    ) as T
                }
            }
    }
}
