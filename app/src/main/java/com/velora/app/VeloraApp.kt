package com.velora.app

import android.app.Application
import com.velora.app.crash.CrashReporter
import dagger.hilt.android.HiltAndroidApp

/**
 * Hilt application entry point.
 *
 * [CrashReporter] is installed *before* `super.onCreate()` on purpose: Hilt
 * builds the application's dependency graph in that call, so installing first
 * means a failure while injecting a singleton is written to disk rather than
 * lost with the process.
 */
@HiltAndroidApp
class VeloraApp : Application() {

    override fun onCreate() {
        CrashReporter.install(this)
        super.onCreate()
    }
}
