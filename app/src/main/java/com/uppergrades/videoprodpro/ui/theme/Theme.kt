package com.uppergrades.videoprodpro.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

private val StudioScheme = darkColorScheme(
    primary = ProdSky,
    onPrimary = ProdOnSky,
    primaryContainer = ProdSkyDeep,
    onPrimaryContainer = ProdSky,
    secondary = ProdOnTake,
    onSecondary = ProdTake,
    secondaryContainer = ProdTake,
    onSecondaryContainer = ProdOnTake,
    tertiary = DirZoom,
    onTertiary = ProdBg,
    tertiaryContainer = DirZoomTint,
    onTertiaryContainer = DirZoom,
    error = ProdRec,
    onError = Color.White,
    background = ProdBg,
    onBackground = ProdInk,
    surface = ProdSurface,
    onSurface = ProdInk,
    surfaceVariant = ProdSurfaceRaised,
    onSurfaceVariant = ProdInkMuted,
    surfaceContainerLowest = ProdBg,
    surfaceContainerLow = ProdSurface,
    surfaceContainer = ProdSurface,
    surfaceContainerHigh = ProdSurfaceRaised,
    surfaceContainerHighest = ProdSurfaceRaised,
    outline = ProdOutline,
    outlineVariant = ProdLineSoft,
)

private val DaylightScheme = lightColorScheme(
    primary = Daylight.SkyInk,
    onPrimary = Color.White,
    primaryContainer = Daylight.SkyDeep,
    onPrimaryContainer = Daylight.SkyInk,
    secondary = Daylight.OnTake,
    onSecondary = Color.White,
    secondaryContainer = Daylight.Take,
    onSecondaryContainer = Daylight.OnTake,
    tertiary = Daylight.DirZoom,
    onTertiary = Color.White,
    error = Daylight.RecInk,
    onError = Color.White,
    background = Daylight.Bg,
    onBackground = Daylight.Ink,
    surface = Daylight.Surface,
    onSurface = Daylight.Ink,
    surfaceVariant = Daylight.SurfaceRaised,
    onSurfaceVariant = Daylight.InkMuted,
    surfaceContainerLowest = Daylight.Bg,
    surfaceContainerLow = Daylight.Surface,
    surfaceContainer = Daylight.Surface,
    surfaceContainerHigh = Daylight.SurfaceRaised,
    surfaceContainerHighest = Daylight.SurfaceRaised,
    outline = Daylight.Outline,
    outlineVariant = Daylight.Line,
)

/** Brand colours Material 3 has no slot for. Use via ProdProTheme.colors.dirStart etc. */
@Immutable
data class ProdProColors(
    val dirStart: Color,
    val dirStartTint: Color,
    val dirCue: Color,
    val dirCueTint: Color,
    val dirEnd: Color,
    val dirEndTint: Color,
    val dirZoom: Color,
    val dirZoomTint: Color,
    val take: Color,
    val onTake: Color,
    val rec: Color,
    val recInk: Color,
    val bestTake: Color,
    val line: Color,
    val inkMuted: Color,
)

private val StudioExtra = ProdProColors(
    dirStart = DirStart,
    dirStartTint = DirStartTint,
    dirCue = DirCue,
    dirCueTint = DirCueTint,
    dirEnd = DirEnd,
    dirEndTint = DirEndTint,
    dirZoom = DirZoom,
    dirZoomTint = DirZoomTint,
    take = ProdTake,
    onTake = ProdOnTake,
    rec = ProdRec,
    recInk = ProdRecInk,
    bestTake = BestTake,
    line = ProdLine,
    inkMuted = ProdInkMuted,
)

private val DaylightExtra = ProdProColors(
    dirStart = Daylight.DirStart,
    dirStartTint = Daylight.DirStartTint,
    dirCue = Daylight.DirCue,
    dirCueTint = Daylight.DirCueTint,
    dirEnd = Daylight.DirEnd,
    dirEndTint = Daylight.DirEndTint,
    dirZoom = Daylight.DirZoom,
    dirZoomTint = Daylight.DirZoomTint,
    take = Daylight.Take,
    onTake = Daylight.OnTake,
    rec = ProdRec,
    recInk = Daylight.RecInk,
    bestTake = Daylight.DirStart,
    line = Daylight.Line,
    inkMuted = Daylight.InkMuted,
)

val LocalProdProColors = staticCompositionLocalOf { StudioExtra }

/**
 * Prod Pro theme. The app is dark-first: default darkTheme = true regardless of system,
 * matching the shipping UI. Dynamic colour (Material You) is deliberately OFF so brand colours stay fixed.
 */
@Composable
fun ProdProTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalProdProColors provides if (darkTheme) StudioExtra else DaylightExtra,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) StudioScheme else DaylightScheme,
            typography = ProdProTypography,
            shapes = ProdProShapes,
            content = content,
        )
    }
}

object ProdProTheme {
    val colors: ProdProColors
        @Composable get() = LocalProdProColors.current
}
