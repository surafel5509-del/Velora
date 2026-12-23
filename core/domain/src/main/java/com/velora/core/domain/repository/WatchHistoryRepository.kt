package com.velora.core.domain.repository

import com.velora.core.common.VeloraResult
import com.velora.core.domain.model.WatchHistoryEntry
import kotlinx.coroutines.flow.Flow

/**
 * Watch history, which is what "Continue watching" is built from.
 *
 * Written locally the moment playback advances and mirrored to the Supabase
 * `watch_history` table, so the list follows the account between devices.
 */
interface WatchHistoryRepository {

    /** Everything watched, most recent first. */
    fun observeHistory(): Flow<List<WatchHistoryEntry>>

    /** The titles to offer in "Continue watching". */
    fun observeContinueWatching(): Flow<List<WatchHistoryEntry>>

    /** Records (or updates) what was just watched. */
    suspend fun record(entry: WatchHistoryEntry)

    /** Removes one entry. */
    suspend fun remove(key: String)

    /** Clears the whole history, locally and on the server. */
    suspend fun clearAll(): VeloraResult<Unit>

    /** Merges the account's server-side history into the device copy. */
    suspend fun sync(): VeloraResult<List<WatchHistoryEntry>>
}
