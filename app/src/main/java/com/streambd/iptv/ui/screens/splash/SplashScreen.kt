package com.streambd.iptv.ui.screens.splash

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.streambd.iptv.BuildConfig
import kotlinx.coroutines.delay

/**
 * Bespoke Cinema Crimson Splash Screen — built from zero with a crisp
 * geometric play emblem, tracked wordmark, subtle atmospheric crimson glow,
 * and slim rounded progress rail.
 */
@Composable
fun SplashScreen(onTimeout: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val primary = scheme.primary

    val radialGlow = remember(primary) {
        Brush.radialGradient(
            colors = listOf(
                primary.copy(alpha = 0.22f),
                primary.copy(alpha = 0.06f),
                Color.Transparent
            ),
            radius = 520f
        )
    }

    val emblemGradient = remember(primary) {
        Brush.linearGradient(
            colors = listOf(
                primary,
                Color(0xFFB31227)
            )
        )
    }

    LaunchedEffect(Unit) {
        delay(1300)
        onTimeout()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
            .background(radialGlow)
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Custom Crimson Cinema Emblem
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(emblemGradient),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "StreamBD",
                    tint = Color.White,
                    modifier = Modifier.size(46.dp)
                )
            }

            Spacer(Modifier.height(22.dp))

            // Bespoke STREAM·BD wordmark
            Text(
                text = buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            color = scheme.onBackground,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.6.sp
                        )
                    ) {
                        append("STREAM")
                    }
                    withStyle(
                        SpanStyle(
                            color = scheme.primary,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.6.sp
                        )
                    ) {
                        append("BD")
                    }
                },
                style = MaterialTheme.typography.headlineLarge
            )

            Spacer(Modifier.height(6.dp))

            Text(
                text = "LIVE TV  ·  SPORTS  ·  CINEMA",
                color = scheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
                letterSpacing = 2.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 44.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LinearProgressIndicator(
                modifier = Modifier
                    .width(124.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(50)),
                color = scheme.primary,
                trackColor = scheme.surfaceContainerHighest,
                strokeCap = StrokeCap.Round
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "v${BuildConfig.VERSION_NAME}",
                    color = scheme.onSurfaceVariant.copy(alpha = 0.72f),
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}
