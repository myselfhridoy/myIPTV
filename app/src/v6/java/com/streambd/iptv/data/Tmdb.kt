package com.streambd.iptv.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * TMDB data layer. The API key is the user's own: entered in My Stuff,
 * persisted in SharedPreferences, and sent at runtime. No key is
 * hardcoded or shipped with the app.
 */

data class MediaItem(
    val id: Int,
    val mediaType: String, // "movie" or "tv"
    val title: String,
    val overview: String,
    val posterPath: String?,
    val backdropPath: String?,
    val rating: Double,
    val year: String,
    val genreIds: List<Int> = emptyList()
) {
    val key: String get() = "$mediaType-$id"
    val posterUrl: String? get() = posterPath?.let { "https://image.tmdb.org/t/p/w342$it" }
    val backdropUrl: String? get() = backdropPath?.let { "https://image.tmdb.org/t/p/w780$it" }
    val typeLabel: String get() = if (mediaType == "tv") "Series" else "Movie"
}

data class MediaDetail(
    val item: MediaItem,
    val genres: List<String>,
    val runtimeText: String?
)

private const val PREFS = "streamplay"
private const val KEY_TMDB_API_KEY = "tmdb_api_key"
private const val KEY_MY_LIST = "my_list"
private const val TMDB_BASE = "https://api.themoviedb.org/3"

fun savedTmdbApiKey(context: Context): String =
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getString(KEY_TMDB_API_KEY, "")?.trim().orEmpty()

fun saveTmdbApiKey(context: Context, key: String) {
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        .putString(KEY_TMDB_API_KEY, key.trim())
        .apply()
}

// ---- My List (persisted) ---------------------------------------------------

fun savedMyList(context: Context): List<MediaItem> {
    val stored = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getString(KEY_MY_LIST, null)
    if (stored.isNullOrBlank()) return emptyList()
    return runCatching {
        val arr = JSONArray(stored)
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    MediaItem(
                        id = o.optInt("id"),
                        mediaType = o.optString("mediaType", "movie"),
                        title = o.optString("title"),
                        overview = o.optString("overview"),
                        posterPath = o.optString("posterPath").ifBlank { null },
                        backdropPath = o.optString("backdropPath").ifBlank { null },
                        rating = o.optDouble("rating", 0.0),
                        year = o.optString("year")
                    )
                )
            }
        }
    }.getOrDefault(emptyList())
}

fun saveMyList(context: Context, items: List<MediaItem>) {
    val arr = JSONArray()
    items.forEach { item ->
        arr.put(
            JSONObject()
                .put("id", item.id)
                .put("mediaType", item.mediaType)
                .put("title", item.title)
                .put("overview", item.overview)
                .put("posterPath", item.posterPath ?: "")
                .put("backdropPath", item.backdropPath ?: "")
                .put("rating", item.rating)
                .put("year", item.year)
        )
    }
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        .putString(KEY_MY_LIST, arr.toString())
        .apply()
}

// ---- TMDB API ---------------------------------------------------------------

private fun fetchJson(url: String): JSONObject {
    val conn = URL(url).openConnection() as HttpURLConnection
    conn.connectTimeout = 15000
    conn.readTimeout = 20000
    conn.setRequestProperty("User-Agent", "StreamPlay/6.0")
    conn.setRequestProperty("Accept", "application/json")
    try {
        when (conn.responseCode) {
            in 200..299 ->
                return JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            401 -> throw IllegalStateException(
                "TMDB API key ঠিক নেই (401)। My Stuff-এ key যাচাই করো।"
            )
            404 -> throw IllegalStateException("TMDB-তে পাওয়া যায়নি (404)।")
            else -> throw IllegalStateException("TMDB error: HTTP ${conn.responseCode}")
        }
    } finally { conn.disconnect() }
}

private fun parseItem(o: JSONObject, fallbackType: String): MediaItem? {
    val mediaType = o.optString("media_type", fallbackType)
    if (mediaType != "movie" && mediaType != "tv") return null // skip people etc.
    val date = o.optString("release_date").ifBlank { o.optString("first_air_date") }
    val genres = o.optJSONArray("genre_ids")
    return MediaItem(
        id = o.optInt("id"),
        mediaType = mediaType,
        title = o.optString("title").ifBlank { o.optString("name") }
            .ifBlank { "Untitled" },
        overview = o.optString("overview"),
        posterPath = o.optString("poster_path").ifBlank { null },
        backdropPath = o.optString("backdrop_path").ifBlank { null },
        rating = o.optDouble("vote_average", 0.0),
        year = date.take(4),
        genreIds = if (genres == null) emptyList()
        else List(genres.length()) { genres.optInt(it) }
    )
}

private fun parseResults(json: JSONObject, fallbackType: String): List<MediaItem> {
    val results = json.optJSONArray("results") ?: return emptyList()
    return buildList {
        for (i in 0 until results.length()) {
            val o = results.optJSONObject(i) ?: continue
            parseItem(o, fallbackType)?.let { add(it) }
        }
    }
}

private fun apiUrl(path: String, apiKey: String, extra: String = ""): String =
    "$TMDB_BASE$path?api_key=${URLEncoder.encode(apiKey, "UTF-8")}$extra"

/** Trending movies + trending series, fetched in parallel. */
suspend fun fetchTrending(apiKey: String): Pair<List<MediaItem>, List<MediaItem>> =
    coroutineScope {
        val movies = async(Dispatchers.IO) {
            parseResults(fetchJson(apiUrl("/trending/movie/week", apiKey)), "movie")
        }
        val series = async(Dispatchers.IO) {
            parseResults(fetchJson(apiUrl("/trending/tv/week", apiKey)), "tv")
        }
        movies.await() to series.await()
    }

suspend fun searchTmdb(apiKey: String, query: String): List<MediaItem> =
    withContext(Dispatchers.IO) {
        val q = URLEncoder.encode(query, "UTF-8")
        parseResults(
            fetchJson(apiUrl("/search/multi", apiKey, "&query=$q&include_adult=false")),
            "movie"
        )
    }

suspend fun fetchMediaDetail(apiKey: String, item: MediaItem): MediaDetail =
    withContext(Dispatchers.IO) {
        val o = fetchJson(apiUrl("/${item.mediaType}/${item.id}", apiKey))
        val parsed = parseItem(o, item.mediaType) ?: item
        val genreArr = o.optJSONArray("genres")
        val genres = if (genreArr == null) emptyList() else buildList {
            for (i in 0 until genreArr.length()) {
                genreArr.optJSONObject(i)?.optString("name")
                    ?.takeIf { it.isNotBlank() }?.let { add(it) }
            }
        }
        val runtimeText = if (item.mediaType == "tv") {
            val seasons = o.optInt("number_of_seasons", 0)
            val episodes = o.optInt("number_of_episodes", 0)
            when {
                seasons > 0 && episodes > 0 -> "$seasons season • $episodes episode"
                seasons > 0 -> "$seasons season"
                else -> null
            }
        } else {
            val runtime = o.optInt("runtime", 0)
            if (runtime > 0) "${runtime / 60}h ${runtime % 60}m" else null
        }
        MediaDetail(
            item = parsed.copy(
                // Detail payload has no genre_ids; keep the list item's.
                genreIds = item.genreIds,
                overview = parsed.overview.ifBlank { item.overview }
            ),
            genres = genres,
            runtimeText = runtimeText
        )
    }
