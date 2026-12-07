package com.streambd.iptv.utils

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayInputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object WebViewSniffer {

    private const val TAG = "WebViewSniffer"
    private const val HLS_MIME_TYPE = "application/x-mpegURL"

    // Only used if the installed WebView cannot provide native per-view mute.
    // It is best effort: it does not control Web Audio and, without document-
    // start support, evaluateJavascript reaches only the main frame. No bridge,
    // network request, URL, cookie or page data is accessed by this script.
    private val silentMediaFallbackJs = """
        (function() {
            if (window.__streambdSilentSnifferV1__) return;
            window.__streambdSilentSnifferV1__ = true;

            function mute(el) {
                try {
                    var tag = el && el.tagName && String(el.tagName).toUpperCase();
                    if ((tag === 'VIDEO' || tag === 'AUDIO') && !el.muted) el.muted = true;
                } catch (e) {}
            }
            function scan(root) {
                try {
                    mute(root);
                    if (!root || !root.querySelectorAll) return;
                    var media = root.querySelectorAll('audio,video');
                    for (var i = 0; i < media.length; i++) mute(media[i]);
                } catch (e) {}
            }

            // Also catches programmatically played elements not attached to
            // the DOM. Keep the original result/arguments and do not pause it.
            try {
                var proto = window.HTMLMediaElement && window.HTMLMediaElement.prototype;
                var originalPlay = proto && proto.play;
                if (typeof originalPlay === 'function') {
                    proto.play = function() {
                        mute(this);
                        return originalPlay.apply(this, arguments);
                    };
                }
            } catch (e) {}
            try {
                document.addEventListener('play', function(e) { mute(e.target); }, true);
                document.addEventListener('playing', function(e) { mute(e.target); }, true);
                document.addEventListener('volumechange', function(e) { mute(e.target); }, true);
            } catch (e) {}
            try {
                var Observer = window.MutationObserver;
                if (Observer) {
                    new Observer(function(records) {
                        for (var i = 0; i < records.length; i++) {
                            var nodes = records[i].addedNodes || [];
                            for (var j = 0; j < nodes.length; j++) scan(nodes[j]);
                        }
                    }).observe(document, { childList: true, subtree: true });
                }
            } catch (e) {}
            scan(document);
        })();
    """.trimIndent()

    private val knownStreamDomains = listOf(
        "dlhd", "daddylive", "streamserver", "hdstreams",
        "embedstream", "livehdstream", "streambtw", "hdvid",
        "embed", "stream", "live", "player", "cdn", "sportshd",
        "crictime", "crichd", "livetv", "tvstream", "sportlemon",
        "footybite", "buffstream", "crackstreams", "reddit-stream",
        "sportsupa", "sport"
    )

    private val adKeywords = listOf(
        "adsystem", "popads", "popcash", "exoclick", "propellerads",
        "adsterra", "doubleclick", "syndication", "adservice", "adserver",
        "tracker", "analytics", "banner", "popunder", "exdynsrv",
        "adskeeper", "mgid", "/ads/", "adx", "pyppo", "prebid",
        "googletag", "outbrain", "taboola", "adclick", "clickadu",
        "adcash", "hilltopads", "trafficjunky",
        "caligaoctrois", "/lp/i/"
    )

    private val adultKeywords = listOf("bongacams", "chaturbate", "jerkmate")
    private val adultHostSuffixes = listOf(".cyou")

    private val adVideoKeywords = listOf(
        "preroll", "midroll", "postroll", "advertisement",
        "vast", "vmap", "adbreak", "ad_segment"
    )

    private val pageUrlHints = listOf("tokenurl=", "streamplay", "streambd")
    private val pageUrlExts = listOf(".php", ".html", ".htm", ".asp", ".aspx", ".jsp")

    private val videoExtRegex = Regex("""\.(m3u8|mpd|mp4|webm|flv|mkv)(?=$|[/;])""", RegexOption.IGNORE_CASE)
    private val hlsPathRegex = Regex("""\.m3u8(?=$|[/;])""", RegexOption.IGNORE_CASE)
    private val bareVideoNames = setOf("manifest", "chunklist")

    // Only explicit HTTP(S) HLS paths take precedence over page-hint strings.
    // WebSessionScope still applies its credential and transport checks later.
    private fun isExplicitHlsUrl(url: String): Boolean = try {
        val parsed = Uri.parse(url)
        val scheme = parsed.scheme?.lowercase()
        val path = parsed.path.orEmpty()
        val looksLikePage = pageUrlExts.any { path.endsWith(it, ignoreCase = true) }
        (scheme == "http" || scheme == "https") && !parsed.host.isNullOrBlank() &&
            !looksLikePage && hlsPathRegex.containsMatchIn(path)
    } catch (_: Exception) {
        false
    }

    private fun isVideoUrl(url: String, scopedWebSession: Boolean): Boolean {
        if (url.isBlank()) return false
        // `streambd`, `streamplay` and `tokenurl` may occur in a host, path or
        // signed query of the actual manifest. Page-hint filtering must not
        // reject a genuine, explicit HLS path in the scoped WebView flow.
        if (scopedWebSession && isExplicitHlsUrl(url)) return true
        val lower = url.lowercase()
        if (pageUrlHints.any { lower.contains(it) }) return false
        if (pageUrlExts.any { lower.substringBefore("?").endsWith(it) }) return false

        val path = try {
            Uri.parse(url).path.orEmpty()
        } catch (e: Exception) {
            url.substringBefore("?")
        }
        if (path.isEmpty()) return false
        if (videoExtRegex.containsMatchIn(path)) return true
        val last = path.trimEnd('/').substringAfterLast('/').lowercase()
        return !last.contains('.') && last in bareVideoNames
    }

    private fun isAdVideoUrl(url: String, scopedWebSession: Boolean): Boolean {
        // Signed query values can coincidentally contain ad words. Retain ad
        // checks on host, path and query keys for explicit scoped HLS; keep
        // legacy whole-URL behavior for all other candidates.
        val inspected = if (scopedWebSession && isExplicitHlsUrl(url)) {
            try {
                val parsed = Uri.parse(url)
                val queryKeys = parsed.encodedQuery.orEmpty().split('&')
                    .joinToString("&") { it.substringBefore('=') }
                parsed.host.orEmpty() + parsed.path.orEmpty() + "?" + queryKeys
            } catch (_: Exception) { url }
        } else url
        val lower = inspected.lowercase()
        return adVideoKeywords.any { lower.contains(it) }
    }

    // ফিক্সড: Query Parameter-এ ad থাকলেও যেন আসল ভিডিও ব্লক না হয়
    private fun isAdUrl(url: String): Boolean {
        val host = try { Uri.parse(url).host?.lowercase().orEmpty() } catch (e: Exception) { "" }
        val path = try { Uri.parse(url).path?.lowercase().orEmpty() } catch (e: Exception) { "" }

        // ১. অ্যাডাল্ট ডোমেইন চেক
        if (adultKeywords.any { host.contains(it) }) return true
        if (adultHostSuffixes.any { host.endsWith(it) }) return true

        // ২. অ্যাড ডোমেইন চেক (শুধু হোস্টের মধ্যে)
        if (adKeywords.any { host.contains(it) }) return true

        // ৩. অ্যাড পাথ চেক (শুধু পাথের মধ্যে, Query Parameter-এ নয়)
        val adPathKeywords = listOf(
            "preroll", "midroll", "postroll", "advertisement", 
            "vast", "vmap", "adbreak", "ad_segment", "/ads/", "/ad/", "popunder"
        )
        if (adPathKeywords.any { path.contains(it) }) return true

        return false
    }

    private fun isSameDomain(h1: String, h2: String): Boolean {
        if (h1 == h2) return true
        val r1 = h1.split(".").takeLast(2).joinToString(".")
        val r2 = h2.split(".").takeLast(2).joinToString(".")
        return r1 == r2
    }

    private fun getRootDomain(host: String?): String {
        if (host.isNullOrBlank()) return ""
        val parts = host.split(".")
        return if (parts.size >= 3 && parts[parts.size - 2] in listOf("com", "co", "net", "org", "gov", "edu")) {
            parts.takeLast(3).joinToString(".")
        } else if (parts.size >= 2) {
            parts.takeLast(2).joinToString(".")
        } else host
    }

    private fun extractOrigin(url: String): String {
        return try {
            val u = Uri.parse(url)
            "${u.scheme}://${u.host}"
        } catch (e: Exception) { "" }
    }

    private val garbageCookiePrefixes = listOf(
        "_ga", "_gid", "_fbp", "_gcl", "wzrk", "mp_", "ajs_", "ad_", "_hj", "__utm"
    )

    private fun filterEssentialCookies(rawCookie: String?): String {
        if (rawCookie.isNullOrBlank()) return ""
        val cookieMap = linkedMapOf<String, String>()
        rawCookie.split(";").forEach { part ->
            val eq = part.indexOf('=')
            if (eq > 0) {
                val k = part.substring(0, eq).trim()
                val v = part.substring(eq + 1).trim()
                if (k.isNotEmpty()) cookieMap[k] = v
            }
        }
        if (cookieMap.containsKey("Edge-Cache-Cookie")) {
            return "Edge-Cache-Cookie=${cookieMap["Edge-Cache-Cookie"]}"
        }
        val cleanMap = cookieMap.filterKeys { key ->
            garbageCookiePrefixes.none { g -> key.startsWith(g, ignoreCase = true) } &&
            !key.contains("mixpanel", ignoreCase = true)
        }
        return cleanMap.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    private fun mergeCookies(vararg cookieStrings: String?): String {
        val mergedRaw = cookieStrings.filterNotNull().filter { it.isNotBlank() }.joinToString("; ")
        return filterEssentialCookies(mergedRaw)
    }

    private fun parseSimpleJson(json: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        try {
            val org = android.util.JsonReader(java.io.StringReader(json))
            org.beginObject()
            while (org.hasNext()) { map[org.nextName()] = org.nextString() }
            org.endObject()
        } catch (e: Exception) {}
        return map
    }

    private fun blockedResponse(): WebResourceResponse {
        val response = WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream("".toByteArray()))
        response.setStatusCodeAndReasonPhrase(403, "Forbidden")
        response.responseHeaders = mapOf(
            "Access-Control-Allow-Origin" to "*",
            "Cache-Control" to "no-store, no-cache"
        )
        return response
    }

    private class SnifferJSInterface(
        private val secretToken: String,
        private val currentInputUrl: String,
        private val bypassUA: String,
        private val onVideoDetected: (ResolvedToken) -> Unit,
        private val onKeyFound: (String) -> Unit,
        private val currentPageUrlGetter: () -> String,
        private val scopedWebSession: Boolean,
        private val traceId: Int
    ) {
        private val tracedHlsScopeRejection = if (traceId != 0) java.util.concurrent.atomic.AtomicBoolean(false) else null
        @JavascriptInterface
        fun onClearKey(token: String, keyJson: String) {
            if (token != secretToken) return
            onKeyFound(keyJson)
        }

        @JavascriptInterface
        fun onVideoFoundWithHeaders(token: String, videoUrl: String, headersJson: String) {
            if (token != secretToken) return
            if (videoUrl.isBlank()) return
            if (!isVideoUrl(videoUrl, scopedWebSession) || isAdVideoUrl(videoUrl, scopedWebSession) || isAdUrl(videoUrl)) return
            // JS hooks can report a URL before shouldInterceptRequest sees it.
            // Apply the same narrow ad-host policy to scoped JS candidates.
            if (scopedWebSession && WebAdPolicy.shouldBlock(Uri.parse(videoUrl), Uri.parse(currentInputUrl).host)) return

            try {
                val headers = parseSimpleJson(headersJson)
                val referer = headers["referer"] ?: headers["Referer"] ?: currentInputUrl
                val origin = headers["origin"] ?: headers["Origin"] ?: extractOrigin(currentInputUrl)
                // Never accept a page-supplied UA in the scoped flow: both
                // verification and sniffing must use the WebView's real UA.
                val ua = if (scopedWebSession) bypassUA else
                    headers["user-agent"] ?: headers["User-Agent"] ?: bypassUA
                val webScope = if (scopedWebSession) {
                    WebSessionScope.from(currentPageUrlGetter(), videoUrl) ?: run {
                        if (isExplicitHlsUrl(videoUrl) && tracedHlsScopeRejection?.compareAndSet(false, true) == true) {
                            DebugPlaybackTrace.emit(DebugPlaybackTrace.Event.SNIFF_HLS_SCOPE_REJECTED, traceId, a = 1)
                        }
                        return
                    }
                } else null
                // The legacy path is left intact for other token types. Scoped
                // sessions never flatten page, iframe and media cookies together.
                val finalCookie = if (scopedWebSession) "" else {
                    val jsCookie = headers["cookie"] ?: headers["Cookie"] ?: ""
                    val cm = CookieManager.getInstance()
                    cm.flush()
                    val rootDomain = getRootDomain(Uri.parse(referer).host)
                    mergeCookies(
                        jsCookie, cm.getCookie(videoUrl), cm.getCookie(referer),
                        cm.getCookie("https://$rootDomain"),
                        cm.getCookie(currentPageUrlGetter()), cm.getCookie(currentInputUrl)
                    )
                }

                val extraHeaders = headers.filterKeys { key ->
                    key.lowercase() !in listOf(
                        "referer", "origin", "cookie", "user-agent", "host", "content-length"
                    )
                }.toMutableMap()

                extraHeaders["Referer"] = referer
                extraHeaders["Origin"] = origin
                extraHeaders["User-Agent"] = ua
                if (finalCookie.isNotEmpty()) extraHeaders["Cookie"] = finalCookie

                onVideoDetected(ResolvedToken(
                    url = videoUrl, headers = extraHeaders,
                    mimeType = if (scopedWebSession && isExplicitHlsUrl(videoUrl)) HLS_MIME_TYPE else null,
                    webViewScope = webScope
                ))
            } catch (e: Exception) {
                if (!scopedWebSession) Log.e(TAG, "Header parse error: ${e.message}")
            }
        }

        @JavascriptInterface
        fun log(msg: String) {
            if (!scopedWebSession && com.streambd.iptv.BuildConfig.DEBUG) {
                Log.d("WebViewSniffer_JS", msg)
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    suspend fun sniff(
        context: Context,
        url: String,
        headers: Map<String, String>? = null,
        userAgent: String? = null,
        scopedWebSession: Boolean = false
    ): ResolvedToken? = withContext(Dispatchers.Main) {
        val traceId = DebugPlaybackTrace.beginSniffer(scopedWebSession)
        withTimeoutOrNull(60000L) { // TX3 Mini-র জন্য ৬০ সেকেন্ড টাইমআউট
            suspendCancellableCoroutine { continuation ->
                var isResumed = false
                var foundMpdUrl: String? = null
                var foundMpdHeaders: Map<String, String>? = null
                var foundMpdScope: WebSessionScope? = null
                var foundKeyJson: String? = null
                var mpdTimeoutRunnable: Runnable? = null
                val handler = Handler(Looper.getMainLooper())
                val currentPageUrl = java.util.concurrent.atomic.AtomicReference(url)
                val tracedNetworkCandidate = java.util.concurrent.atomic.AtomicBoolean(false)
                // Only coarse, bounded request-shape flags are emitted; never a
                // URL, query, domain, header value or hash. No allocation in release.
                val tracedHlsShapes = if (traceId != 0) java.util.concurrent.ConcurrentHashMap.newKeySet<Int>() else null
                val tracedHlsScopeRejection = if (traceId != 0) java.util.concurrent.atomic.AtomicBoolean(false) else null

                CookieManager.getInstance().apply { setAcceptCookie(true) }

                val webView = object : WebView(context) {
                    // The scoped sniffer can use the real viewport without
                    // stealing touch, D-pad or pointer events from the player.
                    override fun dispatchTouchEvent(event: android.view.MotionEvent): Boolean =
                        if (scopedWebSession) false else super.dispatchTouchEvent(event)
                    override fun dispatchGenericMotionEvent(event: android.view.MotionEvent): Boolean =
                        if (scopedWebSession) false else super.dispatchGenericMotionEvent(event)
                    override fun dispatchHoverEvent(event: android.view.MotionEvent): Boolean =
                        if (scopedWebSession) false else super.dispatchHoverEvent(event)
                    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean =
                        if (scopedWebSession) false else super.dispatchKeyEvent(event)
                }.apply {
                    alpha = 0f
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    if (scopedWebSession) {
                        isFocusableInTouchMode = false
                        isFocusable = false
                        isClickable = false
                        importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                    }
                    // TX3 Mini-র জন্য Software Rendering (ভালো ডিভাইসেও কোনো সমস্যা হবে না)
                    try {
                        setLayerType(android.view.View.LAYER_TYPE_SOFTWARE, null)
                    } catch (e: Exception) {
                        Log.e(TAG, "Layer type error: ${e.message}")
                    }
                }
                var isCleanedUp = false
                fun cleanup() {
                    if (isCleanedUp) return
                    isCleanedUp = true
                    // Ignore callbacks that were already queued when a sniff
                    // was cancelled or timed out.
                    isResumed = true
                    DebugPlaybackTrace.emit(DebugPlaybackTrace.Event.SNIFF_CLEANUP, traceId)
                    handler.removeCallbacksAndMessages(null)
                    // A failure in one cleanup operation must not skip destroy.
                    try { webView.stopLoading() } catch (_: Exception) {}
                    try { webView.onPause() } catch (_: Exception) {}
                    try { webView.removeJavascriptInterface("AndroidBridge") } catch (_: Exception) {}
                    try {
                        (webView.parent as? android.view.ViewGroup)?.removeView(webView)
                    } catch (_: Exception) {}
                    try {
                        webView.destroy()
                        DebugPlaybackTrace.emit(DebugPlaybackTrace.Event.SNIFF_DESTROY_RETURNED, traceId)
                    } catch (_: Exception) {
                        DebugPlaybackTrace.emit(DebugPlaybackTrace.Event.SNIFF_DESTROY_FAILED, traceId)
                    }
                }

                continuation.invokeOnCancellation {
                    DebugPlaybackTrace.emit(DebugPlaybackTrace.Event.SNIFF_CANCEL_REQUESTED, traceId)
                    handler.post { cleanup() }
                }

                try {
                // This WebView is an invisible resolver, not the actual player.
                // Native mute is per WebView and must be applied before loadUrl.
                val nativeMuted = try {
                    if (WebViewFeature.isFeatureSupported(WebViewFeature.MUTE_AUDIO)) {
                        WebViewCompat.setAudioMuted(webView, true)
                        WebViewCompat.isAudioMuted(webView)
                    } else false
                } catch (_: Exception) { false }
                val needsAudioFallback = !nativeMuted
                var documentStartFallback = false
                if (needsAudioFallback) {
                    try {
                        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                            // Script only mutes HTML media. It exposes no object or
                            // bridge to frames and reads no page/session data.
                            WebViewCompat.addDocumentStartJavaScript(
                                webView, silentMediaFallbackJs, setOf("*")
                            )
                            documentStartFallback = true
                        }
                    } catch (_: Exception) { }
                }
                // 2=native per-view mute, 1=document-start JS fallback,
                // 0=main-frame callback JS fallback; not proof of audible output.
                DebugPlaybackTrace.emit(
                    DebugPlaybackTrace.Event.SNIFF_AUDIO_POLICY, traceId,
                    a = if (nativeMuted) 2 else if (documentStartFallback) 1 else 0
                )
                fun injectAudioFallback(view: WebView) {
                    if (!needsAudioFallback) return
                    try { view.evaluateJavascript(silentMediaFallbackJs, null) } catch (_: Exception) { }
                }
                val requestedPageHost = Uri.parse(url).host
                CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)
                val bypassUA = userAgent?.takeIf { it.isNotBlank() }
                    ?: if (scopedWebSession) webView.settings.userAgentString else
                        "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/119.0.0.0 Mobile Safari/537.36"

                var addedToWindow = false
                try {
                    if (context is android.app.Activity && !context.isFinishing && !context.isDestroyed) {
                        val rootView = context.findViewById<android.view.ViewGroup>(android.R.id.content)
                        if (rootView != null) {
                            val size = if (scopedWebSession) android.view.ViewGroup.LayoutParams.MATCH_PARENT else 20
                            rootView.addView(webView, android.view.ViewGroup.LayoutParams(size, size))
                            addedToWindow = true
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error attaching WebView to Activity", e)
                }

                DebugPlaybackTrace.emit(
                    DebugPlaybackTrace.Event.SNIFF_ATTACHED, traceId,
                    a = if (addedToWindow) 1 else 0
                )
                if (!addedToWindow) {
                    webView.measure(
                        android.view.View.MeasureSpec.makeMeasureSpec(1280, android.view.View.MeasureSpec.EXACTLY),
                        android.view.View.MeasureSpec.makeMeasureSpec(720, android.view.View.MeasureSpec.EXACTLY)
                    )
                    webView.layout(0, 0, 1280, 720)
                }

                val secretToken = java.util.UUID.randomUUID().toString()

                val jsInterface = SnifferJSInterface(
                    secretToken = secretToken,
                    currentInputUrl = url,
                    bypassUA = bypassUA,
                    onVideoDetected = { resolved ->
                        DebugPlaybackTrace.emit(
                            DebugPlaybackTrace.Event.SNIFF_JS_CANDIDATE, traceId,
                            a = if (isExplicitHlsUrl(resolved.url)) 1 else 0
                        )
                        handler.post {
                            if (isResumed) return@post
                            val lowerUrl = resolved.url.lowercase()

                            if (!(scopedWebSession && isExplicitHlsUrl(resolved.url)) && lowerUrl.contains(".mpd")) {
                                if (foundKeyJson != null) {
                                    isResumed = true
                                    cleanup()
                                    val drmConfig = com.streambd.iptv.data.models.DrmConfig(
                                        type = "clearkey",
                                        licenseServer = foundKeyJson!!
                                    )
                                    continuation.resume(
                                        ResolvedToken(url = resolved.url, headers = resolved.headers, drm = drmConfig, webViewScope = resolved.webViewScope)
                                    )
                                } else {
                                    foundMpdUrl = resolved.url
                                    foundMpdHeaders = resolved.headers
                                    foundMpdScope = resolved.webViewScope
                                    if (mpdTimeoutRunnable == null) {
                                        mpdTimeoutRunnable = Runnable {
                                            if (!isResumed) {
                                                isResumed = true
                                                cleanup()
                                                continuation.resume(
                                                    ResolvedToken(url = resolved.url, headers = resolved.headers, webViewScope = resolved.webViewScope)
                                                )
                                            }
                                        }
                                        handler.postDelayed(mpdTimeoutRunnable!!, 3000)
                                    }
                                }
                            } else {
                                isResumed = true
                                cleanup()
                                if (scopedWebSession && isExplicitHlsUrl(resolved.url)) {
                                    DebugPlaybackTrace.emit(DebugPlaybackTrace.Event.SNIFF_HLS_HANDOFF, traceId, a = 1)
                                }
                                continuation.resume(resolved)
                            }
                        }
                    },
                    onKeyFound = { keyJson ->
                        handler.post {
                            foundKeyJson = keyJson
                            if (!isResumed && foundMpdUrl != null) {
                                isResumed = true
                                mpdTimeoutRunnable?.let { handler.removeCallbacks(it) }
                                cleanup()
                                val drmConfig = com.streambd.iptv.data.models.DrmConfig(
                                    type = "clearkey",
                                    licenseServer = keyJson
                                )
                                continuation.resume(
                                    ResolvedToken(url = foundMpdUrl!!, headers = foundMpdHeaders, drm = drmConfig, webViewScope = foundMpdScope)
                                )
                            }
                        }
                    },
                    currentPageUrlGetter = { currentPageUrl.get() },
                    scopedWebSession = scopedWebSession,
                    traceId = traceId
                )

                webView.addJavascriptInterface(jsInterface, "AndroidBridge")

                webView.settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    databaseEnabled = true
                    allowFileAccess = !scopedWebSession
                    allowContentAccess = !scopedWebSession
                    mediaPlaybackRequiresUserGesture = false
                    loadWithOverviewMode = true
                    useWideViewPort = true
                    mixedContentMode = if (scopedWebSession) WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        else WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    cacheMode = WebSettings.LOAD_DEFAULT
                    userAgentString = bypassUA
                    // A new window is requested but the default WebChromeClient
                    // declines it. false can turn target=_blank into same-view
                    // navigation instead of rejecting the popup.
                    setSupportMultipleWindows(true)
                    javaScriptCanOpenWindowsAutomatically = !scopedWebSession
                    
                    // ⬇️ মেমরি সাশ্রয়ের জন্য ইমেজ লোড বন্ধ ⬇️
                    blockNetworkImage = !scopedWebSession
                    loadsImagesAutomatically = scopedWebSession
                }

                webView.webChromeClient = object : WebChromeClient() {
                    override fun onConsoleMessage(consoleMessage: android.webkit.ConsoleMessage?): Boolean {
                        if (!scopedWebSession) Log.d("WebViewSniffer_Console", "${consoleMessage?.message()} -- From line ${consoleMessage?.lineNumber()} of ${consoleMessage?.sourceId()}")
                        return true
                    }
                }

                fun injectEarlyHooks(view: WebView) {
                    val js = """
                        (function() {
                        if (window.__snifferInstalled) return;
                        window.__snifferInstalled = true;
                        var _b = window.AndroidBridge;
                        var _token = '$secretToken';
                        var _pageUrl = window.location.href;
                        var _scopedWebSession = $scopedWebSession;

                        window.onerror = function(msg, url, line, col, error) {
                            if (_b) _b.log('[JS Error] ' + msg + ' at ' + url + ':' + line);
                            return false;
                        };

                        function buildHeadersJson(extraObj) {
                            var h = {};
                            h['Referer']    = _pageUrl;
                            h['Origin']     = window.location.origin || '';
                            h['User-Agent'] = navigator.userAgent || '';
                            if (!_scopedWebSession) { try { h['Cookie'] = document.cookie || ''; } catch(e) {} }
                            if (extraObj) {
                                for (var k in extraObj) {
                                    if (extraObj.hasOwnProperty(k)) h[k] = extraObj[k];
                                }
                            }
                            return JSON.stringify(h);
                        }

                        function isVideoUrl(url) {
                            if (!url || typeof url !== 'string') return false;
                            var l = url.toLowerCase();
                            if (_scopedWebSession) {
                                try {
                                    var hlsUrl = new URL(url, _pageUrl);
                                    var hlsPath = hlsUrl.pathname || '';
                                    if ((hlsUrl.protocol === 'http:' || hlsUrl.protocol === 'https:') &&
                                        !/\.(php|html|htm|asp|aspx|jsp)$/i.test(hlsPath) &&
                                        /\.m3u8(?=$|[\/;])/i.test(hlsPath)) return true;
                                } catch(e) {}
                            }
                            if (l.indexOf('tokenurl=') !== -1) return false;
                            if (l.indexOf('streamplay') !== -1) return false;
                            if (l.indexOf('streambd') !== -1) return false;
                            var bare = l.split('?')[0].split('#')[0];
                            if (bare.endsWith('.php') || bare.endsWith('.html') ||
                                bare.endsWith('.htm') || bare.endsWith('.asp')) return false;
                            return bare.endsWith('.m3u8') ||
                                   bare.endsWith('.mpd')  ||
                                   bare.endsWith('.mp4')  ||
                                   bare.endsWith('.webm') ||
                                   bare.endsWith('.mkv')  ||
                                   bare.endsWith('.flv');
                        }
                        function report(url, extraHeaders) {
                            try {
                                var full = (url && url.startsWith('http')) ? url : new URL(url, _pageUrl).href;
                                if (isVideoUrl(full) && _b) {
                                    _b.onVideoFoundWithHeaders(_token, full, buildHeadersJson(extraHeaders));
                                }
                            } catch(e) {}
                        }

                        // Scope headers extracted from a request to its own
                        // origin, whether a URL came from a redirect or body.
                        function scopedHeadersForTarget(requestUrl, targetUrl, extraHeaders) {
                            var forwarded = {};
                            try {
                                var from = requestUrl ? new URL(requestUrl, _pageUrl) : null;
                                var to = new URL(targetUrl, _pageUrl);
                                if (from && from.origin === to.origin && extraHeaders) {
                                    for (var k in extraHeaders) {
                                        if (!Object.prototype.hasOwnProperty.call(extraHeaders, k)) continue;
                                        var name = k.toLowerCase();
                                        if (name !== 'referer' && name !== 'origin' && name !== 'cookie' &&
                                            name !== 'cookie2' && name !== 'host' && name !== 'proxy-authorization') {
                                            forwarded[k] = extraHeaders[k];
                                        }
                                    }
                                }
                                // Avoid leaking a page path/query to a new
                                // origin merely because it returned a URL.
                                var page = new URL(_pageUrl);
                                if (page.origin !== 'null' && page.origin !== to.origin) {
                                    forwarded['Referer'] = page.origin + '/';
                                }
                            } catch(e) {}
                            return forwarded;
                        }

                        // A WebViewClient sees only the initial URL of some
                        // redirects. A successful, visible fetch/XHR response
                        // can expose its final URL without an extra request.
                        function reportRedirect(responseUrl, requestUrl, extraHeaders) {
                            if (!_scopedWebSession || !responseUrl || !requestUrl) return;
                            try {
                                var from = new URL(requestUrl, _pageUrl);
                                var to = new URL(responseUrl, _pageUrl);
                                if (from.href === to.href ||
                                    (to.protocol !== 'http:' && to.protocol !== 'https:') ||
                                    /\.(php|html|htm|asp|aspx|jsp)$/i.test(to.pathname || '') ||
                                    !/\.m3u8(?=$|[\/;])/i.test(to.pathname || '')) return;
                                report(to.href, scopedHeadersForTarget(from.href, to.href, extraHeaders));
                            } catch(e) {}
                        }

                        // ⬇️ জাভাস্ক্রিপ্ট লুপ ১ সেকেন্ড থেকে ৩ সেকেন্ড করা হয়েছে (CPU সাশ্রয়ের জন্য) ⬇️
                        setInterval(function() {
                            var ads = document.querySelectorAll('#first-click-ads-layer, .delayed-popup-ads-layer, [id*="ads"], [class*="ads"]');
                            ads.forEach(function(ad) { ad.remove(); });

                            document.querySelectorAll('video').forEach(function(v) {
                                if (v.paused) {
                                    v.muted = true;
                                    var p = v.play();
                                    if (p && p.catch) p.catch(function(){});
                                }
                            });

                            var btnSelectors = [
                                '.vjs-big-play-button', '.jw-display-icon-display', '.plyr__control--overlaid',
                                '.play-btn', '#play-btn', '[aria-label="Play"]', '.play-wrapper',
                                'button.play', '.amp-flush-ui-play-video', '.fp-play', '.vjs-play-control'
                            ];
                            btnSelectors.forEach(function(sel) {
                                document.querySelectorAll(sel).forEach(function(btn) {
                                    try { btn.click(); } catch(e){}
                                });
                            });

                            // Do not click generic Continue/Start controls in a
                            // session that may contain a human challenge.
                            if (!_scopedWebSession) {
                                var elements = document.querySelectorAll('button, div, span, a');
                                for (var i = 0; i < elements.length; i++) {
                                    var el = elements[i];
                                    var txt = (el.innerText || '').toLowerCase().trim();
                                    if (txt === 'continue' || txt === 'start') {
                                        try { el.click(); } catch(e){}
                                    }
                                }
                            }

                            var videos = document.getElementsByTagName('video');
                            if (videos.length > 0) { try { videos[0].play(); } catch(e) {} }

                            if (!_scopedWebSession) try {
                                var clickEvent = document.createEvent('MouseEvents');
                                clickEvent.initMouseEvent('click', true, true, window, 0, 0, 0,
                                    window.innerWidth/2, window.innerHeight/2,
                                    false, false, false, false, 0, null);
                                var elAt = document.elementFromPoint(window.innerWidth/2, window.innerHeight/2);
                                if (elAt) elAt.dispatchEvent(clickEvent);
                            } catch(e) {}
                        }, 3000);

                        document.querySelectorAll('iframe').forEach(function(f) {
                            var origSrc = f.getAttribute('src') || f.getAttribute('data-src');
                            if (!origSrc) return;
                            report(origSrc);
                            if (!_scopedWebSession) {
                                f.setAttribute('src', '');
                                setTimeout(function() { f.setAttribute('src', origSrc); }, 100);
                            }
                        });

                        var _observer = new MutationObserver(function(mutations) {
                            mutations.forEach(function(m) {
                                m.addedNodes.forEach(function(node) {
                                    if (node.tagName === 'IFRAME') {
                                        var src = node.getAttribute('src') || node.getAttribute('data-src');
                                        if (src) report(src);
                                    }
                                    if (node.tagName === 'SCRIPT' && node.textContent) {
                                        scanTextForStream(node.textContent, {});
                                    }
                                });
                            });
                        });
                        _observer.observe(document.body || document.documentElement, { childList: true, subtree: true });

                        if (window.MediaSource) {
                            var _origMSOpen = MediaSource.prototype.addSourceBuffer;
                            MediaSource.prototype.addSourceBuffer = function(mime) {
                                _b && _b.log('MSE detected: ' + mime);
                                return _origMSOpen.apply(this, arguments);
                            };
                        }

                        function scanTextForStream(text, extraHeaders, sourceUrl) {
                            if (!text || typeof text !== 'string') return;
                            var patterns = [
                                /https?:\/\/[^\s"'\\<>]+\.m3u8[^\s"'\\<>]*/gi,
                                /https?:\/\/[^\s"'\\<>]+\.mpd[^\s"'\\<>]*/gi,
                                /https?:\/\/[^\s"'\\<>]+\.mp4[^\s"'\\<>]*/gi
                            ];
                            patterns.forEach(function(pat) {
                                var m;
                                while ((m = pat.exec(text)) !== null) {
                                    if (_b) {
                                        var scopedExtra = _scopedWebSession
                                            ? scopedHeadersForTarget(sourceUrl, m[0], extraHeaders) : extraHeaders;
                                        _b.onVideoFoundWithHeaders(_token, m[0], buildHeadersJson(scopedExtra));
                                    }
                                }
                            });
                        }

                        var _origOpen  = XMLHttpRequest.prototype.open;
                        var _origSend  = XMLHttpRequest.prototype.send;
                        var _origSetRH = XMLHttpRequest.prototype.setRequestHeader;

                        XMLHttpRequest.prototype.open = function(method, url) {
                            this.__url     = url;
                            this.__headers = {};
                            // In scoped sessions wait for send(), when the page
                            // has finished setting XHR request headers.
                            if (!_scopedWebSession) report(url || '');
                            return _origOpen.apply(this, arguments);
                        };

                        XMLHttpRequest.prototype.setRequestHeader = function(name, value) {
                            if (this.__headers) this.__headers[name] = value;
                            return _origSetRH.apply(this, arguments);
                        };

                        XMLHttpRequest.prototype.send = function(body) {
                            var self = this;
                            if (self.__url && isVideoUrl(self.__url)) {
                                report(self.__url, self.__headers);
                            }
                            this.addEventListener('load', function() {
                                try {
                                    if (_scopedWebSession && this.status >= 200 && this.status < 300) {
                                        reportRedirect(this.responseURL, self.__url, self.__headers);
                                    }
                                } catch(e) {}
                                try { scanTextForStream(this.responseText, self.__headers, self.__url); } catch(e){}
                            });
                            return _origSend.apply(this, arguments);
                        };

                        var _origFetch = window.fetch;
                        window.fetch = function(input, init) {
                            var url = typeof input === 'string' ? input
                                  : (input && input.url ? input.url : '');
                            var extraH = {};
                            try {
                                if (_scopedWebSession) {
                                    // Fetch init.headers replaces Request.headers
                                    // rather than merging with the old values.
                                    var supplied = (init && init.headers !== undefined) ? init.headers
                                        : (input && input.headers ? input.headers : null);
                                    if (supplied) {
                                        new Headers(supplied).forEach(function(v, k) { extraH[k] = v; });
                                    }
                                } else {
                                    if (init && init.headers) {
                                        if (init.headers instanceof Headers) {
                                            init.headers.forEach(function(v, k) { extraH[k] = v; });
                                        } else {
                                            for (var k in init.headers) extraH[k] = init.headers[k];
                                        }
                                    }
                                    if (input instanceof Request && input.headers) {
                                        input.headers.forEach(function(v, k) { extraH[k] = v; });
                                    }
                                }
                            } catch(e) {}
                            report(url, extraH);

                            var p = _origFetch.apply(this, arguments);
                            p.then(function(res) {
                                try {
                                    if (_scopedWebSession && res && res.ok) reportRedirect(res.url, url, extraH);
                                } catch(e) {}
                                try {
                                    res.clone().text().then(function(t) {
                                        scanTextForStream(t, extraH, url);
                                    }).catch(function(){});
                                } catch(e){}
                            });
                            return p;
                        };

                        setTimeout(function() {
                            try { scanTextForStream(document.documentElement.innerHTML, {}); } catch(e){}
                        }, 2000);

                        if (!window.hookedEME && window.MediaKeySession) {
                            window.hookedEME = true;
                            const originalUpdate = MediaKeySession.prototype.update;
                            MediaKeySession.prototype.update = function(response) {
                                try {
                                    const text = new TextDecoder().decode(response);
                                    if (text.includes('"kty":"oct"')) {
                                        _b.onClearKey(_token, text);
                                    }
                                } catch(e) {}
                                return originalUpdate.apply(this, arguments);
                            };
                        }

                        _b && _b.log('[Sniffer] Early hooks installed on: ' + _pageUrl);
                        })();
                    """.trimIndent()
                    view.evaluateJavascript(js, null)
                }

                fun injectDeepSniffer(view: WebView) {
                    val js = """
                        (function() {
                        if (window.__deepSnifferInstalled) return;
                        window.__deepSnifferInstalled = true;
                        var _b = window.AndroidBridge;
                        var _token = '$secretToken';
                        var _pageUrl = window.location.href;
                        var _scopedWebSession = $scopedWebSession;

                        function buildHeadersJson(extra) {
                            var h = {};
                            h['Referer']    = _pageUrl;
                            h['Origin']     = window.location.origin || '';
                            h['User-Agent'] = navigator.userAgent || '';
                            if (!_scopedWebSession) { try { h['Cookie'] = document.cookie || ''; } catch(e) {} }
                            if (extra) {
                                for (var k in extra) {
                                    if (extra.hasOwnProperty(k)) h[k] = extra[k];
                                }
                            }
                            return JSON.stringify(h);
                        }

                        function isVideoUrl(url) {
                            if (!url || typeof url !== 'string') return false;
                            var l = url.toLowerCase();
                            if (_scopedWebSession) {
                                try {
                                    var hlsUrl = new URL(url, _pageUrl);
                                    var hlsPath = hlsUrl.pathname || '';
                                    if ((hlsUrl.protocol === 'http:' || hlsUrl.protocol === 'https:') &&
                                        !/\.(php|html|htm|asp|aspx|jsp)$/i.test(hlsPath) &&
                                        /\.m3u8(?=$|[\/;])/i.test(hlsPath)) return true;
                                } catch(e) {}
                            }
                            if (l.indexOf('tokenurl=') !== -1) return false;
                            if (l.indexOf('streamplay') !== -1) return false;
                            if (l.indexOf('streambd') !== -1) return false;
                            var bare = l.split('?')[0].split('#')[0];
                            if (bare.endsWith('.php') || bare.endsWith('.html') ||
                                bare.endsWith('.htm') || bare.endsWith('.asp')) return false;
                            return bare.endsWith('.m3u8') ||
                                   bare.endsWith('.mpd')  ||
                                   bare.endsWith('.mp4')  ||
                                   bare.endsWith('.webm') ||
                                   bare.endsWith('.mkv')  ||
                                   bare.endsWith('.flv');
                        }

                        function report(url, extra) {
                            try {
                                var full = (url && url.startsWith('http')) ? url : new URL(url, _pageUrl).href;
                                if (isVideoUrl(full) && _b) {
                                    _b.onVideoFoundWithHeaders(_token, full, buildHeadersJson(extra));
                                }
                            } catch(e) {}
                        }

                        if (window.Hls && !window.Hls.__hooked) {
                            window.Hls.__hooked = true;
                            var _origLS = window.Hls.prototype.loadSource;
                            window.Hls.prototype.loadSource = function(src) {
                                var extra = {};
                                try {
                                    if (this.config && this.config.xhrSetup) extra['__hlsXhrSetup'] = 'true';
                                } catch(e) {}
                                report(src || '', extra);
                                return _origLS.apply(this, arguments);
                            };
                            _b && _b.log('[Sniffer] HLS.js hooked');
                        }

                        if (window.shaka && window.shaka.Player && !window.shaka.__hooked) {
                            window.shaka.__hooked = true;
                            var _origLoad = window.shaka.Player.prototype.load;
                            window.shaka.Player.prototype.load = function(manifestUri) {
                                report(manifestUri || '');
                                _b && _b.log('[Sniffer] Shaka load: ' + manifestUri);
                                return _origLoad.apply(this, arguments);
                            };
                        }

                        if (window.videojs && !window.videojs.__hooked) {
                            window.videojs.__hooked = true;
                            var _origVjsSrc = window.videojs.prototype && window.videojs.prototype.src;
                            if (_origVjsSrc) {
                                window.videojs.prototype.src = function(src) {
                                    if (src) {
                                        var url = typeof src === 'string' ? src : (src.src || '');
                                        if (url) report(url);
                                    }
                                    return _origVjsSrc.apply(this, arguments);
                                };
                            }
                        }

                        if (window.jwplayer && !window.jwplayer.__hooked) {
                            window.jwplayer.__hooked = true;
                            var _origJwSetup = window.jwplayer.prototype && window.jwplayer.prototype.setup;
                            if (_origJwSetup) {
                                window.jwplayer.prototype.setup = function(config) {
                                    try {
                                        if (config && config.file) report(config.file);
                                        if (config && config.sources) {
                                            config.sources.forEach(function(s) { if (s.file) report(s.file); });
                                        }
                                    } catch(e) {}
                                    return _origJwSetup.apply(this, arguments);
                                };
                            }
                        }

                        if (!window.__mediaSrcHooked) {
                            window.__mediaSrcHooked = true;
                            var _nativeSrcDesc = Object.getOwnPropertyDescriptor(HTMLMediaElement.prototype, 'src');
                            if (_nativeSrcDesc && _nativeSrcDesc.set) {
                                Object.defineProperty(HTMLMediaElement.prototype, 'src', {
                                    set: function(val) {
                                        if (val && isVideoUrl(val)) {
                                            if (_scopedWebSession) report(val, {});
                                            else _b && _b.onVideoFoundWithHeaders(_token, val, buildHeadersJson({}));
                                        }
                                        _nativeSrcDesc.set.call(this, val);
                                    },
                                    get: _nativeSrcDesc.get,
                                    configurable: true
                                });
                            }
                        }

                        document.querySelectorAll('script').forEach(function(s) {
                            var text = s.textContent;
                            if (!text || typeof text !== 'string') return;
                            var patterns = [
                                /https?:\/\/[^\s"'\\<>]+\.m3u8[^\s"'\\<>]*/gi,
                                /https?:\/\/[^\s"'\\<>]+\.mpd[^\s"'\\<>]*/gi,
                                /https?:\/\/[^\s"'\\<>]+\.mp4[^\s"'\\<>]*/gi
                            ];
                            patterns.forEach(function(pat) {
                                var m;
                                while ((m = pat.exec(text)) !== null) {
                                    if (_b) _b.onVideoFoundWithHeaders(_token, m[0], buildHeadersJson({}));
                                }
                            });
                        });

                        // ⬇️ DOM Polling ৫০০ms থেকে ১৫০০ms করা হয়েছে (CPU সাশ্রয়ের জন্য) ⬇️
                        var pollCount = 0;
                        var pollInterval = setInterval(function() {
                            document.querySelectorAll('video').forEach(function(v) {
                                if (v.src && v.src.startsWith('http'))             report(v.src);
                                if (v.currentSrc && v.currentSrc.startsWith('http')) report(v.currentSrc);
                            });
                            document.querySelectorAll('source').forEach(function(s) {
                                if (s.src && s.src.startsWith('http')) report(s.src);
                            });
                            if (++pollCount > 40) clearInterval(pollInterval); // ৪০ * ১.৫ সেকেন্ড = ৬০ সেকেন্ড টাইমআউট
                        }, 1500);

                        _b && _b.log('[Sniffer] Deep sniffer injected on: ' + _pageUrl);
                        })();
                    """.trimIndent()
                    view.evaluateJavascript(js, null)
                }

                webView.webViewClient = object : WebViewClient() {
                    override fun onReceivedSslError(
                        view: WebView?,
                        handler: android.webkit.SslErrorHandler?,
                        error: android.net.http.SslError?
                    ) {
                        val requestUrl = error?.url ?: ""
                        if (scopedWebSession) {
                            DebugPlaybackTrace.emit(
                                DebugPlaybackTrace.Event.SNIFF_SSL_ERROR, traceId, a = error?.primaryError ?: -1
                            )
                            handler?.cancel()
                        } else if (!requestUrl.contains("github.io", ignoreCase = true) &&
                            !requestUrl.contains("tmdb.org", ignoreCase = true)
                        ) {
                            handler?.proceed()
                        } else {
                            handler?.cancel()
                        }
                    }

                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: android.webkit.WebResourceError?
                    ) {
                        super.onReceivedError(view, request, error)
                        if (scopedWebSession && request?.isForMainFrame == true) {
                            DebugPlaybackTrace.emit(
                                DebugPlaybackTrace.Event.SNIFF_MAIN_LOAD_ERROR, traceId, a = error?.errorCode ?: 0
                            )
                        }
                        if (!scopedWebSession) Log.e("WebViewSniffer_Debug", "Page Load Error: ${error?.description} for URL: ${request?.url}")
                    }

                    override fun onReceivedHttpError(
                        view: WebView?, request: WebResourceRequest?, response: WebResourceResponse?
                    ) {
                        super.onReceivedHttpError(view, request, response)
                        if (scopedWebSession && request?.isForMainFrame == true) {
                            DebugPlaybackTrace.emit(
                                DebugPlaybackTrace.Event.SNIFF_MAIN_HTTP_ERROR, traceId, a = response?.statusCode ?: 0
                            )
                        }
                    }

                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                        if (isCleanedUp) return
                        super.onPageStarted(view, url, favicon)
                        DebugPlaybackTrace.emit(DebugPlaybackTrace.Event.SNIFF_PAGE_STARTED, traceId)
                        if (!url.isNullOrBlank()) currentPageUrl.set(url)
                        view?.let {
                            injectAudioFallback(it)
                            injectEarlyHooks(it)
                        }
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        if (isCleanedUp) return
                        super.onPageFinished(view, url)
                        DebugPlaybackTrace.emit(DebugPlaybackTrace.Event.SNIFF_PAGE_FINISHED, traceId)
                        // A late finish callback from the previous navigation
                        // must not overwrite the top-level origin of a newer
                        // onPageStarted callback in the scoped flow.
                        if (!scopedWebSession && !url.isNullOrBlank()) currentPageUrl.set(url)
                        if (!scopedWebSession) {
                            Log.d("WebViewSniffer_Debug", "Page Finished Loading: $url")
                            CookieManager.getInstance().flush()
                        }

                        view?.let { wv ->
                            injectAudioFallback(wv)
                            injectDeepSniffer(wv)
                            handler.postDelayed({ injectDeepSniffer(wv) }, 1500)
                            handler.postDelayed({ injectDeepSniffer(wv) }, 3500)
                            handler.postDelayed({ injectDeepSniffer(wv) }, 6000)
                            handler.postDelayed({ injectDeepSniffer(wv) }, 9000)
                            handler.postDelayed({ injectDeepSniffer(wv) }, 12000)
                        }
                    }

                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val reqUrl = request?.url?.toString() ?: return true
                        if (scopedWebSession && WebAdPolicy.shouldBlock(request.url, requestedPageHost)) return true
                        if (scopedWebSession) {
                            val lower = reqUrl.lowercase()
                            if (lower == "about:blank" || lower == "about:srcdoc") return false
                            if (WebOrigin.from(reqUrl) == null) return true
                        } else if (!reqUrl.startsWith("http://") && !reqUrl.startsWith("https://")) {
                            return true
                        }

                        if (isVideoUrl(reqUrl, scopedWebSession) && !isAdUrl(reqUrl)) return false

                        if (request.isForMainFrame) {
                            if (scopedWebSession) return isAdUrl(reqUrl)
                            val curHost = Uri.parse(currentPageUrl.get()).host ?: ""
                            val newHost = Uri.parse(reqUrl).host ?: ""

                            if (!isSameDomain(curHost, newHost)) {
                                if (isAdUrl(reqUrl)) return true
                                val isKnownStream = knownStreamDomains.any {
                                    newHost.contains(it, ignoreCase = true)
                                }
                                if (isKnownStream) return false
                                return true
                            }
                        }
                        return false
                    }

                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): WebResourceResponse? {
                        val reqUrl = request?.url?.toString()
                            ?: return super.shouldInterceptRequest(view, request)
                        val reqHeaders = request.requestHeaders ?: emptyMap()

                        val acceptHeader = reqHeaders.entries
                            .firstOrNull { it.key.equals("Accept", ignoreCase = true) }
                            ?.value?.lowercase() ?: ""
                        val explicitHls = scopedWebSession && isExplicitHlsUrl(reqUrl)
                        val acceptsHtml = acceptHeader.contains("text/html")

                        if (tracedHlsShapes != null &&
                            (explicitHls || reqUrl.contains(".m3u8", ignoreCase = true))
                        ) {
                            // Bit flags: 1=explicit HLS path, 2=HTML Accept,
                            // 4=main frame, 8=media predicate, 16=ad-video filter,
                            // 32=ad/adult host or path filter. Bits only, no URL.
                            val flags = (if (explicitHls) 1 else 0) or
                                (if (acceptsHtml) 2 else 0) or
                                (if (request.isForMainFrame) 4 else 0) or
                                (if (isVideoUrl(reqUrl, scopedWebSession)) 8 else 0) or
                                (if (isAdVideoUrl(reqUrl, scopedWebSession)) 16 else 0) or
                                (if (isAdUrl(reqUrl)) 32 else 0)
                            if (tracedHlsShapes.add(flags)) {
                                DebugPlaybackTrace.emit(DebugPlaybackTrace.Event.SNIFF_HLS_REQUEST, traceId, a = flags)
                            }
                        }

                        // HTML iframe requests also need the narrow, exact-host
                        // ad check before the HTML-Accept early return. Do not
                        // replace the existing media classifier or block every
                        // third-party iframe.
                        if (scopedWebSession && WebAdPolicy.shouldBlock(request.url, requestedPageHost)) {
                            return WebAdPolicy.blockedResponse()
                        }

                        // Accept describes what the browser can receive, not the
                        // response MIME type. For scoped subresources allow an
                        // explicit HLS path even when HTML is also accepted.
                        if (acceptsHtml && !(explicitHls && !request.isForMainFrame)) {
                            return super.shouldInterceptRequest(view, request)
                        }

                        val lowerUrl = reqUrl.lowercase()

                        if (isVideoUrl(reqUrl, scopedWebSession)) {
                            if (traceId != 0 && tracedNetworkCandidate.compareAndSet(false, true)) {
                                DebugPlaybackTrace.emit(
                                    DebugPlaybackTrace.Event.SNIFF_REQUEST_CANDIDATE, traceId,
                                    a = if (explicitHls) 1 else 0
                                )
                            }
                            if (!explicitHls && (url.contains("crichd") || url.contains("daddylive")) &&
                                (lowerUrl.contains(".mp4") || lowerUrl.contains(".webm"))
                            ) {
                                // passthrough
                            } else {
                                if (isAdVideoUrl(reqUrl, scopedWebSession) || (explicitHls && isAdUrl(reqUrl))) return blockedResponse()

                                val referer = reqHeaders["Referer"] ?: reqHeaders["referer"]
                                    ?: currentPageUrl.get().ifEmpty { url }
                                val origin = reqHeaders["Origin"] ?: reqHeaders["origin"]
                                    ?: extractOrigin(referer)
                                val ua = if (scopedWebSession) bypassUA else reqHeaders["User-Agent"] ?: bypassUA
                                val webScope = if (scopedWebSession) {
                                    WebSessionScope.from(currentPageUrl.get(), reqUrl) ?: run {
                                        if (explicitHls && tracedHlsScopeRejection?.compareAndSet(false, true) == true) {
                                            DebugPlaybackTrace.emit(DebugPlaybackTrace.Event.SNIFF_HLS_SCOPE_REJECTED, traceId, a = 0)
                                        }
                                        return null
                                    }
                                } else null
                                val finalCookie = if (scopedWebSession) "" else {
                                    val cm = CookieManager.getInstance()
                                    cm.flush()
                                    val rootDomain = getRootDomain(Uri.parse(referer).host)
                                    mergeCookies(
                                        reqHeaders["Cookie"], reqHeaders["cookie"],
                                        cm.getCookie(reqUrl), cm.getCookie(referer),
                                        cm.getCookie("https://$rootDomain"),
                                        cm.getCookie(currentPageUrl.get()), cm.getCookie(url)
                                    )
                                }

                                val outHeaders = reqHeaders.filterKeys { k ->
                                    k.lowercase() !in listOf("referer", "origin", "cookie", "user-agent", "host")
                                }.toMutableMap()

                                outHeaders["Referer"] = referer
                                outHeaders["Origin"] = origin
                                outHeaders["User-Agent"] = ua
                                if (finalCookie.isNotEmpty()) outHeaders["Cookie"] = finalCookie

                                handler.post {
                                    if (isResumed) return@post

                                    if (!explicitHls && lowerUrl.contains(".mpd")) {
                                        if (foundKeyJson != null) {
                                            isResumed = true
                                            cleanup()
                                            val drmConfig = com.streambd.iptv.data.models.DrmConfig(
                                                type = "clearkey",
                                                licenseServer = foundKeyJson!!
                                            )
                                            continuation.resume(
                                                ResolvedToken(url = reqUrl, headers = outHeaders, drm = drmConfig, webViewScope = webScope)
                                            )
                                        } else {
                                            foundMpdUrl = reqUrl
                                            foundMpdHeaders = outHeaders
                                            foundMpdScope = webScope
                                            if (mpdTimeoutRunnable == null) {
                                                mpdTimeoutRunnable = Runnable {
                                                    if (!isResumed) {
                                                        isResumed = true
                                                        cleanup()
                                                        continuation.resume(
                                                            ResolvedToken(url = reqUrl, headers = outHeaders, webViewScope = webScope)
                                                        )
                                                    }
                                                }
                                                handler.postDelayed(mpdTimeoutRunnable!!, 3000)
                                            }
                                        }
                                    } else {
                                        isResumed = true
                                        cleanup()
                                        if (explicitHls) {
                                            DebugPlaybackTrace.emit(DebugPlaybackTrace.Event.SNIFF_HLS_HANDOFF, traceId, a = 0)
                                        }
                                        continuation.resume(ResolvedToken(
                                            url = reqUrl, headers = outHeaders,
                                            mimeType = if (explicitHls) HLS_MIME_TYPE else null,
                                            webViewScope = webScope
                                        ))
                                    }
                                }
                                return null
                            }
                        }

                        if (isAdUrl(reqUrl)) {
                            return blockedResponse()
                        }

                        return super.shouldInterceptRequest(view, request)
                    }
                }

                val additionalHeaders = if (scopedWebSession) {
                    WebVerificationSupport.pageHeaders(headers).toMutableMap()
                } else {
                    (headers?.toMutableMap() ?: mutableMapOf()).also {
                        if (userAgent != null) it["User-Agent"] = userAgent
                    }
                }

                if (!scopedWebSession) try {
                    com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance()
                        .log("WebViewSniffer: Loading URL: $url")
                } catch (e: Exception) {}

                webView.loadUrl(url, additionalHeaders)
                } catch (e: Exception) {
                    cleanup()
                    if (continuation.isActive) continuation.resumeWithException(e)
                }
            }
        } ?: run {
            DebugPlaybackTrace.emit(DebugPlaybackTrace.Event.SNIFF_TIMEOUT, traceId)
            if (!scopedWebSession) try {
                com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance()
                    .recordException(Exception("WebViewSniffer Timeout after 60s for URL: $url"))
            } catch (e: Exception) {}
            null
        }
    }
}
