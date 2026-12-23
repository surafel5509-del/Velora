package com.velora.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.velora.core.common.VeloraErrorCodes
import com.velora.core.common.VeloraResult
import com.velora.core.domain.repository.MediaRepository
import com.velora.core.domain.repository.SearchFilters
import com.velora.core.domain.repository.SearchHistoryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val mediaRepository: MediaRepository,
    private val historyRepository: SearchHistoryRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            when (val result = mediaRepository.getGenres()) {
                is VeloraResult.Success -> _uiState.update {
                    it.copy(genres = result.data, backendNotConfigured = false)
                }

                is VeloraResult.Error -> _uiState.update {
                    it.copy(backendNotConfigured = result.code == VeloraErrorCodes.BACKEND_NOT_CONFIGURED)
                }

                VeloraResult.Loading -> Unit
            }
        }
        viewModelScope.launch {
            historyRepository.observeHistory().collect { history ->
                _uiState.update { it.copy(history = history) }
            }
        }
    }

    /** Instant search: debounced so we don't query on every keystroke. */
    fun onQueryChange(query: String) {
        _uiState.update { it.copy(query = query) }
        scheduleSearch(debounceMs = 300)
    }

    fun onSearchSubmit() {
        val query = _uiState.value.query.trim()
        if (query.isNotBlank()) {
            viewModelScope.launch { historyRepository.addQuery(query) }
        }
        scheduleSearch(debounceMs = 0)
    }

    fun onVoiceResult(text: String) {
        _uiState.update { it.copy(query = text) }
        onSearchSubmit()
    }

    fun onHistoryClick(query: String) {
        _uiState.update { it.copy(query = query) }
        onSearchSubmit()
    }

    fun toggleGenre(genreId: Int) {
        _uiState.update { state ->
            val updated = if (genreId in state.selectedGenreIds) {
                state.selectedGenreIds - genreId
            } else {
                state.selectedGenreIds + genreId
            }
            state.copy(selectedGenreIds = updated)
        }
        scheduleSearch(debounceMs = 150)
    }

    fun setMinRating(rating: Double?) {
        _uiState.update { it.copy(minRating = rating) }
        scheduleSearch(debounceMs = 150)
    }

    fun setYearRange(minYear: Int?, maxYear: Int?) {
        _uiState.update { it.copy(minYear = minYear, maxYear = maxYear) }
        scheduleSearch(debounceMs = 150)
    }

    fun setLanguage(language: String?) {
        _uiState.update { it.copy(language = language) }
        scheduleSearch(debounceMs = 150)
    }

    fun clearFilters() {
        _uiState.update {
            it.copy(
                selectedGenreIds = emptySet(),
                minYear = null,
                maxYear = null,
                minRating = null,
                language = null,
            )
        }
        scheduleSearch(debounceMs = 0)
    }

    fun clearHistory() {
        viewModelScope.launch { historyRepository.clear() }
    }

    private fun scheduleSearch(debounceMs: Long) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            if (debounceMs > 0) delay(debounceMs)
            performSearch()
        }
    }

    private suspend fun performSearch() {
        val state = _uiState.value
        _uiState.update { it.copy(isSearching = true, error = null) }
        val filters = SearchFilters(
            genreIds = state.selectedGenreIds.toList(),
            minYear = state.minYear,
            maxYear = state.maxYear,
            language = state.language,
            minRating = state.minRating,
        )
        when (val result = mediaRepository.search(state.query, filters)) {
            is VeloraResult.Success ->
                _uiState.update { it.copy(isSearching = false, results = result.data) }
            is VeloraResult.Error ->
                _uiState.update {
                    val notConfigured = result.code == VeloraErrorCodes.BACKEND_NOT_CONFIGURED
                    it.copy(
                        isSearching = false,
                        error = if (notConfigured) null else result.message,
                        backendNotConfigured = notConfigured,
                        results = emptyList(),
                    )
                }
            VeloraResult.Loading -> Unit
        }
    }
}
