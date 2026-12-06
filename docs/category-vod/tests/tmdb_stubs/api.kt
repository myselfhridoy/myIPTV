package com.streambd.iptv.data.api
import com.streambd.iptv.data.models.*
class FakeApi {
    var movieCalls = 0
    var searchCalls = 0
    var onMovies: suspend () -> TmdbResponse<TmdbMedia> = { TmdbResponse(listOf(TmdbMedia(1))) }
    var onTv: suspend () -> TmdbResponse<TmdbMedia> = { TmdbResponse(listOf(TmdbMedia(2))) }
    var onDiscoverMovies: suspend (String) -> TmdbResponse<TmdbMedia> = { TmdbResponse(listOf(TmdbMedia(3))) }
    var onDiscoverTv: suspend (String) -> TmdbResponse<TmdbMedia> = { TmdbResponse(listOf(TmdbMedia(4))) }
    var onSearch: suspend (String) -> TmdbResponse<TmdbMedia> = { TmdbResponse(listOf(TmdbMedia(5))) }
    fun reset() {
        movieCalls = 0; searchCalls = 0
        onMovies = { TmdbResponse(listOf(TmdbMedia(1))) }
        onTv = { TmdbResponse(listOf(TmdbMedia(2))) }
        onDiscoverMovies = { TmdbResponse(listOf(TmdbMedia(3))) }
        onDiscoverTv = { TmdbResponse(listOf(TmdbMedia(4))) }
        onSearch = { TmdbResponse(listOf(TmdbMedia(5))) }
    }
    suspend fun getTrendingMovies(key: String): TmdbResponse<TmdbMedia> { movieCalls++; return onMovies() }
    suspend fun getTrendingTv(key: String) = onTv()
    suspend fun discoverMovies(key: String, lang: String) = onDiscoverMovies(lang)
    suspend fun discoverTv(key: String, lang: String) = onDiscoverTv(lang)
    suspend fun searchMulti(key: String, query: String): TmdbResponse<TmdbMedia> { searchCalls++; return onSearch(query) }
    suspend fun getTvDetails(id: Int, key: String) = TmdbTvShowDetails()
    suspend fun getMovieDetails(id: Int, key: String) = TmdbMovieDetails()
}
object RetrofitClient { val tmdbApiService = FakeApi() }
