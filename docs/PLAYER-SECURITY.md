# Velora player security — malicious redirect blocker

The frameXTV player runs in a WebView. Free embed players are the single most
common source of malicious redirects on Android: pop-unders, forced Play Store
jumps, fake "your device is infected" pages, frame-busting that replaces the
player with an ad, and redirect loops that trap the back button.

Velora treats the WebView as hostile and blocks those attempts **before they
happen**. This document is the auditable description of what is blocked, where
the code lives, and how to extend it.

Code:

| File | Responsibility |
| --- | --- |
| `core/player/.../security/MaliciousRedirectBlocker.kt` | The policy. Pure Kotlin, no Android types, fully unit tested. |
| `core/player/.../security/BlockedDomains.kt` | Default allow list, block list, path fragments, dangerous schemes. |
| `core/player/.../framextv/FrameXtvHostPage.kt` | Local host page: sandboxed iframe + CSP. |
| `core/player/.../web/VeloraFrameXtvWebView.kt` | Hardened `WebSettings`, `WebViewClient` / `WebChromeClient` wiring. |
| `feature/player/.../PlayerPanels.kt` | The in-app shield panel that shows every blocked attempt. |

## Layer 1 — the top-level page is always ours

The embed is **not** loaded as the WebView's top-level document. Velora loads a
locally generated page (`FrameXtvHostPage`) whose base URL is
`https://appassets.androidplatform.net/` — an origin that does not resolve on
the internet. The embed sits inside an `<iframe>` on that page.

Consequences:

* Frame-busting (`if (top !== self) top.location = …`) cannot replace the
  player with an advertising page.
* **Any** top-level navigation away from the shell is refused, because the only
  host allowed to serve the shell is the non-resolvable
  `appassets.androidplatform.net`.
* The iframe carries
  `sandbox="allow-scripts allow-same-origin allow-forms allow-presentation"` —
  deliberately **without** `allow-top-navigation` and **without**
  `allow-popups`. The embed therefore *cannot* navigate the app or open a new
  window even if it tries.
* The page ships a Content-Security-Policy:

  ```
  default-src 'none'; frame-src https://framextv.app https://framextv.cc
  https://framextv.xyz; script-src 'unsafe-inline'; style-src 'unsafe-inline';
  img-src data:; base-uri 'none'; form-action 'none'
  ```

  So no other host can load a script, frame, form or resource in the player.

## Layer 2 — navigation policy (`MaliciousRedirectBlocker`)

Every navigation passes through `decide(url, isMainFrame)`:

1. **Scheme allow-list.** Only `http`/`https` may navigate. `intent:`,
   `market:`, `tel:`, `mailto:`, `sms:`, `whatsapp:`, `javascript:`, `data:`,
   `file:`, `content:`, `jar:` and `ftp:` are refused
   (`DANGEROUS_SCHEME`). This kills the classic "opens the Play Store /
   another app" redirect.
2. **Main-frame host allow-list.** The top-level document may only ever be an
   approved player host or the shell origin (`DOMAIN_NOT_ALLOWED`). Sub-frames
   stay flexible by default so a licensed player can load its own frames; set
   `strictSubframes = true` to restrict those too.
3. **Ad / tracking block list.** ~90 well-known ad-exchange, pop-under,
   tracking and URL-shortener hosts are matched by suffix
   (`doubleclick.net` also blocks `ad.g.doubleclick.net`), plus tell-tale path
   fragments such as `/popunder`, `/pop.js`, `/adserver`, `/go.php`. Blocked
   hosts are refused in *any* frame.
4. **Suspicious hosts.** Malformed URLs, empty hosts and bare IPv4/IPv6
   literals in the main frame are refused (`SUSPICIOUS_HOST`) — real streams do
   not live at `http://203.0.113.9/`.
5. **Redirect-loop detection.** More than 4 top-level navigations inside 10
   seconds is treated as a loop and stopped (`REDIRECT_LOOP`), which also keeps
   the system back button usable.

Both `shouldOverrideUrlLoading` callbacks are overridden (the modern
`WebResourceRequest` one *and* the deprecated `String` one), because some
WebView versions still deliver JavaScript redirects through the legacy path.

## Layer 3 — requests never load in the first place

`shouldInterceptRequest` returns an empty response for any request whose host is
on the block list or whose path matches a known ad/pop-under pattern. A script
that never loads cannot redirect later — this is the layer that stops the
redirect *source*, not just the redirect.

## Layer 4 — privileged actions are always refused

| Attempt | Handling |
| --- | --- |
| `window.open` / `target="_blank"` pop-ups | `onCreateWindow` returns `false`; `setSupportMultipleWindows(false)`; `javaScriptCanOpenWindowsAutomatically(false)`; `window.open` is neutralised in the host page. Reported as `POPUP`. |
| File downloads | `setDownloadListener` refuses every download (embeds use them to push APKs). Reported as `DOWNLOAD`. |
| File chooser | `onShowFileChooser` returns `true` with a null result. Reported as `FILE_CHOOSER`. |
| Camera / microphone / DRM identifiers | `onPermissionRequest` calls `deny()`. Reported as `PERMISSION`. |
| TLS errors | `onReceivedSslError` **always** calls `cancel()`. There is no "proceed anyway". Reported as `SSL_ERROR`. |
| Context menus / "open image in new tab" | Long-click is disabled on the WebView. |

## Layer 5 — hardened WebView settings

```kotlin
javaScriptEnabled = true            // required by the embed player
domStorageEnabled = true
mediaPlaybackRequiresUserGesture = false
javaScriptCanOpenWindowsAutomatically = false
setSupportMultipleWindows(false)
allowFileAccess = false
allowContentAccess = false
allowFileAccessFromFileURLs = false
allowUniversalAccessFromFileURLs = false
mixedContentMode = MIXED_CONTENT_NEVER_ALLOW
setGeolocationEnabled(false)
saveFormData = false
safeBrowsingEnabled = true          // API 26+
CookieManager.setAcceptThirdPartyCookies(webView, false)
WebView.setWebContentsDebuggingEnabled(false)
```

The app manifest additionally sets `android:usesCleartextTraffic="false"` and
`android:hardwareAccelerated="true"`.

## The user can see it happening

Every refused attempt is recorded (`BlockedEvent(reason, url, isMainFrame)`)
and surfaced in the player:

* a **shield badge** in the top bar — "Protected", or "3 blocked" in violet;
* a snackbar each time something is refused;
* tapping the badge opens the **Protected playback** panel listing every
  attempt in plain language ("Blocked a link that would open another app",
  "Stopped a redirect loop", …).

The event list is capped at 50 entries, so a hostile page cannot exhaust
memory by spamming redirects.

## Extending the block list

```kotlin
val blocker = MaliciousRedirectBlocker(
    blockedDomains = DEFAULT_BLOCKED_DOMAINS + setOf("evil-redirector.example"),
    allowedHosts = DEFAULT_ALLOWED_PLAYER_HOSTS + setOf("player.my-own-cdn.example"),
    strictSubframes = true,          // maximum paranoia
    maxMainFrameNavigations = 2,
)
```

`PlayerViewModel` owns the single instance used for a playback session, so
counts survive provider and mirror switches. In Phase 6 the admin panel can
ship extra domains to the app at runtime without an app update.

## Tests

`core/player/src/test/java/com/velora/core/player/security/MaliciousRedirectBlockerTest.kt`
covers, on the JVM with no emulator: `intent://`, `market://`, `tel:`, `mailto:`,
`sms:`, `javascript:`, `data:`, `file://`, `content://`, `about:blank` vs
`about:config`, untrusted top-level hosts, bare IP hosts, malformed URLs,
sub-frame policy in both modes, ad-domain blocking in any frame, sub-resource
filtering, redirect-loop detection (and *not* false-triggering on slow
navigation), pop-ups, downloads, file choosers, permission requests, TLS
errors, event-list capping and `reset()`.

```bash
./gradlew :core:player:test
```

## What this does not do

* It does not make unlicensed streaming legal — frameXTV must only be used for
  content you own or are licensed to distribute.
* It cannot stop a *network-level* redirect inside a video manifest. That is
  why owned content should use the signed, expiring URLs from the `stream-url`
  Edge Function instead of a third-party embed.
* It does not sandbox the app from a compromised device or a malicious VPN.
