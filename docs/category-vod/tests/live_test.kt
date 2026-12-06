package com.streambd.iptv.ui.viewmodels

import android.app.Application
import androidx.lifecycle.TestScopes
import com.streambd.iptv.data.models.Channel
import com.streambd.iptv.data.models.LiveCategory
import com.streambd.iptv.data.repository.LiveRepository as R
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext

private var checks = 0
private fun expect(ok: Boolean, message: String) { checks++; check(ok) { message } }
private fun channel(name: String) = Channel(name, "https://example.test/$name.m3u8")

@OptIn(ExperimentalCoroutinesApi::class)
fun main() = runTest {
    TestScopes.scope = backgroundScope
    val app = Application()
    val oldUrl = "https://example.test/old.m3u"
    val newUrl = "https://example.test/new.m3u"
    val newsOld = LiveCategory("News", oldUrl, "")
    val newsNew = LiveCategory("News", newUrl, "")

    R.reset()
    R.onCategories = { throw IOException("simulated categories failure") }
    val vm = MainViewModel(app)
    expect(vm.isLoadingLive.value, "initial category loading is reserved synchronously")
    runCurrent()
    expect(R.categoryCalls == 1 && vm.liveCategoriesError.value, "initial failure exposes error")
    expect(vm.liveCategories.value.isEmpty() && !vm.isLoadingLive.value, "failure leaves an empty list and ends loading")
    R.onCategories = { listOf(newsOld) }
    vm.fetchLiveCategories(); runCurrent()
    expect(R.categoryCalls == 2 && vm.liveCategories.value == listOf(newsOld), "category Retry performs a new category request")
    expect(!vm.liveCategoriesError.value, "successful category retry clears error")

    val rootGate = CompletableDeferred<Unit>()
    R.onCategories = { rootGate.await(); listOf(newsOld) }
    vm.fetchLiveCategories(); vm.fetchLiveCategories(); vm.fetchLiveCategories()
    runCurrent()
    expect(R.categoryCalls == 3 && vm.isLoadingLive.value, "rapid root refresh taps share one request")
    rootGate.complete(Unit); runCurrent()
    R.onCategories = { throw IOException("offline") }
    vm.fetchLiveCategories(); runCurrent()
    expect(vm.liveCategories.value == listOf(newsOld) && vm.liveCategoriesError.value, "failed refresh preserves old categories")

    R.onChannels = { throw IOException("channel HTTP error") }
    vm.fetchChannelsForCategory("News", oldUrl); runCurrent()
    expect("News" !in vm.categoryChannels.value && "News" in vm.categoryErrors.value, "failed channel request is not cached")
    expect("News" !in vm.categoryLoading.value, "channel failure clears loading")
    R.onChannels = { listOf(channel("fresh")) }
    vm.fetchChannelsForCategory("News", oldUrl, force = true); runCurrent()
    expect(vm.categoryChannels.value["News"] == listOf(channel("fresh")), "channel Retry recovers")
    expect("News" !in vm.categoryErrors.value, "channel Retry clears error")
    val callsAfterSuccess = R.channelCalls
    vm.fetchChannelsForCategory("News", oldUrl); runCurrent()
    expect(R.channelCalls == callsAfterSuccess, "ordinary category open reuses cache")

    val channelGate = CompletableDeferred<Unit>()
    R.onChannels = { channelGate.await(); listOf(channel("refreshed")) }
    vm.fetchChannelsForCategory("News", oldUrl, force = true)
    vm.fetchChannelsForCategory("News", oldUrl, force = true)
    runCurrent()
    expect(R.channelCalls == callsAfterSuccess + 1 && "News" in vm.categoryLoading.value, "force refresh bypasses cache, duplicate taps share in-flight work")
    expect(vm.categoryChannels.value["News"] == listOf(channel("fresh")), "old channels remain visible while refreshing")
    channelGate.complete(Unit); runCurrent()
    expect(vm.categoryChannels.value["News"] == listOf(channel("refreshed")), "successful forced refresh replaces cache")
    R.onChannels = { throw IOException("offline") }
    vm.fetchChannelsForCategory("News", oldUrl, force = true); runCurrent()
    expect(vm.categoryChannels.value["News"] == listOf(channel("refreshed")) && "News" in vm.categoryErrors.value, "failed forced refresh keeps the prior channels and exposes error")

    R.onChannels = { emptyList() }
    vm.fetchChannelsForCategory("News", oldUrl, force = true); runCurrent()
    expect(vm.categoryChannels.value["News"] == emptyList<Channel>() && "News" !in vm.categoryErrors.value, "genuine empty success is distinct from failure")
    val emptyCalls = R.channelCalls
    R.onChannels = { listOf(channel("after-empty")) }
    vm.fetchChannelsForCategory("News", oldUrl); runCurrent()
    expect(R.channelCalls == emptyCalls, "empty successful result is a valid cache entry")
    vm.fetchChannelsForCategory("News", oldUrl, force = true); runCurrent()
    expect(R.channelCalls == emptyCalls + 1 && vm.categoryChannels.value["News"] == listOf(channel("after-empty")), "force can retry a cached empty result")

    vm.selectCategory(newsOld); runCurrent()
    expect(vm.selectedCategory.value == newsOld, "legacy category route remembers its selected category")

    // An old URL may ignore cancellation. It must not overwrite or clear the
    // loading state for a newer request after the category list changes.
    val oldStarted = CompletableDeferred<Unit>()
    val oldLate = CompletableDeferred<Unit>()
    val newGate = CompletableDeferred<Unit>()
    R.onChannels = { url ->
        if (url == oldUrl) {
            oldStarted.complete(Unit)
            try { CompletableDeferred<Unit>().await(); emptyList() }
            catch (e: CancellationException) { withContext(NonCancellable) { oldLate.await(); listOf(channel("stale")) } }
        } else { newGate.await(); listOf(channel("new-url")) }
    }
    vm.fetchChannelsForCategory("News", oldUrl, force = true); runCurrent(); oldStarted.await()
    R.onCategories = { listOf(newsNew) }
    vm.fetchLiveCategories(); runCurrent()
    expect(vm.liveCategories.value == listOf(newsNew) && "News" !in vm.categoryChannels.value, "changed URL invalidates old cached channels")
    expect(vm.selectedCategory.value == newsNew, "legacy category route receives the updated URL")
    vm.fetchChannelsForCategory("News", newUrl); runCurrent()
    expect("News" in vm.categoryLoading.value, "new URL starts despite old cancellation")
    oldLate.complete(Unit); runCurrent()
    expect("News" in vm.categoryLoading.value && "News" !in vm.categoryChannels.value, "late old request cannot publish or clear replacement state")
    newGate.complete(Unit); runCurrent()
    expect(vm.categoryChannels.value["News"] == listOf(channel("new-url")), "new URL result is retained")
    R.onCategories = { emptyList() }
    vm.fetchLiveCategories(); runCurrent()
    expect(vm.selectedCategory.value == null, "removed category is cleared from legacy route")

    // Closing search cancels its queue, not a shared request that a category
    // screen has just opened. No more than three searches begin concurrently.
    R.reset()
    val cats = (1..5).map { LiveCategory("C$it", "https://example.test/$it", "") }
    R.onCategories = { cats }
    val vm2 = MainViewModel(app); runCurrent()
    val gates = cats.associate { it.url to CompletableDeferred<Unit>() }
    val started = mutableListOf<String>()
    var active = 0
    var maxActive = 0
    R.onChannels = { url ->
        started += url; active++; maxActive = maxOf(maxActive, active)
        try { gates.getValue(url).await(); listOf(channel(url.substringAfterLast('/'))) }
        finally { active-- }
    }
    vm2.loadAllCategoriesForSearch(); runCurrent()
    expect(started.size == 3 && maxActive == 3 && vm2.searchLoadProgress.value == (0 to 5), "search preloads at most three")
    vm2.fetchChannelsForCategory(cats[0].name, cats[0].url)
    vm2.cancelSearchLoad(); runCurrent()
    expect(vm2.searchLoadProgress.value == null, "closing search clears progress")
    gates.getValue(cats[0].url).complete(Unit); runCurrent()
    expect(vm2.categoryChannels.value[cats[0].name]?.isNotEmpty() == true, "shared category completes after search closes")
    expect(started.size == 3, "cancelled search does not schedule queued categories")
    gates.values.forEach { it.complete(Unit) }; runCurrent()
    expect(maxActive == 3, "search concurrency remains bounded")

    R.onCategories = { emptyList() }
    vm2.fetchLiveCategories(); runCurrent()
    expect(vm2.liveCategories.value.isEmpty() && !vm2.liveCategoriesError.value, "genuinely empty root list is not an error")
    expect(vm2.categoryChannels.value.isEmpty(), "removed categories clear obsolete channel cache")
    println("LIVE CATEGORY VIEWMODEL: $checks checks passed (fake repository)")
}
