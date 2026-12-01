package com.uppergrades.videoprodpro.wear.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme

private val WearStudioColorScheme = ColorScheme(
    primary = Color(0xFF56C2FF),
    primaryDim = Color(0xFF39A7E6),
    primaryContainer = Color(0xFF0F3B57),
    onPrimary = Color(0xFF002538),
    onPrimaryContainer = Color(0xFFD1EEFF),
    secondary = Color(0xFFFFB74D),
    secondaryDim = Color(0xFFE09A32),
    secondaryContainer = Color(0xFF4A2E00),
    onSecondary = Color(0xFF2E1A00),
    onSecondaryContainer = Color(0xFFFFE0B2),
    tertiary = Color(0xFF4ADE80),
    tertiaryDim = Color(0xFF2EC266),
    tertiaryContainer = Color(0xFF0C3A1E),
    onTertiary = Color(0xFF002910),
    onTertiaryContainer = Color(0xFFC8FAD9),
    surfaceContainerLow = Color(0xFF141821),
    surfaceContainer = Color(0xFF1A1F2B),
    surfaceContainerHigh = Color(0xFF242B3B),
    onSurface = Color(0xFFF2F4F8),
    onSurfaceVariant = Color(0xFFB3BCCB),
    outline = Color(0xFF4A556E),
    outlineVariant = Color(0xFF2F374A),
    background = Color.Black,
    onBackground = Color(0xFFF2F4F8),
    error = Color(0xFFFF3B4E),
    errorDim = Color(0xFFD92B3E),
    errorContainer = Color(0xFF5A0E17),
    onError = Color.White,
    onErrorContainer = Color(0xFFFFD8DC),
)

@Composable
fun VideoProdProWearTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = WearStudioColorScheme,
        content = content,
    )
}
