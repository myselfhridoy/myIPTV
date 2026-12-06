package com.streambd.iptv.utils

import com.streambd.iptv.data.models.Channel
import com.streambd.iptv.data.models.StreamSource
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList

private var checks = 0
private fun verify(ok: Boolean, message: String) {
    checks++
    check(ok) { "Check $checks failed: $message" }
}
private data class Seen(
    val path: String, val cookie: String?, val auth: String?, val custom: String?,
    val callerSecret: String?, val ua: String?, val range: String?, val referer: String?, val origin: String?
)
private fun HttpExchange.capture(): Seen = Seen(
    requestURI.path, requestHeaders.getFirst("Cookie"), requestHeaders.getFirst("Authorization"),
    requestHeaders.getFirst("X-Private"), requestHeaders.getFirst("X-Caller-Secret"),
    requestHeaders.getFirst("User-Agent"), requestHeaders.getFirst("Range"),
    requestHeaders.getFirst("Referer"), requestHeaders.getFirst("Origin")
)
private fun HttpExchange.finish(status: Int = 200) {
    val body = "ok".toByteArray()
    sendResponseHeaders(status, body.size.toLong())
    responseBody.use { it.write(body) }
}

fun main() {
    verify(WebVerificationSupport.isWebViewToken(" StreamPlay "), "trim/case-insensitive token")
    verify(WebVerificationSupport.isWebViewToken("STREAMBD"), "streambd token")
    verify(!WebVerificationSupport.isWebViewToken("crichd"), "other tokens unchanged")
    verify(WebOrigin.from("file:///tmp/test") == null, "reject file URL")
    verify(WebOrigin.from("intent://site") == null, "reject intent URL")
    verify(WebOrigin.from("https://user:secret@example.com/") == null, "reject URL credentials")
    val canonical = WebOrigin.from("https://EXAMPLE.com/path?secret=1")
    verify(canonical == WebOrigin.from("https://example.com:443/other"), "canonical origin")
    verify(canonical != WebOrigin.from("https://sub.example.com/"), "no subdomain wildcard")
    verify(canonical != WebOrigin.from("http://example.com/"), "no scheme downgrade")
    verify(canonical != WebOrigin.from("https://example.com:444/"), "port matters")
    verify(WebSessionScope.from("https://example.com/page", "http://example.com/video") == null, "reject initial HTTPS downgrade")
    val secureScope = WebSessionScope.from("https://example.com/page", "https://cdn.example.com/video")!!
    verify(!secureScope.allowsTransport("http://cdn.example.com/video".toHttpUrl()), "reject redirect downgrade")
    verify(secureScope.allowsTransport("https://cdn.example.com/video".toHttpUrl()), "allow secure transport")
    verify(!secureScope.allowsTransport("https://user:secret@cdn.example.com/video".toHttpUrl()), "reject URL userinfo in requests")

    val live = Channel(
        name = "test", url = "https://origin.example/watch", tokenUrl = "streambd",
        userAgent = "Channel-UA", cookie = "private=never-copy",
        httpReferer = "https://origin.example/", httpHeaders = mapOf("Authorization" to "private")
    )
    val target = WebVerificationSupport.forLive(
        live, "https://origin.example/watch?id=5|tokenurl=streamplay|User-Agent=Source-UA|Cookie=secret"
    )!!
    verify(target.url == "https://origin.example/watch?id=5", "live source URL cleaned")
    verify(target.userAgent == "Source-UA", "source UA wins")
    verify(target.pageHeaders["Referer"] == "https://origin.example/", "page referer retained")
    verify(target.pageHeaders.keys.none { it.equals("Cookie", true) || it.equals("Authorization", true) }, "secrets not navigation headers")
    verify(WebVerificationSupport.forLive(live, "https://origin.example/watch|tokenurl=crichd") == null, "source token overrides channel")
    val vod = StreamSource("https://vod.example/page", provider = "test", tokenUrl = "streambd", headers = mapOf("user-agent" to "Custom-UA"))
    verify(WebVerificationSupport.forVod(vod)?.userAgent == "Custom-UA", "VOD UA")
    verify(WebVerificationSupport.forVod(vod.copy(tokenUrl = "dlhd")) == null, "VOD non-WebView token")
    verify(WebVerificationSupport.forVod(vod.copy(url = "file:///page")) == null, "invalid VOD target")
    val vodInline = vod.copy(url = "https://vod.example/page?id=7|tokenurl=streamplay|User-Agent=Inline-UA")
    val vodTarget = WebVerificationSupport.forVod(vodInline)!!
    verify(vodTarget.url == "https://vod.example/page?id=7", "VOD inline URL cleaned")
    verify(vodTarget.userAgent == "Inline-UA", "VOD inline UA overrides addon")
    verify(WebVerificationSupport.forVod(vod.copy(url = "https://vod.example/page|tokenurl=dlhd")) == null, "VOD inline token overrides addon")
    verify(WebVerificationSupport.explicitUserAgent(mapOf("User-Agent" to "x\r\ny")) == null, "reject malformed UA")
    verify(WebVerificationSupport.pageHeaders(mapOf("Origin" to "x\r\ny")).isEmpty(), "reject malformed header")
    val licenseHeaders = WebVerificationSupport.licensePageHeaders(mapOf(
        "Referer" to "https://origin.example/watch?token=secret#part", "Origin" to "https://origin.example/private",
        "Cookie" to "secret=1", "Authorization" to "secret", "X-Private" to "secret"
    ))
    verify(licenseHeaders == mapOf("Referer" to "https://origin.example/", "Origin" to "https://origin.example"), "DRM headers omit secrets and signed paths")
    verify(WebVerificationSupport.licensePageHeaders(mapOf("Referer" to "https://user:pass@example.com/a")).isEmpty(), "DRM reference rejects URL userinfo")
    verify(WebVerificationSupport.licensePageHeaders(mapOf("Origin" to "null"))["Origin"] == "null", "DRM opaque origin retained")

    val seenA = CopyOnWriteArrayList<Seen>()
    val seenB = CopyOnWriteArrayList<Seen>()
    val cookieLookups = CopyOnWriteArrayList<String>()
    val a = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    val b = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    a.createContext("/") { x ->
        seenA.add(x.capture())
        when (x.requestURI.path) {
            "/stream/start" -> {
                x.responseHeaders.add("Set-Cookie", "native=fresh; Path=/stream; HttpOnly")
                x.responseHeaders.add("Set-Cookie", "secureOnly=secret; Path=/; Secure")
                x.finish()
            }
            "/stream/delete" -> {
                x.responseHeaders.add("Set-Cookie", "native=gone; Max-Age=0; Path=/stream")
                x.finish()
            }
            "/stream/redirect" -> {
                x.responseHeaders.set("Location", "http://127.0.0.1:${b.address.port}/sink")
                x.finish(302)
            }
            else -> x.finish()
        }
    }
    b.createContext("/") { x -> seenB.add(x.capture()); x.finish() }
    a.start(); b.start()
    try {
        val aBase = "http://127.0.0.1:${a.address.port}"
        val bBase = "http://127.0.0.1:${b.address.port}"
        val session = WebSessionScope.from("$aBase/page", "$aBase/stream/start")!!
        verify(session.isFirstParty("$aBase/stream/start".toHttpUrl()), "first-party exact origin")
        verify(!session.isFirstParty("$bBase/sink".toHttpUrl()), "other port is not first party")
        verify(!session.isFirstParty("http://user:password@127.0.0.1:${a.address.port}/".toHttpUrl()), "userinfo not first party")
        val sourceHeaders = mapOf(
            "User-Agent" to "test-webview-ua", "Cookie" to "wrong=static",
            "Authorization" to "private", "X-Private" to "private",
            "Range" to "wrong-range", "Referer" to "$aBase/page?private=query",
            "Origin" to "$aBase/ignored?private=query"
        )
        val interceptor = WebSessionMediaInterceptor(session, sourceHeaders) { url ->
            cookieLookups.add(url)
            if (url.toHttpUrl().encodedPath.startsWith("/stream")) "cf_clearance=browser; Edge-Cache-Cookie=edge; native=browser-old"
            else "outside=browser; native=outside"
        }
        val client = OkHttpClient.Builder().cookieJar(CookieJar.NO_COOKIES)
            .addNetworkInterceptor(interceptor).build()
        fun get(path: String, base: String = aBase) {
            client.newCall(Request.Builder().url(base + path)
                .header("Cookie", "caller=wrong").header("Cookie2", "caller=wrong")
                .header("X-Caller-Secret", "caller-private")
                .header("Range", "bytes=100-200").build()).execute().use {
                verify(it.isSuccessful, "request completed")
            }
        }
        get("/stream/start")
        val first = seenA.last()
        val firstCookie = first.cookie.orEmpty()
        verify(firstCookie.contains("cf_clearance=browser"), "first-party clearance sent")
        verify(firstCookie.contains("Edge-Cache-Cookie=edge"), "edge cookie doesn't discard clearance")
        verify(!firstCookie.contains("wrong"), "caller/static cookies removed")
        verify(first.ua == "test-webview-ua", "same UA reaches media")
        verify(first.range == "bytes=100-200", "per-request range preserved")
        verify(first.auth == "private" && first.custom == "private", "media-origin auth allowed")

        get("/stream/next")
        val nextCookie = seenA.last().cookie.orEmpty()
        verify(nextCookie.contains("native=fresh"), "response cookie available for next segment")
        verify(!nextCookie.contains("native=browser-old"), "fresh response shadows stale browser cookie")
        verify(!nextCookie.contains("secureOnly"), "secure cookie not sent over HTTP")
        get("/outside")
        verify(!seenA.last().cookie.orEmpty().contains("native=fresh"), "native cookie path respected")
        verify(seenA.last().cookie.orEmpty().contains("native=outside"), "different path browser cookie remains")
        get("/stream/delete")
        get("/stream/next")
        verify(!seenA.last().cookie.orEmpty().contains("native="), "deleted cookie does not resurrect older browser value")

        get("/stream/redirect")
        val cross = seenB.last()
        verify(cross.cookie == null, "no browser or native cookies on redirect to other origin")
        verify(cross.auth == null && cross.custom == null && cross.callerSecret == null, "auth and custom headers stripped on redirect")
        verify(cross.referer == "$aBase/" && cross.origin == aBase, "cross-origin references lose path and signed query")
        verify(cross.range == "bytes=100-200", "range survives cross-origin redirect")
        verify(cross.ua == "test-webview-ua", "UA remains consistent on redirect")
        verify(cookieLookups.none { it.toHttpUrl().port == b.address.port }, "never lookup browser cookies for unrelated origin")

        val retryClient = OkHttpClient.Builder().cookieJar(CookieJar.NO_COOKIES)
            .addNetworkInterceptor(WebSessionMediaInterceptor(session, sourceHeaders) { "native=verified-new" }).build()
        retryClient.newCall(Request.Builder().url("$aBase/stream/retry").build()).execute().use {
            verify(it.isSuccessful, "new session request succeeds")
        }
        verify(seenA.last().cookie == "native=verified-new", "new playback store sees fresh verification cookie")

        val downgradeRefClient = OkHttpClient.Builder().cookieJar(CookieJar.NO_COOKIES)
            .addNetworkInterceptor(WebSessionMediaInterceptor(session, mapOf("Referer" to "https://private.example/path?token=secret")) { null }).build()
        downgradeRefClient.newCall(Request.Builder().url("$bBase/sink").build()).execute().use {
            verify(it.isSuccessful, "plain test destination")
        }
        verify(seenB.last().referer == null, "secure Referer is not sent to HTTP")

        val otherMedia = WebSessionScope.from("$aBase/page", "$bBase/video")!!
        val otherLookups = CopyOnWriteArrayList<String>()
        val other = OkHttpClient.Builder().cookieJar(CookieJar.NO_COOKIES)
            .addNetworkInterceptor(WebSessionMediaInterceptor(otherMedia, sourceHeaders) { url ->
                otherLookups.add(url); "cf_clearance=browser"
            }).build()
        other.newCall(Request.Builder().url("$bBase/video").build()).execute().use { verify(it.isSuccessful, "cross-site media request") }
        verify(seenB.last().cookie == null, "iframe/CDN partition is not guessed")
        verify(otherLookups.isEmpty(), "third-party WebView cookie lookup omitted")

        val cookieStore = WebSessionCookieStore(session)
        val url = "$aBase/stream/start".toHttpUrl()
        val scopedCookie = Cookie.parse(url, "foo=bar; Path=/stream")!!
        cookieStore.save(url, listOf(scopedCookie))
        verify(cookieStore.forRequest(url).size == 1, "native store accepts first-party cookie")
        verify(cookieStore.forRequest("$bBase/stream/start".toHttpUrl()).isEmpty(), "store separated by port")
        verify(cookieStore.forRequest("$aBase/other".toHttpUrl()).isEmpty(), "store checks path")
        val deleted = Cookie.parse(url, "foo=; Max-Age=0; Path=/stream")!!
        cookieStore.save(url, listOf(deleted))
        verify(cookieStore.forRequest(url).isEmpty() && "foo" in cookieStore.snapshot(url).shadowNames, "deletion leaves a scoped tombstone")
        cookieStore.save(url, listOf(Cookie.parse(url, "foo=new; Path=/stream")!!))
        verify(cookieStore.forRequest(url).single().value == "new", "fresh response replaces tombstone")
        val many = (1..150).map { Cookie.parse(url, "item$it=value; Path=/stream")!! }
        cookieStore.save(url, many.take(90)); cookieStore.save(url, many.drop(90))
        verify(cookieStore.snapshot(url).shadowNames.size <= 100, "native cookie store remains bounded")

        val httpsScope = WebSessionScope.from("https://secure.example/page", "https://secure.example/stream")!!
        val secureUrl = "https://secure.example/stream".toHttpUrl()
        val secureStore = WebSessionCookieStore(httpsScope)
        secureStore.save(secureUrl, listOf(Cookie.parse(secureUrl, "session=secure; Secure; Path=/")!!))
        verify(secureStore.forRequest(secureUrl).single().value == "secure", "Secure cookie sent over matching HTTPS")
        verify(secureStore.forRequest("http://secure.example/stream".toHttpUrl()).isEmpty(), "secure scope does not send cookies to HTTP")
    } finally {
        a.stop(0); b.stop(0)
    }
    println("PASS: $checks WebView session/headers/cookie policy checks")
}
