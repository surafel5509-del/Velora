package com.velora.core.player.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The malicious-redirect blocker is the player's security boundary, so every
 * rule gets an explicit test.
 */
class MaliciousRedirectBlockerTest {

    private fun blocker(
        strictSubframes: Boolean = false,
        maxMainFrameNavigations: Int = 4,
        clock: () -> Long = { 0L },
    ) = MaliciousRedirectBlocker(
        strictSubframes = strictSubframes,
        maxMainFrameNavigations = maxMainFrameNavigations,
        clock = clock,
    )

    private fun assertBlocked(
        decision: NavigationDecision,
        reason: BlockReason,
    ): BlockedEvent {
        assertTrue("expected a block but was $decision", decision is NavigationDecision.Block)
        val event = (decision as NavigationDecision.Block).event
        assertEquals(reason, event.reason)
        return event
    }

    // -- schemes -------------------------------------------------------------

    @Test
    fun `allows https navigation to an allowed player host`() {
        val decision = blocker().decide("https://framextv.app/embed/457332", isMainFrame = true)
        assertEquals(NavigationDecision.Allow, decision)
    }

    @Test
    fun `allows https navigation to every mirror and subdomain`() {
        val subject = blocker()
        assertEquals(
            NavigationDecision.Allow,
            subject.decide("https://framextv.cc/embed/1", isMainFrame = true),
        )
        assertEquals(
            NavigationDecision.Allow,
            subject.decide("https://cdn.framextv.xyz/hls/master.m3u8", isMainFrame = false),
        )
    }

    @Test
    fun `blocks intent scheme that would open another app`() {
        val decision = blocker().decide("intent://scan/#Intent;scheme=zxing;end", true)
        assertBlocked(decision, BlockReason.DANGEROUS_SCHEME)
    }

    @Test
    fun `blocks market scheme that would open the play store`() {
        assertBlocked(blocker().decide("market://details?id=com.evil.app", true), BlockReason.DANGEROUS_SCHEME)
    }

    @Test
    fun `blocks tel mailto and sms schemes`() {
        val subject = blocker()
        assertBlocked(subject.decide("tel:+123456", true), BlockReason.DANGEROUS_SCHEME)
        assertBlocked(subject.decide("mailto:a@b.com", true), BlockReason.DANGEROUS_SCHEME)
        assertBlocked(subject.decide("sms:+1234", true), BlockReason.DANGEROUS_SCHEME)
    }

    @Test
    fun `blocks javascript and data urls`() {
        val subject = blocker()
        assertBlocked(subject.decide("javascript:alert(1)", true), BlockReason.DANGEROUS_SCHEME)
        assertBlocked(
            subject.decide("data:text/html;base64,PHNjcmlwdD4=", true),
            BlockReason.DANGEROUS_SCHEME,
        )
    }

    @Test
    fun `blocks file and content schemes`() {
        val subject = blocker()
        assertBlocked(subject.decide("file:///sdcard/evil.apk", true), BlockReason.DANGEROUS_SCHEME)
        assertBlocked(subject.decide("content://com.evil/1", true), BlockReason.DANGEROUS_SCHEME)
    }

    @Test
    fun `allows about blank used by the host page`() {
        val subject = blocker()
        assertEquals(NavigationDecision.Allow, subject.decide("about:blank", true))
        assertEquals(NavigationDecision.Allow, subject.decide("about:srcdoc", true))
        assertBlocked(subject.decide("about:config", true), BlockReason.DANGEROUS_SCHEME)
    }

    // -- hosts ---------------------------------------------------------------

    @Test
    fun `blocks top level navigation to an untrusted website`() {
        val decision = blocker().decide("https://free-iphone-winner.com/claim", true)
        val event = assertBlocked(decision, BlockReason.DOMAIN_NOT_ALLOWED)
        assertTrue(event.isMainFrame)
    }

    @Test
    fun `allows the locally generated host page`() {
        val decision = blocker().decide("https://appassets.androidplatform.net/", true)
        assertEquals(NavigationDecision.Allow, decision)
    }

    @Test
    fun `blocks bare ip address hosts`() {
        val decision = blocker().decide("http://203.0.113.9/landing", true)
        assertBlocked(decision, BlockReason.SUSPICIOUS_HOST)
    }

    @Test
    fun `blocks malformed urls`() {
        val subject = blocker()
        assertBlocked(subject.decide("", true), BlockReason.SUSPICIOUS_HOST)
        assertBlocked(subject.decide(null, true), BlockReason.SUSPICIOUS_HOST)
        assertBlocked(subject.decide("https://", true), BlockReason.SUSPICIOUS_HOST)
    }

    @Test
    fun `sub frames may load from other hosts so playback keeps working`() {
        val decision = blocker().decide("https://cdn.some-licensee.example/player.html", false)
        assertEquals(NavigationDecision.Allow, decision)
    }

    @Test
    fun `strict mode also restricts sub frames to allowed hosts`() {
        val decision = blocker(strictSubframes = true)
            .decide("https://cdn.some-licensee.example/player.html", false)
        assertBlocked(decision, BlockReason.DOMAIN_NOT_ALLOWED)
    }

    // -- ad / tracking domains ----------------------------------------------

    @Test
    fun `blocks known ad networks in any frame`() {
        val subject = blocker()
        assertBlocked(
            subject.decide("https://doubleclick.net/ad", isMainFrame = false),
            BlockReason.BLOCKED_DOMAIN,
        )
        assertBlocked(
            subject.decide("https://ad.g.doubleclick.net/ad.js", isMainFrame = false),
            BlockReason.BLOCKED_DOMAIN,
        )
        assertBlocked(
            subject.decide("https://popads.net/pop.php", isMainFrame = true),
            BlockReason.BLOCKED_DOMAIN,
        )
    }

    @Test
    fun `blocks ad sub resource requests so they can never redirect`() {
        val subject = blocker()
        assertTrue(subject.isBlockedRequest("https://googlesyndication.com/pagead/js/adsbygoogle.js"))
        assertTrue(subject.isBlockedRequest("https://framextv.app/assets/popunder.js"))
        assertTrue(subject.isBlockedRequest("https://framextv.app/go.php?to=evil"))
        assertFalse(subject.isBlockedRequest("https://framextv.app/hls/master.m3u8"))
        assertFalse(subject.isBlockedRequest("blob:https://framextv.app/abc-123"))
    }

    // -- redirect loops ------------------------------------------------------

    @Test
    fun `stops a top level redirect loop`() {
        var now = 0L
        val subject = blocker(maxMainFrameNavigations = 3, clock = { now })

        repeat(3) {
            assertEquals(
                NavigationDecision.Allow,
                subject.decide("https://framextv.app/embed/1", isMainFrame = true),
            )
            now += 100
        }
        // The fourth navigation inside the window is treated as a loop.
        assertBlocked(
            subject.decide("https://framextv.app/embed/1", isMainFrame = true),
            BlockReason.REDIRECT_LOOP,
        )
    }

    @Test
    fun `slow navigations are not treated as a loop`() {
        var now = 0L
        val subject = blocker(maxMainFrameNavigations = 2, clock = { now })

        repeat(5) {
            assertEquals(
                NavigationDecision.Allow,
                subject.decide("https://framextv.app/embed/1", isMainFrame = true),
            )
            now += 60_000
        }
    }

    // -- pop-ups, downloads, permissions, tls --------------------------------

    @Test
    fun `records pop-up attempts`() {
        val subject = blocker()
        val event = subject.onPopupRequested("https://framextv.app/promo")
        assertEquals(BlockReason.POPUP, event.reason)
        assertEquals(1, subject.blockedCount())
    }

    @Test
    fun `records download file chooser permission and ssl attempts`() {
        val subject = blocker()
        subject.onDownloadRequested("https://evil.example/app.apk")
        subject.onFileChooserRequested()
        subject.onPermissionRequested("android.webkit.resource.VIDEO_CAPTURE")
        subject.onSslError("https://framextv.app/")

        assertEquals(4, subject.blockedCount())
        val reasons = subject.blockedEvents().map { it.reason }
        assertEquals(
            listOf(
                BlockReason.DOWNLOAD,
                BlockReason.FILE_CHOOSER,
                BlockReason.PERMISSION,
                BlockReason.SSL_ERROR,
            ),
            reasons,
        )
    }

    @Test
    fun `blocked events are capped so a hostile page cannot exhaust memory`() {
        val subject = blocker()
        repeat(200) { subject.onPopupRequested("https://evil.example/$it") }
        assertTrue(subject.blockedEvents().size <= 50)
    }

    @Test
    fun `reset clears the counter and the history`() {
        val subject = blocker()
        subject.onPopupRequested("https://evil.example")
        assertEquals(1, subject.blockedCount())

        subject.reset()
        assertEquals(0, subject.blockedCount())
        assertTrue(subject.blockedEvents().isEmpty())
    }

    @Test
    fun `blocked count survives across many different block reasons`() {
        val subject = blocker()
        subject.decide("intent://evil", isMainFrame = true)
        subject.decide("https://evil.example", isMainFrame = true)
        subject.isBlockedRequest("https://popcash.net/x.js")
        assertEquals(3, subject.blockedCount())
    }
}
