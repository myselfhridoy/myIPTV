package com.streambd.iptv.ui.screens.vod

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Source
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.streambd.iptv.data.models.StreamSource
import com.streambd.iptv.ui.components.EqualizerBars
import com.streambd.iptv.ui.components.FocusSurface
import com.streambd.iptv.ui.components.LiveBadge
import com.streambd.iptv.ui.components.M3ConnectedButtonGroup
import com.streambd.iptv.ui.components.M3GroupAction
import com.streambd.iptv.ui.components.M3TonalLabel
import com.streambd.iptv.ui.components.expressiveGroupShape

/**
 * Material 3 Expressive Portrait VOD Source Pane (auto Light & Dark Material You):
 *  • Full-width `M3ConnectedButtonGroup(equalWeights = true)` for `Audio & Subs | Fullscreen`
 *  • Android 16 grouped container source list (`expressiveGroupShape`)
 */
@Composable
fun PortraitSourcePane(
    streams: List<StreamSource>,
    currentStream: StreamSource?,
    mediaTitle: String?,
    mediaSubtitle: String?,
    onSelectStream: (StreamSource) -> Unit,
    modifier: Modifier = Modifier,
    onOpenTracks: (() -> Unit)? = null,
    onFullscreen: (() -> Unit)? = null
) {
    val scheme = MaterialTheme.colorScheme
    val currentIndex = remember(currentStream, streams) {
        if (currentStream == null) -1
        else streams.indexOfFirst {
            it.url == currentStream.url &&
                it.provider == currentStream.provider &&
                it.quality == currentStream.quality
        }
    }
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = (currentIndex - 1).coerceAtLeast(0)
    )
    LaunchedEffect(currentIndex) {
        if (currentIndex >= 0) listState.animateScrollToItem((currentIndex - 1).coerceAtLeast(0))
    }

    val quickActions = buildList {
        if (onOpenTracks != null) {
            add(M3GroupAction("tracks", "Audio & Subs", Icons.Default.Tune, onClick = onOpenTracks))
        }
        if (onFullscreen != null) {
            add(M3GroupAction("fullscreen", "Fullscreen", Icons.Default.Fullscreen, onClick = onFullscreen))
        }
    }

    Column(
        modifier = modifier
            .background(scheme.background)
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(scheme.surfaceContainerLow)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text(
                text = mediaTitle ?: "Now Playing",
                color = scheme.onSurface,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!mediaSubtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = mediaSubtitle,
                    color = scheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (quickActions.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                M3ConnectedButtonGroup(
                    actions = quickActions,
                    equalWeights = true,
                    itemHeight = 40.dp,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Available Sources",
                color = scheme.onBackground,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${streams.size}",
                color = scheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium
            )
        }

        if (streams.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "No sources available",
                    color = scheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Go back and refresh sources.",
                    color = scheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                itemsIndexed(
                    items = streams,
                    key = { index, s -> "$index|${s.provider}|${s.quality}|${s.url}" }
                ) { index, source ->
                    SourceRow(
                        source = source,
                        shape = expressiveGroupShape(index, streams.size),
                        isCurrent = index == currentIndex,
                        onClick = { onSelectStream(source) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SourceRow(
    source: StreamSource,
    shape: Shape,
    isCurrent: Boolean,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val isHighRes = source.quality.contains("4K", ignoreCase = true) ||
        source.quality.contains("2160", ignoreCase = true) ||
        source.quality.contains("1080", ignoreCase = true) ||
        source.quality.contains("FHD", ignoreCase = true)

    FocusSurface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        containerColor = if (isCurrent) scheme.secondaryContainer else scheme.surfaceContainerLow,
        focusedContainerColor = scheme.surfaceContainerHigh,
        focusScale = 1f,
        contentAlignment = Alignment.CenterStart,
        propagateMinConstraints = true
    ) { _ ->
        val fg = if (isCurrent) scheme.onSecondaryContainer else scheme.onSurface
        val sub = if (isCurrent) scheme.onSecondaryContainer.copy(alpha = 0.78f) else scheme.onSurfaceVariant

        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isCurrent) scheme.primaryContainer else scheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Source,
                    contentDescription = null,
                    tint = if (isCurrent) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = source.provider.ifBlank { "Unknown" },
                    color = fg,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    M3TonalLabel(
                        text = source.quality,
                        containerColor = if (isHighRes) scheme.tertiaryContainer else scheme.surfaceContainerHighest,
                        contentColor = if (isHighRes) scheme.onTertiaryContainer else scheme.onSurfaceVariant
                    )
                    if (!source.type.isNullOrEmpty()) {
                        Text(
                            text = source.type.uppercase(),
                            color = sub,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            if (isCurrent) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EqualizerBars(
                        color = scheme.primary,
                        barCount = 3,
                        barWidth = 2.5.dp,
                        maxHeight = 12.dp,
                        minHeight = 3.dp
                    )
                    Text(
                        text = "Playing",
                        color = scheme.primary,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun PortraitStreamInfoPane(
    stream: StreamSource,
    modifier: Modifier = Modifier,
    onOpenTracks: (() -> Unit)? = null,
    onFullscreen: (() -> Unit)? = null
) {
    val scheme = MaterialTheme.colorScheme
    val quickActions = buildList {
        if (onOpenTracks != null) {
            add(M3GroupAction("tracks", "Audio & Subs", Icons.Default.Tune, onClick = onOpenTracks))
        }
        if (onFullscreen != null) {
            add(M3GroupAction("fullscreen", "Fullscreen", Icons.Default.Fullscreen, onClick = onFullscreen))
        }
    }

    Column(
        modifier = modifier
            .background(scheme.background)
            .navigationBarsPadding()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(scheme.surfaceContainerLow)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stream.provider.ifBlank { "Network Stream" },
                    color = scheme.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                M3TonalLabel(
                    text = stream.quality,
                    containerColor = scheme.tertiaryContainer,
                    contentColor = scheme.onTertiaryContainer
                )
                Spacer(Modifier.width(6.dp))
                LiveBadge()
            }

            Text(
                text = stream.url,
                color = scheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            if (quickActions.isNotEmpty()) {
                M3ConnectedButtonGroup(
                    actions = quickActions,
                    equalWeights = true,
                    itemHeight = 40.dp,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Text(
            text = "To play a different URL, go back and edit the stream address.",
            color = scheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}
