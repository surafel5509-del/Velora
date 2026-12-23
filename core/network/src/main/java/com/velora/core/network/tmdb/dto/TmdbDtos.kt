package com.velora.core.network.tmdb.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * TMDB API response DTOs. TMDB is the metadata source (titles, posters,
 * synopses, cast, seasons); the app reaches it only through the Supabase
 * `tmdb-proxy` Edge Function, so the API key never ships in the app.
 */

@Serializable
data class TmdbListResponse(
    val page: Int = 1,
    val results: List<TmdbTitleDto> = emptyList(),
    @SerialName("total_pages") val totalPages: Int = 0,
    @SerialName("total_results") val totalResults: Int = 0,
)

@Serializable
data class TmdbTitleDto(
    val id: Int,
    val title: String? = null,
    val name: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("vote_average") val voteAverage: Double = 0.0,
    @SerialName("vote_count") val voteCount: Int = 0,
    @SerialName("genre_ids") val genreIds: List<Int> = emptyList(),
    val overview: String? = null,
    @SerialName("original_language") val originalLanguage: String? = null,
    val popularity: Double = 0.0,
    @SerialName("media_type") val mediaType: String? = null,
)

@Serializable
data class TmdbDetailsDto(
    val id: Int,
    val title: String? = null,
    val name: String? = null,
    val overview: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    val runtime: Int? = null,
    @SerialName("episode_run_time") val episodeRunTime: List<Int> = emptyList(),
    @SerialName("vote_average") val voteAverage: Double = 0.0,
    @SerialName("vote_count") val voteCount: Int = 0,
    val genres: List<TmdbGenreDto> = emptyList(),
    @SerialName("original_language") val originalLanguage: String? = null,
    val videos: TmdbVideosDto? = null,
    val credits: TmdbCreditsDto? = null,
    val recommendations: TmdbListResponse? = null,
    val seasons: List<TmdbSeasonSummaryDto> = emptyList(),
)

@Serializable
data class TmdbGenreDto(val id: Int, val name: String)

@Serializable
data class TmdbGenresResponse(val genres: List<TmdbGenreDto> = emptyList())

@Serializable
data class TmdbVideosDto(val results: List<TmdbVideoDto> = emptyList())

@Serializable
data class TmdbVideoDto(
    val key: String,
    val site: String? = null,
    val type: String? = null,
    val official: Boolean = false,
)

@Serializable
data class TmdbCreditsDto(val cast: List<TmdbCastDto> = emptyList())

@Serializable
data class TmdbCastDto(
    val name: String,
    val character: String? = null,
    @SerialName("profile_path") val profilePath: String? = null,
    val order: Int = 0,
)

@Serializable
data class TmdbSeasonSummaryDto(
    @SerialName("season_number") val seasonNumber: Int,
    val name: String? = null,
    @SerialName("episode_count") val episodeCount: Int = 0,
    @SerialName("poster_path") val posterPath: String? = null,
)

@Serializable
data class TmdbSeasonDto(
    @SerialName("season_number") val seasonNumber: Int,
    val episodes: List<TmdbEpisodeDto> = emptyList(),
)

@Serializable
data class TmdbEpisodeDto(
    @SerialName("episode_number") val episodeNumber: Int,
    val name: String? = null,
    val overview: String? = null,
    @SerialName("still_path") val stillPath: String? = null,
    val runtime: Int? = null,
    @SerialName("air_date") val airDate: String? = null,
)
