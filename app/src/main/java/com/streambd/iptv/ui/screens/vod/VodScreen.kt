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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.NavController
import com.streambd.iptv.data.models.TmdbMedia
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.components.AppSearchField
import com.streambd.iptv.ui.components.AppTopBar
import com.streambd.iptv.ui.components.CategoryChip
import com.streambd.iptv.ui.components.EmptyState
import com.streambd.iptv.ui.components.FocusSurface
import com.streambd.iptv.ui.components.ImageSizeHint
import com.streambd.iptv.ui.components.PosterCard
import com.streambd.iptv.ui.components.PosterCardSkeleton
import com.streambd.iptv.ui.components.RemoteImage
import com.streambd.iptv.ui.components.SectionHeader
import com.streambd.iptv.ui.components.ShimmerBox
import com.streambd.iptv.ui.navigation.Routes
import com.streambd.iptv.ui.theme.AppTheme
import com.streambd.iptv.ui.theme.FlixooBlack
import com.streambd.iptv.ui.theme.FlixooGlass20
import com.streambd.iptv.ui.theme.FlixooPrimary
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
 * Exact Flixoo Pure Dark Home / Media Screen (`home_screen.dart` + `HomeSlider`):
 *  • Full-bleed edge-to-edge Hero Slider with floating top bar, `#D50055` expanding pill dots,
 *    centered bold white movie title, and signature circular `#D50055` Play CTA
 *  • `Explore by Genre` + Flixoo `6.dp` horizontal filter pills
 *  • Horizontal poster shelves with `#D50055` `View All` opening a 3-column Flixoo grid
 *  • Clean Flixoo inline search overlay + full Android TV D-pad support
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VodScreen(
    viewModel: TmdbViewModel,
    navController: NavController,
    onMenuClick: (() -> Unit)? = null
) {
    val trendingMovies by viewModel.trendingMovies.collectAsState()
    val trendingTv by viewModel.trendingTv.collectAsState()

    val hindiMovies by viewModel.hindiMovies.collectAsState()
    val hindiTv by viewModel.hindiTv.collectAsState()
    val southMovies by viewModel.southMovies.collectAsState()
    val southTv by viewModel.southTv.collectAsState()
    val banglaMovies by viewModel.banglaMovies.collectAsState()
    val banglaTv by viewModel.banglaTv.collectAsState()

    val searchResults by viewModel.searchResults.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()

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
        listOf(
            MediaRow("trending_movies", "Trending Movies", "Trending", trendingMovies.take(tvRowCap)),
            MediaRow("trending_tv", "Popular TV Shows", "Trending", trendingTv.take(tvRowCap)),
            MediaRow("hindi_movies", "Bollywood Hits", "Bollywood", hindiMovies.take(tvRowCap)),
            MediaRow("hindi_tv", "Hindi TV Shows", "Bollywood", hindiTv.take(tvRowCap)),
            MediaRow("south_movies", "South Indian Blockbusters", "South", southMovies.take(tvRowCap)),
            MediaRow("south_tv", "South Indian TV Shows", "South", southTv.take(tvRowCap)),
            MediaRow("bangla_movies", "Bengali Movies", "Bengali", banglaMovies.take(tvRowCap)),
            MediaRow("bangla_tv", "Bengali TV Shows", "Bengali", banglaTv.take(tvRowCap))
        ).filter { it.list.isNotEmpty() }
    }

    val filterGroups = remember(allMediaRows) {
        val groups = allMediaRows.map { it.group }.distinct()
        if (groups.size > 1) listOf("All") + groups else emptyList()
    }

    val visibleRows = remember(allMediaRows, selectedFilter) {
        if (selectedFilter == "All") allMediaRows
        else allMediaRows.filter { it.group == selectedFilter }
    }

    val heroItems = remember(allMediaRows) {
        allMediaRows.firstOrNull()?.list
            ?.filter { !it.poster_path.isNullOrBlank() || !it.backdrop_path.isNullOrBlank() }
            ?.take(6)
            ?: emptyList()
    }

    val activeViewAllRow = remember(allMediaRows, viewAllRowKey) {
        viewAllRowKey?.let { key -> allMediaRows.firstOrNull { it.key == key } }
    }

    val showInitialSkeleton = isLoading && trendingMovies.isEmpty()

    val handleItemClick: (TmdbMedia) -> Unit = { media ->
        viewModel.selectMedia(media)
        navController.navigate(Routes.TMDB_DETAILS) { launchSingleTop = true }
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
            delay(250)
            runCatching { firstCardRequester.requestFocus() }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FlixooBlack)
    ) {
        when {
            searchOpen -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = d.screenPaddingH, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(FlixooGlass20)
                                .clickable { clearSearch() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Close search",
                                tint = Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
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
                            isLoading = isLoading,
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
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(FlixooGlass20)
                                .clickable { searchOpen = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = "Search",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    val columns = if (isMobilePortrait) GridCells.Fixed(3)
                    else GridCells.Adaptive(minSize = d.posterCardWidth)

                    LazyVerticalGrid(
                        columns = columns,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            horizontal = d.screenPaddingH,
                            vertical = 12.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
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

            showInitialSkeleton -> VodSkeleton(isMobilePortrait = isMobilePortrait, cardWidth = cardWidth)

            !isTV -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = d.bottomBarClearance)
                ) {
                    // 1. Exact Flixoo Full-Bleed Edge-to-Edge Hero Slider
                    if (heroItems.isNotEmpty() && selectedFilter == "All") {
                        item(key = "flixoo_hero_slider") {
                            FlixooHomeSlider(
                                items = heroItems,
                                isMobilePortrait = isMobilePortrait,
                                onMenuClick = onMenuClick,
                                onSearchClick = { searchOpen = true },
                                onItemClick = handleItemClick
                            )
                        }
                    } else {
                        // Compact Flixoo top bar when filtered away from "All"
                        item(key = "flixoo_filtered_header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .statusBarsPadding()
                                    .padding(horizontal = d.screenPaddingH, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (onMenuClick != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(FlixooGlass20)
                                            .clickable(onClick = onMenuClick),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Menu,
                                            contentDescription = "Menu",
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                }
                                Text(
                                    text = buildAnnotatedString {
                                        withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.ExtraBold)) {
                                            append("Stream")
                                        }
                                        withStyle(SpanStyle(color = FlixooPrimary, fontWeight = FontWeight.ExtraBold)) {
                                            append("BD")
                                        }
                                    },
                                    fontSize = 20.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(FlixooGlass20)
                                        .clickable { searchOpen = true },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Search,
                                        contentDescription = "Search",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    // 2. Exact Flixoo `Explore by Category` + `6.dp` Filter Pills
                    if (filterGroups.isNotEmpty()) {
                        item(key = "flixoo_genre_section") {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "Explore Movies & Shows",
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = d.screenPaddingH)
                                )
                                Spacer(Modifier.height(10.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = d.screenPaddingH),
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
                                Spacer(Modifier.height(14.dp))
                            }
                        }
                    }

                    // 3. Exact Flixoo Horizontal Poster Shelves with `#D50055` View All
                    items(items = visibleRows, key = { it.key }) { row ->
                        LazyMediaSection(
                            title = row.title,
                            mediaList = row.list,
                            isMobilePortrait = isMobilePortrait,
                            cardWidth = cardWidth,
                            onViewAll = { viewAllRowKey = row.key },
                            onClick = handleItemClick
                        )
                        Spacer(Modifier.height(14.dp))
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
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = d.screenPaddingH, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Movies & Shows",
                            color = Color.White,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        FocusSurface(
                            onClick = { searchOpen = true },
                            shape = RoundedCornerShape(8.dp),
                            containerColor = FlixooGlass20,
                            focusedContainerColor = FlixooPrimary
                        ) { _ ->
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = "Search",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Search",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }

                    if (heroItems.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .focusGroup()
                                .padding(horizontal = d.screenPaddingH, vertical = 6.dp),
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
                        Spacer(Modifier.height(14.dp))
                    }

                    visibleRows.forEachIndexed { index, row ->
                        TvMediaSection(
                            title = row.title,
                            mediaList = row.list,
                            firstCardRequester = if (index == 0 && heroItems.isEmpty()) firstCardRequester else null,
                            cardWidth = cardWidth,
                            onClick = handleItemClick
                        )
                        Spacer(Modifier.height(18.dp))
                    }
                }
            }
        }
    }
}

/**
 * Exact Flixoo `HomeSlider` (`home_screen.dart` lines 1290-1410):
 *  • Tall full-bleed poster/backdrop carousel (`410.dp` on phones)
 *  • Floating Menu & Search translucent circle buttons at top
 *  • Centered Flixoo expanding `#D50055` indicator dots (`24dp` active / `8dp` inactive)
 *  • Centered bold white movie title + circular `#D50055` Play button
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FlixooHomeSlider(
    items: List<TmdbMedia>,
    isMobilePortrait: Boolean,
    onMenuClick: (() -> Unit)?,
    onSearchClick: () -> Unit,
    onItemClick: (TmdbMedia) -> Unit
) {
    val d = AppTheme.dimens
    val heroHeight = if (isMobilePortrait) 416.dp else 310.dp
    val pagerState = rememberPagerState(pageCount = { items.size })

    LaunchedEffect(items.size) {
        if (items.size <= 1) return@LaunchedEffect
        while (true) {
            delay(5200)
            val next = (pagerState.currentPage + 1) % items.size
            pagerState.animateScrollToPage(next)
        }
    }

    val topVignette = remember {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0f to Color(0xA6000000),
                0.24f to Color.Transparent
            )
        )
    }
    val bottomVignette = remember {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.35f to Color.Transparent,
                0.76f to Color(0xCC000000),
                1f to FlixooBlack
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(heroHeight)
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val media = items[page]
            val imageUrl = if (isMobilePortrait) {
                media.posterUrl.ifEmpty { media.backdropUrl }
            } else {
                media.backdropUrl.ifEmpty { media.posterUrl }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { onItemClick(media) }
            ) {
                RemoteImage(
                    url = imageUrl,
                    label = media.displayTitle,
                    contentScale = ContentScale.Crop,
                    describe = false,
                    sizeHint = if (isMobilePortrait) ImageSizeHint.Poster else ImageSizeHint.Backdrop,
                    allowRgb565 = true,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Top & bottom seamless pure-black cinema vignettes
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(topVignette)
                    drawRect(bottomVignette)
                }
        )

        // Floating transparent top bar (Menu + Brand + Search)
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = d.screenPaddingH, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onMenuClick != null) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable(onClick = onMenuClick),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Menu,
                        contentDescription = "Menu",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
            }
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.ExtraBold)) {
                        append("Stream")
                    }
                    withStyle(SpanStyle(color = FlixooPrimary, fontWeight = FontWeight.ExtraBold)) {
                        append("BD")
                    }
                },
                fontSize = 20.sp,
                letterSpacing = (-0.4).sp,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(onClick = onSearchClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = "Search movies",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Exact Flixoo Bottom Centered Stack: Dots + Title + Circular `#D50055` Play CTA
        val activeMedia = items.getOrNull(pagerState.currentPage) ?: items.first()
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Flixoo Expanding Pill Indicator Dots (`24dp` magenta active / `8dp` white 30%)
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(items.size) { idx ->
                    val isCurrent = idx == pagerState.currentPage
                    Box(
                        modifier = Modifier
                            .width(if (isCurrent) 24.dp else 8.dp)
                            .height(7.dp)
                            .clip(RoundedCornerShape(100.dp))
                            .background(if (isCurrent) FlixooPrimary else Color.White.copy(alpha = 0.32f))
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = activeMedia.displayTitle,
                color = Color.White,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )

            val meta = listOfNotNull(
                if (activeMedia.isMovie) "Movie" else "Series",
                activeMedia.displayDate.take(4).takeIf { it.length == 4 },
                activeMedia.ratingText()?.let { "★ $it" }
            ).joinToString("  ·  ")
            if (meta.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = meta,
                    color = Color.White.copy(alpha = 0.72f),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1
                )
            }

            Spacer(Modifier.height(12.dp))

            // Signature Flixoo Circular `#D50055` Play Button
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(FlixooPrimary)
                    .clickable { onItemClick(activeMedia) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "Play",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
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
    val shape = RoundedCornerShape(10.dp)
    val scrim = remember {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0f to Color.Transparent,
                0.45f to Color(0x40000000),
                1f to Color(0xE6000000)
            )
        )
    }

    FocusSurface(
        onClick = onClick,
        modifier = Modifier
            .width(width)
            .height(height),
        shape = shape,
        containerColor = Color(0xFF141414),
        focusedContainerColor = Color(0xFF222222),
        ringColor = FlixooPrimary,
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = media.displayTitle,
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(FlixooPrimary),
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
    val spacing = if (isMobilePortrait) 9.dp else 12.dp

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
                .padding(horizontal = d.screenPaddingH, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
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
                contentPadding = PaddingValues(horizontal = d.screenPaddingH, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                userScrollEnabled = false
            ) {
                items(9) { PosterCardSkeleton() }
            }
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
                    start = d.screenPaddingH,
                    end = d.screenPaddingH,
                    top = 8.dp,
                    bottom = d.bottomBarClearance
                ),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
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

@Composable
private fun VodSkeleton(isMobilePortrait: Boolean, cardWidth: Dp) {
    val d = AppTheme.dimens
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FlixooBlack)
    ) {
        ShimmerBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isMobilePortrait) 360.dp else 260.dp),
            shape = RoundedCornerShape(0.dp)
        )
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.padding(horizontal = d.screenPaddingH),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            repeat(4) {
                ShimmerBox(
                    modifier = Modifier
                        .width(74.dp)
                        .height(32.dp),
                    shape = RoundedCornerShape(6.dp)
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        ShimmerBox(
            modifier = Modifier
                .padding(horizontal = d.screenPaddingH)
                .width(150.dp)
                .height(18.dp),
            shape = RoundedCornerShape(4.dp)
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.padding(horizontal = d.screenPaddingH),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            repeat(4) {
                PosterCardSkeleton(modifier = Modifier.width(cardWidth))
            }
        }
    }
}
