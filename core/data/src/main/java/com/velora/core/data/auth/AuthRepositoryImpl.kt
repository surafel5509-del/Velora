package com.velora.core.data.auth

import android.net.Uri
import com.velora.core.common.DispatcherProvider
import com.velora.core.common.VeloraErrorCodes
import com.velora.core.common.VeloraResult
import com.velora.core.data.remote.SafeCall
import com.velora.core.data.session.SessionStore
import com.velora.core.domain.model.AuthSession
import com.velora.core.domain.model.AuthState
import com.velora.core.domain.model.AuthUser
import com.velora.core.domain.repository.AuthRepository
import com.velora.core.domain.repository.SignUpOutcome
import com.velora.core.network.supabase.BackendNotConfiguredException
import com.velora.core.network.supabase.SupabaseConfig
import com.velora.core.network.supabase.auth.SupabaseAuthApi
import com.velora.core.network.supabase.auth.dto.OtpRequest
import com.velora.core.network.supabase.auth.dto.PasswordGrantRequest
import com.velora.core.network.supabase.auth.dto.RecoverRequest
import com.velora.core.network.supabase.auth.dto.SignUpRequest
import com.velora.core.network.supabase.auth.dto.SupabaseUserDto
import com.velora.core.network.supabase.auth.dto.UpdatePasswordRequest
import com.velora.core.network.supabase.auth.dto.VerifyOtpRequest
import com.velora.core.network.supabase.functions.SupabaseFunctionsApi
import com.velora.core.network.supabase.rest.dto.DeleteAccountRequest
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * [AuthRepository] backed by Supabase Auth.
 *
 * Sign-up and sign-in (email + password), phone OTP, Google OAuth through the
 * system browser, password reset, sign-out and the mandatory in-app account
 * deletion are all plain REST calls — see `SupabaseAuthApi`.
 */
@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val authApi: SupabaseAuthApi,
    private val functionsApi: SupabaseFunctionsApi,
    private val config: SupabaseConfig,
    private val sessionStore: SessionStore,
    private val sessionManager: SessionManager,
    private val dispatchers: DispatcherProvider,
    private val json: Json,
) : AuthRepository {

    override fun observeAuthState(): Flow<AuthState> = flow {
        if (!config.isConfigured) {
            emit(AuthState.BackendNotConfigured)
            return@flow
        }
        emit(AuthState.Loading)
        withContext(dispatchers.io) { sessionManager.restore() }
        emitAll(
            sessionStore.session.map { session ->
                if (session == null) AuthState.SignedOut else AuthState.SignedIn(session.user)
            },
        )
    }

    override suspend fun currentUser(): AuthUser? = withContext(dispatchers.io) {
        sessionStore.current()?.user
    }

    override suspend fun signUp(
        email: String,
        password: String,
        displayName: String,
    ): VeloraResult<SignUpOutcome> = withContext(dispatchers.io) {
        SafeCall.run(json) {
            requireConfigured()
            val response = authApi.signUp(
                SignUpRequest(
                    email = email.trim(),
                    password = password,
                    data = mapOf("display_name" to displayName.trim()),
                ),
            )
            val accessToken = response.accessToken
            val refreshToken = response.refreshToken
            val userDto = response.user
            if (accessToken != null && refreshToken != null && userDto != null) {
                val user = userDto.toAuthUser(displayName)
                persist(accessToken, refreshToken, response.expiresAt, response.expiresIn, user)
                SignUpOutcome.SignedIn(user)
            } else {
                // Supabase requires the user to click the confirmation link.
                SignUpOutcome.EmailConfirmationRequired
            }
        }
    }

    override suspend fun signInWithEmail(
        email: String,
        password: String,
    ): VeloraResult<AuthUser> = withContext(dispatchers.io) {
        SafeCall.run(json) {
            requireConfigured()
            val response = authApi.signInWithPassword(
                body = PasswordGrantRequest(email = email.trim(), password = password),
            )
            val user = response.user?.toAuthUser() ?: error("Sign-in returned no user")
            persist(
                accessToken = response.accessToken ?: error("Sign-in returned no access token"),
                refreshToken = response.refreshToken ?: error("Sign-in returned no refresh token"),
                expiresAt = response.expiresAt,
                expiresIn = response.expiresIn,
                user = user,
            )
            user
        }
    }

    override suspend fun requestPhoneOtp(phone: String): VeloraResult<Unit> =
        withContext(dispatchers.io) {
            SafeCall.run(json) {
                requireConfigured()
                authApi.requestOtp(OtpRequest(phone = normalizePhone(phone), createUser = true))
            }
        }

    override suspend fun verifyPhoneOtp(phone: String, code: String): VeloraResult<AuthUser> =
        withContext(dispatchers.io) {
            SafeCall.run(json) {
                requireConfigured()
                val response = authApi.verifyOtp(
                    VerifyOtpRequest(
                        type = "sms",
                        token = code.trim(),
                        phone = normalizePhone(phone),
                    ),
                )
                val user = response.user?.toAuthUser() ?: error("Verification returned no user")
                persist(
                    accessToken = response.accessToken
                        ?: error("Verification returned no access token"),
                    refreshToken = response.refreshToken
                        ?: error("Verification returned no refresh token"),
                    expiresAt = response.expiresAt,
                    expiresIn = response.expiresIn,
                    user = user,
                )
                user
            }
        }

    override fun googleAuthorizeUrl(): VeloraResult<String> =
        if (!config.isConfigured) {
            notConfigured()
        } else {
            VeloraResult.Success(config.authorizeUrl("google"))
        }

    override suspend fun completeSignIn(redirectUrl: String): VeloraResult<AuthUser> =
        withContext(dispatchers.io) {
            SafeCall.run(json) {
                requireConfigured()
                val params = parseRedirect(redirectUrl)
                val accessToken = params["access_token"]
                val refreshToken = params["refresh_token"]
                if (accessToken.isNullOrBlank() || refreshToken.isNullOrBlank()) {
                    val reason = params["error_description"] ?: params["error"]
                    throw IllegalArgumentException(
                        reason?.replace('+', ' ') ?: "Sign-in was cancelled",
                    )
                }
                val expiresAt = params["expires_at"]?.toLongOrNull()
                    ?: sessionManager.resolveExpiry(null, params["expires_in"]?.toLongOrNull())
                // Ask Supabase who this token belongs to, rather than trusting
                // whatever came back in the URL fragment.
                sessionManager.publish(accessToken)
                val user = authApi.currentUser().toAuthUser()
                persist(accessToken, refreshToken, expiresAt, null, user)
                user
            }
        }

    override suspend fun sendPasswordReset(email: String): VeloraResult<Unit> =
        withContext(dispatchers.io) {
            SafeCall.run(json) {
                requireConfigured()
                authApi.recoverPassword(
                    RecoverRequest(email = email.trim(), redirectTo = config.redirectUrl),
                )
                Unit
            }
        }

    override suspend fun updatePassword(newPassword: String): VeloraResult<Unit> =
        withContext(dispatchers.io) {
            SafeCall.run(json) {
                requireConfigured()
                authApi.updatePassword(UpdatePasswordRequest(password = newPassword))
                Unit
            }
        }

    override suspend fun signOut(everywhere: Boolean): VeloraResult<Unit> =
        withContext(dispatchers.io) {
            val result = SafeCall.run(json) {
                if (config.isConfigured) {
                    runCatching { authApi.logout(if (everywhere) "global" else "local") }
                }
                Unit
            }
            // The local session is always cleared, even if the network call
            // failed — the user asked to sign out of this device.
            sessionManager.clear()
            result
        }

    override suspend fun deleteAccount(confirmation: String): VeloraResult<Unit> =
        withContext(dispatchers.io) {
            val result = SafeCall.run(json) {
                requireConfigured()
                sessionManager.validAccessToken()
                    ?: throw IllegalStateException("Your session expired. Sign in again to continue.")
                val response = functionsApi.deleteAccount(
                    DeleteAccountRequest(confirmation = confirmation),
                )
                if (!response.success) {
                    throw IllegalStateException(
                        response.message ?: "The account could not be deleted. Try again.",
                    )
                }
            }
            if (result is VeloraResult.Success) sessionManager.clear()
            result
        }

    // -- helpers -------------------------------------------------------------

    private fun requireConfigured() {
        if (!config.isConfigured) throw BackendNotConfiguredException()
    }

    private fun <T> notConfigured(): VeloraResult<T> = VeloraResult.Error(
        message = "Supabase is not configured yet.",
        code = VeloraErrorCodes.BACKEND_NOT_CONFIGURED,
    )

    private suspend fun persist(
        accessToken: String,
        refreshToken: String,
        expiresAt: Long?,
        expiresIn: Long?,
        user: AuthUser,
    ) {
        sessionStore.save(
            AuthSession(
                accessToken = accessToken,
                refreshToken = refreshToken,
                expiresAtEpochSeconds = sessionManager.resolveExpiry(expiresAt, expiresIn),
                user = user,
            ),
        )
        sessionManager.publish(accessToken)
    }

    /** Supabase sends the OAuth result in the URL fragment (`#a=b&c=d`). */
    private fun parseRedirect(url: String): Map<String, String> {
        val uri = Uri.parse(url)
        val fragment = uri.fragment.orEmpty()
        val query = uri.query.orEmpty()
        return (fragment.split('&') + query.split('&'))
            .mapNotNull { pair ->
                val index = pair.indexOf('=')
                if (index <= 0) {
                    null
                } else {
                    pair.substring(0, index) to pair.substring(index + 1)
                }
            }
            .toMap()
    }

    private fun normalizePhone(phone: String): String {
        val trimmed = phone.trim().replace(" ", "").replace("-", "")
        return if (trimmed.startsWith("+")) trimmed else "+$trimmed"
    }
}

/** Maps the Supabase user object onto Velora's [AuthUser]. */
internal fun SupabaseUserDto.toAuthUser(fallbackName: String? = null): AuthUser = AuthUser(
    id = id,
    email = email,
    phone = phone,
    displayName = userMetadata["display_name"]?.takeIf { it.isNotBlank() } ?: fallbackName,
    createdAt = createdAt,
    isEmailVerified = emailConfirmedAt != null,
    isPhoneVerified = phoneConfirmedAt != null,
)
