package com.streambd.iptv.ui.navigation

import android.content.Intent
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.streambd.iptv.ui.screens.live.LiveCategoryChannelsScreen
import com.streambd.iptv.ui.screens.live.LivePlayerScreen
import com.streambd.iptv.ui.screens.main.MainScreen
import com.streambd.iptv.ui.screens.vod.TmdbDetailsScreen
import com.streambd.iptv.ui.screens.vod.SourceSelectionScreen
import com.streambd.iptv.ui.screens.vod.VodPlayerScreen
import com.streambd.iptv.ui.screens.playlists.PlaylistsScreen
import com.streambd.iptv.ui.screens.playlists.PlaylistChannelsScreen
import com.streambd.iptv.BuildConfig
import com.streambd.iptv.utils.DebugPlaybackTrace as Trace
import com.streambd.iptv.ui.viewmodels.MainViewModel
import com.streambd.iptv.ui.viewmodels.TmdbViewModel
import com.streambd.iptv.ui.viewmodels.PlaylistViewModel
import com.streambd.iptv.ui.viewmodels.PlaylistChannelsViewModel
import com.streambd.iptv.utils.PlaybackTuning
import com.streambd.iptv.utils.PlaybackService
import kotlinx.coroutines.delay

object Routes {
    const val SPLASH = "splash"
    const val MAIN = "main"
    const val LIVE_CATEGORY_CHANNELS = "live_category_channels"
    const val LIVE_PLAYER = "live_player"
    const val TMDB_DETAILS = "tmdb_details"
    const val PROVIDER_CATALOG = "provider_catalog"
    const val SOURCE_SELECTION = "source_selection"
    const val VOD_PLAYER = "vod_player"
    const val PLAYLISTS = "playlists"
    const val PLAYLIST_CHANNELS = "playlist_channels/{title}/{url}"
    const val ADMIN_CONVERTER = "admin_converter"
    const val SEARCH = "search"
}

@UnstableApi
@Composable
fun AppNavigation(
    mainViewModel: MainViewModel,
    tmdbViewModel: TmdbViewModel,
    playlistViewModel: PlaylistViewModel,
    playlistChannelsViewModel: PlaylistChannelsViewModel,
    hasUpdateAvailable: Boolean = false,
    onCheckUpdate: () -> Unit = {}
) {
    val navController = rememberNavController()
    val context = LocalContext.current

    // ── Engine tuning lives in PlaybackTuning (single source of truth) ──
    val trackSelector = remember { PlaybackTuning.buildTrackSelector(context) }

    val loadControl = remember { PlaybackTuning.buildLoadControl(context) }

    val renderersFactory = remember { PlaybackTuning.buildRenderersFactory(context) }

    val audioAttributes = remember {
        AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
    }

    val globalExoPlayer = remember {
        ExoPlayer.Builder(context, renderersFactory)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setUseLazyPreparation(true)
            .build()
            .apply { setRepeatMode(Player.REPEAT_MODE_OFF) }
    }

    // ── MediaSession: স্বয়ংক্রিয়ভাবে PiP ও নোটিফিকেশনে Play/Pause বাটন যুক্ত করবে ──
    val mediaSession = remember {
        MediaSession.Builder(context, globalExoPlayer).build()
    }

    var isPlayerPlaying by remember { mutableStateOf(false) }
    DisposableEffect(globalExoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                isPlayerPlaying = isPlaying
            }
        }
        globalExoPlayer.addListener(listener)
        onDispose { globalExoPlayer.removeListener(listener) }
    }

    // ── Foreground Service: keeps audio alive while the app is backgrounded ──
    //
    // The old code started AND stopped the service on every single
    // `isPlaying` flip. During channel zapping `isPlaying` flips several
    // times per zap (pause → resolve → prepare → play), so every channel
    // change created and destroyed a service and posted/removed a
    // notification — work that competes with the player for the main thread
    // exactly when the user wants the next channel to start.
    //
    // Stop is now debounced: the service is only torn down once playback has
    // actually been idle for a moment (paused/stopped), which makes zapping
    // free of service churn while still releasing the notification when the
    // user really stops watching.
    var playbackServiceRunning by remember { mutableStateOf(false) }

    LaunchedEffect(isPlayerPlaying) {
        val intent = Intent(context, PlaybackService::class.java)
        if (isPlayerPlaying) {
            if (!playbackServiceRunning) {
                runCatching {
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                        context.startForegroundService(intent)
                    } else {
                        context.startService(intent)
                    }
                    playbackServiceRunning = true
                }
            }
        } else {
            // Grace window absorbs the pause/prepare/play dance of a zap.
            delay(2_500L)
            if (!globalExoPlayer.isPlaying && playbackServiceRunning) {
                runCatching { context.stopService(intent) }
                playbackServiceRunning = false
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { context.stopService(Intent(context, PlaybackService::class.java)) }
            mediaSession.release()
            globalExoPlayer.release()
        }
    }

    // ── Safety net: stop playback when leaving player route ──
    val traceNavigationId = if (BuildConfig.DEBUG) remember(navController) { Trace.newNavigationId() } else 0
    DisposableEffect(navController) {
        if (BuildConfig.DEBUG) Trace.emit(Trace.Event.NAV_OBSERVER_ENTER, traceNavigationId)
        val playerRoutes = setOf(Routes.LIVE_PLAYER, Routes.VOD_PLAYER)
        val listener = NavController.OnDestinationChangedListener { _, destination, _ ->
            val arriving = destination.route
            if (BuildConfig.DEBUG) {
                // Only the coarse category is recorded; never a route or argument.
                val category = when (arriving) {
                    Routes.VOD_PLAYER -> 1
                    null -> -1
                    else -> 0
                }
                Trace.emit(Trace.Event.NAV_DESTINATION, traceNavigationId, a = category)
            }
            if (arriving != null && arriving !in playerRoutes) {
                if (globalExoPlayer.isPlaying || globalExoPlayer.playbackState != Player.STATE_IDLE) {
                    globalExoPlayer.stop()
                    globalExoPlayer.clearMediaItems()
                }
            }
        }
        navController.addOnDestinationChangedListener(listener)
        onDispose {
            navController.removeOnDestinationChangedListener(listener)
            if (BuildConfig.DEBUG) Trace.emit(Trace.Event.NAV_OBSERVER_LEAVE, traceNavigationId)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(navController = navController, startDestination = Routes.SPLASH) {
            composable(Routes.SPLASH) {
                val isTvModeEnabled by mainViewModel.isTvModeEnabled.collectAsStateWithLifecycle()
                val selectedChannel by mainViewModel.selectedChannel.collectAsStateWithLifecycle()
                com.streambd.iptv.ui.screens.splash.SplashScreen(
                    onTimeout = {
                        if (isTvModeEnabled && selectedChannel != null) {
                            navController.navigate(Routes.LIVE_PLAYER) { popUpTo(Routes.SPLASH) { inclusive = true } }
                        } else {
                            navController.navigate(Routes.MAIN) { popUpTo(Routes.SPLASH) { inclusive = true } }
                        }
                    }
                )
            }
            composable(Routes.MAIN) {
                MainScreen(
                    mainViewModel = mainViewModel,
                    tmdbViewModel = tmdbViewModel,
                    navController = navController,
                    hasUpdateAvailable = hasUpdateAvailable,
                    onCheckUpdate = onCheckUpdate
                )
            }
            composable(Routes.LIVE_CATEGORY_CHANNELS) {
                LiveCategoryChannelsScreen(mainViewModel, navController)
            }
            composable(Routes.LIVE_PLAYER) {
                LivePlayerScreen(mainViewModel, navController = navController, exoPlayer = globalExoPlayer, onEnterPiP = { })
            }
            composable(Routes.TMDB_DETAILS) {
                TmdbDetailsScreen(mainViewModel, tmdbViewModel, navController)
            }
            composable(Routes.PROVIDER_CATALOG) {
                com.streambd.iptv.ui.screens.providers.ProviderCatalogScreen(tmdbViewModel, navController)
            }
            composable(Routes.SOURCE_SELECTION) {
                SourceSelectionScreen(mainViewModel, tmdbViewModel, navController)
            }
            composable(Routes.VOD_PLAYER) {
                VodPlayerScreen(mainViewModel, tmdbViewModel, navController, globalExoPlayer)
            }
            composable(Routes.PLAYLISTS) {
                PlaylistsScreen(playlistViewModel, navController)
            }
            composable(Routes.PLAYLIST_CHANNELS) { backStackEntry ->
                // NOTE: androidx.navigation already Uri.decode's matched {title}/{url}
                // path arguments (NavDeepLink), so do NOT decode again here. A second
                // decode corrupts percent-escapes: e.g. an oxoo portal key "%24%25%24…"
                // became an invalid "%$f" escape + raw spaces, the api-key header went
                // out garbled, the portal rejected it and the playlist silently showed
                // zero channels. PlaylistsScreen now Uri.encode's both args, which is
                // the exact inverse of the library's decode.
                val title = backStackEntry.arguments?.getString("title") ?: "Playlist"
                val url = backStackEntry.arguments?.getString("url") ?: ""
                PlaylistChannelsScreen(title, url, playlistChannelsViewModel, mainViewModel, navController)
            }
            composable(Routes.SEARCH) {
                com.streambd.iptv.ui.screens.search.SearchScreen(mainViewModel, tmdbViewModel, navController)
            }
            composable(Routes.ADMIN_CONVERTER) {
                com.streambd.iptv.ui.screens.admin.AdminConverterScreen(navController)
            }
        }
    }
}
