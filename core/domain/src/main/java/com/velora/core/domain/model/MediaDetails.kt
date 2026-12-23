package com.velora.core.domain.model

/**
 * Everything the Details screen needs for one title: the item itself,
 * cast, seasons (series), similar titles and the trailer key.
 */
data class MediaDetails(
    val item: MediaItem,
    val cast: List<CastMember> = emptyList(),
    val seasons: List<Season> = emptyList(),
    val similar: List<MediaItem> = emptyList(),
    val trailerKey: String? = null,
)
