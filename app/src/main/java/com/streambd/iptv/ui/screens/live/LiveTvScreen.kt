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
import com.streambd.iptv.ui.theme.PlayzPrimary
import com.streambd.iptv.ui.theme.PlayzSurface
import com.streambd.iptv.ui.theme.PlayzTabActiveGlow
import com.streambd.iptv.ui.theme.PlayzTextPrimary
import com.streambd.iptv.ui.theme.PlayzTextSecondary
import com.streambd.iptv.ui.theme.PlayzToolbar
import com.streambd.iptv.ui.theme.PlayzWhite
import com.streambd.iptv.ui.viewmodels.MainViewModel

/**
 * StreamPlay 6.0 Live TV categories and channels.
 * Preserves channel loading, search, group filters, playback and remote focus behaviour.
 */
@Composable
fun LiveTvScreen(
    viewModel: MainViewModel,
    navController: NavController,
    @Suppress("UNUSED_PARAMETER") onMenuClick: (() -> Unit)? = null
) {
    val categories by viewModel.liveCategories.collectAsState()
    val allChannelsMap by viewModel.categoryChannels.collectAsState()
    val isLoading by viewModel.isLoadingLive.collectAsState()
    val categoriesError by viewModel.liveCategoriesError.collectAsState()
    val categoryLoading by viewModel.categoryLoading.collectAsState()
    val categoryErrors by viewModel.categoryErrors.collectAsState()
    val searchLoadProgress by viewModel.searchLoadProgress.collectAsState()

    var selectedCategoryName by rememberSaveable { mutableStateOf<String?>(null) }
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

    val categoryColumns = if (isPhonePortrait) GridCells.Fixed(2) else GridCells.Adaptive(minSize = 176.dp)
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
                .padding(horizontal = 12.dp, vertical = 10.dp),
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

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "STREAMPLAY",
                        color = PlayzPrimary,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.6.sp
                    )
                    Text(
                        text = selectedCategoryName ?: "Live TV",
                        color = Color.White,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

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

        // Cinematic Live TV overview: shown on the category landing page only.
        if (selectedCategoryName == null && !searchOpen) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (isTv) 28.dp else 14.dp, vertical = if (isTv) 18.dp else 8.dp)
            ) {
                androidx.compose.material3.Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(if (isTv) 24.dp else 18.dp),
                    color = PlayzSurface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, PlayzCardStroke)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = if (isTv) 26.dp else 17.dp, vertical = if (isTv) 24.dp else 17.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "LIVE • NOW STREAMING",
                                color = PlayzPrimary,
                                fontSize = if (isTv) 12.sp else 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.6.sp
                            )
                            Text(
                                text = "Explore Live TV",
                                color = Color.White,
                                fontSize = if (isTv) 27.sp else 21.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                            Text(
                                text = "Your channels, organized by category.",
                                color = PlayzTextSecondary,
                                fontSize = if (isTv) 14.sp else 12.sp,
                                modifier = Modifier.padding(top = 3.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = categories.size.toString(),
                                color = Color.White,
                                fontSize = if (isTv) 30.sp else 24.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "CATEGORIES",
                                color = PlayzTextSecondary,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.padding(top = 16.dp, start = 3.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "BROWSE CHANNELS",
                            color = Color.White,
                            fontSize = if (isTv) 16.sp else 13.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        )
                        Text(
                            text = "Choose a category to get started",
                            color = PlayzTextSecondary,
                            fontSize = if (isTv) 12.sp else 10.sp
                        )
                    }
                    Text(
                        text = if (isLoading) "UPDATING" else "ALL SOURCES",
                        color = PlayzPrimary,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp
                    )
                }
            }
        }

        // 2. Main Body: category and channel browsing grids.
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
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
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
                                    channelCount = allChannelsMap[category.name]?.size,
                                    compact = isPhonePortrait,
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
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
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
 * Exact PlayZ TV Category Card (Screenshot 5):
 *  • `#121A27` card, `10dp` corners, `1dp` `#33FFFFFF` border
 *  • Centered large circular category logo (`64dp`) + centered white name below
 */
@Composable
private fun PlayzCategoryCard(
    category: LiveCategory,
    channelCount: Int?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val hasLogo = !category.logo.isNullOrBlank()
    val fallbackPalette = listOf(
        Color(0xFF1E88E5), Color(0xFF00897B), Color(0xFFE53935),
        Color(0xFF8E24AA), Color(0xFFF4511E), Color(0xFF3949AB)
    )
    val badgeBg = fallbackPalette[(category.name.hashCode() and 0x7FFFFFFF) % fallbackPalette.size]

    FocusSurface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .then(if (compact) Modifier.height(142.dp) else Modifier),
        shape = RoundedCornerShape(16.dp),
        containerColor = PlayzCardBg,
        focusedContainerColor = PlayzTabActiveGlow,
        restingBorderColor = PlayzCardStroke,
        ringColor = PlayzPrimary,
        contentAlignment = if (compact) Alignment.Center else Alignment.CenterStart,
        propagateMinConstraints = true
    ) { _ ->
        if (compact) {
            // Three-column phone grids are too narrow for a horizontal logo + title row.
            // Stack the artwork and label so category names keep their natural word shape.
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 7.dp, vertical = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(badgeBg.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (hasLogo) {
                        RemoteImage(
                            url = category.logo,
                            label = category.name,
                            modifier = Modifier.fillMaxSize().padding(5.dp),
                            contentScale = ContentScale.Fit,
                            sizeHint = ImageSizeHint.Logo
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Tv,
                            contentDescription = null,
                            tint = badgeBg,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Spacer(Modifier.height(7.dp))
                Text(
                    text = category.name,
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
                if (channelCount != null) {
                    Text(
                        text = "$channelCount CHANNELS",
                        color = PlayzTextSecondary,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.5.sp,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(badgeBg.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (hasLogo) {
                        RemoteImage(
                            url = category.logo,
                            label = category.name,
                            modifier = Modifier.fillMaxSize().padding(7.dp),
                            contentScale = ContentScale.Fit,
                            sizeHint = ImageSizeHint.Logo
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Tv,
                            contentDescription = null,
                            tint = badgeBg,
                            modifier = Modifier.size(27.dp)
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = category.name,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = channelCount?.let { "$it CHANNELS" } ?: "CHANNELS",
                        color = PlayzTextSecondary,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.7.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                Text(
                    text = "›",
                    color = PlayzPrimary,
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Light
                )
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
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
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
