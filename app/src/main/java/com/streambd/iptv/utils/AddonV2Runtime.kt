package com.streambd.iptv.utils

import android.content.Context
import android.util.Log
import okhttp3.Cookie
import okhttp3.HttpUrl
import java.util.concurrent.ConcurrentHashMap

/**
 * Addon SDK v2 runtime support.
 *
 * Shared pieces used by BOTH QuickJS runtimes (VOD addon manager and
 * live playlist parser):
 *  - [sdkCode]:      the `addon_sdk_v2.js` asset (sb.* API + URL polyfills)
 *  - [cryptoJsCode]: the bundled CryptoJS library (now also for live addons)
 *  - [storage]:      persistent per-addon key/value storage
 *  - [parseSingleCookie]: helper for the sb.setCookies() native
 *
 * Everything here is additive: old addons keep working exactly as before.
 */
object AddonV2Runtime {
    private const val TAG = "AddonV2Runtime"

    private val codeCache = ConcurrentHashMap<String, String>()

    /** The v2 SDK (sb.* namespace). Cached after first read. */
    fun sdkCode(context: Context): String = loadAsset(context, "addon_sdk_v2.js")

    /** CryptoJS library source. Cached after first read. */
    fun cryptoJsCode(context: Context): String = loadAsset(context, "crypto-js.min.js")

    private fun loadAsset(context: Context, assetName: String): String =
        codeCache.getOrPut(assetName) {
            try {
                context.assets.open(assetName).bufferedReader().use { it.readText() }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load asset $assetName: ${e.message}")
                ""
            }
        }

    /** Persistent storage namespaced per addon. */
    fun storage(context: Context, namespace: String): AddonStorage = AddonStorage(context, namespace)

    /**
     * Parses a simple cookie string like "sessionId=abc123" (extra "; attr"
     * parts are ignored) into an okhttp3.Cookie bound to [url]'s host.
     * Used by the __sbSetCookies native (sb.setCookies).
     */
    fun parseSingleCookie(cookieStr: String, url: HttpUrl): Cookie? {
        return try {
            val pair = cookieStr.substringBefore(';').trim()
            if (pair.isEmpty() || !pair.contains('=')) return null
            val name = pair.substringBefore('=').trim()
            val value = pair.substringAfter('=').trim()
            if (name.isEmpty()) return null
            // Manual Builder construction for okhttp 4.x (the version media3
            // resolves here) — 4.x has no public single-arg Cookie.parse(String)
            // and Builder.secure() is flag-only (no boolean argument).
            val builder = Cookie.Builder()
                .name(name)
                .value(value)
                .domain(url.host)
                .path("/")
                .expiresAt(System.currentTimeMillis() + 30L * 24 * 3600 * 1000)
            if (url.scheme.equals("https", ignoreCase = true)) builder.secure()
            builder.build()
        } catch (e: Exception) {
            null
        }
    }
}

/**
 * Persistent key/value storage for one addon (SharedPreferences-backed).
 * Survives app restarts — addons can store session tokens, login cookies,
 * cached API keys, etc. Data is isolated per namespace (per addon id).
 */
class AddonStorage(context: Context, namespace: String) {
    private val prefs = context.getSharedPreferences(prefsName(namespace), Context.MODE_PRIVATE)

    fun get(key: String): String? {
        if (key.isEmpty()) return null
        return try { prefs.getString(key, null) } catch (e: Exception) { null }
    }

    fun set(key: String, value: String) {
        if (key.isEmpty()) return
        try { prefs.edit().putString(key, value).apply() } catch (e: Exception) { Log.e("AddonStorage", "set failed", e) }
    }

    fun remove(key: String) {
        if (key.isEmpty()) return
        try { prefs.edit().remove(key).apply() } catch (e: Exception) { }
    }

    fun keys(): List<String> {
        return try { prefs.all.keys.toList() } catch (e: Exception) { emptyList() }
    }

    companion object {
        fun prefsName(ns: String): String {
            val clean = ns.filter { it.isLetterOrDigit() || it == '_' || it == '-' || it == '.' }.take(48)
            val hash = Integer.toHexString(ns.hashCode())
            return "addon_storage_" + (if (clean.isEmpty()) "ns" else clean) + "_" + hash
        }
    }
}