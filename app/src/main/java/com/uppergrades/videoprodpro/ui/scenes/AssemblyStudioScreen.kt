package com.uppergrades.videoprodpro.ui.scenes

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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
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
import com.uppergrades.videoprodpro.domain.CutTightness
import com.uppergrades.videoprodpro.domain.HookTitleEntranceTransition
import com.uppergrades.videoprodpro.domain.HookTitleExitTransition
import com.uppergrades.videoprodpro.domain.HookTitleLayoutMode
import com.uppergrades.videoprodpro.domain.HookTitleLookPreset
import com.uppergrades.videoprodpro.domain.HookTitlePosition
import com.uppergrades.videoprodpro.domain.HookTitleStyle
import com.uppergrades.videoprodpro.domain.ShotColorCorrection
import com.uppergrades.videoprodpro.domain.SkinToneColorLut
import com.uppergrades.videoprodpro.domain.VideoColorGrade
import com.uppergrades.videoprodpro.ui.billing.StudioPaywallSheet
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

    val percent = (state.progressFraction.coerceIn(0f, 1f) * 100f).toInt()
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
                LinearProgressIndicator(
                    progress = { state.progressFraction.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = state.stage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Minimize to keep browsing, or lock your phone — VideoCrew finishes in the background and notifies you.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                )
            }
        },
        confirmButton = {
            FilledTonalButton(onClick = { viewModel.minimizeAssembly() }) {
                Text("Background")
            }
        },
        dismissButton = {
            TextButton(onClick = { viewModel.cancelAssembly() }) {
                Text("Cancel")
            }
        },
    )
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
                                onClick = { viewModel.cancelAssembly() },
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Cancel assembly",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        LinearProgressIndicator(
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
                            modifier = Modifier.size(34.dp),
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
        onToggleBurnCaptions = { viewModel.toggleBurnCaptions() },
        onToggleHookTitle = { viewModel.toggleHookTitle() },
        onUpdateHookTitleText = { viewModel.updateHookTitleText(it) },
        onUpdateHookTitleColor = { viewModel.updateHookTitleColor(it) },
        onUpdateHookTitleStyle = { viewModel.updateHookTitleStyle(it) },
        onUpdateHookTitleLayoutMode = { viewModel.updateHookTitleLayoutMode(it) },
        onUpdateHookTitlePosition = { viewModel.updateHookTitlePosition(it) },
        onSelectDetectedHorizonLine = { viewModel.selectDetectedHorizonLine(it) },
        onUpdateHookTitleHorizonY = { viewModel.updateHookTitleHorizonY(it) },
        onUpdateHookTitleHorizonTilt = { viewModel.updateHookTitleHorizonTilt(it) },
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
    TRIM("Trim"),
    AUDIO("Audio"),
    LOOK("Look"),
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
    onToggleBurnCaptions: () -> Unit,
    onToggleHookTitle: () -> Unit,
    onUpdateHookTitleText: (String) -> Unit,
    onUpdateHookTitleColor: (Long) -> Unit,
    onUpdateHookTitleStyle: (HookTitleStyle) -> Unit,
    onUpdateHookTitleLayoutMode: (HookTitleLayoutMode) -> Unit,
    onUpdateHookTitlePosition: (HookTitlePosition) -> Unit,
    onSelectDetectedHorizonLine: (com.uppergrades.videoprodpro.domain.DetectedHorizontalLine) -> Unit,
    onUpdateHookTitleHorizonY: (Float) -> Unit,
    onUpdateHookTitleHorizonTilt: (Float) -> Unit,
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

    // Scroll-linked preview collapse: scrolling down into controls smoothly shrinks the video stage
    // to a compact live mini-preview (~96dp) with zero scroll jitter; scrolling back to the top or
    // tapping Expand / Replay glides it right back to full size.
    val maxPreviewCollapsePx = with(density) { 188.dp.toPx() }
    var previewCollapsePx by remember { mutableFloatStateOf(0f) }
    val previewCollapseFraction = (previewCollapsePx / maxPreviewCollapsePx).coerceIn(0f, 1f)

    fun animatePreviewExpanded() {
        if (previewCollapsePx <= 0.5f) return
        coroutineScope.launch {
            animate(
                initialValue = previewCollapsePx,
                targetValue = 0f,
            ) { value, _ ->
                previewCollapsePx = value
            }
        }
    }

    val previewNestedScrollConnection = remember(maxPreviewCollapsePx, isImeVisible) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (isImeVisible) return Offset.Zero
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
                if (isImeVisible) return Offset.Zero
                val dy = available.y
                if (dy > 0f && previewCollapsePx > 0f) {
                    val next = (previewCollapsePx - dy).coerceIn(0f, maxPreviewCollapsePx)
                    val consumedExpand = previewCollapsePx - next
                    previewCollapsePx = next
                    return Offset(0f, consumedExpand)
                }
                return Offset.Zero
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .nestedScroll(previewNestedScrollConnection),
        ) {
            // Header (compacts with a 1-tap Done button while typing so controls & preview fit comfortably)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = if (isImeVisible) 4.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Assemble Scene Video",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    if (!isImeVisible) {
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
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }
            }

            // Live GPU Preview Box (adapts to portrait 9:16 vs landscape 16:9 with WYSIWYG hook title)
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
                    entrancePreviewReplayToken = entrancePreviewReplayToken,
                    exitPreviewReplayToken = exitPreviewReplayToken,
                    walkOutPreviewReplayToken = walkOutPreviewReplayToken,
                    firstShotTrimStartMs = firstIncludedShot?.effectiveTrimStartMs ?: 0L,
                    firstShotDurationMs = firstIncludedShot?.durationMs ?: 8_000L,
                    burnCaptions = state.burnCaptions,
                    captionSpokenScript = previewShot?.spokenScript,
                    compactForIme = isImeVisible,
                    collapseFraction = previewCollapseFraction,
                    onRequestExpand = { animatePreviewExpanded() },
                )
            }

            // Compact 4-tab Studio Tool Strip right below the live video preview
            var activeStudioTab by remember { mutableStateOf(AssemblyStudioTab.HOOK) }
            val controlsScrollState = rememberScrollState()
            LaunchedEffect(activeStudioTab) {
                controlsScrollState.scrollTo(0)
                animatePreviewExpanded()
            }
            val hookTabActive = state.hookTitle.isActive || state.burnCaptions
            val trimTabActive = state.autoCropSilence || state.shots.any { it.hasCustomTrim }
            val audioTabActive = state.selectedMusicId != null || state.windFilterEnabled || state.matchAudioLoudness
            val lookTabActive = state.skinRednessReduction > 0.01f ||
                abs(state.warmth) > 0.01f ||
                state.selectedIntroId != null ||
                state.selectedOutroId != null ||
                (state.matchColorAcrossShots && state.shots.size >= 2)

            AnimatedVisibility(
                visible = !isImeVisible,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(top = 8.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AssemblyStudioTab.entries.forEach { tab ->
                        val isSelected = activeStudioTab == tab
                        val isActive = when (tab) {
                            AssemblyStudioTab.HOOK -> hookTabActive
                            AssemblyStudioTab.TRIM -> trimTabActive
                            AssemblyStudioTab.AUDIO -> audioTabActive
                            AssemblyStudioTab.LOOK -> lookTabActive
                        }
                        val tabIcon = when (tab) {
                            AssemblyStudioTab.HOOK -> Icons.Default.Title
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
                            modifier = Modifier.weight(1f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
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
                                Spacer(Modifier.width(4.dp))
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
                                    Spacer(Modifier.width(4.dp))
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

            // Scrollable controls for the selected Studio Tab
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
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

                            Slider(
                                value = state.skinRednessReduction,
                                onValueChange = {
                                    showOriginal = false
                                    onUpdateSkinRedness(it)
                                },
                                valueRange = 0f..1f,
                                modifier = Modifier.fillMaxWidth(),
                            )

                            // Warmth / Coolness Tint
                            val warmthPct = (state.warmth * 100f).roundToInt()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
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

                            Slider(
                                value = state.warmth,
                                onValueChange = {
                                    showOriginal = false
                                    onUpdateWarmth(it)
                                },
                                valueRange = -1f..1f,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Cooler",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = DirectionEndCyan.copy(alpha = 0.85f),
                                )
                                Text(
                                    text = "Neutral",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "Warmer",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = DirectionStartAmber.copy(alpha = 0.85f),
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
                                RangeSlider(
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
                                Slider(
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
                        onUpdateStyle = onUpdateHookTitleStyle,
                        onUpdateLayoutMode = onUpdateHookTitleLayoutMode,
                        onUpdatePosition = onUpdateHookTitlePosition,
                        onSelectDetectedHorizonLine = onSelectDetectedHorizonLine,
                        onUpdateHorizonY = onUpdateHookTitleHorizonY,
                        onUpdateHorizonTilt = onUpdateHookTitleHorizonTilt,
                        onToggleClipBehindHorizon = onToggleHookTitleClipBehindHorizon,
                        onUpdateDuration = onUpdateHookTitleDuration,
                        onSelectWalkOutExit = onSelectHookTitleWalkOutExit,
                        onUpdateWalkOutTriggerMs = onUpdateHookTitleWalkOutTriggerMs,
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
                        proBadge = { ProPolishPill() },
                    )

                    // Subtitles & Burned-In Captions Card
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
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
                                        text = "Burn captions into video",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    if (!hasStudioPolishPro) {
                                        ProPolishPill()
                                    }
                                }
                                Text(
                                    text = if (hasStudioPolishPro) {
                                        "Renders crisp lower-third subtitles directly onto the video. A companion .srt file is always generated too."
                                    } else {
                                        "Try lower-third captions live in preview. Export burned-in captions & .srt with VideoCrew Pro."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = state.burnCaptions,
                                onCheckedChange = { onToggleBurnCaptions() },
                            )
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
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = onConfirm,
                            enabled = includedCount > 0,
                            modifier = Modifier.weight(1.4f),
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
                    RangeSlider(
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
                            Slider(value = 0.24f, onValueChange = {}, modifier = Modifier.height(24.dp))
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
