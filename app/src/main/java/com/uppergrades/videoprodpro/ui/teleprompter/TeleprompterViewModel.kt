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
import com.uppergrades.videoprodpro.shared.WearWalkInPhase
import com.uppergrades.videoprodpro.wear.IncomingWearCommand
import com.uppergrades.videoprodpro.wear.WearPreviewStreamer
import com.uppergrades.videoprodpro.wear.WearReviewFrameStreamer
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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.combine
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
    /** Countdown is over and the camera has been asked to record, but it is not rolling yet. */
    val isStartingTake: Boolean = false,
    val isRecording: Boolean = false,
    val recordingDurationMs: Long = 0L,
    val walkInPhase: WearWalkInPhase = WearWalkInPhase.NONE,
    val walkInRemainingMs: Long = 0L,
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
    /** Take stopped by the watch's Cancel Take, kept until the watch's Undo time runs out. */
    val cancelledTakeId: String? = null,
)

/**
 * Whether a watch command is about the shot the phone is on. Anything goes while a take is rolling:
 * then the command can only be about that take, and Stop must never be refused.
 */
internal fun wearCommandFitsShot(
    command: WearCommand,
    watchSceneId: String?,
    phoneSceneId: String,
    isRolling: Boolean,
): Boolean = when (command) {
    WearCommand.RecordToggle,
    WearCommand.CancelRecording,
    WearCommand.Reshoot,
    WearCommand.KeepAndRetake,
    WearCommand.RequestReviewReplay,
    -> isRolling || watchSceneId == null || watchSceneId == phoneSceneId
    else -> true
}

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
    private val wearReviewStreamer = WearReviewFrameStreamer(
        context = application,
        resolveWatchNodeId = { phoneWearSyncManager.resolveWatchNodeId() },
        onStreamingChanged = { pushWearState(forceImmediate = true) },
    )

    val scenes: StateFlow<List<Scene>> = sceneRepository.scenes
    val isWatchConnected: StateFlow<Boolean> = phoneWearSyncManager.isWatchConnected
    val wearCommands: SharedFlow<IncomingWearCommand> = phoneWearSyncManager.wearCommands
    val settings: StateFlow<TeleprompterSettings> = preferencesRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TeleprompterSettings(),
    )

    /** Walk-in lead-in for the shot on screen. It's per shot, so turning it on for one shot
     *  doesn't carry over to the next. */
    val activeWalkInSeconds: StateFlow<Float> by lazy {
        combine(_uiState, scenes) { state, list ->
            list.find { it.id == state.activeSceneId }?.walkInHookSeconds ?: 0f
        }.distinctUntilChanged().stateIn(viewModelScope, SharingStarted.Eagerly, 0f)
    }

    private fun walkInSecondsFor(scene: Scene?): Float =
        scene?.let { s -> scenes.value.find { it.id == s.id }?.walkInHookSeconds ?: s.walkInHookSeconds } ?: 0f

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
    private var walkInCueJob: Job? = null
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
    private var pendingWalkInLeadInMs: Long = 0L
    private var cancelPendingRecording: Boolean = false
    private var lastSavedTakeFile: File? = null
    private var triggeredCueIndices = mutableSetOf<Int>()
    private var triggeredActionIds = mutableSetOf<String>()
    private var triggeredZoomActionIds = mutableSetOf<String>()
    private var endDirectionShownForRun = false

    init {
        // A take can be deleted from the watch while "Saved ..." is still on screen
        viewModelScope.launch {
            scenes.collect { list ->
                val state = _uiState.value
                val takeId = state.lastSavedTakeId ?: return@collect
                val scene = list.find { it.id == state.activeSceneId } ?: return@collect
                if (scene.takes.none { it.id == takeId }) {
                    wearReviewStreamer.cancel()
                    lastSavedTakeFile = null
                    _uiState.value = state.copy(
                        lastSavedTakeId = null,
                        lastSavedTakeName = null,
                        lastSavedDurationMs = 0L,
                        isTakeCompleted = false,
                    )
                    pushWearState(forceImmediate = true)
                }
            }
        }
    }

    fun resendWearState() = pushWearState(forceImmediate = true)

    fun setActiveScene(scene: Scene) {
        val current = _uiState.value
        val changed = current.activeSceneId != scene.id
        if (changed) {
            if (!current.isRecording && !current.isCountingDown) {
                walkInCueJob?.cancel()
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
                cancelPendingRecording = false
                lastSavedTakeFile = null
                wearReviewStreamer.cancel()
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
            WearCommand.CancelRecording -> cancelActiveTakeFromWatch(scene)
            WearCommand.Reshoot -> {
                val state = _uiState.value
                if (!state.isRecording && !state.isCountingDown) {
                    wearReviewStreamer.cancel()
                    beginCountdownAndRecord(scene)
                }
            }
            WearCommand.KeepAndRetake -> {
                val state = _uiState.value
                if (!state.isRecording && !state.isCountingDown) {
                    wearReviewStreamer.cancel()
                    _uiState.value = _uiState.value.copy(
                        isTakeCompleted = false,
                        statusError = null,
                    )
                    pushWearState(scene = scene, phaseOverride = WearRecordingPhase.IDLE, forceImmediate = true)
                }
            }
            WearCommand.RequestReviewReplay -> {
                val file = lastSavedTakeFile
                if (file != null && file.exists()) {
                    wearReviewStreamer.streamTakeReview(file, _uiState.value.lastSavedDurationMs)
                }
            }
            WearCommand.EndShoot -> {
                stopWatchPreview()
                wearReviewStreamer.cancel()
                cancelCountdown()
                _uiState.value = _uiState.value.copy(
                    isTakeCompleted = false,
                    statusError = null,
                )
                pushWearState(scene = scene, phaseOverride = WearRecordingPhase.IDLE, forceImmediate = true)
            }
            WearCommand.StartPreview -> startWatchPreview()
            WearCommand.StopPreview -> stopWatchPreview()
            WearCommand.FlipCamera -> flipCamera()
            else -> Unit
        }
    }

    private fun cancelActiveTakeFromWatch(scene: Scene) {
        val state = _uiState.value
        if (state.isCountingDown) {
            cancelCountdown()
            return
        }
        if (state.isRecording) {
            // Saved, not deleted: the watch offers Undo, then asks for the take to be deleted
            cancelPendingRecording = true
            stopRecording()
        } else {
            wearReviewStreamer.cancel()
            pushWearState(scene = scene, phaseOverride = WearRecordingPhase.IDLE, forceImmediate = true)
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
        wearReviewStreamer.cancel()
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
        wearReviewStreamer.cancel()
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

    fun updateWalkInHookSeconds(seconds: Float) {
        val sceneId = _uiState.value.activeSceneId ?: return
        viewModelScope.launch {
            sceneRepository.setWalkInHookSeconds(sceneId, seconds)
            pushWearState(forceImmediate = true)
        }
    }

    fun cycleWalkInHookSeconds() {
        val presets = listOf(0f, 1.5f, 2f, 3f)
        val current = activeWalkInSeconds.value
        val next = presets.firstOrNull { it > current + 0.05f } ?: 0f
        updateWalkInHookSeconds(next)
        _toastMessages.tryEmit(
            if (next <= 0f) {
                "Walk-in off for this shot"
            } else {
                val label = if (next % 1f == 0f) "${next.toInt()}s" else String.format(Locale.US, "%.1fs", next)
                "Walk-in for this shot: $label empty frame before you walk in"
            },
        )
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
        walkInCueJob?.cancel()
        startDirectionHoldJob?.cancel()
        if (_uiState.value.isCountingDown) {
            _uiState.value = _uiState.value.copy(
                isCountingDown = false,
                countdownRemaining = 0,
                walkInPhase = WearWalkInPhase.NONE,
                walkInRemainingMs = 0L,
            )
            pushWearState(phaseOverride = WearRecordingPhase.IDLE, forceImmediate = true)
            audioInputManager.deactivateRouting()
            if (hasRecordAudioPermission()) {
                audioInputManager.startLevelMonitor(viewModelScope)
            }
        }
    }

    fun stopRecording() {
        walkInCueJob?.cancel()
        startDirectionHoldJob?.cancel()
        midClipHoldJob?.cancel()
        zoomAnimationJob?.cancel()
        activeSilenceDetector = null
        _uiState.value = _uiState.value.copy(
            isScrolling = false,
            walkInPhase = WearWalkInPhase.NONE,
            walkInRemainingMs = 0L,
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
        // The camera is about to roll: ignore a second tap on the phone or watch.
        if (_uiState.value.isStartingTake) return
        countdownJob?.cancel()
        walkInCueJob?.cancel()
        startDirectionHoldJob?.cancel()
        midClipHoldJob?.cancel()
        zoomAnimationJob?.cancel()
        triggeredCueIndices.clear()
        triggeredActionIds.clear()
        triggeredZoomActionIds.clear()
        endDirectionShownForRun = false
        scriptReachedEndForRun = false
        pendingWalkInLeadInMs = 0L
        activeSilenceDetector = null

        // Reset camera zoom to scene's starting zoom ratio for a clean take
        cameraController.setZoomImmediate(scene.initialZoomRatio ?: 1.0f)

        // Reset script back to top for a clean take
        _uiState.value = _uiState.value.copy(
            activeSceneId = scene.id,
            walkInPhase = WearWalkInPhase.NONE,
            walkInRemainingMs = 0L,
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
            cancelledTakeId = null,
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
                // Final audible go beep right before filming begins — wait for echo to decay
                // so it never bleeds into the start of the recorded audio track.
                _uiState.value = _uiState.value.copy(countdownRemaining = 0)
                pushWearState(scene = scene, phaseOverride = WearRecordingPhase.COUNTDOWN, forceImmediate = true)
                beeper.playStartBeep()
                delay(340L)
            } else {
                // Still give a quick audible start cue when timer is 0, then wait for silence
                beeper.playStartBeep()
                delay(340L)
            }

            _uiState.value = _uiState.value.copy(
                isCountingDown = false,
                countdownRemaining = 0,
                isStartingTake = true,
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
                isStartingTake = false,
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
                wearReviewStreamer.cancel()

                val scene = pendingSceneForRecording
                val currentSettings = settings.value
                val walkInHoldMs = (walkInSecondsFor(scene).coerceAtLeast(0f) * 1000f).toLong()
                val walkInGoCueMs = if (walkInHoldMs > 0L) 1_200L else 0L
                pendingWalkInLeadInMs = walkInHoldMs + walkInGoCueMs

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
                    val walkInSecTotal = pendingWalkInLeadInMs / 1000f
                    val expectedMs = ((speechSec + startHoldSec + walkInSecTotal) * 1000f).toLong()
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
                    isStartingTake = false,
                    isRecording = true,
                    recordingDurationMs = 0L,
                    walkInPhase = if (walkInHoldMs > 0L) WearWalkInPhase.HOLD_OUT_OF_FRAME else WearWalkInPhase.NONE,
                    walkInRemainingMs = walkInHoldMs,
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

                fun startPromptAndDirections() {
                    if (!_uiState.value.isRecording) return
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

                if (walkInHoldMs > 0L) {
                    walkInCueJob?.cancel()
                    walkInCueJob = viewModelScope.launch {
                        val startWallMs = System.currentTimeMillis()
                        while (_uiState.value.isRecording) {
                            val elapsed = System.currentTimeMillis() - startWallMs
                            val remaining = (walkInHoldMs - elapsed).coerceAtLeast(0L)
                            _uiState.value = _uiState.value.copy(
                                walkInPhase = WearWalkInPhase.HOLD_OUT_OF_FRAME,
                                walkInRemainingMs = remaining,
                            )
                            if (remaining <= 0L) break
                            pushWearState(
                                scene = scene,
                                phaseOverride = WearRecordingPhase.RECORDING,
                                forceImmediate = false,
                            )
                            delay(100L)
                        }
                        if (!_uiState.value.isRecording) return@launch

                        // Cue the creator to walk into frame (strong watch haptic + green banner +
                        // brief audible cue while the recording mic is temporarily muted so the beep
                        // is never recorded into the video's audio track).
                        _uiState.value = _uiState.value.copy(
                            walkInPhase = WearWalkInPhase.WALK_IN_NOW,
                            walkInRemainingMs = 0L,
                        )
                        pushWearState(
                            scene = scene,
                            phaseOverride = WearRecordingPhase.RECORDING,
                            forceImmediate = true,
                        )
                        try {
                            cameraController.setRecordingMuted(true)
                            delay(70L)
                            if (_uiState.value.isRecording) {
                                beeper.playWalkInCueBeep()
                            }
                            delay(380L)
                        } finally {
                            cameraController.setRecordingMuted(false)
                        }
                        val remainingGoBannerMs = (walkInGoCueMs - 450L).coerceAtLeast(150L)
                        delay(remainingGoBannerMs)
                        if (!_uiState.value.isRecording) return@launch

                        _uiState.value = _uiState.value.copy(
                            walkInPhase = WearWalkInPhase.NONE,
                            walkInRemainingMs = 0L,
                        )
                        pushWearState(
                            scene = scene,
                            phaseOverride = WearRecordingPhase.RECORDING,
                            forceImmediate = true,
                        )
                        startPromptAndDirections()
                    }
                } else {
                    startPromptAndDirections()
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
                walkInCueJob?.cancel()
                startDirectionHoldJob?.cancel()
                audioInputManager.deactivateRouting()
                _uiState.value = _uiState.value.copy(
                    isStartingTake = false,
                    isRecording = false,
                    isScrolling = false,
                    recordingDurationMs = 0L,
                    walkInPhase = WearWalkInPhase.NONE,
                    walkInRemainingMs = 0L,
                )

                val scene = pendingSceneForRecording
                val savedFileName = pendingFileName
                val savedTakeNum = pendingTakeNumber
                val savedWalkInLeadInMs = pendingWalkInLeadInMs
                pendingWalkInLeadInMs = 0L
                val wasCancelled = cancelPendingRecording
                cancelPendingRecording = false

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
                        walkInLeadInMs = savedWalkInLeadInMs,
                        cancelledFromWatch = wasCancelled,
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
        walkInLeadInMs: Long = 0L,
        cancelledFromWatch: Boolean = false,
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
                walkInLeadInMs = walkInLeadInMs,
            )
            sceneRepository.addTake(scene.id, take)
            if (cancelledFromWatch) {
                _uiState.value = _uiState.value.copy(
                    isTakeCompleted = false,
                    statusError = null,
                    cancelledTakeId = take.id,
                )
                pushWearState(
                    scene = scenes.value.find { it.id == scene.id } ?: scene,
                    phaseOverride = WearRecordingPhase.IDLE,
                    forceImmediate = true,
                )
                _toastMessages.tryEmit("Take cancelled from your watch")
                return@launch
            }
            _uiState.value = _uiState.value.copy(
                lastSavedTakeId = take.id,
                lastSavedTakeName = fileName,
                lastSavedDurationMs = finalDuration,
                isTakeCompleted = true,
            )
            lastSavedTakeFile = file
            val updatedScene = scenes.value.find { it.id == scene.id } ?: scene
            pushWearState(
                scene = updatedScene,
                phaseOverride = WearRecordingPhase.TAKE_COMPLETED,
                forceImmediate = true,
            )
            // Stream compact review keyframes to the watch asynchronously (never blocks Next Shot)
            wearReviewStreamer.streamTakeReview(file, finalDuration)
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
            // Only while it's rolling: afterwards the phone may have moved on to another shot
            ?: pendingSceneForRecording?.takeIf { state.isRecording || state.isStartingTake }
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
                isReviewStreaming = wearReviewStreamer.isStreaming.value,
                walkInPhase = state.walkInPhase,
                walkInRemainingMs = state.walkInRemainingMs,
                walkInLeadInSeconds = walkInSecondsFor(resolvedScene),
                cancelledTakeId = state.cancelledTakeId,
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
        walkInCueJob?.cancel()
        bannerJob?.cancel()
        startDirectionHoldJob?.cancel()
        midClipHoldJob?.cancel()
        zoomAnimationJob?.cancel()
        zoomBadgeJob?.cancel()
        activeSilenceDetector = null
        phoneWearSyncManager.clearPreviewRequest()
        cameraController.setPreviewFrameCallback(null)
        wearPreviewStreamer.release()
        wearReviewStreamer.release()
        cameraController.release()
        audioInputManager.stopObservingDevices()
        beeper.release()
    }
}
