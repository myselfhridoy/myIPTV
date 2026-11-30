package com.streambd.iptv.ui.screens.live

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.navigation.NavController
import com.streambd.iptv.data.models.Channel
import com.streambd.iptv.data.models.LiveCategory
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.components.AppSearchField
import com.streambd.iptv.ui.components.CategoryChip
import com.streambd.iptv.ui.components.ChannelCard
import com.streambd.iptv.ui.components.EmptyState
import com.streambd.iptv.ui.components.FocusSurface
import com.streambd.iptv.ui.components.ImageSizeHint
import com.streambd.iptv.ui.components.LiveBadge
import com.streambd.iptv.ui.components.RemoteImage
import com.streambd.iptv.ui.components.ShimmerBox
import com.streambd.iptv.ui.components.initialFocus
import com.streambd.iptv.ui.navigation.Routes
import com.streambd.iptv.ui.theme.AppTheme
import com.streambd.iptv.ui.theme.PlayzAppGlassBrush
import com.streambd.iptv.ui.theme.PlayzCardBg
import com.streambd.iptv.ui.theme.PlayzCardStroke
import com.streambd.iptv.ui.theme.PlayzPrimary
import com.streambd.iptv.ui.theme.PlayzSurface
import com.streambd.iptv.ui.theme.PlayzTabActiveGlow
import com.streambd.iptv.ui.theme.PlayzTextPrimary
import com.streambd.iptv.ui.theme.PlayzTextSecondary
import com.streambd.iptv.ui.theme.PlayzToolbar
import com.streambd.iptv.ui.theme.PlayzWhite
import com.streambd.iptv.ui.viewmodels.MainViewModel

private const val INITIAL_ALL_FETCH_COUNT = 6

/**
 * Exact PlayZ TV Live Channels Screen (`fragment_channel.xml` + `item_channel.xml`):
 *  • Flat `#1E2638` PlayZ Top Toolbar (`Live TV` + Search)
 *  • Exact PlayZ `[☰ Choose]` Category Picker chip + Horizontal Outlined Category Pills (`CustomChipStyle`)
 *  • Signature PlayZ 3-Column Dark-Navy (`#121A27`) Bordered Grid with `66dp` Circular White Logo Badges
 *  • Midnight Navy Glass Gradient Canvas (`PlayzAppGlassBrush`)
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
    var showFilterModal by rememberSaveable { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    val device = LocalDeviceProfile.current
    val isTv = device.isTv
    val d = AppTheme.dimens

    val gridColumns = if (!isTv && !device.isLandscape && device.screenWidthDp < 600) {
        GridCells.Fixed(3)
    } else {
        GridCells.Adaptive(minSize = d.channelCardWidth)
    }

    LaunchedEffect(categories, selectedCategoryName) {
        if (selectedCategoryName == null) {
            categories.take(INITIAL_ALL_FETCH_COUNT).forEach { cat ->
                if (allChannelsMap[cat.name] == null) {
                    viewModel.fetchChannelsForCategory(cat.name, cat.url)
                }
            }
        } else {
            selectedSubGroup = "All"
            val picked = categories.firstOrNull { it.name == selectedCategoryName }
            if (picked != null && allChannelsMap[picked.name] == null) {
                viewModel.fetchChannelsForCategory(picked.name, picked.url)
            }
        }
    }

    LaunchedEffect(searchOpen, categories) {
        if (searchOpen && categories.isNotEmpty()) {
            viewModel.loadAllCategoriesForSearch()
        }
    }

    BackHandler(enabled = searchOpen || selectedCategoryName != null) {
        when {
            searchOpen -> {
                searchQuery = ""
                searchOpen = false
                viewModel.cancelSearchLoad()
                focusManager.clearFocus()
            }
            selectedCategoryName != null -> {
                selectedCategoryName = null
                selectedSubGroup = "All"
            }
        }
    }

    val openChannel: (Channel, List<Channel>) -> Unit = { channel, playlist ->
        viewModel.setCurrentPlaylist(playlist)
        viewModel.selectChannel(channel)
        navController.navigate(Routes.LIVE_PLAYER) { launchSingleTop = true }
    }

    val allLoadedChannels = remember(allChannelsMap, categories) {
        val seen = HashSet<String>()
        buildList {
            categories.forEach { cat ->
                allChannelsMap[cat.name].orEmpty().forEach { ch ->
                    val key = "${ch.name.lowercase()}|${ch.url}"
                    if (seen.add(key)) add(ch)
                }
            }
        }
    }

    val selectedCategoryChannels = remember(allChannelsMap, selectedCategoryName) {
        selectedCategoryName?.let { allChannelsMap[it] }
    }
    val subGroups = remember(selectedCategoryChannels) {
        val unique = selectedCategoryChannels.orEmpty()
            .map { it.group.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
        if (unique.size > 1) listOf("All") + unique else emptyList()
    }

    val visibleChannels = remember(
        searchOpen, searchQuery, selectedCategoryName, selectedSubGroup,
        allLoadedChannels, selectedCategoryChannels
    ) {
        val base = when {
            searchOpen && searchQuery.isNotBlank() -> allLoadedChannels
            selectedCategoryName == null -> allLoadedChannels
            else -> {
                val catList = selectedCategoryChannels.orEmpty()
                if (selectedSubGroup == "All") catList
                else catList.filter { it.group.equals(selectedSubGroup, ignoreCase = true) }
            }
        }
        if (searchQuery.isBlank()) base
        else base.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.group.contains(searchQuery, ignoreCase = true)
        }
    }

    val unloadedCount = remember(categories, allChannelsMap) {
        categories.count { allChannelsMap[it.name] == null }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PlayzAppGlassBrush)
    ) {
        // 1. Exact PlayZ TV `#1E2638` Flat Toolbar
        PlayzLiveTopBar(
            title = selectedCategoryName ?: "Live TV",
            searchOpen = searchOpen,
            searchQuery = searchQuery,
            onSearchQueryChange = { searchQuery = it },
            onToggleSearch = {
                if (searchOpen) {
                    searchQuery = ""
                    searchOpen = false
                    viewModel.cancelSearchLoad()
                } else {
                    searchOpen = true
                }
            },
            onNavClick = {
                when {
                    selectedCategoryName != null -> {
                        selectedCategoryName = null
                        selectedSubGroup = "All"
                    }
                    onMenuClick != null && !isTv -> onMenuClick()
                }
            },
            showBack = selectedCategoryName != null,
            showMenu = selectedCategoryName == null && onMenuClick != null && !isTv
        )

        // Search category preload progress bar
        AnimatedVisibility(visible = searchOpen && searchLoadProgress != null) {
            val progress = searchLoadProgress
            LinearProgressIndicator(
                progress = {
                    if (progress != null && progress.second > 0) {
                        (progress.first.toFloat() / progress.second.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                },
                color = PlayzPrimary,
                trackColor = PlayzToolbar,
                strokeCap = StrokeCap.Round,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
            )
        }

        // 2. Exact PlayZ TV `[☰ Choose]` + Horizontal Category Pills (`fragment_channel.xml`)
        if (categories.isNotEmpty() && !searchOpen) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // PlayZ `btnSelectPlaylist` ("Choose")
                Row(
                    modifier = Modifier
                        .padding(start = 12.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (selectedCategoryName != null) PlayzTabActiveGlow else PlayzCardBg)
                        .border(
                            width = 1.dp,
                            color = if (selectedCategoryName != null) PlayzPrimary else PlayzCardStroke,
                            shape = RoundedCornerShape(18.dp)
                        )
                        .clickable { showFilterModal = true }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.FilterList,
                        contentDescription = "Choose category",
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "Choose",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium
                    )
                }

                LazyRow(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item(key = "cat_all") {
                        CategoryChip(
                            label = "All",
                            selected = selectedCategoryName == null,
                            onClick = {
                                selectedCategoryName = null
                                selectedSubGroup = "All"
                            }
                        )
                    }
                    items(categories, key = { it.name }) { cat ->
                        CategoryChip(
                            label = cat.name,
                            selected = selectedCategoryName == cat.name,
                            onClick = {
                                selectedCategoryName = cat.name
                                selectedSubGroup = "All"
                            }
                        )
                    }
                }
            }
        }

        // Optional sub-group chips inside a chosen playlist category
        if (!searchOpen && subGroups.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(subGroups, key = { "sub_$it" }) { grp ->
                    CategoryChip(
                        label = grp,
                        selected = selectedSubGroup == grp,
                        onClick = { selectedSubGroup = grp }
                    )
                }
            }
        }

        // 3. Exact PlayZ TV 3-Column Circular-White-Logo Channel Grid
        val isCategoryLoading = selectedCategoryName != null && selectedCategoryChannels == null
        when {
            (isLoading && categories.isEmpty()) || isCategoryLoading ||
                (selectedCategoryName == null && allLoadedChannels.isEmpty() && categories.isNotEmpty()) -> {
                PlayzLiveGridSkeleton(columns = gridColumns)
            }

            visibleChannels.isEmpty() -> {
                EmptyState(
                    title = if (searchQuery.isNotBlank()) "No channels found" else "No channels available",
                    message = if (searchQuery.isNotBlank()) {
                        "Try another keyword or clear your filter."
                    } else {
                        "Check your connection or pick another category."
                    },
                    icon = Icons.Filled.Tv
                )
            }

            else -> {
                LazyVerticalGrid(
                    columns = gridColumns,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = 6.dp,
                        bottom = d.bottomBarClearance
                    ),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val resume = lastSelectedChannel
                    if (!searchOpen && selectedCategoryName == null && resume != null) {
                        item(
                            key = "continue_watching",
                            span = { GridItemSpan(maxLineSpan) }
                        ) {
                            PlayzResumeChannelBanner(
                                channel = resume,
                                onClick = { openChannel(resume, visibleChannels) }
                            )
                        }
                    }

                    itemsIndexed(
                        items = visibleChannels,
                        key = { idx, ch -> "playz_ch_${idx}_${ch.name}_${ch.url}" }
                    ) { idx, channel ->
                        ChannelCard(
                            name = channel.name,
                            logoUrl = channel.logo,
                            modifier = if (idx == 0 && isTv) Modifier.initialFocus() else Modifier,
                            onClick = { openChannel(channel, visibleChannels) }
                        )
                    }

                    if (!searchOpen && selectedCategoryName == null && unloadedCount > 0) {
                        item(
                            key = "load_more_categories",
                            span = { GridItemSpan(maxLineSpan) }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(PlayzCardBg)
                                        .border(1.dp, PlayzPrimary, RoundedCornerShape(10.dp))
                                        .clickable { viewModel.loadAllCategoriesForSearch() }
                                        .padding(horizontal = 20.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = "Load all categories (+$unloadedCount more)",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFilterModal && categories.isNotEmpty()) {
        PlayzCategoryPickerDialog(
            categories = categories,
            currentCategory = selectedCategoryName,
            onReset = {
                selectedCategoryName = null
                selectedSubGroup = "All"
                showFilterModal = false
            },
            onApply = { picked ->
                selectedCategoryName = picked
                selectedSubGroup = "All"
                showFilterModal = false
            },
            onDismiss = { showFilterModal = false }
        )
    }
}

@Composable
private fun PlayzLiveTopBar(
    title: String,
    searchOpen: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onToggleSearch: () -> Unit,
    onNavClick: () -> Unit,
    showBack: Boolean,
    showMenu: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(PlayzToolbar)
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (searchOpen) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggleSearch),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Close search",
                    tint = Color.White,
                    modifier = Modifier.size(21.dp)
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
                AppSearchField(
                    query = searchQuery,
                    onQueryChange = onSearchQueryChange,
                    placeholder = "Search channels…",
                    autoFocus = true
                )
            }
        } else {
            if (showBack || showMenu) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onNavClick),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (showBack) Icons.AutoMirrored.Filled.ArrowBack else Icons.Filled.Menu,
                        contentDescription = if (showBack) "All channels" else "Menu",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(6.dp))
            }

            Text(
                text = title,
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggleSearch),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = "Search channels",
                    tint = Color.White,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}

@Composable
private fun PlayzResumeChannelBanner(
    channel: Channel,
    onClick: () -> Unit
) {
    FocusSurface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        containerColor = PlayzCardBg,
        focusedContainerColor = PlayzTabActiveGlow,
        restingBorderColor = PlayzCardStroke,
        ringColor = PlayzPrimary
    ) { _ ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(PlayzWhite)
                    .border(1.dp, PlayzCardStroke, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                RemoteImage(
                    url = channel.logo,
                    label = channel.name,
                    contentScale = ContentScale.Fit,
                    describe = false,
                    sizeHint = ImageSizeHint.Logo,
                    fallbackColor = Color(0xFF121A27),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(6.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LiveBadge()
                    Text(
                        text = "Continue Watching",
                        color = PlayzTextSecondary,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = channel.name,
                    color = PlayzTextPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(PlayzPrimary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "Resume",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlayzCategoryPickerDialog(
    categories: List<LiveCategory>,
    currentCategory: String?,
    onReset: () -> Unit,
    onApply: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    var draftCategory by remember(currentCategory) { mutableStateOf(currentCategory) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(PlayzSurface)
                .border(1.dp, PlayzCardStroke, RoundedCornerShape(16.dp))
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Choose Category",
                    color = PlayzTextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(PlayzToolbar)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close",
                        tint = Color.White,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CategoryChip(
                        label = "All Channels",
                        selected = draftCategory == null,
                        onClick = { draftCategory = null }
                    )
                    categories.forEach { cat ->
                        CategoryChip(
                            label = cat.name,
                            selected = draftCategory == cat.name,
                            onClick = { draftCategory = cat.name }
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = PlayzCardStroke, thickness = 0.8.dp)
            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(PlayzToolbar)
                        .border(1.dp, PlayzCardStroke, RoundedCornerShape(10.dp))
                        .clickable(onClick = onReset),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Reset",
                        color = PlayzTextPrimary,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(PlayzPrimary)
                        .clickable { onApply(draftCategory) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Apply",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayzLiveGridSkeleton(columns: GridCells) {
    LazyVerticalGrid(
        columns = columns,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        userScrollEnabled = false
    ) {
        items(12) {
            ShimmerBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp),
                shape = RoundedCornerShape(10.dp)
            )
        }
    }
}
