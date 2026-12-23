package com.velora.core.data.notifications

import com.velora.core.domain.model.NotificationTarget
import com.velora.core.network.supabase.rest.dto.NotificationRowDto
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Mapping and timestamp tests for notifications. */
class NotificationMappingTest {

    @Test
    fun `a row without an id is dropped`() {
        assertNull(NotificationRowDto(id = null, title = "Hello").toStored(emptySet()))
    }

    @Test
    fun `server read state is kept`() {
        val row = NotificationRowDto(id = "n1", title = "New release", isRead = true)
        assertTrue(row.toStored(emptySet())!!.isRead)
    }

    @Test
    fun `a locally read broadcast stays read after a refresh`() {
        // Broadcasts (null user_id) can only be marked read on the device, so a
        // refresh must not resurrect them as unread.
        val row = NotificationRowDto(id = "n2", title = "Scheduled maintenance", isRead = false)
        assertTrue(row.toStored(setOf("n2"))!!.isRead)
    }

    @Test
    fun `target comes from the data payload`() {
        val movie = NotificationRowDto(
            id = "n3",
            title = "Now streaming",
            data = mapOf("target" to "movie", "media_id" to "movie-603"),
        ).toStored(emptySet())!!.toDomain()
        assertEquals(NotificationTarget.MOVIE, movie.target)
        assertEquals("movie-603", movie.mediaId)

        val unknown = NotificationRowDto(id = "n4", title = "Hi", data = null)
            .toStored(emptySet())!!.toDomain()
        assertEquals(NotificationTarget.NOTHING, unknown.target)
        assertNull(unknown.mediaId)
    }

    @Test
    fun `domain mapping keeps every field`() {
        val stored = StoredNotification(
            id = "n5",
            title = "Title",
            body = "Body",
            imageUrl = "https://example.org/n.png",
            isRead = false,
            createdAtMillis = 1_700_000_000_000L,
            target = NotificationTarget.DOWNLOADS.name,
        )
        val domain = stored.toDomain()
        assertEquals("n5", domain.id)
        assertEquals("Title", domain.title)
        assertEquals("Body", domain.body)
        assertFalse(domain.isRead)
        assertEquals(NotificationTarget.DOWNLOADS, domain.target)
        assertEquals(1_700_000_000_000L, domain.createdAtMillis)
    }

    @Test
    fun `iso timestamps from postgrest are parsed in utc`() {
        val parsed = parseIsoTimestamp("2026-01-05T10:22:31+00:00")
        val expected = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(2026, Calendar.JANUARY, 5, 10, 22, 31)
        }.timeInMillis
        assertEquals(expected, parsed)
    }

    @Test
    fun `iso timestamps with fractional seconds are parsed`() {
        assertEquals(
            parseIsoTimestamp("2026-03-01T00:00:00Z"),
            parseIsoTimestamp("2026-03-01T00:00:00.123456+00:00"),
        )
    }

    @Test
    fun `junk timestamps are zero rather than a crash`() {
        assertEquals(0L, parseIsoTimestamp(null))
        assertEquals(0L, parseIsoTimestamp(""))
        assertEquals(0L, parseIsoTimestamp("not a date"))
    }
}
