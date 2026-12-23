package com.velora.feature.search

import com.velora.core.domain.model.Genre
import com.velora.core.domain.model.MediaItem

/** Immutable UI state for the Search screen. */
data class SearchUiState(
    val query: String = "",
    val isSearching: Boolean = false,
    val results: List<MediaItem> = emptyList(),
    val genres: List<Genre> = emptyList(),
    val selectedGenreIds: Set<Int> = emptySet(),
    val minYear: Int? = null,
    val maxYear: Int? = null,
    val minRating: Double? = null,
    val language: String? = null,
    val history: List<String> = emptyList(),
    val error: String? = null,
    /** True when this build has no Supabase project configured. */
    val backendNotConfigured: Boolean = false,
) {
    val hasQuery: Boolean get() = query.isNotBlank()

    val hasFilters: Boolean
        get() = selectedGenreIds.isNotEmpty() || minYear != null ||
            maxYear != null || minRating != null || language != null

    /** True when the user is actively searching (query or filters applied). */
    val isActiveSearch: Boolean get() = hasQuery || hasFilters
}
