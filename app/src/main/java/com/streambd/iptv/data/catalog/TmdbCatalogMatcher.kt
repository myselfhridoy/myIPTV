package com.streambd.iptv.data.catalog

import android.content.Context
import android.util.Log
import com.google.gson.Gson
import com.streambd.iptv.data.api.RetrofitClient
import com.streambd.iptv.data.models.TmdbMedia
import com.streambd.iptv.utils.RemoteConfigManager
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.util.Locale

/**
 * Matches catalog items (title strings from provider sites) to TMDB entries.
 *
 * - search/multi per item, scored by title similarity + type + year
 * - matched TmdbMedia objects are cached persistently (30 days),
 *   negative results cached 7 days, so repeated loads cost ~0 API calls
 * - items below the score threshold or without a poster are dropped
 *   (a poster-less item can't be shown and a wrong match is worse than none)
 */
object TmdbCatalogMatcher {
    private const val TAG = "TmdbCatalogMatcher"
    private const val PREFS = "catalog_tmdb_matches"
    private const val POS_TTL_MS = 30L * 24 * 3600 * 1000
    private const val NEG_TTL_MS = 7L * 24 * 3600 * 1000
    private const val MATCH_THRESHOLD = 75
    private const val SEARCH_DELAY_MS = 120L
    private const val MAX_SEARCHES_PER_LOAD = 60

    private val gson = Gson()

    suspend fun matchItems(
        context: Context,
        items: List<CatalogManager.CatalogItem>,
        maxSearches: Int = MAX_SEARCHES_PER_LOAD,
        delayMs: Long = SEARCH_DELAY_MS
    ): List<Pair<CatalogManager.CatalogItem, TmdbMedia>> {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val api = RetrofitClient.tmdbApiService
        val apiKey = RemoteConfigManager.getTmdbApiKey()
        val out = mutableListOf<Pair<CatalogManager.CatalogItem, TmdbMedia>>()
        val now = System.currentTimeMillis()

        var searchesThisLoad = 0
        // Avoid duplicate TMDB searches for identical titles within one load
        val searchedThisLoad = HashSet<String>()

        for (item in items) {
            val cacheKey = cacheKey(item)

            // 1. Persistent cache hit?
            val cachedRaw = prefs.getString(cacheKey, null)
            if (cachedRaw != null) {
                try {
                    val c = JSONObject(cachedRaw)
                    val ts = c.optLong("ts", 0)
                    if (c.optBoolean("neg", false)) {
                        if (now - ts < NEG_TTL_MS) continue // known-unmatchable, skip
                    } else {
                        val mediaJson = c.optString("media", "")
                        if (mediaJson.isNotBlank() && now - ts < POS_TTL_MS) {
                            val media = gson.fromJson(mediaJson, TmdbMedia::class.java)
                            if (media != null && media.poster_path != null) {
                                out += item to media
                                continue
                            }
                        }
                    }
                } catch (e: Exception) { /* corrupted entry — re-search below */ }
            }

            // 2. Budget guard (items past the budget are NOT negative-cached,
            // so they get matched on a later load — progressive fill-in)
            if (searchesThisLoad >= maxSearches) {
                Log.d(TAG, "Search budget reached; ${items.size - out.size} items skipped this load")
                break
            }

            // 3. Live TMDB search
            val queryTitles = listOfNotNull(item.originalTitle, item.title)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()

            var best: TmdbMedia? = null
            var bestScore = 0

            for (q in queryTitles) {
                val qKey = q.lowercase(Locale.US)
                if (qKey in searchedThisLoad) continue
                searchedThisLoad.add(qKey)
                searchesThisLoad++
                try {
                    val resp = api.searchMulti(apiKey, q)
                    for (r in resp.results) {
                        if (r.media_type == "person" || r.adult == true) continue
                        val s = score(item, r)
                        if (s > bestScore) {
                            bestScore = s
                            best = r
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "TMDB search failed for '$q': ${e.message}")
                }
                if (bestScore >= 120) break // perfect match (exact + type + year)
                if (searchesThisLoad < maxSearches) delay(delayMs)
            }

            val usable = best != null && bestScore >= MATCH_THRESHOLD && best.poster_path != null
            // 4. Cache the outcome (positive or negative)
            try {
                val obj = JSONObject()
                    .put("ts", System.currentTimeMillis())
                if (usable) {
                    obj.put("media", gson.toJson(best))
                } else {
                    obj.put("neg", true)
                }
                prefs.edit().putString(cacheKey, obj.toString()).apply()
            } catch (e: Exception) { /* non-fatal */ }

            if (usable) out += item to best!!
        }

        return out
    }

    /**
     * Zero-network fast path: only resolves items whose persistent match
     * cache is still fresh. Used when the merged raw snapshot is replayed
     * (re-opens of the Movies screen within the cache window).
     */
    fun matchFromCacheOnly(context: Context, items: List<CatalogManager.CatalogItem>): List<Pair<CatalogManager.CatalogItem, TmdbMedia>> {
        val out = mutableListOf<Pair<CatalogManager.CatalogItem, TmdbMedia>>()
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        for (item in items) {
            val cachedRaw = prefs.getString(cacheKey(item), null) ?: continue
            try {
                val c = JSONObject(cachedRaw)
                if (c.optBoolean("neg", false)) continue
                if (now - c.optLong("ts", 0) >= POS_TTL_MS) continue
                val mediaJson = c.optString("media", "")
                if (mediaJson.isBlank()) continue
                val media = gson.fromJson(mediaJson, TmdbMedia::class.java)
                if (media != null && media.poster_path != null) out += item to media
            } catch (e: Exception) { /* skip */ }
        }
        return out
    }

    private fun cacheKey(item: CatalogManager.CatalogItem): String {
        val base = item.providerKey + "|" + item.title.lowercase(Locale.US).trim() + "|" + (item.year ?: 0)
        // Keep pref keys short + filesystem-safe
        return base.hashCode().toString(16) + "_" + Integer.toHexString(base.hashCode() * 31)
    }

    // ─────────────────────────── scoring ───────────────────────────

    private fun score(item: CatalogManager.CatalogItem, r: TmdbMedia): Int {
        val itemYear = item.year
            ?: Regex("""\((\d{4})\)""").find(item.title)?.groupValues?.get(1)?.toIntOrNull()
        return CatalogParser.scoreMatch(
            providerTitle = item.title,
            originalTitle = item.originalTitle,
            providerYear = itemYear,
            providerType = item.typeHint,
            tmdbTitle = r.title ?: r.name ?: r.original_title ?: r.original_name ?: "",
            tmdbType = r.media_type ?: "",
            tmdbYear = (r.release_date ?: r.first_air_date)?.take(4)?.toIntOrNull()
        )
    }
}