package com.streambd.iptv.data.catalog

import android.content.Context
import android.util.Log
import com.google.gson.Gson
import com.streambd.iptv.data.models.TmdbMedia
import com.streambd.iptv.data.models.Addon
import com.streambd.iptv.utils.QuickJsCatalogParser
import com.streambd.iptv.utils.RemoteConfigManager
import com.streambd.iptv.utils.await
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

/**
 * Catalog aggregation layer ("other providers" rows on the Movies screen).
 *
 * Pipeline:
 *   1. Collect raw items from BUILT-IN providers (Netflix Top 10) and
 *      optional JS catalog addons (registry-driven, like VOD addons).
 *   2. Match every item to TMDB by title (TmdbCatalogMatcher, cached).
 *   3. Group matched items into rows — clicking a poster uses the existing
 *      TMDB details + VOD addon flow, unchanged.
 *
 * Only catalog METADATA (titles/posters) comes from providers; streams still
 * come from the user's own VOD addons via TMDB id.
 */
object CatalogManager {
    private const val TAG = "CatalogManager"

    /** Raw item cache lifetime (prefs). */
    private const val RAW_CACHE_TTL_MS = 6L * 3600 * 1000L // 6 hours

    private const val PREFS_NAME = "catalog_prefs"
    private const val KEY_NETFLIX = "netflix_top10_cache"
    private const val KEY_MERGED_SNAPSHOT = "merged_catalog_snapshot"

    private const val BROWSER_UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(25, java.util.concurrent.TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val gson = Gson()

    /** In-memory dedup so re-opening the Movies screen doesn't re-fetch. */
    private val recentLoadAt = java.util.concurrent.atomic.AtomicLong(0)

    // ─────────────────────────── models ───────────────────────────

    data class CatalogItem(
        val title: String,
        val originalTitle: String? = null,
        val year: Int? = null,
        val typeHint: String? = null,      // "movie" | "tv" | null
        val providerKey: String,           // e.g. "netflix_top10", registry addon id
        val providerName: String,          // display name, e.g. "Netflix"
        val sectionKey: String = "main",
        val sectionName: String = "",      // row title, e.g. "Top 10"
        val genres: List<String> = emptyList() // JustWatch genre names, for genre rails
    )

    data class CatalogRow(
        val key: String,                   // unique: providerKey + sectionKey
        val title: String,                 // row title shown above the shelf
        val group: String,                 // filter chip group = provider name
        val items: List<TmdbMedia>,        // rail shelf (capped for memory)
        val fullItems: List<TmdbMedia> = items // uncapped list for the "See All" grid
    )

    // ─────────────────────────── entry point ───────────────────────────

    /**
     * Loads all provider catalog rows. Call from a coroutine; safe to call
     * repeatedly (internal throttling + caches).
     */
    suspend fun loadCatalogRows(context: Context): List<CatalogRow> = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext

        // Collect raw items from all sources in parallel.
        // If everything loaded in the last 6h, reuse the merged snapshot
        // (cheap + instant re-opens; TMDB match cache still applies on top).
        val snapJson = readMergedSnapshot(appContext)
        if (snapJson != null) return@withContext rowsFromSnapshot(appContext, snapJson)

        val netflixD = async { runCatching { netflixTop10Items(appContext) }.getOrDefault(emptyList()) }
        val jsD = async { runCatching { jsCatalogAddonItems(appContext) }.getOrDefault(emptyList()) }

        val items = mutableListOf<CatalogItem>()
        items += netflixD.await()
        items += jsD.await()

        if (items.isEmpty()) {
            Log.d(TAG, "No catalog items from any source")
            return@withContext emptyList<CatalogRow>()
        }
        Log.d(TAG, "Raw catalog items: ${items.size}")

        // Cache the merged raw snapshot for fast re-opens
        writeMergedSnapshot(appContext, items)

        // TMDB match (persistent cache; only uncached items hit the API)
        val matched = TmdbCatalogMatcher.matchItems(appContext, items)
        Log.d(TAG, "TMDB matched: ${matched.size}/${items.size}")

        groupRows(matched)
    }

    /** Throttle helper for UI callers: true if a load happened <10 min ago. */
    fun wasLoadedRecently(): Boolean =
        System.currentTimeMillis() - recentLoadAt.get() < 10 * 60 * 1000L

    fun markLoaded() { recentLoadAt.set(System.currentTimeMillis()) }

    // ─────────────────────────── merged raw snapshot ───────────────────────────

    private fun readMergedSnapshot(context: Context): String? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val json = prefs.getString(KEY_MERGED_SNAPSHOT, null) ?: return null
        return try {
            val obj = JSONObject(json)
            if (System.currentTimeMillis() - obj.optLong("ts", 0) < RAW_CACHE_TTL_MS) json else null
        } catch (e: Exception) { null }
    }

    private fun writeMergedSnapshot(context: Context, items: List<CatalogItem>) {
        try {
            val arr = JSONArray()
            items.forEach { item ->
                arr.put(JSONObject().apply {
                    put("title", item.title)
                    if (item.originalTitle != null) put("originalTitle", item.originalTitle)
                    if (item.year != null) put("year", item.year)
                    if (item.typeHint != null) put("typeHint", item.typeHint)
                    put("providerKey", item.providerKey)
                    put("providerName", item.providerName)
                    put("sectionKey", item.sectionKey)
                    put("sectionName", item.sectionName)
                })
            }
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putString(KEY_MERGED_SNAPSHOT, JSONObject().put("ts", System.currentTimeMillis()).put("items", arr).toString())
                .apply()
        } catch (e: Exception) { /* non-fatal */ }
    }

    private fun rowsFromSnapshot(context: Context, json: String): List<CatalogRow> {
        val items = try {
            val arr = JSONObject(json).optJSONArray("items") ?: JSONArray()
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val title = o.optString("title", "")
                if (title.isBlank()) return@mapNotNull null
                CatalogItem(
                    title = title,
                    originalTitle = o.optString("originalTitle", "").ifBlank { null },
                    year = o.optInt("year", 0).takeIf { it > 0 },
                    typeHint = o.optString("typeHint", "").ifBlank { null },
                    providerKey = o.optString("providerKey", "unknown"),
                    providerName = o.optString("providerName", "Provider"),
                    sectionKey = o.optString("sectionKey", "main").ifBlank { "main" },
                    sectionName = o.optString("sectionName", "")
                )
            }
        } catch (e: Exception) { emptyList<CatalogItem>() }
        // Fast path: reuse the persistent TMDB-match cache only (no network)
        return groupRows(TmdbCatalogMatcher.matchFromCacheOnly(context, items))
    }

    /** Groups matched (item → TmdbMedia) pairs into shelf rows. */
    internal fun groupRows(matched: List<Pair<CatalogItem, TmdbMedia>>): List<CatalogRow> {
        val rowOrder = mutableListOf<String>()
        val sections = LinkedHashMap<String, MutableMap<String, MutableList<TmdbMedia>>>()
        val meta = LinkedHashMap<String, CatalogItem>()
        val seenIds = HashMap<String, MutableSet<Int>>()

        for ((item, media) in matched) {
            val rowKey = item.providerKey
            val secKey = item.sectionKey.ifBlank { "main" }
            if (!sections.containsKey(rowKey)) {
                sections[rowKey] = LinkedHashMap()
                rowOrder += rowKey
            }
            val secMap = sections[rowKey]!!
            if (!secMap.containsKey(secKey)) {
                secMap[secKey] = mutableListOf()
                seenIds[rowKey + "|" + secKey] = HashSet()
                meta[rowKey + "|" + secKey] = item
            }
            val list = secMap[secKey]!!
            if (list.size >= 25) continue // sane cap per shelf
            if (media.id in seenIds[rowKey + "|" + secKey]!!) continue
            seenIds[rowKey + "|" + secKey]!!.add(media.id)
            list.add(media)
        }

        val rows = mutableListOf<CatalogRow>()
        for (rowKey in rowOrder) {
            val secMap = sections[rowKey] ?: continue
            for ((secKey, medias) in secMap) {
                if (medias.isEmpty()) continue
                val rep = meta[rowKey + "|" + secKey] ?: continue
                rows.add(
                    CatalogRow(
                        key = rowKey + "_" + secKey,
                        title = rep.sectionName.ifBlank { rep.providerName },
                        group = rep.providerName,
                        items = medias
                    )
                )
            }
        }
        return rows
    }

    // ─────────────────────────── built-in: Netflix Top 10 ───────────────────────────

    private suspend fun netflixTop10Items(context: Context): List<CatalogItem> {
        // 1. Prefs cache
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cachedJson = prefs.getString(KEY_NETFLIX, null)
        if (cachedJson != null) {
            try {
                val obj = JSONObject(cachedJson)
                val ts = obj.optLong("ts", 0)
                if (System.currentTimeMillis() - ts < RAW_CACHE_TTL_MS) {
                    val arr = obj.optJSONArray("items") ?: JSONArray()
                    val out = mutableListOf<CatalogItem>()
                    for (i in 0 until arr.length()) {
                        val t = arr.optString(i, "")
                        if (t.isNotBlank()) out.add(newNetflixItem(t))
                    }
                    if (out.isNotEmpty()) return out
                }
            } catch (e: Exception) { /* fall through to fetch */ }
        }

        // 2. Fetch + parse the public Tudum Top 10 page
        val html = fetchHtml("https://www.netflix.com/tudum/top10")
        if (html == null) return cachedItemsOrEmpty(prefs)
        return netflixItemsFromHtml(html, prefs)
    }

    private suspend fun fetchHtml(url: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", BROWSER_UA)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "en-US,en;q=0.9")
                .build()
            client.newCall(req).await().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else {
                    Log.w(TAG, "Catalog fetch HTTP ${resp.code}: $url")
                    null
                }
            }
        }.getOrElse {
            Log.w(TAG, "Catalog fetch failed ($url): ${it.message}")
            null
        }
    }

    private suspend fun netflixItemsFromHtml(html: String, prefs: android.content.SharedPreferences): List<CatalogItem> {
        val names = parseNetflixTop10Names(html)
        if (names.isEmpty()) {
            Log.w(TAG, "Netflix top10 parse found 0 names (page layout changed?)")
            return cachedItemsOrEmpty(prefs)
        }

        // 3. Cache
        val arr = JSONArray(names)
        prefs.edit().putString(KEY_NETFLIX, JSONObject().put("ts", System.currentTimeMillis()).put("items", arr).toString()).apply()

        return names.map { newNetflixItem(it) }
    }

    private fun cachedItemsOrEmpty(prefs: android.content.SharedPreferences): List<CatalogItem> {
        return try {
            val cachedJson = prefs.getString(KEY_NETFLIX, null) ?: return emptyList()
            val obj = JSONObject(cachedJson)
            val arr = obj.optJSONArray("items") ?: return emptyList()
            (0 until arr.length()).mapNotNull { i ->
                arr.optString(i, "").takeIf { it.isNotBlank() }?.let { newNetflixItem(it) }
            }
        } catch (e: Exception) { emptyList() }
    }

    private fun newNetflixItem(title: String) = CatalogItem(
        title = title,
        typeHint = "movie",
        providerKey = "netflix_top10",
        providerName = "Netflix",
        sectionKey = "top10",
        sectionName = "Netflix Top 10"
    )

    /**
     * Parses the SSR Top 10 table. Row markup looks like:
     *   <td class="title" ...><span class="rank">01</span><img .../><button>Show Name</button></td>
     */
    internal fun parseNetflixTop10Names(html: String): List<String> = CatalogParser.parseNetflixTop10Names(html)

    // ─────────────────────────── JS catalog addons ───────────────────────────

    /**
     * Runs remote catalog addons (registry at RemoteConfigManager.getCatalogRegistryUrl()).
     * Registry format is the SAME as the VOD addon registry: [{"id","name","url","enabled"}].
     * Each addon JS defines generateCatalog(ctx) and returns sb.catalog([...]).
     */
    private suspend fun jsCatalogAddonItems(context: Context): List<CatalogItem> {
        val registryUrl = try { RemoteConfigManager.getCatalogRegistryUrl() } catch (e: Exception) { "" }
        if (registryUrl.isBlank()) return emptyList()

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        // Registry fetch (cached 6h in prefs)
        val registryJson = prefs.getString("catalog_registry_cache", null)?.let { cached ->
            try {
                val obj = JSONObject(cached)
                if (System.currentTimeMillis() - obj.optLong("ts", 0) < RAW_CACHE_TTL_MS) obj.optString("data", "") else null
            } catch (e: Exception) { null }
        } ?: run {
            val fetched = withContext(Dispatchers.IO) {
                runCatching {
                    val req = Request.Builder().url(registryUrl).build()
                    client.newCall(req).await().use { if (it.isSuccessful) it.body?.string() else null }
                }.getOrNull()
            }
            if (fetched != null) {
                prefs.edit().putString("catalog_registry_cache", JSONObject().put("ts", System.currentTimeMillis()).put("data", fetched).toString()).apply()
            }
            fetched
        }
        if (registryJson.isNullOrBlank()) return emptyList()

        val addons: List<Addon> = try {
            gson.fromJson(registryJson, object : com.google.gson.reflect.TypeToken<List<Addon>>() {}.type)
        } catch (e: Exception) {
            Log.w(TAG, "Catalog registry parse failed: ${e.message}")
            return emptyList()
        }

        val active = addons.filter { it.enabled && it.url.isNotBlank() }
        if (active.isEmpty()) return emptyList()

        // Run addons in parallel (each has its own QuickJS runtime + timeout)
        val results = coroutineScope {
            active.map { addon ->
                async {
                    runCatching {
                        val jsCode = fetchAddonScript(addon) ?: return@runCatching emptyList<CatalogItem>()
                        val payload = QuickJsCatalogParser.executeCatalogJs(context, jsCode, namespace = "catalog:${addon.id}")
                        parseCatalogPayload(payload, addon)
                    }.getOrElse {
                        Log.w(TAG, "Catalog addon ${addon.name} failed: ${it.message}")
                        emptyList<CatalogItem>()
                    }
                }
            }.awaitAll()
        }

        return results.flatten()
    }

    private suspend fun fetchAddonScript(addon: Addon): String? = fetchHtml(addon.url)

    /**
     * Pulls the items array out of a catalog-addon JSON object:
     * direct keys first (items/catalog/results/data), then rails merging
     * (each rail's items become entries with a "__section" marker).
     */
    private fun extractItemsArray(obj: JSONObject): JSONArray? {
        for (key in listOf("items", "catalog", "results", "data")) {
            val v = obj.opt(key)
            if (v is JSONArray) return v
        }
        val rails = obj.optJSONArray("rails") ?: return null
        val merged = JSONArray()
        for (i in 0 until rails.length()) {
            val rail = rails.optJSONObject(i) ?: continue
            val railTitle = rail.optString("title", rail.optString("name", ""))
            for (key in listOf("items", "contents", "tiles", "entities")) {
                val arr = rail.optJSONArray(key) ?: continue
                for (j in 0 until arr.length()) {
                    val el = arr.optJSONObject(j) ?: continue
                    el.put("__section", railTitle)
                    merged.put(el)
                }
                break
            }
        }
        return merged
    }

    /**
     * Tolerant parsing of the addon payload:
     *   sb.catalog([...]) output  -> {"version":2,"items":[...]}
     *   also accepts: bare array, {"items":[...]}, {"rails":[...]},
     *   array of strings, and items with title/name/displayName aliases.
     */
    internal fun parseCatalogPayload(payload: String?, addon: Addon): List<CatalogItem> {
        if (payload.isNullOrBlank()) return emptyList()
        val out = mutableListOf<CatalogItem>()
        try {
            val trimmed = payload.trim()
            val root: Any? = when {
                trimmed.startsWith("[") -> JSONArray(trimmed)
                trimmed.startsWith("{") -> JSONObject(trimmed)
                else -> null
            }
            val itemsArray: JSONArray? = when (root) {
                is JSONArray -> root
                is JSONObject -> extractItemsArray(root)
                else -> null
            }
            itemsArray ?: return emptyList()

            for (i in 0 until itemsArray.length()) {
                val el = itemsArray.opt(i)
                val item = when (el) {
                    is String -> if (el.isNotBlank()) JSONObject().put("title", el) else null
                    is JSONObject -> el
                    else -> null
                } ?: continue
                val title = item.optString("title", "").ifBlank {
                    item.optString("name", "").ifBlank { item.optString("displayName", "") }
                }.trim()
                if (title.isEmpty()) continue
                val year = when {
                    item.has("year") -> item.optInt("year", 0).takeIf { it in 1900..2100 }
                    item.has("releaseYear") -> item.optInt("releaseYear", 0).takeIf { it in 1900..2100 }
                    item.has("release_year") -> item.optInt("release_year", 0).takeIf { it in 1900..2100 }
                    else -> Regex("""\((\d{4})\)""").find(title)?.groupValues?.get(1)?.toIntOrNull()
                }
                val typeRaw = item.optString("type", "").ifBlank { item.optString("mediaType", item.optString("media_type", "")) }
                val typeHint = when (typeRaw.lowercase()) {
                    "tv", "show", "series", "web series" -> "tv"
                    "movie", "film" -> "movie"
                    else -> null
                }
                val section = item.optString("section", "").ifBlank { item.optString("__section", "").ifBlank { item.optString("rail", "") } }
                out.add(
                    CatalogItem(
                        title = title,
                        originalTitle = item.optString("originalTitle", "").ifBlank { item.optString("original_title", "").ifBlank { null } },
                        year = year,
                        typeHint = typeHint,
                        providerKey = addon.id,
                        providerName = addon.name.ifBlank { "Catalog" },
                        sectionKey = section.ifBlank { "main" }.let { s -> Regex("[^A-Za-z0-9]+").replace(s, "_").lowercase().ifBlank { "main" } },
                        sectionName = section.ifBlank { addon.name }
                    )
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "parseCatalogPayload failed: ${e.message}")
        }
        return out
    }
}