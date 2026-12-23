package com.velora.core.data.profile

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.velora.core.common.DispatcherProvider
import com.velora.core.common.VeloraErrorCodes
import com.velora.core.common.VeloraResult
import com.velora.core.data.auth.SessionManager
import com.velora.core.data.remote.SafeCall
import com.velora.core.data.session.SessionStore
import com.velora.core.domain.model.Profile
import com.velora.core.domain.repository.ProfileRepository
import com.velora.core.network.supabase.BackendNotConfiguredException
import com.velora.core.network.supabase.SupabaseConfig
import com.velora.core.network.supabase.rest.SupabaseRestApi
import com.velora.core.network.supabase.rest.dto.ProfileRowDto
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** Cached profile list, so the picker opens instantly and offline. */
private val Context.profileDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "velora_profiles",
)

/**
 * A profile plus its PIN hash. The domain [Profile] only exposes `hasPin`;
 * the hash itself stays inside the data layer.
 */
private data class StoredProfile(
    val profile: Profile,
    val pinHash: String?,
)

/**
 * [ProfileRepository] backed by the Supabase `profiles` table.
 *
 * Profiles are cached on the device so the picker appears instantly, and the
 * active profile id is remembered across launches. Row Level Security means a
 * user can only ever read or write their own profile rows.
 */
@Singleton
class ProfileRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val restApi: SupabaseRestApi,
    private val config: SupabaseConfig,
    private val sessionStore: SessionStore,
    private val sessionManager: SessionManager,
    private val dispatchers: DispatcherProvider,
    private val json: Json,
) : ProfileRepository {

    private val cacheKey = stringPreferencesKey("profiles_cache")

    override fun observeProfiles(): Flow<List<Profile>> =
        combine(
            context.profileDataStore.data,
            sessionStore.activeProfileId,
        ) { prefs, _ ->
            decodeCache(prefs[cacheKey]).map { it.profile }
        }

    override fun observeActiveProfile(): Flow<Profile?> =
        combine(
            context.profileDataStore.data,
            sessionStore.activeProfileId,
        ) { prefs, activeId ->
            val profiles = decodeCache(prefs[cacheKey]).map { it.profile }
            profiles.firstOrNull { it.id == activeId } ?: profiles.firstOrNull()
        }

    override suspend fun activeProfile(): Profile? = withContext(dispatchers.io) {
        val activeId = sessionStore.activeProfileId.first()
        val profiles = cached()
        profiles.firstOrNull { it.profile.id == activeId }?.profile
            ?: profiles.firstOrNull()?.profile
    }

    override suspend fun refreshProfiles(): VeloraResult<List<Profile>> =
        withContext(dispatchers.io) {
            SafeCall.run(json) {
                requireConfigured()
                val userId = requireUserId()
                sessionManager.validAccessToken()
                    ?: throw IllegalStateException("Your session expired. Sign in again.")
                val rows = restApi.profiles(userIdFilter = "eq.$userId")
                val stored = rows.mapNotNull { row -> row.toStoredProfile() }
                if (stored.isEmpty()) {
                    // First sign-in: make sure the account has an owner profile.
                    val owner = createOwnerProfile(userId)
                    saveCache(listOf(owner))
                    listOf(owner.profile)
                } else {
                    saveCache(stored)
                    ensureActive(stored)
                    stored.map { it.profile }
                }
            }
        }

    override suspend fun selectProfile(profileId: String): VeloraResult<Profile> =
        withContext(dispatchers.io) {
            SafeCall.run(json) {
                val profiles = cached()
                val match = profiles.firstOrNull { it.profile.id == profileId }
                    ?: throw IllegalArgumentException("That profile no longer exists.")
                sessionStore.setActiveProfileId(profileId)
                match.profile
            }
        }

    override suspend fun createProfile(name: String, isKids: Boolean): VeloraResult<Profile> =
        withContext(dispatchers.io) {
            SafeCall.run(json) {
                requireConfigured()
                val trimmed = name.trim()
                if (trimmed.isEmpty()) throw IllegalArgumentException("Give the profile a name.")
                val existing = cached()
                if (existing.size >= Profile.MAX_PROFILES) {
                    throw IllegalStateException(
                        "You can have up to ${Profile.MAX_PROFILES} profiles.",
                    )
                }
                val userId = requireUserId()
                sessionManager.validAccessToken()
                    ?: throw IllegalStateException("Your session expired. Sign in again.")
                val row = restApi.insertProfile(
                    ProfileRowDto(
                        id = UUID.randomUUID().toString(),
                        userId = userId,
                        name = trimmed,
                        isKids = isKids,
                        isOwner = false,
                    ),
                ).firstOrNull() ?: throw IllegalStateException("The profile could not be created.")
                val stored = row.toStoredProfile() ?: throw IllegalStateException("Invalid profile data.")
                saveCache(existing + stored)
                stored.profile
            }
        }

    override suspend fun renameProfile(profileId: String, name: String): VeloraResult<Profile> =
        withContext(dispatchers.io) {
            SafeCall.run(json) {
                requireConfigured()
                val trimmed = name.trim()
                if (trimmed.isEmpty()) throw IllegalArgumentException("Give the profile a name.")
                val userId = requireUserId()
                sessionManager.validAccessToken()
                    ?: throw IllegalStateException("Your session expired. Sign in again.")
                val existing = cached()
                val current = existing.firstOrNull { it.profile.id == profileId }
                    ?: throw IllegalArgumentException("That profile no longer exists.")
                val saved = restApi.upsertProfile(
                    body = ProfileRowDto(
                        id = profileId,
                        userId = userId,
                        name = trimmed,
                        avatarUrl = current.profile.avatarUrl,
                        isKids = current.profile.isKids,
                        isOwner = current.profile.isOwner,
                        pinHash = current.pinHash,
                    ),
                ).firstOrNull()?.toStoredProfile()
                    ?: throw IllegalStateException("The profile could not be renamed.")
                saveCache(existing.map { if (it.profile.id == profileId) saved else it })
                saved.profile
            }
        }

    override suspend fun deleteProfile(profileId: String): VeloraResult<Unit> =
        withContext(dispatchers.io) {
            SafeCall.run(json) {
                requireConfigured()
                val existing = cached()
                val target = existing.firstOrNull { it.profile.id == profileId }
                    ?: throw IllegalArgumentException("That profile no longer exists.")
                if (target.profile.isOwner) {
                    throw IllegalStateException("The main profile cannot be removed.")
                }
                sessionManager.validAccessToken()
                    ?: throw IllegalStateException("Your session expired. Sign in again.")
                restApi.deleteProfile(idFilter = "eq.$profileId")
                val remaining = existing.filterNot { it.profile.id == profileId }
                saveCache(remaining)
                if (sessionStore.activeProfileId.first() == profileId) {
                    sessionStore.setActiveProfileId(remaining.firstOrNull()?.profile?.id)
                }
            }
        }

    override suspend fun setParentalPin(profileId: String, pin: String?): VeloraResult<Profile> =
        withContext(dispatchers.io) {
            SafeCall.run(json) {
                requireConfigured()
                if (pin != null && (pin.length != Profile.PIN_LENGTH || pin.any { !it.isDigit() })) {
                    throw IllegalArgumentException("The PIN must be ${Profile.PIN_LENGTH} digits.")
                }
                val userId = requireUserId()
                sessionManager.validAccessToken()
                    ?: throw IllegalStateException("Your session expired. Sign in again.")
                val existing = cached()
                val current = existing.firstOrNull { it.profile.id == profileId }
                    ?: throw IllegalArgumentException("That profile no longer exists.")
                val newHash = pin?.let { PinHasher.hash(it) }
                val saved = restApi.upsertProfile(
                    body = ProfileRowDto(
                        id = profileId,
                        userId = userId,
                        name = current.profile.name,
                        avatarUrl = current.profile.avatarUrl,
                        isKids = current.profile.isKids,
                        isOwner = current.profile.isOwner,
                        pinHash = newHash,
                    ),
                ).firstOrNull()?.toStoredProfile()
                    ?: throw IllegalStateException("The PIN could not be saved.")
                saveCache(existing.map { if (it.profile.id == profileId) saved else it })
                saved.profile
            }
        }

    override suspend fun verifyParentalPin(profileId: String, pin: String): Boolean =
        withContext(dispatchers.io) {
            val stored = cached().firstOrNull { it.profile.id == profileId } ?: return@withContext false
            val hash = stored.pinHash ?: return@withContext true // no PIN set: nothing to unlock
            PinHasher.verify(pin, hash)
        }

    override suspend fun isKidsProfileActive(): Boolean =
        withContext(dispatchers.io) { activeProfile()?.isKids == true }

    // -- helpers -------------------------------------------------------------

    private suspend fun createOwnerProfile(userId: String): StoredProfile {
        val displayName = sessionStore.current()?.user?.displayName
            ?: sessionStore.current()?.user?.email?.substringBefore('@')
            ?: "Me"
        val row = restApi.insertProfile(
            ProfileRowDto(
                id = UUID.randomUUID().toString(),
                userId = userId,
                name = displayName,
                isKids = false,
                isOwner = true,
            ),
        ).firstOrNull() ?: throw IllegalStateException("The profile could not be created.")
        return row.toStoredProfile() ?: throw IllegalStateException("Invalid profile data.")
    }

    private suspend fun ensureActive(profiles: List<StoredProfile>) {
        val activeId = sessionStore.activeProfileId.first()
        if (activeId == null || profiles.none { it.profile.id == activeId }) {
            sessionStore.setActiveProfileId(profiles.firstOrNull()?.profile?.id)
        }
    }

    private suspend fun cached(): List<StoredProfile> =
        decodeCache(context.profileDataStore.data.first()[cacheKey])

    private suspend fun saveCache(profiles: List<StoredProfile>) {
        val serializable = profiles.map { it.toCached() }
        val encoded = json.encodeToString(ListSerializer(CachedProfile.serializer()), serializable)
        context.profileDataStore.edit { it[cacheKey] = encoded }
    }

    private fun decodeCache(raw: String?): List<StoredProfile> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            json.decodeFromString(ListSerializer(CachedProfile.serializer()), raw)
                .map { it.toStoredProfile() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun requireConfigured() {
        if (!config.isConfigured) throw BackendNotConfiguredException()
    }

    private suspend fun requireUserId(): String =
        sessionManager.currentUserId()
            ?: throw IllegalStateException("Sign in to use profiles.")

    private fun <T> notConfigured(): VeloraResult<T> = VeloraResult.Error(
        message = "Supabase is not configured yet.",
        code = VeloraErrorCodes.BACKEND_NOT_CONFIGURED,
    )
}

/** On-device cache shape; keeps the PIN hash local so the lock works offline. */
@kotlinx.serialization.Serializable
private data class CachedProfile(
    val id: String,
    val name: String,
    val avatarUrl: String? = null,
    val isKids: Boolean = false,
    val isOwner: Boolean = false,
    val pinHash: String? = null,
)

private fun StoredProfile.toCached(): CachedProfile = CachedProfile(
    id = profile.id,
    name = profile.name,
    avatarUrl = profile.avatarUrl,
    isKids = profile.isKids,
    isOwner = profile.isOwner,
    pinHash = pinHash,
)

private fun CachedProfile.toStoredProfile(): StoredProfile = StoredProfile(
    profile = Profile(
        id = id,
        name = name,
        avatarUrl = avatarUrl,
        isKids = isKids,
        hasPin = pinHash != null,
        isOwner = isOwner,
    ),
    pinHash = pinHash,
)

private fun ProfileRowDto.toStoredProfile(): StoredProfile? {
    val rowId = id ?: return null
    return StoredProfile(
        profile = Profile(
            id = rowId,
            name = name ?: "Profile",
            avatarUrl = avatarUrl,
            isKids = isKids,
            hasPin = !pinHash.isNullOrBlank(),
            isOwner = isOwner,
        ),
        pinHash = pinHash,
    )
}
