package com.velora.core.domain.model

/**
 * Viewing preferences for the signed-in account.
 *
 * Stored locally in DataStore so the app is instant and works offline, and
 * mirrored to the Supabase `user_preferences` table so the same settings
 * follow the account to another device.
 */
data class UserPreferences(
    val language: String = "en",
    val darkTheme: Boolean = true,
    val preferredQuality: PlaybackQuality = PlaybackQuality.AUTO,
    val dataSaver: Boolean = false,
    val wifiOnlyDownloads: Boolean = true,
    val autoplayNextEpisode: Boolean = true,
    val subtitlesEnabled: Boolean = false,
) {
    companion object {
        const val LANGUAGE_ENGLISH = "en"
        const val LANGUAGE_AMHARIC = "am"
    }
}

/**
 * Streaming quality cap chosen in Settings and honoured by the player.
 * [AUTO] lets the HLS ladder adapt on its own.
 */
enum class PlaybackQuality(val id: String, val label: String) {
    AUTO("auto", "Auto"),
    P1080("1080p", "1080p · Full HD"),
    P720("720p", "720p · HD"),
    P480("480p", "480p · Standard"),
    P360("360p", "360p · Data saver");

    companion object {
        fun fromId(id: String?): PlaybackQuality =
            entries.firstOrNull { it.id == id } ?: AUTO
    }
}
