package com.uppergrades.videoprodpro.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

// Brand decision: the Android app keeps Roboto (system default) so it feels native.
// Manrope/Inter are for the website and marketing only. Do NOT bundle new fonts.
private val App = FontFamily.Default

val ProdProTypography = Typography(
    headlineLarge  = TextStyle(fontFamily = App, fontWeight = FontWeight.Bold,     fontSize = 32.sp, lineHeight = 38.sp),
    headlineMedium = TextStyle(fontFamily = App, fontWeight = FontWeight.Bold,     fontSize = 28.sp, lineHeight = 34.sp), // screen titles
    titleLarge     = TextStyle(fontFamily = App, fontWeight = FontWeight.Bold,     fontSize = 22.sp, lineHeight = 28.sp), // card titles
    titleMedium    = TextStyle(fontFamily = App, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp),
    titleSmall     = TextStyle(fontFamily = App, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp), // section headings inside cards
    bodyLarge      = TextStyle(fontFamily = App, fontWeight = FontWeight.Normal,   fontSize = 17.sp, lineHeight = 25.sp), // script text on cards
    bodyMedium     = TextStyle(fontFamily = App, fontWeight = FontWeight.Normal,   fontSize = 15.sp, lineHeight = 22.sp),
    bodySmall      = TextStyle(fontFamily = App, fontWeight = FontWeight.Normal,   fontSize = 14.sp, lineHeight = 20.sp), // setting names (semi-bold) and explanations
    labelLarge     = TextStyle(fontFamily = App, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 20.sp), // buttons
    labelMedium    = TextStyle(fontFamily = App, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp), // chips, meta
    labelSmall     = TextStyle(fontFamily = App, fontWeight = FontWeight.Normal,   fontSize = 13.sp, lineHeight = 18.sp), // small help text and meta
)

/** START / CUE / END / ZOOM keywords only. Too heavy for help text: use labelSmall or bodySmall there. */
val DirectionTagStyle = TextStyle(fontFamily = App, fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 16.sp, letterSpacing = 0.04.em)

/** Teleprompter copy. Never below 24.sp on a phone. */
val PrompterTextStyle = TextStyle(fontFamily = App, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, lineHeight = 40.sp)
