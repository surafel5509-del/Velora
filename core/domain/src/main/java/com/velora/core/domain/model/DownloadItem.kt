package com.velora.core.domain.model

/** Where a download is in its lifecycle. */
enum class DownloadStatus {
    /** Waiting for a slot in the queue. */
    QUEUED,

    /** Bytes are currently being written. */
    DOWNLOADING,

    /** Paused by the user (or by the Wi-Fi-only rule). */
    PAUSED,

    /** Finished and playable offline. */
    COMPLETED,

    /** Failed; [DownloadItem.errorMessage] says why. */
    FAILED,
}

/**
 * A title saved for offline viewing.
 *
 * Downloads are stored in the app's own external files directory, so they are
 * removed automatically when the app is uninstalled and are never visible to
 * other apps. Velora only ever downloads content you own or are licensed to
 * distribute.
 */
data class DownloadItem(
    /** Stable id: `mediaId` for a movie, `mediaId|S{season}E{episode}` for an episode. */
    val id: String,
    val mediaId: String,
    val title: String,
    val posterUrl: String?,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val episodeTitle: String? = null,
    val quality: PlaybackQuality = PlaybackQuality.AUTO,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    /** Absolute path of the finished file, once [status] is COMPLETED. */
    val localPath: String? = null,
    /** Source URL the bytes come from (a signed, expiring link). */
    val sourceUrl: String? = null,
    val errorMessage: String? = null,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
) {
    /** 0..1 progress, or null while the total size is unknown. */
    val progress: Float?
        get() = if (totalBytes <= 0L) {
            null
        } else {
            (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        }

    /** Human-readable size, e.g. `148 MB`. */
    val sizeLabel: String
        get() = formatBytes(if (totalBytes > 0) totalBytes else bytesDownloaded)

    /** `S2 · E5 · Title` for episodes, null for movies. */
    val episodeLabel: String?
        get() = if (seasonNumber != null && episodeNumber != null) {
            buildString {
                append("S").append(seasonNumber).append(" · E").append(episodeNumber)
                episodeTitle?.takeIf { it.isNotBlank() }?.let { append(" · ").append(it) }
            }
        } else {
            null
        }
}

/** Storage summary shown at the top of the Downloads screen. */
data class DownloadStorage(
    val usedBytes: Long,
    val freeBytes: Long,
) {
    /** Human-readable used space, e.g. `1.4 GB`. */
    val usedLabel: String get() = formatBytes(usedBytes)

    /** Human-readable free space. */
    val freeLabel: String get() = formatBytes(freeBytes)
}

/** Formats a byte count as B / KB / MB / GB with one decimal place. */
fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(java.util.Locale.US, "%.1f GB", gb)
        mb >= 1.0 -> String.format(java.util.Locale.US, "%.1f MB", mb)
        kb >= 1.0 -> String.format(java.util.Locale.US, "%.1f KB", kb)
        else -> "$bytes B"
    }
}

/** Builds the stable download id for a movie or one episode. */
fun downloadId(mediaId: String, seasonNumber: Int? = null, episodeNumber: Int? = null): String =
    if (seasonNumber != null && episodeNumber != null) {
        "$mediaId|S${seasonNumber}E$episodeNumber"
    } else {
        mediaId
    }
