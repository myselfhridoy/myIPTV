package com.streambd.iptv.data.repository

import com.streambd.iptv.data.api.RetrofitClient
import com.streambd.iptv.data.models.Channel
import com.streambd.iptv.data.models.LiveCategory
import com.streambd.iptv.utils.M3UParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

class LiveRepository {

    /** Legacy callers still receive an empty list on failure. UI callers can
     * opt in to exceptions so an error is not confused with a valid empty list. */
    suspend fun getLiveCategories(
        context: android.content.Context? = null,
        failOnError: Boolean = false
    ): List<LiveCategory> = withContext(Dispatchers.IO) {
        try {
            val url = com.streambd.iptv.utils.RemoteConfigManager.getIptvPlaylistUrl()
            val response = RetrofitClient.apiService.getLiveCategories(url)
            if (response.isNotEmpty()) {
                val playlists = response[0].playlists
                return@withContext playlists.map { (name, info) ->
                    LiveCategory(
                        name = name,
                        url = info.url,
                        logo = info.logo
                    )
                }
            }
            emptyList()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
            try {
                com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance().recordException(e)
            } catch (ce: Exception) {}
            if (failOnError) throw e
            emptyList()
        }
    }

    suspend fun getChannelsForCategory(
        context: android.content.Context,
        categoryUrl: String,
        failOnError: Boolean = false
    ): List<Channel> = withContext(Dispatchers.IO) {
        try {
            // Optional per-playlist headers / local file, stored as  url|Name=Value&…
            // (see PlaylistSpec). From here on `categoryUrl` is the PLAIN address.
            val spec = com.streambd.iptv.utils.PlaylistSpec.parse(categoryUrl)
            val categoryUrl = spec.url
            val uri = android.net.Uri.parse(categoryUrl)
            val portalType = uri.getQueryParameter("portal") ?: uri.getQueryParameter("type")
            if (portalType?.equals("oxoo", ignoreCase = true) == true) {
                return@withContext com.streambd.iptv.utils.OxooPortalHandler.fetchChannels(categoryUrl, failOnError = failOnError)
            }

            if (com.streambd.iptv.utils.YouTubeExtractor.isYouTubePlaylistUrl(categoryUrl)) {
                return@withContext com.streambd.iptv.utils.YouTubeExtractor.extractPlaylistChannels(categoryUrl)
            }

            if (categoryUrl.startsWith("myiptv://proxy")) {
                val targetUrl = uri.getQueryParameter("url") ?: throw IOException("Missing playlist URL")
                val arrayPath = uri.getQueryParameter("array_path") ?: ""
                val streamField = uri.getQueryParameter("stream_field") ?: "stream_name"
                val titleField = uri.getQueryParameter("title_field") ?: "title"
                val logoField = uri.getQueryParameter("logo_field") ?: "logo"
                val categoryField = uri.getQueryParameter("category_field") ?: "category"
                val prefix = uri.getQueryParameter("prefix") ?: ""
                val suffix = uri.getQueryParameter("suffix") ?: ""
                val headers = uri.getQueryParameter("headers") ?: ""
                
                val client = com.streambd.iptv.utils.UnsafeOkHttpClient.getUnsafeOkHttpClient().newBuilder()
                    .addInterceptor(com.streambd.iptv.data.api.DecryptionInterceptor())
                    .build()
                val requestBuilder = okhttp3.Request.Builder().url(targetUrl)
                
                if (headers.isNotEmpty()) {
                    headers.split("\r\n", "\n").forEach { line ->
                        val parts = line.split(":", limit = 2)
                        if (parts.size == 2) {
                            requestBuilder.addHeader(parts[0].trim(), parts[1].trim())
                        }
                    }
                }
                
                val request = requestBuilder.build()
                val body = client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) throw IOException("Playlist request failed (HTTP ${response.code})")
                    response.body?.string() ?: throw IOException("Playlist response had no body")
                }
                
                var rootElement: Any? = null
                if (body.trim().startsWith("[")) {
                    rootElement = org.json.JSONArray(body)
                } else if (body.trim().startsWith("{")) {
                    val obj = org.json.JSONObject(body)
                    if (arrayPath.isNotEmpty() && obj.has(arrayPath)) {
                        rootElement = obj.opt(arrayPath)
                    } else {
                        rootElement = obj
                    }
                }
                
                if (rootElement == null) throw IOException("Invalid playlist response")
                
                val channelList = mutableListOf<Channel>()
                extractChannelsRecursively(rootElement, "", streamField, titleField, logoField, categoryField, prefix, suffix, channelList)
                
                return@withContext channelList
            }

            // Fetch the M3U/JS content directly from the normal URL
            var m3uContent: String
            if (spec.isLocal) {
                // Local playlist chosen with the system file picker (content:// or file://)
                m3uContent = context.contentResolver
                    .openInputStream(android.net.Uri.parse(categoryUrl))
                    ?.bufferedReader()?.use { it.readText() }
                    ?: throw IOException("Cannot open playlist file")
            } else {
                val client = com.streambd.iptv.utils.UnsafeOkHttpClient.getUnsafeOkHttpClient()
                val reqBuilder = okhttp3.Request.Builder().url(categoryUrl)
                // header() (not addHeader) so a custom User-Agent REPLACES the default one.
                spec.headers.forEach { (name, value) -> reqBuilder.header(name, value) }
                m3uContent = client.newCall(reqBuilder.build()).execute().use { response ->
                    if (!response.isSuccessful) throw IOException("Playlist request failed (HTTP ${response.code})")
                    response.body?.string() ?: throw IOException("Playlist response had no body")
                }
            }
            
            // If the URL ends with .js OR the content explicitly starts with '// JS PLAYLIST'
            if (categoryUrl.endsWith(".js", ignoreCase = true) || m3uContent.trim().startsWith("// JS PLAYLIST", ignoreCase = true) || m3uContent.contains("generatePlaylist", ignoreCase = true)) {
                val jsResult = com.streambd.iptv.utils.QuickJsPlaylistParser.executeJsPlaylist(context, m3uContent, namespace = categoryUrl)
                when (jsResult) {
                    is com.streambd.iptv.utils.JsPlaylistResult.Success -> m3uContent = jsResult.m3u
                    is com.streambd.iptv.utils.JsPlaylistResult.Error -> throw IOException("Playlist script failed", jsResult.exception)
                    is com.streambd.iptv.utils.JsPlaylistResult.Empty -> return@withContext emptyList()
                }
            }
            
            // Decrypt manually since we are not using Retrofit here
            if (!m3uContent.trim().startsWith("#EXTM3U") && !m3uContent.trim().startsWith("{") && !m3uContent.trim().startsWith("[")) {
                m3uContent = com.streambd.iptv.utils.CryptoUtils.decryptJson(m3uContent)
            }
            
            // Parse using the provided M3UParser
            val channels = M3UParser.parsePlaylist(m3uContent)
            android.util.Log.d("LiveRepository", "Parsed ${channels.size} channels from $categoryUrl")
            if (channels.isNotEmpty()) {
                val first = channels.first()
                android.util.Log.d("LiveRepository",
                    "First channel: name=${first.name} url=${first.url.take(80)} " +
                    "drm=${first.drm} origin=${first.origin} referer=${first.httpReferer} " +
                    "headers=${first.httpHeaders?.keys}"
                )
            }
            channels
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
            try {
                com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance().recordException(e)
            } catch (ce: Exception) {}
            if (failOnError) throw e
            emptyList()
        }
    }

    private fun extractChannelsRecursively(
        element: Any?,
        currentCategory: String,
        streamField: String,
        titleField: String,
        logoField: String,
        categoryField: String,
        prefix: String,
        suffix: String,
        channelList: MutableList<Channel>
    ) {
        if (element is org.json.JSONArray) {
            for (i in 0 until element.length()) {
                extractChannelsRecursively(element.opt(i), currentCategory, streamField, titleField, logoField, categoryField, prefix, suffix, channelList)
            }
        } else if (element is org.json.JSONObject) {
            val hasDirectStream = element.has(streamField) || element.has("url") || element.has("stream_url") || element.has("link")
            val hasSourcesObj = element.has("sources") && element.opt("sources") is org.json.JSONObject
            
            if (hasDirectStream || hasSourcesObj) {
                val title = element.optString(titleField, element.optString("name", element.optString("title", element.optString("tv_name", "Unknown")))).takeIf { it.isNotBlank() } ?: "Unknown"
                val logo = M3UParser.extractBestLogo(element, logoField)
                val category = element.optString(categoryField, element.optString("group-title", element.optString("category", element.optString("group", currentCategory)))).takeIf { it.isNotBlank() } ?: currentCategory
                
                val sourcesMap = mutableMapOf<String, String>()
                if (hasSourcesObj) {
                    try {
                        val sObj = element.getJSONObject("sources")
                        sObj.keys().forEach { k ->
                            val sVal = sObj.optString(k, "").trim()
                            if (sVal.isNotEmpty()) {
                                sourcesMap[k] = if (streamField == "stream_name" && prefix.contains("channel=")) {
                                    "$prefix${java.net.URLEncoder.encode(sVal, "UTF-8")}$suffix"
                                } else {
                                    "$prefix$sVal$suffix"
                                }
                            }
                        }
                    } catch (e: Exception) {}
                }
                
                var stream = element.optString(streamField, element.optString("url", element.optString("stream_url", element.optString("link", "")))).trim()
                if (stream.isEmpty() && sourcesMap.isNotEmpty()) {
                    stream = sourcesMap.values.first()
                } else if (stream.isNotEmpty()) {
                    if (streamField == "stream_name" && prefix.contains("channel=")) {
                        stream = java.net.URLEncoder.encode(stream, "UTF-8")
                    }
                    stream = "$prefix$stream$suffix"
                }
                
                if (stream.isNotBlank()) {
                    channelList.add(Channel(
                        name = title,
                        url = stream,
                        logo = logo,
                        group = category,
                        sources = sourcesMap
                    ))
                }
            } else {
                val nextCategory = element.optString(categoryField, "").takeIf { it.isNotBlank() } ?: currentCategory
                val keys = element.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    extractChannelsRecursively(element.opt(key), nextCategory, streamField, titleField, logoField, categoryField, prefix, suffix, channelList)
                }
            }
        }
    }
}

