package com.uppergrades.videoprodpro.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

// Material 3 paints empty slider and progress tracks with secondaryContainer, which is this app's
// "take" (chosen) colour, so an unfilled track looks selected. Use these wrappers instead of the
// Material versions so empty tracks stay neutral.

@Composable
private fun studioSliderColors(): SliderColors = SliderDefaults.colors(
    inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant,
)

@Composable
fun StudioSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    Slider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        valueRange = valueRange,
        steps = steps,
        onValueChangeFinished = onValueChangeFinished,
        colors = studioSliderColors(),
    )
}

@Composable
fun StudioRangeSlider(
    value: ClosedFloatingPointRange<Float>,
    onValueChange: (ClosedFloatingPointRange<Float>) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    RangeSlider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        valueRange = valueRange,
        steps = steps,
        onValueChangeFinished = onValueChangeFinished,
        colors = studioSliderColors(),
    )
}

/** Progress with a known fraction. */
@Composable
fun StudioProgressBar(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.outlineVariant,
) {
    LinearProgressIndicator(
        progress = progress,
        modifier = modifier,
        color = color,
        trackColor = trackColor,
    )
}

/**
 * Progress that fills to its new value. The last value shown is saved, so coming back from filming
 * a shot plays the fill instead of opening on the finished bar.
 */
@Composable
fun StudioAnimatedProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    var lastShown by rememberSaveable { mutableFloatStateOf(progress) }
    val shown = remember { Animatable(lastShown) }
    LaunchedEffect(progress) {
        lastShown = progress
        shown.animateTo(progress, tween(durationMillis = 500, delayMillis = 200))
    }
    StudioProgressBar(
        progress = { shown.value },
        modifier = modifier,
        color = color,
    )
}

/** Progress with no known end, such as a download that is still starting. */
@Composable
fun StudioIndeterminateProgressBar(modifier: Modifier = Modifier) {
    LinearProgressIndicator(
        modifier = modifier,
        color = MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.outlineVariant,
    )
}

/** Text box colours: a filled box with a clear outline, so it reads as somewhere to type. */
@Composable
fun studioFieldColors(
    containerColor: Color = MaterialTheme.colorScheme.surface,
): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = containerColor,
    unfocusedContainerColor = containerColor,
    disabledContainerColor = containerColor,
)

/** Outlined button at full touch size, for secondary actions and pick-one options. */
@Composable
fun StudioActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isSelected: Boolean? = null,
    icon: ImageVector? = null,
) {
    val colors = MaterialTheme.colorScheme
    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = 48.dp)
            .semantics { if (isSelected != null) selected = isSelected },
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            1.dp,
            when {
                isSelected == true -> colors.secondary
                enabled -> colors.outline
                else -> colors.outlineVariant
            },
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (isSelected == true) colors.secondaryContainer else Color.Transparent,
            contentColor = if (isSelected == true) colors.onSecondaryContainer else colors.onSurface,
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

/** Asks before unsaved work is thrown away. */
@Composable
fun DiscardChangesDialog(
    title: String,
    message: String,
    discardLabel: String,
    keepLabel: String,
    onDiscard: () -> Unit,
    onKeep: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onKeep,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onKeep) { Text(keepLabel) } },
        dismissButton = {
            TextButton(onClick = onDiscard) {
                Text(discardLabel, color = MaterialTheme.colorScheme.error)
            }
        },
    )
}
