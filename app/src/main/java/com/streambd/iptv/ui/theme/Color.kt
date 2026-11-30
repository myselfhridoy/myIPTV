package com.streambd.iptv.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/* =========================================================================
 * STREAMBD — FLIXOO PURE DARK OTT DESIGN SYSTEM
 *
 * Faithful token-for-token native Compose port of Flixoo's OTT UI palette:
 *  • Pure OLED Jet Black canvas (#000000)
 *  • Flixoo Hot Magenta-Crimson primary (#D50055)
 *  • Flixoo Dock / Elevated Charcoal (#222222 & #141414)
 *  • Crisp White channel tiles (#FFFFFF) & Amber rating highlights (#FFC526)
 * ========================================================================= */

val FlixooPrimary            = Color(0xFFD50055)
val FlixooPrimaryBright      = Color(0xFFFF1A75)
val FlixooBlack              = Color(0xFF000000)
val FlixooSurface            = Color(0xFF141414)
val FlixooBar                = Color(0xFF222222)
val FlixooCardDark           = Color(0xFF191919)
val FlixooWhiteCard          = Color(0xFFFFFFFF)
val FlixooAmber              = Color(0xFFFFC526)
val FlixooPurple             = Color(0xFF6C52EE)
val FlixooRed                = Color(0xFFFF5E5E)
val FlixooGreen              = Color(0xFF55AA00)
val FlixooGlass10            = Color(0x1AFFFFFF)
val FlixooGlass16            = Color(0x29FFFFFF)
val FlixooGlass20            = Color(0x33FFFFFF)
val FlixooDivider            = Color(0x29FFFFFF)

val ExpressiveDarkColorScheme = darkColorScheme(
    primary                  = FlixooPrimary,
    onPrimary                = Color(0xFFFFFFFF),
    primaryContainer         = Color(0xFF3E001A),
    onPrimaryContainer       = Color(0xFFFFD9E4),

    secondary                = Color(0xFFD2D2D8),
    onSecondary              = Color(0xFF141414),
    secondaryContainer       = FlixooBar,
    onSecondaryContainer     = Color(0xFFFFFFFF),

    tertiary                 = FlixooAmber,
    onTertiary               = Color(0xFF1F1600),
    tertiaryContainer        = Color(0xFF3A2B00),
    onTertiaryContainer      = Color(0xFFFFE7A0),

    error                    = FlixooRed,
    onError                  = Color(0xFFFFFFFF),
    errorContainer           = Color(0xFF4A1219),
    onErrorContainer         = Color(0xFFFFDAD9),

    background               = FlixooBlack,
    onBackground             = Color(0xFFFFFFFF),

    surface                  = FlixooBlack,
    onSurface                = Color(0xFFFFFFFF),
    surfaceVariant           = Color(0xFF1E1E1E),
    onSurfaceVariant         = Color(0xFFA0A0A8),

    surfaceContainerLowest   = FlixooBlack,
    surfaceContainerLow      = FlixooSurface,
    surfaceContainer         = Color(0xFF1B1B1B),
    surfaceContainerHigh     = FlixooBar,
    surfaceContainerHighest  = Color(0xFF2E2E2E),

    outline                  = Color(0xFF4D4D54),
    outlineVariant           = Color(0xFF2A2A2E),

    inverseSurface           = Color(0xFFFFFFFF),
    inverseOnSurface         = Color(0xFF111111),
    inversePrimary           = FlixooPrimaryBright,
    scrim                    = Color(0xFF000000)
)

/* Kept for binary/symbol compatibility; Theme.kt always uses Pure Dark Flixoo. */
val ExpressiveLightColorScheme = lightColorScheme(
    primary                  = FlixooPrimary,
    onPrimary                = Color(0xFFFFFFFF),
    primaryContainer         = Color(0xFFFFD9E4),
    onPrimaryContainer       = Color(0xFF3E001A),
    secondary                = Color(0xFF525252),
    onSecondary              = Color(0xFFFFFFFF),
    secondaryContainer       = Color(0xFFF1F1F1),
    onSecondaryContainer     = Color(0xFF141414),
    tertiary                 = Color(0xFFB87E00),
    onTertiary               = Color(0xFFFFFFFF),
    tertiaryContainer        = Color(0xFFFFF0C7),
    onTertiaryContainer      = Color(0xFF332200),
    error                    = Color(0xFFC81E32),
    onError                  = Color(0xFFFFFFFF),
    errorContainer           = Color(0xFFFFE2E5),
    onErrorContainer         = Color(0xFF49040C),
    background               = Color(0xFFFFFFFF),
    onBackground             = Color(0xFF111111),
    surface                  = Color(0xFFFFFFFF),
    onSurface                = Color(0xFF111111),
    surfaceVariant           = Color(0xFFF1F1F1),
    onSurfaceVariant         = Color(0xFF666666),
    surfaceContainerLowest   = Color(0xFFFFFFFF),
    surfaceContainerLow      = Color(0xFFF6F6F6),
    surfaceContainer         = Color(0xFFF1F1F1),
    surfaceContainerHigh     = Color(0xFFEAEAEA),
    surfaceContainerHighest  = Color(0xFFE0E0E0),
    outline                  = Color(0xFF868686),
    outlineVariant           = Color(0xFFD5D8E2),
    inverseSurface           = Color(0xFF181818),
    inverseOnSurface         = Color(0xFFFFFFFF),
    inversePrimary           = FlixooPrimaryBright,
    scrim                    = Color(0xFF000000)
)

/* =========================================================================
 * OVER-VIDEO CINEMA CONTROLS
 * ========================================================================= */
val PlayerToolbarSurface     = Color(0xCC141414)
val PlayerButtonSurface      = Color(0xB8222222)
val PlayerButtonFocused      = Color(0xFFFFFFFF)
val PlayerOnDark             = Color(0xFFFFFFFF)
val PlayerOnDarkSecondary    = Color(0xFFC4C4CC)
val PlayerScrimTop           = Color(0xB8000000)
val PlayerScrimBottom        = Color(0xD9000000)

/* Semantic highlights */
val SemanticLive             = FlixooPrimary
val SemanticRating           = FlixooAmber
val SemanticSuccess          = FlixooGreen
val SemanticWarn             = FlixooAmber
