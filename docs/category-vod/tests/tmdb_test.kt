package com.streambd.iptv.ui.viewmodels

import android.content.Context
import androidx.lifecycle.TestScopes
import com.streambd.iptv.data.api.RetrofitClient
import com.streambd.iptv.data.catalog.CatalogManager.CatalogRow
import com.streambd.iptv.data.catalog.ProviderCatalogManager as Providers
import com.streambd.iptv.data.models.TmdbMedia
import com.streambd.iptv.data.models.TmdbResponse
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext

private var checks = 0
private fun expect(ok: Boolean, message: String) { checks++; check(ok) { message } }
private fun result(id: Int) = TmdbResponse(listOf(TmdbMedia(id)))

@OptIn(ExperimentalCoroutinesApi::class)
fun main() = runTest {
    TestScopes.scope = backgroundScope
    val api = RetrofitClient.tmdbApiService
    val context = Context()

    api.reset()
    val slow = CompletableDeferred<Unit>()
    api.onDiscoverTv = { lang -> if (lang == "bn") slow.await(); result(4) }
    val vm = TmdbViewModel()
    expect(vm.isHomeLoading.value && !vm.isSearchLoading.value, "home loading reserved before coroutine starts")
    runCurrent()
    expect(vm.trendingMovies.value.isNotEmpty() && vm.isHomeLoading.value, "fast row publishes while a slow row is pending")
    vm.refreshHome(); vm.refreshHome(); runCurrent()
    expect(api.movieCalls == 1, "duplicate home retry taps do not issue another batch")
    slow.complete(Unit); runCurrent()
    expect(!vm.isHomeLoading.value && !vm.homeLoadError.value, "successful home completion")
    expect(vm.banglaTv.value.single().media_type == "tv", "TV discover type is retained")

    api.onTv = { throw IOException("simulated row failure") }
    val previousTv = vm.trendingTv.value
    vm.refreshHome(); runCurrent()
    expect(vm.homeLoadError.value && !vm.isHomeLoading.value, "one failed row surfaces a partial failure")
    expect(vm.trendingMovies.value.isNotEmpty() && vm.trendingTv.value == previousTv, "successful rows publish and previous failed row is retained")
    api.onTv = { result(22) }
    vm.refreshHome(); runCurrent()
    expect(!vm.homeLoadError.value && vm.trendingTv.value.single().id == 22, "home retry restores failed row")

    api.reset()
    api.onTv = { throw IOException("TV failed") }
    val partialVm = TmdbViewModel(); runCurrent()
    expect(partialVm.homeLoadError.value && partialVm.trendingMovies.value.isNotEmpty(), "first load is not blanked by one endpoint failure")
    expect(partialVm.trendingTv.value.isEmpty() && partialVm.hindiMovies.value.isNotEmpty(), "failed row and other successful rows stay independent")

    api.reset()
    api.onMovies = { throw IOException("offline") }
    api.onTv = { throw IOException("offline") }
    api.onDiscoverMovies = { throw IOException("offline") }
    api.onDiscoverTv = { throw IOException("offline") }
    val failedVm = TmdbViewModel(); runCurrent()
    expect(failedVm.homeLoadError.value && !failedVm.isHomeLoading.value && failedVm.trendingMovies.value.isEmpty(), "all-row failure shows retryable error state")
    api.reset(); failedVm.refreshHome(); runCurrent()
    expect(!failedVm.homeLoadError.value && failedVm.trendingMovies.value.isNotEmpty(), "all-row failure can recover on Retry")

    api.reset()
    val homeGate = CompletableDeferred<Unit>()
    api.onMovies = { homeGate.await(); result(1) }
    val raceVm = TmdbViewModel(); runCurrent()
    raceVm.search("test", context)
    expect(raceVm.isSearchLoading.value, "search loading includes debounce")
    advanceTimeBy(301); runCurrent()
    expect(!raceVm.isSearchLoading.value && raceVm.searchResults.value.isNotEmpty(), "search completes")
    expect(raceVm.isHomeLoading.value && !homeGate.isCompleted, "completed search cannot clear home loading")
    homeGate.complete(Unit); runCurrent()
    expect(!raceVm.isHomeLoading.value, "home finishes independently")

    api.reset()
    val homeGate2 = CompletableDeferred<Unit>()
    val searchGate = CompletableDeferred<Unit>()
    api.onMovies = { homeGate2.await(); result(1) }
    api.onSearch = { searchGate.await(); result(5) }
    val reverseVm = TmdbViewModel(); runCurrent()
    reverseVm.search("test", context); advanceTimeBy(301); runCurrent()
    expect(reverseVm.isHomeLoading.value && reverseVm.isSearchLoading.value, "home and search can both be in flight")
    homeGate2.complete(Unit); runCurrent()
    expect(!reverseVm.isHomeLoading.value && reverseVm.isSearchLoading.value, "completed home cannot clear search loading")
    searchGate.complete(Unit); runCurrent()
    expect(!reverseVm.isSearchLoading.value && reverseVm.searchResults.value.single().id == 5, "search finishes independently")

    api.reset()
    val staleRelease = CompletableDeferred<Unit>()
    val newRelease = CompletableDeferred<Unit>()
    api.onSearch = { query ->
        if (query == "old") {
            try { CompletableDeferred<Unit>().await(); result(99) }
            catch (e: CancellationException) { withContext(NonCancellable) { staleRelease.await(); result(99) } }
        } else { newRelease.await(); result(100) }
    }
    val searchVm = TmdbViewModel(); runCurrent()
    searchVm.search("old", context); advanceTimeBy(301); runCurrent()
    searchVm.search("new", context); advanceTimeBy(301); runCurrent()
    staleRelease.complete(Unit); runCurrent()
    expect(searchVm.isSearchLoading.value && searchVm.searchResults.value.isEmpty(), "late cancelled query cannot publish or clear the new spinner")
    newRelease.complete(Unit); runCurrent()
    expect(searchVm.searchResults.value.single().id == 100 && !searchVm.isSearchLoading.value, "latest query wins")

    api.onSearch = { throw IOException("search offline") }
    searchVm.search("retry", context); advanceTimeBy(301); runCurrent()
    expect(searchVm.searchError.value && searchVm.searchResults.value.isEmpty() && !searchVm.isSearchLoading.value, "search error is distinct from no results")
    api.onSearch = { result(42) }
    searchVm.search("retry", context); advanceTimeBy(301); runCurrent()
    expect(!searchVm.searchError.value && searchVm.searchResults.value.single().id == 42, "search Retry issues a new request")
    searchVm.search("", context); runCurrent()
    expect(!searchVm.isSearchLoading.value && !searchVm.searchError.value && searchVm.searchResults.value.isEmpty(), "clearing search resets its state")

    api.reset()
    api.onMovies = { TmdbResponse(emptyList()) }
    api.onTv = { TmdbResponse(emptyList()) }
    api.onDiscoverMovies = { TmdbResponse(emptyList()) }
    api.onDiscoverTv = { TmdbResponse(emptyList()) }
    val emptyVm = TmdbViewModel(); runCurrent()
    expect(!emptyVm.homeLoadError.value && !emptyVm.isHomeLoading.value && emptyVm.trendingMovies.value.isEmpty(), "valid empty home is not a network error")
    // The provider catalog Retry is separate from the VOD home and should
    // continue to start a new provider session when no rows were produced.
    api.reset()
    Providers.starts = 0; Providers.continues = 0; Providers.more = true
    val providerVm = TmdbViewModel(); runCurrent()
    providerVm.loadProviderCatalog(context); runCurrent()
    expect(Providers.starts == 0, "provider load requires a selection")
    providerVm.selectProvider(Providers.ProviderDef("demo"))
    Providers.onStart = { _, _ -> throw IOException("catalog offline") }
    providerVm.loadProviderCatalog(context); runCurrent()
    expect(Providers.starts == 1 && providerVm.providerRows.value.isEmpty() && !providerVm.providerLoading.value, "failed provider session ends with retryable empty rows")
    val providerGate = CompletableDeferred<Unit>()
    val providerRow = CatalogRow("demo", listOf(TmdbMedia(200)))
    Providers.onStart = { _, emit -> providerGate.await(); emit(listOf(providerRow)); listOf(providerRow) }
    providerVm.loadProviderCatalog(context); providerVm.loadProviderCatalog(context); runCurrent()
    expect(Providers.starts == 2 && providerVm.providerLoading.value, "provider Retry starts a fresh session and deduplicates taps")
    providerGate.complete(Unit); runCurrent()
    expect(providerVm.providerRows.value == listOf(providerRow) && !providerVm.providerLoading.value, "provider Retry publishes rows")
    providerVm.loadProviderCatalog(context); runCurrent()
    expect(Providers.starts == 2, "provider rows are not unnecessarily refetched")
    Providers.onContinue = { _, _ -> throw IOException("page offline") }
    providerVm.loadMoreProviderCatalog(context); runCurrent()
    expect(providerVm.providerPageError.value && Providers.continues == 1, "provider pagination has a distinct error")
    providerVm.loadMoreProviderCatalog(context); runCurrent()
    expect(Providers.continues == 1, "failed pagination waits for an explicit retry")
    Providers.onContinue = { _, emit -> emit(listOf(providerRow)); listOf(providerRow) }
    providerVm.loadMoreProviderCatalog(context, retry = true); runCurrent()
    expect(Providers.continues == 2 && !providerVm.providerPageError.value, "provider page Retry is preserved")
    expect(!providerVm.homeLoadError.value, "provider retry does not affect VOD home state")
    println("VOD HOME/SEARCH AND PROVIDER VIEWMODEL: $checks checks passed (fake services)")
}
