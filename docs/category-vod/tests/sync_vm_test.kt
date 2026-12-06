package com.streambd.iptv.ui.viewmodels

import android.app.Application
import androidx.lifecycle.TestScopes
import com.streambd.iptv.data.models.Addon
import com.streambd.iptv.data.models.StreamSource
import com.streambd.iptv.utils.AddonSyncException
import com.streambd.iptv.utils.QuickJsAddonManager as Manager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext

private var checks = 0
private fun expect(ok: Boolean, message: String) { checks++; check(ok) { message } }

@OptIn(ExperimentalCoroutinesApi::class)
fun main() = runTest {
    TestScopes.scope = backgroundScope
    val app = Application()
    val vm = MainViewModel(app)
    runCurrent()
    expect(vm.addonSyncState.value is AddonSyncState.Idle, "initial state idle")
    expect(vm.vodSourcesRevision.value == 0L, "initial source revision")

    val oldSource = StreamSource(url = "old", provider = "old")
    val lateSource = StreamSource(url = "late", provider = "old")
    val freshSource = StreamSource(url = "fresh", provider = "new")
    Manager.onResolve = { _, _, _, _, _, callback ->
        callback(listOf(oldSource))
        try { CompletableDeferred<Unit>().await() } catch (e: CancellationException) {
            withContext(NonCancellable) { delay(10); callback(listOf(lateSource)) }
            throw e
        }
    }
    vm.fetchVodStreams(app, "movie", 100)
    runCurrent()
    expect(vm.availableStreams.value == listOf(oldSource) && vm.isResolvingStreams.value, "in-flight old source visible")

    val syncGate = CompletableDeferred<Unit>()
    val enabled = Addon("a", "A", "https://example.com/a.js", true)
    val disabled = Addon("b", "B", "https://example.com/b.js", false)
    Manager.onSync = { syncGate.await(); listOf(enabled, disabled) }
    vm.syncAddons()
    vm.syncAddons()
    expect(vm.addonSyncState.value is AddonSyncState.Syncing, "busy reserved before launch")
    runCurrent()
    expect(Manager.syncCalls == 1 && vm.isLoadingAddons.value, "duplicate taps start just one sync")
    expect(vm.availableStreams.value == listOf(oldSource), "in-progress sync leaves old sources available")
    syncGate.complete(Unit); runCurrent()
    expect(vm.addonSyncState.value == AddonSyncState.Success(2, 1), "success includes actual counts")
    expect(vm.addons.value == listOf(enabled, disabled), "new registry published to viewmodel")
    expect(vm.vodSourcesRevision.value == 1L && vm.availableStreams.value.isEmpty(), "success resets results and requests UI re-fetch")
    expect(!vm.isResolvingStreams.value && !vm.isLoadingAddons.value, "success clears loading state")
    advanceTimeBy(11); runCurrent()
    expect(vm.availableStreams.value.isEmpty(), "late old callback ignored after reset")
    Manager.onResolve = { _, _, _, _, _, callback -> callback(listOf(freshSource)) }
    vm.fetchVodStreams(app, "movie", 100); runCurrent()
    expect(vm.availableStreams.value == listOf(freshSource), "same media can fetch new sources after sync")

    Manager.onSync = { throw AddonSyncException("The addon registry returned HTTP 503.") }
    vm.syncAddons(); runCurrent()
    expect(vm.addonSyncState.value == AddonSyncState.Failure("The addon registry returned HTTP 503."), "failure appears in state")
    expect(vm.vodSourcesRevision.value == 1L && vm.availableStreams.value == listOf(freshSource), "failed sync preserves sources and revision")
    expect(vm.addons.value == listOf(enabled, disabled) && !vm.isLoadingAddons.value, "failure preserves addon list and clears loading")
    Manager.onSync = { listOf(enabled) }
    vm.syncAddons(); runCurrent()
    expect(vm.addonSyncState.value == AddonSyncState.Success(1, 1), "retry succeeds")
    expect(vm.vodSourcesRevision.value == 2L && vm.availableStreams.value.isEmpty(), "successful retry resets sources once")

    // Old startup work may ignore cancellation and return after manual sync.
    val loadStarted = CompletableDeferred<Unit>()
    Manager.onGet = {
        loadStarted.complete(Unit)
        try { CompletableDeferred<Unit>().await(); emptyList() }
        catch (e: CancellationException) { withContext(NonCancellable) { delay(10); listOf(disabled) } }
    }
    vm.fetchAddons(app); runCurrent(); loadStarted.await()
    val slowSync = CompletableDeferred<Unit>()
    Manager.onSync = { slowSync.await(); listOf(enabled) }
    vm.syncAddons(); runCurrent()
    vm.fetchAddons(app); runCurrent()
    advanceTimeBy(11); runCurrent()
    expect(vm.isLoadingAddons.value, "late old load cannot clear manual sync busy flag")
    slowSync.complete(Unit); runCurrent()
    expect(vm.addons.value == listOf(enabled), "cancelled startup load cannot overwrite manual sync")
    expect(vm.addonSyncState.value == AddonSyncState.Success(1, 1), "manual sync remains successful")

    Manager.onSync = { throw IllegalStateException("secret URL") }
    vm.syncAddons(); runCurrent()
    val genericFailure = vm.addonSyncState.value as AddonSyncState.Failure
    expect(!genericFailure.message.contains("secret") && genericFailure.message.contains("try again"), "unexpected errors are sanitized")
    println("MAIN VIEWMODEL ADDON SYNC: $checks checks passed")
}
