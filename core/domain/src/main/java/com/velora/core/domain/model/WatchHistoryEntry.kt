package com.velora.core.domain.model

/**
 * One entry in "Continue watching" / watch history.
 *
 * Stored on the device and mirrored to the Supabase `watch_history` table, so
 * the list follows the account between devices.
 */
data class WatchHistoryEntry(
    val mediaId: String,
    val tmdbId: Int,
    val mediaType: MediaType,
    val title: String,
    val posterUrl: String?,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    /** Seconds actually watched. */
    val durationWatchedSeconds: Long = 0L,
    val completed: Boolean = false,
    val watchedAtMillis: Long = 0L,
) {
    /** `S2 · E5` for episodes, null for movies. */
    val episodeLabel: String?
        get() = if (seasonNumber != null && episodeNumber != null) {
            "S$seasonNumber · E$episodeNumber"
        } else {
            null
        }

    /** Stable key for one movie or one episode. */
    val key: String
        get() = playbackKey(mediaId, seasonNumber, episodeNumber)
}
