package com.streambd.iptv.utils

import okhttp3.Cookie
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

/** A browser origin, without a path, query, credentials, or fragment. */
data class WebOrigin private constructor(val scheme: String, val host: String, val port: Int) {
    companion object {
        fun from(url: String): WebOrigin? {
            val parsed = url.toHttpUrlOrNull() ?: return null
            if (parsed.username.isNotEmpty() || parsed.password.isNotEmpty()) return null
            return from(parsed)
        }

        internal fun from(url: HttpUrl): WebOrigin = WebOrigin(url.scheme, url.host, url.port)
    }
}

/**
 * The top-level site in which the WebView discovered the media and the media's
 * own origin. This is intentionally *not* a domain suffix or eTLD+1 match.
 * CookieManager.getCookie(url) only exposes the partition for url as a top
 * level site, so we bridge WebView cookies only to that exact first-party
 * origin. Cross-site iframe partitions cannot safely be reconstructed here.
 */
data class WebSessionScope(val topLevelOrigin: WebOrigin, val mediaOrigin: WebOrigin) {
    companion object {
        fun from(topLevelUrl: String, mediaUrl: String): WebSessionScope? {
            val top = WebOrigin.from(topLevelUrl) ?: return null
            val media = WebOrigin.from(mediaUrl) ?: return null
            if (top.scheme == "https" && media.scheme != "https") return null
            return WebSessionScope(top, media)
        }
    }

    internal fun isFirstParty(url: HttpUrl): Boolean =
        url.username.isEmpty() && url.password.isEmpty() && WebOrigin.from(url) == topLevelOrigin
    internal fun isMediaOrigin(url: HttpUrl): Boolean =
        url.username.isEmpty() && url.password.isEmpty() && WebOrigin.from(url) == mediaOrigin
    internal fun allowsTransport(url: HttpUrl): Boolean =
        url.username.isEmpty() && url.password.isEmpty() &&
            (url.scheme == "https" || (topLevelOrigin.scheme == "http" && mediaOrigin.scheme == "http"))
}

/**
 * A small, per-scope response-cookie store for native first-party media requests.
 * OkHttp's Cookie.matches applies domain, path and secure rules; expiry is
 * checked separately. The exact-origin restriction keeps cookies in the same top
 * level context. It is not shared with the app's global unsafe CookieJar.
 */
internal class WebSessionCookieStore(private val scope: WebSessionScope) {
    // Expired/deleted entries are retained as bounded tombstones for the
    // lifetime of this one native playback session. Otherwise an older value
    // still in CookieManager could be resurrected after a native deletion.
    private val cookies = mutableListOf<Cookie>()

    internal data class Snapshot(val active: List<Cookie>, val shadowNames: Set<String>)

    @Synchronized
    fun save(url: HttpUrl, received: List<Cookie>) {
        if (!scope.isFirstParty(url)) return
        received.take(100).forEach { cookie ->
            cookies.removeAll {
                it.name == cookie.name && it.domain == cookie.domain && it.path == cookie.path
            }
            cookies.add(cookie)
        }
        while (cookies.size > 100) cookies.removeAt(0)
    }

    @Synchronized
    fun snapshot(url: HttpUrl): Snapshot {
        if (!scope.isFirstParty(url)) return Snapshot(emptyList(), emptySet())
        val now = System.currentTimeMillis()
        val matching = cookies.filter { it.matches(url) }.sortedByDescending { it.path.length }
        return Snapshot(
            active = matching.filter { it.expiresAt > now },
            shadowNames = matching.map { it.name }.toSet()
        )
    }

    fun forRequest(url: HttpUrl): List<Cookie> = snapshot(url).active
}

/**
 * A network interceptor, so its policy is applied again on every redirect.
 * Never puts a Cookie into Media3's global request properties. The WebView
 * lookup is performed for the actual request URL, and only in the same
 * first-party origin as the WebView's top-level page. It cannot reconstruct an
 * iframe's partitioned cookies; that case deliberately fails closed.
 */
internal class WebSessionMediaInterceptor(
    private val scope: WebSessionScope,
    sourceHeaders: Map<String, String>,
    private val webViewCookies: (String) -> String?
) : Interceptor {
    private val store = WebSessionCookieStore(scope)
    private val headers = sourceHeaders.filterKeys { key ->
        key.lowercase() !in NEVER_COPY_HEADERS
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (!scope.allowsTransport(request.url)) {
            throw IOException("Insecure or credential-bearing media URL")
        }
        val isMediaOrigin = scope.isMediaOrigin(request.url)
        val firstParty = scope.isFirstParty(request.url)
        val builder = request.newBuilder()

        // Discard request properties/cookies inherited from any caller. Only
        // the scoped store and CookieManager may supply Cookie below.
        builder.removeHeader("Cookie")
        builder.removeHeader("Cookie2")
        builder.removeHeader("Proxy-Authorization")
        if (!isMediaOrigin) {
            // A redirected request or a cross-origin HLS segment must not
            // inherit auth or arbitrary custom headers from the first host.
            request.headers.names().forEach { name ->
                if (name.lowercase() !in CROSS_ORIGIN_REQUEST_HEADERS) builder.removeHeader(name)
            }
        }
        headers.forEach { (key, value) ->
            val normalized = key.lowercase()
            val scopedValue = when {
                isMediaOrigin || normalized in CROSS_ORIGIN_HEADERS -> value
                normalized == "referer" -> referenceOrigin(value, request.url, trailingSlash = true)
                normalized == "origin" -> referenceOrigin(value, request.url, trailingSlash = false)
                else -> null
            }
            if (scopedValue != null) {
                // Reject malformed headers without terminating the media request.
                try { builder.header(key, scopedValue) } catch (_: IllegalArgumentException) { }
            }
        }

        if (firstParty) {
            val nativeCookies = store.snapshot(request.url)
            val nativeHeader = nativeCookies.active.joinToString("; ") { "${it.name}=${it.value}" }
            val browserHeader = try {
                webViewCookies(request.url.toString()).orEmpty()
            } catch (_: Exception) { "" }
            // A response cookie or tombstone shadows an older browser value
            // of the same name on matching paths. CookieManager does not expose
            // paths here, so conservatively drop same-name browser duplicates.
            val filteredBrowserHeader = browserHeader.split(';').map { it.trim() }
                .filter { it.isNotEmpty() && it.substringBefore('=').trim() !in nativeCookies.shadowNames }
                .joinToString("; ")
            val cookie = listOf(nativeHeader, filteredBrowserHeader)
                .filter { it.isNotEmpty() }.joinToString("; ")
            if (cookie.isNotEmpty()) {
                try { builder.header("Cookie", cookie) } catch (_: IllegalArgumentException) { }
            }
        }

        val response = chain.proceed(builder.build())
        if (firstParty) store.save(request.url, Cookie.parseAll(request.url, response.headers))
        return response
    }

    private companion object {
        // Range and conditional headers are per Media3 request, not per source.
        val NEVER_COPY_HEADERS = setOf(
            "cookie", "cookie2", "host", "content-length", "connection",
            "proxy-authorization", "transfer-encoding", "accept-encoding",
            "range", "if-range", "if-none-match", "if-modified-since"
        )
        val CROSS_ORIGIN_HEADERS = setOf("user-agent", "accept-language")
        val CROSS_ORIGIN_REQUEST_HEADERS = setOf(
            "host", "connection", "accept", "accept-encoding", "accept-language", "user-agent",
            "range", "if-range", "if-none-match", "if-modified-since", "if-match",
            "if-unmodified-since", "content-type", "content-length", "transfer-encoding",
            "cache-control", "pragma"
        )

        // Do not send a page path, signed query, fragment, or credentials in a
        // Referer/Origin to a different media origin. Do not downgrade HTTPS.
        fun referenceOrigin(value: String, destination: HttpUrl, trailingSlash: Boolean): String? {
            if (!trailingSlash && value == "null") return value
            val parsed = value.toHttpUrlOrNull() ?: return null
            if (parsed.username.isNotEmpty() || parsed.password.isNotEmpty()) return null
            if (parsed.scheme == "https" && destination.scheme != "https") return null
            val origin = parsed.newBuilder().encodedPath("/").query(null).fragment(null).build().toString()
            return if (trailingSlash) origin else origin.removeSuffix("/")
        }
    }
}
