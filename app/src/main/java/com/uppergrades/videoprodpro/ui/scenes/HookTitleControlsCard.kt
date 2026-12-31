package com.uppergrades.videoprodpro.ui.scenes

import androidx.compose.animation.AnimatedVisibility
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import com.uppergrades.videoprodpro.domain.HookTitleRenderer
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Brush
import androidx.compose.runtime.produceState
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.uppergrades.videoprodpro.domain.DetectedHorizontalLine
import com.uppergrades.videoprodpro.domain.HookTitleColorScheme
import com.uppergrades.videoprodpro.domain.HookTitleStyleCatalog
import com.uppergrades.videoprodpro.domain.HookTitleConfig
import com.uppergrades.videoprodpro.domain.HookTitleFont
import com.uppergrades.videoprodpro.domain.HookTitleEntranceTransition
import com.uppergrades.videoprodpro.domain.HookTitleExitTransition
import com.uppergrades.videoprodpro.domain.HookTitleLayoutMode
import com.uppergrades.videoprodpro.domain.HookTitleLookPreset
import com.uppergrades.videoprodpro.domain.HookTitlePosition
import com.uppergrades.videoprodpro.domain.HookTitleSfxPlanner
import com.uppergrades.videoprodpro.domain.HookTitleStyle
import com.uppergrades.videoprodpro.domain.WalkOutDirection
import com.uppergrades.videoprodpro.ui.components.StudioSlider
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

private enum class HookControlSection(val label: String) {
    LOOK("Look"),
    POSITION("Position"),
    MOTION("Motion"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HookTitleControlsCard(
    config: HookTitleConfig,
    hasStudioPolishPro: Boolean,
    hasWalkInLeadIn: Boolean = false,
    detectedHorizonLines: List<DetectedHorizontalLine> = emptyList(),
    isDetectingHorizonLines: Boolean = false,
    detectedWalkOutMs: Long? = null,
    walkOutDirection: WalkOutDirection = WalkOutDirection.NONE,
    isDetectingWalkOut: Boolean = false,
    firstShotDurationMs: Long = 8_000L,
    onToggleEnabled: () -> Unit,
    onUpdateText: (String) -> Unit,
    onUpdateColor: (Long) -> Unit,
    onEditHookTitle: ((HookTitleConfig) -> HookTitleConfig) -> Unit = {},
    onUpdateStyle: (HookTitleStyle) -> Unit,
    onUpdateLayoutMode: (HookTitleLayoutMode) -> Unit = {},
    onUpdatePosition: (HookTitlePosition) -> Unit,
    onSelectDetectedHorizonLine: (DetectedHorizontalLine) -> Unit = {},
    onUpdateHorizonTilt: (Float) -> Unit = {},
    onUpdateHorizonPerspectiveYaw: (Float) -> Unit = {},
    onToggleClipBehindHorizon: () -> Unit = {},
    onUpdateDuration: (Long) -> Unit,
    onSelectWalkOutExit: () -> Unit = {},
    onReplayWalkOutPreview: () -> Unit = {},
    onUpdateFontSizeScale: (Float) -> Unit = {},
    onApplyPreset: (HookTitleLookPreset) -> Unit = {},
    onToggleBehindPerson: () -> Unit = {},
    onToggleCastSubjectShadow: () -> Unit = {},
    onToggleMatchRoomLighting: () -> Unit = {},
    onUpdateEntranceTransition: (HookTitleEntranceTransition) -> Unit = {},
    onPreviewEntranceTransition: () -> Unit = {},
    onUpdateExitTransition: (HookTitleExitTransition) -> Unit = {},
    onPreviewExitTransition: () -> Unit = {},
    onToggleDropMotionBlur: () -> Unit = {},
    onToggleSoundFx: () -> Unit = {},
    isSizeAdjustOpen: Boolean = false,
    onToggleSizeAdjust: () -> Unit = {},
    isLineAdjustOpen: Boolean = false,
    onToggleLineAdjust: () -> Unit = {},
    isWalkOutAdjustOpen: Boolean = false,
    onToggleWalkOutAdjust: () -> Unit = {},
    proBadge: (@Composable () -> Unit)? = null,
    aiSuggestions: List<String> = emptyList(),
    aiRecommendsNoTitle: Boolean = false,
) {
    var showCustomColorDialog by remember { mutableStateOf(false) }
    var customThemePart by remember { mutableStateOf<HookThemePart?>(null) }
    var showStyleScreen by rememberSaveable { mutableStateOf(false) }
    var showStyleGallery by rememberSaveable { mutableStateOf(false) }
    var activeSection by rememberSaveable { mutableStateOf(HookControlSection.LOOK) }
    var dismissedDiscoveryTip by rememberSaveable { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(
            1.dp,
            if (config.isActive) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            },
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Opening Hook Title",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (!hasStudioPolishPro && proBadge != null) {
                            proBadge()
                        }
                    }
                    if (!config.enabled) {
                        Text(
                            text = if (hasStudioPolishPro) {
                                "3D title anchored to your room or placed behind you at 30 fps."
                            } else {
                                "Preview 3D hook titles live (behind you or on surfaces). Export with VideoCrew Pro."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Switch(
                    checked = config.enabled,
                    onCheckedChange = { onToggleEnabled() },
                )
            }

            if (aiSuggestions.isNotEmpty() || aiRecommendsNoTitle) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (aiRecommendsNoTitle) {
                            "AI suggests no title: this opening works best as pure face-to-camera."
                        } else {
                            "AI title ideas: tap one to use it"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item(key = "ai_no_title") {
                            FilterChip(
                                selected = !config.enabled,
                                onClick = { if (config.enabled) onToggleEnabled() },
                                label = {
                                    Text(
                                        text = "No title",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (!config.enabled) FontWeight.Bold else FontWeight.Medium,
                                    )
                                },
                            )
                        }
                        items(aiSuggestions.size, key = { "ai_opt_$it" }) { index ->
                            val option = aiSuggestions[index]
                            val selected = config.enabled && config.text.trim().equals(option.trim(), ignoreCase = true)
                            FilterChip(
                                selected = selected,
                                onClick = { onEditHookTitle { it.copy(enabled = true, text = option) } },
                                label = {
                                    Text(
                                        text = option,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                    )
                                },
                            )
                        }
                    }
                }
            }

            if (config.enabled) {
                val textFieldBringIntoViewRequester = remember { BringIntoViewRequester() }
                var isTextFieldFocused by remember { mutableStateOf(false) }

                LaunchedEffect(isTextFieldFocused) {
                    if (isTextFieldFocused) {
                        delay(220.milliseconds)
                        textFieldBringIntoViewRequester.bringIntoView()
                    }
                }
                LaunchedEffect(config.text.count { it == '\n' }) {
                    if (isTextFieldFocused) {
                        textFieldBringIntoViewRequester.bringIntoView()
                    }
                }

                OutlinedTextField(
                    value = config.text,
                    onValueChange = onUpdateText,
                    label = { Text("Hook title text") },
                    placeholder = { Text("e.g. STOP DOING THIS") },
                    singleLine = false,
                    maxLines = if (config.layoutMode == HookTitleLayoutMode.WORD_STACK) 4 else 2,
                    supportingText = if (isTextFieldFocused) {
                        {
                            Text(
                                text = if (config.layoutMode == HookTitleLayoutMode.WORD_STACK) {
                                    "${config.text.length}/${HookTitleConfig.MAX_CHARS} • Each word fills width (Enter groups words)"
                                } else {
                                    "${config.text.length}/${HookTitleConfig.MAX_CHARS} • Bold 3D title"
                                },
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    } else {
                        null
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewRequester(textFieldBringIntoViewRequester)
                        .onFocusChanged { focusState ->
                            isTextFieldFocused = focusState.isFocused
                        },
                )

                // Always-visible 1-tap flagship feature strip so Behind Person, Surface Snap,
                // Room Lighting, and Sound FX are never hidden inside collapsed accordions.
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                        item(key = "quick_behind_person") {
                            FilterChip(
                                selected = config.placeBehindPerson,
                                onClick = onToggleBehindPerson,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Layers,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = {
                                    Text(
                                        text = if (config.placeBehindPerson) "Behind Person ✓" else "Behind Person",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (config.placeBehindPerson) FontWeight.Bold else FontWeight.Medium,
                                    )
                                },
                            )
                        }
                        item(key = "quick_snap_surface") {
                            FilterChip(
                                selected = config.isHorizonAligned,
                                onClick = {
                                    if (config.isHorizonAligned) {
                                        onUpdatePosition(HookTitlePosition.UPPER)
                                    } else {
                                        onUpdatePosition(HookTitlePosition.HORIZON)
                                        activeSection = HookControlSection.POSITION
                                    }
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Straighten,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = {
                                    Text(
                                        text = if (config.isHorizonAligned) "On Surface ✓" else "Snap to Surface",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (config.isHorizonAligned) FontWeight.Bold else FontWeight.Medium,
                                    )
                                },
                            )
                        }
                        item(key = "quick_room_light") {
                            FilterChip(
                                selected = config.matchRoomLighting,
                                onClick = onToggleMatchRoomLighting,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.WbSunny,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = {
                                    Text(
                                        text = "Room Light",
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
                            )
                        }
                        item(key = "quick_sound_fx") {
                            FilterChip(
                                selected = config.soundFxEnabled,
                                onClick = onToggleSoundFx,
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (config.soundFxEnabled) {
                                            Icons.AutoMirrored.Filled.VolumeUp
                                        } else {
                                            Icons.AutoMirrored.Filled.VolumeOff
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = {
                                    Text(
                                        text = "Sound FX",
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
                            )
                        }
                }

                // First-use discovery tip (dismissible in 1 tap; auto-hides once user tries Behind Person or Surface)
                AnimatedVisibility(
                    visible = !dismissedDiscoveryTip && !config.placeBehindPerson && !config.isHorizonAligned,
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "Tip: Tap Behind Person for 3D depth cutout, or Snap to Surface to sit text on a wall or desk.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = { dismissedDiscoveryTip = true },
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Dismiss tip",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }

                // 1-Tap Quick Looks row
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "Quick looks",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(HookTitleLookPreset.entries, key = { it.name }) { preset ->
                            val isSelected = preset.matches(config)
                            Surface(
                                onClick = {
                                    onApplyPreset(preset)
                                    if (preset.entranceTransition != HookTitleEntranceTransition.SOFT_FADE &&
                                        config.trimmedText.isNotEmpty()
                                    ) {
                                        onPreviewEntranceTransition()
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
                                } else {
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                                },
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                                    },
                                ),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Text(
                                            text = preset.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            maxLines = 1,
                                        )
                                        if (preset.placeBehindPerson) {
                                            Icon(
                                                imageVector = Icons.Default.Layers,
                                                contentDescription = "Behind person",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(12.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        text = preset.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }

                // Compact 3-section segmented bar (replaces the long vertical stack & buried FX accordion)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    HookControlSection.entries.forEach { section ->
                        val isSelected = activeSection == section
                        Surface(
                            onClick = { activeSection = section },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
                            },
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                },
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 38.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = section.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                when (activeSection) {
                    HookControlSection.LOOK -> {
                        // Text style lives on its own screen (colour scheme, font, shadow tuning)
                        HookTitleStyleSummaryRow(
                            config = config,
                            onOpen = { showStyleScreen = true },
                            onOpenGallery = { showStyleGallery = true },
                        )

                        // Text size presets + on-demand slider dock
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "Text size",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        text = "${(config.fontSizeScale * 100f).roundToInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                AdjustUnderPreviewPill(
                                    label = if (isSizeAdjustOpen) "Done" else "Fine-tune",
                                    isActive = isSizeAdjustOpen,
                                    onClick = onToggleSizeAdjust,
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                HookTitleConfig.SIZE_PRESETS.forEach { preset ->
                                    val tol = if (preset.scale >= 2.5f) 0.14f else 0.08f
                                    FilterChip(
                                        selected = abs(config.fontSizeScale - preset.scale) < tol,
                                        onClick = { onUpdateFontSizeScale(preset.scale) },
                                        label = { Text(preset.label, style = MaterialTheme.typography.labelSmall) },
                                    )
                                }
                            }
                        }

                        // Layout mode selector (Standard vs full-width Word Stack poster typography)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Layout",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                HookTitleLayoutMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = config.layoutMode == mode,
                                        onClick = { onUpdateLayoutMode(mode) },
                                        label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                                    )
                                }
                            }
                            if (config.layoutMode == HookTitleLayoutMode.WORD_STACK) {
                                Text(
                                    text = "Every word scales to span the full frame width and stacks tightly like a movie poster.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        // Style selector chips
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Effect style",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                HookTitleStyle.entries.forEach { style ->
                                    FilterChip(
                                        selected = config.style == style,
                                        onClick = { onUpdateStyle(style) },
                                        label = { Text(style.label, style = MaterialTheme.typography.labelSmall) },
                                    )
                                }
                            }
                        }

                        // Room Lighting Integration toggle
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                            border = BorderStroke(
                                1.dp,
                                if (config.matchRoomLighting) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.50f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                },
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.WbSunny,
                                    contentDescription = null,
                                    tint = if (config.matchRoomLighting) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(18.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Match room lighting",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = "Samples lamp angle, warmth, surface bounce, shadow floor & grain.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = config.matchRoomLighting,
                                    onCheckedChange = { onToggleMatchRoomLighting() },
                                )
                            }
                        }
                    }

                    HookControlSection.POSITION -> {
                        // Behind-Person 3D Depth Cutout + Cast Shadow (front and center in Position)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                            border = BorderStroke(
                                1.dp,
                                if (config.placeBehindPerson) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                },
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Layers,
                                        contentDescription = null,
                                        tint = if (config.placeBehindPerson) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Place behind person (3D depth)",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = "Live cutout preview + 30 fps masking during export.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Switch(
                                        checked = config.placeBehindPerson,
                                        onCheckedChange = { onToggleBehindPerson() },
                                    )
                                }
                                if (config.placeBehindPerson) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 18.dp, end = 10.dp, bottom = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Contrast,
                                            contentDescription = null,
                                            tint = if (config.castSubjectShadow) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Cast shadow onto letters",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Text(
                                                text = "Projects a soft directional shadow from you onto the 3D text behind you.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Switch(
                                            checked = config.castSubjectShadow,
                                            onCheckedChange = { onToggleCastSubjectShadow() },
                                        )
                                    }
                                    if (config.castSubjectShadow) {
                                        TextButton(
                                            onClick = { showStyleScreen = true },
                                            modifier = Modifier.padding(start = 10.dp),
                                        ) {
                                            Text(
                                                "Shadow direction, distance & softness ›",
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Position selector (Top, Upper Third, Center, Snap to Surface)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Placement",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                HookTitlePosition.entries.forEach { pos ->
                                    FilterChip(
                                        selected = config.position == pos,
                                        onClick = { onUpdatePosition(pos) },
                                        label = { Text(pos.label, style = MaterialTheme.typography.labelSmall) },
                                    )
                                }
                            }

                            AnimatedVisibility(visible = config.isHorizonAligned) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                    border = BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.42f),
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = "Surface / Wall line",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                if (isDetectingHorizonLines) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(12.dp),
                                                        strokeWidth = 1.8.dp,
                                                    )
                                                    Text(
                                                        text = "Detecting…",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                } else {
                                                    val tilt = config.resolvedHorizonLineTiltDeg
                                                    val persp = config.resolvedHorizonPerspectiveYawDeg
                                                    val angleSummary = if (abs(tilt) < 0.1f) {
                                                        "Level"
                                                    } else {
                                                        String.format(Locale.US, "%+.1f°", tilt)
                                                    }
                                                    val perspTag = when {
                                                        abs(persp) < 0.5f -> ""
                                                        persp > 0f -> " · Far R ${persp.roundToInt()}°"
                                                        else -> " · Far L ${abs(persp).roundToInt()}°"
                                                    }
                                                    Text(
                                                        text = "${(config.resolvedHorizonLineYFraction * 100f).roundToInt()}% · $angleSummary$perspTag",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        fontWeight = FontWeight.SemiBold,
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = "Drag the two dots on the preview, or open sliders directly under the video.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        if (detectedHorizonLines.isNotEmpty()) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                detectedHorizonLines.forEach { candidate ->
                                                    val isSelected = abs(config.resolvedHorizonLineYFraction - candidate.yFraction) < 0.025f &&
                                                        abs(config.resolvedHorizonLineTiltDeg - candidate.tiltDeg) < 1.5f
                                                    val angleTag = if (abs(candidate.tiltDeg) >= 0.5f) {
                                                        String.format(Locale.US, ", %+.1f°", candidate.tiltDeg)
                                                    } else {
                                                        ""
                                                    }
                                                    val kindTag = if (candidate.isSurfaceBand) "Surface" else candidate.label
                                                    FilterChip(
                                                        selected = isSelected,
                                                        onClick = { onSelectDetectedHorizonLine(candidate) },
                                                        label = {
                                                            Text(
                                                                "$kindTag (${(candidate.yFraction * 100f).roundToInt()}%$angleTag)",
                                                                style = MaterialTheme.typography.labelSmall,
                                                            )
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            AdjustUnderPreviewPill(
                                                label = if (isLineAdjustOpen) {
                                                    "Hide surface sliders"
                                                } else {
                                                    "Adjust height, angle & depth"
                                                },
                                                isActive = isLineAdjustOpen,
                                                onClick = onToggleLineAdjust,
                                            )
                                            val hasTilt = abs(config.resolvedHorizonLineTiltDeg) >= 0.1f
                                            val hasPersp = abs(config.resolvedHorizonPerspectiveYawDeg) >= 0.5f
                                            if (hasTilt || hasPersp) {
                                                TextButton(
                                                    onClick = {
                                                        onUpdateHorizonTilt(0f)
                                                        onUpdateHorizonPerspectiveYaw(0f)
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                    modifier = Modifier.heightIn(min = 36.dp),
                                                ) {
                                                    Text(
                                                        text = if (hasPersp) "Flat 0°" else "Level 0°",
                                                        style = MaterialTheme.typography.labelSmall,
                                                    )
                                                }
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Tucked behind wall / line",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                                Text(
                                                    text = "Off: sat on surface with cast shadow. On: clips cleanly behind an edge.",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Switch(
                                                checked = config.clipBehindHorizonLine,
                                                onCheckedChange = { onToggleClipBehindHorizon() },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HookControlSection.MOTION -> {
                        // Duration selector (2s..8s timed presets + Walk-Out collapse pill)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Duration",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                HookTitleConfig.DURATION_PRESETS_MS.forEach { durMs ->
                                    val secLabel = "${(durMs / 1000L)}s"
                                    FilterChip(
                                        selected = !config.usesWalkOutExit && config.durationMs == durMs,
                                        onClick = { onUpdateDuration(durMs) },
                                        label = { Text(secLabel, style = MaterialTheme.typography.labelSmall) },
                                    )
                                }
                                FilterChip(
                                    selected = config.usesWalkOutExit,
                                    onClick = { onSelectWalkOutExit() },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.DirectionsWalk,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    },
                                    label = { Text("Walk-Out", style = MaterialTheme.typography.labelSmall) },
                                )
                            }

                            AnimatedVisibility(visible = config.usesWalkOutExit) {
                                val safeClipMs = firstShotDurationMs.coerceAtLeast(2_500L)
                                val maxTriggerMs = (safeClipMs - 300L).coerceAtLeast(1_500L)
                                val activeTriggerMs = (config.resolveExitStartMs(safeClipMs) ?: 3_000L)
                                    .coerceIn(1_000L, maxTriggerMs)
                                val triggerSecText = String.format(Locale.US, "%.1fs", activeTriggerMs / 1000f)
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                    border = BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                if (isDetectingWalkOut) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(13.dp),
                                                        strokeWidth = 1.8.dp,
                                                    )
                                                    Text(
                                                        text = "Scanning Shot 1 for walk-out…",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                } else {
                                                    Text(
                                                        text = if (detectedWalkOutMs != null && walkOutDirection != WalkOutDirection.NONE) {
                                                            "Collapse at $triggerSecText · ${walkOutDirection.label}"
                                                        } else {
                                                            "Collapse at $triggerSecText · End of shot"
                                                        },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                            if (config.isActive) {
                                                TextButton(
                                                    onClick = onReplayWalkOutPreview,
                                                    modifier = Modifier.heightIn(min = 36.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Replay,
                                                        contentDescription = "Replay walk-out collapse",
                                                        modifier = Modifier.size(14.dp),
                                                    )
                                                    Spacer(Modifier.width(3.dp))
                                                    Text(
                                                        text = "Replay",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = "Title stays up while you speak and collapses as you walk out of scene.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        AdjustUnderPreviewPill(
                                            label = if (isWalkOutAdjustOpen) {
                                                "Hide timing slider"
                                            } else {
                                                "Adjust timing under preview"
                                            },
                                            isActive = isWalkOutAdjustOpen,
                                            onClick = onToggleWalkOutAdjust,
                                        )
                                    }
                                }
                            }
                        }

                        // Entrance animation selector
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Entrance animation",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Medium,
                                )
                                if (config.entranceTransition != HookTitleEntranceTransition.SOFT_FADE && config.isActive) {
                                    TextButton(
                                        onClick = onPreviewEntranceTransition,
                                        modifier = Modifier.heightIn(min = 36.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Replay,
                                            contentDescription = "Replay entrance animation preview",
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Spacer(Modifier.width(3.dp))
                                        Text(
                                            text = "Replay",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                HookTitleEntranceTransition.entries.forEach { transition ->
                                    FilterChip(
                                        selected = config.entranceTransition == transition,
                                        onClick = {
                                            onUpdateEntranceTransition(transition)
                                            if (transition != HookTitleEntranceTransition.SOFT_FADE) {
                                                onPreviewEntranceTransition()
                                            }
                                        },
                                        label = { Text(transition.label, style = MaterialTheme.typography.labelSmall) },
                                    )
                                }
                            }
                            if (config.entranceTransition == HookTitleEntranceTransition.DROP_IN) {
                                Text(
                                    text = "Solid 3D letters drop from above under gravity and land with a weighty bounce settle.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else if (config.entranceTransition == HookTitleEntranceTransition.WALL_SNAP) {
                                Text(
                                    text = "Solid 3D letters swing magnetically onto the room wall with a subtle weight settle.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else if (config.entranceTransition == HookTitleEntranceTransition.WORD_POP) {
                                Text(
                                    text = "Words punch onto the wall one by one in reading order with crisp 3D depth.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        // Exit animation selector
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Exit animation",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Medium,
                                )
                                if (config.exitTransition == HookTitleExitTransition.UNSTICK_DROP && config.isActive) {
                                    TextButton(
                                        onClick = onPreviewExitTransition,
                                        modifier = Modifier.heightIn(min = 36.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Replay,
                                            contentDescription = "Replay Peel & Drop preview",
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Spacer(Modifier.width(3.dp))
                                        Text(
                                            text = "Replay",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                HookTitleExitTransition.entries.forEach { transition ->
                                    FilterChip(
                                        selected = config.exitTransition == transition,
                                        onClick = {
                                            onUpdateExitTransition(transition)
                                            if (transition == HookTitleExitTransition.UNSTICK_DROP) {
                                                onPreviewExitTransition()
                                            }
                                        },
                                        label = { Text(transition.label, style = MaterialTheme.typography.labelSmall) },
                                    )
                                }
                            }
                            if (config.exitTransition == HookTitleExitTransition.UNSTICK_DROP) {
                                Text(
                                    text = "Solid 3D letters unglue one by one, tip forward, and tumble out of shot.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (config.dropMotionBlur) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                        },
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.BlurOn,
                                            contentDescription = null,
                                            tint = if (config.dropMotionBlur) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Cinematic motion blur",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Text(
                                                text = "Adds subtle 180° shutter streaks as heavy letters accelerate downward.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Switch(
                                            checked = config.dropMotionBlur,
                                            onCheckedChange = { onToggleDropMotionBlur() },
                                        )
                                    }
                                }
                            }
                        }

                        // Synced 3D Sound FX toggle
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                            border = BorderStroke(
                                1.dp,
                                if (config.soundFxEnabled) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.48f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                },
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = if (config.soundFxEnabled) {
                                        Icons.AutoMirrored.Filled.VolumeUp
                                    } else {
                                        Icons.AutoMirrored.Filled.VolumeOff
                                    },
                                    contentDescription = null,
                                    tint = if (config.soundFxEnabled) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(18.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Synced 3D sound FX",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = HookTitleSfxPlanner.describeActiveCues(config),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = config.soundFxEnabled,
                                    onCheckedChange = { onToggleSoundFx() },
                                )
                            }
                        }
                    }
                }

                if (hasWalkInLeadIn) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF16A34A).copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, Color(0xFF16A34A).copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.DirectionsWalk,
                                contentDescription = null,
                                tint = Color(0xFF22C55E),
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "Walk-in take detected — opening frame protected from silence crop.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showStyleScreen) {
        HookTitleStyleScreen(
            config = config,
            onClose = { showStyleScreen = false },
            onUpdateColor = onUpdateColor,
            onCustomColor = { showCustomColorDialog = true },
            onEdit = onEditHookTitle,
            onPickCustomPart = { customThemePart = it },
            onOpenGallery = { showStyleGallery = true },
        )
    }

    if (showStyleGallery) {
        HookTitleStyleGalleryScreen(
            config = config,
            onClose = { showStyleGallery = false },
            onEdit = onEditHookTitle,
        )
    }

    customThemePart?.let { part ->
        HookTitleCustomColorDialog(
            initialArgb = part.current(config) ?: config.textColorArgb,
            onDismiss = { customThemePart = null },
            onConfirm = { pickedArgb ->
                onEditHookTitle { part.set(it, pickedArgb) }
                customThemePart = null
            },
        )
    }

    if (showCustomColorDialog) {
        HookTitleCustomColorDialog(
            initialArgb = config.textColorArgb,
            onDismiss = { showCustomColorDialog = false },
            onConfirm = { pickedArgb ->
                onUpdateColor(pickedArgb)
                showCustomColorDialog = false
            },
        )
    }
}

@Composable
private fun HookTitleCustomColorDialog(
    initialArgb: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit,
) {
    var red by remember(initialArgb) { mutableFloatStateOf(((initialArgb shr 16) and 0xFFL).toFloat()) }
    var green by remember(initialArgb) { mutableFloatStateOf(((initialArgb shr 8) and 0xFFL).toFloat()) }
    var blue by remember(initialArgb) { mutableFloatStateOf((initialArgb and 0xFFL).toFloat()) }

    val previewColor = Color(
        red = red.roundToInt().coerceIn(0, 255),
        green = green.roundToInt().coerceIn(0, 255),
        blue = blue.roundToInt().coerceIn(0, 255),
        alpha = 255,
    )
    val previewArgb = previewColor.toArgb().toLong() and 0xFFFFFFFFL
    val hexLabel = String.format(Locale.US, "#%06X", previewArgb and 0xFFFFFFL)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom Hook Title Color") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF10141C),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "HOOK TITLE • $hexLabel",
                            color = previewColor,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
                Column {
                    Text("Red (${red.roundToInt()})", style = MaterialTheme.typography.labelSmall)
                    StudioSlider(value = red, onValueChange = { red = it }, valueRange = 0f..255f)
                }
                Column {
                    Text("Green (${green.roundToInt()})", style = MaterialTheme.typography.labelSmall)
                    StudioSlider(value = green, onValueChange = { green = it }, valueRange = 0f..255f)
                }
                Column {
                    Text("Blue (${blue.roundToInt()})", style = MaterialTheme.typography.labelSmall)
                    StudioSlider(value = blue, onValueChange = { blue = it }, valueRange = 0f..255f)
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(previewArgb) }) {
                Text("Use Color")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}


/** Editable parts of a hook-title colour scheme besides the face colour. */
internal enum class HookThemePart(val label: String) {
    SIDE("3D side"),
    OUTLINE("Outline"),
    SHADOW("Title shadow"),
    ;

    fun current(config: HookTitleConfig): Long? = when (this) {
        SIDE -> config.sideColorArgb
        OUTLINE -> config.outlineColorArgb
        SHADOW -> config.shadowColorArgb
    }

    fun set(config: HookTitleConfig, argb: Long?): HookTitleConfig = when (this) {
        SIDE -> config.copy(sideColorArgb = argb)
        OUTLINE -> config.copy(outlineColorArgb = argb)
        SHADOW -> config.copy(shadowColorArgb = argb)
    }
}

/** How dark each part's swatches are relative to the main colour palette (1 = same, 0 = black). */
private fun HookThemePart.darkFactor(): Float = when (this) {
    HookThemePart.SIDE -> 0.55f
    HookThemePart.OUTLINE -> 0.38f
    HookThemePart.SHADOW -> 0.28f
}

/** Multiplies the RGB channels of [argb] by [factor], keeping it opaque. */
internal fun darkenArgb(argb: Long, factor: Float): Long {
    fun ch(shift: Int): Long = ((((argb shr shift) and 0xFF) * factor).toInt().coerceIn(0, 255)).toLong()
    return 0xFF000000L or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
}

/**
 * Swatches for a part: first a darker version of the chosen main colour, then darker
 * versions of every main-palette colour (near-duplicates dropped).
 */
internal fun darkSwatchesFor(mainArgb: Long, factor: Float): List<Long> {
    val out = mutableListOf<Long>()
    fun near(a: Long, b: Long): Boolean {
        val dr = ((a shr 16) and 0xFF) - ((b shr 16) and 0xFF)
        val dg = ((a shr 8) and 0xFF) - ((b shr 8) and 0xFF)
        val db = (a and 0xFF) - (b and 0xFF)
        return kotlin.math.abs(dr) + kotlin.math.abs(dg) + kotlin.math.abs(db) < 18
    }
    (listOf(mainArgb) + HookTitleConfig.COLOR_SWATCHES.map { it.argb } + 0xFF000000L).forEach { argb ->
        val dark = if (argb == 0xFF000000L) argb else darkenArgb(argb, factor)
        if (out.none { near(it, dark) }) out += dark
    }
    return out
}

/** Pre-made colour combos. Shown first on the style screen. */
@Composable
private fun HookTitleSchemePicker(
    config: HookTitleConfig,
    onEdit: ((HookTitleConfig) -> HookTitleConfig) -> Unit,
) {
    val matched = HookTitleColorScheme.entries.firstOrNull { it.matches(config) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        StyleSectionLabel("Colour combos: ${matched?.label ?: "Custom"}")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(HookTitleColorScheme.entries, key = { it.key }) { scheme ->
                FilterChip(
                    selected = scheme == matched,
                    onClick = { onEdit { scheme.applyTo(it) } },
                    label = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            listOfNotNull(scheme.faceArgb, scheme.sideArgb, scheme.shadowArgb ?: scheme.outlineArgb).forEach { argb ->
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(Color(argb.toInt()))
                                        .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f), CircleShape),
                                )
                            }
                            Text(scheme.label, style = MaterialTheme.typography.labelSmall)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun StyleSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.SemiBold,
    )
}

/** Shadow, 3D side and outline colour pickers (all darker shades of the main palette), then font. */
@Composable
private fun HookTitleThemeControls(
    config: HookTitleConfig,
    onEdit: ((HookTitleConfig) -> HookTitleConfig) -> Unit,
    onPickCustom: (HookThemePart) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        listOf(HookThemePart.SHADOW, HookThemePart.SIDE, HookThemePart.OUTLINE).forEach { part ->
            ThemePartPicker(
                part = part,
                current = part.current(config),
                swatches = darkSwatchesFor(config.textColorArgb, part.darkFactor()),
                onSelect = { argb -> onEdit { part.set(it, argb) } },
                onPickCustom = { onPickCustom(part) },
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            StyleSectionLabel("Font")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(HookTitleFont.entries, key = { it.key }) { font ->
                    FilterChip(
                        selected = config.font == font,
                        onClick = { onEdit { it.copy(font = font) } },
                        label = {
                            Text(
                                text = font.label,
                                fontFamily = FontFamily(font.typeface(800)),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        },
                    )
                }
            }
        }
    }
}

/**
 * A colour swatch with a ring that stays visible on any background: a contrasting
 * outer ring (onSurface) plus a thin inner ring, and a thick primary ring + tick when selected.
 */
@Composable
private fun StyleSwatch(
    argb: Long,
    selected: Boolean,
    size: androidx.compose.ui.unit.Dp,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val ring = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .border(if (selected) 3.dp else 1.5.dp, ring, CircleShape)
            .padding(if (selected) 4.dp else 2.dp)
            .clip(CircleShape)
            .background(Color(argb.toInt()))
            .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
            .clickable(onClick = onClick),
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = contentDescription,
                tint = if (HookTitleConfig.isDarkColor(argb)) Color.White else Color(0xFF14171D),
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun ThemePartPicker(
    part: HookThemePart,
    current: Long?,
    swatches: List<Long>,
    onSelect: (Long?) -> Unit,
    onPickCustom: () -> Unit,
) {
    val label = when {
        current == null -> "Auto"
        current in swatches -> String.format(Locale.US, "#%06X", current and 0xFFFFFFL)
        else -> String.format(Locale.US, "Custom (#%06X)", current and 0xFFFFFFL)
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        StyleSectionLabel("${part.label} colour: $label")
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            item(key = "auto") {
                FilterChip(
                    selected = current == null,
                    onClick = { onSelect(null) },
                    label = { Text("Auto", style = MaterialTheme.typography.labelSmall) },
                )
            }
            items(swatches, key = { it }) { argb ->
                StyleSwatch(
                    argb = argb,
                    selected = current == argb,
                    size = 32.dp,
                    contentDescription = "${part.label} colour selected",
                    onClick = { onSelect(argb) },
                )
            }
            item(key = "custom") {
                val isCustom = current != null && current !in swatches
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(if (isCustom) Color(current!!.toInt()) else MaterialTheme.colorScheme.surfaceVariant)
                        .border(
                            if (isCustom) 3.dp else 1.5.dp,
                            if (isCustom) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                            CircleShape,
                        )
                        .clickable { onPickCustom() },
                ) {
                    Icon(
                        imageVector = Icons.Default.Palette,
                        contentDescription = "Pick custom ${part.label} colour",
                        tint = if (isCustom && HookTitleConfig.isDarkColor(current!!)) Color.White else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

private val SHADOW_DIRECTIONS: List<Pair<String, Float>> = listOf(
    "→" to 0f, "↘" to 45f, "↓" to 90f, "↙" to 135f, "←" to 180f, "↖" to 225f, "↑" to 270f, "↗" to 315f,
)

@Composable
private fun CastShadowControls(
    config: HookTitleConfig,
    onEdit: ((HookTitleConfig) -> HookTitleConfig) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 10.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = "Shadow falls toward",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item(key = "auto") {
                FilterChip(
                    selected = config.castShadowAngleDeg == null,
                    onClick = { onEdit { it.copy(castShadowAngleDeg = null) } },
                    label = { Text("Auto (light)", style = MaterialTheme.typography.labelSmall) },
                )
            }
            items(SHADOW_DIRECTIONS, key = { it.second }) { (arrow, angle) ->
                FilterChip(
                    selected = config.castShadowAngleDeg == angle,
                    onClick = { onEdit { it.copy(castShadowAngleDeg = angle) } },
                    label = { Text(arrow, style = MaterialTheme.typography.labelLarge) },
                )
            }
        }
        ShadowSlider("Darkness", config.castShadowStrength) { v -> onEdit { it.copy(castShadowStrength = v) } }
        ShadowSlider("Distance from you", config.castShadowDistance) { v -> onEdit { it.copy(castShadowDistance = v) } }
        ShadowSlider("Softness", config.castShadowSoftness) { v -> onEdit { it.copy(castShadowSoftness = v) } }
    }
}

@Composable
private fun ShadowSlider(label: String, value: Float, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "$label ${(value * 100).roundToInt()}%",
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.width(128.dp),
        )
        StudioSlider(
            value = value,
            onValueChange = { onChange(it.coerceIn(0f, 1f)) },
            valueRange = 0f..1f,
            modifier = Modifier.weight(1f),
        )
    }
}


/** One-line summary of the title's look in the main card; the editing lives on [HookTitleStyleScreen]. */
@Composable
private fun HookTitleStyleSummaryRow(config: HookTitleConfig, onOpen: () -> Unit, onOpenGallery: () -> Unit) {
    val scheme = HookTitleColorScheme.entries.firstOrNull { it.matches(config) }
    val galleryStyle = HookTitleStyleCatalog.matching(config)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onOpen() },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                listOfNotNull(config.textColorArgb, config.sideColorArgb, config.outlineColorArgb).forEach { argb ->
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(Color(argb.toInt())),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Text style",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = galleryStyle?.name
                        ?: "${scheme?.label ?: HookTitleConfig.colorNameFor(config.textColorArgb)} · ${config.font.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontFamily = FontFamily(config.font.typeface(800)),
                )
            }
            TextButton(onClick = onOpenGallery) { Text("Gallery") }
            TextButton(onClick = onOpen) { Text("Edit") }
        }
    }
}

/**
 * Full-screen text style editor: live title preview, face colour, colour scheme parts, font and
 * cast-shadow tuning — kept off the main Hook Title card so that stays uncluttered.
 */
@Composable
private fun HookTitleStyleScreen(
    config: HookTitleConfig,
    onClose: () -> Unit,
    onUpdateColor: (Long) -> Unit,
    onCustomColor: () -> Unit,
    onEdit: ((HookTitleConfig) -> HookTitleConfig) -> Unit,
    onPickCustomPart: (HookThemePart) -> Unit,
    onOpenGallery: () -> Unit,
) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Text(
                        text = "Text style",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onClose) { Text("Done") }
                }
                HookTitleStylePreview(config)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    androidx.compose.material3.OutlinedButton(
                        onClick = onOpenGallery,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Browse the style gallery") }
                    HookTitleSchemePicker(config = config, onEdit = onEdit)
                    HookTitleFaceColorPicker(config, onUpdateColor, onCustomColor)
                    HookTitleThemeControls(
                        config = config,
                        onEdit = onEdit,
                        onPickCustom = onPickCustomPart,
                    )
                    if (config.placeBehindPerson && config.castSubjectShadow) {
                        Text(
                            text = "Your shadow on the letters",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        CastShadowControls(config = config, onEdit = onEdit)
                    }
                }
            }
        }
    }
}

/** Live render of the title with the current style on a neutral backdrop. */
@Composable
private fun HookTitleStylePreview(config: HookTitleConfig) {
    val previewConfig = config.copy(enabled = true, text = config.text.ifBlank { "Your hook title" })
    val bitmap by produceState<android.graphics.Bitmap?>(initialValue = null, previewConfig) {
        value = withContext(Dispatchers.Default) {
            runCatching { HookTitleRenderer.renderBitmap(previewConfig, 1080, 1920) }.getOrNull()
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(190.dp)
            .background(
                Brush.verticalGradient(listOf(Color(0xFF6B8FB5), Color(0xFF3E5A3A), Color(0xFF3B2F25))),
            ),
        contentAlignment = Alignment.Center,
    ) {
        bitmap?.let {
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = "Title style preview",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
            )
        } ?: CircularProgressIndicator(modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun HookTitleFaceColorPicker(
    config: HookTitleConfig,
    onUpdateColor: (Long) -> Unit,
    onCustomColor: () -> Unit,
) {
    // Color picker swatches (Off-White default + curated palette + Custom RGB picker)
    val isCustomColor = HookTitleConfig.COLOR_SWATCHES.none { it.argb == config.textColorArgb }
    val colorLabel = if (isCustomColor) {
        String.format(Locale.US, "Custom (#%06X)", config.textColorArgb and 0xFFFFFFL)
    } else {
        HookTitleConfig.colorNameFor(config.textColorArgb)
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "Main colour: $colorLabel",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold,
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(HookTitleConfig.COLOR_SWATCHES, key = { it.name }) { swatch ->
                StyleSwatch(
                    argb = swatch.argb,
                    selected = config.textColorArgb == swatch.argb,
                    size = 36.dp,
                    contentDescription = "${swatch.name} selected",
                    onClick = { onUpdateColor(swatch.argb) },
                )
            }
            item(key = "custom_color_picker") {
                Surface(
                    shape = CircleShape,
                    color = if (isCustomColor) {
                        Color(config.textColorArgb.toInt())
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    border = BorderStroke(
                        width = if (isCustomColor) 2.5.dp else 1.dp,
                        color = if (isCustomColor) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline
                        },
                    ),
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable { onCustomColor() },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = "Pick custom text color",
                            tint = if (isCustomColor) {
                                if (HookTitleConfig.isDarkColor(config.textColorArgb)) {
                                    Color.White
                                } else {
                                    Color(0xFF14171D)
                                }
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}
