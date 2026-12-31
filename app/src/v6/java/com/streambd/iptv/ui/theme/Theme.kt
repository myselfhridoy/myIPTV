package com.streambd.iptv.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// StreamPlay v6 design tokens (guideline 2026-12-28). Use tokens, never raw hex in screens.
object StreamPlayColors {
    val Background = Color(0xFF0B0D12)
    val Surface = Color(0xFF151922)
    val SurfaceVariant = Color(0xFF1F2430)
    val Primary = Color(0xFF6D4AE8)
    val Live = Color(0xFFD92D32)
    val OnSurface = Color(0xFFF5F7FA)
    val OnSurfaceVariant = Color(0xFFA7AFBF)
}

private val DarkScheme = darkColorScheme(
    primary = StreamPlayColors.Primary,
    onPrimary = Color.White,
    background = StreamPlayColors.Background,
    onBackground = StreamPlayColors.OnSurface,
    surface = StreamPlayColors.Surface,
    onSurface = StreamPlayColors.OnSurface,
    surfaceVariant = StreamPlayColors.SurfaceVariant,
    onSurfaceVariant = StreamPlayColors.OnSurfaceVariant
)

private val StreamPlayTypography = Typography(
    headlineSmall = TextStyle(fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 22.sp),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 16.sp)
)

@Composable
fun StreamPlayTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkScheme,
        typography = StreamPlayTypography,
        content = content
    )
}
