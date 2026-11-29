package com.streambd.iptv.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** Sculpted Liquid Glass corner hierarchy. */
val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),    // micro badges, LIVE & quality pills
    small      = RoundedCornerShape(12.dp),   // rail items, inputs, compact tiles
    medium     = RoundedCornerShape(16.dp),   // channel cards, posters, match cards
    large      = RoundedCornerShape(22.dp),   // hero cards, spotlight banners, sheets
    extraLarge = RoundedCornerShape(28.dp)    // floating dock, glass modals
)
