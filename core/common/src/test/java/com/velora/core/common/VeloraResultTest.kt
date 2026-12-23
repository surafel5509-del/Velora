package com.velora.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Unit tests for [VeloraResult] helpers used by every repository. */
class VeloraResultTest {

    @Test
    fun `map transforms the success payload`() {
        val result: VeloraResult<Int> = VeloraResult.Success(21)
        assertEquals(VeloraResult.Success(42), result.map { it * 2 })
    }

    @Test
    fun `map passes errors through untouched`() {
        val error = VeloraResult.Error("boom")
        val result: VeloraResult<Int> = error
        assertEquals(error, result.map { it * 2 })
    }

    @Test
    fun `map passes loading through untouched`() {
        val result: VeloraResult<Int> = VeloraResult.Loading
        assertEquals(VeloraResult.Loading, result.map { it * 2 })
    }

    @Test
    fun `onSuccess runs only for success`() {
        var seen: Int? = null
        VeloraResult.Success(7).onSuccess { seen = it }
        assertEquals(7, seen)

        var ranOnError = false
        VeloraResult.Error("nope").onSuccess { ranOnError = true }
        assertTrue(!ranOnError)
    }

    @Test
    fun `onError runs only for errors`() {
        var message: String? = null
        VeloraResult.Error("nope").onError { message = it.message }
        assertEquals("nope", message)
    }

    @Test
    fun `getOrNull exposes the payload or null`() {
        assertEquals("ok", VeloraResult.Success("ok").getOrNull())
        assertNull(VeloraResult.Error("boom").getOrNull())
        assertNull(VeloraResult.Loading.getOrNull())
    }

    @Test
    fun `isLoading is true only for loading`() {
        assertTrue(VeloraResult.Loading.isLoading)
        assertTrue(!VeloraResult.Success(1).isLoading)
    }
}
