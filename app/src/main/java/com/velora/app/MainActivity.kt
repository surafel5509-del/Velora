package com.velora.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.velora.app.crash.CrashReportScreen
import com.velora.app.crash.CrashReporter
import com.velora.app.ui.VeloraRoot
import com.velora.core.designsystem.theme.VeloraTheme
import dagger.hilt.android.AndroidEntryPoint

/**
 * Single-activity entry point.
 *
 * The system splash (AndroidX SplashScreen API) shows first, then [VeloraRoot]
 * renders the animated Velora splash, the auth gate and the app.
 *
 * It also owns the `velora://login-callback` deep link that Supabase redirects
 * to after Google sign-in: the URL is handed to the shell, which verifies the
 * tokens against the backend before creating a session.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    /** Set when the activity was opened by the OAuth redirect deep link. */
    private var pendingAuthRedirect by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingAuthRedirect = intent?.takeIf { it.isAuthRedirect() }?.dataString

        // If the previous run died, show what happened instead of closing
        // silently again. Clearing it and continuing is always possible, so a
        // single bad run can never lock someone out of the app.
        val previousCrash = CrashReporter.lastCrash(this)

        setContent {
            // Dark-first: the app defaults to the dark theme.
            var darkTheme by rememberSaveable { mutableStateOf(true) }
            var crashReport by rememberSaveable { mutableStateOf(previousCrash) }

            VeloraTheme(darkTheme = darkTheme) {
                val report = crashReport
                if (report != null) {
                    CrashReportScreen(
                        report = report,
                        onContinue = {
                            CrashReporter.clear(this@MainActivity)
                            crashReport = null
                        },
                    )
                } else {
                    VeloraRoot(
                        darkTheme = darkTheme,
                        onToggleTheme = { darkTheme = !darkTheme },
                        authRedirectUrl = pendingAuthRedirect,
                        onAuthRedirectConsumed = { pendingAuthRedirect = null },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.isAuthRedirect()) {
            pendingAuthRedirect = intent.dataString
        }
    }

    private fun Intent.isAuthRedirect(): Boolean {
        val data = this.data ?: return false
        return data.scheme == AUTH_REDIRECT_SCHEME && data.host == AUTH_REDIRECT_HOST
    }

    private companion object {
        const val AUTH_REDIRECT_SCHEME = "velora"
        const val AUTH_REDIRECT_HOST = "login-callback"
    }
}
