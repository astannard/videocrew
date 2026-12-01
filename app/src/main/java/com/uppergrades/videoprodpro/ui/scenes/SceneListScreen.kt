package com.uppergrades.videoprodpro.ui.scenes

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uppergrades.videoprodpro.data.Scene
import com.uppergrades.videoprodpro.ui.theme.DirectionCueViolet
import com.uppergrades.videoprodpro.ui.theme.DirectionEndCyan
import com.uppergrades.videoprodpro.ui.theme.DirectionStartAmber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SceneListScreen(
    viewModel: ScenesViewModel,
    onFilmScene: (String) -> Unit,
    onOpenSceneTakes: (String) -> Unit,
) {
    val scenes by viewModel.scenes.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var editingScene by remember { mutableStateOf<Scene?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showMarkupHelp by remember { mutableStateOf(false) }
    var scenePendingDelete by remember { mutableStateOf<Scene?>(null) }
    var showClearAllDialog by remember { mutableStateOf(false) }

    val zipPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.importZipUri(uri)
        }
    }

    val singleTextPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.importSingleTextUri(uri)
        }
    }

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
                            text = "VideoProdPro",
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${scenes.size} ${if (scenes.size == 1) "scene" else "scenes"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                actions = {
                    IconButton(
                        onClick = {
                            zipPicker.launch(
                                arrayOf(
                                    "application/zip",
                                    "application/x-zip-compressed",
                                    "application/octet-stream",
                                    "*/*",
                                ),
                            )
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Default.FolderZip,
                            contentDescription = "Import ZIP of scripts",
                        )
                    }
                    IconButton(
                        onClick = {
                            singleTextPicker.launch(arrayOf("text/*", "application/octet-stream", "*/*"))
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = "Import single text or markdown file",
                        )
                    }
                    IconButton(onClick = { showMarkupHelp = true }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                            contentDescription = "Script markup guide",
                        )
                    }
                    if (scenes.isNotEmpty()) {
                        IconButton(onClick = { showClearAllDialog = true }) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Clear all scenes",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Icon(Icons.Default.Add, contentDescription = "New scene")
            }
        },
    ) { innerPadding ->
        if (scenes.isEmpty()) {
            EmptyScenesState(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                onImportZip = {
                    zipPicker.launch(
                        arrayOf(
                            "application/zip",
                            "application/x-zip-compressed",
                            "application/octet-stream",
                            "*/*",
                        ),
                    )
                },
                onNewScene = { showCreateDialog = true },
                onLoadSamples = { viewModel.loadSampleScenes() },
                onShowGuide = { showMarkupHelp = true },
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(scenes, key = { _, scene -> scene.id }) { index, scene ->
                    SceneCard(
                        scene = scene,
                        index = index,
                        totalCount = scenes.size,
                        onFilm = { onFilmScene(scene.id) },
                        onOpenTakes = { onOpenSceneTakes(scene.id) },
                        onEdit = { editingScene = scene },
                        onDelete = { scenePendingDelete = scene },
                        onMoveUp = { viewModel.moveScene(scene.id, moveUp = true) },
                        onMoveDown = { viewModel.moveScene(scene.id, moveUp = false) },
                    )
                }
            }
        }
    }

    if (showCreateDialog) {
        SceneEditorDialog(
            initialTitle = "",
            initialScript = "",
            dialogTitle = "New Scene",
            onDismiss = { showCreateDialog = false },
            onSave = { title, script ->
                viewModel.createScene(title, script)
                showCreateDialog = false
            },
        )
    }

    editingScene?.let { scene ->
        SceneEditorDialog(
            initialTitle = scene.title,
            initialScript = scene.rawScript,
            dialogTitle = "Edit Scene",
            onDismiss = { editingScene = null },
            onSave = { title, script ->
                viewModel.updateScene(scene.id, title, script)
                editingScene = null
            },
        )
    }

    scenePendingDelete?.let { scene ->
        AlertDialog(
            onDismissRequest = { scenePendingDelete = null },
            title = { Text("Delete scene?") },
            text = {
                Text(
                    "Delete \"${scene.title}\" and its ${scene.takes.size} recorded take(s)? " +
                        "Videos already exported to Photos will remain in your Photos library.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteScene(scene.id)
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

    if (showClearAllDialog) {
        AlertDialog(
            onDismissRequest = { showClearAllDialog = false },
            title = { Text("Clear all scenes?") },
            text = {
                Text(
                    "Remove all ${scenes.size} scenes and any takes that haven't been exported to Photos?",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteAllScenes()
                        showClearAllDialog = false
                    },
                ) {
                    Text("Clear All", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showMarkupHelp) {
        MarkupGuideDialog(onDismiss = { showMarkupHelp = false })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SceneCard(
    scene: Scene,
    index: Int,
    totalCount: Int,
    onFilm: () -> Unit,
    onOpenTakes: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = "#${index + 1}",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = scene.title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (index > 0) {
                    IconButton(onClick = onMoveUp, modifier = Modifier.size(34.dp)) {
                        Icon(
                            Icons.Default.ArrowUpward,
                            contentDescription = "Move scene up",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                if (index < totalCount - 1) {
                    IconButton(onClick = onMoveDown, modifier = Modifier.size(34.dp)) {
                        Icon(
                            Icons.Default.ArrowDownward,
                            contentDescription = "Move scene down",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = "Edit scene",
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Delete scene",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            if (scene.startDirections.isNotEmpty() || scene.endDirections.isNotEmpty() || scene.cueMarkers.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    scene.startDirections.forEach { dir ->
                        DirectionBadge(label = "START: $dir", accentColor = DirectionStartAmber)
                    }
                    scene.cueMarkers.forEach { cue ->
                        DirectionBadge(label = "CUE: ${cue.text}", accentColor = DirectionCueViolet)
                    }
                    scene.endDirections.forEach { dir ->
                        DirectionBadge(label = "END: $dir", accentColor = DirectionEndCyan)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = scene.spokenScript.ifBlank { "(No spoken script text)" },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalButton(
                    onClick = onOpenTakes,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Default.Movie,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (scene.takes.isEmpty()) {
                            "No Takes"
                        } else {
                            "${scene.takes.size} ${if (scene.takes.size == 1) "Take" else "Takes"}"
                        },
                    )
                }
                Button(
                    onClick = onFilm,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Default.Videocam,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Film")
                }
            }
        }
    }
}

@Composable
fun DirectionBadge(label: String, accentColor: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = accentColor.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun EmptyScenesState(
    modifier: Modifier = Modifier,
    onImportZip: () -> Unit,
    onNewScene: () -> Unit,
    onLoadSamples: () -> Unit,
    onShowGuide: () -> Unit,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Videocam,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(56.dp),
            )
            Text(
                text = "Ready to roll",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Import a .zip of .md or .txt scene scripts, write a scene manually, or try sample scenes with start & end directions.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onImportZip,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Default.FolderZip, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Import Scripts ZIP (.txt / .md)")
            }
            FilledTonalButton(
                onClick = onNewScene,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Create New Scene")
            }
            OutlinedButton(
                onClick = onLoadSamples,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Load Sample Scenes")
            }
            TextButton(onClick = onShowGuide) {
                Text("View Direction Markup Guide")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SceneEditorDialog(
    initialTitle: String,
    initialScript: String,
    dialogTitle: String,
    onDismiss: () -> Unit,
    onSave: (title: String, rawScript: String) -> Unit,
) {
    var title by remember { mutableStateOf(initialTitle) }
    var script by remember { mutableStateOf(initialScript) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Scene Title (used for saved video name)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AssistChip(
                        onClick = {
                            script = "[START: Look left, then face camera]\n$script"
                        },
                        label = { Text("+ [START]") },
                    )
                    AssistChip(
                        onClick = {
                            script = "$script\n[CUE: Pause and smile]\n"
                        },
                        label = { Text("+ [CUE]") },
                    )
                    AssistChip(
                        onClick = {
                            script = "$script\n[END: Look right and hold]"
                        },
                        label = { Text("+ [END]") },
                    )
                }
                OutlinedTextField(
                    value = script,
                    onValueChange = { script = it },
                    label = { Text("Script & Direction Markup") },
                    placeholder = {
                        Text(
                            "[START: Look left]\nYour spoken script here...\n[END: Look right]",
                        )
                    },
                    minLines = 7,
                    maxLines = 14,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, script) },
                enabled = title.isNotBlank() || script.isNotBlank(),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
fun MarkupGuideDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Script & Direction Markup") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Stage directions are stripped from the scrolling teleprompter text and shown in a banner at the top of the screen near the selfie camera lens.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Text(
                        text = """
                            # Intro Hook
                            [START: Look left, then turn to camera]

                            Welcome back everyone! Today we are testing...

                            [CUE: Point down toward product]

                            Here is why this setup saves hours...

                            [END: Look right and hold smile]
                        """.trimIndent(),
                        modifier = Modifier.padding(12.dp),
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Text(
                    text = "Also supported:\n" +
                        "• HTML comments: <!-- START: ... -->, <!-- END: ... -->\n" +
                        "• YAML frontmatter: start: ..., end: ..., title: ...\n" +
                        "• ZIP files: Include numbered .md or .txt files (e.g. 01_intro.md, 02_demo.txt) for automatic ordering.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Got it")
            }
        },
    )
}
