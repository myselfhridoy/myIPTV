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
import com.streambd.iptv.ui.theme.FlixooGlass10
import com.streambd.iptv.ui.theme.FlixooPrimary

/**
 * Exact Flixoo Genre / Category Pill (`home_screen.dart` & `tv_channels_view_all_screen.dart`):
 *  • Sharp-modern `6.dp` corner radius
 *  • Selected: solid `#D50055` Flixoo magenta with crisp white text
 *  • Unselected: translucent `white 10%` frosted glass on `#000000` black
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
        targetValue = if (selected) FlixooPrimary else FlixooGlass10,
        animationSpec = colorSpec,
        label = "flixooChipBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) Color.White else Color.White.copy(alpha = 0.88f),
        animationSpec = colorSpec,
        label = "flixooChipFg"
    )

    FocusSurface(
        onClick = onClick,
        modifier = modifier.semantics { this.selected = selected },
        shape = RoundedCornerShape(6.dp),
        containerColor = bg,
        focusedContainerColor = FlixooPrimary,
        focusScale = 1.03f,
        focusRequester = focusRequester,
        role = Role.Tab
    ) { focused ->
        val tint = if (focused) Color.White else fg
        Row(
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = label,
                color = tint,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected || focused) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
