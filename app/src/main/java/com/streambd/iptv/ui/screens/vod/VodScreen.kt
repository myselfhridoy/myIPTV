package com.streambd.iptv.ui.screens.vod

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.NavController
import com.streambd.iptv.data.catalog.ProviderCatalogManager.ProviderDef
import com.streambd.iptv.data.models.TmdbMedia
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.components.M3TonalIconButton
import com.streambd.iptv.ui.components.awaitFocus
import com.streambd.iptv.ui.components.AppSearchField
import com.streambd.iptv.ui.components.AppTopBar
import com.streambd.iptv.ui.components.CategoryChip
import com.streambd.iptv.ui.components.EmptyState
import com.streambd.iptv.ui.components.ErrorState
import com.streambd.iptv.ui.components.InlineRetryNotice
import com.streambd.iptv.ui.components.FocusSurface
import com.streambd.iptv.ui.components.ImageSizeHint
import com.streambd.iptv.ui.components.PosterCard
import com.streambd.iptv.ui.components.PosterCardSkeleton
import com.streambd.iptv.ui.components.RemoteImage
import com.streambd.iptv.ui.components.SectionHeader
import com.streambd.iptv.ui.components.ShimmerBox
import com.streambd.iptv.ui.navigation.Routes
import com.streambd.iptv.ui.screens.providers.ProviderHubSection
import com.streambd.iptv.ui.theme.AppTheme
import com.streambd.iptv.ui.theme.PlayzAppGlassBrush
import com.streambd.iptv.ui.theme.PlayzCardBg
import com.streambd.iptv.ui.theme.PlayzCardStroke
import com.streambd.iptv.ui.theme.PlayzPrimary
import com.streambd.iptv.ui.theme.PlayzTabActiveGlow
import com.streambd.iptv.ui.theme.PlayzTextPrimary
import com.streambd.iptv.ui.theme.PlayzTextSecondary
import com.streambd.iptv.ui.theme.PlayzToolbar
import com.streambd.iptv.ui.viewmodels.TmdbViewModel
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
 * PlayZ TV Midnight Navy Cinema / VOD Screen:
 *  • Flat `#1E2638` PlayZ Toolbar + Midnight Glass gradient canvas (`PlayzAppGlassBrush`)
 *  • Featured Backdrop Carousel Card with `#3A5BFE` indicator pills & Royal Blue Play CTA
 *  • PlayZ Outlined Genre Pills (`CustomChipStyle`) + Bordered Poster Shelves (`#3A5BFE` View All)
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

    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val isHomeLoading by viewModel.isHomeLoading.collectAsStateWithLifecycle()
    val homeLoadError by viewModel.homeLoadError.collectAsStateWithLifecycle()
    val isSearchLoading by viewModel.isSearchLoading.collectAsStateWithLifecycle()
    val searchError by viewModel.searchError.collectAsStateWithLifecycle()

    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilter by rememberSaveable { mutableStateOf("All") }
    var viewAllRowKey by rememberSaveable { mutableStateOf<String?>(null) }

    val firstCardRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val context = LocalContext.current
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

    val openProvider: (ProviderDef) -> Unit = { provider ->
        viewModel.selectProvider(provider)
        navController.navigate(Routes.PROVIDER_CATALOG) { launchSingleTop = true }
    }

    val clearSearch: () -> Unit = {
        searchQuery = ""
        searchOpen = false
        viewModel.search("", context)
    }

    var clearSearchAfterNav by remember { mutableStateOf(false) }
    val currentClearSearch by rememberUpdatedState(clearSearch)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && clearSearchAfterNav) {
                clearSearchAfterNav = false
                currentClearSearch()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler(enabled = searchOpen || viewAllRowKey != null) {
        when {
            searchOpen -> {
                clearSearch()
                focusManager.clearFocus()
            }
            viewAllRowKey != null -> viewAllRowKey = null
        }
    }

    LaunchedEffect(!searchOpen, allMediaRows.isNotEmpty(), isTV) {
        if (isTV && !searchOpen && allMediaRows.isNotEmpty()) {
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
            searchOpen -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(PlayzToolbar)
                            .statusBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FocusSurface(
                            onClick = { clearSearch() },
                            modifier = Modifier.size(38.dp),
                            shape = CircleShape,
                            containerColor = Color.Transparent,
                            focusedContainerColor = PlayzPrimary,
                            ringColor = Color.White,
                            showRing = false,
                            focusScale = 1f
                        ) { _ ->
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Close search",
                                tint = Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            AppSearchField(
                                query = searchQuery,
                                onQueryChange = { q ->
                                    searchQuery = q
                                    viewModel.search(q, context)
                                },
                                placeholder = "Search movies & TV shows…",
                                autoFocus = true
                            )
                        }
                    }

                    if (searchQuery.isBlank()) {
                        EmptyState(
                            title = "Search Movies & Shows",
                            message = "Type a movie, series, or actor name to explore.",
                            icon = Icons.Filled.Search
                        )
                    } else {
                        SearchResultsGrid(
                            query = searchQuery,
                            results = searchResults,
                            isLoading = isSearchLoading,
                            hasError = searchError,
                            onRetry = { viewModel.search(searchQuery, context) },
                            isMobilePortrait = isMobilePortrait,
                            onClickItem = { media ->
                                clearSearchAfterNav = true
                                handleItemClick(media)
                            }
                        )
                    }
                }
            }

            activeViewAllRow != null -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    AppTopBar(
                        title = activeViewAllRow.title,
                        onBack = { viewAllRowKey = null }
                    ) {
                        M3TonalIconButton(
                            icon = Icons.Filled.Search,
                            contentDescription = "Search",
                            onClick = { searchOpen = true },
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
                onMenuClick = onMenuClick,
                onSearch = { searchOpen = true },
                onProviderClick = openProvider
            )

            !isTV -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    VodHomeToolbar(isTv = false, onMenuClick = onMenuClick, onSearch = { searchOpen = true })
                    if (isHomeLoading && allMediaRows.isNotEmpty()) {
                        LinearProgressIndicator(color = PlayzPrimary, modifier = Modifier.fillMaxWidth().height(3.dp))
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 10.dp, bottom = d.bottomBarClearance)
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
                            item(key = "playz_vod_filters") {
                                // Maroon wash continues behind the chips so it
                                // flows into the hero slider below.
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.background(
                                        Brush.verticalGradient(
                                            listOf(Color(0xFF3D0A14), Color(0xFF57101E))
                                        )
                                    )
                                ) {
                                    items(filterGroups, key = { it }) { group ->
                                        CategoryChip(
                                            label = group,
                                            selected = selectedFilter == group,
                                            onClick = { selectedFilter = group }
                                        )
                                    }
                                }
                            }
                        }

                        if (heroItems.isNotEmpty() && selectedFilter == "All") {
                            item(key = "playz_vod_hero") {
                                PlayzVodHeroSlider(
                                    items = heroItems,
                                    isMobilePortrait = isMobilePortrait,
                                    onItemClick = handleItemClick
                                )
                                Spacer(Modifier.height(16.dp))
                            }
                        }

                        // Provider hub — circular brand tiles, below the hero slider
                        item(key = "provider_hub") {
                            ProviderHubSection(onProviderClick = openProvider)
                            Spacer(Modifier.height(8.dp))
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
                // Android TV non-lazy crash-proof rows
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 36.dp)
                ) {
                    VodHomeToolbar(isTv = true, onMenuClick = onMenuClick, onSearch = { searchOpen = true })
                    if (isHomeLoading && allMediaRows.isNotEmpty()) {
                        LinearProgressIndicator(color = PlayzPrimary, modifier = Modifier.fillMaxWidth().height(3.dp))
                    }
                    if (homeLoadError && allMediaRows.isNotEmpty()) {
                        InlineRetryNotice("Some rows could not be loaded.", onRetry = { viewModel.refreshHome() })
                    }
                    if (!isHomeLoading && allMediaRows.isEmpty()) {
                        VodHomeUnavailable(hasError = homeLoadError, onRetry = { viewModel.refreshHome() })
                    }

                    if (heroItems.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .focusGroup()
                                .padding(horizontal = d.screenPaddingH, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            heroItems.take(4).forEachIndexed { idx, media ->
                                TvHeroCard(
                                    media = media,
                                    width = 400.dp,
                                    height = 224.dp,
                                    focusRequester = if (idx == 0) firstCardRequester else null,
                                    onClick = { handleItemClick(media) }
                                )
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                    }

                    // Provider hub — circular brand tiles, below the hero slider
                    ProviderHubSection(
                        onProviderClick = openProvider,
                        modifier = Modifier.padding(horizontal = d.screenPaddingH, vertical = 4.dp)
                    )
                    Spacer(Modifier.height(12.dp))

                    visibleRows.forEachIndexed { index, row ->
                        TvMediaSection(
                            title = row.title,
                            mediaList = row.list,
                            firstCardRequester = if (index == 0 && heroItems.isEmpty()) firstCardRequester else null,
                            cardWidth = cardWidth,
                            onClick = handleItemClick
                        )
                        Spacer(Modifier.height(20.dp))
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
    isMobilePortrait: Boolean,
    onItemClick: (TmdbMedia) -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { items.size })

    LaunchedEffect(items.size) {
        if (items.size <= 1) return@LaunchedEffect
        while (true) {
            delay(4000)
            val next = (pagerState.currentPage + 1) % items.size
            pagerState.animateScrollToPage(next)
        }
    }

    // Figma reference hero: maroon wash behind a big portrait poster card,
    // genre dot-line, then equal Play / My List buttons.
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF57101E), Color(0xFF2A0810), Color.Transparent)
                )
            )
            .padding(top = 8.dp, bottom = 4.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            HorizontalPager(
                state = pagerState,
                contentPadding = PaddingValues(horizontal = 30.dp),
                pageSpacing = 14.dp,
                modifier = Modifier.fillMaxWidth()
            ) { page ->
                val media = items[page]
                val imageUrl = media.posterUrl.ifEmpty { media.backdropUrl }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.80f)
                        .clip(RoundedCornerShape(18.dp))
                        .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(18.dp))
                        .clickable { onItemClick(media) }
                ) {
                    RemoteImage(
                        url = imageUrl,
                        label = media.displayTitle,
                        contentScale = ContentScale.Crop,
                        describe = false,
                        sizeHint = ImageSizeHint.Poster,
                        allowRgb565 = true,
                        modifier = Modifier.fillMaxSize()
                    )
                    // Top 10 rank pill
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFFE50914))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "#${page + 1} in Bangladesh Today",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(150.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color(0xF2000000))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = media.displayTitle,
                            color = Color.White,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                        val meta = listOfNotNull(
                            if (media.isMovie) "Movie" else "Series",
                            media.displayDate.take(4).takeIf { it.length == 4 },
                            media.ratingText()?.let { "★ $it" }
                        ).joinToString("  •  ")
                        if (meta.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = meta,
                                color = Color(0xFFD8D8DE),
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.White)
                                    .clickable { onItemClick(media) },
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.Black,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Play",
                                    color = Color.Black,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            var inList by remember(media.id) { mutableStateOf(false) }
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFF2B2B2B))
                                    .clickable { inList = !inList },
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (inList) Icons.Filled.Check else Icons.Filled.Add,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "My List",
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            if (items.size > 1) {
                Spacer(Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(items.size) { index ->
                        val selected = index == pagerState.currentPage
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .width(if (selected) 20.dp else 6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(
                                    if (selected) Color(0xFFE50914)
                                    else Color(0x55FFFFFF)
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TvHeroCard(
    media: TmdbMedia,
    width: Dp,
    height: Dp,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null
) {
    val shape = RoundedCornerShape(12.dp)
    val scrim = remember {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0f to Color.Transparent,
                0.45f to Color(0x400A0A0E),
                1f to Color(0xEE0A0A0E)
            )
        )
    }

    FocusSurface(
        onClick = onClick,
        modifier = Modifier
            .width(width)
            .height(height),
        shape = shape,
        containerColor = PlayzCardBg,
        focusedContainerColor = PlayzTabActiveGlow,
        restingBorderColor = PlayzCardStroke,
        ringColor = PlayzPrimary,
        focusRequester = focusRequester
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            RemoteImage(
                url = media.backdropUrlCompact.ifEmpty { media.backdropUrl.ifEmpty { media.posterUrl } },
                label = media.displayTitle,
                contentScale = ContentScale.Crop,
                describe = false,
                sizeHint = ImageSizeHint.Backdrop,
                allowRgb565 = true,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind { drawRect(scrim) }
            )
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = media.displayTitle,
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(PlayzPrimary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "Open",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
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
private fun SearchResultsGrid(
    query: String,
    results: List<TmdbMedia>,
    isLoading: Boolean,
    hasError: Boolean,
    onRetry: () -> Unit,
    isMobilePortrait: Boolean,
    onClickItem: (TmdbMedia) -> Unit
) {
    val d = AppTheme.dimens
    val columns = if (isMobilePortrait) GridCells.Fixed(3)
    else GridCells.Adaptive(minSize = d.posterCardWidth)

    when {
        isLoading && results.isEmpty() -> {
            LazyVerticalGrid(
                columns = columns,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                userScrollEnabled = false
            ) {
                items(9) { PosterCardSkeleton() }
            }
        }

        hasError -> {
            ErrorState(
                title = "Search unavailable",
                message = "Could not search right now. Check your connection and try again.",
                onRetry = onRetry
            )
        }

        results.isEmpty() -> {
            EmptyState(
                title = "No results for \"$query\"",
                message = "Try searching with a different title.",
                icon = Icons.Filled.Search
            )
        }

        else -> {
            LazyVerticalGrid(
                columns = columns,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = 8.dp,
                    bottom = d.bottomBarClearance
                ),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                gridItemsIndexed(
                    items = results,
                    key = { idx, media -> "sr_${media.id}_$idx" }
                ) { _, media ->
                    PosterCard(
                        title = media.displayTitle,
                        imageUrl = media.posterUrlCompact.ifEmpty { media.posterUrl },
                        rating = media.ratingText(),
                        onClick = { onClickItem(media) }
                    )
                }
            }
        }
    }
}

/** The same real home header is visible during and after loading. */
@Composable
private fun VodHomeToolbar(isTv: Boolean, onMenuClick: (() -> Unit)?, onSearch: () -> Unit) {
    val d = AppTheme.dimens
    if (!isTv) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PlayzToolbar)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onMenuClick != null) {
                Box(
                    modifier = Modifier.size(38.dp).clip(CircleShape).clickable(onClick = onMenuClick),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Menu, contentDescription = "Menu", tint = Color.White, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = "Movies & Shows",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            M3TonalIconButton(
                icon = Icons.Filled.Search,
                contentDescription = "Search movies",
                onClick = onSearch,
                size = 38.dp,
                iconSize = 21.dp,
                containerColor = Color.Transparent,
                contentColor = Color.White
            )
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = d.screenPaddingH, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Movies & Shows",
                color = PlayzTextPrimary,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            FocusSurface(
                onClick = onSearch,
                shape = RoundedCornerShape(10.dp),
                containerColor = PlayzCardBg,
                focusedContainerColor = PlayzPrimary,
                restingBorderColor = PlayzCardStroke,
                ringColor = PlayzPrimary
            ) { _ ->
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Search, contentDescription = "Search", tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Search", color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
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
    onMenuClick: (() -> Unit)?,
    onSearch: () -> Unit,
    onProviderClick: (ProviderDef) -> Unit
) {
    val d = AppTheme.dimens
    Column(modifier = Modifier.fillMaxSize()) {
        if (!isTv) VodHomeToolbar(isTv = false, onMenuClick = onMenuClick, onSearch = onSearch)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = if (isTv) 0.dp else 10.dp, bottom = d.bottomBarClearance)
        ) {
            if (isTv) {
                item(key = "loading_toolbar") { VodHomeToolbar(isTv = true, onMenuClick = onMenuClick, onSearch = onSearch) }
            } else {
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
                        items(3) { ShimmerBox(Modifier.width(400.dp).height(224.dp), RoundedCornerShape(12.dp)) }
                    }
                } else {
                    ShimmerBox(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                            .height(if (isMobilePortrait) 216.dp else 250.dp),
                        shape = RoundedCornerShape(12.dp)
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
