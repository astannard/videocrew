package com.uppergrades.videoprodpro.ui.scenes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.TheaterComedy
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.uppergrades.videoprodpro.domain.ScriptMarkupParser
import com.uppergrades.videoprodpro.domain.ShotScriptBlocks

/** One editable piece of a shot in the friendly editor: spoken text, or a filming cue card. */
internal sealed interface EditorBlock {
    val id: Long

    data class Text(override val id: Long, val value: TextFieldValue) : EditorBlock
    data class Cue(override val id: Long, val markup: String) : EditorBlock
}

private var editorBlockIdSeed = 1L
internal fun nextEditorBlockId(): Long = editorBlockIdSeed++

internal fun ShotScriptBlocks.Doc.toEditorBlocks(): List<EditorBlock> =
    blocks.map {
        when (it) {
            is ShotScriptBlocks.Text -> EditorBlock.Text(nextEditorBlockId(), TextFieldValue(it.text))
            is ShotScriptBlocks.Cue -> EditorBlock.Cue(nextEditorBlockId(), it.markup)
        }
    }.ensureTextBlock()

internal fun List<EditorBlock>.toDoc(header: String): ShotScriptBlocks.Doc =
    ShotScriptBlocks.Doc(
        header = header,
        blocks = map {
            when (it) {
                is EditorBlock.Text -> ShotScriptBlocks.Text(it.value.text)
                is EditorBlock.Cue -> ShotScriptBlocks.Cue(it.markup)
            }
        },
    )

/** Joins neighbouring text blocks and makes sure there's always somewhere to type. */
internal fun List<EditorBlock>.normalized(): List<EditorBlock> {
    val out = mutableListOf<EditorBlock>()
    for (b in this) {
        val last = out.lastOrNull()
        if (b is EditorBlock.Text && last is EditorBlock.Text) {
            val joined = listOf(last.value.text.trim(), b.value.text.trim()).filter { it.isNotEmpty() }.joinToString("\n\n")
            out[out.lastIndex] = last.copy(value = TextFieldValue(joined, TextRange(joined.length)))
        } else {
            out += b
        }
    }
    return out.ensureTextBlock()
}

private fun List<EditorBlock>.ensureTextBlock(): List<EditorBlock> =
    if (any { it is EditorBlock.Text }) this else this + EditorBlock.Text(nextEditorBlockId(), TextFieldValue(""))

/** Inserts [cueMarkup] at the caret of text block [atTextId] (splitting it), or at the end. */
internal fun List<EditorBlock>.insertCue(cueMarkup: String, atTextId: Long?, atStart: Boolean = false): List<EditorBlock> {
    val cue = EditorBlock.Cue(nextEditorBlockId(), cueMarkup)
    if (atStart) {
        val firstText = indexOfFirst { it is EditorBlock.Text }.coerceAtLeast(0)
        return (take(firstText) + cue + drop(firstText)).normalized()
    }
    val idx = indexOfFirst { it.id == atTextId }
    val target = getOrNull(idx) as? EditorBlock.Text ?: return (this + cue).normalized()
    val text = target.value.text
    val caret = target.value.selection.start.coerceIn(0, text.length)
    val before = text.substring(0, caret).trim()
    val after = text.substring(caret).trim()
    val pieces = buildList {
        if (before.isNotEmpty()) add(EditorBlock.Text(target.id, TextFieldValue(before)))
        add(cue)
        if (after.isNotEmpty()) add(EditorBlock.Text(nextEditorBlockId(), TextFieldValue(after)))
    }
    return (take(idx) + pieces + drop(idx + 1)).normalized()
}

private data class CueTemplate(val label: String, val markup: String, val atStart: Boolean = false)

private val quickCues = listOf(
    CueTemplate("Stage direction", "<dir when=\"start\">Look into the lens</dir>", atStart = true),
    CueTemplate("Zoom in", "<punch-in to=\"1.5x\" />"),
    CueTemplate("Zoom out", "<pull-back />"),
    CueTemplate("Pause", "<hold sec=\"0.5\" />"),
    CueTemplate("Look away", "<look-off dir=\"left\" />"),
)

private fun iconFor(kind: ShotScriptBlocks.CueKind): ImageVector = when (kind) {
    ShotScriptBlocks.CueKind.DIRECTION -> Icons.Default.TheaterComedy
    ShotScriptBlocks.CueKind.ZOOM -> Icons.Default.ZoomIn
    ShotScriptBlocks.CueKind.PAUSE -> Icons.Default.Pause
    ShotScriptBlocks.CueKind.MOVE, ShotScriptBlocks.CueKind.OTHER -> Icons.Default.Movie
}

/**
 * The shot editor's body: spoken text in plain text boxes, with filming cues shown as cards
 * between them. Cues are added with buttons (at the cursor) and edited by tapping their card.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ShotBlockEditor(
    blocks: List<EditorBlock>,
    onBlocksChange: (List<EditorBlock>) -> Unit,
    focusedTextId: Long?,
    onFocusText: (Long) -> Unit,
    enabled: Boolean = true,
) {
    var editingCueId by remember { mutableStateOf<Long?>(null) }
    var showMoreCues by remember { mutableStateOf(false) }
    val firstTextId = blocks.firstOrNull { it is EditorBlock.Text }?.id

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        blocks.forEach { block ->
            when (block) {
                is EditorBlock.Cue -> CueCard(
                    markup = block.markup,
                    onClick = { if (enabled) editingCueId = block.id },
                )
                is EditorBlock.Text -> OutlinedTextField(
                    value = block.value,
                    onValueChange = { v ->
                        onBlocksChange(blocks.map { if (it.id == block.id) block.copy(value = v) else it })
                    },
                    enabled = enabled,
                    placeholder = {
                        Text(if (block.id == firstTextId) "Type what you'll say on camera…" else "Keep talking…")
                    },
                    minLines = if (blocks.size == 1) 6 else 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { if (it.isFocused) onFocusText(block.id) },
                )
            }
        }

        Text(
            text = "Add a filming cue at your cursor",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            quickCues.forEach { t ->
                AssistChip(
                    enabled = enabled,
                    onClick = { onBlocksChange(blocks.insertCue(t.markup, focusedTextId, t.atStart)) },
                    leadingIcon = { Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(t.label) },
                )
            }
            AssistChip(
                enabled = enabled,
                onClick = { showMoreCues = true },
                label = { Text("More moves…") },
                colors = AssistChipDefaults.assistChipColors(labelColor = MaterialTheme.colorScheme.primary),
            )
        }
    }

    val editing = blocks.firstOrNull { it.id == editingCueId } as? EditorBlock.Cue
    if (editing != null) {
        CueEditDialog(
            markup = editing.markup,
            canMoveEarlier = blocks.first().id != editing.id,
            canMoveLater = blocks.last().id != editing.id,
            onChange = { updated -> onBlocksChange(blocks.map { if (it.id == editing.id) editing.copy(markup = updated) else it }) },
            onMove = { delta ->
                val i = blocks.indexOfFirst { it.id == editing.id }
                val j = (i + delta).coerceIn(0, blocks.lastIndex)
                val moved = blocks.toMutableList().apply { removeAt(i); add(j, editing) }
                onBlocksChange(moved.normalized())
            },
            onRemove = {
                onBlocksChange(blocks.filterNot { it.id == editing.id }.normalized())
                editingCueId = null
            },
            onDismiss = { editingCueId = null },
        )
    }

    if (showMoreCues) {
        AlertDialog(
            onDismissRequest = { showMoreCues = false },
            title = { Text("Add a camera move") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ScriptMarkupParser.builtInTransitionList().forEach { t ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onBlocksChange(blocks.insertCue("<${t.tag} />", focusedTextId))
                                    showMoreCues = false
                                },
                        ) {
                            Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                Text(t.title.removePrefix("The "), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                Text(t.bestUsedFor, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showMoreCues = false }) { Text("Close") } },
        )
    }
}

@Composable
private fun CueCard(markup: String, onClick: () -> Unit) {
    val info = remember(markup) { ShotScriptBlocks.describe(markup) }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(iconFor(info.kind), contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
            Column(Modifier.weight(1f)) {
                Text(info.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                info.detail?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3)
                }
            }
            Icon(Icons.Default.Edit, contentDescription = "Edit cue", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CueEditDialog(
    markup: String,
    canMoveEarlier: Boolean,
    canMoveLater: Boolean,
    onChange: (String) -> Unit,
    onMove: (Int) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    val info = ShotScriptBlocks.describe(markup)
    val attrs = ShotScriptBlocks.attributes(markup)
    var text by remember(markup) { mutableStateOf(info.editableText) }
    AlertDialog(
        onDismissRequest = {
            onChange(ShotScriptBlocks.withEditableText(markup, text))
            onDismiss()
        },
        title = { Text(info.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(if (info.tagName == "dir") "What to do" else "Note to yourself (optional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                when (info.tagName) {
                    "hold" -> OptionChips("Length", listOf("0.3", "0.5", "1.0", "2.0"), attrs["sec"] ?: "0.5", { "${it}s" }) {
                        onChange(ShotScriptBlocks.withAttribute(ShotScriptBlocks.withEditableText(markup, text), "sec", it))
                    }
                    "punch-in", "step-in" -> OptionChips("Zoom", listOf("1.25x", "1.5x", "2.0x"), attrs["to"] ?: "", { it }) {
                        onChange(ShotScriptBlocks.withAttribute(ShotScriptBlocks.withEditableText(markup, text), "to", it))
                    }
                    "look-off", "angle-30", "whip-pan" -> OptionChips("Direction", listOf("left", "right"), attrs["dir"] ?: "", { it.replaceFirstChar { c -> c.uppercase() } }) {
                        onChange(ShotScriptBlocks.withAttribute(ShotScriptBlocks.withEditableText(markup, text), "dir", it))
                    }
                    "dir" -> OptionChips("When", listOf("start", "end"), attrs["when"] ?: "start", { if (it == "start") "Start of shot" else "End of shot" }) {
                        onChange(ShotScriptBlocks.withAttribute(ShotScriptBlocks.withEditableText(markup, text), "when", it))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(enabled = canMoveEarlier, onClick = { onChange(ShotScriptBlocks.withEditableText(markup, text)); onMove(-1) }) { Text("Move up") }
                    TextButton(enabled = canMoveLater, onClick = { onChange(ShotScriptBlocks.withEditableText(markup, text)); onMove(1) }) { Text("Move down") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onChange(ShotScriptBlocks.withEditableText(markup, text))
                onDismiss()
            }) { Text("Done") }
        },
        dismissButton = {
            TextButton(onClick = onRemove) { Text("Remove", color = MaterialTheme.colorScheme.error) }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OptionChips(
    label: String,
    options: List<String>,
    selected: String,
    display: (String) -> String,
    onSelect: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { o ->
                FilterChip(selected = o.equals(selected, ignoreCase = true), onClick = { onSelect(o) }, label = { Text(display(o)) })
            }
        }
    }
}
