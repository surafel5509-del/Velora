package com.velora.feature.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Auth form validation. These rules gate every auth screen, so they are
 * covered here rather than only through the UI.
 */
class AuthValidationTest {

    @Test
    fun `accepts normal email addresses`() {
        assertNull(AuthValidation.emailError("viewer@example.com"))
        assertNull(AuthValidation.emailError("  alemu.bekele+velora@example.et  "))
    }

    @Test
    fun `rejects malformed email addresses`() {
        assertNotNull(AuthValidation.emailError(""))
        assertNotNull(AuthValidation.emailError("   "))
        assertNotNull(AuthValidation.emailError("not-an-email"))
        assertNotNull(AuthValidation.emailError("missing@tld"))
    }

    @Test
    fun `password needs length letters and a digit`() {
        assertNull(AuthValidation.passwordError("stories2026"))
        assertNotNull(AuthValidation.passwordError(""))
        assertNotNull(AuthValidation.passwordError("short1"))
        assertNotNull(AuthValidation.passwordError("onlylettershere"))
        assertNotNull(AuthValidation.passwordError("12345678"))
    }

    @Test
    fun `sign in only requires a password to be present`() {
        assertNull(AuthValidation.signInPasswordError("x"))
        assertNotNull(AuthValidation.signInPasswordError(""))
    }

    @Test
    fun `display name rules`() {
        assertNull(AuthValidation.displayNameError("Alemu"))
        assertNotNull(AuthValidation.displayNameError(""))
        assertNotNull(AuthValidation.displayNameError("A"))
        assertNotNull(AuthValidation.displayNameError("x".repeat(31)))
    }

    @Test
    fun `normalises Ethiopian local numbers to e164`() {
        assertEquals("+251911223344", AuthValidation.normalizePhone("0911223344"))
        assertEquals("+251711223344", AuthValidation.normalizePhone("0711223344"))
        assertEquals("+251911223344", AuthValidation.normalizePhone("251911223344"))
        assertEquals("+251911223344", AuthValidation.normalizePhone("+251 911 223 344"))
    }

    @Test
    fun `validates phone numbers`() {
        assertNull(AuthValidation.phoneError("0911223344"))
        assertNull(AuthValidation.phoneError("+251911223344"))
        assertNotNull(AuthValidation.phoneError(""))
        assertNotNull(AuthValidation.phoneError("+12"))
        assertNotNull(AuthValidation.phoneError("+25191122abc"))
    }

    @Test
    fun `otp must be six digits`() {
        assertNull(AuthValidation.otpError("123456"))
        assertNotNull(AuthValidation.otpError(""))
        assertNotNull(AuthValidation.otpError("12345"))
        assertNotNull(AuthValidation.otpError("12345a"))
    }

    @Test
    fun `account deletion needs the exact word`() {
        assertTrue(AuthValidation.isDeleteConfirmed("DELETE"))
        assertTrue(AuthValidation.isDeleteConfirmed(" delete "))
        assertFalse(AuthValidation.isDeleteConfirmed("delete my account"))
        assertFalse(AuthValidation.isDeleteConfirmed(""))
    }
}
