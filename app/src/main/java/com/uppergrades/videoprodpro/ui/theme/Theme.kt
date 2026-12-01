package com.uppergrades.videoprodpro.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val StudioBackground = Color(0xFF0E1015)
val StudioSurface = Color(0xFF171B24)
val StudioSurfaceVariant = Color(0xFF222836)
val StudioPrimary = Color(0xFF56C2FF)
val StudioOnPrimary = Color(0xFF002538)
val StudioSecondary = Color(0xFFFFB74D)
val StudioTertiary = Color(0xFF4ADE80)
val StudioRecordRed = Color(0xFFFF3B4E)
val DirectionStartAmber = Color(0xFFFFB300)
val DirectionEndCyan = Color(0xFF26C6DA)
val DirectionCueViolet = Color(0xFFCE93D8)

private val StudioColorScheme = darkColorScheme(
    primary = StudioPrimary,
    onPrimary = StudioOnPrimary,
    primaryContainer = Color(0xFF0F3B57),
    onPrimaryContainer = Color(0xFFD1EEFF),
    secondary = StudioSecondary,
    onSecondary = Color(0xFF2E1A00),
    secondaryContainer = Color(0xFF4A2E00),
    onSecondaryContainer = Color(0xFFFFE0B2),
    tertiary = StudioTertiary,
    onTertiary = Color(0xFF002910),
    background = StudioBackground,
    onBackground = Color(0xFFF2F4F8),
    surface = StudioSurface,
    onSurface = Color(0xFFF2F4F8),
    surfaceVariant = StudioSurfaceVariant,
    onSurfaceVariant = Color(0xFFB3BCCB),
    outline = Color(0xFF394256),
    error = StudioRecordRed,
    onError = Color.White,
)

@Composable
fun VideoProdProTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StudioColorScheme,
        content = content,
    )
}
