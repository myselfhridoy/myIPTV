package com.streambd.iptv.ui.screens.live

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed as listItemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.streambd.iptv.data.models.Channel
import com.streambd.iptv.data.models.LiveCategory
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.components.AppSearchField
import com.streambd.iptv.ui.components.ChannelCard
import com.streambd.iptv.ui.components.CircularLogoTile
import com.streambd.iptv.ui.components.LiveBadge
import com.streambd.iptv.ui.components.ScreenHeader
import com.streambd.iptv.ui.components.SectionHeader
import com.streambd.iptv.ui.components.EmptyState
import com.streambd.iptv.ui.components.ErrorState
import com.streambd.iptv.ui.components.InlineRetryNotice
import com.streambd.iptv.ui.components.FocusSurface
import com.streambd.iptv.ui.components.GroupChipsRow
import com.streambd.iptv.ui.components.GroupPickerDialog
import com.streambd.iptv.ui.components.ImageSizeHint
import com.streambd.iptv.ui.components.RemoteImage
import com.streambd.iptv.ui.components.ShimmerBox
import com.streambd.iptv.ui.components.initialFocus
import com.streambd.iptv.ui.navigation.Routes
import com.streambd.iptv.ui.theme.AppTheme
import com.streambd.iptv.ui.theme.PlayzAppGlassBrush
import com.streambd.iptv.ui.theme.PlayzCardStroke
import com.streambd.iptv.ui.theme.PlayzLiveRed
import com.streambd.iptv.ui.theme.PlayzPrimary
import com.streambd.iptv.ui.theme.PlayzTabActiveGlow
import com.streambd.iptv.ui.theme.PlayzTextSecondary
import com.streambd.iptv.ui.theme.PlayzToolbar
import com.streambd.iptv.ui.viewmodels.MainViewModel

/**
 * Live TV, restructured as a scrolling page:
 *  • Root: two-line header, featured channel 16:9 hero (LIVE badge +
 *    Play, no invented EPG), Live Channels circular-logo rail,
 *    Live TV Providers large logo tile rail, full category grid below.
 *  • Category detail: banner header with provider logo, group chips,
 *    channel logo overlay grid (logo fills the tile).
 * Root search opens the unified Search route; in-category search stays.
 */
@Composable
fun LiveTvScreen(
    viewModel: MainViewModel,
    navController: NavController,
    @Suppress("UNUSED_PARAMETER") onMenuClick: (() -> Unit)? = null
) {
    val categories by viewModel.liveCategories.collectAsStateWithLifecycle()
    val allChannelsMap by viewModel.categoryChannels.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoadingLive.collectAsStateWithLifecycle()
    val categoriesError by viewModel.liveCategoriesError.collectAsStateWithLifecycle()
    val categoryLoading by viewModel.categoryLoading.collectAsStateWithLifecycle()
    val categoryErrors by viewModel.categoryErrors.collectAsStateWithLifecycle()

    var selectedCategoryName by rememberSaveable { mutableStateOf<String?>(null) }

    // Home's "Browse Sources" rail picks a category through the ViewModel;
    // honour it here so the tap lands inside that category, not the grid.
    val vmSelectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    LaunchedEffect(vmSelectedCategory) {
        vmSelectedCategory?.let { selectedCategoryName = it.name }
    }
    var selectedSubGroup by rememberSaveable { mutableStateOf("All") }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showGroupDialog by rememberSaveable { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    val device = LocalDeviceProfile.current
    val isTv = device.isTv
    val isPhonePortrait = !isTv && !device.isLandscape && device.screenWidthDp < 600
    val d = AppTheme.dimens

    // Hoisted above `when (selectedCategoryName)` so returning from any category preserves exact scroll position!
    val rootListState = rememberLazyListState()

    val categoryColumns = if (isPhonePortrait) GridCells.Fixed(2) else GridCells.Adaptive(minSize = 190.dp)
    val channelColumns = if (isPhonePortrait) GridCells.Fixed(3) else GridCells.Adaptive(minSize = d.channelCardWidth)

    // Fetch channels immediately when user taps a category
    LaunchedEffect(categories, selectedCategoryName, isLoading) {
        val catName = selectedCategoryName ?: return@LaunchedEffect
        val picked = categories.firstOrNull { it.name == catName }
        if (picked == null) {
            // A restored/removed category must not leave a permanent skeleton.
            if (!isLoading) selectedCategoryName = null
            return@LaunchedEffect
        }
        selectedSubGroup = "All"
        if (allChannelsMap[picked.name] == null) {
            viewModel.fetchChannelsForCategory(picked.name, picked.url)
        }
    }

    // Prefetch the first few sources so the hero + Live Channels rail
    // have real channels, same pattern as Home. Guarded by the cache
    // map so it never double-fetches a loaded category.
    LaunchedEffect(categories) {
        categories.take(3).forEach { cat ->
            if (allChannelsMap[cat.name].isNullOrEmpty()) {
                viewModel.fetchChannelsForCategory(cat.name, cat.url)
            }
        }
    }

    BackHandler(enabled = searchOpen || selectedCategoryName != null) {
        when {
            searchOpen -> {
                searchQuery = ""
                searchOpen = false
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

    val railChannels = remember(allLoadedChannels) { allLoadedChannels.take(24) }
    val featuredChannel = remember(allLoadedChannels) {
        allLoadedChannels.firstOrNull { it.logo.isNotBlank() } ?: allLoadedChannels.firstOrNull()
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
            selectedCategoryName == null -> emptyList()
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

    val activeCategory = categories.firstOrNull { it.name == selectedCategoryName }
    val retryActive: () -> Unit = {
        if (activeCategory == null) viewModel.fetchLiveCategories()
        else viewModel.fetchChannelsForCategory(activeCategory.name, activeCategory.url, force = true)
    }
    val hasVisibleCache = if (selectedCategoryName == null) categories.isNotEmpty()
        else !selectedCategoryChannels.isNullOrEmpty()
    val activeLoading = if (selectedCategoryName == null) isLoading
        else selectedCategoryName?.let { it in categoryLoading } == true
    val activeError = if (selectedCategoryName == null) categoriesError
        else selectedCategoryName?.let { it in categoryErrors } == true

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PlayzAppGlassBrush)
    ) {
        if (selectedCategoryName == null) {
            ScreenHeader(
                title = "Live TV",
                subtitle = "Live Channels",
                onRefresh = retryActive,
                onSearch = {
                    navController.navigate(Routes.SEARCH) { launchSingleTop = true }
                }
            )
        } else {
            // Category detail: banner header with the provider logo.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isTv) 190.dp else 150.dp)
                    .background(Color(0xFF0E0E13))
            ) {
                activeCategory?.logo?.takeIf { it.isNotBlank() }?.let { logo ->
                    RemoteImage(
                        url = logo,
                        label = selectedCategoryName.orEmpty(),
                        contentScale = ContentScale.Fit,
                        describe = false,
                        sizeHint = ImageSizeHint.Logo,
                        fallbackColor = PlayzTextSecondary,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 48.dp, end = 48.dp, top = 28.dp, bottom = 52.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(90.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0xF2000000))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = selectedCategoryName.orEmpty(),
                        color = Color.White,
                        fontSize = if (isTv) 30.sp else 24.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val count = selectedCategoryChannels?.size ?: 0
                    Text(
                        text = if (count > 0) "$count channels" else "Live channels",
                        color = PlayzTextSecondary,
                        fontSize = 13.sp,
                        maxLines = 1
                    )
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FocusSurface(
                        onClick = {
                            selectedCategoryName = null
                            selectedSubGroup = "All"
                            searchQuery = ""
                            searchOpen = false
                        },
                        modifier = Modifier.size(40.dp),
                        shape = CircleShape,
                        containerColor = Color(0x66000000),
                        focusedContainerColor = PlayzPrimary,
                        ringColor = Color.White,
                        showRing = false,
                        focusScale = 1f
                    ) { _ ->
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Live TV",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    FocusSurface(
                        onClick = retryActive,
                        modifier = Modifier.size(40.dp),
                        shape = CircleShape,
                        containerColor = Color(0x66000000),
                        focusedContainerColor = PlayzPrimary,
                        ringColor = Color.White,
                        showRing = false,
                        focusScale = 1f
                    ) { _ ->
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh",
                            tint = Color.White,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    FocusSurface(
                        onClick = { searchOpen = !searchOpen; if (!searchOpen) searchQuery = "" },
                        modifier = Modifier.size(40.dp),
                        shape = CircleShape,
                        containerColor = Color(0x66000000),
                        focusedContainerColor = PlayzPrimary,
                        ringColor = Color.White,
                        showRing = false,
                        focusScale = 1f
                    ) { _ ->
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "Search in category",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
            if (searchOpen) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    AppSearchField(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = "Search in $selectedCategoryName…",
                        autoFocus = true
                    )
                }
            }
        }

        if (activeLoading && hasVisibleCache) {
            LinearProgressIndicator(
                color = PlayzPrimary,
                trackColor = PlayzToolbar,
                modifier = Modifier.fillMaxWidth().height(3.dp)
            )
        }
        if (activeError && hasVisibleCache) {
            InlineRetryNotice(
                message = if (selectedCategoryName == null)
                    "Could not refresh categories. Showing the previous list."
                else "Could not refresh channels. Showing the previous list.",
                onRetry = retryActive
            )
        }

        when {
            // ROOT: scrolling page — featured hero, circular channel rail,
            // provider tile rail, then the full category grid.
            selectedCategoryName == null -> {
                when {
                    isLoading && categories.isEmpty() -> PlayzCategoryGridSkeleton(columns = categoryColumns)

                    categories.isEmpty() && categoriesError -> ErrorState(
                        title = "Categories unavailable",
                        message = "Could not load categories. Check your connection and try again.",
                        onRetry = { viewModel.fetchLiveCategories() }
                    )

                    categories.isEmpty() -> EmptyState(
                        title = "No categories available",
                        message = "The category list is empty.",
                        icon = Icons.Filled.Tv,
                        actionLabel = "Refresh",
                        onAction = { viewModel.fetchLiveCategories() }
                    )

                    else -> {
                        val gridColumnsCount = if (isPhonePortrait) 2 else if (isTv) 5 else 4
                        LazyColumn(
                            state = rootListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = d.bottomBarClearance)
                        ) {
                            if (featuredChannel != null) {
                                item(key = "featured") {
                                    FeaturedChannelHero(
                                        channel = featuredChannel,
                                        isTv = isTv,
                                        modifier = if (isTv) Modifier.initialFocus(key = featuredChannel.url) else Modifier,
                                        onPlay = { openChannel(featuredChannel, railChannels) }
                                    )
                                    Spacer(Modifier.height(18.dp))
                                }
                            }

                            if (railChannels.isNotEmpty()) {
                                item(key = "live_channels") {
                                    SectionHeader(title = "Live Channels")
                                    if (isTv) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState())
                                                .focusGroup()
                                                .padding(horizontal = d.screenPaddingH, vertical = 4.dp),
                                            horizontalArrangement = Arrangement.spacedBy(18.dp)
                                        ) {
                                            railChannels.take(18).forEach { channel ->
                                                CircularLogoTile(
                                                    name = channel.name,
                                                    logoUrl = channel.logo,
                                                    modifier = Modifier.width(104.dp),
                                                    onClick = { openChannel(channel, railChannels) }
                                                )
                                            }
                                        }
                                    } else {
                                        LazyRow(
                                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                                        ) {
                                            items(
                                                items = railChannels,
                                                key = { "${it.name}|${it.url}" }
                                            ) { channel ->
                                                CircularLogoTile(
                                                    name = channel.name,
                                                    logoUrl = channel.logo,
                                                    modifier = Modifier.width(84.dp),
                                                    onClick = { openChannel(channel, railChannels) }
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(18.dp))
                                }
                            }

                            item(key = "providers") {
                                SectionHeader(title = "Live TV Providers")
                                if (isTv) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState())
                                            .focusGroup()
                                            .padding(horizontal = d.screenPaddingH, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        categories.take(15).forEach { category ->
                                            PlayzCategoryCard(
                                                category = category,
                                                modifier = Modifier.width(230.dp),
                                                onClick = {
                                                    selectedCategoryName = category.name
                                                    selectedSubGroup = "All"
                                                }
                                            )
                                        }
                                    }
                                } else {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(
                                            items = categories.take(15),
                                            key = { "prov_${it.name}" }
                                        ) { category ->
                                            PlayzCategoryCard(
                                                category = category,
                                                modifier = Modifier.width(168.dp),
                                                onClick = {
                                                    selectedCategoryName = category.name
                                                    selectedSubGroup = "All"
                                                }
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(18.dp))
                            }

                            item(key = "categories_header") {
                                SectionHeader(title = "Categories")
                            }

                            val chunked = categories.chunked(gridColumnsCount)
                            listItemsIndexed(
                                items = chunked,
                                key = { idx, _ -> "catrow_$idx" }
                            ) { rowIndex, rowCategories ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = if (isTv) d.screenPaddingH else 12.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    rowCategories.forEachIndexed { colIndex, category ->
                                        PlayzCategoryCard(
                                            category = category,
                                            modifier = Modifier
                                                .weight(1f)
                                                .then(
                                                    if (rowIndex == 0 && colIndex == 0 && isTv && featuredChannel == null)
                                                        Modifier.initialFocus(key = categories.isNotEmpty())
                                                    else Modifier
                                                ),
                                            onClick = {
                                                selectedCategoryName = category.name
                                                selectedSubGroup = "All"
                                            }
                                        )
                                    }
                                    repeat(gridColumnsCount - rowCategories.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // CATEGORY DETAIL: chips + channel logo overlay grid
            else -> {
                if (!searchOpen && subGroups.size > 1) {
                    GroupChipsRow(
                        groups = subGroups,
                        selectedGroup = selectedSubGroup,
                        onSelect = { selectedSubGroup = it },
                        onShowAll = { showGroupDialog = true }
                    )
                }

                when {
                    activeLoading && selectedCategoryChannels.isNullOrEmpty() -> PlayzChannelGridSkeleton(columns = channelColumns)

                    activeError && selectedCategoryChannels.isNullOrEmpty() -> ErrorState(
                        title = "Channels unavailable",
                        message = "Could not load this category. Check your connection and try again.",
                        onRetry = retryActive
                    )

                    selectedCategoryChannels == null -> PlayzChannelGridSkeleton(columns = channelColumns)

                    visibleChannels.isEmpty() -> EmptyState(
                        title = "Channels not available!",
                        message = if (searchQuery.isNotBlank()) "Try a different keyword." else null,
                        icon = Icons.Filled.Tv,
                        actionLabel = if (selectedCategoryChannels.isEmpty() && searchQuery.isBlank()) "Refresh" else null,
                        onAction = if (selectedCategoryChannels.isEmpty() && searchQuery.isBlank()) retryActive else null
                    )

                    else -> {
                        LazyVerticalGrid(
                            columns = channelColumns,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 10.dp,
                                end = 10.dp,
                                top = 6.dp,
                                bottom = d.bottomBarClearance
                            ),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(
                                items = visibleChannels,
                                key = { idx, ch -> "ch_${idx}_${ch.name}_${ch.url}" }
                            ) { idx, channel ->
                                ChannelCard(
                                    name = channel.name,
                                    logoUrl = channel.logo,
                                    isLive = true,
                                    modifier = if (idx == 0 && isTv) Modifier.initialFocus() else Modifier,
                                    onClick = { openChannel(channel, visibleChannels) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showGroupDialog && subGroups.isNotEmpty()) {
        GroupPickerDialog(
            groups = subGroups,
            selectedGroup = selectedSubGroup,
            onSelect = {
                selectedSubGroup = it
                showGroupDialog = false
            },
            onDismiss = { showGroupDialog = false }
        )
    }
}

/**
 * Featured live channel: inset 16:9 card, logo artwork, LIVE badge,
 * channel name and a Play pill. No invented now-playing/EPG text —
 * the subtitle is the channel's real group when it has one.
 */
@Composable
private fun FeaturedChannelHero(
    channel: Channel,
    isTv: Boolean,
    modifier: Modifier = Modifier,
    onPlay: () -> Unit
) {
    val d = AppTheme.dimens
    FocusSurface(
        onClick = onPlay,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = if (isTv) d.screenPaddingH else 16.dp)
            .aspectRatio(if (isTv) 21f / 9f else 16f / 9f),
        shape = RoundedCornerShape(4.dp),
        containerColor = Color(0xFF0E0E13),
        focusedContainerColor = PlayzTabActiveGlow,
        restingBorderColor = PlayzCardStroke,
        ringColor = Color.White,
        contentAlignment = Alignment.Center,
        propagateMinConstraints = true
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            RemoteImage(
                url = channel.logo,
                label = channel.name,
                contentScale = ContentScale.Fit,
                describe = false,
                sizeHint = ImageSizeHint.Logo,
                fallbackColor = PlayzTextSecondary,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 56.dp, end = 56.dp, top = 20.dp, bottom = 76.dp)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(120.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0xE6000000))
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LiveBadge()
                    if (channel.group.isNotBlank()) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = channel.group,
                            color = PlayzTextSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = channel.name,
                        color = Color.White,
                        fontSize = if (isTv) 28.sp else 22.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Row(
                        modifier = Modifier
                            .height(38.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xFFE50914))
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Play",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

/**
 * Overlay brand tile (Netflix style): the logo fills the whole tile and
 * the name sits on a bottom gradient — no separate name strip, so the
 * whole grid reads at a glance.
 */
@Composable
private fun PlayzCategoryCard(
    category: LiveCategory,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasLogo = !category.logo.isNullOrBlank()
    val fallbackPalette = listOf(
        Color(0xFF1E88E5), Color(0xFF00897B), Color(0xFFE53935),
        Color(0xFF8E24AA), Color(0xFFF4511E), Color(0xFF3949AB)
    )
    val badgeBg = fallbackPalette[(category.name.hashCode() and 0x7FFFFFFF) % fallbackPalette.size]
    val channelCount = category.channels.size

    FocusSurface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(4.dp),
        containerColor = if (hasLogo) Color(0xFF0E0E13) else badgeBg,
        focusedContainerColor = PlayzTabActiveGlow,
        restingBorderColor = PlayzCardStroke,
        ringColor = PlayzPrimary,
        contentAlignment = Alignment.Center,
        propagateMinConstraints = true
    ) { _ ->
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.5f)
        ) {
            if (hasLogo) {
                RemoteImage(
                    url = category.logo,
                    label = category.name,
                    contentScale = ContentScale.Fit,
                    describe = false,
                    sizeHint = ImageSizeHint.Logo,
                    fallbackColor = PlayzTextSecondary,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 40.dp)
                )
            } else {
                Text(
                    text = category.name.trim().take(2).uppercase(),
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(bottom = 32.dp)
                )
            }
            // Bottom gradient so the overlay name stays readable on any logo.
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(64.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0xE6000000))
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = category.name,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (channelCount > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(PlayzLiveRed)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "$channelCount channels",
                            color = Color(0xFFD2D7E1),
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayzCategoryGridSkeleton(columns: GridCells) {
    LazyVerticalGrid(
        columns = columns,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        userScrollEnabled = false
    ) {
        items(12) {
            ShimmerBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(116.dp),
                shape = RoundedCornerShape(10.dp)
            )
        }
    }
}

@Composable
private fun PlayzChannelGridSkeleton(columns: GridCells) {
    LazyVerticalGrid(
        columns = columns,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        userScrollEnabled = false
    ) {
        items(16) {
            ShimmerBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.84f),
                shape = RoundedCornerShape(8.dp)
            )
        }
    }
}
