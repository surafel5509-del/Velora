package com.velora.core.data.history

import com.velora.core.domain.model.MediaType
import com.velora.core.domain.model.WatchHistoryEntry
import com.velora.core.network.supabase.rest.dto.WatchHistoryRowDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Mapping and key tests for watch history. */
class WatchHistoryMappingTest {

    @Test
    fun `history entries survive a round trip`() {
        val entry = WatchHistoryEntry(
            mediaId = "series-1399",
            tmdbId = 1399,
            mediaType = MediaType.SERIES,
            title = "Example Show",
            posterUrl = "https://example.org/p.jpg",
            seasonNumber = 2,
            episodeNumber = 5,
            durationWatchedSeconds = 600L,
            completed = false,
            watchedAtMillis = 1_700_000_000_000L,
        )
        assertEquals(entry, entry.toStored().toDomain())
    }

    @Test
    fun `the device key matches the domain playback key`() {
        val entry = WatchHistoryEntry(
            mediaId = "series-1399",
            tmdbId = 1399,
            mediaType = MediaType.SERIES,
            title = "Show",
            posterUrl = null,
            seasonNumber = 2,
            episodeNumber = 5,
        )
        assertEquals(entry.key, entry.toStored().keyOf())

        val movie = WatchHistoryEntry(
            mediaId = "movie-603",
            tmdbId = 603,
            mediaType = MediaType.MOVIE,
            title = "Film",
            posterUrl = null,
        )
        assertEquals(movie.key, movie.toStored().keyOf())
    }

    @Test
    fun `a server row maps onto a series episode`() {
        val row = WatchHistoryRowDto(
            userId = "u1",
            tmdbId = 1399,
            mediaType = "tv",
            title = "Show",
            posterPath = "/p.jpg",
            seasonNumber = 2,
            episodeNumber = 5,
            durationWatchedSeconds = 900L,
            completed = true,
        )
        val stored = row.toStored()
        assertEquals("series-1399", stored.mediaId)
        assertEquals(2, stored.seasonNumber)
        assertEquals(5, stored.episodeNumber)
        assertTrue(stored.completed)
        assertEquals(row.keyOf(), stored.keyOf())
    }

    @Test
    fun `a server movie row has no season or episode`() {
        val row = WatchHistoryRowDto(tmdbId = 603, mediaType = "movie", title = "Film")
        val stored = row.toStored()
        assertEquals("movie-603", stored.mediaId)
        assertNull(stored.seasonNumber)
        assertNull(stored.episodeNumber)
        assertFalse(stored.completed)
    }

    @Test
    fun `rows pushed to the server use the remote media type`() {
        val row = WatchHistoryEntry(
            mediaId = "movie-603",
            tmdbId = 603,
            mediaType = MediaType.MOVIE,
            title = "Film",
            posterUrl = null,
            durationWatchedSeconds = 120L,
        ).toRow(userId = "u1")
        assertEquals("movie", row.mediaType)
        assertEquals("u1", row.userId)
        assertEquals(0, row.seasonNumber)
        assertEquals(0, row.episodeNumber)
    }
}
