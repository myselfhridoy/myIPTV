package com.streambd.iptv.ui.screens.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.streambd.iptv.ui.theme.FlixooBlack
import com.streambd.iptv.ui.theme.FlixooPrimary
import com.streambd.iptv.ui.theme.FlixooPrimaryBright
import kotlinx.coroutines.delay

/**
 * Exact Flixoo Pure Black Splash Screen:
 *  • Jet-black `#000000` canvas with subtle `#D50055` ambient radial glow
 *  • Flixoo-inspired dual-layered `#D50055` Play mark (`76.dp`)
 *  • Crisp white `StreamBD` wordmark + sleek `#D50055` progress bar
 */
@Composable
fun SplashScreen(
    onTimeout: () -> Unit
) {
    val alpha = remember { Animatable(0f) }
    val scale = remember { Animatable(0.88f) }

    LaunchedEffect(Unit) {
        alpha.animateTo(1f, animationSpec = tween(420, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(Unit) {
        scale.animateTo(1f, animationSpec = tween(520, easing = FastOutSlowInEasing))
        delay(950)
        onTimeout()
    }

    val ambientGlow = remember {
        Brush.radialGradient(
            colors = listOf(
                FlixooPrimary.copy(alpha = 0.24f),
                FlixooPrimary.copy(alpha = 0.06f),
                Color.Transparent
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FlixooBlack),
        contentAlignment = Alignment.Center
    ) {
        // Subtle Flixoo magenta ambient spotlight behind mark
        Box(
            modifier = Modifier
                .size(320.dp)
                .background(ambientGlow)
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .alpha(alpha.value)
                .scale(scale.value)
                .padding(horizontal = 32.dp)
        ) {
            // Flixoo-style bold layered geometric play emblem
            Canvas(modifier = Modifier.size(width = 74.dp, height = 84.dp)) {
                val w = size.width
                val h = size.height

                // Back bright magenta offset wing
                val backWing = Path().apply {
                    moveTo(w * 0.14f, h * 0.06f)
                    lineTo(w * 0.96f, h * 0.44f)
                    lineTo(w * 0.14f, h * 0.84f)
                    close()
                }
                drawPath(
                    path = backWing,
                    brush = Brush.linearGradient(
                        colors = listOf(FlixooPrimaryBright, FlixooPrimary),
                        start = Offset(0f, 0f),
                        end = Offset(w, h)
                    )
                )

                // Front crisp crimson-magenta play cutout accent
                val frontWing = Path().apply {
                    moveTo(w * 0.06f, h * 0.22f)
                    lineTo(w * 0.72f, h * 0.56f)
                    lineTo(w * 0.06f, h * 0.94f)
                    close()
                }
                drawPath(
                    path = frontWing,
                    color = Color.White.copy(alpha = 0.16f)
                )
            }

            Spacer(Modifier.height(22.dp))

            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.ExtraBold)) {
                        append("Stream")
                    }
                    withStyle(SpanStyle(color = FlixooPrimary, fontWeight = FontWeight.ExtraBold)) {
                        append("BD")
                    }
                },
                fontSize = 30.sp,
                letterSpacing = (-0.6).sp
            )

            Spacer(Modifier.height(6.dp))

            Text(
                text = "LIVE TV · SPORTS · MOVIES",
                color = Color.White.copy(alpha = 0.55f),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 2.4.sp
            )
        }

        LinearProgressIndicator(
            color = FlixooPrimary,
            trackColor = Color.White.copy(alpha = 0.14f),
            strokeCap = StrokeCap.Round,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 44.dp)
                .width(124.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(50))
        )
    }
}
