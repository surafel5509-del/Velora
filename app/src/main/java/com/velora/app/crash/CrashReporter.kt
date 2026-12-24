package com.velora.app.crash

import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Saves the stack trace of any crash so it can be read back on the next launch.
 *
 * Without this, "the app crashes when I open it" is unactionable: the process
 * dies and takes the evidence with it. With it, the next start shows the exact
 * exception, device and app version on screen, so a crash report can be copied
 * out and acted on instead of guessed at.
 *
 * The handler chains to whatever was installed before it, so the system still
 * gets to show its own "Velora keeps stopping" behaviour -- we only write the
 * trace to disk first.
 */
object CrashReporter {

    private const val DIRECTORY = "crash"
    private const val FILE_NAME = "last-crash.txt"
    private const val MAX_BYTES = 64 * 1024

    @Volatile
    private var installed = false

    /** Installs the handler. Safe to call more than once. */
    fun install(context: Context) {
        if (installed) return
        installed = true
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching { write(appContext, thread, throwable) }
            previous?.uncaughtException(thread, throwable)
        }
    }

    private fun write(context: Context, thread: Thread, throwable: Throwable) {
        val trace = StringWriter().also { writer ->
            PrintWriter(writer).use { printer -> throwable.printStackTrace(printer) }
        }.toString()

        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val report = buildString {
            appendLine("Velora crash report")
            appendLine("time:      $stamp")
            appendLine("thread:    ${thread.name}")
            appendLine("app:       ${appVersion(context)}")
            appendLine("device:    ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("android:   ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("supported: ${supportedAbis()}")
            appendLine()
            appendLine(trace)
        }

        fileFor(context).apply {
            parentFile?.mkdirs()
            writeText(report.take(MAX_BYTES))
        }
    }

    /** The saved report, or null when the last exit was clean. */
    fun lastCrash(context: Context): String? = runCatching {
        val file = fileFor(context)
        if (file.exists()) file.readText().takeIf { it.isNotBlank() } else null
    }.getOrNull()

    /** Deletes the saved report once it has been read. */
    fun clear(context: Context) {
        runCatching { fileFor(context).delete() }
    }

    private fun fileFor(context: Context) = File(File(context.filesDir, DIRECTORY), FILE_NAME)

    private fun appVersion(context: Context): String = runCatching {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        "${info.versionName} (${info.longVersionCode})"
    }.getOrDefault("unknown")

    private fun supportedAbis(): String =
        runCatching { Build.SUPPORTED_ABIS.joinToString() }.getOrDefault("unknown")
}
