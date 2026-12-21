package com.streambd.iptv.ui.screens.splash

import android.content.res.Configuration
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.streambd.iptv.R
import com.streambd.iptv.ui.theme.PlayzPrimary
import kotlinx.coroutines.delay

/**
 * StreamBD Splash Screen displaying the app's authentic `splash_portrait` /
 * `splash_landscape` brand logo artwork with a smooth fade-in and sleek bottom progress bar.
 */
@Composable
fun SplashScreen(onTimeout: () -> Unit) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    val splashImage = if (isLandscape) {
        R.drawable.splash_landscape
    } else {
        R.drawable.splash_portrait
    }

    val alpha = remember { Animatable(0f) }
    val scale = remember { Animatable(1.06f) }

    LaunchedEffect(Unit) {
        alpha.animateTo(1f, animationSpec = tween(420, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(Unit) {
        // Netflix-style settle: artwork eases from a slight zoom to rest.
        scale.animateTo(1f, animationSpec = tween(1400, easing = FastOutSlowInEasing))
    }

    LaunchedEffect(Unit) {
        delay(1750)
        onTimeout()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF050507))
    ) {
        Image(
            painter = painterResource(id = splashImage),
            contentDescription = "StreamBD Logo",
            modifier = Modifier
                .fillMaxSize()
                .alpha(alpha.value)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                },
            contentScale = ContentScale.Crop
        )

        LinearProgressIndicator(
            color = PlayzPrimary,
            trackColor = Color.White.copy(alpha = 0.14f),
            strokeCap = StrokeCap.Round,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 44.dp)
                .width(128.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(50))
        )
    }
}
