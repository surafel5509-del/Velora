package com.velora.core.data.realtime

import com.velora.core.data.auth.SessionManager
import com.velora.core.data.di.ApplicationScope
import com.velora.core.domain.repository.RealtimeState
import com.velora.core.domain.repository.RealtimeSync
import com.velora.core.network.supabase.SupabaseConfig
import com.velora.core.network.supabase.realtime.SupabaseRealtimeClient
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * [RealtimeSync] — keeps resume positions and notifications in step across the
 * user's devices.
 *
 * It opens one WebSocket per signed-in user, sends the Phoenix heartbeat every
 * 25 seconds and routes incoming `postgres_changes` rows to the listeners that
 * care. When Realtime cannot connect (offline, no backend, socket dropped) the
 * app is unaffected: every screen still works from its local store and the
 * normal refresh paths.
 */
@Singleton
class RealtimeSyncImpl @Inject constructor(
    private val client: SupabaseRealtimeClient,
    private val config: SupabaseConfig,
    private val sessionManager: SessionManager,
    @ApplicationScope private val appScope: CoroutineScope,
) : RealtimeSync {

    private val state = MutableStateFlow(RealtimeState.STOPPED)
    private var collectJob: Job? = null
    private var heartbeatJob: Job? = null
    private val progressListeners = mutableListOf<suspend (Int, String) -> Unit>()
    private val notificationListeners = mutableListOf<suspend () -> Unit>()

    override fun observeState(): Flow<RealtimeState> = state.asStateFlow()

    override suspend fun start() {
        if (!config.isConfigured) {
            state.value = RealtimeState.STOPPED
            return
        }
        val userId = sessionManager.currentUserId() ?: return
        val token = sessionManager.validAccessToken() ?: return
        if (state.value == RealtimeState.CONNECTED || state.value == RealtimeState.CONNECTING) return

        state.value = RealtimeState.CONNECTING
        client.connect(userId, token)

        collectJob?.cancel()
        collectJob = appScope.launch {
            launch {
                client.connected.collect { isConnected ->
                    state.value = if (isConnected) {
                        RealtimeState.CONNECTED
                    } else {
                        RealtimeState.DISCONNECTED
                    }
                }
            }
            client.changes.collect { change ->
                when (change.table) {
                    "watch_progress" -> {
                        val tmdbId = change.record?.get("tmdb_id")?.toString()?.toIntOrNull()
                        val mediaType = change.record?.get("media_type")
                            ?.toString()?.trim('"').orEmpty()
                        if (tmdbId != null) {
                            progressListeners.toList().forEach { it(tmdbId, mediaType) }
                        }
                    }

                    "notifications" -> notificationListeners.toList().forEach { it() }
                }
            }
        }

        heartbeatJob?.cancel()
        heartbeatJob = appScope.launch {
            while (isActive) {
                delay(HEARTBEAT_INTERVAL_MS)
                client.heartbeat()
            }
        }
    }

    override suspend fun stop() {
        collectJob?.cancel()
        heartbeatJob?.cancel()
        collectJob = null
        heartbeatJob = null
        client.disconnect()
        state.value = RealtimeState.STOPPED
    }

    override fun addProgressListener(listener: suspend (tmdbId: Int, mediaType: String) -> Unit) {
        progressListeners += listener
    }

    override fun addNotificationListener(listener: suspend () -> Unit) {
        notificationListeners += listener
    }

    private companion object {
        const val HEARTBEAT_INTERVAL_MS = 25_000L
    }
}
