package com.streambd.iptv.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// ═══════════════════════════════════════════════════════════════════════
// Pure Liquid Glass Minimal Palette (Apple TV+ / iOS 26 aesthetic)
// Pitch-obsidian depth, translucent frosted surfaces, specular top-lit
// glass borders, crisp luminous white controls, zero heavy blur lag.
// ═══════════════════════════════════════════════════════════════════════

// Core obsidian & glass surfaces
val ObsidianBackground      = Color(0xFF050507)   // deep cinema obsidian canvas
val GraphiteBackground      = ObsidianBackground
val GraphiteRail            = Color(0xE60B0C10)   // frosted obsidian rail / dock backing
val GraphiteSurface         = Color(0xFF111217)   // sculpted dark glass base
val GraphiteSurfaceHigh     = Color(0xFF1B1D24)   // focused / elevated glass surface
val GraphiteSurfaceHighest  = Color(0xFF262933)   // pressed / active subtle container
val GraphiteOutline         = Color(0xFF343744)   // input border / crisp separator
val GraphiteHairline        = Color(0x1EFFFFFF)   // luminous glass hairline (12% white)

// Liquid Glass specular layers (pure 2D gradients — zero GPU blur overhead)
val GlassDockBackground     = Color(0xE00B0C11)   // floating capsule dock base
val GlassOverlayDark        = Color(0xCC090A0E)   // frosted HUD / player glass backing
val GlassOverlaySoft        = Color(0x990A0B0F)   // translucent control pill over video
val GlassFillSubtle         = Color(0x12FFFFFF)   // 7% frosted glass sheen
val GlassFillMedium         = Color(0x1EFFFFFF)   // 12% glass pill fill
val GlassFillBright         = Color(0x2EFFFFFF)   // 18% active/hover glass fill
val GlassRimTop             = Color(0x45FFFFFF)   // 27% top specular catch-light
val GlassRimMid             = Color(0x18FFFFFF)   // 9% mid rim
val GlassRimBottom          = Color(0x08FFFFFF)   // 3% subtle lower rim

val GlassBorderBrush: Brush = Brush.verticalGradient(
    colors = listOf(GlassRimTop, GlassRimMid, GlassRimBottom)
)

val GlassFocusedBorderBrush: Brush = Brush.verticalGradient(
    colors = listOf(Color.White, Color(0xCCFFFFFF), Color(0x99FFFFFF))
)

val GlassSurfaceSheen: Brush = Brush.verticalGradient(
    colors = listOf(Color(0x18FFFFFF), Color(0x06FFFFFF), Color.Transparent)
)

// Logo & emblem optical tiles (dark-room friendly, lifts both white & dark logos)
val LogoTileBase            = Color(0xFF15171E)
val LogoTileFocused         = Color(0xFF222530)
val LogoPlateTint           = Color(0xFF1E202A)

// Crisp monochrome primary actions & focus
val GraphiteAccent          = Color(0xFFFFFFFF)   // pure luminous white CTA
val GraphiteOnAccent        = Color(0xFF050507)   // pitch-obsidian ink on white CTAs
val GraphiteAccentContainer = Color(0xFF23252F)
val GraphiteSecondary       = Color(0xFFD8D9E0)

// Pure semantic accents (iOS / tvOS calibrated — used strictly for meaning)
val SemanticLive            = Color(0xFFFF3B30)   // broadcast LIVE crimson
val SemanticRating          = Color(0xFFFFD60A)   // warm cinema gold for stars & 4K
val SemanticSuccess         = Color(0xFF30D158)   // FHD quality badge
val SemanticWarn            = Color(0xFFFF9F0A)   // CAM / warning indicator
val SemanticError           = Color(0xFFFF453A)   // errors & destructive actions

// Typography hierarchy
val TextPrimary             = Color(0xFFF7F7FA)   // crisp luminous white
val TextSecondary           = Color(0xFFA6A8B3)   // cool frosted silver
val TextTertiary            = Color(0xFF6E707D)   // quiet glass metadata

// TV D-pad focus highlight
val FocusRingWhite          = Color(0xFFFFFFFF)

// Backwards-compatible aliases
val PrimeBackground         = ObsidianBackground
val PrimeSurface            = GraphiteSurface
val PrimeSurfaceHigh        = GraphiteSurfaceHigh
val PrimeSurfaceHighest     = GraphiteSurfaceHighest
val PrimeOutline            = GraphiteOutline
val PrimeBlue               = GraphiteAccent
val PrimeGold               = SemanticRating
val PrimeError              = SemanticError
val PrimeLive               = SemanticLive
val PrimeTextPrimary        = TextPrimary
val PrimeTextSecondary      = TextSecondary
val PrimeTextTertiary       = TextTertiary
val PrimeFocusRing          = FocusRingWhite
