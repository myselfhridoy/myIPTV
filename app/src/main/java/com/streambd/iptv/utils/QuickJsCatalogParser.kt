package com.streambd.iptv.utils

import android.content.Context
import android.util.Base64
import android.util.Log
import com.dokar.quickjs.binding.asyncFunction
import com.dokar.quickjs.binding.function
import com.dokar.quickjs.quickJs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Cookie
import okhttp3.Dns
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * QuickJS runner for CATALOG addons (Movies-screen provider catalogs).
 *
 * Contract:
 *   - addon JS defines  generateCatalog(ctx)  (or module.exports = fn)
 *   - returns  sb.catalog([...])  JSON, a bare array, or rails JSON
 *   - the returned string is handed to CatalogManager.parseCatalogPayload()
 *
 * Same natives/polyfills philosophy as the VOD + playlist runtimes:
 * SSRF-safe OkHttp fetch, per-addon cookie jar + persistent storage,
 * SDK v2 injected, CryptoJS available. Old-style addons are not a thing
 * here — this runtime is new, so only the v2 contract exists.
 */
object QuickJsCatalogParser {
    private const val TAG = "QuickJsCatalog"
    private const val JS_TIMEOUT_MS = 60_000L
    private val jsExecutionSemaphore = Semaphore(3)

    // ── Self-contained runtime support (deliberately NOT depending on
    //    AddonV2Runtime, so this feature works with or without the SDK v2 patch) ──

    private val codeCache = ConcurrentHashMap<String, String>()

    private fun loadAssetCode(context: Context, assetName: String): String =
        codeCache.getOrPut(assetName) {
            try {
                context.assets.open(assetName).bufferedReader().use { it.readText() }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load asset $assetName: ${e.message}")
                ""
            }
        }

    private fun parseSingleCookie(cookieStr: String, url: HttpUrl): Cookie? {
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

    /** Persistent per-addon key/value storage (SharedPreferences-backed). */
    private class CatalogAddonStorage(context: Context, namespace: String) {
        private val prefs = context.getSharedPreferences(prefsName(namespace), Context.MODE_PRIVATE)

        fun get(key: String): String? {
            if (key.isEmpty()) return null
            return try { prefs.getString(key, null) } catch (e: Exception) { null }
        }

        fun set(key: String, value: String) {
            if (key.isEmpty()) return
            try { prefs.edit().putString(key, value).apply() } catch (e: Exception) { Log.e(TAG, "storage set failed", e) }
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
                return "catalog_storage_" + (if (clean.isEmpty()) "ns" else clean) + "_" + hash
            }
        }
    }

    // SSRF guard — same policy as the other QuickJS runtimes
    private val safeDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val addresses = Dns.SYSTEM.lookup(hostname)
            for (addr in addresses) {
                val hostAddr = addr.hostAddress ?: ""
                val isIPv4Mapped = hostAddr.startsWith("::ffff:") ||
                    hostAddr.startsWith("0:0:0:0:0:ffff:", ignoreCase = true)
                val effective = if (isIPv4Mapped) hostAddr.substringAfterLast(":") else hostAddr
                if (addr.isLoopbackAddress || addr.isSiteLocalAddress ||
                    addr.isAnyLocalAddress || addr.isLinkLocalAddress ||
                    effective.startsWith("127.") || effective.startsWith("10.") ||
                    effective.startsWith("192.168.") ||
                    effective.matches(Regex("^172\\.(1[6-9]|2[0-9]|3[0-1])\\..*")) ||
                    effective.matches(Regex("^100\\.(6[4-9]|[7-9][0-9]|1[01][0-9]|12[0-7])\\..*"))
                ) {
                    throw UnknownHostException("Blocked local/private/CGNAT IP for host $hostname")
                }
            }
            return addresses
        }
    }

    private val catalogCookieJar = object : okhttp3.CookieJar {
        private val store = mutableListOf<okhttp3.Cookie>()
        override fun saveFromResponse(url: okhttp3.HttpUrl, cookies: List<okhttp3.Cookie>) {
            synchronized(store) {
                cookies.forEach { newCookie ->
                    store.removeAll { it.name == newCookie.name && it.domain == newCookie.domain && it.path == newCookie.path }
                    store.add(newCookie)
                }
                store.removeAll { it.expiresAt < System.currentTimeMillis() }
            }
        }
        override fun loadForRequest(url: okhttp3.HttpUrl): List<okhttp3.Cookie> {
            synchronized(store) {
                return store.filter { it.matches(url) && it.expiresAt >= System.currentTimeMillis() }
            }
        }
    }

    private val safeFetchClient by lazy {
        OkHttpClient.Builder()
            .dns(safeDns)
            .cookieJar(catalogCookieJar)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private val safeFetchNoCookiesClient by lazy {
        safeFetchClient.newBuilder()
            .cookieJar(okhttp3.CookieJar.NO_COOKIES)
            .build()
    }

    /**
     * Executes a catalog addon and returns the raw payload string
     * (sb.catalog JSON / array / rails JSON), or null on failure/timeout.
     */
    suspend fun executeCatalogJs(context: Context, jsCode: String, namespace: String = "catalog"): String? =
        withContext(Dispatchers.IO) {
            jsExecutionSemaphore.withPermit {
                withTimeoutOrNull(JS_TIMEOUT_MS) {
                    var scriptResult: String? = null
                    try {
                        quickJs {
                            memoryLimit = 32L * 1024L * 1024L

                            function("nativeLog") { args ->
                                Log.d(TAG, "JS: ${args.joinToString(" ")}")
                                null
                            }
                            function("nativeError") { args ->
                                Log.e(TAG, "JS ERROR: ${args.joinToString(" ")}")
                                null
                            }
                            function("nativeSend") { args ->
                                val res = args.getOrNull(0) as? String
                                if (scriptResult == null && !res.isNullOrBlank()) {
                                    scriptResult = res
                                }
                                null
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

                                    if (optionsJson.isNotBlank() && optionsJson != "null" && optionsJson != "undefined") {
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
                                                if (k.equals("Content-Type", ignoreCase = true)) contentType = v
                                            }
                                        }
                                    }

                                    if (method == "POST" || method == "PUT" || method == "PATCH") {
                                        val mediaType = contentType.toMediaTypeOrNull()
                                        reqBuilder.method(method, (bodyString ?: "").toRequestBody(mediaType))
                                    } else {
                                        reqBuilder.method(method, null)
                                    }

                                    val baseClient = if (omitCookies) safeFetchNoCookiesClient else safeFetchClient
                                    val clientToUse = if (timeoutMs in 1000L..120000L) {
                                        baseClient.newBuilder()
                                            .connectTimeout(minOf(timeoutMs, 30_000L), TimeUnit.MILLISECONDS)
                                            .readTimeout(timeoutMs, TimeUnit.MILLISECONDS)
                                            .build()
                                    } else baseClient

                                    clientToUse.newCall(reqBuilder.build()).await().use { response ->
                                        val resHeaders = JSONObject()
                                        response.headers.names().forEach { name ->
                                            resHeaders.put(name, response.headers[name])
                                        }
                                        val resultObj = JSONObject()
                                        resultObj.put("ok", response.isSuccessful)
                                        resultObj.put("status", response.code)
                                        resultObj.put("url", response.request.url.toString())
                                        resultObj.put("headers", resHeaders)
                                        if (wantBase64) {
                                            val bytes = response.body?.bytes() ?: ByteArray(0)
                                            resultObj.put("base64", Base64.encodeToString(bytes, Base64.NO_WRAP))
                                            resultObj.put("body", "")
                                        } else {
                                            resultObj.put("body", response.body?.string() ?: "")
                                        }
                                        resultObj.toString()
                                    }
                                } catch (e: Exception) {
                                    JSONObject().apply {
                                        put("internal_error", e.message ?: "Network error")
                                        put("error", e.message ?: "Network error")
                                    }.toString()
                                }
                            }

                            // ---- SDK v2 natives (sb.*) ----
                            val sbStorage = CatalogAddonStorage(context, namespace)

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
                                Log.d(TAG, args.joinToString(" "))
                                null
                            }
                            function("__sbError") { args ->
                                Log.e(TAG, args.joinToString(" "))
                                null
                            }
                            function("__sbProgress") { args ->
                                Log.d(TAG, "PROGRESS ${(args.getOrNull(0) as? Number)?.toInt() ?: 0}% ${args.getOrNull(1)?.toString() ?: ""}")
                                null
                            }
                            function("nativeProgress") { args ->
                                Log.d(TAG, "PROGRESS ${(args.getOrNull(0) as? Number)?.toInt() ?: 0}% ${args.getOrNull(1)?.toString() ?: ""}")
                                null
                            }
                            // Back-compat aliases used by the SDK fallback chain
                            // (nat('nativeBtoa') || nat('__sbBtoa'))
                            function("nativeBtoa") { args ->
                                Base64.encodeToString((args.getOrNull(0)?.toString() ?: "").toByteArray(Charsets.ISO_8859_1), Base64.NO_WRAP)
                            }
                            function("nativeAtob") { args ->
                                try {
                                    String(Base64.decode(args.getOrNull(0)?.toString() ?: "", Base64.DEFAULT), Charsets.ISO_8859_1)
                                } catch (_: Exception) { "" }
                            }
                            function("nativeGetCookies") { args ->
                                val str = args.getOrNull(0)?.toString() ?: return@function ""
                                val httpUrl = str.toHttpUrlOrNull() ?: return@function ""
                                catalogCookieJar.loadForRequest(httpUrl).joinToString("; ") { "${it.name}=${it.value}" }
                            }

                            function("__sbGetCookies") { args ->
                                val str = args.getOrNull(0)?.toString() ?: return@function ""
                                val httpUrl = str.toHttpUrlOrNull() ?: return@function ""
                                catalogCookieJar.loadForRequest(httpUrl).joinToString("; ") { "${it.name}=${it.value}" }
                            }
                            function("__sbSetCookies") { args ->
                                val u = args.getOrNull(0)?.toString() ?: return@function false
                                val c = args.getOrNull(1)?.toString() ?: return@function false
                                val httpUrl = u.toHttpUrlOrNull() ?: return@function false
                                val cookie = parseSingleCookie(c, httpUrl) ?: return@function false
                                catalogCookieJar.saveFromResponse(httpUrl, listOf(cookie))
                                true
                            }
                            function("__sbBtoa") { args ->
                                Base64.encodeToString((args.getOrNull(0)?.toString() ?: "").toByteArray(Charsets.ISO_8859_1), Base64.NO_WRAP)
                            }
                            function("__sbAtob") { args ->
                                try {
                                    String(Base64.decode(args.getOrNull(0)?.toString() ?: "", Base64.DEFAULT), Charsets.ISO_8859_1)
                                } catch (_: Exception) { "" }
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
                                    warn: function() { console.log.apply(console, arguments); }
                                };
                                globalThis.atob = function(s) { return nativeAtob(String(s)); };
                                globalThis.btoa = function(s) { return nativeBtoa(String(s)); };
                                globalThis.fetch = async function(url, options) {
                                    var resStr = await nativeFetchStr(url, options ? JSON.stringify(options) : "null");
                                    var res = JSON.parse(resStr);
                                    if (res.internal_error) throw new Error(res.internal_error);
                                    var headersObj = res.headers || {};
                                    return {
                                        ok: res.ok,
                                        status: res.status,
                                        url: res.url,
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

                            evaluate<Any?>(polyfill)
                            val sdkCode = loadAssetCode(context, "addon_sdk_v2.js")
                            if (sdkCode.isNotBlank()) evaluate<Any?>(sdkCode)
                            val cryptoCode = loadAssetCode(context, "crypto-js.min.js")
                            if (cryptoCode.isNotBlank()) evaluate<Any?>(cryptoCode)
                            evaluate<Any?>("var module = { exports: {} }; var exports = module.exports;")
                            evaluate<Any?>(jsCode)

                            val scriptWrapper = """
                                (async function() {
                                    try {
                                        var reserved = ["console","atob","btoa","fetch","window","globalThis","module","exports",
                                            "nativeLog","nativeError","nativeSend","nativeBtoa","nativeAtob","nativeGetCookies",
                                            "nativeProgress","nativeFetchStr","nativeSleep","nativeBypass","nativeStorageGet",
                                            "nativeStorageSet","nativeStorageRemove","nativeStorageKeys",
                                            "sb","URL","URLSearchParams","CryptoJS","streamBD","document",
                                            "__sbFetch","__sbSleep","__sbStorageGet","__sbStorageSet","__sbStorageRemove",
                                            "__sbStorageKeys","__sbLog","__sbError","__sbProgress","__sbGetCookies",
                                            "__sbSetCookies","__sbBtoa","__sbAtob","__sbEmit",
                                            "Object","Array","String","Number","Boolean","Promise","Error","Math","JSON",
                                            "Date","RegExp","undefined","null","Infinity","NaN","isNaN","isFinite",
                                            "parseInt","parseFloat","encodeURIComponent","decodeURIComponent","encodeURI",
                                            "decodeURI","eval","Function","Symbol","Map","Set","WeakMap","WeakSet",
                                            "Proxy","Reflect","setTimeout","clearTimeout","setInterval","clearInterval"];
                                        var fn = null;
                                        if (typeof module.exports === 'function') {
                                            fn = module.exports;
                                        }
                                        if (!fn) {
                                            var names = ['generateCatalog', 'getCatalog', 'catalog', 'main'];
                                            for (var i = 0; i < names.length; i++) {
                                                if (typeof globalThis[names[i]] === 'function') { fn = globalThis[names[i]]; break; }
                                            }
                                        }
                                        if (!fn && module.exports && typeof module.exports === 'object') {
                                            var names2 = ['generateCatalog', 'getCatalog', 'catalog', 'main'];
                                            for (var j = 0; j < names2.length; j++) {
                                                if (typeof module.exports[names2[j]] === 'function') { fn = module.exports[names2[j]]; break; }
                                            }
                                        }
                                        if (!fn) {
                                            var keys = Object.keys(globalThis);
                                            for (var k = 0; k < keys.length; k++) {
                                                if (reserved.indexOf(keys[k]) === -1 && typeof globalThis[keys[k]] === 'function') {
                                                    fn = globalThis[keys[k]];
                                                    break;
                                                }
                                            }
                                        }
                                        if (typeof fn === 'function') {
                                            var result = await fn({ sdk: 2 });
                                            if (result !== undefined && result !== null) {
                                                nativeSend(typeof result === 'string' ? result : JSON.stringify(result));
                                            }
                                        } else {
                                            nativeError("No catalog function found in addon");
                                        }
                                    } catch (e) {
                                        nativeError("Catalog runtime error: " + e.toString());
                                    }
                                })();
                            """.trimIndent()

                            evaluate<Any?>(scriptWrapper)
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "[$namespace] Native exception: ${e.message}", e)
                    }
                    scriptResult
                }
            } ?: run {
                Log.e(TAG, "Catalog JS TIMED OUT (>${JS_TIMEOUT_MS}ms): $namespace")
                null
            }
        }
}