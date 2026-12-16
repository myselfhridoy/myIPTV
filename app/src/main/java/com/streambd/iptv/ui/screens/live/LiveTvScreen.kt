package com.streambd.iptv.ui.screens.live

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.ui.graphics.StrokeCap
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
import com.streambd.iptv.ui.components.AppSearchField
import com.streambd.iptv.ui.components.ChannelCard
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
import com.streambd.iptv.ui.theme.PlayzCardBg
import com.streambd.iptv.ui.theme.PlayzCardStroke
import com.streambd.iptv.ui.theme.PlayzLiveRed
import com.streambd.iptv.ui.theme.PlayzPrimary
import com.streambd.iptv.ui.theme.PlayzTabActiveGlow
import com.streambd.iptv.ui.theme.PlayzTextPrimary
import com.streambd.iptv.ui.theme.PlayzTextSecondary
import com.streambd.iptv.ui.theme.PlayzToolbar
import com.streambd.iptv.ui.theme.PlayzWhite
import com.streambd.iptv.ui.viewmodels.MainViewModel

/**
 * Exact PlayZ TV Categories & Channels Flow (Screenshots 5, 6, 7, 8, 9, 10, 11):
 *  • Root state (`selectedCategoryName == null`):
 *      - Top bar: `Categories` + Refresh + Search
 *      - **3-Column PlayZ Category Grid** (Screenshot 5: `#121A27` bordered cards with large circular logo + centered title)
 *  • Category opened (`selectedCategoryName != null` — keeps floating capsule bottom bar visible just like Screenshots 7–10!):
 *      - Top bar: `← CategoryName` + Refresh + Search
 *      - Exact PlayZ **`☰ Choose` + horizontal pill group chips** (solid `#3A5BFE` active pill + Screenshot 11 searchable Choose dialog!)
 *      - **4-Column PlayZ Channel Grid** (Screenshots 7–10: compact bordered cards with circular white logo + name)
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
    val searchLoadProgress by viewModel.searchLoadProgress.collectAsStateWithLifecycle()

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
    val categoryGridState = rememberLazyGridState()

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

    // Load all categories when global search is opened from root Categories screen
    LaunchedEffect(searchOpen, selectedCategoryName, categories) {
        if (searchOpen && selectedCategoryName == null && categories.isNotEmpty()) {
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
    val unresolvedSearchErrors = categories.any { it.name in categoryErrors && allChannelsMap[it.name] == null }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PlayzAppGlassBrush)
    ) {
        // 1. Exact PlayZ TV Top Bar (`Categories` or `← CategoryName`, plus Refresh & Search)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PlayzToolbar)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (searchOpen) {
                FocusSurface(
                    onClick = {
                        searchQuery = ""
                        searchOpen = false
                        viewModel.cancelSearchLoad()
                    },
                    modifier = Modifier.size(38.dp),
                    shape = CircleShape,
                    containerColor = Color.Transparent,
                    focusedContainerColor = PlayzPrimary,
                    ringColor = Color.White,
                    showRing = false,
                    focusScale = 1f
                ) { _ ->
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Close search",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    AppSearchField(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = if (selectedCategoryName != null) "Search in $selectedCategoryName…" else "Search channels…",
                        autoFocus = true
                    )
                }
            } else {
                if (selectedCategoryName != null) {
                    FocusSurface(
                        onClick = {
                            selectedCategoryName = null
                            selectedSubGroup = "All"
                        },
                        modifier = Modifier.size(38.dp),
                        shape = CircleShape,
                        containerColor = Color.Transparent,
                        focusedContainerColor = PlayzPrimary,
                        ringColor = Color.White,
                        showRing = false,
                        focusScale = 1f
                    ) { _ ->
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Categories",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                } else {
                    Spacer(Modifier.width(4.dp))
                }

                Text(
                    text = selectedCategoryName ?: "Categories",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                FocusSurface(
                    onClick = retryActive,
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
                        contentDescription = "Refresh",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(Modifier.width(4.dp))

                FocusSurface(
                    onClick = { searchOpen = true },
                    modifier = Modifier.size(38.dp),
                    shape = CircleShape,
                    containerColor = Color.Transparent,
                    focusedContainerColor = PlayzPrimary,
                    ringColor = Color.White,
                    showRing = false,
                    focusScale = 1f
                ) { _ ->
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "Search",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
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
        if (searchOpen && selectedCategoryName == null && searchLoadProgress == null && unresolvedSearchErrors) {
            InlineRetryNotice(
                message = "Some categories could not be searched.",
                onRetry = { viewModel.loadAllCategoriesForSearch() }
            )
        }

        // Background preload progress bar while searching globally
        AnimatedVisibility(visible = searchOpen && selectedCategoryName == null && searchLoadProgress != null) {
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

        // 2. Main Body: Either 3-Column Categories Grid (Screenshot 5) OR 4-Column Channels Grid (Screenshots 7-10)
        when {
            // Global search results across all channels
            searchOpen && selectedCategoryName == null && searchQuery.isNotBlank() -> {
                if (categories.isEmpty() && categoriesError) {
                    ErrorState(
                        title = "Categories unavailable",
                        message = "Could not load categories. Check your connection and try again.",
                        onRetry = { viewModel.fetchLiveCategories() }
                    )
                } else if (visibleChannels.isEmpty()) {
                    EmptyState(
                        title = if (searchLoadProgress != null || isLoading) "Loading channels…" else "Channels not available!",
                        message = if (searchLoadProgress != null || isLoading) "Searching available categories." else "Try another channel name.",
                        icon = Icons.Filled.Tv
                    )
                } else {
                    LazyVerticalGrid(
                        columns = channelColumns,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 10.dp,
                            end = 10.dp,
                            top = 10.dp,
                            bottom = d.bottomBarClearance
                        ),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(
                            items = visibleChannels,
                            key = { idx, ch -> "gs_${idx}_${ch.name}_${ch.url}" }
                        ) { _, channel ->
                            ChannelCard(
                                name = channel.name,
                                logoUrl = channel.logo,
                                onClick = { openChannel(channel, visibleChannels) }
                            )
                        }
                    }
                }
            }

            // ROOT VIEW: Exact PlayZ TV 3-Column Categories Grid (Screenshot 5)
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
                        LazyVerticalGrid(
                            state = categoryGridState,
                            columns = categoryColumns,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 10.dp,
                                end = 10.dp,
                                top = 10.dp,
                                bottom = d.bottomBarClearance
                            ),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(
                                items = categories,
                                key = { idx, cat -> "cat_${idx}_${cat.name}" }
                            ) { idx, category ->
                                PlayzCategoryCard(
                                    category = category,
                                    // key = "data arrived": the first card is
                                    // only composed once the categories exist,
                                    // and the key makes initialFocus fire then.
                                    modifier = if (idx == 0 && isTv)
                                        Modifier.initialFocus(key = categories.isNotEmpty())
                                    else Modifier,
                                    onClick = {
                                        selectedCategoryName = category.name
                                        selectedSubGroup = "All"
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // CATEGORY CHANNELS VIEW: Exact PlayZ TV `☰ Choose` + 4-Column Channel Grid (Screenshots 7-10)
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

    // Exact PlayZ TV Screenshot 11 Searchable `Choose` Group Picker Dialog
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
        shape = RoundedCornerShape(18.dp),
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
                        .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 42.dp)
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
