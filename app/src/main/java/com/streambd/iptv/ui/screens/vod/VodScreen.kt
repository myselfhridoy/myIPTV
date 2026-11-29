package com.streambd.iptv.ui.screens.vod

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.NavController
import com.streambd.iptv.data.models.TmdbMedia
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.components.AppButton
import com.streambd.iptv.ui.components.EmptyState
import com.streambd.iptv.ui.components.GlassBadge
import com.streambd.iptv.ui.components.GlassCircleButton
import com.streambd.iptv.ui.components.GlassPillButton
import com.streambd.iptv.ui.components.ImageSizeHint
import com.streambd.iptv.ui.components.PosterCard
import com.streambd.iptv.ui.components.PosterCardSkeleton
import com.streambd.iptv.ui.components.RemoteImage
import com.streambd.iptv.ui.components.SearchHeader
import com.streambd.iptv.ui.components.SectionHeader
import com.streambd.iptv.ui.components.ShimmerBox
import com.streambd.iptv.ui.navigation.Routes
import com.streambd.iptv.ui.theme.AppTheme
import com.streambd.iptv.ui.theme.ObsidianBackground
import com.streambd.iptv.ui.theme.SemanticRating
import com.streambd.iptv.ui.theme.TextSecondary
import com.streambd.iptv.ui.viewmodels.TmdbViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private data class MediaRow(
    val key: String,
    val title: String,
    val list: List<TmdbMedia>
)

private fun TmdbMedia.ratingText(): String? =
    vote_average?.takeIf { it > 0 }?.let { String.format(Locale.US, "%.1f", it) }

/**
 * Apple TV+ Full-Bleed Liquid Glass VOD ("Media") screen.
 *
 * • Full-bleed edge-to-edge hero art extending behind the transparent status bar
 *   with floating Liquid Glass menu & search controls overlaid cleanly on top.
 * • Phones/tablets run true LazyColumn + LazyRow scrolling smoothly under the
 *   floating glass capsule dock.
 * • Android TV keeps Compose 1.6.8 crash-proof non-lazy rows with low-end caps
 *   and compact downsampled RGB_565 posters.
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

    var isSearching by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val firstCardRequester = remember { FocusRequester() }

    val context = LocalContext.current
    val device = LocalDeviceProfile.current
    val isTV = device.isTv
    val lowEnd = device.isLowEndDevice
    val isMobilePortrait = !isTV && !device.isLandscape

    val cardWidth = when {
        isMobilePortrait -> 122.dp
        isTV && device.screenHeightDp < 600 -> 144.dp
        else -> 166.dp
    }

    val tvRowCap = if (isTV && lowEnd) 12 else Int.MAX_VALUE

    val mediaRows = remember(
        trendingMovies, trendingTv,
        hindiMovies, hindiTv,
        southMovies, southTv,
        banglaMovies, banglaTv,
        tvRowCap
    ) {
        listOf(
            MediaRow("trending_movies", "Trending Movies", trendingMovies.take(tvRowCap)),
            MediaRow("trending_tv", "Trending TV Shows", trendingTv.take(tvRowCap)),
            MediaRow("hindi_movies", "Bollywood Hits", hindiMovies.take(tvRowCap)),
            MediaRow("hindi_tv", "Hindi TV Shows", hindiTv.take(tvRowCap)),
            MediaRow("south_movies", "South Indian Blockbusters", southMovies.take(tvRowCap)),
            MediaRow("south_tv", "South Indian TV Shows", southTv.take(tvRowCap)),
            MediaRow("bangla_movies", "Bengali Movies", banglaMovies.take(tvRowCap)),
            MediaRow("bangla_tv", "Bengali TV Shows", banglaTv.take(tvRowCap))
        ).filter { it.list.isNotEmpty() }
    }

    val showInitialSkeleton = isLoading && trendingMovies.isEmpty()

    val handleItemClick: (TmdbMedia) -> Unit = { media ->
        viewModel.selectMedia(media)
        navController.navigate(Routes.TMDB_DETAILS) { launchSingleTop = true }
    }

    val closeSearch: () -> Unit = {
        isSearching = false
        searchQuery = ""
        viewModel.search("", context)
    }

    var closeSearchAfterNavigation by remember { mutableStateOf(false) }
    val currentCloseSearch by rememberUpdatedState(closeSearch)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && closeSearchAfterNavigation) {
                closeSearchAfterNavigation = false
                currentCloseSearch()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBackground)
    ) {
        when {
            showInitialSkeleton -> VodSkeleton(isMobilePortrait = isMobilePortrait, cardWidth = cardWidth)

            isSearching -> SearchMode(
                query = searchQuery,
                onQueryChange = {
                    searchQuery = it
                    viewModel.search(it, context)
                },
                results = searchResults,
                isLoading = isLoading,
                isMobilePortrait = isMobilePortrait,
                onClose = closeSearch,
                onClickItem = { media ->
                    closeSearchAfterNavigation = true
                    handleItemClick(media)
                }
            )

            else -> BrowseMode(
                mediaRows = mediaRows,
                isMobilePortrait = isMobilePortrait,
                isTv = isTV,
                reduceMotion = device.reduceMotion,
                cardWidth = cardWidth,
                screenHeightDp = device.screenHeightDp,
                onMenuClick = onMenuClick,
                onSearchClick = { isSearching = true },
                firstCardRequester = firstCardRequester,
                onClickItem = handleItemClick
            )
        }
    }

    LaunchedEffect(isSearching, mediaRows.isNotEmpty(), isTV) {
        if (isTV && !isSearching && mediaRows.isNotEmpty()) {
            delay(250)
            runCatching { firstCardRequester.requestFocus() }
        }
    }
}

/* ═══════════════════════════════════════════════════════════════════
 * FULL-BLEED BROWSE MODE
 * ═══════════════════════════════════════════════════════════════════ */

@Composable
private fun BrowseMode(
    mediaRows: List<MediaRow>,
    isMobilePortrait: Boolean,
    isTv: Boolean,
    reduceMotion: Boolean,
    cardWidth: Dp,
    screenHeightDp: Int,
    onMenuClick: (() -> Unit)?,
    onSearchClick: () -> Unit,
    firstCardRequester: FocusRequester,
    onClickItem: (TmdbMedia) -> Unit
) {
    val d = AppTheme.dimens
    val heroItems = remember(mediaRows) {
        mediaRows.firstOrNull()?.list
            ?.filter { !it.backdrop_path.isNullOrBlank() || !it.poster_path.isNullOrBlank() }
            ?.take(5)
            ?: emptyList()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (!isTv) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = d.bottomBarClearance)
            ) {
                if (heroItems.isNotEmpty()) {
                    item(key = "hero_banner") {
                        FullBleedHeroBanner(
                            items = heroItems,
                            isMobilePortrait = isMobilePortrait,
                            isTv = false,
                            reduceMotion = reduceMotion,
                            screenHeightDp = screenHeightDp,
                            onFocusedScrollToTop = {},
                            onOpen = onClickItem
                        )
                        Spacer(Modifier.height(14.dp))
                    }
                } else {
                    item(key = "top_spacer") {
                        Spacer(Modifier.statusBarsPadding().height(64.dp))
                    }
                }

                items(items = mediaRows, key = { it.key }) { row ->
                    LazyMediaSection(
                        title = row.title,
                        mediaList = row.list,
                        isMobilePortrait = isMobilePortrait,
                        cardWidth = cardWidth,
                        onClick = onClickItem
                    )
                    Spacer(Modifier.height(16.dp))
                }
            }
        } else {
            val scrollState = rememberScrollState()
            val scope = rememberCoroutineScope()

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
            ) {
                if (heroItems.isNotEmpty()) {
                    FullBleedHeroBanner(
                        items = heroItems,
                        isMobilePortrait = false,
                        isTv = true,
                        reduceMotion = reduceMotion,
                        screenHeightDp = screenHeightDp,
                        onFocusedScrollToTop = { scope.launch { scrollState.animateScrollTo(0) } },
                        onOpen = onClickItem
                    )
                }

                Spacer(Modifier.height(14.dp))

                mediaRows.forEachIndexed { index, row ->
                    TvMediaSection(
                        title = row.title,
                        mediaList = row.list,
                        firstCardRequester = if (index == 0) firstCardRequester else null,
                        cardWidth = cardWidth,
                        onClick = onClickItem
                    )
                    Spacer(Modifier.height(20.dp))
                }

                Spacer(Modifier.height(36.dp))
            }
        }

        // Floating Liquid Glass top controls overlaid seamlessly over the hero
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .focusGroup()
                .padding(horizontal = d.screenPaddingH, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (onMenuClick != null && !isTv) {
                GlassCircleButton(
                    icon = Icons.Default.Menu,
                    contentDescription = "Menu",
                    onClick = onMenuClick
                )
            } else {
                Spacer(Modifier.width(1.dp))
            }

            GlassPillButton(
                label = "Search",
                icon = Icons.Default.Search,
                onClick = onSearchClick
            )
        }
    }
}

/**
 * Full-bleed Apple TV+ Hero Showcase:
 * • Mobile Portrait: tall immersive poster showcase (440dp), centered lockup,
 *   frosted glass metadata badges, pure white Watch Now pill CTA.
 * • TV / Tablet: widescreen cinema backdrop, left-aligned lockup, overview & More Info pill.
 */
@Composable
private fun FullBleedHeroBanner(
    items: List<TmdbMedia>,
    isMobilePortrait: Boolean,
    isTv: Boolean,
    reduceMotion: Boolean,
    screenHeightDp: Int,
    onFocusedScrollToTop: () -> Unit,
    onOpen: (TmdbMedia) -> Unit
) {
    val d = AppTheme.dimens
    val bg = ObsidianBackground
    var index by remember(items) { mutableStateOf(0) }

    LaunchedEffect(items, reduceMotion) {
        if (items.size > 1 && !reduceMotion) {
            while (true) {
                delay(7500)
                index = (index + 1) % items.size
            }
        }
    }

    val current = items[index.coerceIn(0, items.lastIndex)]
    val heroImageFor: (TmdbMedia) -> String = { media ->
        if (isMobilePortrait) {
            media.posterUrl.ifEmpty { media.backdropUrlCompact }
        } else if (reduceMotion) {
            media.backdropUrlCompact.ifEmpty { media.backdropUrl }
        } else {
            media.backdropUrl.ifEmpty { media.posterUrl }
        }
    }

    val heroHeight = when {
        isMobilePortrait -> (screenHeightDp * 0.56f).coerceIn(390f, 500f).dp
        isTv -> (screenHeightDp * 0.48f).coerceIn(250f, 390f).dp
        else -> (screenHeightDp * 0.48f).coerceIn(280f, 400f).dp
    }

    val topAndBottomScrim = remember(bg) {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0f to bg.copy(alpha = 0.56f),
                0.22f to Color.Transparent,
                0.52f to bg.copy(alpha = 0.28f),
                0.82f to bg.copy(alpha = 0.88f),
                1f to bg
            )
        )
    }
    val leftScrim = remember(bg) {
        Brush.horizontalGradient(
            colorStops = arrayOf(
                0f to bg.copy(alpha = 0.88f),
                0.55f to bg.copy(alpha = 0.24f),
                1f to Color.Transparent
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(heroHeight)
    ) {
        val hint = if (isMobilePortrait) ImageSizeHint.Poster else ImageSizeHint.Backdrop
        if (reduceMotion) {
            RemoteImage(
                url = heroImageFor(current),
                label = current.displayTitle,
                contentScale = ContentScale.Crop,
                describe = false,
                sizeHint = hint,
                allowRgb565 = true,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Crossfade(
                targetState = current,
                animationSpec = tween(550),
                label = "heroArtwork"
            ) { media ->
                RemoteImage(
                    url = heroImageFor(media),
                    label = media.displayTitle,
                    contentScale = ContentScale.Crop,
                    describe = false,
                    sizeHint = hint,
                    allowRgb565 = true,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(topAndBottomScrim)
                    if (!isMobilePortrait) drawRect(leftScrim)
                }
        )

        if (isMobilePortrait) {
            // Centered Apple TV+ portrait lockup
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassBadge(text = if (current.isMovie) "MOVIE" else "SERIES")
                    current.displayDate.take(4).takeIf { it.length == 4 }?.let { year ->
                        GlassBadge(text = year, tint = TextSecondary)
                    }
                    current.ratingText()?.let { r ->
                        GlassBadge(text = "★ $r", tint = SemanticRating)
                    }
                }

                Spacer(Modifier.height(10.dp))

                Text(
                    text = current.displayTitle,
                    color = Color.White,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() }
                )

                Spacer(Modifier.height(14.dp))

                AppButton(
                    text = "Watch Now",
                    onClick = { onOpen(current) },
                    icon = Icons.Default.PlayArrow,
                    modifier = Modifier.fillMaxWidth(0.72f)
                )

                if (items.size > 1 && !reduceMotion) {
                    Spacer(Modifier.height(14.dp))
                    HeroDashIndicators(count = items.size, active = index)
                }
            }
        } else {
            // Left-aligned widescreen cinema lockup for TV & tablets
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(0.56f)
                    .padding(horizontal = d.screenPaddingH, vertical = 18.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassBadge(text = if (current.isMovie) "MOVIE" else "SERIES")
                    current.displayDate.take(4).takeIf { it.length == 4 }?.let { year ->
                        GlassBadge(text = year, tint = TextSecondary)
                    }
                    current.ratingText()?.let { r ->
                        GlassBadge(text = "★ $r", tint = SemanticRating)
                    }
                }

                Spacer(Modifier.height(8.dp))

                Text(
                    text = current.displayTitle,
                    color = Color.White,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() }
                )

                if (!current.overview.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = current.overview,
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.height(16.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    AppButton(
                        text = "More Info",
                        onClick = { onOpen(current) },
                        icon = Icons.Default.Info,
                        modifier = Modifier.onFocusChanged { if (it.isFocused) onFocusedScrollToTop() }
                    )
                    if (items.size > 1 && !reduceMotion) {
                        HeroDashIndicators(count = items.size, active = index)
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroDashIndicators(count: Int, active: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        for (i in 0 until count) {
            Box(
                modifier = Modifier
                    .width(if (i == active) 20.dp else 6.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (i == active) Color.White
                        else Color.White.copy(alpha = 0.28f)
                    )
            )
        }
    }
}

/* ═══════════════════════════════════════════════════════════════════
 * MEDIA SECTIONS
 * ═══════════════════════════════════════════════════════════════════ */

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

/* ═══════════════════════════════════════════════════════════════════
 * SEARCH MODE
 * ═══════════════════════════════════════════════════════════════════ */

@Composable
private fun SearchMode(
    query: String,
    onQueryChange: (String) -> Unit,
    results: List<TmdbMedia>,
    isLoading: Boolean,
    isMobilePortrait: Boolean,
    onClose: () -> Unit,
    onClickItem: (TmdbMedia) -> Unit
) {
    val d = AppTheme.dimens
    val firstResultRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    var pendingJumpToResults by remember { mutableStateOf(false) }

    LaunchedEffect(pendingJumpToResults, results) {
        if (pendingJumpToResults && results.isNotEmpty()) {
            delay(200)
            if (runCatching { firstResultRequester.requestFocus() }.isSuccess) {
                pendingJumpToResults = false
            }
        }
    }

    BackHandler { onClose() }

    Column(modifier = Modifier.fillMaxSize()) {
        SearchHeader(
            query = query,
            onQueryChange = onQueryChange,
            placeholder = "Search movies, TV shows…",
            onClose = onClose,
            modifier = Modifier.focusGroup(),
            onSearch = {
                keyboard?.hide()
                if (results.isNotEmpty()) {
                    pendingJumpToResults = true
                }
            }
        )

        when {
            results.isNotEmpty() -> {
                val columns = if (isMobilePortrait) 3 else 5
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(
                            start = d.screenPaddingH,
                            end = d.screenPaddingH,
                            top = 8.dp,
                            bottom = d.bottomBarClearance
                        )
                ) {
                    results.chunked(columns).forEachIndexed { rowIdx, rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEachIndexed { colIdx, media ->
                                val isFirst = rowIdx == 0 && colIdx == 0
                                Box(modifier = Modifier.weight(1f)) {
                                    PosterCard(
                                        title = media.displayTitle,
                                        imageUrl = media.posterUrlCompact.ifEmpty { media.posterUrl },
                                        rating = media.ratingText(),
                                        focusRequester = if (isFirst) firstResultRequester else null,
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

            query.isNotEmpty() && !isLoading -> {
                Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    EmptyState(
                        title = "No results for “$query”",
                        message = "Try a different title or check your spelling.",
                        icon = Icons.Default.Search
                    )
                }
            }

            else -> {
                Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    EmptyState(
                        title = "Search movies & TV shows",
                        icon = Icons.Default.Search
                    )
                }
            }
        }
    }
}

/* ═══════════════════════════════════════════════════════════════════
 * SKELETON
 * ═══════════════════════════════════════════════════════════════════ */

@Composable
private fun VodSkeleton(isMobilePortrait: Boolean, cardWidth: Dp) {
    val d = AppTheme.dimens
    Column(modifier = Modifier.fillMaxSize()) {
        ShimmerBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isMobilePortrait) 380.dp else 260.dp),
            shape = RoundedCornerShape(0.dp)
        )
        Spacer(Modifier.height(20.dp))
        repeat(2) {
            SkeletonRow(isMobilePortrait = isMobilePortrait, cardWidth = cardWidth)
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

@Composable
private fun SkeletonRow(isMobilePortrait: Boolean, cardWidth: Dp) {
    val d = AppTheme.dimens
    val spacing = if (isMobilePortrait) 10.dp else 14.dp

    Column {
        ShimmerBox(
            modifier = Modifier
                .padding(horizontal = d.screenPaddingH, vertical = 6.dp)
                .width(150.dp)
                .height(18.dp),
            shape = RoundedCornerShape(6.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState(), enabled = false)
                .padding(horizontal = d.screenPaddingH, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(spacing)
        ) {
            repeat(6) {
                PosterCardSkeleton(modifier = Modifier.width(cardWidth))
            }
        }
    }
}
