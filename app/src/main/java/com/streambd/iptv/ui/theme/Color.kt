package com.streambd.iptv.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/* =========================================================================
 * MATERIAL 3 EXPRESSIVE — Tonal Color System
 *
 * On Android 12+ phones/tablets, StreamBDPlayerTheme uses Material You
 * Dynamic Color (`dynamicLightColorScheme` / `dynamicDarkColorScheme`).
 * Below are the crafted M3 Expressive Indigo/Slate tonal fallback schemes
 * used on Android 7–11 devices and Android TV boxes.
 * ========================================================================= */

val ExpressiveLightColorScheme = lightColorScheme(
    primary                  = Color(0xFF3E5AA9),
    onPrimary                = Color(0xFFFFFFFF),
    primaryContainer         = Color(0xFFDBE1FF),
    onPrimaryContainer       = Color(0xFF00174B),

    secondary                = Color(0xFF565E71),
    onSecondary              = Color(0xFFFFFFFF),
    secondaryContainer       = Color(0xFFDAE2F9),
    onSecondaryContainer     = Color(0xFF131B2C),

    tertiary                 = Color(0xFF705574),
    onTertiary               = Color(0xFFFFFFFF),
    tertiaryContainer        = Color(0xFFFAD8FD),
    onTertiaryContainer      = Color(0xFF29132E),

    error                    = Color(0xFFBA1A1A),
    onError                  = Color(0xFFFFFFFF),
    errorContainer           = Color(0xFFFFDAD6),
    onErrorContainer         = Color(0xFF410002),

    background               = Color(0xFFF9F9FF),
    onBackground             = Color(0xFF191B23),

    surface                  = Color(0xFFF9F9FF),
    onSurface                = Color(0xFF191B23),
    surfaceVariant           = Color(0xFFE1E2EC),
    onSurfaceVariant         = Color(0xFF444752),

    surfaceContainerLowest   = Color(0xFFFFFFFF),
    surfaceContainerLow      = Color(0xFFF3F3FA),
    surfaceContainer         = Color(0xFFEDEDF5),
    surfaceContainerHigh     = Color(0xFFE7E8F0),
    surfaceContainerHighest  = Color(0xFFE1E2EA),

    outline                  = Color(0xFF757783),
    outlineVariant           = Color(0xFFC5C6D2),

    inverseSurface           = Color(0xFF2E3038),
    inverseOnSurface         = Color(0xFFF0F0F8),
    inversePrimary           = Color(0xFFB4C5FF),
    scrim                    = Color(0xFF000000)
)

val ExpressiveDarkColorScheme = darkColorScheme(
    primary                  = Color(0xFFB4C5FF),
    onPrimary                = Color(0xFF032978),
    primaryContainer         = Color(0xFF244190),
    onPrimaryContainer       = Color(0xFFDBE1FF),

    secondary                = Color(0xFFBEC6DC),
    onSecondary              = Color(0xFF283041),
    secondaryContainer       = Color(0xFF3E4759),
    onSecondaryContainer     = Color(0xFFDAE2F9),

    tertiary                 = Color(0xFFDDBCE0),
    onTertiary               = Color(0xFF3F2844),
    tertiaryContainer        = Color(0xFF573E5C),
    onTertiaryContainer      = Color(0xFFFAD8FD),

    error                    = Color(0xFFFFB4AB),
    onError                  = Color(0xFF690005),
    errorContainer           = Color(0xFF93000A),
    onErrorContainer         = Color(0xFFFFDAD6),

    background               = Color(0xFF111318),
    onBackground             = Color(0xFFE2E2E9),

    surface                  = Color(0xFF111318),
    onSurface                = Color(0xFFE2E2E9),
    surfaceVariant           = Color(0xFF444752),
    onSurfaceVariant         = Color(0xFFC5C6D2),

    surfaceContainerLowest   = Color(0xFF0C0E13),
    surfaceContainerLow      = Color(0xFF191B22),
    surfaceContainer         = Color(0xFF1D2027),
    surfaceContainerHigh     = Color(0xFF282A31),
    surfaceContainerHighest  = Color(0xFF33353C),

    outline                  = Color(0xFF8F909C),
    outlineVariant           = Color(0xFF444752),

    inverseSurface           = Color(0xFFE2E2E9),
    inverseOnSurface         = Color(0xFF2E3038),
    inversePrimary           = Color(0xFF3E5AA9),
    scrim                    = Color(0xFF000000)
)

/* =========================================================================
 * OVER-VIDEO CINEMA CONTROLS (Always dark-adapted for contrast over video)
 * ========================================================================= */
val PlayerToolbarSurface     = Color(0xD91A1C23)
val PlayerButtonSurface      = Color(0xCC23262F)
val PlayerButtonFocused      = Color(0xFFFFFFFF)
val PlayerOnDark             = Color(0xFFF2F3F9)
val PlayerOnDarkSecondary    = Color(0xFFBDC0CC)
val PlayerScrimTop           = Color(0xB8090B10)
val PlayerScrimBottom        = Color(0xD9090B10)

/* Semantic highlights (used sparingly for quality/rating indicators) */
val SemanticLive             = Color(0xFFEA4335)
val SemanticRating           = Color(0xFFF5B400)
val SemanticSuccess          = Color(0xFF34A853)
val SemanticWarn             = Color(0xFFFB8C00)

/* Compatibility aliases (referenced by legacy screens not needing rewrite) */
val ObsidianBackground       = Color(0xFF111318)
val GraphiteHairline         = Color(0x268F909C)
val LogoPlateTint            = Color(0xFF282A31)
