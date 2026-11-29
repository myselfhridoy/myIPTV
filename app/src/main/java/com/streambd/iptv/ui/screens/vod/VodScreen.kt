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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.NavController
import com.streambd.iptv.data.models.TmdbMedia
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.components.AppButton
import com.streambd.iptv.ui.components.AppIconButton
import com.streambd.iptv.ui.components.AppTopBar
import com.streambd.iptv.ui.components.EmptyState
import com.streambd.iptv.ui.components.ImageSizeHint
import com.streambd.iptv.ui.components.PosterCard
import com.streambd.iptv.ui.components.PosterCardSkeleton
import com.streambd.iptv.ui.components.RemoteImage
import com.streambd.iptv.ui.components.SearchHeader
import com.streambd.iptv.ui.components.SectionHeader
import com.streambd.iptv.ui.components.ShimmerBox
import com.streambd.iptv.ui.navigation.Routes
import com.streambd.iptv.ui.theme.AppTheme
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
 * Top-level VOD ("Media") screen.
 *
 * Hybrid rendering strategy:
 *  • Phones & tablets (`!isTv`) use true `LazyColumn` + `LazyRow` for
 *    silky 60–120fps scrolling with minimal memory footprint.
 *  • Android TV (`isTv`) keeps non-lazy `Column` + `Row` to stay 100% immune
 *    to Compose 1.6.x's `LazyLayoutBeyondBoundsModifierLocal` D-pad crash,
 *    while capping per-row cards on low-end boxes and using `w342` RGB_565
 *    downsampled posters (~75% less RAM on TX3 Mini / 1–2 GB TV boxes).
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
        isMobilePortrait -> 118.dp
        isTV && device.screenHeightDp < 600 -> 144.dp
        else -> 168.dp
    }

    // On low-RAM TV boxes using non-lazy rows, cap eager cards per row to 12.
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
            .background(MaterialTheme.colorScheme.background)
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
 * BROWSE MODE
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
    val menuLeading: (@Composable () -> Unit)? = if (onMenuClick != null && !isTv) {
        { AppIconButton(Icons.Default.Menu, "Menu", onMenuClick) }
    } else null

    val heroItems = remember(mediaRows) {
        mediaRows.firstOrNull()?.list
            ?.filter { !it.backdrop_path.isNullOrBlank() }
            ?.take(5)
            ?: emptyList()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        AppTopBar(
            title = "Media",
            modifier = Modifier.focusGroup(),
            leading = menuLeading,
            actions = {
                AppIconButton(
                    icon = Icons.Default.Search,
                    contentDescription = "Search",
                    onClick = onSearchClick
                )
            }
        )

        if (!isTv) {
            // Phones & tablets: true lazy feed for silky 60–120fps scrolling
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                if (heroItems.isNotEmpty()) {
                    item(key = "hero_banner") {
                        HeroBanner(
                            items = heroItems,
                            isCompact = isMobilePortrait,
                            isTv = false,
                            reduceMotion = reduceMotion,
                            screenHeightDp = screenHeightDp,
                            onFocusedScrollToTop = {},
                            onOpen = onClickItem
                        )
                        Spacer(Modifier.height(10.dp))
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
                    Spacer(Modifier.height(14.dp))
                }
            }
        } else {
            // TV: crash-proof non-lazy tree with lean downsampled cards
            val scrollState = rememberScrollState()
            val scope = rememberCoroutineScope()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(scrollState)
            ) {
                if (heroItems.isNotEmpty()) {
                    HeroBanner(
                        items = heroItems,
                        isCompact = false,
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

                Spacer(Modifier.height(32.dp))
            }
        }
    }
}

/**
 * Editorial Cinema Hero Banner:
 * single drawBehind gradient vignette (no stacked gradient overdraw),
 * quiet dash indicators, crisp white primary action button.
 */
@Composable
private fun HeroBanner(
    items: List<TmdbMedia>,
    isCompact: Boolean,
    isTv: Boolean,
    reduceMotion: Boolean,
    screenHeightDp: Int,
    onFocusedScrollToTop: () -> Unit,
    onOpen: (TmdbMedia) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val d = AppTheme.dimens
    val bg = scheme.background
    var index by remember(items) { mutableStateOf(0) }

    // Skip auto-cycling crossfade on low-end TV boxes to avoid periodic frame drops
    LaunchedEffect(items, reduceMotion) {
        if (items.size > 1 && !reduceMotion) {
            while (true) {
                delay(8000)
                index = (index + 1) % items.size
            }
        }
    }

    val current = items[index.coerceIn(0, items.lastIndex)]
    val backdropFor: (TmdbMedia) -> String = { media ->
        if (reduceMotion || isCompact) media.backdropUrlCompact.ifEmpty { media.backdropUrl }
        else media.backdropUrl
    }

    val verticalScrim = remember(bg) {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0f to bg.copy(alpha = 0.12f),
                0.48f to bg.copy(alpha = 0.35f),
                0.82f to bg.copy(alpha = 0.88f),
                1f to bg
            )
        )
    }
    val horizontalScrim = remember(bg) {
        Brush.horizontalGradient(
            colorStops = arrayOf(
                0f to bg.copy(alpha = 0.86f),
                0.55f to bg.copy(alpha = 0.25f),
                1f to Color.Transparent
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isTv) Modifier.height((screenHeightDp * 0.44f).coerceIn(220f, 360f).dp)
                else Modifier.aspectRatio(if (isCompact) 16f / 11f else 21f / 9f)
            )
    ) {
        if (reduceMotion) {
            RemoteImage(
                url = backdropFor(current),
                label = current.displayTitle,
                contentScale = ContentScale.Crop,
                describe = false,
                sizeHint = ImageSizeHint.Backdrop,
                allowRgb565 = true,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Crossfade(
                targetState = current,
                animationSpec = tween(500),
                label = "heroBackdrop"
            ) { media ->
                RemoteImage(
                    url = backdropFor(media),
                    label = media.displayTitle,
                    contentScale = ContentScale.Crop,
                    describe = false,
                    sizeHint = ImageSizeHint.Backdrop,
                    allowRgb565 = true,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Single-pass drawBehind vignette (avoids double composable overdraw)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(verticalScrim)
                    if (!isCompact) drawRect(horizontalScrim)
                }
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(if (isCompact) 1f else 0.58f)
                .padding(horizontal = d.screenPaddingH, vertical = 14.dp)
        ) {
            val meta = listOfNotNull(
                if (current.isMovie) "MOVIE" else "SERIES",
                current.displayDate.take(4).takeIf { it.length == 4 },
                current.ratingText()?.let { "★ $it" }
            ).joinToString("  ·  ")

            Text(
                text = meta,
                color = scheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = current.displayTitle,
                color = Color.White,
                style = if (isCompact || isTv) MaterialTheme.typography.headlineSmall
                else MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() }
            )

            if (!isCompact && !current.overview.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = current.overview,
                    color = scheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(14.dp))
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
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        items.indices.forEach { dotIdx ->
                            Box(
                                modifier = Modifier
                                    .width(if (dotIdx == index) 18.dp else 6.dp)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(
                                        if (dotIdx == index) Color.White
                                        else Color.White.copy(alpha = 0.28f)
                                    )
                            )
                        }
                    }
                }
            }
        }
    }
}

/* ═══════════════════════════════════════════════════════════════════
 * MEDIA SECTIONS (Lazy on Mobile/Tablet · Lean Non-Lazy on TV)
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
                        .padding(horizontal = d.screenPaddingH, vertical = 8.dp)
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
                    Spacer(modifier = Modifier.height(24.dp))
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
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = if (isMobilePortrait) 16.dp else 20.dp)
    ) {
        // Hero placeholder
        ShimmerBox(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = d.screenPaddingH)
                .height(if (isMobilePortrait) 190.dp else 230.dp),
            shape = MaterialTheme.shapes.large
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
            shape = RoundedCornerShape(4.dp)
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
