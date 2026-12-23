package com.velora.core.domain.repository

import com.velora.core.common.VeloraResult
import com.velora.core.domain.model.Profile
import kotlinx.coroutines.flow.Flow

/**
 * Viewing profiles inside one account.
 *
 * Profiles live in Supabase (`profiles` table, RLS: a user only ever sees
 * their own rows) and the *active* profile is remembered on the device so the
 * app opens straight into it.
 */
interface ProfileRepository {

    /** Profiles of the signed-in account, kept fresh from the backend. */
    fun observeProfiles(): Flow<List<Profile>>

    /** The profile currently in use, or null before one is chosen. */
    fun observeActiveProfile(): Flow<Profile?>

    /** The active profile, or null. */
    suspend fun activeProfile(): Profile?

    /** Re-reads profiles from the backend. */
    suspend fun refreshProfiles(): VeloraResult<List<Profile>>

    /** Selects the profile the app should use. */
    suspend fun selectProfile(profileId: String): VeloraResult<Profile>

    /** Creates a profile. Fails past [Profile.MAX_PROFILES]. */
    suspend fun createProfile(name: String, isKids: Boolean): VeloraResult<Profile>

    /** Renames a profile. */
    suspend fun renameProfile(profileId: String, name: String): VeloraResult<Profile>

    /** Removes a profile (the owner profile cannot be removed). */
    suspend fun deleteProfile(profileId: String): VeloraResult<Unit>

    /** Sets or clears the 4-digit parental PIN of a profile. */
    suspend fun setParentalPin(profileId: String, pin: String?): VeloraResult<Profile>

    /** Checks a PIN against the stored hash. True when the profile has no PIN. */
    suspend fun verifyParentalPin(profileId: String, pin: String): Boolean

    /** True when the active profile is a kids profile. */
    suspend fun isKidsProfileActive(): Boolean
}
