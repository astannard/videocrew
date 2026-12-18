package com.uppergrades.videoprodpro.camera

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.hardware.camera2.CaptureRequest
import android.util.Log
import android.util.Size
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.MirrorMode
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.core.UseCase
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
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
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.max
import kotlinx.coroutines.delay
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

    private val _zoomRatio = MutableStateFlow(1.0f)
    val zoomRatio: StateFlow<Float> = _zoomRatio.asStateFlow()

    private val _zoomRange = MutableStateFlow(1.0f..4.0f)
    val zoomRange: StateFlow<ClosedFloatingPointRange<Float>> = _zoomRange.asStateFlow()

    private val _isExposureWhiteBalanceLocked = MutableStateFlow(false)
    val isExposureWhiteBalanceLocked: StateFlow<Boolean> = _isExposureWhiteBalanceLocked.asStateFlow()

    private var cameraProvider: ProcessCameraProvider? = null
    private var boundCamera: Camera? = null
    private var boundUseCases: List<UseCase> = emptyList()
    private var videoCapture: VideoCapture<Recorder>? = null
    private var activeRecording: Recording? = null
    private var isCurrentlyRecording = false
    private var desiredZoomRatio: Float = 1.0f
    private var lastBoundLensIsFront: Boolean? = null

    private val analysisExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val isEncodingFrame = AtomicBoolean(false)
    private val lastEncodedTimestampMs = AtomicLong(0L)

    @Volatile
    private var previewFrameCallback: ((ByteArray) -> Unit)? = null

    @Volatile
    private var activeLensIsFront: Boolean = true

    @Volatile
    private var activeMirrorFront: Boolean = true

    fun setPreviewFrameCallback(callback: ((ByteArray) -> Unit)?) {
        previewFrameCallback = callback
        if (callback != null) {
            lastEncodedTimestampMs.set(0L)
        }
    }

    suspend fun bindToLifecycle(
        lifecycleOwner: LifecycleOwner,
        mirrorFrontRecording: Boolean,
        useFrontCamera: Boolean = true,
    ) {
        try {
            val provider = cameraProvider ?: ProcessCameraProvider.getInstance(context).await().also {
                cameraProvider = it
            }

            val selector = when {
                useFrontCamera && provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> {
                    activeLensIsFront = true
                    CameraSelector.DEFAULT_FRONT_CAMERA
                }
                !useFrontCamera && provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> {
                    activeLensIsFront = false
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> {
                    activeLensIsFront = true
                    CameraSelector.DEFAULT_FRONT_CAMERA
                }
                provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> {
                    activeLensIsFront = false
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                else -> {
                    _cameraError.value = "No camera found on this device"
                    return
                }
            }
            activeMirrorFront = mirrorFrontRecording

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

            val analysisSelector = ResolutionSelector.Builder()
                .setResolutionStrategy(
                    ResolutionStrategy(
                        Size(320, 240),
                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER,
                    ),
                )
                .build()

            val imageAnalysis = ImageAnalysis.Builder()
                .setResolutionSelector(analysisSelector)
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                .build()
                .apply {
                    setAnalyzer(analysisExecutor) { imageProxy ->
                        processWatchPreviewFrame(imageProxy)
                    }
                }

            provider.unbindAll()
            val (camera, useCases) = try {
                val cases = listOf<UseCase>(preview, capture, imageAnalysis)
                provider.bindToLifecycle(lifecycleOwner, selector, preview, capture, imageAnalysis) to cases
            } catch (concurrentErr: IllegalArgumentException) {
                // Some legacy hardware levels cannot bind Preview + VideoCapture + ImageAnalysis together
                Log.w(TAG, "Falling back without ImageAnalysis for watch preview: ${concurrentErr.localizedMessage}")
                provider.unbindAll()
                val cases = listOf<UseCase>(preview, capture)
                provider.bindToLifecycle(lifecycleOwner, selector, preview, capture) to cases
            }

            boundCamera = camera
            boundUseCases = useCases
            camera.cameraInfo.zoomState.value?.let { z ->
                val minZ = z.minZoomRatio.coerceAtLeast(0.5f)
                val maxZ = z.maxZoomRatio.coerceAtLeast(minZ)
                _zoomRange.value = minZ..maxZ
                val clampedDesired = desiredZoomRatio.coerceIn(minZ, maxZ)
                if (kotlin.math.abs(clampedDesired - z.zoomRatio) >= 0.01f) {
                    camera.cameraControl.setZoomRatio(clampedDesired)
                    _zoomRatio.value = clampedDesired
                } else {
                    _zoomRatio.value = z.zoomRatio.coerceIn(minZ, maxZ)
                }
            }

            videoCapture = capture
            // Preserve whole-scene AE/AWB lock across rebinds on the same lens,
            // but unlock cleanly if the user flipped between front and rear camera lenses.
            if (lastBoundLensIsFront != null && lastBoundLensIsFront != activeLensIsFront) {
                _isExposureWhiteBalanceLocked.value = false
            }
            lastBoundLensIsFront = activeLensIsFront
            if (_isExposureWhiteBalanceLocked.value) {
                applyExposureWhiteBalanceLock(camera, locked = true)
            }

            _cameraError.value = null
            _isBound.value = true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to bind CameraX use cases", e)
            _cameraError.value = e.localizedMessage ?: "Failed to start camera"
            _isBound.value = false
        }
    }

    private fun processWatchPreviewFrame(imageProxy: ImageProxy) {
        val callback = previewFrameCallback
        if (callback == null) {
            imageProxy.close()
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastEncodedTimestampMs.get() < MIN_PREVIEW_FRAME_INTERVAL_MS ||
            !isEncodingFrame.compareAndSet(false, true)
        ) {
            imageProxy.close()
            return
        }

        try {
            val rawBitmap = imageProxy.toBitmap()
            val rotation = imageProxy.imageInfo.rotationDegrees
            val transformed = transformPreviewBitmap(
                source = rawBitmap,
                rotationDegrees = rotation,
                mirrorHorizontal = activeLensIsFront && activeMirrorFront,
                maxDimensionPx = MAX_WATCH_PREVIEW_DIMENSION_PX,
            )
            if (transformed !== rawBitmap) {
                rawBitmap.recycle()
            }
            val jpegOut = ByteArrayOutputStream(16 * 1024)
            transformed.compress(Bitmap.CompressFormat.JPEG, WATCH_PREVIEW_JPEG_QUALITY, jpegOut)
            transformed.recycle()

            lastEncodedTimestampMs.set(now)
            callback(jpegOut.toByteArray())
        } catch (e: Exception) {
            Log.w(TAG, "Watch preview frame encode failed: ${e.localizedMessage}")
        } finally {
            isEncodingFrame.set(false)
            imageProxy.close()
        }
    }

    private fun transformPreviewBitmap(
        source: Bitmap,
        rotationDegrees: Int,
        mirrorHorizontal: Boolean,
        maxDimensionPx: Int,
    ): Bitmap {
        val matrix = Matrix()
        if (rotationDegrees != 0) {
            matrix.postRotate(rotationDegrees.toFloat())
        }
        if (mirrorHorizontal) {
            matrix.postScale(-1f, 1f)
        }
        val rotatedW = if (rotationDegrees % 180 == 0) source.width else source.height
        val rotatedH = if (rotationDegrees % 180 == 0) source.height else source.width
        val largest = max(rotatedW, rotatedH)
        if (largest > maxDimensionPx && largest > 0) {
            val scale = maxDimensionPx.toFloat() / largest.toFloat()
            matrix.postScale(scale, scale)
        }
        val outW = source.width.coerceAtLeast(1)
        val outH = source.height.coerceAtLeast(1)
        return Bitmap.createBitmap(source, 0, 0, outW, outH, matrix, true)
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

    fun setRecordingMuted(muted: Boolean) {
        val recording = activeRecording ?: return
        runCatching {
            recording.mute(muted)
        }.onFailure { err ->
            Log.w(TAG, "Failed to set recording muted=$muted: ${err.localizedMessage}")
        }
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

    fun setExposureWhiteBalanceLocked(locked: Boolean) {
        _isExposureWhiteBalanceLocked.value = locked
        val camera = boundCamera ?: return
        applyExposureWhiteBalanceLock(camera, locked)
    }

    fun toggleExposureWhiteBalanceLock(): Boolean {
        val next = !_isExposureWhiteBalanceLocked.value
        setExposureWhiteBalanceLocked(next)
        return next
    }

    @OptIn(ExperimentalCamera2Interop::class)
    private fun applyExposureWhiteBalanceLock(camera: Camera, locked: Boolean) {
        runCatching {
            val camera2Control = Camera2CameraControl.from(camera.cameraControl)
            val options = CaptureRequestOptions.Builder()
                .setCaptureRequestOption(CaptureRequest.CONTROL_AE_LOCK, locked)
                .setCaptureRequestOption(CaptureRequest.CONTROL_AWB_LOCK, locked)
                .build()
            camera2Control.setCaptureRequestOptions(options)
        }.onFailure { err ->
            Log.w(TAG, "Failed to update AE/AWB lock ($locked): ${err.localizedMessage}")
        }
    }

    fun setZoomImmediate(targetRatio: Float) {
        desiredZoomRatio = targetRatio
        val camera = boundCamera ?: return
        val range = _zoomRange.value
        val clamped = targetRatio.coerceIn(range.start, range.endInclusive)
        camera.cameraControl.setZoomRatio(clamped)
        _zoomRatio.value = clamped
    }

    suspend fun animateZoomTo(
        targetRatio: Float,
        durationMs: Long = 0L,
        easeInOut: Boolean = true,
    ) {
        desiredZoomRatio = targetRatio
        val camera = boundCamera ?: return
        val range = _zoomRange.value
        val clampedTarget = targetRatio.coerceIn(range.start, range.endInclusive)

        if (durationMs <= 0L) {
            camera.cameraControl.setZoomRatio(clampedTarget)
            _zoomRatio.value = clampedTarget
            return
        }

        val startZoom = camera.cameraInfo.zoomState.value?.zoomRatio ?: _zoomRatio.value
        val startTime = System.currentTimeMillis()
        while (true) {
            val elapsed = System.currentTimeMillis() - startTime
            val t = (elapsed.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
            val eased = if (easeInOut) {
                if (t < 0.5f) 4f * t * t * t else 1f - (-2f * t + 2f) * (-2f * t + 2f) * (-2f * t + 2f) / 2f
            } else {
                t
            }
            val current = (startZoom + (clampedTarget - startZoom) * eased)
                .coerceIn(range.start, range.endInclusive)
            camera.cameraControl.setZoomRatio(current)
            _zoomRatio.value = current
            if (t >= 1f) break
            delay(16L)
        }
    }

    fun unbind() {
        previewFrameCallback = null
        stopRecording()
        // Only unbind THIS controller's use cases so a disposing screen never tears down a
        // newly entered TeleprompterScreen's live camera binding during navigation transitions.
        val cases = boundUseCases
        if (cases.isNotEmpty()) {
            runCatching { cameraProvider?.unbind(*cases.toTypedArray()) }
        }
        boundUseCases = emptyList()
        boundCamera = null
        videoCapture = null
        _surfaceRequest.value = null
        _isBound.value = false
    }

    fun release() {
        unbind()
        analysisExecutor.shutdownNow()
    }

    companion object {
        private const val TAG = "TeleprompterCamera"
        private const val MIN_PREVIEW_FRAME_INTERVAL_MS = 110L // ~9 fps for smooth framing over BT
        private const val MAX_WATCH_PREVIEW_DIMENSION_PX = 280
        private const val WATCH_PREVIEW_JPEG_QUALITY = 50
    }
}
