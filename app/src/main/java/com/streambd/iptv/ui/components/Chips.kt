package com.streambd.iptv.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile

/**
 * Material 3 Expressive Filter Chip:
 * Morphs corner radius smoothly from 12dp (unselected) to 20dp pill (selected)
 * with M3 `secondaryContainer` tonal fill!
 */
@Composable
fun CategoryChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    focusRequester: FocusRequester? = null
) {
    val scheme = MaterialTheme.colorScheme
    val reduceMotion = LocalDeviceProfile.current.reduceMotion
    val dpSpec = if (reduceMotion) snap<Dp>() else spring(dampingRatio = 0.72f, stiffness = 460f)
    val colorSpec = if (reduceMotion) snap<Color>() else spring(stiffness = 460f)

    val radius by animateDpAsState(if (selected) 20.dp else 12.dp, dpSpec, label = "chipRadius")
    val bg by animateColorAsState(
        if (selected) scheme.secondaryContainer else scheme.surfaceContainerHigh,
        colorSpec,
        label = "chipBg"
    )
    val fg by animateColorAsState(
        if (selected) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
        colorSpec,
        label = "chipFg"
    )

    FocusSurface(
        onClick = onClick,
        modifier = modifier.semantics { this.selected = selected },
        shape = RoundedCornerShape(radius),
        containerColor = bg,
        focusedContainerColor = scheme.primary,
        focusScale = 1.03f,
        focusRequester = focusRequester,
        role = Role.Tab
    ) { focused ->
        val tint = if (focused) scheme.onPrimary else fg
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = label,
                color = tint,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
