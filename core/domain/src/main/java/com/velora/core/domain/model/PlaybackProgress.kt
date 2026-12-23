package com.velora.core.domain.model

/**
 * How far a user has watched one movie or one episode.
 *
 * Phase 3 stores this locally so playback resumes where it stopped; Phase 5
 * adds Realtime sync of the same shape to the `watch_progress` table so the
 * position follows the user across devices.
 */
data class PlaybackProgress(
    val mediaId: String,
    val positionSeconds: Long,
    val durationSeconds: Long,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val updatedAtMillis: Long = 0L,
) {
    /** 0..1 fraction watched, or 0 when the duration is unknown. */
    val fraction: Float
        get() = if (durationSeconds <= 0L) {
            0f
        } else {
            (positionSeconds.toFloat() / durationSeconds.toFloat()).coerceIn(0f, 1f)
        }

    /** True once the viewer is close enough to the end to count it as watched. */
    val isFinished: Boolean
        get() = durationSeconds > 0L && positionSeconds >= durationSeconds * FINISHED_THRESHOLD

    /** Key identifying one movie or one episode of a series. */
    val key: String
        get() = playbackKey(mediaId, seasonNumber, episodeNumber)

    companion object {
        /** 95% watched counts as finished, matching common streaming practice. */
        const val FINISHED_THRESHOLD = 0.95f
    }
}

/** Stable key for a movie (`movie-457332`) or an episode (`series-1|2|5`). */
fun playbackKey(mediaId: String, seasonNumber: Int?, episodeNumber: Int?): String =
    if (seasonNumber != null && episodeNumber != null) {
        "$mediaId|$seasonNumber|$episodeNumber"
    } else {
        mediaId
    }
