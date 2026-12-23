package com.velora.feature.details

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.velora.core.common.VeloraErrorCodes
import com.velora.core.common.VeloraResult
import com.velora.core.domain.model.DownloadItem
import com.velora.core.domain.model.Episode
import com.velora.core.domain.model.DownloadStatus
import com.velora.core.domain.model.MediaItem
import com.velora.core.domain.model.downloadId
import com.velora.core.domain.repository.DownloadRepository
import com.velora.core.domain.repository.MediaRepository
import com.velora.core.domain.repository.MyListRepository
import com.velora.core.domain.repository.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class DetailsViewModel @Inject constructor(
    private val mediaRepository: MediaRepository,
    private val myListRepository: MyListRepository,
    private val downloadRepository: DownloadRepository,
    private val preferencesRepository: UserPreferencesRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val mediaId: String = savedStateHandle.get<String>(ARG_MEDIA_ID).orEmpty()

    private val _uiState = MutableStateFlow(DetailsUiState())
    val uiState: StateFlow<DetailsUiState> = _uiState.asStateFlow()

    init {
        load()
        observeDownloads()
    }

    /** Keeps the Download button in step with the real download queue. */
    private fun observeDownloads() {
        viewModelScope.launch {
            downloadRepository.observeDownloads().collect { downloads ->
                val current = _uiState.value.details?.item ?: return@collect
                val activeId = currentDownloadId()
                val match = downloads.firstOrNull { it.id == activeId }
                    ?: downloads.firstOrNull { it.mediaId == current.id && it.status == DownloadStatus.COMPLETED }
                _uiState.update {
                    it.copy(
                        downloadStatus = match?.status,
                        downloadProgress = match?.progress,
                    )
                }
            }
        }
    }

    /** The download id for what the user is looking at right now. */
    private fun currentDownloadId(): String {
        val state = _uiState.value
        val item = state.details?.item
        return downloadId(
            mediaId = item?.id ?: mediaId,
            seasonNumber = if (state.isSeries) state.selectedSeasonNumber else null,
            episodeNumber = null,
        )
    }

    fun load() {
        if (mediaId.isBlank()) {
            _uiState.value = DetailsUiState(
                isLoading = false,
                error = "This title could not be opened.",
            )
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            val inList = myListRepository.isInMyList(mediaId)
            when (val result = mediaRepository.getDetails(mediaId)) {
                is VeloraResult.Success -> {
                    val details = result.data
                    val firstSeason = details.seasons.firstOrNull()
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            details = details,
                            isInMyList = inList,
                            selectedSeasonNumber = firstSeason?.seasonNumber,
                            episodes = firstSeason?.episodes.orEmpty(),
                        )
                    }
                    // Episodes may not be embedded in the details payload
                    // (TMDB returns them per season), so fetch them when the
                    // embedded list is empty.
                    if (firstSeason != null && firstSeason.episodes.isEmpty()) {
                        selectSeason(firstSeason.seasonNumber)
                    }
                }
                is VeloraResult.Error ->
                    _uiState.update {
                        val notConfigured = result.code == VeloraErrorCodes.BACKEND_NOT_CONFIGURED
                        it.copy(
                            isLoading = false,
                            error = if (notConfigured) null else result.message,
                            backendNotConfigured = notConfigured,
                        )
                    }
                VeloraResult.Loading -> Unit
            }
        }
    }

    /** Loads the episode list for [seasonNumber]. */
    fun selectSeason(seasonNumber: Int) {
        val details = _uiState.value.details ?: return
        val embedded = details.seasons
            .firstOrNull { it.seasonNumber == seasonNumber }
            ?.episodes
            .orEmpty()

        _uiState.update {
            it.copy(
                selectedSeasonNumber = seasonNumber,
                episodes = embedded,
                isLoadingEpisodes = embedded.isEmpty(),
            )
        }
        if (embedded.isNotEmpty()) return

        viewModelScope.launch {
            when (val result = mediaRepository.getEpisodes(mediaId, seasonNumber)) {
                is VeloraResult.Success -> _uiState.update {
                    it.copy(isLoadingEpisodes = false, episodes = result.data)
                }
                is VeloraResult.Error -> _uiState.update {
                    it.copy(isLoadingEpisodes = false, episodes = emptyList())
                }
                VeloraResult.Loading -> Unit
            }
        }
    }

    /** Adds or removes the open title from My List. */
    fun toggleMyList() {
        val item: MediaItem = _uiState.value.item ?: return
        viewModelScope.launch {
            val wasInList = _uiState.value.isInMyList
            runCatching { myListRepository.toggle(item) }
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isInMyList = !wasInList,
                            message = if (wasInList) {
                                "Removed from My List"
                            } else {
                                "Added to My List"
                            },
                        )
                    }
                }
                .onFailure {
                    _uiState.update { s -> s.copy(message = "Could not update My List") }
                }
        }
    }

    /**
     * Starts a download for the open title (or for [episode] when one is
     * given). Velora only downloads streams you host or are licensed to
     * distribute, so a title without a direct stream URL explains that instead
     * of failing silently.
     */
    fun download(episode: Episode? = null) {
        val state = _uiState.value
        val item = state.item ?: return
        val id = downloadId(
            mediaId = item.id,
            seasonNumber = episode?.let { state.selectedSeasonNumber },
            episodeNumber = episode?.episodeNumber,
        )
        viewModelScope.launch {
            val preferences = preferencesRepository.current()
            val request = DownloadItem(
                id = id,
                mediaId = item.id,
                title = item.title,
                posterUrl = item.posterPath,
                seasonNumber = episode?.let { state.selectedSeasonNumber },
                episodeNumber = episode?.episodeNumber,
                episodeTitle = episode?.title,
                quality = preferences.preferredQuality,
                sourceUrl = item.streamUrl,
                createdAtMillis = System.currentTimeMillis(),
                updatedAtMillis = System.currentTimeMillis(),
            )
            when (val result = downloadRepository.enqueue(request, preferences.preferredQuality, preferences.wifiOnlyDownloads)) {
                is VeloraResult.Success -> _uiState.update {
                    it.copy(
                        downloadStatus = result.data.status,
                        message = if (result.data.status == DownloadStatus.PAUSED) {
                            "Queued — it will start on Wi-Fi"
                        } else {
                            "Downloading \${item.title}"
                        },
                    )
                }
                is VeloraResult.Error -> _uiState.update { s -> s.copy(message = result.message) }
                VeloraResult.Loading -> Unit
            }
        }
    }

    /** Removes the download for the open title and frees the space. */
    fun removeDownload() {
        val item = _uiState.value.item ?: return
        viewModelScope.launch {
            downloadRepository.delete(currentDownloadId())
            _uiState.update {
                it.copy(downloadStatus = null, downloadProgress = null, message = "Download removed")
            }
        }
    }

    /** Pauses the running download for the open title. */
    fun pauseDownload() {
        viewModelScope.launch {
            downloadRepository.pause(currentDownloadId())
            _uiState.update { it.copy(message = "Download paused") }
        }
    }

    /** Clears the one-shot snackbar message after it has been shown. */
    fun consumeMessage() {
        _uiState.update { it.copy(message = null) }
    }

    companion object {
        const val ARG_MEDIA_ID = "mediaId"
    }
}
