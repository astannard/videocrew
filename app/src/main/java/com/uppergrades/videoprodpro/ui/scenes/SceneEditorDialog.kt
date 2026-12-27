package com.uppergrades.videoprodpro.ui.scenes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MergeType
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.uppergrades.videoprodpro.data.TeleprompterSettings
import com.uppergrades.videoprodpro.domain.AiScriptAction
import com.uppergrades.videoprodpro.domain.HookVariation
import com.uppergrades.videoprodpro.domain.ShotScriptBlocks
import com.uppergrades.videoprodpro.domain.ShotSplitMergeHelper
import com.uppergrades.videoprodpro.domain.TransitionVarietyChecker
import com.uppergrades.videoprodpro.ui.components.DiscardChangesDialog
import com.uppergrades.videoprodpro.ui.components.StudioActionButton
import com.uppergrades.videoprodpro.ui.components.studioFieldColors
import com.uppergrades.videoprodpro.ui.theme.DirectionStartAmber
import com.uppergrades.videoprodpro.ui.theme.StudioTertiary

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
    snackbarHostState: SnackbarHostState? = null,
) {
    var title by remember(editorSessionKey, initialTitle) { mutableStateOf(initialTitle) }
    var scriptField by remember(editorSessionKey, initialScript) {
        mutableStateOf(TextFieldValue(text = initialScript, selection = TextRange(0)))
    }
    // Friendly editor: plain text + cue cards. Null = multi-shot markup, use the raw editor.
    val initialDoc = remember(editorSessionKey, initialScript) { ShotScriptBlocks.parse(initialScript) }
    var blockHeader by remember(editorSessionKey, initialScript) { mutableStateOf(initialDoc?.header.orEmpty()) }
    var editorBlocks by remember(editorSessionKey, initialScript) {
        mutableStateOf(initialDoc?.toEditorBlocks())
    }
    var focusedTextId by remember(editorSessionKey) { mutableStateOf<Long?>(null) }
    var previousScriptBeforeAiEdit by remember(editorSessionKey) { mutableStateOf<String?>(null) }
    var customAiInstruction by remember(editorSessionKey) { mutableStateOf("") }
    var suggestedHooks by remember(editorSessionKey) { mutableStateOf<List<HookVariation>>(emptyList()) }
    var showVisualPreview by remember(editorSessionKey) { mutableStateOf(false) }
    var showConfirmMergeTakes by remember(editorSessionKey) { mutableStateOf(false) }
    var showAiSheet by remember(editorSessionKey) { mutableStateOf(false) }
    var showCueMenu by remember(editorSessionKey) { mutableStateOf(false) }
    var showMoreCues by remember(editorSessionKey) { mutableStateOf(false) }
    var showConfirmDiscard by remember(editorSessionKey) { mutableStateOf(false) }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    fun setScriptText(updated: String) {
        val doc = ShotScriptBlocks.parse(updated)
        if (doc != null) {
            blockHeader = doc.header
            editorBlocks = doc.toEditorBlocks()
            focusedTextId = null
        } else {
            editorBlocks = null
        }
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

    val currentBlocks = editorBlocks
    val script = if (currentBlocks != null) {
        val doc = currentBlocks.toDoc(blockHeader)
        if (doc == initialDoc) initialScript else ShotScriptBlocks.serialize(doc)
    } else {
        scriptField.text
    }
    val caretIndex = if (currentBlocks != null) {
        val doc = currentBlocks.toDoc(blockHeader)
        val idx = currentBlocks.indexOfFirst { it.id == focusedTextId }
        val block = currentBlocks.getOrNull(idx) as? EditorBlock.Text
        if (block == null) {
            -1
        } else {
            ShotScriptBlocks.rawOffsetOf(doc, idx, block.value.selection.start)
        }
    } else {
        scriptField.selection.start
    }.coerceIn(-1, script.length)
    val canSplitHere = remember(script, caretIndex) {
        caretIndex >= 0 && ShotSplitMergeHelper.canSplitAtCaret(script, caretIndex)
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
        showAiSheet = false
        val snapshotBefore = script
        onAiCustomEdit(trimmed, title, script) { updated ->
            previousScriptBeforeAiEdit = snapshotBefore
            setScriptText(updated)
            customAiInstruction = ""
        }
    }

    fun runAiAction(action: AiScriptAction) {
        if (isAiBusy || onAiEnhance == null) return
        keyboardController?.hide()
        focusManager.clearFocus()
        suggestedHooks = emptyList()
        showAiSheet = false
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
            { hooks ->
                suggestedHooks = hooks
                showAiSheet = hooks.isNotEmpty()
            },
        )
    }

    fun useHook(hook: HookVariation) {
        val blocksNow = editorBlocks
        if (blocksNow != null) {
            val firstText = blocksNow.first { it is EditorBlock.Text } as EditorBlock.Text
            val joined = listOf(hook.text, firstText.value.text.trim())
                .filter { it.isNotBlank() }
                .joinToString("\n\n")
            editorBlocks = blocksNow.map {
                if (it.id == firstText.id) firstText.copy(value = TextFieldValue(joined)) else it
            }
        } else {
            setScriptText(if (script.isBlank()) hook.text else "${hook.text}\n\n$script")
        }
        suggestedHooks = emptyList()
        showAiSheet = false
    }

    fun addCue(markup: String, atStart: Boolean = false) {
        val blocksNow = editorBlocks
        when {
            blocksNow != null -> editorBlocks = blocksNow.insertCue(markup, focusedTextId, atStart)
            atStart -> setScriptText("$markup\n$script")
            else -> insertAtCaret("\n$markup\n")
        }
    }

    val hasUnsavedChanges = title != initialTitle || script != initialScript
    fun requestClose() {
        if (hasUnsavedChanges) showConfirmDiscard = true else onDismiss()
    }

    val isShowingPreview = editorBlocks == null && showVisualPreview && script.isNotBlank()
    val canUseAi = onAiEnhance != null || onAiCustomEdit != null

    Dialog(
        onDismissRequest = { requestClose() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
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
                        .padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(onClick = { requestClose() }) {
                        Icon(Icons.Default.Close, contentDescription = "Close editor")
                    }
                    Text(
                        text = dialogTitle,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = { onSave(title, script) },
                        enabled = title.isNotBlank() || script.isNotBlank(),
                    ) {
                        Text("Save")
                    }
                }

                // Script first: nothing but the name and any short status sits above it.
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (!shotStatusBanner.isNullOrBlank()) {
                        Surface(
                            color = StudioTertiary.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = shotStatusBanner,
                                style = MaterialTheme.typography.labelMedium,
                                color = StudioTertiary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            )
                        }
                    }
                    if (isAiBusy) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("AI is working on your script…", style = MaterialTheme.typography.bodyMedium)
                        }
                    } else if (previousScriptBeforeAiEdit != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "AI changed your script",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = {
                                    setScriptText(previousScriptBeforeAiEdit ?: script)
                                    previousScriptBeforeAiEdit = null
                                },
                            ) {
                                Text("Undo")
                            }
                        }
                    }

                    LabelledField("Name (also used for the saved video)") {
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = studioFieldColors(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    // Edit or preview (multi-shot script code only)
                    if (editorBlocks == null && script.isNotBlank()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StudioActionButton(
                                label = "Edit text",
                                onClick = { showVisualPreview = false },
                                isSelected = !showVisualPreview,
                            )
                            StudioActionButton(
                                label = "Preview",
                                onClick = {
                                    keyboardController?.hide()
                                    focusManager.clearFocus()
                                    showVisualPreview = true
                                },
                                isSelected = showVisualPreview,
                            )
                        }
                    }

                    val blocksForEditor = editorBlocks
                    if (isShowingPreview) {
                        VisualVpmlPreview(
                            rawVpml = script,
                            settings = settings,
                        )
                    } else {
                        LabelledField("What you'll say") {
                            if (blocksForEditor != null) {
                                ShotBlockEditor(
                                    blocks = blocksForEditor,
                                    onBlocksChange = { editorBlocks = it },
                                    onFocusText = { focusedTextId = it },
                                    enabled = !isAiBusy,
                                )
                            } else {
                                OutlinedTextField(
                                    value = scriptField,
                                    onValueChange = { scriptField = it },
                                    supportingText = {
                                        Text("Words inside <tags> are filming cues and aren't read aloud.")
                                    },
                                    enabled = !isAiBusy,
                                    minLines = 8,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = studioFieldColors(),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                        if (onSplitShot != null && !canSplitHere && script.isNotBlank()) {
                            Text(
                                text = "To split this shot, tap where the new one should start, then Split here.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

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
                    if (editorVarietyReport != null &&
                        editorVarietyReport.counts.totalBoundaries > 0 &&
                        !editorVarietyReport.isPassing
                    ) {
                        ScriptNotice(
                            message = editorVarietyReport.violations.firstOrNull()?.message
                                ?: "Some camera moves repeat.",
                            actionLabel = "Fix",
                            onAction = {
                                setScriptText(
                                    TransitionVarietyChecker.rewrite(
                                        vpml = script,
                                        targetWpm = settings.targetWordsPerMinute,
                                    ).rewrittenVpml,
                                )
                            },
                        )
                    }

                    if (canMergeWithPrevious && onMergeWithPrevious != null) {
                        StudioActionButton(
                            label = "Merge into ${previousShotLabel ?: "previous shot"}",
                            icon = Icons.AutoMirrored.Filled.MergeType,
                            enabled = !isAiBusy,
                            onClick = {
                                keyboardController?.hide()
                                if (currentShotTakeCount > 0) {
                                    showConfirmMergeTakes = true
                                } else {
                                    onMergeWithPrevious(script)
                                }
                            },
                        )
                    }
                }

                snackbarHostState?.let { SnackbarHost(it) }

                // Tools stay just above the keyboard
                HorizontalDivider()
                Surface(color = MaterialTheme.colorScheme.surfaceVariant) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            StudioActionButton(
                                label = "Add cue",
                                onClick = { showCueMenu = true },
                                enabled = !isAiBusy && !isShowingPreview,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            DropdownMenu(
                                expanded = showCueMenu,
                                onDismissRequest = { showCueMenu = false },
                            ) {
                                quickCues.forEach { cue ->
                                    DropdownMenuItem(
                                        text = { Text(cue.label) },
                                        onClick = {
                                            showCueMenu = false
                                            addCue(cue.markup, cue.atStart)
                                        },
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("More camera moves…") },
                                    onClick = {
                                        showCueMenu = false
                                        showMoreCues = true
                                    },
                                )
                            }
                        }
                        if (onSplitShot != null) {
                            StudioActionButton(
                                label = "Split here",
                                onClick = {
                                    keyboardController?.hide()
                                    onSplitShot(title, script, caretIndex)
                                },
                                enabled = !isAiBusy && canSplitHere && !isShowingPreview,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (canUseAi) {
                            StudioActionButton(
                                label = "Ask AI",
                                icon = if (hasProAccess) null else Icons.Default.Lock,
                                onClick = {
                                    keyboardController?.hide()
                                    if (hasProAccess) showAiSheet = true else onRequestProUpgrade()
                                },
                                enabled = !isAiBusy,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        if (showAiSheet) {
            EditorAiSheet(
                activeVoiceName = activeVoiceName,
                showActions = onAiEnhance != null,
                showCustomEdit = onAiCustomEdit != null,
                canSubmitCustomEdit = customAiInstruction.isNotBlank() && script.isNotBlank(),
                instruction = customAiInstruction,
                onInstructionChange = { customAiInstruction = it },
                onSubmitCustomEdit = { submitCustomAiEdit() },
                onAction = { runAiAction(it) },
                hooks = suggestedHooks,
                onUseHook = { useHook(it) },
                onDismiss = { showAiSheet = false },
            )
        }

        if (showMoreCues) {
            MoreCuesDialog(
                onPick = { markup ->
                    addCue(markup)
                    showMoreCues = false
                },
                onDismiss = { showMoreCues = false },
            )
        }

        if (showConfirmDiscard) {
            DiscardChangesDialog(
                title = "Discard your changes?",
                message = "Your edits to this script haven't been saved.",
                discardLabel = "Discard",
                keepLabel = "Keep editing",
                onDiscard = {
                    showConfirmDiscard = false
                    onDismiss()
                },
                onKeep = { showConfirmDiscard = false },
            )
        }
    }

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

/** Label that stays above its box, so an empty box still says what it is for. */
@Composable
internal fun LabelledField(
    label: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        content()
    }
}

/** Amber message with an optional action beside it. */
@Composable
internal fun ScriptNotice(
    message: String,
    detail: String? = null,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    Surface(
        color = DirectionStartAmber.copy(alpha = 0.14f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.labelMedium,
                    color = DirectionStartAmber,
                )
                if (!detail.isNullOrBlank()) {
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (actionLabel != null) {
                TextButton(onClick = onAction) {
                    Text(actionLabel, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

/** Text box and send button for telling the AI what to change. */
@Composable
internal fun AiInstructionRow(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    canSend: Boolean,
    onSend: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(placeholder) },
            maxLines = 4,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { if (canSend) onSend() }),
            shape = RoundedCornerShape(12.dp),
            colors = studioFieldColors(MaterialTheme.colorScheme.background),
            modifier = Modifier.weight(1f),
        )
        FilledIconButton(
            onClick = onSend,
            enabled = canSend,
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Send,
                contentDescription = "Send to AI",
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** One suggested opening line. */
@Composable
internal fun HookOption(
    hook: HookVariation,
    actionLabel: String,
    onUse: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 4.dp)) {
            Text(
                text = hook.style,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(text = hook.text, style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = onUse) {
                Text(actionLabel, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorAiSheet(
    activeVoiceName: String?,
    showActions: Boolean,
    showCustomEdit: Boolean,
    canSubmitCustomEdit: Boolean,
    instruction: String,
    onInstructionChange: (String) -> Unit,
    onSubmitCustomEdit: () -> Unit,
    onAction: (AiScriptAction) -> Unit,
    hooks: List<HookVariation>,
    onUseHook: (HookVariation) -> Unit,
    onDismiss: () -> Unit,
) {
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
            Text("Ask AI", style = MaterialTheme.typography.titleLarge)
            if (!activeVoiceName.isNullOrBlank()) {
                Text(
                    text = "Writes in your scene's voice: $activeVoiceName",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (hooks.isNotEmpty()) {
                hooks.forEach { hook ->
                    HookOption(hook = hook, actionLabel = "Use this opening", onUse = { onUseHook(hook) })
                }
            } else {
                if (showActions) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                            AiScriptAction.AUTO_DIRECT_SHOTS to "Split into directed shots",
                            AiScriptAction.GENERATE_HOOKS to "Suggest 3 openings",
                            AiScriptAction.TIGHTEN_TO_DURATION to "Make it shorter",
                            AiScriptAction.POLISH_DELIVERY to "Make it flow",
                        ).forEach { (action, label) ->
                            StudioActionButton(label = label, onClick = { onAction(action) })
                        }
                    }
                }
                if (showCustomEdit) {
                    AiInstructionRow(
                        value = instruction,
                        onValueChange = onInstructionChange,
                        placeholder = "Tell AI what to change",
                        canSend = canSubmitCustomEdit,
                        onSend = onSubmitCustomEdit,
                    )
                }
            }
        }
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
