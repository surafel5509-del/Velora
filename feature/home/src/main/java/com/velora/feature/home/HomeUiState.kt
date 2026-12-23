package com.velora.feature.home

import com.velora.core.domain.model.Genre
import com.velora.core.domain.model.MediaItem

/** One genre row on the Home screen. */
data class GenreRow(
    val genre: Genre,
    val items: List<MediaItem>,
)

/** Immutable UI state for the Home screen. */
data class HomeUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    /**
     * True when this build has no Supabase project configured. Velora ships no
     * demo catalog, so the screen explains how to connect a backend instead of
     * inventing rows.
     */
    val backendNotConfigured: Boolean = false,
    val heroItems: List<MediaItem> = emptyList(),
    val continueWatching: List<MediaItem> = emptyList(),
    val trending: List<MediaItem> = emptyList(),
    val top10: List<MediaItem> = emptyList(),
    val genreRows: List<GenreRow> = emptyList(),
    val recommendations: List<MediaItem> = emptyList(),
    /** Unread notifications, for the bell badge in the top corner. */
    val unreadNotifications: Int = 0,
) {
    val isEmpty: Boolean
        get() = !isLoading && error == null &&
            heroItems.isEmpty() && trending.isEmpty() && top10.isEmpty()
}
