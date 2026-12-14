package com.streambd.iptv.utils

import android.content.Context
import android.util.Base64
import android.util.Log
import com.dokar.quickjs.quickJs
import com.dokar.quickjs.binding.asyncFunction
import com.dokar.quickjs.binding.function
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import java.util.concurrent.CopyOnWriteArrayList

sealed class JsPlaylistResult {
    data class Success(val m3u: String) : JsPlaylistResult()
    data class Error(val message: String, val exception: Exception? = null) : JsPlaylistResult()
    object Empty : JsPlaylistResult()
}

object QuickJsPlaylistParser {
    private const val TAG = "QuickJsParser"
    
    // Concurrency Limit
    private val jsExecutionSemaphore = Semaphore(2) // 2 x 32MB JS heap max; 5 x 64MB could OOM 1-2GB TV boxes

    // Security: Validate IPs to prevent SSRF
    // This DNS will be used by OkHttp for every request AND every automatic redirect
    private val safeDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val addresses = Dns.SYSTEM.lookup(hostname)
            for (addr in addresses) {
                val hostAddr = addr.hostAddress ?: ""
                
                // Explicitly check for IPv4-mapped IPv6
                val isIPv4Mapped = hostAddr.startsWith("::ffff:") || hostAddr.startsWith("0:0:0:0:0:ffff:")
                val effectiveAddrStr = if (isIPv4Mapped) hostAddr.substringAfterLast(":") else hostAddr
                
                if (addr.isLoopbackAddress || 
                    addr.isSiteLocalAddress || 
                    addr.isAnyLocalAddress || 
                    addr.isLinkLocalAddress ||
                    effectiveAddrStr.startsWith("10.") ||
                    effectiveAddrStr.startsWith("192.168.") ||
                    effectiveAddrStr.matches(Regex("^172\\.(1[6-9]|2[0-9]|3[0-1])\\..*")) ||
                    effectiveAddrStr.matches(Regex("^100\\.(6[4-9]|[7-9][0-9]|1[0-1][0-9]|12[0-7])\\..*")) // CGNAT 100.64.0.0/10
                ) {
                    throw UnknownHostException("Blocked local/private/CGNAT IP: $hostAddr for host $hostname")
                }
            }
            return addresses
        }
    }
    
    /** In-memory cookie jar; one instance per playlist/addon namespace so
     *  one source's session cookies are never visible to another source. */
    private class MemoryCookieJar : okhttp3.CookieJar {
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

    // Bounded namespace -> jar map (namespace is a playlist URL, so an
    // unbounded map would grow forever). Eldest entry is evicted past 32.
    private val cookieJars = object : LinkedHashMap<String, MemoryCookieJar>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, MemoryCookieJar>?): Boolean =
            size > 32
    }

    private fun cookieJarFor(namespace: String): MemoryCookieJar =
        synchronized(cookieJars) { cookieJars.getOrPut(namespace) { MemoryCookieJar() } }

    /** Reads a fetch response body with a hard cap; oversized bodies throw
     *  instead of OOM-crashing a low-RAM TV box. */
    private fun readFetchBodyCapped(body: okhttp3.ResponseBody?): ByteArray {
        if (body == null) return ByteArray(0)
        val maxBytes = 16L * 1024 * 1024
        if (body.contentLength() > maxBytes) {
            throw IOException("Response too large (limit 16MB)")
        }
        val source = body.source()
        source.request(maxBytes + 1)
        if (source.buffer.size > maxBytes) {
            throw IOException("Response too large (limit 16MB)")
        }
        return source.buffer.readByteArray()
    }

    private val safeFetchClient by lazy {
        OkHttpClient.Builder()
            .dns(safeDns)
            .cookieJar(okhttp3.CookieJar.NO_COOKIES)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    // v2: for fetch calls with credentials: "omit" — keeps addon sessions isolated
    private val safeFetchNoCookiesClient by lazy {
        safeFetchClient.newBuilder()
            .cookieJar(okhttp3.CookieJar.NO_COOKIES)
            .build()
    }

    suspend fun executeJsPlaylist(context: Context, jsCode: String, namespace: String = "live"): JsPlaylistResult = withContext(Dispatchers.IO) {
        jsExecutionSemaphore.withPermit {
            val cookieJar = cookieJarFor(namespace)
            val fetchClient = safeFetchClient.newBuilder().cookieJar(cookieJar).build()
            // Overall timeout for execution. Because quickJs block is suspendable, this natively interrupts JS!
            val result = withTimeoutOrNull(90_000L) { // a stuck script must not hold resources for 5 minutes
                var scriptResult: JsPlaylistResult? = null
                
                try {
                    quickJs {
                        // 32MB memory limit to prevent OOM for large playlist processing
                        memoryLimit = 32L * 1024L * 1024L
                        
                        // Register simple synchronous functions
                        function("nativeLog") { args -> 
                            Log.d(TAG, "JS Log: ${args.joinToString(" ")}")
                            null
                        }
                        function("nativeError") { args -> 
                            Log.e(TAG, "JS Error: ${args.joinToString(" ")}") 
                            null
                        }
                        function("nativeBtoa") { args -> 
                            val str = args.getOrNull(0)?.toString() ?: ""
                            Base64.encodeToString(str.toByteArray(Charsets.ISO_8859_1), Base64.NO_WRAP) 
                        }
                        function("nativeAtob") { args -> 
                            val str = args.getOrNull(0)?.toString() ?: ""
                            try {
                                String(Base64.decode(str, Base64.DEFAULT), Charsets.ISO_8859_1) 
                            } catch (_: Exception) {
                                ""
                            }
                        }
                        function("nativeGetCookies") { args -> 
                            val str = args.getOrNull(0)?.toString() ?: return@function ""
                            val httpUrl = str.toHttpUrlOrNull() ?: return@function ""
                            cookieJar.loadForRequest(httpUrl).joinToString("; ") { "${it.name}=${it.value}" }
                        }
                        function("nativeSend") { args ->
                            val res = args.getOrNull(0) as? String
                            if (scriptResult == null) {
                                scriptResult = if (res.isNullOrBlank()) {
                                    JsPlaylistResult.Empty
                                } else {
                                    JsPlaylistResult.Success(res)
                                }
                            }
                            null
                        }

                        // Register async fetch (v2: + final url, base64, timeoutMs, credentials omit)
                        asyncFunction("nativeFetchStr") { args ->
                            val url = args.getOrNull(0)?.toString() ?: return@asyncFunction "{}"
                            val optionsJson = args.getOrNull(1)?.toString()

                            try {
                                val reqBuilder = Request.Builder().url(url)
                                var method = "GET"
                                var bodyString: String? = null
                                var contentType = "application/x-www-form-urlencoded"
                                var omitCookies = false
                                var wantBase64 = false
                                var timeoutMs = 0L

                                if (!optionsJson.isNullOrBlank() && optionsJson != "null" && optionsJson != "undefined") {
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
                                    val requestBody = (bodyString ?: "").toRequestBody(mediaType)
                                    reqBuilder.method(method, requestBody)
                                } else {
                                    reqBuilder.method(method, null)
                                }

                                // v2: per-request timeout override (1s..120s)
                                val baseClient = if (omitCookies) safeFetchNoCookiesClient else fetchClient
                                val clientToUse = if (timeoutMs in 1000L..120000L) {
                                    baseClient.newBuilder()
                                        .connectTimeout(minOf(timeoutMs, 30_000L), TimeUnit.MILLISECONDS)
                                        .readTimeout(timeoutMs, TimeUnit.MILLISECONDS)
                                        .build()
                                } else baseClient

                                // We wrap OkHttp execution in IO context. Suspension point inside JS!
                                clientToUse.newCall(reqBuilder.build()).await().use { response ->
                                    val resHeaders = JSONObject()
                                    response.headers.names().forEach { name ->
                                        resHeaders.put(name, response.headers[name])
                                    }

                                    val resultObj = JSONObject().apply {
                                        put("ok", response.isSuccessful)
                                        put("status", response.code)
                                        put("url", response.request.url.toString())
                                        put("headers", resHeaders)
                                        if (wantBase64) {
                                            val bytes = readFetchBodyCapped(response.body)
                                            put("base64", Base64.encodeToString(bytes, Base64.NO_WRAP))
                                            put("body", "")
                                        } else {
                                            val charset = response.body?.contentType()
                                                ?.charset(Charsets.UTF_8) ?: Charsets.UTF_8
                                            put("body", String(readFetchBodyCapped(response.body), charset))
                                        }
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

                        // ---- Addon SDK v2 natives (sb.* backing functions) ----
                        val sbStorage = AddonV2Runtime.storage(context, "live:$namespace")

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
                            Log.d(TAG, "JS: ${args.joinToString(" ")}")
                            null
                        }
                        function("__sbError") { args ->
                            Log.e(TAG, "JS: ${args.joinToString(" ")}")
                            null
                        }
                        function("__sbProgress") { args ->
                            val pct = (args.getOrNull(0) as? Number)?.toInt() ?: 0
                            val msg = args.getOrNull(1)?.toString() ?: ""
                            Log.d(TAG, "JS PROGRESS $pct% — $msg")
                            null
                        }
                        function("__sbGetCookies") { args ->
                            val str = args.getOrNull(0)?.toString() ?: return@function ""
                            val httpUrl = str.toHttpUrlOrNull() ?: return@function ""
                            cookieJar.loadForRequest(httpUrl).joinToString("; ") { "${it.name}=${it.value}" }
                        }
                        function("__sbSetCookies") { args ->
                            val u = args.getOrNull(0)?.toString() ?: return@function false
                            val c = args.getOrNull(1)?.toString() ?: return@function false
                            val httpUrl = u.toHttpUrlOrNull() ?: return@function false
                            val cookie = AddonV2Runtime.parseSingleCookie(c, httpUrl) ?: return@function false
                            cookieJar.saveFromResponse(httpUrl, listOf(cookie))
                            true
                        }
                        function("__sbBtoa") { args ->
                            val str = args.getOrNull(0)?.toString() ?: ""
                            Base64.encodeToString(str.toByteArray(Charsets.ISO_8859_1), Base64.NO_WRAP)
                        }
                        function("__sbAtob") { args ->
                            try {
                                String(Base64.decode(args.getOrNull(0)?.toString() ?: "", Base64.DEFAULT), Charsets.ISO_8859_1)
                            } catch (_: Exception) { "" }
                        }
                        
                        val polyfill = """
                            var console = {
                                log: function(...msg) { 
                                    nativeLog(msg.map(function(m) { return (typeof m === 'object' && m !== null) ? JSON.stringify(m) : String(m); }).join(' ')); 
                                },
                                error: function(...msg) { 
                                    nativeError(msg.map(function(m) { return (typeof m === 'object' && m !== null) ? JSON.stringify(m) : String(m); }).join(' ')); 
                                }
                            };
                            var btoa = function(s) { return nativeBtoa(String(s)); };
                            var atob = function(s) { return nativeAtob(String(s)); };
                            var document = {
                                _cookieUrl: '',
                                get cookie() { return nativeGetCookies(this._cookieUrl); },
                                set cookie(val) { }
                            };
                            
                            // Real async fetch returning Promise!
                            async function fetch(url, options) {
                                document._cookieUrl = url;
                                var resStr = await nativeFetchStr(url, JSON.stringify(options || {}));
                                var res = JSON.parse(resStr);
                                if (res.internal_error) {
                                    throw new Error(res.internal_error);
                                }
                                
                                // Create a Promise that resolves to the response object itself
                                // to mimic .then() behavior if needed, or just return it directly
                                var responseObj = {
                                    ok: res.ok,
                                    status: res.status,
                                    headers: res.headers,
                                    text: async function() { return res.body || ""; },
                                    json: async function() { return JSON.parse(res.body || "{}"); }
                                };
                                return responseObj;
                            }
                            
                            var streamBD = {
                                send: function(res) { nativeSend(res); },
                                log: function(msg) { nativeLog(msg); },
                                getCookies: function(url) { return nativeGetCookies(url); }
                            };
                        """.trimIndent()
                        
                        evaluate<String>("$polyfill\n; 'ok';")

                        // v2: Addon SDK (sb.*) + CryptoJS available to every live addon
                        val sdkCode = AddonV2Runtime.sdkCode(context)
                        if (sdkCode.isNotBlank()) evaluate<String>("$sdkCode\n; 'ok';")
                        val cryptoCode = AddonV2Runtime.cryptoJsCode(context)
                        if (cryptoCode.isNotBlank()) evaluate<String>("$cryptoCode\n; 'ok';")

                        val scriptWrapper = """
                            // Define wrapper logic in async IIFE
                            (async function() {
                                try {
                                    // Evaluate user's code inside this async scope
                                    // Because evaluate is called directly, we just inject their code
                                    $jsCode

                                    if (typeof generatePlaylist === 'function') {
                                        var res = generatePlaylist({ sdk: 2 });
                                        if (res instanceof Promise) {
                                            res = await res;
                                        }
                                        if (res !== undefined && res !== null) {
                                            // v2: objects are auto-serialized — return
                                            // sb.live(channels) JSON or a plain object
                                            nativeSend(typeof res === 'string' ? res : JSON.stringify(res));
                                        } else {
                                            nativeSend("");
                                        }
                                    }
                                } catch (e) {
                                    nativeError(e.toString());
                                    nativeSend("");
                                }
                            })();
                        """.trimIndent()

                        evaluate<String>("$scriptWrapper\n; 'ok';")
                    }
                } catch (e: Exception) {
                    if (scriptResult == null) {
                        scriptResult = JsPlaylistResult.Error(e.message ?: "Unknown JS error", e)
                    }
                }
                
                scriptResult ?: JsPlaylistResult.Empty
            }
            
            if (result == null) {
                Log.e(TAG, "JS playlist execution TIMED OUT (>300s)")
            } else {
                when (result) {
                    is JsPlaylistResult.Success -> Log.d(TAG, "JS playlist SUCCESS: ${result.m3u.length} chars, preview=${result.m3u.take(200)}")
                    is JsPlaylistResult.Error   -> Log.e(TAG, "JS playlist ERROR: ${result.message}", result.exception)
                    is JsPlaylistResult.Empty   -> Log.w(TAG, "JS playlist EMPTY")
                }
            }
            result ?: JsPlaylistResult.Error("Timeout: JS script execution exceeded 300 seconds")
        }
    }
}

suspend fun Call.await(): Response {
    return suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation {
            cancel()
        }
        enqueue(object : Callback {
            override fun onResponse(call: Call, response: Response) {
                continuation.resume(response)
            }
            override fun onFailure(call: Call, e: IOException) {
                continuation.resumeWithException(e)
            }
        })
    }
}
