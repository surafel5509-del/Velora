package com.velora.core.domain.model

/**
 * A viewing profile inside one account.
 *
 * An account can hold up to [MAX_PROFILES] profiles: the owner plus anyone
 * they share with. A kids profile only ever sees family-rated titles and its
 * Settings and playback controls are protected by the parental PIN.
 *
 * The PIN itself is never stored on the device or in plain text — only a
 * salted SHA-256 hash, in the `profiles.pin_hash` column.
 */
data class Profile(
    val id: String,
    val name: String,
    val avatarUrl: String?,
    val isKids: Boolean,
    val hasPin: Boolean,
    val isOwner: Boolean = false,
) {
    /** Initials shown when there is no avatar image. */
    val initials: String
        get() = name.trim().split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifEmpty { "?" }

    companion object {
        /** Profiles allowed per account. */
        const val MAX_PROFILES = 5

        /** Minimum length of a parental PIN. */
        const val PIN_LENGTH = 4
    }
}
