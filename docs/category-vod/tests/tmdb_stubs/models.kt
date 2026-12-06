package com.streambd.iptv.data.models

data class TmdbMedia(val id: Int, val poster_path: String? = "/p", val adult: Boolean? = false, val media_type: String? = null)
data class TmdbResponse<T>(val results: List<T>)
class TmdbMovieDetails
class TmdbTvShowDetails
