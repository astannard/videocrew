package com.uppergrades.videoprodpro.ui.scenes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uppergrades.videoprodpro.billing.ProTrialPolicy
import com.uppergrades.videoprodpro.data.Scene
import com.uppergrades.videoprodpro.domain.ScriptReaderFormatter
import com.uppergrades.videoprodpro.ui.billing.StudioPaywallSheet
import com.uppergrades.videoprodpro.ui.takes.formatDuration
import com.uppergrades.videoprodpro.ui.theme.DirectionStartAmber
import com.uppergrades.videoprodpro.ui.theme.StudioTertiary
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SceneShotsScreen(
    firstShotId: String,
    viewModel: ScenesViewModel,
    onBack: () -> Unit,
    onFilmScene: (String) -> Unit,
    onOpenSceneTakes: (String) -> Unit,
    onOpenSettings: () -> Unit = {},
) {
    val allScenes by viewModel.scenes.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val scriptVoices by viewModel.scriptVoices.collectAsStateWithLifecycle()
    val assemblyUiState by viewModel.assemblyUiState.collectAsStateWithLifecycle()
    val aiStudioState by viewModel.aiStudioState.collectAsStateWithLifecycle()
    val billingState by viewModel.billingState.collectAsStateWithLifecycle()
    val showScriptingPaywall by viewModel.showScriptingPaywall.collectAsStateWithLifecycle()
    val isEditorAiBusy by viewModel.isEditorAiBusy.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val hasProAccess = ProTrialPolicy.canAccessAiScripting(billingState.entitlement, settings)

    var anchorShotId by remember(firstShotId) { mutableStateOf(firstShotId) }
    val scriptGroup = remember(allScenes, anchorShotId) {
        ScriptReaderFormatter.resolveSceneGroup(allScenes, anchorShotId)
    }

    var editingSceneId by remember { mutableStateOf<String?>(null) }
    var editorStatusBanner by remember { mutableStateOf<String?>(null) }
    val editingScene = remember(allScenes, editingSceneId) {
        editingSceneId?.let { id -> allScenes.firstOrNull { it.id == id } }
    }
    var scenePendingDelete by remember { mutableStateOf<Scene?>(null) }
    var shotPendingMerge by remember { mutableStateOf<Scene?>(null) }
    var showAiWholeSceneEdit by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            val allFilmedInTopBar = scriptGroup.filmedShotCount == scriptGroup.shots.size &&
                scriptGroup.shots.isNotEmpty()
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = scriptGroup.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${scriptGroup.filmedShotCount} / ${scriptGroup.shots.size} shots filmed",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (allFilmedInTopBar) {
                                StudioTertiary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to scenes")
                    }
                },
                actions = {
                    if (scriptGroup.shots.isNotEmpty()) {
                        if (hasProAccess) {
                            IconButton(
                                onClick = {
                                    viewModel.openAiEditForExistingScene(
                                        sceneTitle = scriptGroup.title,
                                        shots = scriptGroup.shots,
                                    )
                                    showAiWholeSceneEdit = true
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = "Edit scene with AI",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        } else {
                            Surface(
                                onClick = { viewModel.openScriptingPaywall() },
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.padding(end = 4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = "AI editing requires Pro",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = "Pro",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                    if (scriptGroup.filmedShotCount > 0 && !allFilmedInTopBar) {
                        IconButton(
                            onClick = {
                                viewModel.openAssemblyOptions(
                                    sceneGroupTitle = scriptGroup.title,
                                    scenesToAssemble = scriptGroup.shots,
                                )
                            },
                            enabled = assemblyUiState !is SceneAssemblyUiState.InProgress,
                        ) {
                            Icon(
                                imageVector = Icons.Default.MovieCreation,
                                contentDescription = "Assemble rough cut",
                                tint = StudioTertiary,
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        if (scriptGroup.shots.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "No shots remaining in this scene",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@Scaffold
        }

        val totalEstimatedSec = remember(scriptGroup.shots, settings.targetWordsPerMinute) {
            scriptGroup.shots.sumOf { shot ->
                settings.estimatedDurationSeconds(shot.wordCount, shot.targetWpmOverride).toDouble()
            }.roundToInt().coerceAtLeast(1)
        }
        val progress = scriptGroup.filmedShotCount.toFloat() / scriptGroup.shots.size.toFloat()
        val allFilmed = scriptGroup.filmedShotCount == scriptGroup.shots.size
        val nextShot = scriptGroup.nextFilmShot
        val savedAssembledVideo = remember(scriptGroup.latestAssembledVideo) {
            scriptGroup.latestAssembledVideo?.takeIf { File(it.filePath).exists() }
        }
        val groupSceneIds = remember(scriptGroup.shots) { scriptGroup.shots.map { it.id } }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "scene_shots_summary") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                    border = BorderStroke(
                        1.dp,
                        if (allFilmed) StudioTertiary.copy(alpha = 0.6f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val mins = totalEstimatedSec / 60
                        val secs = totalEstimatedSec % 60
                        val durationLabel = if (mins > 0) "${mins}m ${secs}s" else "${secs}s"
                        val sceneVoiceId = scriptGroup.shots.firstNotNullOfOrNull { it.voiceId }
                        val sceneVoiceLabel = scriptGroup.shots.firstNotNullOfOrNull { it.voiceName }
                            ?: sceneVoiceId?.let { id -> scriptVoices.firstOrNull { it.id == id }?.name }
                        if (!scriptGroup.topic.isNullOrBlank()) {
                            Text(
                                text = scriptGroup.topic,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = "${scriptGroup.shots.size} shots • ~$durationLabel • ${scriptGroup.totalWords} words",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium,
                        )
                        if (!sceneVoiceLabel.isNullOrBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.RecordVoiceOver,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "Voice: $sceneVoiceLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth(),
                            color = if (allFilmed) StudioTertiary else MaterialTheme.colorScheme.primary,
                        )
                        val assembledLabel = savedAssembledVideo?.let { record ->
                            val sizePart = formatAssembledFileSize(record.fileSizeBytes)
                            val durPart = if (record.durationMs > 0L) formatDuration(record.durationMs) else ""
                            val meta = listOf(durPart, sizePart).filter { it.isNotBlank() }.joinToString(" • ")
                            if (meta.isNotBlank()) "View Assembled Video ($meta)" else "View Assembled Video"
                        }
                        if (allFilmed) {
                            if (savedAssembledVideo != null && !scriptGroup.hasNewerTakesThanAssembly) {
                                Button(
                                    onClick = {
                                        viewModel.openSavedAssembledVideo(
                                            sceneIds = groupSceneIds,
                                            record = savedAssembledVideo,
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = StudioTertiary,
                                        contentColor = MaterialTheme.colorScheme.onTertiary,
                                    ),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = assembledLabel ?: "View Assembled Video",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        viewModel.openAssemblyOptions(
                                            sceneGroupTitle = scriptGroup.title,
                                            scenesToAssemble = scriptGroup.shots,
                                        )
                                    },
                                    enabled = assemblyUiState !is SceneAssemblyUiState.InProgress,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MovieCreation,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Re-assemble Video",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            } else {
                                Button(
                                    onClick = {
                                        viewModel.openAssemblyOptions(
                                            sceneGroupTitle = scriptGroup.title,
                                            scenesToAssemble = scriptGroup.shots,
                                        )
                                    },
                                    enabled = assemblyUiState !is SceneAssemblyUiState.InProgress,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = StudioTertiary,
                                        contentColor = MaterialTheme.colorScheme.onTertiary,
                                    ),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MovieCreation,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (savedAssembledVideo != null) {
                                            "Re-assemble Video"
                                        } else {
                                            "Assemble Full Video"
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (savedAssembledVideo != null) {
                                    FilledTonalButton(
                                        onClick = {
                                            viewModel.openSavedAssembledVideo(
                                                sceneIds = groupSceneIds,
                                                record = savedAssembledVideo,
                                            )
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = assembledLabel ?: "View Assembled Video",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        } else if (nextShot != null) {
                            val nextShotNumber = nextShot.shotNumber
                                ?: (scriptGroup.shots.indexOf(nextShot).takeIf { it >= 0 }?.plus(1) ?: 1)
                            val nextShotSubtitle = ScriptReaderFormatter.distinctShotLabel(
                                sceneTitle = nextShot.title,
                                parentSceneTitle = scriptGroup.title,
                            )
                            Button(
                                onClick = { onFilmScene(nextShot.id) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Videocam,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (scriptGroup.filmedShotCount == 0) {
                                        "Start Filming — Shot $nextShotNumber"
                                    } else if (nextShotSubtitle != null) {
                                        "Continue Filming — Shot $nextShotNumber: $nextShotSubtitle"
                                    } else {
                                        "Continue Filming — Shot $nextShotNumber"
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (scriptGroup.filmedShotCount > 0) {
                                OutlinedButton(
                                    onClick = {
                                        viewModel.openAssemblyOptions(
                                            sceneGroupTitle = scriptGroup.title,
                                            scenesToAssemble = scriptGroup.shots,
                                        )
                                    },
                                    enabled = assemblyUiState !is SceneAssemblyUiState.InProgress,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MovieCreation,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (savedAssembledVideo != null) {
                                            "Re-assemble Video (${scriptGroup.filmedShotCount}/${scriptGroup.shots.size} filmed)"
                                        } else {
                                            "Assemble Filmed Shots (${scriptGroup.filmedShotCount}/${scriptGroup.shots.size})"
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (savedAssembledVideo != null) {
                                FilledTonalButton(
                                    onClick = {
                                        viewModel.openSavedAssembledVideo(
                                            sceneIds = groupSceneIds,
                                            record = savedAssembledVideo,
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = assembledLabel ?: "View Assembled Video",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        if (savedAssembledVideo != null &&
                            (savedAssembledVideo.isExportedToPhotos || scriptGroup.hasNewerTakesThanAssembly)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (savedAssembledVideo.isExportedToPhotos) {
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
                                            fontWeight = FontWeight.Medium,
                                        )
                                    }
                                }
                                if (scriptGroup.hasNewerTakesThanAssembly) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Schedule,
                                            contentDescription = null,
                                            tint = DirectionStartAmber,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = "Newer takes filmed",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = DirectionStartAmber,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            itemsIndexed(scriptGroup.shots, key = { _, shot -> shot.id }) { indexInGroup, shot ->
                SceneCard(
                    scene = shot,
                    settings = settings,
                    index = indexInGroup,
                    totalCount = scriptGroup.shots.size,
                    canMoveUp = indexInGroup > 0,
                    canMoveDown = indexInGroup < scriptGroup.shots.lastIndex,
                    canMergeWithPrevious = indexInGroup > 0,
                    onMergeWithPrevious = if (indexInGroup > 0) {
                        {
                            if (shot.takes.isNotEmpty()) {
                                shotPendingMerge = shot
                            } else {
                                viewModel.mergeShotWithPrevious(shot.id) { outcome ->
                                    if (shot.id == anchorShotId) {
                                        anchorShotId = outcome.mergedShot.id
                                    }
                                }
                            }
                        }
                    } else {
                        null
                    },
                    parentSceneTitleToStrip = scriptGroup.title,
                    hideTopic = true,
                    quietFilmButton = true,
                    onFilm = { onFilmScene(shot.id) },
                    onOpenTakes = { onOpenSceneTakes(shot.id) },
                    onEdit = {
                        editorStatusBanner = null
                        editingSceneId = shot.id
                    },
                    onDelete = { scenePendingDelete = shot },
                    onMoveUp = { viewModel.moveScene(shot.id, moveUp = true) },
                    onMoveDown = { viewModel.moveScene(shot.id, moveUp = false) },
                )
            }
        }
    }

    editingScene?.let { shot ->
        val sceneQuotaKey = com.uppergrades.videoprodpro.domain.VpmlShotEditor.buildSceneQuotaKey(
            sceneTitle = scriptGroup.title,
            existingShots = scriptGroup.shots,
        )
        val shotVoiceId = shot.voiceId ?: scriptGroup.shots.firstNotNullOfOrNull { it.voiceId }
        val shotVoiceLabel = shot.voiceName
            ?: scriptGroup.shots.firstNotNullOfOrNull { it.voiceName }
            ?: shotVoiceId?.let { id -> scriptVoices.firstOrNull { it.id == id }?.name }
        val previousShot = remember(allScenes, shot.id) {
            ScriptReaderFormatter.previousShotInGroup(allScenes, shot.id)
        }
        SceneEditorDialog(
            editorSessionKey = shot.id,
            initialTitle = shot.title,
            initialScript = shot.rawScript,
            dialogTitle = shot.shotNumber?.let { "Edit Shot $it" } ?: "Edit Shot",
            shotStatusBanner = editorStatusBanner,
            isAiBusy = isEditorAiBusy,
            settings = settings,
            hasProAccess = hasProAccess,
            activeVoiceName = shotVoiceLabel,
            canMergeWithPrevious = previousShot != null,
            previousShotLabel = previousShot?.shotNumber?.let { "Shot $it" },
            currentShotTakeCount = shot.takes.size,
            onRequestProUpgrade = { viewModel.openScriptingPaywall() },
            onAiEnhance = { action, title, script, onScriptReady, onHooksReady ->
                viewModel.enhanceEditorScript(
                    action = action,
                    title = title,
                    currentScript = script,
                    voiceId = shotVoiceId,
                    onScriptReady = onScriptReady,
                    onHooksReady = onHooksReady,
                )
            },
            onAiCustomEdit = { instruction, title, script, onScriptReady ->
                viewModel.reviseEditorScript(
                    title = title,
                    currentScript = script,
                    instruction = instruction,
                    sceneQuotaKey = sceneQuotaKey,
                    targetShotId = shot.shotId ?: shot.shotNumber?.toString(),
                    voiceId = shotVoiceId,
                    onScriptReady = onScriptReady,
                )
            },
            onSplitShot = { title, script, caretIndex ->
                viewModel.splitShotAtCaret(
                    sceneId = shot.id,
                    title = title,
                    rawScript = script,
                    caretIndex = caretIndex,
                    onSplitComplete = { outcome ->
                        editorStatusBanner = "Split into Shot ${outcome.firstShot.shotNumber} & Shot ${outcome.secondShot.shotNumber} — editing Shot ${outcome.secondShot.shotNumber}"
                        editingSceneId = outcome.secondShot.id
                    },
                )
            },
            onMergeWithPrevious = if (previousShot != null) {
                { currentRawScript ->
                    viewModel.mergeShotWithPrevious(
                        sceneId = shot.id,
                        currentRawScriptOverride = currentRawScript,
                        onMergeComplete = { outcome ->
                            if (shot.id == anchorShotId) {
                                anchorShotId = outcome.mergedShot.id
                            }
                            editorStatusBanner = if (outcome.remainingShotsInScene == 1) {
                                "Merged back into 1 shot"
                            } else {
                                "Merged into Shot ${outcome.mergedShot.shotNumber ?: 1}"
                            }
                            editingSceneId = outcome.mergedShot.id
                        },
                    )
                }
            } else {
                null
            },
            onDismiss = {
                editingSceneId = null
                editorStatusBanner = null
            },
            onSave = { title, script ->
                viewModel.updateScene(shot.id, title, script)
                editingSceneId = null
                editorStatusBanner = null
            },
        )
    }

    if (showAiWholeSceneEdit && aiStudioState.isEditingSavedScene) {
        AiScriptStudioDialog(
            studioState = aiStudioState,
            settings = settings,
            billingState = billingState,
            voices = scriptVoices,
            onSelectVoice = viewModel::selectStudioVoice,
            onRewriteInVoice = viewModel::rewriteSceneInVoice,
            onGenerateScript = { _, _, _, _ -> },
            onGenerateHooks = { _, _, _ -> },
            onGenerateHooksForActiveScript = viewModel::generateHooksForActiveScript,
            onApplyHookToShotOne = viewModel::applyHookToActiveScriptShotOne,
            onDismissRun3SoftBanner = viewModel::dismissRun3SoftBanner,
            onSwitchToAutoCloud = { onDone -> viewModel.switchToAutoCloudEngine(onDone) },
            onOpenUpgradePaywall = { source -> viewModel.openUpgradePaywall(source) },
            onDismissUpgradePaywall = viewModel::dismissUpgradePaywall,
            onPurchaseOffer = { activity, offer -> viewModel.launchStudioPurchase(activity, offer) },
            onRestorePurchases = viewModel::restoreStudioPurchases,
            onOpenSettingsForApiKey = {
                viewModel.dismissUpgradePaywall()
                viewModel.clearAiStudioState()
                showAiWholeSceneEdit = false
                onOpenSettings()
            },
            onDraftVpmlChange = viewModel::updateStudioDraftVpml,
            onUndoVarietyRewrite = viewModel::undoStudioVarietyRewrite,
            onFixVariety = viewModel::fixStudioTransitionVariety,
            onSelectTargetShot = viewModel::selectStudioTargetShot,
            onReviseScript = { instruction -> viewModel.reviseStudioScript(instruction) },
            onUndoRevision = viewModel::undoStudioRevision,
            onRedoRevision = viewModel::redoStudioRevision,
            onCreateScene = { title, vpml ->
                viewModel.saveEditedExistingScene(title, vpml)
                showAiWholeSceneEdit = false
            },
            onDismiss = {
                viewModel.clearAiStudioState()
                showAiWholeSceneEdit = false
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
            onUseOwnApiKey = {
                viewModel.dismissScriptingPaywall()
                onOpenSettings()
            },
            onDismiss = viewModel::dismissScriptingPaywall,
        )
    }

    scenePendingDelete?.let { shot ->
        AlertDialog(
            onDismissRequest = { scenePendingDelete = null },
            title = { Text("Delete shot?") },
            text = {
                Text(
                    "Delete \"${shot.title}\" and its ${shot.takes.size} recorded take(s)? " +
                        "Videos already exported to Photos will remain in your Photos library.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (shot.id == anchorShotId) {
                            val fallback = scriptGroup.shots.firstOrNull { it.id != shot.id }?.id
                            if (fallback != null) {
                                anchorShotId = fallback
                            }
                        }
                        viewModel.deleteScene(shot.id)
                        scenePendingDelete = null
                    },
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { scenePendingDelete = null }) {
                    Text("Cancel")
                }
            },
        )
    }

    shotPendingMerge?.let { shot ->
        val prevLabel = ScriptReaderFormatter.previousShotInGroup(allScenes, shot.id)
            ?.shotNumber?.let { "Shot $it" } ?: "the previous shot"
        AlertDialog(
            onDismissRequest = { shotPendingMerge = null },
            title = { Text("Merge into $prevLabel?") },
            text = {
                Text(
                    "\"${shot.title}\" has ${shot.takes.size} recorded ${if (shot.takes.size == 1) "take" else "takes"}. " +
                        "Merging it into $prevLabel will remove this shot's takes. " +
                        "Videos already exported to Photos will remain safe.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.mergeShotWithPrevious(shot.id) { outcome ->
                            if (shot.id == anchorShotId) {
                                anchorShotId = outcome.mergedShot.id
                            }
                        }
                        shotPendingMerge = null
                    },
                ) {
                    Text("Merge Shot", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { shotPendingMerge = null }) {
                    Text("Cancel")
                }
            },
        )
    }

    SceneAssemblyDialogs(
        assemblyUiState = assemblyUiState,
        viewModel = viewModel,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@androidx.compose.ui.tooling.preview.Preview(
    name = "Multi-Shot Scene Breakdown",
    device = "spec:width=412dp,height=915dp,dpi=420",
    showBackground = true,
)
@Composable
private fun SceneShotsScreenPreview() {
    val sampleTake1 = com.uppergrades.videoprodpro.data.Take(
        id = "t1",
        sceneId = "s1",
        takeNumber = 1,
        displayName = "Shot1_Take1.mp4",
        filePath = "",
        durationMs = 11_400L,
        fileSizeBytes = 14_200_000L,
        createdAtEpochMs = 1_733_000_000_000L,
        isFavorite = true,
    )
    val shots = listOf(
        Scene(
            id = "s1",
            title = "Hook — Window Key Light",
            rawScript = "",
            spokenScript = "Stop buying expensive studio lights before you try one simple window trick.",
            initialZoomRatio = 1.0f,
            startDirections = listOf("Smile & lean slightly into lens"),
            endDirections = listOf("Hold 0.4s"),
            takes = listOf(sampleTake1),
            parentSceneTitle = "3 Lighting Tips for Solo Creators",
            shotNumber = 1,
            totalShotsInScene = 3,
        ),
        Scene(
            id = "s2",
            title = "Lock Phone Exposure",
            rawScript = "",
            spokenScript = "Next, tap and hold your face to lock exposure so your brightness never flickers mid-sentence.",
            startDirections = listOf("Point toward phone lens"),
            takes = listOf(sampleTake1.copy(id = "t2", sceneId = "s2")),
            parentSceneTitle = "3 Lighting Tips for Solo Creators",
            shotNumber = 2,
            totalShotsInScene = 3,
        ),
        Scene(
            id = "s3",
            title = "5-Second Cut Pacing",
            rawScript = "",
            spokenScript = "Finally, keep every cut under five seconds so viewers stay locked in until your call to action.",
            initialZoomRatio = 1.15f,
            startDirections = listOf("Crisp energetic delivery"),
            takes = emptyList(),
            parentSceneTitle = "3 Lighting Tips for Solo Creators",
            shotNumber = 3,
            totalShotsInScene = 3,
        ),
    )
    com.uppergrades.videoprodpro.ui.theme.ProdProTheme {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("3 Lighting Tips for Solo Creators", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("2 / 3 shots filmed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = {}) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        IconButton(onClick = {}) {
                            Icon(Icons.Default.MovieCreation, contentDescription = "Assemble rough cut", tint = StudioTertiary)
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
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "Creator Lighting Guide",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "3 shots • ~34s • 47 words",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium,
                            )
                            LinearProgressIndicator(
                                progress = { 2f / 3f },
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Button(
                                onClick = {},
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Default.Videocam, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Continue Filming — Shot 3: 5-Second Cut Pacing", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                itemsIndexed(shots) { index, shot ->
                    SceneCard(
                        scene = shot,
                        settings = com.uppergrades.videoprodpro.data.TeleprompterSettings(),
                        index = index,
                        totalCount = shots.size,
                        parentSceneTitleToStrip = "3 Lighting Tips for Solo Creators",
                        hideTopic = true,
                        quietFilmButton = true,
                        onFilm = {},
                        onOpenTakes = {},
                        onEdit = {},
                        onDelete = {},
                        onMoveUp = {},
                        onMoveDown = {},
                    )
                }
            }
        }
    }
}
