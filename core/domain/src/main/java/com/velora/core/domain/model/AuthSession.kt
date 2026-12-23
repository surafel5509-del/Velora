package com.velora.core.domain.model

/**
 * A live Supabase Auth session.
 *
 * Tokens are stored encrypted-at-rest in DataStore and are never logged.
 * [expiresAtEpochSeconds] drives silent refresh: the repository refreshes a
 * minute before expiry, and on a 401 it refreshes once and retries.
 */
data class AuthSession(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtEpochSeconds: Long,
    val user: AuthUser,
) {
    /** True when the access token expires within [leewaySeconds]. */
    fun isExpired(leewaySeconds: Long = 60): Boolean =
        System.currentTimeMillis() / 1000 >= expiresAtEpochSeconds - leewaySeconds
}
