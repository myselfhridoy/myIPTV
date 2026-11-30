package com.streambd.iptv.ui.screens.vod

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Source
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.HorizontalDivider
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
import com.streambd.iptv.ui.theme.FlixooBar
import com.streambd.iptv.ui.theme.FlixooBlack
import com.streambd.iptv.ui.theme.FlixooDivider
import com.streambd.iptv.ui.theme.FlixooGlass16
import com.streambd.iptv.ui.theme.FlixooGlass20
import com.streambd.iptv.ui.theme.FlixooPrimary
import com.streambd.iptv.ui.theme.FlixooSurface

/**
 * Exact Flixoo Pure Dark Portrait VOD Source Pane:
 *  • Pure `#000000` canvas, ZERO duplicate Fullscreen button
 *  • Bold white movie/episode title + compact `Audio & Subtitles` pill
 *  • Quick Flixoo horizontal `#D50055` server chips + full source list below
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
    @Suppress("UNUSED_PARAMETER") onFullscreen: (() -> Unit)? = null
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
            .background(FlixooBlack)
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = mediaTitle ?: "Now Playing",
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!mediaSubtitle.isNullOrBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = mediaSubtitle,
                            color = Color.White.copy(alpha = 0.56f),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (onOpenTracks != null) {
                    Spacer(Modifier.width(10.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(FlixooGlass16)
                            .clickable(onClick = onOpenTracks)
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Tracks",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // Quick Flixoo horizontal Server switcher strip
            if (streams.size > 1) {
                Spacer(Modifier.height(12.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(
                        items = streams.take(8),
                        key = { idx, s -> "chip_${idx}_${s.url}" }
                    ) { idx, stream ->
                        val isActive = idx == currentIndex
                        Box(
                            modifier = Modifier
                                .height(36.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isActive) FlixooPrimary else FlixooGlass20)
                                .clickable { onSelectStream(stream) }
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Server ${idx + 1}",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(
            color = FlixooDivider,
            thickness = 0.8.dp,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Available Servers",
                color = Color.White,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "${streams.size} sources",
                color = FlixooPrimary,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium
            )
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(
                items = streams,
                key = { index, s -> "$index|${s.url}" }
            ) { index, stream ->
                FlixooVodSourceRow(
                    stream = stream,
                    index = index,
                    isCurrent = index == currentIndex,
                    onClick = { onSelectStream(stream) }
                )
            }
        }
    }
}

@Composable
private fun FlixooVodSourceRow(
    stream: StreamSource,
    index: Int,
    isCurrent: Boolean,
    onClick: () -> Unit
) {
    val rowShape = RoundedCornerShape(8.dp)
    val providerTitle = stream.provider.ifBlank { "Server ${index + 1}" }
    val qualityText = stream.quality.ifBlank { "Auto" }

    FocusSurface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isCurrent) Modifier.border(1.dp, FlixooPrimary, rowShape)
                else Modifier
            ),
        shape = rowShape,
        containerColor = if (isCurrent) FlixooPrimary.copy(alpha = 0.14f) else FlixooSurface,
        focusedContainerColor = FlixooBar,
        contentAlignment = Alignment.CenterStart,
        propagateMinConstraints = true
    ) { _ ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (isCurrent) FlixooPrimary else FlixooGlass16),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Source,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = providerTitle,
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val typeLabel = stream.type?.trim()?.takeIf { it.isNotEmpty() }
                if (typeLabel != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = typeLabel.uppercase(),
                        color = Color.White.copy(alpha = 0.55f),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            if (isCurrent) {
                EqualizerBars(color = FlixooPrimary)
                Spacer(Modifier.width(8.dp))
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (isCurrent) FlixooPrimary else FlixooGlass20)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = qualityText,
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * Clean Flixoo Portrait Stream Info Pane for direct network URLs.
 */
@Composable
fun PortraitStreamInfoPane(
    stream: StreamSource,
    modifier: Modifier = Modifier,
    onOpenTracks: (() -> Unit)? = null,
    @Suppress("UNUSED_PARAMETER") onFullscreen: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .background(FlixooBlack)
            .navigationBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(FlixooSurface)
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stream.provider.ifBlank { "Network Stream" },
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (stream.quality.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stream.quality,
                            color = Color.White.copy(alpha = 0.6f),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                if (onOpenTracks != null) {
                    Spacer(Modifier.width(10.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(FlixooPrimary)
                            .clickable(onClick = onOpenTracks)
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Quality",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(FlixooSurface)
                .padding(16.dp)
        ) {
            Text(
                text = "Stream URL",
                color = Color.White.copy(alpha = 0.56f),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stream.url,
                color = Color.White,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
