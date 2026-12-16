package com.streambd.iptv.ui.screens.vod

import android.content.pm.ActivityInfo
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.content.res.Configuration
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
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.navigation.NavController
import com.streambd.iptv.R
import com.streambd.iptv.BuildConfig
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.components.awaitFocus
import com.streambd.iptv.ui.components.PlaybackErrorPanel
import com.streambd.iptv.ui.components.PlayerGestureHud
import com.streambd.iptv.ui.components.PlayerGestureKind
import com.streambd.iptv.ui.components.PlayerLoadingIndicator
import com.streambd.iptv.ui.components.SiteVerificationDialog
import com.streambd.iptv.ui.components.PlayerRevealContainer
import com.streambd.iptv.ui.components.PlayerSeekFeedbackPill
import com.streambd.iptv.ui.components.PlayerWindowEffect
import com.streambd.iptv.ui.components.TrackSelectionDialog
import com.streambd.iptv.ui.components.playerBrightnessVolumeGestures
import com.streambd.iptv.ui.components.rememberLoadingElapsed
import com.streambd.iptv.ui.components.rememberPlayerOrientationController
import com.streambd.iptv.ui.components.rememberPlayerProgress
import com.streambd.iptv.ui.components.resetPlayerBrightness
import com.streambd.iptv.ui.screens.live.VideoScaleMode
import com.streambd.iptv.ui.viewmodels.MainViewModel
import com.streambd.iptv.ui.viewmodels.TmdbViewModel
import com.streambd.iptv.utils.AnalyticsLogger
import com.streambd.iptv.utils.ClearKeyHelper
import com.streambd.iptv.utils.DebugPlaybackTrace as Trace
import com.streambd.iptv.utils.MediaResolver
import com.streambd.iptv.utils.PlayerSurfacePolicy
import com.streambd.iptv.utils.PlaybackLogger
import com.streambd.iptv.utils.PlayerPreferences
import com.streambd.iptv.utils.WebVerificationSupport
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val MAX_SNIFF_BYTES = 2L * 1024 * 1024

private enum class SeekSide { Left, Right }

@OptIn(UnstableApi::class)
@Composable
fun VodPlayerScreen(
    mainViewModel: MainViewModel,
    tmdbViewModel: TmdbViewModel,
    navController: NavController,
    exoPlayer: ExoPlayer
) {
    val context = LocalContext.current
    val selectedStream by mainViewModel.selectedStream.collectAsStateWithLifecycle()
    val selectedMedia by tmdbViewModel.selectedMedia.collectAsStateWithLifecycle()
    val availableStreams by mainViewModel.availableStreams.collectAsStateWithLifecycle()

    // The root marker sits before the null-stream early return. This makes
    // a missing stream distinguishable from leaving the entire screen.
    val traceScreenId = if (BuildConfig.DEBUG) remember { Trace.newVodScreenId() } else 0
    if (BuildConfig.DEBUG) {
        DisposableEffect(Unit) {
            Trace.emit(Trace.Event.VOD_SCREEN_ENTER, traceScreenId)
            onDispose { Trace.emit(Trace.Event.VOD_SCREEN_LEAVE, traceScreenId) }
        }
        val selection = selectedStream
        DisposableEffect(selection) {
            // 0 = no selected stream, 1 = present. No stream content is logged.
            Trace.emit(Trace.Event.VOD_SELECTION, traceScreenId, a = if (selection == null) 0 else 1)
            onDispose { }
        }
        val observedConfig = LocalConfiguration.current
        DisposableEffect(observedConfig) {
            val orientation = when (observedConfig.orientation) {
                Configuration.ORIENTATION_PORTRAIT -> 1
                Configuration.ORIENTATION_LANDSCAPE -> 2
                else -> 0
            }
            Trace.emit(Trace.Event.VOD_CONFIGURATION, traceScreenId, a = orientation)
            onDispose { }
        }
    }

    if (selectedStream == null) {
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
        ) { Text("No stream selected", color = Color.White) }
        return
    }

    val stream = selectedStream!!
    val videoTitle = selectedMedia?.displayTitle

    val device = LocalDeviceProfile.current
    val isTvDevice = device.isTv
    val portraitEnabled = remember { PlayerPreferences.isPortraitPlayerEnabled(context) }
    val flexible = !isTvDevice && portraitEnabled
    val isLandscapeNow =
        LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val orientationController = rememberPlayerOrientationController()

    val scope = rememberCoroutineScope()
    val activity = context as? ComponentActivity
    var isPlaying by remember { mutableStateOf(exoPlayer.isPlaying) }
    var isLoading by remember { mutableStateOf(false) }
    var showOverlay by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var showTrackSelector by remember { mutableStateOf(false) }
    var isInPiP by remember { mutableStateOf(false) }
    var wasInPiP by remember { mutableStateOf(false) }
    var exitRequested by remember { mutableStateOf(false) }
    var isPlayerReady by remember { mutableStateOf(false) }
    // True from the moment a stream is prepared until the decoder pushes its
    // first frame. STATE_READY alone is not enough to hide the spinner: on a
    // weak decoder the first keyframe can take up to ~1 s after the timeline
    // is ready, which shows up as a stuck frame right after opening a stream.
    var isAwaitingFirstFrame by remember { mutableStateOf(true) }

    var seekFeedbackText by remember { mutableStateOf<String?>(null) }
    var seekFeedbackSide by remember { mutableStateOf(SeekSide.Left) }
    var seekFeedbackKey by remember { mutableIntStateOf(0) }
    var continuousSeekDirection by remember { mutableIntStateOf(0) }
    var gestureHudKind by remember { mutableStateOf<PlayerGestureKind?>(null) }
    var lastGestureKind by remember { mutableStateOf(PlayerGestureKind.Brightness) }
    var gestureHudLevel by remember { mutableStateOf(0.5f) }
    var gestureHudActive by remember { mutableStateOf(false) }
    var gestureHudTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(gestureHudTick, gestureHudActive) {
        if (!gestureHudActive && gestureHudKind != null) {
            delay(850)
            gestureHudKind = null
        }
    }

    DisposableEffect(activity) {
        onDispose { resetPlayerBrightness(activity) }
    }

    val portraitLayout = flexible && !isLandscapeNow && !isInPiP

    // FIX 1: active = true
    val progress = rememberPlayerProgress(exoPlayer, active = true)
    
    var playerError by remember { mutableStateOf<androidx.media3.common.PlaybackException?>(null) }

    var resolveFailed by remember { mutableStateOf(false) }
    var retryToken by remember { mutableStateOf(0) }
    var isResolving by remember(stream, retryToken) { mutableStateOf(false) }
    val verificationTarget = remember(stream) { WebVerificationSupport.forVod(stream) }
    var showVerification by remember(stream) { mutableStateOf(false) }
    var resolutionEnabled by remember(stream) { mutableStateOf(true) }
    var verificationPaused by remember(stream) { mutableStateOf(false) }

    // Separate markers for the protected-web branch and LaunchedEffect
    // keys. Serial IDs cannot be used to recover a URL or stream identity.
    val traceWebBranchId = if (BuildConfig.DEBUG && verificationTarget != null) {
        remember { Trace.newVodWebBranchId() }
    } else 0
    val traceStreamKeyId = if (BuildConfig.DEBUG && verificationTarget != null) {
        remember(stream) { Trace.newVodStreamKeyId() }
    } else 0
    if (BuildConfig.DEBUG && verificationTarget != null) {
        DisposableEffect(Unit) {
            Trace.emit(Trace.Event.VOD_WEB_BRANCH_ENTER, traceWebBranchId, a = traceScreenId)
            onDispose {
                Trace.emit(Trace.Event.VOD_WEB_BRANCH_LEAVE, traceWebBranchId, a = traceScreenId)
            }
        }
        val traceRetry = retryToken
        val traceEnabled = resolutionEnabled
        val traceStreamKey = traceStreamKeyId
        DisposableEffect(stream, traceRetry, traceEnabled) {
            Trace.emit(
                Trace.Event.VOD_KEYS_ENTER, traceWebBranchId,
                a = traceRetry, b = if (traceEnabled) 1 else 0, c = traceStreamKey
            )
            onDispose {
                Trace.emit(
                    Trace.Event.VOD_KEYS_LEAVE, traceWebBranchId,
                    a = traceRetry, b = if (traceEnabled) 1 else 0, c = traceStreamKey
                )
            }
        }
    }

    val retryPlayback: () -> Unit = {
        if (verificationTarget != null) Trace.emit(Trace.Event.VOD_RETRY, retryToken)
        verificationPaused = false
        playerError = null
        resolveFailed = false
        isLoading = true
        isAwaitingFirstFrame = true
        try { exoPlayer.stop() } catch (_: Exception) { }
        try { exoPlayer.clearMediaItems() } catch (_: Exception) { }
        resolutionEnabled = true
        retryToken++
    }
    val openVerification: (() -> Unit)? = if (verificationTarget != null) {
        {
            Trace.emit(Trace.Event.VOD_VERIFY_REQUESTED, retryToken)
            // Cancels the LaunchedEffect and its hidden WebView. The dialog
            // has no resolver timeout and is entirely user-operated.
            resolutionEnabled = false
            verificationPaused = true
            try { exoPlayer.stop() } catch (_: Exception) { }
            try { exoPlayer.clearMediaItems() } catch (_: Exception) { }
            playerError = null
            isLoading = false
            isAwaitingFirstFrame = false
            resolveFailed = false
            showOverlay = false
            showVerification = true
        }
    } else null

    var scaleMode by remember { mutableStateOf(VideoScaleMode.FIT) }
    val effectiveScaleMode = if (portraitLayout) VideoScaleMode.FIT else scaleMode

    var isMuted by remember { mutableStateOf(exoPlayer.volume == 0f) }
    val playPauseFocusRequester = remember { FocusRequester() }
    val unlockFocusRequester = remember { FocusRequester() }
    val mainFocusRequester = remember { FocusRequester() }

    var hasLoggedPlayback by remember(stream, retryToken) { mutableStateOf(false) }

    val seekAmount = 10_000L

    val showSeekFeedback: (String, SeekSide) -> Unit = { text, side ->
        seekFeedbackText = text
        seekFeedbackSide = side
        seekFeedbackKey++
    }

    LaunchedEffect(seekFeedbackKey) {
        if (seekFeedbackText == null) return@LaunchedEffect
        delay(700)
        if (continuousSeekDirection == 0) {
            seekFeedbackText = null
        }
    }

    LaunchedEffect(continuousSeekDirection) {
        if (continuousSeekDirection == 0) return@LaunchedEffect
        if (!exoPlayer.isCurrentMediaItemSeekable) return@LaunchedEffect

        val delta = if (continuousSeekDirection > 0) 5_000L else -5_000L
        val text = if (continuousSeekDirection > 0) "+5s" else "-5s"
        val side = if (continuousSeekDirection > 0) SeekSide.Right else SeekSide.Left

        while (isActive) {
            delay(250)
            if (!exoPlayer.isCurrentMediaItemSeekable) break
            val duration = exoPlayer.duration
            if (duration <= 0) break
            val currentPos = exoPlayer.currentPosition
            val newPos = (currentPos + delta).coerceIn(0L, duration)
            if (newPos == currentPos) break
            exoPlayer.seekTo(newPos)
            progress.overridePosition(newPos)
            showSeekFeedback(text, side)
        }

        if (isActive) continuousSeekDirection = 0
    }

    PlayerWindowEffect(flexible = flexible) { inPip ->
        isInPiP = inPip
        if (inPip) {
            wasInPiP = true
            showOverlay = false
            showTrackSelector = false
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

    LaunchedEffect(stream, retryToken, resolutionEnabled) {
        if (!resolutionEnabled) return@LaunchedEffect
        val attemptToken = retryToken
        val parsedSource = com.streambd.iptv.utils.M3UParser.parseUrlHeaders(stream.url)
        val currentTokenUrl = parsedSource.custom["tokenurl"] ?: stream.tokenUrl
        val usesWebSession = WebVerificationSupport.isWebViewToken(currentTokenUrl)
        if (usesWebSession) {
            Trace.emit(Trace.Event.VOD_RESOLVE_BEGIN, attemptToken)
            if (BuildConfig.DEBUG && traceWebBranchId != 0) {
                Trace.emit(
                    Trace.Event.VOD_RESOLVE_CONTEXT, traceWebBranchId,
                    a = traceScreenId, b = attemptToken, c = traceStreamKeyId
                )
            }
        }
        // 0=headers, 1=token resolver, 2=source setup, 3=create source, 4=prepare.
        var traceStage = 0
        isResolving = true
        isLoading = true
        resolveFailed = false
        hasLoggedPlayback = false
        isPlayerReady = false
        isAwaitingFirstFrame = true

        try {
            val resolverUrl = if (usesWebSession) parsedSource.cleanUrl else stream.url
            val initialHeaders = stream.headers?.toMutableMap() ?: mutableMapOf()
            if (usesWebSession) {
                // Match Live: per-URL headers override addon headers, without
                // retaining case-variant duplicates.
                parsedSource.headers.forEach { (key, value) ->
                    initialHeaders.keys.filter { it.equals(key, ignoreCase = true) }
                        .forEach { initialHeaders.remove(it) }
                    initialHeaders[key] = value
                }
            }
            if (!usesWebSession && initialHeaders.keys.none { it.equals("User-Agent", ignoreCase = true) }) {
                initialHeaders["User-Agent"] =
                    com.streambd.iptv.utils.UnsafeOkHttpClient.defaultUserAgent(context)
            }

            val currentPlayRef = stream.headers?.entries?.firstOrNull {
                val l = it.key.lowercase()
                l == "playref" || l == "play-ref" || l == "streamref" || l == "stream-ref"
            }?.value
            val isStalkerOrPortal = resolverUrl.contains("portal.php", ignoreCase = true) ||
                resolverUrl.contains("action=create_link", ignoreCase = true)

            var resolved: com.streambd.iptv.utils.ResolvedToken? = null
            traceStage = 1
            if (!currentTokenUrl.isNullOrEmpty() || isStalkerOrPortal ||
                com.streambd.iptv.utils.YouTubeExtractor.isYouTubeUrl(resolverUrl)
            ) {
                resolved = com.streambd.iptv.utils.TokenParser.resolveTokenForUrl(
                    context = context,
                    baseUrl = resolverUrl,
                    tokenUrl = currentTokenUrl,
                    tokenId = stream.tokenId?.toString(),
                    headers = initialHeaders,
                    tokenMatch = stream.tokenMatch,
                    tokenReplace = stream.tokenReplace,
                    playRef = currentPlayRef
                )
            }

            if (usesWebSession) {
                Trace.emit(Trace.Event.VOD_TOKEN_RESULT, attemptToken, a = if (resolved != null) 1 else 0)
            }
            traceStage = 2

            // The user can open verification before Compose has disposed this
            // effect. Check the shared state immediately after suspension so a
            // late result cannot start the old player in the meantime.
            if (!resolutionEnabled || retryToken != attemptToken) {
                if (usesWebSession) Trace.emit(Trace.Event.VOD_RESOLVE_STALE, attemptToken, a = traceStage)
                return@LaunchedEffect
            }

            if (resolved == null) {
                val tokenLower = currentTokenUrl?.trim()?.lowercase().orEmpty()
                val mustUseResolver = tokenLower == "streambd" || tokenLower == "streamplay" ||
                    tokenLower == "crichd" || tokenLower == "dlhd" ||
                    Regex("""^[\\/]?\d+$""").matches(tokenLower)
                if (mustUseResolver) {
                    if (usesWebSession) Trace.emit(Trace.Event.VOD_RESOLVE_NO_RESULT, attemptToken)
                    throw IllegalStateException("Resolver failed for tokenUrl=$tokenLower")
                }
            }

            if (resolved == null) {
                val rawSourceUrl = stream.url
                val decodedUrl = try {
                    java.net.URLDecoder.decode(stream.url, "UTF-8")
                } catch (e: Exception) { stream.url }
                val extRegex = Regex(
                    "\\.(m3u8|mpd|mp4|mkv|ts|webm|flv|avi|mov|mpeg|mpg|m4s|f4m|ism|sdp)(\\?|$|[\"'])",
                    RegexOption.IGNORE_CASE
                )
                val protoRegex = Regex("^(rtmp|rtsp|udp|srt)://", RegexOption.IGNORE_CASE)

                val isPhpHlsUrl = rawSourceUrl.contains("live.php", ignoreCase = true) ||
                    rawSourceUrl.contains("extension=m3u8", ignoreCase = true)
                val hasKnownExtensionOrProto = extRegex.containsMatchIn(decodedUrl) ||
                    protoRegex.containsMatchIn(rawSourceUrl) || isPhpHlsUrl
                val redirectShortenerRegex = Regex(
                    "(is\\.gd|tinyurl|redirect|url=)", RegexOption.IGNORE_CASE
                )
                val isKnownFileHost = rawSourceUrl.contains("googleusercontent.com", ignoreCase = true)
                val shouldPreResolve = redirectShortenerRegex.containsMatchIn(rawSourceUrl) ||
                    (!isKnownFileHost && !hasKnownExtensionOrProto)

                resolved = if (shouldPreResolve) {
                    kotlinx.coroutines.withContext<com.streambd.iptv.utils.ResolvedToken?>(
                        kotlinx.coroutines.Dispatchers.IO
                    ) {
                        try {
                            val client = MediaResolver.sharedOkHttpClient
                            val req = okhttp3.Request.Builder().url(stream.url).apply {
                                initialHeaders.forEach { (k, v) -> header(k, v) }
                            }.head().build()

                            var res = client.newCall(req).execute()
                            try {
                                val isPlaylistOrJsonType = isPhpHlsUrl ||
                                    res.header("Content-Type")?.lowercase()?.let {
                                        it.contains("mpegurl") || it.contains("text/") ||
                                            it.contains("application/vnd.apple.mpegurl") ||
                                            it.contains("json") || it.contains("javascript")
                                    } == true

                                var isMasterPlaylist = false
                                if (!res.isSuccessful || isPlaylistOrJsonType) {
                                    res.close()
                                    val getReq = okhttp3.Request.Builder().url(stream.url).apply {
                                        initialHeaders.forEach { (k, v) -> header(k, v) }
                                    }.build()
                                    res = client.newCall(getReq).execute()

                                    val isGetPlaylistOrJsonType = isPhpHlsUrl ||
                                        res.header("Content-Type")?.lowercase()?.let {
                                            it.contains("mpegurl") || it.contains("text/") ||
                                                it.contains("application/vnd.apple.mpegurl") ||
                                                it.contains("json") || it.contains("javascript")
                                        } == true
                                    val contentLength = res.header("Content-Length")?.toLongOrNull() ?: 0L

                                    if (res.isSuccessful && isGetPlaylistOrJsonType && contentLength < 10_000_000L) {
                                        val bodyStr = res.peekBody(MAX_SNIFF_BYTES).string()
                                        isMasterPlaylist = bodyStr.contains("#EXT-X-STREAM-INF")
                                        if (bodyStr.trim().startsWith("{")) {
                                            val stalkerResolved = com.streambd.iptv.utils.TokenParser
                                                .resolveStalkerPortalOrJson(stream.url, initialHeaders, bodyStr)
                                            if (stalkerResolved != null) {
                                                return@withContext stalkerResolved
                                            }
                                        }
                                        val isHlsStream = bodyStr.contains("#EXTINF:") ||
                                            bodyStr.contains("#EXT-X-STREAM-INF")
                                        if (bodyStr.contains("#EXTM3U") && !isHlsStream) {
                                            val parsedChannels = com.streambd.iptv.utils.M3UParser
                                                .parsePlaylist(bodyStr)
                                            if (parsedChannels.isNotEmpty()) {
                                                val first = parsedChannels.first()
                                                val mergedHeaders = initialHeaders.toMutableMap()
                                                first.httpHeaders?.forEach { (k, v) -> mergedHeaders[k] = v }
                                                first.userAgent?.let { mergedHeaders["User-Agent"] = it }
                                                first.cookie?.let { mergedHeaders["Cookie"] = it }
                                                first.httpReferer?.let { mergedHeaders["Referer"] = it }
                                                first.origin?.let { mergedHeaders["Origin"] = it }

                                                val innerParsed = com.streambd.iptv.utils.M3UParser
                                                    .parseUrlHeaders(first.url)
                                                innerParsed.headers.forEach { (k, v) -> mergedHeaders[k] = v }

                                                return@withContext com.streambd.iptv.utils.ResolvedToken(
                                                    url = innerParsed.cleanUrl,
                                                    headers = mergedHeaders,
                                                    mimeType = androidx.media3.common.MimeTypes.APPLICATION_M3U8,
                                                    isMasterPlaylist = false
                                                )
                                            }
                                        }
                                    }
                                }

                                if (res.isSuccessful) {
                                    val redirectedUrl = res.request.url.toString()
                                    val contentType = res.header("Content-Type")?.lowercase()
                                    val mimeType: String? =
                                        if (contentType?.contains("mpegurl") == true)
                                            androidx.media3.common.MimeTypes.APPLICATION_M3U8
                                        else if (contentType?.contains("dash") == true ||
                                            redirectedUrl.contains(".mpd"))
                                            androidx.media3.common.MimeTypes.APPLICATION_MPD
                                        else com.streambd.iptv.utils.TokenParser
                                            .detectMimeType(redirectedUrl)

                                    val finalUrl = if (redirectedUrl != stream.url || isMasterPlaylist) {
                                        stream.url
                                    } else {
                                        redirectedUrl
                                    }

                                    com.streambd.iptv.utils.ResolvedToken(
                                        url = finalUrl,
                                        headers = initialHeaders,
                                        mimeType = mimeType,
                                        isMasterPlaylist = isMasterPlaylist
                                    )
                                } else null
                            } finally {
                                res.close()
                            }
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            null
                        }
                    }
                } else {
                    null
                }
            }

            if (!resolutionEnabled || retryToken != attemptToken) {
                if (usesWebSession) Trace.emit(Trace.Event.VOD_RESOLVE_STALE, attemptToken, a = traceStage)
                return@LaunchedEffect
            }
            var finalUrl = resolved?.url ?: stream.url
            val rawFinalHeaders = resolved?.headers ?: initialHeaders
            val finalHeaders = com.streambd.iptv.utils.TokenParser
                .applyPlayRefToHeaders(finalUrl, rawFinalHeaders, currentPlayRef)
            val finalDrm = resolved?.drm ?: stream.drm

            val preWrapPath = finalUrl.substringBefore("?").substringBefore("#").lowercase()

            val isMacUrl = MediaResolver.isStalkerMacUrl(stream.url) ||
                MediaResolver.isStalkerMacUrl(finalUrl)
            val isTsUrl = finalUrl.contains("extension=ts", ignoreCase = true) ||
                finalUrl.contains("output=ts", ignoreCase = true) ||
                preWrapPath.endsWith(".ts") ||
                preWrapPath.endsWith("/mpegts")
            val shouldWrapMac = isMacUrl && !isTsUrl

            val shouldWrapInMasterPlaylist = !finalUrl.startsWith("data:", ignoreCase = true) &&
                shouldWrapMac

            if (shouldWrapInMasterPlaylist) {
                val bandwidth = 2_000_000
                val masterPlaylist = "#EXTM3U\n#EXT-X-VERSION:3\n" +
                    "#EXT-X-STREAM-INF:PROGRAM-ID=1,BANDWIDTH=$bandwidth\n$finalUrl"
                finalUrl = "data:application/x-mpegURL;base64," +
                    android.util.Base64.encodeToString(
                        masterPlaylist.toByteArray(),
                        android.util.Base64.NO_WRAP
                    )
            }

            // Same guard as the live player: only treat it as "already playing"
            // when the exact URL is loaded AND the player is not idle. Without
            // the state check, pressing Retry after a playback error (which
            // leaves the media item in place but the player idle) did nothing.
            val alreadyPlaying =
                exoPlayer.currentMediaItem?.localConfiguration?.uri?.toString() == finalUrl &&
                    exoPlayer.playbackState != Player.STATE_IDLE
            if (alreadyPlaying) {
                if (usesWebSession) Trace.emit(Trace.Event.VOD_ALREADY_PLAYING, attemptToken)
                isLoading = false
                return@LaunchedEffect
            }

            // Shared, header-keyed data source factory (same one Live TV uses):
            // keeps the OkHttp connection pool / TLS state warm between plays
            // instead of building a brand-new OkHttpClient per stream.
            val dataSourceFactory = MediaResolver.createDataSourceFactory(context, finalHeaders, resolved?.webViewScope)

            val mediaItemBuilder = MediaItem.Builder().setUri(finalUrl)
            val mimeType = if (shouldWrapInMasterPlaylist ||
                finalUrl.startsWith("data:application/x-mpegURL", ignoreCase = true)
            ) {
                androidx.media3.common.MimeTypes.APPLICATION_M3U8
            } else {
                com.streambd.iptv.utils.TokenParser
                    .detectMimeType(finalUrl, resolved?.mimeType)
            }
            mimeType?.let { mediaItemBuilder.setMimeType(it) }

            val subtitleConfigs = stream.subtitles?.map { sub ->
                MediaItem.SubtitleConfiguration.Builder(android.net.Uri.parse(sub.url))
                    .setMimeType(
                        when {
                            sub.url.endsWith(".vtt", ignoreCase = true) ->
                                androidx.media3.common.MimeTypes.TEXT_VTT
                            sub.url.endsWith(".srt", ignoreCase = true) ->
                                androidx.media3.common.MimeTypes.APPLICATION_SUBRIP
                            sub.url.endsWith(".ass", ignoreCase = true) ||
                                sub.url.endsWith(".ssa", ignoreCase = true) ->
                                androidx.media3.common.MimeTypes.TEXT_SSA
                            else -> androidx.media3.common.MimeTypes.TEXT_VTT
                        }
                    )
                    .setLanguage(sub.language)
                    .setLabel(sub.label ?: sub.language)
                    .build()
            } ?: emptyList()

            if (subtitleConfigs.isNotEmpty()) {
                mediaItemBuilder.setSubtitleConfigurations(subtitleConfigs)
            }

            val loadErrorPolicy = com.streambd.iptv.utils.PlaybackTuning.buildVodLoadErrorPolicy()

            val extractorsFactory = androidx.media3.extractor.DefaultExtractorsFactory()
                .setMp4ExtractorFlags(
                    androidx.media3.extractor.mp4.Mp4Extractor.FLAG_WORKAROUND_IGNORE_EDIT_LISTS
                )

            if (finalUrl.contains("googleusercontent.com", ignoreCase = true)) {
                extractorsFactory.setMatroskaExtractorFlags(
                    androidx.media3.extractor.mkv.MatroskaExtractor.FLAG_DISABLE_SEEK_FOR_CUES
                )
            }

            val mediaSourceFactory = androidx.media3.exoplayer.source.DefaultMediaSourceFactory(
                dataSourceFactory, extractorsFactory
            ).setLoadErrorHandlingPolicy(loadErrorPolicy)

            val drmType = finalDrm?.type
            if (finalDrm != null && drmType != null) {
                val drmScheme = when (drmType.lowercase()) {
                    "widevine" -> C.WIDEVINE_UUID
                    "playready" -> C.PLAYREADY_UUID
                    "clearkey" -> C.CLEARKEY_UUID
                    else -> C.WIDEVINE_UUID
                }

                val drmBuilder = MediaItem.DrmConfiguration.Builder(drmScheme)

                var clearKeyParsed: ClearKeyHelper.ClearKeyParsed? = null
                if (drmType.lowercase() == "clearkey") {
                    clearKeyParsed = ClearKeyHelper.parseClearKeys(
                        finalDrm.rawKeyPair, finalDrm.licenseServer
                    )
                }

                if (clearKeyParsed != null) {
                    val drmSessionManager = ClearKeyHelper.createClearKeyDrmSessionManager(
                        clearKeyParsed.jwkBytes,
                        clearKeyParsed.kidBytesList
                    )
                    mediaSourceFactory.setDrmSessionManagerProvider { drmSessionManager }
                    drmBuilder.setForceSessionsForAudioAndVideoTracks(true)
                    drmBuilder.setMultiSession(true)
                } else if (finalDrm.licenseServer != null) {
                    drmBuilder.setLicenseUri(finalDrm.licenseServer)
                    val licenseHeaders = if (resolved?.webViewScope != null) {
                        WebVerificationSupport.licensePageHeaders(finalHeaders)
                    } else finalHeaders.filterKeys { it.lowercase() != "user-agent" }
                    drmBuilder.setLicenseRequestHeaders(licenseHeaders)
                    drmBuilder.setMultiSession(true)
                }

                if (clearKeyParsed != null || drmType.lowercase() == "clearkey") {
                    drmBuilder.setForceSessionsForAudioAndVideoTracks(true)
                }
                mediaItemBuilder.setDrmConfiguration(drmBuilder.build())
            }

            traceStage = 3
            val mediaSource = mediaSourceFactory.createMediaSource(mediaItemBuilder.build())

            if (!resolutionEnabled || retryToken != attemptToken) {
                if (usesWebSession) Trace.emit(Trace.Event.VOD_RESOLVE_STALE, attemptToken, a = traceStage)
                return@LaunchedEffect
            }
            traceStage = 4
            exoPlayer.setMediaSource(mediaSource)
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
            if (usesWebSession) Trace.emit(Trace.Event.VOD_PREPARE_RETURNED, attemptToken)
        } catch (e: kotlinx.coroutines.CancellationException) {
            if (usesWebSession) {
                // No exception text or stack: b only identifies the public
                // timeout subclass, not the source of other cancellations.
                Trace.emit(
                    Trace.Event.VOD_RESOLVE_CANCELLED, attemptToken, a = traceStage,
                    b = if (e is kotlinx.coroutines.TimeoutCancellationException) 1 else 0
                )
            }
            throw e
        } catch (e: Exception) {
            if (!resolutionEnabled || retryToken != attemptToken) {
                if (usesWebSession) Trace.emit(Trace.Event.VOD_RESOLVE_STALE, attemptToken, a = traceStage)
                return@LaunchedEffect
            }
            if (!usesWebSession) e.printStackTrace()
            else {
                Trace.emit(
                    Trace.Event.VOD_RESOLVE_FAILED, attemptToken,
                    a = traceStage, b = if (e is IllegalStateException) 1 else 0
                )
                android.util.Log.w("VodPlayer", "WebView resolution failed: ${e.javaClass.simpleName}")
            }
            isLoading = false
            isAwaitingFirstFrame = false
            resolveFailed = true

            PlaybackLogger.logVodPlaybackError(
                context = context,
                title = videoTitle ?: stream.provider,
                streamProvider = stream.provider,
                streamQuality = stream.quality,
                streamUrl = stream.url,
                error = null
            )
        } finally {
            isResolving = false
        }
    }

    DisposableEffect(exoPlayer, stream) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (verificationTarget != null) Trace.emit(Trace.Event.VOD_STATE, retryToken, a = playbackState)
                if (verificationPaused || !resolutionEnabled) {
                    isLoading = false
                    isPlayerReady = false
                    return
                }
                isLoading = playbackState == Player.STATE_BUFFERING
                isPlayerReady = playbackState == Player.STATE_READY

                if (playbackState == Player.STATE_READY) {
                    playerError = null
                    if (!hasLoggedPlayback) {
                        hasLoggedPlayback = true
                        val vType = when {
                            selectedMedia == null -> "stream"
                            selectedMedia!!.isMovie -> "movie"
                            else -> "tv"
                        }
                        AnalyticsLogger.logVodPlayed(
                            context = context,
                            title = videoTitle ?: stream.provider,
                            type = vType,
                            provider = stream.provider,
                            season = mainViewModel.selectedSeason.value,
                            episode = mainViewModel.selectedEpisode.value
                        )
                    }
                }
            }

            override fun onIsPlayingChanged(isPlayingState: Boolean) {
                if (verificationTarget != null) {
                    Trace.emit(Trace.Event.VOD_IS_PLAYING, retryToken, a = if (isPlayingState) 1 else 0)
                }
                isPlaying = isPlayingState
            }

            override fun onVolumeChanged(volume: Float) {
                if (verificationTarget != null) {
                    Trace.emit(Trace.Event.VOD_VOLUME, retryToken, a = if (volume == 0f) 1 else 0)
                }
            }

            override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
                if (BuildConfig.DEBUG && verificationTarget != null) {
                    var videoGroups = 0
                    var selectedVideoGroups = 0
                    var audioGroups = 0
                    var selectedAudioGroups = 0
                    tracks.groups.forEach { group ->
                        when (group.type) {
                            C.TRACK_TYPE_VIDEO -> {
                                videoGroups++
                                if (group.isSelected) selectedVideoGroups++
                            }
                            C.TRACK_TYPE_AUDIO -> {
                                audioGroups++
                                if (group.isSelected) selectedAudioGroups++
                            }
                        }
                    }
                    Trace.emit(
                        Trace.Event.VOD_TRACK_GROUPS, retryToken,
                        a = videoGroups, b = selectedVideoGroups,
                        c = audioGroups, d = selectedAudioGroups
                    )
                }
            }

            override fun onRenderedFirstFrame() {
                if (verificationTarget != null) Trace.emit(Trace.Event.VOD_FIRST_FRAME, retryToken)
                isAwaitingFirstFrame = false
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                if (verificationTarget != null) Trace.emit(Trace.Event.VOD_PLAYER_ERROR, retryToken, a = error.errorCode)
                if (verificationPaused || !resolutionEnabled) return
                playerError = error
                isLoading = false
                // Release the first-frame latch, otherwise the loading indicator
                // would sit on top of the error panel (the panel is only shown
                // when no spinner is visible).
                isAwaitingFirstFrame = false
                if (verificationTarget == null) {
                    PlaybackLogger.logVodPlaybackError(
                        context = context,
                        title = videoTitle ?: stream.provider,
                        streamProvider = stream.provider,
                        streamQuality = stream.quality,
                        streamUrl = stream.url,
                        error = error
                    )
                } else {
                    // The exception chain may contain a signed media URL.
                    PlaybackLogger.logVodPlaybackError(
                        context, videoTitle ?: stream.provider,
                        stream.provider, stream.quality, stream.url, null
                    )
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

    val finishExit: () -> Unit = {
        if (BuildConfig.DEBUG && verificationTarget != null) Trace.emit(Trace.Event.VOD_FINISH_EXIT, traceScreenId)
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

    val requestExit: () -> Unit = {
        if (!exitRequested) {
            if (BuildConfig.DEBUG && verificationTarget != null) Trace.emit(Trace.Event.VOD_EXIT_REQUESTED, traceScreenId)
            exitRequested = true
        }
    }

    BackHandler {
        if (BuildConfig.DEBUG && verificationTarget != null) {
            val handling = if (isLocked) 1 else if (flexible && isLandscapeNow) 2 else 3
            Trace.emit(Trace.Event.VOD_BACK_HANDLER, traceScreenId, a = handling)
        }
        if (isLocked) showOverlay = true
        else if (flexible && isLandscapeNow) orientationController.setFullscreen(false)
        else requestExit()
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
                        if (showOverlay) return@onKeyEvent false
                        when (event.nativeKeyEvent.keyCode) {
                            android.view.KeyEvent.KEYCODE_DPAD_LEFT -> {
                                when (event.type) {
                                    KeyEventType.KeyDown -> {
                                        if (!exoPlayer.isCurrentMediaItemSeekable || exoPlayer.duration <= 0) return@onKeyEvent false
                                        if (continuousSeekDirection == 0) {
                                            val newPos = seekBy(exoPlayer, -seekAmount)
                                            progress.overridePosition(newPos)
                                            showSeekFeedback("-10s", SeekSide.Left)
                                        }
                                        continuousSeekDirection = -1
                                        true
                                    }
                                    KeyEventType.KeyUp -> {
                                        continuousSeekDirection = 0
                                        true
                                    }
                                    else -> false
                                }
                            }
                            android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                when (event.type) {
                                    KeyEventType.KeyDown -> {
                                        if (!exoPlayer.isCurrentMediaItemSeekable || exoPlayer.duration <= 0) return@onKeyEvent false
                                        if (continuousSeekDirection == 0) {
                                            val newPos = seekBy(exoPlayer, seekAmount)
                                            progress.overridePosition(newPos)
                                            showSeekFeedback("+10s", SeekSide.Right)
                                        }
                                        continuousSeekDirection = 1
                                        true
                                    }
                                    KeyEventType.KeyUp -> {
                                        continuousSeekDirection = 0
                                        true
                                    }
                                    else -> false
                                }
                            }
                            android.view.KeyEvent.KEYCODE_DPAD_CENTER,
                            android.view.KeyEvent.KEYCODE_ENTER -> {
                                if (event.type == KeyEventType.KeyUp) {
                                    if (!showOverlay) { showOverlay = true; true } else false
                                } else false
                            }
                            else -> false
                        }
                    }
                    .focusRequester(mainFocusRequester)
                    .focusable()
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = {
                                showOverlay = !showOverlay
                            },
                            onDoubleTap = { offset ->
                                if (isLocked || portraitLayout) return@detectTapGestures
                                if (!exoPlayer.isCurrentMediaItemSeekable || exoPlayer.duration <= 0) return@detectTapGestures
                                val isLeft = offset.x < size.width / 2
                                val delta = if (isLeft) -seekAmount else seekAmount
                                val newPos = seekBy(exoPlayer, delta)
                                progress.overridePosition(newPos)
                                showSeekFeedback(
                                    if (isLeft) "-10s" else "+10s",
                                    if (isLeft) SeekSide.Left else SeekSide.Right
                                )
                            }
                        )
                    }
                    .playerBrightnessVolumeGestures(
                        enabled = !portraitLayout && !isLocked && !isTvDevice && !isInPiP,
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
                // SurfaceView is its own compositor layer: rounded clipping
                // applies to the Compose layer, not to the video, so it is only
                // used on the TextureView path.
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

                AnimatedVisibility(
                    visible = showOverlay && !isInPiP,
                    enter = fadeIn(tween(200)),
                    exit = fadeOut(tween(220))
                ) {
                    VodPlayerOverlay(
                        modifier = Modifier.fillMaxSize(),
                        title = videoTitle,
                        scaleModeLabel = scaleMode.shortLabel,
                        isLocked = isLocked,
                        isPlaying = isPlaying,
                        isBuffering = isLoading && !(isPlayerReady && isPlaying) &&
                            playerError == null && !resolveFailed,
                        isMuted = isMuted,
                        progress = progress,
                        playPauseFocusRequester = playPauseFocusRequester,
                        unlockFocusRequester = unlockFocusRequester,
                        onBack = {
                            if (flexible && isLandscapeNow) orientationController.setFullscreen(false)
                            else requestExit()
                        },
                        onUnlock = { isLocked = false },
                        onLock = { isLocked = true },
                        onCycleAspect = {
                            val modes = VideoScaleMode.entries.toTypedArray()
                            val nextIndex = (modes.indexOf(scaleMode) + 1) % modes.size
                            scaleMode = modes[nextIndex]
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
                            }
                        },
                        onOpenTracks = { showTrackSelector = true },
                        onSeekBack = { progress.overridePosition(seekBy(exoPlayer, -seekAmount)) },
                        onSeekForward = { progress.overridePosition(seekBy(exoPlayer, seekAmount)) },
                        onTogglePlay = { if (isPlaying) exoPlayer.pause() else exoPlayer.play() },
                        onSeekTo = { positionMs -> exoPlayer.seekTo(positionMs) },
                        onToggleMute = {
                            isMuted = !isMuted
                            if (verificationTarget != null) {
                                Trace.emit(Trace.Event.VOD_MUTE_BUTTON, retryToken, a = if (isMuted) 1 else 0)
                            }
                            exoPlayer.volume = if (isMuted) 0f else 1f
                        },
                        compact = portraitLayout,
                        showFullscreenButton = flexible,
                        isFullscreen = isLandscapeNow,
                        onToggleFullscreen = {
                            orientationController.setFullscreen(!isLandscapeNow)
                        },
                        isMediaSeekable = { exoPlayer.isCurrentMediaItemSeekable }
                    )
                }

                // Fallback for audio-only / never-rendered surfaces.
                LaunchedEffect(isPlayerReady, isAwaitingFirstFrame) {
                    if (isPlayerReady && isAwaitingFirstFrame) {
                        delay(2_000L)
                        isAwaitingFirstFrame = false
                    }
                }

                val showSpinner = playerError == null && !resolveFailed && !verificationPaused &&
                    (isLoading || isAwaitingFirstFrame) && !isLocked && !isInPiP
                val loadingSeconds = rememberLoadingElapsed(showSpinner)
                val loadingSubtitle = when {
                    loadingSeconds < 5 -> null
                    isResolving -> "Resolving stream…  ${loadingSeconds}s"
                    else -> "Buffering…  ${loadingSeconds}s"
                }
                val loadingRetry: (() -> Unit)? = if (loadingSeconds >= 20) retryPlayback else null

                PlayerLoadingIndicator(
                    visible = showSpinner,
                    modifier = Modifier.align(Alignment.Center),
                    subtitle = loadingSubtitle,
                    onRetry = loadingRetry,
                    forceHide = isPlayerReady && isPlaying && !isAwaitingFirstFrame,
                    onVerify = if (loadingSeconds >= 5) openVerification else null
                )

                if (!showSpinner && !isInPiP && (playerError != null || resolveFailed || verificationPaused)) {
                    val primaryText = when {
                        verificationPaused -> "Playback paused. Verify the site or retry."
                        playerError != null && verificationTarget != null -> "Protected stream playback failed."
                        playerError != null -> playerError?.message ?: "Unknown error"
                        resolveFailed -> "The stream could not be resolved or the URL is unreachable."
                        else -> "Unknown error"
                    }
                    PlaybackErrorPanel(
                        modifier = Modifier.align(Alignment.Center),
                        message = primaryText,
                        cause = if (verificationTarget != null) null else playerError?.cause?.message,
                        onRetry = retryPlayback,
                        compact = portraitLayout,
                        onVerify = openVerification
                    )
                }

                if (showVerification && verificationTarget != null && !isInPiP) {
                    SiteVerificationDialog(
                        target = verificationTarget,
                        onCancel = { showVerification = false },
                        onRetry = {
                            showVerification = false
                            retryPlayback()
                        }
                    )
                }

                if (showTrackSelector) {
                    TrackSelectionDialog(
                        player = exoPlayer,
                        onDismiss = { showTrackSelector = false }
                    )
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

                AnimatedVisibility(
                    visible = seekFeedbackText != null,
                    enter = fadeIn(tween(150)),
                    exit = fadeOut(tween(200)),
                    modifier = Modifier.fillMaxSize()
                ) {
                    seekFeedbackText?.let { text ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 40.dp),
                            contentAlignment = if (seekFeedbackSide == SeekSide.Left)
                                Alignment.CenterStart else Alignment.CenterEnd
                        ) {
                            PlayerSeekFeedbackPill(
                                text = text,
                                isForward = seekFeedbackSide == SeekSide.Right
                            )
                        }
                    }
                }
            }
        }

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
                if (selectedMedia != null && availableStreams.isNotEmpty()) {
                    val m = selectedMedia!!
                    val subtitle = buildString {
                        append(if (m.isMovie) "Movie" else "TV Show")
                        if (!m.displayDate.isNullOrBlank() && m.displayDate.length >= 4) {
                            append("  ·  ").append(m.displayDate.take(4))
                        }
                        if (!m.isMovie) {
                            val season = mainViewModel.selectedSeason.value
                            val episode = mainViewModel.selectedEpisode.value
                            if (season != null && episode != null) {
                                append("  ·  S${season} E${episode}")
                            }
                        }
                    }
                    PortraitSourcePane(
                        streams = availableStreams,
                        currentStream = stream,
                        mediaTitle = m.displayTitle,
                        mediaSubtitle = subtitle,
                        onSelectStream = { newSource ->
                            mainViewModel.selectStream(newSource)
                        },
                        onOpenTracks = { showTrackSelector = true },
                        onFullscreen = { orientationController.setFullscreen(true) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                } else {
                    PortraitStreamInfoPane(
                        stream = stream,
                        onOpenTracks = { showTrackSelector = true },
                        onFullscreen = { orientationController.setFullscreen(true) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                }
            }
        }
    }
}

private fun seekBy(player: ExoPlayer, deltaMs: Long): Long {
    val duration = player.duration
    val raw = player.currentPosition + deltaMs
    val target = if (duration != C.TIME_UNSET && duration > 0) raw.coerceIn(0L, duration)
                 else raw.coerceAtLeast(0L)
    player.seekTo(target)
    return target
}
