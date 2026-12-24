package com.velora.app

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The test CI could not previously run: does the app actually *start*?
 *
 * The unit tests are all pure JVM, and `assembleDebug` only proves the code
 * compiles. Neither of them ever executes [MainActivity.onCreate], an
 * Application-level Hilt injection, a DataStore, or a Compose frame -- which
 * is exactly where a "the app crashes when I open it" bug lives.
 *
 * These assertions deliberately do nothing clever: launch the real activity,
 * let it compose, and check the process is still alive. Any uncaught exception
 * on the main thread kills the instrumentation process, and the failure is
 * reported with the full stack trace in logcat.
 */
@RunWith(AndroidJUnit4::class)
class LaunchSmokeTest {

    @Test
    fun applicationContextIsTheVeloraApp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.velora.app", context.packageName)
        // Proves the custom Application (and therefore Hilt's component) was
        // constructed without throwing.
        assertTrue(context.applicationContext is VeloraApp)
    }

    /**
     * Proves the shipped APK is actually pointed at a backend, rather than just
     * assumed to be.
     *
     * The build defaults SUPABASE_URL and SUPABASE_ANON_KEY to the deployed
     * project, but a default can silently stop applying -- that is exactly how
     * the crashing APK came to have an empty URL in it. Asserting on the real
     * BuildConfig inside the installed app turns "it should be configured" into
     * "it is configured".
     */
    @Test
    fun theBuiltApkHasABackendConfigured() {
        val config = com.velora.core.network.supabase.SupabaseConfig.fromBuildConfig()
        assertTrue(
            "SUPABASE_URL in the APK was '${config.url}' -- expected a real project URL",
            config.url.startsWith("https://"),
        )
        assertTrue(
            "SUPABASE_ANON_KEY in the APK was empty",
            config.anonKey.isNotBlank(),
        )
        assertTrue(
            "SupabaseConfig.isConfigured was false, so the app would show the " +
                "'connect your backend' screen instead of any content",
            config.isConfigured,
        )
        assertTrue(
            "the anon key must never be the service_role key",
            !config.anonKey.contains("service_role", ignoreCase = true),
        )
    }

    @Test
    fun mainActivityLaunchesAndStaysAlive() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            // Reaching this point means onCreate, installSplashScreen, the
            // Hilt-injected AppViewModel and the first Compose frame all ran.
            // ActivityScenario.launch() drives the activity to RESUMED, but
            // accept STARTED too so this cannot become a flaky assertion.
            val state = scenario.state
            assertTrue(
                "expected the activity to be STARTED or RESUMED, was $state",
                state == androidx.lifecycle.Lifecycle.State.STARTED ||
                    state == androidx.lifecycle.Lifecycle.State.RESUMED,
            )

            // Give the splash animation and the auth gate a moment to settle;
            // a crash triggered by the first state emission lands here.
            Thread.sleep(3_000)

            scenario.onActivity { activity ->
                assertTrue(!activity.isFinishing)
            }
        }
    }

    @Test
    fun mainActivitySurvivesRecreation() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            Thread.sleep(1_000)
            scenario.recreate()
            Thread.sleep(1_000)
            scenario.onActivity { activity ->
                assertTrue(!activity.isFinishing)
            }
        }
    }
}
