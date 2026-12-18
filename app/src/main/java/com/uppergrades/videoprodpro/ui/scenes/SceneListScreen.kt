package com.uppergrades.videoprodpro.ui.scenes

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.net.Uri
import android.view.WindowManager
import androidx.core.content.ContextCompat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.automirrored.filled.MergeType
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Title
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.uppergrades.videoprodpro.BuildConfig
import com.uppergrades.videoprodpro.R
import com.uppergrades.videoprodpro.analytics.PaywallSource
import com.uppergrades.videoprodpro.billing.BillingUiState
import com.uppergrades.videoprodpro.billing.PlanOffer
import com.uppergrades.videoprodpro.billing.ProTrialPolicy
import com.uppergrades.videoprodpro.billing.TrialTimeSavedEstimator
import com.uppergrades.videoprodpro.camera.AssembledVideoResult
import com.uppergrades.videoprodpro.data.BuiltInScriptVoices
import com.uppergrades.videoprodpro.data.IntroClip
import com.uppergrades.videoprodpro.data.MusicTrack
import com.uppergrades.videoprodpro.data.OutroClip
import com.uppergrades.videoprodpro.data.Scene
import com.uppergrades.videoprodpro.data.ScriptVoice
import com.uppergrades.videoprodpro.data.TeleprompterSettings
import com.uppergrades.videoprodpro.data.VideoProject
import com.uppergrades.videoprodpro.domain.AiEngineUsed
import com.uppergrades.videoprodpro.domain.AiScriptAction
import com.uppergrades.videoprodpro.domain.AiTone
import com.uppergrades.videoprodpro.domain.CutTightness
import com.uppergrades.videoprodpro.domain.HookTitleConfig
import com.uppergrades.videoprodpro.domain.HookTitleEntranceTransition
import com.uppergrades.videoprodpro.domain.HookTitleExitTransition
import com.uppergrades.videoprodpro.domain.HookTitlePosition
import com.uppergrades.videoprodpro.domain.HookTitleStyle
import com.uppergrades.videoprodpro.domain.HookVariation
import com.uppergrades.videoprodpro.domain.SceneListEntry
import com.uppergrades.videoprodpro.domain.ScriptReaderFormatter
import com.uppergrades.videoprodpro.domain.ShotColorCorrection
import com.uppergrades.videoprodpro.domain.ShotSplitMergeHelper
import com.uppergrades.videoprodpro.domain.SkinToneColorLut
import com.uppergrades.videoprodpro.domain.TransitionVarietyChecker
import com.uppergrades.videoprodpro.domain.VideoColorGrade
import com.uppergrades.videoprodpro.ui.billing.StudioPaywallSheet
import com.uppergrades.videoprodpro.ui.takes.formatDuration
import com.uppergrades.videoprodpro.ui.theme.DirectionCueViolet
import com.uppergrades.videoprodpro.ui.theme.DirectionEndCyan
import com.uppergrades.videoprodpro.ui.theme.DirectionStartAmber
import com.uppergrades.videoprodpro.ui.theme.StudioTertiary
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SceneListScreen(
    viewModel: ScenesViewModel,
    onFilmScene: (String) -> Unit,
    onOpenSceneTakes: (String) -> Unit,
    onOpenMultiShotScene: (String) -> Unit = {},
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
    val aiStudioState by viewModel.aiStudioState.collectAsStateWithLifecycle()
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
        ScriptReaderFormatter.buildTopLevelEntries(activeProjectScenes)
    }
    val snackbarHostState = remember { SnackbarHostState() }

    var editingSceneId by remember { mutableStateOf<String?>(null) }
    var editorStatusBanner by remember { mutableStateOf<String?>(null) }
    val editingScene = remember(scenes, editingSceneId) {
        editingSceneId?.let { id -> scenes.firstOrNull { it.id == id } }
    }
    var showCreateSheet by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showAiStudio by remember { mutableStateOf(false) }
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
        topBar = {
            TopAppBar(
                title = {
                    val accentColor = parseProjectAccentColor(
                        activeProject.accentColorHex,
                        MaterialTheme.colorScheme.primary,
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showProjectsSheet = true }
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_prodpro_mark),
                            contentDescription = "VideoCrew",
                            modifier = Modifier.size(28.dp),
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
                            showAiStudio = true
                        } else {
                            viewModel.openScriptingPaywall()
                        }
                    },
                    onLoadSamples = { viewModel.loadSampleScenes() },
                    onShowGuide = { showMarkupHelp = true },
                )
            } else {
                val canMoveBetweenProjects = hasProjectsProAccess && projects.size > 1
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
                    showAiStudio = true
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

    if (showAiStudio) {
        AiScriptStudioDialog(
            studioState = aiStudioState,
            settings = settings,
            billingState = billingState,
            voices = scriptVoices,
            onSelectVoice = viewModel::selectStudioVoice,
            onRewriteInVoice = viewModel::rewriteSceneInVoice,
            onGenerateScript = { topic, bullets, durationSec, voiceId ->
                viewModel.generateVpmlFromIdea(topic, bullets, durationSec, voiceId)
            },
            onGenerateHooks = { topic, notes, voiceId ->
                viewModel.generateHooksInStudio(topic, notes, voiceId)
            },
            onGenerateHooksForActiveScript = viewModel::generateHooksForActiveScript,
            onApplyHookToShotOne = viewModel::applyHookToActiveScriptShotOne,
            onDismissRun3SoftBanner = viewModel::dismissRun3SoftBanner,
            onSwitchToAutoCloud = { onDone ->
                viewModel.switchToAutoCloudEngine(onDone)
            },
            onOpenUpgradePaywall = { source -> viewModel.openUpgradePaywall(source) },
            onDismissUpgradePaywall = viewModel::dismissUpgradePaywall,
            onPurchaseOffer = { activity, offer ->
                viewModel.launchStudioPurchase(activity, offer)
            },
            onRestorePurchases = viewModel::restoreStudioPurchases,
            onOpenSettingsForApiKey = {
                viewModel.dismissUpgradePaywall()
                showAiStudio = false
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
                if (aiStudioState.isEditingSavedScene) {
                    viewModel.saveEditedExistingScene(title, vpml)
                } else {
                    val committedVoiceId = aiStudioState.originalSceneVoiceId ?: aiStudioState.selectedVoiceId
                    val committedVoiceName = scriptVoices.firstOrNull { it.id == committedVoiceId }?.name
                        ?: aiStudioState.selectedVoiceName
                    viewModel.createScene(
                        title = title,
                        rawScript = vpml,
                        voiceId = committedVoiceId,
                        voiceName = committedVoiceName,
                    )
                    viewModel.clearAiStudioState()
                }
                showAiStudio = false
            },
            onDismiss = {
                viewModel.clearAiStudioState()
                showAiStudio = false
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

    SceneAssemblyDialogs(
        assemblyUiState = assemblyUiState,
        viewModel = viewModel,
    )
}

@Composable
internal fun SceneAssemblyDialogs(
    assemblyUiState: SceneAssemblyUiState,
    viewModel: ScenesViewModel,
) {
    val context = LocalContext.current
    val billingState by viewModel.billingState.collectAsStateWithLifecycle()
    val hasStudioPolishPro by viewModel.hasStudioPolishPro.collectAsStateWithLifecycle()
    val intros by viewModel.intros.collectAsStateWithLifecycle()
    val outros by viewModel.outros.collectAsStateWithLifecycle()
    val musicTracks by viewModel.musicTracks.collectAsStateWithLifecycle()
    var assemblyPaywallSource by remember { mutableStateOf<PaywallSource?>(null) }
    var pendingStripProForExport by remember { mutableStateOf<Boolean?>(null) }
    var hasPromptedNotificationPermission by remember { mutableStateOf(false) }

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
        if (hasStudioPolishPro && assemblyPaywallSource != null) {
            assemblyPaywallSource = null
            viewModel.dismissProPolishExportPrompt()
        }
    }

    when (val state = assemblyUiState) {
        is SceneAssemblyUiState.Configuring -> {
            AssembleOptionsDialog(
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
                onUpdateHookTitlePosition = { viewModel.updateHookTitlePosition(it) },
                onUpdateHookTitleDuration = { viewModel.updateHookTitleDuration(it) },
                onUpdateHookTitleFontSizeScale = { viewModel.updateHookTitleFontSizeScale(it) },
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
                    assemblyPaywallSource = PaywallSource.ASSEMBLY_EXPORT
                },
            )
        }
        is SceneAssemblyUiState.InProgress -> {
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
                onDismissRequest = {},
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
                            text = "Safe to lock your phone or switch apps — VideoCrew keeps assembling in the background and notifies you when ready.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                        )
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { viewModel.cancelAssembly() }) {
                        Text("Cancel")
                    }
                },
            )
        }
        is SceneAssemblyUiState.Completed -> {
            AssembledVideoDialog(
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
                onShareSrt = state.result.srtFilePath?.let { srtPath ->
                    {
                        viewModel.takeStorageManager.createShareIntentForFile(
                            file = File(srtPath),
                            displayName = state.result.srtDisplayName ?: "subtitles.srt",
                            mimeType = "application/x-subrip",
                        )?.let { intent ->
                            context.startActivity(intent)
                        }
                    }
                },
                onDeleteVideo = if (state.sceneIds.isNotEmpty()) {
                    { viewModel.deleteAssembledVideo(state.sceneIds) }
                } else {
                    null
                },
                onOpenProPaywall = {
                    viewModel.logAssemblyPaywallShown(PaywallSource.EXPORT_MILESTONE)
                    assemblyPaywallSource = PaywallSource.EXPORT_MILESTONE
                },
                onDismissMilestoneNudge = { viewModel.dismissExportMilestoneNudge() },
            )
        }
        SceneAssemblyUiState.Idle -> Unit
    }

    assemblyPaywallSource?.let { activeSource ->
        val (headline, subtitle) = when (activeSource) {
            PaywallSource.ASSEMBLY_EXPORT -> {
                "Export with Studio Polish" to
                    "Start your 7-day free trial of VideoCrew Pro to export with 3D opening hook titles, burned-in captions, color match, skin tone, audio polish, music, and branded intros & outros."
            }
            PaywallSource.EXPORT_MILESTONE -> {
                "Upgrade Your Studio Workflow" to
                    "Save even more time on every video with burned-in captions, Studio color & audio polish, Projects, and Google Drive sync."
            }
            else -> {
                "Get VideoCrew Pro" to
                    "Unlock Studio Polish exports, AI directed scripts, Projects, and Google Drive sync — with a 7-day free trial."
            }
        }
        StudioPaywallSheet(
            billingState = billingState,
            headline = headline,
            subtitle = subtitle,
            onPurchaseOffer = { activity, offer ->
                viewModel.launchStudioPurchase(activity, offer, source = activeSource)
            },
            onRestorePurchases = viewModel::restoreStudioPurchases,
            onUseOwnApiKey = null,
            onDismiss = { assemblyPaywallSource = null },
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
private fun AssembleOptionsDialog(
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
    onUpdateHookTitlePosition: (HookTitlePosition) -> Unit,
    onUpdateHookTitleDuration: (Long) -> Unit,
    onUpdateHookTitleFontSizeScale: (Float) -> Unit,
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

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Assemble Scene Video",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = state.sceneTitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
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
                        burnCaptions = state.burnCaptions,
                        captionSpokenScript = previewShot?.spokenScript,
                    )
                }

                // Compact 4-tab Studio Tool Strip right below the live video preview
                var activeStudioTab by remember { mutableStateOf(AssemblyStudioTab.HOOK) }
                val controlsScrollState = rememberScrollState()
                LaunchedEffect(activeStudioTab) {
                    controlsScrollState.scrollTo(0)
                }
                val hookTabActive = state.hookTitle.isActive || state.burnCaptions
                val trimTabActive = state.autoCropSilence || state.shots.any { it.hasCustomTrim }
                val audioTabActive = state.selectedMusicId != null || state.windFilterEnabled || state.matchAudioLoudness
                val lookTabActive = state.skinRednessReduction > 0.01f ||
                    abs(state.warmth) > 0.01f ||
                    state.selectedIntroId != null ||
                    state.selectedOutroId != null ||
                    (state.matchColorAcrossShots && state.shots.size >= 2)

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
                        // Opening Hook Title Card (Pro Studio Polish)
                        HookTitleControlsCard(
                        config = state.hookTitle,
                        hasStudioPolishPro = hasStudioPolishPro,
                        hasWalkInLeadIn = state.shots.firstOrNull { it.included }?.walkInLeadInMs?.let { it > 0L } == true,
                        onToggleEnabled = onToggleHookTitle,
                        onUpdateText = onUpdateHookTitleText,
                        onUpdateColor = onUpdateHookTitleColor,
                        onUpdateStyle = onUpdateHookTitleStyle,
                        onUpdatePosition = onUpdateHookTitlePosition,
                        onUpdateDuration = onUpdateHookTitleDuration,
                        onUpdateFontSizeScale = onUpdateHookTitleFontSizeScale,
                        onToggleBehindPerson = onToggleHookTitleBehindPerson,
                        onToggleCastSubjectShadow = onToggleHookTitleCastSubjectShadow,
                        onToggleMatchRoomLighting = onToggleHookTitleMatchRoomLighting,
                        onUpdateEntranceTransition = onUpdateHookTitleEntranceTransition,
                        onPreviewEntranceTransition = { entrancePreviewReplayToken += 1 },
                        onUpdateExitTransition = onUpdateHookTitleExitTransition,
                        onPreviewExitTransition = { exitPreviewReplayToken += 1 },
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

                // Bottom sticky action bar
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

@Composable
private fun MultiShotSceneCard(
    entry: SceneListEntry.MultiShotScene,
    settings: TeleprompterSettings,
    isAssembling: Boolean,
    onOpenShots: () -> Unit,
    onAssemble: () -> Unit,
    onWatchAssembled: (() -> Unit)? = null,
    onMoveToProject: (() -> Unit)? = null,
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
                    IconButton(onClick = onMoveToProject, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Default.Folder,
                            contentDescription = "Move to project",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete multi-shot scene",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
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
                IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = "Edit shot",
                        modifier = Modifier.size(18.dp),
                    )
                }
                Box {
                    IconButton(
                        onClick = { showCardMenu = true },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            Icons.Default.MoreVert,
                            contentDescription = "More shot options",
                            modifier = Modifier.size(18.dp),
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
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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

@Composable
fun SceneEditorDialog(
    initialTitle: String,
    initialScript: String,
    dialogTitle: String,
    editorSessionKey: Any = Unit,
    shotStatusBanner: String? = null,
    isAiBusy: Boolean = false,
    settings: TeleprompterSettings = TeleprompterSettings(),
    hasProAccess: Boolean = false,
    activeVoiceName: String? = null,
    canMergeWithPrevious: Boolean = false,
    previousShotLabel: String? = null,
    currentShotTakeCount: Int = 0,
    onRequestProUpgrade: () -> Unit = {},
    onAiEnhance: (
        (
            action: AiScriptAction,
            title: String,
            currentScript: String,
            onScriptReady: (String) -> Unit,
            onHooksReady: (List<HookVariation>) -> Unit,
        ) -> Unit
    )? = null,
    onAiCustomEdit: (
        (
            instruction: String,
            title: String,
            currentScript: String,
            onScriptReady: (String) -> Unit,
        ) -> Unit
    )? = null,
    onSplitShot: ((title: String, rawScript: String, caretIndex: Int) -> Unit)? = null,
    onMergeWithPrevious: ((currentRawScript: String) -> Unit)? = null,
    onDismiss: () -> Unit,
    onSave: (title: String, rawScript: String) -> Unit,
) {
    var title by remember(editorSessionKey, initialTitle) { mutableStateOf(initialTitle) }
    var scriptField by remember(editorSessionKey, initialScript) {
        mutableStateOf(TextFieldValue(text = initialScript, selection = TextRange(0)))
    }
    var previousScriptBeforeAiEdit by remember(editorSessionKey) { mutableStateOf<String?>(null) }
    var customAiInstruction by remember(editorSessionKey) { mutableStateOf("") }
    var suggestedHooks by remember(editorSessionKey) { mutableStateOf<List<HookVariation>>(emptyList()) }
    var showVisualPreview by remember(editorSessionKey) { mutableStateOf(false) }
    var showConfirmMergeTakes by remember(editorSessionKey) { mutableStateOf(false) }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    fun setScriptText(updated: String) {
        scriptField = TextFieldValue(
            text = updated,
            selection = TextRange(updated.length),
        )
    }

    fun insertAtCaret(snippet: String) {
        val current = scriptField.text
        val start = scriptField.selection.min.coerceIn(0, current.length)
        val end = scriptField.selection.max.coerceIn(0, current.length)
        val updated = current.substring(0, start) + snippet + current.substring(end)
        val nextCursor = (start + snippet.length).coerceIn(0, updated.length)
        scriptField = TextFieldValue(
            text = updated,
            selection = TextRange(nextCursor),
        )
    }

    val script = scriptField.text
    val caretIndex = scriptField.selection.start.coerceIn(0, script.length)
    val canSplitHere = remember(script, caretIndex) {
        ShotSplitMergeHelper.canSplitAtCaret(script, caretIndex)
    }

    fun submitCustomAiEdit() {
        val trimmed = customAiInstruction.trim()
        if (trimmed.isBlank() || isAiBusy || onAiCustomEdit == null) return
        if (!hasProAccess) {
            onRequestProUpgrade()
            return
        }
        keyboardController?.hide()
        focusManager.clearFocus()
        suggestedHooks = emptyList()
        val snapshotBefore = script
        onAiCustomEdit(trimmed, title, script) { updated ->
            previousScriptBeforeAiEdit = snapshotBefore
            setScriptText(updated)
            customAiInstruction = ""
        }
    }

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
                if (!shotStatusBanner.isNullOrBlank()) {
                    Surface(
                        color = StudioTertiary.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, StudioTertiary.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = shotStatusBanner,
                            style = MaterialTheme.typography.labelMedium,
                            color = StudioTertiary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Scene Title (used for saved video name)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (onAiEnhance != null || onAiCustomEdit != null) {
                    if (!hasProAccess) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onRequestProUpgrade() },
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "AI Auto-Direct & Edit · Pro",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = "Split shots manually below for free, or upgrade to VideoCrew Pro to auto-split into directed shots, polish, and edit with AI.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    } else {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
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
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = if (isAiBusy) "AI editing…" else "AI Edit & Enhance",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        if (isAiBusy) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(14.dp),
                                                strokeWidth = 2.dp,
                                            )
                                        }
                                    }
                                    if (previousScriptBeforeAiEdit != null) {
                                        TextButton(
                                            onClick = {
                                                setScriptText(previousScriptBeforeAiEdit ?: script)
                                                previousScriptBeforeAiEdit = null
                                            },
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Undo,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Spacer(Modifier.width(3.dp))
                                            Text("Undo AI", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                                if (!activeVoiceName.isNullOrBlank()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.RecordVoiceOver,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(13.dp),
                                        )
                                        Text(
                                            text = "Scene voice: $activeVoiceName",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                if (onAiEnhance != null) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        listOf(
                                            AiScriptAction.AUTO_DIRECT_SHOTS to "Auto-Direct Shots",
                                            AiScriptAction.GENERATE_HOOKS to "3 Hooks",
                                            AiScriptAction.TIGHTEN_TO_DURATION to "Tighten",
                                            AiScriptAction.POLISH_DELIVERY to "Polish Flow",
                                        ).forEach { (action, chipLabel) ->
                                            AssistChip(
                                                enabled = !isAiBusy,
                                                onClick = {
                                                    keyboardController?.hide()
                                                    focusManager.clearFocus()
                                                    suggestedHooks = emptyList()
                                                    val snapshotBefore = script
                                                    onAiEnhance(
                                                        action,
                                                        title,
                                                        script,
                                                        { updated ->
                                                            previousScriptBeforeAiEdit = snapshotBefore
                                                            setScriptText(updated)
                                                            if (action == AiScriptAction.AUTO_DIRECT_SHOTS) {
                                                                showVisualPreview = true
                                                            }
                                                        },
                                                        { hooks -> suggestedHooks = hooks },
                                                    )
                                                },
                                                label = { Text(chipLabel) },
                                            )
                                        }
                                    }
                                }
                                if (onAiCustomEdit != null) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        OutlinedTextField(
                                            value = customAiInstruction,
                                            onValueChange = { customAiInstruction = it },
                                            placeholder = { Text("Ask AI to edit (e.g. punchier hook…)") },
                                            singleLine = true,
                                            enabled = !isAiBusy,
                                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                            keyboardActions = KeyboardActions(onSend = { submitCustomAiEdit() }),
                                            textStyle = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.weight(1f),
                                        )
                                        FilledTonalIconButton(
                                            onClick = { submitCustomAiEdit() },
                                            enabled = !isAiBusy && customAiInstruction.isNotBlank() && script.isNotBlank(),
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Send,
                                                contentDescription = "Apply AI edit",
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                                if (suggestedHooks.isNotEmpty()) {
                                    Text(
                                        text = "Tap a hook to insert at the start:",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    suggestedHooks.forEach { hook ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(
                                                1.dp,
                                                MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    setScriptText(
                                                        if (script.isBlank()) {
                                                            hook.text
                                                        } else {
                                                            "${hook.text}\n\n$script"
                                                        },
                                                    )
                                                    suggestedHooks = emptyList()
                                                },
                                        ) {
                                            Column(modifier = Modifier.padding(8.dp)) {
                                                Text(
                                                    text = hook.style,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                                Text(
                                                    text = hook.text,
                                                    style = MaterialTheme.typography.bodySmall,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Non-destructive Transition Variety check for multi-shot manual edits
                val editorVarietyReport = remember(script, settings.targetWordsPerMinute) {
                    if (script.contains("<shot", ignoreCase = true)) {
                        TransitionVarietyChecker.check(
                            vpml = script,
                            targetWpm = settings.targetWordsPerMinute,
                        )
                    } else {
                        null
                    }
                }
                if (editorVarietyReport != null && editorVarietyReport.counts.totalBoundaries > 0) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (editorVarietyReport.isPassing) {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        } else {
                            DirectionStartAmber.copy(alpha = 0.14f)
                        },
                        border = if (editorVarietyReport.isPassing) {
                            null
                        } else {
                            BorderStroke(1.dp, DirectionStartAmber.copy(alpha = 0.55f))
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = editorVarietyReport.counts.formatBadge(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium,
                            )
                            if (!editorVarietyReport.isPassing) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "${editorVarietyReport.violations.size} variety ${if (editorVarietyReport.violations.size == 1) "issue" else "issues"}: ${editorVarietyReport.violations.first().message}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(
                                        onClick = {
                                            setScriptText(
                                                TransitionVarietyChecker.rewrite(
                                                    vpml = script,
                                                    targetWpm = settings.targetWordsPerMinute,
                                                ).rewrittenVpml,
                                            )
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    ) {
                                        Text("Fix Variety", fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }

                // Edit vs Visual Preview toggle
                if (script.isNotBlank()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !showVisualPreview,
                            onClick = { showVisualPreview = false },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = { Text("Edit Markup") },
                        )
                        FilterChip(
                            selected = showVisualPreview,
                            onClick = {
                                keyboardController?.hide()
                                focusManager.clearFocus()
                                showVisualPreview = true
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Visibility,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = { Text("Visual Pills") },
                        )
                    }
                }

                if (showVisualPreview && script.isNotBlank()) {
                    VisualVpmlPreview(
                        rawVpml = script,
                        settings = settings,
                    )
                } else {
                    if (onSplitShot != null || (canMergeWithPrevious && onMergeWithPrevious != null)) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (onSplitShot != null) {
                                    FilledTonalButton(
                                        onClick = {
                                            keyboardController?.hide()
                                            onSplitShot(title, script, caretIndex)
                                        },
                                        enabled = !isAiBusy && canSplitHere,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ContentCut,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Split Shot", maxLines = 1)
                                    }
                                }
                                if (canMergeWithPrevious && onMergeWithPrevious != null) {
                                    OutlinedButton(
                                        onClick = {
                                            keyboardController?.hide()
                                            if (currentShotTakeCount > 0) {
                                                showConfirmMergeTakes = true
                                            } else {
                                                onMergeWithPrevious(script)
                                            }
                                        },
                                        enabled = !isAiBusy,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.MergeType,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Merge Shot", maxLines = 1)
                                    }
                                }
                            }
                            if (onSplitShot != null && !canSplitHere && script.isNotBlank()) {
                                Text(
                                    text = "Place cursor inside the script to split into a new shot",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    Text(
                        text = "Quick filming cues (tap to insert)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        AssistChip(
                            onClick = {
                                setScriptText("<dir when=\"start\" tone=\"confident\">Look into lens</dir>\n$script")
                            },
                            label = { Text("+ Stage Note") },
                        )
                        AssistChip(
                            onClick = {
                                insertAtCaret("\n<punch-in to=\"1.5x\" />\n")
                            },
                            label = { Text("+ Auto Zoom 1.5x") },
                        )
                        AssistChip(
                            onClick = {
                                insertAtCaret("\n<look-off dir=\"left\" />\n")
                            },
                            label = { Text("+ Look Left") },
                        )
                        AssistChip(
                            onClick = {
                                insertAtCaret("\n<hold sec=\"0.5\" end=\"true\" />")
                            },
                            label = { Text("+ End Pause 0.5s") },
                        )
                    }
                    OutlinedTextField(
                        value = scriptField,
                        onValueChange = { scriptField = it },
                        label = { Text("Spoken Script & Filming Cues") },
                        supportingText = {
                            Text("Words inside <tags> show as filming cues and aren't read aloud.")
                        },
                        placeholder = {
                            Text(
                                "Type what you'll say on camera...\nTap a cue above to add a stage note, auto-zoom, or pause.",
                            )
                        },
                        minLines = 7,
                        maxLines = 14,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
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

    if (showConfirmMergeTakes && onMergeWithPrevious != null) {
        val targetLabel = previousShotLabel ?: "the previous shot"
        AlertDialog(
            onDismissRequest = { showConfirmMergeTakes = false },
            title = { Text("Merge into $targetLabel?") },
            text = {
                Text(
                    "This shot has $currentShotTakeCount recorded ${if (currentShotTakeCount == 1) "take" else "takes"}. " +
                        "Merging it into $targetLabel will remove this shot's takes. " +
                        "Any videos already exported to Photos will remain safe.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirmMergeTakes = false
                        onMergeWithPrevious(script)
                    },
                ) {
                    Text("Merge Shot", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmMergeTakes = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
fun AiScriptStudioDialog(
    studioState: AiStudioUiState,
    settings: TeleprompterSettings,
    billingState: BillingUiState,
    voices: List<ScriptVoice> = BuiltInScriptVoices.all,
    onSelectVoice: (String) -> Unit = {},
    onRewriteInVoice: (String) -> Unit = {},
    onGenerateScript: (topic: String, bullets: String, durationSec: Int, voiceId: String) -> Unit,
    onGenerateHooks: (topic: String, notes: String, voiceId: String) -> Unit,
    onGenerateHooksForActiveScript: () -> Unit = {},
    onApplyHookToShotOne: (String) -> Unit = {},
    onDismissRun3SoftBanner: () -> Unit = {},
    onSwitchToAutoCloud: (onSwitched: () -> Unit) -> Unit,
    onOpenUpgradePaywall: (PaywallSource) -> Unit,
    onDismissUpgradePaywall: () -> Unit,
    onPurchaseOffer: (android.app.Activity, PlanOffer) -> Unit,
    onRestorePurchases: () -> Unit,
    onOpenSettingsForApiKey: () -> Unit,
    onDraftVpmlChange: (String) -> Unit,
    onUndoVarietyRewrite: () -> Unit,
    onFixVariety: () -> Unit,
    onSelectTargetShot: (String?) -> Unit = {},
    onReviseScript: (String) -> Unit = {},
    onUndoRevision: () -> Unit = {},
    onRedoRevision: () -> Unit = {},
    onCreateScene: (title: String, vpml: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val isSavedSceneEdit = studioState.isEditingSavedScene
    var studioModeHooks by remember { mutableStateOf(false) }
    var topic by remember(studioState.editingExistingSceneTitle) {
        mutableStateOf(studioState.editingExistingSceneTitle.orEmpty())
    }
    var notes by remember { mutableStateOf("") }
    var targetDurationSec by remember { mutableStateOf(45) }
    var showPromptForm by remember(isSavedSceneEdit) { mutableStateOf(!isSavedSceneEdit) }
    var showRawVpml by remember { mutableStateOf(false) }
    var editInstructionInput by remember { mutableStateOf("") }

    val availableVoices = voices.ifEmpty { BuiltInScriptVoices.all }
    val activeVoice = availableVoices.firstOrNull { it.id == studioState.selectedVoiceId }
        ?: availableVoices.firstOrNull { it.id == settings.defaultScriptVoiceId }
        ?: availableVoices.first()

    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val contentScrollState = rememberScrollState()

    val canSubmit = !studioState.isGenerating && (topic.isNotBlank() || notes.isNotBlank())
    val hasActiveResult = (!studioModeHooks && studioState.generatedVpml.isNotBlank()) ||
        (studioModeHooks && studioState.hooks.isNotEmpty())

    fun submitPrompt() {
        if (!canSubmit) return
        keyboardController?.hide()
        focusManager.clearFocus()
        if (studioModeHooks) {
            onGenerateHooks(topic, notes, activeVoice.id)
        } else {
            onGenerateScript(topic, notes, targetDurationSec, activeVoice.id)
        }
    }

    fun submitAiEdit(instruction: String) {
        val trimmed = instruction.trim()
        if (trimmed.isBlank() || studioState.isGenerating) return
        keyboardController?.hide()
        focusManager.clearFocus()
        onReviseScript(trimmed)
        editInstructionInput = ""
    }

    // Automatically close keyboard, collapse prompt form, and scroll generated script into focus
    LaunchedEffect(studioState.generatedVpml, studioState.hooks, studioState.isGenerating) {
        if (!studioState.isGenerating && hasActiveResult) {
            keyboardController?.hide()
            focusManager.clearFocus()
            showPromptForm = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
                // Fixed Top Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column {
                            Text(
                                text = if (isSavedSceneEdit) "Edit Scene with AI" else "AI Script Studio",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (isSavedSceneEdit) {
                                    "${studioState.editingExistingSceneTitle.orEmpty()} · Filmed takes preserved"
                                } else {
                                    "Topic & bullets → ready-to-film shots (${settings.targetWordsPerMinute} WPM)"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                // Scrollable Body
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(contentScrollState)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val hasCloudKey = settings.geminiApiKey.trim().isNotBlank()
                    val isFreeTrialUser = !hasCloudKey && !billingState.entitlement.hasPaidPro

                    // Compact entitlement / remaining-runs chip bar
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            if (isFreeTrialUser) {
                                val remaining = billingState.entitlement.quota.remaining
                                val limit = billingState.entitlement.quota.limit
                                Surface(
                                    color = if (remaining > 0) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                    } else {
                                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                                    },
                                    shape = RoundedCornerShape(999.dp),
                                ) {
                                    Text(
                                        text = ProTrialPolicy.formatRemainingRunsChip(remaining, limit),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (remaining > 0) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onErrorContainer
                                        },
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            } else {
                                Text(
                                    text = if (hasCloudKey) {
                                        "Using your Gemini API key (BYOK)"
                                    } else {
                                        billingState.entitlement.quota.badgeSummary()
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (!hasCloudKey && !billingState.entitlement.hasStudioSubscription) {
                                TextButton(
                                    onClick = { onOpenUpgradePaywall(PaywallSource.STUDIO_BAR) },
                                ) {
                                    Text("See Pro", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    val cloudBypassedByMode = hasCloudKey && (
                        settings.aiEngineMode == TeleprompterSettings.AI_ENGINE_ON_DEVICE ||
                            settings.aiEngineMode == TeleprompterSettings.AI_ENGINE_OFFLINE
                        )
                    if (cloudBypassedByMode) {
                        Surface(
                            color = DirectionStartAmber.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, DirectionStartAmber.copy(alpha = 0.55f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "Cloud Gemini API key is saved, but Settings is currently set to " +
                                        if (settings.aiEngineMode == TeleprompterSettings.AI_ENGINE_ON_DEVICE) {
                                            "On-Device Nano."
                                        } else {
                                            "Offline Director."
                                        },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                FilledTonalButton(
                                    onClick = {
                                        onSwitchToAutoCloud {
                                            if (hasActiveResult && canSubmit) {
                                                submitPrompt()
                                            }
                                        }
                                    },
                                ) {
                                    Text(
                                        if (hasActiveResult && canSubmit) {
                                            "Switch to Cloud Gemini & Regenerate"
                                        } else {
                                            "Switch to Cloud Gemini"
                                        },
                                    )
                                }
                            }
                        }
                    }

                    if (showPromptForm || !hasActiveResult) {
                        // Mode selector
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = !studioModeHooks,
                                onClick = { studioModeHooks = false },
                                label = { Text("Multi-Shot Script") },
                            )
                            FilterChip(
                                selected = studioModeHooks,
                                onClick = { studioModeHooks = true },
                                label = { Text("3 Opening Hooks") },
                            )
                        }

                        OutlinedTextField(
                            value = topic,
                            onValueChange = { topic = it },
                            label = { Text("Topic or Working Title") },
                            placeholder = { Text("e.g. 3 Phone Lighting Tips for Solo Creators") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { submitPrompt() }),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = {
                                Text(
                                    if (studioModeHooks) "Context / Audience (Optional)"
                                    else "Key Points or Rough Notes (one bullet per line)",
                                )
                            },
                            placeholder = {
                                Text(
                                    if (studioModeHooks) "e.g. Busy teachers filming short lessons on a phone"
                                    else "- Face a window for soft light\n- Lock exposure once per scene\n- Keep shots under 5 seconds",
                                )
                            },
                            minLines = 3,
                            maxLines = 6,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        if (!studioModeHooks) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Target Length",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(30, 45, 60, 90).forEach { sec ->
                                        FilterChip(
                                            selected = targetDurationSec == sec,
                                            onClick = { targetDurationSec = sec },
                                            label = { Text("${sec}s") },
                                        )
                                    }
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                                        imageVector = Icons.Default.RecordVoiceOver,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "Script Voice",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                TextButton(
                                    onClick = onOpenSettingsForApiKey,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                ) {
                                    Text("Manage", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                availableVoices.forEach { voice ->
                                    FilterChip(
                                        selected = activeVoice.id == voice.id,
                                        onClick = { onSelectVoice(voice.id) },
                                        label = { Text(voice.name) },
                                    )
                                }
                            }
                            Text(
                                text = "${activeVoice.pacing.displayName} · ${activeVoice.shortSummary}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        // Collapsed Prompt Summary Bar so the generated script takes full focus
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = topic.trim().ifBlank {
                                            studioState.suggestedTitle.ifBlank { "AI Script" }
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = buildString {
                                            if (!studioModeHooks) {
                                                append("${targetDurationSec}s · ")
                                            }
                                            append(activeVoice.name)
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (!isSavedSceneEdit) {
                                    TextButton(
                                        onClick = { showPromptForm = true },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("Edit Prompt")
                                    }
                                }
                            }
                        }
                    }

                    // Loading banner when regenerating from the focused view
                    if (studioState.isGenerating) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                )
                                Text(
                                    text = if (studioModeHooks) {
                                        "Brainstorming 3 hooks…"
                                    } else if (studioState.lastEditInstruction.isNotBlank() && studioState.generatedVpml.isNotBlank()) {
                                        val scope = studioState.targetShotId?.let { "Shot $it" } ?: "scene"
                                        "Applying AI edit to $scope…"
                                    } else {
                                        "Directing multi-shot script…"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }

                    studioState.error?.let { err ->
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = err,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }

                    // Engine badge + shot/duration stats
                    studioState.engineUsed?.let { engine ->
                        val isOfflineTemplate = engine == AiEngineUsed.OFFLINE_DIRECTOR
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                color = if (isOfflineTemplate) {
                                    DirectionStartAmber.copy(alpha = 0.22f)
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer
                                },
                                border = if (isOfflineTemplate) {
                                    BorderStroke(1.dp, DirectionStartAmber.copy(alpha = 0.6f))
                                } else {
                                    null
                                },
                                shape = RoundedCornerShape(999.dp),
                            ) {
                                Text(
                                    text = engine.displayLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isOfflineTemplate) {
                                        DirectionStartAmber
                                    } else {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                            if (!studioModeHooks && studioState.parsedShotCount > 0) {
                                Text(
                                    text = "${studioState.parsedShotCount} ${if (studioState.parsedShotCount == 1) "shot" else "shots"} · ~${studioState.estimatedDurationSec}s",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }

                    studioState.note?.let { note ->
                        Text(
                            text = note,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    // Transition variety summary + Undo / Fix Variety banner
                    val varietyReport = studioState.transitionReport
                    if (!studioModeHooks && varietyReport != null && varietyReport.counts.totalBoundaries > 0) {
                        val hasViolations = !varietyReport.isPassing
                        val wasBalanced = studioState.originalVpmlBeforeRewrite != null &&
                            studioState.varietyChangesApplied > 0
                        Surface(
                            color = when {
                                hasViolations -> DirectionStartAmber.copy(alpha = 0.14f)
                                wasBalanced -> StudioTertiary.copy(alpha = 0.12f)
                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            },
                            border = when {
                                hasViolations -> BorderStroke(1.dp, DirectionStartAmber.copy(alpha = 0.55f))
                                wasBalanced -> BorderStroke(1.dp, StudioTertiary.copy(alpha = 0.45f))
                                else -> null
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = varietyReport.counts.formatBadge(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Medium,
                                )
                                if (wasBalanced) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "Balanced ${studioState.varietyChangesApplied} repeated ${if (studioState.varietyChangesApplied == 1) "transition" else "transitions"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = StudioTertiary,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f),
                                        )
                                        TextButton(
                                            onClick = onUndoVarietyRewrite,
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        ) {
                                            Text("Undo")
                                        }
                                    }
                                } else if (hasViolations) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "${varietyReport.violations.size} variety ${if (varietyReport.violations.size == 1) "issue" else "issues"}: ${varietyReport.violations.first().message}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f),
                                        )
                                        TextButton(
                                            onClick = onFixVariety,
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        ) {
                                            Text("Fix Variety", fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Hook variations result
                    if (studioModeHooks && studioState.hooks.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            studioState.hooks.forEach { hook ->
                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = hook.style,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(
                                            text = hook.text,
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                        TextButton(
                                            onClick = {
                                                notes = if (notes.isBlank()) {
                                                    "- Opening hook: ${hook.text}"
                                                } else {
                                                    "- Opening hook: ${hook.text}\n$notes"
                                                }
                                                studioModeHooks = false
                                                showPromptForm = true
                                            },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        ) {
                                            Text("Use in Multi-Shot Script")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Generated Multi-Shot Script Result (Time Saved + Run-3 Banner + 3 Opening Hooks + Scene Voice + Ask AI to Edit + Visual Pills)
                    if (!studioModeHooks && studioState.generatedVpml.isNotBlank()) {
                        // Calm time-saved card after each Pro trial script run (no hype, no exclamation marks)
                        val trialElapsedSec = studioState.lastGenerationElapsedSec
                        if (studioState.isTrialScriptSession &&
                            trialElapsedSec != null &&
                            studioState.parsedShotCount > 0 &&
                            !billingState.entitlement.hasPaidPro
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Schedule,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .size(18.dp),
                                    )
                                    Text(
                                        text = TrialTimeSavedEstimator.formatCalmMessage(
                                            elapsedSeconds = trialElapsedSec,
                                            shotCount = studioState.parsedShotCount,
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }

                        // Soft upgrade banner after Run 3 with "See Pro"
                        if (studioState.showRun3SoftBanner && !billingState.entitlement.hasPaidPro) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "You've used 3 of 5 Pro trial scripts.",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = "Pro includes 200 scripts a month, Auto-Direct, Script Voices and a 7-day free trial.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    FilledTonalButton(
                                        onClick = { onOpenUpgradePaywall(PaywallSource.RUN_3) },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    ) {
                                        Text("See Pro")
                                    }
                                    IconButton(
                                        onClick = onDismissRun3SoftBanner,
                                        modifier = Modifier.size(28.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Dismiss",
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }

                        // Inline 3 Opening Hooks for the active script (included in trial without burning another run)
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "3 Opening Hooks",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = if (studioState.isTrialScriptSession) {
                                                "Test stronger Shot 1 hooks — doesn't use another run"
                                            } else {
                                                "Try 3 alternative hooks for Shot 1"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    FilledTonalButton(
                                        onClick = onGenerateHooksForActiveScript,
                                        enabled = !studioState.isGenerating && !studioState.isGeneratingInlineHooks,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    ) {
                                        if (studioState.isGeneratingInlineHooks) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(14.dp),
                                                strokeWidth = 2.dp,
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text("Writing…", style = MaterialTheme.typography.labelSmall)
                                        } else {
                                            Text(
                                                if (studioState.activeScriptHooks.isEmpty()) "Generate 3 Hooks" else "Refresh Hooks",
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        }
                                    }
                                }
                                if (studioState.activeScriptHooks.isNotEmpty()) {
                                    studioState.activeScriptHooks.forEach { hook ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(
                                                1.dp,
                                                MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                            ),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Text(
                                                    text = hook.style,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                                Text(
                                                    text = hook.text,
                                                    style = MaterialTheme.typography.bodySmall,
                                                )
                                                TextButton(
                                                    onClick = { onApplyHookToShotOne(hook.text) },
                                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                                ) {
                                                    Text("Apply to Shot 1", style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Scene Voice selector (1 consistent voice per scene + 1-tap whole-scene rewrite on switch)
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(
                                1.dp,
                                if (studioState.hasPendingVoiceSwitch) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                },
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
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
                                            imageVector = Icons.Default.RecordVoiceOver,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = "Scene Voice",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                    TextButton(
                                        onClick = onOpenSettingsForApiKey,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    ) {
                                        Text("Manage", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    availableVoices.forEach { voice ->
                                        FilterChip(
                                            selected = activeVoice.id == voice.id,
                                            enabled = !studioState.isGenerating,
                                            onClick = { onSelectVoice(voice.id) },
                                            label = {
                                                Text(voice.name, style = MaterialTheme.typography.labelSmall)
                                            },
                                        )
                                    }
                                }
                                if (studioState.hasPendingVoiceSwitch) {
                                    FilledTonalButton(
                                        onClick = { onRewriteInVoice(activeVoice.id) },
                                        enabled = !studioState.isGenerating,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            if (studioState.isTrialScriptSession) {
                                                "Rewrite whole scene in ${activeVoice.name} (included)"
                                            } else {
                                                "Rewrite whole scene in ${activeVoice.name} (1 credit)"
                                            },
                                        )
                                    }
                                    Text(
                                        text = if (studioState.isTrialScriptSession) {
                                            "Included with this trial script — doesn't use another run."
                                        } else {
                                            "Applies to every shot in this scene for consistent delivery."
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else {
                                    Text(
                                        text = "One voice applies across all shots in this scene. Pick another voice above to rewrite.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        // Conversational "Ask AI to Edit" bar (whole-scene or surgical single-shot)
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.24f),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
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
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = if (studioState.targetShotId != null) {
                                                "Editing Shot ${studioState.targetShotId}"
                                            } else {
                                                "Ask AI to Edit Whole Scene"
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    if (studioState.targetShotId != null) {
                                        TextButton(
                                            onClick = { onSelectTargetShot(null) },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        ) {
                                            Text("Whole Scene", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                    if (studioState.revisionHistory.size > 1) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Text(
                                                text = "v${studioState.revisionIndex + 1}/${studioState.revisionHistory.size}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            IconButton(
                                                onClick = onUndoRevision,
                                                enabled = studioState.canUndoRevision && !studioState.isGenerating,
                                                modifier = Modifier.size(28.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.Undo,
                                                    contentDescription = "Undo AI edit",
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                            IconButton(
                                                onClick = onRedoRevision,
                                                enabled = studioState.canRedoRevision && !studioState.isGenerating,
                                                modifier = Modifier.size(28.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.Redo,
                                                    contentDescription = "Redo AI edit",
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                    }
                                }

                                // Pricing / scope helper line
                                val scopeHelper = if (studioState.isTrialScriptSession) {
                                    "Rewrites, scene edits and hooks on this trial script don't use another run"
                                } else if (studioState.targetShotId != null) {
                                    studioState.shotEditAllowance?.formatHelperText()
                                        ?: "Shot edits: 10 free per scene, then 1 credit per 5 edits"
                                } else {
                                    "Full-scene edit uses 1 credit · Tap Edit on any shot below for free single-shot tweaks"
                                }
                                Text(
                                    text = scopeHelper,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )

                                // Quick 1-tap refinement chips
                                val quickEdits = if (studioState.targetShotId != null) {
                                    listOf(
                                        "Punchier" to "Make this shot punchier and more engaging to speak aloud",
                                        "Shorter" to "Tighten this shot to fewer words without losing the core point",
                                        "More casual" to "Make this shot sound warmer and more conversational",
                                        "Plain cut" to "Replace any flashy transition on this shot with a clean plain cut",
                                    )
                                } else {
                                    listOf(
                                        "Punchier hook" to "Rewrite Shot 1 to be a sharper, more curiosity-driven hook",
                                        "Shorter" to "Tighten the entire script by ~25% while keeping every key takeaway",
                                        "More casual" to "Make the spoken tone warmer, punchier, and more conversational",
                                        "Add example" to "Add one concrete real-world example to make the middle point land harder",
                                        "Simpler transitions" to "Simplify transitions across the script to mostly plain cuts and subtle zoom changes",
                                    )
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    quickEdits.forEach { (chipLabel, promptText) ->
                                        AssistChip(
                                            enabled = !studioState.isGenerating,
                                            onClick = { submitAiEdit(promptText) },
                                            label = {
                                                Text(chipLabel, style = MaterialTheme.typography.labelSmall)
                                            },
                                        )
                                    }
                                }

                                // Free-form edit instruction input
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    OutlinedTextField(
                                        value = editInstructionInput,
                                        onValueChange = { editInstructionInput = it },
                                        placeholder = {
                                            Text(
                                                if (studioState.targetShotId != null) {
                                                    "Tell AI how to change Shot ${studioState.targetShotId}…"
                                                } else {
                                                    "e.g. Swap Shot 3 to outdoor audio, make it funnier…"
                                                },
                                            )
                                        },
                                        singleLine = true,
                                        enabled = !studioState.isGenerating,
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                        keyboardActions = KeyboardActions(
                                            onSend = { submitAiEdit(editInstructionInput) },
                                        ),
                                        textStyle = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f),
                                    )
                                    FilledTonalIconButton(
                                        onClick = { submitAiEdit(editInstructionInput) },
                                        enabled = !studioState.isGenerating && editInstructionInput.isNotBlank(),
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Send,
                                            contentDescription = "Send AI edit request",
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterChip(
                                selected = !showRawVpml,
                                onClick = {
                                    keyboardController?.hide()
                                    focusManager.clearFocus()
                                    showRawVpml = false
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Visibility,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = { Text("Visual Script") },
                            )
                            FilterChip(
                                selected = showRawVpml,
                                onClick = { showRawVpml = true },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Code,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = { Text("Raw Markup") },
                            )
                        }

                        if (!showRawVpml) {
                            VisualVpmlPreview(
                                rawVpml = studioState.generatedVpml,
                                settings = settings,
                                selectedShotId = studioState.targetShotId,
                                editedShotIds = studioState.lastEditedShotIds,
                                onSelectShotForAiEdit = { shotId -> onSelectTargetShot(shotId) },
                            )
                        } else {
                            OutlinedTextField(
                                value = studioState.generatedVpml,
                                onValueChange = onDraftVpmlChange,
                                label = { Text("Raw Script Markup (editable)") },
                                minLines = 8,
                                maxLines = 18,
                                textStyle = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                // Pinned Bottom Action Bar (rides right above the soft keyboard via imePadding)
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (!showPromptForm && !studioModeHooks && studioState.generatedVpml.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (isSavedSceneEdit) {
                                OutlinedButton(
                                    onClick = onDismiss,
                                    enabled = !studioState.isGenerating,
                                    modifier = Modifier.weight(0.9f),
                                ) {
                                    Text("Cancel")
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { submitPrompt() },
                                    enabled = canSubmit,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Regenerate")
                                }
                            }
                            Button(
                                onClick = {
                                    val resolvedTitle = topic.trim().ifBlank {
                                        studioState.suggestedTitle.ifBlank { "AI Scene" }
                                    }
                                    onCreateScene(resolvedTitle, studioState.generatedVpml)
                                },
                                enabled = !studioState.isGenerating,
                                modifier = Modifier.weight(1.3f),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (isSavedSceneEdit) "Save Scene Changes" else "Create Scene")
                            }
                        }
                    } else if (!showPromptForm && studioModeHooks && studioState.hooks.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedButton(
                                onClick = { showPromptForm = true },
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Edit Prompt")
                            }
                            Button(
                                onClick = { submitPrompt() },
                                enabled = canSubmit,
                                modifier = Modifier.weight(1.2f),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("3 New Hooks")
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            Button(
                                onClick = { submitPrompt() },
                                enabled = canSubmit,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                if (studioState.isGenerating) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Generating…")
                                } else {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        if (studioModeHooks) "Brainstorm 3 Hooks"
                                        else "Generate Multi-Shot Script",
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (studioState.showUpgradePaywall) {
        val paywallHeadline = when (studioState.paywallSource) {
            PaywallSource.RUN_5 -> "You've used all 5 Pro trial scripts"
            PaywallSource.RUN_3 -> "Continue with VideoCrew Pro"
            else -> "Get VideoCrew Pro"
        }
        val paywallSubtitle = when (studioState.paywallSource) {
            PaywallSource.RUN_5 ->
                "Start your 7-day free trial of VideoCrew Pro to keep generating scripts, Auto-Directing shots and rewriting in your voices."
            else ->
                "Keep turning rough notes into directed multi-shot scripts — with a 7-day free trial."
        }
        StudioPaywallSheet(
            billingState = billingState,
            headline = paywallHeadline,
            subtitle = paywallSubtitle,
            onPurchaseOffer = onPurchaseOffer,
            onRestorePurchases = onRestorePurchases,
            onUseOwnApiKey = onOpenSettingsForApiKey,
            onDismiss = onDismissUpgradePaywall,
        )
    }
}

@Composable
fun MarkupGuideDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Script Formatting Guide") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "A single script file can hold one scene subdivided into sequential <shot> blocks. Each shot has its own camera/zoom preset, START/END banners, inline cues, and sequential output filename.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Text(
                        text = """
                            ---
                            title: Parent Intro
                            output: parent-intro.mp4
                            camera: front
                            ---
                            <shot id="1" title="Hook" zoom="1.0x">
                              <dir when="start" tone="warm">Direct to camera</dir>
                              If your child is revising CS...
                              <look-off role="exit" dir="left" />
                            </shot>

                            <shot id="2" title="Reassurance" zoom="1.5x">
                              <look-off role="entry" dir="left" />
                              You don't need to know Python...
                              <hold sec="0.5" end="true" />
                            </shot>
                        """.trimIndent(),
                        modifier = Modifier.padding(12.dp),
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Text(
                    text = "Supported tags & formats:\n" +
                        "• Multi-Shot: <shot id=\"1\" title=\"Hook\" zoom=\"1.0x\" camera=\"front\">...</shot>\n" +
                        "• Silent / Establishing Shots: add silence=\"keep\" on <shot> (or silence: keep in frontmatter), or <hold when=\"start\" sec=\"2.0\" /> to keep an opening beat.\n" +
                        "• Auto-Zoom: <punch-in to=\"1.5x\" />, <pull-back to=\"1.0x\" />, <zoom to=\"1.4x\" over=\"1.5s\" />\n" +
                        "• Transitions: <look-off dir=\"left\" />, <angle-30 />, <nod-cut />, <step-in />, <hand-wipe />, <whip-pan /> & more\n" +
                        "• Directions & Holds: <dir when=\"start|cue|end\" tone=\"...\">...</dir>, <hold sec=\"0.5\" end=\"true\" />\n" +
                        "• Legacy scripts: === TITLE ===, Topic:, Target Video File:, [START:], [CUE:], [END:], and [STAGE DIRECTIONS] work automatically.",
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
private fun AssembledVideoDialog(
    result: AssembledVideoResult,
    fileSizeBytes: Long = 0L,
    isExportedToPhotos: Boolean,
    showMilestoneProNudge: Boolean = false,
    onDismiss: () -> Unit,
    onExportToPhotos: () -> Unit,
    onShare: () -> Unit,
    onShareSrt: (() -> Unit)? = null,
    onDeleteVideo: (() -> Unit)? = null,
    onOpenProPaywall: () -> Unit = {},
    onDismissMilestoneNudge: () -> Unit = {},
) {
    val context = LocalContext.current
    var showDeleteConfirm by remember { mutableStateOf(false) }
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

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color.Black,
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
                                            text = "Nice wrap — save even more time on your next video with Burned-in Captions, Studio Color & Audio Polish, Projects, and Google Drive sync.",
                                            color = Color(0xFFE5EAF2),
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.weight(1f),
                                        )
                                        IconButton(
                                            onClick = onDismissMilestoneNudge,
                                            modifier = Modifier.size(24.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Dismiss Pro suggestion",
                                                tint = Color(0xFF9EA6B4),
                                                modifier = Modifier.size(16.dp),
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = onExportToPhotos,
                                enabled = !isExportedToPhotos,
                                modifier = Modifier.weight(1.25f),
                                shape = RoundedCornerShape(12.dp),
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
                            OutlinedButton(
                                onClick = onShare,
                                modifier = Modifier.weight(0.95f),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Share", maxLines = 1)
                            }
                            if (onShareSrt != null) {
                                OutlinedButton(
                                    onClick = onShareSrt,
                                    modifier = Modifier.weight(0.95f),
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Subtitles,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(".SRT", maxLines = 1)
                                }
                            }
                        }
                    }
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

private val PreviewSampleVpml = """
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

@androidx.compose.ui.tooling.preview.Preview(
    name = "AI Script Studio — Prompt",
    device = "spec:width=412dp,height=915dp,dpi=420",
    showBackground = true,
)
@Composable
private fun AiScriptStudioPromptPreview() {
    com.uppergrades.videoprodpro.ui.theme.ProdProTheme {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column {
                            Text(
                                text = "AI Script Studio",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Topic & bullets → ready-to-film shots (150 WPM)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    IconButton(onClick = {}) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Free Trial · 4/5 AI scripts left",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            TextButton(onClick = {}) {
                                Text("Upgrade", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = true, onClick = {}, label = { Text("Multi-Shot Script") })
                        FilterChip(selected = false, onClick = {}, label = { Text("3 Opening Hooks") })
                    }
                    OutlinedTextField(
                        value = "3 Lighting Tips for Solo Creators",
                        onValueChange = {},
                        label = { Text("Topic or Working Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = "- Face a window at 45 degrees for soft key light\n- Lock phone exposure once per scene\n- Keep shots under 5 seconds for retention",
                        onValueChange = {},
                        label = { Text("Key Points or Rough Notes (one bullet per line)") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Target Length",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(30, 45, 60, 90).forEach { sec ->
                                FilterChip(
                                    selected = sec == 45,
                                    onClick = {},
                                    label = { Text("${sec}s") },
                                )
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Delivery Tone",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            AiTone.entries.forEach { tone ->
                                FilterChip(
                                    selected = tone == AiTone.WARM_CONFIDENT,
                                    onClick = {},
                                    label = { Text(tone.displayName) },
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Button(onClick = {}, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Generate Multi-Shot Script")
                        }
                    }
                }
            }
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(
    name = "AI Script Studio — Visual Result",
    device = "spec:width=412dp,height=915dp,dpi=420",
    showBackground = true,
)
@Composable
private fun AiScriptStudioResultPreview() {
    com.uppergrades.videoprodpro.ui.theme.ProdProTheme {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column {
                            Text(
                                text = "AI Script Studio",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Generated via Managed Cloud AI · 3 shots · ~38s",
                                style = MaterialTheme.typography.bodySmall,
                                color = StudioTertiary,
                            )
                        }
                    }
                    IconButton(onClick = {}) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "3 Lighting Tips for Solo Creators",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "45s · Warm & Confident",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = {}) { Text("Edit Prompt") }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = true,
                            onClick = {},
                            leadingIcon = { Icon(Icons.Default.Visibility, null, Modifier.size(16.dp)) },
                            label = { Text("Visual Script") },
                        )
                        FilterChip(
                            selected = false,
                            onClick = {},
                            leadingIcon = { Icon(Icons.Default.Code, null, Modifier.size(16.dp)) },
                            label = { Text("Raw Markup") },
                        )
                    }
                    VisualVpmlPreview(
                        rawVpml = PreviewSampleVpml,
                        settings = TeleprompterSettings(),
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(onClick = {}, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Refresh, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Regenerate")
                        }
                        Button(onClick = {}, modifier = Modifier.weight(1.3f)) {
                            Icon(Icons.Default.CheckCircle, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Create Scene")
                        }
                    }
                }
            }
        }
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
