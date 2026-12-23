package com.velora.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.velora.core.common.VeloraErrorCodes
import com.velora.core.common.VeloraResult
import com.velora.core.domain.repository.MediaRepository
import com.velora.core.domain.repository.NotificationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val mediaRepository: MediaRepository,
    private val notificationRepository: NotificationRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        load()
        observeUnreadNotifications()
    }

    /** Keeps the bell badge in step with the real unread count. */
    private fun observeUnreadNotifications() {
        viewModelScope.launch {
            notificationRepository.observeUnreadCount().collect { count ->
                _uiState.value = _uiState.value.copy(unreadNotifications = count)
            }
        }
    }

    fun load() {
        viewModelScope.launch {
            _uiState.value = HomeUiState(isLoading = true, backendNotConfigured = false)

            val trendingDeferred = async { mediaRepository.getTrending() }
            val top10Deferred = async { mediaRepository.getTop10() }
            val continueDeferred = async { mediaRepository.getContinueWatching() }
            val genresDeferred = async { mediaRepository.getGenres() }

            val trending = trendingDeferred.await()
            val top10 = top10Deferred.await()
            val continueWatching = continueDeferred.await()
            val genres = genresDeferred.await()

            // Genre rows: first three genres with content.
            val genreRows = mutableListOf<GenreRow>()
            if (genres is VeloraResult.Success) {
                val rowResults = genres.data.take(3).map { genre ->
                    async { genre to mediaRepository.getByGenre(genre.id) }
                }.awaitAll()
                rowResults.forEach { (genre, result) ->
                    if (result is VeloraResult.Success && result.data.isNotEmpty()) {
                        genreRows += GenreRow(genre, result.data)
                    }
                }
            }

            // Recommendations based on the top trending title.
            val recommendations = (trending as? VeloraResult.Success)
                ?.data?.firstOrNull()
                ?.let { mediaRepository.getRecommendations(it.id) }

            val firstError = listOf(trending, top10, continueWatching, genres)
                .filterIsInstance<VeloraResult.Error>()
                .firstOrNull()

            val notConfigured = listOf(trending, top10, continueWatching, genres)
                .filterIsInstance<VeloraResult.Error>()
                .any { it.code == VeloraErrorCodes.BACKEND_NOT_CONFIGURED }

            _uiState.value = HomeUiState(
                isLoading = false,
                backendNotConfigured = notConfigured,
                error = if (!notConfigured && firstError != null && trending !is VeloraResult.Success) {
                    firstError.message
                } else {
                    null
                },
                heroItems = (trending as? VeloraResult.Success)?.data?.take(5) ?: emptyList(),
                continueWatching = (continueWatching as? VeloraResult.Success)?.data ?: emptyList(),
                trending = (trending as? VeloraResult.Success)?.data ?: emptyList(),
                top10 = (top10 as? VeloraResult.Success)?.data ?: emptyList(),
                genreRows = genreRows,
                recommendations = (recommendations as? VeloraResult.Success)?.data ?: emptyList(),
            )
        }
    }
}
