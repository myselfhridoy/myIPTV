package com.streambd.iptv.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.streambd.iptv.ui.theme.AppTheme

enum class AppButtonStyle { Primary, Secondary, Outline, Text }
enum class AppButtonSize { Regular, Compact }

/**
 * Authentic Material 3 Expressive Pill Button (Light & Dark Dynamic Color).
 */
@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: AppButtonStyle = AppButtonStyle.Primary,
    size: AppButtonSize = AppButtonSize.Regular,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    focusRequester: FocusRequester? = null
) {
    val scheme = MaterialTheme.colorScheme
    val d = AppTheme.dimens
    val pillShape = RoundedCornerShape(50)

    val container = when (style) {
        AppButtonStyle.Primary   -> scheme.primary
        AppButtonStyle.Secondary -> scheme.secondaryContainer
        AppButtonStyle.Outline   -> Color.Transparent
        AppButtonStyle.Text      -> Color.Transparent
    }
    val focusedContainer = when (style) {
        AppButtonStyle.Primary   -> scheme.primaryContainer
        AppButtonStyle.Secondary -> scheme.primary
        AppButtonStyle.Outline   -> scheme.surfaceContainerHigh
        AppButtonStyle.Text      -> scheme.surfaceContainerHigh
    }
    val restingContent = when (style) {
        AppButtonStyle.Primary   -> scheme.onPrimary
        AppButtonStyle.Secondary -> scheme.onSecondaryContainer
        AppButtonStyle.Outline   -> scheme.onSurface
        AppButtonStyle.Text      -> scheme.primary
    }
    val focusedContent = when (style) {
        AppButtonStyle.Primary   -> scheme.onPrimaryContainer
        AppButtonStyle.Secondary -> scheme.onPrimary
        AppButtonStyle.Outline   -> scheme.onSurface
        AppButtonStyle.Text      -> scheme.primary
    }
    val restingBorder = when (style) {
        AppButtonStyle.Outline -> scheme.outlineVariant
        else -> Color.Transparent
    }

    val minH = if (size == AppButtonSize.Compact) 40.dp else d.minTouchTarget
    val padH = if (size == AppButtonSize.Compact) 16.dp else 24.dp
    val padV = if (size == AppButtonSize.Compact) 9.dp else 13.dp

    FocusSurface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.defaultMinSize(minHeight = minH),
        shape = pillShape,
        containerColor = if (enabled) container else container.copy(alpha = 0.38f),
        focusedContainerColor = focusedContainer,
        restingBorderColor = restingBorder,
        focusRequester = focusRequester,
        role = Role.Button
    ) { focused ->
        val fg = (if (focused) focusedContent else restingContent)
            .let { if (enabled) it else it.copy(alpha = 0.45f) }
        Row(
            modifier = Modifier.padding(horizontal = padH, vertical = padV),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(if (size == AppButtonSize.Compact) 17.dp else 20.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                color = fg,
                style = if (size == AppButtonSize.Compact) MaterialTheme.typography.labelLarge
                else MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun AppIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    containerColor: Color = Color.Transparent,
    focusRequester: FocusRequester? = null
) {
    val scheme = MaterialTheme.colorScheme
    FocusSurface(
        onClick = onClick,
        modifier = modifier.size(AppTheme.dimens.minTouchTarget),
        shape = CircleShape,
        containerColor = containerColor,
        focusedContainerColor = scheme.surfaceContainerHigh,
        focusRequester = focusRequester,
        role = Role.Button
    ) { focused ->
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (focused) scheme.primary else tint,
            modifier = Modifier.size(22.dp)
        )
    }
}
