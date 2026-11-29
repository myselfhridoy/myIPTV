package com.streambd.iptv.ui.theme

import androidx.compose.ui.graphics.Color

// ─────────────────────────────────────────────────────────────────────────────
// Minimal Graphite & White — Apple TV / Google TV inspired dark palette.
// Pure neutral obsidian-graphite surfaces with crisp white primary contrast
// and restrained semantic accents only where meaning demands color.
// ─────────────────────────────────────────────────────────────────────────────

// ── Neutral Surfaces (deepest → highest) ─────────────────────────────────────
val GraphiteBackground      = Color(0xFF0A0A0C)   // true obsidian-graphite canvas
val GraphiteRail            = Color(0xFF0F0F13)   // navigation rail, drawer, bottom bar
val GraphiteSurface         = Color(0xFF15151A)   // cards, sheets, dialogs
val GraphiteSurfaceHigh     = Color(0xFF1F1F26)   // focused / elevated surface
val GraphiteSurfaceHighest  = Color(0xFF2A2A33)   // chips, secondary buttons, pressed
val GraphiteOutline         = Color(0xFF32323D)   // input borders, prominent dividers
val GraphiteHairline        = Color(0x16FFFFFF)   // subtle 8.5% white card stroke

// ── Channel Logo Tile Backing (dark-room friendly, readable for dark & light logos) ──
val LogoTileBase            = Color(0xFF1A1A21)
val LogoTileFocused         = Color(0xFF262630)
val LogoPlateTint           = Color(0xFF24242D)

// ── Monochrome Accent ────────────────────────────────────────────────────────
val GraphiteAccent          = Color(0xFFF5F5F7)   // crisp soft white primary CTA
val GraphiteOnAccent        = Color(0xFF0A0A0C)   // obsidian ink on white CTAs
val GraphiteAccentContainer = Color(0xFF25252E)   // subtle filled container
val GraphiteSecondary       = Color(0xFFD4D4DC)

// ── Semantic Accents (restrained, high-legibility) ───────────────────────────
val SemanticLive            = Color(0xFFE53935)   // LIVE broadcast dot & badge
val SemanticRating          = Color(0xFFEAB308)   // warm amber for stars & 4K badge
val SemanticSuccess         = Color(0xFF34D399)   // FHD quality badge
val SemanticWarn            = Color(0xFFF97316)   // CAM / warning indicator
val SemanticError           = Color(0xFFEF4444)   // errors & destructive actions

// ── Text Hierarchy ───────────────────────────────────────────────────────────
val TextPrimary             = Color(0xFFF5F5F7)   // soft white — low eye strain in dark rooms
val TextSecondary           = Color(0xFFA1A1AA)   // refined zinc secondary
val TextTertiary            = Color(0xFF71717A)   // quiet metadata

// ── TV Focus ─────────────────────────────────────────────────────────────────
val FocusRingWhite          = Color(0xFFFFFFFF)   // crisp pure-white focus ring

// ── Backwards-compatible aliases (keeps untouched references compiling) ──────
val PrimeBackground         = GraphiteBackground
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
