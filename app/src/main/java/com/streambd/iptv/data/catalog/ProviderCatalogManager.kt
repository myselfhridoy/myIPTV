package com.streambd.iptv.data.catalog

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.streambd.iptv.data.models.TmdbMedia
import com.streambd.iptv.utils.await
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Provider Hub data layer.
 *
 * Each provider tile on the Movies screen maps to a JustWatch provider page
 * (`/in/provider/<slug>` + `/movies` + `/tv-shows` subpages). We scrape only
 * TITLE METADATA (TMDB id, name, year, poster) from the embedded JSON payload —
 * never any provider VOD/stream URL. Playback always goes through
 * TMDB details → the user's own installed addons, exactly like every other
 * row in the app.
 *
 * Parsed results are cached in prefs for 6 hours, so reopening a provider is
 * instant and offline-tolerant.
 */
object ProviderCatalogManager {

    private const val TAG = "ProviderCatalog"

    private const val TTL_MS = 6L * 3600 * 1000L // 6 hours
    private const val PREFS_NAME = "provider_catalog_prefs"
    private const val JW_BASE = "https://www.justwatch.com/in/provider/"
    private const val ROW_CAP = 60

    private const val BROWSER_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    // ─────────────────────────── provider registry ───────────────────────────

    /**
     * @param jwSlug JustWatch provider slug; `null` = not on JustWatch → tile shows "Soon".
     * @param gradStart/gradEnd ARGB gradient colors approximating the brand (badge circle).
     * @param badgeText short label rendered inside the circular badge.
     */
    data class ProviderDef(
        val id: String,
        val name: String,
        val jwSlug: String?,
        val gradStart: Long,
        val gradEnd: Long,
        val badgeText: String,
        val exclusive: Boolean = true,
        val comingSoon: Boolean = false
    )

    /** Live providers first (JustWatch-verified slugs), then "coming soon" tiles. */
    val PROVIDERS: List<ProviderDef> = listOf(
        ProviderDef("hoichoi", "hoichoi", "hoichoi", 0xFFE4007FL, 0xFFA3005BL, "hoichoi"),
        ProviderDef("sonyliv", "SonyLIV", "sony-liv", 0xFF232A6EL, 0xFF4B2E8EL, "SONY LIV"),
        ProviderDef("lionsgate", "Lionsgate Play", "lionsgate-play", 0xFF101010L, 0xFF26262EL, "LIONSGATE PLAY"),
        ProviderDef("epicon", "EpicOn", "epic-on", 0xFF0B0B0BL, 0xFF2A2A2AL, "EPIC ON"),
        ProviderDef("netflix", "Netflix", "netflix", 0xFFE50914L, 0xFF7E0610L, "NETFLIX"),
        ProviderDef("primevideo", "Prime Video", "amazon-prime-video", 0xFF00A8E1L, 0xFF005A78L, "prime video"),
        ProviderDef("zee5", "ZEE5", "zee5", 0xFF5A2D82L, 0xFF2E1A47L, "ZEE5"),
        ProviderDef("jiohotstar", "JioHotstar", "jiohotstar", 0xFF101C40L, 0xFF5B2A86L, "Jio Hotstar"),
        ProviderDef("catchplay", "Catchplay+", null, 0xFFF26B3AL, 0xFFC74E24L, "C+", comingSoon = true),
        ProviderDef("erosnow", "Eros Now", null, 0xFFD31F26L, 0xFF7E0E13L, "i", comingSoon = true),
        ProviderDef("bongo", "Bongo", null, 0xFF151515L, 0xFF2E2E2EL, "BONGO", comingSoon = true),
        ProviderDef("shemaroom", "ShemarooMe", null, 0xFF1B1B1BL, 0xFF343434L, "shemaroo me", comingSoon = true),
        ProviderDef("klikk", "KLiKK", null, 0xFF191919L, 0xFF303030L, "KLiKK", comingSoon = true)
    )

    // ─────────────────────────── loading ───────────────────────────

    /**
     * Loads one provider's catalog as shelf rows ("X Movies", "X Series").
     * Cache-first; on miss fetches the two JustWatch subpages in parallel.
     * Returns an empty list on any failure — the UI shows a retry state.
     */
    suspend fun loadProviderRows(
        context: Context,
        provider: ProviderDef
    ): List<CatalogManager.CatalogRow> = withContext(Dispatchers.IO) {
        if (provider.comingSoon || provider.jwSlug.isNullOrBlank()) return@withContext emptyList()
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cacheKey = "pc_${provider.id}"

        readCachedTitles(prefs, cacheKey)?.let { cached ->
            val rows = matchToRows(appContext, provider, cached)
            if (rows.isNotEmpty()) return@withContext rows
        }

        val slug = provider.jwSlug
        val (moviesHtml, showsHtml) = coroutineScope {
            val moviesD = async { fetchHtml(JW_BASE + slug + "/movies") }
            val showsD = async { fetchHtml(JW_BASE + slug + "/tv-shows") }
            moviesD.await() to showsD.await()
        }

        val titles = mutableListOf<JustWatchProviderParser.JwTitle>()
        titles += runCatching { JustWatchProviderParser.parseTitles(moviesHtml) }
            .getOrElse { emptyList<JustWatchProviderParser.JwTitle>() }
        titles += runCatching { JustWatchProviderParser.parseTitles(showsHtml) }
            .getOrElse { emptyList<JustWatchProviderParser.JwTitle>() }

        if (titles.isEmpty()) {
            Log.w(TAG, "No titles parsed for ${provider.id} (page layout changed?)")
            return@withContext emptyList()
        }

        writeCachedTitles(prefs, cacheKey, titles)
        matchToRows(appContext, provider, titles)
    }

    // ─────────────────────────── TMDB mapping ───────────────────────────

    /**
     * Maps JustWatch titles to REAL TMDB ids via [TmdbCatalogMatcher]
     * (title + year + type → searchMulti → scored match → persistent cache).
     *
     * JustWatch's own `objectId` is an INTERNAL id (e.g. ts4), NOT a TMDB id,
     * so it must never be used for the details screen — that would open the
     * wrong title and break season/episode data.
     */
    private suspend fun matchToRows(
        context: Context,
        provider: ProviderDef,
        titles: List<JustWatchProviderParser.JwTitle>
    ): List<CatalogManager.CatalogRow> {
        val items = titles.map { t ->
            CatalogManager.CatalogItem(
                title = t.title,
                year = t.year,
                typeHint = if (t.isShow) "tv" else "movie",
                providerKey = "provider_${provider.id}",
                providerName = provider.name,
                sectionKey = if (t.isShow) "tv" else "movies",
                sectionName = if (t.isShow) "${provider.name} Series" else "${provider.name} Movies"
            )
        }

        // Bigger budget + shorter delay than the default: a provider catalog is
        // ~80-90 titles and opens on demand (then it's cached).
        val matched = TmdbCatalogMatcher.matchItems(
            context = context,
            items = items,
            maxSearches = 100,
            delayMs = 60L
        )

        val movies = LinkedHashMap<Int, TmdbMedia>()
        val shows = LinkedHashMap<Int, TmdbMedia>()
        for ((item, media) in matched) {
            if (item.sectionKey == "tv") shows.putIfAbsent(media.id, media)
            else movies.putIfAbsent(media.id, media)
        }

        val rows = mutableListOf<CatalogManager.CatalogRow>()
        if (movies.isNotEmpty()) {
            rows.add(
                CatalogManager.CatalogRow(
                    key = "prov_${provider.id}_movies",
                    title = "${provider.name} Movies",
                    group = provider.name,
                    items = movies.values.take(ROW_CAP)
                )
            )
        }
        if (shows.isNotEmpty()) {
            rows.add(
                CatalogManager.CatalogRow(
                    key = "prov_${provider.id}_series",
                    title = "${provider.name} Series",
                    group = provider.name,
                    items = shows.values.take(ROW_CAP)
                )
            )
        }
        return rows
    }

    // ─────────────────────────── cache ───────────────────────────

    private fun readCachedTitles(
        prefs: SharedPreferences,
        key: String
    ): List<JustWatchProviderParser.JwTitle>? {
        return try {
            val json = prefs.getString(key, null) ?: return null
            val obj = JSONObject(json)
            if (System.currentTimeMillis() - obj.optLong("ts", 0) >= TTL_MS) return null
            val arr = obj.optJSONArray("items") ?: return null
            val out = mutableListOf<JustWatchProviderParser.JwTitle>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val title = o.optString("t", "")
                if (title.isBlank()) continue
                val id = o.optInt("id", 0)
                if (id <= 0) continue
                out.add(
                    JustWatchProviderParser.JwTitle(
                        tmdbId = id,
                        title = title,
                        year = o.optInt("y", 0).takeIf { it in 1900..2100 },
                        posterUrl = o.optString("p", "").ifBlank { null },
                        score = (o.opt("s") as? Number)?.toDouble(),
                        isShow = o.optBoolean("sh", false)
                    )
                )
            }
            out.ifEmpty { null }
        } catch (e: Exception) {
            null
        }
    }

    private fun writeCachedTitles(
        prefs: SharedPreferences,
        key: String,
        titles: List<JustWatchProviderParser.JwTitle>
    ) {
        try {
            val arr = JSONArray()
            for (t in titles) {
                arr.put(
                    JSONObject()
                        .put("id", t.tmdbId)
                        .put("t", t.title)
                        .put("y", t.year ?: 0)
                        .put("p", t.posterUrl ?: "")
                        .put("s", t.score ?: 0.0)
                        .put("sh", t.isShow)
                )
            }
            prefs.edit()
                .putString(key, JSONObject().put("ts", System.currentTimeMillis()).put("items", arr).toString())
                .apply()
        } catch (e: Exception) {
            Log.w(TAG, "cache write failed: ${e.message}")
        }
    }

    // ─────────────────────────── network ───────────────────────────

    private suspend fun fetchHtml(url: String): String? = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", BROWSER_UA)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "en-US,en;q=0.9")
            .build()
        client.newCall(req).await().use { resp ->
            if (resp.isSuccessful) resp.body?.string() else {
                Log.w(TAG, "Provider fetch HTTP ${resp.code}: $url")
                null
            }
        }
    }.getOrElse {
        Log.w(TAG, "Provider fetch failed ($url): ${it.message}")
        null
    }
}