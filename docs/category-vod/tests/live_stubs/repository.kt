package com.streambd.iptv.data.repository
import android.content.Context
import com.streambd.iptv.data.models.Channel
import com.streambd.iptv.data.models.LiveCategory
import kotlinx.coroutines.CancellationException
class LiveRepository {
    companion object {
        var categoryCalls = 0
        var channelCalls = 0
        var onCategories: suspend () -> List<LiveCategory> = { emptyList() }
        var onChannels: suspend (String) -> List<Channel> = { emptyList() }
        fun reset() { categoryCalls = 0; channelCalls = 0; onCategories = { emptyList() }; onChannels = { emptyList() } }
    }
    suspend fun getLiveCategories(context: Context? = null, failOnError: Boolean = false): List<LiveCategory> {
        categoryCalls++
        return try { onCategories() } catch (e: CancellationException) { throw e } catch (e: Exception) { if (failOnError) throw e else emptyList() }
    }
    suspend fun getChannelsForCategory(context: Context, url: String, failOnError: Boolean = false): List<Channel> {
        channelCalls++
        return try { onChannels(url) } catch (e: CancellationException) { throw e } catch (e: Exception) { if (failOnError) throw e else emptyList() }
    }
}
class Playlist(val title: String, val url: String?, val filePath: String?)
class PlaylistDao { fun getAllPlaylistsSync(): List<Playlist> = emptyList() }
class AppDatabase {
    fun playlistDao() = PlaylistDao()
    companion object { fun getDatabase(context: Context) = AppDatabase() }
}
