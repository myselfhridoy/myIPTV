package com.streambd.iptv.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/* =========================================================================
 * STREAMBD CINEMA CRIMSON — Crafted Signature Design System
 *
 * Purpose-built for live TV, broadcast sports, and cinema streaming.
 * Intentionally decoupled from Android wallpaper tinting so the media
 * stays vibrant on true neutral Obsidian (Dark) and crisp Porcelain (Light)
 * anchored by a flagship Cinema Crimson accent.
 * ========================================================================= */

val ExpressiveDarkColorScheme = darkColorScheme(
    primary                  = Color(0xFFFF384C),
    onPrimary                = Color(0xFFFFFFFF),
    primaryContainer         = Color(0xFF3E1018),
    onPrimaryContainer       = Color(0xFFFFD9DD),

    secondary                = Color(0xFFC2C8D6),
    onSecondary              = Color(0xFF1A1E28),
    secondaryContainer       = Color(0xFF232834),
    onSecondaryContainer     = Color(0xFFF5F7FC),

    tertiary                 = Color(0xFFF5B841),
    onTertiary               = Color(0xFF261A00),
    tertiaryContainer        = Color(0xFF3A2C0E),
    onTertiaryContainer      = Color(0xFFFFE6B0),

    error                    = Color(0xFFFF5C6C),
    onError                  = Color(0xFFFFFFFF),
    errorContainer           = Color(0xFF4C1219),
    onErrorContainer         = Color(0xFFFFDAD9),

    background               = Color(0xFF0A0B0E),
    onBackground             = Color(0xFFF4F5F9),

    surface                  = Color(0xFF0A0B0E),
    onSurface                = Color(0xFFF4F5F9),
    surfaceVariant           = Color(0xFF1C202A),
    onSurfaceVariant         = Color(0xFF98A0B2),

    surfaceContainerLowest   = Color(0xFF060709),
    surfaceContainerLow      = Color(0xFF12141B),
    surfaceContainer         = Color(0xFF171A23),
    surfaceContainerHigh     = Color(0xFF1F232E),
    surfaceContainerHighest  = Color(0xFF282D3B),

    outline                  = Color(0xFF3D4456),
    outlineVariant           = Color(0xFF232834),

    inverseSurface           = Color(0xFFF2F4F8),
    inverseOnSurface         = Color(0xFF12141B),
    inversePrimary           = Color(0xFFD91E36),
    scrim                    = Color(0xFF000000)
)

val ExpressiveLightColorScheme = lightColorScheme(
    primary                  = Color(0xFFD91E36),
    onPrimary                = Color(0xFFFFFFFF),
    primaryContainer         = Color(0xFFFFE5E8),
    onPrimaryContainer       = Color(0xFF4F0511),

    secondary                = Color(0xFF4E5566),
    onSecondary              = Color(0xFFFFFFFF),
    secondaryContainer       = Color(0xFF151821),
    onSecondaryContainer     = Color(0xFFFFFFFF),

    tertiary                 = Color(0xFFB87E00),
    onTertiary               = Color(0xFFFFFFFF),
    tertiaryContainer        = Color(0xFFFFF0C7),
    onTertiaryContainer      = Color(0xFF332200),

    error                    = Color(0xFFC81E32),
    onError                  = Color(0xFFFFFFFF),
    errorContainer           = Color(0xFFFFE2E5),
    onErrorContainer         = Color(0xFF49040C),

    background               = Color(0xFFF7F8FA),
    onBackground             = Color(0xFF111319),

    surface                  = Color(0xFFF7F8FA),
    onSurface                = Color(0xFF111319),
    surfaceVariant           = Color(0xFFE7E9F0),
    onSurfaceVariant         = Color(0xFF5A6275),

    surfaceContainerLowest   = Color(0xFFFFFFFF),
    surfaceContainerLow      = Color(0xFFFFFFFF),
    surfaceContainer         = Color(0xFFF1F3F7),
    surfaceContainerHigh     = Color(0xFFE9ECF2),
    surfaceContainerHighest  = Color(0xFFDFE3EC),

    outline                  = Color(0xFF7B8396),
    outlineVariant           = Color(0xFFDDE1EA),

    inverseSurface           = Color(0xFF181B23),
    inverseOnSurface         = Color(0xFFF4F5F9),
    inversePrimary           = Color(0xFFFF5A6B),
    scrim                    = Color(0xFF000000)
)

/* =========================================================================
 * OVER-VIDEO CINEMA CONTROLS (Always dark-adapted for contrast over video)
 * ========================================================================= */
val PlayerToolbarSurface     = Color(0xCC12141B)
val PlayerButtonSurface      = Color(0xB8181B24)
val PlayerButtonFocused      = Color(0xFFFFFFFF)
val PlayerOnDark             = Color(0xFFF6F7FB)
val PlayerOnDarkSecondary    = Color(0xFFC2C6D4)
val PlayerScrimTop           = Color(0xB806070A)
val PlayerScrimBottom        = Color(0xD906070A)

/* Semantic highlights */
val SemanticLive             = Color(0xFFFF384C)
val SemanticRating           = Color(0xFFF5B841)
val SemanticSuccess          = Color(0xFF2ECC71)
val SemanticWarn             = Color(0xFFF59E0B)

/* Compatibility aliases */
val ObsidianBackground       = Color(0xFF0A0B0E)
val GraphiteHairline         = Color(0x268F96A8)
val LogoPlateTint            = Color(0xFF1B1F2A)
