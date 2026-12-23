package com.uppergrades.videoprodpro.ui.scenes

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.filled.Inventory2
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.MergeType
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uppergrades.videoprodpro.BuildConfig
import com.uppergrades.videoprodpro.R
import com.uppergrades.videoprodpro.billing.ProTrialPolicy
import com.uppergrades.videoprodpro.data.Scene
import com.uppergrades.videoprodpro.data.TeleprompterSettings
import com.uppergrades.videoprodpro.data.VideoProject
import com.uppergrades.videoprodpro.domain.SceneListEntry
import com.uppergrades.videoprodpro.domain.ScriptReaderFormatter
import com.uppergrades.videoprodpro.ui.billing.StudioPaywallSheet
import com.uppergrades.videoprodpro.ui.theme.DirectionCueViolet
import com.uppergrades.videoprodpro.ui.theme.DirectionEndCyan
import com.uppergrades.videoprodpro.ui.theme.DirectionStartAmber
import com.uppergrades.videoprodpro.ui.theme.StudioTertiary
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SceneListScreen(
    viewModel: ScenesViewModel,
    onFilmScene: (String) -> Unit,
    onOpenSceneTakes: (String) -> Unit,
    onOpenMultiShotScene: (String) -> Unit = {},
    onOpenAiStudio: () -> Unit = {},
    onOpenSettings: () -> Unit,
) {
    val scenes by viewModel.scenes.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val activeProjectScenes by viewModel.activeProjectScenes.collectAsStateWithLifecycle()
    val intros by viewModel.intros.collectAsStateWithLifecycle()
    val outros by viewModel.outros.collectAsStateWithLifecycle()
    val musicTracks by viewModel.musicTracks.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val scriptVoices by viewModel.scriptVoices.collectAsStateWithLifecycle()
    val billingState by viewModel.billingState.collectAsStateWithLifecycle()
    val showScriptingPaywall by viewModel.showScriptingPaywall.collectAsStateWithLifecycle()
    val assemblyUiState by viewModel.assemblyUiState.collectAsStateWithLifecycle()
    val isEditorAiBusy by viewModel.isEditorAiBusy.collectAsStateWithLifecycle()
    val driveUiState by viewModel.googleDriveUiState.collectAsStateWithLifecycle()
    val hasProAccess = ProTrialPolicy.canAccessAiScripting(billingState.entitlement, settings)
    val hasDriveProAccess = ProTrialPolicy.canAccessGoogleDriveSync(
        entitlement = billingState.entitlement,
        settings = settings,
        isDebugBuild = BuildConfig.DEBUG,
    )
    val hasProjectsProAccess = ProTrialPolicy.canAccessProjects(
        entitlement = billingState.entitlement,
        settings = settings,
        isDebugBuild = BuildConfig.DEBUG,
    )
    val topLevelEntries = remember(activeProjectScenes) {
        ScriptReaderFormatter.buildTopLevelEntries(activeProjectScenes.filter { it.archivedAtEpochMs == null })
    }
    val archivedEntries = remember(activeProjectScenes) {
        ScriptReaderFormatter.buildTopLevelEntries(activeProjectScenes.filter { it.archivedAtEpochMs != null })
    }
    var showArchiveSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    var editingSceneId by remember { mutableStateOf<String?>(null) }
    var editorStatusBanner by remember { mutableStateOf<String?>(null) }
    val editingScene = remember(scenes, editingSceneId) {
        editingSceneId?.let { id -> scenes.firstOrNull { it.id == id } }
    }
    var showCreateSheet by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showMarkupHelp by remember { mutableStateOf(false) }
    var showProjectsSheet by remember { mutableStateOf(false) }
    var moveTarget by remember { mutableStateOf<Pair<String, List<String>>?>(null) }
    var scenePendingDelete by remember { mutableStateOf<Scene?>(null) }
    var groupPendingDelete by remember { mutableStateOf<SceneListEntry.MultiShotScene?>(null) }
    var showClearAllDialog by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }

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

    val driveConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        viewModel.onGoogleDriveConsentResult(result.resultCode, result.data)
    }

    LaunchedEffect(driveUiState.pendingConsentIntentSender) {
        val intentSender = driveUiState.pendingConsentIntentSender ?: return@LaunchedEffect
        viewModel.consumePendingDriveConsent()
        driveConsentLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
    }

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
                    val accentColor = parseProjectAccentColor(
                        activeProject.accentColorHex,
                        MaterialTheme.colorScheme.primary,
                    )
                    Surface(
                        onClick = { showProjectsSheet = true },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Image(
                                painter = painterResource(R.drawable.ic_prodpro_mark),
                                contentDescription = "VideoCrew",
                                modifier = Modifier.size(26.dp),
                            )
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(accentColor),
                                    )
                                    Text(
                                        text = activeProject.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    Icon(
                                        imageVector = Icons.Default.ExpandMore,
                                        contentDescription = "Switch project",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                val categorySuffix = activeProject.category.takeIf { it.isNotBlank() }
                                    ?.let { " · $it" }
                                    .orEmpty()
                                Text(
                                    text = "${topLevelEntries.size} ${if (topLevelEntries.size == 1) "scene" else "scenes"}$categorySuffix",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                actions = {
                    FilledTonalIconButton(
                        onClick = { showCreateSheet = true },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "New scene",
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "App settings",
                        )
                    }
                    Box {
                        IconButton(onClick = { showOverflowMenu = true }) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "More actions",
                            )
                        }
                        val filmedCountTotal = activeProjectScenes.count { it.takes.isNotEmpty() }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (hasProjectsProAccess) {
                                            "Projects (${projects.size})"
                                        } else {
                                            "Projects · Pro"
                                        },
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (hasProjectsProAccess) {
                                            Icons.Default.Folder
                                        } else {
                                            Icons.Default.Lock
                                        },
                                        contentDescription = null,
                                    )
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    showProjectsSheet = true
                                },
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Import Script (.md / .txt)") },
                                leadingIcon = {
                                    Icon(Icons.Default.Description, contentDescription = null)
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    singleTextPicker.launch(
                                        arrayOf("text/*", "application/octet-stream", "*/*"),
                                    )
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Import Scripts ZIP") },
                                leadingIcon = {
                                    Icon(Icons.Default.FolderZip, contentDescription = null)
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    zipPicker.launch(
                                        arrayOf(
                                            "application/zip",
                                            "application/x-zip-compressed",
                                            "application/octet-stream",
                                            "*/*",
                                        ),
                                    )
                                },
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (hasDriveProAccess) {
                                            "Import from Google Drive"
                                        } else {
                                            "Import from Google Drive · Pro"
                                        },
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (hasDriveProAccess) {
                                            Icons.Default.CloudDownload
                                        } else {
                                            Icons.Default.Lock
                                        },
                                        contentDescription = null,
                                    )
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    viewModel.openGoogleDriveSheet()
                                },
                            )
                            if (filmedCountTotal > 0) {
                                DropdownMenuItem(
                                    text = { Text("Assemble All Filmed Shots") },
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
                                        val title = activeProjectScenes.firstNotNullOfOrNull { it.parentSceneTitle }
                                            ?: activeProjectScenes.first().title
                                        viewModel.openAssemblyOptions(
                                            sceneGroupTitle = title,
                                            scenesToAssemble = activeProjectScenes,
                                        )
                                    },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Script Formatting Guide") },
                                leadingIcon = {
                                    Icon(
                                        Icons.AutoMirrored.Filled.HelpOutline,
                                        contentDescription = null,
                                    )
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    showMarkupHelp = true
                                },
                            )
                            if (activeProjectScenes.isNotEmpty()) {
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Clear Scenes in ${activeProject.name}",
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        showClearAllDialog = true
                                    },
                                )
                            }
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (hasProjectsProAccess && projects.size > 1) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items(projects, key = { it.id }) { project ->
                        val isSelected = project.id == activeProject.id
                        val dotColor = parseProjectAccentColor(
                            project.accentColorHex,
                            MaterialTheme.colorScheme.primary,
                        )
                        FilterChip(
                            selected = isSelected,
                            onClick = { viewModel.selectProject(project.id) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(dotColor),
                                )
                            },
                            label = {
                                Text(
                                    text = project.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                        )
                    }
                    item(key = "manage_projects_chip") {
                        AssistChip(
                            onClick = { showProjectsSheet = true },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = { Text("Manage") },
                        )
                    }
                }
            }

            if (activeProjectScenes.isEmpty()) {
                EmptyScenesState(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    projectName = activeProject.name,
                    hasProAccess = hasProAccess,
                    hasDriveProAccess = hasDriveProAccess,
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
                    onImportFromDrive = { viewModel.openProjectDriveSync(activeProject) },
                    onNewScene = { showCreateDialog = true },
                    onOpenAiStudio = {
                        if (hasProAccess) {
                            viewModel.prepareNewAiStudioSession()
                            onOpenAiStudio()
                        } else {
                            viewModel.openScriptingPaywall()
                        }
                    },
                    onLoadSamples = { viewModel.loadSampleScenes() },
                    onShowGuide = { showMarkupHelp = true },
                )
            } else {
                val canMoveBetweenProjects = hasProjectsProAccess && projects.size > 1
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    item(key = "quick_ai_script") {
                        AssistChip(
                            onClick = {
                                if (hasProAccess) {
                                    viewModel.prepareNewAiStudioSession()
                                    onOpenAiStudio()
                                } else {
                                    viewModel.openScriptingPaywall()
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = { Text("AI Script", maxLines = 1) },
                        )
                    }
                    item(key = "quick_new_script") {
                        AssistChip(
                            onClick = { showCreateDialog = true },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = { Text("Write", maxLines = 1) },
                        )
                    }
                    item(key = "quick_import_zip") {
                        AssistChip(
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
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.FolderZip,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = { Text("Import", maxLines = 1) },
                        )
                    }
                    if (archivedEntries.isNotEmpty()) {
                        item(key = "quick_archive") {
                            AssistChip(
                                onClick = { showArchiveSheet = true },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Inventory2,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = { Text("Archived (${archivedEntries.size})", maxLines = 1) },
                            )
                        }
                    }
                    item(key = "quick_drive_sync") {
                        AssistChip(
                            onClick = { viewModel.openProjectDriveSync(activeProject) },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (hasDriveProAccess) {
                                        Icons.Default.CloudDownload
                                    } else {
                                        Icons.Default.Lock
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = { Text("Drive", maxLines = 1) },
                        )
                    }
                }
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    itemsIndexed(topLevelEntries, key = { _, entry -> entry.stableKey }) { entryIndex, entry ->
                        when (entry) {
                            is SceneListEntry.MultiShotScene -> {
                                val savedAssembled = remember(entry.latestAssembledVideo) {
                                    entry.latestAssembledVideo?.takeIf { File(it.filePath).exists() }
                                }
                                MultiShotSceneCard(
                                    entry = entry,
                                    settings = settings,
                                    isAssembling = assemblyUiState is SceneAssemblyUiState.InProgress,
                                    onOpenShots = { onOpenMultiShotScene(entry.firstShotId) },
                                    onAssemble = {
                                        viewModel.openAssemblyOptions(
                                            sceneGroupTitle = entry.title,
                                            scenesToAssemble = entry.shots,
                                        )
                                    },
                                    onWatchAssembled = savedAssembled?.let { record ->
                                        {
                                            viewModel.openSavedAssembledVideo(
                                                sceneIds = entry.shots.map { it.id },
                                                record = record,
                                            )
                                        }
                                    },
                                    onMoveToProject = if (canMoveBetweenProjects) {
                                        { moveTarget = entry.title to entry.shots.map { it.id } }
                                    } else {
                                        null
                                    },
                                    onArchive = { viewModel.archiveScenes(entry.title, entry.shots.map { it.id }) },
                                    onDelete = { groupPendingDelete = entry },
                                )
                            }
                            is SceneListEntry.SingleScene -> {
                                val scene = entry.scene
                                val savedAssembled = remember(scene.assembledVideo) {
                                    scene.assembledVideo?.takeIf { File(it.filePath).exists() }
                                }
                                SceneCard(
                                    scene = scene,
                                    settings = settings,
                                    index = entryIndex,
                                    totalCount = topLevelEntries.size,
                                    canMoveUp = entry.flatIndex > 0,
                                    canMoveDown = entry.flatIndex < activeProjectScenes.lastIndex,
                                    isAssembling = assemblyUiState is SceneAssemblyUiState.InProgress,
                                    onFilm = { onFilmScene(scene.id) },
                                    onOpenTakes = { onOpenSceneTakes(scene.id) },
                                    onAssemble = if (scene.takes.isNotEmpty()) {
                                        {
                                            viewModel.openAssemblyOptions(
                                                sceneGroupTitle = scene.title,
                                                scenesToAssemble = listOf(scene),
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    onWatchAssembled = savedAssembled?.let { record ->
                                        {
                                            viewModel.openSavedAssembledVideo(
                                                sceneIds = listOf(scene.id),
                                                record = record,
                                            )
                                        }
                                    },
                                    onEdit = {
                                        editorStatusBanner = null
                                        editingSceneId = scene.id
                                    },
                                    onMoveToProject = if (canMoveBetweenProjects) {
                                        { moveTarget = scene.title to listOf(scene.id) }
                                    } else {
                                        null
                                    },
                                    onArchive = { viewModel.archiveScenes(scene.title, listOf(scene.id)) },
                                    onDelete = { scenePendingDelete = scene },
                                    onMoveUp = { viewModel.moveScene(scene.id, moveUp = true) },
                                    onMoveDown = { viewModel.moveScene(scene.id, moveUp = false) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateSheet) {
        CreateSceneBottomSheet(
            hasProAccess = hasProAccess,
            hasDriveProAccess = hasDriveProAccess,
            driveFolderName = settings.driveFolderName,
            onDismiss = { showCreateSheet = false },
            onCreateWithAi = {
                showCreateSheet = false
                if (hasProAccess) {
                    viewModel.prepareNewAiStudioSession()
                    onOpenAiStudio()
                } else {
                    viewModel.openScriptingPaywall()
                }
            },
            onWriteManually = {
                showCreateSheet = false
                showCreateDialog = true
            },
            onImportSingleFile = {
                showCreateSheet = false
                singleTextPicker.launch(
                    arrayOf("text/*", "application/octet-stream", "*/*"),
                )
            },
            onImportZip = {
                showCreateSheet = false
                zipPicker.launch(
                    arrayOf(
                        "application/zip",
                        "application/x-zip-compressed",
                        "application/octet-stream",
                        "*/*",
                    ),
                )
            },
            onImportFromDrive = {
                showCreateSheet = false
                viewModel.openGoogleDriveSheet()
            },
        )
    }

    if (showCreateDialog) {
        val preferredVoiceId = activeProject.defaultVoiceId ?: settings.defaultScriptVoiceId
        val defaultVoice = scriptVoices.firstOrNull { it.id == preferredVoiceId }
        SceneEditorDialog(
            initialTitle = "",
            initialScript = "",
            dialogTitle = "New Scene",
            isAiBusy = isEditorAiBusy,
            settings = settings,
            hasProAccess = hasProAccess,
            activeVoiceName = defaultVoice?.name,
            onRequestProUpgrade = { viewModel.openScriptingPaywall() },
            onAiEnhance = { action, title, script, onScriptReady, onHooksReady ->
                viewModel.enhanceEditorScript(
                    action = action,
                    title = title,
                    currentScript = script,
                    voiceId = defaultVoice?.id,
                    onScriptReady = onScriptReady,
                    onHooksReady = onHooksReady,
                )
            },
            onAiCustomEdit = { instruction, title, script, onScriptReady ->
                viewModel.reviseEditorScript(
                    title = title,
                    currentScript = script,
                    instruction = instruction,
                    voiceId = defaultVoice?.id,
                    onScriptReady = onScriptReady,
                )
            },
            onSplitShot = { title, script, caretIndex ->
                viewModel.splitShotAtCaret(
                    sceneId = null,
                    title = title,
                    rawScript = script,
                    caretIndex = caretIndex,
                    voiceId = defaultVoice?.id,
                    voiceName = defaultVoice?.name,
                    onSplitComplete = { outcome ->
                        showCreateDialog = false
                        editorStatusBanner = "Split into Shot ${outcome.firstShot.shotNumber} & Shot ${outcome.secondShot.shotNumber} — editing Shot ${outcome.secondShot.shotNumber}"
                        editingSceneId = outcome.secondShot.id
                    },
                )
            },
            onDismiss = { showCreateDialog = false },
            onSave = { title, script ->
                viewModel.createScene(title, script)
                showCreateDialog = false
            },
        )
    }

    editingScene?.let { scene ->
        val sceneVoiceLabel = scene.voiceName
            ?: scene.voiceId?.let { id -> scriptVoices.firstOrNull { it.id == id }?.name }
        val previousShot = remember(scenes, scene.id) {
            ScriptReaderFormatter.previousShotInGroup(scenes, scene.id)
        }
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
                        editingSceneId = outcome.secondShot.id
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
                viewModel.updateScene(scene.id, title, script)
                editingSceneId = null
                editorStatusBanner = null
            },
        )
    }

    if (driveUiState.isSheetOpen) {
        GoogleDriveImportSheet(
            uiState = driveUiState,
            isDriveConnected = settings.driveConnected,
            onDismiss = viewModel::dismissGoogleDriveSheet,
            onConnectOrScan = { folderName ->
                viewModel.startGoogleDriveScan(folderNameOverride = folderName)
            },
            onSelectFolder = viewModel::selectDriveFolder,
            onSelectProjectFilter = viewModel::setDriveProjectFilter,
            onToggleFile = viewModel::toggleDriveFileSelection,
            onSelectNewAndUpdated = viewModel::selectNewAndUpdatedDriveFiles,
            onSelectAll = viewModel::selectAllDriveFiles,
            onClearSelection = viewModel::clearDriveFileSelection,
            onImportSelected = viewModel::importSelectedDriveFiles,
            onDisconnect = viewModel::disconnectGoogleDrive,
        )
    }

    if (showProjectsSheet) {
        ProjectsBottomSheet(
            projects = projects,
            activeProject = activeProject,
            allScenes = scenes,
            intros = intros,
            outros = outros,
            musicTracks = musicTracks,
            scriptVoices = scriptVoices,
            hasProjectsProAccess = hasProjectsProAccess,
            onDismiss = { showProjectsSheet = false },
            onSelectProject = { projectId ->
                viewModel.selectProject(projectId)
                showProjectsSheet = false
            },
            onCreateProject = { name, category, accentHex, driveFolder, voiceId, introId, outroId, musicId ->
                viewModel.createProject(
                    name = name,
                    category = category,
                    accentColorHex = accentHex,
                    driveFolderName = driveFolder,
                    defaultVoiceId = voiceId,
                    defaultIntroId = introId,
                    defaultOutroId = outroId,
                    defaultMusicId = musicId,
                )
            },
            onUpdateProject = { updated ->
                viewModel.updateProject(updated)
            },
            onDeleteProject = { projectId, deleteScenes ->
                viewModel.deleteProject(projectId, deleteScenes)
            },
            onSyncProjectDrive = { project ->
                showProjectsSheet = false
                viewModel.openProjectDriveSync(project)
            },
            onRequestProUpgrade = {
                showProjectsSheet = false
                viewModel.openScriptingPaywall()
            },
        )
    }

    moveTarget?.let { (itemTitle, sceneIds) ->
        MoveToProjectDialog(
            itemTitle = itemTitle,
            projects = projects,
            currentProjectId = activeProject.id,
            onSelectTarget = { targetProjectId ->
                viewModel.moveScenesToProject(sceneIds, targetProjectId)
                moveTarget = null
            },
            onDismiss = { moveTarget = null },
        )
    }

    if (showScriptingPaywall) {
        StudioPaywallSheet(
            billingState = billingState,
            headline = "Unlock VideoCrew Pro",
            subtitle = "Generate multi-shot scripts, edit scenes with AI, customize Script Voices, and sync scripts from Google Drive.",
            onPurchaseOffer = { activity, offer -> viewModel.launchStudioPurchase(activity, offer) },
            onRestorePurchases = viewModel::restoreStudioPurchases,
            onUseOwnApiKey = {
                viewModel.dismissScriptingPaywall()
                onOpenSettings()
            },
            onDismiss = viewModel::dismissScriptingPaywall,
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

    if (showArchiveSheet) {
        ArchivedScenesSheet(
            entries = archivedEntries,
            onDismiss = { showArchiveSheet = false },
            onRestore = { title, ids ->
                viewModel.restoreArchivedScenes(title, ids)
                if (archivedEntries.size <= 1) showArchiveSheet = false
            },
            onDelete = { title, ids ->
                viewModel.deleteSceneGroup(title, ids)
                if (archivedEntries.size <= 1) showArchiveSheet = false
            },
        )
    }

    groupPendingDelete?.let { group ->
        AlertDialog(
            onDismissRequest = { groupPendingDelete = null },
            title = { Text("Delete multi-shot scene?") },
            text = {
                Text(
                    "Delete \"${group.title}\" (${group.shots.size} shots, ${group.totalTakes} take(s))? " +
                        "Videos already exported to Photos will remain in your Photos library.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteSceneGroup(group.title, group.shots.map { it.id })
                        groupPendingDelete = null
                    },
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { groupPendingDelete = null }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showClearAllDialog) {
        AlertDialog(
            onDismissRequest = { showClearAllDialog = false },
            title = { Text("Clear scenes in \"${activeProject.name}\"?") },
            text = {
                Text(
                    "Remove all ${topLevelEntries.size} scene(s) (${activeProjectScenes.size} total items) in ${activeProject.name} and any takes that haven't been exported to Photos?",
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

@Composable
private fun MultiShotSceneCard(
    entry: SceneListEntry.MultiShotScene,
    settings: TeleprompterSettings,
    isAssembling: Boolean,
    onOpenShots: () -> Unit,
    onAssemble: () -> Unit,
    onWatchAssembled: (() -> Unit)? = null,
    onMoveToProject: (() -> Unit)? = null,
    onArchive: (() -> Unit)? = null,
    onDelete: () -> Unit,
) {
    val totalEstimatedSec = remember(entry.shots, settings.targetWordsPerMinute) {
        entry.shots.sumOf { shot ->
            settings.estimatedDurationSeconds(shot.wordCount, shot.targetWpmOverride).toDouble()
        }.roundToInt().coerceAtLeast(1)
    }
    val filmedCount = entry.filmedCount
    val totalShots = entry.shots.size
    val allFilmed = filmedCount == totalShots && totalShots > 0
    val progress = if (totalShots > 0) filmedCount.toFloat() / totalShots.toFloat() else 0f

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenShots() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.5.dp,
            color = if (allFilmed) {
                StudioTertiary.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            },
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (allFilmed) {
                        StudioTertiary.copy(alpha = 0.2f)
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                ) {
                    Text(
                        text = "$totalShots SHOTS",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (allFilmed) {
                            StudioTertiary
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    entry.topic?.let { topic ->
                        Text(
                            text = topic,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (onMoveToProject != null) {
                    IconButton(onClick = onMoveToProject, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Default.Folder,
                            contentDescription = "Move to project",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                if (onArchive != null) {
                    IconButton(onClick = onArchive, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Default.Inventory2,
                            contentDescription = "Archive multi-shot scene",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete multi-shot scene",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val mins = totalEstimatedSec / 60
                val secs = totalEstimatedSec % 60
                val durationLabel = if (mins > 0) "${mins}m ${secs}s" else "${secs}s"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "$filmedCount / $totalShots shots filmed • ~$durationLabel • ${entry.totalWords} words",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (allFilmed) StudioTertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (onWatchAssembled != null) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = StudioTertiary.copy(alpha = 0.16f),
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
                                    text = "Assembled",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StudioTertiary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth(),
                    color = if (allFilmed) StudioTertiary else MaterialTheme.colorScheme.primary,
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = onOpenShots,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ViewList,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Open Shots", maxLines = 1)
                    }
                    if (filmedCount > 0 && onWatchAssembled == null) {
                        FilledTonalButton(
                            onClick = onAssemble,
                            enabled = !isAssembling,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.MovieCreation,
                                contentDescription = "Assemble scene video",
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Assemble", maxLines = 1)
                        }
                    } else if (onWatchAssembled != null) {
                        FilledTonalButton(
                            onClick = onWatchAssembled,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "Watch assembled video",
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Watch", maxLines = 1)
                        }
                    }
                }
                if (filmedCount > 0 && onWatchAssembled != null) {
                    OutlinedButton(
                        onClick = onAssemble,
                        enabled = !isAssembling,
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.MovieCreation,
                            contentDescription = "Re-assemble scene video",
                            tint = StudioTertiary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (entry.hasNewerTakesThanAssembly) {
                                "Re-assemble with New Take"
                            } else {
                                "Re-assemble Video"
                            },
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SceneCard(
    scene: Scene,
    settings: TeleprompterSettings,
    index: Int,
    totalCount: Int,
    canMoveUp: Boolean = index > 0,
    canMoveDown: Boolean = index < totalCount - 1,
    canMergeWithPrevious: Boolean = false,
    onMergeWithPrevious: (() -> Unit)? = null,
    parentSceneTitleToStrip: String? = null,
    hideTopic: Boolean = false,
    quietFilmButton: Boolean = false,
    isAssembling: Boolean = false,
    onFilm: () -> Unit,
    onOpenTakes: () -> Unit,
    onAssemble: (() -> Unit)? = null,
    onWatchAssembled: (() -> Unit)? = null,
    onEdit: () -> Unit,
    onMoveToProject: (() -> Unit)? = null,
    onArchive: (() -> Unit)? = null,
    onDelete: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    val estimatedSec = remember(scene.wordCount, scene.targetWpmOverride, settings.targetWordsPerMinute) {
        settings.estimatedDurationSeconds(scene.wordCount, scene.targetWpmOverride)
    }
    var scriptExpanded by remember(scene.id) { mutableStateOf(false) }
    var showCardMenu by remember(scene.id) { mutableStateOf(false) }

    val displayTitle = remember(scene.title, parentSceneTitleToStrip) {
        if (parentSceneTitleToStrip != null) {
            ScriptReaderFormatter.distinctShotLabel(scene.title, parentSceneTitleToStrip)
        } else {
            scene.title.takeIf { it.isNotBlank() }
        }
    }
    val visibleTopic = if (hideTopic) null else scene.topic?.takeIf { it.isNotBlank() }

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
                    color = if (scene.takes.isNotEmpty() && scene.shotNumber != null) {
                        StudioTertiary.copy(alpha = 0.24f)
                    } else if (scene.shotNumber != null) {
                        StudioTertiary.copy(alpha = 0.16f)
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (scene.takes.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Filmed",
                                tint = StudioTertiary,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                        Text(
                            text = if (scene.shotNumber != null && scene.totalShotsInScene != null) {
                                "SHOT ${scene.shotNumber}/${scene.totalShotsInScene}"
                            } else {
                                "#${index + 1}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (scene.shotNumber != null) {
                                StudioTertiary
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                        )
                    }
                }
                if (displayTitle != null || visibleTopic != null) {
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        if (displayTitle != null) {
                            Text(
                                text = displayTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (visibleTopic != null) {
                            Text(
                                text = visibleTopic,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }
                IconButton(onClick = onEdit, modifier = Modifier.size(40.dp)) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = "Edit shot",
                        modifier = Modifier.size(19.dp),
                    )
                }
                Box {
                    IconButton(
                        onClick = { showCardMenu = true },
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            Icons.Default.MoreVert,
                            contentDescription = "More shot options",
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    DropdownMenu(
                        expanded = showCardMenu,
                        onDismissRequest = { showCardMenu = false },
                    ) {
                        if (canMoveUp) {
                            DropdownMenuItem(
                                text = { Text("Move Up") },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.ArrowUpward,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                onClick = {
                                    showCardMenu = false
                                    onMoveUp()
                                },
                            )
                        }
                        if (canMoveDown) {
                            DropdownMenuItem(
                                text = { Text("Move Down") },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.ArrowDownward,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                onClick = {
                                    showCardMenu = false
                                    onMoveDown()
                                },
                            )
                        }
                        if (canMergeWithPrevious && onMergeWithPrevious != null) {
                            DropdownMenuItem(
                                text = { Text("Merge with Previous") },
                                leadingIcon = {
                                    Icon(
                                        Icons.AutoMirrored.Filled.MergeType,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                onClick = {
                                    showCardMenu = false
                                    onMergeWithPrevious()
                                },
                            )
                        }
                        if (onMoveToProject != null) {
                            DropdownMenuItem(
                                text = { Text("Move to Project") },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.Folder,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                onClick = {
                                    showCardMenu = false
                                    onMoveToProject()
                                },
                            )
                        }
                        if (onArchive != null) {
                            DropdownMenuItem(
                                text = { Text("Archive") },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.Inventory2,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                onClick = {
                                    showCardMenu = false
                                    onArchive()
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            onClick = {
                                showCardMenu = false
                                onDelete()
                            },
                        )
                    }
                }
            }

            if (scene.wordCount > 0 || scene.hasAutomatedZoom) {
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (scene.wordCount > 0) {
                        val secRounded = estimatedSec.roundToInt().coerceAtLeast(1)
                        DirectionBadge(
                            label = "~${secRounded}s • ${scene.wordCount} words",
                            accentColor = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (scene.hasAutomatedZoom) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = StudioTertiary.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, StudioTertiary.copy(alpha = 0.45f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ZoomIn,
                                    contentDescription = null,
                                    tint = StudioTertiary,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = "Auto-Zoom",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StudioTertiary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }

            if (scene.startDirections.isNotEmpty() || scene.endDirections.isNotEmpty() || scene.cueMarkers.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    scene.startDirections.forEach { dir ->
                        DirectionBadge(
                            label = "START: $dir",
                            accentColor = DirectionStartAmber,
                            maxLines = if (scriptExpanded) 4 else 1,
                        )
                    }
                    scene.cueMarkers.forEach { cue ->
                        DirectionBadge(
                            label = "CUE: ${cue.text}",
                            accentColor = DirectionCueViolet,
                            maxLines = if (scriptExpanded) 4 else 1,
                        )
                    }
                    scene.endDirections.forEach { dir ->
                        DirectionBadge(
                            label = "END: $dir",
                            accentColor = DirectionEndCyan,
                            maxLines = if (scriptExpanded) 4 else 1,
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            var isScriptOverflowing by remember(scene.id, scene.spokenScript) { mutableStateOf(false) }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { scriptExpanded = !scriptExpanded },
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = scene.spokenScript.ifBlank { "(No spoken script text)" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = if (scriptExpanded) Int.MAX_VALUE else 4,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { result ->
                        if (!scriptExpanded) {
                            isScriptOverflowing = result.hasVisualOverflow
                        }
                    },
                )
                if (isScriptOverflowing || scriptExpanded) {
                    Text(
                        text = if (scriptExpanded) "Show less" else "Tap to read full shot",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            val filmLabel = if (scene.takes.isEmpty()) "Film" else "Retake"
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (scene.takes.isNotEmpty()) {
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
                            text = "${scene.takes.size} ${if (scene.takes.size == 1) "Take" else "Takes"}",
                        )
                    }
                }
                if (quietFilmButton) {
                    OutlinedButton(
                        onClick = onFilm,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Videocam,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(filmLabel)
                    }
                } else {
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
                        Text(filmLabel)
                    }
                }
            }
            if (onAssemble != null || onWatchAssembled != null) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onAssemble != null) {
                        OutlinedButton(
                            onClick = onAssemble,
                            enabled = !isAssembling,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Default.MovieCreation,
                                contentDescription = null,
                                tint = StudioTertiary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (onWatchAssembled != null) "Re-assemble" else "Polish & Assemble",
                                maxLines = 1,
                            )
                        }
                    }
                    if (onWatchAssembled != null) {
                        FilledTonalButton(
                            onClick = onWatchAssembled,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Watch", maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DirectionBadge(
    label: String,
    accentColor: Color,
    maxLines: Int = 1,
) {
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
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun EmptyScenesState(
    modifier: Modifier = Modifier,
    projectName: String = VideoProject.DEFAULT_PROJECT_NAME,
    hasProAccess: Boolean = false,
    hasDriveProAccess: Boolean = false,
    onImportZip: () -> Unit,
    onImportFromDrive: () -> Unit = {},
    onNewScene: () -> Unit,
    onOpenAiStudio: () -> Unit = {},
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
                text = if (projectName == VideoProject.DEFAULT_PROJECT_NAME) {
                    "Ready to roll"
                } else {
                    "No scenes in $projectName yet"
                },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Generate multi-shot script cards with AI, sync from Google Drive, import a .zip of scripts, write one manually, or load samples.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onOpenAiStudio,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = if (hasProAccess) Icons.Default.AutoAwesome else Icons.Default.Lock,
                    contentDescription = null,
                )
                Spacer(Modifier.width(8.dp))
                Text(if (hasProAccess) "Generate Script with AI" else "Generate Script with AI · Pro")
            }
            FilledTonalButton(
                onClick = onImportFromDrive,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = if (hasDriveProAccess) Icons.Default.CloudDownload else Icons.Default.Lock,
                    contentDescription = null,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (hasDriveProAccess) {
                        "Import from Google Drive"
                    } else {
                        "Import from Google Drive · Pro"
                    },
                )
            }
            FilledTonalButton(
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateSceneBottomSheet(
    hasProAccess: Boolean = false,
    hasDriveProAccess: Boolean = false,
    driveFolderName: String = TeleprompterSettings.DEFAULT_DRIVE_FOLDER_NAME,
    onDismiss: () -> Unit,
    onCreateWithAi: () -> Unit,
    onWriteManually: () -> Unit,
    onImportSingleFile: () -> Unit,
    onImportZip: () -> Unit,
    onImportFromDrive: () -> Unit = {},
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "New Scene",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Choose how you want to create your next scene",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(2.dp))

            CreateSceneOptionRow(
                icon = if (hasProAccess) Icons.Default.AutoAwesome else Icons.Default.Lock,
                iconTint = MaterialTheme.colorScheme.primary,
                title = if (hasProAccess) "Create with AI" else "Create with AI · Pro",
                subtitle = if (hasProAccess) {
                    "Turn a topic or bullets into shot cards or 3 hooks"
                } else {
                    "Unlock AI Script Studio and custom Script Voices with VideoCrew Pro"
                },
                highlighted = true,
                onClick = onCreateWithAi,
            )
            CreateSceneOptionRow(
                icon = if (hasDriveProAccess) Icons.Default.CloudDownload else Icons.Default.Lock,
                iconTint = MaterialTheme.colorScheme.primary,
                title = if (hasDriveProAccess) {
                    "Import from Google Drive"
                } else {
                    "Import from Google Drive · Pro"
                },
                subtitle = if (hasDriveProAccess) {
                    "Scan \"$driveFolderName\" folder & subfolders (.md, .txt, Docs, .zip)"
                } else {
                    "Sync scripts directly from your Google Drive \"$driveFolderName\" folder with Pro"
                },
                onClick = onImportFromDrive,
            )
            CreateSceneOptionRow(
                icon = Icons.Default.Edit,
                iconTint = MaterialTheme.colorScheme.secondary,
                title = "Write or Paste Script",
                subtitle = "Open a blank scene editor (with Visual Pills & direction tags)",
                onClick = onWriteManually,
            )
            CreateSceneOptionRow(
                icon = Icons.Default.Description,
                iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                title = "Import Script (.md / .txt)",
                subtitle = "Load a single plain text or Markdown script file",
                onClick = onImportSingleFile,
            )
            CreateSceneOptionRow(
                icon = Icons.Default.FolderZip,
                iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                title = "Import Scripts ZIP",
                subtitle = "Batch-import a .zip pack of scene scripts",
                onClick = onImportZip,
            )
        }
    }
}

@Composable
private fun CreateSceneOptionRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    highlighted: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (highlighted) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (highlighted) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
            },
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = iconTint.copy(alpha = 0.14f),
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

internal val PreviewSampleVpml = """
    <scene title="3 Lighting Tips for Solo Creators" topic="YouTube Shorts • Creator Lighting">
      <shot id="shot_1" title="Hook — Window Key Light" camera="rear" zoom="1.0x">
        <dir when="start" tone="warm">Smile &amp; lean slightly into lens</dir>
        Stop buying expensive studio lights before you try one simple window trick.
        <punch-in to="1.25x" />
        Step forty-five degrees to a bright window and watch your skin tones come alive.
        <hold sec="0.4" end="true" />
      </shot>
      <shot id="shot_2" title="Lock Phone Exposure" camera="rear" zoom="1.0x">
        <dir when="start" tone="confident">Point toward phone lens</dir>
        Next, tap and hold your face to lock exposure so your brightness never flickers mid-sentence.
        <look-off dir="left" />
        <dir when="end">Brief nod &amp; pause</dir>
      </shot>
      <shot id="shot_3" title="5-Second Cut Pacing" camera="rear" zoom="1.15x">
        <dir when="start" tone="energetic">Crisp delivery</dir>
        Finally, keep every cut under five seconds so viewers stay locked in until your call to action.
        <hold sec="0.5" end="true" />
      </shot>
    </scene>
""".trimIndent()

private fun previewSampleMultiShotScenes(): List<Scene> {
    val sampleTake1 = com.uppergrades.videoprodpro.data.Take(
        id = "t1",
        sceneId = "shot_1",
        takeNumber = 1,
        displayName = "LightingTips_Shot1_Take1.mp4",
        filePath = "",
        durationMs = 11_400L,
        fileSizeBytes = 14_200_000L,
        createdAtEpochMs = 1_733_000_000_000L,
        isFavorite = true,
    )
    val sampleTake2 = sampleTake1.copy(
        id = "t2",
        sceneId = "shot_2",
        takeNumber = 1,
        displayName = "LightingTips_Shot2_Take1.mp4",
        durationMs = 9_800L,
    )
    return listOf(
        Scene(
            id = "shot_1",
            title = "Hook — Window Key Light",
            rawScript = PreviewSampleVpml,
            spokenScript = "Stop buying expensive studio lights before you try one simple window trick. Step forty-five degrees to a bright window and watch your skin tones come alive.",
            topic = "YouTube Shorts • Creator Lighting",
            initialZoomRatio = 1.0f,
            startDirections = listOf("Smile & lean slightly into lens"),
            endDirections = listOf("Hold 0.4s for clean cut"),
            takes = listOf(sampleTake1),
            parentSceneTitle = "3 Lighting Tips for Solo Creators",
            shotId = "shot_1",
            shotNumber = 1,
            totalShotsInScene = 3,
        ),
        Scene(
            id = "shot_2",
            title = "Lock Phone Exposure",
            rawScript = "",
            spokenScript = "Next, tap and hold your face to lock exposure so your brightness never flickers mid-sentence.",
            topic = "YouTube Shorts • Creator Lighting",
            startDirections = listOf("Point toward phone lens"),
            endDirections = listOf("Brief nod & pause"),
            takes = listOf(sampleTake2),
            parentSceneTitle = "3 Lighting Tips for Solo Creators",
            shotId = "shot_2",
            shotNumber = 2,
            totalShotsInScene = 3,
        ),
        Scene(
            id = "shot_3",
            title = "5-Second Cut Pacing",
            rawScript = "",
            spokenScript = "Finally, keep every cut under five seconds so viewers stay locked in until your call to action.",
            topic = "YouTube Shorts • Creator Lighting",
            initialZoomRatio = 1.15f,
            startDirections = listOf("Crisp delivery"),
            takes = emptyList(),
            parentSceneTitle = "3 Lighting Tips for Solo Creators",
            shotId = "shot_3",
            shotNumber = 3,
            totalShotsInScene = 3,
        ),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@androidx.compose.ui.tooling.preview.Preview(
    name = "Scenes Hub",
    device = "spec:width=412dp,height=915dp,dpi=420",
    showBackground = true,
)
@Composable
private fun ScenesHubPreview() {
    val shots = remember { previewSampleMultiShotScenes() }
    val multiShotEntry = remember(shots) {
        SceneListEntry.MultiShotScene(
            stableKey = "multi_1",
            title = "3 Lighting Tips for Solo Creators",
            topic = "YouTube Shorts • Creator Lighting",
            firstShotId = shots.first().id,
            shots = shots,
        )
    }
    val soloScene = remember {
        Scene(
            id = "solo_1",
            title = "Channel Trailer — Welcome",
            rawScript = "",
            spokenScript = "Hey creators! Every week on this channel I share practical camera, audio, and scripting workflows you can film solo with just your phone.",
            topic = "Channel Intro • 16:9",
            initialZoomRatio = 1.1f,
            startDirections = listOf("Warm smile into lens"),
            cueMarkers = listOf(com.uppergrades.videoprodpro.data.CueMarker("Punch-in 1.25x", 0.5f)),
            endDirections = listOf("Point down to Subscribe"),
            takes = listOf(
                com.uppergrades.videoprodpro.data.Take(
                    id = "st1",
                    sceneId = "solo_1",
                    takeNumber = 1,
                    displayName = "Trailer_Take1.mp4",
                    filePath = "",
                    durationMs = 14_200L,
                    fileSizeBytes = 18_500_000L,
                    createdAtEpochMs = 1_733_000_000_000L,
                ),
                com.uppergrades.videoprodpro.data.Take(
                    id = "st2",
                    sceneId = "solo_1",
                    takeNumber = 2,
                    displayName = "Trailer_Take2.mp4",
                    filePath = "",
                    durationMs = 13_800L,
                    fileSizeBytes = 17_900_000L,
                    createdAtEpochMs = 1_733_000_120_000L,
                    isFavorite = true,
                ),
            ),
        )
    }
    com.uppergrades.videoprodpro.ui.theme.ProdProTheme {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Image(
                                painter = painterResource(R.drawable.ic_prodpro_mark),
                                contentDescription = "VideoCrew",
                                modifier = Modifier.size(28.dp),
                            )
                            Column {
                                Text("VideoCrew", fontWeight = FontWeight.Bold)
                                Text(
                                    text = "2 scenes",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
                    actions = {
                        FilledTonalIconButton(
                            onClick = {},
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "New scene")
                        }
                        IconButton(onClick = {}) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings")
                        }
                        IconButton(onClick = {}) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More")
                        }
                    },
                )
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MultiShotSceneCard(
                    entry = multiShotEntry,
                    settings = TeleprompterSettings(),
                    isAssembling = false,
                    onOpenShots = {},
                    onAssemble = {},
                    onDelete = {},
                )
                SceneCard(
                    scene = soloScene,
                    settings = TeleprompterSettings(),
                    index = 1,
                    totalCount = 2,
                    canMoveUp = true,
                    canMoveDown = false,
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

@androidx.compose.ui.tooling.preview.Preview(
    name = "Create Scene Sheet",
    device = "spec:width=412dp,height=520dp,dpi=420",
    showBackground = true,
)
@Composable
private fun CreateSceneSheetPreview() {
    com.uppergrades.videoprodpro.ui.theme.ProdProTheme {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .size(width = 36.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "New Scene",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Choose how you want to create your next scene",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(2.dp))
                CreateSceneOptionRow(
                    icon = Icons.Default.AutoAwesome,
                    iconTint = MaterialTheme.colorScheme.primary,
                    title = "Create with AI",
                    subtitle = "Turn a topic or bullets into shot cards or 3 hooks",
                    highlighted = true,
                    onClick = {},
                )
                CreateSceneOptionRow(
                    icon = Icons.Default.Edit,
                    iconTint = MaterialTheme.colorScheme.secondary,
                    title = "Write or Paste Script",
                    subtitle = "Open a blank scene editor (with AI Enhance & Visual Pills)",
                    onClick = {},
                )
                CreateSceneOptionRow(
                    icon = Icons.Default.Description,
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                    title = "Import Script (.md / .txt)",
                    subtitle = "Load a single plain text or Markdown script file",
                    onClick = {},
                )
                CreateSceneOptionRow(
                    icon = Icons.Default.FolderZip,
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                    title = "Import Scripts ZIP",
                    subtitle = "Batch-import a .zip pack of scene scripts",
                    onClick = {},
                )
            }
        }
    }
}

/** Archived scenes: restore them to the list, or delete them for good. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArchivedScenesSheet(
    entries: List<SceneListEntry>,
    onDismiss: () -> Unit,
    onRestore: (title: String, sceneIds: List<String>) -> Unit,
    onDelete: (title: String, sceneIds: List<String>) -> Unit,
) {
    var pendingDelete by remember { mutableStateOf<Pair<String, List<String>>?>(null) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Archived scenes",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Hidden from your list. Takes and finished videos are kept until you delete.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LazyColumn(
                modifier = Modifier.heightIn(max = 520.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(entries, key = { it.stableKey }) { entry ->
                    val (title, ids, detail, archivedAt) = when (entry) {
                        is SceneListEntry.MultiShotScene -> ArchivedRow(
                            entry.title,
                            entry.shots.map { it.id },
                            "${entry.shots.size} shots · ${entry.totalTakes} take(s)",
                            entry.shots.mapNotNull { it.archivedAtEpochMs }.maxOrNull(),
                        )
                        is SceneListEntry.SingleScene -> ArchivedRow(
                            entry.scene.title,
                            listOf(entry.scene.id),
                            "${entry.scene.takes.size} take(s)",
                            entry.scene.archivedAtEpochMs,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val dateText = archivedAt?.let {
                                    " · archived " + java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM)
                                        .format(java.util.Date(it))
                                }.orEmpty()
                                Text(
                                    text = detail + dateText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = { onRestore(title, ids) }) { Text("Restore") }
                            IconButton(onClick = { pendingDelete = title to ids }) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Delete $title",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    pendingDelete?.let { (title, ids) ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete for good?") },
            text = {
                Text(
                    "Delete \"$title\" and its takes? This can't be undone. " +
                        "Videos already exported to Photos stay in your Photos library.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(title, ids)
                    pendingDelete = null
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancel") } },
        )
    }
}

private data class ArchivedRow(
    val title: String,
    val ids: List<String>,
    val detail: String,
    val archivedAt: Long?,
)
