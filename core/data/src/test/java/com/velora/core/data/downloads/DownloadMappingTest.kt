package com.velora.core.data.downloads

import com.velora.core.domain.model.DownloadItem
import com.velora.core.domain.model.DownloadStatus
import com.velora.core.domain.model.PlaybackQuality
import com.velora.core.domain.model.downloadId
import com.velora.core.domain.model.formatBytes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Round-trip and derived-value tests for the download models. */
class DownloadMappingTest {

    @Test
    fun `stored download survives a round trip`() {
        val item = DownloadItem(
            id = "movie-603",
            mediaId = "movie-603",
            title = "Arrival",
            posterUrl = "https://example.org/poster.jpg",
            quality = PlaybackQuality.P720,
            status = DownloadStatus.DOWNLOADING,
            bytesDownloaded = 25L,
            totalBytes = 100L,
            sourceUrl = "https://example.org/stream.mp4",
            createdAtMillis = 10L,
            updatedAtMillis = 20L,
        )
        assertEquals(item, item.toStored().toDomain())
    }

    @Test
    fun `unknown status falls back to queued`() {
        val stored = StoredDownload(
            id = "movie-1",
            mediaId = "movie-1",
            title = "Title",
            status = "SOMETHING_NEW",
        )
        assertEquals(DownloadStatus.QUEUED, stored.toDomain().status)
    }

    @Test
    fun `download progress is null until the size is known`() {
        val unknown = DownloadItem(id = "a", mediaId = "a", title = "A", posterUrl = null)
        assertNull(unknown.progress)

        val half = unknown.copy(bytesDownloaded = 50, totalBytes = 100)
        assertEquals(0.5f, half.progress!!, 0.0001f)
    }

    @Test
    fun `progress never exceeds one`() {
        val odd = DownloadItem(
            id = "a",
            mediaId = "a",
            title = "A",
            posterUrl = null,
            bytesDownloaded = 200,
            totalBytes = 100,
        )
        assertEquals(1f, odd.progress!!, 0.0001f)
    }

    @Test
    fun `episode labels include season episode and title`() {
        val episode = DownloadItem(
            id = "series-1|S2E5",
            mediaId = "series-1",
            title = "Show",
            posterUrl = null,
            seasonNumber = 2,
            episodeNumber = 5,
            episodeTitle = "The Signal",
        )
        assertEquals("S2 · E5 · The Signal", episode.episodeLabel)

        val movie = DownloadItem(id = "movie-1", mediaId = "movie-1", title = "M", posterUrl = null)
        assertNull(movie.episodeLabel)
    }

    @Test
    fun `download ids are stable per title and per episode`() {
        assertEquals("movie-603", downloadId("movie-603"))
        assertEquals("series-1|S2E5", downloadId("series-1", 2, 5))
    }

    @Test
    fun `byte labels use readable units`() {
        assertEquals("0 B", formatBytes(0))
        assertEquals("512 B", formatBytes(512))
        assertEquals("1.0 KB", formatBytes(1024))
        assertEquals("1.0 MB", formatBytes(1024L * 1024L))
        assertEquals("1.5 GB", formatBytes(1536L * 1024L * 1024L))
    }
}
