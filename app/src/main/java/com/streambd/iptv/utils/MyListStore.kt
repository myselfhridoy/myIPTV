package com.streambd.iptv.utils

import android.content.Context
import com.streambd.iptv.data.models.TmdbMedia
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Real, persisted "My List" (and Rate marks) for TMDB titles.
 *
 * Stored in SharedPreferences as a JSON array with just enough fields to
 * rebuild a [TmdbMedia] card and reopen Details. Every toggle in the app
 * (Home hero, Movies hero, Details) goes through here, and the More tab
 * rail reads [items] — nothing is a local-only fake toggle any more.
 */
object MyListStore {
    private const val PREFS = "streambd_my_list"
    private const val KEY_ITEMS = "items_json"
    private const val KEY_RATED = "rated_ids"

    private val _items = MutableStateFlow<List<TmdbMedia>>(emptyList())
    val items: StateFlow<List<TmdbMedia>> = _items.asStateFlow()

    private val _ratedIds = MutableStateFlow<Set<Int>>(emptySet())
    val ratedIds: StateFlow<Set<Int>> = _ratedIds.asStateFlow()

    @Volatile private var loaded = false

    @Synchronized
    fun ensureLoaded(context: Context) {
        if (loaded) return
        loaded = true
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _items.value = runCatching {
            val raw = prefs.getString(KEY_ITEMS, null) ?: return@runCatching emptyList()
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val o = array.optJSONObject(i) ?: continue
                    add(
                        TmdbMedia(
                            id = o.optInt("id"),
                            title = o.optString("title").ifBlank { null },
                            name = o.optString("name").ifBlank { null },
                            overview = o.optString("overview").ifBlank { null },
                            poster_path = o.optString("poster_path").ifBlank { null },
                            backdrop_path = o.optString("backdrop_path").ifBlank { null },
                            media_type = o.optString("media_type").ifBlank { null },
                            release_date = o.optString("release_date").ifBlank { null },
                            first_air_date = o.optString("first_air_date").ifBlank { null },
                            vote_average = if (o.has("vote_average")) o.optDouble("vote_average") else null,
                            jw_poster = o.optString("jw_poster").ifBlank { null }
                        )
                    )
                }
            }.filter { it.id != 0 }
        }.getOrDefault(emptyList())
        _ratedIds.value = prefs.getStringSet(KEY_RATED, emptySet())
            .orEmpty().mapNotNull { it.toIntOrNull() }.toSet()
    }

    fun contains(media: TmdbMedia): Boolean =
        _items.value.any { it.id == media.id && it.isMovie == media.isMovie }

    /** Adds the title if absent, removes it if present. Returns the new state. */
    @Synchronized
    fun toggle(context: Context, media: TmdbMedia): Boolean {
        ensureLoaded(context)
        val exists = contains(media)
        _items.value = if (exists) {
            _items.value.filterNot { it.id == media.id && it.isMovie == media.isMovie }
        } else {
            listOf(media) + _items.value
        }
        persist(context)
        return !exists
    }

    @Synchronized
    fun toggleRated(context: Context, media: TmdbMedia): Boolean {
        ensureLoaded(context)
        val exists = media.id in _ratedIds.value
        _ratedIds.value = if (exists) _ratedIds.value - media.id else _ratedIds.value + media.id
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_RATED, _ratedIds.value.map { it.toString() }.toSet())
            .apply()
        return !exists
    }

    private fun persist(context: Context) {
        val array = JSONArray()
        _items.value.forEach { media ->
            array.put(
                JSONObject()
                    .put("id", media.id)
                    .put("title", media.title ?: "")
                    .put("name", media.name ?: "")
                    .put("overview", media.overview ?: "")
                    .put("poster_path", media.poster_path ?: "")
                    .put("backdrop_path", media.backdrop_path ?: "")
                    .put("media_type", media.media_type ?: if (media.isMovie) "movie" else "tv")
                    .put("release_date", media.release_date ?: "")
                    .put("first_air_date", media.first_air_date ?: "")
                    .apply { media.vote_average?.let { put("vote_average", it) } }
                    .put("jw_poster", media.jw_poster ?: "")
            )
        }
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_ITEMS, array.toString()).apply()
    }
}
