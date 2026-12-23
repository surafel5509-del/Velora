package com.velora.core.player.framextv

/**
 * Builds the local HTML page that hosts the frameXTV embed.
 *
 * The embed is *not* loaded as the WebView's top-level document. Instead Velora
 * loads this tiny local page and puts the embed inside a sandboxed `<iframe>`.
 * That single decision is the backbone of the malicious-redirect defence:
 *
 *  * the top-level document is ours, so frame-busting scripts and forced
 *    top-level redirects cannot replace the player with an ad page;
 *  * the iframe carries a `sandbox` attribute without `allow-top-navigation`
 *    and without `allow-popups`, so the embed cannot navigate the app or open a
 *    pop-up window;
 *  * a Content-Security-Policy pins `frame-src` to the frameXTV origins and
 *    `default-src 'none'`, so no other host can load anything in this page;
 *  * `referrerpolicy="no-referrer"` keeps the user's session private.
 *
 * The page also owns the `postMessage` bridge in both directions and a
 * watchdog that reports a timeout to Android when the embed never becomes
 * ready, so the UI can offer another provider or mirror.
 */
object FrameXtvHostPage {

    /** Name of the JavaScript interface exposed to the page. */
    const val BRIDGE_NAME = "VeloraBridge"

    /** Id of the iframe element hosting the embed. */
    const val IFRAME_ID = "velora-player-frame"

    /**
     * @param embedUrl full frameXTV embed URL, already built by
     *   [FrameXtvUrlBuilder].
     * @param allowedFrameOrigins origins the CSP allows as iframe sources.
     * @param readyTimeoutMillis how long to wait for `frameXTV:ready` before
     *   reporting a timeout to Android.
     * @param sandboxed when false the `sandbox` attribute is omitted. Only use
     *   this to debug a provider that refuses to run sandboxed.
     */
    fun html(
        embedUrl: String,
        allowedFrameOrigins: List<String> = listOf(
            "https://framextv.app",
            "https://framextv.cc",
            "https://framextv.xyz",
        ),
        readyTimeoutMillis: Long = 20_000L,
        sandboxed: Boolean = true,
    ): String {
        val sandboxAttribute = if (sandboxed) {
            "sandbox=\"allow-scripts allow-same-origin allow-forms allow-presentation\""
        } else {
            ""
        }
        val frameSrc = allowedFrameOrigins.joinToString(" ")
        val csp = listOf(
            "default-src 'none'",
            "frame-src $frameSrc",
            "script-src 'unsafe-inline'",
            "style-src 'unsafe-inline'",
            "img-src data:",
            "base-uri 'none'",
            "form-action 'none'",
        ).joinToString("; ")

        return """<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, maximum-scale=1, user-scalable=no">
<meta http-equiv="Content-Security-Policy" content="$csp">
<title>Velora player</title>
<style>
  html, body {
    margin: 0;
    padding: 0;
    width: 100%;
    height: 100%;
    background: #000000;
    overflow: hidden;
    -webkit-user-select: none;
    user-select: none;
  }
  #$IFRAME_ID {
    position: absolute;
    top: 0; right: 0; bottom: 0; left: 0;
    width: 100%;
    height: 100%;
    border: 0;
    background: #000000;
  }
</style>
</head>
<body>
<iframe
  id="$IFRAME_ID"
  src="${escapeAttribute(embedUrl)}"
  $sandboxAttribute
  allow="autoplay; fullscreen; encrypted-media; picture-in-picture"
  allowfullscreen
  referrerpolicy="no-referrer"
  scrolling="no"
  frameborder="0"></iframe>
<script>
(function () {
  var iframe = document.getElementById('$IFRAME_ID');
  var bridge = window.$BRIDGE_NAME;
  var ready = false;
  var queue = [];

  function send(text) {
    try {
      if (bridge && bridge.postMessage) { bridge.postMessage(String(text)); }
    } catch (e) {}
  }

  function toPlayer(message) {
    try {
      if (iframe && iframe.contentWindow) {
        iframe.contentWindow.postMessage(message, '*');
        return true;
      }
    } catch (e) {}
    return false;
  }

  // Never let the page open windows or navigate itself.
  window.open = function () {
    send(JSON.stringify({ type: 'velora:popup-blocked' }));
    return null;
  };

  // Events coming out of the embed. Only messages from our own iframe are
  // forwarded; anything else on the page is ignored.
  window.addEventListener('message', function (event) {
    if (!iframe || event.source !== iframe.contentWindow) { return; }
    var data = event.data;
    var text;
    if (typeof data === 'string') {
      text = data;
    } else {
      try { text = JSON.stringify(data); } catch (e) { return; }
    }
    if (text && text.indexOf('ready') !== -1) { ready = true; flush(); }
    send(text);
  }, false);

  function flush() {
    while (queue.length > 0) { toPlayer(queue.shift()); }
  }

  // Called from Android (VeloraFrameXtvWebViewController.send).
  window.VeloraHost = {
    send: function (text) {
      var message;
      try { message = JSON.parse(text); } catch (e) { return false; }
      if (!ready) { queue.push(message); return true; }
      return toPlayer(message);
    },
    reload: function () {
      try { iframe.src = iframe.src; return true; } catch (e) { return false; }
    },
    isReady: function () { return ready; }
  };

  // Watchdog: tell Android when the embed never reported ready.
  setTimeout(function () {
    if (!ready) { send(JSON.stringify({ type: 'velora:timeout' })); }
  }, $readyTimeoutMillis);

  send(JSON.stringify({ type: 'velora:host-ready' }));
}());
</script>
</body>
</html>"""
    }

    /** Escapes a value for use inside a double-quoted HTML attribute. */
    internal fun escapeAttribute(value: String): String = buildString(value.length) {
        for (char in value) {
            when (char) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&#39;")
                else -> append(char)
            }
        }
    }
}
