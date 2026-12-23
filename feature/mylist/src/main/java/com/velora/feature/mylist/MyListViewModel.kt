package com.velora.feature.mylist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.velora.core.data.mylist.MyListRepositoryImpl
import com.velora.core.domain.model.MediaItem
import com.velora.core.domain.repository.MyListRepository
import com.velora.core.domain.repository.WatchHistoryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class MyListViewModel @Inject constructor(
    private val myListRepository: MyListRepository,
    private val myListSync: MyListRepositoryImpl,
    private val watchHistoryRepository: WatchHistoryRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MyListUiState())
    val uiState: StateFlow<MyListUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            myListRepository.observeMyList()
                .catch { throwable ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = throwable.message ?: "My List could not be loaded.",
                        )
                    }
                }
                .collect { items ->
                    _uiState.update { it.copy(isLoading = false, error = null, items = items) }
                }
        }
        viewModelScope.launch {
            watchHistoryRepository.observeHistory().collect { entries ->
                _uiState.update { it.copy(history = entries) }
            }
        }
        refresh()
    }

    /**
     * Pulls the account's list from Supabase and merges it with what is on the
     * device. Silent when there is no backend or no connection — My List works
     * either way, it just doesn't sync.
     */
    fun refresh() {
        viewModelScope.launch { runCatching { myListSync.sync() } }
    }

    fun setFilter(filter: MyListFilter) {
        _uiState.update { it.copy(filter = filter) }
    }

    /** Switches between the Saved and History halves of this tab. */
    fun setTab(tab: MyListTab) {
        _uiState.update { it.copy(tab = tab) }
        if (tab == MyListTab.HISTORY) syncHistory()
    }

    /** Pulls the account's watch history from Supabase. */
    fun syncHistory() {
        viewModelScope.launch { runCatching { watchHistoryRepository.sync() } }
    }

    /** Removes one entry from the watch history. */
    fun removeHistoryEntry(key: String) {
        viewModelScope.launch {
            runCatching { watchHistoryRepository.remove(key) }
                .onSuccess { _uiState.update { it.copy(message = "Removed from history") } }
        }
    }

    /** Clears the whole watch history, here and on the account. */
    fun clearHistory() {
        viewModelScope.launch {
            runCatching { watchHistoryRepository.clearAll() }
                .onSuccess { _uiState.update { it.copy(message = "Watch history cleared") } }
                .onFailure { s -> _uiState.update { st -> st.copy(message = "Could not clear history") } }
        }
    }

    fun remove(item: MediaItem) {
        viewModelScope.launch {
            runCatching { myListRepository.remove(item.id) }
                .onSuccess {
                    _uiState.update {
                        it.copy(lastRemoved = item, message = "Removed ${item.title}")
                    }
                }
                .onFailure {
                    _uiState.update { s -> s.copy(message = "Could not remove ${item.title}") }
                }
        }
    }

    /** Restores the title removed by the last [remove] call. */
    fun undoRemove() {
        val item = _uiState.value.lastRemoved ?: return
        viewModelScope.launch {
            runCatching { myListRepository.add(item) }
                .onSuccess {
                    _uiState.update { it.copy(lastRemoved = null, message = "Restored ${item.title}") }
                }
                .onFailure {
                    _uiState.update { s -> s.copy(message = "Could not restore ${item.title}") }
                }
        }
    }

    fun clearAll() {
        viewModelScope.launch {
            runCatching {
                _uiState.value.items.forEach { myListRepository.remove(it.id) }
            }.onSuccess {
                _uiState.update { it.copy(lastRemoved = null, message = "My List cleared") }
            }.onFailure {
                _uiState.update { s -> s.copy(message = "Could not clear My List") }
            }
        }
    }

    fun consumeMessage() {
        _uiState.update { it.copy(message = null) }
    }

    fun consumeUndo() {
        _uiState.update { it.copy(lastRemoved = null) }
    }
}
