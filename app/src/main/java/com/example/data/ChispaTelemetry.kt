package com.example.data

import android.content.Context
import android.util.Log

/**
 * Lightweight production telemetry & non-fatal error recorder for CHISPA.
 * Captures playback, billing, App Check, and unexpected runtime failures without
 * logging raw auth tokens or personal emails.
 */
object ChispaTelemetry {
    private const val TAG = "ChispaTelemetry"
    private const val PREFS_NAME = "chispa_telemetry"
    private const val KEY_LAST_NON_FATAL = "last_non_fatal"
    private const val KEY_LAST_FATAL = "last_fatal"
    private const val KEY_NON_FATAL_COUNT = "non_fatal_count"

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var uncaughtHandlerInstalled = false

    fun init(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        if (!uncaughtHandlerInstalled) {
            uncaughtHandlerInstalled = true
            val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                runCatching {
                    val summary = "${throwable.javaClass.simpleName}: ${sanitizeMessage(throwable.message)}"
                    ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        .edit()
                        .putString(KEY_LAST_FATAL, "${thread.name} | $summary")
                        .apply()
                }
                previousHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    fun recordNonFatal(domain: String, message: String, throwable: Throwable? = null) {
        val safeMsg = sanitizeMessage(message)
        val detail = throwable?.let { "${it.javaClass.simpleName}: ${sanitizeMessage(it.message)}" }.orEmpty()
        val entry = if (detail.isNotBlank()) "[$domain] $safeMsg ($detail)" else "[$domain] $safeMsg"
        Log.w(TAG, entry)
        val ctx = appContext ?: return
        runCatching {
            val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val prevCount = prefs.getInt(KEY_NON_FATAL_COUNT, 0)
            prefs.edit()
                .putString(KEY_LAST_NON_FATAL, entry.take(300))
                .putInt(KEY_NON_FATAL_COUNT, (prevCount + 1).coerceAtMost(100_000))
                .apply()
        }
    }

    fun getLastNonFatal(): String? {
        val ctx = appContext ?: return null
        return runCatching {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_LAST_NON_FATAL, null)
        }.getOrNull()
    }

    internal fun sanitizeMessage(raw: String?): String {
        if (raw.isNullOrBlank()) return "unknown"
        return raw
            .replace(Regex("Bearer\\s+[A-Za-z0-9\\-._~+/]+=*"), "Bearer [REDACTED]")
            .replace(Regex("[a-zA-Z0-9_.+-]+@[a-zA-Z0-9-]+\\.[a-zA-Z0-9-.]+"), "[EMAIL]")
            .take(240)
    }
}
