package com.streambd.iptv.ui.screens.live

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.streambd.iptv.data.models.Channel
import com.streambd.iptv.ui.components.ChannelBrowser
import com.streambd.iptv.ui.components.ChannelGridSkeleton
import com.streambd.iptv.ui.components.EmptyState
import com.streambd.iptv.ui.components.ErrorState
import com.streambd.iptv.ui.components.InlineRetryNotice
import com.streambd.iptv.ui.components.GroupChipsRow
import com.streambd.iptv.ui.components.GroupPickerDialog
import com.streambd.iptv.ui.components.ImageSizeHint
import com.streambd.iptv.ui.components.RemoteImage
import com.streambd.iptv.ui.theme.PlayzTextSecondary
import com.streambd.iptv.ui.components.SearchableTopBar
import com.streambd.iptv.ui.navigation.Routes
import com.streambd.iptv.ui.theme.AppTheme
import com.streambd.iptv.ui.theme.PlayzAppGlassBrush
import com.streambd.iptv.ui.theme.PlayzPrimary
import com.streambd.iptv.ui.viewmodels.MainViewModel

@Composable
fun LiveCategoryChannelsScreen(viewModel: MainViewModel, navController: NavController) {
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val allChannelsMap by viewModel.categoryChannels.collectAsStateWithLifecycle()
    val categoryLoading by viewModel.categoryLoading.collectAsStateWithLifecycle()
    val categoryErrors by viewModel.categoryErrors.collectAsStateWithLifecycle()

    val categoryName = selectedCategory?.name ?: ""
    val allChannels = allChannelsMap[categoryName]
    val loading = categoryName in categoryLoading
    val hasError = categoryName in categoryErrors
    val retry: () -> Unit = {
        selectedCategory?.let { viewModel.fetchChannelsForCategory(it.name, it.url, force = true) }
    }
    LaunchedEffect(selectedCategory?.name, selectedCategory?.url) {
        selectedCategory?.let { viewModel.fetchChannelsForCategory(it.name, it.url) }
    }

    var selectedGroup by rememberSaveable { mutableStateOf("All") }
    var isGroupsModalExpanded by rememberSaveable { mutableStateOf(false) }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var isSearchActive by rememberSaveable { mutableStateOf(false) }
    var isSearchFocused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    val d = AppTheme.dimens

    val groups = remember(allChannels) {
        val uniqueGroups = allChannels?.map { it.group }?.distinct()?.sorted() ?: emptyList()
        listOf("All") + uniqueGroups
    }

    val filteredChannels = remember(allChannels, selectedGroup, searchQuery) {
        val groupFiltered = if (selectedGroup == "All") allChannels
        else allChannels?.filter { it.group == selectedGroup }
        if (searchQuery.isBlank()) groupFiltered
        else groupFiltered?.filter { it.name.contains(searchQuery, ignoreCase = true) }
    }

    val currentPlaylist by rememberUpdatedState(filteredChannels ?: emptyList())

    val openChannel: (Channel) -> Unit = { channel ->
        viewModel.setCurrentPlaylist(currentPlaylist)
        viewModel.selectChannel(channel)
        navController.navigate(Routes.LIVE_PLAYER) {
            launchSingleTop = true
        }
    }

    BackHandler(enabled = isSearchActive) {
        if (isSearchFocused) {
            focusManager.clearFocus()
        } else {
            searchQuery = ""
            isSearchActive = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PlayzAppGlassBrush)
    ) {
        SearchableTopBar(
            title = categoryName,
            searchActive = isSearchActive,
            onSearchActiveChange = { isSearchActive = it },
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            searchPlaceholder = "Search channels…",
            navigationIcon = Icons.AutoMirrored.Filled.ArrowBack,
            navigationDescription = "Back",
            onNavigationClick = {
                if (isSearchActive) {
                    isSearchActive = false
                    searchQuery = ""
                } else {
                    navController.popBackStack()
                }
            },
            keepNavigationWhileSearching = true,
            onSearchFieldFocusChanged = { isSearchFocused = it },
            onRefresh = if (selectedCategory != null) retry else null
        )

        if (loading && !allChannels.isNullOrEmpty()) {
            LinearProgressIndicator(color = PlayzPrimary, modifier = Modifier.fillMaxWidth().height(3.dp))
        }
        if (hasError && !allChannels.isNullOrEmpty()) {
            InlineRetryNotice("Could not refresh channels. Showing the previous list.", onRetry = retry)
        }

        // Banner header, same arrangement as Live TV category detail:
        // provider logo banner, name + real channel count over gradient.
        if (!isSearchActive && selectedCategory != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp)
                    .background(Color(0xFF0E0E13))
            ) {
                selectedCategory?.logo?.takeIf { it.isNotBlank() }?.let { logo ->
                    RemoteImage(
                        url = logo,
                        label = categoryName,
                        contentScale = ContentScale.Fit,
                        describe = false,
                        sizeHint = ImageSizeHint.Logo,
                        fallbackColor = PlayzTextSecondary,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 48.dp, end = 48.dp, top = 14.dp, bottom = 48.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(80.dp)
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
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = categoryName,
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val count = allChannels?.size ?: 0
                    Text(
                        text = if (count > 0) "$count channels" else "Live channels",
                        color = PlayzTextSecondary,
                        fontSize = 12.5.sp,
                        maxLines = 1
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
        }

        GroupChipsRow(
            groups = groups,
            selectedGroup = selectedGroup,
            onSelect = { selectedGroup = it },
            onShowAll = { isGroupsModalExpanded = true }
        )

        when {
            selectedCategory == null -> EmptyState(
                title = "No category selected",
                message = "Return to Categories and choose one.",
                actionLabel = "Back",
                onAction = { navController.popBackStack() }
            )

            loading && allChannels.isNullOrEmpty() -> ChannelGridSkeleton(minCellWidth = d.channelCardWidth)

            hasError && allChannels.isNullOrEmpty() -> ErrorState(
                title = "Channels unavailable",
                message = "Could not load this category. Check your connection and try again.",
                onRetry = retry
            )

            allChannels == null -> ChannelGridSkeleton(minCellWidth = d.channelCardWidth)

            filteredChannels.isNullOrEmpty() -> EmptyState(
                title = "No channels available",
                message = if (searchQuery.isNotBlank()) "Try a different search." else null,
                actionLabel = if (allChannels.isEmpty() && searchQuery.isBlank()) "Refresh" else null,
                onAction = if (allChannels.isEmpty() && searchQuery.isBlank()) retry else null
            )

            else -> ChannelBrowser(
                channels = filteredChannels,
                selectedGroup = selectedGroup,
                onChannelClick = openChannel
            )
        }
    }

    if (isGroupsModalExpanded) {
        GroupPickerDialog(
            groups = groups,
            selectedGroup = selectedGroup,
            onSelect = {
                selectedGroup = it
                isGroupsModalExpanded = false
            },
            onDismiss = { isGroupsModalExpanded = false }
        )
    }
}
