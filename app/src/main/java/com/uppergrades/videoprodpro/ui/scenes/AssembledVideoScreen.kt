package com.uppergrades.videoprodpro.ui.scenes

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.uppergrades.videoprodpro.analytics.PaywallSource
import com.uppergrades.videoprodpro.camera.AssembledVideoResult
import com.uppergrades.videoprodpro.ui.billing.StudioPaywallSheet
import com.uppergrades.videoprodpro.ui.takes.formatDuration
import com.uppergrades.videoprodpro.ui.theme.DirectionStartAmber
import com.uppergrades.videoprodpro.ui.theme.StudioTertiary
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

internal fun formatAssembledFileSize(bytes: Long): String {
    if (bytes <= 0L) return ""
    val kb = bytes / 1024.0
    if (kb < 1024.0) return "${kb.roundToInt().coerceAtLeast(1)} KB"
    val mb = kb / 1024.0
    return if (mb < 100.0) {
        String.format(Locale.US, "%.1f MB", mb)
    } else {
        "${mb.roundToInt()} MB"
    }
}

@Composable
fun AssembledVideoScreen(
    viewModel: ScenesViewModel,
) {
    val context = LocalContext.current
    val assemblyUiState by viewModel.assemblyUiState.collectAsStateWithLifecycle()
    val billingState by viewModel.billingState.collectAsStateWithLifecycle()
    val hasStudioPolishPro by viewModel.hasStudioPolishPro.collectAsStateWithLifecycle()
    var showMilestonePaywall by remember { mutableStateOf(false) }

    // Retain the last Completed state across exit navigation transitions so the player doesn't flash blank.
    var lastCompletedState by remember { mutableStateOf<SceneAssemblyUiState.Completed?>(null) }
    val activeState = (assemblyUiState as? SceneAssemblyUiState.Completed)?.also {
        lastCompletedState = it
    } ?: lastCompletedState

    LaunchedEffect(hasStudioPolishPro) {
        if (hasStudioPolishPro && showMilestonePaywall) {
            showMilestonePaywall = false
        }
    }

    BackHandler {
        viewModel.dismissAssembledVideo()
    }

    val state = activeState ?: return

    val archiveSuggestion by viewModel.archiveSuggestion.collectAsStateWithLifecycle()
    archiveSuggestion?.let { suggestion ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissArchiveSuggestion() },
            title = { Text("Saved to Photos") },
            text = {
                Text(
                    "Archive \"${suggestion.title}\" to tidy your scene list? " +
                        "You can restore it any time from Archived.",
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.acceptArchiveSuggestion() }) { Text("Archive") }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissArchiveSuggestion() }) { Text("Keep in list") }
            },
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AssembledVideoPlayerContent(
            result = state.result,
            fileSizeBytes = state.fileSizeBytes,
            isExportedToPhotos = state.isExportedToPhotos,
            showMilestoneProNudge = state.showMilestoneProNudge && !hasStudioPolishPro,
            onDismiss = { viewModel.dismissAssembledVideo() },
            onExportToPhotos = { viewModel.exportAssembledVideoToPhotos(state.result) },
            onShare = {
                viewModel.takeStorageManager.createShareIntentForFile(
                    file = File(state.result.filePath),
                    displayName = state.result.displayName,
                    preferredMediaStoreUri = state.exportedMediaStoreUri,
                )?.let { intent ->
                    context.startActivity(intent)
                }
            },
            hasCaptionsFile = state.result.srtFilePath?.let { File(it).exists() } == true,
            onSaveSrtToDownloads = { viewModel.saveCaptionsToDownloads(state.result, asVtt = false) },
            onSaveVttToDownloads = { viewModel.saveCaptionsToDownloads(state.result, asVtt = true) },
            onShareSrt = {
                viewModel.createShareCaptionsIntent(state.result, asVtt = false)?.let { intent ->
                    context.startActivity(intent)
                }
            },
            onShareVtt = {
                viewModel.createShareCaptionsIntent(state.result, asVtt = true)?.let { intent ->
                    context.startActivity(intent)
                }
            },
            onShareVideoAndSrtBundle = {
                viewModel.createShareVideoAndCaptionsBundleIntent(
                    result = state.result,
                    preferredVideoMediaStoreUri = state.exportedMediaStoreUri,
                )?.let { intent ->
                    context.startActivity(intent)
                }
            },
            onCopyPlainTranscript = {
                val transcript = viewModel.readPlainTranscript(state.result)
                if (transcript != null) {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    clipboard?.setPrimaryClip(ClipData.newPlainText("Transcript", transcript))
                    viewModel.notifyMessage("Copied transcript to clipboard")
                } else {
                    viewModel.notifyMessage("Transcript unavailable")
                }
            },
            onTweakAndReassemble = if (state.sceneIds.isNotEmpty()) {
                {
                    viewModel.reopenAssemblyFromCompleted(
                        sceneTitle = state.result.sceneTitle,
                        sceneIds = state.sceneIds,
                    )
                }
            } else {
                null
            },
            onDeleteVideo = if (state.sceneIds.isNotEmpty()) {
                { viewModel.deleteAssembledVideo(state.sceneIds) }
            } else {
                null
            },
            onOpenProPaywall = {
                viewModel.logAssemblyPaywallShown(PaywallSource.EXPORT_MILESTONE)
                showMilestonePaywall = true
            },
            onDismissMilestoneNudge = { viewModel.dismissExportMilestoneNudge() },
        )

        ScenesMessageHost(
            viewModel = viewModel,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 96.dp),
        )
    }

    if (showMilestonePaywall) {
        StudioPaywallSheet(
            billingState = billingState,
            headline = "Upgrade Your Studio Workflow",
            subtitle = "Save even more time on every video with burned-in captions, Studio color & audio polish, and Projects.",
            onPurchaseOffer = { activity, offer ->
                viewModel.launchStudioPurchase(activity, offer, source = PaywallSource.EXPORT_MILESTONE)
            },
            onRestorePurchases = viewModel::restoreStudioPurchases,
            onUseOwnApiKey = null,
            onDismiss = { showMilestonePaywall = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AssembledVideoPlayerContent(
    result: AssembledVideoResult,
    fileSizeBytes: Long = 0L,
    isExportedToPhotos: Boolean,
    showMilestoneProNudge: Boolean = false,
    onDismiss: () -> Unit,
    onExportToPhotos: () -> Unit,
    onShare: () -> Unit,
    hasCaptionsFile: Boolean = false,
    onSaveSrtToDownloads: () -> Unit = {},
    onSaveVttToDownloads: () -> Unit = {},
    onShareSrt: () -> Unit = {},
    onShareVtt: () -> Unit = {},
    onShareVideoAndSrtBundle: () -> Unit = {},
    onCopyPlainTranscript: () -> Unit = {},
    onTweakAndReassemble: (() -> Unit)? = null,
    onDeleteVideo: (() -> Unit)? = null,
    onOpenProPaywall: () -> Unit = {},
    onDismissMilestoneNudge: () -> Unit = {},
) {
    val context = LocalContext.current
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showCaptionsExportSheet by remember { mutableStateOf(false) }
    val resolvedSizeBytes = remember(result.filePath, fileSizeBytes) {
        if (fileSizeBytes > 0L) fileSizeBytes else File(result.filePath).length().coerceAtLeast(0L)
    }
    val player = remember(result.filePath) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(File(result.filePath))))
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(player) {
        onDispose { player.release() }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color.Black,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = result.sceneTitle,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val subtitleParts = buildList {
                        add("${result.clipCount} ${if (result.clipCount == 1) "clip" else "clips"}")
                        add(formatDuration(result.totalDurationMs))
                        formatAssembledFileSize(resolvedSizeBytes).takeIf { it.isNotBlank() }?.let { add(it) }
                        if (result.trimmedSilenceMs > 0L) {
                            add("${String.format(Locale.US, "%.1fs", result.trimmedSilenceMs / 1000f)} cropped")
                        }
                        if (result.matchedColorAcrossShots) add("Color matched")
                        result.colorGrade.summaryLabel()?.let { add(it) }
                        if (result.matchedAudioLoudness) add("Audio balanced")
                        if (result.windFilterApplied) add("Wind 85 Hz")
                        if (result.burnedCaptions) add("Burned captions")
                        if (!result.hookTitleText.isNullOrBlank()) {
                            add(if (result.hookTitleBehindPerson) "3D depth hook" else "Hook title")
                        }
                        result.introName?.let { add("Intro: $it") }
                        result.outroName?.let { add("Outro: $it") }
                        result.musicName?.let { add("Music: $it") }
                    }
                    Text(
                        text = subtitleParts.joinToString(" • "),
                        color = Color(0xFFBDBDBD),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (onTweakAndReassemble != null) {
                    Surface(
                        onClick = {
                            player.pause()
                            onTweakAndReassemble()
                        },
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                        modifier = Modifier.padding(end = 4.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Tweak",
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
                if (onDeleteVideo != null) {
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete assembled video",
                            tint = Color(0xFFFF6B6B),
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close preview",
                        tint = Color.White,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            this.player = player
                            useController = true
                            keepScreenOn = true
                        }
                    },
                    update = { view ->
                        view.player = player
                        view.keepScreenOn = true
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Surface(
                color = Color(0xFF14171D),
                modifier = Modifier.fillMaxWidth(),
            ) {
                var showCropDetails by remember { mutableStateOf(false) }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = result.displayName,
                            color = Color(0xFF9EA6B4),
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (result.clipSummaries.isNotEmpty()) {
                            TextButton(
                                onClick = { showCropDetails = !showCropDetails },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = if (showCropDetails) "Hide crop details" else "Crop details",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                                Icon(
                                    imageVector = if (showCropDetails) {
                                        Icons.Default.ExpandMore
                                    } else {
                                        Icons.Default.ExpandLess
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                    if (showCropDetails && result.clipSummaries.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 140.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            result.clipSummaries.forEachIndexed { idx, summary ->
                                val detail = if (summary.keptFullClip) {
                                    "Full clip kept (${formatDuration(summary.keptDurationMs)})"
                                } else {
                                    String.format(
                                        Locale.US,
                                        "%s kept • -%.1fs start / -%.1fs end",
                                        formatDuration(summary.keptDurationMs),
                                        summary.trimmedStartMs / 1000f,
                                        summary.trimmedEndMs / 1000f,
                                    )
                                }
                                Text(
                                    text = "${idx + 1}. ${summary.title}: $detail",
                                    color = Color(0xFFB8C0CE),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    if (showMilestoneProNudge) {
                        Surface(
                            color = Color(0xFF1D2432),
                            border = BorderStroke(1.dp, DirectionStartAmber.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(12.dp),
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
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.WorkspacePremium,
                                        contentDescription = null,
                                        tint = DirectionStartAmber,
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .size(18.dp),
                                    )
                                    Text(
                                        text = "Nice wrap — save even more time on your next video with Burned-in Captions, Studio Color & Audio Polish, and Projects.",
                                        color = Color(0xFFE5EAF2),
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(
                                        onClick = onDismissMilestoneNudge,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Dismiss Pro suggestion",
                                            tint = Color(0xFF9EA6B4),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    TextButton(
                                        onClick = onDismissMilestoneNudge,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            text = "Maybe later",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color(0xFF9EA6B4),
                                        )
                                    }
                                    Spacer(Modifier.width(4.dp))
                                    FilledTonalButton(
                                        onClick = onOpenProPaywall,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                        shape = RoundedCornerShape(10.dp),
                                    ) {
                                        Text(
                                            text = "See VideoCrew Pro",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    // The full labels need about 330dp at the default text size. When they
                    // won't fit on one line, Save Video gets a row of its own.
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val stackSave = maxWidth < 330.dp * LocalDensity.current.fontScale
                        val saveButton: @Composable (Modifier) -> Unit = { modifier ->
                            Button(
                                onClick = onExportToPhotos,
                                enabled = !isExportedToPhotos,
                                modifier = modifier,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            ) {
                                Icon(
                                    imageVector = if (isExportedToPhotos) {
                                        Icons.Default.CheckCircle
                                    } else {
                                        Icons.Default.PhotoLibrary
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = if (isExportedToPhotos) StudioTertiary else Color.Unspecified,
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isExportedToPhotos) "Saved" else "Save Video",
                                    maxLines = 1,
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (stackSave) saveButton(Modifier.fillMaxWidth())
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (!stackSave) saveButton(Modifier.weight(1.25f))
                                OutlinedButton(
                                    onClick = onShare,
                                    modifier = Modifier.weight(0.95f),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Share", maxLines = 1)
                                }
                                if (hasCaptionsFile) {
                                    OutlinedButton(
                                        onClick = { showCaptionsExportSheet = true },
                                        modifier = Modifier.weight(1.05f),
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Subtitles,
                                            contentDescription = "Export captions file",
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("Captions", maxLines = 1)
                                    }
                                } else if (onTweakAndReassemble != null) {
                                    OutlinedButton(
                                        onClick = {
                                            player.pause()
                                            onTweakAndReassemble()
                                        },
                                        modifier = Modifier.weight(1.05f),
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Subtitles,
                                            contentDescription = "Add captions to this video",
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("Captions", maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCaptionsExportSheet && hasCaptionsFile) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showCaptionsExportSheet = false },
            sheetState = sheetState,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Subtitles,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Captions",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        val cueLabel = if (result.captionCount > 0) {
                            "${result.captionCount} captions, matched to your script"
                        } else {
                            "Matched to your script"
                        }
                        Text(
                            text = cueLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Save to public Downloads/VideoCrew so CapCut, YouTube Studio, Chrome & Files see it immediately
                CaptionExportActionCard(
                    icon = Icons.Default.Download,
                    title = "Save captions (.srt)",
                    subtitle = "For YouTube, LinkedIn, CapCut and most editors. Goes to your Downloads.",
                    onClick = {
                        showCaptionsExportSheet = false
                        onSaveSrtToDownloads()
                    },
                )
                CaptionExportActionCard(
                    icon = Icons.Default.Download,
                    title = "Save web captions (.vtt)",
                    subtitle = "For websites and Vimeo. Goes to your Downloads.",
                    onClick = {
                        showCaptionsExportSheet = false
                        onSaveVttToDownloads()
                    },
                )
                CaptionExportActionCard(
                    icon = Icons.Default.FolderZip,
                    title = "Share video with captions",
                    subtitle = "Sends the video and the .srt file together",
                    highlighted = true,
                    onClick = {
                        showCaptionsExportSheet = false
                        onShareVideoAndSrtBundle()
                    },
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            showCaptionsExportSheet = false
                            onShareSrt()
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Share .SRT", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = {
                            showCaptionsExportSheet = false
                            onShareVtt()
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Share .VTT", style = MaterialTheme.typography.labelMedium)
                    }
                }

                TextButton(
                    onClick = {
                        showCaptionsExportSheet = false
                        onCopyPlainTranscript()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Copy the words as text")
                }
            }
        }
    }

    if (showDeleteConfirm && onDeleteVideo != null) {
        val sizeSuffix = formatAssembledFileSize(resolvedSizeBytes)
            .takeIf { it.isNotBlank() }
            ?.let { " ($it)" }
            .orEmpty()
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Assembled Video?") },
            text = {
                Text(
                    "This deletes the local assembled video$sizeSuffix from VideoCrew to free up space. " +
                        "Your filmed shot takes stay intact, and any copy saved to Photos will not be affected.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        player.pause()
                        onDeleteVideo()
                    },
                ) {
                    Text("Delete Video", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun CaptionExportActionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    highlighted: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (highlighted) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (highlighted) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            },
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
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
