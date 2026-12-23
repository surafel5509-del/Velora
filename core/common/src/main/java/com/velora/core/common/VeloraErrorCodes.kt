package com.velora.core.common

/**
 * Stable error codes carried by [VeloraResult.Error].
 *
 * The UI branches on these instead of on message text, so wording can change
 * (or be translated) without breaking behaviour.
 */
object VeloraErrorCodes {

    /**
     * The app has no Supabase project configured yet (`SUPABASE_URL` /
     * `SUPABASE_ANON_KEY` missing from `local.properties`). Screens show a
     * "connect your backend" state instead of a generic error.
     */
    const val BACKEND_NOT_CONFIGURED = "backend_not_configured"

    /** No network, or the backend could not be reached. */
    const val NETWORK = "network"

    /** The session expired and could not be refreshed. */
    const val SESSION_EXPIRED = "session_expired"

    /** Wrong email/password, or an invalid OTP code. */
    const val INVALID_CREDENTIALS = "invalid_credentials"

    /** The account already exists (sign-up). */
    const val USER_ALREADY_EXISTS = "user_already_exists"

    /** The backend rejected the input (weak password, malformed phone, …). */
    const val INVALID_INPUT = "invalid_input"

    /** Anything else the backend returned. */
    const val UNKNOWN = "unknown"
}
