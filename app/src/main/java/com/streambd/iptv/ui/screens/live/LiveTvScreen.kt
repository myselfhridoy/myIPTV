package com.streambd.iptv.ui.screens.live

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed as rowItemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.streambd.iptv.data.models.Channel
import com.streambd.iptv.data.models.LiveCategory
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.components.CategoryChip
import com.streambd.iptv.ui.components.EmptyState
import com.streambd.iptv.ui.components.FocusSurface
import com.streambd.iptv.ui.components.ImageSizeHint
import com.streambd.iptv.ui.components.M3PillSearchBar
import com.streambd.iptv.ui.components.M3TonalIconButton
import com.streambd.iptv.ui.components.RemoteImage
import com.streambd.iptv.ui.components.ShimmerBox
import com.streambd.iptv.ui.components.initialFocus
import com.streambd.iptv.ui.navigation.Routes
import com.streambd.iptv.ui.theme.AppTheme
import com.streambd.iptv.ui.theme.LocalIsDarkTheme
import com.streambd.iptv.ui.theme.SemanticLive
import com.streambd.iptv.ui.viewmodels.MainViewModel

private const val SHELF_PREVIEW_LIMIT = 18

/**
 * Ground-up Hotstar / Netflix Style Live TV Hub:
 *  • Sleek Cinema Header (`Live TV` + live channel pill + expandable search across ALL categories)
 *  • Quick Category Filter Rail (`All` + every playlist category)
 *  • In `All` mode:
 *      - Hero "Continue Watching / On Air Spotlight" Cinema Card
 *      - Horizontal Broadcast Channel Shelves per category (`StreamBD IPTV · See all ›`, `Toffee · See all ›`, …)
 *        with lazy viewport loading & smooth horizontal channel tiles (1-tap instant playback!)
 *  • Selecting a Category pill switches in-place to that category's sub-group filters & full channel grid!
 */
@Composable
fun LiveTvScreen(
    viewModel: MainViewModel,
    navController: NavController,
    onMenuClick: (() -> Unit)? = null
) {
    val categories by viewModel.liveCategories.collectAsState()
    val allChannelsMap by viewModel.categoryChannels.collectAsState()
    val isLoading by viewModel.isLoadingLive.collectAsState()
    val lastSelectedChannel by viewModel.selectedChannel.collectAsState()
    val searchLoadProgress by viewModel.searchLoadProgress.collectAsState()

    var selectedCategoryName by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedSubGroup by rememberSaveable { mutableStateOf("All") }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val focusManager = LocalFocusManager.current

    val device = LocalDeviceProfile.current
    val isTv = device.isTv
    val d = AppTheme.dimens
    val scheme = MaterialTheme.colorScheme

    // Reset sub-group when category changes
    LaunchedEffect(selectedCategoryName) {
        selectedSubGroup = "All"
        val picked = categories.firstOrNull { it.name == selectedCategoryName }
        if (picked != null) {
            viewModel.fetchChannelsForCategory(picked.name, picked.url)
        }
    }

    // Trigger full background load when user opens search so every category is searchable
    LaunchedEffect(searchOpen, searchQuery) {
        if (searchOpen && searchQuery.isNotBlank()) {
            viewModel.loadAllCategoriesForSearch()
        }
    }

    val totalLoadedChannels = remember(allChannelsMap) {
        allChannelsMap.values.sumOf { it.size }
    }

    val searchResults = remember(allChannelsMap, searchQuery) {
        if (searchQuery.isBlank()) emptyList()
        else allChannelsMap.values
            .flatten()
            .filter {
                it.name.contains(searchQuery, ignoreCase = true) ||
                    it.group.contains(searchQuery, ignoreCase = true)
            }
            .distinctBy { "${it.name}|${it.url}" }
    }

    val openChannel: (Channel, List<Channel>) -> Unit = { channel, playlist ->
        viewModel.setCurrentPlaylist(playlist)
        viewModel.selectChannel(channel)
        navController.navigate(Routes.LIVE_PLAYER) { launchSingleTop = true }
    }

    val openCategoryFull: (LiveCategory) -> Unit = { category ->
        viewModel.selectCategory(category)
        navController.navigate(Routes.LIVE_CATEGORY_CHANNELS)
    }

    BackHandler(enabled = searchOpen || selectedCategoryName != null) {
        when {
            searchQuery.isNotEmpty() -> searchQuery = ""
            searchOpen -> {
                focusManager.clearFocus()
                searchOpen = false
                viewModel.cancelSearchLoad()
            }
            selectedCategoryName != null -> selectedCategoryName = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
    ) {
        // ── Cinema Editorial Header ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = d.screenPaddingH, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onMenuClick != null && !isTv) {
                M3TonalIconButton(
                    icon = Icons.Default.Menu,
                    contentDescription = "Menu",
                    onClick = onMenuClick,
                    containerColor = scheme.surfaceContainerHigh,
                    size = 42.dp
                )
                Spacer(Modifier.width(12.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Live TV",
                        color = scheme.onBackground,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                    if (totalLoadedChannels > 0) {
                        Spacer(Modifier.width(8.dp))
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(scheme.primary.copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(SemanticLive)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "$totalLoadedChannels LIVE",
                                color = scheme.primary,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            M3TonalIconButton(
                icon = if (searchOpen) Icons.Default.Close else Icons.Default.Search,
                contentDescription = if (searchOpen) "Close search" else "Search channels",
                onClick = {
                    if (searchOpen) {
                        searchQuery = ""
                        searchOpen = false
                        viewModel.cancelSearchLoad()
                    } else {
                        searchOpen = true
                    }
                },
                containerColor = if (searchOpen) scheme.primary.copy(alpha = 0.16f) else scheme.surfaceContainerHigh,
                contentColor = if (searchOpen) scheme.primary else scheme.onSurface,
                size = 42.dp
            )
        }

        // Expandable Inline Search Bar
        AnimatedVisibility(visible = searchOpen) {
            Column {
                M3PillSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search channels or categories…",
                    applyStatusBarsPadding = false
                )
                searchLoadProgress?.let { (done, total) ->
                    if (total > 0 && done < total) {
                        LinearProgressIndicator(
                            progress = { done.toFloat() / total.toFloat() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = d.screenPaddingH)
                                .height(2.dp),
                            color = scheme.primary,
                            trackColor = scheme.surfaceContainerHigh
                        )
                    }
                }
            }
        }

        // ── Quick Category Filter Rail ──
        if (categories.isNotEmpty() && !(searchOpen && searchQuery.isNotBlank())) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = d.screenPaddingH, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "cat_all") {
                    CategoryChip(
                        label = "All",
                        selected = selectedCategoryName == null,
                        onClick = { selectedCategoryName = null }
                    )
                }
                items(items = categories, key = { "cat_${it.name}" }) { cat ->
                    val count = allChannelsMap[cat.name]?.size
                    val chipText = if (count != null && count > 0) "${cat.name} · $count" else cat.name
                    CategoryChip(
                        label = chipText,
                        selected = selectedCategoryName == cat.name,
                        onClick = {
                            selectedCategoryName = if (selectedCategoryName == cat.name) null else cat.name
                        }
                    )
                }
            }
        }

        // ── Main Content Area ──
        when {
            searchOpen && searchQuery.isNotBlank() -> {
                if (searchResults.isEmpty()) {
                    EmptyState(
                        title = "No channels found",
                        message = "No live channels matched “$searchQuery”.",
                        icon = Icons.Default.Tv
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = if (isTv) 168.dp else 148.dp),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = d.screenPaddingH,
                            end = d.screenPaddingH,
                            top = 8.dp,
                            bottom = d.bottomBarClearance
                        ),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(
                            items = searchResults,
                            key = { idx, ch -> "sr_${idx}_${ch.name}_${ch.url}" }
                        ) { idx, ch ->
                            BroadcastChannelTile(
                                channel = ch,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(if (idx == 0) Modifier.initialFocus() else Modifier),
                                onClick = { openChannel(ch, searchResults) }
                            )
                        }
                    }
                }
            }

            isLoading && categories.isEmpty() -> {
                LiveHubSkeleton(paddingH = d.screenPaddingH)
            }

            categories.isEmpty() -> {
                EmptyState(
                    title = "No live categories",
                    message = "Check your internet connection and try again.",
                    icon = Icons.Default.Tv
                )
            }

            selectedCategoryName != null -> {
                val activeCat = categories.firstOrNull { it.name == selectedCategoryName }
                val catChannels = activeCat?.let { allChannelsMap[it.name] }
                CategoryInlineGrid(
                    category = activeCat,
                    channels = catChannels,
                    selectedGroup = selectedSubGroup,
                    onSelectGroup = { selectedSubGroup = it },
                    onChannelClick = { ch, list -> openChannel(ch, list) },
                    isTv = isTv,
                    paddingH = d.screenPaddingH,
                    bottomClearance = d.bottomBarClearance
                )
            }

            else -> {
                // Signature Hotstar / Netflix Horizontal Channel Shelves Hub
                val firstLoadedCategory = categories.firstOrNull {
                    !allChannelsMap[it.name].isNullOrEmpty()
                }
                val spotlightChannel = lastSelectedChannel
                    ?: firstLoadedCategory?.let { allChannelsMap[it.name]?.firstOrNull() }
                val spotlightPlaylist = if (lastSelectedChannel != null) {
                    val matchingList = allChannelsMap.values.firstOrNull { list ->
                        list.any { it.name == lastSelectedChannel!!.name && it.url == lastSelectedChannel!!.url }
                    }
                    matchingList ?: listOf(lastSelectedChannel!!)
                } else {
                    firstLoadedCategory?.let { allChannelsMap[it.name].orEmpty() }.orEmpty()
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 6.dp, bottom = d.bottomBarClearance),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    if (spotlightChannel != null) {
                        item(key = "spotlight_hero") {
                            LiveSpotlightHero(
                                channel = spotlightChannel,
                                isResume = lastSelectedChannel != null,
                                onWatch = { openChannel(spotlightChannel, spotlightPlaylist) },
                                modifier = Modifier.padding(horizontal = d.screenPaddingH)
                            )
                        }
                    }

                    items(items = categories, key = { "shelf_${it.name}" }) { category ->
                        // Lazy-fetch channels as each shelf enters viewport
                        LaunchedEffect(category.name) {
                            viewModel.fetchChannelsForCategory(category.name, category.url)
                        }
                        val channels = allChannelsMap[category.name]
                        CategoryChannelShelf(
                            category = category,
                            channels = channels,
                            isTv = isTv,
                            paddingH = d.screenPaddingH,
                            onSeeAll = { openCategoryFull(category) },
                            onChannelClick = { ch ->
                                openChannel(ch, channels.orEmpty())
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveSpotlightHero(
    channel: Channel,
    isResume: Boolean,
    onWatch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val heroBrush = remember(scheme.primary, scheme.surfaceContainerLow, isDark) {
        Brush.horizontalGradient(
            colors = if (isDark) {
                listOf(
                    Color(0xFF281016),
                    scheme.surfaceContainer,
                    scheme.surfaceContainerLow
                )
            } else {
                listOf(
                    Color(0xFFFFEDF0),
                    scheme.surfaceContainerLowest,
                    scheme.surfaceContainer
                )
            }
        )
    }

    FocusSurface(
        onClick = onWatch,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        containerColor = Color.Transparent,
        focusedContainerColor = Color.Transparent,
        focusScale = 1.01f,
        contentAlignment = Alignment.CenterStart,
        propagateMinConstraints = true
    ) { _ ->
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = Color.Transparent,
            border = BorderStroke(
                1.dp,
                if (isDark) scheme.primary.copy(alpha = 0.25f) else scheme.outlineVariant
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(heroBrush)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Channel Emblem Stage
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isDark) Color(0xFF1A1E28) else Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    RemoteImage(
                        url = channel.logo,
                        label = channel.name,
                        sizeHint = ImageSizeHint.Logo,
                        describe = false,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp)
                    )
                }

                Spacer(Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(SemanticLive)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isResume) "CONTINUE WATCHING" else "ON AIR NOW",
                            color = scheme.primary,
                            style = MaterialTheme.typography.labelSmall,
                            letterSpacing = 0.8.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = channel.name,
                        color = scheme.onSurface,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (channel.group.isNotBlank()) {
                        Text(
                            text = channel.group,
                            color = scheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.width(10.dp))

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(scheme.primary)
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = scheme.onPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = if (isResume) "Resume" else "Watch",
                        color = scheme.onPrimary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryChannelShelf(
    category: LiveCategory,
    channels: List<Channel>?,
    isTv: Boolean,
    paddingH: androidx.compose.ui.unit.Dp,
    onSeeAll: () -> Unit,
    onChannelClick: (Channel) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val preview = remember(channels) { channels?.take(SHELF_PREVIEW_LIMIT) }
    val total = channels?.size ?: 0

    Column(modifier = Modifier.fillMaxWidth()) {
        // Editorial Shelf Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = paddingH),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (isDark) Color(0xFF1A1E28) else scheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                RemoteImage(
                    url = category.logo,
                    label = category.name,
                    sizeHint = ImageSizeHint.Icon,
                    describe = false,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp)
                )
            }

            Spacer(Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = category.name,
                    color = scheme.onBackground,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            FocusSurface(
                onClick = onSeeAll,
                shape = CircleShape,
                containerColor = scheme.surfaceContainerHigh,
                focusedContainerColor = scheme.primary,
                focusScale = 1.04f
            ) { focused ->
                val tint = if (focused) scheme.onPrimary else scheme.onSurfaceVariant
                Row(
                    modifier = Modifier.padding(start = 11.dp, end = 7.dp, top = 5.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (total > 0) "See all $total" else "See all",
                        color = tint,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        when {
            channels == null -> {
                // Shimmer horizontal broadcast cards while loading
                LazyRow(
                    contentPadding = PaddingValues(horizontal = paddingH),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(4) {
                        Column(modifier = Modifier.width(if (isTv) 164.dp else 142.dp)) {
                            ShimmerBox(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(if (isTv) 96.dp else 84.dp),
                                shape = RoundedCornerShape(16.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            ShimmerBox(
                                modifier = Modifier
                                    .fillMaxWidth(0.75f)
                                    .height(12.dp),
                                shape = RoundedCornerShape(6.dp)
                            )
                        }
                    }
                }
            }

            channels.isEmpty() -> {
                FocusSurface(
                    onClick = onSeeAll,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = paddingH),
                    shape = RoundedCornerShape(16.dp),
                    containerColor = scheme.surfaceContainerLow,
                    focusedContainerColor = scheme.surfaceContainerHigh,
                    contentAlignment = Alignment.CenterStart,
                    propagateMinConstraints = true
                ) { _ ->
                    Text(
                        text = "Tap to open ${category.name}",
                        color = scheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                    )
                }
            }

            else -> {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = paddingH),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItemsIndexed(
                        items = preview.orEmpty(),
                        key = { idx, ch -> "${category.name}_${idx}_${ch.name}_${ch.url}" }
                    ) { _, ch ->
                        BroadcastChannelTile(
                            channel = ch,
                            modifier = Modifier.width(if (isTv) 164.dp else 142.dp),
                            onClick = { onChannelClick(ch) }
                        )
                    }

                    if (total > SHELF_PREVIEW_LIMIT) {
                        item(key = "more_${category.name}") {
                            SeeAllShelfCard(
                                remaining = total - SHELF_PREVIEW_LIMIT,
                                onClick = onSeeAll,
                                modifier = Modifier.width(if (isTv) 136.dp else 120.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Cinema Broadcast Channel Tile (16:10 studio logo stage + live micro-dot + clean title).
 */
@Composable
private fun BroadcastChannelTile(
    channel: Channel,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val tileShape = RoundedCornerShape(18.dp)

    FocusSurface(
        onClick = onClick,
        modifier = modifier,
        shape = tileShape,
        containerColor = scheme.surfaceContainerLow,
        focusedContainerColor = scheme.surfaceContainerHigh,
        focusScale = 1.03f,
        contentAlignment = Alignment.TopStart,
        propagateMinConstraints = true
    ) { _ ->
        Column(modifier = Modifier.fillMaxWidth()) {
            // 16:10 Logo Stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(82.dp)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(if (isDark) Color(0xFF1A1E29) else Color(0xFFF1F3F7)),
                contentAlignment = Alignment.Center
            ) {
                RemoteImage(
                    url = channel.logo,
                    label = channel.name,
                    contentScale = ContentScale.Fit,
                    describe = false,
                    sizeHint = ImageSizeHint.Logo,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                )

                // Subtle broadcast LIVE dot in top-start
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(7.dp)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(SemanticLive)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 10.dp, top = 2.dp, bottom = 10.dp)
            ) {
                Text(
                    text = channel.name,
                    color = scheme.onSurface,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (channel.group.isNotBlank()) {
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = channel.group,
                        color = scheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun SeeAllShelfCard(
    remaining: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    FocusSurface(
        onClick = onClick,
        modifier = modifier.height(132.dp),
        shape = RoundedCornerShape(18.dp),
        containerColor = scheme.surfaceContainer,
        focusedContainerColor = scheme.primaryContainer,
        focusScale = 1.03f
    ) { _ ->
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(scheme.primary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "See all",
                    tint = scheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "+$remaining more",
                color = scheme.onSurface,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = "View all",
                color = scheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
private fun CategoryInlineGrid(
    category: LiveCategory?,
    channels: List<Channel>?,
    selectedGroup: String,
    onSelectGroup: (String) -> Unit,
    onChannelClick: (Channel, List<Channel>) -> Unit,
    isTv: Boolean,
    paddingH: androidx.compose.ui.unit.Dp,
    bottomClearance: androidx.compose.ui.unit.Dp
) {
    if (channels == null) {
        LiveHubSkeleton(paddingH = paddingH)
        return
    }
    if (channels.isEmpty()) {
        EmptyState(
            title = "No channels in ${category?.name ?: "category"}",
            message = "Try choosing another category above.",
            icon = Icons.Default.Tv
        )
        return
    }

    val groups = remember(channels) {
        val gs = channels.map { it.group.ifBlank { "General" } }.distinct().sorted()
        if (gs.size > 1) listOf("All") + gs else emptyList()
    }
    val visible = remember(channels, selectedGroup) {
        if (selectedGroup == "All") channels
        else channels.filter { it.group.ifBlank { "General" } == selectedGroup }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (groups.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = paddingH, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(items = groups, key = { "sub_$it" }) { g ->
                    CategoryChip(
                        label = g,
                        selected = selectedGroup == g,
                        onClick = { onSelectGroup(g) }
                    )
                }
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = if (isTv) 168.dp else 148.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = paddingH,
                end = paddingH,
                top = 8.dp,
                bottom = bottomClearance
            ),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            itemsIndexed(
                items = visible,
                key = { idx, ch -> "cg_${idx}_${ch.name}_${ch.url}" }
            ) { idx, ch ->
                BroadcastChannelTile(
                    channel = ch,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (idx == 0) Modifier.initialFocus() else Modifier),
                    onClick = { onChannelClick(ch, visible) }
                )
            }
        }
    }
}

@Composable
private fun LiveHubSkeleton(paddingH: androidx.compose.ui.unit.Dp) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = paddingH, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        ShimmerBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp),
            shape = RoundedCornerShape(24.dp)
        )
        repeat(3) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ShimmerBox(
                    modifier = Modifier
                        .width(150.dp)
                        .height(18.dp),
                    shape = RoundedCornerShape(8.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    repeat(3) {
                        ShimmerBox(
                            modifier = Modifier
                                .weight(1f)
                                .height(110.dp),
                            shape = RoundedCornerShape(18.dp)
                        )
                    }
                }
            }
        }
    }
}
