package com.velora.core.data.history

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.velora.core.common.DispatcherProvider
import com.velora.core.common.VeloraResult
import com.velora.core.data.auth.SessionManager
import com.velora.core.data.mylist.toDomainName
import com.velora.core.data.mylist.toRemoteName
import com.velora.core.data.remote.SafeCall
import com.velora.core.domain.model.MediaType
import com.velora.core.domain.model.WatchHistoryEntry
import com.velora.core.domain.repository.WatchHistoryRepository
import com.velora.core.network.supabase.SupabaseConfig
import com.velora.core.network.supabase.rest.SupabaseRestApi
import com.velora.core.network.supabase.rest.dto.WatchHistoryRowDto
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

private val Context.watchHistoryDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "velora_watch_history",
)

private const val MAX_HISTORY = 100

/** Device copy of one history entry. */
@Serializable
data class StoredHistoryEntry(
    val mediaId: String,
    val tmdbId: Int,
    val mediaType: String,
    val title: String,
    val posterUrl: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val durationWatchedSeconds: Long = 0L,
    val completed: Boolean = false,
    val watchedAtMillis: Long = 0L,
)

/**
 * [WatchHistoryRepository] — local first, mirrored to Supabase.
 *
 * The device list is what "Continue watching" reads, so it updates the instant
 * playback moves; the same rows are pushed to `watch_history` and pulled back
 * on sign-in, which is what makes the list follow the account.
 */
@Singleton
class WatchHistoryRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val restApi: SupabaseRestApi,
    private val config: SupabaseConfig,
    private val sessionManager: SessionManager,
    private val dispatchers: DispatcherProvider,
    private val json: Json,
) : WatchHistoryRepository {

    private val key = stringPreferencesKey("history")

    override fun observeHistory(): Flow<List<WatchHistoryEntry>> =
        context.watchHistoryDataStore.data.map { prefs ->
            decode(prefs[key]).map { it.toDomain() }.sortedByDescending { it.watchedAtMillis }
        }

    override fun observeContinueWatching(): Flow<List<WatchHistoryEntry>> =
        observeHistory().map { list -> list.filterNot { it.completed } }

    override suspend fun record(entry: WatchHistoryEntry) {
        withContext(dispatchers.io) {
            val updated = entry.copy(watchedAtMillis = System.currentTimeMillis())
            val items = decode(context.watchHistoryDataStore.data.first()[key]).toMutableList()
            items.removeAll { it.keyOf() == updated.key }
            items.add(0, updated.toStored())
            save(items.take(MAX_HISTORY))
            push(updated)
        }
    }

    override suspend fun remove(entryKey: String) {
        withContext(dispatchers.io) {
            // `entryKey` is the playback key of one title; `key` is the
            // Preferences.Key this repository stores its list under, so the
            // two must not share a name.
            val items = decode(context.watchHistoryDataStore.data.first()[key]).toMutableList()
            val removed = items.firstOrNull { it.keyOf() == entryKey }
            items.removeAll { it.keyOf() == entryKey }
            save(items)

            if (!config.isConfigured || removed == null) return@withContext
            val userId = sessionManager.currentUserId() ?: return@withContext
            runCatching {
                sessionManager.validAccessToken() ?: return@runCatching
                restApi.deleteWatchHistory(
                    userIdFilter = "eq.$userId",
                    tmdbIdFilter = "eq.${removed.tmdbId}",
                )
            }
        }
    }

    override suspend fun clearAll(): VeloraResult<Unit> = withContext(dispatchers.io) {
        context.watchHistoryDataStore.edit { it.remove(key) }
        if (!config.isConfigured) return@withContext VeloraResult.Success(Unit)
        val userId = sessionManager.currentUserId() ?: return@withContext VeloraResult.Success(Unit)
        SafeCall.run(json) {
            sessionManager.validAccessToken()
            restApi.deleteAllWatchHistory(userIdFilter = "eq.$userId")
        }
    }

    override suspend fun sync(): VeloraResult<List<WatchHistoryEntry>> =
        withContext(dispatchers.io) {
            if (!config.isConfigured) {
                return@withContext VeloraResult.Success(currentEntries())
            }
            val userId = sessionManager.currentUserId()
                ?: return@withContext VeloraResult.Success(currentEntries())
            SafeCall.run(json) {
                sessionManager.validAccessToken()
                val remote = restApi.watchHistory(userIdFilter = "eq.$userId")
                val local = decode(context.watchHistoryDataStore.data.first()[key])
                val localKeys = local.map { it.keyOf() }.toSet()
                val merged = (
                    local + remote
                        .filterNot { row -> row.keyOf() in localKeys }
                        .map { it.toStored() }
                    )
                    .sortedByDescending { it.watchedAtMillis }
                    .take(MAX_HISTORY)
                save(merged)
                currentEntries()
            }
        }

    // -- helpers -------------------------------------------------------------

    private suspend fun currentEntries(): List<WatchHistoryEntry> =
        decode(context.watchHistoryDataStore.data.first()[key])
            .map { it.toDomain() }
            .sortedByDescending { it.watchedAtMillis }

    private suspend fun save(items: List<StoredHistoryEntry>) {
        val encoded = json.encodeToString(ListSerializer(StoredHistoryEntry.serializer()), items)
        context.watchHistoryDataStore.edit { it[key] = encoded }
    }

    private fun decode(raw: String?): List<StoredHistoryEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(StoredHistoryEntry.serializer()), raw)
        }.getOrDefault(emptyList())
    }

    private suspend fun push(entry: WatchHistoryEntry) {
        if (!config.isConfigured) return
        val userId = sessionManager.currentUserId() ?: return
        runCatching {
            sessionManager.validAccessToken() ?: return@runCatching
            restApi.insertWatchHistory(entry.toRow(userId))
        }
    }
}

internal fun StoredHistoryEntry.keyOf(): String =
    if (seasonNumber != null && episodeNumber != null) {
        "$mediaId|$seasonNumber|$episodeNumber"
    } else {
        mediaId
    }

internal fun WatchHistoryRowDto.keyOf(): String {
    val type = mediaType.toDomainName().lowercase()
    val mediaId = "$type-$tmdbId"
    return if (seasonNumber > 0 && episodeNumber > 0) {
        "$mediaId|$seasonNumber|$episodeNumber"
    } else {
        mediaId
    }
}

internal fun WatchHistoryEntry.toStored(): StoredHistoryEntry = StoredHistoryEntry(
    mediaId = mediaId,
    tmdbId = tmdbId,
    mediaType = mediaType.name,
    title = title,
    posterUrl = posterUrl,
    seasonNumber = seasonNumber,
    episodeNumber = episodeNumber,
    durationWatchedSeconds = durationWatchedSeconds,
    completed = completed,
    watchedAtMillis = watchedAtMillis,
)

internal fun StoredHistoryEntry.toDomain(): WatchHistoryEntry = WatchHistoryEntry(
    mediaId = mediaId,
    tmdbId = tmdbId,
    mediaType = runCatching { MediaType.valueOf(mediaType) }.getOrDefault(MediaType.UNKNOWN),
    title = title,
    posterUrl = posterUrl,
    seasonNumber = seasonNumber,
    episodeNumber = episodeNumber,
    durationWatchedSeconds = durationWatchedSeconds,
    completed = completed,
    watchedAtMillis = watchedAtMillis,
)

internal fun WatchHistoryRowDto.toStored(): StoredHistoryEntry {
    val domainType = mediaType.toDomainName()
    return StoredHistoryEntry(
        mediaId = "${domainType.lowercase()}-$tmdbId",
        tmdbId = tmdbId,
        mediaType = domainType,
        title = title ?: "Untitled",
        posterUrl = posterPath,
        seasonNumber = seasonNumber.takeIf { it > 0 },
        episodeNumber = episodeNumber.takeIf { it > 0 },
        durationWatchedSeconds = durationWatchedSeconds,
        completed = completed,
        watchedAtMillis = parseHistoryTimestamp(watchedAt),
    )
}

internal fun WatchHistoryEntry.toRow(userId: String): WatchHistoryRowDto = WatchHistoryRowDto(
    userId = userId,
    tmdbId = tmdbId,
    mediaType = mediaType.name.toRemoteName(),
    title = title,
    posterPath = posterUrl,
    seasonNumber = seasonNumber ?: 0,
    episodeNumber = episodeNumber ?: 0,
    durationWatchedSeconds = durationWatchedSeconds,
    completed = completed,
)

/** Reuses the tolerant ISO parser from the notifications package. */
private fun parseHistoryTimestamp(value: String?): Long =
    com.velora.core.data.notifications.parseIsoTimestamp(value)
