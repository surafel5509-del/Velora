package com.velora.core.data.progress

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.velora.core.common.DispatcherProvider
import com.velora.core.data.auth.SessionManager
import com.velora.core.data.mylist.toDomainName
import com.velora.core.data.mylist.toRemoteName
import com.velora.core.data.notifications.parseIsoTimestamp
import com.velora.core.domain.model.MediaType
import com.velora.core.domain.model.PlaybackProgress
import com.velora.core.domain.model.playbackKey
import com.velora.core.domain.repository.PlaybackProgressRepository
import com.velora.core.network.supabase.SupabaseConfig
import com.velora.core.network.supabase.rest.SupabaseRestApi
import com.velora.core.network.supabase.rest.dto.WatchProgressRowDto
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.playbackProgressDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "playback_progress",
)

private const val MAX_ENTRIES = 200

@Serializable
private data class StoredProgress(
    val mediaId: String,
    val positionSeconds: Long,
    val durationSeconds: Long,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val updatedAtMillis: Long = 0L,
)

private fun StoredProgress.toDomain(): PlaybackProgress = PlaybackProgress(
    mediaId = mediaId,
    positionSeconds = positionSeconds,
    durationSeconds = durationSeconds,
    seasonNumber = seasonNumber,
    episodeNumber = episodeNumber,
    updatedAtMillis = updatedAtMillis,
)

private fun PlaybackProgress.toStored(): StoredProgress = StoredProgress(
    mediaId = mediaId,
    positionSeconds = positionSeconds,
    durationSeconds = durationSeconds,
    seasonNumber = seasonNumber,
    episodeNumber = episodeNumber,
    updatedAtMillis = updatedAtMillis,
)

/**
 * Resume positions: written to the device first, then mirrored to Supabase.
 *
 * The player never waits for the network — [save] writes to DataStore and
 * returns, and the push to `watch_progress` happens afterwards on a best-effort
 * basis. When another device saves a position, Realtime tells [RealtimeSync]
 * and the next [pullRemote] brings it in, which is what makes "resume across
 * devices" work without the player knowing Supabase exists.
 */
@Singleton
class PlaybackProgressRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val restApi: SupabaseRestApi,
    private val config: SupabaseConfig,
    private val sessionManager: SessionManager,
    private val dispatchers: DispatcherProvider,
) : PlaybackProgressRepository {

    private val json = Json { ignoreUnknownKeys = true }
    private val key = stringPreferencesKey("playback_progress_items")

    override suspend fun get(
        mediaId: String,
        seasonNumber: Int?,
        episodeNumber: Int?,
    ): PlaybackProgress? {
        val wanted = playbackKey(mediaId, seasonNumber, episodeNumber)
        return readAll().firstOrNull { it.key == wanted }
    }

    override suspend fun save(progress: PlaybackProgress) {
        // A finished title is no longer "in progress" — drop it instead of
        // storing a 100% entry.
        if (progress.isFinished) {
            clear(progress.mediaId, progress.seasonNumber, progress.episodeNumber)
            return
        }
        val stamped = progress.copy(updatedAtMillis = System.currentTimeMillis())
        val updated = (listOf(stamped) + readAll().filterNot { it.key == stamped.key })
            .sortedByDescending { it.updatedAtMillis }
            .take(MAX_ENTRIES)
        writeAll(updated)
        push(stamped)
    }

    override suspend fun clear(mediaId: String, seasonNumber: Int?, episodeNumber: Int?) {
        val target = playbackKey(mediaId, seasonNumber, episodeNumber)
        writeAll(readAll().filterNot { it.key == target })
        removeRemote(mediaId)
    }

    override fun observeAll(): Flow<List<PlaybackProgress>> =
        context.playbackProgressDataStore.data.map { prefs ->
            decode(prefs[key]).sortedByDescending { it.updatedAtMillis }
        }

    /**
     * Merges the account's server-side positions into the device copy, keeping
     * whichever position is newer. Called on sign-in and whenever Realtime
     * reports a `watch_progress` change from another device.
     */
    suspend fun pullRemote() = withContext(dispatchers.io) {
        if (!config.isConfigured) return@withContext
        val userId = sessionManager.currentUserId() ?: return@withContext
        val remote = runCatching {
            sessionManager.validAccessToken() ?: return@withContext
            restApi.watchProgress(userIdFilter = "eq.$userId")
        }.getOrNull() ?: return@withContext

        val local = readAll().associateBy { it.key }.toMutableMap()
        remote.forEach { row ->
            val incoming = row.toDomain() ?: return@forEach
            val existing = local[incoming.key]
            if (existing == null || incoming.updatedAtMillis > existing.updatedAtMillis) {
                local[incoming.key] = incoming
            }
        }
        writeAll(local.values.sortedByDescending { it.updatedAtMillis }.take(MAX_ENTRIES))
    }

    // -- helpers -------------------------------------------------------------

    private suspend fun readAll(): List<PlaybackProgress> =
        decode(context.playbackProgressDataStore.data.first()[key])

    private suspend fun writeAll(items: List<PlaybackProgress>) {
        context.playbackProgressDataStore.edit { prefs ->
            prefs[key] = json.encodeToString(items.map { it.toStored() })
        }
    }

    private fun decode(raw: String?): List<PlaybackProgress> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<StoredProgress>>(raw) }
            .getOrDefault(emptyList())
            .map { it.toDomain() }
    }

    private suspend fun push(progress: PlaybackProgress) {
        if (!config.isConfigured) return
        val userId = sessionManager.currentUserId() ?: return
        val parsed = splitMediaId(progress.mediaId) ?: return
        runCatching {
            sessionManager.validAccessToken() ?: return@runCatching
            restApi.upsertWatchProgress(
                body = progress.toRow(userId, parsed.first, parsed.second),
            )
        }
    }

    private suspend fun removeRemote(mediaId: String) {
        if (!config.isConfigured) return
        val userId = sessionManager.currentUserId() ?: return
        val parsed = splitMediaId(mediaId) ?: return
        runCatching {
            sessionManager.validAccessToken() ?: return@runCatching
            restApi.deleteWatchProgress(
                userIdFilter = "eq.$userId",
                tmdbIdFilter = "eq.${parsed.first}",
                mediaTypeFilter = "eq.${parsed.second}",
            )
        }
    }
}

/** `movie-603` → (603, "movie"); `series-1399` → (1399, "tv"). */
internal fun splitMediaId(mediaId: String): Pair<Int, String>? {
    val type = mediaId.substringBefore("-", "")
    val id = mediaId.substringAfter("-", "").toIntOrNull() ?: return null
    val remoteType = when (type.lowercase()) {
        "movie" -> MediaType.MOVIE.name
        "series", "tv" -> MediaType.SERIES.name
        else -> return null
    }.toRemoteName()
    return id to remoteType
}

internal fun PlaybackProgress.toRow(
    userId: String,
    tmdbId: Int,
    remoteType: String,
): WatchProgressRowDto = WatchProgressRowDto(
    userId = userId,
    tmdbId = tmdbId,
    mediaType = remoteType,
    seasonNumber = seasonNumber ?: 0,
    episodeNumber = episodeNumber ?: 0,
    positionSeconds = positionSeconds,
    durationSeconds = durationSeconds,
)

internal fun WatchProgressRowDto.toDomain(): PlaybackProgress? {
    val domainType = mediaType.toDomainName()
    val season = seasonNumber.takeIf { it > 0 }
    val episode = episodeNumber.takeIf { it > 0 }
    val mediaId = "${domainType.lowercase()}-$tmdbId"
    return PlaybackProgress(
        mediaId = mediaId,
        positionSeconds = positionSeconds,
        durationSeconds = durationSeconds,
        seasonNumber = season,
        episodeNumber = episode,
        updatedAtMillis = parseIsoTimestamp(updatedAt),
    )
}
