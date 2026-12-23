package com.velora.feature.search

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Unit tests for the Search UI-state rules (query vs filters). */
class SearchUiStateTest {

    @Test
    fun `blank query and no filters is not an active search`() {
        val state = SearchUiState(query = "   ")
        assertFalse(state.hasQuery)
        assertFalse(state.hasFilters)
        assertFalse(state.isActiveSearch)
    }

    @Test
    fun `typing a query activates search`() {
        val state = SearchUiState(query = "arrival")
        assertTrue(state.hasQuery)
        assertTrue(state.isActiveSearch)
    }

    @Test
    fun `genre selection counts as a filter`() {
        val state = SearchUiState(selectedGenreIds = setOf(16))
        assertTrue(state.hasFilters)
        assertTrue(state.isActiveSearch)
    }

    @Test
    fun `rating year and language each count as filters`() {
        assertTrue(SearchUiState(minRating = 8.0).hasFilters)
        assertTrue(SearchUiState(minYear = 2020).hasFilters)
        assertTrue(SearchUiState(maxYear = 2009).hasFilters)
        assertTrue(SearchUiState(language = "am").hasFilters)
    }

    @Test
    fun `defaults report no filters`() {
        assertFalse(SearchUiState().hasFilters)
    }
}
