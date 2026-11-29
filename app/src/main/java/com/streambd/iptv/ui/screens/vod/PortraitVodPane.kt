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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Source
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
import com.streambd.iptv.ui.components.LiveBadge
import com.streambd.iptv.ui.theme.GraphiteHairline
import com.streambd.iptv.ui.theme.LogoPlateTint
import com.streambd.iptv.ui.theme.SemanticRating
import com.streambd.iptv.ui.theme.SemanticSuccess
import com.streambd.iptv.ui.theme.SemanticWarn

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
    modifier: Modifier = Modifier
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

    Column(modifier = modifier.background(scheme.background)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(scheme.surface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = mediaTitle ?: "Now Playing",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!mediaSubtitle.isNullOrBlank()) {
                    Text(
                        text = mediaSubtitle,
                        color = scheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = GraphiteHairline)

        Text(
            text = "Sources  ·  ${streams.size}",
            color = scheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 6.dp)
        )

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
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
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
    val scheme = MaterialTheme.colorScheme
    val qualityColor = qualityColorFor(source.quality)

    FocusSurface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        containerColor = if (isCurrent) Color.White.copy(alpha = 0.08f) else Color.Transparent,
        focusedContainerColor = scheme.surfaceVariant,
        restingBorderColor = if (isCurrent) Color.White.copy(alpha = 0.22f) else Color.Transparent,
        focusScale = 1f,
        contentAlignment = Alignment.CenterStart,
        propagateMinConstraints = true
    ) { _ ->
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(LogoPlateTint),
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
                    color = if (isCurrent) Color.White else scheme.onSurface,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = source.quality,
                        color = qualityColor,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (!source.type.isNullOrEmpty()) {
                        Text(
                            text = "  ·  ${source.type.uppercase()}",
                            color = scheme.onSurfaceVariant,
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
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val qualityColor = qualityColorFor(stream.quality)

    Column(
        modifier = modifier
            .background(scheme.background)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LiveBadge()
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Stream",
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(Modifier.height(12.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stream.provider.ifBlank { "Custom stream" },
                color = scheme.onSurface,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = stream.quality,
                color = qualityColor,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = stream.url,
            color = scheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(20.dp))
        Text(
            text = "To play a different URL, go back and edit the stream address.",
            color = scheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall
        )
    }
}
