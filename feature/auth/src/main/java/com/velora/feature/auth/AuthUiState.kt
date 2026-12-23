package com.velora.feature.auth

/** Which auth screen is showing. */
enum class AuthStep {
    WELCOME,
    SIGN_IN,
    SIGN_UP,
    PHONE,
    VERIFY_OTP,
    RESET_PASSWORD,
    CHECK_EMAIL,
}

/** Field-level validation errors, one per form field. */
data class AuthFormErrors(
    val email: String? = null,
    val password: String? = null,
    val displayName: String? = null,
    val phone: String? = null,
    val code: String? = null,
) {
    /** True when nothing is wrong. */
    val isEmpty: Boolean
        get() = email == null && password == null && displayName == null &&
            phone == null && code == null
}

/**
 * Immutable UI state for the auth flow (welcome, sign in, sign up, phone OTP,
 * password reset).
 */
data class AuthUiState(
    val step: AuthStep = AuthStep.WELCOME,
    val email: String = "",
    val password: String = "",
    val displayName: String = "",
    val phone: String = "",
    val code: String = "",
    val errors: AuthFormErrors = AuthFormErrors(),
    val isSubmitting: Boolean = false,
    /** Message shown in the banner above the form (server errors, info). */
    val message: String? = null,
    val messageIsError: Boolean = false,
    /** Set when the build has no Supabase project; the UI explains instead. */
    val backendNotConfigured: Boolean = false,
    /** True after a successful sign-in or sign-up; the root takes over. */
    val signedIn: Boolean = false,
    /** Seconds remaining before the SMS code can be resent. */
    val resendCooldownSeconds: Int = 0,
)
