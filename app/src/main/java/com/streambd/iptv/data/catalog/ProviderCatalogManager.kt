package com.streambd.iptv.data.catalog

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.streambd.iptv.data.api.RetrofitClient
import com.streambd.iptv.data.models.TmdbMedia
import com.streambd.iptv.utils.RemoteConfigManager
import com.streambd.iptv.utils.await
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Provider Hub data layer.
 *
 * Two complementary sources feed every provider catalog:
 *
 *  1. **TMDB discover** (`/discover/movie|tv?with_watch_providers=<id>&watch_region=<r>`)
 *     — the PRIMARY source. Results carry REAL TMDB ids, so they need no
 *     matching and appear instantly (page of 20 per type). Up to 500 pages
 *     per type are paginable, giving thousands of titles per big provider.
 *  2. **JustWatch subpages** (`/in/provider/<slug>` + `/movies` + `/tv-shows`,
 *     `?page=N`) — a SUPPLEMENT for titles TMDB does not flag as available on
 *     the provider (e.g. regional originals). Only TITLE METADATA is scraped
 *     (name, year, genres) — never any provider VOD/stream URL — and every
 *     scraped title is matched to a real TMDB id via [TmdbCatalogMatcher].
 *
 * Both sources interleave movies and shows so every page slice carries both.
 * Duplicates are impossible by construction: TMDB results and matched JustWatch
 * titles all land in `Session.matched`, keyed by TMDB id (putIfAbsent).
 *
 * Loading is progressive:
 *  1. startSession fetches TMDB page 1 (both types) + JustWatch page 1 in
 *     parallel; TMDB rows render first, then JustWatch matches stream in;
 *  2. [continueSession] advances TMDB on each request and fetches a new
 *     JustWatch page when its matching queue is empty. TMDB rows are emitted
 *     before the supplementary matching work finishes.
 */
object ProviderCatalogManager {

    private const val TAG = "ProviderCatalog"

    private const val TTL_MS = 6L * 3600 * 1000L // 6 hours
    private const val PREFS_NAME = "provider_catalog_prefs"
    private const val JW_BASE = "https://www.justwatch.com/in/provider/"
    private const val ROW_CAP = 60
    private const val PAGE_SIZE = 30

    /** Page limits of the respective catalog sources. */
    private const val MAX_JW_PAGES = 25
    private const val MAX_TMDB_PAGES = 500

    /** Max sticky genre rails per type (movies / series) per provider session. */
    private const val MAX_GENRE_RAILS = 6

    private const val BROWSER_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    // ─────────────────────────── provider registry ───────────────────────────

    /**
     * @param jwSlug JustWatch IN provider slug; `null` = not scraped from JustWatch.
     * @param tmdbId TMDB watch-provider id (`with_watch_providers`); `null` = no TMDB catalog.
     * @param tmdbRegion watch_region for the TMDB discover query (Catchplay is a SEA service).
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
        val comingSoon: Boolean = false,
        val tmdbId: Int? = null,
        val tmdbRegion: String = "IN"
    )

    /**
     * Live providers in display order (user-approved): TMDB watch-provider ids
     * verified against the IN/TW region provider lists; JustWatch slugs where
     * available as a supplement. All tiles are live — no "coming soon" tiles.
     */
    val PROVIDERS: List<ProviderDef> = listOf(
        ProviderDef("netflix", "Netflix", "netflix", 0xFFE50914L, 0xFF7E0610L, "NETFLIX", tmdbId = 8),
        ProviderDef("primevideo", "Prime Video", "amazon-prime-video", 0xFF00A8E1L, 0xFF005A78L, "prime video", tmdbId = 119),
        ProviderDef("sonyliv", "SonyLIV", "sony-liv", 0xFF232A6EL, 0xFF4B2E8EL, "SONY LIV", tmdbId = 237),
        ProviderDef("jiohotstar", "JioHotstar", "jiohotstar", 0xFF101C40L, 0xFF5B2A86L, "Jio Hotstar", tmdbId = 2336),
        ProviderDef("zee5", "ZEE5", "zee5", 0xFF5A2D82L, 0xFF2E1A47L, "ZEE5", tmdbId = 232),
        ProviderDef("hoichoi", "hoichoi", "hoichoi", 0xFFE4007FL, 0xFFA3005BL, "hoichoi", tmdbId = 315),
        ProviderDef("shemaroom", "ShemarooMe", null, 0xFF1B1B1BL, 0xFF343434L, "shemaroo me", tmdbId = 474),
        ProviderDef("erosnow", "Eros Now", null, 0xFFD31F26L, 0xFF7E0E13L, "i", tmdbId = 2059),
        ProviderDef("lionsgate", "Lionsgate Play", "lionsgate-play", 0xFF101010L, 0xFF26262EL, "LIONSGATE PLAY", tmdbId = 561),
        ProviderDef("epicon", "EpicOn", "epic-on", 0xFF0B0B0BL, 0xFF2A2A2AL, "EPIC ON", tmdbId = 476),
        ProviderDef("catchplay", "Catchplay+", null, 0xFFF26B3AL, 0xFFC74E24L, "C+", tmdbId = 159, tmdbRegion = "TW")
    )

    // ─────────────────────────── TMDB genre names ───────────────────────────

    private val TMDB_MOVIE_GENRES = mapOf(
        28 to "Action", 12 to "Adventure", 16 to "Animation", 35 to "Comedy",
        80 to "Crime", 99 to "Documentary", 18 to "Drama", 10751 to "Family",
        14 to "Fantasy", 36 to "History", 27 to "Horror", 10402 to "Music",
        9648 to "Mystery", 10749 to "Romance", 878 to "Sci-Fi", 10770 to "TV Movie",
        53 to "Thriller", 10752 to "War", 37 to "Western"
    )

    private val TMDB_TV_GENRES = mapOf(
        10759 to "Action & Adventure", 16 to "Animation", 35 to "Comedy",
        99 to "Documentary", 18 to "Drama", 10751 to "Family", 10762 to "Kids",
        9648 to "Mystery", 10763 to "News", 10764 to "Reality",
        10765 to "Sci-Fi & Fantasy", 10766 to "Soap", 10767 to "Talk",
        10768 to "War & Politics", 37 to "Western"
    )

    // ─────────────────────────── sessions ───────────────────────────

    private class Session(
        val provider: ProviderDef,
        val items: MutableList<CatalogManager.CatalogItem>,
        val seenTitles: HashSet<String> = HashSet(),
        var cursor: Int = 0,
        var jwPage: Int = 1,
        var noMoreJw: Boolean = false,
        var noMoreTmdb: Boolean = false,
        var tmdbMoviesPage: Int = 0,   // 0 = not fetched yet
        var tmdbShowsPage: Int = 0,
        var tmdbMoviesDone: Boolean = false,
        var tmdbShowsDone: Boolean = false,
        /**
         * Genre rails that already qualified at least once. Counts only grow,
         * so a genre that earned a rail keeps it forever — otherwise the
         * top-N cut would shuffle rails under the user and a row could vanish
         * while its "See All" grid was open (closing the grid on its own).
         */
        val stickyMovieGenres: LinkedHashSet<String> = LinkedHashSet(),
        val stickyShowGenres: LinkedHashSet<String> = LinkedHashSet(),
        val matched: LinkedHashMap<Int, Pair<CatalogManager.CatalogItem, TmdbMedia>> = LinkedHashMap()
    )

    private val sessions = HashMap<String, Session>()

    /** True while more titles remain — JustWatch matching queue OR either source's pages. */
    fun hasMore(providerId: String): Boolean = synchronized(sessions) {
        val s = sessions[providerId] ?: return@synchronized false
        s.cursor < s.items.size || !s.noMoreJw || !s.noMoreTmdb
    }

    /**
     * Opens a provider catalog session: TMDB discover page 1 (both types) and
     * JustWatch page 1 are fetched in parallel. TMDB results carry real ids and
     * render immediately; JustWatch titles then stream through TMDB matching.
     */
    suspend fun startSession(
        context: Context,
        provider: ProviderDef,
        onRows: (List<CatalogManager.CatalogRow>) -> Unit
    ): List<CatalogManager.CatalogRow> = withContext(Dispatchers.IO) {
        if (provider.comingSoon || (provider.jwSlug.isNullOrBlank() && provider.tmdbId == null)) {
            return@withContext emptyList()
        }
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cacheKey = "pc_${provider.id}"

        val (titles, tmdbMovies, tmdbShows) = coroutineScope {
            val jwD = async {
                if (provider.jwSlug.isNullOrBlank()) emptyList() else fetchJwTitles(prefs, cacheKey, provider)
            }
            val tmdbD = async {
                if (provider.tmdbId == null) {
                    TmdbPageResult(emptyList(), 0) to TmdbPageResult(emptyList(), 0)
                } else {
                    val m = async { fetchTmdbPage(provider, isShow = false, page = 1) }
                    val s = async { fetchTmdbPage(provider, isShow = true, page = 1) }
                    m.await() to s.await()
                }
            }
            val tmdb = tmdbD.await()
            Triple(jwD.await(), tmdb.first, tmdb.second)
        }

        val initialTitles = titles.orEmpty()
        if (initialTitles.isEmpty() && tmdbMovies.pairs.isEmpty() && tmdbShows.pairs.isEmpty()) {
            Log.w(TAG, "No titles for ${provider.id} (both sources empty?)")
            return@withContext emptyList()
        }

        // A network failure is not the end of a catalog: keep that source on
        // page zero so the first paginated request can retry page one.
        val moviesDone = provider.tmdbId == null ||
            (!tmdbMovies.failed && (tmdbMovies.pairs.isEmpty() || tmdbMovies.totalPages <= 1))
        val showsDone = provider.tmdbId == null ||
            (!tmdbShows.failed && (tmdbShows.pairs.isEmpty() || tmdbShows.totalPages <= 1))
        val session = Session(
            provider = provider,
            items = interleaveByType(initialTitles).map { toCatalogItem(provider, it) }.toMutableList(),
            seenTitles = initialTitles.map { it.title.trim().lowercase() }.toHashSet(),
            jwPage = if (titles == null) 0 else 1,
            noMoreJw = provider.jwSlug.isNullOrBlank() || (titles != null && titles.isEmpty()),
            noMoreTmdb = moviesDone && showsDone,
            tmdbMoviesPage = if (provider.tmdbId != null && !tmdbMovies.failed) 1 else 0,
            tmdbShowsPage = if (provider.tmdbId != null && !tmdbShows.failed) 1 else 0,
            tmdbMoviesDone = moviesDone,
            tmdbShowsDone = showsDone
        )
        // TMDB results are real-id pairs — no matching needed, insert directly.
        insertTmdbPairs(session, tmdbMovies.pairs)
        insertTmdbPairs(session, tmdbShows.pairs)
        synchronized(sessions) { sessions[provider.id] = session }

        // First paint: TMDB rows are visible within ~a second.
        var rows = synchronized(session) { buildRows(provider, session) }
        if (rows.isNotEmpty()) onRows(rows)

        // Then stream the JustWatch matches on top.
        if (session.items.isNotEmpty()) {
            rows = matchPage(appContext, provider, session, onRows)
        }
        rows
    }

    /** Fetches the next TMDB page and progresses the supplementary matching queue. */
    suspend fun continueSession(
        context: Context,
        provider: ProviderDef,
        onRows: (List<CatalogManager.CatalogRow>) -> Unit
    ): List<CatalogManager.CatalogRow> = withContext(Dispatchers.IO) {
        val session = synchronized(sessions) { sessions[provider.id] }
            ?: return@withContext emptyList()

        // Always advance TMDB first; a pending JustWatch matching queue must
        // not hold back the next page of real-ID posters. Only fetch another
        // JustWatch page once its existing queue has been consumed.
        val needsJwPage = session.cursor >= session.items.size && !session.noMoreJw
        if (!session.noMoreTmdb || needsJwPage) {
            fetchAndAppendPage(session, fetchJw = needsJwPage, onRows = onRows)
        }
        if (session.cursor >= session.items.size) {
            // Nothing left to match (e.g. TMDB-only provider): emit what we have.
            val rows = synchronized(session) { buildRows(provider, session) }
            if (rows.isNotEmpty()) onRows(rows)
            return@withContext rows
        }
        matchPage(context.applicationContext, provider, session, onRows)
    }

    /** Fetches JustWatch title metadata (6 h prefs cache) for one provider. */
    private suspend fun fetchJwTitles(
        prefs: SharedPreferences,
        cacheKey: String,
        provider: ProviderDef
    ): List<JustWatchProviderParser.JwTitle>? {
        val cached = readCachedTitles(prefs, cacheKey)
        if (cached != null) return cached
        val slug = provider.jwSlug ?: return emptyList()
        val (moviesHtml, showsHtml) = coroutineScope {
            val moviesD = async { fetchHtml(JW_BASE + slug + "/movies") }
            val showsD = async { fetchHtml(JW_BASE + slug + "/tv-shows") }
            moviesD.await() to showsD.await()
        }
        // Null means a transport/HTTP failure, not an empty final page.
        if (moviesHtml == null || showsHtml == null) return null
        val fetched = mutableListOf<JustWatchProviderParser.JwTitle>()
        fetched += runCatching { JustWatchProviderParser.parseTitles(moviesHtml) }
            .getOrElse { emptyList<JustWatchProviderParser.JwTitle>() }
        fetched += runCatching { JustWatchProviderParser.parseTitles(showsHtml) }
            .getOrElse { emptyList<JustWatchProviderParser.JwTitle>() }
        if (fetched.isNotEmpty()) writeCachedTitles(prefs, cacheKey, fetched)
        return fetched
    }

    /**
     * Advance TMDB on every request, then fetch another JustWatch page only
     * after the current matching queue is consumed. TMDB posters are emitted
     * immediately, before the slower supplementary work. A failed fetch keeps
     * its page number so a retry cannot skip titles.
     */
    private suspend fun fetchAndAppendPage(
        session: Session,
        fetchJw: Boolean,
        onRows: (List<CatalogManager.CatalogRow>) -> Unit
    ) {
        val provider = session.provider
        var tmdbAdded = 0
        var tmdbFailed = false

        // ── TMDB discover ──
        if (provider.tmdbId == null) {
            session.noMoreTmdb = true
        } else if (!session.noMoreTmdb) {
            coroutineScope {
                val nextMovies = session.tmdbMoviesPage + 1
                val nextShows = session.tmdbShowsPage + 1
                val movieTask: Deferred<TmdbPageResult>? =
                    if (!session.tmdbMoviesDone) async { fetchTmdbPage(provider, isShow = false, page = nextMovies) } else null
                val showTask: Deferred<TmdbPageResult>? =
                    if (!session.tmdbShowsDone) async { fetchTmdbPage(provider, isShow = true, page = nextShows) } else null

                val moviesRes = movieTask?.await()
                if (moviesRes != null) {
                    if (moviesRes.failed) {
                        tmdbFailed = true
                    } else {
                        tmdbAdded += insertTmdbPairs(session, moviesRes.pairs)
                        session.tmdbMoviesPage = nextMovies
                        if (moviesRes.pairs.isEmpty() || nextMovies >= minOf(moviesRes.totalPages, MAX_TMDB_PAGES)) {
                            session.tmdbMoviesDone = true
                        }
                    }
                }

                val showsRes = showTask?.await()
                if (showsRes != null) {
                    if (showsRes.failed) {
                        tmdbFailed = true
                    } else {
                        tmdbAdded += insertTmdbPairs(session, showsRes.pairs)
                        session.tmdbShowsPage = nextShows
                        if (showsRes.pairs.isEmpty() || nextShows >= minOf(showsRes.totalPages, MAX_TMDB_PAGES)) {
                            session.tmdbShowsDone = true
                        }
                    }
                }
                session.noMoreTmdb = session.tmdbMoviesDone && session.tmdbShowsDone
            }
        }

        if (tmdbAdded > 0) {
            val rows = synchronized(session) { buildRows(provider, session) }
            if (rows.isNotEmpty()) onRows(rows)
        }
        // Do not silently mark a timed-out page as the end of the catalog.
        if (tmdbFailed) throw IOException("TMDB provider page could not be loaded")
        if (!fetchJw || session.noMoreJw) return

        // ── JustWatch subpages (supplementary metadata) ──
        val slug = provider.jwSlug
        if (slug.isNullOrBlank() || session.jwPage >= MAX_JW_PAGES) {
            session.noMoreJw = true
            return
        }
        val next = session.jwPage + 1
        val (moviesHtml, showsHtml) = coroutineScope {
            val moviesD = async { fetchHtml(JW_BASE + slug + "/movies?page=$next") }
            val showsD = async { fetchHtml(JW_BASE + slug + "/tv-shows?page=$next") }
            moviesD.await() to showsD.await()
        }
        if (moviesHtml == null || showsHtml == null) {
            // Keep the failed JW page available for retry. While the primary
            // TMDB catalog still has pages, let the user keep browsing them.
            if (session.noMoreTmdb) throw IOException("Provider metadata page could not be loaded")
            return
        }
        val fetched = mutableListOf<JustWatchProviderParser.JwTitle>()
        fetched += runCatching { JustWatchProviderParser.parseTitles(moviesHtml) }
            .getOrElse { emptyList<JustWatchProviderParser.JwTitle>() }
        fetched += runCatching { JustWatchProviderParser.parseTitles(showsHtml) }
            .getOrElse { emptyList<JustWatchProviderParser.JwTitle>() }

        session.jwPage = next
        if (fetched.isEmpty() || next >= MAX_JW_PAGES) session.noMoreJw = true
        // An all-duplicate page is not necessarily the last one.
        val fresh = fetched.filter { session.seenTitles.add(it.title.trim().lowercase()) }
        if (fresh.isNotEmpty()) {
            synchronized(session) {
                session.items.addAll(interleaveByType(fresh).map { toCatalogItem(provider, it) })
            }
        }
    }

    // ─────────────────────────── TMDB discover ───────────────────────────

    private data class TmdbPageResult(
        val pairs: List<Pair<CatalogManager.CatalogItem, TmdbMedia>>,
        val totalPages: Int,
        val failed: Boolean = false
    )

    private suspend fun fetchTmdbPage(
        provider: ProviderDef,
        isShow: Boolean,
        page: Int
    ): TmdbPageResult {
        val tmdbId = provider.tmdbId ?: return TmdbPageResult(emptyList(), 0)
        return try {
            val api = RetrofitClient.tmdbApiService
            val apiKey = RemoteConfigManager.getTmdbApiKey()
            val resp = if (isShow) {
                api.discoverTvByProvider(apiKey, tmdbId, provider.tmdbRegion, page = page)
            } else {
                api.discoverMoviesByProvider(apiKey, tmdbId, provider.tmdbRegion, page = page)
            }
            TmdbPageResult(resp.results.map { toTmdbPair(provider, it, isShow) }, resp.total_pages)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "TMDB discover failed (${provider.id} ${if (isShow) "tv" else "movie"} p$page): ${e.message}")
            TmdbPageResult(emptyList(), 0, failed = true)
        }
    }

    /** Inserts discover pairs into the session; returns how many were NEW ids. */
    private fun insertTmdbPairs(
        session: Session,
        pairs: List<Pair<CatalogManager.CatalogItem, TmdbMedia>>
    ): Int {
        var added = 0
        synchronized(session) {
            for (pair in pairs) {
                if (session.matched.putIfAbsent(pair.second.id, pair) == null) added++
            }
        }
        return added
    }

    private fun toTmdbPair(
        provider: ProviderDef,
        media: TmdbMedia,
        isShow: Boolean
    ): Pair<CatalogManager.CatalogItem, TmdbMedia> {
        val genreMap = if (isShow) TMDB_TV_GENRES else TMDB_MOVIE_GENRES
        val genres = media.genre_ids.mapNotNull { genreMap[it] }.take(3)
        val year = (media.release_date ?: media.first_air_date ?: "").take(4).toIntOrNull()
        val item = CatalogManager.CatalogItem(
            title = media.displayTitle,
            originalTitle = media.original_title ?: media.original_name,
            year = year,
            typeHint = if (isShow) "tv" else "movie",
            providerKey = "provider_${provider.id}",
            providerName = provider.name,
            sectionKey = if (isShow) "tv" else "movies",
            sectionName = if (isShow) "${provider.name} Series" else "${provider.name} Movies",
            genres = genres
        )
        return item to media
    }

    // ─────────────────────────── matching / rows ───────────────────────────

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
        // Reserve this batch before matching; restore the cursor on failure
        // so Retry never silently skips a partially processed batch.
        session.cursor = to
        val page = session.items.subList(from, to).toList()

        try {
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
        } catch (e: Exception) {
            // A failed or cancelled match batch must be retryable. Any partial
            // results were deduplicated in matched and are safe to see again.
            session.cursor = from
            throw e
        }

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
     * Builds the shelf rows from everything resolved so far:
     * Movies, Series, New & Upcoming, plus the top movie genres and top series
     * genres (min 4 titles each). Rails are capped at [ROW_CAP] for memory;
     * `fullItems` keeps the complete list for the See-All grid.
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
                    items = items.take(ROW_CAP),
                    fullItems = items
                )
            )
        }

        addRow("prov_${provider.id}_movies", "${provider.name} Movies", movies.values.toList())
        addRow("prov_${provider.id}_series", "${provider.name} Series", shows.values.toList())
        addRow("prov_${provider.id}_new", "New & Upcoming", upcoming.values.toList())

        // Genre rails are STICKY: the top-3 (movies) / top-2 (series) genres of
        // each rebuild join the session's sticky sets once they reach the min
        // count, and every sticky genre with >= 4 titles keeps its rail from
        // then on (ordered by current count). Row keys therefore never vanish
        // mid-browse — an open "See All" grid can't be orphaned, and a genre
        // section the user has already seen stays findable.
        genreMovieCount.entries.sortedByDescending { it.value }.take(3).forEach { (g, cnt) ->
            if (cnt >= 4 && session.stickyMovieGenres.size < MAX_GENRE_RAILS) session.stickyMovieGenres.add(g)
        }
        genreShowCount.entries.sortedByDescending { it.value }.take(2).forEach { (g, cnt) ->
            if (cnt >= 4 && session.stickyShowGenres.size < MAX_GENRE_RAILS) session.stickyShowGenres.add(g)
        }
        session.stickyMovieGenres
            .mapNotNull { g -> genreMovieCount[g]?.let { g to it } }
            .sortedByDescending { it.second }
            .forEach { (g, _) -> addRow("prov_${provider.id}_gm_${slug(g)}", g, genreMovies[g] ?: emptyList()) }
        session.stickyShowGenres
            .mapNotNull { g -> genreShowCount[g]?.let { g to it } }
            .sortedByDescending { it.second }
            .forEach { (g, _) -> addRow("prov_${provider.id}_gs_${slug(g)}", "$g Series", genreShows[g] ?: emptyList()) }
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
        if (it is CancellationException) throw it
        Log.w(TAG, "Provider fetch failed ($url): ${it.message}")
        null
    }
}