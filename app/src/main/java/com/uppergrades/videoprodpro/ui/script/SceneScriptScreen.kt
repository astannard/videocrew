package com.uppergrades.videoprodpro.ui.script

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.automirrored.filled.MergeType
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uppergrades.videoprodpro.data.Scene
import com.uppergrades.videoprodpro.data.TeleprompterSettings
import com.uppergrades.videoprodpro.domain.ScriptReadSegment
import com.uppergrades.videoprodpro.domain.ScriptReaderFormatter
import com.uppergrades.videoprodpro.domain.VpmlShotEditor
import androidx.compose.material.icons.filled.Lock
import com.uppergrades.videoprodpro.billing.ProTrialPolicy
import com.uppergrades.videoprodpro.ui.billing.StudioPaywallSheet
import com.uppergrades.videoprodpro.ui.scenes.AiScriptStudioDialog
import com.uppergrades.videoprodpro.ui.scenes.SceneEditorDialog
import com.uppergrades.videoprodpro.ui.scenes.ScenesViewModel
import com.uppergrades.videoprodpro.ui.theme.DirectionCueViolet
import com.uppergrades.videoprodpro.ui.theme.DirectionEndCyan
import com.uppergrades.videoprodpro.ui.theme.DirectionStartAmber
import com.uppergrades.videoprodpro.ui.theme.DirectionTagStyle
import com.uppergrades.videoprodpro.ui.theme.StudioTertiary
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SceneScriptScreen(
    focusSceneId: String?,
    viewModel: ScenesViewModel,
    onBack: () -> Unit,
    onFilmScene: (String) -> Unit,
    onOpenSceneTakes: (String) -> Unit,
    onOpenSettings: () -> Unit = {},
) {
    val allScenes by viewModel.scenes.collectAsStateWithLifecycle()
    val activeProjectScenes by viewModel.activeProjectScenes.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val scriptVoices by viewModel.scriptVoices.collectAsStateWithLifecycle()
    val aiStudioState by viewModel.aiStudioState.collectAsStateWithLifecycle()
    val billingState by viewModel.billingState.collectAsStateWithLifecycle()
    val showScriptingPaywall by viewModel.showScriptingPaywall.collectAsStateWithLifecycle()
    val isEditorAiBusy by viewModel.isEditorAiBusy.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val hasProAccess = ProTrialPolicy.canAccessAiScripting(billingState.entitlement, settings)

    var activeFocusSceneId by remember(focusSceneId) { mutableStateOf(focusSceneId) }
    val scopedScenes = if (activeFocusSceneId == null) activeProjectScenes else allScenes
    val scriptGroup = remember(scopedScenes, activeFocusSceneId) {
        ScriptReaderFormatter.resolveSceneGroup(scopedScenes, activeFocusSceneId)
    }

    var showDirections by remember { mutableStateOf(true) }
    var largeText by remember { mutableStateOf(false) }
    var editingSceneId by remember { mutableStateOf<String?>(null) }
    var editorStatusBanner by remember { mutableStateOf<String?>(null) }
    val editingScene = remember(allScenes, editingSceneId) {
        editingSceneId?.let { id -> allScenes.firstOrNull { it.id == id } }
    }
    var shotPendingMerge by remember { mutableStateOf<Scene?>(null) }
    var showAiWholeSceneEdit by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    // Always open at the top of the script so the header and Shot 1 are immediately visible.
    LaunchedEffect(focusSceneId) {
        listState.scrollToItem(0)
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
                            text = scriptGroup.title,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${scriptGroup.shots.size} ${if (scriptGroup.shots.size == 1) "shot" else "shots"} • Shot-by-Shot Script",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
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
                                    contentDescription = "Edit scene script with AI",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        } else {
                            Surface(
                                onClick = { viewModel.openScriptingPaywall() },
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.padding(end = 8.dp),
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
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        bottomBar = {
            val nextShot = scriptGroup.nextFilmShot
            if (nextShot != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (scriptGroup.filmedShotCount == 0) {
                                    "Ready to start"
                                } else if (scriptGroup.filmedShotCount < scriptGroup.shots.size) {
                                    "Next unfilmed shot"
                                } else {
                                    "All shots filmed"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = nextShot.shotNumber?.let { "Shot $it: ${nextShot.title}" } ?: nextShot.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Button(
                            onClick = { onFilmScene(nextShot.id) },
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Videocam,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (scriptGroup.filmedShotCount == 0) {
                                    "Film Shot 1"
                                } else {
                                    "Film Next"
                                },
                            )
                        }
                    }
                }
            }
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
                    text = "No script available to read",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@Scaffold
        }

        val totalEstimatedSec = remember(scriptGroup.shots, settings.targetWordsPerMinute) {
            scriptGroup.shots.sumOf { shot ->
                settings.estimatedDurationSeconds(shot.wordCount, shot.targetWpmOverride).toDouble()
            }.roundToInt()
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "script_summary_header") {
                val jumpIndex = scriptGroup.focusedShotIndex?.takeIf { it > 0 }
                val jumpLabel = jumpIndex?.let { idx ->
                    val shot = scriptGroup.shots.getOrNull(idx)
                    shot?.shotNumber?.let { "Jump to Shot $it" } ?: "Jump to Shot ${idx + 1}"
                }
                val sceneVoiceId = scriptGroup.shots.firstNotNullOfOrNull { it.voiceId }
                val sceneVoiceLabel = scriptGroup.shots.firstNotNullOfOrNull { it.voiceName }
                    ?: sceneVoiceId?.let { id -> scriptVoices.firstOrNull { it.id == id }?.name }
                ScriptSummaryHeader(
                    topic = scriptGroup.topic,
                    voiceName = sceneVoiceLabel,
                    shotCount = scriptGroup.shots.size,
                    filmedCount = scriptGroup.filmedShotCount,
                    totalWords = scriptGroup.totalWords,
                    estimatedSeconds = totalEstimatedSec,
                    showDirections = showDirections,
                    largeText = largeText,
                    jumpToShotLabel = jumpLabel,
                    onJumpToShot = jumpIndex?.let { idx ->
                        {
                            coroutineScope.launch {
                                listState.animateScrollToItem(idx + 1)
                            }
                        }
                    },
                    onToggleDirections = { showDirections = !showDirections },
                    onToggleLargeText = { largeText = !largeText },
                )
            }

            itemsIndexed(scriptGroup.shots, key = { _, shot -> shot.id }) { index, shot ->
                val isFocused = activeFocusSceneId != null && shot.id == activeFocusSceneId && scriptGroup.shots.size > 1
                ShotScriptCard(
                    shot = shot,
                    index = index,
                    totalShots = scriptGroup.shots.size,
                    settings = settings,
                    showDirections = showDirections,
                    largeText = largeText,
                    isHighlighted = isFocused,
                    canMergeWithPrevious = index > 0,
                    onMergeWithPrevious = if (index > 0) {
                        {
                            if (shot.takes.isNotEmpty()) {
                                shotPendingMerge = shot
                            } else {
                                viewModel.mergeShotWithPrevious(shot.id) { outcome ->
                                    if (shot.id == activeFocusSceneId) {
                                        activeFocusSceneId = outcome.mergedShot.id
                                    }
                                }
                            }
                        }
                    } else {
                        null
                    },
                    onFilm = { onFilmScene(shot.id) },
                    onOpenTakes = { onOpenSceneTakes(shot.id) },
                    onEdit = {
                        editorStatusBanner = null
                        editingSceneId = shot.id
                    },
                )
            }
        }
    }

    editingScene?.let { shot ->
        val sceneQuotaKey = VpmlShotEditor.buildSceneQuotaKey(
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
            snackbarHostState = snackbarHostState,
            editorSessionKey = shot.id,
            initialTitle = shot.title,
            initialScript = shot.rawScript,
            dialogTitle = shot.shotNumber?.let { "Edit Shot $it Script" } ?: "Edit Shot Script",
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
                            if (shot.id == activeFocusSceneId) {
                                activeFocusSceneId = outcome.mergedShot.id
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
                            if (shot.id == activeFocusSceneId) {
                                activeFocusSceneId = outcome.mergedShot.id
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
}

@Composable
private fun ScriptSummaryHeader(
    topic: String?,
    voiceName: String? = null,
    shotCount: Int,
    filmedCount: Int,
    totalWords: Int,
    estimatedSeconds: Int,
    showDirections: Boolean,
    largeText: Boolean,
    jumpToShotLabel: String? = null,
    onJumpToShot: (() -> Unit)? = null,
    onToggleDirections: () -> Unit,
    onToggleLargeText: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!topic.isNullOrBlank()) {
                Text(
                    text = topic,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (!voiceName.isNullOrBlank()) {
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
                        text = "Voice: $voiceName",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            Text(
                text = "$filmedCount / $shotCount filmed • $totalWords words • ~${formatEstimatedTime(estimatedSeconds)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = showDirections,
                    onClick = onToggleDirections,
                    label = {
                        Text(if (showDirections) "Directions On" else "Spoken Only")
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (showDirections) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                )
                FilterChip(
                    selected = largeText,
                    onClick = onToggleLargeText,
                    label = {
                        Text(if (largeText) "Large Text" else "Standard Text")
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.FormatSize,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                )
                if (jumpToShotLabel != null && onJumpToShot != null) {
                    FilterChip(
                        selected = false,
                        onClick = onJumpToShot,
                        label = { Text(jumpToShotLabel) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ShotScriptCard(
    shot: Scene,
    index: Int,
    totalShots: Int,
    settings: TeleprompterSettings,
    showDirections: Boolean,
    largeText: Boolean,
    isHighlighted: Boolean,
    canMergeWithPrevious: Boolean = false,
    onMergeWithPrevious: (() -> Unit)? = null,
    onFilm: () -> Unit,
    onOpenTakes: () -> Unit,
    onEdit: () -> Unit,
) {
    val estimatedSec = remember(shot.wordCount, shot.targetWpmOverride, settings.targetWordsPerMinute) {
        settings.estimatedDurationSeconds(shot.wordCount, shot.targetWpmOverride).roundToInt().coerceAtLeast(1)
    }
    val inlineSegments = remember(shot.spokenScript, shot.timelineActions) {
        ScriptReaderFormatter.buildInlineSegments(shot.spokenScript, shot.timelineActions)
    }

    val spokenFontSize = if (largeText) 22.sp else 17.sp
    val spokenLineHeight = if (largeText) 31.sp else 25.sp

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isHighlighted) 2.dp else 1.dp,
            color = if (isHighlighted) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            },
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Shot header: Shot number + Title + Filmed status
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (shot.takes.isNotEmpty()) {
                        StudioTertiary.copy(alpha = 0.18f)
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (shot.takes.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Filmed",
                                tint = StudioTertiary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        Text(
                            text = if (shot.shotNumber != null && shot.totalShotsInScene != null) {
                                "SHOT ${shot.shotNumber}/${shot.totalShotsInScene}"
                            } else if (totalShots > 1) {
                                "SHOT ${index + 1}/$totalShots"
                            } else {
                                "SCENE"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (shot.takes.isNotEmpty()) {
                                StudioTertiary
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                        )
                    }
                }

                Text(
                    text = shot.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit shot script",
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Compact technical specs row
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (shot.wordCount > 0) {
                    MetaChip("~${estimatedSec}s • ${shot.wordCount}w")
                }
                shot.initialZoomRatio?.let { zoom ->
                    MetaChip(
                        label = "${formatZoomLabel(zoom)} zoom",
                        accent = StudioTertiary,
                        showZoomIcon = true,
                    )
                }
                shot.initialCameraFront?.let { isFront ->
                    MetaChip(if (isFront) "Front cam" else "Back cam")
                }
                if (shot.endHoldSeconds > 0f) {
                    MetaChip(
                        label = "Hold ${String.format(Locale.US, "%.1fs", shot.endHoldSeconds)}",
                        accent = DirectionEndCyan,
                    )
                }
            }

            // START / Entry directions (full, untruncated)
            if (showDirections && shot.startDirections.isNotEmpty()) {
                DirectionCalloutBlock(
                    tag = "START",
                    lines = shot.startDirections,
                    accentColor = DirectionStartAmber,
                )
            }

            // Spoken script (full, untruncated, with optional inline cues)
            if (shot.spokenScript.isBlank() && inlineSegments.isEmpty()) {
                Text(
                    text = "(No spoken lines — visual / B-roll shot)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (!showDirections) {
                Text(
                    text = shot.spokenScript.trim(),
                    fontSize = spokenFontSize,
                    lineHeight = spokenLineHeight,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    inlineSegments.forEach { segment ->
                        when (segment) {
                            is ScriptReadSegment.SpokenText -> {
                                Text(
                                    text = segment.text,
                                    fontSize = spokenFontSize,
                                    lineHeight = spokenLineHeight,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            is ScriptReadSegment.InlineCue -> {
                                InlineCueBanner(
                                    label = segment.label,
                                    isZoom = segment.isZoom,
                                )
                            }
                        }
                    }
                }
            }

            // END / Exit directions (full, untruncated)
            if (showDirections && shot.endDirections.isNotEmpty()) {
                DirectionCalloutBlock(
                    tag = "END / EXIT",
                    lines = shot.endDirections,
                    accentColor = DirectionEndCyan,
                )
            }

            // Quick per-shot actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (canMergeWithPrevious && onMergeWithPrevious != null) {
                    TextButton(onClick = onMergeWithPrevious) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.MergeType,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Merge Shot")
                    }
                    Spacer(Modifier.weight(1f))
                }
                if (shot.takes.isNotEmpty()) {
                    TextButton(onClick = onOpenTakes) {
                        Icon(
                            imageVector = Icons.Default.Movie,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("${shot.takes.size} ${if (shot.takes.size == 1) "Take" else "Takes"}")
                    }
                    Spacer(Modifier.width(6.dp))
                }
                FilledTonalButton(
                    onClick = onFilm,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Videocam,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (shot.takes.isEmpty()) "Film Shot" else "Reshoot")
                }
            }
        }
    }
}

@Composable
private fun DirectionCalloutBlock(
    tag: String,
    lines: List<String>,
    accentColor: Color,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = accentColor.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(accentColor),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = tag,
                    style = DirectionTagStyle,
                    fontWeight = FontWeight.Bold,
                    color = accentColor,
                )
                lines.forEach { note ->
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun InlineCueBanner(
    label: String,
    isZoom: Boolean,
) {
    val accent = if (isZoom) StudioTertiary else DirectionCueViolet
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (isZoom) {
                Icon(
                    imageVector = Icons.Default.ZoomIn,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = if (isZoom) "AUTO-ZOOM: $label" else "CUE: $label",
                style = DirectionTagStyle,
                fontWeight = FontWeight.SemiBold,
                color = accent,
            )
        }
    }
}

@Composable
private fun MetaChip(
    label: String,
    accent: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    showZoomIcon: Boolean = false,
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = accent.copy(alpha = 0.12f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (showZoomIcon) {
                Icon(
                    imageVector = Icons.Default.ZoomIn,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(12.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

private fun formatZoomLabel(zoom: Float): String {
    val rounded = (zoom * 100f).roundToInt() / 100f
    return if (rounded * 10f == (rounded * 10f).roundToInt().toFloat()) {
        String.format(Locale.US, "%.1fx", rounded)
    } else {
        String.format(Locale.US, "%.2fx", rounded)
    }
}

private fun formatEstimatedTime(totalSeconds: Int): String {
    if (totalSeconds < 60) return "${totalSeconds}s"
    val mins = totalSeconds / 60
    val secs = totalSeconds % 60
    return if (secs == 0) "${mins}m" else "${mins}m ${secs}s"
}

@OptIn(ExperimentalMaterial3Api::class)
@androidx.compose.ui.tooling.preview.Preview(
    name = "Shot-by-Shot Script Reader",
    device = "spec:width=412dp,height=915dp,dpi=420",
    showBackground = true,
)
@Composable
private fun SceneScriptScreenPreview() {
    val sampleTake = com.uppergrades.videoprodpro.data.Take(
        id = "t1",
        sceneId = "s1",
        takeNumber = 1,
        displayName = "Shot1_Take1.mp4",
        filePath = "",
        durationMs = 11_400L,
        fileSizeBytes = 14_200_000L,
        createdAtEpochMs = 1_733_000_000_000L,
    )
    val shots = listOf(
        Scene(
            id = "s1",
            title = "Hook — Window Key Light",
            rawScript = "",
            spokenScript = "Stop buying expensive studio lights before you try one simple window trick. Step forty-five degrees to a bright window and watch your skin tones come alive.",
            topic = "YouTube Shorts • Creator Lighting",
            initialZoomRatio = 1.0f,
            startDirections = listOf("Smile & lean slightly into lens"),
            endDirections = listOf("Hold 0.4s before cut"),
            timelineActions = listOf(
                com.uppergrades.videoprodpro.data.TimelineAction(
                    id = "a1",
                    type = com.uppergrades.videoprodpro.data.TimelineActionType.ZOOM,
                    positionFraction = 0.5f,
                    wordIndex = 12,
                    label = "Punch-in 1.25x",
                    zoomRatio = 1.25f,
                ),
            ),
            takes = listOf(sampleTake),
            shotNumber = 1,
            totalShotsInScene = 3,
        ),
        Scene(
            id = "s2",
            title = "Lock Phone Exposure",
            rawScript = "",
            spokenScript = "Next, tap and hold your face to lock exposure so your brightness never flickers mid-sentence.",
            startDirections = listOf("Point toward phone lens"),
            endDirections = listOf("Brief nod & pause"),
            takes = emptyList(),
            shotNumber = 2,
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
                            Text("Script Reader · 3 shots", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = {}) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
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
                    ScriptSummaryHeader(
                        topic = "YouTube Shorts • Creator Lighting",
                        shotCount = 3,
                        filmedCount = 1,
                        totalWords = 47,
                        estimatedSeconds = 34,
                        showDirections = true,
                        largeText = false,
                        jumpToShotLabel = "Jump to Shot 2",
                        onJumpToShot = {},
                        onToggleDirections = {},
                        onToggleLargeText = {},
                    )
                }
                itemsIndexed(shots) { index, shot ->
                    ShotScriptCard(
                        shot = shot,
                        index = index,
                        totalShots = 3,
                        settings = TeleprompterSettings(),
                        showDirections = true,
                        largeText = false,
                        isHighlighted = index == 0,
                        onFilm = {},
                        onOpenTakes = {},
                        onEdit = {},
                    )
                }
            }
        }
    }
}
