package com.streambd.iptv.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.theme.AppTheme
import com.streambd.iptv.ui.theme.FocusRingWhite
import com.streambd.iptv.ui.theme.GlassBorderBrush
import com.streambd.iptv.ui.theme.GlassSurfaceSheen

/**
 * Unified Liquid Glass interactive primitive for touch, D-pad, keyboard & TalkBack.
 *
 * Engineered for full 60fps performance on weak Android TV boxes (TX3 Mini / 1–2 GB RAM):
 *  • Pure 2D specular gradient rims (`specularBorder = true`) — zero blur or shadow lag
 *  • Phones/tablets run a zero-animation fast path
 *  • Low-end TV boxes snap focus states in 1 frame
 *  • Capable TVs run a single snappy 100ms graphicsLayer scale
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FocusSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    shape: Shape = MaterialTheme.shapes.medium,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    focusedContainerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    focusScale: Float = AppTheme.dimens.focusScale,
    showRing: Boolean = true,
    restingBorderColor: Color = Color.Transparent,
    specularBorder: Boolean = false,
    glassSheen: Boolean = false,
    ringColor: Color = FocusRingWhite,
    role: Role = Role.Button,
    focusRequester: FocusRequester? = null,
    onFocused: (() -> Unit)? = null,
    contentAlignment: Alignment = Alignment.Center,
    propagateMinConstraints: Boolean = false,
    content: @Composable BoxScope.(focused: Boolean) -> Unit
) {
    val device = LocalDeviceProfile.current
    val isTv = device.isTv
    val interactionSource = remember { MutableInteractionSource() }

    if (!isTv) {
        val baseModifier = modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .then(if (!enabled) Modifier.graphicsLayer { alpha = 0.4f } else Modifier)
            .clip(shape)
            .background(containerColor)
            .then(if (glassSheen) Modifier.background(GlassSurfaceSheen) else Modifier)
            .then(
                when {
                    specularBorder -> Modifier.border(0.85.dp, GlassBorderBrush, shape)
                    restingBorderColor != Color.Transparent ->
                        Modifier.border(0.85.dp, restingBorderColor, shape)
                    else -> Modifier
                }
            )
            .combinedClickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = enabled,
                role = role,
                onClick = onClick,
                onLongClick = onLongClick
            )

        Box(
            modifier = baseModifier,
            contentAlignment = contentAlignment,
            propagateMinConstraints = propagateMinConstraints
        ) {
            content(false)
        }
        return
    }

    val isFocused by interactionSource.collectIsFocusedAsState()

    if (onFocused != null) {
        val currentOnFocused by rememberUpdatedState(onFocused)
        LaunchedEffect(isFocused) {
            if (isFocused) currentOnFocused()
        }
    }

    val reduceMotion = device.reduceMotion
    val targetScale = if (isFocused && enabled) focusScale else 1f
    val animatedScale = if (reduceMotion || focusScale == 1f) {
        null
    } else {
        animateFloatAsState(
            targetValue = targetScale,
            animationSpec = tween(durationMillis = 100),
            label = "tvFocusScale"
        )
    }

    val background = if (isFocused) focusedContainerColor else containerColor
    val borderWidth = if (isFocused && showRing) AppTheme.dimens.focusBorderWidth else 0.85.dp

    Box(
        modifier = modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .then(if (isFocused && focusScale > 1f) Modifier.zIndex(1f) else Modifier)
            .then(
                if (animatedScale != null || targetScale != 1f || !enabled) {
                    Modifier.graphicsLayer {
                        val s = animatedScale?.value ?: targetScale
                        scaleX = s
                        scaleY = s
                        alpha = if (enabled) 1f else 0.4f
                    }
                } else Modifier
            )
            .clip(shape)
            .background(background)
            .then(
                if (glassSheen && !reduceMotion) Modifier.background(GlassSurfaceSheen)
                else Modifier
            )
            .then(
                when {
                    isFocused && showRing -> Modifier.border(borderWidth, ringColor, shape)
                    specularBorder -> Modifier.border(0.85.dp, GlassBorderBrush, shape)
                    restingBorderColor != Color.Transparent ->
                        Modifier.border(0.85.dp, restingBorderColor, shape)
                    else -> Modifier
                }
            )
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
        content(isFocused)
    }
}
