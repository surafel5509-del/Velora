package com.velora.feature.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.velora.core.common.VeloraResult
import com.velora.core.domain.model.NotificationItem
import com.velora.core.domain.model.NotificationTarget
import com.velora.core.domain.repository.NotificationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Which notifications the list is showing. */
enum class NotificationFilter(val label: String) {
    ALL("All"),
    UNREAD("Unread"),
}

/** Immutable UI state for the Notifications screen. */
data class NotificationsUiState(
    val isLoading: Boolean = true,
    val notifications: List<NotificationItem> = emptyList(),
    val filter: NotificationFilter = NotificationFilter.ALL,
    val isRefreshing: Boolean = false,
    val error: String? = null,
) {
    /** Number of unread notifications, used by the bell badge. */
    val unreadCount: Int get() = notifications.count { !it.isRead }

    /** [notifications] after [filter] has been applied. */
    val visibleNotifications: List<NotificationItem>
        get() = when (filter) {
            NotificationFilter.ALL -> notifications
            NotificationFilter.UNREAD -> notifications.filterNot { it.isRead }
        }

    /** True when there is genuinely nothing to show. */
    val isEmpty: Boolean get() = !isLoading && notifications.isEmpty()

    /** True when the list has items but the filter hides all of them. */
    val isFilterEmpty: Boolean
        get() = !isLoading && notifications.isNotEmpty() && visibleNotifications.isEmpty()
}

/**
 * Notifications screen state.
 *
 * The list is served from the device cache first, so it renders instantly and
 * works offline; a refresh pulls the account's rows plus broadcasts from the
 * Supabase `notifications` table. Realtime pushes new rows in while the screen
 * is open (see `RealtimeSync`).
 */
@HiltViewModel
class NotificationsViewModel @Inject constructor(
    private val notificationRepository: NotificationRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(NotificationsUiState())
    val uiState: StateFlow<NotificationsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            notificationRepository.observeNotifications().collect { items ->
                _uiState.update { it.copy(isLoading = false, notifications = items) }
            }
        }
        refresh()
    }

    /** Pulls the latest notifications from Supabase. */
    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            val result = notificationRepository.refresh()
            _uiState.update { state ->
                state.copy(
                    isRefreshing = false,
                    error = (result as? VeloraResult.Error)?.message,
                )
            }
        }
    }

    /** Selects the All / Unread filter. */
    fun setFilter(filter: NotificationFilter) {
        _uiState.update { it.copy(filter = filter) }
    }

    /** Marks one notification read and returns where it should navigate. */
    fun onNotificationClick(item: NotificationItem): NotificationTarget {
        if (!item.isRead) {
            viewModelScope.launch { notificationRepository.markAsRead(item.id) }
        }
        return item.target
    }

    /** Marks everything read. */
    fun markAllAsRead() {
        viewModelScope.launch { notificationRepository.markAllAsRead() }
    }

    /** Removes one notification from the list. */
    fun dismiss(notificationId: String) {
        viewModelScope.launch { notificationRepository.dismiss(notificationId) }
    }
}
