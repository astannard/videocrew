package com.uppergrades.videoprodpro.ui.teleprompter

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import androidx.camera.video.VideoRecordEvent
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.viewModelScope
import com.uppergrades.videoprodpro.VideoProdProApp
import com.uppergrades.videoprodpro.camera.AudioInputManager
import com.uppergrades.videoprodpro.camera.AudioInputOption
import com.uppergrades.videoprodpro.camera.CountdownBeeper
import com.uppergrades.videoprodpro.camera.RecordingCallbackEvent
import com.uppergrades.videoprodpro.camera.TeleprompterCameraController
import com.uppergrades.videoprodpro.data.Scene
import com.uppergrades.videoprodpro.data.Take
import com.uppergrades.videoprodpro.data.TeleprompterSettings
import com.uppergrades.videoprodpro.data.TimelineAction
import com.uppergrades.videoprodpro.data.TimelineActionType
import com.uppergrades.videoprodpro.domain.SilenceAutoStopDetector
import com.uppergrades.videoprodpro.domain.SilenceAutoStopResult
import com.uppergrades.videoprodpro.domain.TakeFileNameGenerator
import com.uppergrades.videoprodpro.shared.WearCommand
import com.uppergrades.videoprodpro.shared.WearRecordingPhase
import com.uppergrades.videoprodpro.shared.WearTeleprompterState
import com.uppergrades.videoprodpro.wear.WearPreviewStreamer
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlin.math.max
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class DirectionBannerType {
    START,
    CUE,
    END,
}

data class ActiveDirectionBanner(
    val type: DirectionBannerType,
    val message: String,
    val tone: String? = null,
    val id: Long = System.nanoTime(),
)

data class TeleprompterUiState(
    val activeSceneId: String? = null,
    val isCountingDown: Boolean = false,
    val countdownRemaining: Int = 0,
    val isRecording: Boolean = false,
    val recordingDurationMs: Long = 0L,
    val isScrolling: Boolean = false,
    val scrollResetSignal: Int = 0,
    val activeBanner: ActiveDirectionBanner? = null,
    val activeZoomCueLabel: String? = null,
    val silenceStopArmed: Boolean = false,
    val silenceStopRemainingMs: Long? = null,
    val silenceStopProgress: Float = 0f,
    val lastSavedTakeId: String? = null,
    val lastSavedTakeName: String? = null,
    val lastSavedDurationMs: Long = 0L,
    val isTakeCompleted: Boolean = false,
    val statusError: String? = null,
)

class TeleprompterViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as VideoProdProApp).container
    private val sceneRepository = container.sceneRepository
    private val preferencesRepository = container.preferencesRepository
    private val takeStorageManager = container.takeStorageManager
    private val phoneWearSyncManager = container.phoneWearSyncManager

    val cameraController = TeleprompterCameraController(application)
    val audioInputManager = AudioInputManager(application)
    private val beeper = CountdownBeeper()
    private val wearPreviewStreamer = WearPreviewStreamer(application) {
        phoneWearSyncManager.resolveWatchNodeId()
    }

    val scenes: StateFlow<List<Scene>> = sceneRepository.scenes
    val isWatchConnected: StateFlow<Boolean> = phoneWearSyncManager.isWatchConnected
    val wearCommands: SharedFlow<WearCommand> = phoneWearSyncManager.wearCommands
    val settings: StateFlow<TeleprompterSettings> = preferencesRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TeleprompterSettings(),
    )

    val availableMics: StateFlow<List<AudioInputOption>> = audioInputManager.availableInputs
    val selectedMic: StateFlow<AudioInputOption?> = audioInputManager.selectedInput
    val audioLevel: StateFlow<Float> = audioInputManager.inputLevel

    private val _isFrontCamera = MutableStateFlow(true)
    val isFrontCamera: StateFlow<Boolean> = _isFrontCamera.asStateFlow()

    val isWatchPreviewStreaming: StateFlow<Boolean> = wearPreviewStreamer.isStreaming
    val zoomRatio: StateFlow<Float> = cameraController.zoomRatio
    val isExposureWhiteBalanceLocked: StateFlow<Boolean> = cameraController.isExposureWhiteBalanceLocked

    private val _isSunlightMode = MutableStateFlow(false)
    val isSunlightMode: StateFlow<Boolean> = _isSunlightMode.asStateFlow()

    private val _showFramingGrid = MutableStateFlow(false)
    val showFramingGrid: StateFlow<Boolean> = _showFramingGrid.asStateFlow()

    private val _uiState = MutableStateFlow(TeleprompterUiState())
    val uiState: StateFlow<TeleprompterUiState> = _uiState.asStateFlow()

    private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessages: SharedFlow<String> = _toastMessages.asSharedFlow()

    private var countdownJob: Job? = null
    private var bannerJob: Job? = null
    private var startDirectionHoldJob: Job? = null
    private var midClipHoldJob: Job? = null
    private var zoomAnimationJob: Job? = null
    private var zoomBadgeJob: Job? = null
    private var activeSilenceDetector: SilenceAutoStopDetector? = null
    private var scriptReachedEndForRun: Boolean = false
    private var pendingSceneForRecording: Scene? = null
    private var pendingTakeNumber: Int = 1
    private var pendingFileName: String = ""
    private var triggeredCueIndices = mutableSetOf<Int>()
    private var triggeredActionIds = mutableSetOf<String>()
    private var triggeredZoomActionIds = mutableSetOf<String>()
    private var endDirectionShownForRun = false

    fun setActiveScene(scene: Scene) {
        val current = _uiState.value
        val changed = current.activeSceneId != scene.id
        if (changed) {
            if (!current.isRecording && !current.isCountingDown) {
                bannerJob?.cancel()
                startDirectionHoldJob?.cancel()
                midClipHoldJob?.cancel()
                zoomAnimationJob?.cancel()
                zoomBadgeJob?.cancel()
                triggeredCueIndices.clear()
                triggeredActionIds.clear()
                triggeredZoomActionIds.clear()
                endDirectionShownForRun = false
                scriptReachedEndForRun = false
                scene.initialCameraFront?.let { _isFrontCamera.value = it }
                cameraController.setZoomImmediate(scene.initialZoomRatio ?: 1.0f)
            }
            _uiState.value = current.copy(
                activeSceneId = scene.id,
                isScrolling = false,
                scrollResetSignal = current.scrollResetSignal + 1,
                activeBanner = null,
                activeZoomCueLabel = null,
                lastSavedTakeId = null,
                lastSavedTakeName = null,
                lastSavedDurationMs = 0L,
                isTakeCompleted = false,
                statusError = null,
            )
            pushWearState(scene = scene, phaseOverride = WearRecordingPhase.IDLE, forceImmediate = true)
        }
        if (phoneWearSyncManager.isPreviewRequestedByWatch && !_uiState.value.isRecording) {
            startWatchPreview()
        }
    }

    fun handleWearCommand(scene: Scene, command: WearCommand) {
        when (command) {
            WearCommand.RecordToggle -> onRecordButtonPressed(scene)
            WearCommand.Reshoot -> {
                val state = _uiState.value
                if (!state.isRecording && !state.isCountingDown) {
                    beginCountdownAndRecord(scene)
                }
            }
            WearCommand.DiscardAndReshoot -> {
                val state = _uiState.value
                if (!state.isRecording && !state.isCountingDown) {
                    val takeIdToDelete = state.lastSavedTakeId ?: scene.takes.lastOrNull()?.id
                    viewModelScope.launch {
                        if (takeIdToDelete != null) {
                            sceneRepository.deleteTake(scene.id, takeIdToDelete)
                        }
                        val refreshed = scenes.value.find { it.id == scene.id } ?: scene
                        beginCountdownAndRecord(refreshed)
                    }
                }
            }
            WearCommand.StartPreview -> startWatchPreview()
            WearCommand.StopPreview -> stopWatchPreview()
            WearCommand.FlipCamera -> flipCamera()
            else -> Unit
        }
    }

    fun onScreenActive(hasAudioPermission: Boolean) {
        audioInputManager.startObservingDevices()
        if (hasAudioPermission && !_uiState.value.isRecording && !_uiState.value.isCountingDown) {
            audioInputManager.startLevelMonitor(viewModelScope)
        }
        if (phoneWearSyncManager.isPreviewRequestedByWatch && !_uiState.value.isRecording) {
            startWatchPreview()
        }
    }

    fun onScreenInactive() {
        stopWatchPreview()
        cancelCountdown()
        if (_uiState.value.isRecording) {
            cameraController.stopRecording()
        }
        audioInputManager.stopObservingDevices()
    }

    fun bindCamera(
        lifecycleOwner: LifecycleOwner,
        mirrorFrontRecording: Boolean,
        useFrontCamera: Boolean = _isFrontCamera.value,
    ) {
        viewModelScope.launch {
            cameraController.bindToLifecycle(
                lifecycleOwner = lifecycleOwner,
                mirrorFrontRecording = mirrorFrontRecording,
                useFrontCamera = useFrontCamera,
            )
        }
    }

    fun flipCamera() {
        if (_uiState.value.isRecording || _uiState.value.isCountingDown) return
        _isFrontCamera.value = !_isFrontCamera.value
        pushWearState(forceImmediate = true)
    }

    fun toggleExposureWhiteBalanceLock() {
        val locked = cameraController.toggleExposureWhiteBalanceLock()
        _toastMessages.tryEmit(
            if (locked) {
                "Exposure & white balance locked for this scene"
            } else {
                "Exposure & white balance unlocked (Auto)"
            },
        )
    }

    fun toggleSunlightMode() {
        _isSunlightMode.value = !_isSunlightMode.value
    }

    fun toggleFramingGrid() {
        _showFramingGrid.value = !_showFramingGrid.value
    }

    fun startWatchPreview() {
        if (_uiState.value.isRecording) return
        wearPreviewStreamer.start()
        cameraController.setPreviewFrameCallback { jpegBytes ->
            wearPreviewStreamer.offerFrame(jpegBytes)
        }
        pushWearState(forceImmediate = true)
    }

    fun stopWatchPreview() {
        phoneWearSyncManager.clearPreviewRequest()
        cameraController.setPreviewFrameCallback(null)
        wearPreviewStreamer.stop()
        pushWearState(forceImmediate = true)
    }

    fun selectMic(option: AudioInputOption) {
        audioInputManager.selectInput(option)
        if (!_uiState.value.isRecording && !_uiState.value.isCountingDown) {
            audioInputManager.startLevelMonitor(viewModelScope)
        }
    }

    fun updateScrollSpeed(speed: Float) {
        viewModelScope.launch {
            preferencesRepository.updateSyncScrollToWpm(false)
            preferencesRepository.updateScrollSpeed(speed)
        }
    }

    fun updateSyncScrollToWpm(sync: Boolean) {
        viewModelScope.launch { preferencesRepository.updateSyncScrollToWpm(sync) }
    }

    fun updateAutoStopOnSilence(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.updateAutoStopOnSilence(enabled) }
    }

    fun resetZoomToDefault(scene: Scene? = null) {
        zoomAnimationJob?.cancel()
        cameraController.setZoomImmediate(scene?.initialZoomRatio ?: 1.0f)
    }

    fun updateFontSize(sizeSp: Float) {
        viewModelScope.launch { preferencesRepository.updateFontSize(sizeSp) }
    }

    fun updateCountdownSeconds(seconds: Int) {
        viewModelScope.launch { preferencesRepository.updateCountdownSeconds(seconds) }
    }

    fun updateDirectionDisplaySeconds(seconds: Float) {
        viewModelScope.launch { preferencesRepository.updateDirectionDisplaySeconds(seconds) }
    }

    fun updateOverlayOpacity(opacity: Float) {
        viewModelScope.launch { preferencesRepository.updateOverlayOpacity(opacity) }
    }

    fun updateMirrorFrontRecording(mirror: Boolean) {
        viewModelScope.launch { preferencesRepository.updateMirrorFrontRecording(mirror) }
    }

    fun toggleScrolling(scene: Scene) {
        val currentlyScrolling = _uiState.value.isScrolling
        if (currentlyScrolling) {
            startDirectionHoldJob?.cancel()
            midClipHoldJob?.cancel()
            _uiState.value = _uiState.value.copy(isScrolling = false)
        } else {
            endDirectionShownForRun = false
            scriptReachedEndForRun = false
            _uiState.value = _uiState.value.copy(isScrolling = true)
            if (scene.startDirections.isNotEmpty() && _uiState.value.scrollResetSignal >= 0 && triggeredCueIndices.isEmpty()) {
                showDirectionBanner(
                    DirectionBannerType.START,
                    scene.startDirections.joinToString(" • "),
                )
            }
        }
    }

    fun resetScroll(scene: Scene? = null) {
        startDirectionHoldJob?.cancel()
        midClipHoldJob?.cancel()
        zoomAnimationJob?.cancel()
        triggeredCueIndices.clear()
        triggeredActionIds.clear()
        triggeredZoomActionIds.clear()
        endDirectionShownForRun = false
        scriptReachedEndForRun = false
        cameraController.setZoomImmediate(scene?.initialZoomRatio ?: 1.0f)
        _uiState.value = _uiState.value.copy(
            isScrolling = false,
            scrollResetSignal = _uiState.value.scrollResetSignal + 1,
            activeBanner = null,
            activeZoomCueLabel = null,
        )
    }

    fun onScrollProgressChanged(scene: Scene, progressFraction: Float, reachedEnd: Boolean) {
        if (!_uiState.value.isScrolling) return
        if (reachedEnd) {
            scriptReachedEndForRun = true
        }

        // Execute VPML timeline actions (camera punch-cuts/ramps, transition cues, directions, holds)
        if (scene.timelineActions.isNotEmpty()) {
            scene.timelineActions.forEach { action ->
                executeTimelineActionIfDue(action, progressFraction)
            }
        } else {
            scene.cueMarkers.forEachIndexed { index, cue ->
                if (index !in triggeredCueIndices && progressFraction >= (cue.positionFraction - 0.03f).coerceAtLeast(0f)) {
                    triggeredCueIndices.add(index)
                    showDirectionBanner(DirectionBannerType.CUE, cue.text)
                }
            }
        }

        if (reachedEnd && !endDirectionShownForRun) {
            endDirectionShownForRun = true
            _uiState.value = _uiState.value.copy(isScrolling = false)
            if (scene.endDirections.isNotEmpty()) {
                showDirectionBanner(
                    DirectionBannerType.END,
                    scene.endDirections.joinToString(" • "),
                )
            }
        }
    }

    private fun executeTimelineActionIfDue(action: TimelineAction, progressFraction: Float) {
        // 1. Performer direction / cue banner shows slightly ahead (~3%) so talent reacts on cue
        val visualTriggerFraction = if (action.endOfClip) 0.99f else (action.positionFraction - 0.03f).coerceAtLeast(0f)
        if (action.id !in triggeredActionIds && progressFraction >= visualTriggerFraction) {
            triggeredActionIds.add(action.id)
            when (action.type) {
                TimelineActionType.DIRECTION,
                TimelineActionType.TRANSITION,
                -> {
                    showDirectionBanner(
                        type = if (action.endOfClip) DirectionBannerType.END else DirectionBannerType.CUE,
                        message = action.label,
                        tone = action.tone,
                    )
                }
                TimelineActionType.HOLD -> {
                    showDirectionBanner(
                        type = if (action.endOfClip) DirectionBannerType.END else DirectionBannerType.CUE,
                        message = action.label,
                        durationMs = max(action.durationMs + 800L, 1_800L),
                    )
                    if (!action.endOfClip && action.durationMs > 0L) {
                        midClipHoldJob?.cancel()
                        midClipHoldJob = viewModelScope.launch {
                            _uiState.value = _uiState.value.copy(isScrolling = false)
                            delay(action.durationMs)
                            if (_uiState.value.isRecording) {
                                _uiState.value = _uiState.value.copy(isScrolling = true)
                            }
                        }
                    }
                }
                TimelineActionType.ZOOM -> {
                    // Zoom banner shown when the zoom actually fires on the eye-line
                }
            }
        }

        // 2. Automated CameraX zoom (punch-cut or smooth ramp) fires right on the eye-line
        val targetZoom = action.zoomRatio
        if (targetZoom != null &&
            action.id !in triggeredZoomActionIds &&
            progressFraction >= action.positionFraction
        ) {
            triggeredZoomActionIds.add(action.id)
            triggerAutomatedZoom(
                targetRatio = targetZoom,
                durationMs = action.durationMs,
                easeInOut = action.easeInOut,
                label = action.transitionTag?.uppercase(Locale.US)?.replace('-', ' ')
                    ?.let { "$it ${String.format(Locale.US, "%.1fx", targetZoom)}" }
                    ?: "ZOOM ${String.format(Locale.US, "%.1fx", targetZoom)}",
            )
        }
    }

    private fun triggerAutomatedZoom(
        targetRatio: Float,
        durationMs: Long,
        easeInOut: Boolean,
        label: String,
    ) {
        zoomAnimationJob?.cancel()
        zoomAnimationJob = viewModelScope.launch {
            cameraController.animateZoomTo(
                targetRatio = targetRatio,
                durationMs = durationMs,
                easeInOut = easeInOut,
            )
        }
        zoomBadgeJob?.cancel()
        _uiState.value = _uiState.value.copy(activeZoomCueLabel = label)
        zoomBadgeJob = viewModelScope.launch {
            delay(max(durationMs + 1_200L, 1_800L))
            if (_uiState.value.activeZoomCueLabel == label) {
                _uiState.value = _uiState.value.copy(activeZoomCueLabel = null)
            }
        }
    }

    fun onRecordButtonPressed(scene: Scene) {
        val state = _uiState.value
        if (state.isCountingDown) {
            cancelCountdown()
            return
        }
        if (state.isRecording) {
            stopRecording()
            return
        }
        beginCountdownAndRecord(scene)
    }

    fun cancelCountdown() {
        countdownJob?.cancel()
        countdownJob = null
        startDirectionHoldJob?.cancel()
        if (_uiState.value.isCountingDown) {
            _uiState.value = _uiState.value.copy(
                isCountingDown = false,
                countdownRemaining = 0,
            )
            pushWearState(phaseOverride = WearRecordingPhase.IDLE, forceImmediate = true)
            audioInputManager.deactivateRouting()
            if (hasRecordAudioPermission()) {
                audioInputManager.startLevelMonitor(viewModelScope)
            }
        }
    }

    fun stopRecording() {
        startDirectionHoldJob?.cancel()
        midClipHoldJob?.cancel()
        zoomAnimationJob?.cancel()
        activeSilenceDetector = null
        _uiState.value = _uiState.value.copy(
            isScrolling = false,
            silenceStopArmed = false,
            silenceStopRemainingMs = null,
            silenceStopProgress = 0f,
        )
        cameraController.stopRecording()
    }

    fun dismissSavedTakePill() {
        _uiState.value = _uiState.value.copy(
            lastSavedTakeName = null,
            isTakeCompleted = false,
        )
        if (!_uiState.value.isRecording && !_uiState.value.isCountingDown) {
            pushWearState(phaseOverride = WearRecordingPhase.IDLE, forceImmediate = true)
        }
    }

    private fun beginCountdownAndRecord(scene: Scene) {
        countdownJob?.cancel()
        startDirectionHoldJob?.cancel()
        midClipHoldJob?.cancel()
        zoomAnimationJob?.cancel()
        triggeredCueIndices.clear()
        triggeredActionIds.clear()
        triggeredZoomActionIds.clear()
        endDirectionShownForRun = false
        scriptReachedEndForRun = false
        activeSilenceDetector = null

        // Reset camera zoom to scene's starting zoom ratio for a clean take
        cameraController.setZoomImmediate(scene.initialZoomRatio ?: 1.0f)

        // Reset script back to top for a clean take
        _uiState.value = _uiState.value.copy(
            activeSceneId = scene.id,
            isScrolling = false,
            scrollResetSignal = _uiState.value.scrollResetSignal + 1,
            activeBanner = null,
            activeZoomCueLabel = null,
            silenceStopArmed = false,
            silenceStopRemainingMs = null,
            silenceStopProgress = 0f,
            lastSavedTakeId = null,
            lastSavedTakeName = null,
            lastSavedDurationMs = 0L,
            isTakeCompleted = false,
            statusError = null,
        )

        val countdownSec = settings.value.countdownSeconds.coerceAtLeast(0)
        countdownJob = viewModelScope.launch {
            // Stop pre-recording mic monitor so CameraX gets exclusive microphone access
            audioInputManager.stopLevelMonitor()

            // Pre-activate Bluetooth DJI Mic routing if chosen
            audioInputManager.activateRoutingForRecording()

            if (countdownSec > 0) {
                _uiState.value = _uiState.value.copy(
                    isCountingDown = true,
                    countdownRemaining = countdownSec,
                )
                for (sec in countdownSec downTo 1) {
                    _uiState.value = _uiState.value.copy(countdownRemaining = sec)
                    pushWearState(scene = scene, phaseOverride = WearRecordingPhase.COUNTDOWN, forceImmediate = true)
                    beeper.playCountdownTick()
                    delay(1_000L)
                }
                // Final audible go beep right before filming begins
                _uiState.value = _uiState.value.copy(countdownRemaining = 0)
                pushWearState(scene = scene, phaseOverride = WearRecordingPhase.COUNTDOWN, forceImmediate = true)
                beeper.playStartBeep()
                delay(180L)
            } else {
                // Still give a quick audible start cue when timer is 0
                beeper.playStartBeep()
                delay(180L)
            }

            _uiState.value = _uiState.value.copy(
                isCountingDown = false,
                countdownRemaining = 0,
            )

            launchCameraRecording(scene)
        }
    }

    private fun launchCameraRecording(scene: Scene) {
        val nextNumber = TakeFileNameGenerator.nextTakeNumber(scene.takes)
        val existingNames = scene.takes.map { it.displayName }.toSet()
        val fileName = TakeFileNameGenerator.generateFileName(
            sceneTitle = scene.title,
            takeNumber = nextNumber,
            existingFileNames = existingNames,
            targetFileName = scene.targetFileName,
        )
        val outputFile = takeStorageManager.createTakeFile(scene.id, fileName)

        pendingSceneForRecording = scene
        pendingTakeNumber = nextNumber
        pendingFileName = fileName

        val hasAudio = hasRecordAudioPermission()
        val started = cameraController.startRecording(
            outputFile = outputFile,
            enableAudio = hasAudio,
            onEvent = { event -> handleRecordingEvent(event) },
        )

        if (!started) {
            audioInputManager.deactivateRouting()
            _uiState.value = _uiState.value.copy(
                statusError = "Camera is not ready yet. Please wait a moment and try again.",
            )
            pushWearState(scene = scene, phaseOverride = WearRecordingPhase.ERROR, forceImmediate = true)
            if (hasAudio) {
                audioInputManager.startLevelMonitor(viewModelScope)
            }
        }
    }

    private fun handleRecordingEvent(event: RecordingCallbackEvent) {
        when (event) {
            is RecordingCallbackEvent.Started -> {
                // Stop watch preview streaming once rolling so recording and audio have zero contention
                phoneWearSyncManager.clearPreviewRequest()
                cameraController.setPreviewFrameCallback(null)
                wearPreviewStreamer.stop()

                val scene = pendingSceneForRecording
                val currentSettings = settings.value
                if (scene != null && currentSettings.autoStopOnSilence && hasRecordAudioPermission()) {
                    val speechSec = currentSettings.estimatedDurationSeconds(
                        wordCount = scene.wordCount,
                        wpmOverride = scene.targetWpmOverride,
                    )
                    val startHoldSec = if (scene.startDirections.isNotEmpty()) {
                        currentSettings.directionDisplaySeconds
                    } else {
                        0f
                    }
                    val expectedMs = ((speechSec + startHoldSec) * 1000f).toLong()
                    val requiredSilenceMs = max(
                        (currentSettings.silenceStopSeconds * 1000f).toLong(),
                        (scene.endHoldSeconds * 1000f).toLong(),
                    )
                    activeSilenceDetector = SilenceAutoStopDetector(
                        expectedDurationMs = expectedMs,
                        requiredSilenceMs = requiredSilenceMs,
                    )
                } else {
                    activeSilenceDetector = null
                }

                _uiState.value = _uiState.value.copy(
                    isRecording = true,
                    recordingDurationMs = 0L,
                    silenceStopArmed = false,
                    silenceStopRemainingMs = null,
                    silenceStopProgress = 0f,
                    statusError = null,
                )
                pushWearState(
                    scene = scene,
                    phaseOverride = WearRecordingPhase.RECORDING,
                    forceImmediate = true,
                )
                if (scene != null && scene.startDirections.isNotEmpty()) {
                    val directionDurationMs = (currentSettings.directionDisplaySeconds * 1000L).toLong()
                    showDirectionBanner(
                        type = DirectionBannerType.START,
                        message = scene.startDirections.joinToString(" • "),
                        durationMs = directionDurationMs,
                    )
                    // Hold briefly on camera so creator performs the start direction before scrolling starts
                    startDirectionHoldJob?.cancel()
                    startDirectionHoldJob = viewModelScope.launch {
                        delay(directionDurationMs)
                        if (_uiState.value.isRecording) {
                            _uiState.value = _uiState.value.copy(isScrolling = true)
                        }
                    }
                } else {
                    _uiState.value = _uiState.value.copy(isScrolling = true)
                }
            }

            is RecordingCallbackEvent.Progress -> {
                _uiState.value = _uiState.value.copy(recordingDurationMs = event.durationMs)
                audioInputManager.updateRecordingAmplitude(event.audioAmplitude)
                pushWearState(
                    scene = pendingSceneForRecording,
                    phaseOverride = WearRecordingPhase.RECORDING,
                    forceImmediate = false,
                )

                val detector = activeSilenceDetector
                if (detector != null && _uiState.value.isRecording) {
                    when (
                        val result = detector.onAudioSample(
                            recordingDurationMs = event.durationMs,
                            audioAmplitude = event.audioAmplitude,
                            scriptReachedEnd = scriptReachedEndForRun,
                        )
                    ) {
                        SilenceAutoStopResult.Idle -> {
                            if (_uiState.value.silenceStopArmed || _uiState.value.silenceStopRemainingMs != null) {
                                _uiState.value = _uiState.value.copy(
                                    silenceStopArmed = false,
                                    silenceStopRemainingMs = null,
                                    silenceStopProgress = 0f,
                                )
                            }
                        }
                        SilenceAutoStopResult.ArmedListening -> {
                            if (!_uiState.value.silenceStopArmed || _uiState.value.silenceStopRemainingMs != null) {
                                _uiState.value = _uiState.value.copy(
                                    silenceStopArmed = true,
                                    silenceStopRemainingMs = null,
                                    silenceStopProgress = 0f,
                                )
                            }
                        }
                        is SilenceAutoStopResult.CountingDown -> {
                            _uiState.value = _uiState.value.copy(
                                silenceStopArmed = true,
                                silenceStopRemainingMs = result.remainingMs,
                                silenceStopProgress = result.progress,
                            )
                        }
                        SilenceAutoStopResult.ShouldStop -> {
                            stopRecording()
                        }
                    }
                }
            }

            is RecordingCallbackEvent.Finalized -> {
                startDirectionHoldJob?.cancel()
                audioInputManager.deactivateRouting()
                _uiState.value = _uiState.value.copy(
                    isRecording = false,
                    isScrolling = false,
                    recordingDurationMs = 0L,
                )

                val scene = pendingSceneForRecording
                val savedFileName = pendingFileName
                val savedTakeNum = pendingTakeNumber

                if (event.errorCode == VideoRecordEvent.Finalize.ERROR_NONE &&
                    scene != null &&
                    event.file.exists() &&
                    event.file.length() > 0L
                ) {
                    persistCompletedTake(
                        scene = scene,
                        file = event.file,
                        fileName = savedFileName,
                        takeNumber = savedTakeNum,
                        fallbackDurationMs = event.durationMs,
                    )
                } else {
                    runCatching { event.file.delete() }
                    val msg = event.errorMessage ?: "Recording stopped without saving (code ${event.errorCode})"
                    _uiState.value = _uiState.value.copy(statusError = msg)
                    pushWearState(scene = scene, phaseOverride = WearRecordingPhase.ERROR, forceImmediate = true)
                }

                if (hasRecordAudioPermission()) {
                    audioInputManager.startLevelMonitor(viewModelScope)
                }
            }
        }
    }

    private fun persistCompletedTake(
        scene: Scene,
        file: File,
        fileName: String,
        takeNumber: Int,
        fallbackDurationMs: Long,
    ) {
        viewModelScope.launch {
            val extractedDuration = takeStorageManager.extractDurationMs(file)
            val finalDuration = if (extractedDuration > 0L) extractedDuration else fallbackDurationMs
            val take = Take(
                id = UUID.randomUUID().toString(),
                sceneId = scene.id,
                takeNumber = takeNumber,
                displayName = fileName,
                filePath = file.absolutePath,
                durationMs = finalDuration,
                fileSizeBytes = file.length(),
                createdAtEpochMs = System.currentTimeMillis(),
            )
            sceneRepository.addTake(scene.id, take)
            _uiState.value = _uiState.value.copy(
                lastSavedTakeId = take.id,
                lastSavedTakeName = fileName,
                lastSavedDurationMs = finalDuration,
                isTakeCompleted = true,
            )
            val updatedScene = scenes.value.find { it.id == scene.id } ?: scene
            pushWearState(
                scene = updatedScene,
                phaseOverride = WearRecordingPhase.TAKE_COMPLETED,
                forceImmediate = true,
            )
            _toastMessages.tryEmit("Saved $fileName")
        }
    }

    private fun pushWearState(
        scene: Scene? = null,
        phaseOverride: WearRecordingPhase? = null,
        forceImmediate: Boolean = false,
    ) {
        val state = _uiState.value
        val resolvedScene = scene
            ?: pendingSceneForRecording
            ?: scenes.value.find { it.id == state.activeSceneId }
        val phase = phaseOverride ?: when {
            state.isCountingDown -> WearRecordingPhase.COUNTDOWN
            state.isRecording -> WearRecordingPhase.RECORDING
            state.isTakeCompleted && state.lastSavedTakeName != null -> WearRecordingPhase.TAKE_COMPLETED
            state.statusError != null -> WearRecordingPhase.ERROR
            else -> WearRecordingPhase.IDLE
        }
        val activeTakeNum = if (phase == WearRecordingPhase.RECORDING) {
            pendingTakeNumber
        } else {
            resolvedScene?.let { TakeFileNameGenerator.nextTakeNumber(it.takes) } ?: 1
        }
        phoneWearSyncManager.syncState(
            state = WearTeleprompterState(
                activeSceneId = resolvedScene?.id ?: state.activeSceneId,
                phase = phase,
                countdownRemaining = state.countdownRemaining,
                recordingDurationMs = state.recordingDurationMs,
                activeTakeNumber = activeTakeNum,
                lastSavedTakeId = state.lastSavedTakeId,
                lastSavedTakeName = state.lastSavedTakeName,
                lastSavedDurationMs = state.lastSavedDurationMs,
                errorMessage = state.statusError,
                isFrontCamera = _isFrontCamera.value,
                isPreviewStreaming = wearPreviewStreamer.isStreaming.value,
            ),
            forceImmediate = forceImmediate,
        )
    }

    private fun showDirectionBanner(
        type: DirectionBannerType,
        message: String,
        durationMs: Long = (settings.value.directionDisplaySeconds * 1000L).toLong(),
        tone: String? = null,
    ) {
        bannerJob?.cancel()
        val banner = ActiveDirectionBanner(type = type, message = message, tone = tone)
        _uiState.value = _uiState.value.copy(activeBanner = banner)
        bannerJob = viewModelScope.launch {
            delay(durationMs.coerceAtLeast(1_500L))
            if (_uiState.value.activeBanner?.id == banner.id) {
                _uiState.value = _uiState.value.copy(activeBanner = null)
            }
        }
    }

    private fun hasRecordAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            getApplication(),
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
    }

    override fun onCleared() {
        super.onCleared()
        countdownJob?.cancel()
        bannerJob?.cancel()
        startDirectionHoldJob?.cancel()
        midClipHoldJob?.cancel()
        zoomAnimationJob?.cancel()
        zoomBadgeJob?.cancel()
        activeSilenceDetector = null
        phoneWearSyncManager.clearPreviewRequest()
        cameraController.setPreviewFrameCallback(null)
        wearPreviewStreamer.release()
        cameraController.release()
        audioInputManager.stopObservingDevices()
        beeper.release()
    }
}
