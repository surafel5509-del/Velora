package com.velora.core.common

import org.junit.Assert.assertEquals
import org.junit.Test

/** Unit tests for the formatting helpers used across the UI. */
class ExtensionsTest {

    @Test
    fun `minutes under an hour render as minutes only`() {
        assertEquals("45m", 45.formatMinutes())
    }

    @Test
    fun `minutes over an hour render as hours and minutes`() {
        assertEquals("2h 14m", 134.formatMinutes())
    }

    @Test
    fun `exact hours keep the minutes`() {
        assertEquals("1h 0m", 60.formatMinutes())
    }

    @Test
    fun `seconds format as hours and minutes`() {
        assertEquals("1h 23m", (83 * 60).formatDuration())
        assertEquals("45m", (45 * 60).formatDuration())
    }

    @Test
    fun `ratings render with one decimal using a stable locale`() {
        assertEquals("8.4", 8.44.formatRating())
        assertEquals("9.0", 9.0.formatRating())
        assertEquals("0.0", 0.0.formatRating())
    }

    @Test
    fun `progress converts to a clamped percentage`() {
        val missing: Float? = null
        assertEquals(0, missing.progressPercent())
        assertEquals(0, (-0.5f).progressPercent())
        assertEquals(62, 0.62f.progressPercent())
        assertEquals(100, 1.5f.progressPercent())
    }

    @Test
    fun `null strings become empty`() {
        val missing: String? = null
        assertEquals("", missing.orEmptyString())
        assertEquals("velora", "velora".orEmptyString())
    }
}
