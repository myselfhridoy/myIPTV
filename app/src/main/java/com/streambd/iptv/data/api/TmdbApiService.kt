package com.streambd.iptv.data.api

import com.streambd.iptv.data.models.TmdbMedia
import com.streambd.iptv.data.models.TmdbResponse
import com.streambd.iptv.data.models.TmdbCredits
import retrofit2.http.GET
import retrofit2.http.Query

interface TmdbApiService {
    
    @GET("trending/movie/week")
    suspend fun getTrendingMovies(
        @Query("api_key") apiKey: String,
        @Query("language") language: String = "en-US",
        @Query("page") page: Int = 1,
        @Query("include_adult") includeAdult: Boolean = false
    ): TmdbResponse<TmdbMedia>

    @GET("trending/tv/week")
    suspend fun getTrendingTv(
        @Query("api_key") apiKey: String,
        @Query("language") language: String = "en-US",
        @Query("page") page: Int = 1,
        @Query("include_adult") includeAdult: Boolean = false
    ): TmdbResponse<TmdbMedia>

    @GET("search/multi")
    suspend fun searchMulti(
        @Query("api_key") apiKey: String,
        @Query("query") query: String,
        @Query("language") language: String = "en-US",
        @Query("page") page: Int = 1,
        @Query("include_adult") includeAdult: Boolean = false
    ): TmdbResponse<TmdbMedia>

    @GET("movie/{movie_id}")
    suspend fun getMovieDetails(
        @retrofit2.http.Path("movie_id") movieId: Int,
        @Query("api_key") apiKey: String,
        @Query("language") language: String = "en-US"
    ): com.streambd.iptv.data.models.TmdbMovieDetails

    @GET("tv/{tv_id}")
    suspend fun getTvDetails(
        @retrofit2.http.Path("tv_id") tvId: Int,
        @Query("api_key") apiKey: String,
        @Query("language") language: String = "en-US"
    ): com.streambd.iptv.data.models.TmdbTvShowDetails

    @GET("tv/{tv_id}/season/{season_number}")
    suspend fun getTvSeasonDetails(
        @retrofit2.http.Path("tv_id") tvId: Int,
        @retrofit2.http.Path("season_number") seasonNumber: Int,
        @Query("api_key") apiKey: String,
        @Query("language") language: String = "en-US"
    ): com.streambd.iptv.data.models.TmdbSeasonDetails

    @GET("movie/{movie_id}/recommendations")
    suspend fun getMovieRecommendations(
        @retrofit2.http.Path("movie_id") movieId: Int,
        @Query("api_key") apiKey: String,
        @Query("language") language: String = "en-US",
        @Query("page") page: Int = 1
    ): TmdbResponse<TmdbMedia>

    @GET("tv/{tv_id}/recommendations")
    suspend fun getTvRecommendations(
        @retrofit2.http.Path("tv_id") tvId: Int,
        @Query("api_key") apiKey: String,
        @Query("language") language: String = "en-US",
        @Query("page") page: Int = 1
    ): TmdbResponse<TmdbMedia>


    @GET("movie/{movie_id}/credits")
    suspend fun getMovieCredits(
        @retrofit2.http.Path("movie_id") movieId: Int,
        @Query("api_key") apiKey: String,
        @Query("language") language: String = "en-US"
    ): TmdbCredits

    @GET("tv/{tv_id}/credits")
    suspend fun getTvCredits(
        @retrofit2.http.Path("tv_id") tvId: Int,
        @Query("api_key") apiKey: String,
        @Query("language") language: String = "en-US"
    ): TmdbCredits

    @GET("discover/movie")
    suspend fun discoverMovies(
        @Query("api_key") apiKey: String,
        @Query("with_original_language") withOriginalLanguage: String,
        @Query("sort_by") sortBy: String = "popularity.desc",
        @Query("page") page: Int = 1,
        @Query("include_adult") includeAdult: Boolean = false
    ): TmdbResponse<TmdbMedia>

    @GET("discover/tv")
    suspend fun discoverTv(
        @Query("api_key") apiKey: String,
        @Query("with_original_language") withOriginalLanguage: String,
        @Query("sort_by") sortBy: String = "popularity.desc",
        @Query("page") page: Int = 1,
        @Query("include_adult") includeAdult: Boolean = false
    ): TmdbResponse<TmdbMedia>

    /** Provider-hub catalogs: movies streaming on a given TMDB watch provider. */
    @GET("discover/movie")
    suspend fun discoverMoviesByProvider(
        @Query("api_key") apiKey: String,
        @Query("with_watch_providers") withWatchProviders: Int,
        @Query("watch_region") watchRegion: String,
        @Query("sort_by") sortBy: String = "popularity.desc",
        @Query("page") page: Int = 1,
        @Query("language") language: String = "en-US",
        @Query("include_adult") includeAdult: Boolean = false
    ): TmdbResponse<TmdbMedia>

    /** Provider-hub catalogs: series streaming on a given TMDB watch provider. */
    @GET("discover/tv")
    suspend fun discoverTvByProvider(
        @Query("api_key") apiKey: String,
        @Query("with_watch_providers") withWatchProviders: Int,
        @Query("watch_region") watchRegion: String,
        @Query("sort_by") sortBy: String = "popularity.desc",
        @Query("page") page: Int = 1,
        @Query("language") language: String = "en-US",
        @Query("include_adult") includeAdult: Boolean = false
    ): TmdbResponse<TmdbMedia>
}
