package com.streambd.iptv.utils

import android.net.Uri
import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream
import java.util.Locale

/**
 * A deliberately small, fixed list of known ad-serving domains for the
 * WebView flows. It does not inspect page content, paths or signed queries,
 * and does not follow redirects itself. It is not a general content/ad blocker.
 *
 * The originally requested page host is exempt so we do not block a site the
 * user explicitly chose. Exact host or dot-boundary suffix matching avoids
 * treating e.g. notpopads.net or popads.net.example as popads.net.
 */
internal object WebAdPolicy {
    private val adDomains = listOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com",
        "popads.net", "popcash.net", "exoclick.com", "exdynsrv.com",
        "realsrv.com", "exosrv.com", "adsterra.com", "clickadu.com",
        "trafficjunky.com", "trafficjunky.net", "juicyads.com"
    )

    private fun normalizeHost(host: String?): String =
        host.orEmpty().trimEnd('.').lowercase(Locale.ROOT)

    fun shouldBlock(uri: Uri, requestedPageHost: String?): Boolean {
        val scheme = uri.scheme.orEmpty()
        if (!scheme.equals("https", ignoreCase = true) && !scheme.equals("http", ignoreCase = true)) {
            return false
        }
        val host = normalizeHost(uri.host)
        if (host.isEmpty() || host == normalizeHost(requestedPageHost)) return false
        return adDomains.any { domain -> host == domain || host.endsWith(".$domain") }
    }

    /** A local empty response: never fetch or log the blocked URL. */
    fun blockedResponse(): WebResourceResponse =
        WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(ByteArray(0))).apply {
            setStatusCodeAndReasonPhrase(403, "Forbidden")
            responseHeaders = mutableMapOf("Cache-Control" to "no-store")
        }
}
