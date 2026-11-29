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

/**
 * Unified interactive primitive for touch, D-pad, keyboard and TalkBack.
 *
 * Engineered for butter-smooth 60fps performance even on low-end TV boxes
 * (TX3 Mini, Amlogic S905W, Mali-450, 1–2 GB RAM):
 *  • Zero animated drop shadows / neon halos (massive GPU win & cleaner aesthetics)
 *  • Phones/tablets take a zero-animation fast path (no focus observers or zIndex churn)
 *  • Low-end TV boxes swap focus visuals instantaneously in 1 frame — crisp, zero lag
 *  • Capable TVs run a single snappy 100ms graphicsLayer scale (zero recomposition per frame)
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

    // Fast path for phones & tablets: no focus animation machinery at all.
    if (!isTv) {
        val baseModifier = modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .then(if (!enabled) Modifier.graphicsLayer { alpha = 0.4f } else Modifier)
            .clip(shape)
            .background(containerColor)
            .then(
                if (restingBorderColor != Color.Transparent) {
                    Modifier.border(1.dp, restingBorderColor, shape)
                } else Modifier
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

    // TV / D-pad path: crisp white ring + surface elevation + lightweight scale.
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
    val borderColor = if (isFocused && showRing) ringColor else restingBorderColor
    val borderWidth = if (isFocused && showRing) AppTheme.dimens.focusBorderWidth else 1.dp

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
                if (borderColor != Color.Transparent) {
                    Modifier.border(borderWidth, borderColor, shape)
                } else Modifier
            )
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null, // D-pad uses crisp ring + fill instead of ripple overdraw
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
