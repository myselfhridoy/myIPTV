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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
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
import com.streambd.iptv.ui.theme.FlixooBar
import com.streambd.iptv.ui.theme.FlixooBlack
import com.streambd.iptv.ui.theme.FlixooDivider
import com.streambd.iptv.ui.theme.FlixooGlass10
import com.streambd.iptv.ui.theme.FlixooGlass20
import com.streambd.iptv.ui.theme.FlixooPrimary
import com.streambd.iptv.ui.theme.FlixooSurface
import com.streambd.iptv.ui.theme.FlixooWhiteCard
import com.streambd.iptv.ui.viewmodels.MainViewModel

private const val INITIAL_ALL_FETCH_COUNT = 6

/**
 * Exact Flixoo Pure Dark Live TV Screen (`tv_channels_view_all_screen.dart`):
 *  • Flixoo top bar: translucent pill (`[☰ Live TV]`) + circular Search & Filter buttons
 *  • Flixoo `#222222` Filter Dialog (`Categories` chips with `#D50055` border + `Reset` & `Apply`)
 *  • Quick horizontal `6.dp` Flixoo category filter pills (`All` + every playlist category)
 *  • Exact Flixoo 3-column crisp `#FFFFFF` white rounded channel logo card grid on `#000000` black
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

    // Auto-populate the first few categories in "All" mode so channels appear immediately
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

    // When search opens, fetch remaining categories in background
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

    // All loaded channels (deduplicated) for "All" mode and global search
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

    // Selected category channels & sub-groups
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
    val isFilterActive = selectedCategoryName != null || selectedSubGroup != "All"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FlixooBlack)
    ) {
        // 1. Exact Flixoo Top Bar
        FlixooLiveTopBar(
            title = selectedCategoryName ?: "All TV Channels",
            isFiltered = isFilterActive,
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
            onPillClick = {
                when {
                    selectedCategoryName != null -> {
                        selectedCategoryName = null
                        selectedSubGroup = "All"
                    }
                    onMenuClick != null && !isTv -> onMenuClick()
                }
            },
            showBackInPill = selectedCategoryName != null,
            showMenuInPill = selectedCategoryName == null && onMenuClick != null && !isTv,
            onOpenFilter = { showFilterModal = true }
        )

        // Subtle Flixoo progress bar while searching/loading all categories
        AnimatedVisibility(visible = searchOpen && searchLoadProgress != null) {
            val progress = searchLoadProgress
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = d.screenPaddingH, vertical = 6.dp)
            ) {
                LinearProgressIndicator(
                    progress = {
                        if (progress != null && progress.second > 0) {
                            (progress.first.toFloat() / progress.second.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                    },
                    color = FlixooPrimary,
                    trackColor = FlixooGlass10,
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(50))
                )
            }
        }

        // 2. Horizontal Flixoo Category Filter Pills (`6.dp` radius)
        if (categories.isNotEmpty() && !searchOpen) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = d.screenPaddingH, vertical = 10.dp),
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

        // Active Filter summary bar (exact Flixoo `Filtered` + `Clear All` row)
        if (!searchOpen && (selectedCategoryName != null || subGroups.isNotEmpty())) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (selectedCategoryName != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = d.screenPaddingH, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${selectedCategoryName} (${visibleChannels.size})",
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Clear All",
                            color = Color.White.copy(alpha = 0.55f),
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable {
                                    selectedCategoryName = null
                                    selectedSubGroup = "All"
                                }
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }

                if (subGroups.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = d.screenPaddingH, vertical = 6.dp),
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
            }
        }

        // 3. Main Content: Flixoo 3-Column Crisp White Channel Card Grid
        val isCategoryLoading = selectedCategoryName != null && selectedCategoryChannels == null
        when {
            (isLoading && categories.isEmpty()) || isCategoryLoading ||
                (selectedCategoryName == null && allLoadedChannels.isEmpty() && categories.isNotEmpty()) -> {
                FlixooLiveGridSkeleton(columns = gridColumns)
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
                        start = d.screenPaddingH,
                        end = d.screenPaddingH,
                        top = 6.dp,
                        bottom = d.bottomBarClearance
                    ),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Compact Continue Watching bar when user has a recent channel
                    val resume = lastSelectedChannel
                    if (!searchOpen && selectedCategoryName == null && resume != null) {
                        item(
                            key = "continue_watching",
                            span = { GridItemSpan(maxLineSpan) }
                        ) {
                            FlixooResumeChannelBanner(
                                channel = resume,
                                onClick = { openChannel(resume, visibleChannels) }
                            )
                        }
                    }

                    itemsIndexed(
                        items = visibleChannels,
                        key = { idx, ch -> "flixoo_ch_${idx}_${ch.name}_${ch.url}" }
                    ) { idx, channel ->
                        ChannelCard(
                            name = channel.name,
                            logoUrl = channel.logo,
                            modifier = if (idx == 0 && isTv) Modifier.initialFocus() else Modifier,
                            onClick = { openChannel(channel, visibleChannels) }
                        )
                    }

                    // Load remaining categories CTA if viewing "All" and more exist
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
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(FlixooGlass20)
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

    // 4. Exact Flixoo Filter Modal (`TvChannelsBottomSheetContent`)
    if (showFilterModal && categories.isNotEmpty()) {
        FlixooCategoryFilterDialog(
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
private fun FlixooLiveTopBar(
    title: String,
    isFiltered: Boolean,
    searchOpen: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onToggleSearch: () -> Unit,
    onPillClick: () -> Unit,
    showBackInPill: Boolean,
    showMenuInPill: Boolean,
    onOpenFilter: () -> Unit
) {
    val d = AppTheme.dimens

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(FlixooBlack)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = d.screenPaddingH, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (searchOpen) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(FlixooGlass20)
                        .clickable(onClick = onToggleSearch),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Close search",
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    AppSearchField(
                        query = searchQuery,
                        onQueryChange = onSearchQueryChange,
                        placeholder = "Search channels…",
                        autoFocus = true
                    )
                }
            } else {
                // Exact Flixoo left translucent rounded pill
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(100.dp))
                        .background(FlixooGlass20)
                        .clickable(onClick = onPillClick)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showBackInPill) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "All channels",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                    } else if (showMenuInPill) {
                        Icon(
                            imageVector = Icons.Filled.Menu,
                            contentDescription = "Menu",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = title,
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.weight(1f))

                // Flixoo circular Search icon button
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(FlixooGlass20)
                        .clickable(onClick = onToggleSearch),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "Search channels",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(Modifier.width(10.dp))

                // Flixoo circular Filter button (turns `#D50055` when filter active)
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (isFiltered) FlixooPrimary else FlixooGlass20)
                        .clickable(onClick = onOpenFilter),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = "Filter categories",
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        HorizontalDivider(
            color = FlixooDivider,
            thickness = 0.8.dp,
            modifier = Modifier.padding(horizontal = d.screenPaddingH)
        )
    }
}

@Composable
private fun FlixooResumeChannelBanner(
    channel: Channel,
    onClick: () -> Unit
) {
    FocusSurface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        containerColor = FlixooSurface,
        focusedContainerColor = FlixooBar,
        restingBorderColor = Color.White.copy(alpha = 0.10f)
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
                    .clip(RoundedCornerShape(8.dp))
                    .background(FlixooWhiteCard),
                contentAlignment = Alignment.Center
            ) {
                RemoteImage(
                    url = channel.logo,
                    label = channel.name,
                    contentScale = ContentScale.Fit,
                    describe = false,
                    sizeHint = ImageSizeHint.Logo,
                    fallbackColor = Color(0xFF1F1F24),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(5.dp)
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
                        color = Color.White.copy(alpha = 0.62f),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = channel.name,
                    color = Color.White,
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
                    .background(FlixooPrimary),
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
private fun FlixooCategoryFilterDialog(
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
                .clip(RoundedCornerShape(14.dp))
                .background(FlixooBar)
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Filter Channels",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(FlixooGlass10)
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

            Spacer(Modifier.height(14.dp))
            Text(
                text = "Categories",
                color = Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium
            )
            Spacer(Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val allSelected = draftCategory == null
                    FlixooFilterChip(
                        label = "All Channels",
                        selected = allSelected,
                        onClick = { draftCategory = null }
                    )
                    categories.forEach { cat ->
                        FlixooFilterChip(
                            label = cat.name,
                            selected = draftCategory == cat.name,
                            onClick = { draftCategory = cat.name }
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = FlixooDivider, thickness = 0.8.dp)
            Spacer(Modifier.height(14.dp))

            // Exact Flixoo `Reset` + `Apply` dual button row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(FlixooGlass20)
                        .clickable(onClick = onReset),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Reset",
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(FlixooPrimary)
                        .clickable { onApply(draftCategory) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Apply",
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun FlixooFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) FlixooPrimary.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.05f))
            .border(
                width = 1.dp,
                color = if (selected) FlixooPrimary else Color.White.copy(alpha = 0.12f),
                shape = RoundedCornerShape(6.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            color = Color.White,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

@Composable
private fun FlixooLiveGridSkeleton(columns: GridCells) {
    val d = AppTheme.dimens
    LazyVerticalGrid(
        columns = columns,
        contentPadding = PaddingValues(horizontal = d.screenPaddingH, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        userScrollEnabled = false
    ) {
        items(12) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                ShimmerBox(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.06f),
                    shape = RoundedCornerShape(8.dp)
                )
                Spacer(Modifier.height(6.dp))
                ShimmerBox(
                    modifier = Modifier
                        .fillMaxWidth(0.75f)
                        .height(11.dp),
                    shape = RoundedCornerShape(4.dp)
                )
            }
        }
    }
}
