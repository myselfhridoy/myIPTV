package com.streambd.iptv.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile

/**
 * Compact "now playing" indicator — 3 vertical bars.
 *
 * On capable phones/TVs the bars pulse out of phase; on low-RAM TV boxes
 * (`reduceMotion = true`) they render as crisp static staggered bars with
 * zero per-frame redraws.
 */
@Composable
fun EqualizerBars(
    modifier: Modifier = Modifier,
    color: Color,
    barCount: Int = 3,
    barWidth: Dp = 3.dp,
    maxHeight: Dp = 14.dp,
    minHeight: Dp = 4.dp
) {
    val reduceMotion = LocalDeviceProfile.current.reduceMotion

    if (reduceMotion) {
        val staticFractions = floatArrayOf(0.55f, 1.0f, 0.72f)
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            for (i in 0 until barCount) {
                val f = staticFractions[i % staticFractions.size]
                val h = minHeight + (maxHeight - minHeight) * f
                Box(
                    modifier = Modifier
                        .width(barWidth)
                        .height(h)
                        .clip(RoundedCornerShape(1.dp))
                        .background(color)
                )
            }
        }
        return
    }

    val transition = rememberInfiniteTransition(label = "eq")

    val heights = (0 until barCount).map { i ->
        transition.animateFloat(
            initialValue = minHeight.value,
            targetValue = maxHeight.value,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = 380 + i * 130,
                    easing = FastOutSlowInEasing
                ),
                repeatMode = RepeatMode.Reverse
            ),
            label = "eqBar$i"
        )
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        heights.forEach { h ->
            Box(
                modifier = Modifier
                    .width(barWidth)
                    .height(h.value.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(color)
            )
        }
    }
}
