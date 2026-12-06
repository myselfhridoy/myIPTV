package com.streambd.iptv.data.repository
import android.content.Context
import com.streambd.iptv.data.api.RetrofitClient
import com.streambd.iptv.data.models.LiveCategoryResponse
import com.streambd.iptv.data.models.PlaylistInfo
import com.streambd.iptv.utils.JsPlaylistResult
import com.streambd.iptv.utils.M3UParser
import com.streambd.iptv.utils.QuickJsPlaylistParser
import com.streambd.iptv.utils.WebVerificationSupport
import com.sun.net.httpserver.HttpServer
import java.io.IOException
import java.net.InetSocketAddress
import java.net.URLEncoder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking

private var checks = 0
private fun expect(ok: Boolean, message: String) { checks++; check(ok) { message } }
private suspend fun expectFailure(message: String, block: suspend () -> Unit) {
    var failed = false
    try { block() } catch (e: IOException) { failed = true }
    expect(failed, message)
}
fun main() = runBlocking {
    val repo = LiveRepository()
    val ctx = Context()
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    val m3u = "#EXTM3U\n#EXTINF:-1,Example\nhttps://example.test/live.m3u8\n"
    fun route(path: String, code: Int, body: String) {
        server.createContext(path) { exchange ->
            val bytes = body.toByteArray()
            exchange.sendResponseHeaders(code, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
    }
    route("/ok.m3u", 200, m3u)
    route("/empty.m3u", 200, "#EXTM3U\n")
    route("/fail", 503, "offline")
    route("/playlist.js", 200, "// JS PLAYLIST\nfunction generatePlaylist() {}")
    route("/oxoo-ok/all_tv_channel_by_category", 200, """[{"title":"Sports","channels":[{"live_tv_id":7,"tv_name":"Sports One","stream_url":"https://example.test/one.m3u8","stream_label":"HD"}]}]""")
    route("/oxoo-empty/all_tv_channel_by_category", 200, "[]")
    route("/oxoo-fail/all_tv_channel_by_category", 401, "denied")
    route("/oxoo-bad/all_tv_channel_by_category", 200, "not a channel array")
    route("/proxy-ok", 200, """{"channels":[{"title":"News","url":"https://example.test/live.m3u8"}]}""")
    server.start()
    try {
        val base = "http://127.0.0.1:${server.address.port}"
        val loaded = repo.getChannelsForCategory(ctx, "$base/ok.m3u", failOnError = true)
        expect(loaded.single().name == "Example", "successful normal M3U parsed")
        expect(repo.getChannelsForCategory(ctx, "$base/empty.m3u", failOnError = true).isEmpty(), "valid empty M3U returns empty without throwing")
        expectFailure("strict channel HTTP failure is reported") { repo.getChannelsForCategory(ctx, "$base/fail", failOnError = true) }
        expect(repo.getChannelsForCategory(ctx, "$base/fail").isEmpty(), "legacy channel caller retains empty-list behavior")
        QuickJsPlaylistParser.result = JsPlaylistResult.Error("script failed")
        expectFailure("strict script error is reported") { repo.getChannelsForCategory(ctx, "$base/playlist.js", failOnError = true) }
        QuickJsPlaylistParser.result = JsPlaylistResult.Empty
        expect(repo.getChannelsForCategory(ctx, "$base/playlist.js", failOnError = true).isEmpty(), "explicit empty script result is not an exception")
        QuickJsPlaylistParser.result = JsPlaylistResult.Success(m3u)
        expect(repo.getChannelsForCategory(ctx, "$base/playlist.js", failOnError = true).single().name == "Example", "successful script output parsed")
        val proxyUrl = "myiptv://proxy?url=" + URLEncoder.encode("$base/proxy-ok", "UTF-8") + "&array_path=channels&stream_field=url"
        expect(repo.getChannelsForCategory(ctx, proxyUrl, failOnError = true).single().name == "News", "proxy playlist still parsed")
        val badProxy = "myiptv://proxy?url=" + URLEncoder.encode("$base/fail", "UTF-8")
        expectFailure("proxy HTTP error is reported in strict mode") { repo.getChannelsForCategory(ctx, badProxy, failOnError = true) }
        expectFailure("proxy missing URL is reported in strict mode") { repo.getChannelsForCategory(ctx, "myiptv://proxy", failOnError = true) }
        expectFailure("missing local file is reported in strict mode") { repo.getChannelsForCategory(ctx, "content://missing", failOnError = true) }

        val portal = "$base/oxoo-ok?portal=oxoo&key=demo"
        val oxoo = repo.getChannelsForCategory(ctx, portal, failOnError = true).single()
        expect(oxoo.name == "Sports One" && oxoo.group == "Sports" && oxoo.tokenId == 7, "Oxoo success preserves channel metadata")
        expect(oxoo.sources["HD"] == "https://example.test/one.m3u8" && oxoo.tokenUrl?.contains("single_details") == true, "Oxoo source enrichment metadata retained")
        expect(repo.getChannelsForCategory(ctx, "$base/oxoo-empty?portal=oxoo", failOnError = true).isEmpty(), "Oxoo valid empty array is not an error")
        expectFailure("strict Oxoo HTTP error is reported") { repo.getChannelsForCategory(ctx, "$base/oxoo-fail?portal=oxoo", failOnError = true) }
        expect(repo.getChannelsForCategory(ctx, "$base/oxoo-fail?portal=oxoo").isEmpty(), "legacy Oxoo HTTP failure still falls back to empty")
        expectFailure("strict Oxoo malformed response is reported") { repo.getChannelsForCategory(ctx, "$base/oxoo-bad?portal=oxoo", failOnError = true) }

        RetrofitClient.apiService.onCategories = { throw IOException("offline") }
        expectFailure("strict category API failure is reported") { repo.getLiveCategories(failOnError = true) }
        expect(repo.getLiveCategories().isEmpty(), "legacy category API caller gets empty on failure")
        RetrofitClient.apiService.onCategories = { throw CancellationException("cancel") }
        var cancelled = false
        try { repo.getLiveCategories() } catch (e: CancellationException) { cancelled = true }
        expect(cancelled, "cancellation is not turned into an empty response")
        RetrofitClient.apiService.onCategories = { listOf(LiveCategoryResponse(mapOf("Sports" to PlaylistInfo("https://example.test/sports.m3u", "")))) }
        expect(repo.getLiveCategories(failOnError = true).single().name == "Sports", "category success maps correctly")

        // User-provided URL is parsed only; this test does not contact that site.
        val page = "https://playsza.ru/live.php?id=willow"
        val line = "$page|tokenUrl=streambd"
        val parsed = M3UParser.parseUrlHeaders(line)
        expect(parsed.cleanUrl == page && parsed.custom["tokenurl"] == "streambd", "page query and WebView token are separated")
        expect(parsed.headers.isEmpty(), "token is not treated as an HTTP header")
        val item = M3UParser.parsePlaylist("#EXTM3U\n#EXTINF:-1,Willow\n$line\n").single()
        expect(item.url == line && item.tokenUrl == "streambd", "M3U channel stores WebView token")
        val target = WebVerificationSupport.forLive(item, item.url)
        expect(target?.url == page && target.userAgent == null, "manual verification targets the clean page URL")
        expect(WebVerificationSupport.isWebViewToken("streamPlay"), "streamPlay alias also selects WebView")
        println("LIVE REPOSITORY AND M3U PARSER: $checks checks passed (local HTTP/fake Android)")
    } finally { server.stop(0) }
}
