package com.uppergrades.videoprodpro.camera

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.MirrorMode
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.concurrent.futures.await
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface RecordingCallbackEvent {
    data object Started : RecordingCallbackEvent
    data class Progress(val durationMs: Long, val audioAmplitude: Double) : RecordingCallbackEvent
    data class Finalized(
        val file: File,
        val durationMs: Long,
        val errorCode: Int,
        val errorMessage: String?,
    ) : RecordingCallbackEvent
}

class TeleprompterCameraController(private val context: Context) {

    private val _surfaceRequest = MutableStateFlow<SurfaceRequest?>(null)
    val surfaceRequest: StateFlow<SurfaceRequest?> = _surfaceRequest.asStateFlow()

    private val _cameraError = MutableStateFlow<String?>(null)
    val cameraError: StateFlow<String?> = _cameraError.asStateFlow()

    private val _isBound = MutableStateFlow(false)
    val isBound: StateFlow<Boolean> = _isBound.asStateFlow()

    private var cameraProvider: ProcessCameraProvider? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var activeRecording: Recording? = null
    private var isCurrentlyRecording = false

    suspend fun bindToLifecycle(
        lifecycleOwner: LifecycleOwner,
        mirrorFrontRecording: Boolean,
    ) {
        try {
            val provider = cameraProvider ?: ProcessCameraProvider.getInstance(context).await().also {
                cameraProvider = it
            }

            val selector = when {
                provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                else -> {
                    _cameraError.value = "No camera found on this device"
                    return
                }
            }

            val resolutionSelector = ResolutionSelector.Builder()
                .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
                .build()

            val preview = Preview.Builder()
                .setResolutionSelector(resolutionSelector)
                .build()
                .apply {
                    setSurfaceProvider { request ->
                        _surfaceRequest.value = request
                    }
                }

            val qualitySelector = QualitySelector.fromOrderedList(
                listOf(Quality.FHD, Quality.UHD, Quality.HD, Quality.SD),
                FallbackStrategy.lowerQualityOrHigherThan(Quality.HD),
            )
            val recorder = Recorder.Builder()
                .setQualitySelector(qualitySelector)
                .build()

            val mirrorMode = if (mirrorFrontRecording) {
                MirrorMode.MIRROR_MODE_ON_FRONT_ONLY
            } else {
                MirrorMode.MIRROR_MODE_OFF
            }

            val capture = VideoCapture.Builder(recorder)
                .setMirrorMode(mirrorMode)
                .build()

            provider.unbindAll()
            provider.bindToLifecycle(lifecycleOwner, selector, preview, capture)

            videoCapture = capture
            _cameraError.value = null
            _isBound.value = true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to bind CameraX use cases", e)
            _cameraError.value = e.localizedMessage ?: "Failed to start front camera"
            _isBound.value = false
        }
    }

    @SuppressLint("MissingPermission")
    fun startRecording(
        outputFile: File,
        enableAudio: Boolean,
        onEvent: (RecordingCallbackEvent) -> Unit,
    ): Boolean {
        val capture = videoCapture ?: return false
        if (isCurrentlyRecording) return false

        val outputOptions = FileOutputOptions.Builder(outputFile).build()
        var pendingRecording = capture.output.prepareRecording(context, outputOptions)
        if (enableAudio) {
            // Reassignment is required because PendingRecording methods return a new instance
            pendingRecording = pendingRecording.withAudioEnabled()
        }

        val mainExecutor = ContextCompat.getMainExecutor(context)
        activeRecording = pendingRecording.start(mainExecutor) { event ->
            when (event) {
                is VideoRecordEvent.Start -> {
                    isCurrentlyRecording = true
                    onEvent(RecordingCallbackEvent.Started)
                }

                is VideoRecordEvent.Status -> {
                    val durationMs = event.recordingStats.recordedDurationNanos / 1_000_000L
                    val amplitude = event.recordingStats.audioStats.audioAmplitude
                    onEvent(RecordingCallbackEvent.Progress(durationMs, amplitude))
                }

                is VideoRecordEvent.Finalize -> {
                    isCurrentlyRecording = false
                    activeRecording = null
                    val durationMs = event.recordingStats.recordedDurationNanos / 1_000_000L
                    onEvent(
                        RecordingCallbackEvent.Finalized(
                            file = outputFile,
                            durationMs = durationMs,
                            errorCode = event.error,
                            errorMessage = event.cause?.localizedMessage,
                        ),
                    )
                }
            }
        }
        return true
    }

    fun stopRecording() {
        val recording = activeRecording ?: return
        if (isCurrentlyRecording) {
            recording.stop()
        } else {
            recording.close()
            activeRecording = null
        }
    }

    fun unbind() {
        stopRecording()
        cameraProvider?.unbindAll()
        _surfaceRequest.value = null
        _isBound.value = false
    }

    companion object {
        private const val TAG = "TeleprompterCamera"
    }
}
