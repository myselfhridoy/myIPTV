package com.streambd.iptv.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.streambd.iptv.data.api.RetrofitClient
import com.streambd.iptv.data.models.TmdbMedia
import com.streambd.iptv.data.models.TmdbCredits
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

    private val _isHomeLoading = MutableStateFlow(false)
    val isHomeLoading: StateFlow<Boolean> = _isHomeLoading.asStateFlow()
    // Source-compatible alias for callers that only need the home load.
    val isLoading: StateFlow<Boolean> = isHomeLoading
    private val _homeLoadError = MutableStateFlow(false)
    val homeLoadError: StateFlow<Boolean> = _homeLoadError.asStateFlow()

    private val _isSearchLoading = MutableStateFlow(false)
    val isSearchLoading: StateFlow<Boolean> = _isSearchLoading.asStateFlow()
    private val _searchError = MutableStateFlow(false)
    val searchError: StateFlow<Boolean> = _searchError.asStateFlow()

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

    private val _selectedSeasonDetails =
        MutableStateFlow<com.streambd.iptv.data.models.TmdbSeasonDetails?>(null)
    val selectedSeasonDetails: StateFlow<com.streambd.iptv.data.models.TmdbSeasonDetails?> =
        _selectedSeasonDetails.asStateFlow()

    private val _recommendations = MutableStateFlow<List<TmdbMedia>>(emptyList())
    val recommendations: StateFlow<List<TmdbMedia>> = _recommendations.asStateFlow()

    private val _selectedCredits = MutableStateFlow<TmdbCredits?>(null)
    val selectedCredits: StateFlow<TmdbCredits?> = _selectedCredits.asStateFlow()

    private var seasonDetailsJob: Job? = null
    private var recommendationsJob: Job? = null
    private var creditsJob: Job? = null

    fun fetchSeasonDetails(tvId: Int, seasonNumber: Int) {
        seasonDetailsJob?.cancel()
        _selectedSeasonDetails.value = null
        seasonDetailsJob = viewModelScope.launch {
            try {
                val details = tmdbApiService.getTvSeasonDetails(tvId, seasonNumber, apiKey)
                if (_selectedMedia.value?.id == tvId && _selectedMedia.value?.isMovie == false) {
                    _selectedSeasonDetails.value = details
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (_selectedMedia.value?.id == tvId && _selectedMedia.value?.isMovie == false) {
                    _selectedSeasonDetails.value = null
                }
            }
        }
    }

    fun fetchRecommendations(mediaId: Int, isMovie: Boolean) {
        recommendationsJob?.cancel()
        _recommendations.value = emptyList()
        recommendationsJob = viewModelScope.launch {
            try {
                val response = if (isMovie) {
                    tmdbApiService.getMovieRecommendations(mediaId, apiKey)
                } else {
                    tmdbApiService.getTvRecommendations(mediaId, apiKey)
                }
                if (_selectedMedia.value?.id == mediaId && _selectedMedia.value?.isMovie == isMovie) {
                    _recommendations.value = response.results
                        .filter { it.poster_path != null && it.adult != true }
                        .map { it.copy(media_type = if (isMovie) "movie" else "tv") }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (_selectedMedia.value?.id == mediaId && _selectedMedia.value?.isMovie == isMovie) {
                    _recommendations.value = emptyList()
                }
            }
        }
    }


    fun fetchCredits(mediaId: Int, isMovie: Boolean) {
        creditsJob?.cancel()
        _selectedCredits.value = null
        creditsJob = viewModelScope.launch {
            try {
                val result = if (isMovie) {
                    tmdbApiService.getMovieCredits(mediaId, apiKey)
                } else {
                    tmdbApiService.getTvCredits(mediaId, apiKey)
                }
                if (_selectedMedia.value?.id == mediaId && _selectedMedia.value?.isMovie == isMovie) {
                    _selectedCredits.value = result
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (_selectedMedia.value?.id == mediaId && _selectedMedia.value?.isMovie == isMovie) {
                    _selectedCredits.value = null
                }
            }
        }
    }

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
    private var searchGeneration = 0L

    init {
        refreshHome()
    }

    /**
     * Each home row publishes independently as soon as it arrives. A failed
     * row cannot cancel the other seven, and an explicit Retry can re-run the
     * requests without blanking previously successful rows.
     */
    fun refreshHome() {
        if (_isHomeLoading.value) return
        _isHomeLoading.value = true // prevent duplicate taps before launch
        _homeLoadError.value = false
        viewModelScope.launch {
            try {
                val key = apiKey
                val succeeded = coroutineScope {
                    listOf(
                        async { loadHomeRow(_trendingMovies) { tmdbApiService.getTrendingMovies(key).results } },
                        async { loadHomeRow(_trendingTv) { tmdbApiService.getTrendingTv(key).results } },
                        async { loadHomeRow(_hindiMovies, "movie") { tmdbApiService.discoverMovies(key, "hi").results } },
                        async { loadHomeRow(_southMovies, "movie") { tmdbApiService.discoverMovies(key, "te|ta|ml|kn").results } },
                        async { loadHomeRow(_banglaMovies, "movie") { tmdbApiService.discoverMovies(key, "bn").results } },
                        async { loadHomeRow(_hindiTv, "tv") { tmdbApiService.discoverTv(key, "hi").results } },
                        async { loadHomeRow(_southTv, "tv") { tmdbApiService.discoverTv(key, "te|ta|ml|kn").results } },
                        async { loadHomeRow(_banglaTv, "tv") { tmdbApiService.discoverTv(key, "bn").results } }
                    ).awaitAll()
                }
                _homeLoadError.value = succeeded.any { !it }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _homeLoadError.value = true
            } finally {
                _isHomeLoading.value = false
            }
        }
    }

    private suspend fun loadHomeRow(
        destination: MutableStateFlow<List<TmdbMedia>>,
        mediaType: String? = null,
        fetch: suspend () -> List<TmdbMedia>
    ): Boolean = try {
        val data = fetch().filter { it.poster_path != null && it.adult != true }
        destination.value = if (mediaType == null) data else data.map { it.copy(media_type = mediaType) }
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // Keep the previous row on an error; an actually empty success clears it.
        false
    }

    /** Search has its own loading/error state and ignores stale, cancelled results. */
    fun search(query: String, context: Context) {
        val generation = ++searchGeneration
        searchJob?.cancel()
        _searchResults.value = emptyList()
        _searchError.value = false
        if (query.isBlank()) {
            _isSearchLoading.value = false
            return
        }

        // Set immediately, including debounce, so an old query or "No results"
        // never flashes while the new query is being typed.
        _isSearchLoading.value = true
        val appContext = context.applicationContext
        searchJob = viewModelScope.launch {
            try {
                delay(300)
                val response = tmdbApiService.searchMulti(apiKey, query)
                val filtered = response.results.filter {
                    it.media_type != "person" && it.poster_path != null
                }
                if (generation == searchGeneration) {
                    _searchResults.value = filtered
                    AnalyticsLogger.logSearchPerformed(
                        context = appContext,
                        query = query,
                        resultCount = filtered.size
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (generation == searchGeneration) _searchError.value = true
            } finally {
                if (generation == searchGeneration) _isSearchLoading.value = false
            }
        }
    }

    fun selectMedia(media: TmdbMedia) {
        seasonDetailsJob?.cancel()
        recommendationsJob?.cancel()
        creditsJob?.cancel()
        _selectedMedia.value = media
        _selectedTvDetails.value = null
        _selectedMovieDetails.value = null
        _selectedSeasonDetails.value = null
        _recommendations.value = emptyList()
        _selectedCredits.value = null
    }

    fun clearSelectedMedia() {
        seasonDetailsJob?.cancel()
        recommendationsJob?.cancel()
        creditsJob?.cancel()
        _selectedMedia.value = null
        _selectedTvDetails.value = null
        _selectedMovieDetails.value = null
        _selectedSeasonDetails.value = null
        _recommendations.value = emptyList()
        _selectedCredits.value = null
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
