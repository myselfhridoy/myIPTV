package com.streambd.iptv.ui.screens.vod

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.streambd.iptv.data.models.StreamSource
import com.streambd.iptv.ui.components.EqualizerBars
import com.streambd.iptv.ui.components.FocusSurface
import com.streambd.iptv.ui.components.GlassPillButton
import com.streambd.iptv.ui.components.LiveBadge
import com.streambd.iptv.ui.components.liquidGlass
import com.streambd.iptv.ui.theme.GlassBorderBrush
import com.streambd.iptv.ui.theme.GlassFillBright
import com.streambd.iptv.ui.theme.GlassFillSubtle
import com.streambd.iptv.ui.theme.LogoTileBase
import com.streambd.iptv.ui.theme.LogoTileFocused
import com.streambd.iptv.ui.theme.ObsidianBackground
import com.streambd.iptv.ui.theme.SemanticRating
import com.streambd.iptv.ui.theme.SemanticSuccess
import com.streambd.iptv.ui.theme.SemanticWarn
import com.streambd.iptv.ui.theme.TextSecondary

private fun qualityColorFor(quality: String): Color {
    val q = quality.lowercase()
    return when {
        q.contains("4k") || q.contains("2160") -> SemanticRating
        q.contains("1080") || q.contains("fhd") -> SemanticSuccess
        q.contains("cam") -> SemanticWarn
        else -> Color.White
    }
}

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

    Column(
        modifier = modifier
            .background(ObsidianBackground)
            .navigationBarsPadding()
    ) {
        // Frosted Liquid Glass "Now Playing" card with quick actions
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .liquidGlass(shape = RoundedCornerShape(20.dp), containerColor = LogoTileBase)
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Text(
                text = mediaTitle ?: "Now Playing",
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!mediaSubtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = mediaSubtitle,
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (onOpenTracks != null || onFullscreen != null) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onOpenTracks != null) {
                        GlassPillButton(
                            label = "Audio & Subtitles",
                            icon = Icons.Default.Tune,
                            onClick = onOpenTracks
                        )
                    }
                    if (onFullscreen != null) {
                        GlassPillButton(
                            label = "Fullscreen",
                            icon = Icons.Default.Fullscreen,
                            onClick = onFullscreen
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Available Sources",
                color = Color.White,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${streams.size}",
                color = TextSecondary,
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
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Go back and refresh sources.",
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(
                    items = streams,
                    key = { index, s -> "$index|${s.provider}|${s.quality}|${s.url}" }
                ) { index, source ->
                    SourceRow(
                        source = source,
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
    isCurrent: Boolean,
    onClick: () -> Unit
) {
    val qualityColor = qualityColorFor(source.quality)

    FocusSurface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        containerColor = if (isCurrent) GlassFillBright else GlassFillSubtle,
        focusedContainerColor = LogoTileFocused,
        specularBorder = isCurrent,
        glassSheen = isCurrent,
        focusScale = 1f,
        contentAlignment = Alignment.CenterStart,
        propagateMinConstraints = true
    ) { _ ->
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(LogoTileBase)
                    .border(0.7.dp, GlassBorderBrush, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Source,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = source.provider.ifBlank { "Unknown" },
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = source.quality,
                        color = qualityColor,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (!source.type.isNullOrEmpty()) {
                        Text(
                            text = "  ·  ${source.type.uppercase()}",
                            color = TextSecondary,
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
                        color = Color.White,
                        barCount = 3,
                        barWidth = 2.5.dp,
                        maxHeight = 12.dp,
                        minHeight = 3.dp
                    )
                    Text(
                        text = "Playing",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold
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
    val qualityColor = qualityColorFor(stream.quality)

    Column(
        modifier = modifier
            .background(ObsidianBackground)
            .navigationBarsPadding()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(shape = RoundedCornerShape(20.dp), containerColor = LogoTileBase)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LiveBadge()
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stream.provider.ifBlank { "Network Stream" },
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stream.quality,
                    color = qualityColor,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = stream.url,
                color = TextSecondary,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            if (onOpenTracks != null || onFullscreen != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (onOpenTracks != null) {
                        GlassPillButton(
                            label = "Audio & Subtitles",
                            icon = Icons.Default.Tune,
                            onClick = onOpenTracks
                        )
                    }
                    if (onFullscreen != null) {
                        GlassPillButton(
                            label = "Fullscreen",
                            icon = Icons.Default.Fullscreen,
                            onClick = onFullscreen
                        )
                    }
                }
            }
        }

        Text(
            text = "To play a different URL, go back and edit the stream address.",
            color = TextSecondary,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}
