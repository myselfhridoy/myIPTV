package com.streambd.iptv.utils
import android.content.Context
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
private var checks = 0
private fun verify(v: Boolean, msg: String) { checks++; check(v) { "check $checks: $msg" } }
fun main() = runBlocking {
 val ctx = Context()
 verify(TokenParser.resolveTokenForUrl(ctx, "https://example.test/page", null) == null, "no token means no sniff")
 verify(WebViewSniffer.calls.isEmpty(), "sniffer not called without token")
 verify(TokenParser.resolveTokenForUrl(ctx, "file:///page", "streambd") == null, "reject file URI")
 verify(TokenParser.resolveTokenForUrl(ctx, "https://user:pass@example.test/page", "streambd") == null, "reject userinfo")
 val first = TokenParser.resolveTokenForUrl(ctx, "https://example.test/page", " StreamPlay ")
 verify(first?.webViewScope != null, "WebView scope retained")
 verify(WebViewSniffer.calls.last().scoped, "explicit token uses scoped sniffer")
 verify(WebViewSniffer.calls.last().ua == null, "default UA delegated to WebView")
 TokenParser.resolveTokenForUrl(ctx, "https://example.test/page", "streambd", headers = mapOf("USER-AGENT" to "Device-UA"))
 verify(WebViewSniffer.calls.last().ua == "Device-UA", "explicit UA passed")
 TokenParser.resolveTokenForUrl(ctx, "https://example.test/page", "streambd", headers = mapOf("User-Agent" to "bad\r\nUA"))
 verify(WebViewSniffer.calls.last().ua == null, "bad UA rejected")
 val beforePortal = WebViewSniffer.calls.size
 TokenParser.resolveTokenForUrl(ctx, "https://example.test/portal.php?action=create_link", "streambd")
 verify(WebViewSniffer.calls.size == beforePortal + 1 && WebViewSniffer.calls.last().scoped, "explicit token wins over portal heuristic")
 val beforeYouTube = WebViewSniffer.calls.size
 TokenParser.resolveTokenForUrl(ctx, "https://youtube.test/watch", "streamplay")
 verify(WebViewSniffer.calls.size == beforeYouTube + 1 && YouTubeExtractor.extracts == 0, "explicit token wins over YouTube heuristic")
 val legacy = TokenParser.resolveTokenForUrl(ctx, "https://youtube.test/watch", null)
 verify(legacy?.url == "https://youtube.test/video.m3u8" && YouTubeExtractor.extracts == 1, "ordinary YouTube behavior retained")
 val beforeSpoof = WebViewSniffer.calls.size
 val parsedBefore = android.net.Uri.parses
 withTimeout(2000) { TokenParser.resolveTokenForUrl(ctx, "https://example.test/page?next=sportsupa.sbs&id=1", "streambd") }
 verify(WebViewSniffer.calls.size == beforeSpoof + 1 && android.net.Uri.parses == parsedBefore, "provider shortcut requires actual host, not substring")
 TokenParser.resolveTokenForUrl(ctx, "https://sportsupa.sbs/watch", "streambd")
 verify(android.net.Uri.parses == parsedBefore + 1, "provider shortcut recognises actual host without match id")
 println("PASS: $checks TokenParser web dispatch checks (fake WebView/network)")
}
