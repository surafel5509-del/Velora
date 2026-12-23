package com.velora.core.player.security

/**
 * Built-in block list used by [MaliciousRedirectBlocker].
 *
 * These are advertising, pop-under, tracking and link-shortening hosts that
 * are routinely injected by free embed players and are the usual source of
 * malicious redirects, forced app-store jumps and phishing overlays.
 *
 * Matching is suffix-based, so `doubleclick.net` also blocks
 * `ad.g.doubleclick.net`. The list is intentionally conservative: it never
 * contains a host that a licensed stream legitimately needs.
 *
 * Extend it at runtime through [MaliciousRedirectBlocker]'s constructor — the
 * admin panel (Phase 6) can push extra entries without an app update.
 */
val DEFAULT_BLOCKED_DOMAINS: Set<String> = setOf(
    // Ad exchanges / pop-under networks
    "doubleclick.net",
    "googlesyndication.com",
    "googleadservices.com",
    "adservice.google.com",
    "adnxs.com",
    "adsrvr.org",
    "bidswitch.net",
    "casalemedia.com",
    "pubmatic.com",
    "rubiconproject.com",
    "openx.net",
    "smartadserver.com",
    "criteo.com",
    "criteo.net",
    "taboola.com",
    "outbrain.com",
    "revcontent.com",
    "mgid.com",
    "propellerads.com",
    "propellerclick.com",
    "popads.net",
    "popcash.net",
    "popmyads.com",
    "popunder.net",
    "onclickads.net",
    "onclicksuper.com",
    "popclk.com",
    "pushame.com",
    "push.house",
    "exoclick.com",
    "exosrv.com",
    "juicyads.com",
    "trafficjunky.net",
    "trafficfactory.biz",
    "hilltopads.net",
    "adsterra.com",
    "highperformanceformat.com",
    "adcash.com",
    "admaven.com",
    "adurolia.com",
    "adzcore.com",
    "bidvertiser.com",
    "clickadu.com",
    "coinzilla.com",
    "crypto-loot.com",
    "evadav.com",
    "galaksion.com",
    "go.admintome.com",
    "hilltopads.com",
    "histats.com",
    "adskeeper.com",
    "adskeeper.co.uk",
    "infolinks.com",
    "ligatus.com",
    "mediavine.com",
    "monetag.com",
    "nexage.com",
    "paypalobjects.com",
    "revenuehits.com",
    "shemedia.com",
    "skimresources.com",
    "spinbot.com",
    "trafficstars.com",
    "triplelift.com",
    "zedo.com",

    // Redirect / URL-shortener services commonly abused for forced redirects
    "adf.ly",
    "adfoc.us",
    "bc.vc",
    "bit.ly",
    "cuturl.cc",
    "exe.io",
    "fc.lc",
    "goo.gl",
    "is.gd",
    "linkvertise.com",
    "lnk.to",
    "ouo.io",
    "shorte.st",
    "sh.st",
    "tiny.cc",
    "tinyurl.com",
    "tny.im",
    "ur.ly",
    "v.gd",
    "xa.su",

    // Known malicious-redirect / fake-update hosts
    "clickadu.net",
    "do-step.com",
    "duapk.com",
    "installapp.io",
    "moblinedco.com",
    "pushbetter.com",
    "pushprofit.net",
    "redirlight.com",
    "trackingclick.net",
)

/**
 * Origin used for the locally generated player host page. It never resolves on
 * the internet, which is the point: because the top-level document has this
 * origin, *any* attempt by an embed to navigate the main frame anywhere else
 * is refused by [MaliciousRedirectBlocker].
 */
const val VELORA_HOST_PAGE_HOST: String = "appassets.androidplatform.net"

/** Hosts that may serve the player shell itself. */
val DEFAULT_HOST_PAGE_HOSTS: Set<String> = setOf(VELORA_HOST_PAGE_HOST)

/**
 * Hosts the frameXTV player is allowed to use. Mirrors are included because
 * the service rotates between them when one is rate-limited or offline.
 */
val DEFAULT_ALLOWED_PLAYER_HOSTS: Set<String> = setOf(
    "framextv.app",
    "framextv.cc",
    "framextv.xyz",
)

/**
 * URL path fragments that indicate an ad or pop-under script rather than
 * player content. Used by [MaliciousRedirectBlocker.isBlockedRequest] to keep
 * ad scripts from loading at all — a blocked request cannot redirect later.
 */
val BLOCKED_PATH_FRAGMENTS: List<String> = listOf(
    "/popunder",
    "/pop-under",
    "/pop.js",
    "/popup.js",
    "/popads",
    "/adserver",
    "/ads.js",
    "/ads/",
    "/adframe",
    "/pagead",
    "/prebid",
    "/banner.js",
    "/clickunder",
    "/onclickads",
    "/redirect.php",
    "/out.php",
    "/go.php",
)

/**
 * URL schemes that must never be honoured inside the player WebView. These
 * are the classic "malicious redirect to another app" vectors: `intent://`
 * opens arbitrary apps, `market://` jumps to the Play Store, `tel:`/`sms:`
 * start premium-rate actions and `javascript:`/`data:` can inject arbitrary
 * content.
 */
val DANGEROUS_SCHEMES: Set<String> = setOf(
    "intent",
    "market",
    "tel",
    "mailto",
    "sms",
    "smsto",
    "whatsapp",
    "vnd.youtube",
    "javascript",
    "data",
    "file",
    "content",
    "jar",
    "ftp",
)
