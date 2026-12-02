package com.uppergrades.videoprodpro.wear.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.uppergrades.videoprodpro.shared.WearCommand
import com.uppergrades.videoprodpro.shared.WearRecordingPhase
import com.uppergrades.videoprodpro.shared.WearSceneSummary
import com.uppergrades.videoprodpro.shared.WearTeleprompterState
import com.uppergrades.videoprodpro.wear.data.PlayServicesWearRemoteGateway
import com.uppergrades.videoprodpro.wear.data.WearRemoteGateway
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

data class WearUiState(
    val isPhoneConnected: Boolean = false,
    val scenes: List<WearSceneSummary> = emptyList(),
    val selectedSceneId: String? = null,
    val teleprompterState: WearTeleprompterState = WearTeleprompterState(),
    val showTakeCompleted: Boolean = false,
    val lastHandledTakeId: String? = null,
    val connectionWarning: String? = null,
) {
    val activeSceneId: String?
        get() = selectedSceneId ?: teleprompterState.activeSceneId ?: scenes.firstOrNull()?.id

    val activeScene: WearSceneSummary?
        get() = scenes.find { it.id == activeSceneId }

    val activeSceneIndex: Int
        get() = scenes.indexOfFirst { it.id == activeSceneId }

    val hasNextScene: Boolean
        get() = activeSceneIndex >= 0 && activeSceneIndex < scenes.lastIndex

    val hasPrevScene: Boolean
        get() = activeSceneIndex > 0

    val nextSceneTitle: String?
        get() = if (hasNextScene) scenes[activeSceneIndex + 1].title else null
}

class WearRemoteViewModel(
    private val gateway: WearRemoteGateway,
) : ViewModel() {

    private val _uiState = MutableStateFlow(WearUiState())
    val uiState: StateFlow<WearUiState> = _uiState.asStateFlow()

    val previewFrameBytes: StateFlow<ByteArray?> = gateway.previewFrameBytes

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
                val resolvedSelectedId = when {
                    remoteState.activeSceneId != null &&
                        scenes.any { it.id == remoteState.activeSceneId } &&
                        (current.selectedSceneId == null ||
                            remoteState.phase != WearRecordingPhase.IDLE) -> {
                        remoteState.activeSceneId
                    }
                    current.selectedSceneId != null &&
                        scenes.any { it.id == current.selectedSceneId } -> {
                        current.selectedSceneId
                    }
                    remoteState.activeSceneId != null &&
                        scenes.any { it.id == remoteState.activeSceneId } -> {
                        remoteState.activeSceneId
                    }
                    else -> scenes.firstOrNull()?.id
                }

                val isNewCompletedTake = remoteState.phase == WearRecordingPhase.TAKE_COMPLETED &&
                    !remoteState.lastSavedTakeId.isNullOrBlank() &&
                    remoteState.lastSavedTakeId != current.lastHandledTakeId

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

                _uiState.value = current.copy(
                    isPhoneConnected = connected,
                    scenes = scenes,
                    selectedSceneId = resolvedSelectedId,
                    teleprompterState = remoteState,
                    showTakeCompleted = nextShowCompleted,
                    lastHandledTakeId = nextHandledTakeId,
                    connectionWarning = if (connected) null else current.connectionWarning,
                )
            }
        }
    }

    fun selectScene(sceneId: String) {
        _uiState.value = _uiState.value.copy(
            selectedSceneId = sceneId,
            showTakeCompleted = false,
            connectionWarning = null,
        )
        sendCommand(WearCommand.SelectScene(sceneId))
    }

    fun toggleRecord() {
        sendCommand(WearCommand.RecordToggle)
    }

    fun reshoot() {
        _uiState.value = _uiState.value.copy(showTakeCompleted = false)
        sendCommand(WearCommand.Reshoot)
    }

    fun discardAndReshoot() {
        _uiState.value = _uiState.value.copy(showTakeCompleted = false)
        sendCommand(WearCommand.DiscardAndReshoot)
    }

    fun nextScene(): String? {
        val state = _uiState.value
        val nextIndex = state.activeSceneIndex + 1
        if (state.activeSceneIndex < 0 || nextIndex !in state.scenes.indices) return null
        val target = state.scenes[nextIndex]
        _uiState.value = state.copy(
            selectedSceneId = target.id,
            showTakeCompleted = false,
            connectionWarning = null,
        )
        sendCommand(WearCommand.NextScene)
        return target.id
    }

    fun prevScene(): String? {
        val state = _uiState.value
        val prevIndex = state.activeSceneIndex - 1
        if (prevIndex !in state.scenes.indices) return null
        val target = state.scenes[prevIndex]
        _uiState.value = state.copy(
            selectedSceneId = target.id,
            showTakeCompleted = false,
            connectionWarning = null,
        )
        sendCommand(WearCommand.PrevScene)
        return target.id
    }

    fun dismissCompleted() {
        _uiState.value = _uiState.value.copy(showTakeCompleted = false)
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

    private fun sendCommand(command: WearCommand) {
        viewModelScope.launch {
            val sent = gateway.sendCommand(command)
            if (!sent) {
                _uiState.value = _uiState.value.copy(
                    connectionWarning = "Phone not reachable. Open VideoProdPro on your phone.",
                )
            } else {
                _uiState.value = _uiState.value.copy(connectionWarning = null)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        gateway.stop()
    }

    companion object {
        fun factory(application: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return WearRemoteViewModel(PlayServicesWearRemoteGateway(application)) as T
                }
            }
    }
}
