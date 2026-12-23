package com.velora.feature.mylist

import com.velora.core.domain.model.MediaItem
import com.velora.core.domain.model.WatchHistoryEntry

/** The two halves of the My List tab: saved titles and watch history. */
enum class MyListTab(val label: String) {
    SAVED("Saved"),
    HISTORY("History"),
}

/** Filter chips shown above the My List grid. */
enum class MyListFilter(val label: String) {
    ALL("All"),
    MOVIES("Movies"),
    SERIES("Series"),
}

/** Immutable UI state for the My List screen. */
data class MyListUiState(
    val isLoading: Boolean = true,
    val items: List<MediaItem> = emptyList(),
    val history: List<WatchHistoryEntry> = emptyList(),
    val tab: MyListTab = MyListTab.SAVED,
    val filter: MyListFilter = MyListFilter.ALL,
    val error: String? = null,
    /** Last removed title, kept so the snackbar can offer an undo. */
    val lastRemoved: MediaItem? = null,
    /** One-shot snackbar text. */
    val message: String? = null,
) {
    /** [items] after the selected filter has been applied. */
    val visibleItems: List<MediaItem>
        get() = when (filter) {
            MyListFilter.ALL -> items
            MyListFilter.MOVIES -> items.filter { it.numberOfSeasons == null }
            MyListFilter.SERIES -> items.filter { it.numberOfSeasons != null }
        }

    val isEmpty: Boolean get() = !isLoading && error == null && items.isEmpty()

    /** True when the history tab has nothing in it. */
    val isHistoryEmpty: Boolean get() = !isLoading && history.isEmpty()

    val isFilterEmpty: Boolean
        get() = !isLoading && error == null && items.isNotEmpty() && visibleItems.isEmpty()
}
