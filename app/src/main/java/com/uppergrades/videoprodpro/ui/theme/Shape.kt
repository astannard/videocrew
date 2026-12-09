package com.uppergrades.videoprodpro.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val ProdProShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),  // chips, direction pills, SHOT badges
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(16.dp),     // direction banners, inputs, plan cards
    large = RoundedCornerShape(24.dp),      // scene + shot cards, bottom sheets
    extraLarge = RoundedCornerShape(28.dp),
)

/** Buttons are always full pills. */
val PillShape = CircleShape

object ProdSpace {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}
