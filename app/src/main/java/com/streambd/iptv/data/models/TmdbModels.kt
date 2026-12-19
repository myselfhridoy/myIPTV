package com.streambd.iptv.data.models

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Immutable
@Serializable
data class TmdbResponse<T>(
    val page: Int,
    val results: List<T>,
    val total_pages: Int,
    val total_results: Int
)

@Immutable
@Serializable
data class TmdbMedia(
    val id: Int,
    val title: String? = null,
    val name: String? = null, // For TV Shows
    val original_title: String? = null,
    val original_name: String? = null,
    val overview: String? = null,
    val adult: Boolean? = false,
    val poster_path: String? = null,
    val backdrop_path: String? = null,
    val media_type: String? = null,
    val genre_ids: List<Int> = emptyList(),
    val popularity: Double? = null,
    val release_date: String? = null,
    val first_air_date: String? = null,
    val vote_average: Double? = null,
    val vote_count: Int? = null,
    /** Optional external poster URL (JustWatch CDN) used by provider-hub catalogs. */
    val jw_poster: String? = null
) {
    val displayTitle: String
        get() = title ?: name ?: original_title ?: original_name ?: "Unknown"

    val displayDate: String
        get() = release_date ?: first_air_date ?: ""

    val posterUrl: String
        get() = when {
            !jw_poster.isNullOrBlank() -> jw_poster
            poster_path != null -> "https://image.tmdb.org/t/p/w500$poster_path"
            else -> ""
        }

    /** Lighter poster asset for browse grids and low-RAM TV boxes (~60% smaller). */
    val posterUrlCompact: String
        get() = when {
            !jw_poster.isNullOrBlank() -> jw_poster
            poster_path != null -> "https://image.tmdb.org/t/p/w342$poster_path"
            else -> ""
        }

    val backdropUrl: String
        get() = if (backdrop_path != null) "https://image.tmdb.org/t/p/w1280$backdrop_path" else ""

    /** Lighter backdrop for low-RAM TV boxes and compact phone viewports. */
    val backdropUrlCompact: String
        get() = if (backdrop_path != null) "https://image.tmdb.org/t/p/w780$backdrop_path" else ""

    val isMovie: Boolean
        get() = media_type == "movie" || title != null
}

@Immutable
@Serializable
data class TmdbGenre(
    val id: Int,
    val name: String
)

@Immutable
@Serializable
data class TmdbMovieDetails(
    val id: Int,
    val title: String,
    val runtime: Int? = null,
    val tagline: String? = null,
    val genres: List<TmdbGenre> = emptyList(),
    val status: String? = null,
    val release_dates: TmdbReleaseDates? = null
) {
    /** Age certification (e.g. PG-13, 18), US first, else any country. */
    val certification: String?
        get() {
            val results = release_dates?.results.orEmpty()
            val ordered = results.sortedByDescending { it.iso_3166_1 == "US" }
            return ordered.firstNotNullOfOrNull { country ->
                country.release_dates.firstOrNull { !it.certification.isNullOrBlank() }
                    ?.certification
            }
        }
}

@Immutable
@Serializable
data class TmdbReleaseDates(
    val results: List<TmdbReleaseDateCountry> = emptyList()
)

@Immutable
@Serializable
data class TmdbReleaseDateCountry(
    val iso_3166_1: String = "",
    val release_dates: List<TmdbReleaseDateEntry> = emptyList()
)

@Immutable
@Serializable
data class TmdbReleaseDateEntry(
    val certification: String? = null
)

@Immutable
@Serializable
data class TmdbTvShowDetails(
    val id: Int,
    val name: String,
    val number_of_episodes: Int? = null,
    val number_of_seasons: Int? = null,
    val seasons: List<TmdbSeason> = emptyList(),
    val tagline: String? = null,
    val genres: List<TmdbGenre> = emptyList(),
    val status: String? = null,
    val content_ratings: TmdbContentRatings? = null
) {
    /** Age rating (e.g. TV-MA, TV-PG), US first, else any country. */
    val certification: String?
        get() {
            val results = content_ratings?.results.orEmpty()
            val ordered = results.sortedByDescending { it.iso_3166_1 == "US" }
            return ordered.firstNotNullOfOrNull { it.rating?.takeIf { r -> r.isNotBlank() } }
        }
}

@Immutable
@Serializable
data class TmdbContentRatings(
    val results: List<TmdbContentRatingEntry> = emptyList()
)

@Immutable
@Serializable
data class TmdbContentRatingEntry(
    val iso_3166_1: String = "",
    val rating: String? = null
)

@Immutable
@Serializable
data class TmdbSeason(
    val id: Int,
    val name: String? = null,
    val season_number: Int,
    val episode_count: Int
)
