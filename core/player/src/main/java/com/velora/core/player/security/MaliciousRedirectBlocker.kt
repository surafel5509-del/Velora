package com.velora.core.player.security

/** Why a navigation or request was refused. */
enum class BlockReason {
    /** A non-web scheme such as `intent://`, `market://`, `tel:` or `javascript:`. */
    DANGEROUS_SCHEME,

    /** The host is on the ad / pop-under / tracking block list. */
    BLOCKED_DOMAIN,

    /** A top-level navigation to a host that is not an allowed player host. */
    DOMAIN_NOT_ALLOWED,

    /** The URL host is empty, malformed or a bare IP address. */
    SUSPICIOUS_HOST,

    /** Too many top-level navigations in a short window (redirect loop). */
    REDIRECT_LOOP,

    /** The embed asked to open a new window / pop-up. */
    POPUP,

    /** The embed tried to download a file. */
    DOWNLOAD,

    /** A file chooser was requested by the embed. */
    FILE_CHOOSER,

    /** The page failed TLS validation. */
    SSL_ERROR,

    /** The embed requested a protected device capability (camera, mic, …). */
    PERMISSION,
}

/** A single blocked attempt, surfaced to the UI so the user can see it. */
data class BlockedEvent(
    val reason: BlockReason,
    val url: String,
    val isMainFrame: Boolean,
)

/** Result of asking the blocker whether a navigation may proceed. */
sealed interface NavigationDecision {

    /** Let the WebView continue. */
    data object Allow : NavigationDecision

    /** Cancel the navigation and report [event]. */
    data class Block(val event: BlockedEvent) : NavigationDecision
}

/**
 * Decides which navigations and requests the player WebView is allowed to make.
 *
 * Free embed players are the classic source of malicious redirects: pop-unders,
 * forced Play Store jumps through `intent://`, fake "your device is infected"
 * pages, frame-busting that replaces the player with an ad, and redirect loops
 * that trap the back button. This blocker stops all of those *before* they
 * happen, in layers:
 *
 *  1. **Scheme allow-list** — only `https` / `http` navigations are allowed;
 *     `intent:`, `market:`, `tel:`, `javascript:`, `data:` and friends are
 *     refused ([BlockReason.DANGEROUS_SCHEME]).
 *  2. **Host allow-list for the main frame** — the top-level document may only
 *     ever be an approved player host, so the player page can never be
 *     replaced by an advertiser's page ([BlockReason.DOMAIN_NOT_ALLOWED]).
 *     Sub-resources and sub-frames stay flexible so playback keeps working.
 *  3. **Ad/tracking block list** — suffix-matched hosts plus tell-tale path
 *     fragments are refused for *every* frame and sub-resource, so ad scripts
 *     never load and therefore never get the chance to redirect.
 *  4. **Suspicious host detection** — malformed hosts and bare IP literals in
 *     the main frame are refused ([BlockReason.SUSPICIOUS_HOST]).
 *  5. **Redirect-loop detection** — more than [maxMainFrameNavigations] top
 *     level navigations inside [windowMillis] is treated as a loop and stopped
 *     ([BlockReason.REDIRECT_LOOP]), which also keeps the back button usable.
 *  6. **Pop-ups, downloads, file choosers, permission requests and TLS errors**
 *     are always refused and reported.
 *
 * The class is deliberately free of Android types so the whole policy can be
 * unit tested on the JVM. It is thread-safe: WebView resource callbacks arrive
 * on a background thread while navigation callbacks arrive on the main thread.
 *
 * @param allowedHosts hosts the player may navigate to in the main frame.
 * @param blockedDomains hosts that are always refused, in any frame.
 * @param strictSubframes when true, sub-frames are also restricted to
 *   [allowedHosts]. Stricter, but some licensed players load their own frames
 *   from a CDN, so the default is `false` (block list still applies).
 * @param hostPageHosts hosts of the locally generated host page. Loading it is
 *   always allowed because it *is* the player shell; it defaults to the
 *   non-resolvable [VELORA_HOST_PAGE_HOST] origin so that no real website can
 *   ever pass itself off as the shell.
 */
class MaliciousRedirectBlocker(
    private val allowedHosts: Set<String> = DEFAULT_ALLOWED_PLAYER_HOSTS,
    private val blockedDomains: Set<String> = DEFAULT_BLOCKED_DOMAINS,
    private val strictSubframes: Boolean = false,
    private val hostPageHosts: Set<String> = DEFAULT_HOST_PAGE_HOSTS + DEFAULT_ALLOWED_PLAYER_HOSTS,
    private val maxMainFrameNavigations: Int = 4,
    private val windowMillis: Long = 10_000L,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {

    private val lock = Any()
    private val recentMainFrameNavigations = ArrayDeque<Long>()
    private val blockedEvents = mutableListOf<BlockedEvent>()

    /** Total number of attempts refused since the last [reset]. */
    fun blockedCount(): Int = synchronized(lock) { blockedEvents.size }

    /** Every refused attempt, newest last. Shown in the player's shield panel. */
    fun blockedEvents(): List<BlockedEvent> = synchronized(lock) { blockedEvents.toList() }

    /** Clears the counters and the recorded events (call when the player closes). */
    fun reset() = synchronized(lock) {
        recentMainFrameNavigations.clear()
        blockedEvents.clear()
    }

    /**
     * Decides whether a navigation may proceed.
     *
     * @param rawUrl the URL the WebView wants to load.
     * @param isMainFrame true for top-level navigations, false for iframes.
     */
    fun decide(rawUrl: String?, isMainFrame: Boolean): NavigationDecision {
        val url = rawUrl?.trim().orEmpty()

        // about:blank / about:srcdoc are used by the host page itself.
        if (url.startsWith("about:", ignoreCase = true)) {
            val normalized = url.lowercase()
            return if (normalized == "about:blank" || normalized == "about:srcdoc") {
                NavigationDecision.Allow
            } else {
                block(BlockReason.DANGEROUS_SCHEME, url, isMainFrame)
            }
        }

        val scheme = url.substringBefore(':', missingDelimiterValue = "").lowercase()
        if (scheme.isEmpty() || (scheme != "https" && scheme != "http")) {
            val reason = if (scheme in DANGEROUS_SCHEMES) {
                BlockReason.DANGEROUS_SCHEME
            } else {
                BlockReason.SUSPICIOUS_HOST
            }
            return block(reason, url, isMainFrame)
        }

        val host = hostOf(url)
        if (host.isEmpty()) {
            return block(BlockReason.SUSPICIOUS_HOST, url, isMainFrame)
        }
        if (matches(host, blockedDomains)) {
            return block(BlockReason.BLOCKED_DOMAIN, url, isMainFrame)
        }
        if (isIpLiteral(host) && !matches(host, allowedHosts)) {
            return block(BlockReason.SUSPICIOUS_HOST, url, isMainFrame)
        }

        return if (isMainFrame) decideMainFrame(url, host) else decideSubFrame(url, host)
    }

    private fun decideMainFrame(url: String, host: String): NavigationDecision {
        val isAllowed = matches(host, allowedHosts) || matches(host, hostPageHosts)
        if (!isAllowed) {
            return block(BlockReason.DOMAIN_NOT_ALLOWED, url, isMainFrame = true)
        }
        if (isRedirectLoop()) {
            return block(BlockReason.REDIRECT_LOOP, url, isMainFrame = true)
        }
        return NavigationDecision.Allow
    }

    private fun decideSubFrame(url: String, host: String): NavigationDecision {
        if (strictSubframes && !matches(host, allowedHosts) && !matches(host, hostPageHosts)) {
            return block(BlockReason.DOMAIN_NOT_ALLOWED, url, isMainFrame = false)
        }
        return NavigationDecision.Allow
    }

    /**
     * Whether a sub-resource request should be refused. Called for *every*
     * request the page makes, so it stays allocation-light and only inspects
     * the host and a few path fragments.
     */
    fun isBlockedRequest(rawUrl: String?): Boolean {
        val url = rawUrl?.trim().orEmpty()
        if (url.isEmpty()) return false
        val scheme = url.substringBefore(':', missingDelimiterValue = "").lowercase()
        // blob: and data: are produced internally by media players and are not
        // fetched over the network, so they are never treated as requests here.
        if (scheme != "https" && scheme != "http") return false

        val host = hostOf(url)
        if (host.isEmpty()) return false
        if (matches(host, blockedDomains)) {
            record(BlockReason.BLOCKED_DOMAIN, url, isMainFrame = false)
            return true
        }
        val path = pathOf(url)
        if (BLOCKED_PATH_FRAGMENTS.any { path.contains(it, ignoreCase = true) }) {
            record(BlockReason.BLOCKED_DOMAIN, url, isMainFrame = false)
            return true
        }
        return false
    }

    /** Records a pop-up attempt (window.open / target=_blank). Always refused. */
    fun onPopupRequested(url: String?): BlockedEvent =
        record(BlockReason.POPUP, url.orEmpty(), isMainFrame = true)

    /** Records a download attempt. Always refused inside the player. */
    fun onDownloadRequested(url: String?): BlockedEvent =
        record(BlockReason.DOWNLOAD, url.orEmpty(), isMainFrame = true)

    /** Records a file-chooser request. Always refused inside the player. */
    fun onFileChooserRequested(): BlockedEvent =
        record(BlockReason.FILE_CHOOSER, "", isMainFrame = true)

    /** Records a failed TLS handshake. Always refused — never "proceed anyway". */
    fun onSslError(url: String?): BlockedEvent =
        record(BlockReason.SSL_ERROR, url.orEmpty(), isMainFrame = true)

    /** Records a denied capability request (camera, microphone, location, …). */
    fun onPermissionRequested(detail: String?): BlockedEvent =
        record(BlockReason.PERMISSION, detail.orEmpty(), isMainFrame = true)

    /** Builds a [NavigationDecision.Block] and records it. */
    private fun block(reason: BlockReason, url: String, isMainFrame: Boolean): NavigationDecision =
        NavigationDecision.Block(record(reason, url, isMainFrame))

    private fun record(reason: BlockReason, url: String, isMainFrame: Boolean): BlockedEvent {
        val event = BlockedEvent(reason = reason, url = url, isMainFrame = isMainFrame)
        synchronized(lock) {
            // Keep the list bounded so a hostile page cannot grow it forever.
            if (blockedEvents.size >= MAX_RECORDED_EVENTS) {
                blockedEvents.removeAt(0)
            }
            blockedEvents.add(event)
        }
        return event
    }

    /** Sliding-window check for top-level navigation storms. */
    private fun isRedirectLoop(): Boolean {
        val now = clock()
        synchronized(lock) {
            while (recentMainFrameNavigations.isNotEmpty() &&
                now - recentMainFrameNavigations.first() > windowMillis
            ) {
                recentMainFrameNavigations.removeFirst()
            }
            recentMainFrameNavigations.addLast(now)
            return recentMainFrameNavigations.size > maxMainFrameNavigations
        }
    }

    /** True when [host] equals or is a subdomain of any entry in [domains]. */
    private fun matches(host: String, domains: Set<String>): Boolean = domains.any { domain ->
        val normalized = domain.lowercase().trim().removePrefix(".")
        normalized.isNotEmpty() && (host == normalized || host.endsWith(".$normalized"))
    }

    /** True for a bare IPv4 or IPv6 literal host. */
    private fun isIpLiteral(host: String): Boolean {
        val bare = host.removePrefix("[").removeSuffix("]")
        if (bare.contains(':')) return true // IPv6
        val parts = bare.split('.')
        if (parts.size != 4) return false
        return parts.all { part -> part.toIntOrNull()?.let { it in 0..255 } == true }
    }

    /** Extracts the lower-cased host from a URL without allocating a Uri. */
    private fun hostOf(url: String): String {
        val afterScheme = url.substringAfter("://", missingDelimiterValue = "")
        if (afterScheme.isEmpty()) return ""
        val authority = afterScheme.takeWhile { it != '/' && it != '?' && it != '#' }
        val withoutUserInfo = authority.substringAfterLast('@')
        val withoutPort = withoutUserInfo.substringBefore(':')
        return withoutPort.lowercase().trim().removePrefix(".")
    }

    /** Extracts the path part of a URL (without query or fragment). */
    private fun pathOf(url: String): String {
        val afterScheme = url.substringAfter("://", missingDelimiterValue = "")
        if (afterScheme.isEmpty()) return ""
        val afterAuthority = afterScheme.dropWhile { it != '/' }
        return afterAuthority.takeWhile { it != '?' && it != '#' }
    }

    private companion object {
        const val MAX_RECORDED_EVENTS = 50
    }
}
