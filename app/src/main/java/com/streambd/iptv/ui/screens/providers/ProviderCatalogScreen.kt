package com.streambd.iptv.ui.screens.providers

import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.streambd.iptv.data.catalog.CatalogManager.CatalogRow
import com.streambd.iptv.data.catalog.ProviderCatalogManager
import com.streambd.iptv.data.catalog.ProviderCatalogManager.ProviderDef
import com.streambd.iptv.data.models.TmdbMedia
import com.streambd.iptv.ui.components.AppTopBar
import com.streambd.iptv.ui.components.EmptyState
import com.streambd.iptv.ui.components.PosterCard
import com.streambd.iptv.ui.components.SectionHeader
import com.streambd.iptv.ui.navigation.Routes
import com.streambd.iptv.ui.theme.PlayzAppGlassBrush
import com.streambd.iptv.ui.theme.PlayzCardStroke
import com.streambd.iptv.ui.theme.PlayzPrimary
import com.streambd.iptv.ui.theme.PlayzTextPrimary
import com.streambd.iptv.ui.theme.PlayzTextSecondary
import com.streambd.iptv.ui.viewmodels.TmdbViewModel
import java.util.Locale

// ─────────────────────────── Hub (Movies screen top section) ───────────────────────────

/**
 * "Unlimited Entertainment" provider hub: a horizontal row of circular
 * provider badges, each with an "Exclusive" (or "Soon") pill on top —
 * modelled after the reference OTT-aggregator screens.
 *
 * Badges show the bundled logo (`assets/logos/<id>.png`, circle-cropped) when
 * present, otherwise a brand-gradient circle with short label text.
 *
 * Tapping a live provider opens [ProviderCatalogScreen]; "coming soon"
 * providers show a toast instead of navigating.
 */
@Composable
fun ProviderHubSection(
    onProviderClick: (ProviderDef) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    Column(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 12.dp)) {
            Text(
                text = "STREAMING SERVICES",
                color = PlayzPrimary,
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.6.sp
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "Watch on your favourite apps",
                color = PlayzTextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }

        LazyRow(
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            lazyItems(ProviderCatalogManager.PROVIDERS, key = { it.id }) { provider ->
                ProviderTile(
                    provider = provider,
                    onClick = {
                        if (provider.comingSoon) {
                            Toast.makeText(
                                context,
                                "${provider.name} — coming soon",
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            onProviderClick(provider)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun ProviderTile(
    provider: ProviderDef,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val logo = remember(provider.id, context) {
        runCatching {
            context.assets.open("logos/${provider.id}.png")
                .use { BitmapFactory.decodeStream(it) }
        }.getOrNull()
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(82.dp)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.TopCenter) {
            // Circular badge: bundled logo (circle-cropped) or gradient fallback
            Box(
                modifier = Modifier
                    .size(width = 76.dp, height = 66.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(provider.gradStart), Color(provider.gradEnd))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (logo != null) {
                    Image(
                        bitmap = logo.asImageBitmap(),
                        contentDescription = provider.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = provider.badgeText,
                        color = Color.White,
                        fontSize = badgeFontSize(provider.badgeText),
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 7.dp)
                    )
                }
            }

            // Exclusive / Soon pill overlapping the top of the badge
            val pillText = if (provider.comingSoon) "Soon" else "Exclusive"
            val pillBg = if (provider.comingSoon) Color(0xFF687386) else PlayzPrimary
            Box(
                modifier = Modifier
                    .offset(y = (-9).dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(pillBg)
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(
                    text = pillText,
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(Modifier.height(7.dp))

        Text(
            text = provider.name,
            color = PlayzTextSecondary,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(86.dp)
        )
    }
}

private fun badgeFontSize(text: String): androidx.compose.ui.unit.TextUnit {
    val len = text.length
    val sp = when {
        len <= 1 -> 26
        len <= 2 -> 21
        len <= 4 -> 15
        len <= 7 -> 11
        len <= 9 -> 9
        else -> 8
    }
    return sp.sp
}

// ─────────────────────────── Provider catalog screen ───────────────────────────

/**
 * Per-provider catalog: shelf rows (Movies, Series, New & Upcoming, genres)
 * that fill in progressively while TMDB matches resolve. "See All" opens a
 * grid that keeps loading more titles as the user scrolls towards its end.
 *
 * Tapping an item follows the exact same path as every other row in the app:
 * `selectMedia → Routes.TMDB_DETAILS` → season/episode selector for series →
 * addon source selection → playback. No provider stream URLs are involved.
 */
@Composable
fun ProviderCatalogScreen(
    viewModel: TmdbViewModel,
    navController: NavController
) {
    val context = LocalContext.current
    val provider = viewModel.selectedProvider.collectAsState().value
    val rows by viewModel.providerRows.collectAsState()
    val loading by viewModel.providerLoading.collectAsState()
    val loadingMore by viewModel.providerLoadingMore.collectAsState()
    val hasMore by viewModel.providerHasMore.collectAsState()
    val pageRevision by viewModel.providerPageRevision.collectAsState()
    val pageError by viewModel.providerPageError.collectAsState()

    if (provider == null) {
        LaunchedEffect(Unit) { navController.popBackStack() }
        return
    }
    val p = provider

    LaunchedEffect(p.id) {
        viewModel.loadProviderCatalog(context)
    }

    // "See All" state: the opened row is HELD, so the grid can never close on
    // its own — even if a rail's key were to disappear from `rows` (e.g. genre
    // rails re-sorting). While the row exists it is kept fresh from `rows`.
    var openRowKey by rememberSaveable { mutableStateOf<String?>(null) }
    var heldRow by remember { mutableStateOf<CatalogRow?>(null) }
    val latestRow = remember(rows, openRowKey) {
        openRowKey?.let { key -> rows.firstOrNull { it.key == key } }
    }
    LaunchedEffect(latestRow) { if (latestRow != null) heldRow = latestRow }
    val activeRow = if (openRowKey != null) latestRow ?: heldRow else null
    val closeSeeAll = {
        openRowKey = null
        heldRow = null
    }
    BackHandler(enabled = openRowKey != null) { closeSeeAll() }

    val handleItemClick: (TmdbMedia) -> Unit = { media ->
        viewModel.selectMedia(media)
        navController.navigate(Routes.TMDB_DETAILS) { launchSingleTop = true }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PlayzAppGlassBrush)
    ) {
        AppTopBar(
            title = activeRow?.title ?: p.name,
            onBack = {
                if (openRowKey != null) {
                    closeSeeAll()
                } else {
                    navController.popBackStack()
                }
            }
        )

        if (activeRow == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(p.gradStart).copy(alpha = 0.34f), Color(p.gradEnd).copy(alpha = 0.16f))
                        )
                    )
                    .border(1.dp, PlayzCardStroke, RoundedCornerShape(22.dp))
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "EXPLORE COLLECTION",
                        color = PlayzPrimary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.4.sp
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = p.name,
                        color = PlayzTextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${rows.size} curated collections  ·  Movies & Series",
                        color = PlayzTextSecondary,
                        fontSize = 12.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(PlayzPrimary),
                    contentAlignment = Alignment.Center
                ) {
                    Text("▶", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }

        when {
            activeRow != null -> ProviderSeeAllGrid(
                items = activeRow.fullItems.ifEmpty { activeRow.items },
                isLoading = loading || loadingMore,
                hasMore = hasMore,
                pageRevision = pageRevision,
                pageError = pageError,
                onScrollNearEnd = { viewModel.loadMoreProviderCatalog(context) },
                onRetry = { viewModel.loadMoreProviderCatalog(context, retry = true) },
                onClick = handleItemClick
            )

            loading && rows.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = PlayzPrimary)
                }
            }

            rows.isEmpty() -> {
                EmptyState(
                    title = "${p.name} catalog unavailable",
                    message = "Could not load ${p.name} right now. Check your connection and try again.",
                    actionLabel = "Retry",
                    onAction = { viewModel.loadProviderCatalog(context) }
                )
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp)
                ) {
                    rows.forEach { row ->
                        item(key = row.key) {
                            ProviderShelf(
                                row = row,
                                onSeeAll = {
                                    openRowKey = row.key
                                    heldRow = row
                                },
                                onClick = handleItemClick
                            )
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProviderShelf(
    row: CatalogRow,
    onSeeAll: () -> Unit,
    onClick: (TmdbMedia) -> Unit
) {
    Column {
        SectionHeader(
            title = row.title,
            actionLabel = "See All",
            onAction = onSeeAll
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            lazyItems(row.items.take(20), key = { media -> "${media.media_type}_${media.id}" }) { media ->
                PosterCard(
                    title = media.displayTitle,
                    imageUrl = media.posterUrlCompact.ifEmpty { media.posterUrl },
                    rating = media.vote_average?.takeIf { it > 0 }
                        ?.let { String.format(Locale.US, "%.1f", it) },
                    modifier = Modifier.width(128.dp),
                    onClick = { onClick(media) }
                )
            }
        }
    }
}

@Composable
private fun ProviderSeeAllGrid(
    items: List<TmdbMedia>,
    isLoading: Boolean,
    hasMore: Boolean,
    pageRevision: Long,
    pageError: Boolean,
    onScrollNearEnd: () -> Unit,
    onRetry: () -> Unit,
    onClick: (TmdbMedia) -> Unit
) {
    val gridState = rememberLazyGridState()
    val currentCount by rememberUpdatedState(items.size)
    val currentLoading by rememberUpdatedState(isLoading)
    val currentHasMore by rememberUpdatedState(hasMore)
    val currentPageError by rememberUpdatedState(pageError)
    val currentPageRevision by rememberUpdatedState(pageRevision)
    val requestNext by rememberUpdatedState(onScrollNearEnd)

    // Observe the viewport *and* request completion. A page may add nothing to
    // this particular genre, or finish while the viewport hasn't moved. In
    // either case a new revision rechecks the end and continues automatically.
    LaunchedEffect(gridState) {
        watchProviderPagination(
            snapshotFlow {
                val count = currentCount
                val lastPoster = gridState.layoutInfo.visibleItemsInfo
                    .lastOrNull { it.index < count }?.index ?: -1
                ProviderPaginationSnapshot(
                    itemCount = count,
                    lastVisibleIndex = lastPoster,
                    hasMore = currentHasMore,
                    isLoading = currentLoading,
                    hasError = currentPageError,
                    pageRevision = currentPageRevision
                )
            }
        ) { requestNext() }
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 110.dp),
        state = gridState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 12.dp,
            end = 12.dp,
            top = 12.dp,
            bottom = 24.dp
        ),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(items, key = { media -> "${media.media_type}_${media.id}" }) { media ->
            PosterCard(
                title = media.displayTitle,
                imageUrl = media.posterUrlCompact.ifEmpty { media.posterUrl },
                rating = media.vote_average?.takeIf { it > 0 }
                    ?.let { String.format(Locale.US, "%.1f", it) },
                onClick = { onClick(media) }
            )
        }
        item(key = "grid_footer", span = { GridItemSpan(maxLineSpan) }) {
            ProviderGridFooter(
                count = items.size,
                isLoading = isLoading,
                hasMore = hasMore,
                hasError = pageError,
                onRetry = onRetry
            )
        }
    }
}

/** A centered, word-free loading indicator; no distracting scroll prompt. */
@Composable
private fun ProviderGridFooter(
    count: Int,
    isLoading: Boolean,
    hasMore: Boolean,
    hasError: Boolean,
    onRetry: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 8.dp)
            .height(52.dp),
        contentAlignment = Alignment.Center
    ) {
        when {
            isLoading -> {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(PlayzPrimary.copy(alpha = 0.08f))
                        .border(1.dp, PlayzPrimary.copy(alpha = 0.20f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .size(19.dp)
                            .semantics { contentDescription = "Loading titles" },
                        strokeWidth = 2.dp,
                        color = PlayzPrimary
                    )
                }
            }
            hasError -> {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(22.dp))
                        .background(PlayzPrimary.copy(alpha = 0.10f))
                        .border(1.dp, PlayzPrimary.copy(alpha = 0.25f), RoundedCornerShape(22.dp))
                        .clickable(onClick = onRetry)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("↻", color = PlayzPrimary, fontSize = 16.sp)
                    Text("Try again", color = PlayzTextPrimary, fontSize = 12.sp)
                }
            }
            !hasMore -> {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(6.dp).clip(CircleShape)
                            .background(PlayzPrimary.copy(alpha = 0.7f))
                    )
                    Text("$count titles", color = PlayzTextSecondary, fontSize = 12.sp)
                }
            }
        }
    }
}