@file:Suppress("UNUSED_PARAMETER")
package com.streambd.iptv.utils
import android.content.Context
import com.streambd.iptv.data.models.DrmConfig
import okhttp3.OkHttpClient
object UnsafeOkHttpClient {
 val safe = OkHttpClient()
 fun getUnsafeOkHttpClient(): OkHttpClient = safe
}
object YouTubeExtractor {
 var extracts = 0
 fun isYouTubeUrl(url: String) = url.startsWith("https://youtube.test/")
 suspend fun extractStreamUrl(url: String): ResolvedToken? { extracts++; return ResolvedToken("https://youtube.test/video.m3u8") }
}
data class BypassResult(val url: String, val headers: Map<String, String>?, val content: String? = null)
object InfinityFreeBypass { suspend fun resolve(url: String, headers: Map<String, String>?): BypassResult? = null }
data class JsDecodeResult(val url: String, val drm: DrmConfig? = null)
object JSDecoder { suspend fun decode(context: Context, text: String): JsDecodeResult? = null }
object DlhdResolver { suspend fun resolve(url: String, headers: Map<String, String>?): ResolvedToken? = null }
object WebViewSniffer {
 data class Seen(val url: String, val ua: String?, val scoped: Boolean)
 var calls = mutableListOf<Seen>()
 suspend fun sniff(context: Context, url: String, headers: Map<String,String>?, userAgent: String?, scopedWebSession: Boolean = false): ResolvedToken? {
  calls.add(Seen(url, userAgent, scopedWebSession))
  return ResolvedToken("https://example.test/video.m3u8", webViewScope = WebSessionScope.from("https://example.test/page", "https://example.test/video.m3u8"))
 }
}
