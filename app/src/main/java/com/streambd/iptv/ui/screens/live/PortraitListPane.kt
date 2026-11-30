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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.ui.unit.sp
import com.streambd.iptv.ui.components.EqualizerBars
import com.streambd.iptv.ui.components.FocusSurface
import com.streambd.iptv.ui.components.ImageSizeHint
import com.streambd.iptv.ui.components.LiveBadge
import com.streambd.iptv.ui.components.RemoteImage
import com.streambd.iptv.ui.theme.PlayzAppGlassBrush
import com.streambd.iptv.ui.theme.PlayzCardBg
import com.streambd.iptv.ui.theme.PlayzCardStroke
import com.streambd.iptv.ui.theme.PlayzPrimary
import com.streambd.iptv.ui.theme.PlayzTabActiveGlow
import com.streambd.iptv.ui.theme.PlayzTextPrimary
import com.streambd.iptv.ui.theme.PlayzTextSecondary
import com.streambd.iptv.ui.theme.PlayzToolbar
import com.streambd.iptv.ui.theme.PlayzWhite
import com.streambd.iptv.ui.viewmodels.PlayerListEntry

/**
 * Exact PlayZ TV Portrait Player Below-Video Pane (`activity_player.xml` + `item_link.xml` + `refresh_button_back.xml`):
 *  • Midnight Navy Glass canvas (`PlayzAppGlassBrush`)
 *  • Signature PlayZ TV Server Bar right below video:
 *      - Circular Refresh button (`#121A27` + `#33FFFFFF` stroke)
 *      - Horizontal `7.dp` PlayZ Server Chips (`✓ Server` with `1.5.dp` `#3A5BFE` active stroke!)
 *  • Compact Now-Playing bordered card (`CircleShape` white channel logo + title + Live badge + Quality button;
 *    ZERO duplicate Fullscreen or Sources buttons!)
 *  • Scrollable PlayZ Midnight bordered channels/events list below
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
    onSelectSource: ((String) -> Unit)? = null,
    onRefresh: (() -> Unit)? = null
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
            .background(PlayzAppGlassBrush)
            .navigationBarsPadding()
    ) {
        // 1. Exact PlayZ TV Server Chip Strip + Oval Refresh Button (`activity_player.xml`)
        if (sourceList.isNotEmpty() || onRefresh != null || (hasSources && onOpenSources != null)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PlayzToolbar.copy(alpha = 0.65f))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onRefresh != null) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(PlayzCardBg)
                            .border(1.dp, PlayzCardStroke, CircleShape)
                            .clickable(onClick = onRefresh),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Reload stream",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                }

                if (sourceList.isNotEmpty() && onSelectSource != null) {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(sourceList, key = { "${it.key}|${it.value}" }) { (label, url) ->
                            val isActive = url == currentSourceUrl
                            Row(
                                modifier = Modifier
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(if (isActive) PlayzTabActiveGlow else PlayzCardBg)
                                    .border(
                                        width = if (isActive) 1.5.dp else 1.dp,
                                        color = if (isActive) PlayzPrimary else PlayzCardStroke,
                                        shape = RoundedCornerShape(7.dp)
                                    )
                                    .clickable { onSelectSource(url) }
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                if (isActive) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                }
                                Text(
                                    text = label,
                                    color = PlayzTextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                } else if (hasSources && onOpenSources != null) {
                    Row(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(PlayzTabActiveGlow)
                            .border(1.5.dp, PlayzPrimary, RoundedCornerShape(7.dp))
                            .clickable(onClick = onOpenSources)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Dns,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Switch Server",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            HorizontalDivider(color = PlayzCardStroke, thickness = 0.7.dp)
        }

        // 2. PlayZ Now-Playing Info Banner Card (`item_details_container`)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(PlayzCardBg)
                .border(1.dp, PlayzCardStroke, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val logoUrl = current?.imageUrl
            if (!logoUrl.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(PlayzWhite)
                        .border(1.dp, PlayzCardStroke, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    RemoteImage(
                        url = logoUrl,
                        label = current.title,
                        contentScale = ContentScale.Fit,
                        sizeHint = ImageSizeHint.Logo,
                        describe = false,
                        fallbackColor = Color(0xFF121A27),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(5.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = current?.title ?: fallbackTitle,
                    color = PlayzTextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (current?.live != false) {
                        LiveBadge()
                    }
                    val sub = current?.subtitle ?: fallbackSubtitle
                    if (!sub.isNullOrBlank()) {
                        Text(
                            text = sub,
                            color = PlayzTextSecondary,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (onOpenTracks != null) {
                Spacer(Modifier.width(8.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(PlayzToolbar)
                        .border(1.dp, PlayzCardStroke, RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenTracks)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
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
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // 3. Playlist / Related Channels Section Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = heading,
                color = PlayzTextPrimary,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "${entries.size} channels",
                color = PlayzPrimary,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        // 4. PlayZ Bordered Channel List
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            itemsIndexed(
                items = entries,
                key = { idx, e -> "$idx|${e.key}" }
            ) { _, entry ->
                PlayzPortraitChannelRow(
                    entry = entry,
                    isCurrent = entry.key == currentKey,
                    onClick = { onSelect(entry) }
                )
            }
        }
    }
}

@Composable
private fun PlayzPortraitChannelRow(
    entry: PlayerListEntry,
    isCurrent: Boolean,
    onClick: () -> Unit
) {
    val rowShape = RoundedCornerShape(10.dp)

    FocusSurface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = rowShape,
        containerColor = if (isCurrent) PlayzTabActiveGlow else PlayzCardBg,
        focusedContainerColor = PlayzTabActiveGlow,
        restingBorderColor = if (isCurrent) PlayzPrimary else PlayzCardStroke,
        ringColor = PlayzPrimary,
        contentAlignment = Alignment.CenterStart,
        propagateMinConstraints = true
    ) { _ ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(PlayzWhite)
                    .border(1.dp, PlayzCardStroke, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                RemoteImage(
                    url = entry.imageUrl,
                    label = entry.title,
                    contentScale = ContentScale.Fit,
                    sizeHint = ImageSizeHint.Logo,
                    describe = false,
                    fallbackColor = Color(0xFF121A27),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(5.dp)
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    color = PlayzTextPrimary,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!entry.subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = entry.subtitle,
                        color = PlayzTextSecondary,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            if (isCurrent) {
                EqualizerBars(color = PlayzPrimary)
            } else if (entry.live) {
                LiveBadge()
            }
        }
    }
}
