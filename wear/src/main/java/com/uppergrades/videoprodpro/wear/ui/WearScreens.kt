package com.uppergrades.videoprodpro.wear.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.automirrored.filled.Undo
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
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhonelinkSetup
import androidx.compose.material.icons.filled.PlayArrow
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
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
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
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
import androidx.wear.compose.material3.CompactButton
import androidx.wear.compose.material3.CompactButtonDefaults
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.EdgeButtonSize
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.FilledTonalIconButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButtonDefaults
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.ListHeaderDefaults
import androidx.wear.compose.material3.ListSubHeader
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
import com.uppergrades.videoprodpro.shared.WearWalkInPhase
import com.uppergrades.videoprodpro.wear.OngoingTakeNotifier
import com.uppergrades.videoprodpro.wear.openPhoneApp
import com.uppergrades.videoprodpro.wear.ui.theme.ProdProWearTheme
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
data object WatchScenesRoute : NavKey

@Serializable
data class WatchPromptRoute(val sceneId: String) : NavKey

@Serializable
data class WatchPreviewRoute(val sceneId: String) : NavKey

@Serializable
data class WatchTakeCompleteRoute(val sceneId: String, val takeId: String) : NavKey

@Serializable
data class WatchSceneCompleteRoute(val sceneTitle: String) : NavKey

@Composable
fun WearCompanionApp(viewModel: WearRemoteViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val previewFrameBytes by viewModel.previewFrameBytes.collectAsStateWithLifecycle()
    val reviewFrames by viewModel.reviewFrames.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val backStack = rememberNavBackStack(WatchScenesRoute)
    val coroutineScope = rememberCoroutineScope()
    val onOpenPhone: () -> Unit = {
        coroutineScope.launch { if (!openPhoneApp(context)) viewModel.phoneCouldNotBeOpened() }
    }

    // The recording icon on the watch face needs notifications. Ask once, when a shot is first opened.
    var hasAskedForNotifications by rememberSaveable { mutableStateOf(false) }
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {}
    val isShotOpen = backStack.lastOrNull() is WatchPromptRoute
    LaunchedEffect(isShotOpen) {
        if (isShotOpen && !hasAskedForNotifications && OngoingTakeNotifier.needsPermission(context)) {
            hasAskedForNotifications = true
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    KeepScreenOnWhileFilming(
        isRolling = uiState.teleprompterState.isRolling,
        screen = backStack.lastOrNull(),
        phase = uiState.teleprompterState.phase,
    )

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

    // Distinct strong double-pulse wrist vibration when it is time to walk into shot
    LaunchedEffect(uiState.teleprompterState.walkInPhase) {
        when (uiState.teleprompterState.walkInPhase) {
            WearWalkInPhase.HOLD_OUT_OF_FRAME -> triggerWalkInHaptic(context, walkNow = false)
            WearWalkInPhase.WALK_IN_NOW -> triggerWalkInHaptic(context, walkNow = true)
            WearWalkInPhase.NONE -> Unit
        }
    }

    // Once recording starts after countdown, move from Step 2 (Framing) into Step 3 (Recording lines)
    LaunchedEffect(uiState.teleprompterState.phase) {
        if (uiState.teleprompterState.phase == WearRecordingPhase.RECORDING &&
            backStack.lastOrNull() is WatchPreviewRoute
        ) {
            backStack.removeLastOrNull()
        }
    }

    // A take can also be started on the phone: show it, whatever the watch was showing
    LaunchedEffect(uiState.teleprompterState.isRolling, uiState.activeSceneId != null) {
        val sceneId = uiState.activeSceneId ?: return@LaunchedEffect
        val top = backStack.lastOrNull()
        if (uiState.teleprompterState.isRolling && top !is WatchPromptRoute && top !is WatchPreviewRoute) {
            replaceTopWithPrompt(backStack, sceneId)
        }
    }

    // Automatically open Step 4 (Watch Review & Decision) when a take finishes
    LaunchedEffect(uiState.showTakeCompleted, uiState.teleprompterState.lastSavedTakeId) {
        val sceneId = uiState.activeSceneId ?: return@LaunchedEffect
        val takeId = uiState.teleprompterState.lastSavedTakeId ?: return@LaunchedEffect
        if (uiState.showTakeCompleted) {
            val top = backStack.lastOrNull()
            if (top !is WatchTakeCompleteRoute || top.takeId != takeId) {
                if (top is WatchTakeCompleteRoute) {
                    backStack.removeLastOrNull()
                }
                backStack.add(WatchTakeCompleteRoute(sceneId, takeId))
            }
        }
    }

    // Keep the watch briefing or framing screen synced if the phone switches shots externally
    LaunchedEffect(uiState.activeSceneId) {
        val sceneId = uiState.activeSceneId ?: return@LaunchedEffect
        val top = backStack.lastOrNull()
        if (top is WatchPromptRoute && top.sceneId != sceneId) {
            backStack.removeLastOrNull()
            backStack.add(WatchPromptRoute(sceneId))
        } else if (top is WatchPreviewRoute && top.sceneId != sceneId) {
            backStack.removeLastOrNull()
            backStack.add(WatchPreviewRoute(sceneId))
        } else if (top is WatchTakeCompleteRoute && top.sceneId != sceneId) {
            // The phone moved on, so this review is out of date
            replaceTopWithPrompt(backStack, sceneId)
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
                        onOpenPhone = onOpenPhone,
                        onOpenRollingTake = {
                            uiState.activeSceneId?.let { backStack.add(WatchPromptRoute(it)) }
                        },
                    )
                }

                entry<WatchPromptRoute> { key ->
                    val scene = uiState.scenes.find { it.id == key.sceneId } ?: uiState.activeScene
                    WatchPromptScreen(
                        scene = scene,
                        uiState = uiState,
                        onOpenPreview = {
                            backStack.add(WatchPreviewRoute(scene?.id ?: key.sceneId))
                        },
                        onRecordToggle = { viewModel.toggleRecord() },
                        onCancelRecording = { viewModel.cancelRecording() },
                        onUndoDiscard = { viewModel.undoDiscard() },
                        onOpenPhone = onOpenPhone,
                        onEndShoot = {
                            viewModel.endShoot()
                            popToScenesHome(backStack)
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
                        onOpenPhone = onOpenPhone,
                    )
                }

                entry<WatchTakeCompleteRoute> { key ->
                    val scene = uiState.scenes.find { it.id == key.sceneId } ?: uiState.activeScene
                    WatchTakeCompleteScreen(
                        scene = scene,
                        uiState = uiState,
                        reviewFrames = reviewFrames,
                        onRetakeDiscard = {
                            viewModel.retakeDiscard(key.sceneId, key.takeId)
                            replaceTopWithPrompt(backStack, key.sceneId)
                        },
                        onRetakeKeep = {
                            viewModel.retakeKeep()
                            replaceTopWithPrompt(backStack, key.sceneId)
                        },
                        onNextShot = {
                            val nextId = viewModel.advanceToNextShotInScene()
                            if (nextId != null) {
                                replaceTopWithPrompt(backStack, nextId)
                            } else {
                                val title = uiState.activeSceneGroupTitle
                                    ?: scene?.title
                                    ?: "Scene"
                                viewModel.dismissCompleted()
                                replaceTopWithSceneComplete(backStack, title)
                            }
                        },
                        onRequestReviewReplay = { viewModel.requestReviewReplay() },
                        onOpenPhone = onOpenPhone,
                        onEndShoot = {
                            viewModel.endShoot()
                            popToScenesHome(backStack)
                        },
                    )
                }

                entry<WatchSceneCompleteRoute> { key ->
                    WatchSceneCompleteScreen(
                        sceneTitle = key.sceneTitle,
                        uiState = uiState,
                        onStartNextScene = {
                            val nextId = viewModel.startNextScene()
                            if (nextId != null) {
                                replaceTopWithPrompt(backStack, nextId)
                            } else {
                                popToScenesHome(backStack)
                            }
                        },
                        onDone = {
                            viewModel.endShoot()
                            popToScenesHome(backStack)
                        },
                    )
                }
            },
        )
    }
}

/**
 * Stops the watch sleeping for the whole of a take, and for [IDLE_SCREEN_ON_MS] on the screens
 * around it so a forgotten watch doesn't run its battery down.
 *
 * This is set once here, not on each screen: when one screen replaces another, the old one is
 * removed last, so its clean-up used to switch this off just as recording began.
 */
@Composable
private fun KeepScreenOnWhileFilming(isRolling: Boolean, screen: NavKey?, phase: WearRecordingPhase) {
    val context = LocalContext.current
    val window = remember(context) { context.findActivity()?.window }
    val isShooting = screen is WatchPromptRoute || screen is WatchPreviewRoute || screen is WatchTakeCompleteRoute
    LaunchedEffect(window, isRolling, isShooting, screen, phase) {
        if (isRolling || isShooting) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (isRolling) return@LaunchedEffect
            delay(IDLE_SCREEN_ON_MS)
        }
        window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}

private const val NO_OPEN_GROUP = ""
private const val IDLE_SCREEN_ON_MS = 5 * 60_000L

private fun popToScenesHome(backStack: MutableList<NavKey>) {
    while (backStack.size > 1) {
        backStack.removeLastOrNull()
    }
}

private fun replaceTopWithPrompt(backStack: MutableList<NavKey>, sceneId: String) {
    popToScenesHome(backStack)
    backStack.add(WatchPromptRoute(sceneId))
}

private fun replaceTopWithSceneComplete(backStack: MutableList<NavKey>, sceneTitle: String) {
    popToScenesHome(backStack)
    backStack.add(WatchSceneCompleteRoute(sceneTitle))
}

/**
 * Watch Home screen:
 * - Primary top hero button jumps straight back to where you left off ("Continue Shoot").
 * - Below it, scenes are in script order, and tapping one shows its shots.
 */
@Composable
fun WatchScenesScreen(
    uiState: WearUiState,
    onSelectScene: (String) -> Unit,
    onRequestSync: () -> Unit,
    onOpenPhone: () -> Unit = {},
    onOpenRollingTake: () -> Unit = {},
) {
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val resumeTarget = uiState.resumeScene
    val sceneGroups = uiState.sceneGroups
    // Starts on the scene being filmed; tapping a scene opens it instead
    var chosenGroupKey by rememberSaveable(resumeTarget?.id) { mutableStateOf<String?>(null) }
    val openGroupKey = chosenGroupKey
        ?: sceneGroups.find { group -> group.shots.any { it.id == resumeTarget?.id } }?.shots?.first()?.id

    // Another scene closing above can move the list, so bring the opened scene back into view
    LaunchedEffect(chosenGroupKey) {
        val groupIndex = sceneGroups.indexOfFirst { it.shots.first().id == chosenGroupKey }
        if (groupIndex < 0) return@LaunchedEffect
        val itemsAbove = 1 + // title
            (if (uiState.teleprompterState.isRolling) 1 else 0) +
            (if (uiState.warning != null || !uiState.isPhoneConnected) 1 else 0) +
            (if (resumeTarget != null) 1 else 0)
        listState.scrollToItem(itemsAbove + groupIndex)
    }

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
                        text = "VideoCrew",
                        textAlign = TextAlign.Center,
                    )
                }
            }

            if (uiState.teleprompterState.isRolling) {
                item(key = "rolling_take") {
                    val remoteState = uiState.teleprompterState
                    Button(
                        onClick = onOpenRollingTake,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                            secondaryContentColor = MaterialTheme.colorScheme.onError,
                            iconColor = MaterialTheme.colorScheme.onError,
                        ),
                        label = {
                            Text(
                                text = if (remoteState.phase == WearRecordingPhase.RECORDING) {
                                    "Recording ${formatWatchDuration(remoteState.recordingDurationMs)}"
                                } else {
                                    "Starting…"
                                },
                                maxLines = 1,
                            )
                        },
                        secondaryLabel = { Text(text = "Back to the take", maxLines = 1) },
                        icon = {
                            Icon(
                                imageVector = Icons.Default.FiberManualRecord,
                                contentDescription = null,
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
            }

            if (uiState.warning != null) {
                item(key = "warning") {
                    WatchWarningCard(
                        warning = uiState.warning,
                        onOpenPhone = onOpenPhone,
                        transformation = SurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                            .minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding),
                    )
                }
            } else if (!uiState.isPhoneConnected) {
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
                                text = "Open VideoCrew on your phone to sync scripts",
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
                // Primary easy action: resume right where the creator left off
                if (resumeTarget != null) {
                    val (shotNum, shotTotal) = uiState.shotPositionInScene
                    val resumeSubtitle = buildString {
                        if (shotTotal > 1) {
                            append("Shot $shotNum/$shotTotal • ")
                        }
                        append(resumeTarget.shotName() ?: resumeTarget.parentSceneTitle ?: resumeTarget.title)
                    }
                    item(key = "continue_shoot_hero") {
                        Button(
                            onClick = { onSelectScene(resumeTarget.id) },
                            label = {
                                Text(
                                    text = "Continue Shoot",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            secondaryLabel = {
                                Text(
                                    text = resumeSubtitle,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            icon = {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Continue shoot",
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
                }

                // Scenes in script order. With more than one, only the open scene shows its shots.
                sceneGroups.forEach { group ->
                    val groupKey = group.shots.first().id
                    val isOpen = sceneGroups.size == 1 || groupKey == openGroupKey
                    val groupTitle = group.groupTitle
                        ?: if (sceneGroups.size == 1) "Pick a shot" else "Single shots"
                    if (sceneGroups.size == 1) {
                        item(key = "group_$groupKey") {
                            ListSubHeader(
                                transformation = SurfaceTransformation(transformationSpec),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .transformedHeight(this, transformationSpec)
                                    .minimumVerticalContentPadding(ListHeaderDefaults.minimumTopListContentPadding),
                            ) {
                                Text(text = groupTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    } else {
                        item(key = "group_$groupKey") {
                            FilledTonalButton(
                                onClick = { chosenGroupKey = if (isOpen) NO_OPEN_GROUP else groupKey },
                                label = {
                                    Text(text = groupTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                },
                                secondaryLabel = {
                                    Text(
                                        text = "${group.completedCount} of ${group.shots.size} filmed",
                                        maxLines = 1,
                                    )
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (isOpen) {
                                            Icons.Default.KeyboardArrowUp
                                        } else {
                                            Icons.Default.KeyboardArrowDown
                                        },
                                        contentDescription = if (isOpen) "Hide shots" else "Show shots",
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
                    }
                    if (!isOpen) return@forEach

                    itemsIndexed(
                        items = group.shots,
                        key = { _, scene -> scene.id },
                    ) { idxInGroup, scene ->
                        val isResume = scene.id == resumeTarget?.id
                        val shotNum = scene.shotNumber ?: (idxInGroup + 1)
                        val takeLabel = when {
                            scene.takeCount > 0 -> "✓ ${scene.takeCount}T"
                            isResume -> "Next"
                            else -> "New"
                        }
                        val shotName = scene.shotName()
                        val shotLabel = when {
                            group.groupTitle == null -> shotName ?: "Untitled shot"
                            shotName == null -> "Shot $shotNum"
                            else -> "$shotNum. $shotName"
                        }
                        TitleCard(
                            onClick = { onSelectScene(scene.id) },
                            title = {
                                Text(
                                    text = shotLabel,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            time = {
                                Text(
                                    text = takeLabel,
                                    color = when {
                                        scene.takeCount > 0 -> MaterialTheme.colorScheme.tertiary
                                        isResume -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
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
}

/**
 * Guided Shot Briefing (Step 1 when Idle) & Focused Active Take (Step 3 when Recording):
 * - Step 1 (Idle): START direction -> Spoken lines -> END direction -> ONLY forward CTA is
 *   "Check Framing" (EdgeButton) so creators always verify framing before rolling.
 * - Step 3 (Recording): Pulsing REC timer -> Spoken lines -> Highlighted END direction ->
 *   Red "Stop" EdgeButton (with double-pinch) + "Cancel Take" to discard a flubbed take cleanly.
 */
@Composable
fun WatchPromptScreen(
    scene: WearSceneSummary?,
    uiState: WearUiState,
    onOpenPreview: () -> Unit,
    onRecordToggle: () -> Unit,
    onCancelRecording: () -> Unit,
    onEndShoot: () -> Unit,
    onUndoDiscard: () -> Unit = {},
    onOpenPhone: () -> Unit = {},
) {
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val coroutineScope = rememberCoroutineScope()

    val remoteState = uiState.teleprompterState
    val isCountingDown = remoteState.phase == WearRecordingPhase.COUNTDOWN
    val isRecording = remoteState.phase == WearRecordingPhase.RECORDING
    val isRolling = isRecording || isCountingDown
    val (shotNum, shotTotal) = uiState.shotPositionInScene

    // Cancel Take sits at the bottom of the list; Undo and warnings show at the top
    LaunchedEffect(uiState.pendingDiscard, uiState.warning) {
        if (uiState.pendingDiscard != null || uiState.warning != null) listState.scrollToItem(0)
    }

    // One-handed double-pinch gesture: advances to Check Framing (Step 1) or Stops recording (Step 3)
    val interactionSource = remember { MutableInteractionSource() }
    val gestureConfig = rememberOneHandedGestureConfiguration(
        action = OneHandedGestureAction.Primary,
        gestureId = if (isRolling) "watch_stop_recording" else "watch_check_framing",
    )
    val indicatorState = remember { OneHandedGestureClickIndicatorState() }
    var hasShownGestureHint by remember(isRolling) { mutableStateOf(false) }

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

    val edgeAction: () -> Unit = if (isRolling) onRecordToggle else onOpenPreview
    val edgeGestureLabel = when {
        isRecording -> "stop recording"
        isCountingDown -> "cancel countdown"
        else -> "check framing"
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
        else -> ButtonDefaults.buttonColors()
    }

    ScreenScaffold(
        scrollState = listState,
        edgeButton = {
            CompositionLocalProvider(LocalOneHandedGestureEnabled provides true) {
                EdgeButton(
                    onClick = edgeAction,
                    colors = edgeColors,
                    buttonSize = EdgeButtonSize.Medium,
                    interactionSource = interactionSource,
                    modifier = Modifier
                        .scrollable(
                            state = listState,
                            orientation = Orientation.Vertical,
                            reverseDirection = true,
                            overscrollEffect = rememberOverscrollEffect(),
                        )
                        .oneHandedGesture(
                            gestureConfiguration = gestureConfig,
                            interactionSource = interactionSource,
                            onGestureLabel = edgeGestureLabel,
                            onGestureAvailable = {
                                if (!hasShownGestureHint) {
                                    hasShownGestureHint = true
                                    coroutineScope.launch { indicatorState.showIndicator() }
                                }
                            },
                            onGesture = edgeAction,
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
                                        imageVector = Icons.Default.Videocam,
                                        contentDescription = "Check framing",
                                        modifier = Modifier.size(ButtonDefaults.IconSize),
                                    )
                                    Text(
                                        text = "Frame",
                                        maxLines = 1,
                                    )
                                }
                            }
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
                    if (isRecording) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Default.FiberManualRecord,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(12.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "REC ${formatWatchDuration(remoteState.recordingDurationMs)} • T${remoteState.activeTakeNumber}",
                                color = MaterialTheme.colorScheme.error,
                                maxLines = 1,
                            )
                        }
                    } else if (isCountingDown) {
                        Text(
                            text = if (remoteState.countdownRemaining > 0) {
                                "Starting in ${remoteState.countdownRemaining}…"
                            } else {
                                "ACTION!"
                            },
                            color = MaterialTheme.colorScheme.secondary,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                        )
                    } else {
                        val headerText = buildString {
                            if (shotTotal > 1) {
                                append("Shot $shotNum/$shotTotal • ")
                            }
                            append(scene?.shotName() ?: scene?.parentSceneTitle ?: scene?.title ?: "Shot Briefing")
                        }
                        Text(
                            text = headerText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            if (uiState.pendingDiscard != null) {
                item(key = "undo_discard") {
                    FilledTonalButton(
                        onClick = onUndoDiscard,
                        label = { Text(text = "Undo", maxLines = 1) },
                        secondaryLabel = { Text(text = "Deleting take…", maxLines = 1) },
                        icon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Undo,
                                contentDescription = "Keep the take",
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
            }

            if (uiState.warning != null) {
                item(key = "warning") {
                    WatchWarningCard(
                        warning = uiState.warning,
                        onOpenPhone = onOpenPhone,
                        transformation = SurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                            .minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding),
                    )
                }
            }

            if (isRecording && remoteState.walkInPhase != WearWalkInPhase.NONE) {
                val isWalkNow = remoteState.walkInPhase == WearWalkInPhase.WALK_IN_NOW
                val remainingLabel = String.format(
                    Locale.US,
                    "%.1fs",
                    (remoteState.walkInRemainingMs / 1000f).coerceAtLeast(0f),
                )
                item(key = "walk_in_cue_card") {
                    Card(
                        onClick = {},
                        transformation = SurfaceTransformation(transformationSpec),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isWalkNow) Color(0xFF16A34A) else Color(0xFFD97706),
                            contentColor = Color.White,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                            .minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.DirectionsWalk,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                            Text(
                                text = if (isWalkNow) {
                                    "WALK IN NOW!"
                                } else {
                                    "STAY OUT • $remainingLabel"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = if (isWalkNow) {
                                    "Step into frame"
                                } else {
                                    "Holding clean hook frame"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.9f),
                                textAlign = TextAlign.Center,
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

            // START direction cue (shown prominently first in Step 1 Briefing)
            if (!isRolling && scene != null && scene.startDirections.isNotEmpty()) {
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

            // Spoken lines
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
                            text = "(No spoken lines — visual shot)",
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

            // END direction cue (shown in BOTH Step 1 Briefing and Step 3 Recording so you know how to finish the shot)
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
                                text = "END SHOT",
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

            // Bottom contextual secondary control
            if (isRolling) {
                item(key = "cancel_take_btn") {
                    OutlinedButton(
                        onClick = onCancelRecording,
                        label = {
                            Text(
                                text = "Cancel Take",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        secondaryLabel = {
                            Text(
                                text = "Discard & re-read",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Cancel and discard take",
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
            } else {
                item(key = "end_shoot_btn") {
                    OutlinedButton(
                        onClick = onEndShoot,
                        label = {
                            Text(
                                text = "End Shoot",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "End shoot and return to shots",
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
            }
        }
    }
}

/**
 * Step 4 — On-Watch Review & Decision Screen:
 * - Plays an animated visual flipbook preview right on the wrist from frames streamed by the
 *   phone (no need to walk to the phone!), while NEVER blocking "Next Shot" if you already know
 *   the take was great.
 * - Retake (Discard) / Retake (Keep) return cleanly to Step 1 (Briefing) to remind you of lines
 *   and directions before re-checking framing and rolling again.
 */
@Composable
fun WatchTakeCompleteScreen(
    scene: WearSceneSummary?,
    uiState: WearUiState,
    reviewFrames: List<ByteArray>,
    onRetakeDiscard: () -> Unit,
    onRetakeKeep: () -> Unit,
    onNextShot: () -> Unit,
    onRequestReviewReplay: () -> Unit,
    onEndShoot: () -> Unit,
    onOpenPhone: () -> Unit = {},
    reviewBitmapsOverride: List<ImageBitmap>? = null,
) {
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val coroutineScope = rememberCoroutineScope()

    val remoteState = uiState.teleprompterState
    val nextTakeNumber = (scene?.nextTakeNumber ?: (remoteState.activeTakeNumber + 1))
    val hasNextInScene = uiState.hasNextShotInScene
    val nextShot = uiState.nextShotInSameScene
    val (shotNum, shotTotal) = uiState.shotPositionInScene

    // Decode compact watch review keyframes into ImageBitmaps for smooth local flipbook replay
    val decodedBitmaps = remember(reviewFrames) {
        reviewFrames.mapNotNull { bytes ->
            runCatching {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        }
    }
    val previewBitmaps = reviewBitmapsOverride ?: decodedBitmaps

    var isReplayPlaying by remember { mutableStateOf(true) }
    var currentFrameIdx by remember { mutableIntStateOf(0) }

    LaunchedEffect(previewBitmaps.size, isReplayPlaying) {
        if (previewBitmaps.size <= 1 || !isReplayPlaying) return@LaunchedEffect
        while (true) {
            delay(420.milliseconds)
            currentFrameIdx = (currentFrameIdx + 1) % previewBitmaps.size
        }
    }

    val safeFrameIdx = if (previewBitmaps.isNotEmpty()) {
        currentFrameIdx.coerceIn(0, previewBitmaps.lastIndex)
    } else {
        0
    }

    val interactionSource = remember { MutableInteractionSource() }
    val gestureConfig = rememberOneHandedGestureConfiguration(
        action = OneHandedGestureAction.Primary,
        gestureId = "watch_review_next",
    )
    val indicatorState = remember { OneHandedGestureClickIndicatorState() }
    var hasShownGestureHint by remember { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        hasShownGestureHint = false
    }

    val nextActionLabel = when {
        hasNextInScene && shotTotal > 1 -> "Next ${shotNum + 1}/$shotTotal"
        hasNextInScene -> "Next Shot"
        else -> "Finish"
    }

    ScreenScaffold(
        scrollState = listState,
        edgeButton = {
            CompositionLocalProvider(LocalOneHandedGestureEnabled provides true) {
                EdgeButton(
                    onClick = onNextShot,
                    buttonSize = EdgeButtonSize.Medium,
                    interactionSource = interactionSource,
                    modifier = Modifier
                        .scrollable(
                            state = listState,
                            orientation = Orientation.Vertical,
                            reverseDirection = true,
                            overscrollEffect = rememberOverscrollEffect(),
                        )
                        .oneHandedGesture(
                            gestureConfiguration = gestureConfig,
                            interactionSource = interactionSource,
                            onGestureLabel = if (hasNextInScene) "move to next shot" else "finish scene",
                            onGestureAvailable = {
                                if (!hasShownGestureHint) {
                                    hasShownGestureHint = true
                                    coroutineScope.launch { indicatorState.showIndicator() }
                                }
                            },
                            onGesture = onNextShot,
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
                            Icon(
                                imageVector = if (hasNextInScene) {
                                    Icons.AutoMirrored.Filled.ArrowForward
                                } else {
                                    Icons.Default.CheckCircle
                                },
                                contentDescription = nextActionLabel,
                                modifier = Modifier.size(ButtonDefaults.IconSize),
                            )
                            Text(
                                text = nextActionLabel,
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
                        Text("Review • ${formatWatchDuration(remoteState.lastSavedDurationMs)}")
                    }
                }
            }

            if (uiState.warning != null) {
                item(key = "warning") {
                    WatchWarningCard(
                        warning = uiState.warning,
                        onOpenPhone = onOpenPhone,
                        transformation = SurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                            .minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding),
                    )
                }
            }

            // On-Watch Visual Review Card (optional — Next Shot EdgeButton is always ready immediately)
            item(key = "watch_review_card") {
                Card(
                    onClick = {
                        if (previewBitmaps.isNotEmpty()) {
                            isReplayPlaying = !isReplayPlaying
                        } else {
                            onRequestReviewReplay()
                        }
                    },
                    transformation = SurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, transformationSpec)
                        .minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding),
                ) {
                    if (previewBitmaps.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(100.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow),
                        ) {
                            Image(
                                bitmap = previewBitmaps[safeFrameIdx],
                                contentDescription = "Take review frame ${safeFrameIdx + 1}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 4.dp)
                                    .background(
                                        MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.80f),
                                        CircleShape,
                                    )
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Icon(
                                    imageVector = if (isReplayPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (isReplayPlaying) "Pause preview" else "Play preview",
                                    modifier = Modifier.size(12.dp),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "${safeFrameIdx + 1}/${previewBitmaps.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            if (remoteState.isReviewStreaming) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp))
                                Text(
                                    text = "Loading wrist preview…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Load watch preview",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(ButtonDefaults.IconSize),
                                )
                                Text(
                                    text = "Tap to preview on watch",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }

            // Primary decision: Keep & Move On (mirrors bottom EdgeButton for scrollable clarity)
            item(key = "next_shot_btn") {
                Button(
                    onClick = onNextShot,
                    label = {
                        Text(
                            text = if (hasNextInScene) "Next Shot" else "Finish Scene",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    secondaryLabel = if (hasNextInScene && nextShot != null) {
                        {
                            Text(
                                text = nextShot.shotName() ?: "Shot ${nextShot.shotNumber ?: (shotNum + 1)}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    } else {
                        null
                    },
                    icon = {
                        Icon(
                            imageVector = if (hasNextInScene) {
                                Icons.AutoMirrored.Filled.ArrowForward
                            } else {
                                Icons.Default.CheckCircle
                            },
                            contentDescription = if (hasNextInScene) "Move to next shot" else "Finish scene",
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

            // Retake (Discard): deletes take & returns to Step 1 Briefing to re-read lines
            item(key = "retake_discard") {
                FilledTonalButton(
                    onClick = onRetakeDiscard,
                    label = {
                        Text(
                            text = "Retake",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    secondaryLabel = {
                        Text(
                            text = "Discard & view lines",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Replay,
                            contentDescription = "Discard take and retake",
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

            // Retake (Keep): keeps safety take & returns to Step 1 Briefing for next take
            item(key = "retake_keep") {
                OutlinedButton(
                    onClick = onRetakeKeep,
                    label = {
                        Text(
                            text = "Keep & Retake",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    secondaryLabel = {
                        Text(
                            text = "Save + try Take $nextTakeNumber",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Replay,
                            contentDescription = "Keep take and record another",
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

            item(key = "review_end_shoot") {
                OutlinedButton(
                    onClick = onEndShoot,
                    label = {
                        Text(
                            text = "End Shoot",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "End shoot",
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
        }
    }
}

/**
 * Shown when the final shot in the current scene is accepted, cleanly closing the guided loop
 * instead of spilling silently into an unrelated scene.
 */
@Composable
fun WatchSceneCompleteScreen(
    sceneTitle: String,
    uiState: WearUiState,
    onStartNextScene: () -> Unit,
    onDone: () -> Unit,
) {
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val totalShots = uiState.currentSceneShots.size.coerceAtLeast(1)
    val completedShots = uiState.completedShotsInCurrentScene.coerceAtLeast(1)
    val nextSceneFirst = uiState.nextSceneFirstShot

    ScreenScaffold(
        scrollState = listState,
        edgeButton = {
            EdgeButton(
                onClick = onDone,
                buttonSize = EdgeButtonSize.Medium,
                modifier = Modifier.scrollable(
                    state = listState,
                    orientation = Orientation.Vertical,
                    reverseDirection = true,
                    overscrollEffect = rememberOverscrollEffect(),
                ),
            ) {
                Text("Done", maxLines = 1)
            }
        },
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "scene_done_hdr") {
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
                            modifier = Modifier.size(ButtonDefaults.IconSize),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Scene Complete!")
                    }
                }
            }

            item(key = "scene_done_card") {
                Card(
                    transformation = SurfaceTransformation(transformationSpec),
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, transformationSpec)
                        .minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding),
                ) {
                    Text(
                        text = sceneTitle,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "$completedShots/$totalShots shots recorded. Ready to assemble on your phone!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (nextSceneFirst != null) {
                item(key = "start_next_scene_btn") {
                    FilledTonalButton(
                        onClick = onStartNextScene,
                        label = {
                            Text(
                                text = "Next Scene",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        secondaryLabel = {
                            Text(
                                text = nextSceneFirst.parentSceneTitle ?: nextSceneFirst.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Start next scene",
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
            }
        }
    }
}

/**
 * Step 2 — Check Framing (Live Camera Preview):
 * - Always allows immediate Record (never blocked while the preview stream warms up).
 * - Displays rule-of-thirds grid, eye-line tick, START direction cue reminder, and Flip Camera.
 * - Swiping from left edge returns cleanly to Step 1 (Briefing / Lines).
 */
@Composable
fun WatchPreviewScreen(
    scene: WearSceneSummary?,
    uiState: WearUiState,
    previewFrameBytes: ByteArray?,
    onStartPreview: () -> Unit,
    onStopPreview: () -> Unit,
    onFlipCamera: () -> Unit,
    onRecordToggle: () -> Unit,
    onOpenPhone: () -> Unit = {},
    previewBitmapOverride: ImageBitmap? = null,
) {
    val coroutineScope = rememberCoroutineScope()

    val remoteState = uiState.teleprompterState
    val isCountingDown = remoteState.phase == WearRecordingPhase.COUNTDOWN
    val isRecording = remoteState.phase == WearRecordingPhase.RECORDING
    val isFrontCamera = remoteState.isFrontCamera

    var fillScreen by remember { mutableStateOf(false) }
    var showGrid by remember { mutableStateOf(true) }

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

    // Keep asking until the picture arrives, so it starts by itself once the phone app is open
    val isWaitingForPicture = displayBitmap == null && !isRecording && !isCountingDown
    var isPictureLate by remember { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(isWaitingForPicture, lifecycleOwner) {
        isPictureLate = false
        if (!isWaitingForPicture) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            repeat(PREVIEW_RETRIES) { attempt ->
                delay(PREVIEW_RETRY_MS.milliseconds)
                if (attempt >= 1) isPictureLate = true
                onStartPreview()
            }
        }
    }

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
                    if (uiState.warning?.canOpenPhone != true) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp))
                    }
                    Text(
                        text = uiState.warning?.text
                            ?: if (isPictureLate) "No picture yet. You can still record." else "Connecting preview…",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (uiState.warning?.canOpenPhone == true) {
                        CompactButton(
                            onClick = onOpenPhone,
                            label = { Text(text = "Open on phone", maxLines = 1) },
                        )
                    }
                }
            }

            // With a picture showing, a warning (Rec did nothing) goes over the middle of it
            if (displayBitmap != null && uiState.warning != null && !isCountingDown) {
                Text(
                    text = uiState.warning.text,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 46.dp)
                        .background(overlayPillBg, RoundedCornerShape(12.dp))
                        .padding(8.dp),
                )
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

            // Bottom Record / Cancel EdgeButton — ALWAYS enabled so locked-off shoots never wait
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

/** Says why the last tap did nothing, and offers to open VideoCrew on the phone when that would help. */
@Composable
private fun WatchWarningCard(
    warning: WatchWarning,
    onOpenPhone: () -> Unit,
    transformation: SurfaceTransformation,
    modifier: Modifier = Modifier,
) {
    val content: @Composable ColumnScope.() -> Unit = {
        Text(
            text = warning.text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (warning.canOpenPhone) {
            Text(
                text = "Tap to open on phone",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
    if (warning.canOpenPhone) {
        OutlinedCard(onClick = onOpenPhone, transformation = transformation, modifier = modifier, content = content)
    } else {
        OutlinedCard(transformation = transformation, modifier = modifier, content = content)
    }
}

private const val PREVIEW_RETRY_MS = 5_000
private const val PREVIEW_RETRIES = 24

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
                Icon(Icons.Default.ArrowDownward, contentDescription = "Look down", tint = tint, modifier = Modifier.size(iconSize))
                Icon(faceIcon, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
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

private fun triggerWalkInHaptic(context: Context, walkNow: Boolean) {
    runCatching {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator == null || !vibrator.hasVibrator()) return
        val effect = if (walkNow) {
            // Distinct strong double-pulse buzz so the creator feels "WALK IN NOW" without looking
            VibrationEffect.createWaveform(
                longArrayOf(0L, 140L, 75L, 220L),
                intArrayOf(0, 255, 0, 255),
                -1,
            )
        } else {
            // Gentle single tap signaling empty-frame hold has started
            VibrationEffect.createOneShot(55L, 120)
        }
        vibrator.vibrate(effect)
    }
}

private val PreviewSampleScenes = listOf(
    WearSceneSummary(
        id = "s1",
        title = "The Hook",
        spokenScript = "Hey everyone, welcome back to the studio!\n\nToday we are testing hands-free teleprompter filming from our Wear OS watch.",
        startDirections = listOf("Look left off-camera, then smile into the lens"),
        endDirections = listOf("Hold smile for 2 seconds"),
        takeCount = 1,
        nextTakeNumber = 2,
        parentSceneTitle = "Episode 1 — Launch",
        shotNumber = 1,
        totalShotsInScene = 2,
    ),
    WearSceneSummary(
        id = "s2",
        title = "Live Demo",
        spokenScript = "Tap frame on your wrist, check your composition, record naturally, and review right on your watch.",
        startDirections = listOf("Look straight at the lens"),
        endDirections = listOf("Step slightly right to transition"),
        takeCount = 0,
        nextTakeNumber = 1,
        parentSceneTitle = "Episode 1 — Launch",
        shotNumber = 2,
        totalShotsInScene = 2,
    ),
)

@WearPreviewDevices
@Composable
private fun WatchScenesScreenPreview() {
    ProdProWearTheme {
        AppScaffold {
            WatchScenesScreen(
                uiState = WearUiState(
                    isPhoneConnected = true,
                    scenes = PreviewSampleScenes,
                    selectedSceneId = "s2",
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
    ProdProWearTheme {
        AppScaffold {
            WatchPromptScreen(
                scene = PreviewSampleScenes.first(),
                uiState = WearUiState(
                    isPhoneConnected = true,
                    scenes = PreviewSampleScenes,
                    selectedSceneId = "s1",
                ),
                onOpenPreview = {},
                onRecordToggle = {},
                onCancelRecording = {},
                onEndShoot = {},
            )
        }
    }
}

@WearPreviewDevices
@Composable
private fun WatchRecordingScreenPreview() {
    ProdProWearTheme {
        AppScaffold {
            WatchPromptScreen(
                scene = PreviewSampleScenes.first(),
                uiState = WearUiState(
                    isPhoneConnected = true,
                    scenes = PreviewSampleScenes,
                    selectedSceneId = "s1",
                    teleprompterState = WearTeleprompterState(
                        activeSceneId = "s1",
                        phase = WearRecordingPhase.RECORDING,
                        recordingDurationMs = 11_000L,
                        activeTakeNumber = 2,
                    ),
                ),
                onOpenPreview = {},
                onRecordToggle = {},
                onCancelRecording = {},
                onEndShoot = {},
            )
        }
    }
}

@WearPreviewDevices
@Composable
private fun WatchPreviewScreenPreview() {
    val sampleBitmap = remember { createPreviewSampleBitmap() }
    ProdProWearTheme {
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
    ProdProWearTheme {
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
    paint.color = android.graphics.Color.rgb(28, 36, 52)
    canvas.drawRect(0f, 0f, 180f, 320f, paint)
    paint.color = android.graphics.Color.rgb(46, 62, 88)
    canvas.drawCircle(90f, 110f, 82f, paint)
    paint.color = android.graphics.Color.rgb(180, 198, 224)
    canvas.drawCircle(90f, 112f, 28f, paint)
    canvas.drawOval(34f, 148f, 146f, 260f, paint)
    return bmp.asImageBitmap()
}

@WearPreviewDevices
@Composable
private fun WatchTakeCompleteScreenPreview() {
    val sampleBitmap = remember { createPreviewSampleBitmap() }
    ProdProWearTheme {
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
                        lastSavedTakeName = "The Hook - Take 1.mp4",
                        lastSavedDurationMs = 14_000L,
                    ),
                    showTakeCompleted = true,
                ),
                reviewFrames = emptyList(),
                onRetakeDiscard = {},
                onRetakeKeep = {},
                onNextShot = {},
                onRequestReviewReplay = {},
                onEndShoot = {},
                reviewBitmapsOverride = listOf(sampleBitmap),
            )
        }
    }
}

@WearPreviewDevices
@Composable
private fun WatchSceneCompleteScreenPreview() {
    ProdProWearTheme {
        AppScaffold {
            WatchSceneCompleteScreen(
                sceneTitle = "Episode 1 — Launch",
                uiState = WearUiState(
                    isPhoneConnected = true,
                    scenes = PreviewSampleScenes,
                    selectedSceneId = "s2",
                ),
                onStartNextScene = {},
                onDone = {},
            )
        }
    }
}
