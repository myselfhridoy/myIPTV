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
 * Exact PlayZ TV 3-Column Circular-Logo Channel Grid (`fragment_channel.xml` + `item_channel.xml`):
 *  • Phone portrait: crisp 3-column midnight-bordered grid with white circular logo badges
 *  • Tablet / Landscape / TV: adaptive multi-column cards with `#3A5BFE` focus ring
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
            top = 10.dp,
            bottom = 32.dp
        ),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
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
