package com.velora.core.data.mylist

import com.velora.core.domain.model.MediaItem
import com.velora.core.domain.model.MediaType
import com.velora.core.network.supabase.rest.dto.MyListRowDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * My List sync helpers: the wire format Postgres expects, and the round trip
 * between a saved [MediaItem] and its stored snapshot.
 */
class MyListMappingTest {

    private val movie = MediaItem(
        id = "movie-27205",
        tmdbId = 27205,
        mediaType = MediaType.MOVIE,
        title = "Inception",
        overview = "A thief who steals corporate secrets through dream-sharing technology.",
        posterPath = "https://image.tmdb.org/t/p/w500/poster.jpg",
        backdropPath = "https://image.tmdb.org/t/p/w780/backdrop.jpg",
        rating = 8.4,
        voteCount = 34000,
        releaseDate = "2010-07-16",
        durationMinutes = 148,
        genres = emptyList(),
        language = "en",
    )

    @Test
    fun `postgres media type uses tmdb spelling`() {
        assertEquals("movie", MediaType.MOVIE.name.toRemoteName())
        assertEquals("tv", MediaType.SERIES.name.toRemoteName())
    }

    @Test
    fun `wire format maps back to the domain enum name`() {
        assertEquals(MediaType.MOVIE.name, "movie".toDomainName())
        assertEquals(MediaType.SERIES.name, "tv".toDomainName())
        assertEquals(MediaType.SERIES.name, "series".toDomainName())
        assertEquals(MediaType.UNKNOWN.name, "banana".toDomainName())
    }

    @Test
    fun `stored snapshot round trips a media item`() {
        val restored = movie.toStored().toMediaItem()
        assertEquals(movie.id, restored.id)
        assertEquals(movie.tmdbId, restored.tmdbId)
        assertEquals(movie.title, restored.title)
        assertEquals(movie.mediaType, restored.mediaType)
        assertEquals(movie.rating, restored.rating, 0.0001)
        assertTrue(restored.isInMyList)
    }

    @Test
    fun `a row downloaded from postgres rebuilds the media id`() {
        val row = MyListRowDto(
            tmdbId = 1399,
            mediaType = "tv",
            title = "Example Series",
            rating = 8.1,
            numberOfSeasons = 8,
        )
        val stored = row.toStoredMediaItem()
        assertEquals("series-1399", stored.id)
        assertEquals(MediaType.SERIES.name, stored.mediaType)
        assertEquals(8, stored.numberOfSeasons)
        assertTrue(stored.toMediaItem().isInMyList)
    }
}
