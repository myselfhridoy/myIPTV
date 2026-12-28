package com.streambd.iptv.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

/** One playable stream for a channel, coming from one user playlist. */
data class ChannelSource(
    val id: String,
    val streamUrl: String,
    val playlistName: String,
    val entryName: String
)

/**
 * One card in Live TV. The channels.json catalogue defines the cards;
 * every matching playlist entry becomes a [ChannelSource] on the card,
 * so a channel can carry many sources (multi-source channel).
 */
data class Channel(
    val id: String,
    val name: String,
    val group: String,
    val logo: String?,
    val keywords: List<String>,
    val sources: List<ChannelSource> = emptyList(),
    val resolution: String? = null
)

/** A user-added M3U playlist. Name is derived from the URL when unknown. */
data class PlaylistRef(
    val url: String,
    val name: String = playlistNameFromUrl(url)
)

fun playlistNameFromUrl(url: String): String {
    val clean = url.substringBefore('?').trimEnd('/')
    val last = clean.substringAfterLast('/').substringBeforeLast('.')
    if (last.isNotBlank() && !last.contains("://")) return last
    return runCatching { URL(url).host }.getOrDefault("Playlist").ifBlank { "Playlist" }
}

const val CHANNELS_URL = "https://myselfhridoy.github.io/streambd-libs/playlists/channels.json"
private const val PREFS = "streamplay"
private const val KEY_PLAYLIST_URL = "playlist_url" // legacy single playlist
private const val KEY_PLAYLIST_URLS = "playlist_urls"

fun savedPlaylists(context: Context): List<PlaylistRef> {
    val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    val stored = prefs.getString(KEY_PLAYLIST_URLS, null)
    val urls = if (!stored.isNullOrBlank()) {
        runCatching {
            val arr = JSONArray(stored)
            List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
        }.getOrDefault(emptyList())
    } else {
        // Migrate the old single-playlist preference.
        listOfNotNull(prefs.getString(KEY_PLAYLIST_URL, "")?.ifBlank { null })
    }
    return urls.distinct().map { PlaylistRef(it) }
}

fun savePlaylists(context: Context, playlists: List<PlaylistRef>) {
    val arr = JSONArray()
    playlists.map { it.url.trim() }.filter { it.isNotEmpty() }.distinct()
        .forEach { arr.put(it) }
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        .putString(KEY_PLAYLIST_URLS, arr.toString())
        .remove(KEY_PLAYLIST_URL)
        .apply()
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
                id = "cat-" + o.optString("id", i.toString()),
                name = o.optString("name").ifBlank { "Channel" },
                group = o.optString("group-title").ifBlank { "Other" },
                logo = o.optString("tvg-logo").ifBlank { null },
                keywords = if (kw == null) emptyList() else List(kw.length()) { kw.optString(it) },
                resolution = o.optString("resolution").ifBlank { null }
            ))
        }
    }
}

/** One raw entry from a user playlist, before it is matched to a card. */
data class PlaylistEntry(
    val name: String,
    val group: String,
    val logo: String?,
    val source: ChannelSource
)

suspend fun fetchPlaylist(ref: PlaylistRef): List<PlaylistEntry> = withContext(Dispatchers.IO) {
    parseM3u(fetchText(ref.url), ref)
}

/** Fetch all playlists in parallel; a failing playlist yields no entries. */
suspend fun fetchPlaylists(refs: List<PlaylistRef>): Map<String, List<PlaylistEntry>> =
    coroutineScope {
        refs.map { ref ->
            async { ref.url to runCatching { fetchPlaylist(ref) }.getOrDefault(emptyList()) }
        }.awaitAll().toMap()
    }

fun parseM3u(text: String, ref: PlaylistRef): List<PlaylistEntry> {
    val result = mutableListOf<PlaylistEntry>()
    var name = ""; var logo: String? = null; var group = ref.name
    for (raw in text.lineSequence()) {
        val line = raw.trim()
        when {
            line.startsWith("#EXTINF", true) -> {
                // Display name follows the first comma outside quoted
                // attributes; names themselves may contain commas.
                var inQuotes = false
                var split = -1
                for (i in line.indices) {
                    when (line[i]) {
                        '"' -> inQuotes = !inQuotes
                        ',' -> if (!inQuotes) { split = i; break }
                    }
                }
                name = if (split >= 0) line.substring(split + 1).trim()
                       else line.substringAfterLast(',').trim()
                logo = Regex("""tvg-logo="([^"]*)"""").find(line)?.groupValues?.get(1)?.ifBlank { null }
                group = Regex("""group-title="([^"]*)"""").find(line)?.groupValues?.get(1)
                    ?.ifBlank { ref.name } ?: ref.name
            }
            line.isNotEmpty() && !line.startsWith("#") -> {
                if (name.isNotEmpty()) {
                    result += PlaylistEntry(
                        name = name,
                        group = group,
                        logo = logo,
                        source = ChannelSource(
                            id = "${ref.url}#$name#${result.size}",
                            streamUrl = line,
                            playlistName = ref.name,
                            entryName = name
                        )
                    )
                    name = ""; logo = null; group = ref.name
                }
            }
        }
    }
    return result
}

private fun normalize(s: String): String =
    s.lowercase()
        .replace(Regex("""\b(hd|sd|fhd|uhd|4k)\b"""), " ")
        // Keep letters/marks/numbers in any script, so Bangla channel
        // names in a playlist still match and group instead of
        // normalizing to an empty key.
        .replace(Regex("""[^\p{L}\p{M}\p{N}]"""), "")

/**
 * Build the Live TV cards: catalogue channels first (one card each), with
 * every matching playlist entry attached as an extra source. Playlist
 * entries that match no catalogue channel are grouped by normalized name
 * into their own cards, also multi-source. Duplicate stream URLs on the
 * same card are kept once.
 */
fun mergeChannels(
    catalogue: List<Channel>,
    playlists: List<List<PlaylistEntry>>
): List<Channel> {
    val cards = catalogue.toMutableList()
    val sourcesByCard = HashMap<String, MutableList<ChannelSource>>()
    val seenUrlsByCard = HashMap<String, MutableSet<String>>()

    fun addSource(cardId: String, source: ChannelSource) {
        val seen = seenUrlsByCard.getOrPut(cardId) { mutableSetOf() }
        if (seen.add(source.streamUrl)) {
            sourcesByCard.getOrPut(cardId) { mutableListOf() } += source
        }
    }

    // normalized name/keyword -> catalogue card index (first claim wins)
    val catalogueByKey = HashMap<String, Int>()
    catalogue.forEachIndexed { index, ch ->
        (listOf(ch.name) + ch.keywords).forEach { key ->
            val normalized = normalize(key)
            if (normalized.isNotEmpty()) catalogueByKey.putIfAbsent(normalized, index)
        }
    }

    // normalized name -> index into cards, for unmatched playlist entries
    val extraByKey = HashMap<String, Int>()

    playlists.forEach { entries ->
        entries.forEach { entry ->
            val key = normalize(entry.name)
            val catalogueIndex = catalogueByKey[key]
            when {
                catalogueIndex != null ->
                    addSource(cards[catalogueIndex].id, entry.source)
                key.isNotEmpty() && extraByKey.containsKey(key) ->
                    addSource(cards[extraByKey.getValue(key)].id, entry.source)
                else -> {
                    val card = Channel(
                        id = "pl-$key-${cards.size}",
                        name = entry.name,
                        group = entry.group,
                        logo = entry.logo,
                        keywords = listOf(entry.name)
                    )
                    if (key.isNotEmpty()) extraByKey[key] = cards.size
                    cards += card
                    addSource(card.id, entry.source)
                }
            }
        }
    }

    return cards.map { card ->
        val sources = sourcesByCard[card.id].orEmpty()
        if (sources.isEmpty()) card else card.copy(sources = sources)
    }
}
