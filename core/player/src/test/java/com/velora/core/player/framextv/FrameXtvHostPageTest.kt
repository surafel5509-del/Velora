package com.velora.core.player.framextv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The host page is a security boundary as much as a UI detail, so the
 * protections it carries are asserted here.
 */
class FrameXtvHostPageTest {

    private val embedUrl = "https://framextv.app/embed/457332?autoplay=1&color=%237C4DFF"

    @Test
    fun `embeds the player in an iframe rather than as the top level document`() {
        val html = FrameXtvHostPage.html(embedUrl)
        assertTrue(html.contains("<iframe"))
        assertTrue(html.contains("src=\"${FrameXtvHostPage.escapeAttribute(embedUrl)}\""))
    }

    @Test
    fun `sandboxes the iframe without top navigation or popups`() {
        val html = FrameXtvHostPage.html(embedUrl)
        assertTrue(html.contains("sandbox="))
        assertTrue(html.contains("allow-scripts"))
        assertFalse(html.contains("allow-top-navigation"))
        assertFalse(html.contains("allow-popups"))
    }

    @Test
    fun `can disable the sandbox for debugging`() {
        val html = FrameXtvHostPage.html(embedUrl, sandboxed = false)
        assertFalse(html.contains("sandbox=\""))
    }

    @Test
    fun `ships a content security policy pinned to the player origins`() {
        val html = FrameXtvHostPage.html(embedUrl)
        assertTrue(html.contains("Content-Security-Policy"))
        assertTrue(html.contains("default-src 'none'"))
        assertTrue(html.contains("frame-src https://framextv.app https://framextv.cc https://framextv.xyz"))
    }

    @Test
    fun `sends no referrer`() {
        assertTrue(FrameXtvHostPage.html(embedUrl).contains("referrerpolicy=\"no-referrer\""))
    }

    @Test
    fun `exposes the android bridge and blocks window open`() {
        val html = FrameXtvHostPage.html(embedUrl)
        assertTrue(html.contains("window.${FrameXtvHostPage.BRIDGE_NAME}"))
        assertTrue(html.contains("window.open = function ()"))
        assertTrue(html.contains("VeloraHost"))
    }

    @Test
    fun `installs a ready watchdog`() {
        val html = FrameXtvHostPage.html(embedUrl, readyTimeoutMillis = 15_000L)
        assertTrue(html.contains("15000"))
        assertTrue(html.contains("velora:timeout"))
    }

    @Test
    fun `escapes hostile embed urls`() {
        val html = FrameXtvHostPage.html("""https://framextv.app/embed/1?x="><script>alert(1)</script>""")
        assertFalse(html.contains("\"><script>alert(1)</script>"))
        assertTrue(html.contains("&quot;&gt;&lt;script&gt;"))
    }

    @Test
    fun `attribute escaping covers every dangerous character`() {
        assertEquals(
            "&amp;&lt;&gt;&quot;&#39;",
            FrameXtvHostPage.escapeAttribute("&<>\"'"),
        )
    }
}
