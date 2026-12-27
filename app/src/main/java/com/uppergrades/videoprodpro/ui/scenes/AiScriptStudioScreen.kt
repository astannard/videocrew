package com.uppergrades.videoprodpro.ui.scenes

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uppergrades.videoprodpro.analytics.PaywallSource
import com.uppergrades.videoprodpro.billing.BillingUiState
import com.uppergrades.videoprodpro.billing.PlanOffer
import com.uppergrades.videoprodpro.billing.ProTrialPolicy
import com.uppergrades.videoprodpro.billing.TrialTimeSavedEstimator
import com.uppergrades.videoprodpro.data.BuiltInScriptVoices
import com.uppergrades.videoprodpro.data.ScriptVoice
import com.uppergrades.videoprodpro.data.TeleprompterSettings
import com.uppergrades.videoprodpro.domain.AiEngineUsed
import com.uppergrades.videoprodpro.domain.ScriptMarkupParser
import com.uppergrades.videoprodpro.ui.billing.StudioPaywallSheet
import com.uppergrades.videoprodpro.ui.components.DiscardChangesDialog
import com.uppergrades.videoprodpro.ui.components.StudioActionButton
import com.uppergrades.videoprodpro.ui.components.studioFieldColors

@Composable
fun AiScriptStudioScreen(
    viewModel: ScenesViewModel,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit,
) {
    val aiStudioState by viewModel.aiStudioState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val billingState by viewModel.billingState.collectAsStateWithLifecycle()
    val scriptVoices by viewModel.scriptVoices.collectAsStateWithLifecycle()

    val dismissStudio: () -> Unit = {
        viewModel.clearAiStudioState()
        onClose()
    }

    var closeRequests by remember { mutableStateOf(0) }
    BackHandler { closeRequests++ }

    AiScriptStudioContent(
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
            viewModel.clearAiStudioState()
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
            onClose()
        },
        closeRequests = closeRequests,
        onDismiss = dismissStudio,
    )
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
    onPurchaseOffer: (Activity, PlanOffer) -> Unit,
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
    var closeRequests by remember { mutableStateOf(0) }
    Dialog(
        onDismissRequest = { closeRequests++ },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        AiScriptStudioContent(
            studioState = studioState,
            settings = settings,
            billingState = billingState,
            voices = voices,
            onSelectVoice = onSelectVoice,
            onRewriteInVoice = onRewriteInVoice,
            onGenerateScript = onGenerateScript,
            onGenerateHooks = onGenerateHooks,
            onGenerateHooksForActiveScript = onGenerateHooksForActiveScript,
            onApplyHookToShotOne = onApplyHookToShotOne,
            onDismissRun3SoftBanner = onDismissRun3SoftBanner,
            onSwitchToAutoCloud = onSwitchToAutoCloud,
            onOpenUpgradePaywall = onOpenUpgradePaywall,
            onDismissUpgradePaywall = onDismissUpgradePaywall,
            onPurchaseOffer = onPurchaseOffer,
            onRestorePurchases = onRestorePurchases,
            onOpenSettingsForApiKey = onOpenSettingsForApiKey,
            onDraftVpmlChange = onDraftVpmlChange,
            onUndoVarietyRewrite = onUndoVarietyRewrite,
            onFixVariety = onFixVariety,
            onSelectTargetShot = onSelectTargetShot,
            onReviseScript = onReviseScript,
            onUndoRevision = onUndoRevision,
            onRedoRevision = onRedoRevision,
            onCreateScene = onCreateScene,
            closeRequests = closeRequests,
            onDismiss = onDismiss,
        )
    }
}

@Composable
private fun AiScriptStudioContent(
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
    onPurchaseOffer: (Activity, PlanOffer) -> Unit,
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
    closeRequests: Int = 0,
    onDismiss: () -> Unit,
) {
    val isSavedSceneEdit = studioState.isEditingSavedScene
    var studioModeHooks by remember { mutableStateOf(false) }
    var topic by remember(studioState.editingExistingSceneTitle) {
        mutableStateOf(studioState.editingExistingSceneTitle.orEmpty())
    }
    var notes by remember { mutableStateOf("") }
    var targetDurationSec by remember { mutableStateOf(45) }
    var showPromptForm by remember(isSavedSceneEdit) {
        mutableStateOf(!isSavedSceneEdit && studioState.generatedVpml.isBlank() && studioState.hooks.isEmpty())
    }
    var showAiSheet by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showConfirmDiscard by remember { mutableStateOf(false) }
    var opensSettingsAfterDiscard by remember { mutableStateOf(false) }
    var showConfirmRewrite by remember { mutableStateOf(false) }
    var isWritingFreshScript by remember { mutableStateOf(false) }
    val openingVpml = remember(studioState.editingExistingSceneTitle) { studioState.generatedVpml }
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
        isWritingFreshScript = true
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
        isWritingFreshScript = false
        showAiSheet = false
    }

    val hasUnsavedWork = if (isSavedSceneEdit) {
        studioState.generatedVpml != openingVpml
    } else {
        studioState.generatedVpml.isNotBlank() || notes.isNotBlank()
    }

    fun requestClose() {
        opensSettingsAfterDiscard = false
        if (hasUnsavedWork) showConfirmDiscard = true else onDismiss()
    }

    // Opening Settings closes the studio, so it needs the same check.
    fun requestVoiceSettings() {
        opensSettingsAfterDiscard = true
        if (hasUnsavedWork) showConfirmDiscard = true else onOpenSettingsForApiKey()
    }

    // Back presses arrive as a counter so they go through the same unsaved-work check as Close.
    LaunchedEffect(closeRequests) {
        if (closeRequests > 0) requestClose()
    }

    // When a new script or set of openings arrives, show it from the top. Edits to an existing
    // script don't come through here, so they leave you where you were reading.
    LaunchedEffect(studioState.isGenerating, studioState.generatedVpml, studioState.hooks) {
        val failed = studioState.error != null
        if (!studioState.isGenerating && isWritingFreshScript && (hasActiveResult || failed)) {
            isWritingFreshScript = false
            if (!failed) {
                keyboardController?.hide()
                focusManager.clearFocus()
                showPromptForm = false
                contentScrollState.scrollTo(0)
            }
        }
    }

    val hasCloudKey = settings.geminiApiKey.trim().isNotBlank()
    val isFreeTrialUser = !hasCloudKey && !billingState.entitlement.hasPaidPro
    val canSeePro = !hasCloudKey && !billingState.entitlement.hasStudioSubscription
    val cloudBypassedByMode = hasCloudKey && (
        settings.aiEngineMode == TeleprompterSettings.AI_ENGINE_ON_DEVICE ||
            settings.aiEngineMode == TeleprompterSettings.AI_ENGINE_OFFLINE
        )
    val isShowingScript = !showPromptForm && !studioModeHooks && studioState.generatedVpml.isNotBlank()
    val scriptTitle = topic.trim().ifBlank { studioState.suggestedTitle.ifBlank { "Your script" } }

    Surface(
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                IconButton(onClick = { requestClose() }) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isShowingScript) scriptTitle else "AI Script Studio",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = when {
                            isShowingScript -> buildString {
                                append("${studioState.parsedShotCount} ")
                                append(if (studioState.parsedShotCount == 1) "shot" else "shots")
                                append(" · about ${studioState.estimatedDurationSec}s · ${activeVoice.name}")
                            }
                            else -> "Turn an idea into ready-to-film shots"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (isShowingScript) {
                    Box {
                        IconButton(onClick = { showOverflowMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More script options")
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                        ) {
                            if (!isSavedSceneEdit) {
                                DropdownMenuItem(
                                    text = { Text("Edit idea") },
                                    enabled = !studioState.isGenerating,
                                    onClick = {
                                        showOverflowMenu = false
                                        showPromptForm = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Write it again") },
                                    enabled = canSubmit,
                                    onClick = {
                                        showOverflowMenu = false
                                        showConfirmRewrite = true
                                    },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(if (showRawVpml) "Show normal script" else "Edit script code") },
                                onClick = {
                                    showOverflowMenu = false
                                    keyboardController?.hide()
                                    focusManager.clearFocus()
                                    showRawVpml = !showRawVpml
                                },
                            )
                            if (canSeePro) {
                                DropdownMenuItem(
                                    text = { Text("See Pro") },
                                    onClick = {
                                        showOverflowMenu = false
                                        onOpenUpgradePaywall(PaywallSource.STUDIO_BAR)
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // Progress and errors stay pinned, so they show wherever the script is scrolled to.
            if (studioState.isGenerating) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(
                        text = when {
                            studioModeHooks -> "Writing 3 openings…"
                            isWritingFreshScript -> "Writing your script…"
                            studioState.targetShotId != null -> "Changing Shot ${studioState.targetShotId}…"
                            else -> "Changing your script…"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            studioState.error?.let { err ->
                Text(
                    text = err,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.errorContainer)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(contentScrollState)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (showPromptForm || !hasActiveResult) {
                    if (hasActiveResult) {
                        TextButton(onClick = { showPromptForm = false }) {
                            Text("Back to your ${if (studioModeHooks) "openings" else "script"}")
                        }
                    }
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
                                        "Using your own Gemini key"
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
                    if (cloudBypassedByMode) {
                        ScriptNotice(
                            message = "Cloud AI is off in Settings",
                            detail = "Turn it on to use your saved Gemini key.",
                            actionLabel = "Turn on",
                            onAction = { onSwitchToAutoCloud {} },
                        )
                    }

                    // Mode selector
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !studioModeHooks,
                            onClick = { studioModeHooks = false },
                            label = { Text("Full script") },
                        )
                        FilterChip(
                            selected = studioModeHooks,
                            onClick = { studioModeHooks = true },
                            label = { Text("3 opening lines") },
                        )
                    }

                    OutlinedTextField(
                        value = topic,
                        onValueChange = { topic = it },
                        label = { Text("What's the video about?") },
                        placeholder = { Text("e.g. 3 Phone Lighting Tips for Solo Creators") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = studioFieldColors(),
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
                                else "Key points or rough notes",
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
                        shape = RoundedCornerShape(12.dp),
                        colors = studioFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (!studioModeHooks) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Length",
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
                                onClick = { requestVoiceSettings() },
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
                }

                if (!showPromptForm) {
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
                                            Text("Use in a full script")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (isShowingScript) {
                    if (studioState.engineUsed == AiEngineUsed.OFFLINE_DIRECTOR) {
                        ScriptNotice(
                            message = when {
                                isSavedSceneEdit -> "AI wasn't available, so this was a basic edit"
                                cloudBypassedByMode -> "Cloud AI is off, so this is a template"
                                else -> "AI wasn't available, so this is a template"
                            },
                            detail = studioState.note,
                            actionLabel = when {
                                cloudBypassedByMode -> "Turn on"
                                !isSavedSceneEdit && canSubmit -> "Try again"
                                else -> null
                            },
                            onAction = {
                                if (cloudBypassedByMode) {
                                    onSwitchToAutoCloud {
                                        if (!isSavedSceneEdit && canSubmit) submitPrompt()
                                    }
                                } else if (studioState.revisionHistory.size > 1) {
                                    showConfirmRewrite = true
                                } else {
                                    submitPrompt()
                                }
                            },
                        )
                    }
                    if (studioState.revisionHistory.size > 1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Version ${studioState.revisionIndex + 1} of ${studioState.revisionHistory.size}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = onUndoRevision,
                                enabled = studioState.canUndoRevision && !studioState.isGenerating,
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo AI edit")
                            }
                            IconButton(
                                onClick = onRedoRevision,
                                enabled = studioState.canRedoRevision && !studioState.isGenerating,
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo AI edit")
                            }
                        }
                    }

                    if (showRawVpml) {
                        LabelledField("Script code") {
                            OutlinedTextField(
                                value = studioState.generatedVpml,
                                onValueChange = onDraftVpmlChange,
                                enabled = !studioState.isGenerating,
                                minLines = 8,
                                textStyle = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                ),
                                shape = RoundedCornerShape(12.dp),
                                colors = studioFieldColors(),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    } else {
                        VisualVpmlPreview(
                            rawVpml = studioState.generatedVpml,
                            settings = settings,
                            selectedShotId = studioState.targetShotId,
                            editedShotIds = studioState.lastEditedShotIds,
                            onSelectShotForAiEdit = { shotId ->
                                if (!studioState.isGenerating) {
                                    if (studioState.targetShotId != shotId) onSelectTargetShot(shotId)
                                    showAiSheet = true
                                }
                            },
                        )
                    }

                    // Everything below is optional, so it follows the script.
                    val varietyReport = studioState.transitionReport
                    val wasBalanced = studioState.originalVpmlBeforeRewrite != null &&
                        studioState.varietyChangesApplied > 0
                    if (varietyReport != null && varietyReport.counts.totalBoundaries > 0) {
                        if (wasBalanced) {
                            ScriptNotice(
                                message = "Swapped ${studioState.varietyChangesApplied} repeated camera " +
                                    if (studioState.varietyChangesApplied == 1) "move" else "moves",
                                actionLabel = "Undo",
                                onAction = onUndoVarietyRewrite,
                            )
                        } else if (!varietyReport.isPassing) {
                            ScriptNotice(
                                message = varietyReport.violations.firstOrNull()?.message
                                    ?: "Some camera moves repeat.",
                                actionLabel = "Fix",
                                onAction = onFixVariety,
                            )
                        }
                    }
                    if (studioState.engineUsed != AiEngineUsed.OFFLINE_DIRECTOR) {
                        studioState.note?.let { note ->
                            Text(
                                text = note,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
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
                }
            }

            // Pinned Bottom Action Bar (rides right above the soft keyboard via imePadding)
            HorizontalDivider()
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (isShowingScript) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = {
                                keyboardController?.hide()
                                focusManager.clearFocus()
                                showAiSheet = true
                            },
                            enabled = !studioState.isGenerating,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp),
                        ) {
                            Text("Ask AI", maxLines = 1)
                        }
                        Button(
                            onClick = {
                                val resolvedTitle = topic.trim().ifBlank {
                                    studioState.suggestedTitle.ifBlank { "AI Scene" }
                                }
                                onCreateScene(resolvedTitle, studioState.generatedVpml)
                            },
                            enabled = !studioState.isGenerating,
                            modifier = Modifier
                                .weight(1.4f)
                                .heightIn(min = 52.dp),
                        ) {
                            Text(if (isSavedSceneEdit) "Save changes" else "Create scene", maxLines = 1)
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
                            Text("Edit idea")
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
                            Text("3 more")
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
                                Text("Writing…")
                            } else {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (studioModeHooks) "Suggest 3 openings"
                                    else "Write my script",
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAiSheet && isShowingScript) {
        StudioAiSheet(
            studioState = studioState,
            voices = availableVoices,
            activeVoice = activeVoice,
            instruction = editInstructionInput,
            onInstructionChange = { editInstructionInput = it },
            onSubmitEdit = { submitAiEdit(it) },
            onSelectTargetShot = onSelectTargetShot,
            onGenerateHooks = onGenerateHooksForActiveScript,
            onApplyHook = { hookText ->
                onApplyHookToShotOne(hookText)
                showAiSheet = false
            },
            onSelectVoice = onSelectVoice,
            onRewriteInVoice = { voiceId ->
                onRewriteInVoice(voiceId)
                showAiSheet = false
            },
            onManageVoices = { requestVoiceSettings() },
            onDismiss = {
                showAiSheet = false
                if (studioState.targetShotId != null) onSelectTargetShot(null)
            },
        )
    }

    if (showConfirmRewrite) {
        DiscardChangesDialog(
            title = "Write it again?",
            message = "This replaces the script you have now.",
            discardLabel = "Write it again",
            keepLabel = "Keep this one",
            onDiscard = {
                showConfirmRewrite = false
                submitPrompt()
            },
            onKeep = { showConfirmRewrite = false },
        )
    }

    if (showConfirmDiscard) {
        DiscardChangesDialog(
            title = if (isSavedSceneEdit) "Discard your changes?" else "Leave without saving?",
            message = if (isSavedSceneEdit) {
                "Your saved scene will stay as it was."
            } else {
                "You haven't created a scene yet, so you'll lose what's here."
            },
            discardLabel = "Discard",
            keepLabel = "Keep working",
            onDiscard = {
                showConfirmDiscard = false
                if (opensSettingsAfterDiscard) onOpenSettingsForApiKey() else onDismiss()
            },
            onKeep = { showConfirmDiscard = false },
        )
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

/** Everything the AI can do to the current script, kept off the page until it's asked for. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudioAiSheet(
    studioState: AiStudioUiState,
    voices: List<ScriptVoice>,
    activeVoice: ScriptVoice,
    instruction: String,
    onInstructionChange: (String) -> Unit,
    onSubmitEdit: (String) -> Unit,
    onSelectTargetShot: (String?) -> Unit,
    onGenerateHooks: () -> Unit,
    onApplyHook: (String) -> Unit,
    onSelectVoice: (String) -> Unit,
    onRewriteInVoice: (String) -> Unit,
    onManageVoices: () -> Unit,
    onDismiss: () -> Unit,
) {
    val shots = remember(studioState.generatedVpml) {
        ScriptMarkupParser.parseMultiShot(studioState.generatedVpml)
    }
    val targetShotId = studioState.targetShotId
    val targetLabel = shots.firstOrNull { it.shotId == targetShotId }?.let { "Shot ${it.shotNumber}" }
        ?: targetShotId?.let { "Shot $it" }
    var showVoices by remember { mutableStateOf(studioState.hasPendingVoiceSwitch) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column {
                Text(
                    text = targetLabel?.let { "Change $it" } ?: "Ask AI",
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = when {
                        studioState.isTrialScriptSession -> "Included with this trial script"
                        targetShotId != null -> studioState.shotEditAllowance?.formatHelperText()
                            ?: "10 free edits per scene, then 1 credit for every 5"
                        else -> "Changing the whole scene uses 1 credit"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (shots.size > 1) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StudioActionButton(
                        label = "Whole scene",
                        onClick = { onSelectTargetShot(null) },
                        isSelected = targetShotId == null,
                    )
                    shots.forEach { shot ->
                        StudioActionButton(
                            label = "Shot ${shot.shotNumber}",
                            onClick = { if (targetShotId != shot.shotId) onSelectTargetShot(shot.shotId) },
                            isSelected = targetShotId == shot.shotId,
                        )
                    }
                }
            }

            val quickEdits = if (targetShotId != null) {
                listOf(
                    "Punchier" to "Make this shot punchier and more engaging to speak aloud",
                    "Shorter" to "Tighten this shot to fewer words without losing the core point",
                    "More casual" to "Make this shot sound warmer and more conversational",
                    "Plain cut" to "Replace any flashy transition on this shot with a clean plain cut",
                )
            } else {
                listOf(
                    "Punchier opening" to "Rewrite Shot 1 to be a sharper, more curiosity-driven hook",
                    "Shorter" to "Tighten the entire script by ~25% while keeping every key takeaway",
                    "More casual" to "Make the spoken tone warmer, punchier, and more conversational",
                    "Add an example" to "Add one concrete real-world example to make the middle point land harder",
                    "Simpler camera moves" to "Simplify transitions across the script to mostly plain cuts and subtle zoom changes",
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                quickEdits.forEach { (label, prompt) ->
                    StudioActionButton(
                        label = label,
                        onClick = { onSubmitEdit(prompt) },
                        enabled = !studioState.isGenerating,
                    )
                }
            }

            AiInstructionRow(
                value = instruction,
                onValueChange = onInstructionChange,
                placeholder = "Tell AI what to change",
                canSend = instruction.isNotBlank() && !studioState.isGenerating,
                onSend = { onSubmitEdit(instruction) },
            )

            studioState.error?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            HorizontalDivider()
            SheetRow(
                title = "Opening lines",
                actionLabel = when {
                    studioState.isGeneratingInlineHooks -> "Writing…"
                    studioState.activeScriptHooks.isEmpty() -> "Suggest 3"
                    else -> "3 more"
                },
                enabled = !studioState.isGenerating && !studioState.isGeneratingInlineHooks,
                onAction = onGenerateHooks,
            )
            studioState.activeScriptHooks.forEach { hook ->
                HookOption(hook = hook, actionLabel = "Use for Shot 1", onUse = { onApplyHook(hook.text) })
            }

            HorizontalDivider()
            SheetRow(
                title = "Voice: ${activeVoice.name}",
                actionLabel = if (showVoices) "Hide" else "Change",
                onAction = { showVoices = !showVoices },
            )
            if (showVoices) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    voices.forEach { voice ->
                        StudioActionButton(
                            label = voice.name,
                            onClick = { onSelectVoice(voice.id) },
                            enabled = !studioState.isGenerating,
                            isSelected = activeVoice.id == voice.id,
                        )
                    }
                }
                if (studioState.hasPendingVoiceSwitch) {
                    Button(
                        onClick = { onRewriteInVoice(activeVoice.id) },
                        enabled = !studioState.isGenerating,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp),
                    ) {
                        Text(
                            if (studioState.isTrialScriptSession) {
                                "Rewrite in this voice (included)"
                            } else {
                                "Rewrite in this voice (1 credit)"
                            },
                        )
                    }
                }
                TextButton(onClick = onManageVoices) {
                    Text("Manage voices", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun SheetRow(
    title: String,
    actionLabel: String,
    onAction: () -> Unit,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onAction, enabled = enabled) {
            Text(actionLabel, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun StudioPreviewHost(state: AiStudioUiState) {
    com.uppergrades.videoprodpro.ui.theme.ProdProTheme {
        AiScriptStudioContent(
            studioState = state,
            settings = TeleprompterSettings(),
            billingState = BillingUiState(),
            onGenerateScript = { _, _, _, _ -> },
            onGenerateHooks = { _, _, _ -> },
            onSwitchToAutoCloud = {},
            onOpenUpgradePaywall = {},
            onDismissUpgradePaywall = {},
            onPurchaseOffer = { _, _ -> },
            onRestorePurchases = {},
            onOpenSettingsForApiKey = {},
            onDraftVpmlChange = {},
            onUndoVarietyRewrite = {},
            onFixVariety = {},
            onCreateScene = { _, _ -> },
            onDismiss = {},
        )
    }
}

@androidx.compose.ui.tooling.preview.Preview(
    name = "AI Script Studio — Idea",
    device = "spec:width=412dp,height=915dp,dpi=420",
    showBackground = true,
)
@Composable
private fun AiScriptStudioPromptPreview() {
    StudioPreviewHost(AiStudioUiState())
}

@androidx.compose.ui.tooling.preview.Preview(
    name = "AI Script Studio — Script",
    device = "spec:width=412dp,height=915dp,dpi=420",
    showBackground = true,
)
@Composable
private fun AiScriptStudioResultPreview() {
    StudioPreviewHost(
        AiStudioUiState(
            generatedVpml = PreviewSampleVpml,
            suggestedTitle = "3 Lighting Tips for Solo Creators",
            parsedShotCount = 3,
            estimatedDurationSec = 38,
        ),
    )
}
