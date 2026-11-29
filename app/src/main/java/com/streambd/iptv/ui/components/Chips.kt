package com.streambd.iptv.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.streambd.iptv.ui.theme.AppTheme
import com.streambd.iptv.ui.theme.GraphiteHairline

private val ChipPillShape = RoundedCornerShape(50)

/**
 * Modern pill filter chip:
 *  • Selected   → crisp white pill with obsidian ink (high-contrast monochrome)
 *  • Unselected → quiet dark graphite pill with whisper hairline
 */
@Composable
fun CategoryChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    focusRequester: FocusRequester? = null,
    onFocused: (() -> Unit)? = null
) {
    val scheme = MaterialTheme.colorScheme
    val d = AppTheme.dimens

    FocusSurface(
        onClick = onClick,
        modifier = modifier
            .defaultMinSize(minHeight = 36.dp)
            .semantics { this.selected = selected },
        shape = ChipPillShape,
        containerColor = if (selected) scheme.primary else scheme.surface,
        focusedContainerColor = if (selected) Color.White else scheme.surfaceVariant,
        restingBorderColor = if (selected) Color.Transparent else GraphiteHairline,
        focusScale = if (d.focusScale > 1f) 1.03f else 1f,
        role = Role.Tab,
        focusRequester = focusRequester,
        onFocused = onFocused
    ) { focused ->
        val contentColor = when {
            selected -> scheme.onPrimary
            focused -> Color.White
            else -> scheme.onSurfaceVariant
        }
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = label,
                color = contentColor,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected || focused) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
