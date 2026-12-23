package com.velora.core.data.progress

import com.velora.core.domain.model.PlaybackProgress
import com.velora.core.network.supabase.rest.dto.WatchProgressRowDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Tests for the media-id helpers used by watch-progress sync. */
class PlaybackProgressSyncTest {

    @Test
    fun `movie ids split into tmdb id and remote type`() {
        val parsed = splitMediaId("movie-603")
        assertEquals(603, parsed!!.first)
        assertEquals("movie", parsed.second)
    }

    @Test
    fun `series ids use the tv remote type`() {
        val parsed = splitMediaId("series-1399")
        assertEquals(1399, parsed!!.first)
        assertEquals("tv", parsed.second)
    }

    @Test
    fun `malformed ids are rejected rather than guessed`() {
        assertNull(splitMediaId("movie-"))
        assertNull(splitMediaId("movie-abc"))
        assertNull(splitMediaId("603"))
        assertNull(splitMediaId("documentary-9"))
    }

    @Test
    fun `progress becomes a server row and back`() {
        val progress = PlaybackProgress(
            mediaId = "series-1399",
            positionSeconds = 300L,
            durationSeconds = 2400L,
            seasonNumber = 2,
            episodeNumber = 5,
            updatedAtMillis = 1_700_000_000_000L,
        )
        val row = progress.toRow(userId = "u1", tmdbId = 1399, remoteType = "tv")
        assertEquals("u1", row.userId)
        assertEquals(2, row.seasonNumber)
        assertEquals(5, row.episodeNumber)
        assertEquals(300L, row.positionSeconds)

        val back = row.copy(updatedAt = null).toDomain()!!
        assertEquals("series-1399", back.mediaId)
        assertEquals(2, back.seasonNumber)
        assertEquals(5, back.episodeNumber)
        assertEquals(300L, back.positionSeconds)
    }

    @Test
    fun `a movie row has no season or episode`() {
        val row = WatchProgressRowDto(
            tmdbId = 603,
            mediaType = "movie",
            positionSeconds = 60L,
            durationSeconds = 6000L,
        )
        val progress = row.toDomain()!!
        assertEquals("movie-603", progress.mediaId)
        assertNull(progress.seasonNumber)
        assertNull(progress.episodeNumber)
    }
}
