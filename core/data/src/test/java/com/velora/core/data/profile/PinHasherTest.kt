package com.velora.core.data.profile

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Parental PIN hashing. The PIN is a child lock on a shared device, so it
 * must never be recoverable from what we store — these tests pin that down.
 */
class PinHasherTest {

    @Test
    fun `verifies the pin it hashed`() {
        val stored = PinHasher.hash("1234")
        assertTrue(PinHasher.verify("1234", stored))
    }

    @Test
    fun `rejects a wrong pin`() {
        val stored = PinHasher.hash("1234")
        assertFalse(PinHasher.verify("4321", stored))
        assertFalse(PinHasher.verify("", stored))
        assertFalse(PinHasher.verify("12345", stored))
    }

    @Test
    fun `never stores the pin itself`() {
        val stored = PinHasher.hash("2580")
        assertFalse(stored.contains("2580"))
    }

    @Test
    fun `uses a fresh salt every time`() {
        val first = PinHasher.hash("1234")
        val second = PinHasher.hash("1234")
        assertNotEquals(first, second)
        assertTrue(PinHasher.verify("1234", first))
        assertTrue(PinHasher.verify("1234", second))
    }

    @Test
    fun `handles missing or corrupt stored values`() {
        assertFalse(PinHasher.verify("1234", null))
        assertFalse(PinHasher.verify("1234", ""))
        assertFalse(PinHasher.verify("1234", "not-a-hash"))
        assertFalse(PinHasher.verify("1234", "saltonly:"))
    }
}
