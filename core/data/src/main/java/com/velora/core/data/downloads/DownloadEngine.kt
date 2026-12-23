package com.velora.core.data.downloads

import android.content.Context
import com.velora.core.domain.model.DownloadItem
import com.velora.core.domain.model.DownloadStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * The download engine.
 *
 * Streams bytes with OkHttp into the app's own external files directory
 * (`Android/data/<pkg>/files/Movies/Velora/`), which is private to the app and
 * removed on uninstall. Because it is the app's external files dir, no storage
 * permission is needed on any supported Android version.
 *
 * Behaviour that matters in practice:
 *  * **Resume** — a paused or failed download restarts with an HTTP `Range`
 *    header and appends, so a 1 GB file is never thrown away.
 *  * **Cancellation** — pause and cancel are cooperative; the write loop checks
 *    for cancellation every 64 KB.
 *  * **Atomic finish** — bytes go to `<name>.part` and are renamed only when
 *    the transfer completes, so a half-file is never mistaken for a real one.
 *  * **One job per download id** — starting the same id twice is a no-op.
 *
 * The engine runs in the app process. Phase 7 moves it onto WorkManager for
 * downloads that must survive the app being swiped away; the storage layout
 * and this API stay the same.
 */
@Singleton
class DownloadEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient,
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = mutableMapOf<String, Job>()

    /** Directory that holds every Velora download. */
    fun downloadsDir(): File {
        val base = context.getExternalFilesDir(android.os.Environment.DIRECTORY_MOVIES)
            ?: File(context.filesDir, "movies")
        return File(base, "Velora").apply { if (!exists()) mkdirs() }
    }

    /** Final file for a download. */
    fun targetFile(item: DownloadItem): File =
        File(downloadsDir(), "${safeName(item.id)}.mp4")

    /** Partial file written while the transfer is running. */
    private fun partFile(item: DownloadItem): File =
        File(downloadsDir(), "${safeName(item.id)}.part")

    /** Bytes already on disk for a paused download. */
    fun bytesOnDisk(item: DownloadItem): Long = partFile(item).length()

    /** True while a transfer for [downloadId] is running. */
    fun isRunning(downloadId: String): Boolean = jobs[downloadId]?.isActive == true

    /**
     * Starts (or resumes) a transfer. [onUpdate] is called with the item every
     * ~256 KB and on every state change.
     */
    fun start(
        item: DownloadItem,
        onUpdate: suspend (DownloadItem) -> Unit,
    ) {
        if (jobs[item.id]?.isActive == true) return
        val url = item.sourceUrl ?: return
        jobs[item.id] = scope.launch {
            val part = partFile(item)
            var downloaded = if (part.exists()) part.length() else 0L
            var total = item.totalBytes
            try {
                onUpdate(
                    item.copy(
                        status = DownloadStatus.DOWNLOADING,
                        bytesDownloaded = downloaded,
                        updatedAtMillis = System.currentTimeMillis(),
                        errorMessage = null,
                    ),
                )

                val requestBuilder = Request.Builder().url(url).get()
                if (downloaded > 0L) requestBuilder.header("Range", "bytes=$downloaded-")

                okHttpClient.newCall(requestBuilder.build()).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException("Server returned ${response.code}")
                    }
                    val body = response.body ?: throw IOException("Empty response")
                    // A server that ignores Range restarts from zero.
                    if (downloaded > 0L && response.code != 206) {
                        part.delete()
                        downloaded = 0L
                    }
                    val remaining = body.contentLength()
                    if (remaining > 0) total = downloaded + remaining

                    body.byteStream().use { input ->
                        // Append when resuming, truncate when starting over.
                        val stream = if (downloaded > 0L) {
                            FileOutputStream(part, true)
                        } else {
                            FileOutputStream(part, false)
                        }
                        stream.use { output ->
                                val buffer = ByteArray(BUFFER_SIZE)
                                var sinceUpdate = 0L
                                while (true) {
                                    currentCoroutineContext().ensureActive()
                                    val read = input.read(buffer)
                                    if (read <= 0) break
                                    output.write(buffer, 0, read)
                                    downloaded += read
                                    sinceUpdate += read
                                    if (sinceUpdate >= UPDATE_INTERVAL_BYTES) {
                                        sinceUpdate = 0L
                                        onUpdate(
                                            item.copy(
                                                status = DownloadStatus.DOWNLOADING,
                                                bytesDownloaded = downloaded,
                                                totalBytes = total,
                                                updatedAtMillis = System.currentTimeMillis(),
                                            ),
                                        )
                                    }
                                }
                                output.flush()
                        }
                    }
                }

                val target = targetFile(item)
                if (target.exists()) target.delete()
                if (!part.renameTo(target)) {
                    throw IOException("Could not finalise the download")
                }
                onUpdate(
                    item.copy(
                        status = DownloadStatus.COMPLETED,
                        bytesDownloaded = downloaded,
                        totalBytes = if (total > 0) total else downloaded,
                        localPath = target.absolutePath,
                        updatedAtMillis = System.currentTimeMillis(),
                        errorMessage = null,
                    ),
                )
            } catch (e: Exception) {
                val cancelled = !currentCoroutineContext().isActive
                onUpdate(
                    item.copy(
                        status = if (cancelled) DownloadStatus.PAUSED else DownloadStatus.FAILED,
                        bytesDownloaded = downloaded,
                        totalBytes = total,
                        updatedAtMillis = System.currentTimeMillis(),
                        errorMessage = if (cancelled) null else (e.message ?: "Download failed"),
                    ),
                )
            } finally {
                jobs.remove(item.id)
            }
        }
    }

    /** Pauses a running transfer; the partial file stays for resuming. */
    fun pause(downloadId: String) {
        jobs[downloadId]?.cancel()
        jobs.remove(downloadId)
    }

    /** Deletes both the partial and the finished file. */
    fun deleteFiles(item: DownloadItem) {
        partFile(item).delete()
        targetFile(item).delete()
        item.localPath?.let { path -> runCatching { File(path).delete() } }
    }

    /** Bytes used by Velora downloads. */
    fun usedBytes(): Long = downloadsDir().listFiles()?.sumOf { it.length() } ?: 0L

    /** Free bytes on the volume holding the downloads. */
    fun freeBytes(): Long = downloadsDir().usableSpace

    private fun safeName(id: String): String =
        id.replace(Regex("[^A-Za-z0-9._-]"), "_")

    private companion object {
        const val BUFFER_SIZE = 64 * 1024
        const val UPDATE_INTERVAL_BYTES = 256 * 1024
    }
}
