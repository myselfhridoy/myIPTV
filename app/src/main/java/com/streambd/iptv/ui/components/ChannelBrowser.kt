package com.streambd.iptv.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp
import com.streambd.iptv.data.models.Channel
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.theme.AppTheme

/**
 * Exact PlayZ TV 4-Column Circular-Logo Channel Grid (Screenshots 7, 8, 9, 10):
 *  • Phone portrait: crisp 4-column grid with tight `6.dp` spacing
 *  • Tablet / Landscape / TV: adaptive multi-column cards
 *
 * TV FOCUS
 * --------
 * The grid owns its focus entry point instead of relying on
 * `Modifier.initialFocus()` on item 0:
 *
 *  • it waits for the channels to actually exist (`LaunchedEffect(size)`),
 *    which a one-shot request made during the loading/empty state never did —
 *    the screen then opened with no focus ring at all and the D-pad appeared
 *    dead until the user pressed OK blindly;
 *  • it scrolls to, and focuses, the channel the user last had focus on
 *    (`rememberSaveable`, so it also survives going into the player and back);
 *  • `awaitFocus()` retries per frame, so a late-attaching lazy item is fine.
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
        GridCells.Fixed(4)
    } else {
        GridCells.Adaptive(minSize = d.channelCardWidth)
    }

    var lastFocusedIndex by rememberSaveable { mutableIntStateOf(-1) }
    val focusIndex = if (lastFocusedIndex in channels.indices) lastFocusedIndex else 0
    val gridState = rememberLazyGridState()
    val focusRequester = remember { FocusRequester() }
    // Granted once per screen instance: later list changes (typing in the
    // search box, switching group) must not yank focus out of the text field.
    var focusGranted by remember { mutableStateOf(false) }

    LaunchedEffect(channels.size, isTv) {
        if (!isTv || channels.isEmpty() || focusGranted) return@LaunchedEffect
        runCatching { gridState.scrollToItem(focusIndex) }
        focusGranted = focusRequester.awaitFocus()
    }

    LazyVerticalGrid(
        columns = columns,
        state = gridState,
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(
            start = 10.dp,
            end = 10.dp,
            top = 6.dp,
            bottom = 32.dp
        ),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        itemsIndexed(
            items = channels,
            key = { idx, ch -> "grid_${idx}_${ch.name}_${ch.url}" }
        ) { idx, channel ->
            ChannelCard(
                name = channel.name,
                logoUrl = channel.logo,
                modifier = Modifier
                    .onFocusChanged { if (it.isFocused) lastFocusedIndex = idx }
                    .then(
                        if (idx == focusIndex && isTv) Modifier.focusRequester(focusRequester)
                        else Modifier
                    ),
                onClick = { onChannelClick(channel) }
            )
        }
    }
}
