package com.velora.feature.downloads

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.velora.core.common.VeloraResult
import com.velora.core.domain.model.DownloadItem
import com.velora.core.domain.model.DownloadStatus
import com.velora.core.domain.model.DownloadStorage
import com.velora.core.domain.model.UserPreferences
import com.velora.core.domain.repository.DownloadRepository
import com.velora.core.domain.repository.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Filter chips above the download list. */
enum class DownloadFilter(val label: String) {
    ALL("All"),
    COMPLETED("Downloaded"),
    ACTIVE("In progress"),
}

/** Immutable UI state for the Downloads screen. */
data class DownloadsUiState(
    val isLoading: Boolean = true,
    val downloads: List<DownloadItem> = emptyList(),
    val storage: DownloadStorage = DownloadStorage(usedBytes = 0L, freeBytes = 0L),
    val preferences: UserPreferences = UserPreferences(),
    val filter: DownloadFilter = DownloadFilter.ALL,
    val message: String? = null,
) {
    /** [downloads] after [filter] has been applied. */
    val visibleDownloads: List<DownloadItem>
        get() = when (filter) {
            DownloadFilter.ALL -> downloads
            DownloadFilter.COMPLETED -> downloads.filter { it.status == DownloadStatus.COMPLETED }
            DownloadFilter.ACTIVE -> downloads.filter {
                it.status == DownloadStatus.DOWNLOADING ||
                    it.status == DownloadStatus.QUEUED ||
                    it.status == DownloadStatus.PAUSED ||
                    it.status == DownloadStatus.FAILED
            }
        }

    /** Number of finished downloads. */
    val completedCount: Int get() = downloads.count { it.status == DownloadStatus.COMPLETED }

    /** True when there is genuinely nothing downloaded yet. */
    val isEmpty: Boolean get() = !isLoading && downloads.isEmpty()

    /** True when the list has items but the filter hides all of them. */
    val isFilterEmpty: Boolean
        get() = !isLoading && downloads.isNotEmpty() && visibleDownloads.isEmpty()
}

/**
 * Downloads screen state.
 *
 * Everything here is real: the queue comes from [DownloadRepository], progress
 * updates live while bytes are written, the storage figures are read from the
 * filesystem, and the Wi-Fi-only rule is the same preference the rest of the
 * app uses.
 */
@HiltViewModel
class DownloadsViewModel @Inject constructor(
    private val downloadRepository: DownloadRepository,
    private val preferencesRepository: UserPreferencesRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DownloadsUiState())
    val uiState: StateFlow<DownloadsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            downloadRepository.observeDownloads().collect { downloads ->
                _uiState.update { it.copy(isLoading = false, downloads = downloads) }
            }
        }
        viewModelScope.launch {
            downloadRepository.observeStorage().collect { storage ->
                _uiState.update { it.copy(storage = storage) }
            }
        }
        viewModelScope.launch {
            preferencesRepository.observe().collect { preferences ->
                _uiState.update { it.copy(preferences = preferences) }
            }
        }
    }

    /** Selects a filter chip. */
    fun setFilter(filter: DownloadFilter) {
        _uiState.update { it.copy(filter = filter) }
    }

    /** Toggles the Wi-Fi-only download rule (shared with Settings). */
    fun setWifiOnly(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.update { it.copy(wifiOnlyDownloads = enabled) }
            downloadRepository.applyNetworkPolicy(onUnmeteredNetwork = !enabled)
            _uiState.update {
                it.copy(
                    message = if (enabled) {
                        "Downloads will wait for Wi-Fi"
                    } else {
                        "Downloads may use mobile data"
                    },
                )
            }
        }
    }

    /** Pauses a running download. */
    fun pause(downloadId: String) {
        viewModelScope.launch { downloadRepository.pause(downloadId) }
    }

    /** Resumes a paused or failed download from where it stopped. */
    fun resume(downloadId: String) {
        viewModelScope.launch {
            val result = downloadRepository.resume(downloadId)
            if (result is VeloraResult.Error) {
                _uiState.update { it.copy(message = result.message) }
            }
        }
    }

    /** Removes one download and frees its space. */
    fun delete(downloadId: String) {
        viewModelScope.launch {
            downloadRepository.delete(downloadId)
            _uiState.update { it.copy(message = "Download removed") }
        }
    }

    /** Removes every download. */
    fun deleteAll() {
        viewModelScope.launch {
            downloadRepository.deleteAll()
            _uiState.update { it.copy(message = "All downloads removed") }
        }
    }

    /** Clears the one-shot snackbar message. */
    fun consumeMessage() {
        _uiState.update { it.copy(message = null) }
    }
}
