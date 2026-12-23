package com.velora.core.data.session

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.velora.core.domain.model.AuthSession
import com.velora.core.domain.model.AuthUser
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** DataStore holding the auth session and sync bookkeeping. */
internal val Context.sessionDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "velora_session",
)

/** The serialised shape of a persisted session. */
@Serializable
data class StoredSession(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtEpochSeconds: Long,
    val userId: String,
    val email: String? = null,
    val phone: String? = null,
    val displayName: String? = null,
    val createdAt: String? = null,
    val emailVerified: Boolean = false,
    val phoneVerified: Boolean = false,
)

/**
 * Persists the Supabase Auth session in DataStore.
 *
 * DataStore lives in the app's private storage (not backed up, not readable by
 * other apps) and Velora never writes tokens to logs. Signing out or deleting
 * the account wipes this store completely.
 */
@Singleton
class SessionStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val json: Json,
) {

    private val sessionKey = stringPreferencesKey("session")
    private val activeProfileKey = stringPreferencesKey("active_profile_id")
    private val myListSyncKey = longPreferencesKey("my_list_last_sync")

    /** Emits the persisted session, or null when signed out. */
    val session: Flow<AuthSession?> = context.sessionDataStore.data.map { prefs ->
        prefs[sessionKey]?.let { raw -> decode(raw) }
    }

    /** The persisted session, or null. */
    suspend fun current(): AuthSession? = session.first()

    /** Stores a session, replacing any previous one. */
    suspend fun save(authSession: AuthSession) {
        val stored = StoredSession(
            accessToken = authSession.accessToken,
            refreshToken = authSession.refreshToken,
            expiresAtEpochSeconds = authSession.expiresAtEpochSeconds,
            userId = authSession.user.id,
            email = authSession.user.email,
            phone = authSession.user.phone,
            displayName = authSession.user.displayName,
            createdAt = authSession.user.createdAt,
            emailVerified = authSession.user.isEmailVerified,
            phoneVerified = authSession.user.isPhoneVerified,
        )
        val encoded = json.encodeToString(StoredSession.serializer(), stored)
        context.sessionDataStore.edit { it[sessionKey] = encoded }
    }

    /** Updates only the access token and expiry after a silent refresh. */
    suspend fun updateTokens(
        accessToken: String,
        refreshToken: String?,
        expiresAtEpochSeconds: Long,
    ) {
        val existing = current() ?: return
        save(
            existing.copy(
                accessToken = accessToken,
                refreshToken = refreshToken ?: existing.refreshToken,
                expiresAtEpochSeconds = expiresAtEpochSeconds,
            ),
        )
    }

    /** Clears the session and the active profile (sign-out / account deletion). */
    suspend fun clear() {
        context.sessionDataStore.edit { prefs ->
            prefs.remove(sessionKey)
            prefs.remove(activeProfileKey)
            prefs.remove(myListSyncKey)
        }
    }

    // -- active profile ------------------------------------------------------

    /** Emits the id of the profile currently in use. */
    val activeProfileId: Flow<String?> = context.sessionDataStore.data.map { it[activeProfileKey] }

    /** Remembers which profile is in use on this device. */
    suspend fun setActiveProfileId(profileId: String?) {
        context.sessionDataStore.edit { prefs ->
            if (profileId == null) prefs.remove(activeProfileKey) else prefs[activeProfileKey] = profileId
        }
    }

    // -- sync bookkeeping ----------------------------------------------------

    /** Records when My List was last pulled from the backend. */
    suspend fun markMyListSynced(atEpochMillis: Long) {
        context.sessionDataStore.edit { it[myListSyncKey] = atEpochMillis }
    }

    /** Epoch millis of the last successful My List sync, 0 when never. */
    suspend fun lastMyListSync(): Long =
        context.sessionDataStore.data.map { it[myListSyncKey] ?: 0L }.first()

    private fun decode(raw: String): AuthSession? = try {
        val stored = json.decodeFromString(StoredSession.serializer(), raw)
        AuthSession(
            accessToken = stored.accessToken,
            refreshToken = stored.refreshToken,
            expiresAtEpochSeconds = stored.expiresAtEpochSeconds,
            user = AuthUser(
                id = stored.userId,
                email = stored.email,
                phone = stored.phone,
                displayName = stored.displayName,
                createdAt = stored.createdAt,
                isEmailVerified = stored.emailVerified,
                isPhoneVerified = stored.phoneVerified,
            ),
        )
    } catch (_: Exception) {
        null
    }
}
