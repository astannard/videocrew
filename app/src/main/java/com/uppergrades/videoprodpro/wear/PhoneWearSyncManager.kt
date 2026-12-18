package com.uppergrades.videoprodpro.wear

import android.content.Context
import android.util.Log
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.CapabilityInfo
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.uppergrades.videoprodpro.data.Scene
import com.uppergrades.videoprodpro.domain.TakeFileNameGenerator
import com.uppergrades.videoprodpro.shared.WearCommand
import com.uppergrades.videoprodpro.shared.WearPaths
import com.uppergrades.videoprodpro.shared.WearProtocolCodec
import com.uppergrades.videoprodpro.shared.WearRecordingPhase
import com.uppergrades.videoprodpro.shared.WearSceneSummary
import com.uppergrades.videoprodpro.shared.WearScenesPayload
import com.uppergrades.videoprodpro.shared.WearTeleprompterState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class PhoneWearSyncManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val dataClient by lazy { Wearable.getDataClient(context) }
    private val capabilityClient by lazy { Wearable.getCapabilityClient(context) }
    private val nodeClient by lazy { Wearable.getNodeClient(context) }

    private val _wearCommands = MutableSharedFlow<WearCommand>(extraBufferCapacity = 12)
    val wearCommands: SharedFlow<WearCommand> = _wearCommands.asSharedFlow()

    private val _isWatchConnected = MutableStateFlow(false)
    val isWatchConnected: StateFlow<Boolean> = _isWatchConnected.asStateFlow()

    @Volatile
    private var watchNodeIds: List<String> = emptyList()

    @Volatile
    private var latestScenes: List<Scene> = emptyList()

    @Volatile
    private var latestState: WearTeleprompterState = WearTeleprompterState()

    @Volatile
    private var lastRecordingPushMs: Long = 0L

    @Volatile
    var isPreviewRequestedByWatch: Boolean = false
        private set

    private val capabilityListener = CapabilityClient.OnCapabilityChangedListener { info ->
        updateWatchConnection(info)
    }

    fun start() {
        runCatching {
            capabilityClient.addListener(capabilityListener, WearPaths.CAPABILITY_WATCH_REMOTE)
        }
        scope.launch {
            refreshWatchConnection()
        }
    }

    fun onIncomingCommand(command: WearCommand) {
        when (command) {
            WearCommand.RequestSync -> {
                pushFullSyncNow()
                return
            }
            WearCommand.StartPreview -> isPreviewRequestedByWatch = true
            WearCommand.StopPreview,
            WearCommand.EndShoot,
            WearCommand.CancelRecording,
            WearCommand.DiscardLastTake,
            WearCommand.KeepAndRetake,
            -> isPreviewRequestedByWatch = false
            else -> Unit
        }
        _wearCommands.tryEmit(command)
    }

    fun clearPreviewRequest() {
        isPreviewRequestedByWatch = false
    }

    fun syncScenes(scenes: List<Scene>) {
        latestScenes = scenes
        scope.launch {
            pushScenesInternal(scenes)
        }
    }

    fun syncState(state: WearTeleprompterState, forceImmediate: Boolean = false) {
        val now = System.currentTimeMillis()
        val phaseChanged = state.phase != latestState.phase ||
            state.activeSceneId != latestState.activeSceneId ||
            state.countdownRemaining != latestState.countdownRemaining ||
            state.lastSavedTakeId != latestState.lastSavedTakeId ||
            state.isFrontCamera != latestState.isFrontCamera ||
            state.isPreviewStreaming != latestState.isPreviewStreaming ||
            state.isReviewStreaming != latestState.isReviewStreaming

        val stamped = state.copy(updatedAtEpochMs = now)
        latestState = stamped

        if (!forceImmediate && !phaseChanged && state.phase == WearRecordingPhase.RECORDING) {
            if (now - lastRecordingPushMs < 950L) return
        }
        if (state.phase == WearRecordingPhase.RECORDING) {
            lastRecordingPushMs = now
        }

        scope.launch {
            pushStateInternal(stamped)
        }
    }

    fun currentActiveSceneId(): String? = latestState.activeSceneId

    suspend fun resolveWatchNodeId(): String? {
        watchNodeIds.firstOrNull()?.let { return it }
        refreshWatchConnection()
        watchNodeIds.firstOrNull()?.let { return it }
        val connected = runCatching { nodeClient.connectedNodes.await() }.getOrDefault(emptyList())
        val fallback = connected.sortedByDescending { it.isNearby }.map { it.id }
        if (fallback.isNotEmpty()) {
            watchNodeIds = fallback
            _isWatchConnected.value = true
        }
        return fallback.firstOrNull()
    }

    fun pushFullSyncNow() {
        scope.launch {
            refreshWatchConnection()
            pushScenesInternal(latestScenes)
            pushStateInternal(latestState.copy(updatedAtEpochMs = System.currentTimeMillis()))
        }
    }

    private suspend fun refreshWatchConnection() {
        runCatching {
            val info = capabilityClient.getCapability(
                WearPaths.CAPABILITY_WATCH_REMOTE,
                CapabilityClient.FILTER_REACHABLE,
            ).await()
            updateWatchConnection(info)
        }
    }

    private fun updateWatchConnection(info: CapabilityInfo) {
        val sorted = info.nodes.sortedByDescending { it.isNearby }.map { it.id }
        watchNodeIds = sorted
        _isWatchConnected.value = sorted.isNotEmpty()
    }

    private suspend fun pushScenesInternal(scenes: List<Scene>) {
        val summaries = scenes.map { scene ->
            WearSceneSummary(
                id = scene.id,
                title = scene.title,
                spokenScript = scene.spokenScript,
                startDirections = scene.startDirections,
                endDirections = scene.endDirections,
                takeCount = scene.takes.size,
                nextTakeNumber = TakeFileNameGenerator.nextTakeNumber(scene.takes),
                parentSceneTitle = scene.parentSceneTitle,
                shotNumber = scene.shotNumber,
                totalShotsInScene = scene.totalShotsInScene,
            )
        }
        val payload = WearScenesPayload(
            scenes = summaries,
            updatedAtEpochMs = System.currentTimeMillis(),
        )
        val encoded = WearProtocolCodec.encodeScenes(payload)
        runCatching {
            val request = PutDataMapRequest.create(WearPaths.DATA_SCENES).apply {
                dataMap.putString(WearPaths.KEY_JSON, encoded)
                dataMap.putLong(WearPaths.KEY_TIMESTAMP, payload.updatedAtEpochMs)
            }.asPutDataRequest().setUrgent()
            dataClient.putDataItem(request).await()
        }.onFailure { err ->
            Log.w(TAG, "Failed to sync scenes to Wear OS: ${err.localizedMessage}")
        }
    }

    private suspend fun pushStateInternal(state: WearTeleprompterState) {
        val encoded = WearProtocolCodec.encodeState(state)
        runCatching {
            val request = PutDataMapRequest.create(WearPaths.DATA_STATE).apply {
                dataMap.putString(WearPaths.KEY_JSON, encoded)
                dataMap.putLong(WearPaths.KEY_TIMESTAMP, state.updatedAtEpochMs)
            }.asPutDataRequest().setUrgent()
            dataClient.putDataItem(request).await()
        }.onFailure { err ->
            Log.w(TAG, "Failed to sync teleprompter state to Wear OS: ${err.localizedMessage}")
        }
    }

    companion object {
        private const val TAG = "PhoneWearSync"
    }
}
