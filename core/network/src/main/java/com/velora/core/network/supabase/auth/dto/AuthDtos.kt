package com.velora.core.network.supabase.auth.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// ---------------------------------------------------------------------------
// Request bodies — Supabase Auth REST API (`{url}/auth/v1/...`)
// ---------------------------------------------------------------------------

/** POST /auth/v1/signup */
@Serializable
data class SignUpRequest(
    val email: String,
    val password: String,
    val data: Map<String, String>? = null,
)

/** POST /auth/v1/token?grant_type=password */
@Serializable
data class PasswordGrantRequest(
    val email: String,
    val password: String,
)

/** POST /auth/v1/token?grant_type=refresh_token */
@Serializable
data class RefreshGrantRequest(
    @SerialName("refresh_token") val refreshToken: String,
)

/**
 * POST /auth/v1/otp — sends a one-time code.
 * Used for phone sign-in (`{"phone": "+2519…"}`) and passwordless email.
 */
@Serializable
data class OtpRequest(
    val email: String? = null,
    val phone: String? = null,
    @SerialName("create_user") val createUser: Boolean = true,
)

/** POST /auth/v1/verify — exchanges the code for a session. */
@Serializable
data class VerifyOtpRequest(
    val type: String,
    val token: String,
    val email: String? = null,
    val phone: String? = null,
)

/** POST /auth/v1/recover — sends a password-reset email. */
@Serializable
data class RecoverRequest(
    val email: String,
    @SerialName("redirect_to") val redirectTo: String? = null,
)

/** PUT /auth/v1/user — changes the password of the signed-in user. */
@Serializable
data class UpdatePasswordRequest(
    val password: String,
)

// ---------------------------------------------------------------------------
// Responses
// ---------------------------------------------------------------------------

/** The user object Supabase returns with every auth response. */
@Serializable
data class SupabaseUserDto(
    val id: String,
    val email: String? = null,
    val phone: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("email_confirmed_at") val emailConfirmedAt: String? = null,
    @SerialName("phone_confirmed_at") val phoneConfirmedAt: String? = null,
    @SerialName("user_metadata") val userMetadata: Map<String, String?> = emptyMap(),
)

/** POST /auth/v1/token response — a full session. */
@Serializable
data class AuthSessionDto(
    @SerialName("access_token") val accessToken: String? = null,
    @SerialName("refresh_token") val refreshToken: String? = null,
    @SerialName("expires_in") val expiresIn: Long? = null,
    @SerialName("expires_at") val expiresAt: Long? = null,
    @SerialName("token_type") val tokenType: String? = null,
    val user: SupabaseUserDto? = null,
)

/**
 * POST /auth/v1/signup response. When email confirmation is enabled Supabase
 * returns the user without a session, so both fields are optional.
 */
@Serializable
data class SignUpResponseDto(
    @SerialName("access_token") val accessToken: String? = null,
    @SerialName("refresh_token") val refreshToken: String? = null,
    @SerialName("expires_in") val expiresIn: Long? = null,
    @SerialName("expires_at") val expiresAt: Long? = null,
    val user: SupabaseUserDto? = null,
    val id: String? = null,
    val email: String? = null,
)

/** Error body Supabase returns for 4xx responses. */
@Serializable
data class SupabaseErrorDto(
    val error: String? = null,
    @SerialName("error_description") val errorDescription: String? = null,
    val msg: String? = null,
    val message: String? = null,
    @SerialName("error_code") val errorCode: String? = null,
    val code: Int? = null,
) {
    /** Best available human-readable message. */
    val displayMessage: String
        get() = errorDescription ?: msg ?: message ?: error ?: "Something went wrong"
}
