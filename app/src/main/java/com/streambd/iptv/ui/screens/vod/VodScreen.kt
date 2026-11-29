package com.streambd.iptv.ui.screens.vod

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.NavController
import com.streambd.iptv.data.models.TmdbMedia
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.components.CategoryChip
import com.streambd.iptv.ui.components.EmptyState
import com.streambd.iptv.ui.components.FocusSurface
import com.streambd.iptv.ui.components.ImageSizeHint
import com.streambd.iptv.ui.components.M3PillSearchBar
import com.streambd.iptv.ui.components.PosterCard
import com.streambd.iptv.ui.components.PosterCardSkeleton
import com.streambd.iptv.ui.components.RemoteImage
import com.streambd.iptv.ui.components.SectionHeader
import com.streambd.iptv.ui.components.ShimmerBox
import com.streambd.iptv.ui.navigation.Routes
import com.streambd.iptv.ui.theme.AppTheme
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
 * Completely rebuilt Material 3 Expressive Media (VOD) screen:
 *  • Google-style M3 Pill Search Bar directly integrated at top
 *  • Material 3 Multi-Browse Peek Carousel (`28.dp` rounded hero cards)
 *  • Expressive quick-filter chips (`All`, `Trending`, `Bollywood`, `South`, `Bengali`)
 *  • Clean editorial poster shelves in Light & Dark Material You!
 */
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

    var searchQuery by remember { mutableStateOf("") }
    var isSearchFocused by remember { mutableStateOf(false) }
    var selectedFilter by remember { mutableStateOf("All") }

    val firstCardRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val context = LocalContext.current
    val device = LocalDeviceProfile.current
    val isTV = device.isTv
    val lowEnd = device.isLowEndDevice
    val isMobilePortrait = !isTV && !device.isLandscape
    val scheme = MaterialTheme.colorScheme
    val d = AppTheme.dimens

    val cardWidth = when {
        isMobilePortrait -> 124.dp
        isTV && device.screenHeightDp < 600 -> 144.dp
        else -> 166.dp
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
            MediaRow("trending_tv", "Trending TV Shows", "Trending", trendingTv.take(tvRowCap)),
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
            ?.filter { !it.backdrop_path.isNullOrBlank() || !it.poster_path.isNullOrBlank() }
            ?.take(6)
            ?: emptyList()
    }

    val showInitialSkeleton = isLoading && trendingMovies.isEmpty()

    val handleItemClick: (TmdbMedia) -> Unit = { media ->
        viewModel.selectMedia(media)
        navController.navigate(Routes.TMDB_DETAILS) { launchSingleTop = true }
    }

    val clearSearch: () -> Unit = {
        searchQuery = ""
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

    BackHandler(enabled = searchQuery.isNotEmpty() || isSearchFocused) {
        if (isSearchFocused) focusManager.clearFocus()
        else clearSearch()
    }

    LaunchedEffect(searchQuery.isEmpty(), allMediaRows.isNotEmpty(), isTV) {
        if (isTV && searchQuery.isEmpty() && allMediaRows.isNotEmpty()) {
            delay(250)
            runCatching { firstCardRequester.requestFocus() }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
    ) {
        // Integrated M3 Pill Search Bar
        M3PillSearchBar(
            query = searchQuery,
            onQueryChange = { q ->
                searchQuery = q
                viewModel.search(q, context)
            },
            placeholder = "Search movies & TV shows",
            leadingIcon = if (onMenuClick != null && !isTV) Icons.Default.Menu else null,
            leadingDescription = "Menu",
            onLeadingClick = onMenuClick,
            onFocusChanged = { isSearchFocused = it }
        )

        when {
            searchQuery.isNotBlank() -> {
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

            showInitialSkeleton -> VodSkeleton(isMobilePortrait = isMobilePortrait, cardWidth = cardWidth)

            !isTV -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = d.bottomBarClearance)
                ) {
                    // Quick M3 category filter chips
                    if (filterGroups.isNotEmpty()) {
                        item(key = "filter_chips") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = d.screenPaddingH, vertical = 6.dp),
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
                        }
                    }

                    // Material 3 Expressive Multi-Browse Peek Hero Carousel
                    if (heroItems.isNotEmpty() && selectedFilter == "All") {
                        item(key = "m3_hero_carousel") {
                            val cardW = if (isMobilePortrait) {
                                (device.screenWidthDp - 56).coerceIn(260, 340).dp
                            } else {
                                420.dp
                            }
                            val cardH = if (isMobilePortrait) 216.dp else 236.dp

                            LazyRow(
                                contentPadding = PaddingValues(horizontal = d.screenPaddingH, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                itemsIndexed(
                                    items = heroItems,
                                    key = { idx, media -> "hero_${media.id}_$idx" }
                                ) { _, media ->
                                    M3HeroCarouselCard(
                                        media = media,
                                        width = cardW,
                                        height = cardH,
                                        onClick = { handleItemClick(media) }
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                    }

                    // Media Poster Rows
                    items(items = visibleRows, key = { it.key }) { row ->
                        LazyMediaSection(
                            title = row.title,
                            mediaList = row.list,
                            isMobilePortrait = isMobilePortrait,
                            cardWidth = cardWidth,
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
                                M3HeroCarouselCard(
                                    media = media,
                                    width = 420.dp,
                                    height = 228.dp,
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
 * Signature Material 3 Expressive Carousel Showcase Card (`28.dp` corners).
 */
@Composable
private fun M3HeroCarouselCard(
    media: TmdbMedia,
    width: Dp,
    height: Dp,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(28.dp)
    val scrim = remember {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0f to Color.Transparent,
                0.42f to Color(0x33000000),
                0.84f to Color(0xCC0D1017),
                1f to Color(0xE60D1017)
            )
        )
    }

    FocusSurface(
        onClick = onClick,
        modifier = Modifier
            .width(width)
            .height(height),
        shape = shape,
        containerColor = scheme.surfaceContainerHigh,
        focusedContainerColor = scheme.surfaceContainerHighest,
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

            // Bottom content overlay inside card
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val meta = listOfNotNull(
                        if (media.isMovie) "Movie" else "Series",
                        media.displayDate.take(4).takeIf { it.length == 4 },
                        media.ratingText()?.let { "★ $it" }
                    ).joinToString(" · ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            color = Color.White.copy(alpha = 0.82f),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                        Spacer(Modifier.height(3.dp))
                    }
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
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(scheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Open",
                        tint = scheme.onPrimaryContainer,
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
    onClick: (TmdbMedia) -> Unit
) {
    val d = AppTheme.dimens
    val spacing = if (isMobilePortrait) 10.dp else 14.dp

    Column {
        SectionHeader(title = title)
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
                .padding(horizontal = d.screenPaddingH, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            mediaList.forEachIndexed { index, media ->
                PosterCard(
                    title = media.displayTitle,
                    imageUrl = media.posterUrlCompact.ifEmpty { media.posterUrl },
                    rating = media.ratingText(),
                    focusRequester = if (index == 0) firstCardRequester else null,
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
    when {
        results.isNotEmpty() -> {
            val columns = if (isMobilePortrait) 3 else 5
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        start = d.screenPaddingH,
                        end = d.screenPaddingH,
                        top = 8.dp,
                        bottom = d.bottomBarClearance
                    )
            ) {
                results.chunked(columns).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { media ->
                            Box(modifier = Modifier.weight(1f)) {
                                PosterCard(
                                    title = media.displayTitle,
                                    imageUrl = media.posterUrlCompact.ifEmpty { media.posterUrl },
                                    rating = media.ratingText(),
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { onClickItem(media) }
                                )
                            }
                        }
                        repeat(columns - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }

        !isLoading -> EmptyState(
            title = "No results for “$query”",
            message = "Try a different title or check your spelling.",
            icon = Icons.Default.Search
        )

        else -> VodSkeleton(isMobilePortrait = isMobilePortrait, cardWidth = 124.dp)
    }
}

@Composable
private fun VodSkeleton(isMobilePortrait: Boolean, cardWidth: Dp) {
    val d = AppTheme.dimens
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 8.dp)
    ) {
        ShimmerBox(
            modifier = Modifier
                .padding(horizontal = d.screenPaddingH)
                .fillMaxWidth()
                .height(if (isMobilePortrait) 216.dp else 236.dp),
            shape = RoundedCornerShape(28.dp)
        )
        Spacer(Modifier.height(20.dp))
        repeat(2) {
            ShimmerBox(
                modifier = Modifier
                    .padding(horizontal = d.screenPaddingH, vertical = 6.dp)
                    .width(150.dp)
                    .height(18.dp),
                shape = RoundedCornerShape(8.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState(), enabled = false)
                    .padding(horizontal = d.screenPaddingH, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(if (isMobilePortrait) 10.dp else 14.dp)
            ) {
                repeat(5) { PosterCardSkeleton(modifier = Modifier.width(cardWidth)) }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}
