package com.uppergrades.videoprodpro.ui.scenes

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.uppergrades.videoprodpro.domain.AiTone
import com.uppergrades.videoprodpro.ui.billing.StudioPaywallSheet
import com.uppergrades.videoprodpro.ui.theme.DirectionStartAmber
import com.uppergrades.videoprodpro.ui.theme.StudioTertiary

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

    BackHandler(onBack = dismissStudio)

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
    Dialog(
        onDismissRequest = onDismiss,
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
