package com.streambd.iptv.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.streambd.iptv.ui.theme.AppTheme
import com.streambd.iptv.ui.theme.GraphiteHairline

enum class AppButtonStyle { Primary, Secondary, Text }

/** Regular = full touch target (screens). Compact = dialog actions. */
enum class AppButtonSize { Regular, Compact }

/**
 * Monochrome Apple TV / Google TV style action button.
 *  • Primary   — crisp soft-white fill with obsidian ink
 *  • Secondary — dark graphite surface with subtle hairline; inverts to crisp white on TV focus
 *  • Text      — minimal ghost button
 */
@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: AppButtonStyle = AppButtonStyle.Primary,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    focusRequester: FocusRequester? = null,
    size: AppButtonSize = AppButtonSize.Regular
) {
    val scheme = MaterialTheme.colorScheme
    val d = AppTheme.dimens
    val compact = size == AppButtonSize.Compact

    val container = when (style) {
        AppButtonStyle.Primary -> scheme.primary
        AppButtonStyle.Secondary -> scheme.surfaceVariant
        AppButtonStyle.Text -> Color.Transparent
    }
    val focusedContainer = when (style) {
        AppButtonStyle.Text -> scheme.surfaceVariant
        else -> Color.White
    }
    val restContent = when (style) {
        AppButtonStyle.Primary -> scheme.onPrimary
        AppButtonStyle.Secondary -> scheme.onSurface
        AppButtonStyle.Text -> scheme.onSurface
    }
    val focusedContent = if (style == AppButtonStyle.Text) Color.White else scheme.onPrimary
    val restingBorder = if (style == AppButtonStyle.Secondary) GraphiteHairline else Color.Transparent

    FocusSurface(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = if (compact) 40.dp else d.minTouchTarget),
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
        containerColor = container,
        focusedContainerColor = focusedContainer,
        restingBorderColor = restingBorder,
        focusRequester = focusRequester
    ) { focused ->
        val color = if (focused) focusedContent else restContent
        Row(
            modifier = Modifier.padding(
                horizontal = when {
                    style == AppButtonStyle.Text -> if (compact) 10.dp else d.spaceMd
                    compact -> d.spaceLg
                    else -> d.spaceXl
                },
                vertical = if (compact) 7.dp else d.spaceSm
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(d.spaceSm)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(19.dp)
                )
            }
            Text(
                text = text,
                color = color,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Minimal circular icon button. On TV focus, inverts cleanly to a white disc
 * with obsidian icon so the active control is instantly legible from 10 feet.
 */
@Composable
fun AppIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    focusRequester: FocusRequester? = null
) {
    val d = AppTheme.dimens
    val scheme = MaterialTheme.colorScheme

    FocusSurface(
        onClick = onClick,
        modifier = modifier.size(d.minTouchTarget),
        enabled = enabled,
        shape = CircleShape,
        containerColor = Color.Transparent,
        focusedContainerColor = Color.White,
        showRing = false,
        focusScale = if (d.focusScale > 1f) 1.06f else 1f,
        role = Role.Button,
        focusRequester = focusRequester
    ) { focused ->
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (focused) scheme.onPrimary else tint,
            modifier = Modifier.size(22.dp)
        )
    }
}
