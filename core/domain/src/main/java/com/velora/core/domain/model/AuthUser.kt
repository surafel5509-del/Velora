package com.velora.core.domain.model

/**
 * The signed-in account, as Velora models it.
 *
 * Supabase Auth is the source of truth; this is the trimmed view the app
 * needs. No token material lives here — see [AuthSession].
 */
data class AuthUser(
    val id: String,
    val email: String?,
    val phone: String?,
    val displayName: String?,
    val createdAt: String?,
    val isEmailVerified: Boolean,
    val isPhoneVerified: Boolean,
) {
    /** What to show in the UI: display name, else the email local part, else phone. */
    val label: String
        get() = displayName?.takeIf { it.isNotBlank() }
            ?: email?.substringBefore('@')?.takeIf { it.isNotBlank() }
            ?: phone.orEmpty()
}
