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
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Provider Hub data layer.
 *
 * Each provider tile on the Movies screen maps to a JustWatch provider page
 * (`/in/provider/<slug>` + `/movies` + `/tv-shows` subpages). We scrape only
 * TITLE METADATA (name, year, genres) — never any provider VOD/stream URL.
 * Titles are then matched to REAL TMDB ids via [TmdbCatalogMatcher], so the
 * existing TMDB details screen (seasons/episodes/addons) works unchanged.
 *
 * Loading is progressive:
 *  1. titles come from a 6h prefs cache or a fresh fetch (two pages in parallel),
 *  2. the first [PAGE_SIZE] titles are matched with 5 concurrent TMDB searches,
 *     emitting shelf rows after every match,
 *  3. [continueSession] matches the next page on demand (See-All grid scroll).
 */
object ProviderCatalogManager {

    private const val TAG = "ProviderCatalog"

    private const val TTL_MS = 6L * 3600 * 1000L // 6 hours
    private const val PREFS_NAME = "provider_catalog_prefs"
    private const val JW_BASE = "https://www.justwatch.com/in/provider/"
    private const val ROW_CAP = 60
    private const val PAGE_SIZE = 30

    /** Safety cap on JustWatch subpage pagination per provider (~hundreds of titles). */
    private const val MAX_JW_PAGES = 25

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
     * @param gradStart/gradEnd ARGB gradient colors approximating the brand (badge fallback).
     * @param badgeText short label rendered inside the circular badge when no logo asset exists.
     *
     * Logos: drop a PNG at `app/src/main/assets/logos/<id>.png` and the hub badge
     * shows it (circle-cropped); otherwise the gradient + badgeText fallback is used.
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

    // ─────────────────────────── sessions (progressive matching) ───────────────────────────

    private class Session(
        val provider: ProviderDef,
        val items: MutableList<CatalogManager.CatalogItem>,
        val seenTitles: HashSet<String> = HashSet(),
        var cursor: Int = 0,
        var jwPage: Int = 1,
        var noMorePages: Boolean = false,
        val matched: LinkedHashMap<Int, Pair<CatalogManager.CatalogItem, TmdbMedia>> = LinkedHashMap()
    )

    private val sessions = HashMap<String, Session>()

    /**
     * True while more titles remain to be matched OR more JustWatch pages can
     * still be fetched (the See-All scroll trigger keeps the catalog filling).
     */
    fun hasMore(providerId: String): Boolean = synchronized(sessions) {
        val s = sessions[providerId] ?: return@synchronized false
        s.cursor < s.items.size || !s.noMorePages
    }

    /**
     * Loads titles (cache-first), opens a matching session and matches the first
     * [PAGE_SIZE] titles, calling [onRows] after every resolved title.
     */
    suspend fun startSession(
        context: Context,
        provider: ProviderDef,
        onRows: (List<CatalogManager.CatalogRow>) -> Unit
    ): List<CatalogManager.CatalogRow> = withContext(Dispatchers.IO) {
        if (provider.comingSoon || provider.jwSlug.isNullOrBlank()) return@withContext emptyList()
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cacheKey = "pc_${provider.id}"

        var titles = readCachedTitles(prefs, cacheKey)
        if (titles == null) {
            val slug = provider.jwSlug
            val (moviesHtml, showsHtml) = coroutineScope {
                val moviesD = async { fetchHtml(JW_BASE + slug + "/movies") }
                val showsD = async { fetchHtml(JW_BASE + slug + "/tv-shows") }
                moviesD.await() to showsD.await()
            }
            val fetched = mutableListOf<JustWatchProviderParser.JwTitle>()
            fetched += runCatching { JustWatchProviderParser.parseTitles(moviesHtml) }
                .getOrElse { emptyList<JustWatchProviderParser.JwTitle>() }
            fetched += runCatching { JustWatchProviderParser.parseTitles(showsHtml) }
                .getOrElse { emptyList<JustWatchProviderParser.JwTitle>() }
            if (fetched.isEmpty()) {
                Log.w(TAG, "No titles parsed for ${provider.id} (page layout changed?)")
                return@withContext emptyList()
            }
            writeCachedTitles(prefs, cacheKey, fetched)
            titles = fetched
        }

        // Interleave movies and shows so EVERY page of titles carries both —
        // otherwise the first page is all movies and the Series row stays empty.
        val session = Session(
            provider = provider,
            items = interleaveByType(titles).map { toCatalogItem(provider, it) }.toMutableList(),
            seenTitles = titles.map { it.title.trim().lowercase() }.toHashSet()
        )
        synchronized(sessions) { sessions[provider.id] = session }
        matchPage(appContext, provider, session, onRows)
    }

    /** Matches the next [PAGE_SIZE] titles (called when the See-All grid scrolls). */
    suspend fun continueSession(
        context: Context,
        provider: ProviderDef,
        onRows: (List<CatalogManager.CatalogRow>) -> Unit
    ): List<CatalogManager.CatalogRow> = withContext(Dispatchers.IO) {
        val session = synchronized(sessions) { sessions[provider.id] }
            ?: return@withContext emptyList()

        // Current titles exhausted → pull the NEXT JustWatch page (movies and
        // tv-shows subpages honour `?page=N`) and append fresh titles.
        if (session.cursor >= session.items.size && !session.noMorePages) {
            fetchAndAppendPage(session)
        }
        if (session.cursor >= session.items.size) {
            return@withContext buildRows(provider, session)
        }
        matchPage(context.applicationContext, provider, session, onRows)
    }

    /**
     * Fetches JustWatch subpage `?page=N+1` for both movies and tv-shows,
     * drops titles already seen (pages overlap a little), interleaves the
     * fresh movies/shows and appends them to the session. Marks the session
     * finished when a page yields nothing new or the safety cap is reached.
     */
    private suspend fun fetchAndAppendPage(session: Session) {
        val slug = session.provider.jwSlug
        if (slug.isNullOrBlank() || session.jwPage >= MAX_JW_PAGES) {
            session.noMorePages = true
            return
        }
        val next = session.jwPage + 1
        val (moviesHtml, showsHtml) = coroutineScope {
            val moviesD = async { fetchHtml(JW_BASE + slug + "/movies?page=$next") }
            val showsD = async { fetchHtml(JW_BASE + slug + "/tv-shows?page=$next") }
            moviesD.await() to showsD.await()
        }

        val fetched = mutableListOf<JustWatchProviderParser.JwTitle>()
        fetched += runCatching { JustWatchProviderParser.parseTitles(moviesHtml) }
            .getOrElse { emptyList<JustWatchProviderParser.JwTitle>() }
        fetched += runCatching { JustWatchProviderParser.parseTitles(showsHtml) }
            .getOrElse { emptyList<JustWatchProviderParser.JwTitle>() }

        val fresh = fetched.filter { session.seenTitles.add(it.title.trim().lowercase()) }
        if (fresh.isEmpty()) {
            session.noMorePages = true
            return
        }
        session.jwPage = next

        val interleaved = interleaveByType(fresh)
        synchronized(session) {
            session.items.addAll(interleaved.map { toCatalogItem(session.provider, it) })
        }
    }

    /** Movies and shows alternated, so any slice of the list carries both. */
    private fun interleaveByType(
        titles: List<JustWatchProviderParser.JwTitle>
    ): List<JustWatchProviderParser.JwTitle> {
        val movies = titles.filter { !it.isShow }
        val shows = titles.filter { it.isShow }
        val out = ArrayList<JustWatchProviderParser.JwTitle>(titles.size)
        var i = 0
        var j = 0
        while (i < movies.size || j < shows.size) {
            if (i < movies.size) out.add(movies[i++])
            if (j < shows.size) out.add(shows[j++])
        }
        return out
    }

    private suspend fun matchPage(
        context: Context,
        provider: ProviderDef,
        session: Session,
        onRows: (List<CatalogManager.CatalogRow>) -> Unit
    ): List<CatalogManager.CatalogRow> {
        val from = session.cursor
        val to = minOf(from + PAGE_SIZE, session.items.size)
        // Advance the cursor first: a failed/interrupted page is not retried
        // within this session, which keeps concurrent callers from duplicating.
        session.cursor = to
        val page = session.items.subList(from, to).toList()

        TmdbCatalogMatcher.matchItemsStreaming(
            context = context,
            items = page,
            onMatched = { pair ->
                synchronized(session) {
                    session.matched.putIfAbsent(pair.second.id, pair)
                }
                val rows = synchronized(session) { buildRows(provider, session) }
                onRows(rows)
            },
            maxSearches = PAGE_SIZE + 10,
            concurrency = 5,
            delayMs = 60L
        )

        val rows = synchronized(session) { buildRows(provider, session) }
        onRows(rows)
        return rows
    }

    // ─────────────────────────── mapping ───────────────────────────

    private fun toCatalogItem(
        provider: ProviderDef,
        t: JustWatchProviderParser.JwTitle
    ): CatalogManager.CatalogItem = CatalogManager.CatalogItem(
        title = t.title,
        year = t.year,
        typeHint = if (t.isShow) "tv" else "movie",
        providerKey = "provider_${provider.id}",
        providerName = provider.name,
        sectionKey = if (t.isShow) "tv" else "movies",
        sectionName = if (t.isShow) "${provider.name} Series" else "${provider.name} Movies",
        genres = t.genres
    )

    /**
     * Builds the shelf rows from everything matched so far:
     * Movies, Series, New & Upcoming, plus the top movie genres and top series
     * genres (min 4 titles each).
     */
    private fun buildRows(
        provider: ProviderDef,
        session: Session
    ): List<CatalogManager.CatalogRow> {
        val currentYear = Calendar.getInstance().get(Calendar.YEAR)
        val movies = LinkedHashMap<Int, TmdbMedia>()
        val shows = LinkedHashMap<Int, TmdbMedia>()
        val upcoming = LinkedHashMap<Int, TmdbMedia>()
        val genreMovies = LinkedHashMap<String, MutableList<TmdbMedia>>()
        val genreShows = LinkedHashMap<String, MutableList<TmdbMedia>>()
        val genreMovieCount = HashMap<String, Int>()
        val genreShowCount = HashMap<String, Int>()

        for ((_, pair) in session.matched) {
            val item = pair.first
            val media = pair.second
            val isShow = item.sectionKey == "tv"
            if (isShow) shows.putIfAbsent(media.id, media) else movies.putIfAbsent(media.id, media)
            if ((item.year ?: 0) >= currentYear) upcoming.putIfAbsent(media.id, media)
            for (g in item.genres.take(2)) {
                if (isShow) {
                    genreShowCount[g] = (genreShowCount[g] ?: 0) + 1
                    genreShows.getOrPut(g) { mutableListOf() }.add(media)
                } else {
                    genreMovieCount[g] = (genreMovieCount[g] ?: 0) + 1
                    genreMovies.getOrPut(g) { mutableListOf() }.add(media)
                }
            }
        }

        val rows = mutableListOf<CatalogManager.CatalogRow>()

        fun addRow(key: String, title: String, items: List<TmdbMedia>) {
            if (items.isEmpty()) return
            rows.add(
                CatalogManager.CatalogRow(
                    key = key,
                    title = title,
                    group = provider.name,
                    items = items.take(ROW_CAP)
                )
            )
        }

        addRow("prov_${provider.id}_movies", "${provider.name} Movies", movies.values.toList())
        addRow("prov_${provider.id}_series", "${provider.name} Series", shows.values.toList())
        addRow("prov_${provider.id}_new", "New & Upcoming", upcoming.values.toList())

        genreMovieCount.entries.sortedByDescending { it.value }.take(3).forEach { (g, cnt) ->
            if (cnt >= 4) addRow("prov_${provider.id}_gm_${slug(g)}", g, genreMovies[g] ?: emptyList())
        }
        genreShowCount.entries.sortedByDescending { it.value }.take(2).forEach { (g, cnt) ->
            if (cnt >= 4) addRow("prov_${provider.id}_gs_${slug(g)}", "$g Series", genreShows[g] ?: emptyList())
        }
        return rows
    }

    private fun slug(s: String): String =
        s.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')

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
                val genres = mutableListOf<String>()
                o.optJSONArray("g")?.let { ga ->
                    for (j in 0 until ga.length()) ga.optString(j, "").takeIf { it.isNotBlank() }?.let { genres.add(it) }
                }
                out.add(
                    JustWatchProviderParser.JwTitle(
                        tmdbId = id,
                        title = title,
                        year = o.optInt("y", 0).takeIf { it in 1900..2100 },
                        posterUrl = o.optString("p", "").ifBlank { null },
                        score = (o.opt("s") as? Number)?.toDouble(),
                        isShow = o.optBoolean("sh", false),
                        genres = genres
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
                val gArr = JSONArray()
                t.genres.forEach { gArr.put(it) }
                arr.put(
                    JSONObject()
                        .put("id", t.tmdbId)
                        .put("t", t.title)
                        .put("y", t.year ?: 0)
                        .put("p", t.posterUrl ?: "")
                        .put("s", t.score ?: 0.0)
                        .put("sh", t.isShow)
                        .put("g", gArr)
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