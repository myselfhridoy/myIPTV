package com.streambd.iptv.utils

import com.streambd.iptv.data.models.Channel
import com.streambd.iptv.data.models.StreamSource
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Input for an interactive, in-app verification page. Never log this object. */
data class WebVerificationTarget(
    val url: String,
    val userAgent: String?,
    val pageHeaders: Map<String, String>
)

object WebVerificationSupport {
    fun isWebViewToken(token: String?): Boolean = when (token?.trim()?.lowercase()) {
        "streambd", "streamplay" -> true
        else -> false
    }

    /** Only supplied Referer/Origin navigation headers are passed to loadUrl. */
    fun pageHeaders(headers: Map<String, String>?): Map<String, String> {
        val result = linkedMapOf<String, String>()
        headers?.forEach { (key, value) ->
            val normalized = key.lowercase()
            if ((normalized == "referer" || normalized == "origin") &&
                value.none { it == '\r' || it == '\n' }
            ) {
                result[if (normalized == "referer") "Referer" else "Origin"] = value
            }
        }
        return result
    }

    /**
     * Media3's default DRM callback may follow redirects independently of the
     * media interceptor. Give it only origin-level navigation context, never
     * cookies, authorization, custom headers, or signed page paths/queries.
     */
    fun licensePageHeaders(headers: Map<String, String>?): Map<String, String> {
        val out = linkedMapOf<String, String>()
        pageHeaders(headers).forEach { (key, value) ->
            if (key == "Origin" && value == "null") {
                out[key] = value
            } else {
                val parsed = value.toHttpUrlOrNull()
                if (parsed != null && parsed.username.isEmpty() && parsed.password.isEmpty()) {
                    val origin = parsed.newBuilder().encodedPath("/").query(null).fragment(null).build().toString()
                    out[key] = if (key == "Origin") origin.removeSuffix("/") else origin
                }
            }
        }
        return out
    }

    fun explicitUserAgent(headers: Map<String, String>?): String? =
        headers?.entries?.lastOrNull { it.key.equals("User-Agent", ignoreCase = true) }
            ?.value?.takeIf { it.isNotBlank() && it.none { c -> c == '\r' || c == '\n' } }

    fun forLive(channel: Channel, sourceUrl: String): WebVerificationTarget? {
        val parsed = M3UParser.parseUrlHeaders(sourceUrl)
        val token = parsed.custom["tokenurl"] ?: channel.tokenUrl
        if (!isWebViewToken(token)) return null

        // Match the order in MediaResolver: per-source headers win over channel
        // headers, and header names are case insensitive.
        val all = linkedMapOf<String, Pair<String, String>>()
        fun put(key: String, value: String) { all[key.lowercase()] = key to value }
        channel.userAgent?.let { put("User-Agent", it) }
        channel.cookie?.let { put("Cookie", it) }
        channel.httpReferer?.let { put("Referer", it) }
        channel.origin?.let { put("Origin", it) }
        channel.httpHeaders?.forEach { (k, v) -> put(k, v) }
        parsed.headers.forEach { (k, v) -> put(k, v) }
        val headers = all.values.associate { it.first to it.second }
        return target(parsed.cleanUrl, headers)
    }

    fun forVod(stream: StreamSource): WebVerificationTarget? {
        val parsed = M3UParser.parseUrlHeaders(stream.url)
        val token = parsed.custom["tokenurl"] ?: stream.tokenUrl
        if (!isWebViewToken(token)) return null
        val all = linkedMapOf<String, Pair<String, String>>()
        stream.headers?.forEach { (k, v) -> all[k.lowercase()] = k to v }
        parsed.headers.forEach { (k, v) -> all[k.lowercase()] = k to v }
        return target(parsed.cleanUrl, all.values.associate { it.first to it.second })
    }

    private fun target(url: String, headers: Map<String, String>?): WebVerificationTarget? {
        // HTTP(S) only; do not open file:, intent:, credential-bearing URLs,
        // or arbitrary external apps from the in-app verification dialog.
        if (WebOrigin.from(url) == null) return null
        return WebVerificationTarget(url, explicitUserAgent(headers), pageHeaders(headers))
    }
}
