package com.velora.core.player.web

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.http.SslError
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.SslErrorHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.velora.core.player.framextv.FrameXtvCommand
import com.velora.core.player.framextv.FrameXtvEvent
import com.velora.core.player.framextv.FrameXtvHostPage
import com.velora.core.player.framextv.FrameXtvProtocol
import com.velora.core.player.security.BlockedEvent
import com.velora.core.player.security.MaliciousRedirectBlocker
import com.velora.core.player.security.NavigationDecision
import java.io.ByteArrayInputStream

/**
 * Handle to the live player WebView. Compose code keeps one of these and uses
 * it to send frameXTV commands and to reload the embed.
 */
class VeloraPlayerWebViewController {

    internal var webView: WebView? = null

    /** Sends a frameXTV command through the host page's `postMessage` bridge. */
    fun send(command: FrameXtvCommand) {
        val target = webView ?: return
        val escaped = FrameXtvProtocol.encode(command)
            .replace("\\", "\\\\")
            .replace("'", "\\'")
        target.post {
            target.evaluateJavascript(
                "window.VeloraHost && window.VeloraHost.send('$escaped');",
                null,
            )
        }
    }

    /** Reloads the embed inside the host page (keeps the shell). */
    fun reloadEmbed() {
        val target = webView ?: return
        target.post {
            target.evaluateJavascript("window.VeloraHost && window.VeloraHost.reload();", null)
        }
    }

    /** Full reload of the host page and the embed. */
    fun reload() {
        val target = webView ?: return
        target.post { target.reload() }
    }

    internal fun attach(view: WebView) {
        webView = view
    }

    internal fun detach() {
        webView = null
    }
}

/** Remembers a [VeloraPlayerWebViewController] across recompositions. */
@Composable
fun rememberPlayerWebViewController(): VeloraPlayerWebViewController =
    remember { VeloraPlayerWebViewController() }

/**
 * Hardened WebView that plays a frameXTV embed.
 *
 * Security posture (see `docs/PLAYER-SECURITY.md`):
 *  * the embed runs inside a sandboxed iframe on a locally generated host page
 *    (see [FrameXtvHostPage]), so the top-level document is always ours;
 *  * every navigation passes through [MaliciousRedirectBlocker] before it is
 *    allowed, in both the modern and the legacy callback;
 *  * sub-resource requests are filtered, so ad and pop-under scripts never load;
 *  * pop-ups, downloads, file choosers, permission requests and TLS errors are
 *    always refused and reported through [onBlocked];
 *  * third-party cookies, file access, content access, geolocation, form data
 *    and mixed content are disabled, and Safe Browsing is on where supported.
 *
 * @param embedUrl URL of the frameXTV embed.
 * @param blocker shared policy instance, so counts and events survive reloads.
 * @param onEvent decoded frameXTV events (`ready`, `progress`, `ended`, …).
 * @param onBlocked every refused attempt, for the player's shield indicator.
 * @param onHostPageReady called when the local host page finished loading.
 * @param onError called when the host page itself failed to load.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun VeloraFrameXtvWebView(
    embedUrl: String,
    blocker: MaliciousRedirectBlocker,
    controller: VeloraPlayerWebViewController,
    onEvent: (FrameXtvEvent) -> Unit,
    onBlocked: (BlockedEvent) -> Unit,
    onHostPageReady: () -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier,
    sandboxedEmbed: Boolean = true,
) {
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val currentOnEvent: State<(FrameXtvEvent) -> Unit> = rememberUpdatedState(onEvent)
    val currentOnBlocked: State<(BlockedEvent) -> Unit> = rememberUpdatedState(onBlocked)
    val currentOnReady: State<() -> Unit> = rememberUpdatedState(onHostPageReady)
    val currentOnError: State<(String) -> Unit> = rememberUpdatedState(onError)

    AndroidView(
        modifier = modifier,
        factory = { context ->
            val playerView = WebView(context)
            playerView.layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            hardenSettings(playerView)
            playerView.isVerticalScrollBarEnabled = false
            playerView.isHorizontalScrollBarEnabled = false
            playerView.setBackgroundColor(android.graphics.Color.BLACK)

            // No context menus and no "open in new tab".
            playerView.setOnLongClickListener { true }
            playerView.isLongClickable = false
            playerView.setHapticFeedbackEnabled(false)

            // Third-party cookies are the backbone of ad tracking; the embed
            // itself is first-party inside this WebView.
            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(true)
            cookieManager.setAcceptThirdPartyCookies(playerView, false)

            playerView.addJavascriptInterface(
                VeloraJsBridge { raw ->
                    mainHandler.post { currentOnEvent.value.invoke(FrameXtvProtocol.decode(raw)) }
                },
                FrameXtvHostPage.BRIDGE_NAME,
            )

            playerView.webViewClient = HardenedWebViewClient(
                blocker = blocker,
                onBlocked = { event -> mainHandler.post { currentOnBlocked.value.invoke(event) } },
                onPageReady = { mainHandler.post { currentOnReady.value.invoke() } },
                onPageError = { message -> mainHandler.post { currentOnError.value.invoke(message) } },
            )

            playerView.webChromeClient = HardenedWebChromeClient(
                blocker = blocker,
                onBlocked = { event -> mainHandler.post { currentOnBlocked.value.invoke(event) } },
            )

            // Downloads are never allowed from inside the player.
            // DownloadListener is a Java SAM with five parameters, so all of
            // them have to appear in the lambda.
            playerView.setDownloadListener { url, _, _, _, _ ->
                currentOnBlocked.value.invoke(blocker.onDownloadRequested(url))
            }

            controller.attach(playerView)
            loadHostPage(playerView, embedUrl, sandboxedEmbed)
            playerView
        },
        update = { view ->
            if (view.tag != embedUrl) {
                loadHostPage(view, embedUrl, sandboxedEmbed)
            }
        },
        onRelease = { view ->
            controller.detach()
            view.stopLoading()
            view.loadUrl("about:blank")
            view.removeJavascriptInterface(FrameXtvHostPage.BRIDGE_NAME)
            view.destroy()
        },
    )
}

/**
 * Loads the generated host page. The base URL is a non-resolvable origin so
 * that *any* top-level navigation away from the shell is refused.
 */
private fun loadHostPage(webView: WebView, embedUrl: String, sandboxed: Boolean) {
    webView.tag = embedUrl
    val html = FrameXtvHostPage.html(embedUrl = embedUrl, sandboxed = sandboxed)
    webView.loadDataWithBaseURL(
        "https://appassets.androidplatform.net/",
        html,
        "text/html",
        "utf-8",
        null,
    )
}

/** Applies the hardened [WebSettings] used by every Velora player WebView. */
@SuppressLint("SetJavaScriptEnabled")
private fun hardenSettings(webView: WebView) {
    WebView.setWebContentsDebuggingEnabled(false)
    webView.settings.apply {
        javaScriptEnabled = true // required by the embed player
        domStorageEnabled = true
        mediaPlaybackRequiresUserGesture = false // autoplay after a user tap
        javaScriptCanOpenWindowsAutomatically = false // no scripted pop-ups
        setSupportMultipleWindows(false) // no new windows at all
        allowFileAccess = false
        allowContentAccess = false
        @Suppress("DEPRECATION")
        allowFileAccessFromFileURLs = false
        @Suppress("DEPRECATION")
        allowUniversalAccessFromFileURLs = false
        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        setGeolocationEnabled(false)
        saveFormData = false
        setSupportZoom(false)
        builtInZoomControls = false
        displayZoomControls = false
        cacheMode = WebSettings.LOAD_DEFAULT
        // Safe Browsing where the platform supports it (API 26+).
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            safeBrowsingEnabled = true
        }
    }
}

/** JS to Android bridge. Methods run on the JavaScript thread. */
private class VeloraJsBridge(private val onMessage: (String) -> Unit) {
    @JavascriptInterface
    fun postMessage(message: String?) {
        onMessage(message.orEmpty())
    }
}

/** WebViewClient that enforces the redirect policy. */
private class HardenedWebViewClient(
    private val blocker: MaliciousRedirectBlocker,
    private val onBlocked: (BlockedEvent) -> Unit,
    private val onPageReady: () -> Unit,
    private val onPageError: (String) -> Unit,
) : WebViewClient() {

    override fun shouldOverrideUrlLoading(
        view: WebView?,
        request: WebResourceRequest?,
    ): Boolean {
        val url = request?.url?.toString()
        val isMainFrame = request?.isForMainFrame ?: true
        return handleNavigation(url, isMainFrame)
    }

    /** Legacy callback, still used by some WebView versions for JS redirects. */
    @Deprecated("Deprecated in Java")
    @Suppress("DEPRECATION")
    override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean =
        handleNavigation(url, true)

    private fun handleNavigation(url: String?, isMainFrame: Boolean): Boolean =
        when (val decision = blocker.decide(url, isMainFrame)) {
            is NavigationDecision.Allow -> false
            is NavigationDecision.Block -> {
                onBlocked(decision.event)
                true // cancel the navigation
            }
        }

    override fun shouldInterceptRequest(
        view: WebView?,
        request: WebResourceRequest?,
    ): WebResourceResponse? {
        val url = request?.url?.toString()
        if (blocker.isBlockedRequest(url)) {
            // Empty response: the ad script loads nothing and cannot redirect.
            return WebResourceResponse(
                "text/plain",
                "utf-8",
                ByteArrayInputStream(ByteArray(0)),
            )
        }
        return null
    }

    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        onPageReady()
    }

    override fun onReceivedError(
        view: WebView?,
        request: WebResourceRequest?,
        error: WebResourceError?,
    ) {
        super.onReceivedError(view, request, error)
        if (request?.isForMainFrame == true) {
            onPageError(error?.description?.toString() ?: "The player page could not load.")
        }
    }

    /** TLS problems are never bypassable inside the player. */
    @SuppressLint("WebViewClientOnReceivedSslError")
    override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
        handler?.cancel()
        onBlocked(blocker.onSslError(error?.url))
        onPageError("Secure connection failed — the stream was blocked for your safety.")
    }
}

/** WebChromeClient that refuses every privileged request an embed can make. */
private class HardenedWebChromeClient(
    private val blocker: MaliciousRedirectBlocker,
    private val onBlocked: (BlockedEvent) -> Unit,
) : WebChromeClient() {

    /** Refuses `window.open` and `target="_blank"` pop-ups. */
    override fun onCreateWindow(
        view: WebView?,
        isDialog: Boolean,
        isUserGesture: Boolean,
        resultMsg: Message?,
    ): Boolean {
        onBlocked(blocker.onPopupRequested(view?.url))
        return false
    }

    /** Denies camera, microphone and protected media identifier requests. */
    override fun onPermissionRequest(request: PermissionRequest?) {
        val resources = request?.resources?.joinToString().orEmpty()
        onBlocked(blocker.onPermissionRequested(resources))
        request?.deny()
    }

    /** Denies file choosers (embeds abuse them to push APK downloads). */
    override fun onShowFileChooser(
        webView: WebView?,
        filePathCallback: ValueCallback<Array<android.net.Uri>>?,
        fileChooserParams: WebChromeClient.FileChooserParams?,
    ): Boolean {
        onBlocked(blocker.onFileChooserRequested())
        filePathCallback?.onReceiveValue(null)
        return true
    }

    override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean = true
}
