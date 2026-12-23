package com.velora.core.domain.model

/** A single episode of a series season. */
data class Episode(
    val episodeNumber: Int,
    val title: String?,
    val overview: String?,
    val stillPath: String?,
    val durationMinutes: Int?,
    val airDate: String?,
)
