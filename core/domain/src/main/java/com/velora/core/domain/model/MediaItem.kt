package com.velora.core.domain.model

/**
 * A movie or series as shown across the app (rows, search, details).
 * Image fields store TMDB paths; the data layer resolves full URLs.
 */
data class MediaItem(
    val id: String,
    val tmdbId: Int,
    val mediaType: MediaType,
    val title: String,
    val overview: String,
    val posterPath: String?,
    val backdropPath: String?,
    val rating: Double,
    val voteCount: Int,
    val releaseDate: String?,
    val durationMinutes: Int?,
    val genres: List<Genre>,
    val language: String?,
    val numberOfSeasons: Int? = null,
    val isInMyList: Boolean = false,
    val progress: Float? = null,
    /**
     * Direct HLS/MP4 stream for content we host or are licensed to serve.
     * Phase 4 fills this from the signed `stream-url` Edge Function; when it
     * is null the player falls back to the frameXTV embed.
     */
    val streamUrl: String? = null,
)
