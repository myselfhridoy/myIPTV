package com.streambd.iptv.ui.screens.main

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.adaptive.NavigationStyle
import com.streambd.iptv.ui.navigation.AppMenuItem
import com.streambd.iptv.ui.navigation.MainTab
import com.streambd.iptv.ui.navigation.Routes
import com.streambd.iptv.ui.screens.events.LiveEventsScreen
import com.streambd.iptv.ui.screens.home.HomeScreen
import com.streambd.iptv.ui.screens.live.LiveTvScreen
import com.streambd.iptv.ui.screens.stream.StreamScreen
import com.streambd.iptv.ui.screens.vod.VodScreen
import com.streambd.iptv.ui.viewmodels.LiveEventsViewModel
import com.streambd.iptv.ui.viewmodels.MainViewModel
import com.streambd.iptv.ui.viewmodels.TmdbViewModel
import com.streambd.iptv.utils.AnalyticsLogger
import com.streambd.iptv.utils.PlayerPreferences
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun MainScreen(
    mainViewModel: MainViewModel,
    tmdbViewModel: TmdbViewModel,
    navController: NavController,
    hasUpdateAvailable: Boolean = false,
    onCheckUpdate: () -> Unit = {}
) {
    val context = LocalContext.current
    val device = LocalDeviceProfile.current
    val actions = rememberAppActions()
    val scope = rememberCoroutineScope()
    val tabStateHolder = rememberSaveableStateHolder()

    var selectedIndex by rememberSaveable { mutableStateOf(0) }
    val selectedTab = MainTab.fromIndex(selectedIndex)

    var showExitDialog by remember { mutableStateOf(false) }
    var showMoreDialog by remember { mutableStateOf(false) }
    var showCopyrightDialog by remember { mutableStateOf(false) }
    var showTvModeConfigDialog by remember { mutableStateOf(false) }

    val isTvModeEnabled by mainViewModel.isTvModeEnabled.collectAsStateWithLifecycle()
    var portraitPlayer by remember { mutableStateOf(PlayerPreferences.isPortraitPlayerEnabled(context)) }

    val turnOffTvMode: () -> Unit = {
        scope.launch {
            mainViewModel.toggleTvMode(false)
            delay(150)
            actions.restartApp()
        }
    }

    val logFeature: (String) -> Unit = { key ->
        AnalyticsLogger.logFeatureUsed(context = context, feature = key)
    }

    val labelOf: (AppMenuItem) -> String = { item ->
        when (item) {
            AppMenuItem.TvMode -> if (isTvModeEnabled) "TV Mode: ON" else "TV Mode: OFF"
            AppMenuItem.PortraitPlayer ->
                if (portraitPlayer) "Portrait Player: ON" else "Portrait Player: OFF"
            else -> item.label
        }
    }

    val onMenuItem: (AppMenuItem) -> Unit = { item ->
        when (item) {
            AppMenuItem.TvMode ->
                if (!isTvModeEnabled) showTvModeConfigDialog = true else turnOffTvMode()
            AppMenuItem.PortraitPlayer -> {
                portraitPlayer = !portraitPlayer
                PlayerPreferences.setPortraitPlayerEnabled(context, portraitPlayer)
                Toast.makeText(
                    context,
                    if (portraitPlayer) "Portrait playback enabled"
                    else "Fullscreen landscape playback enabled",
                    Toast.LENGTH_SHORT
                ).show()
            }
            AppMenuItem.Playlists -> navController.navigate(Routes.PLAYLISTS)
            AppMenuItem.Notice -> actions.showNotice()
            AppMenuItem.JoinUs -> actions.openTelegram()
            AppMenuItem.Copyright -> showCopyrightDialog = true
            AppMenuItem.Share -> actions.shareApp()
            AppMenuItem.CheckUpdate -> onCheckUpdate()
            AppMenuItem.More -> showMoreDialog = true
            AppMenuItem.Exit -> showExitDialog = true
        }
    }

    if (showExitDialog) {
        ExitDialog(
            onDismiss = { showExitDialog = false },
            onConfirm = {
                showExitDialog = false
                actions.exitApp()
            }
        )
    }

    if (showCopyrightDialog) {
        CopyrightDialog(onDismiss = { showCopyrightDialog = false })
    }

    if (showMoreDialog) {
        MoreDialog(
            items = AppMenuItem.MoreDialog,
            labelOf = labelOf,
            onItemClick = { item ->
                showMoreDialog = false
                onMenuItem(item)
            },
            onDismiss = { showMoreDialog = false }
        )
    }

    if (showTvModeConfigDialog) {
        TvModeConfigDialog(
            mainViewModel = mainViewModel,
            onDismiss = { showTvModeConfigDialog = false },
            onConfirm = {
                showTvModeConfigDialog = false
                scope.launch {
                    delay(150)
                    actions.restartApp()
                }
            }
        )
    }

    val tabContent: @Composable (openMenu: () -> Unit) -> Unit = { _ ->
        if (device.reduceMotion) {
            tabStateHolder.SaveableStateProvider(selectedTab.key) {
                MainTabContent(
                    tab = selectedTab,
                    mainViewModel = mainViewModel,
                    tmdbViewModel = tmdbViewModel,
                    navController = navController,
                    isTvModeEnabled = isTvModeEnabled,
                    isPortraitPlayerEnabled = portraitPlayer,
                    hasUpdateAvailable = hasUpdateAvailable,
                    onSelectTab = { selectedIndex = it.ordinal },
                    onMenuItem = onMenuItem,
                    onOpenAdmin = { navController.navigate(Routes.ADMIN_CONVERTER) }
                )
            }
        } else {
            Crossfade(
                targetState = selectedTab,
                animationSpec = tween(durationMillis = 150),
                label = "mainTabCrossfade"
            ) { tab ->
                tabStateHolder.SaveableStateProvider(tab.key) {
                    MainTabContent(
                        tab = tab,
                        mainViewModel = mainViewModel,
                        tmdbViewModel = tmdbViewModel,
                        navController = navController,
                        isTvModeEnabled = isTvModeEnabled,
                        isPortraitPlayerEnabled = portraitPlayer,
                        hasUpdateAvailable = hasUpdateAvailable,
                        onSelectTab = { selectedIndex = it.ordinal },
                        onMenuItem = onMenuItem,
                        onOpenAdmin = { navController.navigate(Routes.ADMIN_CONVERTER) }
                    )
                }
            }
        }
    }

    when (device.navigationStyle) {
        NavigationStyle.Drawer -> TvShell(
            selectedTab = selectedTab,
            onTabSelected = { tab ->
                logFeature(tab.key)
                selectedIndex = tab.ordinal
            },
            onMenuItem = { item ->
                logFeature(item.key)
                onMenuItem(item)
            },
            onExitRequested = { showExitDialog = true },
            content = tabContent
        )

        NavigationStyle.BottomBar, NavigationStyle.Rail -> MobileShell(
            selectedTab = selectedTab,
            onTabSelected = { tab ->
                if (tab != selectedTab) logFeature(tab.key)
                selectedIndex = tab.ordinal
            },
            onBackToStart = { selectedIndex = MainTab.Events.ordinal },
            drawerItems = AppMenuItem.PhoneDrawer,
            labelOf = labelOf,
            onMenuItem = onMenuItem,
            onOpenAdmin = { navController.navigate(Routes.ADMIN_CONVERTER) },
            onExitRequested = { showExitDialog = true },
            useRail = device.navigationStyle == NavigationStyle.Rail,
            content = tabContent
        )
    }
}

@Composable
private fun MainTabContent(
    tab: MainTab,
    mainViewModel: MainViewModel,
    tmdbViewModel: TmdbViewModel,
    navController: NavController,
    isTvModeEnabled: Boolean,
    isPortraitPlayerEnabled: Boolean,
    hasUpdateAvailable: Boolean,
    onSelectTab: (MainTab) -> Unit,
    onMenuItem: (AppMenuItem) -> Unit,
    onOpenAdmin: () -> Unit
) {
    when (tab) {
        MainTab.Events -> {
            val eventsViewModel: LiveEventsViewModel = viewModel()
            var showAllEvents by rememberSaveable { mutableStateOf(false) }
            BackHandler(enabled = showAllEvents) { showAllEvents = false }
            if (showAllEvents) {
                LiveEventsScreen(
                    eventsViewModel = eventsViewModel,
                    mainViewModel = mainViewModel,
                    navController = navController,
                    onMenuClick = null
                )
            } else {
                HomeScreen(
                    mainViewModel = mainViewModel,
                    tmdbViewModel = tmdbViewModel,
                    eventsViewModel = eventsViewModel,
                    onOpenMedia = { media ->
                        tmdbViewModel.selectMedia(media)
                        navController.navigate(Routes.TMDB_DETAILS) { launchSingleTop = true }
                    },
                    onOpenChannel = { channel, playlist ->
                        mainViewModel.setCurrentPlaylist(playlist)
                        mainViewModel.selectChannel(channel)
                        navController.navigate(Routes.LIVE_PLAYER) { launchSingleTop = true }
                    },
                    onOpenCategory = { category ->
                        mainViewModel.selectCategory(category)
                        onSelectTab(MainTab.LiveTv)
                    },
                    onOpenEvents = { showAllEvents = true },
                    onOpenMovies = { onSelectTab(MainTab.Media) },
                    onOpenLiveTv = { onSelectTab(MainTab.LiveTv) },
                    onOpenProvider = { provider ->
                        tmdbViewModel.selectProvider(provider)
                        navController.navigate(Routes.PROVIDER_CATALOG) { launchSingleTop = true }
                    },
                    onOpenSearch = {
                        navController.navigate(Routes.SEARCH) { launchSingleTop = true }
                    }
                )
            }
        }
        MainTab.LiveTv -> LiveTvScreen(
            viewModel = mainViewModel,
            navController = navController,
            onMenuClick = null
        )
        MainTab.Media -> VodScreen(
            viewModel = tmdbViewModel,
            navController = navController,
            onMenuClick = null
        )
        // "More" tab: Network Stream opens from inside it (no Stream tab).
        MainTab.Settings -> {
            val addonSyncState by mainViewModel.addonSyncState.collectAsStateWithLifecycle()
            var showNetworkStream by rememberSaveable { mutableStateOf(false) }
            BackHandler(enabled = showNetworkStream) { showNetworkStream = false }
            if (showNetworkStream) {
                StreamScreen(
                    mainViewModel = mainViewModel,
                    tmdbViewModel = tmdbViewModel,
                    navController = navController,
                    onMenuClick = null
                )
            } else SettingsScreen(
                isTvModeEnabled = isTvModeEnabled,
                isPortraitPlayerEnabled = isPortraitPlayerEnabled,
                hasUpdateAvailable = hasUpdateAvailable,
                addonSyncState = addonSyncState,
                onSyncAddons = mainViewModel::syncAddons,
                onOpenNetworkStream = { showNetworkStream = true },
                onMenuItem = onMenuItem,
                onOpenAdmin = onOpenAdmin,
                onOpenMedia = { media ->
                    tmdbViewModel.selectMedia(media)
                    navController.navigate(Routes.TMDB_DETAILS) { launchSingleTop = true }
                },
                onOpenSearch = {
                    navController.navigate(Routes.SEARCH) { launchSingleTop = true }
                }
            )
        }
    }
}
