package com.velora.core.network.mapper

import com.velora.core.domain.model.CastMember
import com.velora.core.domain.model.Episode
import com.velora.core.domain.model.Genre
import com.velora.core.domain.model.MediaDetails
import com.velora.core.domain.model.MediaItem
import com.velora.core.domain.model.MediaType
import com.velora.core.domain.model.Season
import com.velora.core.network.tmdb.dto.TmdbDetailsDto
import com.velora.core.network.tmdb.dto.TmdbSeasonDto
import com.velora.core.network.tmdb.dto.TmdbTitleDto

private const val TMDB_IMAGE_BASE = "https://image.tmdb.org/t/p/w500"
private const val TMDB_BACKDROP_BASE = "https://image.tmdb.org/t/p/w780"

fun tmdbPosterUrl(path: String?): String? = path?.let { "$TMDB_IMAGE_BASE$it" }

fun tmdbBackdropUrl(path: String?): String? = path?.let { "$TMDB_BACKDROP_BASE$it" }

/** Maps a TMDB list/search result to a domain [MediaItem]. */
fun TmdbTitleDto.toMediaItem(
    mediaType: MediaType,
    genres: List<Genre> = emptyList(),
): MediaItem {
    val resolvedType = when (mediaType) {
        MediaType.UNKNOWN -> when (this.mediaType) {
            "tv" -> MediaType.SERIES
            "movie" -> MediaType.MOVIE
            else -> MediaType.UNKNOWN
        }
        else -> mediaType
    }
    return MediaItem(
        id = "${resolvedType.name.lowercase()}-$id",
        tmdbId = id,
        mediaType = resolvedType,
        title = title ?: name ?: "Untitled",
        overview = overview ?: "",
        posterPath = tmdbPosterUrl(posterPath),
        backdropPath = tmdbBackdropUrl(backdropPath),
        rating = voteAverage,
        voteCount = voteCount,
        releaseDate = releaseDate ?: firstAirDate,
        durationMinutes = null,
        genres = genres.filter { it.id in genreIds },
        language = originalLanguage,
    )
}

/** Maps a TMDB details response to a domain [MediaDetails]. */
fun TmdbDetailsDto.toMediaDetails(mediaType: MediaType): MediaDetails {
    val item = MediaItem(
        id = "${mediaType.name.lowercase()}-$id",
        tmdbId = id,
        mediaType = mediaType,
        title = title ?: name ?: "Untitled",
        overview = overview ?: "",
        posterPath = tmdbPosterUrl(posterPath),
        backdropPath = tmdbBackdropUrl(backdropPath),
        rating = voteAverage,
        voteCount = voteCount,
        releaseDate = releaseDate ?: firstAirDate,
        durationMinutes = runtime ?: episodeRunTime.firstOrNull(),
        genres = genres.map { Genre(it.id, it.name) },
        language = originalLanguage,
        numberOfSeasons = seasons.size.takeIf { it > 0 },
    )
    val cast = credits?.cast
        ?.sortedBy { it.order }
        ?.map {
            CastMember(
                name = it.name,
                character = it.character,
                profilePath = tmdbPosterUrl(it.profilePath),
            )
        } ?: emptyList()
    val seasonList = seasons.map {
        Season(
            seasonNumber = it.seasonNumber,
            name = it.name,
            episodeCount = it.episodeCount,
            posterPath = tmdbPosterUrl(it.posterPath),
        )
    }
    val trailer = videos?.results
        ?.firstOrNull { it.site == "YouTube" && it.type == "Trailer" }
        ?.key ?: videos?.results?.firstOrNull { it.site == "YouTube" }?.key
    val similar = recommendations?.results
        ?.map { it.toMediaItem(mediaType) } ?: emptyList()
    return MediaDetails(
        item = item,
        cast = cast,
        seasons = seasonList,
        similar = similar,
        trailerKey = trailer,
    )
}

/** Maps a TMDB season response to a domain [Season] with its episodes. */
fun TmdbSeasonDto.toSeason(): Season = Season(
    seasonNumber = seasonNumber,
    name = null,
    episodeCount = episodes.size,
    posterPath = null,
    episodes = episodes.map {
        Episode(
            episodeNumber = it.episodeNumber,
            title = it.name,
            overview = it.overview,
            stillPath = tmdbBackdropUrl(it.stillPath),
            durationMinutes = it.runtime,
            airDate = it.airDate,
        )
    },
)
