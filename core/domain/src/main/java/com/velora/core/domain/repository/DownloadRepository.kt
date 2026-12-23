package com.velora.core.domain.repository

import com.velora.core.common.VeloraResult
import com.velora.core.domain.model.DownloadItem
import com.velora.core.domain.model.DownloadStorage
import com.velora.core.domain.model.PlaybackQuality
import kotlinx.coroutines.flow.Flow

/**
 * Offline downloads.
 *
 * Velora downloads only from URLs you supply — signed, expiring links produced
 * by the `stream-url` Edge Function for content you own or are licensed to
 * distribute. There is no built-in catalogue of files to fetch.
 */
interface DownloadRepository {

    /** Every download, newest first, updating live while bytes arrive. */
    fun observeDownloads(): Flow<List<DownloadItem>>

    /** Storage used by Velora downloads and what is free on the device. */
    fun observeStorage(): Flow<DownloadStorage>

    /** One download by its id, or null. */
    suspend fun get(downloadId: String): DownloadItem?

    /**
     * Queues a download. Fails with a readable message when there is no source
     * URL, when the Wi-Fi-only rule blocks it, or when storage is full.
     */
    suspend fun enqueue(
        item: DownloadItem,
        quality: PlaybackQuality,
        wifiOnly: Boolean,
    ): VeloraResult<DownloadItem>

    /** Pauses an in-flight download. */
    suspend fun pause(downloadId: String): VeloraResult<Unit>

    /** Resumes a paused or failed download, continuing from the bytes already there. */
    suspend fun resume(downloadId: String): VeloraResult<Unit>

    /** Cancels a queued or running download and deletes its partial file. */
    suspend fun cancel(downloadId: String): VeloraResult<Unit>

    /** Deletes a finished download and frees the space. */
    suspend fun delete(downloadId: String): VeloraResult<Unit>

    /** Deletes every download. */
    suspend fun deleteAll(): VeloraResult<Unit>

    /** True when this movie or episode is fully downloaded. */
    suspend fun isDownloaded(downloadId: String): Boolean

    /** Absolute path of a finished download, for the player to open. */
    suspend fun localPath(downloadId: String): String?

    /** Re-checks the queue against the Wi-Fi-only rule (call on network change). */
    suspend fun applyNetworkPolicy(onUnmeteredNetwork: Boolean)
}
