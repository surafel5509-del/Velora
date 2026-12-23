package com.velora.core.data.remote

import com.velora.core.common.VeloraErrorCodes
import com.velora.core.common.VeloraResult
import com.velora.core.network.supabase.BackendNotConfiguredException
import com.velora.core.network.supabase.auth.dto.SupabaseErrorDto
import java.io.IOException
import kotlinx.serialization.json.Json
import retrofit2.HttpException

/**
 * Turns whatever the network layer throws into a [VeloraResult.Error] with a
 * stable [VeloraErrorCodes] code and a message a person can read.
 *
 * Supabase puts a human-readable reason in the body of its 4xx responses; we
 * surface that instead of "HTTP 400", which is the difference between "Invalid
 * login credentials" and a dead end.
 */
object SafeCall {

    /** Runs [block] and maps every failure to a [VeloraResult.Error]. */
    suspend fun <T> run(
        json: Json? = null,
        block: suspend () -> T,
    ): VeloraResult<T> = try {
        VeloraResult.Success(block())
    } catch (e: BackendNotConfiguredException) {
        VeloraResult.Error(
            message = e.message ?: "Supabase is not configured",
            cause = e,
            code = VeloraErrorCodes.BACKEND_NOT_CONFIGURED,
        )
    } catch (e: HttpException) {
        val status = e.code()
        val body = runCatching { e.response()?.errorBody()?.string() }.getOrNull()
        val parser = json ?: Json {
            ignoreUnknownKeys = true
            isLenient = true
        }
        val parsed = body?.let { raw ->
            runCatching {
                parser.decodeFromString(SupabaseErrorDto.serializer(), raw)
            }.getOrNull()
        }
        val message = parsed?.displayMessage ?: "Request failed ($status)"
        VeloraResult.Error(
            message = message,
            cause = e,
            code = codeFor(status, message),
        )
    } catch (e: IOException) {
        VeloraResult.Error(
            message = "No connection. Check your internet and try again.",
            cause = e,
            code = VeloraErrorCodes.NETWORK,
        )
    } catch (e: Exception) {
        VeloraResult.Error(
            message = e.message ?: "Something went wrong",
            cause = e,
            code = VeloraErrorCodes.UNKNOWN,
        )
    }

    /** Maps an HTTP status / Supabase message onto a stable error code. */
    fun codeFor(status: Int, message: String): String {
        val lower = message.lowercase()
        return when {
            // Registration conflicts first: a 422 from sign-up is never a
            // session problem, whatever the wording.
            "already registered" in lower || "already been registered" in lower ||
                "user_already_exists" in lower -> VeloraErrorCodes.USER_ALREADY_EXISTS

            // Session expiry has to be tested BEFORE the plain 401 branch.
            // Supabase answers an expired access token with 401 "JWT expired",
            // and if that fell through to INVALID_CREDENTIALS we would tell a
            // signed-in person their password is wrong instead of quietly
            // refreshing or asking them to sign in again.
            "jwt" in lower && (status == 401 || status == 403) ->
                VeloraErrorCodes.SESSION_EXPIRED

            "token" in lower && "expired" in lower -> VeloraErrorCodes.SESSION_EXPIRED

            status == 401 || "invalid login" in lower || "invalid grant" in lower ||
                "invalid_credentials" in lower -> VeloraErrorCodes.INVALID_CREDENTIALS

            status in 400..499 -> VeloraErrorCodes.INVALID_INPUT

            else -> VeloraErrorCodes.UNKNOWN
        }
    }
}
