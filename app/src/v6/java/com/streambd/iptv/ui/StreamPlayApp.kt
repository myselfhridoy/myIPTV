package com.streambd.iptv.ui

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.streambd.iptv.data.Channel
import com.streambd.iptv.data.fetchChannels
import com.streambd.iptv.data.fetchPlaylist
import com.streambd.iptv.data.mergeChannels
import com.streambd.iptv.data.savePlaylistUrl
import com.streambd.iptv.data.savedPlaylistUrl
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.streambd.iptv.ui.theme.StreamPlayColors

// StreamPlay v6 scaffold. Placeholder data only - real playlist/TMDB/Jellyfin
// data wiring lands in later sprints. No button here claims real playback yet.

private enum class Tab(val label: String, val icon: ImageVector) {
    Home("Home", Icons.Filled.Home),
    LiveTv("Live TV", Icons.Filled.LiveTv),
    Movies("Movies", Icons.Filled.Movie),
    Search("Search", Icons.Filled.Search),
    MyStuff("My Stuff", Icons.Filled.Person)
}

private sealed interface Screen {
    data object Tabs : Screen
    data class Detail(val title: String) : Screen
    data class Player(val channel: Channel) : Screen
}

@Composable
fun StreamPlayApp() {
    var tab by remember { mutableStateOf(Tab.Home) }
    var screen by remember { mutableStateOf<Screen>(Screen.Tabs) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var liveState by remember { mutableStateOf<LiveState>(LiveState.Loading) }
    var playlistUrl by remember { mutableStateOf(savedPlaylistUrl(context)) }
    var playlistCount by remember { mutableStateOf(0) }

    fun loadLive() {
        liveState = LiveState.Loading
        scope.launch {
            try {
                val catalogue = fetchChannels()
                val playlist = if (playlistUrl.isBlank()) emptyList()
                    else runCatching { fetchPlaylist(playlistUrl) }.getOrDefault(emptyList())
                playlistCount = playlist.size
                liveState = LiveState.Content(mergeChannels(catalogue, playlist))
            } catch (e: Exception) {
                liveState = LiveState.Error(e.message ?: "Network error")
            }
        }
    }
    LaunchedEffect(Unit) { loadLive() }

    when (val current = screen) {
        is Screen.Detail -> DetailScreen(
            title = current.title,
            onPlay = { screen = Screen.Tabs; tab = Tab.LiveTv },
            onBack = { screen = Screen.Tabs }
        )
        is Screen.Player -> LivePlayerScreen(
            channel = current.channel,
            onBack = { screen = Screen.Tabs }
        )
        Screen.Tabs -> Scaffold(
            containerColor = StreamPlayColors.Background,
            bottomBar = {
                NavigationBar(containerColor = StreamPlayColors.Surface) {
                    Tab.entries.forEach { item ->
                        NavigationBarItem(
                            selected = tab == item,
                            onClick = { tab = item },
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = { Text(item.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Color.White,
                                selectedTextColor = StreamPlayColors.OnSurface,
                                indicatorColor = StreamPlayColors.Primary,
                                unselectedIconColor = StreamPlayColors.OnSurfaceVariant,
                                unselectedTextColor = StreamPlayColors.OnSurfaceVariant
                            )
                        )
                    }
                }
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                when (tab) {
                    Tab.Home -> HomeScreen(onOpenDetail = { screen = Screen.Detail(it) })
                    Tab.LiveTv -> LiveTvScreen(state = liveState, onRetry = { loadLive() }, onPlay = { screen = Screen.Player(it) }, onAddPlaylist = { tab = Tab.MyStuff })
                    Tab.Movies -> MoviesScreen(onOpenDetail = { screen = Screen.Detail(it) })
                    Tab.Search -> SearchScreen()
                    Tab.MyStuff -> MyStuffScreen(
                        playlistUrl = playlistUrl,
                        playlistCount = playlistCount,
                        onSavePlaylist = { url ->
                            playlistUrl = url; savePlaylistUrl(context, url); loadLive()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(onOpenDetail: (String) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Text(
                text = "StreamPlay",
                style = MaterialTheme.typography.headlineSmall,
                color = StreamPlayColors.OnSurface,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp)
            )
        }
        item { HeroBanner(onPlay = { onOpenDetail("Night Harbor") }) }
        item {
            SectionTitle("Continue Watching")
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(listOf("Deep Field", "River Line", "Night Harbor")) { title ->
                    Column(modifier = Modifier.clickable { onOpenDetail(title) }) {
                        PlaceholderArt(
                            label = title,
                            modifier = Modifier
                                .size(width = 160.dp, height = 90.dp)
                        )
                        Spacer(Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .size(width = 160.dp, height = 4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(StreamPlayColors.SurfaceVariant)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 96.dp, height = 4.dp)
                                    .background(StreamPlayColors.Primary)
                            )
                        }
                    }
                }
            }
        }
        item {
            SectionTitle("Live Now")
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(listOf("News 24", "Sports One", "Music Box")) { name ->
                    Box(
                        modifier = Modifier
                            .size(width = 104.dp, height = 72.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(StreamPlayColors.Surface)
                            .clickable { onOpenDetail(name) }
                            .padding(8.dp)
                    ) {
                        LiveBadge(modifier = Modifier.align(Alignment.TopStart))
                        Text(
                            text = name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = StreamPlayColors.OnSurface,
                            modifier = Modifier.align(Alignment.BottomStart)
                        )
                    }
                }
            }
        }
        item {
            SectionTitle("Trending Movies")
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(listOf("Ember", "Low Tide", "Orbit", "Night Harbor")) { title ->
                    PosterCard(title = title, onClick = { onOpenDetail(title) })
                }
            }
        }
    }
}

@Composable
private fun HeroBanner(onPlay: () -> Unit) {
    Box(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .height(190.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.verticalGradient(
                    listOf(StreamPlayColors.Primary, StreamPlayColors.Surface)
                )
            )
            .padding(16.dp)
    ) {
        Column(modifier = Modifier.align(Alignment.BottomStart)) {
            Text(
                text = "Night Harbor",
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White
            )
            Text(
                text = "Thriller • Series • 2 seasons",
                style = MaterialTheme.typography.labelSmall,
                color = StreamPlayColors.OnSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onPlay,
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = StreamPlayColors.Primary,
                    contentColor = Color.White
                )
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Text("Play")
            }
        }
    }
}

@Composable
private fun MoviesScreen(onOpenDetail: (String) -> Unit) {
    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader("Movies / Series")
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(listOf("Ember", "Low Tide", "Orbit", "Night Harbor", "Deep Field", "River Line")) { title ->
                PosterCard(title = title, onClick = { onOpenDetail(title) })
            }
        }
    }
}

@Composable
private fun SearchScreen() {
    var query by remember { mutableStateOf("") }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ScreenHeader("Search")
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search movies, shows, channels") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = "Recent searches and trending will appear here.",
            style = MaterialTheme.typography.bodyMedium,
            color = StreamPlayColors.OnSurfaceVariant
        )
    }
}

@Composable
private fun MyStuffScreen(playlistUrl: String, playlistCount: Int, onSavePlaylist: (String) -> Unit) {
    var url by remember(playlistUrl) { mutableStateOf(playlistUrl) }
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenHeader("My Stuff")
        Text("আমার M3U Playlist", style = MaterialTheme.typography.titleMedium,
            color = StreamPlayColors.OnSurface)
        Text(
            if (playlistUrl.isBlank()) "নিজের playlist URL যোগ করলে Live TV channel গুলো চলবে।"
            else "Playlist থেকে $playlistCount টা channel পাওয়া গেছে।",
            style = MaterialTheme.typography.bodyMedium,
            color = StreamPlayColors.OnSurfaceVariant
        )
        OutlinedTextField(
            value = url, onValueChange = { url = it }, singleLine = true,
            placeholder = { Text("https://example.com/playlist.m3u") },
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { onSavePlaylist(url.trim()) }, shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = StreamPlayColors.Primary)) {
                Text("Save playlist", color = Color.White)
            }
            if (playlistUrl.isNotBlank()) Button(
                onClick = { url = ""; onSavePlaylist("") }, shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = StreamPlayColors.SurfaceVariant)) {
                Text("Remove", color = StreamPlayColors.OnSurface)
            }
        }
        listOf("Watchlist", "History", "Settings").forEach { item ->
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(StreamPlayColors.Surface).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(item, style = MaterialTheme.typography.titleMedium,
                    color = StreamPlayColors.OnSurface)
            }
        }
    }
}

@Composable
private fun DetailScreen(title: String, onPlay: () -> Unit, onBack: () -> Unit) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(
                        Brush.verticalGradient(
                            listOf(StreamPlayColors.SurfaceVariant, StreamPlayColors.Background)
                        )
                    )
                    .padding(16.dp)
            ) {
                Text(
                    text = "‹ Back",
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .clickable { onBack() }
                        .padding(8.dp)
                )
            }
        }
        item {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = StreamPlayColors.OnSurface
                )
                Text(
                    text = "2026 • Movie",
                    style = MaterialTheme.typography.labelSmall,
                    color = StreamPlayColors.OnSurfaceVariant
                )
                Button(
                    onClick = onPlay,
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StreamPlayColors.Primary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Text("Watch Live TV")
                }
                Text(
                    text = "Synopsis, seasons/episodes and More Like This land with real data.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = StreamPlayColors.OnSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ScreenHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.headlineSmall,
        color = StreamPlayColors.OnSurface,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp)
    )
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = StreamPlayColors.OnSurface,
        modifier = Modifier.padding(start = 16.dp, bottom = 12.dp)
    )
}

@Composable
private fun LiveBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(StreamPlayColors.Live)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = "LIVE",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White
        )
    }
}

@Composable
private fun PlaceholderArt(label: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(StreamPlayColors.SurfaceVariant)
            .padding(10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = StreamPlayColors.OnSurface,
            modifier = Modifier.align(Alignment.BottomStart)
        )
    }
}

@Composable
private fun PosterCard(title: String, onClick: () -> Unit) {
    Column(modifier = Modifier.clickable { onClick() }) {
        PlaceholderArt(
            label = title,
            modifier = Modifier
                .size(width = 104.dp, height = 140.dp)
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = StreamPlayColors.OnSurface
        )
    }
}
