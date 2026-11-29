package com.streambd.iptv.ui.screens.live

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.streambd.iptv.data.models.Channel
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.components.CategoryGridSkeleton
import com.streambd.iptv.ui.components.CategoryTile
import com.streambd.iptv.ui.components.ChannelCard
import com.streambd.iptv.ui.components.EmptyState
import com.streambd.iptv.ui.components.M3PillSearchBar
import com.streambd.iptv.ui.components.initialFocus
import com.streambd.iptv.ui.navigation.Routes
import com.streambd.iptv.ui.theme.AppTheme
import com.streambd.iptv.ui.viewmodels.MainViewModel

/**
 * Material 3 Expressive Live TV screen:
 *  • Google-style M3 Pill Search Bar integrated at top
 *  • Expressive editorial header with live channel count
 *  • Vibrant M3 Expressive Bento Category Cards (Light & Dark Material You!)
 */
@Composable
fun LiveTvScreen(
    viewModel: MainViewModel,
    navController: NavController,
    onMenuClick: (() -> Unit)? = null
) {
    val categories by viewModel.liveCategories.collectAsState()
    val allChannelsMap by viewModel.categoryChannels.collectAsState()
    val isLoading by viewModel.isLoadingLive.collectAsState()

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var isSearchFocused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    val device = LocalDeviceProfile.current
    val isTv = device.isTv
    val d = AppTheme.dimens
    val scheme = MaterialTheme.colorScheme

    val totalChannels = remember(allChannelsMap) {
        allChannelsMap.values.sumOf { it.size }
    }

    val searchResults = remember(allChannelsMap, searchQuery) {
        if (searchQuery.isBlank()) emptyList()
        else allChannelsMap.values
            .flatten()
            .filter { it.name.contains(searchQuery, ignoreCase = true) }
            .distinctBy { "${it.name}|${it.url}" }
    }

    val currentSearchResults by rememberUpdatedState(searchResults)

    val openChannel: (Channel) -> Unit = { channel ->
        viewModel.setCurrentPlaylist(currentSearchResults)
        viewModel.selectChannel(channel)
        navController.navigate(Routes.LIVE_PLAYER) { launchSingleTop = true }
    }

    BackHandler(enabled = searchQuery.isNotEmpty() || isSearchFocused) {
        if (isSearchFocused) focusManager.clearFocus()
        else searchQuery = ""
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
    ) {
        M3PillSearchBar(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            placeholder = "Search live channels",
            leadingIcon = if (onMenuClick != null && !isTv) Icons.Default.Menu else null,
            leadingDescription = "Menu",
            onLeadingClick = onMenuClick,
            onFocusChanged = { isSearchFocused = it }
        )

        when {
            searchQuery.isNotBlank() -> {
                if (searchResults.isEmpty()) {
                    EmptyState(
                        title = "No channels found",
                        message = "No matches for “$searchQuery”.",
                        icon = Icons.Default.Tv
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = d.channelCardWidth),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = d.screenPaddingH,
                            end = d.screenPaddingH,
                            top = d.spaceSm,
                            bottom = d.bottomBarClearance
                        ),
                        horizontalArrangement = Arrangement.spacedBy(d.gridGap),
                        verticalArrangement = Arrangement.spacedBy(d.gridGap)
                    ) {
                        itemsIndexed(
                            items = searchResults,
                            key = { index, ch -> "sr_${index}_${ch.name}_${ch.url}" }
                        ) { index, channel ->
                            ChannelCard(
                                name = channel.name,
                                logoUrl = channel.logo,
                                subtitle = channel.group.takeIf { it.isNotBlank() },
                                modifier = if (index == 0) Modifier.initialFocus() else Modifier,
                                onClick = { openChannel(channel) }
                            )
                        }
                    }
                }
            }

            isLoading && categories.isEmpty() -> CategoryGridSkeleton()

            categories.isEmpty() -> EmptyState(
                title = "No categories available",
                message = "Check your internet connection and try again.",
                icon = Icons.Default.Tv
            )

            else -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = d.screenPaddingH + 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Categories",
                        color = scheme.onBackground,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() }
                    )
                    if (totalChannels > 0) {
                        Text(
                            text = "$totalChannels channels",
                            color = scheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = if (isTv) 188.dp else 156.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = d.screenPaddingH,
                        end = d.screenPaddingH,
                        top = 6.dp,
                        bottom = d.bottomBarClearance
                    ),
                    horizontalArrangement = Arrangement.spacedBy(d.gridGap),
                    verticalArrangement = Arrangement.spacedBy(d.gridGap)
                ) {
                    itemsIndexed(
                        items = categories,
                        key = { index, cat -> "cat_${index}_${cat.name}" }
                    ) { index, category ->
                        CategoryTile(
                            name = category.name,
                            logoUrl = category.logo,
                            channelCount = allChannelsMap[category.name]?.size,
                            modifier = if (index == 0) Modifier.initialFocus() else Modifier,
                            onClick = {
                                viewModel.selectCategory(category)
                                navController.navigate(Routes.LIVE_CATEGORY_CHANNELS) {
                                    launchSingleTop = true
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
