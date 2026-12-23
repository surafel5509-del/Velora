package com.velora.core.network.framextv.dto

import kotlinx.serialization.Serializable

/**
 * frameXTV public catalog API DTOs (unofficial, community-discovered).
 * Fields are intentionally lenient — the API may change; the proxy
 * isolates the app from those changes. Used as a catalog fallback.
 */

@Serializable
data class FrameXtvHomeDto(
    val trending: List<FrameXtvTitleDto> = emptyList(),
    val popular: List<FrameXtvTitleDto> = emptyList(),
    val movies: List<FrameXtvTitleDto> = emptyList(),
    val series: List<FrameXtvTitleDto> = emptyList(),
)

@Serializable
data class FrameXtvListDto(
    val results: List<FrameXtvTitleDto> = emptyList(),
    val data: List<FrameXtvTitleDto> = emptyList(),
)

@Serializable
data class FrameXtvTitleDto(
    val id: String? = null,
    val tmdbId: Int? = null,
    val title: String? = null,
    val name: String? = null,
    val poster: String? = null,
    val backdrop: String? = null,
    val rating: Double? = null,
    val year: String? = null,
    val type: String? = null,
)

@Serializable
data class FrameXtvDetailsDto(
    val id: String? = null,
    val title: String? = null,
    val overview: String? = null,
    val poster: String? = null,
    val backdrop: String? = null,
    val rating: Double? = null,
    val year: String? = null,
    val type: String? = null,
)
