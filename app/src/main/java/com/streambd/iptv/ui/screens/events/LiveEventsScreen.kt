package com.streambd.iptv.ui.screens.events

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.streambd.iptv.ui.viewmodels.LiveEventsViewModel
import com.streambd.iptv.ui.viewmodels.MainViewModel
import kotlinx.coroutines.launch

private data class EventDateSection(
    val header: String,
    val events: List<SportzfyEvent>
)

/**
 * Completely rebuilt Material 3 Expressive Live Events screen:
 *  • Google-app M3 Pill Search Bar integrated at top
 *  • M3 Expressive Connected Button Group for status filtering
 *  • Sport filter chips with M3 shape morphing
 *  • Chronological Date-Grouped Schedule using Android 16 grouped containers,
 *    showing BOTH Date & Time on every match card (zero AI-slop badges!)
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
    var searchQuery by remember { mutableStateOf("") }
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

    // Group chronologically by date section (In Progress, Today, Tomorrow, Thu 3 Dec...)
    val sections = remember(filteredEvents) {
        val map = LinkedHashMap<String, MutableList<SportzfyEvent>>()
        filteredEvents.forEach { ev ->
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

    BackHandler(enabled = searchQuery.isNotEmpty() || isSearchFocused) {
        if (isSearchFocused) focusManager.clearFocus()
        else searchQuery = ""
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

    val statusActions = remember(selectedStatus, statusCounts) {
        EventStatus.entries.map { status ->
            M3GroupAction(
                id = status.name,
                label = "${status.label} (${statusCounts[status] ?: 0})",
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
            // M3 Expressive Pill Search Bar
            M3PillSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Search matches, teams, leagues",
                leadingIcon = if (onMenuClick != null && !isTv) Icons.Default.Menu else null,
                leadingDescription = "Menu",
                onLeadingClick = onMenuClick,
                onFocusChanged = { isSearchFocused = it }
            )

            // M3 Expressive Connected Button Group for Status
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .restoreFocus()
                    .padding(horizontal = d.screenPaddingH, vertical = 4.dp)
            ) {
                M3ConnectedButtonGroup(
                    actions = statusActions,
                    equalWeights = false,
                    itemHeight = 40.dp
                )
            }

            // Sport filter chips (M3 morphing rounded pills)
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
                isLoading -> EventsSkeleton()

                filteredEvents.isEmpty() -> EmptyState(
                    title = if (selectedStatus == EventStatus.All) "No matches scheduled"
                    else "No ${selectedStatus.label.lowercase()} matches",
                    message = "Pull down to refresh or try another filter."
                )

                isWide -> {
                    // Wide tablet / Android TV: clean 2-column adaptive grid of M3 Expressive cards
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 360.dp),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = d.screenPaddingH,
                            end = d.screenPaddingH,
                            top = 8.dp,
                            bottom = d.bottomBarClearance
                        ),
                        horizontalArrangement = Arrangement.spacedBy(d.gridGap),
                        verticalArrangement = Arrangement.spacedBy(d.gridGap)
                    ) {
                        gridItemsIndexed(
                            items = filteredEvents,
                            key = { index, ev -> "tv_ev_${index}_${ev.id ?: ev.hashCode()}" }
                        ) { index, event ->
                            ExpressiveMatchCard(
                                event = event,
                                shape = RoundedCornerShape(22.dp),
                                isTv = isTv,
                                modifier = if (index == 0 && searchQuery.isBlank())
                                    Modifier.initialFocus() else Modifier,
                                onClick = { openEvent(event) }
                            )
                        }
                    }
                }

                else -> {
                    // Phone: Chronological Date-Grouped Android 16 Expressive Schedule
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = d.screenPaddingH,
                            end = d.screenPaddingH,
                            top = 6.dp,
                            bottom = d.bottomBarClearance
                        )
                    ) {
                        sections.forEach { section ->
                            item(key = "hdr_${section.header}") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 6.dp, end = 6.dp, top = 14.dp, bottom = 8.dp),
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
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }

                            itemsIndexed(
                                items = section.events,
                                key = { idx, ev ->
                                    "sec_${section.header}_${idx}_${ev.id ?: ev.hashCode()}"
                                }
                            ) { idx, event ->
                                ExpressiveMatchCard(
                                    event = event,
                                    shape = expressiveGroupShape(idx, section.events.size),
                                    isTv = false,
                                    onClick = { openEvent(event) }
                                )
                                if (idx < section.events.lastIndex) {
                                    Spacer(Modifier.height(3.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        if (pullToRefreshState.isRefreshing) {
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
            title = "Select stream",
            subtitle = "${streams.size} source${if (streams.size > 1) "s" else ""}",
            onDismiss = { streamPicker = null },
            scrollContent = false
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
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
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = d.screenPaddingH, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ShimmerBox(
            modifier = Modifier
                .padding(start = 6.dp, bottom = 6.dp)
                .height(16.dp)
                .fillMaxWidth(0.32f),
            shape = RoundedCornerShape(8.dp)
        )
        repeat(4) { idx ->
            ShimmerBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(116.dp),
                shape = expressiveGroupShape(idx, 4)
            )
        }
    }
}
