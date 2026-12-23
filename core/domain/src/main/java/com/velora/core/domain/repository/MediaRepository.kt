package com.velora.core.domain.repository

import com.velora.core.common.VeloraResult
import com.velora.core.domain.model.Episode
import com.velora.core.domain.model.Genre
import com.velora.core.domain.model.MediaDetails
import com.velora.core.domain.model.MediaItem

/**
 * Catalog operations. Implemented in core:data: TMDB metadata is fetched
 * through the Supabase `tmdb-proxy` Edge Function (the API key never ships
 * in the app), with the frameXTV catalog API as a fallback. Velora bundles no
 * catalog of its own — without a configured Supabase project these calls
 * return a `backend_not_configured` error and the screens say so.
 */
interface MediaRepository {

    suspend fun getTrending(): VeloraResult<List<MediaItem>>

    suspend fun getTop10(): VeloraResult<List<MediaItem>>

    suspend fun getContinueWatching(): VeloraResult<List<MediaItem>>

    suspend fun getByGenre(genreId: Int): VeloraResult<List<MediaItem>>

    suspend fun getRecommendations(mediaId: String): VeloraResult<List<MediaItem>>

    suspend fun search(
        query: String,
        filters: SearchFilters = SearchFilters(),
    ): VeloraResult<List<MediaItem>>

    suspend fun getDetails(mediaId: String): VeloraResult<MediaDetails>

    suspend fun getGenres(): VeloraResult<List<Genre>>

    suspend fun getEpisodes(
        mediaId: String,
        seasonNumber: Int,
    ): VeloraResult<List<Episode>>
}

/** Search filters: genre, year range, language and minimum rating. */
data class SearchFilters(
    val genreIds: List<Int> = emptyList(),
    val minYear: Int? = null,
    val maxYear: Int? = null,
    val language: String? = null,
    val minRating: Double? = null,
)
