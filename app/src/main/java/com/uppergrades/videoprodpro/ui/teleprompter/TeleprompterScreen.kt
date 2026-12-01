package com.uppergrades.videoprodpro.ui.teleprompter

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.compose.CameraXViewfinder
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BluetoothAudio
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.HeadsetMic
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
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import com.uppergrades.videoprodpro.domain.TakeFileNameGenerator
import com.uppergrades.videoprodpro.shared.DirectionCueClassifier
import com.uppergrades.videoprodpro.shared.DirectionCueKind
import com.uppergrades.videoprodpro.ui.takes.formatDuration
import com.uppergrades.videoprodpro.ui.theme.DirectionCueViolet
import com.uppergrades.videoprodpro.ui.theme.DirectionEndCyan
import com.uppergrades.videoprodpro.ui.theme.DirectionStartAmber
import com.uppergrades.videoprodpro.ui.theme.StudioRecordRed
import com.uppergrades.videoprodpro.ui.theme.StudioTertiary
import com.uppergrades.videoprodpro.ui.theme.VideoProdProTheme
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeleprompterScreen(
    sceneId: String,
    onBack: () -> Unit,
    onOpenTakes: (String) -> Unit,
    viewModel: TeleprompterViewModel = viewModel(),
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current

    val scenes by viewModel.scenes.collectAsStateWithLifecycle()
    val scene = scenes.find { it.id == sceneId }
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val surfaceRequest by viewModel.cameraController.surfaceRequest.collectAsStateWithLifecycle()
    val cameraError by viewModel.cameraController.cameraError.collectAsStateWithLifecycle()
    val availableMics by viewModel.availableMics.collectAsStateWithLifecycle()
    val selectedMic by viewModel.selectedMic.collectAsStateWithLifecycle()
    val audioLevel by viewModel.audioLevel.collectAsStateWithLifecycle()
    val isWatchConnected by viewModel.isWatchConnected.collectAsStateWithLifecycle()

    var showSettingsSheet by remember { mutableStateOf(false) }
    var showMicSheet by remember { mutableStateOf(false) }
    var isLandscapePreferred by remember { mutableStateOf(false) }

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
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            viewModel.onScreenInactive()
        }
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

    LaunchedEffect(hasCameraPermission, settings.mirrorFrontRecording, lifecycleOwner) {
        if (hasCameraPermission) {
            viewModel.bindCamera(lifecycleOwner, settings.mirrorFrontRecording)
        }
    }

    // Report active scene to the connected Wear OS companion watch
    LaunchedEffect(scene?.id) {
        scene?.let { viewModel.setActiveScene(it) }
    }

    // Execute remote record / reshoot / discard-and-reshoot commands from Wear OS
    LaunchedEffect(scene?.id) {
        viewModel.wearCommands.collect { command ->
            val currentScene = viewModel.scenes.value.find { it.id == sceneId } ?: return@collect
            viewModel.handleWearCommand(currentScene, command)
        }
    }

    val scrollState = rememberScrollState()
    var exactScrollPos by remember { mutableStateOf(0f) }

    LaunchedEffect(uiState.scrollResetSignal) {
        exactScrollPos = 0f
        scrollState.scrollTo(0)
    }

    // Smooth frame-rate-independent teleprompter auto-scroll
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
                    if (maxScroll > 0f) {
                        val currentSpeed = settings.scrollSpeedPxPerSec
                        // Sync if the user manually dragged the script
                        if (kotlin.math.abs(scrollState.value - exactScrollPos) > 12f) {
                            exactScrollPos = scrollState.value.toFloat()
                        }
                        exactScrollPos = (exactScrollPos + currentSpeed * deltaSec).coerceAtMost(maxScroll)
                        scrollState.dispatchRawDelta(exactScrollPos - scrollState.value)

                        val progress = (exactScrollPos / maxScroll).coerceIn(0f, 1f)
                        viewModel.onScrollProgressChanged(
                            scene = scene,
                            progressFraction = progress,
                            reachedEnd = exactScrollPos >= maxScroll - 1f,
                        )
                    } else {
                        viewModel.onScrollProgressChanged(
                            scene = scene,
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

        // 2. Teleprompter scrim & scrolling script positioned near the front camera lens
        if (scene != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(if (isLandscapePreferred) 0.68f else 0.58f)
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
                    .statusBarsPadding()
                    .padding(top = 60.dp, start = 20.dp, end = 20.dp, bottom = 16.dp)
                    .clickable(
                        enabled = !uiState.isCountingDown,
                        onClick = { viewModel.toggleScrolling(scene) },
                    ),
            ) {
                // Eye-line focal guide right near the top lens area
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 48.dp)
                        .height(2.dp)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .verticalScroll(scrollState),
                ) {
                    Spacer(Modifier.height(48.dp))
                    Text(
                        text = scene.spokenScript.ifBlank { "(No spoken script for this scene)" },
                        color = Color.White,
                        fontSize = settings.fontSizeSp.sp,
                        lineHeight = (settings.fontSizeSp * 1.4f).sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(220.dp))
                }
            }
        }

        // 3. Top HUD Bar (Back, Scene/Take info, Mic selector + meter, Orientation, Settings)
        val nextTakeNum = scene?.let { TakeFileNameGenerator.nextTakeNumber(it.takes) } ?: 1
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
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
                    onClick = {
                        if (uiState.isRecording) viewModel.stopRecording()
                        onBack()
                    },
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to scenes",
                        tint = Color.White,
                    )
                }
            }

            // Scene title + Take badge
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Black.copy(alpha = 0.55f),
                modifier = Modifier.weight(1f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (uiState.isRecording) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(StudioRecordRed),
                        )
                        Text(
                            text = formatDuration(uiState.recordingDurationMs),
                            color = StudioRecordRed,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = scene?.title ?: "Teleprompter",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "Take $nextTakeNum",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            // Connected Wear OS Watch remote badge
            if (isWatchConnected) {
                Surface(
                    shape = CircleShape,
                    color = StudioTertiary.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, StudioTertiary.copy(alpha = 0.7f)),
                    modifier = Modifier.size(36.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Watch,
                            contentDescription = "Wear OS watch remote connected",
                            tint = StudioTertiary,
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
                    modifier = Modifier.size(40.dp),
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
                    modifier = Modifier.size(40.dp),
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

        // 4. Non-scrolling Direction Banner at the TOP of the screen (right under the camera lens)
        AnimatedVisibility(
            visible = uiState.activeBanner != null,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 58.dp, start = 16.dp, end = 16.dp),
        ) {
            uiState.activeBanner?.let { banner ->
                DirectionTopBanner(banner = banner)
            }
        }

        // 5. Center Countdown Overlay with Audible Beep & Cancel button
        AnimatedVisibility(
            visible = uiState.isCountingDown,
            enter = scaleIn() + fadeIn(),
            exit = scaleOut() + fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.72f),
                    border = BorderStroke(3.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier.size(136.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (uiState.countdownRemaining > 0) {
                                uiState.countdownRemaining.toString()
                            } else {
                                "GO"
                            },
                            color = Color.White,
                            fontSize = if (uiState.countdownRemaining > 0) 64.sp else 40.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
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

        // 6. Bottom Control Deck (Error/Saved Toast + Speed Slider + Record/Scroll/Timer controls)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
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
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StudioTertiary.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, StudioTertiary.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = StudioTertiary,
                            modifier = Modifier.size(18.dp),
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
                                onOpenTakes(sceneId)
                            },
                        ) {
                            Text("Review", color = StudioTertiary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Live Scroll Speed Slider
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Speed,
                    contentDescription = "Scroll speed",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Slider(
                    value = settings.scrollSpeedPxPerSec,
                    onValueChange = { viewModel.updateScrollSpeed(it) },
                    valueRange = 15f..260f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                    ),
                )
                val speedMultiplier = settings.scrollSpeedPxPerSec / 90f
                Text(
                    text = String.format(Locale.US, "%.1fx", speedMultiplier),
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.width(38.dp),
                    textAlign = TextAlign.End,
                )
            }

            // Main action controls row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                // Reset scroll to top
                IconButton(
                    onClick = { viewModel.resetScroll() },
                    enabled = !uiState.isCountingDown,
                ) {
                    Icon(
                        imageVector = Icons.Default.Replay,
                        contentDescription = "Reset script to top",
                        tint = Color.White,
                    )
                }

                // Play / Pause scroll manually
                IconButton(
                    onClick = { scene?.let { viewModel.toggleScrolling(it) } },
                    enabled = scene != null && !uiState.isCountingDown,
                ) {
                    Icon(
                        imageVector = if (uiState.isScrolling) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (uiState.isScrolling) "Pause script scroll" else "Start script scroll",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp),
                    )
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

                // Quick Pre-Film Countdown Timer badge (opens Settings)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White.copy(alpha = 0.12f),
                    modifier = Modifier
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
                        .semantics(mergeDescendants = true) {}
                        .clickable(enabled = !uiState.isRecording && !uiState.isCountingDown) {
                            onOpenTakes(sceneId)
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

    if (showSettingsSheet) {
        TeleprompterSettingsSheet(
            settings = settings,
            onDismiss = { showSettingsSheet = false },
            onCountdownChange = viewModel::updateCountdownSeconds,
            onDirectionDurationChange = viewModel::updateDirectionDisplaySeconds,
            onFontSizeChange = viewModel::updateFontSize,
            onOverlayOpacityChange = viewModel::updateOverlayOpacity,
            onMirrorChange = viewModel::updateMirrorFrontRecording,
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
                Text(
                    text = label,
                    color = accent,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp,
                )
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

@Composable
private fun MicHudPill(
    selectedMic: AudioInputOption?,
    audioLevel: Float,
    onClick: () -> Unit,
) {
    val isExternal = selectedMic?.isExternal == true
    val accent = if (isExternal) StudioTertiary else Color.White

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.Black.copy(alpha = 0.6f),
        border = BorderStroke(
            1.dp,
            if (isExternal) StudioTertiary.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.25f),
        ),
        modifier = Modifier
            .semantics(mergeDescendants = true) {}
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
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
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = selectedMic?.badgeLabel ?: "Mic",
                    color = accent,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(3.dp))
            LinearProgressIndicator(
                progress = { audioLevel.coerceIn(0f, 1f) },
                modifier = Modifier
                    .width(46.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = if (audioLevel > 0.85f) StudioRecordRed else StudioTertiary,
                trackColor = Color.White.copy(alpha = 0.2f),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TeleprompterSettingsSheet(
    settings: TeleprompterSettings,
    onDismiss: () -> Unit,
    onCountdownChange: (Int) -> Unit,
    onDirectionDurationChange: (Float) -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onOverlayOpacityChange: (Float) -> Unit,
    onMirrorChange: (Boolean) -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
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
                Slider(
                    value = settings.countdownSeconds.toFloat(),
                    onValueChange = { onCountdownChange(it.roundToInt()) },
                    valueRange = 0f..10f,
                    steps = 9,
                )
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
                Slider(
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
                Slider(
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
                Slider(
                    value = settings.overlayOpacity,
                    onValueChange = onOverlayOpacityChange,
                    valueRange = 0.15f..0.80f,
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
                LinearProgressIndicator(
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
    VideoProdProTheme {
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
            Box(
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
                    .padding(top = 152.dp, start = 20.dp, end = 20.dp, bottom = 16.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                        .height(2.dp)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                )
                Column(modifier = Modifier.fillMaxSize()) {
                    Spacer(Modifier.height(24.dp))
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
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Black.copy(alpha = 0.55f),
                    modifier = Modifier.weight(1f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(StudioRecordRed),
                        )
                        Text(
                            text = "00:18",
                            color = StudioRecordRed,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Scene 1 - Intro",
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "Take 2",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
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
                    Slider(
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
