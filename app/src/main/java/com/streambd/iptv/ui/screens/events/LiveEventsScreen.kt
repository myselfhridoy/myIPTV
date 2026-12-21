package com.streambd.iptv.ui.screens.events

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavController
import com.streambd.iptv.data.models.SportzfyEvent
import com.streambd.iptv.data.models.SportzfyStream
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.components.AppSearchField
import com.streambd.iptv.ui.components.EmptyState
import com.streambd.iptv.ui.components.FocusSurface
import com.streambd.iptv.ui.components.ShimmerBox
import com.streambd.iptv.ui.components.initialFocus
import com.streambd.iptv.ui.components.restoreFocus
import com.streambd.iptv.ui.navigation.Routes
import com.streambd.iptv.ui.theme.AppTheme
import com.streambd.iptv.ui.theme.PlayzAppGlassBrush
import com.streambd.iptv.ui.theme.PlayzCardBg
import com.streambd.iptv.ui.theme.PlayzCardStroke
import com.streambd.iptv.ui.theme.PlayzLiveRed
import com.streambd.iptv.ui.theme.PlayzPrimary
import com.streambd.iptv.ui.theme.PlayzSurface
import com.streambd.iptv.ui.theme.PlayzTabActiveGlow
import com.streambd.iptv.ui.theme.PlayzTextPrimary
import com.streambd.iptv.ui.theme.PlayzToolbar
import com.streambd.iptv.ui.viewmodels.LiveEventsViewModel
import com.streambd.iptv.ui.viewmodels.MainViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * StreamPlay 6.0 Live Events experience.
 * Keeps match filtering, live timers, refresh, stream selection and TV focus behaviour intact.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveEventsScreen(
    eventsViewModel: LiveEventsViewModel,
    mainViewModel: MainViewModel,
    navController: NavController,
    @Suppress("UNUSED_PARAMETER") onMenuClick: (() -> Unit)? = null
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

    // Shared 1-second live clock so every match countdown / elapsed timer ticks automatically!
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowMs = System.currentTimeMillis()
        }
    }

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
        val preferred = listOf("All", "Football", "Cricket", "Motorsports", "Wrestling", "WWE")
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
            // 1. Exact PlayZ TV Top Toolbar (Screenshot 2: Title + Refresh + Search)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PlayzToolbar)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                    Text(
                        text = "STREAMPLAY",
                        color = PlayzPrimary,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.6.sp
                    )
                    Text(
                        text = "Live Events",
                        color = Color.White,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                FocusSurface(
                    onClick = { eventsViewModel.fetchEvents() },
                    modifier = Modifier.size(38.dp),
                    shape = CircleShape,
                    containerColor = Color.Transparent,
                    focusedContainerColor = PlayzPrimary,
                    ringColor = Color.White,
                    showRing = false,
                    focusScale = 1f
                ) { _ ->
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Refresh events",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(Modifier.width(4.dp))

                FocusSurface(
                    onClick = {
                        if (searchOpen) {
                            searchQuery = ""
                            searchOpen = false
                        } else {
                            searchOpen = true
                        }
                    },
                    modifier = Modifier.size(38.dp),
                    shape = CircleShape,
                    containerColor = Color.Transparent,
                    focusedContainerColor = PlayzPrimary,
                    ringColor = Color.White,
                    showRing = false,
                    focusScale = 1f
                ) { focused ->
                    Icon(
                        imageVector = if (searchOpen) Icons.Filled.Close else Icons.Filled.Search,
                        contentDescription = if (searchOpen) "Close search" else "Search matches",
                        tint = if (searchOpen && !focused) PlayzPrimary else Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF111722))
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(PlayzLiveRed, CircleShape)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "MATCH CENTER",
                    color = PlayzTextPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.25.sp
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "${events.size} EVENTS",
                    color = PlayzTextSecondary,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF111722))
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(PlayzLiveRed, CircleShape)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "MATCH CENTER",
                    color = PlayzTextPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.25.sp
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "${events.size} EVENTS",
                    color = PlayzTextSecondary,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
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

            // 2. Exact PlayZ Circular Sport Category Avatars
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

            // 3. Exact PlayZ Outlined Status Chips (`✓ All (68)`, red `((•)) Live (6)`, `🕒 Today's (5)`)
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .restoreFocus(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(items = visibleStatuses, key = { _, st -> "st_${st.name}" }) { _, status ->
                    val count = statusCounts[status] ?: 0
                    val isSelected = selectedStatus == status
                    val displayName = if (status == EventStatus.Today) "Today's" else status.label
                    val label = if (count > 0) "$displayName ($count)" else displayName
                    val iconTint = when {
                        status == EventStatus.Live -> PlayzLiveRed
                        else -> Color.White
                    }
                    val leadIcon = if (isSelected && status != EventStatus.Live) Icons.Filled.Check else status.icon

                    FocusSurface(
                        onClick = { selectedStatus = status },
                        shape = RoundedCornerShape(100.dp),
                        containerColor = if (isSelected) PlayzTabActiveGlow else PlayzCardBg,
                        focusedContainerColor = PlayzPrimary,
                        restingBorderColor = if (isSelected) PlayzPrimary else PlayzCardStroke,
                        ringColor = Color.White,
                        focusScale = 1f
                    ) { focused ->
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = leadIcon,
                                contentDescription = null,
                                tint = if (focused) Color.White else iconTint,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = label,
                                color = if (focused) Color.White else PlayzTextPrimary,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected || focused) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // 4. Match Cards Feed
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
                            top = 4.dp,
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
                                nowMs = nowMs,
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
                            start = 10.dp,
                            end = 10.dp,
                            top = 4.dp,
                            bottom = d.bottomBarClearance
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(
                            items = filteredEvents,
                            key = { idx, ev -> "ev_${ev.id ?: idx}_${ev.starts_at ?: ""}" }
                        ) { idx, ev ->
                            PlayzMatchCard(
                                event = ev,
                                isTv = isTv,
                                nowMs = nowMs,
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

    // Exact PlayZ TV Screenshot 2 `"Multiple links available"` Picker Dialog (with TV D-pad focus!)
    streamPicker?.let { (event, streams) ->
        Dialog(
            onDismissRequest = { streamPicker = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .padding(horizontal = 24.dp, vertical = 20.dp)
                    .widthIn(max = 360.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(6.dp),
                color = PlayzSurface,
                shadowElevation = 20.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Multiple links available",
                        color = PlayzTextPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 22.dp, bottom = 10.dp)
                    )

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 440.dp)
                            .padding(bottom = 14.dp)
                    ) {
                        itemsIndexed(
                            items = streams,
                            key = { idx, s -> "st_${idx}_${s.stream_url}" }
                        ) { idx, stream ->
                            FocusSurface(
                                onClick = {
                                    streamPicker = null
                                    play(event, stream, streams)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(if (idx == 0) Modifier.initialFocus() else Modifier),
                                shape = RoundedCornerShape(0.dp),
                                containerColor = Color.Transparent,
                                focusedContainerColor = PlayzPrimary,
                                showRing = false,
                                focusScale = 1f,
                                contentAlignment = Alignment.CenterStart,
                                propagateMinConstraints = true
                            ) { focused ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp, vertical = 15.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stream.label?.takeIf { it.isNotBlank() } ?: "SERVER ${idx + 1}",
                                        color = if (focused) Color.White else PlayzTextPrimary,
                                        fontSize = 16.sp,
                                        fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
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
                    .height(114.dp),
                shape = RoundedCornerShape(10.dp)
            )
        }
    }
}
