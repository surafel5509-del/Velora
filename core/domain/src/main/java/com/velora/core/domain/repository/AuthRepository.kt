package com.velora.core.domain.repository

import com.velora.core.common.VeloraResult
import com.velora.core.domain.model.AuthState
import com.velora.core.domain.model.AuthUser
import kotlinx.coroutines.flow.Flow

/**
 * Account operations, backed by Supabase Auth.
 *
 * Every method returns [VeloraResult] instead of throwing, and every call
 * returns a `backend_not_configured` error when the build has no Supabase
 * project — the UI has an explicit state for that.
 */
interface AuthRepository {

    /** Emits the current auth state; the app's root renders on this. */
    fun observeAuthState(): Flow<AuthState>

    /** The signed-in user, or null. */
    suspend fun currentUser(): AuthUser?

    /** Creates an account with email + password. */
    suspend fun signUp(
        email: String,
        password: String,
        displayName: String,
    ): VeloraResult<SignUpOutcome>

    /** Signs in with email + password. */
    suspend fun signInWithEmail(email: String, password: String): VeloraResult<AuthUser>

    /** Sends a one-time code to a phone number in E.164 form (`+2519…`). */
    suspend fun requestPhoneOtp(phone: String): VeloraResult<Unit>

    /** Verifies the SMS code and signs the user in. */
    suspend fun verifyPhoneOtp(phone: String, code: String): VeloraResult<AuthUser>

    /** URL to open in a browser for Google sign-in; it redirects back to the app. */
    fun googleAuthorizeUrl(): VeloraResult<String>

    /**
     * Completes a sign-in from the `velora://login-callback#access_token=…`
     * deep link that Supabase redirects to after OAuth.
     */
    suspend fun completeSignIn(redirectUrl: String): VeloraResult<AuthUser>

    /** Sends a password-reset email. */
    suspend fun sendPasswordReset(email: String): VeloraResult<Unit>

    /** Sets a new password for the signed-in user (after a reset link). */
    suspend fun updatePassword(newPassword: String): VeloraResult<Unit>

    /** Signs out. `everywhere` revokes the refresh token on every device. */
    suspend fun signOut(everywhere: Boolean = false): VeloraResult<Unit>

    /**
     * Permanently deletes the account: the `delete-account` Edge Function
     * removes Storage files, every owned row and the Auth user. This cannot be
     * undone and the app requires an explicit typed confirmation first.
     */
    suspend fun deleteAccount(confirmation: String): VeloraResult<Unit>
}

/**
 * What happened after sign-up: either a live session, or the project requires
 * the user to confirm their email first (Supabase's default).
 */
sealed interface SignUpOutcome {
    data class SignedIn(val user: AuthUser) : SignUpOutcome
    data object EmailConfirmationRequired : SignUpOutcome
}
