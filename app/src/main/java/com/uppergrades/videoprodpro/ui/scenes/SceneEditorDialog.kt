package com.uppergrades.videoprodpro.ui.scenes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MergeType
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.uppergrades.videoprodpro.data.TeleprompterSettings
import com.uppergrades.videoprodpro.domain.AiScriptAction
import com.uppergrades.videoprodpro.domain.HookVariation
import com.uppergrades.videoprodpro.domain.ShotScriptBlocks
import com.uppergrades.videoprodpro.domain.ShotSplitMergeHelper
import com.uppergrades.videoprodpro.domain.TransitionVarietyChecker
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
        val snapshotBefore = script
        onAiCustomEdit(trimmed, title, script) { updated ->
            previousScriptBeforeAiEdit = snapshotBefore
            setScriptText(updated)
            customAiInstruction = ""
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        // Let the dialog shrink above the keyboard (and stay clear of the system bars) so the
        // bottom of the script editor isn't hidden while typing.
        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
        properties = DialogProperties(decorFitsSystemWindows = false),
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
                                                    val blocksNow = editorBlocks
                                                    if (blocksNow != null) {
                                                        val firstText = blocksNow.first { it is EditorBlock.Text } as EditorBlock.Text
                                                        val joined = listOf(hook.text, firstText.value.text.trim()).filter { it.isNotBlank() }.joinToString("\n\n")
                                                        editorBlocks = blocksNow.map {
                                                            if (it.id == firstText.id) firstText.copy(value = TextFieldValue(joined)) else it
                                                        }
                                                    } else {
                                                        setScriptText(
                                                            if (script.isBlank()) hook.text else "${hook.text}\n\n$script",
                                                        )
                                                    }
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

                // Edit vs Visual Preview toggle (raw multi-shot markup only)
                if (editorBlocks == null && script.isNotBlank()) {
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

                if (editorBlocks == null && showVisualPreview && script.isNotBlank()) {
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
                                    text = "Tap into the text where you want to split into a new shot",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    val blocksForEditor = editorBlocks
                    if (blocksForEditor != null) {
                        ShotBlockEditor(
                            blocks = blocksForEditor,
                            onBlocksChange = { editorBlocks = it },
                            focusedTextId = focusedTextId,
                            onFocusText = { focusedTextId = it },
                            enabled = !isAiBusy,
                        )
                    } else {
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
