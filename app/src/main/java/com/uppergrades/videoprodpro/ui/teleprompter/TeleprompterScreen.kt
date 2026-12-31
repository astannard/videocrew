package com.uppergrades.videoprodpro.ui.teleprompter

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.compose.CameraXViewfinder
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BluetoothAudio
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.HeadsetMic
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material.icons.filled.WavingHand
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uppergrades.videoprodpro.camera.AudioInputOption
import com.uppergrades.videoprodpro.camera.MicConnectionType
import com.uppergrades.videoprodpro.data.TeleprompterSettings
import com.uppergrades.videoprodpro.data.TimelineAction
import com.uppergrades.videoprodpro.data.TimelineActionType
import com.uppergrades.videoprodpro.domain.ScriptReaderFormatter
import com.uppergrades.videoprodpro.domain.TakeFileNameGenerator
import com.uppergrades.videoprodpro.shared.DirectionCueClassifier
import com.uppergrades.videoprodpro.shared.DirectionCueKind
import com.uppergrades.videoprodpro.shared.WearCommand
import com.uppergrades.videoprodpro.shared.WearCommandResult
import com.uppergrades.videoprodpro.ui.components.StudioProgressBar
import com.uppergrades.videoprodpro.ui.components.StudioSlider
import com.uppergrades.videoprodpro.ui.takes.formatDuration
import com.uppergrades.videoprodpro.ui.theme.DirectionCueViolet
import com.uppergrades.videoprodpro.ui.theme.DirectionEndCyan
import com.uppergrades.videoprodpro.ui.theme.DirectionStartAmber
import com.uppergrades.videoprodpro.ui.theme.DirectionTagStyle
import com.uppergrades.videoprodpro.ui.theme.StudioRecordRed
import com.uppergrades.videoprodpro.ui.theme.StudioTertiary
import com.uppergrades.videoprodpro.ui.theme.ProdProTheme
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private const val FILMING_SWAP_MS = 200
private val filmingSwapEnter = fadeIn(tween(FILMING_SWAP_MS)) + expandVertically(tween(FILMING_SWAP_MS))
private val filmingSwapExit = fadeOut(tween(FILMING_SWAP_MS)) + shrinkVertically(tween(FILMING_SWAP_MS))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeleprompterScreen(
    sceneId: String,
    onBack: () -> Unit,
    onOpenTakes: (String) -> Unit,
    onAssembleScene: (String) -> Unit = {},
    viewModel: TeleprompterViewModel = viewModel(),
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current

    // Keep shot switching in-place so the CameraX viewfinder stays live with zero freeze or rebind
    var activeSceneId by rememberSaveable(sceneId) { mutableStateOf(sceneId) }

    val scenes by viewModel.scenes.collectAsStateWithLifecycle()
    val sceneIndex = scenes.indexOfFirst { it.id == activeSceneId }
    val scene = scenes.getOrNull(sceneIndex)
    val nextShotScene = remember(scenes, sceneIndex) {
        if (sceneIndex < 0) null else scenes.getOrNull(sceneIndex + 1)
    }
    val isEndOfMultiShotGroup = remember(scene, nextShotScene) {
        scene?.parentSceneTitle != null && nextShotScene?.parentSceneTitle != scene.parentSceneTitle
    }
    val currentGroup = remember(scenes, activeSceneId) {
        if (scenes.isEmpty()) null else ScriptReaderFormatter.resolveSceneGroup(scenes, activeSceneId)
    }
    val allGroupShotsFilmed = remember(currentGroup) {
        currentGroup != null && currentGroup.shots.isNotEmpty() &&
            currentGroup.filmedShotCount == currentGroup.shots.size
    }
    val showAssembleCta = scene != null &&
        scene.takes.isNotEmpty() &&
        (nextShotScene == null || isEndOfMultiShotGroup)
    val nextSceneActionLabel = remember(scene, nextShotScene, isEndOfMultiShotGroup) {
        when {
            nextShotScene == null || isEndOfMultiShotGroup -> null
            scene?.parentSceneTitle != null && nextShotScene.parentSceneTitle == scene.parentSceneTitle -> "Next Shot →"
            nextShotScene.shotNumber != null -> "Next Shot →"
            else -> "Next Scene →"
        }
    }
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val activeWalkInSeconds by viewModel.activeWalkInSeconds.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val surfaceRequest by viewModel.cameraController.surfaceRequest.collectAsStateWithLifecycle()
    val cameraError by viewModel.cameraController.cameraError.collectAsStateWithLifecycle()
    val availableMics by viewModel.availableMics.collectAsStateWithLifecycle()
    val selectedMic by viewModel.selectedMic.collectAsStateWithLifecycle()
    val audioLevel by viewModel.audioLevel.collectAsStateWithLifecycle()
    val isWatchConnected by viewModel.isWatchConnected.collectAsStateWithLifecycle()
    val isFrontCamera by viewModel.isFrontCamera.collectAsStateWithLifecycle()
    val isWatchPreviewStreaming by viewModel.isWatchPreviewStreaming.collectAsStateWithLifecycle()
    val zoomRatio by viewModel.zoomRatio.collectAsStateWithLifecycle()
    val isExposureLocked by viewModel.isExposureWhiteBalanceLocked.collectAsStateWithLifecycle()
    val isSunlightMode by viewModel.isSunlightMode.collectAsStateWithLifecycle()
    val showFramingGrid by viewModel.showFramingGrid.collectAsStateWithLifecycle()

    var showSettingsSheet by remember { mutableStateOf(false) }
    var showMicSheet by remember { mutableStateOf(false) }
    var isLandscapePreferred by remember { mutableStateOf(false) }
    var assistCoachMessage by remember { mutableStateOf<String?>(null) }
    var showStopTakeDialog by remember { mutableStateOf(false) }
    var showFilmingSpeed by remember { mutableStateOf(false) }

    // From the countdown until the take ends, only the script, directions and take controls stay on screen.
    val isFilming = uiState.isCountingDown || uiState.isStartingTake || uiState.isRecording

    // Setup controls and filming controls swap with one short, shared fade. Nothing here runs mid-take.
    val setupControlsAlpha by animateFloatAsState(
        targetValue = if (isFilming) 0f else 1f,
        animationSpec = tween(FILMING_SWAP_MS),
        label = "setupControlsAlpha",
    )
    // Moves with the top bar, so the script slides up smoothly instead of jumping.
    val scriptTopInset by animateDpAsState(
        targetValue = if (isFilming) WindowInsets.statusBars.asPaddingValues().calculateTopPadding() else 0.dp,
        animationSpec = tween(FILMING_SWAP_MS),
        label = "scriptTopInset",
    )

    // A tick on each countdown number. None at zero: the camera is about to roll.
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(uiState.isCountingDown, uiState.countdownRemaining) {
        if (uiState.isCountingDown && uiState.countdownRemaining > 0) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    LaunchedEffect(isFilming) {
        if (isFilming) {
            showSettingsSheet = false
            showMicSheet = false
            assistCoachMessage = null
        } else {
            showFilmingSpeed = false
        }
    }

    // The take can also end by itself (silence auto-stop, watch remote) while the question is open.
    LaunchedEffect(uiState.isRecording) {
        if (!uiState.isRecording) showStopTakeDialog = false
    }

    // Back never ends a take without asking. During the countdown it just cancels the countdown.
    BackHandler(enabled = uiState.isRecording || uiState.isCountingDown) {
        if (uiState.isRecording) {
            showStopTakeDialog = true
        } else {
            viewModel.cancelCountdown()
        }
    }

    LaunchedEffect(assistCoachMessage) {
        if (assistCoachMessage != null) {
            delay(2800L)
            assistCoachMessage = null
        }
    }

    val requiredPermissions = remember {
        arrayOf(
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.BLUETOOTH_CONNECT,
        )
    }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        hasCameraPermission = results[Manifest.permission.CAMERA] ?: hasCameraPermission
        hasAudioPermission = results[Manifest.permission.RECORD_AUDIO] ?: hasAudioPermission
        viewModel.audioInputManager.refreshDevices()
        if (hasAudioPermission) {
            viewModel.onScreenActive(hasAudioPermission = true)
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission || !hasAudioPermission) {
            permissionLauncher.launch(requiredPermissions)
        }
    }

    // Keep screen awake during filming and manage default-vertical + landscape support
    DisposableEffect(activity) {
        val originalBrightness = activity?.window?.attributes?.screenBrightness
            ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            activity?.window?.let { win ->
                val attrs = win.attributes
                attrs.screenBrightness = originalBrightness
                win.attributes = attrs
            }
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            viewModel.onScreenInactive()
        }
    }

    // Outdoor Sunlight Mode: boost display brightness to maximum while filming outdoors
    DisposableEffect(activity, isSunlightMode) {
        val win = activity?.window
        if (win != null) {
            val attrs = win.attributes
            attrs.screenBrightness = if (isSunlightMode) {
                WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
            } else {
                WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
            win.attributes = attrs
        }
        onDispose {}
    }

    // Apply orientation preference (default vertical; support landscape; lock while filming)
    LaunchedEffect(isLandscapePreferred, uiState.isRecording, uiState.isCountingDown) {
        val act = activity ?: return@LaunchedEffect
        act.requestedOrientation = when {
            uiState.isRecording || uiState.isCountingDown -> ActivityInfo.SCREEN_ORIENTATION_LOCKED
            isLandscapePreferred -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            else -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }

    LaunchedEffect(hasAudioPermission) {
        viewModel.onScreenActive(hasAudioPermission)
    }

    LaunchedEffect(hasCameraPermission, settings.mirrorFrontRecording, isFrontCamera, lifecycleOwner) {
        if (hasCameraPermission) {
            viewModel.bindCamera(
                lifecycleOwner = lifecycleOwner,
                mirrorFrontRecording = settings.mirrorFrontRecording,
                useFrontCamera = isFrontCamera,
            )
        }
    }

    // Report active scene to the connected Wear OS companion watch
    LaunchedEffect(scene?.id) {
        scene?.let { viewModel.setActiveScene(it) }
    }

    // Execute remote record / reshoot / scene-switch commands from Wear OS
    LaunchedEffect(sceneId) {
        viewModel.wearCommands.collect { incoming ->
            val command = incoming.command
            // MainActivity deletes takes, so it works from every screen
            if (command is WearCommand.DiscardTake) return@collect
            val allScenes = viewModel.scenes.value
            val state = viewModel.uiState.value
            val isRolling = state.isRecording || state.isCountingDown || state.isStartingTake
            val currentIdx = allScenes.indexOfFirst { it.id == activeSceneId }
            when (command) {
                is WearCommand.SelectScene -> {
                    if (isRolling) {
                        incoming.reply(WearCommandResult.BUSY)
                    } else if (allScenes.any { it.id == command.sceneId }) {
                        activeSceneId = command.sceneId
                        incoming.reply(WearCommandResult.DONE)
                    } else {
                        incoming.reply(WearCommandResult.DIFFERENT_SHOT)
                    }
                }
                WearCommand.NextScene -> {
                    if (!isRolling && currentIdx >= 0) {
                        val nextIdx = (currentIdx + 1).coerceAtMost(allScenes.lastIndex)
                        activeSceneId = allScenes[nextIdx].id
                        incoming.reply(WearCommandResult.DONE)
                    } else {
                        incoming.reply(WearCommandResult.BUSY)
                    }
                }
                WearCommand.PrevScene -> {
                    if (!isRolling && currentIdx > 0) {
                        activeSceneId = allScenes[currentIdx - 1].id
                        incoming.reply(WearCommandResult.DONE)
                    } else {
                        incoming.reply(WearCommandResult.BUSY)
                    }
                }
                else -> {
                    val currentScene = allScenes.getOrNull(currentIdx)
                    val watchSceneId = incoming.watchSceneId
                    when {
                        currentScene == null -> incoming.reply(WearCommandResult.BUSY)
                        // The watch opened framing for another shot: go to that shot
                        command == WearCommand.StartPreview && !isRolling &&
                            watchSceneId != null && watchSceneId != activeSceneId &&
                            allScenes.any { it.id == watchSceneId } -> {
                            activeSceneId = watchSceneId
                            incoming.reply(WearCommandResult.DONE)
                        }
                        !wearCommandFitsShot(command, watchSceneId, activeSceneId, isRolling) -> {
                            incoming.reply(WearCommandResult.DIFFERENT_SHOT)
                            viewModel.resendWearState()
                        }
                        else -> {
                            viewModel.handleWearCommand(currentScene, command)
                            incoming.reply(WearCommandResult.DONE)
                        }
                    }
                }
            }
        }
    }

    val scrollState = rememberScrollState()
    var exactScrollPos by remember { mutableStateOf(0f) }

    LaunchedEffect(uiState.scrollResetSignal) {
        exactScrollPos = 0f
        scrollState.scrollTo(0)
    }

    val currentSettings by rememberUpdatedState(settings)
    val currentScene by rememberUpdatedState(scene)

    // Smooth frame-rate-independent teleprompter auto-scroll (WPM-synced or manual)
    LaunchedEffect(uiState.isScrolling, scene?.id) {
        if (!uiState.isScrolling || scene == null) return@LaunchedEffect
        exactScrollPos = scrollState.value.toFloat()
        var lastFrameNanos = 0L
        while (uiState.isScrolling) {
            withFrameNanos { frameNanos ->
                if (lastFrameNanos != 0L) {
                    val deltaSec = ((frameNanos - lastFrameNanos) / 1_000_000_000.0).toFloat()
                        .coerceIn(0f, 0.1f)
                    val maxScroll = scrollState.maxValue.toFloat()
                    val activeScene = currentScene ?: scene
                    val activeSettings = currentSettings
                    if (maxScroll > 0f) {
                        val currentSpeed = if (activeSettings.syncScrollToWpm && activeScene.wordCount > 0) {
                            val expectedSec = activeSettings.estimatedDurationSeconds(
                                wordCount = activeScene.wordCount,
                                wpmOverride = activeScene.targetWpmOverride,
                            ).coerceAtLeast(1.5f)
                            (maxScroll / expectedSec).coerceIn(18f, 260f)
                        } else {
                            activeSettings.scrollSpeedPxPerSec
                        }
                        // Sync if the user manually dragged the script
                        if (kotlin.math.abs(scrollState.value - exactScrollPos) > 12f) {
                            exactScrollPos = scrollState.value.toFloat()
                        }
                        exactScrollPos = (exactScrollPos + currentSpeed * deltaSec).coerceAtMost(maxScroll)
                        scrollState.dispatchRawDelta(exactScrollPos - scrollState.value)

                        val progress = (exactScrollPos / maxScroll).coerceIn(0f, 1f)
                        viewModel.onScrollProgressChanged(
                            scene = activeScene,
                            progressFraction = progress,
                            reachedEnd = exactScrollPos >= maxScroll - 1f,
                        )
                    } else {
                        viewModel.onScrollProgressChanged(
                            scene = activeScene,
                            progressFraction = 1f,
                            reachedEnd = true,
                        )
                    }
                }
                lastFrameNanos = frameNanos
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        // 1. Full-screen Selfie CameraX Viewfinder
        if (hasCameraPermission && surfaceRequest != null) {
            CameraXViewfinder(
                surfaceRequest = surfaceRequest!!,
                contentScale = ContentScale.Crop,
                alignment = Alignment.Center,
                modifier = Modifier.fillMaxSize(),
            )
            // Optional Rule-of-Thirds Framing Grid & Eye-Line Guide Overlay
            if (showFramingGrid) {
                FramingGridOverlay(modifier = Modifier.fillMaxSize())
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF10131A)),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(24.dp),
                ) {
                    Text(
                        text = cameraError ?: "Camera & microphone permissions are needed to film.",
                        color = Color.White,
                        textAlign = TextAlign.Center,
                    )
                    if (!hasCameraPermission || !hasAudioPermission) {
                        Button(onClick = { permissionLauncher.launch(requiredPermissions) }) {
                            Text("Grant Permissions")
                        }
                    }
                }
            }
        }

        // 2. Non-overlapping HUD + Teleprompter Script + Direction Banner + Bottom Control Deck
        Column(modifier = Modifier.fillMaxSize()) {
            // 2a. Top HUD Bar (Back, Scene/Take info, Mic selector + meter, Orientation, Settings)
            val nextTakeNum = scene?.let { TakeFileNameGenerator.nextTakeNumber(it.takes) } ?: 1
            AnimatedVisibility(
                visible = !isFilming,
                enter = filmingSwapEnter,
                exit = filmingSwapExit,
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Color.Black.copy(alpha = (settings.overlayOpacity + 0.25f).coerceAtMost(0.9f)),
                            )
                            .statusBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.55f),
                        ) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.size(44.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back to scenes",
                                    tint = Color.White,
                                )
                            }
                        }

                        Spacer(Modifier.weight(1f))

                        // Connected Wear OS Watch remote badge (highlighted while live preview is streaming)
                        if (isWatchConnected || isWatchPreviewStreaming) {
                            Surface(
                                shape = CircleShape,
                                color = if (isWatchPreviewStreaming) {
                                    StudioTertiary.copy(alpha = 0.85f)
                                } else {
                                    StudioTertiary.copy(alpha = 0.22f)
                                },
                                border = BorderStroke(1.dp, StudioTertiary.copy(alpha = 0.8f)),
                                modifier = Modifier.size(36.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Watch,
                                        contentDescription = if (isWatchPreviewStreaming) {
                                            "Streaming live preview to Wear OS watch"
                                        } else {
                                            "Wear OS watch remote connected"
                                        },
                                        tint = if (isWatchPreviewStreaming) Color.Black else StudioTertiary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }

                        // Mic selector chip with live audio meter (DJI Mic USB-C / BT / Internal)
                        MicHudPill(
                            selectedMic = selectedMic,
                            audioLevel = audioLevel,
                            onClick = { showMicSheet = true },
                        )

                        // Front / Rear camera flip (useful when framing with the watch preview)
                        Surface(
                            shape = CircleShape,
                            color = if (!isFrontCamera) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                            } else {
                                Color.Black.copy(alpha = 0.55f)
                            },
                        ) {
                            IconButton(
                                onClick = { viewModel.flipCamera() },
                                enabled = !uiState.isRecording && !uiState.isCountingDown,
                                modifier = Modifier.size(44.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Cameraswitch,
                                    contentDescription = if (isFrontCamera) {
                                        "Switch to rear camera"
                                    } else {
                                        "Switch to front camera"
                                    },
                                    tint = if (!isFrontCamera) Color.Black else Color.White,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }

                        // Orientation toggle (default vertical; switch to landscape when not recording)
                        Surface(
                            shape = CircleShape,
                            color = if (isLandscapePreferred) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                            } else {
                                Color.Black.copy(alpha = 0.55f)
                            },
                        ) {
                            IconButton(
                                onClick = {
                                    if (!uiState.isRecording && !uiState.isCountingDown) {
                                        isLandscapePreferred = !isLandscapePreferred
                                    }
                                },
                                enabled = !uiState.isRecording && !uiState.isCountingDown,
                                modifier = Modifier.size(44.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ScreenRotation,
                                    contentDescription = if (isLandscapePreferred) {
                                        "Switch to portrait orientation"
                                    } else {
                                        "Switch to landscape orientation"
                                    },
                                    tint = if (isLandscapePreferred) Color.Black else Color.White,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }

                        // Settings button
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.55f),
                        ) {
                            IconButton(
                                onClick = { showSettingsSheet = true },
                                modifier = Modifier.size(44.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = "Teleprompter settings",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }

                    // 2a-bis. Filming Assist Quick Strip (Whole-Scene AE/AWB Lock, Outdoor Sunlight Mode, Framing Grid, Walk-In Hook)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Color.Black.copy(alpha = (settings.overlayOpacity + 0.22f).coerceAtMost(0.88f)),
                            )
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilmingAssistChip(
                            icon = if (isExposureLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                            label = if (isExposureLocked) "Light Locked (Scene)" else "Lock Light",
                            active = isExposureLocked,
                            activeColor = DirectionStartAmber,
                            onClick = { viewModel.toggleExposureWhiteBalanceLock() },
                        )
                        FilmingAssistChip(
                            icon = Icons.Default.WbSunny,
                            label = if (isSunlightMode) "Max Bright" else "Sunlight",
                            active = isSunlightMode,
                            activeColor = Color(0xFFFFD54F),
                            onClick = { viewModel.toggleSunlightMode() },
                        )
                        FilmingAssistChip(
                            icon = Icons.Default.GridOn,
                            label = if (showFramingGrid) "Grid On" else "Grid",
                            active = showFramingGrid,
                            activeColor = DirectionEndCyan,
                            onClick = { viewModel.toggleFramingGrid() },
                        )
                        val walkInSec = activeWalkInSeconds
                        val walkInLabel = if (walkInSec <= 0f) {
                            "Walk-In"
                        } else {
                            val formatted = if (walkInSec % 1f == 0f) {
                                "${walkInSec.toInt()}s"
                            } else {
                                String.format(Locale.US, "%.1fs", walkInSec)
                            }
                            "Walk-In $formatted"
                        }
                        FilmingAssistChip(
                            icon = Icons.AutoMirrored.Filled.DirectionsWalk,
                            label = walkInLabel,
                            active = walkInSec > 0f,
                            activeColor = Color(0xFF4ADE80),
                            onClick = {
                                val presets = listOf(0f, 1.5f, 2f, 3f)
                                val nextWalkIn = presets.firstOrNull { it > walkInSec + 0.05f } ?: 0f
                                viewModel.cycleWalkInHookSeconds()
                                assistCoachMessage = if (nextWalkIn <= 0f) {
                                    "Walk-In off for this shot — starts straight on your lines."
                                } else {
                                    val nextText = if (nextWalkIn % 1f == 0f) {
                                        "${nextWalkIn.toInt()}s"
                                    } else {
                                        String.format(Locale.US, "%.1fs", nextWalkIn)
                                    }
                                    "Walk-In $nextText for this shot only: records an empty intro frame for 3D titles behind you, then cues you to step in."
                                }
                            },
                        )
                        val autoStopEnabled = settings.autoStopOnSilence
                        val silenceSecLabel = if (settings.silenceStopSeconds % 1f == 0f) {
                            "${settings.silenceStopSeconds.toInt()}s"
                        } else {
                            String.format(Locale.US, "%.1fs", settings.silenceStopSeconds)
                        }
                        FilmingAssistChip(
                            icon = Icons.Default.Mic,
                            label = if (autoStopEnabled) "Auto-Stop $silenceSecLabel" else "Auto-Stop",
                            active = autoStopEnabled,
                            activeColor = DirectionCueViolet,
                            onClick = {
                                val nextEnabled = !autoStopEnabled
                                viewModel.updateAutoStopOnSilence(nextEnabled)
                                assistCoachMessage = if (nextEnabled) {
                                    "Auto-Stop on: stops recording hands-free after $silenceSecLabel of silence at the end of your script."
                                } else {
                                    "Auto-Stop off — tap Stop when you finish your take."
                                }
                            },
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = assistCoachMessage != null && !uiState.isRecording,
                enter = fadeIn() + slideInVertically { -it / 2 },
                exit = fadeOut() + slideOutVertically { -it / 2 },
            ) {
                assistCoachMessage?.let { coachText ->
                    Surface(
                        color = Color(0xFF101824).copy(alpha = 0.90f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .clickable { assistCoachMessage = null },
                    ) {
                        Text(
                            text = coachText,
                            color = Color.White.copy(alpha = 0.92f),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
            }

            // 2b. Middle Stage: Teleprompter Script anchored cleanly at the top near the camera lens,
            //     and Direction Banners / Zoom / Silence / Countdown anchored cleanly BELOW the script
            //     so no box ever obscures the spoken lines while filming.
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                if (scene != null) {
                    val headerTitle = remember(scene.title, scene.parentSceneTitle) {
                        val parent = scene.parentSceneTitle?.takeIf { it.isNotBlank() }
                        if (parent != null) {
                            val distinct = ScriptReaderFormatter.distinctShotLabel(scene.title, parent)
                            if (distinct != null) "$parent · $distinct" else parent
                        } else {
                            scene.title
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(if (isLandscapePreferred) 0.72f else 0.64f)
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = (settings.overlayOpacity + 0.25f).coerceAtMost(0.9f)),
                                        Color.Black.copy(alpha = settings.overlayOpacity),
                                        Color.Transparent,
                                    ),
                                ),
                            )
                            .padding(top = scriptTopInset)
                            .padding(horizontal = 20.dp, vertical = 8.dp)
                            .clickable(
                                enabled = !uiState.isCountingDown,
                                onClick = { viewModel.toggleScrolling(scene) },
                            ),
                    ) {
                        // Setup header. While filming, the same details move to the bottom deck.
                        AnimatedVisibility(
                            visible = !isFilming,
                            enter = filmingSwapEnter,
                            exit = filmingSwapExit,
                        ) {
                            Column {
                                // Pinned Scene / Shot / Take / Recording header right above the eye-line
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = headerTitle,
                                        color = Color.White.copy(alpha = 0.88f),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (uiState.isScrolling) {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = DirectionEndCyan.copy(alpha = 0.22f),
                                            border = BorderStroke(1.dp, DirectionEndCyan.copy(alpha = 0.65f)),
                                        ) {
                                            Text(
                                                text = "REHEARSE",
                                                color = DirectionEndCyan,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                    if (scene.shotNumber != null && scene.totalShotsInScene != null) {
                                        Text(
                                            text = "Shot ${scene.shotNumber}/${scene.totalShotsInScene}",
                                            color = StudioTertiary,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                    Text(
                                        text = "Take $nextTakeNum",
                                        color = MaterialTheme.colorScheme.primary,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }

                                // Eye-line focal guide near the top lens area
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(2.dp)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                )

                                Spacer(Modifier.height(8.dp))
                            }
                        }

                        val scriptBlocks = remember(scene.id, scene.spokenScript, scene.timelineActions) {
                            buildScriptDisplayBlocks(scene.spokenScript, scene.timelineActions)
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .clipToBounds()
                                .verticalScroll(scrollState),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (scriptBlocks.isEmpty()) {
                                Text(
                                    text = "(No spoken script for this scene)",
                                    color = Color.White,
                                    fontSize = settings.fontSizeSp.sp,
                                    lineHeight = (settings.fontSizeSp * 1.4f).sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            } else {
                                scriptBlocks.forEach { block ->
                                    when (block) {
                                        is ScriptDisplayBlock.SpokenText -> {
                                            Text(
                                                text = block.text,
                                                color = Color.White,
                                                fontSize = settings.fontSizeSp.sp,
                                                lineHeight = (settings.fontSizeSp * 1.4f).sp,
                                                fontWeight = FontWeight.Medium,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                        is ScriptDisplayBlock.InlineCue -> {
                                            InlineScriptCueChip(action = block.action)
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(200.dp))
                        }
                    }
                }

                // Non-overlapping Direction Banner + Live Zoom / Silence Auto-Stop HUD (below script)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val showZoomPill = kotlin.math.abs(zoomRatio - 1.0f) >= 0.05f || uiState.activeZoomCueLabel != null
                    val showSilencePill = uiState.isRecording && settings.autoStopOnSilence &&
                        (uiState.silenceStopArmed || uiState.silenceStopRemainingMs != null)
                    if (showZoomPill || showSilencePill) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (showZoomPill) {
                                LiveZoomPill(
                                    zoomRatio = zoomRatio,
                                    activeLabel = uiState.activeZoomCueLabel,
                                    canReset = !uiState.isRecording && !uiState.isCountingDown,
                                    onReset = { viewModel.resetZoomToDefault(scene) },
                                )
                            }
                            if (showSilencePill) {
                                SilenceAutoStopPill(
                                    remainingMs = uiState.silenceStopRemainingMs,
                                    progress = uiState.silenceStopProgress,
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = uiState.activeBanner != null,
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut(),
                    ) {
                        uiState.activeBanner?.let { banner ->
                            DirectionTopBanner(banner = banner)
                        }
                    }
                }

                // Countdown Overlay with Audible Beep & Cancel button (positioned cleanly in lower-middle)
                androidx.compose.animation.AnimatedVisibility(
                    visible = uiState.isCountingDown,
                    enter = scaleIn() + fadeIn(),
                    exit = scaleOut() + fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 12.dp, start = 16.dp, end = 16.dp),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.72f),
                            border = BorderStroke(3.dp, MaterialTheme.colorScheme.primary),
                            modifier = Modifier.size(112.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                AnimatedContent(
                                    targetState = uiState.countdownRemaining,
                                    transitionSpec = {
                                        (fadeIn(tween(150)) + scaleIn(tween(200), initialScale = 1.3f)) togetherWith
                                            (fadeOut(tween(150)) + scaleOut(tween(200), targetScale = 0.6f)) using
                                            SizeTransform(clip = false)
                                    },
                                    contentAlignment = Alignment.Center,
                                    label = "countdownNumber",
                                ) { remaining ->
                                    Text(
                                        text = if (remaining > 0) remaining.toString() else "GO",
                                        color = Color.White,
                                        fontSize = if (remaining > 0) 54.sp else 36.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            }
                        }
                        if (scene?.startDirections?.isNotEmpty() == true) {
                            val startText = scene.startDirections.joinToString(" • ")
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = DirectionStartAmber.copy(alpha = 0.92f),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    DirectionCueIcons(
                                        message = startText,
                                        tint = Color.Black,
                                        iconSize = 18.dp,
                                    )
                                    Text(
                                        text = "UP NEXT: $startText",
                                        color = Color.Black,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color.Black.copy(alpha = 0.65f),
                        ) {
                            TextButton(onClick = { viewModel.cancelCountdown() }) {
                                Icon(Icons.Default.Close, contentDescription = null, tint = Color.White)
                                Spacer(Modifier.width(4.dp))
                                Text("Cancel", color = Color.White)
                            }
                        }
                    }
                }

                // Walk-In Hook Cue Overlay (large readable cue from across the room while camera is rolling)
                androidx.compose.animation.AnimatedVisibility(
                    visible = uiState.isRecording &&
                        uiState.walkInPhase != com.uppergrades.videoprodpro.shared.WearWalkInPhase.NONE,
                    enter = scaleIn() + fadeIn(),
                    exit = scaleOut() + fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 16.dp, start = 16.dp, end = 16.dp),
                ) {
                    val isWalkNow =
                        uiState.walkInPhase == com.uppergrades.videoprodpro.shared.WearWalkInPhase.WALK_IN_NOW
                    val bgColor = if (isWalkNow) {
                        Color(0xFF16A34A).copy(alpha = 0.96f)
                    } else {
                        DirectionStartAmber.copy(alpha = 0.95f)
                    }
                    val contentColor = if (isWalkNow) Color.White else Color.Black
                    val remainingLabel = String.format(
                        Locale.US,
                        "%.1fs",
                        (uiState.walkInRemainingMs / 1000f).coerceAtLeast(0f),
                    )
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = bgColor,
                        border = BorderStroke(2.5.dp, Color.White.copy(alpha = 0.85f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.DirectionsWalk,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(34.dp),
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = if (isWalkNow) {
                                        "WALK IN NOW!"
                                    } else {
                                        "STAY OUT OF FRAME • $remainingLabel"
                                    },
                                    color = contentColor,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Text(
                                    text = if (isWalkNow) {
                                        "Step onto your mark — script starts next"
                                    } else {
                                        "Recording clean opening frame for 3D hook"
                                    },
                                    color = contentColor.copy(alpha = 0.88f),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }

            // 2c. Bottom Control Deck (Error/Saved Toast + Speed Slider + Record/Scroll/Timer controls)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.82f),
                                Color.Black.copy(alpha = 0.94f),
                            ),
                        ),
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Error notice if any
                uiState.statusError?.let { error ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = StudioRecordRed.copy(alpha = 0.9f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = error,
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }

                // Pre-recording framing / start direction reminder (hidden once rolling starts)
                if (!uiState.isRecording && !uiState.isCountingDown && scene?.startDirections?.isNotEmpty() == true) {
                    val startText = scene.startDirections.joinToString(" • ")
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xCC161B26),
                        border = BorderStroke(1.dp, DirectionStartAmber.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            DirectionCueBadge(
                                message = startText,
                                accent = DirectionStartAmber,
                                compact = true,
                            )
                            Text(
                                text = startText,
                                color = Color.White,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // Saved take quick pill
                uiState.lastSavedTakeName?.let { savedName ->
                    val savedPop = remember(savedName) { Animatable(0f) }
                    LaunchedEffect(savedName) {
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        savedPop.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 400f))
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StudioTertiary.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, StudioTertiary.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { alpha = savedPop.value.coerceIn(0f, 1f) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = StudioTertiary,
                                modifier = Modifier
                                    .size(18.dp)
                                    .graphicsLayer {
                                        scaleX = savedPop.value
                                        scaleY = savedPop.value
                                    },
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Saved $savedName",
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = {
                                    viewModel.dismissSavedTakePill()
                                    onOpenTakes(activeSceneId)
                                },
                            ) {
                                Text("Review", color = StudioTertiary, fontWeight = FontWeight.Bold)
                            }
                            if (showAssembleCta) {
                                TextButton(
                                    onClick = {
                                        viewModel.dismissSavedTakePill()
                                        onAssembleScene(activeSceneId)
                                    },
                                ) {
                                    Text(
                                        text = "Assemble →",
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            } else if (nextShotScene != null && nextSceneActionLabel != null) {
                                TextButton(
                                    onClick = {
                                        viewModel.dismissSavedTakePill()
                                        activeSceneId = nextShotScene.id
                                    },
                                ) {
                                    Text(
                                        text = nextSceneActionLabel,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }

                // Quick Next Shot / Assemble bar when this shot already has a recorded take (even if saved pill was dismissed)
                if (uiState.lastSavedTakeName == null &&
                    !uiState.isRecording &&
                    !uiState.isCountingDown &&
                    scene?.takes?.isNotEmpty() == true
                ) {
                    if (showAssembleCta) {
                        val assembleSubtitle = scene.parentSceneTitle ?: scene.title
                        val statusTitle = if (allGroupShotsFilmed && (currentGroup?.shots?.size ?: 0) > 1) {
                            "All ${currentGroup?.shots?.size} shots filmed"
                        } else {
                            "Take filmed (${scene.takes.size})"
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = StudioTertiary.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, StudioTertiary.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onAssembleScene(activeSceneId) },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = statusTitle,
                                        color = StudioTertiary,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = assembleSubtitle,
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Assemble →",
                                    color = StudioTertiary,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                    } else if (nextShotScene != null && nextSceneActionLabel != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { activeSceneId = nextShotScene.id },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Take filmed (${scene.takes.size})",
                                        color = StudioTertiary,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = nextShotScene.title,
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = nextSceneActionLabel,
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                    }
                }

            // Take status while filming (kept below the script so the eyes stay near the lens)
            AnimatedVisibility(
                visible = isFilming,
                enter = filmingSwapEnter,
                exit = filmingSwapExit,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (uiState.isRecording) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(StudioRecordRed),
                        )
                        Text(
                            text = formatDuration(uiState.recordingDurationMs),
                            color = StudioRecordRed,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    Text(
                        text = if (scene?.shotNumber != null && scene.totalShotsInScene != null) {
                            "Shot ${scene.shotNumber} of ${scene.totalShotsInScene}, take $nextTakeNum"
                        } else {
                            "Take $nextTakeNum"
                        },
                        color = Color.White.copy(alpha = 0.75f),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    MicHudPill(
                        selectedMic = selectedMic,
                        audioLevel = audioLevel,
                        enabled = false,
                        onClick = {},
                    )
                }
            }

            // Live Scroll Speed Slider + WPM Sync Toggle (opened from the speed button while filming)
            AnimatedVisibility(
                visible = !isFilming || showFilmingSpeed,
                enter = filmingSwapEnter,
                exit = filmingSwapExit,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val effectiveWpm = scene?.targetWpmOverride ?: settings.targetWordsPerMinute
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (settings.syncScrollToWpm) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                        } else {
                            Color.White.copy(alpha = 0.12f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (settings.syncScrollToWpm) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                            } else {
                                Color.White.copy(alpha = 0.28f)
                            },
                        ),
                        modifier = Modifier.clickable {
                            viewModel.updateSyncScrollToWpm(!settings.syncScrollToWpm)
                        },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Speed,
                                contentDescription = "Toggle WPM speed sync",
                                tint = if (settings.syncScrollToWpm) MaterialTheme.colorScheme.primary else Color.White,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = if (settings.syncScrollToWpm) "$effectiveWpm WPM" else "Manual",
                                color = if (settings.syncScrollToWpm) MaterialTheme.colorScheme.primary else Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    StudioSlider(
                        value = settings.scrollSpeedPxPerSec,
                        onValueChange = { viewModel.updateScrollSpeed(it) },
                        valueRange = 15f..260f,
                        modifier = Modifier.weight(1f),
                    )
                    val speedMultiplier = settings.scrollSpeedPxPerSec / 90f
                    Text(
                        text = if (settings.syncScrollToWpm) "AUTO" else String.format(Locale.US, "%.1fx", speedMultiplier),
                        color = if (settings.syncScrollToWpm) MaterialTheme.colorScheme.primary else Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(42.dp),
                        textAlign = TextAlign.End,
                    )
                }
            }

            // Main action controls row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                if (isFilming) {
                    val filmingWpm = scene?.targetWpmOverride ?: settings.targetWordsPerMinute
                    FilmingDeckButton(
                        label = if (settings.syncScrollToWpm) {
                            "$filmingWpm wpm"
                        } else {
                            String.format(Locale.US, "%.1fx speed", settings.scrollSpeedPxPerSec / 90f)
                        },
                        modifier = Modifier.alpha(1f - setupControlsAlpha),
                        onClick = { showFilmingSpeed = !showFilmingSpeed },
                    )
                } else {
                    // Reset scroll to top
                    IconButton(
                        onClick = { viewModel.resetScroll(scene) },
                        enabled = !uiState.isCountingDown,
                        modifier = Modifier.alpha(setupControlsAlpha),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Replay,
                            contentDescription = "Reset script to top",
                            tint = Color.White,
                        )
                    }

                    // Rehearse (dry-run scroll without saving a take) / Pause scroll
                    val isRehearsing = uiState.isScrolling && !uiState.isRecording
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isRehearsing) {
                            DirectionEndCyan.copy(alpha = 0.24f)
                        } else {
                            Color.White.copy(alpha = 0.14f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isRehearsing) DirectionEndCyan.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.18f),
                        ),
                        modifier = Modifier
                            .alpha(setupControlsAlpha)
                            .semantics(mergeDescendants = true) {}
                            .clickable(enabled = scene != null && !uiState.isCountingDown) {
                                scene?.let { viewModel.toggleScrolling(it) }
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = if (uiState.isScrolling) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (uiState.isScrolling) "Pause script scroll" else "Rehearse script scroll",
                                tint = if (isRehearsing) DirectionEndCyan else Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = when {
                                    isRehearsing -> "Pause"
                                    else -> "Rehearse"
                                },
                                color = if (isRehearsing) DirectionEndCyan else Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                        }
                    }
                }

                // Primary Record / Stop shutter button
                Surface(
                    shape = CircleShape,
                    color = if (uiState.isRecording) StudioRecordRed.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.16f),
                    border = BorderStroke(3.dp, if (uiState.isRecording) StudioRecordRed else Color.White),
                    modifier = Modifier
                        .size(72.dp)
                        .semantics(mergeDescendants = true) {}
                        .clickable(enabled = scene != null && hasCameraPermission) {
                            scene?.let { viewModel.onRecordButtonPressed(it) }
                        },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (uiState.isRecording) {
                            Icon(
                                imageVector = Icons.Default.Stop,
                                contentDescription = "Stop recording",
                                tint = StudioRecordRed,
                                modifier = Modifier.size(34.dp),
                            )
                        } else if (uiState.isCountingDown) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cancel countdown",
                                tint = Color.White,
                                modifier = Modifier.size(30.dp),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.FiberManualRecord,
                                contentDescription = "Start recording",
                                tint = StudioRecordRed,
                                modifier = Modifier.size(54.dp),
                            )
                        }
                    }
                }

                if (isFilming) {
                    FilmingDeckButton(
                        label = if (uiState.isScrolling) "Pause text" else "Scroll text",
                        enabled = scene != null && uiState.isRecording,
                        modifier = Modifier.alpha(1f - setupControlsAlpha),
                        onClick = { scene?.let { viewModel.toggleScrolling(it) } },
                    )
                } else {
                    // Quick Pre-Film Countdown Timer badge (opens Settings)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White.copy(alpha = 0.12f),
                        modifier = Modifier
                            .alpha(setupControlsAlpha)
                            .semantics(mergeDescendants = true) {}
                            .clickable(enabled = !uiState.isRecording && !uiState.isCountingDown) {
                                showSettingsSheet = true
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Timer,
                                contentDescription = "Countdown timer",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "${settings.countdownSeconds}s",
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    // Scene Takes shortcut
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White.copy(alpha = 0.12f),
                        modifier = Modifier
                            .alpha(setupControlsAlpha)
                            .semantics(mergeDescendants = true) {}
                            .clickable(enabled = !uiState.isRecording && !uiState.isCountingDown) {
                                onOpenTakes(activeSceneId)
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Movie,
                                contentDescription = "Open takes",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "${scene?.takes?.size ?: 0}",
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
        }
    }

    if (showStopTakeDialog) {
        AlertDialog(
            onDismissRequest = { showStopTakeDialog = false },
            title = { Text("Stop and save this take?") },
            text = { Text("You're still recording. What you've filmed so far will be saved as a take.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showStopTakeDialog = false
                        viewModel.stopRecording()
                    },
                ) {
                    Text("Stop and save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showStopTakeDialog = false }) {
                    Text("Keep recording")
                }
            },
        )
    }

    if (showSettingsSheet) {
        TeleprompterSettingsSheet(
            settings = settings,
            onDismiss = { showSettingsSheet = false },
            onCountdownChange = viewModel::updateCountdownSeconds,
            walkInHookSeconds = activeWalkInSeconds,
            onWalkInHookSecondsChange = viewModel::updateWalkInHookSeconds,
            onDirectionDurationChange = viewModel::updateDirectionDisplaySeconds,
            onFontSizeChange = viewModel::updateFontSize,
            onOverlayOpacityChange = viewModel::updateOverlayOpacity,
            onMirrorChange = viewModel::updateMirrorFrontRecording,
            onSyncScrollToWpmChange = viewModel::updateSyncScrollToWpm,
            onAutoStopOnSilenceChange = viewModel::updateAutoStopOnSilence,
        )
    }

    if (showMicSheet) {
        MicSelectorSheet(
            mics = availableMics,
            selectedMic = selectedMic,
            audioLevel = audioLevel,
            onSelect = { option ->
                viewModel.selectMic(option)
                showMicSheet = false
            },
            onRefresh = { viewModel.audioInputManager.refreshDevices() },
            onDismiss = { showMicSheet = false },
        )
    }
}

@Composable
private fun DirectionTopBanner(banner: ActiveDirectionBanner) {
    val (accent, label) = when (banner.type) {
        DirectionBannerType.START -> DirectionStartAmber to "START DIRECTION"
        DirectionBannerType.CUE -> DirectionCueViolet to "CUE"
        DirectionBannerType.END -> DirectionEndCyan to "END DIRECTION"
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xEE12161F),
        border = BorderStroke(2.dp, accent),
        shadowElevation = 8.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DirectionCueBadge(
                message = banner.message,
                accent = accent,
                compact = false,
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = label,
                        color = accent,
                        style = DirectionTagStyle,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp,
                    )
                    banner.tone?.let { tone ->
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = accent.copy(alpha = 0.22f),
                        ) {
                            Text(
                                text = tone.uppercase(Locale.US),
                                color = accent,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
                Text(
                    text = banner.message,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun DirectionCueBadge(
    message: String,
    accent: Color,
    compact: Boolean = false,
) {
    Surface(
        shape = RoundedCornerShape(if (compact) 10.dp else 14.dp),
        color = accent.copy(alpha = 0.18f),
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.65f)),
    ) {
        Box(
            modifier = Modifier.padding(
                horizontal = if (compact) 8.dp else 10.dp,
                vertical = if (compact) 6.dp else 8.dp,
            ),
            contentAlignment = Alignment.Center,
        ) {
            DirectionCueIcons(
                message = message,
                tint = accent,
                iconSize = if (compact) 18.dp else 24.dp,
            )
        }
    }
}

@Composable
private fun DirectionCueIcons(
    message: String,
    tint: Color,
    iconSize: androidx.compose.ui.unit.Dp,
) {
    val cue = remember(message) { DirectionCueClassifier.classify(message) }
    val faceIcon = if (cue.isSmiling) Icons.Default.Mood else Icons.Default.Face

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        when (cue.kind) {
            DirectionCueKind.LOOK_LEFT -> {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Look left",
                    tint = tint,
                    modifier = Modifier.size(iconSize),
                )
                Icon(
                    imageVector = faceIcon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(iconSize),
                )
            }
            DirectionCueKind.LOOK_RIGHT -> {
                Icon(
                    imageVector = faceIcon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(iconSize),
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "Look right",
                    tint = tint,
                    modifier = Modifier.size(iconSize),
                )
            }
            DirectionCueKind.LOOK_UP -> {
                Icon(
                    imageVector = Icons.Default.ArrowUpward,
                    contentDescription = "Look up",
                    tint = tint,
                    modifier = Modifier.size(iconSize),
                )
                Icon(
                    imageVector = faceIcon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(iconSize),
                )
            }
            DirectionCueKind.LOOK_DOWN -> {
                Icon(
                    imageVector = faceIcon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(iconSize),
                )
                Icon(
                    imageVector = Icons.Default.ArrowDownward,
                    contentDescription = "Look down",
                    tint = tint,
                    modifier = Modifier.size(iconSize),
                )
            }
            DirectionCueKind.LOOK_CAMERA -> {
                Icon(
                    imageVector = faceIcon,
                    contentDescription = "Look into camera",
                    tint = tint,
                    modifier = Modifier.size(iconSize),
                )
                Icon(
                    imageVector = Icons.Default.CenterFocusStrong,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(iconSize * 0.85f),
                )
            }
            DirectionCueKind.SMILE -> {
                Icon(
                    imageVector = Icons.Default.Mood,
                    contentDescription = "Smile",
                    tint = tint,
                    modifier = Modifier.size(iconSize),
                )
            }
            DirectionCueKind.GESTURE -> {
                Icon(
                    imageVector = Icons.Default.WavingHand,
                    contentDescription = "Gesture",
                    tint = tint,
                    modifier = Modifier.size(iconSize),
                )
            }
            DirectionCueKind.NOD -> {
                Icon(
                    imageVector = faceIcon,
                    contentDescription = "Nod",
                    tint = tint,
                    modifier = Modifier.size(iconSize),
                )
                Icon(
                    imageVector = Icons.Default.SwapVert,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(iconSize * 0.85f),
                )
            }
            DirectionCueKind.LEAN_IN -> {
                Icon(
                    imageVector = Icons.Default.ZoomIn,
                    contentDescription = "Lean in",
                    tint = tint,
                    modifier = Modifier.size(iconSize),
                )
                Icon(
                    imageVector = faceIcon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(iconSize),
                )
            }
            DirectionCueKind.STEP_BACK -> {
                Icon(
                    imageVector = faceIcon,
                    contentDescription = "Step back",
                    tint = tint,
                    modifier = Modifier.size(iconSize),
                )
                Icon(
                    imageVector = Icons.Default.ZoomOut,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(iconSize),
                )
            }
            DirectionCueKind.HOLD_PAUSE -> {
                Icon(
                    imageVector = Icons.Default.Timer,
                    contentDescription = "Hold or pause",
                    tint = tint,
                    modifier = Modifier.size(iconSize),
                )
            }
            DirectionCueKind.GENERIC -> {
                Icon(
                    imageVector = Icons.Default.Flag,
                    contentDescription = "Direction",
                    tint = tint,
                    modifier = Modifier.size(iconSize),
                )
            }
        }
    }
}

/** Large, plain control used beside the stop button while a take is running. */
@Composable
private fun FilmingDeckButton(
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        border = BorderStroke(1.dp, Color.White.copy(alpha = if (enabled) 0.5f else 0.2f)),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = Color.White,
            disabledContentColor = Color.White.copy(alpha = 0.45f),
        ),
        contentPadding = PaddingValues(horizontal = 12.dp),
        modifier = modifier
            .widthIn(min = 112.dp)
            .heightIn(min = 56.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
        )
    }
}

@Composable
private fun FilmingAssistChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (active) activeColor.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.10f),
        border = BorderStroke(
            1.dp,
            if (active) activeColor.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.22f),
        ),
        modifier = Modifier
            .semantics(mergeDescendants = true) {}
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) activeColor else Color.White.copy(alpha = 0.88f),
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                color = if (active) activeColor else Color.White.copy(alpha = 0.90f),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun FramingGridOverlay(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val gridColor = Color.White.copy(alpha = 0.28f)
        val eyeLineColor = DirectionEndCyan.copy(alpha = 0.55f)
        val stroke = 1.dp.toPx()

        // Rule-of-thirds vertical lines
        val x1 = size.width / 3f
        val x2 = size.width * 2f / 3f
        drawLine(gridColor, Offset(x1, 0f), Offset(x1, size.height), strokeWidth = stroke)
        drawLine(gridColor, Offset(x2, 0f), Offset(x2, size.height), strokeWidth = stroke)

        // Rule-of-thirds horizontal lines
        val y1 = size.height / 3f
        val y2 = size.height * 2f / 3f
        drawLine(gridColor, Offset(0f, y1), Offset(size.width, y1), strokeWidth = stroke)
        drawLine(gridColor, Offset(0f, y2), Offset(size.width, y2), strokeWidth = stroke)

        // Upper-third Eye-Line guide & center crosshair for consistent eye height across 1.0x <-> 1.5x cuts
        val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
        drawLine(
            color = eyeLineColor,
            start = Offset(size.width * 0.2f, y1),
            end = Offset(size.width * 0.8f, y1),
            strokeWidth = 1.8.dp.toPx(),
            pathEffect = dash,
        )
        val centerX = size.width / 2f
        val tick = 10.dp.toPx()
        drawLine(
            color = eyeLineColor,
            start = Offset(centerX, y1 - tick),
            end = Offset(centerX, y1 + tick),
            strokeWidth = 1.8.dp.toPx(),
        )
    }
}

@Composable
private fun MicHudPill(
    selectedMic: AudioInputOption?,
    audioLevel: Float,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val isExternal = selectedMic?.isExternal == true
    val accent = if (isExternal) StudioTertiary else Color.White
    val shortLabel = when {
        selectedMic == null -> "Mic"
        selectedMic.isDjiLikely -> "DJI Mic"
        selectedMic.connectionType == MicConnectionType.USB -> "USB Mic"
        selectedMic.connectionType == MicConnectionType.BLUETOOTH_LE ||
            selectedMic.connectionType == MicConnectionType.BLUETOOTH_SCO -> "BT Mic"
        selectedMic.connectionType == MicConnectionType.WIRED -> "Wired"
        else -> "Phone"
    }
    val clampedLevel = audioLevel.coerceIn(0f, 1f)
    val segmentCount = 8
    val litSegments = (clampedLevel * segmentCount).roundToInt().coerceIn(0, segmentCount)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.Black.copy(alpha = 0.65f),
        border = BorderStroke(
            1.dp,
            when {
                clampedLevel > 0.88f -> StudioRecordRed.copy(alpha = 0.9f)
                isExternal -> StudioTertiary.copy(alpha = 0.85f)
                else -> Color.White.copy(alpha = 0.28f)
            },
        ),
        modifier = Modifier
            .semantics(mergeDescendants = true) {}
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = micIconFor(selectedMic?.connectionType),
                    contentDescription = "Select microphone",
                    tint = accent,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = shortLabel,
                    color = accent,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(3.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (seg in 0 until segmentCount) {
                    val isLit = seg < litSegments
                    val segColor = when {
                        !isLit -> Color.White.copy(alpha = 0.18f)
                        seg >= 7 -> StudioRecordRed
                        seg >= 5 -> DirectionStartAmber
                        else -> StudioTertiary
                    }
                    Box(
                        modifier = Modifier
                            .width(4.5.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(1.5.dp))
                            .background(segColor),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TeleprompterSettingsSheet(
    settings: TeleprompterSettings,
    onDismiss: () -> Unit,
    onCountdownChange: (Int) -> Unit,
    walkInHookSeconds: Float = 0f,
    onWalkInHookSecondsChange: (Float) -> Unit,
    onDirectionDurationChange: (Float) -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onOverlayOpacityChange: (Float) -> Unit,
    onMirrorChange: (Boolean) -> Unit,
    onSyncScrollToWpmChange: (Boolean) -> Unit,
    onAutoStopOnSilenceChange: (Boolean) -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Teleprompter Settings",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            // Adjustable Pre-Film Countdown Timer with audible beep
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Pre-Film Countdown (with beep)", fontWeight = FontWeight.SemiBold)
                    Text("${settings.countdownSeconds}s", color = MaterialTheme.colorScheme.primary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 3, 5, 10).forEach { sec ->
                        FilterChip(
                            selected = settings.countdownSeconds == sec,
                            onClick = { onCountdownChange(sec) },
                            label = { Text(if (sec == 0) "Off" else "${sec}s") },
                        )
                    }
                }
                StudioSlider(
                    value = settings.countdownSeconds.toFloat(),
                    onValueChange = { onCountdownChange(it.roundToInt()) },
                    valueRange = 0f..10f,
                    steps = 9,
                )
            }

            // Walk-In Hook Lead-In (clean opening frame + phone & Watch walk-in cue)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val walkInLabel = if (walkInHookSeconds <= 0f) {
                    "Off"
                } else {
                    String.format(Locale.US, "%.1fs", walkInHookSeconds)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Walk-In Cue for This Shot (Phone + Watch)", fontWeight = FontWeight.SemiBold)
                    Text(walkInLabel, color = MaterialTheme.colorScheme.primary)
                }
                Text(
                    text = "Records an empty opening frame for 3D hook titles, then cues you to walk into shot and protects the intro from silence trim.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0f, 1.5f, 2f, 3f).forEach { sec ->
                        val chipText = when {
                            sec <= 0f -> "Off"
                            sec % 1f == 0f -> "${sec.toInt()}s"
                            else -> String.format(Locale.US, "%.1fs", sec)
                        }
                        FilterChip(
                            selected = kotlin.math.abs(walkInHookSeconds - sec) < 0.05f,
                            onClick = { onWalkInHookSecondsChange(sec) },
                            label = { Text(chipText) },
                        )
                    }
                }
            }

            // Direction Banner Duration
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Direction Banner Duration", fontWeight = FontWeight.SemiBold)
                    Text(
                        String.format(Locale.US, "%.1fs", settings.directionDisplaySeconds),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                StudioSlider(
                    value = settings.directionDisplaySeconds,
                    onValueChange = onDirectionDurationChange,
                    valueRange = 1.5f..6.0f,
                )
            }

            // Font Size
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Script Text Size", fontWeight = FontWeight.SemiBold)
                    Text("${settings.fontSizeSp.roundToInt()} sp", color = MaterialTheme.colorScheme.primary)
                }
                StudioSlider(
                    value = settings.fontSizeSp,
                    onValueChange = onFontSizeChange,
                    valueRange = 18f..52f,
                )
            }

            // Scrim Opacity
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Script Backdrop Dimming", fontWeight = FontWeight.SemiBold)
                    Text("${(settings.overlayOpacity * 100).roundToInt()}%", color = MaterialTheme.colorScheme.primary)
                }
                StudioSlider(
                    value = settings.overlayOpacity,
                    onValueChange = onOverlayOpacityChange,
                    valueRange = 0.15f..0.80f,
                )
            }

            // Sync Scroll to Target WPM
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Sync Scroll to Target WPM (${settings.targetWordsPerMinute})", fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "Matches scroll speed to your target speaking pace",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = settings.syncScrollToWpm,
                    onCheckedChange = onSyncScrollToWpmChange,
                )
            }

            // Smart Auto-Stop on Silence
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = String.format(Locale.US, "Auto-Stop After %.1fs Silence", settings.silenceStopSeconds),
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Stops automatically when you finish speaking",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = settings.autoStopOnSilence,
                    onCheckedChange = onAutoStopOnSilenceChange,
                )
            }

            // Mirror Front Recording
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Mirror Selfie Video", fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "Matches the mirrored front-camera preview",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = settings.mirrorFrontRecording,
                    onCheckedChange = onMirrorChange,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MicSelectorSheet(
    mics: List<AudioInputOption>,
    selectedMic: AudioInputOption?,
    audioLevel: Float,
    onSelect: (AudioInputOption) -> Unit,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Microphone Input (DJI Mic Supported)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                TextButton(onClick = onRefresh) {
                    Text("Refresh")
                }
            }

            // Live level check bar
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Live Input Level — speak to verify your mic",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                StudioProgressBar(
                    progress = { audioLevel.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (audioLevel > 0.85f) StudioRecordRed else StudioTertiary,
                )
            }

            HorizontalDivider()

            mics.forEach { mic ->
                val isSelected = mic.deviceId == selectedMic?.deviceId
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(mic) },
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = micIconFor(mic.connectionType),
                            contentDescription = null,
                            tint = if (mic.isExternal) StudioTertiary else MaterialTheme.colorScheme.onSurface,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mic.name,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = buildString {
                                    append(mic.badgeLabel)
                                    if (mic.isDjiLikely) append(" • External DJI/Pro Mic Detected")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            Text(
                text = "Tip: Plug in your DJI Mic USB-C receiver for automatic 48kHz USB audio, or pair DJI Mic 2 / Mic Mini over Bluetooth and select it above.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private sealed interface ScriptDisplayBlock {
    data class SpokenText(val text: String) : ScriptDisplayBlock
    data class InlineCue(val action: TimelineAction) : ScriptDisplayBlock
}

private fun buildScriptDisplayBlocks(
    spokenScript: String,
    actions: List<TimelineAction>,
): List<ScriptDisplayBlock> {
    val trimmedScript = spokenScript.trim()
    if (trimmedScript.isEmpty() && actions.isEmpty()) return emptyList()
    if (actions.isEmpty()) return listOf(ScriptDisplayBlock.SpokenText(trimmedScript))

    val wordMatches = Regex("\\S+").findAll(spokenScript).toList()
    val sortedActions = actions.withIndex().sortedWith(
        compareBy<IndexedValue<TimelineAction>>(
            { if (it.value.endOfClip) Int.MAX_VALUE else it.value.wordIndex },
            { it.index },
        ),
    ).map { it.value }

    val blocks = mutableListOf<ScriptDisplayBlock>()
    var cursor = 0

    for (action in sortedActions) {
        val cutIndex = if (action.endOfClip || action.wordIndex >= wordMatches.size) {
            spokenScript.length
        } else {
            wordMatches[action.wordIndex.coerceAtLeast(0)].range.first
        }

        if (cutIndex > cursor) {
            val slice = spokenScript.substring(cursor, cutIndex).trim()
            if (slice.isNotEmpty()) {
                blocks.add(ScriptDisplayBlock.SpokenText(slice))
            }
            cursor = cutIndex
        }
        blocks.add(ScriptDisplayBlock.InlineCue(action))
    }

    if (cursor < spokenScript.length) {
        val tail = spokenScript.substring(cursor).trim()
        if (tail.isNotEmpty()) {
            blocks.add(ScriptDisplayBlock.SpokenText(tail))
        }
    }

    return blocks
}

@Composable
private fun InlineScriptCueChip(action: TimelineAction) {
    val (accent, badgeTag) = when {
        action.type == TimelineActionType.ZOOM || action.zoomRatio != null -> {
            val zoomStr = action.zoomRatio?.let { String.format(Locale.US, "%.1fx", it) } ?: ""
            val mode = if (action.durationMs == 0L) "PUNCH" else "ZOOM"
            StudioTertiary to "$mode $zoomStr".trim()
        }
        action.type == TimelineActionType.HOLD -> {
            DirectionEndCyan to "HOLD"
        }
        action.type == TimelineActionType.TRANSITION -> {
            val tag = action.transitionTag?.let { "<$it>" } ?: "CUT"
            DirectionCueViolet to tag
        }
        else -> {
            val tag = if (action.endOfClip) "END" else "DIR"
            DirectionStartAmber to tag
        }
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.18f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = accent.copy(alpha = 0.28f),
            ) {
                Text(
                    text = badgeTag,
                    color = accent,
                    style = DirectionTagStyle,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            Text(
                text = action.label,
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            action.tone?.let { tone ->
                Text(
                    text = tone.uppercase(Locale.US),
                    color = accent.copy(alpha = 0.9f),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun LiveZoomPill(
    zoomRatio: Float,
    activeLabel: String?,
    canReset: Boolean,
    onReset: () -> Unit,
) {
    val label = activeLabel ?: String.format(Locale.US, "ZOOM %.1fx", zoomRatio)
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color(0xDD101620),
        border = BorderStroke(1.5.dp, StudioTertiary.copy(alpha = 0.85f)),
        modifier = Modifier.clickable(enabled = canReset, onClick = onReset),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = if (zoomRatio < 1.0f) Icons.Default.ZoomOut else Icons.Default.ZoomIn,
                contentDescription = "Camera zoom",
                tint = StudioTertiary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                color = StudioTertiary,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

@Composable
private fun SilenceAutoStopPill(
    remainingMs: Long?,
    progress: Float,
) {
    val isCountingDown = remainingMs != null
    val accent = if (isCountingDown) DirectionStartAmber else StudioTertiary

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color(0xDD101620),
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.85f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Timer,
                    contentDescription = "Silence auto-stop",
                    tint = accent,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = if (isCountingDown) {
                        val sec = (remainingMs / 1000f).coerceAtLeast(0.1f)
                        String.format(Locale.US, "Silence — stopping in %.1fs", sec)
                    } else {
                        "Listening for end…"
                    },
                    color = accent,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            if (isCountingDown) {
                StudioProgressBar(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .width(150.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = accent,
                    trackColor = Color.White.copy(alpha = 0.18f),
                )
            }
        }
    }
}

private fun micIconFor(type: MicConnectionType?): ImageVector = when (type) {
    MicConnectionType.USB -> Icons.Default.Usb
    MicConnectionType.BLUETOOTH_LE,
    MicConnectionType.BLUETOOTH_SCO -> Icons.Default.BluetoothAudio
    MicConnectionType.WIRED -> Icons.Default.HeadsetMic
    MicConnectionType.BUILT_IN, null -> Icons.Default.Mic
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Preview(
    name = "Phone Teleprompter - Direction Banner",
    device = "spec:width=411dp,height=915dp,dpi=420",
    showBackground = true,
)
@Composable
private fun TeleprompterDirectionBannerPreview() {
    ProdProTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF1E2430),
                            Color(0xFF283040),
                            Color(0xFF151922),
                        ),
                    ),
                ),
        ) {
            // Teleprompter scrim & script positioned beneath the front camera lens
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.58f)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.72f),
                                Color.Black.copy(alpha = 0.45f),
                                Color.Transparent,
                            ),
                        ),
                    )
                    .padding(top = 144.dp, start = 20.dp, end = 20.dp, bottom = 16.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Scene 1 - Intro",
                        color = Color.White.copy(alpha = 0.88f),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(StudioRecordRed),
                        )
                        Text(
                            text = "00:18",
                            color = StudioRecordRed,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    Text(
                        text = "Shot 2/4",
                        color = StudioTertiary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(
                        text = "Take 2",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                )
                Spacer(Modifier.height(8.dp))
                Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Text(
                        text = "Hey everyone, welcome back to the studio! Today we are testing out a brand new way to shoot clean, confident talking-head videos without memorizing a single paragraph.\n\nNotice how the script sits right beneath the selfie camera lens, keeping your eye line natural from start to finish.",
                        color = Color.White,
                        fontSize = 26.sp,
                        lineHeight = 36.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Top HUD Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(top = 36.dp, start = 8.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.55f)) {
                    IconButton(onClick = {}, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = Color.White)
                    }
                }
                Spacer(Modifier.weight(1f))
                Surface(
                    shape = CircleShape,
                    color = StudioTertiary.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, StudioTertiary.copy(alpha = 0.7f)),
                    modifier = Modifier.size(36.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Watch,
                            contentDescription = null,
                            tint = StudioTertiary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                MicHudPill(
                    selectedMic = AudioInputOption(
                        deviceId = 1,
                        name = "DJI Mic 2",
                        connectionType = MicConnectionType.USB,
                        isExternal = true,
                        isDjiLikely = true,
                    ),
                    audioLevel = 0.62f,
                    onClick = {},
                )
            }

            // Active Non-Scrolling Direction Banner at TOP right beneath the camera lens
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 86.dp, start = 16.dp, end = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DirectionTopBanner(
                    banner = ActiveDirectionBanner(
                        type = DirectionBannerType.END,
                        message = "Look right and hold a relaxed smile for 2 seconds",
                    ),
                )
            }

            // Bottom Control Deck with pre-recording START direction preview + controls
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.85f),
                                Color.Black.copy(alpha = 0.95f),
                            ),
                        ),
                    )
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DirectionTopBanner(
                    banner = ActiveDirectionBanner(
                        type = DirectionBannerType.START,
                        message = "Look left off-camera, then turn and smile into the lens",
                    ),
                )
                DirectionTopBanner(
                    banner = ActiveDirectionBanner(
                        type = DirectionBannerType.CUE,
                        message = "Gesture slightly toward the camera",
                    ),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Speed,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    StudioSlider(
                        value = 90f,
                        onValueChange = {},
                        valueRange = 15f..260f,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "1.0x",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    Icon(Icons.Default.Replay, contentDescription = null, tint = Color.White)
                    Icon(Icons.Default.Pause, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                    Surface(
                        shape = CircleShape,
                        color = StudioRecordRed.copy(alpha = 0.25f),
                        border = BorderStroke(3.dp, StudioRecordRed),
                        modifier = Modifier.size(72.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Stop,
                                contentDescription = null,
                                tint = StudioRecordRed,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    }
                    Surface(shape = RoundedCornerShape(16.dp), color = Color.White.copy(alpha = 0.12f)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Default.Timer, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Text("3s", color = Color.White, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Surface(shape = RoundedCornerShape(16.dp), color = Color.White.copy(alpha = 0.12f)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Default.Movie, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Text("1", color = Color.White, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@Preview(
    name = "Phone Teleprompter - VPML Automation & Silence Stop",
    device = "spec:width=411dp,height=915dp,dpi=420",
    showBackground = true,
)
@Composable
private fun TeleprompterVpmlPreview() {
    val sampleActions = listOf(
        TimelineAction(
            id = "a1",
            type = TimelineActionType.DIRECTION,
            positionFraction = 0f,
            wordIndex = 0,
            label = "Look directly into the camera lens",
            tone = "confident",
        ),
        TimelineAction(
            id = "a2",
            type = TimelineActionType.ZOOM,
            positionFraction = 0.52f,
            wordIndex = 15,
            label = "Punch-in 1.5x",
            transitionTag = "punch-in",
            zoomRatio = 1.5f,
            durationMs = 0L,
        ),
        TimelineAction(
            id = "a3",
            type = TimelineActionType.TRANSITION,
            positionFraction = 0.52f,
            wordIndex = 15,
            label = "Quick 45° head snap left + point finger",
            transitionTag = "look-off",
            direction = "left",
        ),
        TimelineAction(
            id = "a4",
            type = TimelineActionType.HOLD,
            positionFraction = 1f,
            wordIndex = 25,
            label = "Hold finger point & gaze for 0.5s",
            durationMs = 500L,
            endOfClip = true,
        ),
    )
    val spoken = "If you see one plus one in a GCSE binary addition question, DO NOT write two.\n\n" +
        "Here is the exact rule the examiner is looking for..."
    val blocks = buildScriptDisplayBlocks(spoken, sampleActions)

    ProdProTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF1A202C), Color(0xFF232C3D), Color(0xFF12161F)),
                    ),
                ),
        ) {
            // Teleprompter overlay with inline non-spoken VPML cue chips
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.62f)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.78f),
                                Color.Black.copy(alpha = 0.52f),
                                Color.Transparent,
                            ),
                        ),
                    )
                    .padding(top = 180.dp, start = 20.dp, end = 20.dp, bottom = 16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    blocks.forEach { block ->
                        when (block) {
                            is ScriptDisplayBlock.SpokenText -> {
                                Text(
                                    text = block.text,
                                    color = Color.White,
                                    fontSize = 24.sp,
                                    lineHeight = 33.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            is ScriptDisplayBlock.InlineCue -> {
                                InlineScriptCueChip(action = block.action)
                            }
                        }
                    }
                }
            }

            // Top Banner + Live Auto-Zoom & Silence Auto-Stop HUD pills
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(top = 44.dp, start = 16.dp, end = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                DirectionTopBanner(
                    banner = ActiveDirectionBanner(
                        type = DirectionBannerType.CUE,
                        message = "Quick 45° head snap left + point finger",
                        tone = "energetic",
                    ),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LiveZoomPill(
                        zoomRatio = 1.5f,
                        activeLabel = "PUNCH IN 1.5x",
                        canReset = false,
                        onReset = {},
                    )
                    SilenceAutoStopPill(
                        remainingMs = 1400L,
                        progress = 0.30f,
                    )
                }
            }
        }
    }
}
