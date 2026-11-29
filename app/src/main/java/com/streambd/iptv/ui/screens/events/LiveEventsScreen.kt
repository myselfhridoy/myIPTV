package com.streambd.iptv.ui.screens.events

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshContainer
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.streambd.iptv.data.models.SportzfyEvent
import com.streambd.iptv.data.models.SportzfyStream
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.components.CategoryChip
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
import com.streambd.iptv.ui.theme.GlassDockBackground
import com.streambd.iptv.ui.theme.ObsidianBackground
import com.streambd.iptv.ui.viewmodels.LiveEventsViewModel
import com.streambd.iptv.ui.viewmodels.MainViewModel
import kotlinx.coroutines.launch

/**
 * Pure Liquid Glass Live Events screen:
 *  • Floating edge-to-edge top bar with circular glass menu + glass search pill
 *  • Liquid Glass sport filter pills & status chips
 *  • Featured Match Spotlight Hero card for the top live/upcoming fixture
 *  • Adaptive match-card grid gliding cleanly beneath the floating glass dock
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveEventsScreen(
    eventsViewModel: LiveEventsViewModel,
    mainViewModel: MainViewModel,
    navController: NavController,
    onMenuClick: (() -> Unit)? = null
) {
    val events by eventsViewModel.events.collectAsState()
    val isLoading by eventsViewModel.isLoading.collectAsState()
    val coroutineScope = rememberCoroutineScope()

    val device = LocalDeviceProfile.current
    val isTv = device.isTv
    val isCompact = device.screenWidthDp < 400
    val d = AppTheme.dimens

    var selectedCategory by remember { mutableStateOf("All") }
    var selectedStatus by remember { mutableStateOf(EventStatus.All) }
    var searchQuery by remember { mutableStateOf("") }
    var isSearchActive by remember { mutableStateOf(false) }
    var isSearchFocused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    var streamPicker by remember {
        mutableStateOf<Pair<SportzfyEvent, List<SportzfyStream>>?>(null)
    }

    val sportsCount = remember(events) {
        val counts = mutableMapOf<String, Int>()
        counts["All"] = events.size
        events.forEach { e ->
            val s = e.sport ?: "Other"
            counts[s] = (counts[s] ?: 0) + 1
        }
        counts
    }

    val categories = remember(events) {
        val preferred = listOf("All", "Cricket", "Football", "Motorsports", "Wrestling", "WWE")
        val extras = sportsCount.keys.filter { it !in preferred }.sorted()
        (preferred + extras).filter { it == "All" || sportsCount.containsKey(it) }
    }

    val statusCounts = remember(events) {
        EventStatus.entries.associateWith { it.apply(events).size }
    }

    val filteredEvents = remember(events, selectedCategory, selectedStatus, searchQuery) {
        filterEvents(events, selectedCategory, selectedStatus, searchQuery)
    }

    val showFeaturedHero = !isSearchActive && searchQuery.isBlank() &&
        selectedStatus != EventStatus.Recent && filteredEvents.isNotEmpty()
    val featuredEvent = remember(filteredEvents, showFeaturedHero) {
        if (!showFeaturedHero) null
        else filteredEvents.firstOrNull { it.is_live == 1 } ?: filteredEvents.firstOrNull()
    }
    val remainingEvents = remember(filteredEvents, featuredEvent) {
        if (featuredEvent == null) filteredEvents
        else filteredEvents.filterNot { it === featuredEvent }
    }

    val pullToRefreshState = rememberPullToRefreshState()
    LaunchedEffect(pullToRefreshState.isRefreshing) {
        if (pullToRefreshState.isRefreshing) eventsViewModel.fetchEvents()
    }
    LaunchedEffect(isLoading) {
        if (!isLoading) pullToRefreshState.endRefresh()
    }

    BackHandler(enabled = isSearchActive) {
        if (isSearchFocused) {
            focusManager.clearFocus()
        } else {
            searchQuery = ""
            isSearchActive = false
        }
    }

    val play: (SportzfyEvent, SportzfyStream, List<SportzfyStream>) -> Unit =
        { event, stream, all ->
            val channel = buildEventChannel(event, stream, all)
            mainViewModel.setCurrentPlaylist(listOf(channel))
            mainViewModel.selectChannel(channel)
            mainViewModel.setPlayerListContext(
                buildEventPlayerContext(events, event.id, eventsViewModel, mainViewModel)
            )
            navController.navigate(Routes.LIVE_PLAYER) { launchSingleTop = true }
        }

    val openEvent: (SportzfyEvent) -> Unit = { event ->
        coroutineScope.launch {
            val streams = eventsViewModel.getStreamsForEvent(event.id ?: "")
            if (streams.isNotEmpty()) {
                if (streams.size == 1) play(event, streams.first(), streams)
                else streamPicker = event to streams
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBackground)
            .ambientStudioGlow(tint = Color(0x18FFFFFF))
            .nestedScroll(pullToRefreshState.nestedScrollConnection)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            SearchableTopBar(
                title = "Live Events",
                searchActive = isSearchActive,
                onSearchActiveChange = { isSearchActive = it },
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                searchPlaceholder = "Search teams or leagues…",
                navigationIcon = if (onMenuClick != null && !isTv) Icons.Default.Menu else null,
                navigationDescription = "Menu",
                onNavigationClick = { onMenuClick?.invoke() },
                onSearchFieldFocusChanged = { isSearchFocused = it }
            )

            // ── Sport filter pills ──
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .restoreFocus(),
                contentPadding = PaddingValues(horizontal = d.screenPaddingH, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(items = categories, key = { _, cat -> cat }) { _, cat ->
                    SportTab(
                        name = cat,
                        count = sportsCount[cat] ?: 0,
                        icon = if (cat == "All") Icons.Default.GridView else sportIcon(cat),
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat }
                    )
                }
            }

            // ── Status filter pills ──
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .restoreFocus(),
                contentPadding = PaddingValues(horizontal = d.screenPaddingH, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EventStatus.entries.forEach { status ->
                    item(key = "chip_${status.name}") {
                        CategoryChip(
                            label = "${status.label} (${statusCounts[status] ?: 0})",
                            selected = selectedStatus == status,
                            icon = status.icon,
                            onClick = { selectedStatus = status }
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            when {
                isLoading -> EventsSkeleton()

                filteredEvents.isEmpty() -> EmptyState(
                    title = if (selectedStatus == EventStatus.All) "No events right now"
                    else "No ${selectedStatus.label} events",
                    message = "Pull down to refresh or try a different filter."
                )

                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 340.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = d.screenPaddingH,
                        end = d.screenPaddingH,
                        top = 4.dp,
                        bottom = d.bottomBarClearance
                    ),
                    horizontalArrangement = Arrangement.spacedBy(d.gridGap),
                    verticalArrangement = Arrangement.spacedBy(d.gridGap)
                ) {
                    if (featuredEvent != null) {
                        item(
                            key = "featured_${featuredEvent.id ?: featuredEvent.hashCode()}",
                            span = { GridItemSpan(maxLineSpan) }
                        ) {
                            FeaturedMatchHero(
                                event = featuredEvent,
                                isTv = isTv,
                                modifier = if (!isSearchActive) Modifier.initialFocus() else Modifier,
                                onClick = { openEvent(featuredEvent) }
                            )
                        }
                    }

                    gridItemsIndexed(
                        items = remainingEvents,
                        key = { index, event -> "ev_${index}_${event.id ?: event.hashCode()}" }
                    ) { index, event ->
                        MatchCard(
                            event = event,
                            isTv = isTv,
                            isCompact = isCompact,
                            modifier = if (featuredEvent == null && index == 0 && !isSearchActive)
                                Modifier.initialFocus() else Modifier,
                            onClick = { openEvent(event) }
                        )
                    }
                }
            }
        }

        if (pullToRefreshState.isRefreshing) {
            PullToRefreshContainer(
                state = pullToRefreshState,
                modifier = Modifier.align(Alignment.TopCenter),
                containerColor = GlassDockBackground,
                contentColor = Color.White
            )
        }
    }

    // ── Multi-source Liquid Glass picker ──
    streamPicker?.let { (event, streams) ->
        PremiumDialogScaffold(
            title = "Select Stream",
            subtitle = "${streams.size} source${if (streams.size > 1) "s" else ""}",
            onDismiss = { streamPicker = null },
            scrollContent = false
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(
                    items = streams,
                    key = { index, stream ->
                        "s_${index}_${stream.label ?: ""}|${stream.stream_url ?: ""}"
                    }
                ) { index, stream ->
                    PremiumOptionRow(
                        title = stream.label?.takeIf { !it.isNullOrBlank() } ?: "Source ${index + 1}",
                        selected = false,
                        modifier = if (index == 0) Modifier.initialFocus() else Modifier,
                        onClick = {
                            streamPicker = null
                            play(event, stream, streams)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun EventsSkeleton() {
    val d = AppTheme.dimens
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 340.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = d.screenPaddingH, vertical = d.spaceSm),
        horizontalArrangement = Arrangement.spacedBy(d.gridGap),
        verticalArrangement = Arrangement.spacedBy(d.gridGap),
        userScrollEnabled = false
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            ShimmerBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(178.dp),
                shape = RoundedCornerShape(24.dp)
            )
        }
        items(4) {
            ShimmerBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp),
                shape = MaterialTheme.shapes.large
            )
        }
    }
}
