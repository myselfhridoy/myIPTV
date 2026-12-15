package com.streambd.iptv.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/* =========================================================================
 * STREAMBD — CINEMA + GLASS DESIGN SYSTEM (token names kept for compatibility)
 *
 * Extracted token-for-token from PlayZ TV (playztv.apk):
 *  • App Glass Gradient (bg_app_glass): #1A1F2F → #131A2A → #0E1524
 *  • Toolbar & Floating Nav Pill:       #1E2638 (border #1E3650)
 *  • Card / Event Background:           #121A27 (border #33FFFFFF)
 *  • Primary Royal Electric Blue:       #3A5BFE (app_color / primary_color)
 *  • Active Tab / Chip Halo:            #1F54A7E8 (tab_active_color)
 *  • Dialog Surface (bg_surface):       #17212B
 *  • Nav Inactive / Secondary Text:     #8A9BB5 / #94A3B8
 *  • Badge & Live Red:                  #F44336 / #FF4444
 * ========================================================================= */

val PlayzPrimary             = Color(0xFFE50914)
val PlayzPrimaryBright       = Color(0xFFFF3B47)
val PlayzBgTop               = Color(0xFF101016)
val PlayzBgCenter            = Color(0xFF0A0A0E)
val PlayzBgBottom            = Color(0xFF050507)
val PlayzToolbar             = Color(0xFF14141B)
val PlayzNavBorder           = Color(0x3DFFFFFF)
val PlayzCardBg              = Color(0xFF14141B)
val PlayzSurface             = Color(0xFF1A1A22)
val PlayzPlayerBg            = Color(0xFF141118)
val PlayzCardStroke          = Color(0x2EFFFFFF)
val PlayzTabActiveGlow       = Color(0x33FFFFFF)
val PlayzNavInactive         = Color(0xFF9AA0AE)
val PlayzTextPrimary         = Color(0xFFF8FAFC)
val PlayzTextSecondary       = Color(0xFFB9BDC9)
val PlayzTextMuted           = Color(0xFF7C8190)
val PlayzLiveRed             = Color(0xFFE50914)
val PlayzBadgeRed            = Color(0xFFE50914)
val PlayzWhite               = Color(0xFFFFFFFF)
val PlayzAmber               = Color(0xFFFFD664)
val PlayzBottomFadeMid       = Color(0x66050507)
val PlayzBottomFadeEnd       = Color(0xFF050507)

/** Exact `bg_app_glass.xml` vertical linear gradient (#1A1F2F → #131A2A → #0E1524). */
val PlayzAppGlassBrush: Brush = Brush.verticalGradient(
    colors = listOf(PlayzBgTop, PlayzBgCenter, PlayzBgBottom)
)

/** Exact `bottom_blur_back.xml` bottom scrim behind the floating pill nav. */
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
    primaryContainer         = Color(0xFF4A0A0E),
    onPrimaryContainer       = Color(0xFFFFDAD9),

    secondary                = PlayzNavInactive,
    onSecondary              = Color(0xFF0E1524),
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
    surfaceContainerHighest  = Color(0xFF23232E),

    outline                  = Color(0xFF3A3A44),
    outlineVariant           = PlayzCardStroke,

    inverseSurface           = PlayzTextPrimary,
    inverseOnSurface         = PlayzBgBottom,
    inversePrimary           = PlayzPrimaryBright,
    scrim                    = Color(0xFF000000)
)

/* Kept for symbol compatibility; Theme.kt uses PlayZ TV Midnight Dark. */
val ExpressiveLightColorScheme = lightColorScheme(
    primary                  = PlayzPrimary,
    onPrimary                = Color(0xFFFFFFFF),
    primaryContainer         = Color(0xFFDCE4FF),
    onPrimaryContainer       = Color(0xFF0F1F5C),
    secondary                = Color(0xFF4E5B74),
    onSecondary              = Color(0xFFFFFFFF),
    secondaryContainer       = Color(0xFFE7ECF5),
    onSecondaryContainer     = Color(0xFF121A27),
    tertiary                 = Color(0xFFB38B00),
    onTertiary               = Color(0xFFFFFFFF),
    tertiaryContainer        = Color(0xFFFFF2C4),
    onTertiaryContainer      = Color(0xFF2B2000),
    error                    = PlayzLiveRed,
    onError                  = Color(0xFFFFFFFF),
    errorContainer           = Color(0xFFFFDAD9),
    onErrorContainer         = Color(0xFF4A1418),
    background               = Color(0xFFF5F7FB),
    onBackground             = Color(0xFF0E1524),
    surface                  = Color(0xFFFFFFFF),
    onSurface                = Color(0xFF0E1524),
    surfaceVariant           = Color(0xFFE6ECF5),
    onSurfaceVariant         = Color(0xFF56637A),
    surfaceContainerLowest   = Color(0xFFFFFFFF),
    surfaceContainerLow      = Color(0xFFF8FAFC),
    surfaceContainer         = Color(0xFFF1F4F9),
    surfaceContainerHigh     = Color(0xFFE9EEF7),
    surfaceContainerHighest  = Color(0xFFDFE6F2),
    outline                  = Color(0xFF8A9BB5),
    outlineVariant           = Color(0xFFD4DCEB),
    inverseSurface           = PlayzToolbar,
    inverseOnSurface         = PlayzTextPrimary,
    inversePrimary           = PlayzPrimaryBright,
    scrim                    = Color(0xFF000000)
)

/* =========================================================================
 * OVER-VIDEO PLAYER CONTROLS (Matches PlayZ TV player_controller.xml #6E000000)
 * ========================================================================= */
val PlayerToolbarSurface     = Color(0xCC121A27)
val PlayerButtonSurface      = Color(0xB81E2638)
val PlayerButtonFocused      = Color(0xFFFFFFFF)
val PlayerOnDark             = Color(0xFFFFFFFF)
val PlayerOnDarkSecondary    = Color(0xFFCBD5E1)
val PlayerScrimTop           = Color(0xA6000000)
val PlayerScrimBottom        = Color(0xCC000000)

/* Semantic highlights */
val SemanticLive             = PlayzLiveRed
val SemanticRating           = PlayzAmber
val SemanticSuccess          = Color(0xFF22C55E)
val SemanticWarn             = PlayzAmber

/* =========================================================================
 * CINEMA + GLASS (2026 redesign)
 * Netflix/Hotstar/Disney cinematic language fused with iOS-style glass:
 *  • Near-black cinema canvas, content is the colour
 *  • Frosted glass surfaces (fake glass: translucent fill + sheen +
 *    specular top highlight) so it stays smooth on low-end TV boxes
 *  • Cinema red accent for LIVE / brand moments
 * ========================================================================= */
val CinemaBlack        = Color(0xFF0A0A0E)
val CinemaSurface      = Color(0xFF14141B)
val CinemaRed          = Color(0xFFE50914)
val CinemaGold         = Color(0xFFFFD664)
val GlassFill          = Color(0x1FFFFFFF)
val GlassFillStrong    = Color(0x33FFFFFF)
val GlassBorder        = Color(0x3DFFFFFF)
val GlassHighlight     = Color(0x8CFFFFFF)
val GlassTextSecondary = Color(0xFFB9BDC9)

/** Sheen gradient painted over a glass fill, top-lit like real glass. */
val GlassSheenBrush: Brush = Brush.verticalGradient(
    colors = listOf(Color(0x2EFFFFFF), Color(0x0AFFFFFF), Color(0x00FFFFFF))
)

/** Hero billboard fade into the cinema canvas. */
val CinemaHeroFadeBrush: Brush = Brush.verticalGradient(
    colorStops = arrayOf(
        0.0f to Color(0x660A0A0E),
        0.35f to Color.Transparent,
        0.72f to Color(0x990A0A0E),
        1.0f to CinemaBlack
    )
)
