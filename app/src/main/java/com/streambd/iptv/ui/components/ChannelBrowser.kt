package com.streambd.iptv.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed as listItemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.streambd.iptv.data.models.Channel
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.theme.AppTheme

@Composable
fun ChannelBrowser(
    channels: List<Channel>,
    selectedGroup: String,
    onChannelClick: (Channel) -> Unit,
    modifier: Modifier = Modifier
) {
    val d = AppTheme.dimens
    val isTv = LocalDeviceProfile.current.isTv

    if (selectedGroup == "All") {
        val grouped = remember(channels) { channels.groupBy { it.group.ifBlank { "Channels" } } }
        val sections = remember(grouped) { grouped.entries.toList() }

        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(top = 4.dp, bottom = 32.dp)
        ) {
            listItemsIndexed(
                items = sections,
                key = { idx, entry -> "sec_${idx}_${entry.key}" }
            ) { secIdx, (groupName, groupChannels) ->
                SectionHeader(title = groupName)
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .restoreFocus(),
                    contentPadding = PaddingValues(horizontal = d.screenPaddingH, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(d.gridGap)
                ) {
                    listItemsIndexed(
                        items = groupChannels,
                        key = { idx, ch -> "ch_${secIdx}_${idx}_${ch.name}_${ch.url}" }
                    ) { chIdx, channel ->
                        ChannelCard(
                            name = channel.name,
                            logoUrl = channel.logo,
                            modifier = Modifier
                                .width(d.channelCardWidth)
                                .then(if (secIdx == 0 && chIdx == 0 && isTv) Modifier.initialFocus() else Modifier),
                            onClick = { onChannelClick(channel) }
                        )
                    }
                }
                Spacer(Modifier.height(d.spaceMd))
            }
        }
    } else {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = d.channelCardWidth),
            modifier = modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(
                start = d.screenPaddingH,
                end = d.screenPaddingH,
                top = d.spaceSm,
                bottom = 32.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(d.gridGap),
            verticalArrangement = Arrangement.spacedBy(d.gridGap)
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
}
