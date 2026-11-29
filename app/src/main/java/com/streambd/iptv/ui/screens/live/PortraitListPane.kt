package com.streambd.iptv.ui.screens.live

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
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Tune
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
import com.streambd.iptv.ui.components.EqualizerBars
import com.streambd.iptv.ui.components.FocusSurface
import com.streambd.iptv.ui.components.ImageSizeHint
import com.streambd.iptv.ui.components.LiveBadge
import com.streambd.iptv.ui.components.M3ConnectedButtonGroup
import com.streambd.iptv.ui.components.M3GroupAction
import com.streambd.iptv.ui.components.M3TonalLabel
import com.streambd.iptv.ui.components.RemoteImage
import com.streambd.iptv.ui.components.expressiveGroupShape
import com.streambd.iptv.ui.viewmodels.PlayerListEntry

/**
 * Cinema Crimson Portrait Below-Video Pane:
 *  • ZERO duplicate controls! Fullscreen & PiP live in the video overlay,
 *    while ONLY `Sources` + `Quality & Audio` live cleanly below the video
 *    so labels NEVER clip or duplicate.
 *  • Sleek active channel highlight with Crimson accent indicator bar + equalizer.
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
    @Suppress("UNUSED_PARAMETER") onFullscreen: (() -> Unit)? = null
) {
    val scheme = MaterialTheme.colorScheme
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

    // ONLY non-duplicated stream settings (Fullscreen & PiP live in the video bar)
    val quickActions = buildList {
        if (hasSources && onOpenSources != null) {
            add(M3GroupAction("sources", "Switch Source", Icons.Default.Dns, onClick = onOpenSources))
        }
        if (onOpenTracks != null) {
            add(M3GroupAction("quality", "Quality & Audio", Icons.Default.Tune, onClick = onOpenTracks))
        }
    }

    Column(
        modifier = modifier
            .background(scheme.background)
            .navigationBarsPadding()
    ) {
        // Now Playing Cinema Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(scheme.surfaceContainerLow)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val logoUrl = current?.imageUrl
                if (!logoUrl.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(scheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        RemoteImage(
                            url = logoUrl,
                            label = current.title,
                            sizeHint = ImageSizeHint.Logo,
                            describe = false,
                            modifier = Modifier.fillMaxSize().padding(5.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = current?.title ?: fallbackTitle,
                        color = scheme.onSurface,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val sub = current?.subtitle ?: fallbackSubtitle
                    if (!sub.isNullOrBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = sub,
                            color = scheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (current?.live != false) {
                    Spacer(Modifier.width(10.dp))
                    LiveBadge()
                }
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

        if (entries.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = heading,
                    color = scheme.onBackground,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                M3TonalLabel(text = "${entries.size}")
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                itemsIndexed(
                    items = entries,
                    key = { index, item -> "$index|${item.key}" }
                ) { index, entry ->
                    PortraitEntryRow(
                        entry = entry,
                        shape = expressiveGroupShape(index, entries.size, outer = 20.dp, inner = 6.dp),
                        isCurrent = index == currentIndex,
                        onClick = { onSelect(entry) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PortraitEntryRow(
    entry: PlayerListEntry,
    shape: Shape,
    isCurrent: Boolean,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    FocusSurface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        containerColor = if (isCurrent) scheme.primary.copy(alpha = 0.13f) else scheme.surfaceContainerLow,
        focusedContainerColor = scheme.surfaceContainerHigh,
        focusScale = 1f,
        contentAlignment = Alignment.CenterStart,
        propagateMinConstraints = true
    ) { _ ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Sleek Crimson active bar on left
            if (isCurrent) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(30.dp)
                        .clip(RoundedCornerShape(50))
                        .background(scheme.primary)
                )
                Spacer(Modifier.width(10.dp))
            }

            Box(
                modifier = Modifier
                    .width(56.dp)
                    .height(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(scheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                RemoteImage(
                    url = entry.imageUrl,
                    label = entry.title,
                    sizeHint = ImageSizeHint.Logo,
                    describe = false,
                    modifier = Modifier.fillMaxSize().padding(5.dp)
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    color = if (isCurrent) scheme.onSurface else scheme.onSurface,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!entry.subtitle.isNullOrBlank()) {
                    Text(
                        text = entry.subtitle,
                        color = scheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (isCurrent) {
                Spacer(Modifier.width(10.dp))
                EqualizerBars(color = scheme.primary)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Playing",
                    color = scheme.primary,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
            } else if (entry.live) {
                Spacer(Modifier.width(10.dp))
                LiveBadge()
            }
        }
    }
}
