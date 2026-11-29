package com.streambd.iptv.ui.screens.events

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sports
import androidx.compose.material.icons.filled.SportsBasketball
import androidx.compose.material.icons.filled.SportsCricket
import androidx.compose.material.icons.filled.SportsHockey
import androidx.compose.material.icons.filled.SportsMma
import androidx.compose.material.icons.filled.SportsMotorsports
import androidx.compose.material.icons.filled.SportsRugby
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.SportsTennis
import androidx.compose.material.icons.filled.SportsVolleyball
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.components.EmptyState
import com.streambd.iptv.ui.components.PremiumDialogScaffold
import com.streambd.iptv.ui.components.PremiumOptionRow
import com.streambd.iptv.ui.components.SearchableTopBar
import com.streambd.iptv.ui.components.ShimmerBox
import com.streambd.iptv.ui.components.ambientStudioGlow
import com.streambd.iptv.ui.components.initialFocus
import com.streambd.iptv.ui.components.restoreFocus
import com.streambd.iptv.ui.navigation.Routes
import com.streambd.iptv.ui.theme.AppTheme
import com.streambd.iptv.ui.theme.ObsidianBackground
import com.streambd.iptv.ui.viewmodels.LiveEventsViewModel
import com.streambd.iptv.ui.viewmodels.MainViewModel
import com.streambd.iptv.ui.viewmodels.PlayerListContext
import com.streambd.iptv.ui.viewmodels.PlayerListEntry

private val FixedCategories = listOf("All", "Cricket", "Football")

private fun sportIcon(name: String): ImageVector = when {
    name.equals("All", true) -> Icons.Default.Tv
    name.contains("cricket", true) -> Icons.Default.SportsCricket
    name.contains("football", true) || name.contains("soccer", true) -> Icons.Default.SportsSoccer
    name.contains("basketball", true) -> Icons.Default.SportsBasketball
    name.contains("tennis", true) -> Icons.Default.SportsTennis
    name.contains("ufc", true) || name.contains("mma", true) ||
        name.contains("boxing", true) || name.contains("wwe", true) -> Icons.Default.SportsMma
    name.contains("hockey", true) -> Icons.Default.SportsHockey
    name.contains("motor", true) || name.contains("f1", true) -> Icons.Default.SportsMotorsports
    name.contains("rugby", true) -> Icons.Default.SportsRugby
    name.contains("volley", true) -> Icons.Default.SportsVolleyball
    else -> Icons.Default.Sports
}

@Composable
fun LiveEventsScreen(
    eventsViewModel: LiveEventsViewModel,
    mainViewModel: MainViewModel,
    navController: NavController,
    onMenuClick: (() -> Unit)? = null
) {
    val events by eventsViewModel.events.collectAsState()
    val isLoading by eventsViewModel.isLoading.collectAsState()
    val error by eventsViewModel.error.collectAsState()
    val selectedEvent by eventsViewModel.selectedEvent.collectAsState()
    val streams by eventsViewModel.streams.collectAsState()
    val isLoadingStreams by eventsViewModel.isLoadingStreams.collectAsState()
    val streamsError by eventsViewModel.streamsError.collectAsState()

    val context = LocalContext.current
    val device = LocalDeviceProfile.current
    val isTv = device.isTv
    val d = AppTheme.dimens
    val focusManager = LocalFocusManager.current

    var selectedCategory by rememberSaveable { mutableStateOf("All") }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var isSearchActive by rememberSaveable { mutableStateOf(false) }
    var isSearchFocused by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { eventsViewModel.ensureLoaded() }

    val categories = remember(events) {
        val extras = events.mapNotNull { it.category?.trim()?.takeIf { c -> c.isNotEmpty() } }
            .distinct()
            .filter { c -> FixedCategories.none { it.equals(c, ignoreCase = true) } }
            .sorted()
        FixedCategories + extras
    }

    val counts = remember(events, categories) {
        categories.associateWith { cat ->
            if (cat == "All") events.size
            else events.count { it.category.equals(cat, ignoreCase = true) }
        }
    }

    val visibleEvents = remember(events, selectedCategory, searchQuery) {
        events.filter { ev ->
            val catOk = selectedCategory == "All" ||
                ev.category.equals(selectedCategory, ignoreCase = true)
            val qOk = searchQuery.isBlank() ||
                ev.displayTitle.contains(searchQuery, ignoreCase = true) ||
                ev.displaySubtitle.contains(searchQuery, ignoreCase = true) ||
                (ev.category?.contains(searchQuery, ignoreCase = true) == true)
            catOk && qOk
        }
    }

    // Highlight top live/featured match as a full-bleed Liquid Glass spotlight hero
    val featuredEvent = remember(visibleEvents, searchQuery) {
        if (searchQuery.isNotBlank() || visibleEvents.isEmpty()) null
        else visibleEvents.firstOrNull { it.isLiveNow } ?: visibleEvents.first()
    }
    val gridEvents = remember(visibleEvents, featuredEvent) {
        if (featuredEvent == null) visibleEvents
        else visibleEvents.filterNot { it === featuredEvent }
    }

    BackHandler(enabled = isSearchActive) {
        if (isSearchFocused) {
            focusManager.clearFocus()
        } else {
            searchQuery = ""
            isSearchActive = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBackground)
            .ambientStudioGlow(tint = Color(0x16FFFFFF))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            SearchableTopBar(
                title = "Live Events",
                searchActive = isSearchActive,
                onSearchActiveChange = { isSearchActive = it },
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                searchPlaceholder = "Search matches, teams…",
                navigationIcon = if (onMenuClick != null && !isTv) Icons.Default.Menu else null,
                navigationDescription = "Menu",
                onNavigationClick = { onMenuClick?.invoke() },
                onSearchFieldFocusChanged = { isSearchFocused = it }
            )

            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .restoreFocus(),
                contentPadding = PaddingValues(horizontal = d.screenPaddingH, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(if (isTv) 12.dp else 8.dp)
            ) {
                itemsIndexed(
                    items = categories,
                    key = { _, name -> "cat_$name" }
                ) { _, cat ->
                    SportTab(
                        name = cat,
                        count = counts[cat] ?: 0,
                        icon = sportIcon(cat),
                        selected = selectedCategory == cat,
                        tileSize = if (isTv) 52.dp else 44.dp,
                        iconSize = if (isTv) 22.dp else 18.dp,
                        onClick = { selectedCategory = cat }
                    )
                }
            }

            when {
                isLoading && events.isEmpty() -> EventsSkeleton()

                error != null && events.isEmpty() -> EmptyState(
                    title = "Couldn't load live events",
                    message = error,
                    actionLabel = "Retry",
                    onAction = { eventsViewModel.loadEvents(force = true) }
                )

                visibleEvents.isEmpty() -> EmptyState(
                    title = if (searchQuery.isNotBlank()) "No matches for \"$searchQuery\""
                    else "No live events right now",
                    message = if (selectedCategory != "All") "Try another sport category."
                    else "Check back soon.",
                    icon = if (searchQuery.isNotBlank()) Icons.Default.Search else Icons.Default.Tv,
                    actionLabel = if (searchQuery.isBlank() && selectedCategory == "All") "Refresh" else null,
                    onAction = if (searchQuery.isBlank() && selectedCategory == "All") {
                        { eventsViewModel.loadEvents(force = true) }
                    } else null
                )

                else -> {
                    val minCell = when {
                        isTv -> 320.dp
                        device.isTablet -> 300.dp
                        else -> 280.dp
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = minCell),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = d.screenPaddingH,
                            end = d.screenPaddingH,
                            top = d.spaceSm,
                            bottom = d.bottomBarClearance
                        ),
                        horizontalArrangement = Arrangement.spacedBy(d.gridGap),
                        verticalArrangement = Arrangement.spacedBy(d.gridGap)
                    ) {
                        if (featuredEvent != null) {
                            item(
                                key = "featured_hero_${featuredEvent.id ?: featuredEvent.displayTitle}",
                                span = { GridItemSpan(maxLineSpan) }
                            ) {
                                FeaturedMatchHero(
                                    event = featuredEvent,
                                    modifier = Modifier.initialFocus(),
                                    onClick = { eventsViewModel.openEvent(featuredEvent) }
                                )
                            }
                        }

                        if (gridEvents.isNotEmpty() && featuredEvent != null) {
                            item(
                                key = "hdr_more_matches",
                                span = { GridItemSpan(maxLineSpan) }
                            ) {
                                Text(
                                    text = "All Matches",
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }
                        }

                        itemsIndexed(
                            items = gridEvents,
                            key = { idx, ev -> "${ev.id ?: idx}_${ev.displayTitle}" }
                        ) { idx, ev ->
                            MatchCard(
                                event = ev,
                                modifier = if (idx == 0 && featuredEvent == null)
                                    Modifier.initialFocus()
                                else Modifier,
                                onClick = { eventsViewModel.openEvent(ev) }
                            )
                        }
                    }
                }
            }
        }
    }

    selectedEvent?.let { ev ->
        val openStreamAt: (Int) -> Unit = { startIndex ->
            val channels = streams.map { s -> eventsViewModel.toChannel(ev, s) }
            val chosen = channels.getOrNull(startIndex)
            if (chosen != null) {
                val entries = streams.mapIndexed { i, s ->
                    val label = s.name?.takeIf { it.isNotBlank() } ?: "Link ${i + 1}"
                    val meta = listOfNotNull(
                        s.quality?.takeIf { it.isNotBlank() },
                        s.language?.takeIf { it.isNotBlank() }
                    ).joinToString("  ·  ").ifBlank { null }
                    PlayerListEntry(
                        key = "stream_$i",
                        title = label,
                        subtitle = meta,
                        logoUrl = ev.eventLogo ?: ev.team1Logo
                    )
                }
                val startKey = entries[startIndex].key

                fun buildContext(currentKey: String): PlayerListContext = PlayerListContext(
                    heading = "Streams",
                    entries = entries,
                    currentKey = currentKey,
                    onSelect = { entry ->
                        val i = entries.indexOfFirst { it.key == entry.key }
                        if (i >= 0) {
                            mainViewModel.setPlayerListContext(buildContext(entry.key))
                            mainViewModel.selectChannel(channels[i])
                        }
                    }
                )

                mainViewModel.setCurrentPlaylist(channels)
                mainViewModel.setPlayerListContext(buildContext(startKey))
                mainViewModel.selectChannel(chosen)
                eventsViewModel.dismissStreams()
                navController.navigate(Routes.LIVE_PLAYER) {
                    launchSingleTop = true
                }
            }
        }

        val subtitle = ev.displaySubtitle.ifBlank { ev.category ?: "" }.ifBlank { null }
        PremiumDialogScaffold(
            title = ev.displayTitle,
            subtitle = subtitle,
            onDismiss = { eventsViewModel.dismissStreams() }
        ) {
            when {
                isLoadingStreams -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        repeat(3) {
                            ShimmerBox(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp),
                                shape = MaterialTheme.shapes.medium
                            )
                        }
                    }
                }

                streamsError != null -> {
                    EmptyState(
                        title = "Couldn't load streams",
                        message = streamsError,
                        actionLabel = "Retry",
                        onAction = { eventsViewModel.openEvent(ev) }
                    )
                }

                streams.isEmpty() -> {
                    EmptyState(
                        title = "No streams available",
                        message = "Streams usually appear shortly before the match starts."
                    )
                }

                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        streams.forEachIndexed { idx, stream ->
                            val label = stream.name?.takeIf { it.isNotBlank() } ?: "Link ${idx + 1}"
                            val meta = listOfNotNull(
                                stream.quality?.takeIf { it.isNotBlank() },
                                stream.language?.takeIf { it.isNotBlank() }
                            ).joinToString("  ·  ").ifBlank { null }

                            PremiumOptionRow(
                                title = label,
                                subtitle = meta,
                                selected = false,
                                modifier = if (idx == 0) Modifier.initialFocus() else Modifier,
                                onClick = {
                                    com.streambd.iptv.utils.AnalyticsLogger.logEventOpened(
                                        context = context,
                                        eventName = ev.displayTitle,
                                        streamName = label
                                    )
                                    openStreamAt(idx)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EventsSkeleton() {
    val d = AppTheme.dimens
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = d.screenPaddingH, vertical = d.spaceSm),
        verticalArrangement = Arrangement.spacedBy(d.gridGap)
    ) {
        ShimmerBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp),
            shape = MaterialTheme.shapes.large
        )
        repeat(3) {
            ShimmerBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(116.dp),
                shape = MaterialTheme.shapes.medium
            )
        }
    }
}
