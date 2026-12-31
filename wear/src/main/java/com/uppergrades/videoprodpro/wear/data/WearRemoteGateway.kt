package com.uppergrades.videoprodpro.wear.data

import android.content.Context
import android.util.Log
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.CapabilityInfo
import com.google.android.gms.wearable.ChannelClient
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataItem
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageClient
import com.google.android.gms.wearable.Wearable
import com.uppergrades.videoprodpro.shared.PreviewStreamFraming
import com.uppergrades.videoprodpro.shared.WearCommand
import com.uppergrades.videoprodpro.shared.WearCommandContext
import com.uppergrades.videoprodpro.shared.WearCommandMessage
import com.uppergrades.videoprodpro.shared.WearCommandResult
import com.uppergrades.videoprodpro.shared.WearPaths
import com.uppergrades.videoprodpro.shared.WearProtocolCodec
import com.uppergrades.videoprodpro.shared.WearSceneSummary
import com.uppergrades.videoprodpro.shared.WearTeleprompterState
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

interface WearRemoteGateway {
    val isPhoneConnected: StateFlow<Boolean>
    val scenes: StateFlow<List<WearSceneSummary>>
    val teleprompterState: StateFlow<WearTeleprompterState>
    val previewFrameBytes: StateFlow<ByteArray?>
    val reviewFrames: StateFlow<List<ByteArray>>

    fun start()
    fun stop()
    fun clearReviewFrames()

    /**
     * Sends [command] and waits briefly for the phone to say what it did.
     * [sceneId] is the shot the watch is showing, so the phone can refuse if it's on another one.
     */
    suspend fun sendCommand(command: WearCommand, sceneId: String? = null): WearCommandResult
}

class PlayServicesWearRemoteGateway(context: Context) : WearRemoteGateway {

    private val appContext = context.applicationContext
    private val dataClient by lazy { Wearable.getDataClient(appContext) }
    private val messageClient by lazy { Wearable.getMessageClient(appContext) }
    private val capabilityClient by lazy { Wearable.getCapabilityClient(appContext) }
    private val nodeClient by lazy { Wearable.getNodeClient(appContext) }
    private val channelClient by lazy { Wearable.getChannelClient(appContext) }

    private var scope: CoroutineScope? = null
    private var previewReceiveJob: Job? = null
    private var reviewReceiveJob: Job? = null

    @Volatile
    private var activePreviewChannel: ChannelClient.Channel? = null

    @Volatile
    private var activeReviewChannel: ChannelClient.Channel? = null

    private val _isPhoneConnected = MutableStateFlow(false)
    override val isPhoneConnected: StateFlow<Boolean> = _isPhoneConnected.asStateFlow()

    private val _scenes = MutableStateFlow<List<WearSceneSummary>>(emptyList())
    override val scenes: StateFlow<List<WearSceneSummary>> = _scenes.asStateFlow()

    private val _teleprompterState = MutableStateFlow(WearTeleprompterState())
    override val teleprompterState: StateFlow<WearTeleprompterState> = _teleprompterState.asStateFlow()

    private val _previewFrameBytes = MutableStateFlow<ByteArray?>(null)
    override val previewFrameBytes: StateFlow<ByteArray?> = _previewFrameBytes.asStateFlow()

    private val _reviewFrames = MutableStateFlow<List<ByteArray>>(emptyList())
    override val reviewFrames: StateFlow<List<ByteArray>> = _reviewFrames.asStateFlow()

    @Volatile
    private var phoneNodeIds: List<String> = emptyList()

    private val pendingReplies = ConcurrentHashMap<String, CompletableDeferred<WearCommandResult>>()

    private val replyListener = MessageClient.OnMessageReceivedListener { event ->
        if (event.path == WearPaths.COMMAND_REPLY) {
            WearProtocolCodec.decodeReply(event.data)?.let { reply ->
                pendingReplies.remove(reply.requestId)?.complete(reply.result)
            }
        }
    }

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

    private val channelCallback = object : ChannelClient.ChannelCallback() {
        override fun onChannelOpened(channel: ChannelClient.Channel) {
            when (channel.path) {
                WearPaths.CHANNEL_PREVIEW -> startReceivingPreview(channel)
                WearPaths.CHANNEL_REVIEW -> startReceivingReviewFrames(channel)
            }
        }

        override fun onChannelClosed(
            channel: ChannelClient.Channel,
            closeReason: Int,
            appSpecificErrorCode: Int,
        ) {
            when (channel.path) {
                WearPaths.CHANNEL_PREVIEW -> {
                    if (activePreviewChannel == channel) {
                        previewReceiveJob?.cancel()
                        previewReceiveJob = null
                        activePreviewChannel = null
                    }
                }
                WearPaths.CHANNEL_REVIEW -> {
                    if (activeReviewChannel == channel) {
                        activeReviewChannel = null
                    }
                }
            }
        }
    }

    override fun start() {
        if (scope != null) return
        val newScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope = newScope

        runCatching {
            dataClient.addListener(dataListener)
            messageClient.addListener(replyListener)
            capabilityClient.addListener(capabilityListener, WearPaths.CAPABILITY_PHONE_HOST)
            channelClient.registerChannelCallback(channelCallback)
        }

        newScope.launch {
            loadInitialDataItems()
            refreshPhoneNodes()
            sendCommand(WearCommand.RequestSync)
        }
    }

    override fun stop() {
        previewReceiveJob?.cancel()
        previewReceiveJob = null
        reviewReceiveJob?.cancel()
        reviewReceiveJob = null
        activePreviewChannel?.let { ch ->
            runCatching { channelClient.close(ch) }
        }
        activePreviewChannel = null
        activeReviewChannel?.let { ch ->
            runCatching { channelClient.close(ch) }
        }
        activeReviewChannel = null
        _previewFrameBytes.value = null
        _reviewFrames.value = emptyList()
        runCatching {
            dataClient.removeListener(dataListener)
            messageClient.removeListener(replyListener)
            capabilityClient.removeListener(capabilityListener, WearPaths.CAPABILITY_PHONE_HOST)
            channelClient.unregisterChannelCallback(channelCallback)
        }
        scope?.cancel()
        scope = null
    }

    override fun clearReviewFrames() {
        reviewReceiveJob?.cancel()
        reviewReceiveJob = null
        _reviewFrames.value = emptyList()
    }

    override suspend fun sendCommand(command: WearCommand, sceneId: String?): WearCommandResult {
        if (command is WearCommand.StopPreview || command is WearCommand.EndShoot) {
            _previewFrameBytes.value = null
        }

        val requestId = UUID.randomUUID().toString()
        val path = WearProtocolCodec.pathFor(command)
        val payload = WearProtocolCodec.encodeContext(
            WearCommandMessage(command, WearCommandContext(requestId = requestId, sceneId = sceneId)),
        )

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
        if (targets.isEmpty()) return WearCommandResult.UNREACHABLE

        val reply = CompletableDeferred<WearCommandResult>()
        pendingReplies[requestId] = reply

        var sentAny = false
        for (nodeId in targets) {
            runCatching {
                messageClient.sendMessage(nodeId, path, payload).await()
                sentAny = true
            }.onFailure { err ->
                Log.w(TAG, "Failed sending $path to $nodeId: ${err.localizedMessage}")
            }
        }
        val result = if (sentAny) {
            withTimeoutOrNull(REPLY_TIMEOUT_MS) { reply.await() } ?: WearCommandResult.NO_REPLY
        } else {
            WearCommandResult.UNREACHABLE
        }
        pendingReplies.remove(requestId)
        return result
    }

    private fun startReceivingPreview(channel: ChannelClient.Channel) {
        val activeScope = scope ?: return
        previewReceiveJob?.cancel()
        activePreviewChannel?.takeIf { it != channel }?.let { previous ->
            runCatching { channelClient.close(previous) }
        }
        activePreviewChannel = channel

        previewReceiveJob = activeScope.launch {
            var inputStream: java.io.InputStream? = null
            try {
                inputStream = channelClient.getInputStream(channel).await()
                while (isActive) {
                    val frame = PreviewStreamFraming.readFrame(inputStream) ?: break
                    _previewFrameBytes.value = frame
                }
            } catch (err: Exception) {
                Log.d(TAG, "Preview channel ended: ${err.localizedMessage}")
            } finally {
                runCatching { inputStream?.close() }
                runCatching { channelClient.close(channel) }
                if (activePreviewChannel == channel) {
                    activePreviewChannel = null
                }
            }
        }
    }

    private fun startReceivingReviewFrames(channel: ChannelClient.Channel) {
        val activeScope = scope ?: return
        reviewReceiveJob?.cancel()
        activeReviewChannel?.takeIf { it != channel }?.let { previous ->
            runCatching { channelClient.close(previous) }
        }
        activeReviewChannel = channel
        _reviewFrames.value = emptyList()

        reviewReceiveJob = activeScope.launch {
            var inputStream: java.io.InputStream? = null
            val collected = mutableListOf<ByteArray>()
            try {
                inputStream = channelClient.getInputStream(channel).await()
                while (isActive && collected.size < MAX_REVIEW_FRAMES) {
                    val frame = PreviewStreamFraming.readFrame(inputStream) ?: break
                    collected.add(frame)
                    _reviewFrames.value = collected.toList()
                }
            } catch (err: Exception) {
                Log.d(TAG, "Review frame channel ended: ${err.localizedMessage}")
            } finally {
                runCatching { inputStream?.close() }
                runCatching { channelClient.close(channel) }
                if (activeReviewChannel == channel) {
                    activeReviewChannel = null
                }
            }
        }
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
        private const val REPLY_TIMEOUT_MS = 4_000L
        private const val MAX_REVIEW_FRAMES = 12
    }
}
