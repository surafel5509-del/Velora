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
