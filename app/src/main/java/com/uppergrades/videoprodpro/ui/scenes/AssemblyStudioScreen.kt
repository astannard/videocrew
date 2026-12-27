package com.uppergrades.videoprodpro.ui.scenes

import com.uppergrades.videoprodpro.domain.RenderTimeEstimator
import kotlinx.coroutines.delay
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import android.os.SystemClock
import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.net.Uri
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.uppergrades.videoprodpro.analytics.PaywallSource
import com.uppergrades.videoprodpro.data.IntroClip
import com.uppergrades.videoprodpro.data.MusicTrack
import com.uppergrades.videoprodpro.data.OutroClip
import com.uppergrades.videoprodpro.domain.CaptionExportMode
import com.uppergrades.videoprodpro.domain.CaptionPosition
import com.uppergrades.videoprodpro.domain.CaptionStyle
import com.uppergrades.videoprodpro.domain.CutTightness
import com.uppergrades.videoprodpro.domain.HookTitleConfig
import com.uppergrades.videoprodpro.domain.HookTitleEntranceTransition
import com.uppergrades.videoprodpro.domain.HookTitleExitTransition
import com.uppergrades.videoprodpro.domain.HookTitleLayoutMode
import com.uppergrades.videoprodpro.domain.HookTitleLookPreset
import com.uppergrades.videoprodpro.domain.HookTitlePosition
import com.uppergrades.videoprodpro.domain.HookTitleSfxPlanner
import com.uppergrades.videoprodpro.domain.HookTitleStyle
import com.uppergrades.videoprodpro.domain.ShotColorCorrection
import com.uppergrades.videoprodpro.domain.SkinToneColorLut
import com.uppergrades.videoprodpro.domain.VideoColorGrade
import com.uppergrades.videoprodpro.ui.billing.StudioPaywallSheet
import com.uppergrades.videoprodpro.ui.components.StudioProgressBar
import com.uppergrades.videoprodpro.ui.components.StudioRangeSlider
import com.uppergrades.videoprodpro.ui.components.StudioSlider
import com.uppergrades.videoprodpro.ui.takes.formatDuration
import com.uppergrades.videoprodpro.ui.theme.DirectionEndCyan
import com.uppergrades.videoprodpro.ui.theme.DirectionStartAmber
import com.uppergrades.videoprodpro.ui.theme.StudioTertiary
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import com.uppergrades.videoprodpro.ui.components.DiscardChangesDialog

/**
 * Global lightweight overlay host mounted once inside `VideoProdProNavHost` to show the
 * in-progress assembly AlertDialog whenever an export is actively running and not minimized.
 * Full-screen Assembly Studio and Assembled Video Player live as dedicated NavHost routes.
 */
@Composable
fun SceneAssemblyOverlayHost(
    viewModel: ScenesViewModel,
) {
    val context = LocalContext.current
    val assemblyUiState by viewModel.assemblyUiState.collectAsStateWithLifecycle()
    val isAssemblyMinimized by viewModel.isAssemblyMinimized.collectAsStateWithLifecycle()

    val state = assemblyUiState as? SceneAssemblyUiState.InProgress ?: return
    if (isAssemblyMinimized) return

    // Keep screen awake while actively watching, while still allowing manual lock/backgrounding
    DisposableEffect(context) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    var showConfirmStop by remember { mutableStateOf(false) }
    val percent = (state.progressFraction.coerceIn(0f, 1f) * 100f).toInt()
    // Count the estimate down between progress updates (the slow matting step reports rarely).
    // The shown finish time only ever moves earlier, so the countdown never jumps up.
    var finishAt by remember(state.sceneTitle, state.estimatedTotalMs) { mutableStateOf<Long?>(null) }
    LaunchedEffect(state.estimatedRemainingMs) {
        state.estimatedRemainingMs?.let { remaining ->
            val candidate = SystemClock.elapsedRealtime() + remaining
            finishAt = finishAt?.let { minOf(it, candidate) } ?: candidate
        }
    }
    var nowMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = SystemClock.elapsedRealtime()
            delay(1_000L)
        }
    }
    val remainingText = finishAt?.let { at ->
        val left = at - nowMs
        if (left <= 1_000L) "Almost done…" else "${RenderTimeEstimator.format(left)} left"
    }
    val isLongRender = (state.estimatedTotalMs ?: 0L) >= RenderTimeEstimator.LONG_RENDER_MS
    AlertDialog(
        onDismissRequest = { viewModel.minimizeAssembly() },
        title = { Text("Assembling Video") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = state.sceneTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "$percent%",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                StudioProgressBar(
                    progress = { state.progressFraction.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = state.stage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                remainingText?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                if (isLongRender) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    ) {
                        Text(
                            text = "This one takes a while. Tap Background to keep using your phone; we'll notify you when it's ready.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                } else {
                    Text(
                        text = "Minimize to keep browsing, or lock your phone — VideoCrew finishes in the background and notifies you.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                    )
                }
            }
        },
        confirmButton = {
            // Pulse the Background button on long renders so it's the obvious choice.
            val pulse = rememberInfiniteTransition(label = "backgroundPulse")
            val pulseScale by pulse.animateFloat(
                initialValue = 1f,
                targetValue = if (isLongRender) 1.08f else 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 700, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "backgroundPulseScale",
            )
            if (isLongRender) {
                Button(
                    onClick = { viewModel.minimizeAssembly() },
                    modifier = Modifier.graphicsLayer {
                        scaleX = pulseScale
                        scaleY = pulseScale
                    },
                ) {
                    Text("Background")
                }
            } else {
                FilledTonalButton(onClick = { viewModel.minimizeAssembly() }) {
                    Text("Background")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = { showConfirmStop = true }) {
                Text("Stop")
            }
        },
    )

    if (showConfirmStop) {
        DiscardChangesDialog(
            title = "Stop making this video?",
            message = "You'll have to start it again from the beginning. Your takes are safe.",
            discardLabel = "Stop",
            keepLabel = "Keep going",
            onDiscard = {
                showConfirmStop = false
                viewModel.cancelAssembly()
            },
            onKeep = { showConfirmStop = false },
        )
    }
}

@Composable
internal fun MinimizedAssemblyStatusBar(
    viewModel: ScenesViewModel,
) {
    val assemblyUiState by viewModel.assemblyUiState.collectAsStateWithLifecycle()
    val isMinimized by viewModel.isAssemblyMinimized.collectAsStateWithLifecycle()
    if (!isMinimized) return

    when (val state = assemblyUiState) {
        is SceneAssemblyUiState.InProgress -> {
            var showConfirmStop by remember { mutableStateOf(false) }
            if (showConfirmStop) {
                DiscardChangesDialog(
                    title = "Stop making this video?",
                    message = "You'll have to start it again from the beginning. Your takes are safe.",
                    discardLabel = "Stop",
                    keepLabel = "Keep going",
                    onDiscard = {
                        showConfirmStop = false
                        viewModel.cancelAssembly()
                    },
                    onKeep = { showConfirmStop = false },
                )
            }
            val percent = (state.progressFraction.coerceIn(0f, 1f) * 100f).toInt()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Surface(
                    onClick = { viewModel.expandAssembly() },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "Assembling · $percent%",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = state.sceneTitle,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                }
                                Text(
                                    text = state.stage,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = { showConfirmStop = true },
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Stop making this video",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        StudioProgressBar(
                            progress = { state.progressFraction.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp),
                        )
                    }
                }
            }
        }
        is SceneAssemblyUiState.Completed -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Surface(
                    onClick = { viewModel.expandAssembly() },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.5.dp, StudioTertiary.copy(alpha = 0.85f)),
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = StudioTertiary,
                            modifier = Modifier.size(22.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Video Ready",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = StudioTertiary,
                            )
                            Text(
                                text = state.result.sceneTitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        FilledTonalButton(
                            onClick = { viewModel.expandAssembly() },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Watch",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        IconButton(
                            onClick = { viewModel.dismissAssembledVideo() },
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Dismiss ready video banner",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
        else -> Unit
    }
}

@Composable
fun AssemblyStudioScreen(
    viewModel: ScenesViewModel,
) {
    val context = LocalContext.current
    val assemblyUiState by viewModel.assemblyUiState.collectAsStateWithLifecycle()
    val billingState by viewModel.billingState.collectAsStateWithLifecycle()
    val hasStudioPolishPro by viewModel.hasStudioPolishPro.collectAsStateWithLifecycle()
    val intros by viewModel.intros.collectAsStateWithLifecycle()
    val outros by viewModel.outros.collectAsStateWithLifecycle()
    val musicTracks by viewModel.musicTracks.collectAsStateWithLifecycle()

    var showExportPaywall by remember { mutableStateOf(false) }
    var pendingStripProForExport by remember { mutableStateOf<Boolean?>(null) }
    var hasPromptedNotificationPermission by remember { mutableStateOf(false) }

    // Retain last Configuring state so exit slide animations never flash blank.
    var lastConfiguringState by remember { mutableStateOf<SceneAssemblyUiState.Configuring?>(null) }
    val activeState = (assemblyUiState as? SceneAssemblyUiState.Configuring)?.also {
        lastConfiguringState = it
    } ?: lastConfiguringState

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        val stripPro = pendingStripProForExport ?: return@rememberLauncherForActivityResult
        pendingStripProForExport = null
        viewModel.confirmAssemblyFromOptions(stripProPolishForFreeExport = stripPro)
    }

    fun triggerAssemblyWithBackgroundNotificationCheck(stripProPolishForFreeExport: Boolean) {
        val needsNotificationPrompt = !hasPromptedNotificationPermission &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        if (needsNotificationPrompt) {
            hasPromptedNotificationPermission = true
            pendingStripProForExport = stripProPolishForFreeExport
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.confirmAssemblyFromOptions(
                stripProPolishForFreeExport = stripProPolishForFreeExport,
            )
        }
    }

    LaunchedEffect(hasStudioPolishPro) {
        if (hasStudioPolishPro && showExportPaywall) {
            showExportPaywall = false
            viewModel.dismissProPolishExportPrompt()
        }
    }

    BackHandler {
        viewModel.dismissAssemblyOptions()
    }

    val state = activeState ?: return

    Box(modifier = Modifier.fillMaxSize()) {
        AssemblyStudioContent(
            state = state,
            hasStudioPolishPro = hasStudioPolishPro,
            intros = intros,
            outros = outros,
            musicTracks = musicTracks,
            onToggleGlobalAutoCrop = { viewModel.toggleGlobalAutoCrop() },
            onUpdateCutTightness = { viewModel.updateAssemblyCutTightness(it) },
            onToggleMatchColorAcrossShots = { viewModel.toggleMatchColorAcrossShots() },
            onUpdateSkinRedness = { viewModel.updateAssemblySkinRedness(it) },
            onUpdateWarmth = { viewModel.updateAssemblyWarmth(it) },
            onResetColorGrade = { viewModel.resetAssemblyColorGrade() },
            onUpdateShotTrim = { id, startMs, endMs ->
                viewModel.updateShotCustomTrim(id, startMs, endMs)
            },
            onResetShotTrim = { viewModel.resetShotTrimToAuto(it) },
            onSelectPreviewShot = { viewModel.selectAssemblyPreviewShot(it) },
            onSelectIntro = { viewModel.selectAssemblyIntro(it) },
            onImportIntro = { viewModel.importIntroUri(it) },
            onDeleteIntro = { viewModel.deleteIntro(it) },
            onSelectOutro = { viewModel.selectAssemblyOutro(it) },
            onImportOutro = { viewModel.importOutroUri(it) },
            onDeleteOutro = { viewModel.deleteOutro(it) },
            onSelectMusic = { viewModel.selectAssemblyMusic(it) },
            onImportMusic = { viewModel.importMusicUri(it) },
            onDeleteMusic = { viewModel.deleteMusic(it) },
            onUpdateMusicVolume = { viewModel.updateAssemblyMusicVolume(it) },
            onToggleMatchAudioLoudness = { viewModel.toggleMatchAudioLoudness() },
            onToggleWindFilter = { viewModel.toggleWindFilter() },
            onToggleVoiceIsolation = { viewModel.toggleVoiceIsolation() },
            onToggleQuietLeadIn = { viewModel.toggleQuietLeadIn() },
            onUpdateCaptionExportMode = { viewModel.updateCaptionExportMode(it) },
            onUpdateCaptionStyle = { viewModel.updateCaptionStyle(it) },
            onUpdateCaptionPosition = { viewModel.updateCaptionPosition(it) },
            onToggleHookTitle = { viewModel.toggleHookTitle() },
            onUpdateHookTitleText = { viewModel.updateHookTitleText(it) },
            onUpdateHookTitleColor = { viewModel.updateHookTitleColor(it) },
            onEditHookTitle = { viewModel.editHookTitle(it) },
            onUpdateHookTitleStyle = { viewModel.updateHookTitleStyle(it) },
            onUpdateHookTitleLayoutMode = { viewModel.updateHookTitleLayoutMode(it) },
            onUpdateHookTitlePosition = { viewModel.updateHookTitlePosition(it) },
            onSelectDetectedHorizonLine = { viewModel.selectDetectedHorizonLine(it) },
            onUpdateHookTitleHorizonY = { viewModel.updateHookTitleHorizonY(it) },
            onUpdateHookTitleHorizonTilt = { viewModel.updateHookTitleHorizonTilt(it) },
            onUpdateHookTitleHorizonPerspectiveYaw = { viewModel.updateHookTitleHorizonPerspectiveYaw(it) },
            onUpdateHookTitleHorizonLine = { y, tilt -> viewModel.updateHookTitleHorizonLine(y, tilt) },
            onToggleHookTitleClipBehindHorizon = { viewModel.toggleHookTitleClipBehindHorizon() },
            onUpdateHookTitleDuration = { viewModel.updateHookTitleDuration(it) },
            onSelectHookTitleWalkOutExit = { viewModel.selectHookTitleWalkOutExit() },
            onUpdateHookTitleWalkOutTriggerMs = { viewModel.updateHookTitleWalkOutTriggerMs(it) },
            onUpdateHookTitleFontSizeScale = { viewModel.updateHookTitleFontSizeScale(it) },
            onApplyHookTitlePreset = { viewModel.applyHookTitlePreset(it) },
            onToggleHookTitleBehindPerson = { viewModel.toggleHookTitleBehindPerson() },
            onToggleHookTitleCastSubjectShadow = { viewModel.toggleHookTitleCastSubjectShadow() },
            onToggleHookTitleMatchRoomLighting = { viewModel.toggleHookTitleMatchRoomLighting() },
            onUpdateHookTitleEntranceTransition = { viewModel.updateHookTitleEntranceTransition(it) },
            onUpdateHookTitleExitTransition = { viewModel.updateHookTitleExitTransition(it) },
            onToggleHookTitleDropMotionBlur = { viewModel.toggleHookTitleDropMotionBlur() },
            onToggleHookTitleSoundFx = { viewModel.toggleHookTitleSoundFx() },
            onToggleShotIncluded = { viewModel.toggleShotIncluded(it) },
            onToggleShotPreserveSilence = { viewModel.toggleShotPreserveSilence(it) },
            onDismiss = { viewModel.dismissAssemblyOptions() },
            onConfirm = { triggerAssemblyWithBackgroundNotificationCheck(stripProPolishForFreeExport = false) },
            onConfirmFreeStandardCut = {
                triggerAssemblyWithBackgroundNotificationCheck(stripProPolishForFreeExport = true)
            },
            onDismissProExportPrompt = { viewModel.dismissProPolishExportPrompt() },
            onStartProTrialFromExport = {
                viewModel.dismissProPolishExportPrompt()
                viewModel.logAssemblyPaywallShown(PaywallSource.ASSEMBLY_EXPORT)
                showExportPaywall = true
            },
        )

        ScenesMessageHost(
            viewModel = viewModel,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 88.dp),
        )
    }

    if (showExportPaywall) {
        StudioPaywallSheet(
            billingState = billingState,
            headline = "Export with Studio Polish",
            subtitle = "Start your 7-day free trial of VideoCrew Pro to export with 3D opening hook titles, burned-in captions, color match, skin tone, audio polish, music, and branded intros & outros.",
            onPurchaseOffer = { activity, offer ->
                viewModel.launchStudioPurchase(activity, offer, source = PaywallSource.ASSEMBLY_EXPORT)
            },
            onRestorePurchases = viewModel::restoreStudioPurchases,
            onUseOwnApiKey = null,
            onDismiss = { showExportPaywall = false },
        )
    }
}

/**
 * Shows [ScenesViewModel.messages] on full-screen routes that have no Scaffold of their own.
 * Without this, "saved" and "failed" messages sent while one of them is open are never seen.
 */
@Composable
internal fun ScenesMessageHost(
    viewModel: ScenesViewModel,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(it) }
    }
    SnackbarHost(hostState = snackbarHostState, modifier = modifier)
}

@Composable
private fun ProPolishPill(label: String = "PRO") {
    Surface(
        color = DirectionStartAmber.copy(alpha = 0.2f),
        border = BorderStroke(1.dp, DirectionStartAmber.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(999.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = DirectionStartAmber,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp),
        )
    }
}

private enum class AssemblyStudioTab(val label: String) {
    HOOK("Hook"),
    CAPTIONS("Captions"),
    TRIM("Trim"),
    AUDIO("Audio"),
    LOOK("Look"),
}

private enum class SurfaceSliderAxis(val label: String) {
    HEIGHT("Height"),
    TILT("Tilt"),
    DEPTH("Depth"),
}

private enum class PreviewAdjustDock {
    NONE,
    HOOK_LINE,
    HOOK_SIZE,
    HOOK_WALK_OUT,
    COLOR_GRADE,
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun AssemblyStudioContent(
    state: SceneAssemblyUiState.Configuring,
    hasStudioPolishPro: Boolean,
    intros: List<IntroClip>,
    outros: List<OutroClip>,
    musicTracks: List<MusicTrack>,
    onToggleGlobalAutoCrop: () -> Unit,
    onUpdateCutTightness: (CutTightness) -> Unit,
    onToggleMatchColorAcrossShots: () -> Unit,
    onUpdateSkinRedness: (Float) -> Unit,
    onUpdateWarmth: (Float) -> Unit,
    onResetColorGrade: () -> Unit,
    onUpdateShotTrim: (String, Long, Long) -> Unit,
    onResetShotTrim: (String) -> Unit,
    onSelectPreviewShot: (String) -> Unit,
    onSelectIntro: (String?) -> Unit,
    onImportIntro: (Uri) -> Unit,
    onDeleteIntro: (String) -> Unit,
    onSelectOutro: (String?) -> Unit,
    onImportOutro: (Uri) -> Unit,
    onDeleteOutro: (String) -> Unit,
    onSelectMusic: (String?) -> Unit,
    onImportMusic: (Uri) -> Unit,
    onDeleteMusic: (String) -> Unit,
    onUpdateMusicVolume: (Float) -> Unit,
    onToggleMatchAudioLoudness: () -> Unit,
    onToggleWindFilter: () -> Unit,
    onToggleVoiceIsolation: () -> Unit,
    onToggleQuietLeadIn: () -> Unit,
    onUpdateCaptionExportMode: (CaptionExportMode) -> Unit,
    onUpdateCaptionStyle: (CaptionStyle) -> Unit,
    onUpdateCaptionPosition: (CaptionPosition) -> Unit,
    onToggleHookTitle: () -> Unit,
    onUpdateHookTitleText: (String) -> Unit,
    onUpdateHookTitleColor: (Long) -> Unit,
    onEditHookTitle: ((HookTitleConfig) -> HookTitleConfig) -> Unit = {},
    onUpdateHookTitleStyle: (HookTitleStyle) -> Unit,
    onUpdateHookTitleLayoutMode: (HookTitleLayoutMode) -> Unit,
    onUpdateHookTitlePosition: (HookTitlePosition) -> Unit,
    onSelectDetectedHorizonLine: (com.uppergrades.videoprodpro.domain.DetectedHorizontalLine) -> Unit,
    onUpdateHookTitleHorizonY: (Float) -> Unit,
    onUpdateHookTitleHorizonTilt: (Float) -> Unit,
    onUpdateHookTitleHorizonPerspectiveYaw: (Float) -> Unit,
    onUpdateHookTitleHorizonLine: (Float, Float) -> Unit,
    onToggleHookTitleClipBehindHorizon: () -> Unit,
    onUpdateHookTitleDuration: (Long) -> Unit,
    onSelectHookTitleWalkOutExit: () -> Unit,
    onUpdateHookTitleWalkOutTriggerMs: (Long) -> Unit,
    onUpdateHookTitleFontSizeScale: (Float) -> Unit,
    onApplyHookTitlePreset: (HookTitleLookPreset) -> Unit,
    onToggleHookTitleBehindPerson: () -> Unit,
    onToggleHookTitleCastSubjectShadow: () -> Unit,
    onToggleHookTitleMatchRoomLighting: () -> Unit,
    onUpdateHookTitleEntranceTransition: (HookTitleEntranceTransition) -> Unit,
    onUpdateHookTitleExitTransition: (HookTitleExitTransition) -> Unit,
    onToggleHookTitleDropMotionBlur: () -> Unit,
    onToggleHookTitleSoundFx: () -> Unit,
    onToggleShotIncluded: (String) -> Unit,
    onToggleShotPreserveSilence: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    onConfirmFreeStandardCut: () -> Unit,
    onDismissProExportPrompt: () -> Unit,
    onStartProTrialFromExport: () -> Unit,
) {
    val context = LocalContext.current
    val includedCount = state.shots.count { it.included }
    val previewShot = remember(state.shots, state.previewSceneId) {
        state.shots.firstOrNull { it.sceneId == state.previewSceneId }
            ?: state.shots.firstOrNull { it.included }
            ?: state.shots.firstOrNull()
    }
    val selectedIntro = remember(intros, state.selectedIntroId) {
        intros.firstOrNull { it.id == state.selectedIntroId }
    }
    var entrancePreviewReplayToken by remember { mutableStateOf(0) }
    var exitPreviewReplayToken by remember { mutableStateOf(0) }
    var walkOutPreviewReplayToken by remember { mutableStateOf(0) }
    val previewIntro = remember(intros, state.previewIntroId) {
        intros.firstOrNull { it.id == state.previewIntroId }
    }
    val selectedOutro = remember(outros, state.selectedOutroId) {
        outros.firstOrNull { it.id == state.selectedOutroId }
    }
    val previewOutro = remember(outros, state.previewOutroId) {
        outros.firstOrNull { it.id == state.previewOutroId }
    }
    val selectedMusic = remember(musicTracks, state.selectedMusicId) {
        musicTracks.firstOrNull { it.id == state.selectedMusicId }
    }
    val isPreviewingBrandedClip = previewIntro != null || previewOutro != null
    val activePreviewPath = previewIntro?.filePath ?: previewOutro?.filePath ?: previewShot?.filePath

    var introPendingDelete by remember { mutableStateOf<IntroClip?>(null) }
    var outroPendingDelete by remember { mutableStateOf<OutroClip?>(null) }
    var musicPendingDelete by remember { mutableStateOf<MusicTrack?>(null) }

    val introPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) onImportIntro(uri)
    }
    val outroPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) onImportOutro(uri)
    }
    val musicPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) onImportMusic(uri)
    }

    val colorGrade = remember(state.skinRednessReduction, state.warmth) {
        VideoColorGrade(
            skinRednessReduction = state.skinRednessReduction,
            warmth = state.warmth,
        )
    }

    val activeShotCorrection = remember(
        state.matchColorAcrossShots,
        state.shotColorCorrections,
        previewShot?.sceneId,
    ) {
        if (state.matchColorAcrossShots && previewShot != null) {
            state.shotColorCorrections[previewShot.sceneId] ?: ShotColorCorrection.IDENTITY
        } else {
            ShotColorCorrection.IDENTITY
        }
    }
    val hasActiveColorTransform = !isPreviewingBrandedClip &&
        (!colorGrade.isIdentity || !activeShotCorrection.isIdentity)

    var showOriginal by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(true) }

    val previewPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ALL
            volume = 0f
            // Must be called before prepare() to initialize Media3's GPU VideoFrameProcessor
            setVideoEffects(emptyList())
        }
    }

    DisposableEffect(previewPlayer) {
        onDispose { previewPlayer.release() }
    }

    LaunchedEffect(activePreviewPath) {
        val path = activePreviewPath ?: return@LaunchedEffect
        previewPlayer.setMediaItem(MediaItem.fromUri(Uri.fromFile(File(path))))
        previewPlayer.prepare()
        previewPlayer.playWhenReady = isPlaying
    }

    LaunchedEffect(isPlaying) {
        previewPlayer.playWhenReady = isPlaying
    }

    LaunchedEffect(isMuted) {
        previewPlayer.volume = if (isMuted) 0f else 1f
    }

    // Quantize slider drags to 2% steps so GPU LUT updates feel instant without texture churn
    val quantizedRedness = (state.skinRednessReduction * 50f).roundToInt() / 50f
    val quantizedWarmth = (state.warmth * 50f).roundToInt() / 50f
    LaunchedEffect(quantizedRedness, quantizedWarmth, activeShotCorrection, showOriginal, isPreviewingBrandedClip) {
        val lutEffect = if (isPreviewingBrandedClip || showOriginal) {
            null
        } else {
            withContext(Dispatchers.Default) {
                SkinToneColorLut.createMedia3Effect(
                    grade = VideoColorGrade(
                        skinRednessReduction = quantizedRedness,
                        warmth = quantizedWarmth,
                    ),
                    shotCorrection = activeShotCorrection,
                    lutSize = SkinToneColorLut.PREVIEW_LUT_SIZE,
                )
            }
        }
        previewPlayer.setVideoEffects(if (lutEffect != null) listOf(lutEffect) else emptyList())
        // Force immediate redraw when paused on a reference frame
        if (!previewPlayer.isPlaying && previewPlayer.playbackState == Player.STATE_READY) {
            previewPlayer.seekTo(previewPlayer.currentPosition)
        }
    }

    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val coroutineScope = rememberCoroutineScope()
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0

    // On-demand fine-tune slider dock pinned directly under the live video preview
    var activeAdjustDock by remember { mutableStateOf(PreviewAdjustDock.NONE) }
    val isAdjustDockOpen = activeAdjustDock != PreviewAdjustDock.NONE

    LaunchedEffect(isImeVisible) {
        if (isImeVisible && activeAdjustDock != PreviewAdjustDock.NONE) {
            activeAdjustDock = PreviewAdjustDock.NONE
        }
    }

    LaunchedEffect(state.hookTitle.isActive, state.hookTitle.isHorizonAligned, state.hookTitle.usesWalkOutExit) {
        when (activeAdjustDock) {
            PreviewAdjustDock.HOOK_LINE -> {
                if (!state.hookTitle.isActive || !state.hookTitle.isHorizonAligned) {
                    activeAdjustDock = PreviewAdjustDock.NONE
                }
            }
            PreviewAdjustDock.HOOK_SIZE -> {
                if (!state.hookTitle.isActive) {
                    activeAdjustDock = PreviewAdjustDock.NONE
                }
            }
            PreviewAdjustDock.HOOK_WALK_OUT -> {
                if (!state.hookTitle.isActive || !state.hookTitle.usesWalkOutExit) {
                    activeAdjustDock = PreviewAdjustDock.NONE
                }
            }
            else -> Unit
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
        ) {
            // Responsive Hero height (~44% of screen) collapsing smoothly down to a 76dp Mini-Bar.
            val heroPortraitMaxHeight = (maxHeight * 0.44f).coerceIn(290.dp, 360.dp)
            val maxPreviewCollapsePx = with(density) {
                (heroPortraitMaxHeight - 76.dp).coerceAtLeast(180.dp).toPx()
            }
            var previewCollapsePx by remember { mutableFloatStateOf(0f) }
            val clampedCollapsePx = previewCollapsePx.coerceIn(0f, maxPreviewCollapsePx)
            val previewCollapseFraction = if (isAdjustDockOpen) {
                0f
            } else {
                (clampedCollapsePx / maxPreviewCollapsePx).coerceIn(0f, 1f)
            }

            // Only one settle animation at a time, and a new finger scroll cancels it, so two
            // animations (or an animation and a scroll) can't fight and leave the preview stuck
            // part-way between sizes.
            var previewAnimJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

            fun animatePreviewTo(targetPx: Float) {
                val clampedTarget = targetPx.coerceIn(0f, maxPreviewCollapsePx)
                previewAnimJob?.cancel()
                if (abs(previewCollapsePx - clampedTarget) <= 0.5f) {
                    previewCollapsePx = clampedTarget
                    return
                }
                previewAnimJob = coroutineScope.launch {
                    animate(
                        initialValue = previewCollapsePx,
                        targetValue = clampedTarget,
                    ) { value, _ ->
                        previewCollapsePx = value
                    }
                }
            }

            fun animatePreviewExpanded() = animatePreviewTo(0f)

            fun snapPreviewToNearestDetent(velocityY: Float = 0f) {
                if (isImeVisible || isAdjustDockOpen) return
                val target = when {
                    velocityY < -420f -> maxPreviewCollapsePx
                    velocityY > 420f -> 0f
                    previewCollapsePx > maxPreviewCollapsePx * 0.35f -> maxPreviewCollapsePx
                    else -> 0f
                }
                animatePreviewTo(target)
            }

            fun toggleAdjustDock(dock: PreviewAdjustDock) {
                activeAdjustDock = if (activeAdjustDock == dock) PreviewAdjustDock.NONE else dock
                if (activeAdjustDock != PreviewAdjustDock.NONE) {
                    previewCollapsePx = 0f
                }
            }

            val previewNestedScrollConnection = remember(maxPreviewCollapsePx, isImeVisible, isAdjustDockOpen) {
                object : NestedScrollConnection {
                    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                        if (isImeVisible || isAdjustDockOpen) return Offset.Zero
                        if (source == NestedScrollSource.UserInput) previewAnimJob?.cancel()
                        val dy = available.y
                        if (dy < 0f && previewCollapsePx < maxPreviewCollapsePx) {
                            val next = (previewCollapsePx - dy).coerceIn(0f, maxPreviewCollapsePx)
                            val consumedCollapse = next - previewCollapsePx
                            previewCollapsePx = next
                            return Offset(0f, -consumedCollapse)
                        }
                        return Offset.Zero
                    }

                    override fun onPostScroll(
                        consumed: Offset,
                        available: Offset,
                        source: NestedScrollSource,
                    ): Offset {
                        if (isImeVisible || isAdjustDockOpen) return Offset.Zero
                        val dy = available.y
                        if (dy > 0f && previewCollapsePx > 0f) {
                            val next = (previewCollapsePx - dy).coerceIn(0f, maxPreviewCollapsePx)
                            val consumedExpand = previewCollapsePx - next
                            previewCollapsePx = next
                            return Offset(0f, consumedExpand)
                        }
                        return Offset.Zero
                    }

                    override suspend fun onPreFling(available: Velocity): Velocity {
                        if (isImeVisible || isAdjustDockOpen) return Velocity.Zero
                        val inTransition = previewCollapsePx > 2f && previewCollapsePx < maxPreviewCollapsePx - 2f
                        if (inTransition) {
                            snapPreviewToNearestDetent(available.y)
                            return available
                        }
                        return Velocity.Zero
                    }

                    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                        if (!isImeVisible && !isAdjustDockOpen &&
                            previewCollapsePx > 0.5f && previewCollapsePx < maxPreviewCollapsePx - 0.5f
                        ) {
                            snapPreviewToNearestDetent(available.y)
                            return available
                        }
                        return Velocity.Zero
                    }
                }
            }

            // If the keyboard or an adjust dock closed while the preview was part-way, settle it.
            LaunchedEffect(isImeVisible, isAdjustDockOpen) {
                if (!isImeVisible && !isAdjustDockOpen &&
                    previewCollapsePx > 0.5f && previewCollapsePx < maxPreviewCollapsePx - 0.5f
                ) {
                    snapPreviewToNearestDetent()
                }
            }

            val sheetDragState = rememberDraggableState { delta ->
                previewAnimJob?.cancel()
                if (!isImeVisible && !isAdjustDockOpen) {
                    previewCollapsePx = (previewCollapsePx - delta).coerceIn(0f, maxPreviewCollapsePx)
                }
            }
            val isHeaderCompact = isImeVisible || previewCollapseFraction > 0.35f

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(previewNestedScrollConnection),
            ) {
                // Header (compacts automatically when scrolled into controls or while typing)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = 16.dp,
                            vertical = if (isHeaderCompact) 2.dp else 8.dp,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Assemble Scene Video",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        if (!isHeaderCompact) {
                            Text(
                                text = state.sceneTitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (isImeVisible) {
                        FilledTonalButton(
                            onClick = {
                                focusManager.clearFocus()
                                keyboardController?.hide()
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(
                                text = "Done",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    } else {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(if (isHeaderCompact) 40.dp else 48.dp),
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close")
                        }
                    }
                }

                // Live GPU Preview Box (Hero -> Live-Adjust Mid -> Left-Docked Mini-Bar)
                if (activePreviewPath != null) {
                    val badgeText = when {
                        previewIntro != null -> "Intro · ${previewIntro.name}"
                        previewOutro != null -> "Outro · ${previewOutro.name}"
                        else -> {
                            val labelPrefix = previewShot?.shotNumber?.let { "Shot $it · " } ?: ""
                            "$labelPrefix${previewShot?.title.orEmpty()}"
                        }
                    }
                    val firstIncludedShot = state.shots.firstOrNull { it.included } ?: state.shots.firstOrNull()
                    AssemblyVideoPreviewStage(
                        previewPlayer = previewPlayer,
                        activePreviewPath = activePreviewPath,
                        badgeText = badgeText,
                        isPreviewingBrandedClip = isPreviewingBrandedClip,
                        hasActiveColorTransform = hasActiveColorTransform,
                        showOriginal = showOriginal,
                        onToggleShowOriginal = { showOriginal = !showOriginal },
                        isPlaying = isPlaying,
                        onTogglePlaying = { isPlaying = !isPlaying },
                        isMuted = isMuted,
                        onToggleMuted = { isMuted = !isMuted },
                        hookTitle = state.hookTitle,
                        onUpdateHorizonLine = onUpdateHookTitleHorizonLine,
                        entrancePreviewReplayToken = entrancePreviewReplayToken,
                        exitPreviewReplayToken = exitPreviewReplayToken,
                        walkOutPreviewReplayToken = walkOutPreviewReplayToken,
                        firstShotTrimStartMs = firstIncludedShot?.effectiveTrimStartMs ?: 0L,
                        firstShotDurationMs = firstIncludedShot?.durationMs ?: 8_000L,
                        burnCaptions = state.burnCaptions,
                        captionStyle = state.captionStyle,
                        captionPosition = state.captionPosition,
                        captionSpokenScript = previewShot?.spokenScript,
                        compactForIme = isImeVisible,
                        collapseFraction = previewCollapseFraction,
                        heroMaxHeight = heroPortraitMaxHeight,
                        isLiveAdjustDockOpen = isAdjustDockOpen,
                        onRequestExpand = { animatePreviewExpanded() },
                        isLineSlidersOpen = activeAdjustDock == PreviewAdjustDock.HOOK_LINE,
                        onToggleLineSliders = { toggleAdjustDock(PreviewAdjustDock.HOOK_LINE) },
                        onToggleBehindPerson = onToggleHookTitleBehindPerson,
                    )
                }

                val firstIncludedShot = state.shots.firstOrNull { it.included } ?: state.shots.firstOrNull()
                var lastActiveAdjustDock by remember { mutableStateOf(PreviewAdjustDock.HOOK_LINE) }
                if (activeAdjustDock != PreviewAdjustDock.NONE) {
                    lastActiveAdjustDock = activeAdjustDock
                }

                // Pinned Live-Adjust Slider Dock directly under the Mid-height video preview (shown only on demand)
                AnimatedVisibility(
                    visible = !isImeVisible && isAdjustDockOpen,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    PreviewLiveAdjustDock(
                        dock = lastActiveAdjustDock,
                        hookTitle = state.hookTitle,
                        firstShotDurationMs = firstIncludedShot?.durationMs ?: 8_000L,
                        skinRednessReduction = state.skinRednessReduction,
                        warmth = state.warmth,
                        isColorGradeIdentity = colorGrade.isIdentity,
                        onUpdateHorizonY = onUpdateHookTitleHorizonY,
                        onUpdateHorizonTilt = onUpdateHookTitleHorizonTilt,
                        onUpdateHorizonPerspectiveYaw = onUpdateHookTitleHorizonPerspectiveYaw,
                        onUpdateFontSizeScale = onUpdateHookTitleFontSizeScale,
                        onUpdateWalkOutTriggerMs = onUpdateHookTitleWalkOutTriggerMs,
                        onReplayWalkOutPreview = {
                            isPlaying = true
                            walkOutPreviewReplayToken += 1
                        },
                        onUpdateSkinRedness = {
                            showOriginal = false
                            onUpdateSkinRedness(it)
                        },
                        onUpdateWarmth = {
                            showOriginal = false
                            onUpdateWarmth(it)
                        },
                        onResetColorGrade = {
                            showOriginal = false
                            onResetColorGrade()
                        },
                        onDone = { activeAdjustDock = PreviewAdjustDock.NONE },
                    )
                }

                // Draggable Controls Sheet Header (grabber pill + 5-tab Studio strip)
                // Always lets users drag/tap to shrink or expand the video, even on short tabs.
                var activeStudioTab by remember { mutableStateOf(AssemblyStudioTab.HOOK) }
                val controlsScrollState = rememberScrollState()
                LaunchedEffect(activeStudioTab) {
                    activeAdjustDock = PreviewAdjustDock.NONE
                    controlsScrollState.scrollTo(0)
                }
                val hookTabActive = state.hookTitle.isActive
                val captionsTabActive = state.burnCaptions || state.exportCaptionFile
                val trimTabActive = state.autoCropSilence || state.shots.any { it.hasCustomTrim }
                val audioTabActive = state.selectedMusicId != null ||
                    state.windFilterEnabled ||
                    state.voiceIsolationEnabled ||
                    state.matchAudioLoudness
                val lookTabActive = state.skinRednessReduction > 0.01f ||
                    abs(state.warmth) > 0.01f ||
                    state.selectedIntroId != null ||
                    state.selectedOutroId != null ||
                    (state.matchColorAcrossShots && state.shots.size >= 2)

                AnimatedVisibility(
                    visible = !isImeVisible && !isAdjustDockOpen,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .draggable(
                                state = sheetDragState,
                                orientation = Orientation.Vertical,
                                onDragStopped = { velocity -> snapPreviewToNearestDetent(velocity) },
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // Subtle grabber pill — tap or drag up/down to toggle Hero vs Mini-Bar
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (previewCollapseFraction > 0.45f) {
                                        animatePreviewExpanded()
                                    } else {
                                        animatePreviewTo(maxPreviewCollapsePx)
                                    }
                                }
                                .padding(top = 6.dp, bottom = 2.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(38.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.36f),
                                    ),
                            )
                        }
                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, bottom = 4.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                    items(AssemblyStudioTab.entries, key = { it.name }) { tab ->
                        val isSelected = activeStudioTab == tab
                        val isActive = when (tab) {
                            AssemblyStudioTab.HOOK -> hookTabActive
                            AssemblyStudioTab.CAPTIONS -> captionsTabActive
                            AssemblyStudioTab.TRIM -> trimTabActive
                            AssemblyStudioTab.AUDIO -> audioTabActive
                            AssemblyStudioTab.LOOK -> lookTabActive
                        }
                        val tabIcon = when (tab) {
                            AssemblyStudioTab.HOOK -> Icons.Default.Title
                            AssemblyStudioTab.CAPTIONS -> Icons.Default.Subtitles
                            AssemblyStudioTab.TRIM -> Icons.Default.ContentCut
                            AssemblyStudioTab.AUDIO -> Icons.Default.MusicNote
                            AssemblyStudioTab.LOOK -> Icons.Default.Tune
                        }
                        Surface(
                            onClick = { activeStudioTab = tab },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            },
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                },
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    imageVector = tabIcon,
                                    contentDescription = null,
                                    tint = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                )
                                if (isActive) {
                                    Spacer(Modifier.width(5.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(StudioTertiary),
                                    )
                                }
                            }
                        }
                    }
                }
                    }
                }

                // Scrollable controls for the selected Studio Tab (falls back to vertical sheet drag when a short tab doesn't overflow)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .draggable(
                            state = sheetDragState,
                            orientation = Orientation.Vertical,
                            enabled = !isImeVisible && !isAdjustDockOpen && controlsScrollState.maxValue == 0,
                            onDragStopped = { velocity -> snapPreviewToNearestDetent(velocity) },
                        )
                        .verticalScroll(controlsScrollState)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                if (activeStudioTab == AssemblyStudioTab.LOOK) {
                    // Color & Skin Tone Correction Card
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Tune,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "Skin Tone & Color",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    if (!hasStudioPolishPro) {
                                        ProPolishPill()
                                    }
                                }
                                if (!colorGrade.isIdentity) {
                                    TextButton(
                                        onClick = {
                                            showOriginal = false
                                            onResetColorGrade()
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    ) {
                                        Text("Reset", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }

                            if (state.shots.size >= 2) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Match color across shots",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = if (state.isAnalyzingShotColors) {
                                                "Analyzing shot white balance & brightness…"
                                            } else {
                                                "Evens out camera white balance & exposure differences between cuts."
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Switch(
                                        checked = state.matchColorAcrossShots,
                                        onCheckedChange = {
                                            showOriginal = false
                                            onToggleMatchColorAcrossShots()
                                        },
                                    )
                                }
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                )
                            }

                            // Skin Redness Reduction
                            val rednessPct = (state.skinRednessReduction * 100f).roundToInt()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Skin redness reduction",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = if (rednessPct == 0) "Off" else "$rednessPct%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (rednessPct > 0) StudioTertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }

                            val presets = listOf(
                                "Off" to VideoColorGrade.PRESET_OFF,
                                "Subtle" to VideoColorGrade.PRESET_SUBTLE,
                                "Medium" to VideoColorGrade.PRESET_MEDIUM,
                                "Strong" to VideoColorGrade.PRESET_STRONG,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                presets.forEach { (label, presetVal) ->
                                    val isSelected = abs(state.skinRednessReduction - presetVal) < 0.03f
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            showOriginal = false
                                            onUpdateSkinRedness(presetVal)
                                        },
                                        label = {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        },
                                    )
                                }
                            }

                            // Warmth / Coolness summary + on-demand slider dock right under the live preview
                            val warmthPct = (state.warmth * 100f).roundToInt()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "Warmth / Coolness",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        text = when {
                                            warmthPct == 0 -> "Neutral"
                                            warmthPct > 0 -> "Warmer +$warmthPct%"
                                            else -> "Cooler $warmthPct%"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = when {
                                            warmthPct > 0 -> DirectionStartAmber
                                            warmthPct < 0 -> DirectionEndCyan
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                AdjustUnderPreviewPill(
                                    label = if (activeAdjustDock == PreviewAdjustDock.COLOR_GRADE) {
                                        "Done"
                                    } else {
                                        "Fine-tune"
                                    },
                                    isActive = activeAdjustDock == PreviewAdjustDock.COLOR_GRADE,
                                    onClick = { toggleAdjustDock(PreviewAdjustDock.COLOR_GRADE) },
                                )
                            }
                        }
                    }
                }

                if (activeStudioTab == AssemblyStudioTab.TRIM) {
                    // Live Per-Shot Start/End Trim Nudge Bar (scrubs preview live as handles drag)
                    if (!isPreviewingBrandedClip && previewShot != null && previewShot.durationMs > 300L) {
                        val totalDurF = previewShot.durationMs.toFloat()
                        val startMs = if (state.autoCropSilence || previewShot.hasCustomTrim) {
                            previewShot.effectiveTrimStartMs
                        } else {
                            0L
                        }
                        val endMs = if (state.autoCropSilence || previewShot.hasCustomTrim) {
                            previewShot.effectiveTrimEndMs
                        } else {
                            previewShot.durationMs
                        }
                        val keptMs = (endMs - startMs).coerceAtLeast(0L)

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = String.format(
                                            Locale.US,
                                            "Trim: %.1fs – %.1fs (%.1fs kept)%s",
                                            startMs / 1000f,
                                            endMs / 1000f,
                                            keptMs / 1000f,
                                            if (state.isAnalyzingTrims) " • detecting…" else "",
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (previewShot.hasCustomTrim) {
                                            DirectionStartAmber
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    if (previewShot.hasCustomTrim) {
                                        Text(
                                            text = "Reset Auto",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.clickable {
                                                onResetShotTrim(previewShot.sceneId)
                                            },
                                        )
                                    }
                                }
                                StudioRangeSlider(
                                    value = startMs.toFloat().coerceIn(0f, totalDurF)..endMs.toFloat().coerceIn(0f, totalDurF),
                                    onValueChange = { range ->
                                        val newStart = range.start.toLong()
                                        val newEnd = range.endInclusive.toLong()
                                        val seekTarget = if (abs(newStart - startMs) >= abs(newEnd - endMs)) {
                                            newStart
                                        } else {
                                            newEnd
                                        }
                                        previewPlayer.seekTo(seekTarget)
                                        onUpdateShotTrim(previewShot.sceneId, newStart, newEnd)
                                    },
                                    valueRange = 0f..totalDurF,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(34.dp),
                                )
                            }
                        }
                    }

                    // Global Auto-Crop Silence Toggle + Cut Tightness Presets
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Auto-crop silence",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = "Trims dead air before & after speech. Tap \"Keep full\" on any shot for silent scene-setting footage.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = state.autoCropSilence,
                                    onCheckedChange = { onToggleGlobalAutoCrop() },
                                )
                            }

                            if (state.autoCropSilence) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "Cut tightness",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = state.cutTightness.description,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        CutTightness.entries.forEach { preset ->
                                            FilterChip(
                                                selected = state.cutTightness == preset,
                                                onClick = { onUpdateCutTightness(preset) },
                                                label = { Text(preset.label) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (activeStudioTab == AssemblyStudioTab.AUDIO) {
                    // Audio Polish & Background Music Card
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.GraphicEq,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Audio Polish & Music",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                if (!hasStudioPolishPro) {
                                    ProPolishPill()
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Match audio loudness",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = "Balances quiet & loud shots to -16 dBFS with soft limiter and 30ms click-free cuts.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = state.matchAudioLoudness,
                                    onCheckedChange = { onToggleMatchAudioLoudness() },
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Outdoor wind filter (85 Hz)",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = "Cuts low-frequency wind rumble & mic handling thumps while keeping voice crisp.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = state.windFilterEnabled,
                                    onCheckedChange = { onToggleWindFilter() },
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Voice isolation & room de-noise",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = "Reduces background TV, AC hum & room noise between words while boosting vocal clarity.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = state.voiceIsolationEnabled,
                                    onCheckedChange = { onToggleVoiceIsolation() },
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Quiet walk-in lead-in",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = "Softly ducks room noise before your first word so 3D hook titles, SFX & music open cleanly.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = state.quietLeadInEnabled,
                                    onCheckedChange = { onToggleQuietLeadIn() },
                                )
                            }

                            if (state.hookTitle.isActive) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "3D Hook sound FX",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = HookTitleSfxPlanner.describeActiveCues(state.hookTitle),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Switch(
                                        checked = state.hookTitle.soundFxEnabled,
                                        onCheckedChange = { onToggleHookTitleSoundFx() },
                                    )
                                }
                            }

                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.LibraryMusic,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "Background Music (auto-ducks under speech)",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                TextButton(
                                    onClick = { musicPicker.launch(arrayOf("audio/*")) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Upload", style = MaterialTheme.typography.labelMedium)
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                FilterChip(
                                    selected = state.selectedMusicId == null,
                                    onClick = { onSelectMusic(null) },
                                    label = { Text("None", style = MaterialTheme.typography.labelSmall) },
                                )
                                musicTracks.forEach { track ->
                                    val isSelected = state.selectedMusicId == track.id
                                    val durSuffix = if (track.durationMs > 0L) " · ${formatDuration(track.durationMs)}" else ""
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { onSelectMusic(track.id) },
                                        label = {
                                            Text(
                                                text = "${track.name}$durSuffix",
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        },
                                        trailingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Remove music ${track.name}",
                                                modifier = Modifier
                                                    .size(15.dp)
                                                    .clickable { musicPendingDelete = track },
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = StudioTertiary.copy(alpha = 0.22f),
                                            selectedLabelColor = StudioTertiary,
                                            selectedTrailingIconColor = StudioTertiary,
                                        ),
                                    )
                                }
                            }

                            if (selectedMusic != null) {
                                val volPct = (state.musicVolume * 100f).roundToInt()
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Music bed level",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        text = "$volPct%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StudioTertiary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                StudioSlider(
                                    value = state.musicVolume,
                                    onValueChange = onUpdateMusicVolume,
                                    valueRange = 0.05f..0.60f,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }

                if (activeStudioTab == AssemblyStudioTab.HOOK) {
                    val firstIncludedShot = state.shots.firstOrNull { it.included } ?: state.shots.firstOrNull()
                    // Opening Hook Title Card (Pro Studio Polish)
                    HookTitleControlsCard(
                        config = state.hookTitle,
                        aiSuggestions = state.hookTitleSuggestions,
                        aiRecommendsNoTitle = state.hookTitleAiRecommendsNone,
                        hasStudioPolishPro = hasStudioPolishPro,
                        hasWalkInLeadIn = firstIncludedShot?.walkInLeadInMs?.let { it > 0L } == true,
                        detectedHorizonLines = state.detectedHorizonLines,
                        isDetectingHorizonLines = state.isDetectingHorizonLines,
                        detectedWalkOutMs = state.detectedWalkOutMs,
                        walkOutDirection = state.walkOutDirection,
                        isDetectingWalkOut = state.isDetectingWalkOut,
                        firstShotDurationMs = firstIncludedShot?.durationMs ?: 8_000L,
                        onToggleEnabled = onToggleHookTitle,
                        onUpdateText = onUpdateHookTitleText,
                        onUpdateColor = onUpdateHookTitleColor,
                        onEditHookTitle = onEditHookTitle,
                        onUpdateStyle = onUpdateHookTitleStyle,
                        onUpdateLayoutMode = onUpdateHookTitleLayoutMode,
                        onUpdatePosition = onUpdateHookTitlePosition,
                        onSelectDetectedHorizonLine = onSelectDetectedHorizonLine,
                        onUpdateHorizonTilt = onUpdateHookTitleHorizonTilt,
                        onUpdateHorizonPerspectiveYaw = onUpdateHookTitleHorizonPerspectiveYaw,
                        onToggleClipBehindHorizon = onToggleHookTitleClipBehindHorizon,
                        onUpdateDuration = onUpdateHookTitleDuration,
                        onSelectWalkOutExit = onSelectHookTitleWalkOutExit,
                        onReplayWalkOutPreview = {
                            animatePreviewExpanded()
                            isPlaying = true
                            walkOutPreviewReplayToken += 1
                        },
                        onUpdateFontSizeScale = onUpdateHookTitleFontSizeScale,
                        onApplyPreset = onApplyHookTitlePreset,
                        onToggleBehindPerson = onToggleHookTitleBehindPerson,
                        onToggleCastSubjectShadow = onToggleHookTitleCastSubjectShadow,
                        onToggleMatchRoomLighting = onToggleHookTitleMatchRoomLighting,
                        onUpdateEntranceTransition = onUpdateHookTitleEntranceTransition,
                        onPreviewEntranceTransition = {
                            animatePreviewExpanded()
                            entrancePreviewReplayToken += 1
                        },
                        onUpdateExitTransition = onUpdateHookTitleExitTransition,
                        onPreviewExitTransition = {
                            animatePreviewExpanded()
                            exitPreviewReplayToken += 1
                        },
                        onToggleDropMotionBlur = onToggleHookTitleDropMotionBlur,
                        onToggleSoundFx = onToggleHookTitleSoundFx,
                        isSizeAdjustOpen = activeAdjustDock == PreviewAdjustDock.HOOK_SIZE,
                        onToggleSizeAdjust = { toggleAdjustDock(PreviewAdjustDock.HOOK_SIZE) },
                        isLineAdjustOpen = activeAdjustDock == PreviewAdjustDock.HOOK_LINE,
                        onToggleLineAdjust = { toggleAdjustDock(PreviewAdjustDock.HOOK_LINE) },
                        isWalkOutAdjustOpen = activeAdjustDock == PreviewAdjustDock.HOOK_WALK_OUT,
                        onToggleWalkOutAdjust = { toggleAdjustDock(PreviewAdjustDock.HOOK_WALK_OUT) },
                        proBadge = { ProPolishPill() },
                    )
                }

                if (activeStudioTab == AssemblyStudioTab.CAPTIONS) {
                    // Subtitles & Captions Export Card (Off / File Only for 3rd-party editors / Burned-In + File)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(
                            1.dp,
                            if (state.captionExportMode != CaptionExportMode.OFF) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                            },
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Subtitles,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = "Captions & Subtitles",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        if (!hasStudioPolishPro) {
                                            ProPolishPill()
                                        }
                                    }
                                    Text(
                                        text = when {
                                            !hasStudioPolishPro && state.captionExportMode == CaptionExportMode.FILE_ONLY ->
                                                "Exports a clean video + script-accurate .SRT / .VTT file for CapCut, YouTube & editors with VideoCrew Pro."
                                            !hasStudioPolishPro ->
                                                "Preview animated captions live. Export burned captions or .SRT / .VTT files with VideoCrew Pro."
                                            state.captionExportMode == CaptionExportMode.FILE_ONLY ->
                                                "Clean video (no burned text) + script-accurate .SRT / .VTT file ready for CapCut, YouTube, Premiere or LinkedIn."
                                            state.captionExportMode == CaptionExportMode.BURNED_AND_FILE ->
                                                "Renders creator-style captions onto the video plus exports a companion .SRT / .VTT file."
                                            else ->
                                                "Choose File Only for 3rd-party editors, or Burned + File for ready-to-post captions."
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                CaptionExportMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = state.captionExportMode == mode,
                                        onClick = { onUpdateCaptionExportMode(mode) },
                                        label = {
                                            Text(
                                                text = mode.label,
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        },
                                    )
                                }
                            }

                            AnimatedVisibility(visible = state.burnCaptions) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = "Caption style",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Text(
                                                text = state.captionStyle.subtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            CaptionStyle.entries.forEach { style ->
                                                FilterChip(
                                                    selected = state.captionStyle == style,
                                                    onClick = { onUpdateCaptionStyle(style) },
                                                    label = { Text(style.label, style = MaterialTheme.typography.labelSmall) },
                                                )
                                            }
                                        }
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = "Position",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Text(
                                                text = if (state.captionPosition == CaptionPosition.SOCIAL_SAFE) {
                                                    "Clears Reels / Shorts / TikTok UI"
                                                } else {
                                                    "Classic lower third"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            CaptionPosition.entries.forEach { pos ->
                                                FilterChip(
                                                    selected = state.captionPosition == pos,
                                                    onClick = { onUpdateCaptionPosition(pos) },
                                                    label = { Text(pos.label, style = MaterialTheme.typography.labelSmall) },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (activeStudioTab == AssemblyStudioTab.LOOK) {
                    // Intro Clip Picker Card (defaults to None; supports multiple saved intros)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Movie,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "Intro Clip",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    if (!hasStudioPolishPro) {
                                        ProPolishPill()
                                    }
                                }
                                TextButton(
                                    onClick = { introPicker.launch(arrayOf("video/*")) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Upload", style = MaterialTheme.typography.labelMedium)
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                FilterChip(
                                    selected = state.selectedIntroId == null,
                                    onClick = { onSelectIntro(null) },
                                    label = { Text("None", style = MaterialTheme.typography.labelSmall) },
                                )
                                intros.forEach { intro ->
                                    val isSelected = state.selectedIntroId == intro.id
                                    val durationSuffix = if (intro.durationMs > 0L) {
                                        " · ${formatDuration(intro.durationMs)}"
                                    } else {
                                        ""
                                    }
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { onSelectIntro(intro.id) },
                                        label = {
                                            Text(
                                                text = "${intro.name}$durationSuffix",
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        },
                                        trailingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Remove intro ${intro.name}",
                                                modifier = Modifier
                                                    .size(15.dp)
                                                    .clickable { introPendingDelete = intro },
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = StudioTertiary.copy(alpha = 0.22f),
                                            selectedLabelColor = StudioTertiary,
                                            selectedTrailingIconColor = StudioTertiary,
                                        ),
                                    )
                                }
                            }

                            Text(
                                text = if (intros.isEmpty()) {
                                    "Upload one or more intro clips to optionally prepend full-length at the start."
                                } else {
                                    "Defaults to None. Prepended full-length at the start without cropping or color grading."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    // Outro Clip Picker Card (defaults to None; supports multiple saved outros)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Movie,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "Outro Clip",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    if (!hasStudioPolishPro) {
                                        ProPolishPill()
                                    }
                                }
                                TextButton(
                                    onClick = { outroPicker.launch(arrayOf("video/*")) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Upload", style = MaterialTheme.typography.labelMedium)
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                FilterChip(
                                    selected = state.selectedOutroId == null,
                                    onClick = { onSelectOutro(null) },
                                    label = {
                                        Text(
                                            text = "None",
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    },
                                )
                                outros.forEach { outro ->
                                    val isSelected = state.selectedOutroId == outro.id
                                    val durationSuffix = if (outro.durationMs > 0L) {
                                        " · ${formatDuration(outro.durationMs)}"
                                    } else {
                                        ""
                                    }
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { onSelectOutro(outro.id) },
                                        label = {
                                            Text(
                                                text = "${outro.name}$durationSuffix",
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        },
                                        trailingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Remove outro ${outro.name}",
                                                modifier = Modifier
                                                    .size(15.dp)
                                                    .clickable { outroPendingDelete = outro },
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = StudioTertiary.copy(alpha = 0.22f),
                                            selectedLabelColor = StudioTertiary,
                                            selectedTrailingIconColor = StudioTertiary,
                                        ),
                                    )
                                }
                            }

                            Text(
                                text = if (outros.isEmpty()) {
                                    "Upload one or more outro clips to optionally append full-length at the end with original brand colors."
                                } else {
                                    "Defaults to None. Appended full-length at the end without cropping or color grading."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                if (activeStudioTab == AssemblyStudioTab.TRIM) {
                    // Shot Selection & Per-Shot Silence Control
                    Text(
                        text = "Shots (${includedCount}/${state.shots.size} included) • Tap a shot to preview & trim",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                    )

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        state.shots.forEachIndexed { idx, shot ->
                            val keepFull = !state.autoCropSilence || shot.preserveSilence
                            val isPreviewed = !isPreviewingBrandedClip && previewShot?.sceneId == shot.sceneId
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (shot.included) {
                                    MaterialTheme.colorScheme.surface
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                },
                                border = BorderStroke(
                                    width = if (isPreviewed) 1.5.dp else 1.dp,
                                    color = if (isPreviewed) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                    },
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectPreviewShot(shot.sceneId) },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 6.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Checkbox(
                                        checked = shot.included,
                                        onCheckedChange = { onToggleShotIncluded(shot.sceneId) },
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        val prefix = shot.shotNumber?.let { "Shot $it · " } ?: "${idx + 1}. "
                                        Text(
                                            text = "$prefix${shot.title}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = if (shot.included) {
                                                MaterialTheme.colorScheme.onSurface
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                        )
                                        val metaParts = buildList {
                                            add(if (shot.isFavoriteTake) "★ Take ${shot.takeNumber}" else "Take ${shot.takeNumber}")
                                            if (shot.durationMs > 0L) add(formatDuration(shot.durationMs))
                                            if (shot.hasCustomTrim) add("Custom trim")
                                            if (shot.wordCount == 0) add("No script (silent)")
                                            else if (shot.startHoldSeconds > 0f) {
                                                add(String.format(Locale.US, "+%.1fs lead-in", shot.startHoldSeconds))
                                            }
                                        }
                                        if (metaParts.isNotEmpty()) {
                                            Text(
                                                text = metaParts.joinToString(" • "),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (shot.isFavoriteTake) {
                                                    DirectionStartAmber
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    FilterChip(
                                        selected = keepFull,
                                        enabled = shot.included && state.autoCropSilence,
                                        onClick = { onToggleShotPreserveSilence(shot.sceneId) },
                                        label = {
                                            Text(
                                                text = if (keepFull) "Keep full" else "Auto-crop",
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (keepFull) {
                                                    Icons.AutoMirrored.Filled.VolumeOff
                                                } else {
                                                    Icons.Default.ContentCut
                                                },
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = DirectionEndCyan.copy(alpha = 0.22f),
                                            selectedLabelColor = DirectionEndCyan,
                                            selectedLeadingIconColor = DirectionEndCyan,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom sticky action bar (hidden while typing so the text field has ample vertical room)
            AnimatedVisibility(
                visible = !isImeVisible,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider()
                    val proPolishSummary = state.proPolishSummary
                    if (!hasStudioPolishPro && proPolishSummary.hasProPolish) {
                        Surface(
                            color = DirectionStartAmber.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.WorkspacePremium,
                                    contentDescription = null,
                                    tint = DirectionStartAmber,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "Previewing Studio Polish · Export with Pro or choose a free standard cut",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                    // Compact 1-line active export recipe so users see what's enabled before tapping Assemble
                    val activeRecipe = remember(
                        state.hookTitle,
                        state.captionExportMode,
                        state.autoCropSilence,
                        state.matchAudioLoudness,
                        state.windFilterEnabled,
                        state.voiceIsolationEnabled,
                        state.selectedMusicId,
                        state.matchColorAcrossShots,
                        state.skinRednessReduction,
                        state.warmth,
                        selectedIntro,
                        selectedOutro,
                    ) {
                        buildList {
                            if (state.hookTitle.isActive) {
                                add(
                                    if (state.hookTitle.placeBehindPerson) {
                                        "3D Hook (Behind)"
                                    } else {
                                        "3D Hook"
                                    },
                                )
                            }
                            when (state.captionExportMode) {
                                CaptionExportMode.BURNED_AND_FILE -> add("Captions + .SRT")
                                CaptionExportMode.FILE_ONLY -> add(".SRT / .VTT")
                                CaptionExportMode.OFF -> Unit
                            }
                            if (state.autoCropSilence) add("Auto-Crop")
                            if (state.matchAudioLoudness) add("Loudness")
                            if (state.windFilterEnabled) add("Wind Filter")
                            if (state.voiceIsolationEnabled) add("Voice Boost")
                            if (state.selectedMusicId != null) add("Music")
                            if (state.matchColorAcrossShots && state.shots.size >= 2) add("Color Match")
                            if (state.skinRednessReduction > 0.01f || abs(state.warmth) > 0.01f) add("Grade")
                            if (selectedIntro != null) add("Intro")
                            if (selectedOutro != null) add("Outro")
                        }
                    }
                    if (activeRecipe.isNotEmpty()) {
                        Text(
                            text = activeRecipe.joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, top = 6.dp),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Button(
                            onClick = onConfirm,
                            enabled = includedCount > 0,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.MovieCreation,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            val extras = buildList {
                                if (selectedIntro != null) add("Intro")
                                if (selectedOutro != null) add("Outro")
                            }
                            val label = if (extras.isNotEmpty()) {
                                "Assemble ($includedCount + ${extras.joinToString("+")})"
                            } else {
                                "Assemble ($includedCount)"
                            }
                            Text(
                                text = label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            }
        }
    }

    if (state.showProPolishExportPrompt && !hasStudioPolishPro) {
        val enabledFeatures = state.proPolishSummary.enabledFeatures
        AlertDialog(
            onDismissRequest = onDismissProExportPrompt,
            icon = {
                Icon(
                    imageVector = Icons.Default.WorkspacePremium,
                    contentDescription = null,
                    tint = DirectionStartAmber,
                )
            },
            title = {
                Text(
                    text = "Export with Studio Polish?",
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Your preview includes VideoCrew Pro enhancements:",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        enabledFeatures.forEach { feature ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = feature,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                    Text(
                        text = "Start your 7-day free Pro trial to export with Studio Polish, or export a clean standard cut for free.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(2.dp))
                    Button(
                        onClick = onStartProTrialFromExport,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(
                            text = "Start 7-Day Pro Trial & Export",
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    OutlinedButton(
                        onClick = onConfirmFreeStandardCut,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Export Standard Cut (Free)")
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = onDismissProExportPrompt) {
                    Text("Back to preview")
                }
            },
        )
    }

    introPendingDelete?.let { intro ->
        AlertDialog(
            onDismissRequest = { introPendingDelete = null },
            title = { Text("Remove intro clip?") },
            text = { Text("Remove \"${intro.name}\" from your saved intro clips?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteIntro(intro.id)
                        introPendingDelete = null
                    },
                ) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { introPendingDelete = null }) {
                    Text("Cancel")
                }
            },
        )
    }

    outroPendingDelete?.let { outro ->
        AlertDialog(
            onDismissRequest = { outroPendingDelete = null },
            title = { Text("Remove outro clip?") },
            text = {
                Text("Remove \"${outro.name}\" from your saved outro clips?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteOutro(outro.id)
                        outroPendingDelete = null
                    },
                ) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { outroPendingDelete = null }) {
                    Text("Cancel")
                }
            },
        )
    }

    musicPendingDelete?.let { track ->
        AlertDialog(
            onDismissRequest = { musicPendingDelete = null },
            title = { Text("Remove music track?") },
            text = { Text("Remove \"${track.name}\" from your saved music library?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteMusic(track.id)
                        musicPendingDelete = null
                    },
                ) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { musicPendingDelete = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@androidx.compose.ui.tooling.preview.Preview(
    name = "Assembly Studio",
    device = "spec:width=412dp,height=915dp,dpi=420",
    showBackground = true,
)
@Composable
private fun AssemblyStudioPreview() {
    com.uppergrades.videoprodpro.ui.theme.ProdProTheme {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Assemble Scene Video",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "3 Lighting Tips for Solo Creators",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = {}) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                // Stylized Live GPU Preview Box
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(195.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF151C26)),
                ) {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(44.dp),
                        )
                        Text(
                            text = "Live Media3 GPU Preview · 1080×1920",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.72f),
                        )
                    }
                    Surface(
                        color = Color.Black.copy(alpha = 0.62f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp),
                    ) {
                        Text(
                            text = "Preview: Shot 1 · Hook — Window Key Light",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    Surface(
                        color = StudioTertiary.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Default.Compare, null, tint = Color.Black, modifier = Modifier.size(14.dp))
                            Text("Graded", color = Color.Black, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Trim Bar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Shot 1 trim: 0.4s → 10.9s (10.5s kept)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "Auto-trimmed",
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioTertiary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    StudioRangeSlider(
                        value = 0.04f..0.94f,
                        onValueChange = {},
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp),
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Skin Tone & Color Card
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Default.Tune, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Text("Skin Tone & Color", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Match color across shots", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                    Text("Evens out white balance & exposure between cuts.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(checked = true, onCheckedChange = {})
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Skin Redness Reduction", style = MaterialTheme.typography.labelSmall)
                                Text("24%", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                            }
                            StudioSlider(value = 0.24f, onValueChange = {}, modifier = Modifier.height(24.dp))
                        }
                    }

                    // Pacing & Cuts Card
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Default.ContentCut, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Text("Silence Trim & Cut Tightness", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = false, onClick = {}, label = { Text("Tight") })
                                FilterChip(selected = true, onClick = {}, label = { Text("Natural") })
                                FilterChip(selected = false, onClick = {}, label = { Text("Relaxed") })
                            }
                        }
                    }

                    // Audio & Captions Card
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Default.GraphicEq, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Text("Audio Polish, Music & Captions", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text("Normalize loudness & wind filter", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                Switch(checked = true, onCheckedChange = {})
                            }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text("Burn captions + export .SRT", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                Switch(checked = true, onCheckedChange = {})
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("3 shots · ~28s total", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text("100% on-device Media3 export", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Button(onClick = {}, shape = RoundedCornerShape(12.dp)) {
                            Icon(Icons.Default.MovieCreation, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Assemble")
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AdjustUnderPreviewPill(
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = if (isActive) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (isActive) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            },
        ),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Tune,
                contentDescription = null,
                tint = if (isActive) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onPrimaryContainer
                },
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (isActive) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onPrimaryContainer
                },
            )
        }
    }
}

@Composable
private fun PreviewLiveAdjustDock(
    dock: PreviewAdjustDock,
    hookTitle: HookTitleConfig,
    firstShotDurationMs: Long,
    skinRednessReduction: Float,
    warmth: Float,
    isColorGradeIdentity: Boolean,
    onUpdateHorizonY: (Float) -> Unit,
    onUpdateHorizonTilt: (Float) -> Unit,
    onUpdateHorizonPerspectiveYaw: (Float) -> Unit,
    onUpdateFontSizeScale: (Float) -> Unit,
    onUpdateWalkOutTriggerMs: (Long) -> Unit,
    onReplayWalkOutPreview: () -> Unit,
    onUpdateSkinRedness: (Float) -> Unit,
    onUpdateWarmth: (Float) -> Unit,
    onResetColorGrade: () -> Unit,
    onDone: () -> Unit,
) {
    val dockTitle = when (dock) {
        PreviewAdjustDock.HOOK_LINE -> "Surface Line & Perspective"
        PreviewAdjustDock.HOOK_SIZE -> "Title Size"
        PreviewAdjustDock.HOOK_WALK_OUT -> "Walk-Out Collapse Timing"
        PreviewAdjustDock.COLOR_GRADE -> "Skin Tone & Warmth"
        PreviewAdjustDock.NONE -> return
    }

    val safeClipMs = firstShotDurationMs.coerceAtLeast(2_500L)
    val maxTriggerMs = (safeClipMs - 300L).coerceAtLeast(1_500L)
    val activeTriggerMs = (hookTitle.resolveExitStartMs(safeClipMs) ?: 3_000L)
        .coerceIn(1_000L, maxTriggerMs)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 4.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            // Compact header with live context action + Done button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = dockTitle,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    when (dock) {
                        PreviewAdjustDock.HOOK_LINE -> {
                            val hasTilt = abs(hookTitle.resolvedHorizonLineTiltDeg) >= 0.1f
                            val hasPersp = abs(hookTitle.resolvedHorizonPerspectiveYawDeg) >= 0.5f
                            if (hasTilt || hasPersp) {
                                TextButton(
                                    onClick = {
                                        onUpdateHorizonTilt(0f)
                                        onUpdateHorizonPerspectiveYaw(0f)
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.height(28.dp),
                                ) {
                                    Text(
                                        text = if (hasPersp) "Flat & Level" else "Level",
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            }
                        }
                        PreviewAdjustDock.HOOK_WALK_OUT -> {
                            TextButton(
                                onClick = onReplayWalkOutPreview,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier.height(28.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Replay,
                                    contentDescription = "Replay walk-out",
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(Modifier.width(3.dp))
                                Text("Replay", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        PreviewAdjustDock.COLOR_GRADE -> {
                            if (!isColorGradeIdentity) {
                                TextButton(
                                    onClick = onResetColorGrade,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.height(28.dp),
                                ) {
                                    Text("Reset", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        else -> Unit
                    }
                    FilledTonalButton(
                        onClick = onDone,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.height(28.dp),
                    ) {
                        Text(
                            text = "Done",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            when (dock) {
                PreviewAdjustDock.HOOK_LINE -> {
                    var selectedAxis by remember { mutableStateOf(SurfaceSliderAxis.HEIGHT) }
                    val yPct = (hookTitle.resolvedHorizonLineYFraction * 100f).roundToInt()
                    val tilt = hookTitle.resolvedHorizonLineTiltDeg
                    val angleText = if (abs(tilt) < 0.1f) {
                        "0°"
                    } else {
                        String.format(Locale.US, "%+.1f°", tilt)
                    }
                    val perspYaw = hookTitle.resolvedHorizonPerspectiveYawDeg
                    val perspText = when {
                        abs(perspYaw) < 0.5f -> "0°"
                        perspYaw > 0f -> "R +${perspYaw.roundToInt()}°"
                        else -> "L ${perspYaw.roundToInt()}°"
                    }

                    // Compact 3-chip selector sharing ONE slider so the live preview stays generous
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val axisChips = listOf(
                            Triple(SurfaceSliderAxis.HEIGHT, "Height", "$yPct%"),
                            Triple(SurfaceSliderAxis.TILT, "Tilt", angleText),
                            Triple(SurfaceSliderAxis.DEPTH, "Depth", perspText),
                        )
                        axisChips.forEach { (axis, label, valueText) ->
                            val isSelected = selectedAxis == axis
                            Surface(
                                onClick = { selectedAxis = axis },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                    },
                                ),
                                modifier = Modifier.weight(1f),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "$label · $valueText",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    when (selectedAxis) {
                        SurfaceSliderAxis.HEIGHT -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                TextButton(
                                    onClick = { onUpdateHorizonY(hookTitle.resolvedHorizonLineYFraction - 0.01f) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.heightIn(min = 36.dp),
                                ) {
                                    Text("Up", style = MaterialTheme.typography.labelSmall)
                                }
                                StudioSlider(
                                    value = hookTitle.resolvedHorizonLineYFraction,
                                    onValueChange = onUpdateHorizonY,
                                    valueRange = HookTitleConfig.MIN_HORIZON_Y_FRACTION..HookTitleConfig.MAX_HORIZON_Y_FRACTION,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    onClick = { onUpdateHorizonY(hookTitle.resolvedHorizonLineYFraction + 0.01f) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.heightIn(min = 36.dp),
                                ) {
                                    Text("Down", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        SurfaceSliderAxis.TILT -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                TextButton(
                                    onClick = { onUpdateHorizonTilt(tilt - 0.5f) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.heightIn(min = 36.dp),
                                ) {
                                    Text("-0.5°", style = MaterialTheme.typography.labelSmall)
                                }
                                StudioSlider(
                                    value = tilt,
                                    onValueChange = onUpdateHorizonTilt,
                                    valueRange = HookTitleConfig.MIN_HORIZON_TILT_DEG..HookTitleConfig.MAX_HORIZON_TILT_DEG,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    onClick = { onUpdateHorizonTilt(tilt + 0.5f) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.heightIn(min = 36.dp),
                                ) {
                                    Text("+0.5°", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        SurfaceSliderAxis.DEPTH -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                TextButton(
                                    onClick = { onUpdateHorizonPerspectiveYaw(perspYaw - 5f) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.heightIn(min = 36.dp),
                                ) {
                                    Text("-5°", style = MaterialTheme.typography.labelSmall)
                                }
                                StudioSlider(
                                    value = perspYaw,
                                    onValueChange = onUpdateHorizonPerspectiveYaw,
                                    valueRange = HookTitleConfig.MIN_HORIZON_PERSPECTIVE_YAW_DEG..HookTitleConfig.MAX_HORIZON_PERSPECTIVE_YAW_DEG,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    onClick = { onUpdateHorizonPerspectiveYaw(perspYaw + 5f) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.heightIn(min = 36.dp),
                                ) {
                                    Text("+5°", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }

                PreviewAdjustDock.HOOK_SIZE -> {
                    val scalePct = (hookTitle.fontSizeScale * 100f).roundToInt()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Scale",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "$scalePct%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        TextButton(
                            onClick = {
                                onUpdateFontSizeScale(
                                    (hookTitle.fontSizeScale - 0.10f).coerceIn(
                                        HookTitleConfig.MIN_FONT_SIZE_SCALE,
                                        HookTitleConfig.MAX_FONT_SIZE_SCALE,
                                    ),
                                )
                            },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            modifier = Modifier.height(26.dp),
                        ) {
                            Text("−10%", style = MaterialTheme.typography.labelSmall)
                        }
                        StudioSlider(
                            value = hookTitle.fontSizeScale.coerceIn(
                                HookTitleConfig.MIN_FONT_SIZE_SCALE,
                                HookTitleConfig.MAX_FONT_SIZE_SCALE,
                            ),
                            onValueChange = onUpdateFontSizeScale,
                            valueRange = HookTitleConfig.MIN_FONT_SIZE_SCALE..HookTitleConfig.MAX_FONT_SIZE_SCALE,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = {
                                onUpdateFontSizeScale(
                                    (hookTitle.fontSizeScale + 0.10f).coerceIn(
                                        HookTitleConfig.MIN_FONT_SIZE_SCALE,
                                        HookTitleConfig.MAX_FONT_SIZE_SCALE,
                                    ),
                                )
                            },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            modifier = Modifier.height(26.dp),
                        ) {
                            Text("+10%", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                PreviewAdjustDock.HOOK_WALK_OUT -> {
                    val triggerSecText = String.format(Locale.US, "%.1fs", activeTriggerMs / 1000f)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Collapse starts at",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = triggerSecText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    StudioSlider(
                        value = activeTriggerMs.toFloat(),
                        onValueChange = { onUpdateWalkOutTriggerMs(it.roundToInt().toLong()) },
                        valueRange = 1_000f..maxTriggerMs.toFloat().coerceAtLeast(1_500f),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                PreviewAdjustDock.COLOR_GRADE -> {
                    val rednessPct = (skinRednessReduction * 100f).roundToInt()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Skin redness reduction",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = if (rednessPct == 0) "Off" else "$rednessPct%",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (rednessPct > 0) StudioTertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    StudioSlider(
                        value = skinRednessReduction,
                        onValueChange = onUpdateSkinRedness,
                        valueRange = 0f..1f,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    val warmthPct = (warmth * 100f).roundToInt()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Warmth / Coolness",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = when {
                                warmthPct == 0 -> "Neutral"
                                warmthPct > 0 -> "Warmer +$warmthPct%"
                                else -> "Cooler $warmthPct%"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                warmthPct > 0 -> DirectionStartAmber
                                warmthPct < 0 -> DirectionEndCyan
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    StudioSlider(
                        value = warmth,
                        onValueChange = onUpdateWarmth,
                        valueRange = -1f..1f,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                PreviewAdjustDock.NONE -> Unit
            }
        }
    }
}
