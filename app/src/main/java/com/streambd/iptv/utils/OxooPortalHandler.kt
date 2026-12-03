package com.streambd.iptv.utils

import android.net.Uri
import com.streambd.iptv.data.models.Channel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object OxooPortalHandler {

    private const val TAG = "OxooPortal"

    private val client = UnsafeOkHttpClient.getUnsafeOkHttpClient().newBuilder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    /**
     * Parses the portal URL with dual header strategy and fetches all channels grouped by category.
     * Example input URL: https://otapp.store/rest-api/v130?portal=oxoo&key=ottbangla@android&token=Basic YWRtaW46MTIzNA==
     */
    suspend fun fetchChannels(portalUrl: String): List<Channel> = withContext(Dispatchers.IO) {
        val channelsList = mutableListOf<Channel>()
        try {
            val uri = Uri.parse(portalUrl)
            val scheme = uri.scheme ?: "https"
            val authority = uri.authority ?: ""
            val path = uri.path?.removeSuffix("/") ?: ""
            val baseUrl = "$scheme://$authority$path"

            val headers = extractHeaders(uri)

            // `page=1` matches what the reference portal apps request; harmless
            // on servers that ignore it.
            val targetUrl = if (baseUrl.endsWith("/all_tv_channel_by_category", ignoreCase = true)) {
                "$baseUrl?page=1"
            } else {
                "$baseUrl/all_tv_channel_by_category?page=1"
            }

            val requestBuilder = Request.Builder().url(targetUrl)
            headers.forEach { (k, v) -> requestBuilder.addHeader(k, v) }
            val request = requestBuilder.build()

            val response = client.newCall(request).execute()
            if (!response.isSuccessful) {
                // Log WHY the portal refused — silent emptyList() made failures
                // undiagnosable (wrong/expired key, IP block, bad auth, …).
                android.util.Log.e(TAG, "Channel list request failed: HTTP ${response.code} — $targetUrl")
                return@withContext emptyList()
            }

            val body = response.body?.string()
            if (body.isNullOrBlank()) {
                android.util.Log.e(TAG, "Empty response body from $targetUrl")
                return@withContext emptyList()
            }

            // Some portals prepend a BOM or PHP warnings/notices before the JSON.
            // Prefer the clean body; fall back to the first '[' only when needed.
            val trimmedBody = body.trimStart('\uFEFF').trim()
            val jsonBody = if (trimmedBody.startsWith("[")) {
                trimmedBody
            } else {
                val jsonStartIndex = body.indexOf('[')
                if (jsonStartIndex == -1) {
                    android.util.Log.e(TAG, "No JSON array in response: ${body.take(200)}")
                    return@withContext emptyList()
                }
                body.substring(jsonStartIndex).trim()
            }

            val categoriesArray = try {
                JSONArray(jsonBody)
            } catch (je: Exception) {
                android.util.Log.e(TAG, "Malformed JSON (${je.message}): ${jsonBody.take(200)}")
                return@withContext emptyList()
            }
            for (i in 0 until categoriesArray.length()) {
                val categoryObj = categoriesArray.optJSONObject(i) ?: continue
                val categoryTitle = categoryObj.optString("title", "").takeIf { it.isNotBlank() } ?: ""
                val channelsArray = categoryObj.optJSONArray("channels") ?: continue

                for (j in 0 until channelsArray.length()) {
                    val channelObj = channelsArray.optJSONObject(j) ?: continue
                    val liveTvId = channelObj.optInt("live_tv_id", -1).takeIf { it != -1 }
                        ?: channelObj.optString("live_tv_id").toIntOrNull()
                    val tvName = channelObj.optString("tv_name", channelObj.optString("title", "Unknown Channel")).takeIf { it.isNotBlank() } ?: "Unknown Channel"
                    val streamUrl = channelObj.optString("stream_url", channelObj.optString("url", "")).trim()
                    val streamLabel = channelObj.optString("stream_label", "Default").takeIf { it.isNotBlank() } ?: "Default"
                    val logoUrl = channelObj.optString("thumbnail_url", channelObj.optString("poster_url", "")).takeIf { it.isNotBlank() } ?: ""

                    if (streamUrl.isNotBlank()) {
                        val initialSources = mapOf(streamLabel to streamUrl)
                        val portalQuery = uri.query ?: ""
                        val singleDetailsUrl = if (portalQuery.isNotBlank()) "$baseUrl/single_details?type=tv&$portalQuery" else "$baseUrl/single_details?type=tv"
                        val safeUserAgent = headers["User-Agent"] ?: "okhttp/4.9.0"
                        val streamHeaders = mapOf("User-Agent" to safeUserAgent)
                        channelsList.add(
                            Channel(
                                name = tvName,
                                url = streamUrl,
                                logo = logoUrl,
                                group = categoryTitle,
                                tokenId = liveTvId,
                                tokenUrl = singleDetailsUrl, // Kept as indicator for lazy additional source fetching with portal credentials
                                userAgent = safeUserAgent,
                                httpHeaders = streamHeaders,
                                sources = initialSources
                            )
                        )
                    }
                }
            }
            android.util.Log.i(TAG, "Parsed ${channelsList.size} channels from ${uri.authority}")
        } catch (e: Exception) {
            // Visible in logcat (tag: OxooPortal) instead of a silent empty list
            android.util.Log.e(TAG, "fetchChannels failed for $portalUrl", e)
            e.printStackTrace()
        }
        return@withContext channelsList
    }

    /**
     * Lazy loader that fetches additional sources (LQ, SD, HD) for a channel when selected/played.
     */
    suspend fun fetchAdditionalSources(channel: Channel): Map<String, String> = withContext(Dispatchers.IO) {
        val currentSources = channel.sources.toMutableMap()
        val channelId = channel.tokenId ?: return@withContext currentSources
        val baseSingleDetailsUrl = channel.tokenUrl ?: return@withContext currentSources

        try {
            val portalHeaders = try { extractHeaders(Uri.parse(baseSingleDetailsUrl)) } catch (e: Exception) { emptyMap() }
            val cleanBase = baseSingleDetailsUrl.substringBefore("?")
            val targetUrl = "$cleanBase?type=tv&id=$channelId"
            android.util.Log.i(TAG, "enrich request: $targetUrl (headers: ${portalHeaders.keys})")

            val requestBuilder = Request.Builder().url(targetUrl)
            portalHeaders.forEach { (k, v) -> requestBuilder.header(k, v) }
            val request = requestBuilder.build()

            val response = client.newCall(request).execute()
            if (!response.isSuccessful) {
                android.util.Log.e(TAG, "single_details request failed: HTTP ${response.code} — $targetUrl (channel id=$channelId)")
                return@withContext currentSources
            }

            val body = response.body?.string() ?: return@withContext currentSources
            if (!body.trim().startsWith("{")) {
                android.util.Log.w(TAG, "single_details body is not JSON object: ${body.take(120)}")
                return@withContext currentSources
            }

            val rootObj = JSONObject(body)
            val additionalArray = rootObj.optJSONArray("additional_media_source")
            if (additionalArray != null && additionalArray.length() > 0) {
                for (i in 0 until additionalArray.length()) {
                    val srcObj = additionalArray.optJSONObject(i) ?: continue
                    val label = srcObj.optString("label", "Server ${i + 2}").takeIf { it.isNotBlank() } ?: "Server ${i + 2}"
                    val url = srcObj.optString("url", srcObj.optString("stream_url", "")).trim()
                    if (url.isNotBlank() && !currentSources.containsValue(url)) {
                        currentSources[label] = url
                    }
                }
            }
            android.util.Log.i(TAG, "enrich done for id=$channelId: ${currentSources.size} sources total")
        } catch (e: Exception) {
            android.util.Log.e(TAG, "enrich failed for id=$channelId", e)
            e.printStackTrace()
        }
        return@withContext currentSources
    }

    private fun extractHeaders(uri: Uri): Map<String, String> {
        // Lenient parameter map: works for properly percent-encoded keys
        // (key=ott5%24%25%24…) AND for RAW ones pasted as-is (key=ott5$%$ff-…).
        // Android's Uri.getQueryParameter() percent-decodes with convertPlus=true
        // and throwOnFailure=false, so a raw key's invalid "%$" escape silently
        // becomes U+FFFD and a raw base64 token's '+' becomes a space — both
        // garble the api-key/authorization headers and make the portal answer
        // 401/403 (playlist shows zero channels).
        val params = queryParams(uri)

        val headers = mutableMapOf<String, String>()

        // Shortcut convenience check
        val apiKey = params["api-key"] ?: params["key"] ?: params["api_key"]
        if (apiKey != null) headers["api-key"] = apiKey

        val auth = params["authorization"] ?: params["token"] ?: params["auth"]
        if (auth != null) headers["authorization"] = auth

        val ua = params["user-agent"] ?: params["user_agent"] ?: "okhttp/4.9.0"
        headers["User-Agent"] = ua

        // Real Header support: add any other query parameter that isn't reserved
        val reservedParams = setOf(
            "portal", "type", "key", "api_key", "api-key", "token", "auth",
            "authorization", "user-agent", "user_agent", "url"
        )
        params.forEach { (paramName, value) ->
            if (value.isNotEmpty() && !reservedParams.contains(paramName.lowercase())) {
                headers[paramName] = value
            }
        }

        return headers
    }

    /**
     * Splits the raw (encoded) query of [uri] into name → value pairs with
     * lenient percent-decoding. The first occurrence of a name wins, matching
     * the documented behaviour of Uri.getQueryParameter().
     */
    private fun queryParams(uri: Uri): Map<String, String> {
        val query = uri.encodedQuery ?: return emptyMap()
        val params = LinkedHashMap<String, String>()
        for (pair in query.split('&')) {
            if (pair.isEmpty()) continue
            val eq = pair.indexOf('=')
            val name = if (eq < 0) pair else pair.substring(0, eq)
            val value = if (eq < 0) "" else pair.substring(eq + 1)
            params.putIfAbsent(lenientDecode(name), lenientDecode(value))
        }
        return params
    }

    /**
     * Percent-decodes only valid "%XX" escapes (assembling multi-byte UTF-8
     * sequences before decoding). Invalid escapes ("%$f"), a bare trailing
     * "%" and "+" are kept verbatim — that's what makes unencoded keys and
     * tokens survive round-trip.
     */
    private fun lenientDecode(s: String): String {
        if (s.indexOf('%') < 0) return s
        val out = StringBuilder(s.length)
        val bytes = java.io.ByteArrayOutputStream()
        fun flush() {
            if (bytes.size() > 0) {
                out.append(String(bytes.toByteArray(), Charsets.UTF_8))
                bytes.reset()
            }
        }
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '%' && i + 2 < s.length) {
                val h1 = Character.digit(s[i + 1], 16)
                val h2 = Character.digit(s[i + 2], 16)
                if (h1 >= 0 && h2 >= 0) {
                    bytes.write((h1 shl 4) or h2)
                    i += 3
                    continue
                }
            }
            flush()
            out.append(c)
            i++
        }
        flush()
        return out.toString()
    }
}
