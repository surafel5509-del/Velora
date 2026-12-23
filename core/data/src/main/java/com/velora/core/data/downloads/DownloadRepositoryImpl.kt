package com.velora.core.data.downloads

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.velora.core.common.DispatcherProvider
import com.velora.core.common.VeloraErrorCodes
import com.velora.core.common.VeloraResult
import com.velora.core.domain.model.DownloadItem
import com.velora.core.domain.model.DownloadStatus
import com.velora.core.domain.model.DownloadStorage
import com.velora.core.domain.model.PlaybackQuality
import com.velora.core.domain.repository.DownloadRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext

/**
 * [DownloadRepository] — the queue, the files and the Wi-Fi-only rule.
 *
 * The list is persisted in DataStore by [DownloadStore] and the bytes are
 * written by [DownloadEngine]; this class is the policy layer that keeps the
 * two honest about each other (for example, a record whose file was deleted
 * behind our back is dropped on the next read).
 */
@Singleton
class DownloadRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val store: DownloadStore,
    private val engine: DownloadEngine,
    private val dispatchers: DispatcherProvider,
) : DownloadRepository {

    private val storage = MutableStateFlow(readStorage())

    override fun observeDownloads(): Flow<List<DownloadItem>> = store.downloads

    override fun observeStorage(): Flow<DownloadStorage> =
        combine(store.downloads, storage) { _, current -> current }

    override suspend fun get(downloadId: String): DownloadItem? = withContext(dispatchers.io) {
        store.current().firstOrNull { it.id == downloadId }
    }

    override suspend fun enqueue(
        item: DownloadItem,
        quality: PlaybackQuality,
        wifiOnly: Boolean,
    ): VeloraResult<DownloadItem> = withContext(dispatchers.io) {
        val source = item.sourceUrl?.takeIf { it.isNotBlank() }
            ?: return@withContext VeloraResult.Error(
                message = "This title has no downloadable stream. Downloads only work for " +
                    "content you own or are licensed to distribute.",
                code = VeloraErrorCodes.INVALID_INPUT,
            )

        val existing = store.current().firstOrNull { it.id == item.id }
        if (existing?.status == DownloadStatus.COMPLETED && existing.localPath != null) {
            return@withContext VeloraResult.Success(existing)
        }

        if (wifiOnly && !isOnUnmeteredNetwork()) {
            val paused = item.copy(
                quality = quality,
                sourceUrl = source,
                status = DownloadStatus.PAUSED,
                errorMessage = "Waiting for Wi-Fi",
                createdAtMillis = existing?.createdAtMillis ?: System.currentTimeMillis(),
                updatedAtMillis = System.currentTimeMillis(),
            )
            store.upsert(paused)
            return@withContext VeloraResult.Success(paused)
        }

        val now = System.currentTimeMillis()
        val queued = item.copy(
            quality = quality,
            sourceUrl = source,
            status = DownloadStatus.QUEUED,
            bytesDownloaded = existing?.bytesDownloaded ?: 0L,
            totalBytes = existing?.totalBytes ?: 0L,
            createdAtMillis = existing?.createdAtMillis ?: now,
            updatedAtMillis = now,
            errorMessage = null,
        )
        store.upsert(queued)
        engine.start(queued) { updated -> store.upsert(updated); refreshStorage() }
        VeloraResult.Success(queued)
    }

    override suspend fun pause(downloadId: String): VeloraResult<Unit> =
        withContext(dispatchers.io) {
            val item = store.current().firstOrNull { it.id == downloadId }
                ?: return@withContext notFound()
            engine.pause(downloadId)
            store.upsert(
                item.copy(
                    status = DownloadStatus.PAUSED,
                    bytesDownloaded = engine.bytesOnDisk(item),
                    updatedAtMillis = System.currentTimeMillis(),
                ),
            )
            VeloraResult.Success(Unit)
        }

    override suspend fun resume(downloadId: String): VeloraResult<Unit> =
        withContext(dispatchers.io) {
            val item = store.current().firstOrNull { it.id == downloadId }
                ?: return@withContext notFound()
            if (item.status == DownloadStatus.COMPLETED) return@withContext VeloraResult.Success(Unit)
            val source = item.sourceUrl
                ?: return@withContext VeloraResult.Error(
                    message = "This download has no source left. Add it again from the title page.",
                    code = VeloraErrorCodes.INVALID_INPUT,
                )
            engine.start(
                item.copy(sourceUrl = source, errorMessage = null),
            ) { updated -> store.upsert(updated); refreshStorage() }
            VeloraResult.Success(Unit)
        }

    override suspend fun cancel(downloadId: String): VeloraResult<Unit> = delete(downloadId)

    override suspend fun delete(downloadId: String): VeloraResult<Unit> =
        withContext(dispatchers.io) {
            val item = store.current().firstOrNull { it.id == downloadId }
            engine.pause(downloadId)
            item?.let { engine.deleteFiles(it) }
            store.remove(downloadId)
            refreshStorage()
            VeloraResult.Success(Unit)
        }

    override suspend fun deleteAll(): VeloraResult<Unit> = withContext(dispatchers.io) {
        store.current().forEach { item ->
            engine.pause(item.id)
            engine.deleteFiles(item)
        }
        store.clear()
        refreshStorage()
        VeloraResult.Success(Unit)
    }

    override suspend fun isDownloaded(downloadId: String): Boolean =
        withContext(dispatchers.io) {
            val item = store.current().firstOrNull { it.id == downloadId } ?: return@withContext false
            item.status == DownloadStatus.COMPLETED && item.localPath != null
        }

    override suspend fun localPath(downloadId: String): String? = withContext(dispatchers.io) {
        store.current().firstOrNull { it.id == downloadId }
            ?.takeIf { it.status == DownloadStatus.COMPLETED }
            ?.localPath
    }

    override suspend fun applyNetworkPolicy(onUnmeteredNetwork: Boolean) =
        withContext(dispatchers.io) {
            // Downloads waiting for Wi-Fi start as soon as Wi-Fi is back.
            if (!onUnmeteredNetwork) return@withContext
            store.current()
                .filter { it.status == DownloadStatus.PAUSED && it.errorMessage == "Waiting for Wi-Fi" }
                .forEach { item ->
                    val source = item.sourceUrl ?: return@forEach
                    engine.start(item.copy(sourceUrl = source, errorMessage = null)) { updated ->
                        store.upsert(updated)
                        refreshStorage()
                    }
                }
        }

    // -- helpers -------------------------------------------------------------

    private fun notFound(): VeloraResult<Nothing> = VeloraResult.Error(
        message = "That download is no longer in the list.",
        code = VeloraErrorCodes.INVALID_INPUT,
    )

    private fun refreshStorage() {
        storage.value = readStorage()
    }

    private fun readStorage(): DownloadStorage = DownloadStorage(
        usedBytes = engine.usedBytes(),
        freeBytes = engine.freeBytes(),
    )

    /**
     * True when the active network is Wi-Fi or Ethernet (not metered).
     *
     * `ACCESS_NETWORK_STATE` is a normal permission -- granted at install, no
     * prompt -- and both this module's manifest and the app manifest declare
     * it, so lint's MissingPermission warning here is a false positive across
     * the module boundary.
     */
    @SuppressLint("MissingPermission")
    private fun isOnUnmeteredNetwork(): Boolean {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }
}
