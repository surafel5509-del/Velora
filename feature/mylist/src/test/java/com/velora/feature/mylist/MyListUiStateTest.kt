package com.velora.feature.mylist

import com.velora.core.domain.model.MediaItem
import com.velora.core.domain.model.MediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Unit tests for the My List UI-state filtering rules. */
class MyListUiStateTest {

    private fun item(id: String, seasons: Int? = null) = MediaItem(
        id = id,
        tmdbId = id.hashCode(),
        mediaType = if (seasons == null) MediaType.MOVIE else MediaType.SERIES,
        title = "Title $id",
        overview = "",
        posterPath = null,
        backdropPath = null,
        rating = 8.0,
        voteCount = 10,
        releaseDate = "2024",
        durationMinutes = 100,
        genres = emptyList(),
        language = "en",
        numberOfSeasons = seasons,
    )

    private val movie = item("movie-1")
    private val series = item("series-1", seasons = 2)
    private val state = MyListUiState(isLoading = false, items = listOf(movie, series))

    @Test
    fun `all filter shows everything`() {
        assertEquals(2, state.copy(filter = MyListFilter.ALL).visibleItems.size)
    }

    @Test
    fun `movie filter hides series`() {
        val visible = state.copy(filter = MyListFilter.MOVIES).visibleItems
        assertEquals(listOf(movie), visible)
    }

    @Test
    fun `series filter hides movies`() {
        val visible = state.copy(filter = MyListFilter.SERIES).visibleItems
        assertEquals(listOf(series), visible)
    }

    @Test
    fun `empty list is detected only after loading`() {
        assertTrue(MyListUiState(isLoading = false, items = emptyList()).isEmpty)
        assertFalse(MyListUiState(isLoading = true, items = emptyList()).isEmpty)
        assertFalse(state.isEmpty)
    }

    @Test
    fun `filter empty is reported when a filter matches nothing`() {
        val moviesOnly = MyListUiState(isLoading = false, items = listOf(movie))
        assertFalse(moviesOnly.copy(filter = MyListFilter.MOVIES).isFilterEmpty)
        assertTrue(moviesOnly.copy(filter = MyListFilter.SERIES).isFilterEmpty)
    }

    @Test
    fun `errors suppress the empty state`() {
        val failed = MyListUiState(isLoading = false, error = "offline")
        assertFalse(failed.isEmpty)
    }
}
