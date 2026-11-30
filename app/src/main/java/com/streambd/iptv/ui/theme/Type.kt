package com.streambd.iptv.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.streambd.iptv.R

/**
 * Unified PlayZ TV / StreamBD Geometric Font Family (Jost):
 * Maps every standard weight (Light through ExtraBold) cleanly to bundled Jost TTFs
 * so no composable ever falls back to system Roboto.
 */
val AppFontFamily = FontFamily(
    Font(R.font.jost_regular, FontWeight.Light),
    Font(R.font.jost_regular, FontWeight.Normal),
    Font(R.font.jost_medium, FontWeight.Medium),
    Font(R.font.jost_medium, FontWeight.SemiBold),
    Font(R.font.jost_bold, FontWeight.Bold),
    Font(R.font.jost_bold, FontWeight.ExtraBold)
)

/** Alias retained for compatibility. */
val JostFontFamily = AppFontFamily

private fun text(
    weight: FontWeight,
    size: Int,
    line: Int,
    tracking: Double = 0.0
) = TextStyle(
    fontFamily = AppFontFamily,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking.sp
)

val Typography = Typography(
    displayLarge   = text(FontWeight.Bold, 48, 54, -0.4),
    displayMedium  = text(FontWeight.Bold, 40, 46, -0.3),
    displaySmall   = text(FontWeight.Bold, 32, 38, -0.25),
    headlineLarge  = text(FontWeight.Bold, 28, 34, -0.2),
    headlineMedium = text(FontWeight.Bold, 24, 30, -0.15),
    headlineSmall  = text(FontWeight.SemiBold, 21, 27, -0.1),
    titleLarge     = text(FontWeight.SemiBold, 19, 25, 0.0),
    titleMedium    = text(FontWeight.SemiBold, 16, 22, 0.0),
    titleSmall     = text(FontWeight.SemiBold, 14, 20, 0.05),
    bodyLarge      = text(FontWeight.Normal, 15, 22, 0.0),
    bodyMedium     = text(FontWeight.Normal, 14, 20, 0.0),
    bodySmall      = text(FontWeight.Normal, 12, 17, 0.05),
    labelLarge     = text(FontWeight.SemiBold, 14, 20, 0.1),
    labelMedium    = text(FontWeight.Medium, 12, 16, 0.15),
    labelSmall     = text(FontWeight.Medium, 11, 14, 0.2)
)
