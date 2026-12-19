package com.uppergrades.videoprodpro.ui.scenes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uppergrades.videoprodpro.data.TeleprompterSettings
import com.uppergrades.videoprodpro.domain.ParsedScript
import com.uppergrades.videoprodpro.domain.ScriptMarkupParser
import com.uppergrades.videoprodpro.domain.ScriptReadSegment
import com.uppergrades.videoprodpro.domain.ScriptReaderFormatter
import com.uppergrades.videoprodpro.ui.components.Direction
import com.uppergrades.videoprodpro.ui.components.DirectionPill
import com.uppergrades.videoprodpro.ui.theme.DirectionEndCyan
import com.uppergrades.videoprodpro.ui.theme.DirectionStartAmber
import com.uppergrades.videoprodpro.ui.theme.StudioTertiary
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private data class VisualShotPreviewItem(
    val shotId: String?,
    val badgeText: String,
    val title: String,
    val parsed: ParsedScript,
)

/**
 * Renders raw VPML (single-shot or multi-shot `<shot>` script) as clean, human-friendly
 * shot cards with colour-coded direction, zoom, hold, and inline cue pills.
 *
 * When [onSelectShotForAiEdit] is provided, each shot card exposes a compact "Edit Shot"
 * sparkle trigger so creators can surgically ask the AI to revise a single shot.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VisualVpmlPreview(
    rawVpml: String,
    modifier: Modifier = Modifier,
    settings: TeleprompterSettings = TeleprompterSettings(),
    selectedShotId: String? = null,
    editedShotIds: Set<String> = emptySet(),
    onSelectShotForAiEdit: ((shotId: String) -> Unit)? = null,
) {
    val shotItems = remember(rawVpml) {
        if (rawVpml.isBlank()) {
            emptyList()
        } else {
            val multi = ScriptMarkupParser.parseMultiShot(rawVpml)
            if (multi.isNotEmpty()) {
                multi.map { shot ->
                    VisualShotPreviewItem(
                        shotId = shot.shotId,
                        badgeText = "SHOT ${shot.shotNumber}/${shot.totalShots}",
                        title = shot.shotTitle?.takeIf { it.isNotBlank() } ?: "Shot ${shot.shotId}",
                        parsed = shot.parsedScript,
                    )
                }
            } else {
                val single = ScriptMarkupParser.parse(rawVpml)
                listOf(
                    VisualShotPreviewItem(
                        shotId = null,
                        badgeText = "SCENE",
                        title = single.title?.takeIf { it.isNotBlank() } ?: "Script Preview",
                        parsed = single,
                    ),
                )
            }
        }
    }

    if (shotItems.isEmpty()) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            modifier = modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Nothing to preview yet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(14.dp),
            )
        }
        return
    }

    val defaultHookText = remember(shotItems) {
        shotItems.firstNotNullOfOrNull { it.parsed.defaultHookText?.takeIf { text -> text.isNotBlank() } }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (defaultHookText != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Title,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Opening Hook Title · Auto-filled in Assembly Studio",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = defaultHookText,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        shotItems.forEach { item ->
            VisualShotPreviewCard(
                item = item,
                settings = settings,
                isSelectedForEdit = item.shotId != null && item.shotId == selectedShotId,
                isRecentlyEdited = item.shotId != null && item.shotId in editedShotIds,
                onSelectForAiEdit = if (item.shotId != null && onSelectShotForAiEdit != null) {
                    { onSelectShotForAiEdit(item.shotId) }
                } else {
                    null
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VisualShotPreviewCard(
    item: VisualShotPreviewItem,
    settings: TeleprompterSettings,
    isSelectedForEdit: Boolean = false,
    isRecentlyEdited: Boolean = false,
    onSelectForAiEdit: (() -> Unit)? = null,
) {
    val parsed = item.parsed
    val wordCount = remember(parsed.spokenScript) {
        parsed.spokenScript.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    }
    val estSec = remember(wordCount, parsed.targetWpmOverride, settings.targetWordsPerMinute) {
        if (wordCount == 0) 0
        else settings.estimatedDurationSeconds(wordCount, parsed.targetWpmOverride).roundToInt().coerceAtLeast(1)
    }
    val inlineSegments = remember(parsed.spokenScript, parsed.timelineActions) {
        ScriptReaderFormatter.buildInlineSegments(parsed.spokenScript, parsed.timelineActions)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelectedForEdit) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.24f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
            },
        ),
        border = BorderStroke(
            width = if (isSelectedForEdit) 1.75.dp else 1.dp,
            color = when {
                isSelectedForEdit -> MaterialTheme.colorScheme.primary
                isRecentlyEdited -> StudioTertiary.copy(alpha = 0.7f)
                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
            },
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Shot header + title + optional Edited badge & AI-edit trigger
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = if (isSelectedForEdit) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                ) {
                    Text(
                        text = item.badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isSelectedForEdit) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (isRecentlyEdited) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = StudioTertiary.copy(alpha = 0.2f),
                    ) {
                        Text(
                            text = "Edited",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = StudioTertiary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                if (onSelectForAiEdit != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSelectedForEdit) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isSelectedForEdit) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                            },
                        ),
                        modifier = Modifier.clickable(onClick = onSelectForAiEdit),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "Target this shot for AI edit",
                                tint = if (isSelectedForEdit) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = if (isSelectedForEdit) "Selected" else "Edit",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSelectedForEdit) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                            )
                        }
                    }
                }
            }

            // Technical spec pills (zoom, camera, timing, hold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                parsed.initialZoomRatio?.let { zoom ->
                    ColoredMarkupPill(
                        label = "${formatPreviewZoom(zoom)} zoom",
                        accent = StudioTertiary,
                        icon = Icons.Default.ZoomIn,
                    )
                }
                if (wordCount > 0) {
                    ColoredMarkupPill(
                        label = "~${estSec}s · ${wordCount}w",
                        accent = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                parsed.initialCameraFront?.let { isFront ->
                    ColoredMarkupPill(
                        label = if (isFront) "Front cam" else "Back cam",
                        accent = MaterialTheme.colorScheme.primary,
                        icon = Icons.Default.Videocam,
                    )
                }
                if (parsed.startHoldSeconds > 0f) {
                    ColoredMarkupPill(
                        label = "Start hold ${String.format(Locale.US, "%.1fs", parsed.startHoldSeconds)}",
                        accent = DirectionStartAmber,
                        icon = Icons.Default.Timer,
                    )
                }
                if (parsed.endHoldSeconds > 0f) {
                    ColoredMarkupPill(
                        label = "End hold ${String.format(Locale.US, "%.1fs", parsed.endHoldSeconds)}",
                        accent = DirectionEndCyan,
                        icon = Icons.Default.Timer,
                    )
                }
            }

            // START directions (Amber pills)
            if (parsed.startDirections.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    parsed.startDirections.forEach { dir ->
                        DirectionPill(
                            direction = Direction.START,
                            text = dir,
                            icon = Icons.Default.PlayArrow,
                        )
                    }
                }
            }

            // Spoken script with inline coloured cue pills
            if (parsed.spokenScript.isBlank() && inlineSegments.isEmpty()) {
                Text(
                    text = "(Silent visual / B-roll shot)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    inlineSegments.forEach { segment ->
                        when (segment) {
                            is ScriptReadSegment.SpokenText -> {
                                Text(
                                    text = segment.text,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        lineHeight = 22.sp,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            is ScriptReadSegment.InlineCue -> {
                                DirectionPill(
                                    direction = if (segment.isZoom) Direction.ZOOM else Direction.CUE,
                                    text = segment.label,
                                    icon = if (segment.isZoom) Icons.Default.ZoomIn else null,
                                )
                            }
                        }
                    }
                }
            }

            // END / Exit directions (Cyan pills)
            if (parsed.endDirections.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    parsed.endDirections.forEach { dir ->
                        DirectionPill(
                            direction = Direction.END,
                            text = dir,
                            icon = Icons.Default.Flag,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ColoredMarkupPill(
    label: String,
    accent: Color,
    icon: ImageVector? = null,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(13.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = accent,
            )
        }
    }
}

private fun formatPreviewZoom(zoom: Float): String {
    val rounded = (zoom * 10f).roundToInt() / 10f
    return if (abs(rounded - rounded.roundToInt()) < 0.05f) {
        "${rounded.roundToInt()}.0x"
    } else {
        String.format(Locale.US, "%.1fx", rounded)
    }
}
