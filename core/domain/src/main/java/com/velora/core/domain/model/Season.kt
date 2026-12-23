package com.velora.core.domain.model

/** A season of a series, with its episodes when loaded. */
data class Season(
    val seasonNumber: Int,
    val name: String?,
    val episodeCount: Int,
    val posterPath: String?,
    val episodes: List<Episode> = emptyList(),
)
