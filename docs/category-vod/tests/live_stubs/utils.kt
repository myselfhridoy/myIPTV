package com.streambd.iptv.utils
import android.content.Context
import com.streambd.iptv.data.models.Addon
import com.streambd.iptv.data.models.Channel
import com.streambd.iptv.data.models.StreamSource
internal class AddonSyncException(message: String): Exception(message)
object AnalyticsLogger { fun logChannelPlayed(context: Context, name: String?, group: String?, url: String?) {} }
object RemoteConfigManager { fun getLiveEventsApiUrl() = "" }
object OxooPortalHandler { suspend fun fetchAdditionalSources(channel: Channel) = emptyMap<String,String>() }
object QuickJsAddonManager {
    var syncCalls = 0
    var onGet: suspend (Context) -> List<Addon> = { emptyList() }
    var onSync: suspend (Context) -> List<Addon> = { emptyList() }
    var onResolve: suspend (Context, String, Int, Int?, Int?, (List<StreamSource>) -> Unit) -> Unit = { _, _, _, _, _, _ -> }
    suspend fun getAddons(context: Context): List<Addon> = onGet(context)
    suspend fun syncAddons(context: Context): List<Addon> { syncCalls++; return onSync(context) }
    suspend fun resolveFromAddons(context: Context, type: String, id: Int, season: Int?, episode: Int?, callback: (List<StreamSource>) -> Unit) =
        onResolve(context, type, id, season, episode, callback)
}
