package com.streambd.iptv.ui.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.streambd.iptv.data.models.Addon
import com.streambd.iptv.data.models.Channel
import com.streambd.iptv.data.models.LiveCategory
import com.streambd.iptv.data.models.StreamSource
import com.streambd.iptv.data.repository.LiveRepository
import com.streambd.iptv.utils.AddonSyncException
import com.streambd.iptv.utils.AnalyticsLogger
import com.streambd.iptv.utils.QuickJsAddonManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** UI state for the explicit VOD-addon registry sync in Settings. */
sealed interface AddonSyncState {
    object Idle : AddonSyncState
    object Syncing : AddonSyncState
    data class Success(val total: Int, val enabled: Int) : AddonSyncState
    data class Failure(val message: String) : AddonSyncState
}

class MainViewModel(application: android.app.Application) : androidx.lifecycle.AndroidViewModel(application) {
    private val liveRepository = LiveRepository()

    private val appContext = application.applicationContext

    private val _liveCategories = MutableStateFlow<List<LiveCategory>>(emptyList())
    val liveCategories: StateFlow<List<LiveCategory>> = _liveCategories.asStateFlow()

    private val _isLoadingLive = MutableStateFlow(false)
    val isLoadingLive: StateFlow<Boolean> = _isLoadingLive.asStateFlow()

    // Errors are distinct from a successful, genuinely empty playlist.
    private val _liveCategoriesError = MutableStateFlow(false)
    val liveCategoriesError: StateFlow<Boolean> = _liveCategoriesError.asStateFlow()

    private val _addons = MutableStateFlow<List<Addon>>(emptyList())
    val addons: StateFlow<List<Addon>> = _addons.asStateFlow()

    private val _isLoadingAddons = MutableStateFlow(false)
    val isLoadingAddons: StateFlow<Boolean> = _isLoadingAddons.asStateFlow()

    private val _addonSyncState = MutableStateFlow<AddonSyncState>(AddonSyncState.Idle)
    val addonSyncState: StateFlow<AddonSyncState> = _addonSyncState.asStateFlow()

    // Lets an already-composed source screen start a fresh lookup after sync.
    private val _vodSourcesRevision = MutableStateFlow(0L)
    val vodSourcesRevision: StateFlow<Long> = _vodSourcesRevision.asStateFlow()

    private val _categoryChannels = MutableStateFlow<Map<String, List<Channel>>>(emptyMap())
    val categoryChannels: StateFlow<Map<String, List<Channel>>> = _categoryChannels.asStateFlow()

    private val _categoryLoading = MutableStateFlow<Set<String>>(emptySet())
    val categoryLoading: StateFlow<Set<String>> = _categoryLoading.asStateFlow()
    private val _categoryErrors = MutableStateFlow<Set<String>>(emptySet())
    val categoryErrors: StateFlow<Set<String>> = _categoryErrors.asStateFlow()

    private val _selectedCategory = MutableStateFlow<LiveCategory?>(null)
    val selectedCategory: StateFlow<LiveCategory?> = _selectedCategory.asStateFlow()

    private val _selectedChannel = MutableStateFlow<Channel?>(null)
    val selectedChannel: StateFlow<Channel?> = _selectedChannel.asStateFlow()

    private val _selectedAddon = MutableStateFlow<Addon?>(null)
    val selectedAddon: StateFlow<Addon?> = _selectedAddon.asStateFlow()

    private val _selectedStream = MutableStateFlow<StreamSource?>(null)
    val selectedStream: StateFlow<StreamSource?> = _selectedStream.asStateFlow()

    private val _availableStreams = MutableStateFlow<List<StreamSource>>(emptyList())
    val availableStreams: StateFlow<List<StreamSource>> = _availableStreams.asStateFlow()

    private val _isResolvingStreams = MutableStateFlow(false)
    val isResolvingStreams: StateFlow<Boolean> = _isResolvingStreams.asStateFlow()

    private val _isTvModeEnabled = MutableStateFlow(false)
    val isTvModeEnabled: StateFlow<Boolean> = _isTvModeEnabled.asStateFlow()

    private val _tvModePlaylists = MutableStateFlow<Set<String>>(emptySet())
    val tvModePlaylists: StateFlow<Set<String>> = _tvModePlaylists.asStateFlow()

    private val _currentPlaylist = MutableStateFlow<List<Channel>>(emptyList())
    val currentPlaylist: StateFlow<List<Channel>> = _currentPlaylist.asStateFlow()

    // What the portrait player's list shows when it is NOT just the playlist above
    // (e.g. other live events). Cleared by setCurrentPlaylist().
    private val _playerListContext = MutableStateFlow<com.streambd.iptv.ui.viewmodels.PlayerListContext?>(null)
    val playerListContext: StateFlow<com.streambd.iptv.ui.viewmodels.PlayerListContext?> =
        _playerListContext.asStateFlow()

    fun setPlayerListContext(context: com.streambd.iptv.ui.viewmodels.PlayerListContext?) {
        _playerListContext.value = context
    }

    private val jsonFormat = Json { ignoreUnknownKeys = true; isLenient = true; encodeDefaults = true }

    private var tvModeJob: Job? = null
    private var saveChannelJob: Job? = null
    private var enrichJob: Job? = null
    private var vodJob: Job? = null
    private var addonLoadJob: Job? = null
    private var addonLoadGeneration = 0L
    // These maps are touched on the ViewModel's UI dispatcher. Each request is
    // shared by search preload and the category screen; a generation guards
    // against a cancelled old URL publishing after a catalog refresh.
    private data class CategoryRequest(val url: String, val id: Long, val job: Job)
    private val categoryRequests = mutableMapOf<String, CategoryRequest>()
    private val categoryCacheUrls = mutableMapOf<String, String>()
    private var categoryRequestId = 0L

    // ==== Search-time background loader state (only used while search is active) ====
    private val _searchLoadProgress = MutableStateFlow<Pair<Int, Int>?>(null)
    val searchLoadProgress: StateFlow<Pair<Int, Int>?> = _searchLoadProgress.asStateFlow()

    private var searchLoadJob: Job? = null
    private var searchLoadGeneration = 0L
    // ================================================================================

    fun initTvMode(context: Context) {
        val prefs = context.getSharedPreferences("tv_mode_prefs", Context.MODE_PRIVATE)
        _isTvModeEnabled.value = prefs.getBoolean("is_tv_mode_enabled", false)
        val savedPlaylists = prefs.getStringSet("tv_mode_playlists", emptySet()) ?: emptySet()
        _tvModePlaylists.value = savedPlaylists
        val includeEvents = prefs.getBoolean("tv_mode_include_events", true)

        val lastChannelJson = prefs.getString("last_channel", null)
        if (lastChannelJson != null) {
            try {
                val channel = jsonFormat.decodeFromString<Channel>(lastChannelJson)
                _selectedChannel.value = channel
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        if (_isTvModeEnabled.value) {
            // Avoid running several TV-mode loads at the same time
            tvModeJob?.cancel()
            tvModeJob = viewModelScope.launch(Dispatchers.IO) {
                try {
                    val allChannels = mutableListOf<Channel>()

                    // 1. Fetch Selected Playlists
                    val categories = liveRepository.getLiveCategories()
                    val selectedCategories = categories.filter { savedPlaylists.contains(it.name) }

                    coroutineScope {
                        val categoryDeferreds = selectedCategories.map { category ->
                            async {
                                try {
                                    liveRepository.getChannelsForCategory(appContext, category.url)
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    emptyList()
                                }
                            }
                        }
                        allChannels.addAll(categoryDeferreds.awaitAll().flatten())
                    }

                    // 1.5 Fetch Selected User Playlists
                    try {
                        val userPlaylists = com.streambd.iptv.data.repository.AppDatabase.getDatabase(appContext).playlistDao().getAllPlaylistsSync()
                        val selectedUserPlaylists = userPlaylists.filter { savedPlaylists.contains(it.title) }

                        coroutineScope {
                            val userDeferreds = selectedUserPlaylists.map { playlist ->
                                async {
                                    try {
                                        val url = playlist.url ?: playlist.filePath ?: ""
                                        if (url.isNotBlank()) {
                                            liveRepository.getChannelsForCategory(appContext, url)
                                        } else emptyList()
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        emptyList()
                                    }
                                }
                            }
                            allChannels.addAll(userDeferreds.awaitAll().flatten())
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }

                    // 2. Fetch Live Events (if included)
                    if (includeEvents) {
                        try {
                            val fullApiUrl = com.streambd.iptv.utils.RemoteConfigManager.getLiveEventsApiUrl()
                            val baseDirectory = fullApiUrl.substringBeforeLast("/")
                            val fileName = fullApiUrl.substringAfterLast("/")

                            val response = com.streambd.iptv.data.api.RetrofitClient.apiService.getLiveEvents(fullApiUrl)
                            val liveEvents = response.events.filter { it.is_live == 1 }

                            coroutineScope {
                                val eventDeferreds = liveEvents.map { event ->
                                    async {
                                        try {
                                            val streamUrl = "$baseDirectory/${event.id}/$fileName"
                                            val streamRes = com.streambd.iptv.data.api.RetrofitClient.apiService.getLiveEventStreams(streamUrl)
                                            if (streamRes.streams.isNotEmpty()) {
                                                val sourcesMap = mutableMapOf<String, String>()
                                                streamRes.streams.forEachIndexed { idx, s ->
                                                    var sName = s.label.takeIf { !it.isNullOrBlank() } ?: "Source ${idx + 1}"
                                                    if (sourcesMap.containsKey(sName)) sName = "$sName (${idx + 1})"
                                                    var srcUrl = s.stream_url ?: ""
                                                    if (s.drm_key != null && s.drm_kid != null) {
                                                        srcUrl += "|drm-type=clearkey|drm-key=${s.drm_kid}:${s.drm_key}"
                                                    }
                                                    sourcesMap[sName] = srcUrl
                                                }

                                                val firstStream = streamRes.streams.first()
                                                var initialUrl = firstStream.stream_url ?: ""
                                                if (firstStream.drm_key != null && firstStream.drm_kid != null) {
                                                    initialUrl += "|drm-type=clearkey|drm-key=${firstStream.drm_kid}:${firstStream.drm_key}"
                                                }

                                                Channel(
                                                    name = event.league ?: "Live Event",
                                                    url = initialUrl,
                                                    group = event.sport ?: "Live",
                                                    logo = event.league_icon ?: "",
                                                    isLiveEvent = true,
                                                    drm = if (firstStream.drm_key != null) com.streambd.iptv.data.models.DrmConfig(
                                                        type = "clearkey",
                                                        rawKeyPair = "${firstStream.drm_kid}:${firstStream.drm_key}"
                                                    ) else null,
                                                    sources = sourcesMap
                                                )
                                            } else null
                                        } catch (e: CancellationException) {
                                            throw e
                                        } catch (e: Exception) {
                                            e.printStackTrace()
                                            null
                                        }
                                    }
                                }
                                allChannels.addAll(eventDeferreds.awaitAll().filterNotNull())
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }

                    // Don't wipe an existing playlist if everything failed to load
                    if (allChannels.isNotEmpty()) {
                        _currentPlaylist.value = allChannels
                    }

                    // If no channel selected, pick the first one
                    if (_selectedChannel.value == null && allChannels.isNotEmpty()) {
                        _selectedChannel.value = allChannels.first()
                    }

                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    fun saveTvModeConfig(enabled: Boolean, playlists: Set<String>, includeEvents: Boolean) {
        val prefs = appContext.getSharedPreferences("tv_mode_prefs", Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean("is_tv_mode_enabled", enabled)
            .putStringSet("tv_mode_playlists", playlists)
            .putBoolean("tv_mode_include_events", includeEvents)
            .remove("last_channel")
            .apply()
        _isTvModeEnabled.value = enabled
        _tvModePlaylists.value = playlists
    }

    fun toggleTvMode(enabled: Boolean) {
        val prefs = appContext.getSharedPreferences("tv_mode_prefs", Context.MODE_PRIVATE)
        prefs.edit().putBoolean("is_tv_mode_enabled", enabled).apply()
        _isTvModeEnabled.value = enabled
    }

    fun selectCategory(category: LiveCategory) {
        _selectedCategory.value = category
        fetchChannelsForCategory(category.name, category.url)
    }

    fun selectChannel(channel: Channel) {
        _selectedChannel.value = channel

        // ── Analytics: track channel selection ──
        // Fires on every channel change: card taps from LiveTv /
        // LiveCategory / LiveEvents / PlaylistChannels screens,
        // player Up/Down channel surfing, number-pad tuning, and
        // saved-channel restore. Throttle-free by design.
        AnalyticsLogger.logChannelPlayed(
            context = appContext,
            name = channel.name,
            group = channel.group,
            url = channel.url
        )

        // Debounced + cancellable so fast channel surfing can't write an older channel last
        saveChannelJob?.cancel()
        saveChannelJob = viewModelScope.launch(Dispatchers.IO) {
            delay(300)
            try {
                val prefs = appContext.getSharedPreferences("tv_mode_prefs", Context.MODE_PRIVATE)
                prefs.edit()
                    .putString("last_channel", jsonFormat.encodeToString(channel))
                    .apply()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        // Lazy load additional quality/server options for portal channels (like Oxoo)
        enrichJob?.cancel()
        if (channel.tokenId != null && channel.tokenId != -1 && channel.sources.size <= 1 && channel.tokenUrl?.contains("single_details") == true) {
            android.util.Log.i("OxooPortal", "enrich trigger: id=${channel.tokenId} name=${channel.name}")
            enrichJob = viewModelScope.launch(Dispatchers.IO) {
                try {
                    val enrichedSources = com.streambd.iptv.utils.OxooPortalHandler.fetchAdditionalSources(channel)
                    if (enrichedSources.size > channel.sources.size) {
                        if (_selectedChannel.value === channel || (_selectedChannel.value?.tokenId == channel.tokenId && _selectedChannel.value?.url == channel.url)) {
                            val updatedChannel = channel.copy(sources = enrichedSources)
                            _selectedChannel.value = updatedChannel
                            _currentPlaylist.value = _currentPlaylist.value.map {
                                if (it.tokenId == channel.tokenId && it.name == channel.name) updatedChannel else it
                            }
                            android.util.Log.i("OxooPortal", "enrich APPLIED: ${channel.sources.size} -> ${enrichedSources.size} sources")
                        } else {
                            android.util.Log.w("OxooPortal", "enrich update SKIPPED: selected channel changed meanwhile")
                        }
                    } else {
                        android.util.Log.w("OxooPortal", "enrich found no new sources for id=${channel.tokenId} (${enrichedSources.size} vs ${channel.sources.size})")
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    android.util.Log.e("OxooPortal", "enrich exception for id=${channel.tokenId}", e)
                    e.printStackTrace()
                }
            }
        }
    }

    fun setCurrentPlaylist(channels: List<Channel>) {
        _playerListContext.value = null // a plain playlist replaces any special list
        _currentPlaylist.value = channels
    }

    /**
     * Finds the channel in the playlist. Falls back to name + url/tokenId matching because the
     * selected channel (e.g. restored from saved JSON, or enriched with extra sources) is often
     * not `equals()` to the instance in the freshly loaded playlist.
     */
    private fun indexOfChannel(playlist: List<Channel>, channel: Channel): Int {
        val exact = playlist.indexOf(channel)
        if (exact != -1) return exact
        return playlist.indexOfFirst {
            it.name == channel.name &&
                (it.url == channel.url || (it.tokenId != null && it.tokenId == channel.tokenId))
        }
    }

    fun selectNextChannel() {
        val currentChannel = _selectedChannel.value ?: return
        val playlist = _currentPlaylist.value
        if (playlist.isEmpty()) return

        val currentIndex = indexOfChannel(playlist, currentChannel)
        val nextIndex = when {
            currentIndex == -1 -> 0
            currentIndex < playlist.size - 1 -> currentIndex + 1
            else -> 0
        }
        selectChannel(playlist[nextIndex])
    }

    fun selectPreviousChannel() {
        val currentChannel = _selectedChannel.value ?: return
        val playlist = _currentPlaylist.value
        if (playlist.isEmpty()) return

        val currentIndex = indexOfChannel(playlist, currentChannel)
        val prevIndex = when {
            currentIndex == -1 -> playlist.size - 1
            currentIndex > 0 -> currentIndex - 1
            else -> playlist.size - 1
        }
        selectChannel(playlist[prevIndex])
    }

    fun tuneToChannelNumber(number: String) {
        val index = number.toIntOrNull()?.minus(1) ?: return
        val playlist = _currentPlaylist.value
        if (index in playlist.indices) {
            selectChannel(playlist[index])
        }
    }

    fun tuneToNextChannel() {
        selectNextChannel()
    }

    fun tuneToPrevChannel() {
        selectPreviousChannel()
    }

    fun selectAddon(addon: Addon) {
        _selectedAddon.value = addon
    }

    fun selectStream(stream: StreamSource) {
        _selectedStream.value = stream
    }

    private var lastFetchedTmdbId: Int? = null
    private var lastFetchedSeason: Int? = null
    private var lastFetchedEpisode: Int? = null
    private var hasCompletedFetchForCurrent: Boolean = false

    // Identifies the latest VOD fetch so results of older/cancelled fetches are ignored
    @Volatile
    private var vodRequestId = 0

    private val _selectedSeason = MutableStateFlow<Int?>(null)
    val selectedSeason: StateFlow<Int?> = _selectedSeason.asStateFlow()

    private val _selectedEpisode = MutableStateFlow<Int?>(null)
    val selectedEpisode: StateFlow<Int?> = _selectedEpisode.asStateFlow()

    fun setSelectedSeason(season: Int?) {
        _selectedSeason.value = season
    }

    fun setSelectedEpisode(episode: Int?) {
        _selectedEpisode.value = episode
    }

    // ═══════════════════════════════════════════════════════════════
    // VOD selection persistence
    //
    // Tracks which TMDB id the current season/episode selection belongs
    // to, so switching to a different title doesn't inherit the previous
    // title's S/E. Returning from SourceSelection on the SAME title
    // restores the last pick instead of resetting to S1E1.
    // ═══════════════════════════════════════════════════════════════
    private var vodSelectionMediaId: Int? = null

    /**
     * Returns the persisted (season, episode) pair only if it belongs
     * to the requested media id. Otherwise returns null so the caller
     * can fall back to defaults.
     */
    fun getVodSelectionFor(mediaId: Int): Pair<Int?, Int?>? {
        if (vodSelectionMediaId != mediaId) return null
        return _selectedSeason.value to _selectedEpisode.value
    }

    /**
     * Persists the user's S/E choice, scoped to a specific media id.
     * Also mirrors into `_selectedSeason` / `_selectedEpisode` so any
     * downstream consumer that reads those flows keeps working.
     */
    fun setVodSelection(mediaId: Int, season: Int?, episode: Int?) {
        vodSelectionMediaId = mediaId
        _selectedSeason.value = season
        _selectedEpisode.value = episode
    }

    /**
     * Clears the persisted S/E selection. Call when leaving VOD
     * entirely, or when the user navigates away from a title they no
     * longer intend to resume.
     */
    fun clearVodSelection() {
        vodSelectionMediaId = null
        _selectedSeason.value = null
        _selectedEpisode.value = null
    }

    /** Call this when leaving SourceSelectionScreen or resetting streams so the next entry triggers a fresh fetch. */
    fun resetVodStreams() {
        // Stop any in-flight fetch so it can't add streams after the reset
        vodJob?.cancel()
        vodRequestId++
        lastFetchedTmdbId = null
        lastFetchedSeason = null
        lastFetchedEpisode = null
        hasCompletedFetchForCurrent = false
        _availableStreams.value = emptyList()
        _isResolvingStreams.value = false
    }

    fun fetchVodStreams(context: Context, type: String, tmdbId: Int, season: Int? = null, episode: Int? = null, forceRefresh: Boolean = false) {
        val isSameMedia = (tmdbId == lastFetchedTmdbId && season == lastFetchedSeason && episode == lastFetchedEpisode)
        if (isSameMedia && !forceRefresh) {
            if (_isResolvingStreams.value || hasCompletedFetchForCurrent) {
                return // Same request is already in-flight or already has completed results
            }
        }
        lastFetchedTmdbId = tmdbId
        lastFetchedSeason = season
        lastFetchedEpisode = episode
        hasCompletedFetchForCurrent = false

        vodJob?.cancel()
        val requestId = ++vodRequestId

        vodJob = viewModelScope.launch {
            _isResolvingStreams.value = true
            _availableStreams.value = emptyList()
            try {
                QuickJsAddonManager.resolveFromAddons(context, type, tmdbId, season, episode) { sources ->
                    if (requestId == vodRequestId) {
                        _availableStreams.update { it + sources }
                    }
                }
                if (requestId == vodRequestId) {
                    hasCompletedFetchForCurrent = true
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                // Only the latest request may clear the loading flag
                if (requestId == vodRequestId) {
                    _isResolvingStreams.value = false
                }
            }
        }
    }

    init {
        fetchLiveCategories()
        // Addons are fetched when the context is available
    }

    /** Refresh the actual category list; repeated taps share the in-flight load. */
    fun fetchLiveCategories() {
        if (_isLoadingLive.value) return
        _isLoadingLive.value = true // reserve synchronously before launch
        _liveCategoriesError.value = false
        viewModelScope.launch {
            try {
                val fresh = liveRepository.getLiveCategories(failOnError = true)
                if (_liveCategories.value != fresh) {
                    // Pending search work must not enqueue URLs from an old list.
                    cancelSearchLoad()
                    val freshUrls = fresh.associate { it.name to it.url }
                    val staleCaches = categoryCacheUrls.filter { (name, url) -> freshUrls[name] != url }.keys.toSet()
                    val staleRequests = categoryRequests.filter { (name, request) -> freshUrls[name] != request.url }.keys.toSet()
                    staleRequests.forEach { name ->
                        // Remove first so an old cancellation/finally cannot
                        // clear the state for a replacement request.
                        categoryRequests.remove(name)?.job?.cancel()
                    }
                    staleCaches.forEach { categoryCacheUrls.remove(it) }
                    if (staleCaches.isNotEmpty()) _categoryChannels.update { it - staleCaches }
                    if (staleRequests.isNotEmpty()) _categoryLoading.update { it - staleRequests }
                    _categoryErrors.update { errors -> errors.filterTo(mutableSetOf()) { it in freshUrls } - staleCaches - staleRequests }
                }
                // Keep the older category route in sync if a name is removed
                // or its URL changes while that screen is open.
                _selectedCategory.value?.let { selected ->
                    _selectedCategory.value = fresh.firstOrNull { it.name == selected.name }
                }
                _liveCategories.value = fresh
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Keep any previously displayed categories on refresh failure.
                _liveCategoriesError.value = true
            } finally {
                _isLoadingLive.value = false
            }
        }
    }

    fun fetchAddons(context: Context? = null) {
        if (context == null || _addonSyncState.value is AddonSyncState.Syncing) return
        val generation = ++addonLoadGeneration
        addonLoadJob?.cancel()
        _isLoadingAddons.value = true
        addonLoadJob = viewModelScope.launch {
            try {
                val addons = QuickJsAddonManager.getAddons(context)
                if (generation == addonLoadGeneration) _addons.value = addons
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("MainViewModel", "Could not load saved addons", e)
            } finally {
                if (generation == addonLoadGeneration) _isLoadingAddons.value = false
            }
        }
    }

    /** Refresh registry and invalidate VOD scripts/results without clearing app data. */
    fun syncAddons() {
        if (_addonSyncState.value is AddonSyncState.Syncing) return
        // A startup fetch must not overwrite the newer manual sync result.
        addonLoadGeneration++
        addonLoadJob?.cancel()
        _isLoadingAddons.value = true
        _addonSyncState.value = AddonSyncState.Syncing
        viewModelScope.launch {
            try {
                val addons = QuickJsAddonManager.syncAddons(appContext)
                _addons.value = addons
                resetVodStreams()
                _vodSourcesRevision.update { it + 1L }
                _addonSyncState.value = AddonSyncState.Success(
                    total = addons.size,
                    enabled = addons.count { it.enabled }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: AddonSyncException) {
                _addonSyncState.value = AddonSyncState.Failure(e.message ?: "Please try again.")
            } catch (e: Exception) {
                android.util.Log.w("MainViewModel", "Addon sync failed", e)
                _addonSyncState.value = AddonSyncState.Failure("Could not sync addons. Please try again.")
            } finally {
                _isLoadingAddons.value = false
                if (_addonSyncState.value is AddonSyncState.Syncing) {
                    _addonSyncState.value = AddonSyncState.Idle
                }
            }
        }
    }

    /**
     * Load a category once, or genuinely refetch it when the user chooses
     * Refresh/Retry. Existing channels remain visible if a refresh fails.
     */
    fun fetchChannelsForCategory(categoryName: String, url: String, force: Boolean = false) {
        startCategoryFetch(categoryName, url, force)
    }

    private fun startCategoryFetch(categoryName: String, url: String, force: Boolean): Job? {
        val existing = categoryRequests[categoryName]
        if (existing != null) {
            if (existing.url == url && existing.job.isActive) return existing.job
            categoryRequests.remove(categoryName)
            existing.job.cancel()
            _categoryLoading.update { it - categoryName }
        }
        // A name can be reused with a different URL after the catalog changes.
        if (_categoryChannels.value.containsKey(categoryName) && categoryCacheUrls[categoryName] != url) {
            categoryCacheUrls.remove(categoryName)
            _categoryChannels.update { it - categoryName }
        }
        if (!force && _categoryChannels.value.containsKey(categoryName)) return null

        val id = ++categoryRequestId
        _categoryLoading.update { it + categoryName }
        _categoryErrors.update { it - categoryName }
        val job = viewModelScope.launch(start = CoroutineStart.LAZY) {
            try {
                val channels = liveRepository.getChannelsForCategory(appContext, url, failOnError = true)
                if (categoryRequests[categoryName]?.id == id) {
                    categoryCacheUrls[categoryName] = url
                    _categoryChannels.update { it + (categoryName to channels) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (categoryRequests[categoryName]?.id == id) {
                    _categoryErrors.update { it + categoryName }
                }
            } finally {
                if (categoryRequests[categoryName]?.id == id) {
                    categoryRequests.remove(categoryName)
                    _categoryLoading.update { it - categoryName }
                }
            }
        }
        categoryRequests[categoryName] = CategoryRequest(url, id, job)
        job.start()
        return job
    }

    /** Preload uncached categories for search, at most three at a time. */
    fun loadAllCategoriesForSearch() {
        if (searchLoadJob?.isActive == true) return
        val pending = _liveCategories.value.filter {
            !_categoryChannels.value.containsKey(it.name) || categoryCacheUrls[it.name] != it.url
        }
        if (pending.isEmpty()) return
        val generation = ++searchLoadGeneration
        _searchLoadProgress.value = 0 to pending.size
        searchLoadJob = viewModelScope.launch {
            var done = 0
            val semaphore = Semaphore(3)
            try {
                coroutineScope {
                    pending.map { category ->
                        async {
                            semaphore.withPermit {
                                // Loads live in viewModelScope so closing search
                                // cannot strand an already opened category.
                                startCategoryFetch(category.name, category.url, force = false)?.join()
                            }
                            done++
                            if (generation == searchLoadGeneration) _searchLoadProgress.value = done to pending.size
                        }
                    }.awaitAll()
                }
            } finally {
                if (generation == searchLoadGeneration) _searchLoadProgress.value = null
            }
        }
    }

    /** Cancel queued search work; up to three already-shared loads may finish. */
    fun cancelSearchLoad() {
        searchLoadGeneration++
        searchLoadJob?.cancel()
        searchLoadJob = null
        _searchLoadProgress.value = null
    }

}

