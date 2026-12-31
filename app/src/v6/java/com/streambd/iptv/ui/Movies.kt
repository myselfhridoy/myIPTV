package com.streambd.iptv.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.streambd.iptv.data.MediaDetail
import com.streambd.iptv.data.MediaItem
import com.streambd.iptv.data.fetchMediaDetail
import com.streambd.iptv.data.fetchTrending
import com.streambd.iptv.data.searchTmdb
import com.streambd.iptv.ui.theme.StreamPlayColors
import kotlinx.coroutines.delay

// Movies / Series / Search / Detail, backed by TMDB with the user's own
// API key (entered in My Stuff). No key ships with the app.

private sealed interface MoviesState {
    data object NoKey : MoviesState
    data object Loading : MoviesState
    data class Error(val message: String) : MoviesState
    data class Content(
        val movies: List<MediaItem>,
        val series: List<MediaItem>
    ) : MoviesState
}

@Composable
fun MoviesTab(
    apiKey: String,
    onOpenDetail: (MediaItem) -> Unit,
    onGoMyStuff: () -> Unit
) {
    var state by remember(apiKey) {
        mutableStateOf<MoviesState>(
            if (apiKey.isBlank()) MoviesState.NoKey else MoviesState.Loading
        )
    }
    var reloadTick by remember { mutableStateOf(0) }

    LaunchedEffect(apiKey, reloadTick) {
        if (apiKey.isBlank()) {
            state = MoviesState.NoKey
            return@LaunchedEffect
        }
        state = MoviesState.Loading
        state = try {
            val (movies, series) = fetchTrending(apiKey)
            MoviesState.Content(movies, series)
        } catch (e: Exception) {
            MoviesState.Error(e.message ?: "Network error")
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "Movies / Series",
            style = MaterialTheme.typography.headlineSmall,
            color = StreamPlayColors.OnSurface,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp)
        )
        when (val current = state) {
            MoviesState.NoKey -> NoKeyState(onGoMyStuff)
            MoviesState.Loading -> MoviesSkeleton()
            is MoviesState.Error -> ErrorState(current.message) { reloadTick++ }
            is MoviesState.Content -> {
                if (current.movies.isEmpty() && current.series.isEmpty()) {
                    EmptyState("এখন কিছু পাওয়া যাচ্ছে না।")
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        if (current.movies.isNotEmpty()) {
                            item {
                                MediaRail("Trending Movies", current.movies, onOpenDetail)
                            }
                        }
                        if (current.series.isNotEmpty()) {
                            item {
                                MediaRail("Trending Series", current.series, onOpenDetail)
                            }
                        }
                    }
                }
            }
        }
    }
}

private sealed interface SearchState {
    data object Idle : SearchState
    data object Loading : SearchState
    data class Error(val message: String) : SearchState
    data class Content(val results: List<MediaItem>) : SearchState
}

@Composable
fun SearchTab(
    apiKey: String,
    onOpenDetail: (MediaItem) -> Unit,
    onGoMyStuff: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var state by remember { mutableStateOf<SearchState>(SearchState.Idle) }
    var retryTick by remember { mutableStateOf(0) }

    // Debounce: only search after typing pauses.
    LaunchedEffect(query, apiKey, retryTick) {
        val trimmed = query.trim()
        if (trimmed.isEmpty() || apiKey.isBlank()) {
            state = SearchState.Idle
            return@LaunchedEffect
        }
        delay(350)
        state = SearchState.Loading
        state = try {
            SearchState.Content(searchTmdb(apiKey, trimmed))
        } catch (e: Exception) {
            SearchState.Error(e.message ?: "Network error")
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "Search",
            style = MaterialTheme.typography.headlineSmall,
            color = StreamPlayColors.OnSurface,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp)
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search movies and shows") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        )
        when {
            apiKey.isBlank() -> NoKeyState(onGoMyStuff)
            else -> when (val current = state) {
                SearchState.Idle -> EmptyState("নাম লিখে খোঁজো — movie আর series দুটোই আসবে।")
                SearchState.Loading -> MoviesSkeleton()
                is SearchState.Error -> ErrorState(current.message) { retryTick++ }
                is SearchState.Content -> {
                    if (current.results.isEmpty()) {
                        EmptyState("“${query.trim()}” দিয়ে কিছু পাওয়া যায়নি।")
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            contentPadding = PaddingValues(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            items(current.results, key = { it.key }) { item ->
                                MediaPosterCard(item, onClick = { onOpenDetail(item) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MediaDetailScreen(
    item: MediaItem,
    apiKey: String,
    inMyList: Boolean,
    onToggleMyList: (MediaItem) -> Unit,
    onBack: () -> Unit
) {
    var detail by remember(item.key) { mutableStateOf<MediaDetail?>(null) }
    var detailError by remember(item.key) { mutableStateOf<String?>(null) }

    LaunchedEffect(item.key, apiKey) {
        if (apiKey.isBlank()) return@LaunchedEffect
        try {
            detail = fetchMediaDetail(apiKey, item)
        } catch (e: Exception) {
            detailError = e.message
        }
    }

    val shown = detail?.item ?: item
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(StreamPlayColors.SurfaceVariant)
            ) {
                if (shown.backdropUrl != null) {
                    AsyncImage(
                        model = shown.backdropUrl,
                        contentDescription = shown.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, StreamPlayColors.Background)
                            )
                        )
                )
                Text(
                    text = "‹ Back",
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .clickable { onBack() }
                        .padding(16.dp)
                )
            }
        }
        item {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = shown.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = StreamPlayColors.OnSurface
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (shown.rating > 0) {
                        Icon(
                            Icons.Filled.Star,
                            contentDescription = null,
                            tint = StreamPlayColors.Primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = String.format("%.1f", shown.rating),
                            style = MaterialTheme.typography.labelSmall,
                            color = StreamPlayColors.OnSurface
                        )
                    }
                    Text(
                        text = listOf(shown.year, shown.typeLabel, detail?.runtimeText)
                            .filter { !it.isNullOrBlank() }
                            .joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = StreamPlayColors.OnSurfaceVariant
                    )
                }
                val genres = detail?.genres.orEmpty()
                if (genres.isNotEmpty()) {
                    Text(
                        text = genres.joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = StreamPlayColors.OnSurfaceVariant
                    )
                }
                Button(
                    onClick = { onToggleMyList(shown) },
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (inMyList) StreamPlayColors.SurfaceVariant
                        else StreamPlayColors.Primary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        if (inMyList) Icons.Filled.Bookmark
                        else Icons.Filled.BookmarkBorder,
                        contentDescription = null
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(if (inMyList) "My List থেকে সরাও" else "My List-এ যোগ করো")
                }
                if (shown.overview.isNotBlank()) {
                    Text(
                        text = shown.overview,
                        style = MaterialTheme.typography.bodyMedium,
                        color = StreamPlayColors.OnSurface
                    )
                }
                if (detailError != null) {
                    Text(
                        text = "বিস্তারিত লোড হয়নি: $detailError",
                        style = MaterialTheme.typography.labelSmall,
                        color = StreamPlayColors.OnSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun MediaRail(
    title: String,
    items: List<MediaItem>,
    onOpenDetail: (MediaItem) -> Unit
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = StreamPlayColors.OnSurface,
            modifier = Modifier.padding(start = 16.dp, bottom = 12.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(items, key = { it.key }) { item ->
                MediaPosterCard(
                    item,
                    modifier = Modifier.width(104.dp),
                    onClick = { onOpenDetail(item) }
                )
            }
        }
    }
}

@Composable
fun MediaPosterCard(
    item: MediaItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(modifier = modifier.clickable { onClick() }) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(12.dp))
                .background(StreamPlayColors.SurfaceVariant)
        ) {
            if (item.posterUrl != null) {
                AsyncImage(
                    model = item.posterUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = StreamPlayColors.OnSurface,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.bodyMedium,
            color = StreamPlayColors.OnSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (item.rating > 0) {
                Icon(
                    Icons.Filled.Star,
                    contentDescription = null,
                    tint = StreamPlayColors.Primary,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = String.format("%.1f", item.rating),
                    style = MaterialTheme.typography.labelSmall,
                    color = StreamPlayColors.OnSurfaceVariant
                )
            }
            Text(
                text = listOf(item.year, item.typeLabel)
                    .filter { it.isNotBlank() }.joinToString(" • "),
                style = MaterialTheme.typography.labelSmall,
                color = StreamPlayColors.OnSurfaceVariant
            )
        }
    }
}

@Composable
private fun NoKeyState(onGoMyStuff: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "TMDB API key লাগবে",
            style = MaterialTheme.typography.titleMedium,
            color = StreamPlayColors.OnSurface
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Movies, Series আর Search-এর তথ্য TMDB থেকে আসে। " +
                "নিজের TMDB API key My Stuff ট্যাবে বসালেই এখানে trending দেখাবে।",
            style = MaterialTheme.typography.bodyMedium,
            color = StreamPlayColors.OnSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onGoMyStuff,
            shape = RoundedCornerShape(24.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = StreamPlayColors.Primary,
                contentColor = Color.White
            )
        ) {
            Text("My Stuff-এ key বসাও")
        }
    }
}

@Composable
private fun ErrorState(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = StreamPlayColors.OnSurface
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onRetry,
            shape = RoundedCornerShape(24.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = StreamPlayColors.Primary,
                contentColor = Color.White
            )
        ) {
            Text("আবার চেষ্টা")
        }
    }
}

@Composable
private fun EmptyState(message: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = StreamPlayColors.OnSurfaceVariant
        )
    }
}

@Composable
private fun MoviesSkeleton() {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(700),
            repeatMode = RepeatMode.Reverse
        ),
        label = "skeletonAlpha"
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .alpha(alpha),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        repeat(2) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(width = 140.dp, height = 18.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(StreamPlayColors.SurfaceVariant)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    repeat(3) {
                        Box(
                            modifier = Modifier
                                .size(width = 104.dp, height = 156.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(StreamPlayColors.SurfaceVariant)
                        )
                    }
                }
            }
        }
    }
}
