package com.velora.core.domain.model

/** What tapping a notification should open. */
enum class NotificationTarget {
    NOTHING,
    MOVIE,
    SERIES,
    HOME,
    MY_LIST,
    DOWNLOADS,
}

/**
 * An in-app notification: new releases, finished downloads, account notices.
 *
 * Rows come from the Supabase `notifications` table — a user's own rows plus
 * broadcasts (rows with a null `user_id`) — and are cached locally so the list
 * is available offline.
 */
data class NotificationItem(
    val id: String,
    val title: String,
    val body: String?,
    val imageUrl: String?,
    val isRead: Boolean,
    val createdAtMillis: Long,
    val target: NotificationTarget = NotificationTarget.NOTHING,
    /** `movie-603` / `series-1399` when [target] is MOVIE or SERIES. */
    val mediaId: String? = null,
) {
    /** Short relative label: `Just now`, `2h ago`, `3d ago`. */
    val timeLabel: String
        get() {
            val delta = System.currentTimeMillis() - createdAtMillis
            if (delta < 0) return "Just now"
            val minutes = delta / 60_000
            val hours = minutes / 60
            val days = hours / 24
            return when {
                minutes < 1 -> "Just now"
                minutes < 60 -> "${minutes}m ago"
                hours < 24 -> "${hours}h ago"
                days < 7 -> "${days}d ago"
                else -> "${days / 7}w ago"
            }
        }
}
