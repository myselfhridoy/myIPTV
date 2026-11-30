package com.streambd.iptv.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.ui.unit.dp
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.theme.PlayzCardBg
import com.streambd.iptv.ui.theme.PlayzCardStroke
import com.streambd.iptv.ui.theme.PlayzPrimary
import com.streambd.iptv.ui.theme.PlayzTabActiveGlow
import com.streambd.iptv.ui.theme.PlayzTextPrimary

/**
 * Exact PlayZ TV Outlined Pill Filter Chip (`CustomChipStyle` + `chip_stroke_event.xml`):
 *  • Pill-rounded `18.dp` corners, `#121A27` fill (`#1F54A7E8` subtle blue tint when selected)
 *  • Border: `#3A5BFE` Royal Electric Blue when selected, `#33FFFFFF` thin stroke when unselected
 *  • Leading white `✓` check icon when selected (exact PlayZ TV `checkedIcon`)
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
    val reduceMotion = LocalDeviceProfile.current.reduceMotion
    val colorSpec = if (reduceMotion) snap<Color>() else spring(stiffness = 480f)

    val bg by animateColorAsState(
        targetValue = if (selected) PlayzTabActiveGlow else PlayzCardBg,
        animationSpec = colorSpec,
        label = "playzChipBg"
    )
    val border by animateColorAsState(
        targetValue = if (selected) PlayzPrimary else PlayzCardStroke,
        animationSpec = colorSpec,
        label = "playzChipBorder"
    )

    FocusSurface(
        onClick = onClick,
        modifier = modifier.semantics { this.selected = selected },
        shape = RoundedCornerShape(18.dp),
        containerColor = bg,
        focusedContainerColor = PlayzPrimary.copy(alpha = 0.25f),
        restingBorderColor = border,
        ringColor = PlayzPrimary,
        focusScale = 1.03f,
        focusRequester = focusRequester,
        role = Role.Tab
    ) { _ ->
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            val leadIcon = when {
                selected -> Icons.Filled.Check
                icon != null -> icon
                else -> null
            }
            if (leadIcon != null) {
                Icon(
                    imageVector = leadIcon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = label,
                color = PlayzTextPrimary,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
