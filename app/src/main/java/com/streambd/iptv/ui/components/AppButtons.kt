package com.streambd.iptv.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.streambd.iptv.ui.theme.AppTheme
import com.streambd.iptv.ui.theme.GlassFillMedium

enum class AppButtonStyle { Primary, Secondary, Text }
enum class AppButtonSize { Regular, Compact }

private val ButtonPillShape = RoundedCornerShape(50)

/**
 * Pill-shaped Liquid Glass CTA button (Apple TV+ style):
 *  • Primary   — crisp luminous white capsule with pitch-obsidian ink
 *  • Secondary — frosted translucent glass capsule with specular rim
 *  • Text      — quiet transparent action pill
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

    val container = when (style) {
        AppButtonStyle.Primary -> Color.White
        AppButtonStyle.Secondary -> GlassFillMedium
        AppButtonStyle.Text -> Color.Transparent
    }
    val focusedContainer = when (style) {
        AppButtonStyle.Primary -> Color.White
        AppButtonStyle.Secondary -> Color.White
        AppButtonStyle.Text -> GlassFillMedium
    }
    val minHeight = when (size) {
        AppButtonSize.Regular -> d.minTouchTarget
        AppButtonSize.Compact -> 36.dp
    }
    val padding = when (size) {
        AppButtonSize.Regular -> PaddingValues(horizontal = 22.dp, vertical = 11.dp)
        AppButtonSize.Compact -> PaddingValues(horizontal = 14.dp, vertical = 6.dp)
    }

    FocusSurface(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = minHeight),
        enabled = enabled,
        shape = ButtonPillShape,
        containerColor = container,
        focusedContainerColor = focusedContainer,
        specularBorder = style == AppButtonStyle.Secondary,
        focusScale = 1.04f,
        focusRequester = focusRequester
    ) { focused ->
        val contentColor = when {
            style == AppButtonStyle.Primary -> scheme.onPrimary
            style == AppButtonStyle.Secondary && focused -> scheme.onPrimary
            style == AppButtonStyle.Secondary -> Color.White
            focused -> Color.White
            else -> scheme.onSurfaceVariant
        }
        Row(
            modifier = Modifier.padding(padding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(if (size == AppButtonSize.Regular) 19.dp else 16.dp)
                )
                Spacer(Modifier.width(7.dp))
            }
            Text(
                text = text,
                color = contentColor,
                style = if (size == AppButtonSize.Regular) MaterialTheme.typography.labelLarge
                else MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Circular icon action button with subtle glass focus state. */
@Composable
fun AppIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
    enabled: Boolean = true,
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
        focusScale = 1.06f,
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
