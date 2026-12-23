package com.velora.core.data.profile

import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Salted SHA-256 hashing for parental PINs.
 *
 * The PIN itself is never stored — not in DataStore, not in Supabase. What is
 * stored is `sha256(salt + pin)` with a per-profile random salt, compared in
 * constant time. This is a child-lock on a shared phone, not a password, but
 * it still deserves to be done properly.
 */
object PinHasher {

    private const val SEPARATOR = ":"
    private const val SALT_BYTES = 16

    /** Produces `salt:hash` for [pin]. */
    fun hash(pin: String): String {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val saltHex = salt.toHex()
        return saltHex + SEPARATOR + digest(saltHex, pin)
    }

    /** True when [pin] matches the stored [encoded] value. */
    fun verify(pin: String, encoded: String?): Boolean {
        if (encoded.isNullOrBlank()) return false
        val parts = encoded.split(SEPARATOR)
        if (parts.size != 2) return false
        val expected = parts[1]
        val actual = digest(parts[0], pin)
        return constantTimeEquals(expected, actual)
    }

    private fun digest(saltHex: String, pin: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest((saltHex + pin).toByteArray())
        return bytes.toHex()
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        if (a.length != b.length) return false
        var diff = 0
        for (i in a.indices) diff = diff or (a[i].code xor b[i].code)
        return diff == 0
    }

    private fun ByteArray.toHex(): String =
        joinToString("") { byte -> "%02x".format(byte) }
}
