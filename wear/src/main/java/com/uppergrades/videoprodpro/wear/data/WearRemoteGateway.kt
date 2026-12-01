package com.uppergrades.videoprodpro.wear.data

import android.content.Context
import android.util.Log
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.CapabilityInfo
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataItem
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import com.uppergrades.videoprodpro.shared.WearCommand
import com.uppergrades.videoprodpro.shared.WearPaths
import com.uppergrades.videoprodpro.shared.WearProtocolCodec
import com.uppergrades.videoprodpro.shared.WearSceneSummary
import com.uppergrades.videoprodpro.shared.WearTeleprompterState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

interface WearRemoteGateway {
    val isPhoneConnected: StateFlow<Boolean>
    val scenes: StateFlow<List<WearSceneSummary>>
    val teleprompterState: StateFlow<WearTeleprompterState>

    fun start()
    fun stop()
    suspend fun sendCommand(command: WearCommand): Boolean
}

class PlayServicesWearRemoteGateway(context: Context) : WearRemoteGateway {

    private val appContext = context.applicationContext
    private val dataClient by lazy { Wearable.getDataClient(appContext) }
    private val messageClient by lazy { Wearable.getMessageClient(appContext) }
    private val capabilityClient by lazy { Wearable.getCapabilityClient(appContext) }
    private val nodeClient by lazy { Wearable.getNodeClient(appContext) }

    private var scope: CoroutineScope? = null

    private val _isPhoneConnected = MutableStateFlow(false)
    override val isPhoneConnected: StateFlow<Boolean> = _isPhoneConnected.asStateFlow()

    private val _scenes = MutableStateFlow<List<WearSceneSummary>>(emptyList())
    override val scenes: StateFlow<List<WearSceneSummary>> = _scenes.asStateFlow()

    private val _teleprompterState = MutableStateFlow(WearTeleprompterState())
    override val teleprompterState: StateFlow<WearTeleprompterState> = _teleprompterState.asStateFlow()

    @Volatile
    private var phoneNodeIds: List<String> = emptyList()

    private val dataListener = DataClient.OnDataChangedListener { events ->
        events.forEach { event ->
            if (event.type == DataEvent.TYPE_CHANGED) {
                parseDataItem(event.dataItem)
            }
        }
    }

    private val capabilityListener = CapabilityClient.OnCapabilityChangedListener { info ->
        updatePhoneNodes(info)
    }

    override fun start() {
        if (scope != null) return
        val newScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope = newScope

        runCatching {
            dataClient.addListener(dataListener)
            capabilityClient.addListener(capabilityListener, WearPaths.CAPABILITY_PHONE_HOST)
        }

        newScope.launch {
            loadInitialDataItems()
            refreshPhoneNodes()
            sendCommand(WearCommand.RequestSync)
        }
    }

    override fun stop() {
        runCatching {
            dataClient.removeListener(dataListener)
            capabilityClient.removeListener(capabilityListener, WearPaths.CAPABILITY_PHONE_HOST)
        }
        scope?.cancel()
        scope = null
    }

    override suspend fun sendCommand(command: WearCommand): Boolean {
        val (path, payload) = when (command) {
            is WearCommand.SelectScene -> WearPaths.CMD_SELECT_SCENE to command.sceneId.encodeToByteArray()
            WearCommand.RecordToggle -> WearPaths.CMD_RECORD_TOGGLE to ByteArray(0)
            WearCommand.Reshoot -> WearPaths.CMD_RESHOOT to ByteArray(0)
            WearCommand.DiscardAndReshoot -> WearPaths.CMD_DISCARD_AND_RESHOOT to ByteArray(0)
            WearCommand.NextScene -> WearPaths.CMD_NEXT_SCENE to ByteArray(0)
            WearCommand.PrevScene -> WearPaths.CMD_PREV_SCENE to ByteArray(0)
            WearCommand.RequestSync -> WearPaths.CMD_REQUEST_SYNC to ByteArray(0)
        }

        var targets = phoneNodeIds
        if (targets.isEmpty()) {
            refreshPhoneNodes()
            targets = phoneNodeIds
        }
        if (targets.isEmpty()) {
            targets = runCatching {
                nodeClient.connectedNodes.await().map { it.id }
            }.getOrDefault(emptyList())
            if (targets.isNotEmpty()) {
                phoneNodeIds = targets
                _isPhoneConnected.value = true
            }
        }
        if (targets.isEmpty()) return false

        var sentAny = false
        for (nodeId in targets) {
            runCatching {
                messageClient.sendMessage(nodeId, path, payload).await()
                sentAny = true
            }.onFailure { err ->
                Log.w(TAG, "Failed sending $path to $nodeId: ${err.localizedMessage}")
            }
        }
        return sentAny
    }

    private suspend fun loadInitialDataItems() {
        runCatching {
            val buffer = dataClient.dataItems.await()
            try {
                for (item in buffer) {
                    parseDataItem(item)
                }
            } finally {
                buffer.release()
            }
        }.onFailure { err ->
            Log.w(TAG, "Failed loading initial Wear DataItems: ${err.localizedMessage}")
        }
    }

    private suspend fun refreshPhoneNodes() {
        runCatching {
            val info = capabilityClient.getCapability(
                WearPaths.CAPABILITY_PHONE_HOST,
                CapabilityClient.FILTER_REACHABLE,
            ).await()
            updatePhoneNodes(info)
        }
        if (phoneNodeIds.isEmpty()) {
            runCatching {
                val connected = nodeClient.connectedNodes.await()
                if (connected.isNotEmpty()) {
                    phoneNodeIds = connected.sortedByDescending { it.isNearby }.map { it.id }
                    _isPhoneConnected.value = true
                }
            }
        }
    }

    private fun updatePhoneNodes(info: CapabilityInfo) {
        val sorted = info.nodes.sortedByDescending { it.isNearby }.map { it.id }
        phoneNodeIds = sorted
        _isPhoneConnected.value = sorted.isNotEmpty()
    }

    private fun parseDataItem(item: DataItem) {
        val path = item.uri.path ?: return
        val json = runCatching {
            DataMapItem.fromDataItem(item).dataMap.getString(WearPaths.KEY_JSON)
        }.getOrNull() ?: return

        when (path) {
            WearPaths.DATA_SCENES -> {
                runCatching { WearProtocolCodec.decodeScenes(json) }
                    .onSuccess { payload -> _scenes.value = payload.scenes }
                    .onFailure { Log.w(TAG, "Malformed scenes payload: ${it.localizedMessage}") }
            }

            WearPaths.DATA_STATE -> {
                runCatching { WearProtocolCodec.decodeState(json) }
                    .onSuccess { state -> _teleprompterState.value = state }
                    .onFailure { Log.w(TAG, "Malformed state payload: ${it.localizedMessage}") }
            }
        }
    }

    companion object {
        private const val TAG = "WearRemoteGateway"
    }
}
