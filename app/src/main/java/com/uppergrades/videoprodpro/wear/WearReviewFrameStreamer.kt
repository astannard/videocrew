package com.uppergrades.videoprodpro.wear

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.util.Log
import com.google.android.gms.wearable.ChannelClient
import com.google.android.gms.wearable.Wearable
import com.uppergrades.videoprodpro.shared.PreviewStreamFraming
import com.uppergrades.videoprodpro.shared.WearPaths
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import kotlinx.coroutines.CancellationException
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

/**
 * Extracts a compact burst of evenly spaced JPEG keyframes from a newly recorded take and
 * streams them to the connected Wear OS watch over [WearPaths.CHANNEL_REVIEW].
 *
 * The watch caches those frames locally for instant animated flipbook review right on the wrist
 * without requiring the creator to walk back to the phone.
 */
class WearReviewFrameStreamer(
    context: Context,
    private val resolveWatchNodeId: suspend () -> String?,
    private val onStreamingChanged: (Boolean) -> Unit = {},
) {
    private val channelClient by lazy { Wearable.getChannelClient(context.applicationContext) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _isStreaming = MutableStateFlow(false)
    val isStreaming: StateFlow<Boolean> = _isStreaming.asStateFlow()

    @Volatile
    private var streamJob: Job? = null

    fun streamTakeReview(videoFile: File, durationMs: Long) {
        cancel()
        if (!videoFile.exists() || videoFile.length() <= 0L) return

        streamJob = scope.launch {
            setStreaming(true)
            var channel: ChannelClient.Channel? = null
            var outputStream: OutputStream? = null
            val retriever = MediaMetadataRetriever()
            try {
                val nodeId = runCatching { resolveWatchNodeId() }.getOrNull() ?: return@launch
                retriever.setDataSource(videoFile.absolutePath)

                val metaDurationMs = retriever
                    .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()
                    ?.takeIf { it > 0L }
                    ?: durationMs.coerceAtLeast(1_000L)

                val frameCount = if (metaDurationMs < 2_000L) MIN_FRAMES else MAX_FRAMES
                val timestampsUs = buildSampleTimestampsUs(metaDurationMs, frameCount)

                channel = channelClient.openChannel(nodeId, WearPaths.CHANNEL_REVIEW).await()
                outputStream = channelClient.getOutputStream(channel).await()

                for (timeUs in timestampsUs) {
                    if (!isActive) break
                    val rawFrame = runCatching {
                        retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                            ?: retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                    }.getOrNull() ?: continue

                    val jpegBytes = encodeWatchReviewJpeg(rawFrame)
                    if (jpegBytes.isNotEmpty() && jpegBytes.size <= PreviewStreamFraming.MAX_FRAME_BYTES) {
                        PreviewStreamFraming.writeFrame(outputStream, jpegBytes)
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w(TAG, "Watch review frame stream failed: ${e.localizedMessage}")
            } finally {
                runCatching { retriever.release() }
                runCatching { outputStream?.close() }
                if (channel != null) {
                    runCatching { channelClient.close(channel).await() }
                }
                setStreaming(false)
            }
        }
    }

    fun cancel() {
        streamJob?.cancel()
        streamJob = null
        setStreaming(false)
    }

    fun release() {
        cancel()
        scope.cancel()
    }

    private fun setStreaming(active: Boolean) {
        if (_isStreaming.value != active) {
            _isStreaming.value = active
            onStreamingChanged(active)
        }
    }

    private fun buildSampleTimestampsUs(durationMs: Long, count: Int): List<Long> {
        if (count <= 1 || durationMs <= 200L) return listOf(0L)
        val safeEndMs = (durationMs - 150L).coerceAtLeast(100L)
        val safeStartMs = minOf(150L, safeEndMs / 4L)
        return (0 until count).map { idx ->
            val fraction = idx.toFloat() / (count - 1).toFloat()
            val ms = safeStartMs + ((safeEndMs - safeStartMs) * fraction).toLong()
            ms * 1_000L
        }
    }

    private fun encodeWatchReviewJpeg(source: Bitmap): ByteArray {
        val width = source.width
        val height = source.height
        val maxDim = maxOf(width, height)
        val scaled = if (maxDim > MAX_DIMENSION_PX) {
            val scale = MAX_DIMENSION_PX.toFloat() / maxDim.toFloat()
            val targetW = (width * scale).toInt().coerceAtLeast(1)
            val targetH = (height * scale).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(source, targetW, targetH, true)
        } else {
            source
        }
        return try {
            val out = ByteArrayOutputStream(16 * 1024)
            scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            out.toByteArray()
        } finally {
            if (scaled !== source) {
                scaled.recycle()
            }
            source.recycle()
        }
    }

    companion object {
        private const val TAG = "WearReviewStreamer"
        private const val MIN_FRAMES = 4
        private const val MAX_FRAMES = 8
        private const val MAX_DIMENSION_PX = 320
        private const val JPEG_QUALITY = 68
    }
}
