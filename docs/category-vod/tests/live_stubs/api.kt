package com.streambd.iptv.data.api
class Event(val is_live: Int, val id: String, val league: String?, val sport: String?, val league_icon: String?)
class EventsResponse(val events: List<Event>)
class Stream(val label: String?, val stream_url: String?, val drm_key: String?, val drm_kid: String?)
class StreamsResponse(val streams: List<Stream>)
class FakeApi {
    suspend fun getLiveEvents(url: String) = EventsResponse(emptyList())
    suspend fun getLiveEventStreams(url: String) = StreamsResponse(emptyList())
}
object RetrofitClient { val apiService = FakeApi() }
