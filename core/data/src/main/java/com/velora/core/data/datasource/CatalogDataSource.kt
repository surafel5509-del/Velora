package com.velora.core.data.datasource

import com.velora.core.domain.model.Episode
import com.velora.core.domain.model.Genre
import com.velora.core.domain.model.MediaDetails
import com.velora.core.domain.model.MediaItem
import com.velora.core.domain.repository.SearchFilters

/**
 * Source of catalog data.
 *
 * The shipped implementation is [SupabaseCatalogDataSource]: TMDB metadata
 * through the `tmdb-proxy` Edge Function, with the frameXTV catalog API as a
 * fallback. Velora bundles no catalog of its own, so without a configured
 * Supabase project every call fails fast and the UI shows its
 * "connect your backend" state.
 *
 * The repository and the screens only know this interface, which keeps the
 * catalog source swappable — for instance when Phase 6 adds titles curated by
 * the admin panel in the `movies` / `series` tables.
 */
interface CatalogDataSource {

    suspend fun trending(): List<MediaItem>

    suspend fun top10(): List<MediaItem>

    suspend fun continueWatching(): List<MediaItem>

    suspend fun byGenre(genreId: Int): List<MediaItem>

    suspend fun recommendations(mediaId: String): List<MediaItem>

    suspend fun search(query: String, filters: SearchFilters): List<MediaItem>

    suspend fun details(mediaId: String): MediaDetails?

    suspend fun genres(): List<Genre>

    suspend fun episodes(mediaId: String, seasonNumber: Int): List<Episode>
}
