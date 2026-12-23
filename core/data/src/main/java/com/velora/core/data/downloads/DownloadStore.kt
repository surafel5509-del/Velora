package com.velora.core.data.downloads

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.velora.core.domain.model.DownloadItem
import com.velora.core.domain.model.DownloadStatus
import com.velora.core.domain.model.PlaybackQuality
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

private val Context.downloadsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "velora_downloads",
)

/** Persisted shape of a download. */
@Serializable
data class StoredDownload(
    val id: String,
    val mediaId: String,
    val title: String,
    val posterUrl: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val episodeTitle: String? = null,
    val qualityId: String = "auto",
    val status: String = "QUEUED",
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    val localPath: String? = null,
    val sourceUrl: String? = null,
    val errorMessage: String? = null,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
)

fun DownloadItem.toStored(): StoredDownload = StoredDownload(
    id = id,
    mediaId = mediaId,
    title = title,
    posterUrl = posterUrl,
    seasonNumber = seasonNumber,
    episodeNumber = episodeNumber,
    episodeTitle = episodeTitle,
    qualityId = quality.id,
    status = status.name,
    bytesDownloaded = bytesDownloaded,
    totalBytes = totalBytes,
    localPath = localPath,
    sourceUrl = sourceUrl,
    errorMessage = errorMessage,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis,
)

fun StoredDownload.toDomain(): DownloadItem = DownloadItem(
    id = id,
    mediaId = mediaId,
    title = title,
    posterUrl = posterUrl,
    seasonNumber = seasonNumber,
    episodeNumber = episodeNumber,
    episodeTitle = episodeTitle,
    quality = PlaybackQuality.fromId(qualityId),
    status = runCatching { DownloadStatus.valueOf(status) }.getOrDefault(DownloadStatus.QUEUED),
    bytesDownloaded = bytesDownloaded,
    totalBytes = totalBytes,
    localPath = localPath,
    sourceUrl = sourceUrl,
    errorMessage = errorMessage,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis,
)

/**
 * Persists the download queue in DataStore, so an interrupted queue is restored
 * after a restart and progress survives process death.
 */
@Singleton
class DownloadStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val json: Json,
) {

    private val key = stringPreferencesKey("downloads")

    /** The queue as a live flow. */
    val downloads: Flow<List<DownloadItem>> = context.downloadsDataStore.data.map { prefs ->
        decode(prefs[key]).map { it.toDomain() }
    }

    /** Current queue snapshot. */
    suspend fun current(): List<DownloadItem> =
        decode(context.downloadsDataStore.data.first()[key]).map { it.toDomain() }

    /** Replaces the whole queue. */
    suspend fun save(items: List<DownloadItem>) {
        val encoded = json.encodeToString(
            ListSerializer(StoredDownload.serializer()),
            items.map { it.toStored() },
        )
        context.downloadsDataStore.edit { it[key] = encoded }
    }

    /** Inserts or updates one download. */
    suspend fun upsert(item: DownloadItem) {
        val items = current().toMutableList()
        val index = items.indexOfFirst { it.id == item.id }
        if (index >= 0) items[index] = item else items.add(0, item)
        save(items)
    }

    /** Removes one download record. */
    suspend fun remove(downloadId: String) {
        save(current().filterNot { it.id == downloadId })
    }

    /** Removes every record. */
    suspend fun clear() {
        context.downloadsDataStore.edit { it.remove(key) }
    }

    private fun decode(raw: String?): List<StoredDownload> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(StoredDownload.serializer()), raw)
        }.getOrDefault(emptyList())
    }
}
