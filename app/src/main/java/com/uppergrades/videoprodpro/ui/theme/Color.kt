package com.uppergrades.videoprodpro.ui.theme

import androidx.compose.ui.graphics.Color

// Prod Pro brand colours. Source of truth: brand/tokens.json.
// "Studio" = dark theme (the app's default). "Daylight" = light theme.

// Surfaces
val ProdBg            = Color(0xFF0E1117) // screen background
val ProdSurface       = Color(0xFF171C24) // cards, sheets
val ProdSurfaceRaised = Color(0xFF1F2733) // bottom bars, inputs
val ProdLine          = Color(0xFF2C3644) // card borders, outline buttons
val ProdLineSoft      = Color(0xFF3A4658) // dividers, chip outlines
val ProdOutline       = Color(0xFF6B7D94) // text boxes and outline buttons: at least 3:1 on every surface
val ProdInk           = Color(0xFFF2F5F9) // primary text
val ProdInkMuted      = Color(0xFF9AA6B6) // secondary text / meta

// Brand
val ProdSky      = Color(0xFF5BC4FF) // the ONE forward action per screen (Film, Assemble, Create scene)
val ProdOnSky    = Color(0xFF04263D) // text/icons on sky
val ProdSkyDeep  = Color(0xFF12395A) // quiet sky container (SHOT n/3 badge, + button)
val ProdTake     = Color(0xFF4A3200) // takes / selected chip fill
val ProdOnTake   = Color(0xFFFFD9A0) // text on take
val ProdRec      = Color(0xFFFF3B5C) // recording + destructive ONLY
val ProdRecInk   = Color(0xFFFF5C77) // red used as text (timer)

// Direction colours (semantic: only for these meanings)
val DirStart     = Color(0xFFF5B82E)
val DirStartTint = Color(0xFF2A2108)
val DirCue       = Color(0xFFD39BF0)
val DirCueTint   = Color(0xFF261A2E)
val DirEnd       = Color(0xFF2EC4D6)
val DirEndTint   = Color(0xFF0C2A2F)
val DirZoom      = Color(0xFF3DD68C)
val DirZoomTint  = Color(0xFF0F2A1E) // also success
val BestTake     = Color(0xFFF5B82E)

// Daylight (light theme) variants
object Daylight {
    val Bg = Color(0xFFF6F8FB)
    val Surface = Color(0xFFFFFFFF)
    val SurfaceRaised = Color(0xFFEEF2F7)
    val Line = Color(0xFFD5DCE6)
    val Outline = Color(0xFF75839A)
    val Ink = Color(0xFF0E1117)
    val InkMuted = Color(0xFF4F5B6B)
    val SkyInk = Color(0xFF0A6FA8)
    val SkyDeep = Color(0xFFDCEFFC)
    val Take = Color(0xFFFCE9C7)
    val OnTake = Color(0xFF5A3B00)
    val RecInk = Color(0xFFC8102E)
    val DirStart = Color(0xFF8A5A00)
    val DirStartTint = Color(0xFFFDF3DC)
    val DirCue = Color(0xFF7B3FA0)
    val DirCueTint = Color(0xFFF4E8FA)
    val DirEnd = Color(0xFF00788A)
    val DirEndTint = Color(0xFFDDF5F8)
    val DirZoom = Color(0xFF12784A)
    val DirZoomTint = Color(0xFFDEF6EA)
}

// Compatibility aliases mapped directly to Prod Pro brand tokens
val StudioBackground = ProdBg
val StudioSurface = ProdSurface
val StudioSurfaceVariant = ProdSurfaceRaised
val StudioPrimary = ProdSky
val StudioOnPrimary = ProdOnSky
val StudioSecondary = ProdOnTake
val StudioTertiary = DirZoom
val StudioRecordRed = ProdRec
val DirectionStartAmber = DirStart
val DirectionEndCyan = DirEnd
val DirectionCueViolet = DirCue
