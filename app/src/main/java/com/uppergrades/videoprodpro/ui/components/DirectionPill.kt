package com.uppergrades.videoprodpro.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.uppergrades.videoprodpro.ui.theme.DirectionTagStyle
import com.uppergrades.videoprodpro.ui.theme.ProdProTheme

enum class Direction { START, CUE, END, ZOOM }

/**
 * Brand direction pill: semantic tint fill + 1.5dp border + uppercase keyword, instruction in ink.
 * Always keep the order START, CUE, END, ZOOM wherever multiple directions appear together.
 */
@Composable
fun DirectionPill(
    direction: Direction,
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    maxLines: Int = Int.MAX_VALUE,
) {
    val c = ProdProTheme.colors
    val (hue, tint) = when (direction) {
        Direction.START -> c.dirStart to c.dirStartTint
        Direction.CUE -> c.dirCue to c.dirCueTint
        Direction.END -> c.dirEnd to c.dirEndTint
        Direction.ZOOM -> c.dirZoom to c.dirZoomTint
    }
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = tint,
        border = BorderStroke(1.5.dp, hue),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = hue,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = direction.name,
                style = DirectionTagStyle,
                color = hue,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
