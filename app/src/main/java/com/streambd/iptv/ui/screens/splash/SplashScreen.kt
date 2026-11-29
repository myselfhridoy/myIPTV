package com.streambd.iptv.ui.screens.splash

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.streambd.iptv.R
import com.streambd.iptv.ui.navigation.Routes
import com.streambd.iptv.ui.viewmodels.MainViewModel
import com.streambd.iptv.ui.viewmodels.TmdbViewModel
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    navController: NavController,
    mainViewModel: MainViewModel,
    tmdbViewModel: TmdbViewModel
) {
    val scheme = MaterialTheme.colorScheme
    val isTvModeEnabled by mainViewModel.isTvModeEnabled.collectAsState()
    val categories by mainViewModel.liveCategories.collectAsState()
    val channelsMap by mainViewModel.categoryChannels.collectAsState()

    LaunchedEffect(Unit) {
        delay(1200)
        if (isTvModeEnabled && categories.isNotEmpty() && channelsMap.isNotEmpty()) {
            val tvModePlaylists = mainViewModel.tvModePlaylists.value
            val matching = categories
                .filter { tvModePlaylists.isEmpty() || it.name in tvModePlaylists }
                .flatMap { channelsMap[it.name].orEmpty() }
            if (matching.isNotEmpty()) {
                mainViewModel.setCurrentPlaylist(matching)
                mainViewModel.selectChannel(matching.first())
                navController.navigate(Routes.LIVE_PLAYER) {
                    popUpTo(Routes.SPLASH) { inclusive = true }
                }
                return@LaunchedEffect
            }
        }
        navController.navigate(Routes.MAIN) {
            popUpTo(Routes.SPLASH) { inclusive = true }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(32.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(scheme.primaryContainer)
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.app_logo),
                    contentDescription = "StreamBD",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(Modifier.height(22.dp))

            Text(
                text = "StreamBD",
                color = scheme.onBackground,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(24.dp))

            LinearProgressIndicator(
                modifier = Modifier
                    .width(148.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(50)),
                color = scheme.primary,
                trackColor = scheme.surfaceContainerHighest,
                strokeCap = StrokeCap.Round
            )
        }
    }
}
