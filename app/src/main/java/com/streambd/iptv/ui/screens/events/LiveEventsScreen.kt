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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshContainer
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.streambd.iptv.data.models.SportzfyEvent
import com.streambd.iptv.data.models.SportzfyStream
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.components.AppSearchField
import com.streambd.iptv.ui.components.CategoryChip
import com.streambd.iptv.ui.components.EmptyState
import com.streambd.iptv.ui.components.PremiumDialogScaffold
import com.streambd.iptv.ui.components.PremiumOptionRow
import com.streambd.iptv.ui.components.ShimmerBox
import com.streambd.iptv.ui.components.initialFocus
import com.streambd.iptv.ui.components.restoreFocus
import com.streambd.iptv.ui.navigation.Routes
import com.streambd.iptv.ui.theme.AppTheme
import com.streambd.iptv.ui.theme.PlayzAppGlassBrush
import com.streambd.iptv.ui.theme.PlayzPrimary
import com.streambd.iptv.ui.theme.PlayzSurface
import com.streambd.iptv.ui.theme.PlayzToolbar
import com.streambd.iptv.ui.viewmodels.LiveEventsViewModel
import com.streambd.iptv.ui.viewmodels.MainViewModel
import kotlinx.coroutines.launch

/**
 * Exact PlayZ TV Live Events Screen (`fragment_event.xml` + `item_event_home.xml` + `item_event.xml`):
 *  • Flat `#1E2638` PlayZ Top Toolbar (`StreamBD` + Refresh / Search / Menu)
 *  • Signature Horizontal Circular Sport Category Icons with `#F44336` white-ringed count badges
 *  • PlayZ Outlined Status Chips (`✓ All (N)`, `Live (N)`, `Today (N)`, `Upcoming (N)`)
 *  • Bordered `#121A27` PlayZ Match Cards (`Sport || League` centered header, crests, live pulse / `#3A5BFE` date)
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

    val categoryScopedEvents = remember(events, selectedCategory) {
        if (selectedCategory == "All") events else events.filter { it.sport == selectedCategory }
    }

    val statusCounts = remember(categoryScopedEvents) {
        EventStatus.entries.associateWith { it.apply(categoryScopedEvents).size }
    }

    val filteredEvents = remember(events, selectedCategory, selectedStatus, searchQuery) {
        val list = filterEvents(events, selectedCategory, selectedStatus, searchQuery)
        // Show live events at top just like PlayZ TV
        if (selectedStatus == EventStatus.All) {
            list.sortedWith(
                compareByDescending<SportzfyEvent> { it.is_live == 1 }
                    .thenBy { parseEventDate(it.starts_at)?.time ?: Long.MAX_VALUE }
            )
        } else {
            list
        }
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

    val visibleStatuses = remember(statusCounts) {
        EventStatus.entries.filter { it != EventStatus.Recent || (statusCounts[it] ?: 0) > 0 }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PlayzAppGlassBrush)
            .nestedScroll(pullToRefreshState.nestedScrollConnection)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ── 1. Exact PlayZ TV `#1E2638` Flat Toolbar (`activity_main.xml`) ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PlayzToolbar)
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onMenuClick != null && !isTv) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onMenuClick),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Menu,
                            contentDescription = "Menu",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                }

                Text(
                    text = "StreamBD",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )

                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable { eventsViewModel.fetchEvents() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Refresh events",
                        tint = Color.White,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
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
                        imageVector = if (searchOpen) Icons.Filled.Close else Icons.Filled.Search,
                        contentDescription = if (searchOpen) "Close search" else "Search matches",
                        tint = if (searchOpen) PlayzPrimary else Color.White,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            AnimatedVisibility(visible = searchOpen) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PlayzToolbar)
                        .padding(start = 12.dp, end = 12.dp, bottom = 10.dp)
                ) {
                    AppSearchField(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = "Search matches, teams, leagues…",
                        autoFocus = true
                    )
                }
            }

            // ── 2. Exact PlayZ TV Circular Sport Category Row (`item_event_home.xml`) ──
            if (categories.size > 1) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .restoreFocus(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(items = categories, key = { _, cat -> "sp_$cat" }) { _, cat ->
                        PlayzSportCategoryCircle(
                            label = cat,
                            count = sportsCount[cat] ?: 0,
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat }
                        )
                    }
                }
            }

            // ── 3. Exact PlayZ TV Outlined Status Filter Pills (`CustomChipStyle`) ──
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .restoreFocus(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(items = visibleStatuses, key = { _, st -> "st_${st.name}" }) { _, status ->
                    val count = statusCounts[status] ?: 0
                    val label = if (count > 0) "${status.label} ($count)" else status.label
                    CategoryChip(
                        label = label,
                        selected = selectedStatus == status,
                        icon = status.icon,
                        onClick = { selectedStatus = status }
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            // ── 4. PlayZ TV Bordered Match Card Feed (`item_event.xml`) ──
            when {
                isLoading -> PlayzEventsSkeleton(d.screenPaddingH)

                filteredEvents.isEmpty() -> EmptyState(
                    title = if (selectedStatus == EventStatus.All) "No matches available"
                    else "No ${selectedStatus.label.lowercase()} matches",
                    message = "Pull down or tap refresh to check for live updates."
                )

                isWide -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 340.dp),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 12.dp,
                            end = 12.dp,
                            top = 6.dp,
                            bottom = d.bottomBarClearance
                        ),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        gridItemsIndexed(
                            items = filteredEvents,
                            key = { idx, ev -> "${ev.id ?: idx}_${ev.starts_at ?: ""}" }
                        ) { idx, ev ->
                            PlayzMatchCard(
                                event = ev,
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
                        contentPadding = PaddingValues(
                            start = 12.dp,
                            end = 12.dp,
                            top = 4.dp,
                            bottom = d.bottomBarClearance
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(
                            items = filteredEvents,
                            key = { idx, ev -> "ev_${ev.id ?: idx}_${ev.starts_at ?: ""}" }
                        ) { idx, ev ->
                            PlayzMatchCard(
                                event = ev,
                                isTv = isTv,
                                onClick = { openEvent(ev) },
                                modifier = if (idx == 0 && isTv) Modifier.initialFocus() else Modifier
                            )
                        }
                    }
                }
            }
        }

        if (!isTv) {
            PullToRefreshContainer(
                state = pullToRefreshState,
                modifier = Modifier.align(Alignment.TopCenter),
                containerColor = PlayzSurface,
                contentColor = PlayzPrimary
            )
        }
    }

    streamPicker?.let { (event, streams) ->
        PremiumDialogScaffold(
            title = "Select Server",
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
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(
                    items = streams,
                    key = { idx, s -> "st_${idx}_${s.stream_url}" }
                ) { idx, stream ->
                    PremiumOptionRow(
                        title = stream.label?.takeIf { it.isNotBlank() } ?: "Server ${idx + 1}",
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
private fun PlayzEventsSkeleton(paddingH: Dp) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = paddingH, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        repeat(5) {
            ShimmerBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(118.dp),
                shape = RoundedCornerShape(10.dp)
            )
        }
    }
}
