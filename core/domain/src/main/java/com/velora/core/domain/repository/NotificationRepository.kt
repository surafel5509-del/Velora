package com.velora.core.domain.repository

import com.velora.core.common.VeloraResult
import com.velora.core.domain.model.NotificationItem
import kotlinx.coroutines.flow.Flow

/**
 * In-app notifications.
 *
 * Read from the Supabase `notifications` table (own rows plus broadcasts) and
 * cached on the device, so the bell badge and the list work offline. New rows
 * arrive through Realtime while the app is open.
 */
interface NotificationRepository {

    /** All notifications, newest first. */
    fun observeNotifications(): Flow<List<NotificationItem>>

    /** Number of unread notifications, for the bell badge. */
    fun observeUnreadCount(): Flow<Int>

    /** Fetches the latest notifications from Supabase and merges them locally. */
    suspend fun refresh(): VeloraResult<List<NotificationItem>>

    /** Marks one notification as read, locally and on the server. */
    suspend fun markAsRead(notificationId: String)

    /** Marks everything as read. */
    suspend fun markAllAsRead()

    /** Removes a notification from the device list. */
    suspend fun dismiss(notificationId: String)

    /** Clears the local cache (sign-out / account deletion). */
    suspend fun clearLocal()
}
