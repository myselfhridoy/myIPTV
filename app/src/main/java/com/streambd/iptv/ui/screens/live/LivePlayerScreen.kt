package com.streambd.iptv.ui.screens.live

import android.content.Intent
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.content.pm.ActivityInfo
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.navigation.NavController
import com.streambd.iptv.R
import com.streambd.iptv.data.models.Channel
import com.streambd.iptv.ui.components.FullscreenChannelDrawer
import com.streambd.iptv.ui.components.awaitFocus
import com.streambd.iptv.ui.components.PlayerGestureHud
import com.streambd.iptv.ui.components.PlayerGestureKind
import com.streambd.iptv.ui.components.PlayerRevealContainer
import com.streambd.iptv.ui.components.PlayerWindowEffect
import com.streambd.iptv.ui.components.playerBrightnessVolumeGestures
import com.streambd.iptv.ui.components.rememberPlayerOrientationController
import com.streambd.iptv.ui.components.resetPlayerBrightness
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.utils.PlayerPreferences
import com.streambd.iptv.ui.viewmodels.PlayerListEntry
import android.content.res.Configuration
import androidx.compose.ui.platform.LocalConfiguration
import com.streambd.iptv.ui.components.ChannelInfoCard
import com.streambd.iptv.ui.components.ChannelNumberBadge
import com.streambd.iptv.ui.components.PlaybackErrorPanel
import com.streambd.iptv.ui.components.PlayerLoadingIndicator
import com.streambd.iptv.ui.components.SiteVerificationDialog
import com.streambd.iptv.ui.components.rememberLoadingElapsed
import com.streambd.iptv.ui.components.rememberPlayerProgress
import com.streambd.iptv.ui.components.SourceSelectionDialog
import com.streambd.iptv.ui.components.TrackSelectionDialog
import com.streambd.iptv.ui.viewmodels.MainViewModel
import com.streambd.iptv.ui.viewmodels.primarySourceUrl
import com.streambd.iptv.utils.MediaResolver
import com.streambd.iptv.utils.PlayerSurfacePolicy
import com.streambd.iptv.utils.PlaybackLogger
import com.streambd.iptv.utils.WebVerificationSupport
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class VideoScaleMode(val title: String, val shortLabel: String) {
    FILL("Fill Screen", "Fill"),
    FIT("Original (Fit)", "Fit"),
    ZOOM("Zoom / Fill to Width", "Zoom"),
    CINEMA("Cinema (18:9)", "Cinema")
}

private data class UiPlaybackError(
    val message: String,
    val causeMessage: String?,
    val isHlsFormat: Boolean = false
)

private fun isHlsFormatError(error: PlaybackException): Boolean {
    when (error.errorCode) {
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
        PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED -> return true
        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
        PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> return false
        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FAILED -> return false
    }
    val text = buildString {
        append(error.message.orEmpty())
        append(' ')
        append(error.cause?.message.orEmpty())
    }.lowercase()
    return text.contains("#extm3u") ||
        text.contains("ext-x-") ||
        text.contains("contentismalformed") ||
        text.contains("does not start with the #extm3u")
}

private fun List<Channel>.indexOfChannel(channel: Channel): Int {
    val exact = indexOf(channel)
    if (exact != -1) return exact
    return indexOfFirst {
        it.name == channel.name &&
            (it.url == channel.url || (it.tokenId != null && it.tokenId == channel.tokenId))
    }
}

private fun formatTime(ms: Long): String {
    if (ms <= 0) return "00:00"
    val totalSeconds = ms / 1000
    return String.format("%02d:%02d", totalSeconds / 60, totalSeconds % 60)
}

@OptIn(UnstableApi::class)
@Composable
fun LivePlayerScreen(
    viewModel: MainViewModel,
    playerViewModel: com.streambd.iptv.ui.viewmodels.LivePlayerViewModel =
        androidx.lifecycle.viewmodel.compose.viewModel(),
    navController: NavController,
    exoPlayer: ExoPlayer,
    onEnterPiP: () -> Unit
) {
    val context = LocalContext.current
    val selectedChannel by viewModel.selectedChannel.collectAsStateWithLifecycle()

    if (selectedChannel == null) {
        // Process death while backgrounded wipes the in-memory selection.
        // Return to the previous screen instead of a dead-end message.
        LaunchedEffect(Unit) {
            if (!navController.popBackStack()) {
                navController.navigate("main") { popUpTo(0) }
            }
        }
        Box(
            modifier = Modifier.fillMaxSize().background(Color.Black),
            contentAlignment = Alignment.Center
        ) { Text("No channel selected", color = Color.White) }
        return
    }

    val channel = selectedChannel!!
    val channelKey = "${channel.tokenId ?: channel.name}|${channel.primarySourceUrl()}"

    val scope = rememberCoroutineScope()
    val activity = context as? ComponentActivity
    var isPlaying by remember { mutableStateOf(exoPlayer.isPlaying) }
    var isBuffering by remember { mutableStateOf(false) }
    var isPlayerReady by remember { mutableStateOf(false) }

    val startsInPortraitPlayer = !LocalDeviceProfile.current.isTv &&
        PlayerPreferences.isPortraitPlayerEnabled(context) &&
        LocalConfiguration.current.orientation != Configuration.ORIENTATION_LANDSCAPE
    var showOverlay by remember { mutableStateOf(!startsInPortraitPlayer) }
    var isLocked by remember { mutableStateOf(false) }
    var showTrackSelector by remember { mutableStateOf(false) }
    var showSourceSelector by remember { mutableStateOf(false) }
    var showChannelDrawer by remember { mutableStateOf(false) }
    // Focus memory for the channel drawer (survives close → open).
    var drawerFocusIndex by rememberSaveable { mutableIntStateOf(- 1) }
    var gestureHudKind by remember { mutableStateOf<PlayerGestureKind?>(null) }
    var lastGestureKind by remember { mutableStateOf(PlayerGestureKind.Brightness) }
    var gestureHudLevel by remember { mutableStateOf(0.5f) }
    var gestureHudActive by remember { mutableStateOf(false) }
    var gestureHudTick by remember { mutableIntStateOf(0) }
    var isInPiP by remember { mutableStateOf(false) }
    var wasInPiP by remember { mutableStateOf(false) }
    var exitRequested by remember { mutableStateOf(false) }

    LaunchedEffect(gestureHudTick, gestureHudActive) {
        if (!gestureHudActive && gestureHudKind != null) {
            delay(850)
            gestureHudKind = null
        }
    }

    DisposableEffect(activity) {
        onDispose { resetPlayerBrightness(activity) }
    }

    var currentSourceUrl by remember(channelKey) {
        mutableStateOf(channel.primarySourceUrl())
    }
    var failedSourceUrls by remember(channelKey) { mutableStateOf(setOf<String>()) }

    // FIX 1: active = true
    val progress = rememberPlayerProgress(exoPlayer, active = true)
    
    var playerError by remember { mutableStateOf<UiPlaybackError?>(null) }
    var lastHlsError by remember { mutableStateOf(false) }
    // Keeps loading state continuous across stop() -> resolve -> prepare() -> STATE_READY so Play/Pause never flashes during source changes
    var isSwitchingSource by remember(channelKey) { mutableStateOf(true) }

    val currentMediaSource by playerViewModel.currentMediaSource.collectAsStateWithLifecycle()
    val isResolving by playerViewModel.isLoading.collectAsStateWithLifecycle()
    val isResolutionFailed by playerViewModel.resolutionFailed.collectAsStateWithLifecycle()
    val verificationTarget = remember(channel, currentSourceUrl) {
        WebVerificationSupport.forLive(channel, currentSourceUrl)
    }
    var showVerification by remember(channelKey, currentSourceUrl) { mutableStateOf(false) }
    var verificationPaused by remember(channelKey, currentSourceUrl) { mutableStateOf(false) }
    val retrySource: (String) -> Unit = { url ->
        verificationPaused = false
        playerViewModel.retryResolution(channel, url, activity ?: context)
    }
    val openVerification: (() -> Unit)? = if (verificationTarget != null) {
        {
            // Interactive verification must not run inside the hidden
            // resolver's timeout or race an already-running sniff.
            playerViewModel.pauseResolutionForVerification()
            verificationPaused = true
            // Clear the old MediaSource so Retry cannot resume a stale session
            // merely because the URL happens to be unchanged.
            try { exoPlayer.stop() } catch (_: Exception) { }
            try { exoPlayer.clearMediaItems() } catch (_: Exception) { }
            showOverlay = false
            showChannelDrawer = false
            showSourceSelector = false
            playerError = null
            lastHlsError = false
            isSwitchingSource = false
            isBuffering = false
            showVerification = true
        }
    } else null

    LaunchedEffect(isResolutionFailed) {
        if (isResolutionFailed) {
            isSwitchingSource = false
            PlaybackLogger.logResolutionFailed(
                context = context,
                channelName = channel.name,
                sourceUrl = currentSourceUrl,
                reason = "resolver_returned_null"
            )
        }
    }

    val currentPlaylist by viewModel.currentPlaylist.collectAsStateWithLifecycle()

    var scaleMode by remember { mutableStateOf(VideoScaleMode.FILL) }
    var isMuted by remember { mutableStateOf(exoPlayer.volume == 0f) }

    var backPressedTime by remember { mutableStateOf(0L) }
    val playPauseFocusRequester = remember { FocusRequester() }
    val unlockFocusRequester = remember { FocusRequester() }

    var showChannelInfoOverlay by remember { mutableStateOf(false) }
    var channelNumberInput by remember { mutableStateOf("") }
    val isTvModeEnabled by viewModel.isTvModeEnabled.collectAsStateWithLifecycle()
    val mainFocusRequester = remember { FocusRequester() }

    val isTvDevice = LocalDeviceProfile.current.isTv
    val portraitEnabled = remember { PlayerPreferences.isPortraitPlayerEnabled(context) }
    val flexible = !isTvDevice && portraitEnabled
    val isLandscapeNow =
        LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val portraitLayout = flexible && !isLandscapeNow && !isInPiP
    val orientationController = rememberPlayerOrientationController()
    val listContext by viewModel.playerListContext.collectAsStateWithLifecycle()
    val playlistEntries = remember(currentPlaylist) {
        currentPlaylist.map {
            PlayerListEntry(
                key = "${it.name}|${it.group}",
                title = it.name,
                subtitle = it.group.takeIf { g -> g.isNotBlank() },
                imageUrl = it.logo
            )
        }
    }
    val effectiveScaleMode = if (portraitLayout) VideoScaleMode.FIT else scaleMode

    PlayerWindowEffect(flexible = flexible) { inPip ->
        isInPiP = inPip
        if (inPip) {
            wasInPiP = true
            showOverlay = false
            showChannelDrawer = false
            showTrackSelector = false
            showSourceSelector = false
        } else if (wasInPiP) {
            wasInPiP = false
            scope.launch {
                delay(1000)
                val act = activity ?: return@launch
                if (act.isFinishing || act.isDestroyed) return@launch
                val state = act.lifecycle.currentState
                if (state == Lifecycle.State.CREATED || state == Lifecycle.State.DESTROYED) {
                    try { exoPlayer.stop() } catch (_: Exception) {}
                    try { exoPlayer.clearMediaItems() } catch (_: Exception) {}
                    try { act.finish() } catch (_: Exception) {}
                }
            }
        }
    }

    DisposableEffect(playerViewModel) {
        onDispose {
            playerViewModel.stopPrefetch()
            playerViewModel.cancelForegroundResolution()
        }
    }

    val finishExit: () -> Unit = {
        val teardown: () -> Unit = {
            try { exoPlayer.stop() } catch (_: Exception) {}
            try { exoPlayer.clearMediaItems() } catch (_: Exception) {}
            try { navController.popBackStack() } catch (_: Exception) {}
        }
        if (activity == null) teardown() else {
            activity.lifecycleScope.launch {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                delay(400)
                teardown()
            }
        }
    }

    val requestExit: () -> Unit = { if (!exitRequested) exitRequested = true }

    LaunchedEffect(channelNumberInput) {
        if (channelNumberInput.isNotEmpty()) {
            delay(2000L)
            viewModel.tuneToChannelNumber(channelNumberInput)
            channelNumberInput = ""
        }
    }

    LaunchedEffect(Unit) {
        // awaitFocus retries per frame instead of betting on a single delay(100).
        mainFocusRequester.awaitFocus()
    }

    // Closing the channel drawer must hand focus back to the player surface,
    // otherwise the D-pad is left on a node that no longer exists.
    LaunchedEffect(showChannelDrawer) {
        if (!showChannelDrawer && isTvDevice) mainFocusRequester.awaitFocus()
    }

    LaunchedEffect(channel) {
        showChannelInfoOverlay = true
        delay(4000L)
        showChannelInfoOverlay = false
    }

    LaunchedEffect(channelKey, currentSourceUrl) {
        isSwitchingSource = true
        isBuffering = true
        playerError = null
        lastHlsError = false
        isPlayerReady = false

        // Channel zap: DO NOT stop() + clearMediaItems() here.
        //
        // That pair puts the player in STATE_IDLE, which releases the video
        // decoder, the audio sink and the renderers. Preparing the next
        // channel then has to re-create all of them — on a TV box that is
        // 300–600 ms of pure setup before the first byte is even fetched,
        // and it is the single largest cost of changing channels.
        //
        // Pausing instead keeps the decoder and audio sink alive and leaves
        // the last decoded frame on the surface, so the user sees a frozen
        // frame (not a black flash) while the next channel is resolved, and
        // the following `setMediaSource(...)` reuses the warm pipeline.
        if (exoPlayer.playbackState != Player.STATE_IDLE) {
            exoPlayer.pause()
        }
        playerViewModel.resolveChannel(channel, currentSourceUrl, activity ?: context)
    }

    LaunchedEffect(currentMediaSource) {
        val source = currentMediaSource ?: return@LaunchedEffect
        val sourceUri = source.mediaItem.localConfiguration?.uri?.toString().orEmpty()
        if (MediaResolver.isKnownPageUrl(sourceUri)) {
            playerError = UiPlaybackError(
                message = "Stream resolver returned a page URL instead of a video stream.",
                causeMessage = null,
                isHlsFormat = true
            )
            isBuffering = false
            isSwitchingSource = false
            return@LaunchedEffect
        }
        val newUri = sourceUri
        val currentUri = exoPlayer.currentMediaItem?.localConfiguration?.uri?.toString().orEmpty()

        // Only skip when that exact URL is already PLAYING/exhibiting
        // (STATE_READY). A buffering or idle player must always be re-prepared
        // — otherwise the "Retry" button on a stuck channel would resolve to
        // the same URI and silently do nothing.
        if (newUri.isNotEmpty() && newUri == currentUri && exoPlayer.playbackState == Player.STATE_READY) {
            // Re-tuning the channel that is already loaded (or a cache hit on
            // the same URL): resume the existing pipeline instead of tearing
            // it down and re-preparing an identical source.
            exoPlayer.playWhenReady = true
            isSwitchingSource = false
            isBuffering = false
            isPlayerReady = true
            return@LaunchedEffect
        }

        // resetPosition = true: start the new channel at its live edge rather
        // than inheriting the previous channel's (meaningless) position.
        exoPlayer.setMediaSource(source, true)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    LaunchedEffect(channel, currentPlaylist) {
        val index = currentPlaylist.indexOfChannel(channel)
        if (index != -1) playerViewModel.prefetchChannels(currentPlaylist, index)
    }

    // Fallback: audio-only channels (and surfaces that never report a frame,
    // e.g. while in PiP) would otherwise leave the spinner latched forever.
    LaunchedEffect(isPlayerReady, isSwitchingSource) {
        if (isPlayerReady && isSwitchingSource) {
            delay(2_000L)
            if (isSwitchingSource) isSwitchingSource = false
        }
    }

    DisposableEffect(exoPlayer, channelKey, currentSourceUrl) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                isPlayerReady = playbackState == Player.STATE_READY
                if (playbackState == Player.STATE_READY) {
                    playerError = null
                    lastHlsError = false
                    // NOTE: isSwitchingSource is deliberately NOT cleared here.
                    //
                    // STATE_READY only means the timeline is prepared. The
                    // first picture still needs a decoder instance plus the
                    // first keyframe to be decoded and pushed to the surface —
                    // 300–1000 ms on a TV box, and it is the gap the user
                    // perceives as "the channel opened but the picture is
                    // frozen for a second". The loading indicator now stays up
                    // until onRenderedFirstFrame() below, so that gap is
                    // covered by the spinner instead of a stuck frame.
                }
            }

            override fun onRenderedFirstFrame() {
                // First picture is on screen — now it is safe to reveal it.
                isSwitchingSource = false
                isBuffering = false
            }

            override fun onIsPlayingChanged(isPlayingState: Boolean) {
                isPlaying = isPlayingState
            }

            override fun onVolumeChanged(volume: Float) {
                isMuted = volume == 0f
            }

            override fun onPlayerError(error: PlaybackException) {
                // Ignore late callbacks from the source we intentionally
                // stopped to open the verification dialog.
                if (verificationPaused) return
                var cause: Throwable? = error
                var isBehindLive = false
                while (cause != null) {
                    if (cause is androidx.media3.exoplayer.source.BehindLiveWindowException) {
                        isBehindLive = true
                        break
                    }
                    cause = cause.cause
                }
                if (isBehindLive) {
                    exoPlayer.seekToDefaultPosition()
                    exoPlayer.prepare()
                    exoPlayer.play()
                    return
                }

                val hls = isHlsFormatError(error)
                if (verificationTarget == null) {
                    PlaybackLogger.logLivePlaybackError(
                        context = context,
                        channelName = channel.name,
                        channelGroup = channel.group,
                        channelUrl = channel.url,
                        sourceUrl = currentSourceUrl,
                        sourcesCount = channel.sources.size,
                        error = error,
                        isHlsFormatError = hls
                    )
                } else {
                    // PlaybackException causes may contain signed URLs.
                    PlaybackLogger.logResolutionFailed(context, channel.name, currentSourceUrl, "web_playback_error")
                }
                val allUrls = (listOf(channel.url) + channel.sources.values.toList())
                    .filter { it.isNotBlank() }
                    .distinct()

                val currentIndex = allUrls.indexOf(currentSourceUrl)
                var nextUrl: String? = null
                for (i in 1..allUrls.size) {
                    val idx = if (currentIndex != -1) (currentIndex + i) % allUrls.size else (i - 1) % allUrls.size
                    val url = allUrls[idx]
                    if (url !in failedSourceUrls && url != currentSourceUrl) {
                        nextUrl = url
                        break
                    }
                }

                if (nextUrl != null) {
                    failedSourceUrls = failedSourceUrls + currentSourceUrl
                    currentSourceUrl = nextUrl
                    isSwitchingSource = true
                    isBuffering = true
                    playerError = null
                    lastHlsError = hls
                } else {
                    playerError = UiPlaybackError(
                        message = if (verificationTarget != null) "Protected stream playback failed."
                            else error.message ?: "Unknown playback error",
                        causeMessage = if (verificationTarget != null) null else error.cause?.message,
                        isHlsFormat = hls
                    )
                    isSwitchingSource = false
                    isBuffering = false
                    lastHlsError = hls
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose { exoPlayer.removeListener(listener) }
    }

    LaunchedEffect(showOverlay, isPlaying, isLocked, progress.holdPosition) {
        if (showOverlay) {
            if (isTvDevice) {
                if (isLocked) unlockFocusRequester.awaitFocus() else playPauseFocusRequester.awaitFocus()
            }
            if ((isPlaying || isLocked) && !progress.holdPosition) {
                delay(if (portraitLayout) 3000 else 5000)
                if (!progress.holdPosition) showOverlay = false
            }
        } else if (isTvDevice) {
            mainFocusRequester.awaitFocus()
        }
    }

    BackHandler {
        if (showChannelDrawer) {
            showChannelDrawer = false
        } else if (isLocked) {
            showOverlay = true
        } else if (isTvModeEnabled) {
            val now = System.currentTimeMillis()
            if (now - backPressedTime < 2000) {
                activity?.finishAndRemoveTask()
            } else {
                backPressedTime = now
                android.widget.Toast.makeText(
                    context, "Press back again to exit app", android.widget.Toast.LENGTH_SHORT
                ).show()
            }
        } else if (flexible && isLandscapeNow) {
            orientationController.setFullscreen(false)
        } else {
            requestExit()
        }
    }

    val drawerHeading = listContext?.heading ?: "Channels"
    val drawerEntries = listContext?.entries ?: playlistEntries
    val drawerCurrentKey = listContext?.currentKey ?: "${channel.name}|${channel.group}"
    val onSelectDrawerEntry: (PlayerListEntry) -> Unit = { entry ->
        val ctx = listContext
        if (ctx != null) {
            ctx.onSelect(entry)
        } else {
            currentPlaylist
                .firstOrNull { "${it.name}|${it.group}" == entry.key }
                ?.let { viewModel.selectChannel(it) }
        }
    }

    PlayerRevealContainer(
        exitRequested = exitRequested,
        forceUpright = isInPiP || flexible,
        onExitComplete = finishExit
    ) {
        val playerSurface: @Composable (Modifier) -> Unit = { surfaceModifier ->
            Box(
                modifier = surfaceModifier
                    .background(Color.Black)
                    .onKeyEvent { event ->
                        if (showChannelDrawer) return@onKeyEvent false
                        if (event.type == KeyEventType.KeyUp) {
                            when (event.nativeKeyEvent.keyCode) {
                                android.view.KeyEvent.KEYCODE_DPAD_UP -> {
                                    if (!showOverlay) { viewModel.tuneToNextChannel(); true } else false
                                }
                                android.view.KeyEvent.KEYCODE_CHANNEL_UP -> {
                                    viewModel.tuneToNextChannel(); true
                                }
                                android.view.KeyEvent.KEYCODE_DPAD_DOWN -> {
                                    if (!showOverlay) { viewModel.tuneToPrevChannel(); true } else false
                                }
                                android.view.KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                                    viewModel.tuneToPrevChannel(); true
                                }
                                android.view.KeyEvent.KEYCODE_DPAD_CENTER,
                                android.view.KeyEvent.KEYCODE_ENTER -> {
                                    if (!showOverlay) { showOverlay = true; true } else false
                                }
                                in android.view.KeyEvent.KEYCODE_0..android.view.KeyEvent.KEYCODE_9 -> {
                                    channelNumberInput +=
                                        (event.nativeKeyEvent.keyCode - android.view.KeyEvent.KEYCODE_0).toString()
                                    true
                                }
                                in android.view.KeyEvent.KEYCODE_NUMPAD_0..android.view.KeyEvent.KEYCODE_NUMPAD_9 -> {
                                    channelNumberInput +=
                                        (event.nativeKeyEvent.keyCode - android.view.KeyEvent.KEYCODE_NUMPAD_0).toString()
                                    true
                                }
                                else -> false
                            }
                        } else false
                    }
                    .focusRequester(mainFocusRequester)
                    .focusable()
                    .pointerInput(Unit) { detectTapGestures(onTap = { showOverlay = !showOverlay }) }
                    .pointerInput(isLocked, showOverlay) {
                        if (isLocked || showOverlay) return@pointerInput
                        var totalDragX = 0f
                        var totalDragY = 0f
                        detectHorizontalDragGestures(
                            onDragStart = {
                                totalDragX = 0f
                                totalDragY = 0f
                            },
                            onDragEnd = {
                                if (!isLocked && !showOverlay && kotlin.math.abs(totalDragX) > kotlin.math.abs(totalDragY) * 1.35f) {
                                    if (totalDragX > 150f) viewModel.tuneToPrevChannel()
                                    else if (totalDragX < -150f) viewModel.tuneToNextChannel()
                                }
                                totalDragX = 0f
                                totalDragY = 0f
                            },
                            onDragCancel = {
                                totalDragX = 0f
                                totalDragY = 0f
                            }
                        ) { change, dragAmount ->
                            totalDragX += dragAmount
                            totalDragY += (change.position.y - change.previousPosition.y)
                            if (kotlin.math.abs(totalDragX) > kotlin.math.abs(totalDragY) * 1.35f) {
                                change.consume()
                            }
                        }
                    }
                    .playerBrightnessVolumeGestures(
                        enabled = !portraitLayout && !isLocked && !isTvDevice && !isInPiP && !showChannelDrawer,
                        activity = activity,
                        context = context,
                        onGestureUpdate = { kind, level ->
                            if (kind != null) {
                                lastGestureKind = kind
                                gestureHudKind = kind
                                gestureHudLevel = level
                                gestureHudActive = true
                                gestureHudTick++
                            } else {
                                gestureHudActive = false
                                gestureHudTick++
                            }
                        }
                    )
            ) {
                val isCinema = effectiveScaleMode == VideoScaleMode.CINEMA
                // SurfaceView is composited in its own layer, so rounded-corner
                // clipping does not apply to the video (it would clip the
                // Compose layer but not the video). Skip the clip on that path.
                val useSurfaceView = remember { PlayerSurfacePolicy.useSurfaceView(context) }

                Box(
                    modifier = if (isCinema) Modifier.fillMaxSize(0.9f).align(Alignment.Center)
                               else Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    AndroidView(
                        modifier = if (isCinema) {
                            val aspect = Modifier.aspectRatio(18f / 9f)
                            if (useSurfaceView) aspect else aspect.clip(RoundedCornerShape(16.dp))
                        } else Modifier.fillMaxSize(),
                        factory = { ctx ->
                            val parent = FrameLayout(ctx)
                            val view = LayoutInflater.from(ctx)
                                .inflate(PlayerSurfacePolicy.playerLayoutRes(ctx), parent, false) as PlayerView
                            view.apply {
                                player = exoPlayer
                                useController = false
                                isFocusable = false
                                isFocusableInTouchMode = false
                                descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                                layoutParams = FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            }
                        },
                        update = { playerView ->
                            val exoResizeMode = when (effectiveScaleMode) {
                                VideoScaleMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                                VideoScaleMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                                VideoScaleMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                VideoScaleMode.CINEMA -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                            }
                            if (playerView.resizeMode != exoResizeMode) playerView.resizeMode = exoResizeMode
                            if (playerView.player != exoPlayer) playerView.player = exoPlayer
                        }
                    )
                }

                if (playerError != null || isResolutionFailed) {
                    ObsidianIdleBackground(Modifier.fillMaxSize())
                }

                AnimatedVisibility(
                    visible = showOverlay && !isInPiP && !showChannelDrawer,
                    enter = fadeIn(tween(180)),
                    exit = fadeOut(tween(200))
                ) {
                    LivePlayerOverlay(
                        modifier = Modifier.fillMaxSize(),
                        channelName = channel.name,
                        channelGroup = channel.group,
                        scaleModeLabel = scaleMode.shortLabel,
                        hasChannels = drawerEntries.size > 1,
                        onOpenChannels = {
                            showOverlay = false
                            showChannelDrawer = true
                        },
                        isLocked = isLocked,
                        isTvModeEnabled = isTvModeEnabled,
                        hasSources = channel.sources.isNotEmpty(),
                        isPlaying = isPlaying,
                        isBuffering = !(isPlayerReady && isPlaying) && (isSwitchingSource || isResolving || isBuffering) &&
                            playerError == null && !isResolutionFailed,
                        isMuted = isMuted,
                        progress = progress,
                        isMediaSeekable = { exoPlayer.isCurrentMediaItemSeekable },
                        playPauseFocusRequester = playPauseFocusRequester,
                        unlockFocusRequester = unlockFocusRequester,
                        onBack = {
                            if (flexible && isLandscapeNow) orientationController.setFullscreen(false)
                            else requestExit()
                        },
                        onUnlock = { isLocked = false },
                        onTurnOffTvMode = {
                            viewModel.toggleTvMode(false)
                            val intent = context.packageManager
                                .getLaunchIntentForPackage(context.packageName)
                            intent?.addFlags(
                                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                    Intent.FLAG_ACTIVITY_NEW_TASK or
                                    Intent.FLAG_ACTIVITY_CLEAR_TASK
                            )
                            if (intent != null) context.startActivity(intent)
                            activity?.finishAndRemoveTask()
                        },
                        onOpenSources = { showSourceSelector = true },
                        onLock = { isLocked = true },
                        onCycleAspect = {
                            val modes = VideoScaleMode.entries.toTypedArray()
                            scaleMode = modes[(modes.indexOf(scaleMode) + 1) % modes.size]
                            android.widget.Toast.makeText(
                                context, scaleMode.title, android.widget.Toast.LENGTH_SHORT
                            ).show()
                        },
                        onEnterPiP = {
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O && activity != null) {
                                val paramsBuilder = android.app.PictureInPictureParams.Builder()
                                    .setAspectRatio(android.util.Rational(16, 9))
                                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                                    paramsBuilder.setAutoEnterEnabled(true)
                                }
                                activity.enterPictureInPictureMode(paramsBuilder.build())
                            } else {
                                onEnterPiP()
                            }
                        },
                        onOpenTracks = { showTrackSelector = true },
                        onPrev = { viewModel.tuneToPrevChannel() },
                        onNext = { viewModel.tuneToNextChannel() },
                        onTogglePlay = { if (isPlaying) exoPlayer.pause() else exoPlayer.play() },
                        onSeekTo = { positionMs -> exoPlayer.seekTo(positionMs) },
                        onToggleMute = {
                            val newMuted = !isMuted
                            exoPlayer.volume = if (newMuted) 0f else 1f
                        },
                        compact = portraitLayout,
                        showFullscreenButton = flexible,
                        isFullscreen = isLandscapeNow,
                        onToggleFullscreen = { orientationController.setFullscreen(!isLandscapeNow) }
                    )
                }

                val showError = playerError != null || isResolutionFailed || verificationPaused
                val showSpinner = !showError && (isSwitchingSource || isResolving || isBuffering) && !isLocked && !isInPiP
                val loadingSeconds = rememberLoadingElapsed(showSpinner)
                val loadingSubtitle = when {
                    loadingSeconds < 5 -> null
                    isResolving -> "Resolving stream…  ${loadingSeconds}s"
                    else -> "Buffering…  ${loadingSeconds}s"
                }
                val loadingRetry: (() -> Unit)? = if (loadingSeconds >= 20) {
                    {
                        playerError = null
                        lastHlsError = false
                        isBuffering = true
                        failedSourceUrls = emptySet()
                        retrySource(currentSourceUrl)
                    }
                } else null

                PlayerLoadingIndicator(
                    visible = showSpinner,
                    modifier = Modifier.align(Alignment.Center),
                    subtitle = loadingSubtitle,
                    onRetry = loadingRetry,
                    forceHide = isPlayerReady && isPlaying && !isSwitchingSource,
                    onVerify = if (loadingSeconds >= 5) openVerification else null
                )

                if (showError && !isInPiP) {
                    val primaryText = when {
                        verificationPaused -> "Playback paused. Verify the site or retry."
                        playerError != null -> playerError?.message ?: "Unknown error"
                        isResolutionFailed ->
                            "Stream resolver could not extract a playable URL."
                        else -> "Unknown error"
                    }
                    PlaybackErrorPanel(
                        modifier = Modifier.align(Alignment.Center),
                        message = primaryText,
                        hint = if (lastHlsError || isResolutionFailed)
                            "Hint: The resolver could not extract a valid HLS/DASH manifest."
                        else null,
                        cause = playerError?.causeMessage,
                        onRetry = {
                            playerError = null
                            lastHlsError = false
                            isBuffering = true
                            failedSourceUrls = emptySet()
                            retrySource(currentSourceUrl)
                        },
                        compact = portraitLayout,
                        onVerify = openVerification
                    )
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = showChannelInfoOverlay && !showOverlay && !isInPiP && !portraitLayout,
                    enter = androidx.compose.animation.fadeIn() +
                        androidx.compose.animation.slideInVertically(initialOffsetY = { -it }),
                    exit = androidx.compose.animation.fadeOut() +
                        androidx.compose.animation.slideOutVertically(targetOffsetY = { -it }),
                    modifier = Modifier.align(Alignment.TopStart).padding(if (portraitLayout) 12.dp else 32.dp)
                ) {
                    ChannelInfoCard(
                        name = channel.name,
                        group = channel.group,
                        logoUrl = channel.logo
                    )
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = channelNumberInput.isNotEmpty(),
                    enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.scaleIn(),
                    exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.scaleOut(),
                    modifier = Modifier.align(Alignment.TopEnd).padding(if (portraitLayout) 12.dp else 32.dp)
                ) {
                    ChannelNumberBadge(text = channelNumberInput)
                }

                // Stabilized Brightness / Volume HUD (fixed side alignment during fade-out)
                AnimatedVisibility(
                    visible = gestureHudKind != null && !isInPiP && !portraitLayout,
                    enter = fadeIn(tween(120)),
                    exit = fadeOut(tween(180)),
                    modifier = Modifier
                        .align(
                            if (lastGestureKind == PlayerGestureKind.Brightness) Alignment.CenterStart
                            else Alignment.CenterEnd
                        )
                        .padding(horizontal = 32.dp)
                ) {
                    PlayerGestureHud(kind = lastGestureKind, level = gestureHudLevel)
                }

                // Slide-in Fullscreen Liquid Glass Channel Switcher Drawer
                AnimatedVisibility(
                    visible = showChannelDrawer && !isInPiP && !portraitLayout,
                    enter = slideInHorizontally(tween(220)) { it } + fadeIn(tween(180)),
                    exit = slideOutHorizontally(tween(200)) { it } + fadeOut(tween(160)),
                    modifier = Modifier.fillMaxSize()
                ) {
                    FullscreenChannelDrawer(
                        heading = drawerHeading,
                        entries = drawerEntries,
                        currentKey = drawerCurrentKey,
                        rememberedFocusIndex = drawerFocusIndex,
                        onFocusIndexChanged = { drawerFocusIndex = it },
                        onSelect = { entry ->
                            onSelectDrawerEntry(entry)
                            showChannelDrawer = false
                        },
                        onDismiss = { showChannelDrawer = false }
                    )
                }

                if (showVerification && verificationTarget != null && !isInPiP) {
                    SiteVerificationDialog(
                        target = verificationTarget,
                        onCancel = { showVerification = false },
                        onRetry = {
                            showVerification = false
                            playerError = null
                            lastHlsError = false
                            failedSourceUrls = emptySet()
                            isSwitchingSource = true
                            isBuffering = true
                            retrySource(currentSourceUrl)
                        }
                    )
                }

                if (showTrackSelector) {
                    TrackSelectionDialog(player = exoPlayer, onDismiss = { showTrackSelector = false })
                }

                if (showSourceSelector) {
                    SourceSelectionDialog(
                        sources = channel.sources,
                        currentSourceUrl = currentSourceUrl,
                        onSourceSelected = { _, url ->
                            failedSourceUrls = emptySet()
                            isSwitchingSource = true
                            isBuffering = true
                            showOverlay = false
                            if (currentSourceUrl == url) {
                                retrySource(url)
                            } else {
                                currentSourceUrl = url
                            }
                        },
                        onDismiss = { showSourceSelector = false }
                    )
                }
            }
        }

        // FIX 2: Single Column layout
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(if (portraitLayout) MaterialTheme.colorScheme.background else Color.Black)
                .then(if (portraitLayout) Modifier.statusBarsPadding() else Modifier)
        ) {
            playerSurface(
                if (portraitLayout) Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                else Modifier.fillMaxSize()
            )
            if (portraitLayout) {
                PortraitListPane(
                    heading = drawerHeading,
                    entries = drawerEntries,
                    currentKey = drawerCurrentKey,
                    fallbackTitle = channel.name,
                    fallbackSubtitle = channel.group,
                    onSelect = onSelectDrawerEntry,
                    hasSources = channel.sources.isNotEmpty(),
                    onOpenSources = { showSourceSelector = true },
                    onOpenTracks = { showTrackSelector = true },
                    onFullscreen = { orientationController.setFullscreen(true) },
                    sources = channel.sources,
                    currentSourceUrl = currentSourceUrl,
                    onSelectSource = { url ->
                        failedSourceUrls = emptySet()
                        isSwitchingSource = true
                        isBuffering = true
                        showOverlay = false
                        if (currentSourceUrl == url) {
                            retrySource(url)
                        } else {
                            currentSourceUrl = url
                        }
                    },
                    onRefresh = {
                        failedSourceUrls = emptySet()
                        isSwitchingSource = true
                        isBuffering = true
                        showOverlay = false
                        retrySource(currentSourceUrl)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            }
        }
    }
}

/**
 * Zero-CPU atmospheric obsidian gradient shown behind playback errors
 * (replaces the old 14fps bitmap pixel-noise loop).
 */
@Composable
private fun ObsidianIdleBackground(modifier: Modifier = Modifier) {
    val brush = remember {
        Brush.verticalGradient(
            colors = listOf(Color(0xFF101218), Color(0xFF050507), Color(0xFF0A0B0F))
        )
    }
    Box(modifier = modifier.background(brush))
}
