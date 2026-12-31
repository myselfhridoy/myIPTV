package com.streambd.iptv.ui.screens.vod

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.streambd.iptv.data.catalog.ProviderCatalogManager.ProviderDef
import com.streambd.iptv.data.models.TmdbMedia
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.components.M3TonalIconButton
import com.streambd.iptv.ui.components.awaitFocus
import com.streambd.iptv.ui.components.AppTopBar
import com.streambd.iptv.ui.components.CategoryChip
import com.streambd.iptv.ui.components.EmptyState
import com.streambd.iptv.ui.components.ErrorState
import com.streambd.iptv.ui.components.InlineRetryNotice
import com.streambd.iptv.ui.components.ImageSizeHint
import com.streambd.iptv.ui.components.BackdropCard
import com.streambd.iptv.ui.components.PosterCard
import com.streambd.iptv.ui.components.ScreenHeader
import com.streambd.iptv.ui.components.Top10PosterCard
import com.streambd.iptv.ui.components.PosterCardSkeleton
import com.streambd.iptv.ui.components.RemoteImage
import com.streambd.iptv.ui.components.SectionHeader
import com.streambd.iptv.ui.components.ShimmerBox
import com.streambd.iptv.ui.navigation.Routes
import com.streambd.iptv.ui.screens.providers.ProviderHubSection
import com.streambd.iptv.ui.theme.AppTheme
import com.streambd.iptv.ui.theme.PlayzAppGlassBrush
import com.streambd.iptv.ui.theme.PlayzPrimary
import com.streambd.iptv.ui.viewmodels.TmdbViewModel
import com.streambd.iptv.utils.MyListStore
import kotlinx.coroutines.delay
import java.util.Locale

private data class MediaRow(
    val key: String,
    val title: String,
    val group: String,
    val list: List<TmdbMedia>
)

private fun TmdbMedia.ratingText(): String? =
    vote_average?.takeIf { it > 0 }?.let { String.format(Locale.US, "%.1f", it) }

/**
 * Movies screen, restructured (not just recoloured):
 *  • Mobile: two-line header (Movies + subtitle + search), filter chip
 *    row, inset 16:9 backdrop hero card with Play / My List and dots
 *    inside, OTT Platform rings, numbered Top 10 rail, poster rails.
 *  • TV: OTT Platform circles lead, then 16:9 backdrop rails with the
 *    title below, genre portrait cards, poster rails — all focusable.
 * Search lives on the unified Search route, not embedded here.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VodScreen(
    viewModel: TmdbViewModel,
    navController: NavController,
    onMenuClick: (() -> Unit)? = null
) {
    val trendingMovies by viewModel.trendingMovies.collectAsStateWithLifecycle()
    val trendingTv by viewModel.trendingTv.collectAsStateWithLifecycle()

    val hindiMovies by viewModel.hindiMovies.collectAsStateWithLifecycle()
    val hindiTv by viewModel.hindiTv.collectAsStateWithLifecycle()
    val southMovies by viewModel.southMovies.collectAsStateWithLifecycle()
    val southTv by viewModel.southTv.collectAsStateWithLifecycle()
    val banglaMovies by viewModel.banglaMovies.collectAsStateWithLifecycle()
    val banglaTv by viewModel.banglaTv.collectAsStateWithLifecycle()

    val isHomeLoading by viewModel.isHomeLoading.collectAsStateWithLifecycle()
    val homeLoadError by viewModel.homeLoadError.collectAsStateWithLifecycle()

    var selectedFilter by rememberSaveable { mutableStateOf("All") }
    var viewAllRowKey by rememberSaveable { mutableStateOf<String?>(null) }

    val firstCardRequester = remember { FocusRequester() }
    val device = LocalDeviceProfile.current
    val isTV = device.isTv
    val lowEnd = device.isLowEndDevice
    val isMobilePortrait = !isTV && !device.isLandscape
    val d = AppTheme.dimens

    val cardWidth = when {
        isMobilePortrait -> 114.dp
        isTV && device.screenHeightDp < 600 -> 142.dp
        else -> 158.dp
    }
    val tvRowCap = if (isTV && lowEnd) 12 else Int.MAX_VALUE

    val allMediaRows = remember(
        trendingMovies, trendingTv,
        hindiMovies, hindiTv,
        southMovies, southTv,
        banglaMovies, banglaTv,
        tvRowCap
    ) {
        buildList {
            add(MediaRow("trending_movies", "Trending Movies", "Trending", trendingMovies.take(tvRowCap)))
            add(MediaRow("trending_tv", "Popular TV Shows", "Trending", trendingTv.take(tvRowCap)))
            add(MediaRow("hindi_movies", "Bollywood Hits", "Bollywood", hindiMovies.take(tvRowCap)))
            add(MediaRow("hindi_tv", "Hindi TV Shows", "Bollywood", hindiTv.take(tvRowCap)))
            add(MediaRow("south_movies", "South Indian Blockbusters", "South", southMovies.take(tvRowCap)))
            add(MediaRow("south_tv", "South Indian TV Shows", "South", southTv.take(tvRowCap)))
            add(MediaRow("bangla_movies", "Bengali Movies", "Bengali", banglaMovies.take(tvRowCap)))
            add(MediaRow("bangla_tv", "Bengali TV Shows", "Bengali", banglaTv.take(tvRowCap)))
        }.filter { it.list.isNotEmpty() }
    }

    val filterGroups = remember(allMediaRows) {
        val groups = allMediaRows.map { it.group }.distinct()
        if (groups.size > 1) listOf("All") + groups else emptyList()
    }

    // A refresh can remove the selected group. Do not leave the user on a
    // hidden, empty filter after the last chip for that group disappears.
    LaunchedEffect(filterGroups, selectedFilter) {
        if (selectedFilter != "All" && selectedFilter !in filterGroups) selectedFilter = "All"
    }

    val visibleRows = remember(allMediaRows, selectedFilter) {
        if (selectedFilter == "All") allMediaRows
        else allMediaRows.filter { it.group == selectedFilter }
    }

    val heroItems = remember(allMediaRows) {
        allMediaRows.firstOrNull()?.list
            ?.filter { !it.poster_path.isNullOrBlank() || !it.backdrop_path.isNullOrBlank() }
            ?.take(10)
            ?: emptyList()
    }

    val activeViewAllRow = remember(allMediaRows, viewAllRowKey) {
        viewAllRowKey?.let { key -> allMediaRows.firstOrNull { it.key == key } }
    }

    val showInitialSkeleton = isHomeLoading && allMediaRows.isEmpty()

    val handleItemClick: (TmdbMedia) -> Unit = { media ->
        viewModel.selectMedia(media)
        navController.navigate(Routes.TMDB_DETAILS) { launchSingleTop = true }
    }

    val openSearch: () -> Unit = {
        navController.navigate(Routes.SEARCH) { launchSingleTop = true }
    }

    val openProvider: (ProviderDef) -> Unit = { provider ->
        viewModel.selectProvider(provider)
        navController.navigate(Routes.PROVIDER_CATALOG) { launchSingleTop = true }
    }

    BackHandler(enabled = viewAllRowKey != null) {
        viewAllRowKey = null
    }

    LaunchedEffect(allMediaRows.isNotEmpty(), isTV) {
        if (isTV && allMediaRows.isNotEmpty()) {
            // pull-to-refresh / filter changes rebuild the rows, so a fixed
            // delay(250) + one-shot request regularly missed the target and the
            // VOD home came back with no focus ring.
            firstCardRequester.awaitFocus()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PlayzAppGlassBrush)
    ) {
        when {
            activeViewAllRow != null -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    AppTopBar(
                        title = activeViewAllRow.title,
                        onBack = { viewAllRowKey = null }
                    ) {
                        M3TonalIconButton(
                            icon = Icons.Filled.Search,
                            contentDescription = "Search",
                            onClick = openSearch,
                            size = 38.dp,
                            iconSize = 21.dp,
                            containerColor = Color.Transparent,
                            contentColor = Color.White
                        )
                    }

                    val columns = if (isMobilePortrait) GridCells.Fixed(3)
                    else GridCells.Adaptive(minSize = d.posterCardWidth)

                    LazyVerticalGrid(
                        columns = columns,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 12.dp,
                            end = 12.dp,
                            top = 12.dp,
                            bottom = d.bottomBarClearance
                        ),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        gridItemsIndexed(
                            items = activeViewAllRow.list,
                            key = { idx, media -> "va_${media.id}_$idx" }
                        ) { _, media ->
                            PosterCard(
                                title = media.displayTitle,
                                imageUrl = media.posterUrlCompact.ifEmpty { media.posterUrl },
                                rating = media.ratingText(),
                                onClick = { handleItemClick(media) }
                            )
                        }
                    }
                }
            }

            showInitialSkeleton -> VodSkeleton(
                isTv = isTV,
                isMobilePortrait = isMobilePortrait,
                cardWidth = cardWidth,
                onSearch = openSearch,
                onProviderClick = openProvider
            )

            !isTV -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    ScreenHeader(
                        title = "Movies",
                        subtitle = "Top 10 in Bangladesh Today",
                        onSearch = openSearch
                    )
                    if (isHomeLoading && allMediaRows.isNotEmpty()) {
                        LinearProgressIndicator(color = PlayzPrimary, modifier = Modifier.fillMaxWidth().height(3.dp))
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 2.dp, bottom = d.bottomBarClearance)
                    ) {
                        if (homeLoadError && allMediaRows.isNotEmpty()) {
                            item(key = "home_partial_error") {
                                InlineRetryNotice("Some rows could not be loaded.", onRetry = { viewModel.refreshHome() })
                            }
                        }
                        if (!isHomeLoading && allMediaRows.isEmpty()) {
                            item(key = "home_empty") {
                                VodHomeUnavailable(hasError = homeLoadError, onRetry = { viewModel.refreshHome() })
                            }
                        }
                        if (filterGroups.isNotEmpty()) {
                            item(key = "filter_chips") {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(filterGroups, key = { it }) { group ->
                                        CategoryChip(
                                            label = group,
                                            selected = selectedFilter == group,
                                            onClick = { selectedFilter = group }
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                            }
                        }
                        if (heroItems.isNotEmpty()) {
                            item(key = "vod_hero") {
                                PlayzVodHeroSlider(
                                    items = heroItems,
                                    onItemClick = handleItemClick
                                )
                                Spacer(Modifier.height(18.dp))
                            }
                        }

                        // OTT Platform rings, below the hero card
                        item(key = "provider_hub") {
                            ProviderHubSection(onProviderClick = openProvider)
                            Spacer(Modifier.height(14.dp))
                        }

                        if (heroItems.isNotEmpty() && selectedFilter == "All") {
                            item(key = "top10") {
                                Column {
                                    SectionHeader(
                                        title = "Top 10 in Bangladesh Today",
                                        actionLabel = "See All",
                                        onAction = { viewAllRowKey = allMediaRows.firstOrNull()?.key }
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        itemsIndexed(
                                            items = heroItems.take(10),
                                            key = { _, media -> "top10_${media.id}" }
                                        ) { index, media ->
                                            Top10PosterCard(
                                                rank = index + 1,
                                                title = media.displayTitle,
                                                imageUrl = media.posterUrlCompact.ifEmpty { media.posterUrl },
                                                onClick = { handleItemClick(media) }
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(16.dp))
                            }
                        }

                        items(items = visibleRows, key = { it.key }) { row ->
                            LazyMediaSection(
                                title = row.title,
                                mediaList = row.list,
                                isMobilePortrait = isMobilePortrait,
                                cardWidth = cardWidth,
                                onViewAll = { viewAllRowKey = row.key },
                                onClick = handleItemClick
                            )
                            Spacer(Modifier.height(16.dp))
                        }
                    }
                }
            }

            else -> {
                // Android TV: OTT circles lead, backdrop rails, genre cards.
                // Non-lazy rows with caps, as before, for low-end boxes.
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 36.dp)
                ) {
                    ScreenHeader(
                        title = "Movies",
                        subtitle = "Top 10 in Bangladesh Today",
                        onSearch = openSearch
                    )
                    if (isHomeLoading && allMediaRows.isNotEmpty()) {
                        LinearProgressIndicator(color = PlayzPrimary, modifier = Modifier.fillMaxWidth().height(3.dp))
                    }
                    if (homeLoadError && allMediaRows.isNotEmpty()) {
                        InlineRetryNotice("Some rows could not be loaded.", onRetry = { viewModel.refreshHome() })
                    }
                    if (!isHomeLoading && allMediaRows.isEmpty()) {
                        VodHomeUnavailable(hasError = homeLoadError, onRetry = { viewModel.refreshHome() })
                    }

                    // OTT Platform circles first on TV (Google TV layout)
                    ProviderHubSection(
                        onProviderClick = openProvider,
                        modifier = Modifier.padding(horizontal = d.screenPaddingH - 16.dp, vertical = 4.dp)
                    )
                    Spacer(Modifier.height(14.dp))

                    if (filterGroups.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .focusGroup()
                                .padding(horizontal = d.screenPaddingH, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            filterGroups.forEach { group ->
                                CategoryChip(
                                    label = group,
                                    selected = selectedFilter == group,
                                    onClick = { selectedFilter = group }
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }

                    visibleRows.forEachIndexed { index, row ->
                        if (index % 2 == 0) {
                            TvBackdropSection(
                                title = row.title,
                                mediaList = row.list.take(12),
                                firstCardRequester = if (index == 0) firstCardRequester else null,
                                onClick = handleItemClick
                            )
                        } else {
                            TvMediaSection(
                                title = row.title,
                                mediaList = row.list,
                                firstCardRequester = null,
                                cardWidth = cardWidth,
                                onClick = handleItemClick
                            )
                        }
                        Spacer(Modifier.height(20.dp))

                        // Genre portrait cards after the first backdrop rail
                        if (index == 0 && filterGroups.size > 1) {
                            TvGenreSection(
                                rows = allMediaRows,
                                onSelectGroup = { selectedFilter = it }
                            )
                            Spacer(Modifier.height(20.dp))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlayzVodHeroSlider(
    items: List<TmdbMedia>,
    onItemClick: (TmdbMedia) -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { items.size })
    val context = LocalContext.current
    val myList by MyListStore.items.collectAsStateWithLifecycle()
    LaunchedEffect(context) { MyListStore.ensureLoaded(context) }

    // Auto-slide every 4s, pausing while the user is swiping.
    LaunchedEffect(items.size, pagerState.isScrollInProgress) {
        if (items.size <= 1 || pagerState.isScrollInProgress) return@LaunchedEffect
        while (true) {
            delay(4000)
            if (pagerState.isScrollInProgress) break
            pagerState.animateScrollToPage((pagerState.currentPage + 1) % items.size)
        }
    }

    // Inset 16:9 backdrop card: title/meta bottom-left, Play + My List
    // pills, page dots inside the card bottom-right.
    HorizontalPager(
        state = pagerState,
        contentPadding = PaddingValues(horizontal = 16.dp),
        pageSpacing = 12.dp,
        modifier = Modifier.fillMaxWidth()
    ) { page ->
        val media = items[page]
        val inList = myList.any { it.id == media.id && it.isMovie == media.isMovie }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(4.dp))
                .clickable { onItemClick(media) }
        ) {
            RemoteImage(
                url = media.backdropUrl.ifEmpty { media.posterUrl },
                label = media.displayTitle,
                contentScale = ContentScale.Crop,
                describe = false,
                sizeHint = ImageSizeHint.Backdrop,
                allowRgb565 = true,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(150.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0xE6000000))
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
            ) {
                Text(
                    text = media.displayTitle,
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = listOfNotNull(
                    "#${page + 1} in Bangladesh Today",
                    media.ratingText()?.let { "★ $it" },
                    media.displayDate.take(4).takeIf { it.length == 4 }
                ).joinToString("  •  ")
                Spacer(Modifier.height(3.dp))
                Text(
                    text = meta,
                    color = Color(0xFFD8D8DE),
                    fontSize = 12.sp,
                    maxLines = 1
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .height(38.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xFFE50914))
                            .clickable { onItemClick(media) }
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Play",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(
                        modifier = Modifier
                            .height(38.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xCC1A1A1A))
                            .clickable { MyListStore.toggle(context, media) }
                            .padding(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (inList) Icons.Filled.Check else Icons.Filled.Add,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "My List",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    if (items.size > 1) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            repeat(items.size) { index ->
                                val selected = index == pagerState.currentPage
                                Box(
                                    modifier = Modifier
                                        .height(5.dp)
                                        .width(if (selected) 16.dp else 5.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(
                                            if (selected) Color(0xFFE50914)
                                            else Color(0x66FFFFFF)
                                        )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** TV rail of 16:9 backdrop cards, title below the artwork. */
@Composable
private fun TvBackdropSection(
    title: String,
    mediaList: List<TmdbMedia>,
    firstCardRequester: FocusRequester?,
    onClick: (TmdbMedia) -> Unit
) {
    val d = AppTheme.dimens
    Column {
        SectionHeader(title = title)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .focusGroup()
                .padding(horizontal = d.screenPaddingH, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            mediaList.forEachIndexed { idx, media ->
                BackdropCard(
                    title = media.displayTitle,
                    imageUrl = media.backdropUrlCompact.ifEmpty { media.backdropUrl.ifEmpty { media.posterUrl } },
                    subtitle = listOfNotNull(
                        media.displayDate.take(4).takeIf { it.length == 4 },
                        media.ratingText()?.let { "★ $it" }
                    ).joinToString("  •  ").ifBlank { null },
                    focusRequester = if (idx == 0) firstCardRequester else null,
                    modifier = Modifier.width(300.dp),
                    onClick = { onClick(media) }
                )
            }
        }
    }
}

/** TV "Browse by genre": portrait cards, one per real row group. */
@Composable
private fun TvGenreSection(
    rows: List<MediaRow>,
    onSelectGroup: (String) -> Unit
) {
    val d = AppTheme.dimens
    val groups = rows.groupBy { it.group }
    if (groups.size <= 1) return
    Column {
        SectionHeader(title = "Browse by genre")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .focusGroup()
                .padding(horizontal = d.screenPaddingH, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            groups.forEach { (group, groupRows) ->
                val representative = groupRows.firstOrNull()?.list?.firstOrNull()
                PosterCard(
                    title = group,
                    imageUrl = representative?.posterUrlCompact?.ifEmpty { representative.posterUrl },
                    modifier = Modifier.width(150.dp),
                    onClick = { onSelectGroup(group) }
                )
            }
        }
    }
}

@Composable
private fun LazyMediaSection(
    title: String,
    mediaList: List<TmdbMedia>,
    isMobilePortrait: Boolean,
    cardWidth: Dp,
    onViewAll: () -> Unit,
    onClick: (TmdbMedia) -> Unit
) {
    val d = AppTheme.dimens
    val spacing = if (isMobilePortrait) 8.dp else 12.dp

    Column {
        SectionHeader(
            title = title,
            actionLabel = "View All",
            onAction = onViewAll
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = d.screenPaddingH, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(spacing)
        ) {
            itemsIndexed(
                items = mediaList,
                key = { index, media -> "${media.id}_$index" }
            ) { _, media ->
                PosterCard(
                    title = media.displayTitle,
                    imageUrl = media.posterUrlCompact.ifEmpty { media.posterUrl },
                    rating = media.ratingText(),
                    modifier = Modifier.width(cardWidth),
                    onClick = { onClick(media) }
                )
            }
        }
    }
}

@Composable
private fun TvMediaSection(
    title: String,
    mediaList: List<TmdbMedia>,
    firstCardRequester: FocusRequester?,
    cardWidth: Dp,
    onClick: (TmdbMedia) -> Unit
) {
    val d = AppTheme.dimens
    Column {
        SectionHeader(title = title)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .focusGroup()
                .padding(horizontal = d.screenPaddingH, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            mediaList.forEachIndexed { idx, media ->
                PosterCard(
                    title = media.displayTitle,
                    imageUrl = media.posterUrlCompact.ifEmpty { media.posterUrl },
                    rating = media.ratingText(),
                    focusRequester = if (idx == 0) firstCardRequester else null,
                    modifier = Modifier.width(cardWidth),
                    onClick = { onClick(media) }
                )
            }
        }
    }
}

@Composable
private fun VodHomeUnavailable(hasError: Boolean, onRetry: () -> Unit) {
    val modifier = Modifier.fillMaxWidth().heightIn(min = 320.dp)
    if (hasError) {
        ErrorState(
            title = "Movies & shows unavailable",
            message = "Could not load titles. Check your connection and try again.",
            onRetry = onRetry,
            modifier = modifier
        )
    } else {
        EmptyState(
            title = "No titles available",
            message = "There are no movies or shows to display right now.",
            actionLabel = "Refresh",
            onAction = onRetry,
            modifier = modifier
        )
    }
}

@Composable
private fun VodSkeleton(
    isTv: Boolean,
    isMobilePortrait: Boolean,
    cardWidth: Dp,
    onSearch: () -> Unit,
    onProviderClick: (ProviderDef) -> Unit
) {
    val d = AppTheme.dimens
    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "Movies",
            subtitle = "Top 10 in Bangladesh Today",
            onSearch = onSearch
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = if (isTv) 0.dp else 10.dp, bottom = d.bottomBarClearance)
        ) {
            if (!isTv) {
                // In the loaded mobile layout, filters precede the hero.
                item(key = "loading_filters") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        userScrollEnabled = false
                    ) {
                        items(4) {
                            ShimmerBox(Modifier.width(74.dp).height(32.dp), RoundedCornerShape(18.dp))
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
            item(key = "loading_hero") {
                if (isTv) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = d.screenPaddingH, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        userScrollEnabled = false
                    ) {
                        items(3) { ShimmerBox(Modifier.width(300.dp).height(169.dp), RoundedCornerShape(4.dp)) }
                    }
                } else {
                    ShimmerBox(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                            .aspectRatio(16f / 9f),
                        shape = RoundedCornerShape(4.dp)
                    )
                }
                Spacer(Modifier.height(16.dp))
            }
            // The provider hub does not depend on TMDB; it remains usable.
            item(key = "loading_provider_hub") {
                ProviderHubSection(
                    onProviderClick = onProviderClick,
                    modifier = if (isTv) Modifier.padding(horizontal = d.screenPaddingH, vertical = 4.dp) else Modifier
                )
                Spacer(Modifier.height(12.dp))
            }
            item(key = "loading_posters") {
                ShimmerBox(
                    modifier = Modifier.padding(horizontal = d.screenPaddingH).width(180.dp).height(18.dp),
                    shape = RoundedCornerShape(6.dp)
                )
                Spacer(Modifier.height(12.dp))
                // LazyRow measures each poster at its intended size and clips
                // the next one naturally instead of squeezing fixed children.
                LazyRow(
                    contentPadding = PaddingValues(horizontal = d.screenPaddingH, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (isMobilePortrait) 8.dp else 12.dp),
                    userScrollEnabled = false
                ) {
                    items(6) { PosterCardSkeleton(modifier = Modifier.width(cardWidth)) }
                }
            }
        }
    }
}
