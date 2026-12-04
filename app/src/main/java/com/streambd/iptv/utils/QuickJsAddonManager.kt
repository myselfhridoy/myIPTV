package com.streambd.iptv.utils

import android.content.Context
import android.util.Base64
import android.util.Log
import com.dokar.quickjs.quickJs
import com.dokar.quickjs.binding.asyncFunction
import com.dokar.quickjs.binding.function
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.streambd.iptv.data.models.Addon
import com.streambd.iptv.data.models.DrmConfig
import com.streambd.iptv.data.models.StreamSource
import com.streambd.iptv.data.models.Subtitle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.InetAddress
import java.net.UnknownHostException
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.TimeUnit

object QuickJsAddonManager {
    // 4 concurrent QuickJS runtimes: addons are I/O-bound (their stream lookups
    // are network calls), so more parallelism = faster source resolution.
    private val jsExecutionSemaphore = Semaphore(4)
    private val DEFAULT_REGISTRY_URL get() = com.streambd.iptv.utils.RemoteConfigManager.getAddonRegistryUrl()
    private const val ADDONS_PREF_NAME = "prysm_addons_prefs"
    private const val ADDONS_KEY = "addons_list"

    // Overall JS execution budget (180s). Kept at 180s because some addons
    // (e.g. NetMirror) run a server-side ad-verification step that alone can
    // take 30-60s on a fresh session. A shorter budget caused the first
    // attempt to time out mid-verification.
    // A healthy addon resolves in <10s; 45s cuts off hung addons instead of
    // holding a semaphore permit (and the user's waiting spinner) for 3 minutes.
    private const val JS_EXECUTION_TIMEOUT_MS = 45_000L

    private var cachedAddons: List<Addon>? = null
    private val addonScriptsCache = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val cookieCache = mutableListOf<okhttp3.Cookie>()

    // v2: used to push incremental emit() results to the Main thread
    private val mainScope = MainScope()

    private val safeDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val addresses = Dns.SYSTEM.lookup(hostname)
            for (addr in addresses) {
                if (addr.isLoopbackAddress || addr.isSiteLocalAddress || addr.isAnyLocalAddress || addr.isLinkLocalAddress) {
                    throw UnknownHostException("SSRF Blocked: Local network access not allowed for $hostname")
                }
                val hostAddress = addr.hostAddress ?: ""
                val isIPv4Mapped = hostAddress.startsWith("::ffff:") ||
                    hostAddress.startsWith("0:0:0:0:0:ffff:", ignoreCase = true)
                val effectiveAddrStr = if (isIPv4Mapped) {
                    hostAddress.substringAfterLast(":")
                } else {
                    hostAddress
                }
                if (effectiveAddrStr.startsWith("127.") ||
                    effectiveAddrStr.startsWith("10.") ||
                    effectiveAddrStr.startsWith("192.168.")
                ) {
                    throw UnknownHostException("SSRF Blocked: Local network access not allowed for $hostname")
                }
                if (effectiveAddrStr.matches(Regex("^172\\.(1[6-9]|2[0-9]|3[0-1])\\..+"))) {
                    throw UnknownHostException("SSRF Blocked: Local network access not allowed for $hostname")
                }
                if (effectiveAddrStr.matches(Regex("^100\\.(6[4-9]|[7-9][0-9]|1[01][0-9]|12[0-7])\\..+"))) {
                    throw UnknownHostException("SSRF Blocked: CGNAT access not allowed for $hostname")
                }
            }
            return addresses
        }
    }

    private val safeFetchClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .dns(safeDns)
        .followRedirects(true)
        .followSslRedirects(true)
        .cookieJar(object : okhttp3.CookieJar {
            override fun saveFromResponse(url: okhttp3.HttpUrl, cookies: List<okhttp3.Cookie>) {
                synchronized(cookieCache) {
                    cookies.forEach { newCookie ->
                        cookieCache.removeAll {
                            it.name == newCookie.name &&
                            it.domain == newCookie.domain &&
                            it.path == newCookie.path
                        }
                        cookieCache.add(newCookie)
                    }
                }
            }

            // FIX #1 — Cookie domain boundary bug
            //
            // OLD (buggy):
            //   cookieCache.filter {
            //       (host == it.domain || host.endsWith(it.domain)) && it.expiresAt >= now
            //   }
            //
            // The endsWith() check has no domain boundary. A cookie for
            // "example.com" would match a request to "notexample.com"
            // (because "notexample.com".endsWith("example.com") is true),
            // leaking session cookies between unrelated addons.
            //
            // OkHttp's Cookie.matches(HttpUrl) does the correct check:
            //   • domainMatch() — verifies a dot boundary + host-only rules
            //   • pathMatch()   — verifies the cookie's path prefix
            //   • secure flag   — enforces HTTPS if the cookie is Secure
            //
            // We still remove expired cookies first, so `matches()` alone is
            // sufficient — no separate expiresAt check needed.
            override fun loadForRequest(url: okhttp3.HttpUrl): List<okhttp3.Cookie> {
                synchronized(cookieCache) {
                    val now = System.currentTimeMillis()
                    cookieCache.removeAll { it.expiresAt < now }
                    return cookieCache.filter { it.matches(url) }
                }
            }
        })
        .build()

    private val safeFetchNoCookiesClient = safeFetchClient.newBuilder()
        .cookieJar(okhttp3.CookieJar.NO_COOKIES)
        .build()

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .dns(safeDns)
        .build()

    private val gson = Gson()

    suspend fun getAddons(context: Context, forceSync: Boolean = false): List<Addon> =
        withContext(Dispatchers.IO) {
            if (!forceSync && cachedAddons != null) {
                return@withContext cachedAddons!!
            }

            val prefs = context.getSharedPreferences(ADDONS_PREF_NAME, Context.MODE_PRIVATE)
            val savedAddonsJson = prefs.getString(ADDONS_KEY, null)

            var addons = mutableListOf<Addon>()
            if (savedAddonsJson != null) {
                val type = object : TypeToken<List<Addon>>() {}.type
                addons = gson.fromJson(savedAddonsJson, type)
            }

            if (forceSync || addons.isEmpty()) {
                try {
                    val req = Request.Builder().url(DEFAULT_REGISTRY_URL).build()
                    val res = client.newCall(req).await()
                    if (res.isSuccessful) {
                        val body = res.body?.string()
                        if (body != null) {
                            val type = object : TypeToken<List<Addon>>() {}.type
                            val registryAddons: List<Addon> = gson.fromJson(body, type)
                            var changed = false
                            for (rAddon in registryAddons) {
                                val existingIndex = addons.indexOfFirst { it.id == rAddon.id }
                                if (existingIndex >= 0) {
                                    if (addons[existingIndex].url != rAddon.url ||
                                        addons[existingIndex].name != rAddon.name
                                    ) {
                                        addons[existingIndex] = rAddon
                                        changed = true
                                    }
                                } else {
                                    addons.add(rAddon)
                                    changed = true
                                }
                            }
                            if (changed) {
                                prefs.edit().putString(ADDONS_KEY, gson.toJson(addons)).apply()
                            }
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                    try {
                        com.google.firebase.crashlytics.FirebaseCrashlytics
                            .getInstance().recordException(e)
                    } catch (ce: Exception) {}
                }
            }

            cachedAddons = addons
            return@withContext addons
        }

    suspend fun resolveFromAddons(
        context: Context,
        type: String,
        tmdbId: Int,
        season: Int? = null,
        episode: Int? = null,
        onSourceFound: (List<StreamSource>) -> Unit
    ) = withContext(Dispatchers.IO) {
        val addons = getAddons(context)
        val activeAddons = addons.filter { it.enabled }

        val cryptoJsCode = AddonV2Runtime.cryptoJsCode(context)
        val sdkCode = AddonV2Runtime.sdkCode(context)

        val deferredResults = activeAddons.map { addon ->
            async {
                try {
                    var jsCode = addonScriptsCache[addon.id]
                    if (jsCode == null) {
                        val req = Request.Builder().url(addon.url).build()
                        val res = client.newCall(req).await()
                        if (res.isSuccessful) {
                            jsCode = res.body?.use { it.string() }
                            if (jsCode != null) {
                                addonScriptsCache[addon.id] = jsCode
                            }
                        }
                    }

                    if (jsCode != null) {
                        // v2: incremental emission — every sb.emit() chunk is
                        // parsed and pushed to the UI immediately, deduplicated
                        // by url|quality|provider.
                        val emittedKeys = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
                        val emittedAny = java.util.concurrent.atomic.AtomicBoolean(false)

                        val sourcesJson = jsExecutionSemaphore.withPermit {
                            executeAddonInQuickJs(
                                context, cryptoJsCode, sdkCode, jsCode, addon.name, addon.url,
                                null, type, tmdbId, season, episode, null,
                                namespace = addon.id,
                                onEmit = { chunk ->
                                    try {
                                        val parsed = parseStreamSourcesLoose(chunk, addon.name)
                                        if (parsed.isNotEmpty()) {
                                            emittedAny.set(true)
                                            val fresh = parsed.filter { s ->
                                                emittedKeys.add("${s.url}|${s.quality}|${s.provider}")
                                            }
                                            if (fresh.isNotEmpty()) {
                                                mainScope.launch { onSourceFound(fresh) }
                                            }
                                        }
                                    } catch (e: Exception) {
                                        Log.e("QuickJsAddonManager",
                                            "Emit parse failed for ${addon.name}: ${e.message}")
                                    }
                                }
                            )
                        }

                        // Final result — only if the addon never emitted incrementally
                        if (!emittedAny.get() &&
                            !sourcesJson.isNullOrEmpty() &&
                            sourcesJson != "null" &&
                            sourcesJson != "undefined" &&
                            sourcesJson != "[]"
                        ) {
                            try {
                                val mapped = parseStreamSourcesLoose(sourcesJson, addon.name)
                                if (mapped.isNotEmpty()) {
                                    withContext(Dispatchers.Main) {
                                        onSourceFound(mapped)
                                    }
                                }
                            } catch (e: Exception) {
                                Log.e("QuickJsAddonManager",
                                    "Failed to parse sources for ${addon.name}: ${e.message}")
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.e("QuickJsAddonManager", "Addon ${addon.name} failed: ${e.message}", e)
                }
                Unit
            }
        }

        deferredResults.awaitAll()
    }

    suspend fun testAddon(
        context: Context,
        jsCode: String,
        type: String,
        tmdbId: Int,
        season: Int?,
        episode: Int?
    ): Pair<List<StreamSource>, String> {
        val cryptoJsCode = AddonV2Runtime.cryptoJsCode(context)
        val sdkCode = AddonV2Runtime.sdkCode(context)
        val logs = StringBuilder()
        val resultStr = executeAddonInQuickJs(
            context, cryptoJsCode, sdkCode, jsCode, "Test Addon", "http://test",
            null, type, tmdbId, season, episode, logs, namespace = "test"
        )
        return try {
            Pair(parseStreamSourcesLoose(resultStr ?: "", "Test Addon"), logs.toString())
        } catch (e: Exception) {
            Pair(emptyList(), logs.toString() + "\nException parsing result: ${e.message}")
        }
    }

    private suspend fun executeAddonInQuickJs(
        context: Context,
        cryptoJsCode: String,
        sdkCode: String,
        addonCode: String,
        addonName: String,
        addonUrl: String,
        functionName: String?,
        type: String,
        tmdbId: Int,
        season: Int?,
        episode: Int?,
        logBuilder: StringBuilder? = null,
        namespace: String = "vod",
        onEmit: ((String) -> Unit)? = null
    ): String? = withContext(Dispatchers.IO) {
        withTimeoutOrNull(JS_EXECUTION_TIMEOUT_MS) {
            var scriptResult: String? = null

            try {
                quickJs {
                    memoryLimit = 32L * 1024L * 1024L

                    function("nativeLog") { args ->
                        val msg = args.joinToString(" ") { it.toString() }
                        Log.d("AddonManagerJS[$addonName]", msg)
                        logBuilder?.append("LOG: ")?.append(msg)?.append("\n")
                        null
                    }

                    function("nativeError") { args ->
                        val msg = args.joinToString(" ") { it.toString() }
                        Log.e("AddonManagerJS[$addonName]", msg)
                        logBuilder?.append("ERROR: ")?.append(msg)?.append("\n")
                        null
                    }

                    function("nativeSend") { args ->
                        if (args.isNotEmpty()) {
                            scriptResult = args[0] as? String
                            Log.d(
                                "AddonManagerJS[$addonName]",
                                "nativeSend received ${scriptResult?.length ?: 0} chars"
                            )
                        }
                        null
                    }

                    function("nativeBtoa") { args ->
                        val result: String = if (args.isNotEmpty()) {
                            Base64.encodeToString(
                                (args[0] as String).toByteArray(Charsets.ISO_8859_1),
                                Base64.NO_WRAP
                            )
                        } else {
                            ""
                        }
                        result
                    }

                    function("nativeAtob") { args ->
                        val result: String = if (args.isNotEmpty()) {
                            String(
                                Base64.decode((args[0] as String), Base64.DEFAULT),
                                Charsets.ISO_8859_1
                            )
                        } else {
                            ""
                        }
                        result
                    }

                    function("nativeSleep") { args ->
                        val ms = (args.getOrNull(0) as? Number)?.toLong() ?: 0L
                        if (ms in 1L..5000L) {
                            try {
                                Thread.sleep(ms)
                            } catch (_: InterruptedException) {
                                Thread.currentThread().interrupt()
                            }
                        }
                        null
                    }

                    asyncFunction("nativeBypass") { _ ->
                        false
                    }

                    asyncFunction("nativeFetchStr") { args ->
                        val url = args.getOrNull(0)?.toString() ?: return@asyncFunction """{"error":"missing url"}"""
                        val optionsJson = args.getOrNull(1)?.toString() ?: ""

                        try {
                            val reqBuilder = Request.Builder().url(url)
                            var method = "GET"
                            var bodyString: String? = null
                            var contentType = "application/x-www-form-urlencoded"
                            var omitCookies = false
                            var wantBase64 = false
                            var timeoutMs = 0L

                            if (optionsJson.isNotBlank() &&
                                optionsJson != "null" &&
                                optionsJson != "undefined"
                            ) {
                                val obj = JSONObject(optionsJson)
                                omitCookies = obj.optString("credentials", "") == "omit"
                                wantBase64 = obj.optBoolean("base64", false)
                                timeoutMs = obj.optLong("timeoutMs", 0L)
                                if (obj.has("method")) method = obj.getString("method").uppercase()
                                if (obj.has("body") && !obj.isNull("body")) bodyString = obj.getString("body")
                                if (obj.has("headers")) {
                                    val headersObj = obj.getJSONObject("headers")
                                    headersObj.keys().forEach { k ->
                                        val v = headersObj.getString(k)
                                        reqBuilder.header(k, v)
                                        if (k.equals("Content-Type", ignoreCase = true)) {
                                            contentType = v
                                        }
                                    }
                                }
                            }

                            if (method == "POST" || method == "PUT" || method == "PATCH") {
                                val mediaType = contentType.toMediaTypeOrNull()
                                reqBuilder.method(method, (bodyString ?: "").toRequestBody(mediaType))
                            } else {
                                reqBuilder.method(method, null)
                            }

                            // v2: per-request timeout override (1s..120s)
                            val fetchClient = if (omitCookies) safeFetchNoCookiesClient else safeFetchClient
                            val clientToUse = if (timeoutMs in 1000L..120000L) {
                                fetchClient.newBuilder()
                                    .connectTimeout(minOf(timeoutMs, 30_000L), TimeUnit.MILLISECONDS)
                                    .readTimeout(timeoutMs, TimeUnit.MILLISECONDS)
                                    .build()
                            } else fetchClient

                            clientToUse.newCall(reqBuilder.build()).await().use { response ->
                                val resHeaders = JSONObject()
                                response.headers.names().forEach { name ->
                                    resHeaders.put(name, response.headers.values(name).joinToString(", "))
                                }
                                val result = JSONObject()
                                result.put("status", response.code)
                                result.put("ok", response.isSuccessful)
                                result.put("url", response.request.url.toString())
                                result.put("headers", resHeaders)
                                if (wantBase64) {
                                    val bytes = response.body?.bytes() ?: ByteArray(0)
                                    result.put("base64", Base64.encodeToString(bytes, Base64.NO_WRAP))
                                    result.put("body", "")
                                } else {
                                    result.put("body", response.body?.string() ?: "")
                                }
                                result.toString()
                            }
                        } catch (e: Exception) {
                            JSONObject().apply {
                                put("internal_error", e.message ?: "Network error")
                                put("error", e.message ?: "Network error")
                            }.toString()
                        }
                    }

                    // ---- Addon SDK v2 natives (sb.* backing functions) ----
                    val sbStorage = AddonV2Runtime.storage(context, "vod:$namespace")

                    function("__sbStorageGet") { args ->
                        sbStorage.get(args.getOrNull(0)?.toString() ?: "") ?: ""
                    }
                    function("__sbStorageSet") { args ->
                        val k = args.getOrNull(0)?.toString() ?: ""
                        val v = args.getOrNull(1)?.toString() ?: ""
                        if (k.isNotEmpty()) sbStorage.set(k, v)
                        true
                    }
                    function("__sbStorageRemove") { args ->
                        sbStorage.remove(args.getOrNull(0)?.toString() ?: "")
                        true
                    }
                    function("__sbStorageKeys") { args ->
                        JSONArray(sbStorage.keys()).toString()
                    }
                    function("__sbSleep") { args ->
                        val ms = (args.getOrNull(0) as? Number)?.toLong() ?: 0L
                        if (ms in 1L..30_000L) {
                            try { Thread.sleep(ms) } catch (_: InterruptedException) { Thread.currentThread().interrupt() }
                        }
                        null
                    }
                    function("__sbLog") { args ->
                        val msg = args.joinToString(" ")
                        Log.d("AddonManagerJS[$addonName]", msg)
                        logBuilder?.append("LOG: ")?.append(msg)?.append("\n")
                        null
                    }
                    function("__sbError") { args ->
                        val msg = args.joinToString(" ")
                        Log.e("AddonManagerJS[$addonName]", msg)
                        logBuilder?.append("ERROR: ")?.append(msg)?.append("\n")
                        null
                    }
                    function("__sbProgress") { args ->
                        val pct = (args.getOrNull(0) as? Number)?.toInt() ?: 0
                        val msg = args.getOrNull(1)?.toString() ?: ""
                        Log.d("AddonManagerJS[$addonName]", "PROGRESS $pct% — $msg")
                        null
                    }
                    function("__sbGetCookies") { args ->
                        val str = args.getOrNull(0)?.toString() ?: return@function ""
                        val httpUrl = str.toHttpUrlOrNull() ?: return@function ""
                        synchronized(cookieCache) {
                            val now = System.currentTimeMillis()
                            cookieCache.removeAll { it.expiresAt < now }
                            cookieCache.filter { it.matches(httpUrl) }.joinToString("; ") { "${it.name}=${it.value}" }
                        }
                    }
                    function("__sbSetCookies") { args ->
                        val u = args.getOrNull(0)?.toString() ?: return@function false
                        val c = args.getOrNull(1)?.toString() ?: return@function false
                        val httpUrl = u.toHttpUrlOrNull() ?: return@function false
                        val cookie = AddonV2Runtime.parseSingleCookie(c, httpUrl) ?: return@function false
                        synchronized(cookieCache) {
                            cookieCache.removeAll {
                                it.name == cookie.name && it.domain == cookie.domain && it.path == cookie.path
                            }
                            cookieCache.add(cookie)
                        }
                        true
                    }
                    function("__sbBtoa") { args ->
                        Base64.encodeToString(
                            (args.getOrNull(0)?.toString() ?: "").toByteArray(Charsets.ISO_8859_1),
                            Base64.NO_WRAP
                        )
                    }
                    function("__sbAtob") { args ->
                        try {
                            String(
                                Base64.decode(args.getOrNull(0)?.toString() ?: "", Base64.DEFAULT),
                                Charsets.ISO_8859_1
                            )
                        } catch (_: Exception) { "" }
                    }
                    function("__sbEmit") { args ->
                        val payload = args.getOrNull(0) as? String
                        if (!payload.isNullOrBlank()) onEmit?.invoke(payload)
                        null
                    }

                    val polyfill = """
                        globalThis.window = globalThis;
                        globalThis.console = {
                            log: function() {
                                var args = Array.prototype.slice.call(arguments);
                                nativeLog(args.map(function(m) {
                                    return (typeof m === 'object' && m !== null) ? JSON.stringify(m) : String(m);
                                }).join(' '));
                            },
                            error: function() {
                                var args = Array.prototype.slice.call(arguments);
                                nativeError(args.map(function(m) {
                                    return (typeof m === 'object' && m !== null) ? JSON.stringify(m) : String(m);
                                }).join(' '));
                            },
                            warn: function() {
                                var args = Array.prototype.slice.call(arguments);
                                nativeLog(args.map(function(m) {
                                    return (typeof m === 'object' && m !== null) ? JSON.stringify(m) : String(m);
                                }).join(' '));
                            }
                        };
                        globalThis.atob = function(s) { return nativeAtob(String(s)); };
                        globalThis.btoa = function(s) { return nativeBtoa(String(s)); };
                        globalThis.sleep = function(ms) { nativeSleep(Number(ms)); };
                        globalThis.bypassCloudflare = async function(url) {
                            return await nativeBypass(url);
                        };
                        globalThis.fetch = async function(url, options) {
                            var resStr = await nativeFetchStr(
                                url, options ? JSON.stringify(options) : "null"
                            );
                            var res = JSON.parse(resStr);
                            // v2: native returns {error} instead of throwing —
                            // keep the old "fetch rejects on network error" behavior
                            if (res.internal_error) {
                                throw new Error(res.internal_error);
                            }
                            var headersObj = res.headers || {};
                            return {
                                ok: res.ok,
                                status: res.status,
                                headers: {
                                    get: function(name) {
                                        var key = Object.keys(headersObj).find(function(k) {
                                            return k.toLowerCase() === name.toLowerCase();
                                        });
                                        return key ? headersObj[key] : null;
                                    }
                                },
                                text: async function() { return res.body; },
                                json: async function() { return JSON.parse(res.body); }
                            };
                        };
                    """.trimIndent()

                    val reservedGlobals = setOf(
                        "console", "atob", "btoa", "fetch", "bypassCloudflare", "sleep",
                        "CryptoJS", "window", "globalThis", "module", "exports",
                        "nativeLog", "nativeError", "nativeSend", "nativeBtoa",
                        "nativeAtob", "nativeBypass", "nativeFetchStr", "nativeSleep",
                        // v2 SDK globals — must never be picked as the entry function
                        "sb", "URL", "URLSearchParams", "document", "streamBD",
                        "__sbFetch", "__sbSleep", "__sbStorageGet", "__sbStorageSet",
                        "__sbStorageRemove", "__sbStorageKeys", "__sbLog", "__sbError",
                        "__sbProgress", "__sbGetCookies", "__sbSetCookies",
                        "__sbBtoa", "__sbAtob", "__sbEmit",
                        "Object", "Array", "String", "Number", "Boolean",
                        "Promise", "Error", "Math", "JSON", "Date", "RegExp",
                        "undefined", "null", "Infinity", "NaN", "isNaN", "isFinite",
                        "parseInt", "parseFloat", "encodeURIComponent", "decodeURIComponent",
                        "encodeURI", "decodeURI", "eval", "Function", "Symbol",
                        "Map", "Set", "WeakMap", "WeakSet", "Proxy", "Reflect",
                        "setTimeout", "clearTimeout", "setInterval", "clearInterval"
                    )
                    val reservedGlobalsJson = reservedGlobals.joinToString(
                        prefix = "[\"", separator = "\",\"", postfix = "\"]"
                    )

                    val seasonArg = season?.toString() ?: "null"
                    val episodeArg = episode?.toString() ?: "null"

                    evaluate<Any?>(polyfill)
                    if (cryptoJsCode.isNotBlank()) evaluate<Any?>(cryptoJsCode)
                    // v2: Addon SDK (sb.*) — injected before addon code so old
                    // addons are untouched and new ones get the full API
                    if (sdkCode.isNotBlank()) evaluate<Any?>(sdkCode)
                    evaluate<Any?>("var module = { exports: {} }; var exports = module.exports;")
                    evaluate<Any?>(addonCode)

                    val scriptWrapper = """
                        (async function() {
                            try {
                                var reserved = $reservedGlobalsJson;
                                var parserFunc = null;

                                if (typeof module.exports === 'function') {
                                    parserFunc = module.exports;
                                }

                                // v2: module.exports = { resolveFromAddon: fn, ... }
                                if (!parserFunc && module.exports && typeof module.exports === 'object') {
                                    var exportNames = [
                                        'resolveFromAddon', 'getStreams', 'resolve',
                                        'getLinks', 'getSources', 'main'
                                    ];
                                    for (var ei = 0; ei < exportNames.length; ei++) {
                                        if (typeof module.exports[exportNames[ei]] === 'function') {
                                            parserFunc = module.exports[exportNames[ei]];
                                            break;
                                        }
                                    }
                                }

                                if (!parserFunc) {
                                    var knownNames = [
                                        'resolveFromAddon', 'getStreams', 'resolve',
                                        'getLinks', 'getSources', 'main'
                                    ];
                                    for (var i = 0; i < knownNames.length; i++) {
                                        if (typeof globalThis[knownNames[i]] === 'function') {
                                            parserFunc = globalThis[knownNames[i]];
                                            break;
                                        }
                                    }
                                }

                                if (!parserFunc) {
                                    var keys = Object.keys(globalThis);
                                    for (var j = 0; j < keys.length; j++) {
                                        var k = keys[j];
                                        if (reserved.indexOf(k) === -1 &&
                                            typeof globalThis[k] === 'function') {
                                            parserFunc = globalThis[k];
                                            break;
                                        }
                                    }
                                }

                                if (typeof parserFunc === 'function') {
                                    // v2: 5th arg = context object (old addons ignore it)
                                    var result = parserFunc("$type", "$tmdbId", $seasonArg, $episodeArg, { sdk: 2 });
                                    if (result && typeof result.then === 'function') {
                                        result = await result;
                                    }
                                    // v2: string results pass through as-is
                                    nativeSend(typeof result === 'string' ? result : JSON.stringify(result || []));
                                } else {
                                    nativeError("No parser function found in addon");
                                    nativeSend("[]");
                                }
                            } catch (e) {
                                nativeError("Addon runtime error: " + e.toString());
                                nativeSend("[]");
                            }
                        })();
                    """.trimIndent()

                    evaluate<Any?>(scriptWrapper)
                }
            } catch (e: Exception) {
                Log.e("QuickJsAddonManager", "[$addonName] Native exception: ${e.message}", e)
                logBuilder?.append("NATIVE EXCEPTION: ")?.append(e.message)?.append("\n")
                if (scriptResult == null) scriptResult = "[]"
            }

            scriptResult
        }
    }

    /**
     * v2: tolerant result parser for addon output.
     * Accepts ALL of these shapes:
     *   ["https://url1", "https://url2"]                     (plain URL strings)
     *   [{url, quality, provider, headers, ...}, ...]        (array of objects)
     *   { sources: [...] } / { streams: [...] }              (wrapped object)
     *   { url: "...", quality: "..." }                       (single object)
     * Unknown fields are ignored; missing fields get safe defaults.
     */
    private fun parseStreamSourcesLoose(json: String, defaultProvider: String): List<StreamSource> {
        val trimmed = json.trim()
        if (trimmed.isEmpty() || trimmed == "null" || trimmed == "[]" || trimmed == "undefined") {
            return emptyList()
        }
        val out = mutableListOf<StreamSource>()
        try {
            val array: JSONArray? = when {
                trimmed.startsWith("[") -> JSONArray(trimmed)
                trimmed.startsWith("{") -> {
                    val o = JSONObject(trimmed)
                    // single-source object?
                    if (o.optString("url", "").isNotBlank() || o.optString("link", "").isNotBlank() ||
                        o.optString("stream_url", "").isNotBlank()
                    ) {
                        sourceFromObject(o, defaultProvider)?.let { out.add(it) }
                        return out
                    }
                    var found: JSONArray? = null
                    for (key in listOf("sources", "streams", "results", "data", "items", "links")) {
                        val v = o.opt(key)
                        if (v is JSONArray) { found = v; break }
                    }
                    found
                }
                else -> null
            }
            array?.let { a ->
                for (i in 0 until a.length()) {
                    when (val el = a.opt(i)) {
                        is JSONObject -> sourceFromObject(el, defaultProvider)?.let { out.add(it) }
                        is String -> if (el.isNotBlank()) {
                            out.add(StreamSource(url = el.trim(), quality = "HD", provider = defaultProvider))
                        }
                        else -> { /* ignore null/numbers */ }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("QuickJsAddonManager", "parseStreamSourcesLoose failed: ${e.message}")
        }
        return out
    }

    private fun sourceFromObject(o: JSONObject, defaultProvider: String): StreamSource? {
        val url = o.optString("url", "").ifBlank {
            o.optString("link", "").ifBlank { o.optString("stream_url", "") }
        }.trim()
        if (url.isEmpty()) return null

        val quality = o.optString("quality", "").ifBlank {
            o.optString("label", "HD")
        }
        val provider = o.optString("provider", "").ifBlank { defaultProvider }
        val type = o.optString("type", "").ifBlank { null }

        var headers: Map<String, String>? = null
        o.optJSONObject("headers")?.let { h ->
            val m = mutableMapOf<String, String>()
            h.keys().forEach { k -> m[k] = h.optString(k, "") }
            if (m.isNotEmpty()) headers = m
        }

        var subtitles: List<Subtitle>? = null
        o.optJSONArray("subtitles")?.let { sa ->
            val list = mutableListOf<Subtitle>()
            for (i in 0 until sa.length()) {
                val so = sa.optJSONObject(i) ?: continue
                val su = so.optString("url", "").trim()
                if (su.isEmpty()) continue
                list.add(
                    Subtitle(
                        language = so.optString("language", "").ifBlank { so.optString("lang", "und") },
                        url = su,
                        label = so.optString("label", "").ifBlank { null }
                    )
                )
            }
            if (list.isNotEmpty()) subtitles = list
        }

        var drm: DrmConfig? = null
        o.optJSONObject("drm")?.let { d ->
            val t = d.optString("type", "").ifBlank { null }
            val ls = d.optString("licenseServer", "").ifBlank { d.optString("license_server", "").ifBlank { null } }
            val rk = d.optString("key", "").ifBlank { d.optString("rawKeyPair", "").ifBlank { null } }
            if (t != null || ls != null || rk != null) drm = DrmConfig(type = t, licenseServer = ls, rawKeyPair = rk)
        }

        val tokenUrl = o.optString("tokenUrl", "").ifBlank { o.optString("tokenurl", "").ifBlank { null } }
        val tokenMatch = o.optString("tokenMatch", "").ifBlank { o.optString("tokenmatch", "").ifBlank { null } }
        val tokenReplace = o.optString("tokenReplace", "").ifBlank { o.optString("tokenreplace", "").ifBlank { null } }
        val tokenId = when {
            o.has("tokenId") -> o.optInt("tokenId", -1).takeIf { it >= 0 }
            o.has("tokenid") -> o.optInt("tokenid", -1).takeIf { it >= 0 }
            else -> null
        }

        return StreamSource(
            url = url,
            quality = quality,
            provider = provider,
            type = type,
            headers = headers,
            subtitles = subtitles,
            drm = drm,
            tokenUrl = tokenUrl,
            tokenMatch = tokenMatch,
            tokenReplace = tokenReplace,
            tokenId = tokenId
        )
    }
}
