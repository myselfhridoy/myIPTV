package com.streambd.iptv.ui.screens.search

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.streambd.iptv.data.models.Channel
import com.streambd.iptv.data.models.TmdbMedia
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.components.AppSearchField
import com.streambd.iptv.ui.components.BackdropCard
import com.streambd.iptv.ui.components.ChannelCard
import com.streambd.iptv.ui.components.CircularLogoTile
import com.streambd.iptv.ui.components.EmptyState
import com.streambd.iptv.ui.components.ErrorState
import com.streambd.iptv.ui.components.InlineRetryNotice
import com.streambd.iptv.ui.components.PosterCard
import com.streambd.iptv.ui.components.ScreenHeader
import com.streambd.iptv.ui.components.SectionHeader
import com.streambd.iptv.ui.navigation.Routes
import com.streambd.iptv.ui.theme.AppTheme
import com.streambd.iptv.ui.theme.PlayzAppGlassBrush
import com.streambd.iptv.ui.theme.PlayzPrimary
import com.streambd.iptv.ui.viewmodels.MainViewModel
import com.streambd.iptv.ui.viewmodels.TmdbViewModel
import java.util.Locale

/**
 * Unified Search (opened from the Movies / Live TV / More header search
 * icons; the 4 tabs stay as they are).
 *
 *  • Blank state: search field on top, then "Top Searches" as a 16:9
 *    backdrop rail and "Trending Now" as a poster rail — both derived
 *    from real TMDB trending data, plus a Live Channels circular-logo
 *    rail from channels already loaded (no fake search history).
 *  • Typing: "Movies & Shows" poster grid + "Channels" logo grid.
 *    The all-category channel load starts on the first keystroke, not
 *    when the screen opens.
 */
@Composable
fun SearchScreen(
    mainViewModel: MainViewModel,
    tmdbViewModel: TmdbViewModel,
    navController: NavController
) {
    val context = LocalContext.current
    val device = LocalDeviceProfile.current
    val isTv = device.isTv
    val isPhonePortrait = !isTv && !device.isLandscape && device.screenWidthDp < 600
    val d = AppTheme.dimens

    val trendingMovies by tmdbViewModel.trendingMovies.collectAsStateWithLifecycle()
    val trendingTv by tmdbViewModel.trendingTv.collectAsStateWithLifecycle()
    val searchResults by tmdbViewModel.searchResults.collectAsStateWithLifecycle()
    val isSearchLoading by tmdbViewModel.isSearchLoading.collectAsStateWithLifecycle()
    val searchError by tmdbViewModel.searchError.collectAsStateWithLifecycle()

    val categories by mainViewModel.liveCategories.collectAsStateWithLifecycle()
    val allChannelsMap by mainViewModel.categoryChannels.collectAsStateWithLifecycle()
    val searchLoadProgress by mainViewModel.searchLoadProgress.collectAsStateWithLifecycle()
    val categoryErrors by mainViewModel.categoryErrors.collectAsStateWithLifecycle()

    var query by rememberSaveable { mutableStateOf("") }
    var channelLoadStarted by rememberSaveable { mutableStateOf(false) }

    // Prefetch a few sources for the blank-state Live Channels rail,
    // same guarded pattern as Home / Live TV.
    LaunchedEffect(categories) {
        categories.take(3).forEach { cat ->
            if (allChannelsMap[cat.name].isNullOrEmpty()) {
                mainViewModel.fetchChannelsForCategory(cat.name, cat.url)
            }
        }
    }

    val loadedChannels = remember(allChannelsMap, categories) {
        val seen = HashSet<String>()
        buildList {
            categories.forEach { cat ->
                allChannelsMap[cat.name].orEmpty().forEach { ch ->
                    if (seen.add("${ch.name.lowercase()}|${ch.url}")) add(ch)
                }
            }
        }
    }

    val channelResults = remember(query, loadedChannels) {
        if (query.isBlank()) emptyList()
        else loadedChannels.filter {
            it.name.contains(query, ignoreCase = true) ||
                it.group.contains(query, ignoreCase = true)
        }
    }

    val openMedia: (TmdbMedia) -> Unit = { media ->
        tmdbViewModel.selectMedia(media)
        navController.navigate(Routes.TMDB_DETAILS) { launchSingleTop = true }
    }
    val openChannel: (Channel, List<Channel>) -> Unit = { channel, playlist ->
        mainViewModel.setCurrentPlaylist(playlist)
        mainViewModel.selectChannel(channel)
        navController.navigate(Routes.LIVE_PLAYER) { launchSingleTop = true }
    }

    BackHandler {
        if (query.isNotBlank()) {
            query = ""
            tmdbViewModel.search("", context)
        } else {
            navController.popBackStack()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PlayzAppGlassBrush)
    ) {
        ScreenHeader(
            title = "Search",
            subtitle = "Movies, channels and shows",
            onBack = { navController.popBackStack() }
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (isTv) d.screenPaddingH else 16.dp, vertical = 6.dp)
        ) {
            AppSearchField(
                query = query,
                onQueryChange = { q ->
                    val firstKeystroke = query.isBlank() && q.isNotBlank()
                    query = q
                    tmdbViewModel.search(q, context)
                    if (firstKeystroke && !channelLoadStarted) {
                        channelLoadStarted = true
                        mainViewModel.loadAllCategoriesForSearch()
                    }
                },
                placeholder = "Search movies, shows, channels…",
                autoFocus = true
            )
        }

        if (query.isBlank()) {
            // ── Blank state: trending-derived rails ──────────────────────
            if (isTv) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 36.dp)
                ) {
                    SearchBlankRails(
                        topSearches = trendingMovies.take(10),
                        trending = (trendingMovies + trendingTv).distinctBy { it.id }.take(15),
                        channels = loadedChannels.take(18),
                        isTv = true,
                        onMedia = openMedia,
                        onChannel = { openChannel(it, loadedChannels) }
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = d.bottomBarClearance)
                ) {
                    item(key = "blank_rails") {
                        SearchBlankRails(
                            topSearches = trendingMovies.take(10),
                            trending = (trendingMovies + trendingTv).distinctBy { it.id }.take(15),
                            channels = loadedChannels.take(24),
                            isTv = false,
                            onMedia = openMedia,
                            onChannel = { openChannel(it, loadedChannels) }
                        )
                    }
                }
            }
        } else {
            // ── Results: Movies & Shows grid, then Channels grid ─────────
            if (searchLoadProgress != null) {
                val progress = searchLoadProgress
                LinearProgressIndicator(
                    progress = {
                        if (progress != null && progress.second > 0) {
                            (progress.first.toFloat() / progress.second.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                    },
                    color = PlayzPrimary,
                    modifier = Modifier.fillMaxWidth().height(3.dp)
                )
            }
            val unresolvedErrors = categories.any {
                it.name in categoryErrors && allChannelsMap[it.name] == null
            }
            if (searchLoadProgress == null && unresolvedErrors) {
                InlineRetryNotice(
                    message = "Some categories could not be searched.",
                    onRetry = { mainViewModel.loadAllCategoriesForSearch() }
                )
            }

            val posterColumns = if (isPhonePortrait) GridCells.Fixed(3)
            else GridCells.Adaptive(minSize = d.posterCardWidth)

            LazyVerticalGrid(
                columns = posterColumns,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = if (isTv) d.screenPaddingH else 12.dp,
                    end = if (isTv) d.screenPaddingH else 12.dp,
                    top = 8.dp,
                    bottom = d.bottomBarClearance
                ),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(
                    key = "movies_header",
                    span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }
                ) {
                    SectionHeader(title = "Movies & Shows")
                }

                when {
                    searchError && searchResults.isEmpty() -> item(
                        key = "movies_error",
                        span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }
                    ) {
                        ErrorState(
                            title = "Search unavailable",
                            message = "Could not search right now. Check your connection and try again.",
                            onRetry = { tmdbViewModel.search(query, context) }
                        )
                    }
                    !isSearchLoading && searchResults.isEmpty() -> item(
                        key = "movies_empty",
                        span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }
                    ) {
                        EmptyState(
                            title = "No movies or shows for \"$query\"",
                            message = "Try a different title.",
                            icon = Icons.Filled.Search
                        )
                    }
                    else -> gridItemsIndexed(
                        items = searchResults,
                        key = { idx, media -> "sr_${media.id}_$idx" }
                    ) { _, media ->
                        PosterCard(
                            title = media.displayTitle,
                            imageUrl = media.posterUrlCompact.ifEmpty { media.posterUrl },
                            rating = media.vote_average?.takeIf { it > 0 }
                                ?.let { String.format(Locale.US, "%.1f", it) },
                            onClick = { openMedia(media) }
                        )
                    }
                }

                item(
                    key = "channels_header",
                    span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }
                ) {
                    Spacer(Modifier.height(8.dp))
                    SectionHeader(title = "Channels")
                }

                if (channelResults.isNotEmpty()) {
                    gridItemsIndexed(
                        items = channelResults,
                        key = { idx, ch -> "ch_${idx}_${ch.name}_${ch.url}" }
                    ) { _, channel ->
                        ChannelCard(
                            name = channel.name,
                            logoUrl = channel.logo,
                            isLive = true,
                            onClick = { openChannel(channel, channelResults) }
                        )
                    }
                } else {
                    item(
                        key = "channels_empty",
                        span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }
                    ) {
                        EmptyState(
                            title = if (searchLoadProgress != null) "Loading channels…" else "No channels for \"$query\"",
                            message = if (searchLoadProgress != null) "Searching available categories." else "Try another channel name.",
                            icon = Icons.Filled.Tv
                        )
                    }
                }
            }

        }
    }
}

@Composable
private fun SearchBlankRails(
    topSearches: List<TmdbMedia>,
    trending: List<TmdbMedia>,
    channels: List<Channel>,
    isTv: Boolean,
    onMedia: (TmdbMedia) -> Unit,
    onChannel: (Channel) -> Unit
) {
    val d = AppTheme.dimens
    Column {
        if (topSearches.isNotEmpty()) {
            SectionHeader(title = "Top Searches")
            if (isTv) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .focusGroup()
                        .padding(horizontal = d.screenPaddingH, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    topSearches.forEach { media ->
                        BackdropCard(
                            title = media.displayTitle,
                            imageUrl = media.backdropUrlCompact.ifEmpty { media.backdropUrl.ifEmpty { media.posterUrl } },
                            modifier = Modifier.width(300.dp),
                            onClick = { onMedia(media) }
                        )
                    }
                }
            } else {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(items = topSearches, key = { "ts_${it.id}" }) { media ->
                        BackdropCard(
                            title = media.displayTitle,
                            imageUrl = media.backdropUrlCompact.ifEmpty { media.backdropUrl.ifEmpty { media.posterUrl } },
                            modifier = Modifier.width(220.dp),
                            onClick = { onMedia(media) }
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        if (trending.isNotEmpty()) {
            SectionHeader(title = "Trending Now")
            if (isTv) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .focusGroup()
                        .padding(horizontal = d.screenPaddingH, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    trending.forEach { media ->
                        PosterCard(
                            title = media.displayTitle,
                            imageUrl = media.posterUrlCompact.ifEmpty { media.posterUrl },
                            modifier = Modifier.width(150.dp),
                            onClick = { onMedia(media) }
                        )
                    }
                }
            } else {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(
                        items = trending,
                        key = { _, media -> "tn_${media.id}" }
                    ) { _, media ->
                        PosterCard(
                            title = media.displayTitle,
                            imageUrl = media.posterUrlCompact.ifEmpty { media.posterUrl },
                            modifier = Modifier.width(114.dp),
                            onClick = { onMedia(media) }
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        if (channels.isNotEmpty()) {
            SectionHeader(title = "Live Channels")
            if (isTv) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .focusGroup()
                        .padding(horizontal = d.screenPaddingH, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    channels.forEach { channel ->
                        CircularLogoTile(
                            name = channel.name,
                            logoUrl = channel.logo,
                            modifier = Modifier.width(104.dp),
                            onClick = { onChannel(channel) }
                        )
                    }
                }
            } else {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(items = channels, key = { "lc_${it.name}|${it.url}" }) { channel ->
                        CircularLogoTile(
                            name = channel.name,
                            logoUrl = channel.logo,
                            modifier = Modifier.width(84.dp),
                            onClick = { onChannel(channel) }
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        if (topSearches.isEmpty() && trending.isEmpty() && channels.isEmpty()) {
            EmptyState(
                title = "Search Movies, Shows & Channels",
                message = "Type a title or channel name to explore.",
                icon = Icons.Filled.Search
            )
        }
    }
}
