package com.uppergrades.videoprodpro.ui.scenes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.uppergrades.videoprodpro.domain.DetectedHorizontalLine
import com.uppergrades.videoprodpro.domain.HookTitleConfig
import com.uppergrades.videoprodpro.domain.HookTitleEntranceTransition
import com.uppergrades.videoprodpro.domain.HookTitleExitTransition
import com.uppergrades.videoprodpro.domain.HookTitleLayoutMode
import com.uppergrades.videoprodpro.domain.HookTitleLookPreset
import com.uppergrades.videoprodpro.domain.HookTitlePosition
import com.uppergrades.videoprodpro.domain.HookTitleStyle
import com.uppergrades.videoprodpro.domain.WalkOutDirection
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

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
    onUpdateStyle: (HookTitleStyle) -> Unit,
    onUpdateLayoutMode: (HookTitleLayoutMode) -> Unit = {},
    onUpdatePosition: (HookTitlePosition) -> Unit,
    onSelectDetectedHorizonLine: (DetectedHorizontalLine) -> Unit = {},
    onUpdateHorizonY: (Float) -> Unit = {},
    onUpdateHorizonTilt: (Float) -> Unit = {},
    onToggleClipBehindHorizon: () -> Unit = {},
    onUpdateDuration: (Long) -> Unit,
    onSelectWalkOutExit: () -> Unit = {},
    onUpdateWalkOutTriggerMs: (Long) -> Unit = {},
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
    proBadge: (@Composable () -> Unit)? = null,
) {
    var showCustomColorDialog by remember { mutableStateOf(false) }
    var showAdvancedFx by remember { mutableStateOf(false) }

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
                    Text(
                        text = if (hasStudioPolishPro) {
                            "Large high-contrast sans-serif title at the start of Shot 1 with 3D depth."
                        } else {
                            "Preview a 3D high-contrast opening hook title live. Export with VideoCrew Pro."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = config.enabled,
                    onCheckedChange = { onToggleEnabled() },
                )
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
                    supportingText = {
                        Text(
                            text = if (config.layoutMode == HookTitleLayoutMode.WORD_STACK) {
                                "${config.text.length}/${HookTitleConfig.MAX_CHARS} • Each word fills width (Enter groups words)"
                            } else {
                                "${config.text.length}/${HookTitleConfig.MAX_CHARS} • Sans-serif bold"
                            },
                            style = MaterialTheme.typography.labelSmall,
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewRequester(textFieldBringIntoViewRequester)
                        .onFocusChanged { focusState ->
                            isTextFieldFocused = focusState.isFocused
                        },
                )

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

                // Color picker swatches (Off-White default + curated palette + Custom RGB picker)
                val isCustomColor = HookTitleConfig.COLOR_SWATCHES.none { it.argb == config.textColorArgb }
                val colorLabel = if (isCustomColor) {
                    String.format(Locale.US, "Custom (#%06X)", config.textColorArgb and 0xFFFFFFL)
                } else {
                    HookTitleConfig.colorNameFor(config.textColorArgb)
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Text color: $colorLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium,
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        items(HookTitleConfig.COLOR_SWATCHES, key = { it.name }) { swatch ->
                            val isSelected = config.textColorArgb == swatch.argb
                            val swatchColor = Color(swatch.argb.toInt())
                            val isDarkSwatch = HookTitleConfig.isDarkColor(swatch.argb)
                            Surface(
                                shape = CircleShape,
                                color = swatchColor,
                                border = BorderStroke(
                                    width = if (isSelected) 2.5.dp else 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                                    },
                                ),
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .clickable { onUpdateColor(swatch.argb) },
                            ) {
                                if (isSelected) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "${swatch.name} selected",
                                            tint = if (isDarkSwatch) Color.White else Color(0xFF14171D),
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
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
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .clickable { showCustomColorDialog = true },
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

                // Text size presets (Normal -> Big -> Huge -> Chunky -> Massive -> Gigantic 400%) + slider
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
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
                    Slider(
                        value = config.fontSizeScale.coerceIn(
                            HookTitleConfig.MIN_FONT_SIZE_SCALE,
                            HookTitleConfig.MAX_FONT_SIZE_SCALE,
                        ),
                        onValueChange = { onUpdateFontSizeScale(it) },
                        valueRange = HookTitleConfig.MIN_FONT_SIZE_SCALE..HookTitleConfig.MAX_FONT_SIZE_SCALE,
                        modifier = Modifier.fillMaxWidth(),
                    )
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

                // Position selector (Top, Upper Third, Center, Snap to Line / Horizon)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Position",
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
                                        text = "Horizon / Wall line",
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
                                            Text(
                                                text = "${(config.resolvedHorizonLineYFraction * 100f).roundToInt()}% down",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    }
                                }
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
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    TextButton(
                                        onClick = { onUpdateHorizonY(config.resolvedHorizonLineYFraction - 0.01f) },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                        modifier = Modifier.height(28.dp),
                                    ) {
                                        Text("Up", style = MaterialTheme.typography.labelSmall)
                                    }
                                    Slider(
                                        value = config.resolvedHorizonLineYFraction,
                                        onValueChange = { onUpdateHorizonY(it) },
                                        valueRange = HookTitleConfig.MIN_HORIZON_Y_FRACTION..HookTitleConfig.MAX_HORIZON_Y_FRACTION,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(
                                        onClick = { onUpdateHorizonY(config.resolvedHorizonLineYFraction + 0.01f) },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                        modifier = Modifier.height(28.dp),
                                    ) {
                                        Text("Down", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Surface angle",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        val tilt = config.resolvedHorizonLineTiltDeg
                                        Text(
                                            text = if (abs(tilt) < 0.1f) {
                                                "Level 0°"
                                            } else {
                                                String.format(Locale.US, "%+.1f°", tilt)
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        if (abs(tilt) >= 0.1f) {
                                            TextButton(
                                                onClick = { onUpdateHorizonTilt(0f) },
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                                modifier = Modifier.height(24.dp),
                                            ) {
                                                Text("Level", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    TextButton(
                                        onClick = { onUpdateHorizonTilt(config.resolvedHorizonLineTiltDeg - 0.5f) },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                        modifier = Modifier.height(28.dp),
                                    ) {
                                        Text("-0.5°", style = MaterialTheme.typography.labelSmall)
                                    }
                                    Slider(
                                        value = config.resolvedHorizonLineTiltDeg,
                                        onValueChange = { onUpdateHorizonTilt(it) },
                                        valueRange = HookTitleConfig.MIN_HORIZON_TILT_DEG..HookTitleConfig.MAX_HORIZON_TILT_DEG,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(
                                        onClick = { onUpdateHorizonTilt(config.resolvedHorizonLineTiltDeg + 0.5f) },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                        modifier = Modifier.height(28.dp),
                                    ) {
                                        Text("+0.5°", style = MaterialTheme.typography.labelSmall)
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
                                            text = "Off: sat on surface with contact shadow. On: clips cleanly behind a wall.",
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
                                            modifier = Modifier.height(28.dp),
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
                                Slider(
                                    value = activeTriggerMs.toFloat(),
                                    onValueChange = { onUpdateWalkOutTriggerMs(it.roundToInt().toLong()) },
                                    valueRange = 1_000f..maxTriggerMs.toFloat().coerceAtLeast(1_500f),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }

                // Collapsible "Motion, Depth & Lighting FX" section so the Hook tab stays sleek & scannable
                val fxSummary = remember(
                    config.entranceTransition,
                    config.exitTransition,
                    config.dropMotionBlur,
                    config.placeBehindPerson,
                    config.castSubjectShadow,
                    config.matchRoomLighting,
                ) {
                    buildList {
                        if (config.placeBehindPerson) {
                            add(if (config.castSubjectShadow) "Behind Person + Shadow" else "Behind Person")
                        }
                        if (config.matchRoomLighting) add("Room Light")
                        if (config.entranceTransition != HookTitleEntranceTransition.SOFT_FADE) {
                            add(config.entranceTransition.label)
                        }
                        if (config.exitTransition != HookTitleExitTransition.FADE) {
                            add(config.exitTransition.label)
                        }
                    }.ifEmpty { listOf("Soft Fade · Standard") }.joinToString(" · ")
                }
                val hasAnimatedMotion = config.isActive && (
                    config.entranceTransition != HookTitleEntranceTransition.SOFT_FADE ||
                        config.exitTransition == HookTitleExitTransition.UNSTICK_DROP
                    )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                    border = BorderStroke(
                        1.dp,
                        if (showAdvancedFx || config.placeBehindPerson || config.exitTransition == HookTitleExitTransition.UNSTICK_DROP) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.48f)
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
                                .clickable { showAdvancedFx = !showAdvancedFx }
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(17.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Motion, Depth & Lighting FX",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = fxSummary,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (!showAdvancedFx && hasAnimatedMotion) {
                                IconButton(
                                    onClick = {
                                        if (config.entranceTransition != HookTitleEntranceTransition.SOFT_FADE) {
                                            onPreviewEntranceTransition()
                                        } else {
                                            onPreviewExitTransition()
                                        }
                                    },
                                    modifier = Modifier.size(30.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Replay,
                                        contentDescription = "Replay 3D animation preview",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                            Icon(
                                imageVector = if (showAdvancedFx) {
                                    Icons.Default.ExpandLess
                                } else {
                                    Icons.Default.ExpandMore
                                },
                                contentDescription = if (showAdvancedFx) "Collapse FX options" else "Expand FX options",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        AnimatedVisibility(visible = showAdvancedFx) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                // Behind-Person 3D Depth Cutout + Cast Shadow
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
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
                                                    text = "Live cutout preview + frame-accurate masking during export.",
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
                                                        text = "Projects a soft directional shadow from your silhouette onto the 3D text behind you.",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                Switch(
                                                    checked = config.castSubjectShadow,
                                                    onCheckedChange = { onToggleCastSubjectShadow() },
                                                )
                                            }
                                        }
                                    }
                                }

                                // Automatic Room Lighting Integration toggle
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (config.matchRoomLighting) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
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
                                                text = "Samples your room's lamp angle, warmth, wall bounce, shadow floor, light-wrap & grain.",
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
                                                modifier = Modifier.height(28.dp),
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
                                                modifier = Modifier.height(28.dp),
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
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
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
                    Slider(value = red, onValueChange = { red = it }, valueRange = 0f..255f)
                }
                Column {
                    Text("Green (${green.roundToInt()})", style = MaterialTheme.typography.labelSmall)
                    Slider(value = green, onValueChange = { green = it }, valueRange = 0f..255f)
                }
                Column {
                    Text("Blue (${blue.roundToInt()})", style = MaterialTheme.typography.labelSmall)
                    Slider(value = blue, onValueChange = { blue = it }, valueRange = 0f..255f)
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
