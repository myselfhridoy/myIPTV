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
import androidx.compose.material.icons.filled.Fullscreen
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
 * Material 3 Expressive Portrait Below-Video Pane (auto Light & Dark Material You):
 *  • Screenshot Fix #2: Full-width `M3ConnectedButtonGroup(equalWeights = true)` for
 *    `Sources | Quality | Fullscreen` so buttons NEVER clip or overflow on any phone!
 *  • Android 16 grouped container list (`expressiveGroupShape`).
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
    onFullscreen: (() -> Unit)? = null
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

    val quickActions = buildList {
        if (hasSources && onOpenSources != null) {
            add(M3GroupAction("sources", "Sources", Icons.Default.Dns, onClick = onOpenSources))
        }
        if (onOpenTracks != null) {
            add(M3GroupAction("quality", "Quality", Icons.Default.Tune, onClick = onOpenTracks))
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
        // M3 Expressive "Now Playing" surface card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(scheme.surfaceContainerLow)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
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
            Text(
                text = "${entries.size}",
                color = scheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium
            )
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            itemsIndexed(
                items = entries,
                key = { index, entry -> "$index|${entry.key}" }
            ) { index, entry ->
                ListRow(
                    entry = entry,
                    shape = expressiveGroupShape(index, entries.size),
                    isCurrent = index == currentIndex,
                    onClick = { onSelect(entry) }
                )
            }
        }
    }
}

@Composable
private fun ListRow(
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
                    .size(width = 58.dp, height = 38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(scheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                RemoteImage(
                    url = entry.imageUrl,
                    label = entry.title,
                    describe = false,
                    sizeHint = ImageSizeHint.Icon,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(5.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    color = fg,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!entry.subtitle.isNullOrBlank()) {
                    Text(
                        text = entry.subtitle,
                        color = sub,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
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
            } else if (entry.live) {
                M3TonalLabel(
                    text = "LIVE",
                    containerColor = scheme.errorContainer,
                    contentColor = scheme.onErrorContainer
                )
            }
        }
    }
}
