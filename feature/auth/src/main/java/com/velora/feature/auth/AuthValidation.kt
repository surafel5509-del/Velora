package com.velora.feature.auth

/**
 * Pure input validation for the auth forms.
 *
 * Kept free of Compose and Android UI so it is unit-testable (see
 * `AuthValidationTest`) and so the same rules apply on every screen.
 */
object AuthValidation {

    /** Minimum password length; Supabase accepts 6, Velora asks for more. */
    const val MIN_PASSWORD_LENGTH = 8

    /** Length of the SMS code Supabase sends. */
    const val OTP_LENGTH = 6

    /**
     * Deliberately simple email shape check (local@domain.tld). Supabase is the
     * real authority — this only catches typos before a round trip, and staying
     * free of `android.util.Patterns` keeps the rules unit-testable on the JVM.
     */
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    /** Returns an error message, or null when the email looks valid. */
    fun emailError(email: String): String? = when {
        email.isBlank() -> "Enter your email address."
        !EMAIL_REGEX.matches(email.trim()) -> "That email doesn't look right."
        else -> null
    }

    /** Returns an error message, or null when the password is acceptable. */
    fun passwordError(password: String): String? = when {
        password.isBlank() -> "Choose a password."
        password.length < MIN_PASSWORD_LENGTH ->
            "Use at least $MIN_PASSWORD_LENGTH characters."
        password.none { it.isDigit() } || password.none { it.isLetter() } ->
            "Use letters and at least one number."
        else -> null
    }

    /** Sign-in only checks presence — the server decides whether it is right. */
    fun signInPasswordError(password: String): String? =
        if (password.isBlank()) "Enter your password." else null

    /** Returns an error message, or null when the display name is acceptable. */
    fun displayNameError(name: String): String? = when {
        name.isBlank() -> "Tell us what to call you."
        name.trim().length < 2 -> "Use at least 2 characters."
        name.trim().length > 30 -> "Keep it under 30 characters."
        else -> null
    }

    /**
     * Normalises a phone number to E.164. Ethiopian local numbers
     * (`09…` / `07…`) are converted to `+251…`; anything already starting
     * with `+` is kept.
     */
    fun normalizePhone(input: String): String {
        val cleaned = input.trim().replace(" ", "").replace("-", "")
        return when {
            cleaned.isEmpty() -> ""
            cleaned.startsWith("+") -> cleaned
            cleaned.startsWith("0") -> "+251" + cleaned.drop(1)
            cleaned.startsWith("251") -> "+$cleaned"
            else -> "+$cleaned"
        }
    }

    /** Returns an error message, or null when the phone number looks valid. */
    fun phoneError(phone: String): String? {
        val normalized = normalizePhone(phone)
        return when {
            normalized.isBlank() -> "Enter your phone number."
            !normalized.startsWith("+") -> "Include your country code, e.g. +251."
            normalized.drop(1).length !in 9..15 -> "That phone number doesn't look right."
            normalized.drop(1).any { !it.isDigit() } -> "Use digits only."
            else -> null
        }
    }

    /** Returns an error message, or null when the SMS code is complete. */
    fun otpError(code: String): String? = when {
        code.isBlank() -> "Enter the code we sent you."
        code.length != OTP_LENGTH -> "The code is $OTP_LENGTH digits."
        code.any { !it.isDigit() } -> "Use digits only."
        else -> null
    }

    /** Account deletion requires this exact word, typed by the user. */
    const val DELETE_CONFIRMATION = "DELETE"

    /** True when the typed text confirms account deletion. */
    fun isDeleteConfirmed(typed: String): Boolean =
        typed.trim().equals(DELETE_CONFIRMATION, ignoreCase = true)
}
