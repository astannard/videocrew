package com.uppergrades.videoprodpro.wear

import android.content.Context
import android.util.Log
import com.google.android.gms.wearable.ChannelClient
import com.google.android.gms.wearable.Wearable
import com.uppergrades.videoprodpro.shared.PreviewStreamFraming
import com.uppergrades.videoprodpro.shared.WearPaths
import java.io.OutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Streams low-latency, length-prefixed JPEG preview frames from the phone camera to a connected
 * Wear OS watch via Wearable [ChannelClient]. Uses a single-slot CONFLATED queue so stale frames
 * are always dropped if Bluetooth bandwidth dips.
 */
class WearPreviewStreamer(
    context: Context,
    private val resolveWatchNodeId: suspend () -> String?,
) {
    private val channelClient by lazy { Wearable.getChannelClient(context.applicationContext) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Conflated channel guarantees zero backlog: only the newest frame is ever sent.
    private val pendingFrames = Channel<ByteArray>(capacity = Channel.CONFLATED)

    private val _isStreaming = MutableStateFlow(false)
    val isStreaming: StateFlow<Boolean> = _isStreaming.asStateFlow()

    @Volatile
    private var streamJob: Job? = null

    @Volatile
    private var activeChannel: ChannelClient.Channel? = null

    @Volatile
    private var activeOutputStream: OutputStream? = null

    fun start() {
        if (streamJob?.isActive == true) return
        _isStreaming.value = true
        streamJob = scope.launch {
            runStreamLoop()
        }
    }

    fun offerFrame(jpegBytes: ByteArray) {
        if (!_isStreaming.value) return
        pendingFrames.trySend(jpegBytes)
    }

    fun stop() {
        _isStreaming.value = false
        streamJob?.cancel()
        streamJob = null
        closeActiveChannelAsync()
    }

    fun release() {
        stop()
        pendingFrames.close()
        scope.cancel()
    }

    private suspend fun runStreamLoop() {
        while (scope.isActive && _isStreaming.value) {
            val nodeId = runCatching { resolveWatchNodeId() }.getOrNull()
            if (nodeId == null) {
                delay(750L)
                continue
            }

            var channel: ChannelClient.Channel? = null
            var outputStream: OutputStream? = null
            try {
                channel = channelClient.openChannel(nodeId, WearPaths.CHANNEL_PREVIEW).await()
                activeChannel = channel
                outputStream = channelClient.getOutputStream(channel).await()
                activeOutputStream = outputStream

                for (frame in pendingFrames) {
                    if (!_isStreaming.value) break
                    PreviewStreamFraming.writeFrame(outputStream, frame)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w(TAG, "Watch preview stream interrupted: ${e.localizedMessage}")
                delay(500L)
            } finally {
                runCatching { outputStream?.close() }
                if (channel != null) {
                    runCatching { channelClient.close(channel).await() }
                }
                if (activeChannel == channel) activeChannel = null
                if (activeOutputStream == outputStream) activeOutputStream = null
            }
        }
    }

    private fun closeActiveChannelAsync() {
        val out = activeOutputStream
        val ch = activeChannel
        activeOutputStream = null
        activeChannel = null
        scope.launch {
            runCatching { out?.close() }
            if (ch != null) {
                runCatching { channelClient.close(ch).await() }
            }
        }
    }

    companion object {
        private const val TAG = "WearPreviewStreamer"
    }
}
