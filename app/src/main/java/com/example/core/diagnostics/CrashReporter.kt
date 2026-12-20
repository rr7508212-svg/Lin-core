package com.example.core.diagnostics

import android.content.Context
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Global uncaught exception handler that persists the stack trace to filesDir/crash.log
 * so users can view and copy it on next launch.
 */
object CrashReporter {
    private const val CRASH_LOG_FILE = "crash.log"
    private const val MAX_LOG_CHARS = 32_000
    private val installed = AtomicBoolean(false)

    fun crashLogFile(context: Context): File = File(context.applicationContext.filesDir, CRASH_LOG_FILE)

    fun install(context: Context) {
        if (!installed.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val trace = formatCrashReport(thread.name, throwable)
                crashLogFile(appContext).writeText(trace.take(MAX_LOG_CHARS))
            }
            if (previousHandler != null) {
                previousHandler.uncaughtException(thread, throwable)
            } else {
                Log.e("CrashReporter", "Uncaught exception on ${thread.name}", throwable)
            }
        }
    }

    fun readCrashLog(context: Context): String? = runCatching {
        val file = crashLogFile(context)
        if (file.isFile && file.length() > 0L) file.readText().takeIf { it.isNotBlank() } else null
    }.getOrNull()

    fun clearCrashLog(context: Context) {
        runCatching {
            val file = crashLogFile(context)
            if (file.exists()) file.delete()
        }
    }

    internal fun formatCrashReport(threadName: String, throwable: Throwable): String {
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US).format(Date())
        val stack = Log.getStackTraceString(throwable).ifBlank {
            throwable.stackTraceToString()
        }
        return buildString {
            appendLine("LinCore Crash Report")
            appendLine("Time    : $timestamp")
            appendLine("Version : ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("Android : ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("Device  : ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Thread  : $threadName")
            appendLine()
            append(stack)
        }
    }
}
