package com.velora.core.domain.repository

import com.velora.core.domain.model.PlaybackProgress
import kotlinx.coroutines.flow.Flow

/**
 * Resume positions for movies and episodes.
 *
 * Phase 3 persists locally (DataStore) so "Resume" works immediately and
 * offline; Phase 5 synchronises the same interface with the `watch_progress`
 * table in Supabase, so the position follows the user between devices without
 * any change here or in the UI.
 */
interface PlaybackProgressRepository {

    /** Saved position for one movie or episode, or null when never played. */
    suspend fun get(
        mediaId: String,
        seasonNumber: Int? = null,
        episodeNumber: Int? = null,
    ): PlaybackProgress?

    /** Saves (or replaces) the position for one movie or episode. */
    suspend fun save(progress: PlaybackProgress)

    /** Clears the saved position, e.g. after "mark as unwatched". */
    suspend fun clear(
        mediaId: String,
        seasonNumber: Int? = null,
        episodeNumber: Int? = null,
    )

    /** Everything in progress, most recently watched first. */
    fun observeAll(): Flow<List<PlaybackProgress>>
}
