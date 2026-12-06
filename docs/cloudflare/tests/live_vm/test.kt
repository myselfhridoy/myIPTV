package com.streambd.iptv.ui.viewmodels
import android.app.Application
import android.content.Context
import com.streambd.iptv.data.models.Channel
import com.streambd.iptv.utils.MediaResolver
import com.streambd.iptv.utils.ResolvedMediaParams
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.newSingleThreadContext
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.test.resetMain

private var n = 0
private fun checkIt(v: Boolean, msg: String) { n++; check(v) { "check $n: $msg" } }
private suspend fun waitUntil(test: () -> Boolean) { repeat(500) { if (test()) return; delay(5) }; error("timed out") }
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class, kotlinx.coroutines.DelicateCoroutinesApi::class)
fun main() = runBlocking {
    val main = newSingleThreadContext("test-main")
    Dispatchers.setMain(main)
    try {
        val vm = LivePlayerViewModel(Application())
        val foreground = Context()
        val channel = Channel("Channel", "https://example.com", tokenUrl = "streambd")
        val first = CompletableDeferred<ResolvedMediaParams?>()
        MediaResolver.gates.add(first)
        vm.resolveChannel(channel, channel.url, foreground)
        waitUntil { MediaResolver.calls.get() == 1 }
        checkIt(MediaResolver.contexts.peek() === foreground, "foreground context reaches resolver")
        checkIt(vm.isLoading.value, "initial resolver loading")
        vm.pauseResolutionForVerification()
        checkIt(!vm.isLoading.value, "verification cancels loading")
        checkIt(!vm.resolutionFailed.value, "intentional pause is not a resolver failure")
        checkIt(vm.currentMediaSource.value == null, "no old source during verification")
        first.complete(ResolvedMediaParams("stale"))
        delay(100)
        checkIt(vm.currentMediaSource.value == null && !vm.resolutionFailed.value, "late cancelled result ignored")

        val second = CompletableDeferred<ResolvedMediaParams?>()
        MediaResolver.gates.add(second)
        vm.retryResolution(channel, channel.url, foreground)
        waitUntil { MediaResolver.calls.get() == 2 }
        checkIt(!vm.resolutionFailed.value && vm.isLoading.value, "retry clears error")
        second.complete(ResolvedMediaParams("fresh"))
        waitUntil { vm.currentMediaSource.value?.name == "fresh" && !vm.isLoading.value }
        checkIt(!vm.resolutionFailed.value, "fresh result accepted")

        val third = CompletableDeferred<ResolvedMediaParams?>()
        MediaResolver.gates.add(third)
        vm.resolveChannel(channel, channel.url, foreground)
        waitUntil { MediaResolver.calls.get() == 3 }
        checkIt(vm.currentMediaSource.value == null, "web tokens are never read from cache")
        third.complete(ResolvedMediaParams("fresh-again"))
        waitUntil { vm.currentMediaSource.value?.name == "fresh-again" && !vm.isLoading.value }
        checkIt(true, "repeat web resolution publishes fresh source")

        val fourth = CompletableDeferred<ResolvedMediaParams?>()
        MediaResolver.gates.add(fourth)
        vm.retryResolution(channel, channel.url, foreground)
        waitUntil { MediaResolver.calls.get() == 4 }
        fourth.complete(null)
        waitUntil { vm.resolutionFailed.value && !vm.isLoading.value }
        checkIt(vm.currentMediaSource.value == null, "null resolution shows error")

        val fifth = CompletableDeferred<ResolvedMediaParams?>()
        MediaResolver.gates.add(fifth)
        vm.resolveChannel(channel, channel.url, foreground)
        waitUntil { MediaResolver.calls.get() == 5 }
        vm.cancelForegroundResolution()
        fifth.complete(ResolvedMediaParams("closed-screen"))
        delay(100)
        checkIt(vm.currentMediaSource.value == null && !vm.isLoading.value && !vm.resolutionFailed.value,
            "screen exit cancels foreground and prevents late publication")

        val inline = Channel("Inline", "https://example.com/page|tokenurl=streamplay")
        vm.prefetchChannels(listOf(channel, inline, channel.copy(name = "other", tokenUrl = " StreamPlay ")), 0)
        val beforePrefetch = MediaResolver.calls.get()
        delay(1700)
        checkIt(MediaResolver.calls.get() == beforePrefetch, "interactive token including inline form not prefetched")
        vm.stopPrefetch()

        val ordinary = Channel("Ordinary", "https://example.com/ordinary")
        val sixth = CompletableDeferred<ResolvedMediaParams?>()
        MediaResolver.gates.add(sixth)
        vm.resolveChannel(ordinary, ordinary.url)
        waitUntil { MediaResolver.calls.get() == 6 }
        sixth.complete(ResolvedMediaParams("ordinary-cached"))
        waitUntil { vm.currentMediaSource.value?.name == "ordinary-cached" && !vm.isLoading.value }
        MediaResolver.blockBuild.set(true)
        val worker = Thread { vm.resolveChannel(ordinary, ordinary.url) }
        worker.start()
        waitUntil { MediaResolver.entered.count == 0L }
        vm.cancelForegroundResolution()
        MediaResolver.release.countDown()
        worker.join(2000)
        checkIt(!worker.isAlive, "cached build returned after cancellation")
        checkIt(vm.currentMediaSource.value == null && !vm.isLoading.value && !vm.resolutionFailed.value,
            "cancel cannot be overwritten by cached fast path")
        checkIt(MediaResolver.calls.get() == 6, "ordinary source still uses its cache")
        println("PASS: $n Live verification cancellation/retry/prefetch/cache checks (fake resolver)")
    } finally {
        MediaResolver.release.countDown()
        Dispatchers.resetMain()
        main.close()
    }
}
