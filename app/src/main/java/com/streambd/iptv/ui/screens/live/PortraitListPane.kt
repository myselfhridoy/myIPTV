package com.streambd.iptv.ui.screens.live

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dns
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.streambd.iptv.ui.components.EqualizerBars
import com.streambd.iptv.ui.components.FocusSurface
import com.streambd.iptv.ui.components.ImageSizeHint
import com.streambd.iptv.ui.components.LiveBadge
import com.streambd.iptv.ui.components.RemoteImage
import com.streambd.iptv.ui.theme.FlixooBar
import com.streambd.iptv.ui.theme.FlixooBlack
import com.streambd.iptv.ui.theme.FlixooDivider
import com.streambd.iptv.ui.theme.FlixooGlass16
import com.streambd.iptv.ui.theme.FlixooGlass20
import com.streambd.iptv.ui.theme.FlixooPrimary
import com.streambd.iptv.ui.theme.FlixooSurface
import com.streambd.iptv.ui.theme.FlixooWhiteCard
import com.streambd.iptv.ui.viewmodels.PlayerListEntry

/**
 * Exact Flixoo `LiveTvPlayerScreen` Below-Video Pane (`live_tv_player_screen.dart`):
 *  • Pure `#000000` canvas
 *  • Flixoo `● LIVE` (`#D50055`) badge + compact Quality pill (ZERO duplicate Fullscreen!)
 *  • Bold white channel name + crisp `#FFFFFF` mini logo tile
 *  • Signature Flixoo **Inline Horizontal Server Pills** (`#D50055` active / `white 20%` inactive)
 *    so users can switch servers in ONE TAP without opening any popup!
 *  • Crisp white-logo channel switcher list below with `#D50055` active accent
 */
@Composable
fun PortraitListPane(
    heading: String,
    entries: List<PlayerListEntry>,
    currentKey: String?,
    fallbackTitle: String,
    fallbackSubtitle: String?,
    onSelect: (PlayerListEntry) -> Unit,
    modifier: Modifier = Modifier,
    hasSources: Boolean = false,
    onOpenSources: (() -> Unit)? = null,
    onOpenTracks: (() -> Unit)? = null,
    @Suppress("UNUSED_PARAMETER") onFullscreen: (() -> Unit)? = null,
    sources: Map<String, String> = emptyMap(),
    currentSourceUrl: String? = null,
    onSelectSource: ((String) -> Unit)? = null
) {
    val currentIndex = remember(currentKey, entries) {
        entries.indexOfFirst { it.key == currentKey }
    }
    val current = entries.getOrNull(currentIndex)
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = (currentIndex - 1).coerceAtLeast(0)
    )
    LaunchedEffect(currentIndex) {
        if (currentIndex >= 0) listState.animateScrollToItem((currentIndex - 1).coerceAtLeast(0))
    }

    val sourceList = remember(sources) { sources.entries.toList() }

    Column(
        modifier = modifier
            .background(FlixooBlack)
            .navigationBarsPadding()
    ) {
        // 1. Exact Flixoo Live Info + Inline Server Chips Block
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            // Top badge row: `● LIVE` on left + compact `Quality` pill on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (current?.live != false) {
                    LiveBadge()
                    Spacer(Modifier.width(8.dp))
                }
                val sub = current?.subtitle ?: fallbackSubtitle
                if (!sub.isNullOrBlank()) {
                    Text(
                        text = sub,
                        color = Color.White.copy(alpha = 0.56f),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }

                if (onOpenTracks != null) {
                    Spacer(Modifier.width(8.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(FlixooGlass16)
                            .clickable(onClick = onOpenTracks)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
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
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Channel logo + Bold Title
            Row(verticalAlignment = Alignment.CenterVertically) {
                val logoUrl = current?.imageUrl
                if (!logoUrl.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(FlixooWhiteCard),
                        contentAlignment = Alignment.Center
                    ) {
                        RemoteImage(
                            url = logoUrl,
                            label = current.title,
                            contentScale = ContentScale.Fit,
                            sizeHint = ImageSizeHint.Logo,
                            describe = false,
                            fallbackColor = Color(0xFF1F1F24),
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(5.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                }
                Text(
                    text = current?.title ?: fallbackTitle,
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            // Exact Flixoo Inline Horizontal Server Switcher Chips
            if (sourceList.isNotEmpty() && onSelectSource != null) {
                Spacer(Modifier.height(14.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(sourceList, key = { "${it.key}|${it.value}" }) { (label, url) ->
                        val isActive = url == currentSourceUrl
                        Box(
                            modifier = Modifier
                                .height(38.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isActive) FlixooPrimary else FlixooGlass20)
                                .clickable { onSelectSource(url) }
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            } else if (hasSources && onOpenSources != null) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(FlixooPrimary)
                        .clickable(onClick = onOpenSources)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Dns,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Switch Source",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        HorizontalDivider(
            color = FlixooDivider,
            thickness = 0.8.dp,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        // 2. Channel List Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = heading,
                color = Color.White,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "${entries.size} channels",
                color = FlixooPrimary,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium
            )
        }

        // 3. Flixoo Related / Playlist Channels List
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(
                items = entries,
                key = { idx, e -> "$idx|${e.key}" }
            ) { _, entry ->
                FlixooPortraitChannelRow(
                    entry = entry,
                    isCurrent = entry.key == currentKey,
                    onClick = { onSelect(entry) }
                )
            }
        }
    }
}

@Composable
private fun FlixooPortraitChannelRow(
    entry: PlayerListEntry,
    isCurrent: Boolean,
    onClick: () -> Unit
) {
    val rowShape = RoundedCornerShape(8.dp)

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
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Crisp white Flixoo channel tile
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(FlixooWhiteCard),
                contentAlignment = Alignment.Center
            ) {
                RemoteImage(
                    url = entry.imageUrl,
                    label = entry.title,
                    contentScale = ContentScale.Fit,
                    sizeHint = ImageSizeHint.Logo,
                    describe = false,
                    fallbackColor = Color(0xFF1F1F24),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(5.dp)
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!entry.subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = entry.subtitle,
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
            } else if (entry.live) {
                LiveBadge()
            }
        }
    }
}
