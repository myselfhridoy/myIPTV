package com.streambd.iptv.utils

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.drm.DrmSessionManager
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.mkv.MatroskaExtractor
import androidx.media3.extractor.mp4.Mp4Extractor
import com.streambd.iptv.data.models.Channel
import com.streambd.iptv.data.models.DrmConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.net.URLDecoder
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class ResolvedMediaParams(
    val url: String,
    val headers: Map<String, String>,
    val mimeType: String?,
    val drm: DrmConfig?,
    val webViewScope: WebSessionScope? = null
)

@UnstableApi
object MediaResolver {

    private val EXT_REGEX = Regex("\\.(m3u8|mpd|mp4|mkv|ts|webm|flv|avi|mov|mpeg|mpg|m4s|f4m|ism|sdp|m4v|3gp)(\\?|#|$|[\"'])", RegexOption.IGNORE_CASE)
    private val PROTO_REGEX = Regex("^(rtmp|rtsp|udp|srt|rtp|mms)://", RegexOption.IGNORE_CASE)
    private val REDIRECT_REGEX = Regex("(is\\.gd|tinyurl|bit\\.ly|t\\.co|redirect|url=|goto=)", RegexOption.IGNORE_CASE)
    private val DRM_KEY_REGEX = Regex("[0-9a-fA-F]{32}:[0-9a-fA-F]{32}")
    private val MEDIA_PATH_HINT_REGEX = Regex("/(hls|dash|mpegts|manifest|playlist|chunklist|master|index|live)(\\?|/|#|$)", RegexOption.IGNORE_CASE)
    private val MEDIA_QUERY_HINT_REGEX = Regex("[?&](extension|output|type|format|stream|mimetype|media|container)=(m3u8|mpd|ts|hls|dash|mpegts)", RegexOption.IGNORE_CASE)
    private val PAGE_URL_MARKERS = listOf("tokenurl=", "portal.php", "action=create_link", "action=get_profile", "action=handshake", "/player.php")
    private const val MAX_SNIFF_BYTES = 2L * 1024 * 1024
    private const val CACHE_SIZE = 4
    private val STALKER_MAC_REGEX = Regex("[?&]mac=(?:[0-9a-f]{2}(?::|%3a|-)){5}[0-9a-f]{2}(?=&|#|$)", RegexOption.IGNORE_CASE)

    fun isStalkerMacUrl(url: String?): Boolean = !url.isNullOrEmpty() && STALKER_MAC_REGEX.containsMatchIn(url)

    // FIX: Connection timeout 20s -> 8s for faster failover
    val sharedOkHttpClient: OkHttpClient by lazy {
        UnsafeOkHttpClient.getUnsafeOkHttpClient().newBuilder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    fun isKnownPageUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val lower = url.lowercase()
        if (PAGE_URL_MARKERS.any { lower.contains(it) }) return true
        val path = lower.substringBefore("?").substringBefore("#")
        if (path.endsWith(".html") || path.endsWith(".htm")) return true
        return false
    }

    private fun looksLikeMediaUrl(url: String): Boolean {
        if (url.isBlank()) return false
        if (url.startsWith("data:", ignoreCase = true)) return true
        if (PROTO_REGEX.containsMatchIn(url)) return true
        if (EXT_REGEX.containsMatchIn(url)) return true
        if (MEDIA_PATH_HINT_REGEX.containsMatchIn(url)) return true
        if (MEDIA_QUERY_HINT_REGEX.containsMatchIn(url)) return true
        return false
    }

    private suspend fun Call.await(): Response = suspendCancellableCoroutine { cont ->
        cont.invokeOnCancellation { cancel() }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) cont.resumeWithException(e)
            }
            override fun onResponse(call: Call, response: Response) {
                if (cont.isActive) cont.resume(response) else response.close()
            }
        })
    }

    private fun filterHopByHopHeaders(source: Map<String, String>): Map<String, String> {
        val out = linkedMapOf<String, String>()
        source.forEach { (key, value) ->
            val lower = key.lowercase()
            when {
                lower == "host" || lower == "content-length" || lower == "connection" -> { }
                lower == "accept-encoding" -> out["Accept-Encoding"] = "gzip, deflate"
                else -> out[key] = value
            }
        }
        return out
    }

    suspend fun resolveMediaParams(
        context: Context,
        channel: Channel,
        currentSourceUrl: String
    ): ResolvedMediaParams? = withContext(Dispatchers.IO) {
        try {
            val parsedSource = M3UParser.parseUrlHeaders(currentSourceUrl)
            val rawSourceUrl = parsedSource.cleanUrl

            val rawHeaders = mutableMapOf<String, String>()
            channel.userAgent?.let { rawHeaders["User-Agent"] = it }
            channel.cookie?.let { rawHeaders["Cookie"] = it }
            channel.httpReferer?.let { rawHeaders["Referer"] = it }
            channel.origin?.let { rawHeaders["Origin"] = it }
            channel.httpHeaders?.forEach { (k, v) -> rawHeaders[k] = v }
            parsedSource.headers.forEach { (k, v) -> rawHeaders[k] = v }

            val deduped = linkedMapOf<String, Pair<String, String>>()
            rawHeaders.forEach { (k, v) -> deduped[k.lowercase()] = k to v }
            val initialHeaders = linkedMapOf<String, String>()
            deduped.values.forEach { (k, v) -> initialHeaders[k] = v }

            val currentTokenUrl = parsedSource.custom["tokenurl"] ?: channel.tokenUrl
            if (!WebVerificationSupport.isWebViewToken(currentTokenUrl) &&
                initialHeaders.keys.none { it.equals("User-Agent", ignoreCase = true) }
            ) {
                initialHeaders["User-Agent"] = UnsafeOkHttpClient.defaultUserAgent(context)
            }

            val currentTokenMatch = parsedSource.custom["tokenmatch"] ?: channel.tokenMatch
            val currentTokenReplace = parsedSource.custom["tokenreplace"] ?: channel.tokenReplace
            val currentTokenId = parsedSource.custom["tokenid"]?.toIntOrNull() ?: channel.tokenId
            val currentPlayRef = parsedSource.custom["playref"]

            var sourceDrm = channel.drm
            if (parsedSource.custom.containsKey("drm-type") || parsedSource.custom.containsKey("drm-key") || parsedSource.custom.containsKey("drm-url")) {
                val drmType = parsedSource.custom["drm-type"] ?: "clearkey"
                val drmKey = parsedSource.custom["drm-url"] ?: parsedSource.custom["drm-key"]
                val existingPairs = sourceDrm?.rawKeyPair?.split(",")?.filter { it.isNotBlank() }.orEmpty()
                sourceDrm = if (drmKey != null && DRM_KEY_REGEX.containsMatchIn(drmKey)) {
                    val newPairs = DRM_KEY_REGEX.findAll(drmKey).map { it.value }
                    val mergedPairs = (existingPairs + newPairs).distinct().joinToString(",")
                    DrmConfig(type = "clearkey", rawKeyPair = mergedPairs)
                } else if (drmKey != null && drmKey.trim().startsWith("{")) {
                    DrmConfig(type = "clearkey", licenseServer = drmKey, rawKeyPair = sourceDrm?.rawKeyPair)
                } else {
                    DrmConfig(type = drmType, licenseServer = drmKey, rawKeyPair = sourceDrm?.rawKeyPair)
                }
            }

            val isStalkerOrPortal = rawSourceUrl.contains("portal.php", ignoreCase = true) || rawSourceUrl.contains("action=create_link", ignoreCase = true)

            var resolved: ResolvedToken? = null
            if (!currentTokenUrl.isNullOrEmpty() || isStalkerOrPortal || YouTubeExtractor.isYouTubeUrl(rawSourceUrl)) {
                // Human verification is a separate, cancellable UI flow. A
                // foreground WebView retry may need its own full 60s; ordinary
                // token resolution and background prefetch keep the 15s limit.
                val timeoutMs = if (WebVerificationSupport.isWebViewToken(currentTokenUrl)) 65_000L else 15_000L
                resolved = kotlinx.coroutines.withTimeoutOrNull(timeoutMs) {
                    TokenParser.resolveTokenForUrl(
                        context = context, baseUrl = rawSourceUrl, tokenUrl = currentTokenUrl,
                        tokenId = currentTokenId?.toString(), headers = initialHeaders,
                        tokenMatch = currentTokenMatch, tokenReplace = currentTokenReplace, playRef = currentPlayRef
                    )
                }
                if (resolved == null) {
                    if (WebVerificationSupport.isWebViewToken(currentTokenUrl)) {
                        android.util.Log.w("MediaResolver", "WebView token resolution timed out or failed")
                    } else {
                        android.util.Log.w("MediaResolver", "TokenParser resolve timed out or failed for $rawSourceUrl")
                    }
                }
            }

            if (resolved == null) {
                val tokenLower = currentTokenUrl?.trim()?.lowercase().orEmpty()
                val mustUseResolver = tokenLower == "streambd" || tokenLower == "streamplay" || tokenLower == "crichd" || tokenLower == "dlhd" || Regex("""^[\\/]?\d+$""").matches(tokenLower)
                if (mustUseResolver) return@withContext null
                resolved = resolveRedirectsAndPlaylists(rawSourceUrl, initialHeaders)
            }

            var finalUrl = resolved?.url ?: rawSourceUrl
            val rawFinalHeaders = resolved?.headers ?: initialHeaders
            val finalHeaders = TokenParser.applyPlayRefToHeaders(finalUrl, rawFinalHeaders, currentPlayRef)
            val finalDrm = resolved?.drm ?: sourceDrm

            if (resolved == null && isKnownPageUrl(finalUrl)) {
                return@withContext null
            }

            val preWrapPath = finalUrl.substringBefore("?").substringBefore("#").lowercase()
            val isTsStream = finalUrl.contains("extension=ts", ignoreCase = true) || finalUrl.contains("output=ts", ignoreCase = true) || preWrapPath.endsWith(".ts") || preWrapPath.endsWith("/mpegts")
            // A `?mac=...` portal URL is NOT wrapped in a synthetic master
            // playlist any more.
            //
            // Wrapping existed to force HLS interpretation of extension-less
            // portal URLs, but the MIME type is now always set explicitly on
            // the MediaItem (see below), and Media3's HLS parser accepts a
            // multivariant playlist at the top level. All the wrapper did was
            // insert an extra playlist hop before the first segment:
            //   data: master  ->  live.php (variant)  ->  segment
            // became
            //   live.php  ->  segment
            // which is one full round-trip less at every channel zap, plus it
            // no longer fabricates a fake "2 Mbps" variant for ABR to pick.
            // The explicit TokenParser signal (needsPlaylistWrap) is kept,
            // because there the wrapper is the only way to make a raw segment
            // URL playable.
            val shouldWrapInMasterPlaylist = !finalUrl.startsWith("data:", ignoreCase = true) && resolved?.needsPlaylistWrap == true

            if (shouldWrapInMasterPlaylist) {
                val bandwidth = 2_000_000
                val masterPlaylist = "#EXTM3U\n#EXT-X-VERSION:3\n#EXT-X-STREAM-INF:PROGRAM-ID=1,BANDWIDTH=$bandwidth\n$finalUrl"
                finalUrl = "data:application/x-mpegURL;base64," + Base64.encodeToString(masterPlaylist.toByteArray(), Base64.NO_WRAP)
            }

            var mimeType: String? = if (shouldWrapInMasterPlaylist || finalUrl.startsWith("data:application/x-mpegURL", ignoreCase = true)) {
                MimeTypes.APPLICATION_M3U8
            } else {
                TokenParser.detectMimeType(finalUrl, resolved?.mimeType)
            }

            if (mimeType == null && !isKnownPageUrl(finalUrl) && looksLikeMediaUrl(finalUrl)) {
                mimeType = when {
                    finalUrl.contains(".mpd", ignoreCase = true) || finalUrl.contains("dash+xml", ignoreCase = true) || finalUrl.contains("/dash", ignoreCase = true) -> MimeTypes.APPLICATION_MPD
                    else -> MimeTypes.APPLICATION_M3U8
                }
            }

            if (isTsStream && !finalUrl.startsWith("data:", ignoreCase = true)) {
                mimeType = MimeTypes.VIDEO_MP2T
            }

            return@withContext ResolvedMediaParams(
                url = finalUrl,
                headers = finalHeaders,
                drm = finalDrm,
                mimeType = mimeType,
                webViewScope = resolved?.webViewScope
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Exception messages from a source can contain signed URLs.
            android.util.Log.w("MediaResolver", "Media resolution failed: ${e.javaClass.simpleName}")
            return@withContext null
        }
    }

    private suspend fun resolveRedirectsAndPlaylists(rawSourceUrl: String, initialHeaders: Map<String, String>): ResolvedToken? {
        val decodedUrl = try { URLDecoder.decode(rawSourceUrl, "UTF-8") } catch (e: Exception) { rawSourceUrl }
        val isExplicitHlsPhp = rawSourceUrl.contains("live.php", ignoreCase = true) || rawSourceUrl.contains("extension=m3u8", ignoreCase = true) || rawSourceUrl.contains("output=m3u8", ignoreCase = true)
        val hasKnownExtensionOrProto = EXT_REGEX.containsMatchIn(decodedUrl) || PROTO_REGEX.containsMatchIn(rawSourceUrl) || isExplicitHlsPhp
        val isKnownFileHost = rawSourceUrl.contains("googleusercontent.com", ignoreCase = true)

        if (isKnownPageUrl(rawSourceUrl)) return null

        val shouldPreResolve = REDIRECT_REGEX.containsMatchIn(rawSourceUrl) || (!isKnownFileHost && !hasKnownExtensionOrProto)
        if (!shouldPreResolve) return null

        try {
            val safeInitialHeaders = filterHopByHopHeaders(initialHeaders)
            val req = Request.Builder().url(rawSourceUrl).apply { safeInitialHeaders.forEach { (k, v) -> header(k, v) } }.build()

            sharedOkHttpClient.newCall(req).await().use { res ->
                val isPlaylistOrJsonType = isExplicitHlsPhp || res.header("Content-Type")?.lowercase()?.let {
                    it.contains("mpegurl") || it.contains("text/") || it.contains("application/vnd.apple.mpegurl") || it.contains("json") || it.contains("javascript")
                } == true

                val contentLength = res.header("Content-Length")?.toLongOrNull() ?: 0L
                var isMasterPlaylist = false

                if (res.isSuccessful && isPlaylistOrJsonType && contentLength < 10_000_000L) {
                    val bodyStr = res.peekBody(MAX_SNIFF_BYTES).string()
                    isMasterPlaylist = bodyStr.contains("#EXT-X-STREAM-INF")

                    if (bodyStr.trim().startsWith("{")) {
                        val stalkerResolved = TokenParser.resolveStalkerPortalOrJson(rawSourceUrl, initialHeaders, bodyStr)
                        if (stalkerResolved != null) return stalkerResolved
                    }

                    val isHlsStream = bodyStr.contains("#EXTINF:") || bodyStr.contains("EXT-X-STREAM-INF")
                    if (bodyStr.contains("#EXTM3U") && (bodyStr.contains("EXTHTTP:") || !isHlsStream)) {
                        val parsedChannels = M3UParser.parsePlaylist(bodyStr)
                        if (parsedChannels.isNotEmpty()) {
                            val first = parsedChannels.first()
                            val mergedHeaders = initialHeaders.toMutableMap()
                            first.httpHeaders?.forEach { (k, v) -> mergedHeaders[k] = v }
                            first.userAgent?.let { mergedHeaders["User-Agent"] = it }
                            first.cookie?.let { mergedHeaders["Cookie"] = it }
                            first.httpReferer?.let { mergedHeaders["Referer"] = it }
                            first.origin?.let { mergedHeaders["Origin"] = it }
                            val innerParsed = M3UParser.parseUrlHeaders(first.url)
                            innerParsed.headers.forEach { (k, v) -> mergedHeaders[k] = v }
                            return ResolvedToken(url = innerParsed.cleanUrl, headers = mergedHeaders, mimeType = MimeTypes.APPLICATION_M3U8, isMasterPlaylist = false)
                        }
                    }

                    if (isHlsStream && !bodyStr.trim().startsWith("#EXTM3U")) {
                        return ResolvedToken(url = res.request.url.toString(), headers = initialHeaders, mimeType = MimeTypes.APPLICATION_M3U8, isMasterPlaylist = isMasterPlaylist)
                    }
                }

                if (res.isSuccessful) {
                    val redirectedUrl = res.request.url.toString()
                    val contentType = res.header("Content-Type")?.lowercase()
                    val mimeType: String? = when {
                        contentType?.contains("mpegurl") == true || redirectedUrl.contains(".m3u8", ignoreCase = true) || isMasterPlaylist -> MimeTypes.APPLICATION_M3U8
                        contentType?.contains("dash") == true || redirectedUrl.contains(".mpd", ignoreCase = true) -> MimeTypes.APPLICATION_MPD
                        else -> TokenParser.detectMimeType(redirectedUrl)
                    }
                    return ResolvedToken(url = redirectedUrl, headers = initialHeaders, mimeType = mimeType, isMasterPlaylist = isMasterPlaylist)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return null
    }

    /**
     * Cache ordinary player factories as before. WebView-derived sources use a
     * separate, normally validated TLS client and a redirect-aware interceptor:
     * browser cookies are looked up for each exact first-party request URL,
     * never installed as default headers for every stream/redirect.
     */
    fun createDataSourceFactory(
        context: Context,
        headers: Map<String, String>,
        webViewScope: WebSessionScope? = null
    ): DefaultDataSource.Factory {
        val safeHeaders = filterHopByHopHeaders(headers)
        if (webViewScope != null) {
            // Each resolve gets a new cookie store. A retry after verification
            // must not reuse a native cookie/tombstone from an older session.
            // newBuilder() still shares the safe client's connection pool.
            val client = UnsafeOkHttpClient.safe.newBuilder()
                .cookieJar(okhttp3.CookieJar.NO_COOKIES)
                .addNetworkInterceptor(
                    WebSessionMediaInterceptor(webViewScope, safeHeaders) { requestUrl ->
                        android.webkit.CookieManager.getInstance().getCookie(requestUrl)
                    }
                )
                .build()
            return DefaultDataSource.Factory(context.applicationContext, OkHttpDataSource.Factory(client))
        }

        val key = buildString {
            safeHeaders.entries
                .sortedBy { it.key.lowercase() }
                .forEach { (k, v) -> append(k.lowercase()).append('=').append(v).append('\u0000') }
        }
        synchronized(dataSourceCache) {
            dataSourceCache[key]?.let { return it }
            val client = sharedOkHttpClient.newBuilder().apply {
                addNetworkInterceptor { chain ->
                    val originalReq = chain.request()
                    val builder = originalReq.newBuilder()
                    safeHeaders.forEach { (k, v) -> builder.header(k, v) }
                    chain.proceed(builder.build())
                }
            }.build()
            val httpFactory = OkHttpDataSource.Factory(client).setDefaultRequestProperties(safeHeaders)
            val factory = DefaultDataSource.Factory(context.applicationContext, httpFactory)
            dataSourceCache[key] = factory
            return factory
        }
    }

    /** Header-keyed LRU of data source factories (see [createDataSourceFactory]). */
    private val dataSourceCache = object : LinkedHashMap<String, DefaultDataSource.Factory>(CACHE_SIZE, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, DefaultDataSource.Factory>): Boolean =
            size > CACHE_SIZE
    }

    @androidx.annotation.MainThread
    fun buildMediaSource(context: Context, params: ResolvedMediaParams): MediaSource {
        check(android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) { "MediaResolver.buildMediaSource must be called on the main thread" }

        val finalUrl = params.url
        val finalHeaders = params.headers
        val mimeType = params.mimeType
        val finalDrm = params.drm
        val safeHeaders = filterHopByHopHeaders(finalHeaders)

        val dataSourceFactory = createDataSourceFactory(context, finalHeaders, params.webViewScope)

        val mediaItemBuilder = MediaItem.Builder().setUri(finalUrl)
        mimeType?.let { mediaItemBuilder.setMimeType(it) }

        // Live edge policy lives in PlaybackTuning so Live TV and the rest of
        // the engine cannot drift apart again.
        mediaItemBuilder.setLiveConfiguration(PlaybackTuning.liveConfiguration())

        val loadErrorPolicy = PlaybackTuning.buildLiveLoadErrorPolicy()

        val extractorsFactory = DefaultExtractorsFactory().setMp4ExtractorFlags(Mp4Extractor.FLAG_WORKAROUND_IGNORE_EDIT_LISTS)

        if (finalUrl.contains("googleusercontent.com", ignoreCase = true)) {
            extractorsFactory.setMatroskaExtractorFlags(MatroskaExtractor.FLAG_DISABLE_SEEK_FOR_CUES)
        }

        // Set below when the source is ClearKey-encrypted; both factory types
        // accept the same provider, so the choice of factory stays independent.
        var clearKeySessionManager: DrmSessionManager? = null

        if (finalDrm != null && (finalDrm.type != null || !finalDrm.rawKeyPair.isNullOrBlank() || !finalDrm.licenseServer.isNullOrBlank())) {
            var clearKeyParsed: ClearKeyHelper.ClearKeyParsed? = null
            val isClearKey = finalDrm.type?.contains("clearkey", ignoreCase = true) == true || !finalDrm.rawKeyPair.isNullOrBlank()

            if (isClearKey) {
                clearKeyParsed = ClearKeyHelper.parseClearKeys(finalDrm.rawKeyPair, finalDrm.licenseServer)
            }

            val drmScheme = if (clearKeyParsed != null || isClearKey) C.CLEARKEY_UUID else {
                when (finalDrm.type?.lowercase()) {
                    "widevine" -> C.WIDEVINE_UUID
                    "playready" -> C.PLAYREADY_UUID
                    "clearkey" -> C.CLEARKEY_UUID
                    else -> C.WIDEVINE_UUID
                }
            }

            val drmBuilder = MediaItem.DrmConfiguration.Builder(drmScheme)

            if (clearKeyParsed != null) {
                clearKeySessionManager = ClearKeyHelper.createClearKeyDrmSessionManager(clearKeyParsed.jwkBytes, clearKeyParsed.kidBytesList)
                drmBuilder.setForceSessionsForAudioAndVideoTracks(true)
                drmBuilder.setMultiSession(true)
            } else if (finalDrm.licenseServer != null) {
                drmBuilder.setLicenseUri(finalDrm.licenseServer)
                val licenseHeaders = if (params.webViewScope != null) {
                    // DRM has a separate callback which can follow redirects.
                    WebVerificationSupport.licensePageHeaders(safeHeaders)
                } else safeHeaders.filterKeys { it.lowercase() != "user-agent" }
                drmBuilder.setLicenseRequestHeaders(licenseHeaders)
                drmBuilder.setMultiSession(true)
            }

            if (clearKeyParsed != null || isClearKey) {
                drmBuilder.setForceSessionsForAudioAndVideoTracks(true)
            }
            mediaItemBuilder.setDrmConfiguration(drmBuilder.build())
        }

        val mediaItem = mediaItemBuilder.build()

        // ── HLS: keep token-redirecting portals alive ──────────────────────
        // A portal `live.php?…&extension=m3u8` answers 302 with a token URL
        // that dies after a few seconds. Left alone, Media3 reloads that dead
        // URL every few seconds and the channel stalls (HTTP 509). Building the
        // HlsMediaSource ourselves lets RedirectSafeHlsParserFactory make the
        // player reload the original address instead — see that class.
        val isHls = MimeTypes.APPLICATION_M3U8.equals(mimeType, ignoreCase = true) ||
            (mimeType == null && looksLikeHls(finalUrl))

        if (isHls) {
            val hlsFactory = HlsMediaSource.Factory(dataSourceFactory)
                .setLoadErrorHandlingPolicy(loadErrorPolicy)
                .setPlaylistParserFactory(RedirectSafeHlsParserFactory(Uri.parse(finalUrl)))
            clearKeySessionManager?.let { manager ->
                hlsFactory.setDrmSessionManagerProvider { manager }
            }
            return hlsFactory.createMediaSource(mediaItem)
        }

        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory)
            .setLoadErrorHandlingPolicy(loadErrorPolicy)
        clearKeySessionManager?.let { manager ->
            mediaSourceFactory.setDrmSessionManagerProvider { manager }
        }
        return mediaSourceFactory.createMediaSource(mediaItem)
    }

    /**
     * HLS by address shape, used only when no MIME type was resolved.
     * Portals hide the format behind a PHP endpoint, so the `extension=` /
     * `output=` hints and the `live.php` path matter as much as the suffix.
     */
    private fun looksLikeHls(url: String): Boolean {
        val path = url.substringBefore('?').substringBefore('#').lowercase()
        if (path.endsWith(".m3u8") || path.endsWith(".m3u")) return true
        if (path.endsWith(".mpd") || path.endsWith(".mp4") || path.endsWith(".mkv") ||
            path.endsWith(".ts") || path.endsWith(".webm")
        ) return false
        val lower = url.lowercase()
        return lower.contains("extension=m3u8") || lower.contains("output=m3u8") ||
            lower.contains("live.php") || lower.contains("extension=hls")
    }
}
