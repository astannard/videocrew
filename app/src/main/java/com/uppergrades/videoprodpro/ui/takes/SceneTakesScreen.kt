package com.uppergrades.videoprodpro.ui.takes

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.text.format.Formatter
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.uppergrades.videoprodpro.data.Scene
import com.uppergrades.videoprodpro.data.Take
import com.uppergrades.videoprodpro.domain.ScriptReaderFormatter
import com.uppergrades.videoprodpro.billing.ProTrialPolicy
import com.uppergrades.videoprodpro.ui.billing.StudioPaywallSheet
import com.uppergrades.videoprodpro.ui.scenes.MinimizedAssemblyStatusBar
import com.uppergrades.videoprodpro.ui.scenes.SceneAssemblyUiState
import com.uppergrades.videoprodpro.ui.scenes.SceneEditorDialog
import com.uppergrades.videoprodpro.ui.scenes.ScenesViewModel
import com.uppergrades.videoprodpro.ui.components.Direction
import com.uppergrades.videoprodpro.ui.components.DirectionPill
import com.uppergrades.videoprodpro.ui.theme.DirectionCueViolet
import com.uppergrades.videoprodpro.ui.theme.DirectionEndCyan
import com.uppergrades.videoprodpro.ui.theme.DirectionStartAmber
import com.uppergrades.videoprodpro.ui.theme.ProdProTheme
import com.uppergrades.videoprodpro.ui.theme.StudioTertiary
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SceneTakesScreen(
    sceneId: String,
    viewModel: ScenesViewModel,
    onBack: () -> Unit,
    onFilmScene: (String) -> Unit,
    onFilmNextScene: (String) -> Unit = {},
) {
    val scenes by viewModel.scenes.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val scriptVoices by viewModel.scriptVoices.collectAsStateWithLifecycle()
    val billingState by viewModel.billingState.collectAsStateWithLifecycle()
    val showScriptingPaywall by viewModel.showScriptingPaywall.collectAsStateWithLifecycle()
    val isEditorAiBusy by viewModel.isEditorAiBusy.collectAsStateWithLifecycle()
    val assemblyUiState by viewModel.assemblyUiState.collectAsStateWithLifecycle()
    val hasProAccess = ProTrialPolicy.canAccessAiScripting(billingState.entitlement, settings)

    var activeSceneId by remember(sceneId) { mutableStateOf(sceneId) }
    val sceneIndex = scenes.indexOfFirst { it.id == activeSceneId }
    val scene = scenes.getOrNull(sceneIndex)
    val nextScene = scenes.getOrNull(sceneIndex + 1)
    val isEndOfMultiShotGroup = remember(scene, nextScene) {
        scene?.parentSceneTitle != null && nextScene?.parentSceneTitle != scene.parentSceneTitle
    }
    val flowNextScene = if (isEndOfMultiShotGroup) null else nextScene
    val showNextInFlow = flowNextScene != null
    val nextActionLabel = remember(scene, flowNextScene) {
        if (flowNextScene == null) {
            null
        } else if (scene?.parentSceneTitle != null && flowNextScene.parentSceneTitle == scene.parentSceneTitle) {
            "Next Shot"
        } else if (flowNextScene.shotNumber != null) {
            "Next Shot"
        } else {
            "Next Scene"
        }
    }
    val sceneGroup = remember(scenes, scene?.id) {
        scene?.let { ScriptReaderFormatter.resolveSceneGroup(scenes, it.id) }
    }
    val groupSceneIds = remember(sceneGroup, scene) {
        sceneGroup?.shots?.map { it.id }?.ifEmpty { listOfNotNull(scene?.id) }
            ?: listOfNotNull(scene?.id)
    }
    val savedAssembledVideo = remember(sceneGroup, scene) {
        val candidates = sceneGroup?.shots?.ifEmpty { listOfNotNull(scene) } ?: listOfNotNull(scene)
        candidates.firstNotNullOfOrNull { it.assembledVideo }
            ?.takeIf { File(it.filePath).exists() }
    }
    val preferredTakeId = remember(scene?.takes) {
        val takes = scene?.takes.orEmpty()
        val validTakes = takes
            .filter { File(it.filePath).exists() && File(it.filePath).length() > 0L }
            .sortedByDescending { it.takeNumber }
        (validTakes.firstOrNull { it.isFavorite } ?: validTakes.firstOrNull())?.id
    }
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var previewTake by remember { mutableStateOf<Take?>(null) }
    var takePendingDelete by remember { mutableStateOf<Take?>(null) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var editorStatusBanner by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = { MinimizedAssemblyStatusBar(viewModel = viewModel) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = scene?.title ?: "Scene Takes",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (scene != null) {
                        IconButton(onClick = { showEditDialog = true }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit scene script")
                        }
                        if (scene.takes.isNotEmpty()) {
                            Box {
                                IconButton(onClick = { showOverflowMenu = true }) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "More take actions")
                                }
                                DropdownMenu(
                                    expanded = showOverflowMenu,
                                    onDismissRequest = { showOverflowMenu = false },
                                ) {
                                    if (showNextInFlow) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    if (savedAssembledVideo != null) {
                                                        "Re-assemble Video"
                                                    } else {
                                                        "Polish & Assemble"
                                                    },
                                                )
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Default.MovieCreation,
                                                    contentDescription = null,
                                                    tint = StudioTertiary,
                                                )
                                            },
                                            enabled = assemblyUiState !is SceneAssemblyUiState.InProgress,
                                            onClick = {
                                                showOverflowMenu = false
                                                viewModel.openAssemblyOptionsForSceneId(scene.id)
                                            },
                                        )
                                        if (savedAssembledVideo != null) {
                                            DropdownMenuItem(
                                                text = { Text("Watch Assembled Video") },
                                                leadingIcon = {
                                                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                                                },
                                                onClick = {
                                                    showOverflowMenu = false
                                                    viewModel.openSavedAssembledVideo(
                                                        sceneIds = groupSceneIds,
                                                        record = savedAssembledVideo,
                                                    )
                                                },
                                            )
                                        }
                                        HorizontalDivider()
                                    }
                                    DropdownMenuItem(
                                        text = { Text("Export All Takes to Photos") },
                                        leadingIcon = {
                                            Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            viewModel.exportAllTakesToPhotos(scene)
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Share All Takes") },
                                        leadingIcon = {
                                            Icon(Icons.Default.Share, contentDescription = null)
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            viewModel.takeStorageManager.createMultiShareIntent(scene.takes)?.let { intent ->
                                                context.startActivity(intent)
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        if (scene == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                Text("Scene not found")
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                SceneSummaryHeader(
                    scene = scene,
                    nextActionLabel = nextActionLabel,
                    nextSceneTitle = flowNextScene?.title,
                    isAssembling = assemblyUiState is SceneAssemblyUiState.InProgress,
                    onFilm = { onFilmScene(scene.id) },
                    onNextScene = flowNextScene?.let { next -> { onFilmNextScene(next.id) } },
                    onAssemble = if (scene.takes.isNotEmpty()) {
                        { viewModel.openAssemblyOptionsForSceneId(scene.id) }
                    } else {
                        null
                    },
                    onWatchAssembled = savedAssembledVideo?.let { record ->
                        {
                            viewModel.openSavedAssembledVideo(
                                sceneIds = groupSceneIds,
                                record = record,
                            )
                        }
                    },
                )
            }

            if (scene.takes.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "No takes recorded yet",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Tap Film Scene to open the teleprompter and record with your camera and mic.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                item {
                    Text(
                        text = "Recorded Takes (${scene.takes.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }

                items(scene.takes.sortedByDescending { it.takeNumber }, key = { it.id }) { take ->
                    TakeCard(
                        take = take,
                        isUsedInAssembly = take.id == preferredTakeId,
                        onPlay = { previewTake = take },
                        onToggleFavorite = { viewModel.toggleFavoriteTake(scene.id, take.id) },
                        onExport = { viewModel.exportTakeToPhotos(scene.id, take) },
                        onShare = {
                            viewModel.takeStorageManager.createShareIntent(take)?.let { intent ->
                                context.startActivity(intent)
                            }
                        },
                        onDelete = { takePendingDelete = take },
                    )
                }
            }
        }
    }

    previewTake?.let { take ->
        TakePlayerDialog(
            take = take,
            nextActionLabel = nextActionLabel,
            onDismiss = { previewTake = null },
            onNextScene = flowNextScene?.let { next ->
                {
                    previewTake = null
                    onFilmNextScene(next.id)
                }
            },
            onExport = {
                if (scene != null) {
                    viewModel.exportTakeToPhotos(scene.id, take)
                }
            },
            onShare = {
                viewModel.takeStorageManager.createShareIntent(take)?.let { intent ->
                    context.startActivity(intent)
                }
            },
        )
    }

    takePendingDelete?.let { take ->
        AlertDialog(
            onDismissRequest = { takePendingDelete = null },
            title = { Text("Delete take?") },
            text = { Text("Delete \"${take.displayName}\"?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (scene != null) {
                            viewModel.deleteTake(scene.id, take.id)
                        }
                        takePendingDelete = null
                    },
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { takePendingDelete = null }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showEditDialog && scene != null) {
        val previousShot = remember(scenes, scene.id) {
            ScriptReaderFormatter.previousShotInGroup(scenes, scene.id)
        }
        val sceneVoiceLabel = scene.voiceName
            ?: scene.voiceId?.let { id -> scriptVoices.firstOrNull { it.id == id }?.name }
        SceneEditorDialog(
            editorSessionKey = scene.id,
            initialTitle = scene.title,
            initialScript = scene.rawScript,
            dialogTitle = scene.shotNumber?.let { "Edit Shot $it" } ?: "Edit Scene",
            shotStatusBanner = editorStatusBanner,
            isAiBusy = isEditorAiBusy,
            settings = settings,
            hasProAccess = hasProAccess,
            activeVoiceName = sceneVoiceLabel,
            canMergeWithPrevious = previousShot != null,
            previousShotLabel = previousShot?.shotNumber?.let { "Shot $it" },
            currentShotTakeCount = scene.takes.size,
            onRequestProUpgrade = { viewModel.openScriptingPaywall() },
            onAiEnhance = { action, title, script, onScriptReady, onHooksReady ->
                viewModel.enhanceEditorScript(
                    action = action,
                    title = title,
                    currentScript = script,
                    voiceId = scene.voiceId,
                    onScriptReady = onScriptReady,
                    onHooksReady = onHooksReady,
                )
            },
            onAiCustomEdit = { instruction, title, script, onScriptReady ->
                viewModel.reviseEditorScript(
                    title = title,
                    currentScript = script,
                    instruction = instruction,
                    sceneQuotaKey = "scene-${scene.id}",
                    targetShotId = scene.shotId ?: scene.shotNumber?.toString(),
                    voiceId = scene.voiceId,
                    onScriptReady = onScriptReady,
                )
            },
            onSplitShot = { title, script, caretIndex ->
                viewModel.splitShotAtCaret(
                    sceneId = scene.id,
                    title = title,
                    rawScript = script,
                    caretIndex = caretIndex,
                    onSplitComplete = { outcome ->
                        editorStatusBanner = "Split into Shot ${outcome.firstShot.shotNumber} & Shot ${outcome.secondShot.shotNumber} — editing Shot ${outcome.secondShot.shotNumber}"
                        activeSceneId = outcome.secondShot.id
                    },
                )
            },
            onMergeWithPrevious = if (previousShot != null) {
                { currentRawScript ->
                    viewModel.mergeShotWithPrevious(
                        sceneId = scene.id,
                        currentRawScriptOverride = currentRawScript,
                        onMergeComplete = { outcome ->
                            editorStatusBanner = if (outcome.remainingShotsInScene == 1) {
                                "Merged back into 1 shot"
                            } else {
                                "Merged into Shot ${outcome.mergedShot.shotNumber ?: 1}"
                            }
                            activeSceneId = outcome.mergedShot.id
                        },
                    )
                }
            } else {
                null
            },
            onDismiss = {
                showEditDialog = false
                editorStatusBanner = null
            },
            onSave = { title, script ->
                viewModel.updateScene(scene.id, title, script)
                showEditDialog = false
                editorStatusBanner = null
            },
        )
    }

    if (showScriptingPaywall) {
        StudioPaywallSheet(
            billingState = billingState,
            headline = "Unlock AI Scripting & Voices",
            subtitle = "Generate multi-shot scripts, edit scenes with AI, and customize Script Voices with VideoCrew Pro.",
            onPurchaseOffer = { activity, offer -> viewModel.launchStudioPurchase(activity, offer) },
            onRestorePurchases = viewModel::restoreStudioPurchases,
            onDismiss = viewModel::dismissScriptingPaywall,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SceneSummaryHeader(
    scene: Scene,
    nextActionLabel: String?,
    nextSceneTitle: String?,
    isAssembling: Boolean = false,
    onFilm: () -> Unit,
    onNextScene: (() -> Unit)?,
    onAssemble: (() -> Unit)? = null,
    onWatchAssembled: (() -> Unit)? = null,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (scene.startDirections.isNotEmpty() || scene.endDirections.isNotEmpty() || scene.cueMarkers.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    scene.startDirections.forEach {
                        DirectionPill(Direction.START, it, maxLines = 4)
                    }
                    scene.cueMarkers.forEach {
                        DirectionPill(Direction.CUE, it.text, maxLines = 4)
                    }
                    scene.endDirections.forEach {
                        DirectionPill(Direction.END, it, maxLines = 4)
                    }
                }
            }

            Text(
                text = scene.spokenScript.ifBlank { "(No spoken text)" },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            when {
                scene.takes.isEmpty() -> {
                    Button(
                        onClick = onFilm,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.Videocam, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Film Scene")
                    }
                }
                onNextScene != null && nextActionLabel != null -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledTonalButton(
                            onClick = onFilm,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                Icons.Default.Videocam,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Reshoot", maxLines = 1)
                        }
                        Button(
                            onClick = onNextScene,
                            modifier = Modifier.weight(1.25f),
                        ) {
                            Text(nextActionLabel, maxLines = 1)
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    nextSceneTitle?.let { nextTitle ->
                        Text(
                            text = "Up next: $nextTitle",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                else -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledTonalButton(
                            onClick = onFilm,
                            modifier = Modifier.weight(0.95f),
                        ) {
                            Icon(
                                Icons.Default.Videocam,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Reshoot", maxLines = 1)
                        }
                        if (onAssemble != null) {
                            Button(
                                onClick = onAssemble,
                                enabled = !isAssembling,
                                modifier = Modifier.weight(1.3f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = StudioTertiary,
                                    contentColor = MaterialTheme.colorScheme.onTertiary,
                                ),
                            ) {
                                Icon(
                                    Icons.Default.MovieCreation,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (onWatchAssembled != null) "Re-assemble" else "Assemble →",
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                    if (onWatchAssembled != null) {
                        OutlinedButton(
                            onClick = onWatchAssembled,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(
                                Icons.Default.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Watch Assembled Video", maxLines = 1)
                        }
                    } else if (onAssemble != null) {
                        Text(
                            text = "Add 3D hook title, captions, trim, color & audio polish",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TakeCard(
    take: Take,
    isUsedInAssembly: Boolean = false,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onExport: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val thumbnail by produceState<Bitmap?>(initialValue = null, key1 = take.filePath) {
        value = withContext(Dispatchers.IO) {
            loadVideoThumbnail(take.filePath)
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (take.isFavorite || isUsedInAssembly) 1.5.dp else 1.dp,
            color = when {
                take.isFavorite -> DirectionStartAmber.copy(alpha = 0.85f)
                isUsedInAssembly -> StudioTertiary.copy(alpha = 0.65f)
                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            },
        ),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 72.dp, height = 96.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black)
                        .clickable(onClick = onPlay),
                    contentAlignment = Alignment.Center,
                ) {
                    if (thumbnail != null) {
                        Image(
                            bitmap = thumbnail!!.asImageBitmap(),
                            contentDescription = "Preview ${take.displayName}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.55f),
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Play take",
                            tint = Color.White,
                            modifier = Modifier.padding(6.dp),
                        )
                    }
                }

                Spacer(Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (take.isFavorite) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = DirectionStartAmber.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, DirectionStartAmber.copy(alpha = 0.65f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = null,
                                    tint = DirectionStartAmber,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = "Best Take · Used in Assembly",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = DirectionStartAmber,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    } else if (isUsedInAssembly) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = StudioTertiary.copy(alpha = 0.15f),
                            border = BorderStroke(1.dp, StudioTertiary.copy(alpha = 0.55f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = StudioTertiary,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = "Latest · Used in Assembly",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StudioTertiary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                    Text(
                        text = take.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${formatDuration(take.durationMs)} • ${Formatter.formatShortFileSize(context, take.fileSizeBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                            .format(Date(take.createdAtEpochMs)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (take.isExportedToPhotos) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = StudioTertiary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "Saved to Photos",
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioTertiary,
                            )
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            imageVector = if (take.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                            contentDescription = if (take.isFavorite) "Unstar best take" else "Star as best take for assembly",
                            tint = if (take.isFavorite) DirectionStartAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete take",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = onExport,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        Icons.Default.PhotoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (take.isExportedToPhotos) "Export Again" else "To Photos", maxLines = 1)
                }
                Button(
                    onClick = onShare,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        Icons.Default.Share,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Share", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun TakePlayerDialog(
    take: Take,
    nextActionLabel: String? = null,
    onDismiss: () -> Unit,
    onNextScene: (() -> Unit)? = null,
    onExport: () -> Unit,
    onShare: () -> Unit,
) {
    val context = LocalContext.current
    val exoPlayer = remember(take.filePath) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(File(take.filePath))))
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            exoPlayer.release()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            shape = RoundedCornerShape(16.dp),
            color = Color.Black,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = take.displayName,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close preview", tint = Color.White)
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
                                player = exoPlayer
                                useController = true
                                keepScreenOn = true
                            }
                        },
                        update = { view ->
                            view.player = exoPlayer
                            view.keepScreenOn = true
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (onNextScene != null && nextActionLabel != null) {
                        Button(
                            onClick = onNextScene,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(nextActionLabel, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FilledTonalButton(
                            onClick = onExport,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("To Photos")
                        }
                        FilledTonalButton(
                            onClick = onShare,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share")
                        }
                    }
                }
            }
        }
    }
}

private fun loadVideoThumbnail(path: String): Bitmap? {
    val file = File(path)
    if (!file.exists()) return null
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(path)
        retriever.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
    } catch (_: Exception) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}

fun formatDuration(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}

@OptIn(ExperimentalMaterial3Api::class)
@androidx.compose.ui.tooling.preview.Preview(
    name = "Takes Review & Selection",
    device = "spec:width=412dp,height=915dp,dpi=420",
    showBackground = true,
)
@Composable
private fun SceneTakesScreenPreview() {
    val takes = listOf(
        Take(
            id = "t2",
            sceneId = "s1",
            takeNumber = 2,
            displayName = "LightingTips_Shot1_Take2.mp4",
            filePath = "",
            durationMs = 11_400L,
            fileSizeBytes = 14_600_000L,
            createdAtEpochMs = 1_733_000_240_000L,
            isExportedToPhotos = true,
            isFavorite = true,
        ),
        Take(
            id = "t1",
            sceneId = "s1",
            takeNumber = 1,
            displayName = "LightingTips_Shot1_Take1.mp4",
            filePath = "",
            durationMs = 12_900L,
            fileSizeBytes = 16_200_000L,
            createdAtEpochMs = 1_733_000_000_000L,
            isExportedToPhotos = false,
            isFavorite = false,
        ),
    )
    val sampleScene = Scene(
        id = "s1",
        title = "Hook — Window Key Light",
        rawScript = "",
        spokenScript = "Stop buying expensive studio lights before you try one simple window trick. Step forty-five degrees to a bright window and watch your skin tones come alive.",
        startDirections = listOf("Smile & lean slightly into lens"),
        cueMarkers = listOf(com.uppergrades.videoprodpro.data.CueMarker("Punch-in 1.25x", 0.5f)),
        endDirections = listOf("Hold 0.4s for clean cut"),
        takes = takes,
        shotNumber = 1,
        totalShotsInScene = 3,
    )
    ProdProTheme {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("Hook — Window Key Light", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("2 takes • Starred take used in assembly", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = {}) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        IconButton(onClick = {}) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                )
            },
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    SceneSummaryHeader(
                        scene = sampleScene,
                        nextActionLabel = "Next Shot",
                        nextSceneTitle = "Shot 2: Lock Phone Exposure",
                        onFilm = {},
                        onNextScene = {},
                    )
                }
                items(takes, key = { it.id }) { take ->
                    TakeCard(
                        take = take,
                        isUsedInAssembly = take.isFavorite,
                        onPlay = {},
                        onToggleFavorite = {},
                        onExport = {},
                        onShare = {},
                        onDelete = {},
                    )
                }
            }
        }
    }
}
