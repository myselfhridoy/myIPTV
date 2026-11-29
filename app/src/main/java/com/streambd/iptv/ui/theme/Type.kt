package com.streambd.iptv.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.streambd.iptv.R

val JostFontFamily = FontFamily(
    Font(R.font.jost_regular, FontWeight.Normal),
    Font(R.font.jost_medium, FontWeight.Medium),
    Font(R.font.jost_bold, FontWeight.Bold)
)

/** System sans for body, cards & lists — stays razor-sharp at small sizes and renders Bengali natively. */
private val UiFontFamily = FontFamily.Default

private fun heading(weight: FontWeight, size: Int, line: Int, tracking: Double = -0.3) = TextStyle(
    fontFamily = JostFontFamily,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking.sp
)

private fun ui(weight: FontWeight, size: Int, line: Int, spacing: Double = 0.0) = TextStyle(
    fontFamily = UiFontFamily,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = spacing.sp
)

val Typography = Typography(
    // Jost — bold, slightly tight tracking for editorial media headers
    displayLarge   = heading(FontWeight.Bold, 52, 58, -0.6),
    displayMedium  = heading(FontWeight.Bold, 42, 48, -0.5),
    displaySmall   = heading(FontWeight.Bold, 34, 40, -0.4),
    headlineLarge  = heading(FontWeight.Bold, 30, 36, -0.4),
    headlineMedium = heading(FontWeight.Bold, 26, 32, -0.3),
    headlineSmall  = heading(FontWeight.Bold, 22, 28, -0.2),
    titleLarge     = heading(FontWeight.Bold, 19, 25, -0.15),

    // System sans — crisp readability across mobile & 10-foot TV distances
    titleMedium    = ui(FontWeight.SemiBold, 16, 22, 0.0),
    titleSmall     = ui(FontWeight.SemiBold, 14, 20, 0.05),
    bodyLarge      = ui(FontWeight.Normal, 15, 22, 0.0),
    bodyMedium     = ui(FontWeight.Normal, 14, 20, 0.0),
    bodySmall      = ui(FontWeight.Normal, 12, 17, 0.05),
    labelLarge     = ui(FontWeight.SemiBold, 14, 20, 0.05),
    labelMedium    = ui(FontWeight.Medium, 12, 16, 0.15),
    labelSmall     = ui(FontWeight.Medium, 11, 14, 0.25)
)
