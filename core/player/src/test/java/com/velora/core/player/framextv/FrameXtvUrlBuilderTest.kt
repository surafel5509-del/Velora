package com.velora.core.player.framextv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Unit tests for the frameXTV embed URL builder. */
class FrameXtvUrlBuilderTest {

    @Test
    fun `builds a movie embed url`() {
        val url = FrameXtvUrlBuilder.build(FrameXtvEmbedRequest(tmdbId = 457332))
        assertTrue(url.startsWith("https://framextv.app/embed/457332?"))
    }

    @Test
    fun `builds an episode embed url`() {
        val url = FrameXtvUrlBuilder.build(
            FrameXtvEmbedRequest(tmdbId = 900001, season = 2, episode = 5)
        )
        assertTrue(url.startsWith("https://framextv.app/embed/900001/2/5?"))
    }

    @Test
    fun `emits the documented playback flags`() {
        val url = FrameXtvUrlBuilder.build(
            FrameXtvEmbedRequest(tmdbId = 1, autoplay = true, muted = false, controls = true)
        )
        assertTrue(url.contains("autoplay=1"))
        assertTrue(url.contains("muted=0"))
        assertTrue(url.contains("controls=1"))
    }

    @Test
    fun `emits both provider spellings`() {
        val url = FrameXtvUrlBuilder.build(
            FrameXtvEmbedRequest(tmdbId = 1, provider = FrameXtvProvider.NEBULA)
        )
        assertTrue(url.contains("server=nebula"))
        assertTrue(url.contains("provider=nebula"))
    }

    @Test
    fun `emits resume position under both spellings`() {
        val url = FrameXtvUrlBuilder.build(
            FrameXtvEmbedRequest(tmdbId = 1, startSeconds = 754)
        )
        assertTrue(url.contains("t=754"))
        assertTrue(url.contains("start=754"))
        assertTrue(url.contains("resume=754"))
    }

    @Test
    fun `omits resume parameters when starting from the beginning`() {
        val url = FrameXtvUrlBuilder.build(
            FrameXtvEmbedRequest(tmdbId = 1, startSeconds = 0)
        )
        assertFalse(url.contains("t=0"))
        assertFalse(url.contains("start=0"))
    }

    @Test
    fun `emits speed and progress`() {
        val url = FrameXtvUrlBuilder.build(
            FrameXtvEmbedRequest(tmdbId = 1, speed = 1.5, resumeFraction = 0.25)
        )
        assertTrue(url.contains("speed=1.5"))
        assertTrue(url.contains("progress=0.25"))
    }

    @Test
    fun `emits skip intro flags`() {
        val url = FrameXtvUrlBuilder.build(
            FrameXtvEmbedRequest(tmdbId = 1, skipIntro = true, autoSkipIntro = true)
        )
        assertTrue(url.contains("skipIntro=1"))
        assertTrue(url.contains("autoskip=1"))
    }

    @Test
    fun `percent encodes the brand colour`() {
        val url = FrameXtvUrlBuilder.build(FrameXtvEmbedRequest(tmdbId = 1))
        assertTrue(url.contains("color=%237C4DFF"))
    }

    @Test
    fun `percent encodes titles and image urls`() {
        val url = FrameXtvUrlBuilder.build(
            FrameXtvEmbedRequest(
                tmdbId = 1,
                title = "Tizita Nights",
                posterUrl = "file:///data/artwork/poster a.jpg",
            )
        )
        assertTrue(url.contains("title=Tizita%20Nights"))
        assertTrue(url.contains("poster=file%3A%2F%2F%2Fdata%2Fartwork%2Fposter%20a.jpg"))
    }

    @Test
    fun `can target a mirror origin`() {
        val url = FrameXtvUrlBuilder.build(
            FrameXtvEmbedRequest(tmdbId = 1, origin = "https://framextv.cc")
        )
        assertTrue(url.startsWith("https://framextv.cc/embed/1?"))
    }

    @Test
    fun `mirror rotation wraps around`() {
        assertEquals("https://framextv.cc", FrameXtvMirrors.next("https://framextv.app"))
        assertEquals("https://framextv.xyz", FrameXtvMirrors.next("https://framextv.cc"))
        assertEquals("https://framextv.app", FrameXtvMirrors.next("https://framextv.xyz"))
        assertEquals("https://framextv.app", FrameXtvMirrors.next("https://unknown.example"))
    }

    @Test
    fun `embed path has no query string`() {
        val path = FrameXtvUrlBuilder.embedPath(
            FrameXtvEmbedRequest(tmdbId = 900001, season = 1, episode = 1)
        )
        assertEquals("https://framextv.app/embed/900001/1/1", path)
    }
}
