package com.streambd.iptv.utils
import android.content.Context
import com.streambd.iptv.data.models.Channel
import okhttp3.OkHttpClient
object RemoteConfigManager { fun getIptvPlaylistUrl() = "https://example.test/categories" }
object UnsafeOkHttpClient { private val client = OkHttpClient(); fun getUnsafeOkHttpClient() = client }
object YouTubeExtractor {
    fun isYouTubePlaylistUrl(url: String) = false
    suspend fun extractPlaylistChannels(url: String): List<Channel> = emptyList()
}
sealed class JsPlaylistResult {
    data class Success(val m3u: String) : JsPlaylistResult()
    data class Error(val message: String, val exception: Exception? = null) : JsPlaylistResult()
    object Empty : JsPlaylistResult()
}
object QuickJsPlaylistParser {
    var result: JsPlaylistResult = JsPlaylistResult.Empty
    suspend fun executeJsPlaylist(context: Context, jsCode: String, namespace: String) = result
}
object CryptoUtils { fun decryptJson(text: String) = text }
