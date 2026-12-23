package com.velora.core.network.supabase.auth

import com.velora.core.network.supabase.auth.dto.AuthSessionDto
import com.velora.core.network.supabase.auth.dto.OtpRequest
import com.velora.core.network.supabase.auth.dto.PasswordGrantRequest
import com.velora.core.network.supabase.auth.dto.RecoverRequest
import com.velora.core.network.supabase.auth.dto.RefreshGrantRequest
import com.velora.core.network.supabase.auth.dto.SignUpRequest
import com.velora.core.network.supabase.auth.dto.SignUpResponseDto
import com.velora.core.network.supabase.auth.dto.SupabaseUserDto
import com.velora.core.network.supabase.auth.dto.UpdatePasswordRequest
import com.velora.core.network.supabase.auth.dto.VerifyOtpRequest
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Query

/**
 * Supabase Auth (GoTrue) REST API.
 *
 * Velora talks to the plain REST endpoints instead of pulling in a large SDK:
 * the surface we need is small, the endpoints are stable and documented, and it
 * keeps the app free of a dependency whose API changes between major versions.
 *
 * Every call carries the `apikey` header (added by the OkHttp interceptor);
 * calls that act on the signed-in user additionally carry the user's JWT.
 */
interface SupabaseAuthApi {

    /** Creates an account. May return a session immediately or require confirmation. */
    @Headers("Content-Type: application/json")
    @POST("signup")
    suspend fun signUp(@Body body: SignUpRequest): SignUpResponseDto

    /** Signs in with email + password and returns a session. */
    @Headers("Content-Type: application/json")
    @POST("token")
    suspend fun signInWithPassword(
        @Query("grant_type") grantType: String = "password",
        @Body body: PasswordGrantRequest,
    ): AuthSessionDto

    /** Exchanges a refresh token for a new session. */
    @Headers("Content-Type: application/json")
    @POST("token")
    suspend fun refreshSession(
        @Query("grant_type") grantType: String = "refresh_token",
        @Body body: RefreshGrantRequest,
    ): AuthSessionDto

    /** Sends a one-time code to a phone number (or email). */
    @Headers("Content-Type: application/json")
    @POST("otp")
    suspend fun requestOtp(@Body body: OtpRequest)

    /** Verifies a one-time code and returns a session. */
    @Headers("Content-Type: application/json")
    @POST("verify")
    suspend fun verifyOtp(@Body body: VerifyOtpRequest): AuthSessionDto

    /** Sends a password-reset email. */
    @Headers("Content-Type: application/json")
    @POST("recover")
    suspend fun recoverPassword(@Body body: RecoverRequest)

    /** Sets a new password for the signed-in user. */
    @Headers("Content-Type: application/json")
    @PUT("user")
    suspend fun updatePassword(@Body body: UpdatePasswordRequest): SupabaseUserDto

    /** Current user, validated against the backend. */
    @GET("user")
    suspend fun currentUser(): SupabaseUserDto

    /** Ends the current session, or every session when scope=global. */
    @POST("logout")
    suspend fun logout(@Query("scope") scope: String = "global")
}
