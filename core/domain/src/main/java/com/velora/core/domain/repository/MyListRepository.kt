package com.velora.core.domain.repository

import com.velora.core.domain.model.MediaItem
import kotlinx.coroutines.flow.Flow

/**
 * The user's My List. Phase 2 persists locally (DataStore); Phase 4 syncs
 * to Supabase Postgres (`my_list`) through the same interface.
 */
interface MyListRepository {

    /** Saved titles, newest first. */
    fun observeMyList(): Flow<List<MediaItem>>

    suspend fun isInMyList(mediaId: String): Boolean

    suspend fun add(item: MediaItem)

    suspend fun remove(mediaId: String)

    suspend fun toggle(item: MediaItem)
}
