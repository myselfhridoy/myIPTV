package com.streambd.iptv.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.streambd.iptv.data.api.RetrofitClient
import com.streambd.iptv.data.models.TmdbMedia
import android.content.Context
import com.streambd.iptv.utils.AnalyticsLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class TmdbViewModel : ViewModel() {

    private val tmdbApiService = RetrofitClient.tmdbApiService
    private val apiKey get() = com.streambd.iptv.utils.RemoteConfigManager.getTmdbApiKey()

    // ── State flows ──
    private val _trendingMovies = MutableStateFlow<List<TmdbMedia>>(emptyList())
    val trendingMovies: StateFlow<List<TmdbMedia>> = _trendingMovies.asStateFlow()

    private val _trendingTv = MutableStateFlow<List<TmdbMedia>>(emptyList())
    val trendingTv: StateFlow<List<TmdbMedia>> = _trendingTv.asStateFlow()

    private val _hindiMovies = MutableStateFlow<List<TmdbMedia>>(emptyList())
    val hindiMovies: StateFlow<List<TmdbMedia>> = _hindiMovies.asStateFlow()

    private val _hindiTv = MutableStateFlow<List<TmdbMedia>>(emptyList())
    val hindiTv: StateFlow<List<TmdbMedia>> = _hindiTv.asStateFlow()

    private val _southMovies = MutableStateFlow<List<TmdbMedia>>(emptyList())
    val southMovies: StateFlow<List<TmdbMedia>> = _southMovies.asStateFlow()

    private val _southTv = MutableStateFlow<List<TmdbMedia>>(emptyList())
    val southTv: StateFlow<List<TmdbMedia>> = _southTv.asStateFlow()

    private val _banglaMovies = MutableStateFlow<List<TmdbMedia>>(emptyList())
    val banglaMovies: StateFlow<List<TmdbMedia>> = _banglaMovies.asStateFlow()

    private val _banglaTv = MutableStateFlow<List<TmdbMedia>>(emptyList())
    val banglaTv: StateFlow<List<TmdbMedia>> = _banglaTv.asStateFlow()

    private val _searchResults = MutableStateFlow<List<TmdbMedia>>(emptyList())
    val searchResults: StateFlow<List<TmdbMedia>> = _searchResults.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _selectedMedia = MutableStateFlow<TmdbMedia?>(null)
    val selectedMedia: StateFlow<TmdbMedia?> = _selectedMedia.asStateFlow()

    private val _selectedTvDetails =
        MutableStateFlow<com.streambd.iptv.data.models.TmdbTvShowDetails?>(null)
    val selectedTvDetails: StateFlow<com.streambd.iptv.data.models.TmdbTvShowDetails?> =
        _selectedTvDetails.asStateFlow()

    private val _selectedMovieDetails =
        MutableStateFlow<com.streambd.iptv.data.models.TmdbMovieDetails?>(null)
    val selectedMovieDetails: StateFlow<com.streambd.iptv.data.models.TmdbMovieDetails?> =
        _selectedMovieDetails.asStateFlow()

    // ── Provider catalog rows (Netflix Top 10 + catalog addons) ──
    private val _catalogRows = MutableStateFlow<List<com.streambd.iptv.data.catalog.CatalogManager.CatalogRow>>(emptyList())
    val catalogRows: StateFlow<List<com.streambd.iptv.data.catalog.CatalogManager.CatalogRow>> = _catalogRows.asStateFlow()

    private var catalogJob: Job? = null

    // ── Provider hub: per-provider catalogs (JustWatch-sourced metadata) ──
    private val _selectedProvider =
        MutableStateFlow<com.streambd.iptv.data.catalog.ProviderCatalogManager.ProviderDef?>(null)
    val selectedProvider: StateFlow<com.streambd.iptv.data.catalog.ProviderCatalogManager.ProviderDef?> =
        _selectedProvider.asStateFlow()

    private val _providerRows = MutableStateFlow<List<com.streambd.iptv.data.catalog.CatalogManager.CatalogRow>>(emptyList())
    val providerRows: StateFlow<List<com.streambd.iptv.data.catalog.CatalogManager.CatalogRow>> = _providerRows.asStateFlow()

    private val _providerLoading = MutableStateFlow(false)
    val providerLoading: StateFlow<Boolean> = _providerLoading.asStateFlow()

    private val _providerLoadingMore = MutableStateFlow(false)
    val providerLoadingMore: StateFlow<Boolean> = _providerLoadingMore.asStateFlow()

    private val _providerHasMore = MutableStateFlow(false)
    val providerHasMore: StateFlow<Boolean> = _providerHasMore.asStateFlow()

    // A completion revision matters even when a page adds no posters to the
    // currently open category. The grid can then check its position again.
    private val _providerPageRevision = MutableStateFlow(0L)
    val providerPageRevision: StateFlow<Long> = _providerPageRevision.asStateFlow()

    private val _providerPageError = MutableStateFlow(false)
    val providerPageError: StateFlow<Boolean> = _providerPageError.asStateFlow()

    private var providerJob: Job? = null
    private var providerMoreJob: Job? = null

    // Ignore late callbacks when the user switches providers, including a
    // quick re-selection of the same provider while an old job is cancelling.
    private val providerStateLock = Any()
    @Volatile private var providerGeneration = 0L

    /** Remembers which provider tile was tapped; the catalog screen reads it. */
    fun selectProvider(provider: com.streambd.iptv.data.catalog.ProviderCatalogManager.ProviderDef) {
        synchronized(providerStateLock) {
            providerGeneration++
            providerJob?.cancel()
            providerMoreJob?.cancel()
            providerJob = null
            providerMoreJob = null
            _selectedProvider.value = provider
            _providerRows.value = emptyList()
            _providerLoading.value = false
            _providerLoadingMore.value = false
            _providerHasMore.value = false
            _providerPageError.value = false
            _providerPageRevision.value = 0L
        }
    }

    /**
     * Opens a provider catalog and emits its first rows progressively. Loading
     * remains true until the initial matching job actually finishes: the rows
     * can already be displayed, but a second page must not race that job.
     */
    fun loadProviderCatalog(context: Context) {
        val provider = _selectedProvider.value ?: return
        if (provider.comingSoon) return
        if (_providerLoading.value || _providerRows.value.isNotEmpty()) return
        val generation = providerGeneration
        val appContext = context.applicationContext
        _providerLoading.value = true
        _providerPageError.value = false
        providerJob = viewModelScope.launch {
            try {
                com.streambd.iptv.data.catalog.ProviderCatalogManager.startSession(
                    context = appContext,
                    provider = provider
                ) { rows ->
                    synchronized(providerStateLock) {
                        if (providerGeneration == generation && rows.isNotEmpty()) {
                            _providerRows.value = rows
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Non-fatal: if no rows arrived, the screen offers a retry.
            } finally {
                synchronized(providerStateLock) {
                    if (providerGeneration == generation) {
                        _providerHasMore.value =
                            com.streambd.iptv.data.catalog.ProviderCatalogManager.hasMore(provider.id)
                        _providerPageRevision.value += 1L
                        _providerLoading.value = false
                    }
                }
            }
        }
    }

    /**
     * Fetch one page at a time. Completion always advances the revision, even
     * for a page containing no titles in the open genre. If an unexpected
     * error occurs, auto-pagination pauses and the footer offers a retry.
     */
    fun loadMoreProviderCatalog(context: Context, retry: Boolean = false) {
        val provider = _selectedProvider.value ?: return
        if (provider.comingSoon || _providerLoading.value || _providerLoadingMore.value) return
        if (_providerRows.value.isEmpty() || !_providerHasMore.value) return
        if (_providerPageError.value && !retry) return
        val generation = providerGeneration
        val appContext = context.applicationContext

        // Reserve the request synchronously, before launching, so repeated
        // viewport events cannot start duplicate jobs.
        _providerLoadingMore.value = true
        _providerPageError.value = false
        providerMoreJob = viewModelScope.launch {
            var failed = false
            try {
                com.streambd.iptv.data.catalog.ProviderCatalogManager.continueSession(
                    context = appContext,
                    provider = provider
                ) { rows ->
                    synchronized(providerStateLock) {
                        if (providerGeneration == generation && rows.isNotEmpty()) {
                            _providerRows.value = rows
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failed = true
            } finally {
                synchronized(providerStateLock) {
                    if (providerGeneration == generation) {
                        _providerHasMore.value =
                            com.streambd.iptv.data.catalog.ProviderCatalogManager.hasMore(provider.id)
                        _providerPageError.value = failed && _providerHasMore.value
                        _providerPageRevision.value += 1L
                        _providerLoadingMore.value = false
                    }
                }
            }
        }
    }

    /**
     * Loads provider catalog rows in the background.
     * Fast path (persistent cache) → instant; otherwise fetches + TMDB-matches.
     * Failures are swallowed — the Movies screen must never break because of a provider.
     */
    fun loadCatalog(context: Context) {
        if (catalogJob?.isActive == true) return
        if (_catalogRows.value.isNotEmpty()) return // already loaded
        catalogJob = viewModelScope.launch {
            runCatching {
                com.streambd.iptv.data.catalog.CatalogManager.loadCatalogRows(context)
            }.onSuccess { rows ->
                if (rows.isNotEmpty()) {
                    _catalogRows.value = rows
                    com.streambd.iptv.data.catalog.CatalogManager.markLoaded()
                }
            }.onFailure {
                // Non-fatal: provider catalogs are a bonus, TMDB rows stand alone
            }
        }
    }

    private var searchJob: Job? = null

    init {
        fetchTrending()
    }

    /**
     * Fetch all home rows IN PARALLEL.
     * Was: 8 sequential API calls (~3-5s cold start).
     * Now: all 8 fire together, first paint within ~500-800ms.
     */
    private fun fetchTrending() {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                coroutineScope {
                    val key = apiKey

                    val trendingMoviesD = async { tmdbApiService.getTrendingMovies(key) }
                    val trendingTvD = async { tmdbApiService.getTrendingTv(key) }
                    val hindiMoviesD = async { tmdbApiService.discoverMovies(key, "hi") }
                    val southMoviesD = async { tmdbApiService.discoverMovies(key, "te|ta|ml|kn") }
                    val banglaMoviesD = async { tmdbApiService.discoverMovies(key, "bn") }
                    val hindiTvD = async { tmdbApiService.discoverTv(key, "hi") }
                    val southTvD = async { tmdbApiService.discoverTv(key, "te|ta|ml|kn") }
                    val banglaTvD = async { tmdbApiService.discoverTv(key, "bn") }

                    // Await all in parallel.
                    awaitAll(
                        trendingMoviesD, trendingTvD,
                        hindiMoviesD, southMoviesD, banglaMoviesD,
                        hindiTvD, southTvD, banglaTvD
                    )

                    // Apply results individually so a single failure doesn't blank everything.
                    runCatching {
                        _trendingMovies.value = trendingMoviesD.await().results
                            .filter { it.poster_path != null && it.adult != true }
                    }
                    runCatching {
                        _trendingTv.value = trendingTvD.await().results
                            .filter { it.poster_path != null && it.adult != true }
                    }
                    runCatching {
                        _hindiMovies.value = hindiMoviesD.await().results
                            .filter { it.poster_path != null && it.adult != true }
                            .map { it.copy(media_type = "movie") }
                    }
                    runCatching {
                        _southMovies.value = southMoviesD.await().results
                            .filter { it.poster_path != null && it.adult != true }
                            .map { it.copy(media_type = "movie") }
                    }
                    runCatching {
                        _banglaMovies.value = banglaMoviesD.await().results
                            .filter { it.poster_path != null && it.adult != true }
                            .map { it.copy(media_type = "movie") }
                    }
                    runCatching {
                        _hindiTv.value = hindiTvD.await().results
                            .filter { it.poster_path != null && it.adult != true }
                            .map { it.copy(media_type = "tv") }
                    }
                    runCatching {
                        _southTv.value = southTvD.await().results
                            .filter { it.poster_path != null && it.adult != true }
                            .map { it.copy(media_type = "tv") }
                    }
                    runCatching {
                        _banglaTv.value = banglaTvD.await().results
                            .filter { it.poster_path != null && it.adult != true }
                            .map { it.copy(media_type = "tv") }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                _isLoading.value = false
            }
        }
    }

/**
 * Search TMDB with built-in debounce.
 * Was: fired on EVERY keystroke → 8-10 API calls while typing one word.
 * Now: 300ms after the user stops typing, one request fires.
 *
 * Also fires a single `search_performed` analytics event per debounce
 * cycle, so we get real search stats without keystroke spam.
 */
fun search(query: String, context: Context) {
    searchJob?.cancel()

    if (query.isBlank()) {
        _searchResults.value = emptyList()
        return
    }

    searchJob = viewModelScope.launch {
        delay(300) // debounce
        _isLoading.value = true
        try {
            val searchResponse = tmdbApiService.searchMulti(apiKey, query)
            val filtered = searchResponse.results.filter {
                it.media_type != "person" && it.poster_path != null
            }
            _searchResults.value = filtered

            // ── Analytics: one event per real search ──
            AnalyticsLogger.logSearchPerformed(
                context = context,
                query = query,
                resultCount = filtered.size
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            _isLoading.value = false
        }
    }
}

    fun selectMedia(media: TmdbMedia) {
        _selectedMedia.value = media
        _selectedTvDetails.value = null
        _selectedMovieDetails.value = null
    }

    fun clearSelectedMedia() {
        _selectedMedia.value = null
        _selectedTvDetails.value = null
        _selectedMovieDetails.value = null
    }

    fun fetchTvDetails(tvId: Int) {
        viewModelScope.launch {
            try {
                val response = tmdbApiService.getTvDetails(tvId, apiKey)
                _selectedTvDetails.value = response
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun fetchMovieDetails(movieId: Int) {
        viewModelScope.launch {
            try {
                val response = tmdbApiService.getMovieDetails(movieId, apiKey)
                _selectedMovieDetails.value = response
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}
