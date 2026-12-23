package com.velora.core.domain.repository

/** Connection state of the live Supabase Realtime channel. */
enum class RealtimeState {
    STOPPED,
    CONNECTING,
    CONNECTED,
    DISCONNECTED,
}

/**
 * Live sync for the signed-in user.
 *
 * Velora subscribes to Postgres changes on `watch_progress` and `notifications`
 * over Supabase Realtime, so resume positions and the notification badge stay
 * correct on every signed-in device without polling.
 */
interface RealtimeSync {

    /** Current connection state. */
    fun observeState(): kotlinx.coroutines.flow.Flow<RealtimeState>

    /** Starts listening for the signed-in user; safe to call repeatedly. */
    suspend fun start()

    /** Stops listening (sign-out, app in background). */
    suspend fun stop()

    /** Registers a listener invoked when another device changes a row. */
    fun addProgressListener(listener: suspend (tmdbId: Int, mediaType: String) -> Unit)

    /** Registers a listener invoked when a notification row arrives. */
    fun addNotificationListener(listener: suspend () -> Unit)
}
