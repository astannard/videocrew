package com.uppergrades.videoprodpro.wear.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme

// Prod Pro Wear OS Material 3 theme.
// True black background saves OLED power; primary sky #5BC4FF, rec red #FF3B5C, surface #171C24.
private val WearStudioColorScheme = ColorScheme(
    primary = Color(0xFF5BC4FF),
    primaryDim = Color(0xFF39A7E6),
    primaryContainer = Color(0xFF12395A),
    onPrimary = Color(0xFF04263D),
    onPrimaryContainer = Color(0xFF5BC4FF),
    secondary = Color(0xFFFFD9A0),
    secondaryDim = Color(0xFFE5BD82),
    secondaryContainer = Color(0xFF4A3200),
    onSecondary = Color(0xFF4A3200),
    onSecondaryContainer = Color(0xFFFFD9A0),
    tertiary = Color(0xFF3DD68C),
    tertiaryDim = Color(0xFF28B572),
    tertiaryContainer = Color(0xFF0F2A1E),
    onTertiary = Color(0xFF0E1117),
    onTertiaryContainer = Color(0xFF3DD68C),
    surfaceContainerLow = Color(0xFF12161D),
    surfaceContainer = Color(0xFF171C24),
    surfaceContainerHigh = Color(0xFF1F2733),
    onSurface = Color(0xFFF2F5F9),
    onSurfaceVariant = Color(0xFF9AA6B6),
    outline = Color(0xFF2C3644),
    outlineVariant = Color(0xFF1F2733),
    background = Color.Black,
    onBackground = Color(0xFFF2F5F9),
    error = Color(0xFFFF3B5C),
    errorDim = Color(0xFFD92B4A),
    errorContainer = Color(0xFF5A0E1B),
    onError = Color.White,
    onErrorContainer = Color(0xFFFFD8DF),
)

@Composable
fun ProdProWearTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = WearStudioColorScheme,
        content = content,
    )
}
