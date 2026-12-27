package com.streambd.iptv.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

data class Channel(
    val id: String,
    val name: String,
    val group: String,
    val logo: String?,
    val keywords: List<String>,
    val streamUrl: String? = null,
    val resolution: String? = null
)

const val CHANNELS_URL = "https://myselfhridoy.github.io/streambd-libs/playlists/channels.json"
private const val PREFS = "streamplay"
private const val KEY_PLAYLIST_URL = "playlist_url"

fun savedPlaylistUrl(context: Context): String =
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_PLAYLIST_URL, "") ?: ""

fun savePlaylistUrl(context: Context, url: String) {
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        .putString(KEY_PLAYLIST_URL, url.trim()).apply()
}

private fun fetchText(url: String): String {
    val conn = URL(url).openConnection() as HttpURLConnection
    conn.connectTimeout = 15000
    conn.readTimeout = 20000
    conn.setRequestProperty("User-Agent", "StreamPlay/6.0")
    try {
        if (conn.responseCode !in 200..299) throw IllegalStateException("HTTP ${conn.responseCode}")
        return conn.inputStream.bufferedReader().use { it.readText() }
    } finally { conn.disconnect() }
}

suspend fun fetchChannels(): List<Channel> = withContext(Dispatchers.IO) {
    val arr = JSONArray(fetchText(CHANNELS_URL))
    buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val kw = o.optJSONArray("keywords")
            add(Channel(
                id = o.optString("id", i.toString()),
                name = o.optString("name").ifBlank { "Channel" },
                group = o.optString("group-title").ifBlank { "Other" },
                logo = o.optString("tvg-logo").ifBlank { null },
                keywords = if (kw == null) emptyList() else List(kw.length()) { kw.optString(it) },
                resolution = o.optString("resolution").ifBlank { null }
            ))
        }
    }
}

suspend fun fetchPlaylist(url: String): List<Channel> = withContext(Dispatchers.IO) {
    parseM3u(fetchText(url))
}

fun parseM3u(text: String): List<Channel> {
    val result = mutableListOf<Channel>()
    var name = ""; var logo: String? = null; var group = "My Playlist"
    for (raw in text.lineSequence()) {
        val line = raw.trim()
        when {
            line.startsWith("#EXTINF", true) -> {
                name = line.substringAfterLast(',').trim()
                logo = Regex("""tvg-logo="([^"]*)"""").find(line)?.groupValues?.get(1)?.ifBlank { null }
                group = Regex("""group-title="([^"]*)"""").find(line)?.groupValues?.get(1)?.ifBlank { "My Playlist" } ?: "My Playlist"
            }
            line.isNotEmpty() && !line.startsWith("#") -> {
                if (name.isNotEmpty()) {
                    result += Channel("pl-${result.size}", name, group, logo, listOf(name), streamUrl = line)
                    name = ""; logo = null; group = "My Playlist"
                }
            }
        }
    }
    return result
}

private fun normalize(s: String): String =
    s.lowercase().replace(Regex("[^a-z0-9]"), "")

/** Attach playlist stream URLs to catalogue channels by name/keyword match;
 *  unmatched playlist entries are appended so they stay playable. */
fun mergeChannels(catalogue: List<Channel>, playlist: List<Channel>): List<Channel> {
    if (playlist.isEmpty()) return catalogue
    val byKey = HashMap<String, Channel>()
    playlist.forEach { byKey.putIfAbsent(normalize(it.name), it) }
    val used = mutableSetOf<String>()
    val merged = catalogue.map { ch ->
        val keys = listOf(ch.name) + ch.keywords
        val match = keys.firstNotNullOfOrNull { byKey[normalize(it)] }
        if (match != null) { used += match.id; ch.copy(streamUrl = match.streamUrl) } else ch
    }
    return merged + playlist.filter { it.id !in used }
}
