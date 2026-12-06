package com.streambd.iptv.utils

import com.google.gson.Gson
import com.streambd.iptv.data.models.Addon
import java.io.IOException
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import okhttp3.MediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody
import okio.Buffer
import okio.BufferedSource
import okio.ForwardingSource
import okio.buffer

private var checks = 0
private fun expect(ok: Boolean, message: String) {
    checks++
    check(ok) { message }
}
private suspend fun expectSyncFailure(message: String, operation: suspend () -> Unit) {
    var failure: AddonSyncException? = null
    try { operation() } catch (e: AddonSyncException) { failure = e }
    expect(failure != null, message)
}

private class Fixture(initial: List<Addon> = emptyList()) {
    val preferences = mutableMapOf<String, String>()
    var registry = "[]"
    var registryError: Exception? = null
    var registryCalls = 0
    var writes = 0
    var allowWrite = true
    var scripts = mutableMapOf<String, String>()
    var scriptCalls = 0
    val store: VodAddonStore
    init {
        if (initial.isNotEmpty()) preferences["addons_list"] = Gson().toJson(initial)
        preferences["unrelated"] = "keep-me"
        store = VodAddonStore(
            readSavedJson = { preferences["addons_list"] },
            writeSavedJson = { value ->
                writes++
                if (allowWrite) preferences["addons_list"] = value
                allowWrite
            },
            fetchRegistry = {
                registryCalls++
                registryError?.let { throw it }
                registry
            },
            fetchScript = { addon ->
                scriptCalls++
                scripts[addon.url] ?: throw IOException("missing fake script")
            }
        )
    }
}

private class TrackingBody(private val text: String) : ResponseBody() {
    val closed = AtomicBoolean(false)
    private val source = object : ForwardingSource(Buffer().writeUtf8(text)) {
        override fun close() { closed.set(true); super.close() }
    }.buffer()
    override fun contentType(): MediaType? = null
    override fun contentLength(): Long = text.toByteArray().size.toLong()
    override fun source(): BufferedSource = source
}

fun main() = runBlocking {
    val old = Addon("old", "Old name", "https://addons.example/old.js", true)
    val retained = Addon("local", "Previously saved", "https://addons.example/local.js", true)
    val f = Fixture(listOf(old, retained))
    f.scripts[old.url] = "old version"
    val initial = f.store.snapshot()
    expect(initial.addons == listOf(old, retained), "startup uses saved addons")
    expect(f.registryCalls == 0, "nonempty saved list does not fetch on startup")
    expect(f.store.scriptFor(initial, old) == "old version", "script downloaded")
    expect(f.store.scriptFor(initial, old) == "old version" && f.scriptCalls == 1, "script is cached")
    f.registry = """[
      {"id":"old","name":"New name","url":"https://addons.example/new.js","enabled":false},
      {"id":"flixhub","name":"FlixHub","url":"https://addons.example/flixhub.js"}
    ]""".trimIndent()
    val updated = f.store.sync()
    expect(f.registryCalls == 1, "manual sync really fetches registry")
    expect(f.scriptCalls == 1, "sync invalidates scripts but does not claim they were downloaded")
    expect(updated.addons.size == 3, "new addon added and saved-only addon retained")
    expect(updated.addons[0] == Addon("old", "New name", "https://addons.example/new.js", false), "name URL and enabled all update")
    expect(updated.addons[1] == retained, "absent saved addon is retained")
    expect(updated.addons[2].enabled, "missing enabled defaults to true")
    expect(f.preferences["unrelated"] == "keep-me", "unrelated preferences are untouched")
    expect(!f.store.isCurrent(initial) && f.store.isCurrent(updated), "sync advances generation")
    expect(f.store.scriptFor(initial, old) == null, "old snapshot cannot access scripts")
    f.scripts[updated.addons[0].url] = "changed URL code"
    expect(f.store.scriptFor(updated, updated.addons[0]) == "changed URL code", "changed URL cannot reuse old script")
    val flix = updated.addons[2]
    f.scripts[flix.url] = "flixhub version 1"
    expect(f.store.scriptFor(updated, flix) == "flixhub version 1", "new addon script loads")
    f.scripts[flix.url] = "flixhub version 2"
    expect(f.store.scriptFor(updated, flix) == "flixhub version 1", "same-process cache stays until sync")
    val updatedAgain = f.store.sync()
    expect(updatedAgain.generation > updated.generation, "unchanged registry still invalidates scripts")
    expect(f.store.scriptFor(updatedAgain, flix) == "flixhub version 2", "same URL reloads changed script")
    val restored = VodAddonStore(
        readSavedJson = { f.preferences["addons_list"] }, writeSavedJson = { false },
        fetchRegistry = { error("restored saved list should not need network") },
        fetchScript = { "unused" }
    ).snapshot()
    expect(restored.addons == updatedAgain.addons, "updated list persists for next app start")
    f.registry = """[{"id":"old","name":"New name","url":"https://addons.example/new.js","enabled":"true"}]"""
    val enabledUpdate = f.store.sync()
    expect(enabledUpdate.addons.first { it.id == "old" }.enabled, "string boolean compatibility")

    // Failed sync must leave existing list, cache and unrelated preferences alone.
    val beforeFailure = f.store.snapshot()
    f.scripts[flix.url] = "cache before failure"
    expect(f.store.scriptFor(beforeFailure, flix) == "cache before failure", "prime cache for failure checks")
    val jsonBeforeFailure = f.preferences["addons_list"]
    val writesBeforeFailure = f.writes
    f.registryError = AddonSyncException("simulated offline")
    expectSyncFailure("network failure is surfaced") { f.store.sync() }
    expect(f.store.snapshot() == beforeFailure, "failed sync keeps current snapshot")
    expect(f.preferences["addons_list"] == jsonBeforeFailure && f.preferences["unrelated"] == "keep-me", "network failure writes nothing")
    expect(f.store.scriptFor(beforeFailure, flix) == "cache before failure", "failed sync keeps script cache")
    f.registryError = null
    val invalidPayloads = listOf(
        "", "null", "{}", "[null]", "[1]", "[{\"id\":\"x\"}]",
        "[{\"id\":\"x\",\"name\":\"X\",\"url\":\"file:///data/x\"}]",
        "[{\"id\":\"x\",\"name\":\"X\",\"url\":\"https://example.com/x\",\"enabled\":1}]",
        "[{\"id\":\"x\",\"name\":\"X\",\"url\":\"https://example.com/x\"}," +
            "{\"id\":\"x\",\"name\":\"X2\",\"url\":\"https://example.com/y\"}]"
    )
    for (invalid in invalidPayloads) {
        f.registry = invalid
        expectSyncFailure("invalid registry must fail: $invalid") { f.store.sync() }
        expect(f.store.snapshot() == beforeFailure && f.preferences["addons_list"] == jsonBeforeFailure,
            "invalid registry leaves previous list unchanged")
    }
    expect(f.writes == writesBeforeFailure, "no writes for failed/invalid registry")
    f.registry = """[{"id":"new","name":"New","url":"https://addons.example/newer.js","enabled":true}]"""
    f.allowWrite = false
    expectSyncFailure("preference write failure is reported") { f.store.sync() }
    expect(f.store.snapshot() == beforeFailure, "failed write does not publish new snapshot")
    expect(f.store.scriptFor(beforeFailure, flix) == "cache before failure", "failed write does not invalidate cache")
    f.allowWrite = true
    f.registry = "[]"
    val emptyRemote = f.store.sync()
    expect(emptyRemote.addons == beforeFailure.addons, "empty remote registry preserves saved-only entries")

    val badSaved = Fixture()
    badSaved.preferences["addons_list"] = "{invalid saved json"
    expectSyncFailure("invalid saved data is not silently overwritten") { badSaved.store.sync() }
    expect(badSaved.preferences["addons_list"] == "{invalid saved json" && badSaved.writes == 0, "invalid saved data preserved")
    val firstRun = Fixture()
    firstRun.registryError = IOException("offline")
    expect(firstRun.store.snapshot().addons.isEmpty(), "offline first run has empty fallback")
    firstRun.registryError = null
    firstRun.registry = """[{"id":"a","name":"A","url":"https://addons.example/a.js"}]"""
    expect(firstRun.store.sync().addons.single().id == "a", "manual retry recovers from offline startup")

    // Old script response is deliberately released AFTER a successful sync.
    val raceOld = Addon("race", "Race", "https://addons.example/race.js", true)
    var raceSaved = Gson().toJson(listOf(raceOld))
    val oldDownloadStarted = CompletableDeferred<Unit>()
    val releaseOldDownload = CompletableDeferred<Unit>()
    var raceCalls = 0
    val raceStore = VodAddonStore(
        readSavedJson = { raceSaved },
        writeSavedJson = { raceSaved = it; true },
        fetchRegistry = { """[{"id":"race","name":"Race","url":"https://addons.example/race.js","enabled":true}]""" },
        fetchScript = {
            raceCalls++
            if (raceCalls == 1) {
                oldDownloadStarted.complete(Unit)
                releaseOldDownload.await()
                "obsolete"
            } else "fresh"
        }
    )
    val raceSnapshot = raceStore.snapshot()
    val pendingOld = async(start = CoroutineStart.UNDISPATCHED) { raceStore.scriptFor(raceSnapshot, raceOld) }
    oldDownloadStarted.await()
    val raceNew = raceStore.sync()
    expect(raceStore.scriptFor(raceNew, raceOld) == "fresh", "new generation fetches fresh script")
    releaseOldDownload.complete(Unit)
    expect(pendingOld.await() == null, "late pre-sync response is discarded")
    expect(raceStore.scriptFor(raceNew, raceOld) == "fresh" && raceCalls == 2, "late response cannot poison cache")

    // Two registry operations are serialized; the second merges the first.
    var serialSaved = Gson().toJson(listOf(old))
    val firstStarted = CompletableDeferred<Unit>()
    val releaseFirst = CompletableDeferred<Unit>()
    var serialCalls = 0
    val serialStore = VodAddonStore(
        readSavedJson = { serialSaved }, writeSavedJson = { serialSaved = it; true },
        fetchRegistry = {
            serialCalls++
            if (serialCalls == 1) {
                firstStarted.complete(Unit); releaseFirst.await()
                """[{"id":"one","name":"One","url":"https://addons.example/one.js"}]"""
            } else """[{"id":"two","name":"Two","url":"https://addons.example/two.js"}]"""
        },
        fetchScript = { "unused" }
    )
    val serialFirst = async(start = CoroutineStart.UNDISPATCHED) { serialStore.sync() }
    firstStarted.await()
    val serialSecond = async(start = CoroutineStart.UNDISPATCHED) { serialStore.sync() }
    expect(serialCalls == 1, "concurrent sync waits for the first registry operation")
    releaseFirst.complete(Unit)
    serialFirst.await()
    val serialFinal = serialSecond.await()
    expect(serialCalls == 2 && serialFinal.addons.map { it.id } == listOf("old", "one", "two"), "serialized syncs do not lose updates")

    val cancellationStarted = CompletableDeferred<Unit>()
    var cancelledRegistry = true
    val cancelFixture = Fixture(listOf(old))
    var cancelSaved = cancelFixture.preferences["addons_list"]
    val cancelStore = VodAddonStore(
        readSavedJson = { cancelSaved }, writeSavedJson = { cancelSaved = it; true },
        fetchRegistry = {
            if (cancelledRegistry) {
                cancellationStarted.complete(Unit)
                CompletableDeferred<Unit>().await()
            }
            "[]"
        },
        fetchScript = { "keep" }
    )
    val cancelSnapshot = cancelStore.snapshot()
    expect(cancelStore.scriptFor(cancelSnapshot, old) == "keep", "prime cancellation cache")
    val cancelledJob = launch(start = CoroutineStart.UNDISPATCHED) { cancelStore.sync() }
    cancellationStarted.await()
    cancelledJob.cancelAndJoin()
    expect(cancelStore.snapshot() == cancelSnapshot && cancelStore.scriptFor(cancelSnapshot, old) == "keep", "cancelled sync preserves state")
    cancelledRegistry = false
    expect(cancelStore.sync().generation > cancelSnapshot.generation, "mutex is released after cancellation")

    // Exercise the production HTTP adapter through real OkHttp callbacks,
    // but with an in-process interceptor (no network/DNS or Android needed).
    val captured = Collections.synchronizedList(mutableListOf<okhttp3.Request>())
    val bodies = Collections.synchronizedList(mutableListOf<TrackingBody>())
    val client = OkHttpClient.Builder().addInterceptor { chain ->
        val req = chain.request()
        captured.add(req)
        if (req.url.encodedPath == "/offline") throw IOException("simulated I/O error")
        val status = if (req.url.encodedPath == "/bad") 503 else 200
        val body = TrackingBody(if (req.url.encodedPath == "/script") "fresh JS" else "[]")
        bodies.add(body)
        Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(status)
            .message(if (status == 200) "OK" else "Unavailable").body(body).build()
    }.build()
    var url = "https://registry.example/list?existing=1"
    val http = VodAddonHttp(client) { url }
    expect(http.fetchRegistry() == "[]", "HTTP registry response read")
    expect(captured.last().header("Cache-Control") == "no-cache", "registry request asks caches to revalidate")
    expect(captured.last().url.toString() == url, "sync does not mutate signed/query URLs")
    expect(bodies.last().closed.get(), "successful registry response is closed")
    url = "https://registry.example/bad"
    var statusMessage = ""
    try { http.fetchRegistry() } catch (e: AddonSyncException) { statusMessage = e.message.orEmpty() }
    expect(statusMessage.contains("HTTP 503"), "non-2xx registry status is surfaced")
    expect(bodies.last().closed.get(), "failed registry response is closed")
    url = "https://registry.example/offline"
    var ioMessage = ""
    try { http.fetchRegistry() } catch (e: AddonSyncException) { ioMessage = e.message.orEmpty() }
    expect(ioMessage.contains("Check your connection") && !ioMessage.contains("registry.example"), "network error is actionable without leaking URL")
    url = "not a valid url"
    expectSyncFailure("invalid registry URL is surfaced") { http.fetchRegistry() }
    val scriptAddon = Addon("a", "A", "https://registry.example/script?token=unchanged")
    expect(http.fetchScript(scriptAddon) == "fresh JS", "HTTP script response read")
    expect(captured.last().header("Cache-Control") == "no-cache", "script request asks caches to revalidate")
    expect(captured.last().url.toString() == scriptAddon.url, "script URL query is unchanged")
    expect(bodies.last().closed.get(), "script response is closed")
    var scriptFailed = false
    try { http.fetchScript(scriptAddon.copy(url = "https://registry.example/bad")) }
    catch (e: IOException) { scriptFailed = e.message.orEmpty().contains("503") }
    expect(scriptFailed && bodies.last().closed.get(), "non-2xx script response fails and closes")

    // Real OkHttp cancellation must release a late response if it arrives.
    val started = CountDownLatch(1)
    val release = CountDownLatch(1)
    val lateBody = TrackingBody("[]")
    val lateClient = OkHttpClient.Builder().addInterceptor { chain ->
        started.countDown()
        release.await(5, TimeUnit.SECONDS)
        Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
            .code(200).message("OK").body(lateBody).build()
    }.build()
    val lateHttp = VodAddonHttp(lateClient) { "https://registry.example/late" }
    val lateJob = launch { try { lateHttp.fetchRegistry() } catch (e: CancellationException) { throw e } }
    expect(withContext(Dispatchers.IO) { started.await(3, TimeUnit.SECONDS) }, "HTTP request started")
    lateJob.cancelAndJoin()
    release.countDown()
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3)
    while (!lateBody.closed.get() && System.nanoTime() < deadline) {
        withContext(Dispatchers.IO) { Thread.sleep(10) }
    }
    expect(lateBody.closed.get(), "late cancelled HTTP response is closed")
    client.dispatcher.executorService.shutdown()
    lateClient.dispatcher.executorService.shutdown()
    client.connectionPool.evictAll()
    lateClient.connectionPool.evictAll()
    println("VOD ADDON SYNC: $checks checks passed")
}
