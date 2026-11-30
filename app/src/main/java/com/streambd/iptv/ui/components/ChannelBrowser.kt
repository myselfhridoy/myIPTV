package com.streambd.iptv.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.streambd.iptv.data.models.Channel
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.theme.AppTheme

/**
 * Exact Flixoo 3-Column White Rounded Channel Grid (`tv_channels_view_all_screen.dart`):
 *  • Phone portrait: crisp 3-column grid (`crossAxisCount: 3`, `10.dp` spacing)
 *  • Tablet / Landscape / TV: adaptive multi-column white logo tiles with TV focus
 */
@Composable
fun ChannelBrowser(
    channels: List<Channel>,
    @Suppress("UNUSED_PARAMETER") selectedGroup: String,
    onChannelClick: (Channel) -> Unit,
    modifier: Modifier = Modifier
) {
    val d = AppTheme.dimens
    val device = LocalDeviceProfile.current
    val isTv = device.isTv
    val columns = if (!isTv && !device.isLandscape && device.screenWidthDp < 600) {
        GridCells.Fixed(3)
    } else {
        GridCells.Adaptive(minSize = d.channelCardWidth)
    }

    LazyVerticalGrid(
        columns = columns,
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(
            start = d.screenPaddingH,
            end = d.screenPaddingH,
            top = 12.dp,
            bottom = 32.dp
        ),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        itemsIndexed(
            items = channels,
            key = { idx, ch -> "grid_${idx}_${ch.name}_${ch.url}" }
        ) { idx, channel ->
            ChannelCard(
                name = channel.name,
                logoUrl = channel.logo,
                modifier = if (idx == 0 && isTv) Modifier.initialFocus() else Modifier,
                onClick = { onChannelClick(channel) }
            )
        }
    }
}
