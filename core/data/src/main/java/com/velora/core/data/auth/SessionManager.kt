package com.velora.core.data.auth

import com.velora.core.data.session.SessionStore
import com.velora.core.network.supabase.InMemoryAccessTokenProvider
import com.velora.core.network.supabase.SupabaseConfig
import com.velora.core.network.supabase.auth.SupabaseAuthApi
import com.velora.core.network.supabase.auth.dto.RefreshGrantRequest
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Owns the lifecycle of the signed-in session.
 *
 * Responsibilities:
 *  * keep the in-memory bearer token in sync with the persisted session,
 *  * refresh the access token silently a minute before it expires (guarded by
 *    a mutex so ten concurrent calls trigger one refresh, not ten),
 *  * expose the current user id to the data sources that talk to PostgREST.
 */
@Singleton
class SessionManager @Inject constructor(
    private val sessionStore: SessionStore,
    private val authApi: SupabaseAuthApi,
    private val config: SupabaseConfig,
    private val tokenStore: InMemoryAccessTokenProvider,
) {

    private val refreshMutex = Mutex()

    /** Publishes a freshly saved session to the HTTP layer. */
    fun publish(accessToken: String?) {
        tokenStore.update(accessToken)
    }

    /** Restores the persisted session into the HTTP layer at app start. */
    suspend fun restore() {
        tokenStore.update(sessionStore.current()?.accessToken)
    }

    /** The signed-in user's id, or null. */
    suspend fun currentUserId(): String? = sessionStore.current()?.user?.id

    /**
     * A valid access token, refreshing it first when it is about to expire.
     * Returns null when nobody is signed in or the refresh fails (the caller
     * then treats the user as signed out).
     */
    suspend fun validAccessToken(): String? {
        if (!config.isConfigured) return null
        val session = sessionStore.current() ?: return null
        if (!session.isExpired()) {
            tokenStore.update(session.accessToken)
            return session.accessToken
        }
        return refreshMutex.withLock {
            val latest = sessionStore.current() ?: return null
            if (!latest.isExpired()) {
                tokenStore.update(latest.accessToken)
                return latest.accessToken
            }
            try {
                val response = authApi.refreshSession(
                    body = RefreshGrantRequest(latest.refreshToken),
                )
                val accessToken = response.accessToken ?: return null
                val refreshToken = response.refreshToken
                val expiresAt = resolveExpiry(response.expiresAt, response.expiresIn)
                sessionStore.updateTokens(accessToken, refreshToken, expiresAt)
                tokenStore.update(accessToken)
                accessToken
            } catch (_: Exception) {
                // The refresh token is dead: drop the session so the app shows
                // the sign-in screen instead of looping on 401s.
                clear()
                null
            }
        }
    }

    /** Forgets the session locally and in the HTTP layer. */
    suspend fun clear() {
        sessionStore.clear()
        tokenStore.update(null)
    }

    /** Supabase returns either an absolute `expires_at` or a relative `expires_in`. */
    fun resolveExpiry(expiresAt: Long?, expiresIn: Long?): Long {
        expiresAt?.let { return it }
        val seconds = expiresIn ?: DEFAULT_LIFETIME_SECONDS
        return System.currentTimeMillis() / 1000 + seconds
    }

    private companion object {
        const val DEFAULT_LIFETIME_SECONDS = 3600L
    }
}
