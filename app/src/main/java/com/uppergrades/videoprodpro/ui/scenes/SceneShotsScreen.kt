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
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import com.uppergrades.videoprodpro.data.Scene
import com.uppergrades.videoprodpro.domain.ScriptReaderFormatter
import com.uppergrades.videoprodpro.ui.theme.StudioTertiary
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SceneShotsScreen(
    firstShotId: String,
    viewModel: ScenesViewModel,
    onBack: () -> Unit,
    onFilmScene: (String) -> Unit,
    onOpenSceneTakes: (String) -> Unit,
    onOpenSceneScript: (String) -> Unit,
) {
    val allScenes by viewModel.scenes.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val assemblyUiState by viewModel.assemblyUiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var anchorShotId by remember(firstShotId) { mutableStateOf(firstShotId) }
    val scriptGroup = remember(allScenes, anchorShotId) {
        ScriptReaderFormatter.resolveSceneGroup(allScenes, anchorShotId)
    }

    var editingScene by remember { mutableStateOf<Scene?>(null) }
    var scenePendingDelete by remember { mutableStateOf<Scene?>(null) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = scriptGroup.title,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${scriptGroup.filmedShotCount} / ${scriptGroup.shots.size} shots filmed",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (scriptGroup.filmedShotCount == scriptGroup.shots.size && scriptGroup.shots.isNotEmpty()) {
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
                    val anchorId = scriptGroup.shots.firstOrNull()?.id
                    if (anchorId != null) {
                        IconButton(onClick = { onOpenSceneScript(anchorId) }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                contentDescription = "Read shot-by-shot script",
                            )
                        }
                    }
                    if (scriptGroup.filmedShotCount > 0) {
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
                                contentDescription = "Assemble full scene video",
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
                        Text(
                            text = "${scriptGroup.shots.size} shots • ~$durationLabel • ${scriptGroup.totalWords} words",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium,
                        )
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth(),
                            color = if (allFilmed) StudioTertiary else MaterialTheme.colorScheme.primary,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    scriptGroup.shots.firstOrNull()?.id?.let(onOpenSceneScript)
                                },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Read Script", maxLines = 1)
                            }
                            FilledTonalButton(
                                onClick = {
                                    viewModel.openAssemblyOptions(
                                        sceneGroupTitle = scriptGroup.title,
                                        scenesToAssemble = scriptGroup.shots,
                                    )
                                },
                                enabled = scriptGroup.filmedShotCount > 0 &&
                                    assemblyUiState !is SceneAssemblyUiState.InProgress,
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MovieCreation,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Assemble", maxLines = 1)
                            }
                        }
                        if (nextShot != null) {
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
                                        "Start Filming — Shot 1"
                                    } else if (!allFilmed) {
                                        "Continue Filming — Shot ${nextShot.shotNumber ?: ""}: ${nextShot.title}"
                                    } else {
                                        "Reshoot Shot 1"
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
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
                    onFilm = { onFilmScene(shot.id) },
                    onOpenTakes = { onOpenSceneTakes(shot.id) },
                    onReadScript = { onOpenSceneScript(shot.id) },
                    onEdit = { editingScene = shot },
                    onDelete = { scenePendingDelete = shot },
                    onMoveUp = { viewModel.moveScene(shot.id, moveUp = true) },
                    onMoveDown = { viewModel.moveScene(shot.id, moveUp = false) },
                )
            }
        }
    }

    editingScene?.let { shot ->
        SceneEditorDialog(
            initialTitle = shot.title,
            initialScript = shot.rawScript,
            dialogTitle = "Edit Shot",
            onDismiss = { editingScene = null },
            onSave = { title, script ->
                viewModel.updateScene(shot.id, title, script)
                editingScene = null
            },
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

    SceneAssemblyDialogs(
        assemblyUiState = assemblyUiState,
        viewModel = viewModel,
    )
}
