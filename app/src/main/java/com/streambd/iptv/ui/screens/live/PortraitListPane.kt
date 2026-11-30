package com.streambd.iptv.ui.screens.live

import android.content.Intent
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.streambd.iptv.data.models.SportzfyEvent
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.components.ChannelCard
import com.streambd.iptv.ui.screens.events.PlayzBareCrest
import com.streambd.iptv.ui.screens.events.PlayzMatchCard
import com.streambd.iptv.ui.theme.PlayzAppGlassBrush
import com.streambd.iptv.ui.theme.PlayzCardBg
import com.streambd.iptv.ui.theme.PlayzCardStroke
import com.streambd.iptv.ui.theme.PlayzLiveRed
import com.streambd.iptv.ui.theme.PlayzPrimary
import com.streambd.iptv.ui.theme.PlayzTabActiveGlow
import com.streambd.iptv.ui.theme.PlayzTextPrimary
import com.streambd.iptv.ui.theme.PlayzToolbar
import com.streambd.iptv.ui.viewmodels.PlayerListEntry
import kotlinx.coroutines.delay

/**
 * Exact PlayZ TV Portrait Below-Video Player Pane (Screenshots 4 & 14):
 *  • **Live Events Mode (`isEventList`) — Exact Screenshot 4:**
 *      1. Oval Refresh button (`#121A27` + `#33FFFFFF`) + Horizontal `✓ Server` chips (`#3A5BFE` active stroke)
 *      2. Match Details Strip (`Team A | red ((•)) Live | Team B | divider | Share`)
 *      3. Scrollable list of exact PlayZ Match Cards (`PlayzMatchCard`)
 *  • **Channel Mode — Exact Screenshot 14:**
 *      1. Optional Refresh + Server chips bar when multiple links exist
 *      2. Exact **4-Column Circular-Logo Channel Card Grid** (`GridCells.Fixed(4)`)!
 */
@Composable
fun PortraitListPane(
    @Suppress("UNUSED_PARAMETER") heading: String,
    entries: List<PlayerListEntry>,
    currentKey: String?,
    fallbackTitle: String,
    @Suppress("UNUSED_PARAMETER") fallbackSubtitle: String?,
    onSelect: (PlayerListEntry) -> Unit,
    modifier: Modifier = Modifier,
    hasSources: Boolean = false,
    onOpenSources: (() -> Unit)? = null,
    @Suppress("UNUSED_PARAMETER") onOpenTracks: (() -> Unit)? = null,
    @Suppress("UNUSED_PARAMETER") onFullscreen: (() -> Unit)? = null,
    sources: Map<String, String> = emptyMap(),
    currentSourceUrl: String? = null,
    onSelectSource: ((String) -> Unit)? = null,
    onRefresh: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val device = LocalDeviceProfile.current
    val isEventList = remember(entries) { entries.any { it.isEvent } }
    val currentIndex = remember(currentKey, entries) {
        entries.indexOfFirst { it.key == currentKey }
    }
    val current = entries.getOrNull(currentIndex)
    val sourceList = remember(sources) { sources.entries.toList() }

    Column(
        modifier = modifier
            .background(PlayzAppGlassBrush)
            .navigationBarsPadding()
    ) {
        // 1. Exact PlayZ Server Bar (Oval Refresh + `✓` Blue-Bordered Server Chips)
        if (sourceList.isNotEmpty() || (isEventList && onRefresh != null) || (hasSources && onOpenSources != null)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PlayzToolbar.copy(alpha = 0.55f))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onRefresh != null) {
                    Box(
                        modifier = Modifier
                            .height(34.dp)
                            .width(46.dp)
                            .clip(RoundedCornerShape(17.dp))
                            .background(PlayzCardBg)
                            .border(1.dp, PlayzCardStroke, RoundedCornerShape(17.dp))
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
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isActive) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                }
                                Text(
                                    text = label,
                                    color = PlayzTextPrimary,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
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
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            HorizontalDivider(color = PlayzCardStroke, thickness = 0.7.dp)
        }

        if (isEventList) {
            // ── EXACT SCREENSHOT 4: Match Details Strip + PlayZ Match Cards ──
            if (current != null && (!current.teamAName.isNullOrBlank() || !current.teamBName.isNullOrBlank())) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        PlayzBareCrest(
                            logoUrl = current.teamALogo,
                            fallback = current.teamAName ?: fallbackTitle,
                            size = 38.dp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = current.teamAName.orEmpty(),
                            color = PlayzTextPrimary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }

                    Column(
                        modifier = Modifier.padding(horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Podcasts,
                            contentDescription = "Live",
                            tint = if (current.live) PlayzLiveRed else PlayzPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (current.live) "Live" else "Match",
                            color = if (current.live) PlayzLiveRed else PlayzPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        PlayzBareCrest(
                            logoUrl = current.teamBLogo,
                            fallback = current.teamBName ?: fallbackTitle,
                            size = 38.dp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = current.teamBName.orEmpty(),
                            color = PlayzTextPrimary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }

                    Box(
                        modifier = Modifier
                            .padding(horizontal = 8.dp)
                            .width(1.dp)
                            .height(38.dp)
                            .background(PlayzCardStroke)
                    )

                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable {
                                val shareText = "Watching ${current.title} live on StreamBD!"
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(intent, "Share match"))
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = "Share match",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                HorizontalDivider(color = PlayzCardStroke, thickness = 0.7.dp)
            }

            val listState = rememberLazyListState(
                initialFirstVisibleItemIndex = (currentIndex - 1).coerceAtLeast(0)
            )
            var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
            LaunchedEffect(Unit) {
                while (true) {
                    delay(1000L)
                    nowMs = System.currentTimeMillis()
                }
            }
            LaunchedEffect(currentIndex) {
                if (currentIndex >= 0) listState.animateScrollToItem((currentIndex - 1).coerceAtLeast(0))
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(
                    items = entries,
                    key = { idx, e -> "ev_row_${idx}_${e.key}" }
                ) { _, entry ->
                    val pseudoEvent = remember(entry) {
                        SportzfyEvent(
                            id = entry.key,
                            sport = entry.sport,
                            league = entry.league ?: entry.subtitle,
                            league_icon = entry.leagueIcon ?: entry.imageUrl,
                            team_a_name = entry.teamAName ?: entry.title,
                            team_a_logo = entry.teamALogo,
                            team_b_name = entry.teamBName,
                            team_b_logo = entry.teamBLogo,
                            starts_at = entry.startsAt,
                            is_live = if (entry.live) 1 else 0
                        )
                    }
                    PlayzMatchCard(
                        event = pseudoEvent,
                        isTv = device.isTv,
                        nowMs = nowMs,
                        onClick = { onSelect(entry) }
                    )
                }
            }
        } else {
            // ── EXACT SCREENSHOT 14: 4-Column Circular-Logo Channel Card Grid ──
            val gridState = rememberLazyGridState(
                initialFirstVisibleItemIndex = (currentIndex - 4).coerceAtLeast(0)
            )
            LaunchedEffect(currentIndex) {
                if (currentIndex >= 0) gridState.animateScrollToItem((currentIndex - 4).coerceAtLeast(0))
            }

            val cols = if (!device.isTv && device.screenWidthDp < 600) {
                GridCells.Fixed(4)
            } else {
                GridCells.Adaptive(minSize = 100.dp)
            }

            LazyVerticalGrid(
                state = gridState,
                columns = cols,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                gridItemsIndexed(
                    items = entries,
                    key = { idx, e -> "ch_grid_${idx}_${e.key}" }
                ) { _, entry ->
                    ChannelCard(
                        name = entry.title,
                        logoUrl = entry.imageUrl,
                        isSelected = entry.key == currentKey,
                        onClick = { onSelect(entry) }
                    )
                }
            }
        }
    }
}
