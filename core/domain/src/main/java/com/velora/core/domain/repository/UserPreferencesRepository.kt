package com.velora.core.domain.repository

import com.velora.core.common.VeloraResult
import com.velora.core.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow

/**
 * App preferences: language, theme, streaming quality, data saver, Wi-Fi-only
 * downloads and autoplay.
 *
 * DataStore is the local source of truth so settings apply instantly and work
 * offline; the same values are mirrored to Supabase `user_preferences` when a
 * user is signed in, and pulled back on a fresh sign-in.
 */
interface UserPreferencesRepository {

    /** Current preferences, emitting on every change. */
    fun observe(): Flow<UserPreferences>

    /** Last known preferences. */
    suspend fun current(): UserPreferences

    /** Replaces the stored preferences and syncs them in the background. */
    suspend fun update(transform: (UserPreferences) -> UserPreferences): VeloraResult<UserPreferences>

    /** Pulls the account's preferences from Supabase and merges them locally. */
    suspend fun syncFromBackend(): VeloraResult<UserPreferences>

    /** Wipes local preferences back to defaults (used after account deletion). */
    suspend fun clear()
}
