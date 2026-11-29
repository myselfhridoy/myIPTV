package com.streambd.iptv.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Sculpted, modern radii (Apple TV / Google TV style):
 * crisp micro-badges (4dp), clean chips/buttons (8dp), cards (12dp),
 * dialogs & match cards (16dp), floating pills (24dp).
 */
val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small      = RoundedCornerShape(8.dp),
    medium     = RoundedCornerShape(12.dp),
    large      = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)
