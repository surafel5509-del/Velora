package com.velora.core.data.remote

import com.velora.core.common.VeloraErrorCodes
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Supabase error → stable Velora error code mapping. Screens branch on these
 * codes (for example to show the "connect your backend" state), so they are
 * covered directly.
 */
class SafeCallErrorCodeTest {

    @Test
    fun `invalid credentials`() {
        assertEquals(
            VeloraErrorCodes.INVALID_CREDENTIALS,
            SafeCall.codeFor(400, "Invalid login credentials"),
        )
        assertEquals(
            VeloraErrorCodes.INVALID_CREDENTIALS,
            SafeCall.codeFor(401, "invalid_credentials"),
        )
    }

    @Test
    fun `duplicate account`() {
        assertEquals(
            VeloraErrorCodes.USER_ALREADY_EXISTS,
            SafeCall.codeFor(422, "User already registered"),
        )
    }

    @Test
    fun `expired session`() {
        assertEquals(
            VeloraErrorCodes.SESSION_EXPIRED,
            SafeCall.codeFor(401, "JWT expired"),
        )
        assertEquals(
            VeloraErrorCodes.SESSION_EXPIRED,
            SafeCall.codeFor(403, "invalid jwt: token is expired"),
        )
    }

    @Test
    fun `client errors become invalid input`() {
        assertEquals(
            VeloraErrorCodes.INVALID_INPUT,
            SafeCall.codeFor(400, "Password should be at least 6 characters"),
        )
        assertEquals(
            VeloraErrorCodes.INVALID_INPUT,
            SafeCall.codeFor(422, "Phone number is invalid"),
        )
    }

    @Test
    fun `server errors stay unknown`() {
        assertEquals(VeloraErrorCodes.UNKNOWN, SafeCall.codeFor(500, "Internal Server Error"))
        assertEquals(VeloraErrorCodes.UNKNOWN, SafeCall.codeFor(503, "Service Unavailable"))
    }
}
