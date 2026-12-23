package com.velora.core.data.mylist

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.velora.core.data.auth.SessionManager
import com.velora.core.data.session.SessionStore
import com.velora.core.domain.model.MediaItem
import com.velora.core.domain.model.MediaType
import com.velora.core.domain.repository.MyListRepository
import com.velora.core.network.supabase.SupabaseConfig
import com.velora.core.network.supabase.rest.SupabaseRestApi
import com.velora.core.network.supabase.rest.dto.MyListRowDto
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

private val Context.myListDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "my_list",
)

/** Serializable snapshot of a [MediaItem] stored in DataStore. */
@Serializable
data class StoredMediaItem(
    val id: String,
    val tmdbId: Int,
    val mediaType: String,
    val title: String,
    val overview: String = "",
    val posterPath: String? = null,
    val backdropPath: String? = null,
    val rating: Double = 0.0,
    val voteCount: Int = 0,
    val releaseDate: String? = null,
    val durationMinutes: Int? = null,
    val language: String? = null,
    val numberOfSeasons: Int? = null,
)

/** Turns a domain item into the shape persisted on the device. */
fun MediaItem.toStored(): StoredMediaItem = StoredMediaItem(
    id = id,
    tmdbId = tmdbId,
    mediaType = mediaType.name,
    title = title,
    overview = overview,
    posterPath = posterPath,
    backdropPath = backdropPath,
    rating = rating,
    voteCount = voteCount,
    releaseDate = releaseDate,
    durationMinutes = durationMinutes,
    language = language,
    numberOfSeasons = numberOfSeasons,
)

/** Rebuilds a domain item from the device snapshot. */
fun StoredMediaItem.toMediaItem(): MediaItem = MediaItem(
    id = id,
    tmdbId = tmdbId,
    mediaType = runCatching { MediaType.valueOf(mediaType) }.getOrDefault(MediaType.UNKNOWN),
    title = title,
    overview = overview,
    posterPath = posterPath,
    backdropPath = backdropPath,
    rating = rating,
    voteCount = voteCount,
    releaseDate = releaseDate,
    durationMinutes = durationMinutes,
    genres = emptyList(),
    language = language,
    numberOfSeasons = numberOfSeasons,
    isInMyList = true,
)

/** Postgres stores `movie` / `tv`; the domain enum is MOVIE / SERIES. */
internal fun String.toRemoteName(): String = when (this) {
    MediaType.MOVIE.name -> "movie"
    MediaType.SERIES.name -> "tv"
    else -> "movie"
}

/** Inverse of [toRemoteName]. */
internal fun String.toDomainName(): String = when (lowercase()) {
    "movie" -> MediaType.MOVIE.name
    "tv", "series" -> MediaType.SERIES.name
    else -> MediaType.UNKNOWN.name
}

internal fun StoredMediaItem.toRow(userId: String): MyListRowDto = MyListRowDto(
    userId = userId,
    tmdbId = tmdbId,
    mediaType = mediaType.toRemoteName(),
    title = title,
    posterPath = posterPath,
    backdropPath = backdropPath,
    rating = rating,
    releaseDate = releaseDate,
    overview = overview,
    durationMinutes = durationMinutes,
    language = language,
    numberOfSeasons = numberOfSeasons,
)

internal fun MyListRowDto.toStoredMediaItem(): StoredMediaItem = StoredMediaItem(
    id = "${mediaType.toDomainName().lowercase()}-$tmdbId",
    tmdbId = tmdbId,
    mediaType = mediaType.toDomainName(),
    title = title,
    overview = overview ?: "",
    posterPath = posterPath,
    backdropPath = backdropPath,
    rating = rating ?: 0.0,
    releaseDate = releaseDate,
    durationMinutes = durationMinutes,
    language = language,
    numberOfSeasons = numberOfSeasons,
)

/**
 * My List: local-first, synced to the Supabase `my_list` table.
 *
 * The device copy in DataStore is what the UI reads, so the list is instant and
 * works with no connection. Every add or remove is pushed to Postgres when the
 * user is signed in, and [sync] merges the server list back in — matched by
 * `tmdbId + media type`, so nothing is lost when two devices were edited
 * offline. Row Level Security guarantees a user can only ever touch their own
 * rows.
 */
@Singleton
class MyListRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val restApi: SupabaseRestApi,
    private val config: SupabaseConfig,
    private val sessionManager: SessionManager,
    private val sessionStore: SessionStore,
    private val json: Json,
) : MyListRepository {

    private val key = stringPreferencesKey("my_list_items")

    override fun observeMyList(): Flow<List<MediaItem>> =
        context.myListDataStore.data.map { prefs ->
            val raw = prefs[key] ?: return@map emptyList()
            runCatching { json.decodeFromString(ListSerializer(StoredMediaItem.serializer()), raw) }
                .getOrDefault(emptyList())
                .map { it.toMediaItem() }
        }

    override suspend fun isInMyList(mediaId: String): Boolean =
        localItems().any { it.id == mediaId }

    override suspend fun add(item: MediaItem) {
        val current = localItems().toMutableList()
        if (current.none { it.id == item.id }) {
            current.add(0, item.toStored())
            save(current)
            pushAdd(item)
        }
    }

    override suspend fun remove(mediaId: String) {
        val existing = localItems()
        val removed = existing.firstOrNull { it.id == mediaId }
        save(existing.filterNot { it.id == mediaId })
        if (removed != null) pushRemove(removed)
    }

    override suspend fun toggle(item: MediaItem) {
        if (isInMyList(item.id)) remove(item.id) else add(item)
    }

    /**
     * Pulls the account's list from Supabase and merges it with the device
     * copy. Anything saved offline is pushed up at the same time.
     */
    suspend fun sync() {
        if (!config.isConfigured) return
        val userId = sessionManager.currentUserId() ?: return
        val token = sessionManager.validAccessToken() ?: return
        if (token.isBlank()) return

        val local = localItems()
        val remote = runCatching { restApi.myList(userIdFilter = "eq.$userId") }
            .getOrNull() ?: return

        val localKeys = local.map { it.tmdbId to it.mediaType }.toSet()
        val remoteKeys = remote.map { it.tmdbId to it.mediaType.toDomainName() }.toSet()

        // Local-only items were added offline: upload them.
        val toUpload = local.filterNot { (it.tmdbId to it.mediaType) in remoteKeys }
        if (toUpload.isNotEmpty()) {
            runCatching { restApi.upsertMyList(body = toUpload.map { it.toRow(userId) }) }
        }

        // Remote-only items were added on another device: bring them down.
        val toDownload = remote
            .filterNot { (it.tmdbId to it.mediaType.toDomainName()) in localKeys }
            .map { it.toStoredMediaItem() }

        if (toDownload.isNotEmpty()) {
            save((toDownload + local).distinctBy { it.tmdbId to it.mediaType })
        }
        sessionStore.markMyListSynced(System.currentTimeMillis())
    }

    /** Clears the device copy (sign-out / account deletion). */
    suspend fun clearLocal() {
        context.myListDataStore.edit { it.remove(key) }
    }

    // -- helpers -------------------------------------------------------------

    private suspend fun localItems(): List<StoredMediaItem> {
        val raw = context.myListDataStore.data.first()[key] ?: return emptyList()
        return runCatching { json.decodeFromString(ListSerializer(StoredMediaItem.serializer()), raw) }
            .getOrDefault(emptyList())
    }

    private suspend fun save(items: List<StoredMediaItem>) {
        val encoded = json.encodeToString(ListSerializer(StoredMediaItem.serializer()), items)
        context.myListDataStore.edit { prefs -> prefs[key] = encoded }
    }

    private suspend fun pushAdd(item: MediaItem) {
        if (!config.isConfigured) return
        val userId = sessionManager.currentUserId() ?: return
        runCatching {
            sessionManager.validAccessToken() ?: return@runCatching
            restApi.upsertMyListItem(body = item.toStored().toRow(userId))
        }
    }

    private suspend fun pushRemove(item: StoredMediaItem) {
        if (!config.isConfigured) return
        val userId = sessionManager.currentUserId() ?: return
        runCatching {
            sessionManager.validAccessToken() ?: return@runCatching
            restApi.deleteMyListItem(
                userIdFilter = "eq.$userId",
                tmdbIdFilter = "eq.${item.tmdbId}",
                mediaTypeFilter = "eq.${item.mediaType.toRemoteName()}",
            )
        }
    }
}
