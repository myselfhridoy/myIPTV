@file:Suppress("UNUSED_PARAMETER")
package com.streambd.iptv.utils
import android.content.Context
import androidx.media3.exoplayer.source.MediaSource
import com.streambd.iptv.data.models.Channel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

data class ResolvedMediaParams(val url: String, val drm: String? = null)
object MediaResolver {
    val calls = AtomicInteger()
    val contexts = ConcurrentLinkedQueue<Context>()
    val gates = ConcurrentLinkedQueue<CompletableDeferred<ResolvedMediaParams?>>()
    val blockBuild = AtomicBoolean(false)
    var entered = CountDownLatch(1)
    var release = CountDownLatch(1)
    suspend fun resolveMediaParams(context: Context, channel: Channel, sourceUrl: String): ResolvedMediaParams? {
        contexts.add(context)
        calls.incrementAndGet()
        val gate = gates.poll()!!
        // Simulate a badly behaved resolver that delays after cancellation.
        return try { gate.await() } catch (e: CancellationException) {
            withContext(NonCancellable) { gate.await() }
        }
    }
    fun buildMediaSource(context: Context, params: ResolvedMediaParams): MediaSource {
        if (blockBuild.get()) { entered.countDown(); release.await() }
        return MediaSource(params.url)
    }
}
object M3UParser {
    data class ParsedUrl(val custom: Map<String, String>)
    fun parseUrlHeaders(url: String): ParsedUrl {
        val value = Regex("tokenurl=([^|&]+)", RegexOption.IGNORE_CASE).find(url)?.groupValues?.get(1)
        return ParsedUrl(if (value == null) emptyMap() else mapOf("tokenurl" to value))
    }
}
object WebVerificationSupport {
    fun isWebViewToken(value: String?) = value?.trim()?.lowercase() in setOf("streambd", "streamplay")
}
