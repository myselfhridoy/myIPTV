package com.streambd.iptv.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/* =========================================================================
 * STREAMPLAY 6.0 — CINEMATIC RED DESIGN SYSTEM
 * Netflix-inspired red accent with a deep cinematic neutral foundation.
 * Existing token names are retained to preserve compatibility.
 * ========================================================================= */

val PlayzPrimary             = Color(0xFFE50945)
val PlayzPrimaryBright       = Color(0xFFFF315E)
val PlayzBgTop               = Color(0xFF151922)
val PlayzBgCenter            = Color(0xFF11141B)
val PlayzBgBottom            = Color(0xFF0B0D12)
val PlayzToolbar             = Color(0xFF151922)
val PlayzNavBorder           = Color(0xFF303746)
val PlayzCardBg              = Color(0xFF151922)
val PlayzSurface             = Color(0xFF202633)
val PlayzPlayerBg            = Color(0xFF08090D)
val PlayzCardStroke          = Color(0x33FFFFFF)
val PlayzTabActiveGlow       = Color(0x33E50945)
val PlayzNavInactive         = Color(0xFFA6ADBB)
val PlayzTextPrimary         = Color(0xFFFFFFFF)
val PlayzTextSecondary       = Color(0xFFA6ADBB)
val PlayzTextMuted           = Color(0xFF697386)
val PlayzLiveRed             = Color(0xFFE50945)
val PlayzBadgeRed            = Color(0xFFE50945)
val PlayzWhite               = Color(0xFFFFFFFF)
val PlayzAmber               = Color(0xFFECD540)
val PlayzBottomFadeMid       = Color(0x9911141B)
val PlayzBottomFadeEnd       = Color(0xFF0B0D12)

/** Cinematic vertical background gradient. */
val PlayzAppGlassBrush: Brush = Brush.verticalGradient(
    colors = listOf(PlayzBgTop, PlayzBgCenter, PlayzBgBottom)
)

/** Bottom scrim behind floating navigation. */
val PlayzBottomScrimBrush: Brush = Brush.verticalGradient(
    colorStops = arrayOf(
        0.0f to Color.Transparent,
        0.30f to PlayzBottomFadeMid,
        1.0f to PlayzBottomFadeEnd
    )
)

val ExpressiveDarkColorScheme = darkColorScheme(
    primary                  = PlayzPrimary,
    onPrimary                = Color(0xFFFFFFFF),
    primaryContainer         = Color(0xFF4A1022),
    onPrimaryContainer       = Color(0xFFFFD9E1),
    secondary                = PlayzNavInactive,
    onSecondary              = Color(0xFF0B0D12),
    secondaryContainer       = PlayzToolbar,
    onSecondaryContainer     = PlayzTextPrimary,
    tertiary                 = PlayzAmber,
    onTertiary               = Color(0xFF1E1A00),
    tertiaryContainer        = Color(0xFF332D0C),
    onTertiaryContainer      = Color(0xFFFFF2A6),
    error                    = PlayzLiveRed,
    onError                  = Color(0xFFFFFFFF),
    errorContainer           = Color(0xFF4A1418),
    onErrorContainer         = Color(0xFFFFDAD9),
    background               = PlayzBgBottom,
    onBackground             = PlayzTextPrimary,
    surface                  = PlayzBgCenter,
    onSurface                = PlayzTextPrimary,
    surfaceVariant           = PlayzToolbar,
    onSurfaceVariant         = PlayzTextSecondary,
    surfaceContainerLowest   = PlayzBgBottom,
    surfaceContainerLow      = PlayzCardBg,
    surfaceContainer         = PlayzSurface,
    surfaceContainerHigh     = PlayzToolbar,
    surfaceContainerHighest  = Color(0xFF293140),
    outline                  = Color(0xFF3A4352),
    outlineVariant           = PlayzCardStroke,
    inverseSurface           = PlayzTextPrimary,
    inverseOnSurface         = PlayzBgBottom,
    inversePrimary           = PlayzPrimaryBright,
    scrim                    = Color(0xFF000000)
)

/* Kept for symbol compatibility; the app uses the dark theme. */
val ExpressiveLightColorScheme = lightColorScheme(
    primary                  = PlayzPrimary,
    onPrimary                = Color(0xFFFFFFFF),
    primaryContainer         = Color(0xFFFFD9E1),
    onPrimaryContainer       = Color(0xFF410012),
    secondary                = Color(0xFF596170),
    onSecondary              = Color(0xFFFFFFFF),
    secondaryContainer       = Color(0xFFE5E8EF),
    onSecondaryContainer     = Color(0xFF171B23),
    tertiary                 = Color(0xFFB38B00),
    onTertiary               = Color(0xFFFFFFFF),
    tertiaryContainer        = Color(0xFFFFF2C4),
    onTertiaryContainer      = Color(0xFF2B2000),
    error                    = PlayzLiveRed,
    onError                  = Color(0xFFFFFFFF),
    errorContainer           = Color(0xFFFFDAD9),
    onErrorContainer         = Color(0xFF4A1418),
    background               = Color(0xFFF7F7F9),
    onBackground             = Color(0xFF171B23),
    surface                  = Color(0xFFFFFFFF),
    onSurface                = Color(0xFF171B23),
    surfaceVariant           = Color(0xFFE8EAF0),
    onSurfaceVariant         = Color(0xFF596170),
    surfaceContainerLowest   = Color(0xFFFFFFFF),
    surfaceContainerLow      = Color(0xFFF7F7F9),
    surfaceContainer         = Color(0xFFF0F1F5),
    surfaceContainerHigh     = Color(0xFFE8EAF0),
    surfaceContainerHighest  = Color(0xFFDFE2E9),
    outline                  = Color(0xFF858B98),
    outlineVariant           = Color(0xFFD4D7DE),
    inverseSurface           = PlayzToolbar,
    inverseOnSurface         = PlayzTextPrimary,
    inversePrimary           = PlayzPrimaryBright,
    scrim                    = Color(0xFF000000)
)

/* Over-video player controls. */
val PlayerToolbarSurface     = Color(0xCC151922)
val PlayerButtonSurface      = Color(0xB8202633)
val PlayerButtonFocused      = Color(0xFFFFFFFF)
val PlayerOnDark             = Color(0xFFFFFFFF)
val PlayerOnDarkSecondary    = Color(0xFFCBD5E1)
val PlayerScrimTop           = Color(0xA6000000)
val PlayerScrimBottom        = Color(0xCC000000)

/* Semantic highlights. */
val SemanticLive             = PlayzLiveRed
val SemanticRating           = PlayzAmber
val SemanticSuccess          = Color(0xFF22C55E)
val SemanticWarn             = PlayzAmber
