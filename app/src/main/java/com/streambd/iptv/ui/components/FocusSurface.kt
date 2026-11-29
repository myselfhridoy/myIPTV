package com.streambd.iptv.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.theme.AppTheme

/**
 * Pure Material 3 tonal interactive surface (touch + TV D-pad).
 * Zero glow/shadow bloat — uses M3 tonal surface elevation on touch
 * and a crisp M3 `primary` focus ring + subtle scale on TV D-pad.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FocusSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    shape: Shape = MaterialTheme.shapes.medium,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    focusedContainerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    restingBorderColor: Color = Color.Transparent,
    ringColor: Color = MaterialTheme.colorScheme.primary,
    showRing: Boolean = true,
    focusScale: Float = AppTheme.dimens.focusScale,
    focusRequester: FocusRequester? = null,
    onFocused: (() -> Unit)? = null,
    role: Role? = null,
    contentAlignment: Alignment = Alignment.Center,
    propagateMinConstraints: Boolean = false,
    content: @Composable BoxScope.(focused: Boolean) -> Unit
) {
    val device = LocalDeviceProfile.current
    val d = AppTheme.dimens
    val isTv = device.isTv
    val reduceMotion = device.reduceMotion

    if (!isTv) {
        val interactionSource = remember { MutableInteractionSource() }
        val borderMod = if (restingBorderColor != Color.Transparent) {
            Modifier.border(1.dp, restingBorderColor, shape)
        } else Modifier

        Box(
            modifier = modifier
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .clip(shape)
                .background(containerColor)
                .then(borderMod)
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = androidx.compose.material.ripple.rememberRipple(),
                    enabled = enabled,
                    role = role,
                    onClick = onClick,
                    onLongClick = onLongClick
                ),
            contentAlignment = contentAlignment,
            propagateMinConstraints = propagateMinConstraints
        ) {
            content(false)
        }
        return
    }

    var focused by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }

    val targetScale = if (focused) focusScale else 1f
    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = if (reduceMotion || focusScale == 1f) snap()
        else tween(durationMillis = 100, easing = FastOutSlowInEasing),
        label = "focusScale"
    )

    val bgColor = if (focused) focusedContainerColor else containerColor
    val borderColor = when {
        focused && showRing -> ringColor
        restingBorderColor != Color.Transparent -> restingBorderColor
        else -> Color.Transparent
    }
    val borderWidth = if (focused && showRing) d.focusBorderWidth else 1.dp

    Box(
        modifier = modifier
            .then(if (focused && focusScale > 1f) Modifier.zIndex(1f) else Modifier)
            .then(
                if (scale != 1f) {
                    Modifier.graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                } else Modifier
            )
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { state ->
                val now = state.isFocused
                if (now != focused) {
                    focused = now
                    if (now) onFocused?.invoke()
                }
            }
            .clip(shape)
            .background(bgColor)
            .then(
                if (borderColor != Color.Transparent) Modifier.border(borderWidth, borderColor, shape)
                else Modifier
            )
            .focusable(enabled = enabled, interactionSource = interactionSource)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = role,
                onClick = onClick,
                onLongClick = onLongClick
            ),
        contentAlignment = contentAlignment,
        propagateMinConstraints = propagateMinConstraints
    ) {
        content(focused)
    }
}
