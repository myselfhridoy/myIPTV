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
import com.streambd.iptv.ui.theme.FlixooGlass20
import com.streambd.iptv.ui.theme.FlixooPrimary
import com.streambd.iptv.ui.theme.FlixooPrimaryBright

enum class AppButtonStyle { Primary, Secondary, Outline, Text }
enum class AppButtonSize { Regular, Compact }

/**
 * Exact Flixoo `CustomElevatedButton` (`8.dp` corners, `#D50055` primary & `white 20%` secondary).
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
    val d = AppTheme.dimens
    val btnShape = RoundedCornerShape(8.dp)

    val container = when (style) {
        AppButtonStyle.Primary   -> FlixooPrimary
        AppButtonStyle.Secondary -> FlixooGlass20
        AppButtonStyle.Outline   -> Color.Transparent
        AppButtonStyle.Text      -> Color.Transparent
    }
    val focusedContainer = when (style) {
        AppButtonStyle.Primary   -> FlixooPrimaryBright
        AppButtonStyle.Secondary -> FlixooPrimary
        AppButtonStyle.Outline   -> FlixooGlass20
        AppButtonStyle.Text      -> FlixooGlass20
    }
    val restingContent = when (style) {
        AppButtonStyle.Primary   -> Color.White
        AppButtonStyle.Secondary -> Color.White
        AppButtonStyle.Outline   -> Color.White
        AppButtonStyle.Text      -> FlixooPrimary
    }
    val focusedContent = when (style) {
        AppButtonStyle.Primary   -> Color.White
        AppButtonStyle.Secondary -> Color.White
        AppButtonStyle.Outline   -> Color.White
        AppButtonStyle.Text      -> Color.White
    }
    val restingBorder = when (style) {
        AppButtonStyle.Outline -> Color.White.copy(alpha = 0.28f)
        else -> Color.Transparent
    }

    val minH = if (size == AppButtonSize.Compact) 38.dp else d.minTouchTarget
    val padH = if (size == AppButtonSize.Compact) 16.dp else 22.dp
    val padV = if (size == AppButtonSize.Compact) 8.dp else 12.dp

    FocusSurface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.defaultMinSize(minHeight = minH),
        shape = btnShape,
        containerColor = if (enabled) container else container.copy(alpha = 0.35f),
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
    tint: Color = Color.White,
    containerColor: Color = Color.Transparent,
    focusRequester: FocusRequester? = null
) {
    FocusSurface(
        onClick = onClick,
        modifier = modifier.size(AppTheme.dimens.minTouchTarget),
        shape = CircleShape,
        containerColor = containerColor,
        focusedContainerColor = FlixooPrimary,
        focusRequester = focusRequester,
        role = Role.Button
    ) { focused ->
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (focused) Color.White else tint,
            modifier = Modifier.size(21.dp)
        )
    }
}
