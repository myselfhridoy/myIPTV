package com.streambd.iptv.ui.screens.events

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshContainer
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.streambd.iptv.data.models.SportzfyEvent
import com.streambd.iptv.data.models.SportzfyStream
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.components.CategoryChip
import com.streambd.iptv.ui.components.EmptyState
import com.streambd.iptv.ui.components.M3ConnectedButtonGroup
import com.streambd.iptv.ui.components.M3GroupAction
import com.streambd.iptv.ui.components.M3PillSearchBar
import com.streambd.iptv.ui.components.PremiumDialogScaffold
import com.streambd.iptv.ui.components.PremiumOptionRow
import com.streambd.iptv.ui.components.ShimmerBox
import com.streambd.iptv.ui.components.expressiveGroupShape
import com.streambd.iptv.ui.components.initialFocus
import com.streambd.iptv.ui.components.restoreFocus
import com.streambd.iptv.ui.navigation.Routes
import com.streambd.iptv.ui.theme.AppTheme
import com.streambd.iptv.ui.theme.SemanticLive
import com.streambd.iptv.ui.viewmodels.LiveEventsViewModel
import com.streambd.iptv.ui.viewmodels.MainViewModel
import kotlinx.coroutines.launch

private data class EventDateSection(
    val header: String,
    val events: List<SportzfyEvent>
)

/**
 * Ground-up Broadcast Sports Events Hub:
 *  • Sleek Cinema Header (`Events` + live match indicator + expandable search)
 *  • Full-width 4-tab Status Bar (`All · Live · Today · Soon`) that NEVER clips on any phone
 *  • Swipeable Live Broadcast Hero Carousel (when live matches exist)
 *  • ESPN / FotMob-style horizontal head-to-head Scoreboard Match Cards!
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
    val isWide = device.screenWidthDp >= 720
    val d = AppTheme.dimens
    val scheme = MaterialTheme.colorScheme

    var selectedCategory by remember { mutableStateOf("All") }
    var selectedStatus by remember { mutableStateOf(EventStatus.All) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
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
    val liveCount = statusCounts[EventStatus.Live] ?: 0

    val filteredEvents = remember(events, selectedCategory, selectedStatus, searchQuery) {
        filterEvents(events, selectedCategory, selectedStatus, searchQuery)
    }

    val featuredLive = remember(filteredEvents, selectedStatus, searchQuery) {
        if (searchQuery.isNotBlank() || selectedStatus == EventStatus.Upcoming) emptyList()
        else filteredEvents.filter { it.is_live == 1 }
    }

    val listEvents = remember(filteredEvents, featuredLive) {
        if (featuredLive.isEmpty()) filteredEvents
        else {
            val liveIds = featuredLive.mapNotNull { it.id }.toSet()
            val rest = filteredEvents.filter { it.is_live != 1 || (it.id != null && it.id !in liveIds) }
            rest.ifEmpty { filteredEvents }
        }
    }

    val sections = remember(listEvents) {
        val map = LinkedHashMap<String, MutableList<SportzfyEvent>>()
        listEvents.forEach { ev ->
            val key = eventDateGroupTitle(ev)
            map.getOrPut(key) { mutableListOf() }.add(ev)
        }
        map.entries.map { EventDateSection(it.key, it.value) }
    }

    val pullToRefreshState = rememberPullToRefreshState()
    LaunchedEffect(pullToRefreshState.isRefreshing) {
        if (pullToRefreshState.isRefreshing) eventsViewModel.fetchEvents()
    }
    LaunchedEffect(isLoading) {
        if (!isLoading) pullToRefreshState.endRefresh()
    }

    BackHandler(enabled = searchOpen) {
        if (searchQuery.isNotEmpty()) searchQuery = ""
        else {
            focusManager.clearFocus()
            searchOpen = false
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

    // Concise labels guaranteed NEVER to clip across all segments
    val visibleStatuses = remember(statusCounts) {
        EventStatus.entries.filter { it != EventStatus.Recent || (statusCounts[it] ?: 0) > 0 }
    }
    val statusActions = remember(selectedStatus, statusCounts, visibleStatuses) {
        visibleStatuses.map { status ->
            val shortLabel = when (status) {
                EventStatus.All -> "All"
                EventStatus.Live -> "Live"
                EventStatus.Today -> "Today"
                EventStatus.Upcoming -> "Soon"
                EventStatus.Recent -> "Past"
            }
            val count = statusCounts[status] ?: 0
            M3GroupAction(
                id = status.name,
                label = if (count > 0) "$shortLabel $count" else shortLabel,
                selected = selectedStatus == status,
                onClick = { selectedStatus = status }
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
            .nestedScroll(pullToRefreshState.nestedScrollConnection)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ── Exact Flixoo Top Bar ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = d.screenPaddingH, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(100.dp))
                        .background(Color.White.copy(alpha = 0.18f))
                        .then(
                            if (onMenuClick != null && !isTv) Modifier.clickable(onClick = onMenuClick)
                            else Modifier
                        )
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onMenuClick != null && !isTv) {
                        Icon(
                            imageVector = Icons.Default.Menu,
                            contentDescription = "Menu",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = "Live Events",
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium
                    )
                }

                if (liveCount > 0) {
                    Spacer(Modifier.width(10.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(SemanticLive)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "$liveCount LIVE",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(Modifier.weight(1f))

                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (searchOpen) scheme.primary else Color.White.copy(alpha = 0.18f))
                        .clickable {
                            if (searchOpen) {
                                searchQuery = ""
                                searchOpen = false
                            } else {
                                searchOpen = true
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (searchOpen) Icons.Default.Close else Icons.Default.Search,
                        contentDescription = if (searchOpen) "Close search" else "Search events",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            HorizontalDivider(
                color = Color.White.copy(alpha = 0.16f),
                thickness = 0.8.dp,
                modifier = Modifier.padding(horizontal = d.screenPaddingH)
            )
            Spacer(Modifier.height(6.dp))

            AnimatedVisibility(visible = searchOpen) {
                M3PillSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search matches, teams, leagues…",
                    applyStatusBarsPadding = false
                )
            }

            // Full-width zero-clipping 4-segment Status Bar
            M3ConnectedButtonGroup(
                actions = statusActions,
                equalWeights = true,
                itemHeight = 40.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .restoreFocus()
                    .padding(horizontal = d.screenPaddingH, vertical = 4.dp)
            )

            // Sport Filter Pills
            if (categories.size > 1) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .restoreFocus(),
                    contentPadding = PaddingValues(horizontal = d.screenPaddingH, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(items = categories, key = { _, cat -> cat }) { _, cat ->
                        val c = sportsCount[cat] ?: 0
                        CategoryChip(
                            label = if (cat == "All") "All sports" else "$cat · $c",
                            selected = selectedCategory == cat,
                            icon = if (cat == "All") Icons.Default.GridView else sportIcon(cat),
                            onClick = { selectedCategory = cat }
                        )
                    }
                }
            }

            when {
                isLoading -> EventsSkeleton(d.screenPaddingH)

                filteredEvents.isEmpty() -> EmptyState(
                    title = if (selectedStatus == EventStatus.All) "No matches scheduled"
                    else "No ${selectedStatus.label.lowercase()} matches",
                    message = "Pull down to refresh or try another filter."
                )

                isWide -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 340.dp),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = d.screenPaddingH,
                            end = d.screenPaddingH,
                            top = 8.dp,
                            bottom = d.bottomBarClearance
                        ),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        gridItemsIndexed(
                            items = filteredEvents,
                            key = { idx, ev -> "${ev.id ?: idx}_${ev.starts_at ?: ""}" }
                        ) { idx, ev ->
                            ExpressiveMatchCard(
                                event = ev,
                                shape = RoundedCornerShape(22.dp),
                                isTv = isTv,
                                onClick = { openEvent(ev) },
                                modifier = if (idx == 0) Modifier.initialFocus() else Modifier
                            )
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 6.dp, bottom = d.bottomBarClearance)
                    ) {
                        // Broadcast Live Hero Carousel
                        if (featuredLive.isNotEmpty()) {
                            item(key = "live_hero_header") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = d.screenPaddingH, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Live Right Now",
                                        color = scheme.onBackground,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.semantics { heading() }
                                    )
                                    Text(
                                        text = "${featuredLive.size} live",
                                        color = scheme.primary,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            item(key = "live_hero_carousel") {
                                LazyRow(
                                    contentPadding = PaddingValues(
                                        horizontal = d.screenPaddingH,
                                        vertical = 4.dp
                                    ),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(
                                        items = featuredLive,
                                        key = { "hero_${it.id}_${it.starts_at}" }
                                    ) { ev ->
                                        FeaturedLiveMatchCard(
                                            event = ev,
                                            onClick = { openEvent(ev) }
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                            }
                        }

                        // Chronological Scoreboard Schedule
                        sections.forEach { section ->
                            item(key = "hdr_${section.header}") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            start = d.screenPaddingH,
                                            end = d.screenPaddingH,
                                            top = 12.dp,
                                            bottom = 8.dp
                                        ),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = section.header,
                                        color = scheme.onBackground,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.semantics { heading() }
                                    )
                                    Text(
                                        text = "${section.events.size}",
                                        color = scheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            itemsIndexed(
                                items = section.events,
                                key = { idx, ev -> "${section.header}_${ev.id ?: idx}_${ev.starts_at ?: ""}" }
                            ) { idx, ev ->
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = d.screenPaddingH)
                                        .padding(bottom = if (idx == section.events.lastIndex) 4.dp else 3.dp)
                                ) {
                                    ExpressiveMatchCard(
                                        event = ev,
                                        shape = expressiveGroupShape(
                                            index = idx,
                                            count = section.events.size,
                                            outer = 22.dp,
                                            inner = 6.dp
                                        ),
                                        isTv = isTv,
                                        onClick = { openEvent(ev) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!isTv) {
            PullToRefreshContainer(
                state = pullToRefreshState,
                modifier = Modifier.align(Alignment.TopCenter),
                containerColor = scheme.surfaceContainerHigh,
                contentColor = scheme.primary
            )
        }
    }

    streamPicker?.let { (event, streams) ->
        PremiumDialogScaffold(
            title = "Select Stream",
            subtitle = listOfNotNull(event.team_a_name, event.team_b_name)
                .filter { it.isNotBlank() }
                .joinToString(" vs ")
                .ifBlank { event.league ?: "Live Event" },
            onDismiss = { streamPicker = null },
            scrollContent = false
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                itemsIndexed(
                    items = streams,
                    key = { idx, s -> "st_${idx}_${s.stream_url}" }
                ) { idx, stream ->
                    PremiumOptionRow(
                        title = stream.label?.takeIf { it.isNotBlank() } ?: "Stream ${idx + 1}",
                        subtitle = null,
                        selected = false,
                        modifier = if (idx == 0) Modifier.initialFocus() else Modifier,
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
private fun EventsSkeleton(paddingH: androidx.compose.ui.unit.Dp) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = paddingH, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ShimmerBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(152.dp),
            shape = RoundedCornerShape(24.dp)
        )
        repeat(4) {
            ShimmerBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(116.dp),
                shape = RoundedCornerShape(20.dp)
            )
        }
    }
}
