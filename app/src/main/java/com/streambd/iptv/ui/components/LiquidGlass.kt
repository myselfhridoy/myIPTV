package com.streambd.iptv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.theme.GlassBorderBrush
import com.streambd.iptv.ui.theme.GlassFillMedium
import com.streambd.iptv.ui.theme.GlassOverlayDark
import com.streambd.iptv.ui.theme.GlassOverlaySoft
import com.streambd.iptv.ui.theme.GlassSurfaceSheen

/**
 * Pure 2D Liquid Glass surface modifier (Apple TV+ / iOS 26 style).
 *
 * Uses translucent frosted fills + top-lit specular gradient rim borders
 * instead of hardware RenderEffect blur, delivering optical glass depth
 * at full 60fps even on Android 7.0 / low-RAM Mali-450 TV boxes.
 */
fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(20.dp),
    containerColor: Color = GlassOverlayDark,
    sheen: Boolean = true,
    borderWidth: Dp = 0.85.dp
): Modifier = this
    .clip(shape)
    .background(containerColor)
    .then(if (sheen) Modifier.background(GlassSurfaceSheen) else Modifier)
    .border(borderWidth, GlassBorderBrush, shape)

/**
 * Subtle studio ambient top spotlight drawn in a single 2D canvas pass.
 * Automatically skipped on `reduceMotion` low-end TV boxes.
 */
fun Modifier.ambientStudioGlow(
    tint: Color = Color(0x16FFFFFF),
    radiusFraction: Float = 0.95f
): Modifier = composed {
    val reduceMotion = LocalDeviceProfile.current.reduceMotion
    if (reduceMotion) return@composed this
    this.drawBehind {
        val radius = size.width.coerceAtLeast(size.height) * radiusFraction
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(tint, Color.Transparent),
                center = Offset(size.width * 0.5f, -size.height * 0.08f),
                radius = radius.coerceAtLeast(1f)
            )
        )
    }
}

/**
 * Circular Liquid Glass icon button for floating headers and cinema overlays.
 */
@Composable
fun GlassCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    iconSize: Dp = 20.dp,
    tint: Color = Color.White,
    containerColor: Color = GlassOverlaySoft,
    focusRequester: FocusRequester? = null
) {
    FocusSurface(
        onClick = onClick,
        modifier = modifier.size(size),
        shape = CircleShape,
        containerColor = containerColor,
        focusedContainerColor = Color.White,
        specularBorder = true,
        focusScale = 1.08f,
        focusRequester = focusRequester
    ) { focused ->
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (focused) Color(0xFF050507) else tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Pill-shaped Liquid Glass action chip (icon + label) used across floating
 * headers, spotlight banners, and player quick-action bars.
 */
@Composable
fun GlassPillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    selected: Boolean = false,
    accentDot: Color? = null,
    containerColor: Color = GlassOverlaySoft,
    focusRequester: FocusRequester? = null
) {
    val pillShape = RoundedCornerShape(50)
    val baseFill = if (selected) Color.White else containerColor

    FocusSurface(
        onClick = onClick,
        modifier = modifier,
        shape = pillShape,
        containerColor = baseFill,
        focusedContainerColor = Color.White,
        specularBorder = !selected,
        focusScale = 1.05f,
        focusRequester = focusRequester
    ) { focused ->
        val fg = if (focused || selected) Color(0xFF050507) else Color.White
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (accentDot != null) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accentDot)
                )
                Spacer(Modifier.width(6.dp))
            }
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = label,
                color = fg,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

/** Static translucent Liquid Glass badge pill (non-interactive). */
@Composable
fun GlassBadge(
    text: String,
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
    dotColor: Color? = null,
    containerColor: Color = GlassFillMedium
) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier = modifier
            .clip(shape)
            .background(containerColor)
            .border(0.75.dp, GlassBorderBrush, shape)
            .padding(horizontal = 9.dp, vertical = 3.5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (dotColor != null) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = text,
            color = tint,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}
