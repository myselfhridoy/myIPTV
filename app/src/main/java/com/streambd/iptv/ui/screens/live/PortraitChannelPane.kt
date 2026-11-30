package com.streambd.iptv.ui.screens.live

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.streambd.iptv.data.models.Channel
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.components.ChannelCard
import com.streambd.iptv.ui.theme.PlayzAppGlassBrush

/**
 * Exact PlayZ TV Portrait Channel Grid Pane (Screenshot 14):
 * 4-column circular-logo channel card grid directly below the 16:9 player.
 */
@Composable
fun PortraitChannelPane(
    current: Channel,
    channels: List<Channel>,
    onChannelClick: (Channel) -> Unit,
    modifier: Modifier = Modifier
) {
    val device = LocalDeviceProfile.current
    val currentIndex = remember(current.name, current.group, channels) {
        channels.indexOfFirst { it.name == current.name && it.group == current.group }
    }
    val gridState = rememberLazyGridState(
        initialFirstVisibleItemIndex = (currentIndex - 4).coerceAtLeast(0)
    )
    LaunchedEffect(currentIndex) {
        if (currentIndex >= 0) gridState.animateScrollToItem((currentIndex - 4).coerceAtLeast(0))
    }

    val columns = if (!device.isTv && device.screenWidthDp < 600) {
        GridCells.Fixed(4)
    } else {
        GridCells.Adaptive(minSize = 100.dp)
    }

    Column(
        modifier = modifier
            .background(PlayzAppGlassBrush)
            .navigationBarsPadding()
    ) {
        LazyVerticalGrid(
            state = gridState,
            columns = columns,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            itemsIndexed(
                items = channels,
                key = { index, ch -> "$index|${ch.name}|${ch.url}" }
            ) { _, channel ->
                val isCurrent = channel.name == current.name && channel.group == current.group
                ChannelCard(
                    name = channel.name,
                    logoUrl = channel.logo,
                    isSelected = isCurrent,
                    onClick = { onChannelClick(channel) }
                )
            }
        }
    }
}
