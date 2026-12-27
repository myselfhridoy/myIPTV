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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.streambd.iptv.data.Channel
import com.streambd.iptv.ui.theme.StreamPlayColors

sealed interface LiveState {
    data object Loading : LiveState
    data class Error(val message: String) : LiveState
    data class Content(val channels: List<Channel>) : LiveState
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveTvScreen(
    state: LiveState,
    onRetry: () -> Unit,
    onPlay: (Channel) -> Unit,
    onAddPlaylist: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var group by remember { mutableStateOf<String?>(null) }
    var noStream by remember { mutableStateOf<Channel?>(null) }

    Column(Modifier.fillMaxSize()) {
        Text("Live TV", style = MaterialTheme.typography.headlineSmall,
            color = StreamPlayColors.OnSurface, modifier = Modifier.padding(16.dp))
        OutlinedTextField(
            value = query, onValueChange = { query = it }, singleLine = true,
            placeholder = { Text("Search channels") },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        )
        Spacer(Modifier.height(12.dp))
        when (state) {
            LiveState.Loading -> LazyVerticalGrid(
                columns = GridCells.Fixed(3), contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(12) {
                    Box(Modifier.aspectRatio(1f).clip(RoundedCornerShape(12.dp))
                        .background(StreamPlayColors.SurfaceVariant))
                }
            }
            is LiveState.Error -> Column(
                Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Channels load হয়নি", style = MaterialTheme.typography.titleMedium,
                    color = StreamPlayColors.OnSurface)
                Text(state.message, style = MaterialTheme.typography.bodyMedium,
                    color = StreamPlayColors.OnSurfaceVariant)
                Spacer(Modifier.height(16.dp))
                Button(onClick = onRetry, shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StreamPlayColors.Primary)) {
                    Text("আবার চেষ্টা", color = Color.White)
                }
            }
            is LiveState.Content -> {
                val groups = remember(state.channels) { state.channels.map { it.group }.distinct() }
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(selected = group == null, onClick = { group = null },
                            label = { Text("All") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = StreamPlayColors.Primary,
                                selectedLabelColor = Color.White))
                    }
                    items(groups) { g ->
                        FilterChip(selected = group == g, onClick = { group = g },
                            label = { Text(g) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = StreamPlayColors.Primary,
                                selectedLabelColor = Color.White))
                    }
                }
                Spacer(Modifier.height(12.dp))
                val filtered = state.channels.filter {
                    (group == null || it.group == group) &&
                    (query.isBlank() || it.name.contains(query, true) ||
                        it.keywords.any { k -> k.contains(query, true) })
                }
                if (filtered.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("কোনো channel পাওয়া যায়নি",
                            color = StreamPlayColors.OnSurfaceVariant)
                    }
                } else LazyVerticalGrid(
                    columns = GridCells.Fixed(3), contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filtered, key = { it.id + it.name }) { ch ->
                        ChannelCard(ch) {
                            if (ch.streamUrl != null) onPlay(ch) else noStream = ch
                        }
                    }
                }
            }
        }
    }
    noStream?.let { ch ->
        AlertDialog(
            onDismissRequest = { noStream = null },
            title = { Text(ch.name) },
            text = { Text("এই channel-এর stream এখনো যোগ হয়নি। My Stuff থেকে নিজের M3U playlist যোগ করলে মিলে যাওয়া channel চলবে।") },
            confirmButton = {
                TextButton(onClick = { noStream = null; onAddPlaylist() }) { Text("Playlist যোগ করি") }
            },
            dismissButton = { TextButton(onClick = { noStream = null }) { Text("বন্ধ") } }
        )
    }
}

@Composable
private fun ChannelCard(channel: Channel, onClick: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(12.dp)).background(StreamPlayColors.Surface)
            .clickable { onClick() }.padding(8.dp)
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1.4f)
            .clip(RoundedCornerShape(8.dp)).background(Color.White),
            contentAlignment = Alignment.Center) {
            if (channel.logo != null) AsyncImage(
                model = channel.logo, contentDescription = channel.name,
                contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(6.dp)
            ) else Text(channel.name.take(2), color = StreamPlayColors.Primary)
            if (channel.streamUrl != null) Box(
                Modifier.align(Alignment.TopStart).clip(RoundedCornerShape(6.dp))
                    .background(StreamPlayColors.Live).padding(horizontal = 6.dp, vertical = 2.dp)
            ) { Text("LIVE", style = MaterialTheme.typography.labelSmall, color = Color.White) }
        }
        Spacer(Modifier.height(6.dp))
        Text(channel.name, style = MaterialTheme.typography.bodyMedium,
            color = StreamPlayColors.OnSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(channel.group, style = MaterialTheme.typography.labelSmall,
            color = StreamPlayColors.OnSurfaceVariant, maxLines = 1)
    }
}

@Composable
fun LivePlayerScreen(channel: Channel, onBack: () -> Unit) {
    val context = LocalContext.current
    var error by remember { mutableStateOf<String?>(null) }
    var retryKey by remember { mutableStateOf(0) }
    val player = remember(channel.streamUrl, retryKey) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(channel.streamUrl ?: ""))
            playWhenReady = true
            prepare()
        }
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(e: PlaybackException) { error = e.message ?: "Playback error" }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener); player.release() }
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { ctx -> PlayerView(ctx).apply { this.player = player; useController = true } },
            update = { it.player = player },
            modifier = Modifier.fillMaxSize()
        )
        Row(Modifier.align(Alignment.TopStart).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("‹ Back", color = Color.White,
                modifier = Modifier.clickable { onBack() }.padding(8.dp))
            Text(channel.name, style = MaterialTheme.typography.titleMedium, color = Color.White)
        }
        error?.let { msg ->
            Column(Modifier.align(Alignment.Center).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Stream চলছে না", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text(msg, style = MaterialTheme.typography.bodyMedium,
                    color = StreamPlayColors.OnSurfaceVariant)
                Button(onClick = { error = null; retryKey++ }, shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StreamPlayColors.Primary)) {
                    Text("আবার চেষ্টা", color = Color.White)
                }
            }
        }
    }
}
