package com.uppergrades.videoprodpro.wear.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.view.WindowManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GridOff
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.PhonelinkSetup
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.WavingHand
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.itemsIndexed
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.CompactButtonDefaults
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.EdgeButtonSize
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.FilledTonalIconButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButtonDefaults
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.ListHeaderDefaults
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.OutlinedButton
import androidx.wear.compose.material3.OutlinedCard
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TitleCard
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import androidx.wear.compose.material3.onehandedgesture.LocalOneHandedGestureEnabled
import androidx.wear.compose.material3.onehandedgesture.OneHandedGestureAction
import androidx.wear.compose.material3.onehandedgesture.OneHandedGestureClickIndicator
import androidx.wear.compose.material3.onehandedgesture.OneHandedGestureClickIndicatorState
import androidx.wear.compose.material3.onehandedgesture.oneHandedGesture
import androidx.wear.compose.material3.onehandedgesture.rememberOneHandedGestureConfiguration
import androidx.wear.compose.navigation3.rememberSwipeDismissableSceneStrategy
import androidx.wear.compose.ui.tooling.preview.WearPreviewDevices
import com.uppergrades.videoprodpro.shared.DirectionCueClassifier
import com.uppergrades.videoprodpro.shared.DirectionCueKind
import com.uppergrades.videoprodpro.shared.WearRecordingPhase
import com.uppergrades.videoprodpro.shared.WearSceneSummary
import com.uppergrades.videoprodpro.shared.WearTeleprompterState
import com.uppergrades.videoprodpro.wear.ui.theme.VideoProdProWearTheme
import java.util.Locale
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
data object WatchScenesRoute : NavKey

@Serializable
data class WatchPromptRoute(val sceneId: String) : NavKey

@Serializable
data class WatchPreviewRoute(val sceneId: String) : NavKey

@Serializable
data class WatchTakeCompleteRoute(val sceneId: String) : NavKey

@Composable
fun WearCompanionApp(viewModel: WearRemoteViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val previewFrameBytes by viewModel.previewFrameBytes.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val backStack = rememberNavBackStack(WatchScenesRoute)

    // Wrist haptic cues on countdown ticks, recording start, and completed takes
    LaunchedEffect(
        uiState.teleprompterState.phase,
        uiState.teleprompterState.countdownRemaining,
        uiState.teleprompterState.lastSavedTakeId,
    ) {
        when (uiState.teleprompterState.phase) {
            WearRecordingPhase.COUNTDOWN -> haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            WearRecordingPhase.RECORDING -> haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            WearRecordingPhase.TAKE_COMPLETED -> haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            else -> Unit
        }
    }

    // Once recording starts after the countdown, return from Live Preview to the Script view
    LaunchedEffect(uiState.teleprompterState.phase) {
        if (uiState.teleprompterState.phase == WearRecordingPhase.RECORDING &&
            backStack.lastOrNull() is WatchPreviewRoute
        ) {
            backStack.removeLastOrNull()
        }
    }

    // Automatically present the Reshoot / Next Scene completion screen when a take finishes
    LaunchedEffect(uiState.showTakeCompleted, uiState.activeSceneId) {
        val sceneId = uiState.activeSceneId ?: return@LaunchedEffect
        if (uiState.showTakeCompleted) {
            val top = backStack.lastOrNull()
            if (top !is WatchTakeCompleteRoute || top.sceneId != sceneId) {
                if (top is WatchTakeCompleteRoute) {
                    backStack.removeLastOrNull()
                }
                backStack.add(WatchTakeCompleteRoute(sceneId))
            }
        }
    }

    // Keep the watch prompt or preview synced if the phone switches scenes externally
    LaunchedEffect(uiState.activeSceneId) {
        val sceneId = uiState.activeSceneId ?: return@LaunchedEffect
        val top = backStack.lastOrNull()
        if (top is WatchPromptRoute && top.sceneId != sceneId) {
            backStack.removeLastOrNull()
            backStack.add(WatchPromptRoute(sceneId))
        } else if (top is WatchPreviewRoute && top.sceneId != sceneId) {
            backStack.removeLastOrNull()
            backStack.add(WatchPreviewRoute(sceneId))
        }
    }

    AppScaffold {
        NavDisplay(
            backStack = backStack,
            onBack = {
                if (backStack.size > 1) {
                    val top = backStack.lastOrNull()
                    if (top is WatchTakeCompleteRoute) {
                        viewModel.dismissCompleted()
                    }
                    backStack.removeLastOrNull()
                }
            },
            sceneStrategies = listOf(rememberSwipeDismissableSceneStrategy()),
            entryProvider = entryProvider {
                entry<WatchScenesRoute> {
                    WatchScenesScreen(
                        uiState = uiState,
                        onSelectScene = { sceneId ->
                            viewModel.selectScene(sceneId)
                            backStack.add(WatchPromptRoute(sceneId))
                        },
                        onRequestSync = { viewModel.requestSync() },
                    )
                }

                entry<WatchPromptRoute> { key ->
                    val scene = uiState.scenes.find { it.id == key.sceneId } ?: uiState.activeScene
                    WatchPromptScreen(
                        scene = scene,
                        uiState = uiState,
                        onRecordToggle = { viewModel.toggleRecord() },
                        onOpenPreview = {
                            backStack.add(WatchPreviewRoute(scene?.id ?: key.sceneId))
                        },
                        onNextScene = {
                            val nextId = viewModel.nextScene()
                            if (nextId != null) {
                                backStack.removeLastOrNull()
                                backStack.add(WatchPromptRoute(nextId))
                            }
                        },
                        onPrevScene = {
                            val prevId = viewModel.prevScene()
                            if (prevId != null) {
                                backStack.removeLastOrNull()
                                backStack.add(WatchPromptRoute(prevId))
                            }
                        },
                    )
                }

                entry<WatchPreviewRoute> { key ->
                    val scene = uiState.scenes.find { it.id == key.sceneId } ?: uiState.activeScene
                    WatchPreviewScreen(
                        scene = scene,
                        uiState = uiState,
                        previewFrameBytes = previewFrameBytes,
                        onStartPreview = { viewModel.startPreview() },
                        onStopPreview = { viewModel.stopPreview() },
                        onFlipCamera = { viewModel.flipCamera() },
                        onRecordToggle = { viewModel.toggleRecord() },
                    )
                }

                entry<WatchTakeCompleteRoute> { key ->
                    val scene = uiState.scenes.find { it.id == key.sceneId } ?: uiState.activeScene
                    WatchTakeCompleteScreen(
                        scene = scene,
                        uiState = uiState,
                        onReshoot = {
                            viewModel.reshoot()
                            replaceTopWithPrompt(backStack, key.sceneId)
                        },
                        onDiscardAndReshoot = {
                            viewModel.discardAndReshoot()
                            replaceTopWithPrompt(backStack, key.sceneId)
                        },
                        onNextScene = {
                            val nextId = viewModel.nextScene()
                            if (nextId != null) {
                                replaceTopWithPrompt(backStack, nextId)
                            } else {
                                viewModel.dismissCompleted()
                                while (backStack.size > 1) {
                                    backStack.removeLastOrNull()
                                }
                            }
                        },
                        onBackToScript = {
                            viewModel.dismissCompleted()
                            replaceTopWithPrompt(backStack, key.sceneId)
                        },
                    )
                }
            },
        )
    }
}

private fun replaceTopWithPrompt(backStack: MutableList<NavKey>, sceneId: String) {
    while (backStack.size > 1) {
        backStack.removeLastOrNull()
    }
    backStack.add(WatchPromptRoute(sceneId))
}

@Composable
fun WatchScenesScreen(
    uiState: WearUiState,
    onSelectScene: (String) -> Unit,
    onRequestSync: () -> Unit,
) {
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()

    ScreenScaffold(
        scrollState = listState,
        edgeButton = {
            EdgeButton(
                onClick = onRequestSync,
                buttonSize = EdgeButtonSize.Small,
                modifier = Modifier.scrollable(
                    state = listState,
                    orientation = Orientation.Vertical,
                    reverseDirection = true,
                    overscrollEffect = rememberOverscrollEffect(),
                ),
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Sync scripts from phone",
                    modifier = Modifier.size(ButtonDefaults.IconSize),
                )
            }
        },
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "header") {
                ListHeader(
                    transformation = SurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, transformationSpec)
                        .minimumVerticalContentPadding(ListHeaderDefaults.minimumTopListContentPadding),
                ) {
                    Text(
                        text = "Scenes",
                        textAlign = TextAlign.Center,
                    )
                }
            }

            if (!uiState.isPhoneConnected || uiState.connectionWarning != null) {
                item(key = "connection_banner") {
                    OutlinedCard(
                        onClick = onRequestSync,
                        transformation = SurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                            .minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhonelinkSetup,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(ButtonDefaults.IconSize),
                            )
                            Text(
                                text = uiState.connectionWarning
                                    ?: "Open VideoProdPro on your phone to sync scripts",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (uiState.scenes.isEmpty()) {
                item(key = "empty_state") {
                    Card(
                        onClick = onRequestSync,
                        transformation = SurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                            .minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding),
                    ) {
                        Text(
                            text = "No scripts yet",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = "Import or add scenes on your phone, then tap Refresh.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                itemsIndexed(
                    items = uiState.scenes,
                    key = { _, scene -> scene.id },
                ) { index, scene ->
                    val takeLabel = if (scene.takeCount == 0) {
                        "New"
                    } else {
                        "${scene.takeCount}T"
                    }
                    TitleCard(
                        onClick = { onSelectScene(scene.id) },
                        title = {
                            Text(
                                text = "${index + 1}. ${scene.title}",
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        time = {
                            Text(
                                text = takeLabel,
                                color = if (scene.takeCount > 0) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                            )
                        },
                        transformation = SurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                            .minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding),
                    ) {
                        Text(
                            text = scene.spokenScript.ifBlank { "(No spoken text)" },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun WatchPromptScreen(
    scene: WearSceneSummary?,
    uiState: WearUiState,
    onRecordToggle: () -> Unit,
    onOpenPreview: () -> Unit,
    onNextScene: () -> Unit,
    onPrevScene: () -> Unit,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val coroutineScope = rememberCoroutineScope()

    val remoteState = uiState.teleprompterState
    val isCountingDown = remoteState.phase == WearRecordingPhase.COUNTDOWN
    val isRecording = remoteState.phase == WearRecordingPhase.RECORDING

    // Keep watch screen awake while reading scripts or filming
    DisposableEffect(activity) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // One-handed double-pinch gesture support for hands-free Record / Stop
    val interactionSource = remember { MutableInteractionSource() }
    val gestureConfig = rememberOneHandedGestureConfiguration(
        action = OneHandedGestureAction.Primary,
        gestureId = "watch_record_toggle",
    )
    val indicatorState = remember { OneHandedGestureClickIndicatorState() }
    var hasShownGestureHint by remember { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        hasShownGestureHint = false
    }

    val paragraphs = remember(scene?.spokenScript) {
        scene?.spokenScript
            ?.split(Regex("\\n\\s*\\n"))
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?: emptyList()
    }

    val edgeColors = when {
        isRecording -> ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
            secondaryContentColor = MaterialTheme.colorScheme.onError.copy(alpha = 0.85f),
            iconColor = MaterialTheme.colorScheme.onError,
        )
        isCountingDown -> ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            secondaryContentColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
            iconColor = MaterialTheme.colorScheme.onSecondaryContainer,
        )
        else -> ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
            secondaryContentColor = MaterialTheme.colorScheme.onError.copy(alpha = 0.85f),
            iconColor = MaterialTheme.colorScheme.onError,
        )
    }

    val gestureActionLabel = when {
        isRecording -> "stop recording"
        isCountingDown -> "cancel countdown"
        else -> "start recording"
    }

    val recordActionLabel = when {
        isRecording -> "Stop • ${formatWatchDuration(remoteState.recordingDurationMs)}"
        isCountingDown -> if (remoteState.countdownRemaining > 0) {
            "Starting in ${remoteState.countdownRemaining}s"
        } else {
            "Action!"
        }
        else -> "Record"
    }

    val recordSecondaryLabel = when {
        isRecording -> "REC • Take ${remoteState.activeTakeNumber}"
        isCountingDown -> "Tap to cancel"
        else -> "Take ${scene?.nextTakeNumber ?: remoteState.activeTakeNumber}"
    }

    ScreenScaffold(
        scrollState = listState,
        edgeButton = {
            EdgeButton(
                onClick = onRecordToggle,
                colors = edgeColors,
                buttonSize = EdgeButtonSize.Medium,
                modifier = Modifier.scrollable(
                    state = listState,
                    orientation = Orientation.Vertical,
                    reverseDirection = true,
                    overscrollEffect = rememberOverscrollEffect(),
                ),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    when {
                        isRecording -> {
                            Icon(
                                imageVector = Icons.Default.Stop,
                                contentDescription = "Stop recording",
                                modifier = Modifier.size(ButtonDefaults.IconSize),
                            )
                            Text(
                                text = formatWatchDuration(remoteState.recordingDurationMs),
                                maxLines = 1,
                            )
                        }
                        isCountingDown -> {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cancel countdown",
                                modifier = Modifier.size(ButtonDefaults.IconSize),
                            )
                            Text(
                                text = if (remoteState.countdownRemaining > 0) {
                                    "${remoteState.countdownRemaining}s"
                                } else {
                                    "GO"
                                },
                                maxLines = 1,
                            )
                        }
                        else -> {
                            Icon(
                                imageVector = Icons.Default.FiberManualRecord,
                                contentDescription = "Start recording",
                                modifier = Modifier.size(ButtonDefaults.IconSize),
                            )
                            Text(
                                text = "Rec",
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        },
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "prompt_header") {
                ListHeader(
                    transformation = SurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, transformationSpec)
                        .minimumVerticalContentPadding(ListHeaderDefaults.minimumTopListContentPadding),
                ) {
                    Text(
                        text = scene?.title ?: "Teleprompter",
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            // Primary Record / Stop / Cancel control right at the top for immediate one-tap access
            item(key = "record_primary_button") {
                CompositionLocalProvider(LocalOneHandedGestureEnabled provides true) {
                    Button(
                        onClick = onRecordToggle,
                        colors = edgeColors,
                        interactionSource = interactionSource,
                        transformation = SurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                            .minimumVerticalContentPadding(ButtonDefaults.minimumVerticalListContentPadding)
                            .oneHandedGesture(
                                gestureConfiguration = gestureConfig,
                                interactionSource = interactionSource,
                                onGestureLabel = gestureActionLabel,
                                onGestureAvailable = {
                                    if (!hasShownGestureHint) {
                                        hasShownGestureHint = true
                                        coroutineScope.launch { indicatorState.showIndicator() }
                                    }
                                },
                                onGesture = onRecordToggle,
                            ),
                        icon = {
                            Icon(
                                imageVector = when {
                                    isRecording -> Icons.Default.Stop
                                    isCountingDown -> Icons.Default.Close
                                    else -> Icons.Default.FiberManualRecord
                                },
                                contentDescription = gestureActionLabel,
                                modifier = Modifier.size(ButtonDefaults.IconSize),
                            )
                        },
                        secondaryLabel = {
                            Text(
                                text = recordSecondaryLabel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    ) {
                        OneHandedGestureClickIndicator(
                            gestureConfiguration = gestureConfig,
                            state = indicatorState,
                        ) {
                            Text(
                                text = recordActionLabel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            if (remoteState.phase == WearRecordingPhase.ERROR && !remoteState.errorMessage.isNullOrBlank()) {
                item(key = "error_card") {
                    OutlinedCard(
                        transformation = SurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                            .minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding),
                    ) {
                        Text(
                            text = remoteState.errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            if (scene != null && scene.startDirections.isNotEmpty()) {
                val startText = scene.startDirections.joinToString(" • ")
                item(key = "start_directions") {
                    OutlinedCard(
                        transformation = SurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                            .minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            WearDirectionCueIcons(
                                message = startText,
                                tint = MaterialTheme.colorScheme.secondary,
                            )
                            Text(
                                text = "START",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                        Text(
                            text = startText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            if (paragraphs.isEmpty()) {
                item(key = "empty_script") {
                    Card(
                        transformation = SurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                            .minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding),
                    ) {
                        Text(
                            text = "(No spoken script in this scene)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                itemsIndexed(
                    items = paragraphs,
                    key = { index, _ -> "para_${scene?.id}_$index" },
                ) { _, paragraph ->
                    Card(
                        transformation = SurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                            .minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding),
                    ) {
                        Text(
                            text = paragraph,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            if (scene != null && scene.endDirections.isNotEmpty()) {
                val endText = scene.endDirections.joinToString(" • ")
                item(key = "end_directions") {
                    OutlinedCard(
                        transformation = SurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                            .minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            WearDirectionCueIcons(
                                message = endText,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "END",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Text(
                            text = endText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            // Shot Preview launcher right under the script for framing & starting the countdown
            item(key = "preview_shot_button") {
                FilledTonalButton(
                    onClick = onOpenPreview,
                    enabled = !isRecording && !isCountingDown,
                    label = {
                        Text(
                            text = "Preview Shot",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    secondaryLabel = {
                        Text(
                            text = "Frame & record",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Videocam,
                            contentDescription = "Open live camera preview",
                            modifier = Modifier.size(ButtonDefaults.IconSize),
                        )
                    },
                    transformation = SurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, transformationSpec)
                        .minimumVerticalContentPadding(ButtonDefaults.minimumVerticalListContentPadding),
                )
            }

            if (!isRecording && !isCountingDown && (uiState.hasPrevScene || uiState.hasNextScene)) {
                item(key = "scene_nav") {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                            .minimumVerticalContentPadding(ButtonDefaults.minimumVerticalListContentPadding),
                    ) {
                        if (uiState.hasPrevScene) {
                            OutlinedButton(
                                onClick = onPrevScene,
                                label = {
                                    Text(
                                        text = "Prev",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                icon = {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Previous scene",
                                        modifier = Modifier.size(CompactButtonDefaults.SmallIconSize),
                                    )
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (uiState.hasNextScene) {
                            FilledTonalButton(
                                onClick = onNextScene,
                                label = {
                                    Text(
                                        text = "Next",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                icon = {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = "Next scene",
                                        modifier = Modifier.size(CompactButtonDefaults.SmallIconSize),
                                    )
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WatchTakeCompleteScreen(
    scene: WearSceneSummary?,
    uiState: WearUiState,
    onReshoot: () -> Unit,
    onDiscardAndReshoot: () -> Unit,
    onNextScene: () -> Unit,
    onBackToScript: () -> Unit,
) {
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val coroutineScope = rememberCoroutineScope()

    val remoteState = uiState.teleprompterState
    val nextTakeNumber = (scene?.nextTakeNumber ?: (remoteState.activeTakeNumber + 1))

    val interactionSource = remember { MutableInteractionSource() }
    val gestureConfig = rememberOneHandedGestureConfiguration(
        action = OneHandedGestureAction.Primary,
        gestureId = "watch_complete_next",
    )
    val indicatorState = remember { OneHandedGestureClickIndicatorState() }
    var hasShownGestureHint by remember { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        hasShownGestureHint = false
    }

    ScreenScaffold(
        scrollState = listState,
        edgeButton = {
            EdgeButton(
                onClick = onBackToScript,
                buttonSize = EdgeButtonSize.Small,
                modifier = Modifier.scrollable(
                    state = listState,
                    orientation = Orientation.Vertical,
                    reverseDirection = true,
                    overscrollEffect = rememberOverscrollEffect(),
                ),
            ) {
                Text(
                    text = "Script",
                    maxLines = 1,
                )
            }
        },
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "complete_header") {
                ListHeader(
                    transformation = SurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, transformationSpec)
                        .minimumVerticalContentPadding(ListHeaderDefaults.minimumTopListContentPadding),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(CompactButtonDefaults.SmallIconSize),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Take Saved • ${formatWatchDuration(remoteState.lastSavedDurationMs)}")
                    }
                }
            }

            item(key = "next_scene_btn") {
                CompositionLocalProvider(LocalOneHandedGestureEnabled provides true) {
                    Button(
                        onClick = onNextScene,
                        interactionSource = interactionSource,
                        transformation = SurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                            .minimumVerticalContentPadding(ButtonDefaults.minimumVerticalListContentPadding)
                            .oneHandedGesture(
                                gestureConfiguration = gestureConfig,
                                interactionSource = interactionSource,
                                onGestureLabel = if (uiState.hasNextScene) "move to next scene" else "finish scenes",
                                onGestureAvailable = {
                                    if (!hasShownGestureHint) {
                                        hasShownGestureHint = true
                                        coroutineScope.launch { indicatorState.showIndicator() }
                                    }
                                },
                                onGesture = onNextScene,
                            ),
                        secondaryLabel = if (uiState.hasNextScene && uiState.nextSceneTitle != null) {
                            {
                                Text(
                                    text = uiState.nextSceneTitle.orEmpty(),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        } else {
                            null
                        },
                        icon = {
                            Icon(
                                imageVector = if (uiState.hasNextScene) {
                                    Icons.AutoMirrored.Filled.ArrowForward
                                } else {
                                    Icons.Default.CheckCircle
                                },
                                contentDescription = if (uiState.hasNextScene) "Move to next scene" else "All scenes done",
                                modifier = Modifier.size(ButtonDefaults.IconSize),
                            )
                        },
                    ) {
                        OneHandedGestureClickIndicator(
                            gestureConfiguration = gestureConfig,
                            state = indicatorState,
                        ) {
                            Text(
                                text = if (uiState.hasNextScene) "Next Scene" else "All Done",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            item(key = "reshoot_keep") {
                FilledTonalButton(
                    onClick = onReshoot,
                    label = {
                        Text(
                            text = "Reshoot",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    secondaryLabel = {
                        Text(
                            text = "Keep & Take $nextTakeNumber",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Replay,
                            contentDescription = "Reshoot keeping previous take",
                            modifier = Modifier.size(ButtonDefaults.IconSize),
                        )
                    },
                    transformation = SurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, transformationSpec)
                        .minimumVerticalContentPadding(ButtonDefaults.minimumVerticalListContentPadding),
                )
            }

            item(key = "discard_reshoot") {
                OutlinedButton(
                    onClick = onDiscardAndReshoot,
                    label = {
                        Text(
                            text = "Discard & Reshoot",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    secondaryLabel = {
                        Text(
                            text = "Delete take & retry",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Discard take and reshoot",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(ButtonDefaults.IconSize),
                        )
                    },
                    transformation = SurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, transformationSpec)
                        .minimumVerticalContentPadding(ButtonDefaults.minimumVerticalListContentPadding),
                )
            }

            item(key = "saved_summary") {
                Card(
                    transformation = SurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, transformationSpec)
                        .minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding),
                ) {
                    Text(
                        text = remoteState.lastSavedTakeName ?: scene?.title ?: "Saved take",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun WatchPreviewScreen(
    scene: WearSceneSummary?,
    uiState: WearUiState,
    previewFrameBytes: ByteArray?,
    onStartPreview: () -> Unit,
    onStopPreview: () -> Unit,
    onFlipCamera: () -> Unit,
    onRecordToggle: () -> Unit,
    previewBitmapOverride: ImageBitmap? = null,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val coroutineScope = rememberCoroutineScope()

    val remoteState = uiState.teleprompterState
    val isCountingDown = remoteState.phase == WearRecordingPhase.COUNTDOWN
    val isRecording = remoteState.phase == WearRecordingPhase.RECORDING
    val isFrontCamera = remoteState.isFrontCamera

    var fillScreen by remember { mutableStateOf(false) }
    var showGrid by remember { mutableStateOf(true) }

    // Keep watch screen awake while framing the shot
    DisposableEffect(activity) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Start live camera preview stream on entry / resume, stop immediately on leave / screen-off
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        if (!isRecording) {
            onStartPreview()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        onStopPreview()
    }
    DisposableEffect(Unit) {
        onDispose {
            onStopPreview()
        }
    }

    val decodedBitmap = remember(previewFrameBytes) {
        previewFrameBytes?.let { bytes ->
            runCatching {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        }
    }
    val displayBitmap = previewBitmapOverride ?: decodedBitmap

    // One-handed double-pinch gesture support for hands-free Record / Cancel from the preview
    val interactionSource = remember { MutableInteractionSource() }
    val gestureConfig = rememberOneHandedGestureConfiguration(
        action = OneHandedGestureAction.Primary,
        gestureId = "watch_preview_record",
    )
    val indicatorState = remember { OneHandedGestureClickIndicatorState() }
    var hasShownGestureHint by remember { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        hasShownGestureHint = false
    }

    val edgeColors = when {
        isCountingDown -> ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            secondaryContentColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
            iconColor = MaterialTheme.colorScheme.onSecondaryContainer,
        )
        else -> ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
            secondaryContentColor = MaterialTheme.colorScheme.onError.copy(alpha = 0.85f),
            iconColor = MaterialTheme.colorScheme.onError,
        )
    }

    val gestureActionLabel = when {
        isRecording -> "stop recording"
        isCountingDown -> "cancel countdown"
        else -> "start countdown and record"
    }

    val gridColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.30f)
    val eyelineColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
    val overlayPillBg = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.78f)
    val overlayButtonColors = IconButtonDefaults.filledTonalIconButtonColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.78f),
        contentColor = MaterialTheme.colorScheme.onSurface,
    )

    ScreenScaffold {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            if (displayBitmap != null) {
                Image(
                    bitmap = displayBitmap,
                    contentDescription = "Live phone camera preview",
                    contentScale = if (fillScreen) ContentScale.Crop else ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable { fillScreen = !fillScreen },
                )

                if (showGrid) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        val thirdW = w / 3f
                        val thirdH = h / 3f
                        val stroke = 1.dp.toPx()

                        // Rule of thirds lines
                        drawLine(gridColor, Offset(thirdW, 0f), Offset(thirdW, h), stroke)
                        drawLine(gridColor, Offset(thirdW * 2f, 0f), Offset(thirdW * 2f, h), stroke)
                        drawLine(gridColor, Offset(0f, thirdH), Offset(w, thirdH), stroke)
                        drawLine(gridColor, Offset(0f, thirdH * 2f), Offset(w, thirdH * 2f), stroke)

                        // Center eye-line tick on upper third
                        val tickHalf = 10.dp.toPx()
                        drawLine(
                            color = eyelineColor,
                            start = Offset(w / 2f - tickHalf, thirdH),
                            end = Offset(w / 2f + tickHalf, thirdH),
                            strokeWidth = 2.dp.toPx(),
                        )
                    }
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 24.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                    Text(
                        text = uiState.connectionWarning ?: "Connecting preview…",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Top compact camera & framing cue pill (clear of TimeText)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 24.dp, start = 28.dp, end = 28.dp)
                    .background(overlayPillBg, CircleShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                val startDirection = scene?.startDirections?.firstOrNull()
                if (!startDirection.isNullOrBlank()) {
                    WearDirectionCueIcons(
                        message = startDirection,
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                }
                Text(
                    text = buildString {
                        append(if (isFrontCamera) "Front" else "Rear")
                        append(" • ")
                        append(if (fillScreen) "Fill" else "Fit")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }

            // Left equator button: toggle Rule-of-Thirds grid
            FilledTonalIconButton(
                onClick = { showGrid = !showGrid },
                colors = overlayButtonColors,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 6.dp)
                    .size(36.dp),
            ) {
                Icon(
                    imageVector = if (showGrid) Icons.Default.GridOn else Icons.Default.GridOff,
                    contentDescription = if (showGrid) "Hide framing grid" else "Show framing grid",
                    modifier = Modifier.size(CompactButtonDefaults.SmallIconSize),
                )
            }

            // Right equator button: Flip Front / Rear camera
            FilledTonalIconButton(
                onClick = onFlipCamera,
                enabled = !isRecording && !isCountingDown,
                colors = overlayButtonColors,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 6.dp)
                    .size(36.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Cameraswitch,
                    contentDescription = if (isFrontCamera) "Switch to rear camera" else "Switch to front camera",
                    modifier = Modifier.size(CompactButtonDefaults.SmallIconSize),
                )
            }

            // Center live countdown overlay when Record is tapped from Preview
            if (isCountingDown) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(84.dp)
                        .background(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
                            shape = CircleShape,
                        ),
                ) {
                    Text(
                        text = if (remoteState.countdownRemaining > 0) {
                            remoteState.countdownRemaining.toString()
                        } else {
                            "GO"
                        },
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                }
            }

            // Bottom Record / Cancel EdgeButton — clicking starts the countdown on the phone
            CompositionLocalProvider(LocalOneHandedGestureEnabled provides true) {
                EdgeButton(
                    onClick = onRecordToggle,
                    colors = edgeColors,
                    buttonSize = EdgeButtonSize.Medium,
                    interactionSource = interactionSource,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .oneHandedGesture(
                            gestureConfiguration = gestureConfig,
                            interactionSource = interactionSource,
                            onGestureLabel = gestureActionLabel,
                            onGestureAvailable = {
                                if (!hasShownGestureHint) {
                                    hasShownGestureHint = true
                                    coroutineScope.launch { indicatorState.showIndicator() }
                                }
                            },
                            onGesture = onRecordToggle,
                        ),
                ) {
                    OneHandedGestureClickIndicator(
                        gestureConfiguration = gestureConfig,
                        state = indicatorState,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            when {
                                isRecording -> {
                                    Icon(
                                        imageVector = Icons.Default.Stop,
                                        contentDescription = "Stop recording",
                                        modifier = Modifier.size(ButtonDefaults.IconSize),
                                    )
                                    Text(
                                        text = formatWatchDuration(remoteState.recordingDurationMs),
                                        maxLines = 1,
                                    )
                                }
                                isCountingDown -> {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Cancel countdown",
                                        modifier = Modifier.size(ButtonDefaults.IconSize),
                                    )
                                    Text(
                                        text = if (remoteState.countdownRemaining > 0) {
                                            "${remoteState.countdownRemaining}s"
                                        } else {
                                            "GO"
                                        },
                                        maxLines = 1,
                                    )
                                }
                                else -> {
                                    Icon(
                                        imageVector = Icons.Default.FiberManualRecord,
                                        contentDescription = "Start countdown and record",
                                        modifier = Modifier.size(ButtonDefaults.IconSize),
                                    )
                                    Text(
                                        text = "Rec",
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WearDirectionCueIcons(
    message: String,
    tint: androidx.compose.ui.graphics.Color,
) {
    val cue = remember(message) { DirectionCueClassifier.classify(message) }
    val faceIcon = if (cue.isSmiling) Icons.Default.Mood else Icons.Default.Face
    val iconSize = CompactButtonDefaults.SmallIconSize

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        when (cue.kind) {
            DirectionCueKind.LOOK_LEFT -> {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Look left", tint = tint, modifier = Modifier.size(iconSize))
                Icon(faceIcon, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
            }
            DirectionCueKind.LOOK_RIGHT -> {
                Icon(faceIcon, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Look right", tint = tint, modifier = Modifier.size(iconSize))
            }
            DirectionCueKind.LOOK_UP -> {
                Icon(Icons.Default.ArrowUpward, contentDescription = "Look up", tint = tint, modifier = Modifier.size(iconSize))
                Icon(faceIcon, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
            }
            DirectionCueKind.LOOK_DOWN -> {
                Icon(faceIcon, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
                Icon(Icons.Default.ArrowDownward, contentDescription = "Look down", tint = tint, modifier = Modifier.size(iconSize))
            }
            DirectionCueKind.LOOK_CAMERA -> {
                Icon(faceIcon, contentDescription = "Look at camera", tint = tint, modifier = Modifier.size(iconSize))
                Icon(Icons.Default.CenterFocusStrong, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
            }
            DirectionCueKind.SMILE -> Icon(Icons.Default.Mood, contentDescription = "Smile", tint = tint, modifier = Modifier.size(iconSize))
            DirectionCueKind.GESTURE -> Icon(Icons.Default.WavingHand, contentDescription = "Gesture", tint = tint, modifier = Modifier.size(iconSize))
            DirectionCueKind.NOD -> {
                Icon(faceIcon, contentDescription = "Nod", tint = tint, modifier = Modifier.size(iconSize))
                Icon(Icons.Default.SwapVert, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
            }
            DirectionCueKind.LEAN_IN -> {
                Icon(Icons.Default.ZoomIn, contentDescription = "Lean in", tint = tint, modifier = Modifier.size(iconSize))
                Icon(faceIcon, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
            }
            DirectionCueKind.STEP_BACK -> {
                Icon(faceIcon, contentDescription = "Step back", tint = tint, modifier = Modifier.size(iconSize))
                Icon(Icons.Default.ZoomOut, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
            }
            DirectionCueKind.HOLD_PAUSE -> Icon(Icons.Default.Timer, contentDescription = "Hold", tint = tint, modifier = Modifier.size(iconSize))
            DirectionCueKind.GENERIC -> Icon(Icons.Default.Flag, contentDescription = "Direction", tint = tint, modifier = Modifier.size(iconSize))
        }
    }
}

internal fun formatWatchDuration(durationMs: Long): String {
    val totalSeconds = (durationMs.coerceAtLeast(0L) / 1000L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private val PreviewSampleScenes = listOf(
    WearSceneSummary(
        id = "s1",
        title = "Scene 1 - Intro",
        spokenScript = "Hey everyone, welcome back to the studio!\n\nToday we are testing hands-free teleprompter filming from our Wear OS watch.",
        startDirections = listOf("Look left off-camera, then smile into the lens"),
        endDirections = listOf("Hold smile for 2 seconds"),
        takeCount = 1,
        nextTakeNumber = 2,
    ),
    WearSceneSummary(
        id = "s2",
        title = "Scene 2 - Demo",
        spokenScript = "Tap record on your wrist, read your lines naturally, and move straight to the next scene.",
        takeCount = 0,
        nextTakeNumber = 1,
    ),
)

@WearPreviewDevices
@Composable
private fun WatchScenesScreenPreview() {
    VideoProdProWearTheme {
        AppScaffold {
            WatchScenesScreen(
                uiState = WearUiState(
                    isPhoneConnected = true,
                    scenes = PreviewSampleScenes,
                    selectedSceneId = "s1",
                ),
                onSelectScene = {},
                onRequestSync = {},
            )
        }
    }
}

@WearPreviewDevices
@Composable
private fun WatchPromptScreenPreview() {
    VideoProdProWearTheme {
        AppScaffold {
            WatchPromptScreen(
                scene = PreviewSampleScenes.first(),
                uiState = WearUiState(
                    isPhoneConnected = true,
                    scenes = PreviewSampleScenes,
                    selectedSceneId = "s1",
                ),
                onRecordToggle = {},
                onOpenPreview = {},
                onNextScene = {},
                onPrevScene = {},
            )
        }
    }
}

@WearPreviewDevices
@Composable
private fun WatchPreviewScreenPreview() {
    val sampleBitmap = remember { createPreviewSampleBitmap() }
    VideoProdProWearTheme {
        AppScaffold {
            WatchPreviewScreen(
                scene = PreviewSampleScenes.first(),
                uiState = WearUiState(
                    isPhoneConnected = true,
                    scenes = PreviewSampleScenes,
                    selectedSceneId = "s1",
                    teleprompterState = WearTeleprompterState(
                        activeSceneId = "s1",
                        phase = WearRecordingPhase.IDLE,
                        isFrontCamera = false,
                        isPreviewStreaming = true,
                    ),
                ),
                previewFrameBytes = null,
                onStartPreview = {},
                onStopPreview = {},
                onFlipCamera = {},
                onRecordToggle = {},
                previewBitmapOverride = sampleBitmap,
            )
        }
    }
}

@WearPreviewDevices
@Composable
private fun WatchPreviewCountdownPreview() {
    val sampleBitmap = remember { createPreviewSampleBitmap() }
    VideoProdProWearTheme {
        AppScaffold {
            WatchPreviewScreen(
                scene = PreviewSampleScenes.first(),
                uiState = WearUiState(
                    isPhoneConnected = true,
                    scenes = PreviewSampleScenes,
                    selectedSceneId = "s1",
                    teleprompterState = WearTeleprompterState(
                        activeSceneId = "s1",
                        phase = WearRecordingPhase.COUNTDOWN,
                        countdownRemaining = 3,
                        isFrontCamera = false,
                        isPreviewStreaming = true,
                    ),
                ),
                previewFrameBytes = null,
                onStartPreview = {},
                onStopPreview = {},
                onFlipCamera = {},
                onRecordToggle = {},
                previewBitmapOverride = sampleBitmap,
            )
        }
    }
}

private fun createPreviewSampleBitmap(): ImageBitmap {
    val bmp = Bitmap.createBitmap(180, 320, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bmp)
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    // Studio backdrop
    paint.color = android.graphics.Color.rgb(28, 36, 52)
    canvas.drawRect(0f, 0f, 180f, 320f, paint)
    // Subtle key light glow
    paint.color = android.graphics.Color.rgb(46, 62, 88)
    canvas.drawCircle(90f, 110f, 82f, paint)
    // Subject silhouette (head + shoulders framed on upper third)
    paint.color = android.graphics.Color.rgb(180, 198, 224)
    canvas.drawCircle(90f, 112f, 28f, paint)
    canvas.drawOval(34f, 148f, 146f, 260f, paint)
    return bmp.asImageBitmap()
}

@WearPreviewDevices
@Composable
private fun WatchTakeCompleteScreenPreview() {
    VideoProdProWearTheme {
        AppScaffold {
            WatchTakeCompleteScreen(
                scene = PreviewSampleScenes.first(),
                uiState = WearUiState(
                    isPhoneConnected = true,
                    scenes = PreviewSampleScenes,
                    selectedSceneId = "s1",
                    teleprompterState = WearTeleprompterState(
                        activeSceneId = "s1",
                        phase = WearRecordingPhase.TAKE_COMPLETED,
                        lastSavedTakeId = "t1",
                        lastSavedTakeName = "Scene 1 - Intro.mp4",
                        lastSavedDurationMs = 24_000L,
                    ),
                    showTakeCompleted = true,
                ),
                onReshoot = {},
                onDiscardAndReshoot = {},
                onNextScene = {},
                onBackToScript = {},
            )
        }
    }
}
