package com.example.combatroad.util

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CrashReporter {
    private const val PREFS_NAME = "combatroad_crash_reporter"
    private const val KEY_LAST_CRASH = "last_crash_report"
    private const val KEY_LAST_EXIT_TS = "last_seen_exit_ts"
    private const val MAX_REPORT_CHARS = 1800

    @Volatile
    private var installed = false

    fun install(context: Context) {
        if (installed) return
        val appCtx = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                saveCrash(appCtx, thread.name, throwable)
            } catch (_: Throwable) {
                // Never mask original crash if persistence fails
            }
            previous?.uncaughtException(thread, throwable)
        }
        installed = true
    }

    private fun deviceHeader(context: Context): String {
        val version = runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else {
                @Suppress("DEPRECATION")
                info.versionCode.toLong()
            }
            "v${info.versionName ?: "?"} ($code)"
        }.getOrDefault("v?")
        return "App: $version | Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) | ${Build.MANUFACTURER} ${Build.MODEL}"
    }

    private fun saveCrash(context: Context, threadName: String, throwable: Throwable) {
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        val stackLines = sw.toString()
            .lineSequence()
            .take(16)
            .joinToString("\n")
        val summary = buildString {
            append(deviceHeader(context)).append('\n')
            append("Tipo: Exceção Java/Kotlin\n")
            append("Thread: ").append(threadName).append('\n')
            append(throwable.javaClass.name)
            val msg = throwable.message
            if (!msg.isNullOrBlank()) {
                append(": ").append(msg)
            }
            append('\n')
            append(stackLines)
        }.take(MAX_REPORT_CHARS)

        Log.e("CombatRoadCrash", summary)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_CRASH, summary)
            .commit()
    }

    fun consumeLastCrash(context: Context): String? {
        return runCatching {
            val appCtx = context.applicationContext
            val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val javaReport = prefs.getString(KEY_LAST_CRASH, null)?.takeIf { it.isNotBlank() }
            if (javaReport != null) {
                prefs.edit().remove(KEY_LAST_CRASH).apply()
            }
            val exitReport = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                consumeLatestAbnormalExit(appCtx, prefs)
            } else {
                null
            }
            when {
                javaReport != null && exitReport != null ->
                    "$javaReport\n\n---\n$exitReport".take(MAX_REPORT_CHARS)
                javaReport != null -> javaReport
                else -> exitReport
            }
        }.getOrNull()
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun consumeLatestAbnormalExit(
        context: Context,
        prefs: android.content.SharedPreferences
    ): String? {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return null
        val reasons = runCatching {
            am.getHistoricalProcessExitReasons(context.packageName, 0, 5)
        }.getOrNull().orEmpty()
        if (reasons.isEmpty()) return null

        val lastSeenTs = prefs.getLong(KEY_LAST_EXIT_TS, 0L)
        val newestAbnormal = reasons
            .filter { it.timestamp > lastSeenTs && isAbnormalExit(it) }
            .maxByOrNull { it.timestamp }
            ?: return null

        val newestTs = reasons.maxOfOrNull { it.timestamp } ?: newestAbnormal.timestamp
        prefs.edit().putLong(KEY_LAST_EXIT_TS, newestTs).apply()

        val timeText = runCatching {
            SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(newestAbnormal.timestamp))
        }.getOrDefault("")
        val reasonLabel = exitReasonName(newestAbnormal.reason)
        val traceSnippet = runCatching {
            newestAbnormal.traceInputStream?.bufferedReader()?.use { reader ->
                val buf = CharArray(950)
                val n = reader.read(buf)
                if (n > 0) String(buf, 0, n).trim() else ""
            } ?: ""
        }.getOrDefault("")

        return buildString {
            append(deviceHeader(context)).append('\n')
            append("Encerramento do sistema: ").append(reasonLabel)
            if (timeText.isNotEmpty()) append(" às ").append(timeText)
            append('\n')
            append("Status: ").append(newestAbnormal.status)
            append(" | PSS: ").append(newestAbnormal.pss / 1024L).append("MB")
            append(" | RSS: ").append(newestAbnormal.rss / 1024L).append("MB\n")
            val desc = newestAbnormal.description
            if (!desc.isNullOrBlank()) {
                append("Detalhe: ").append(desc.take(300)).append('\n')
            }
            if (traceSnippet.isNotEmpty()) {
                append("Trace:\n").append(traceSnippet)
            }
        }.take(MAX_REPORT_CHARS)
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun isAbnormalExit(info: ApplicationExitInfo): Boolean {
        return when (info.reason) {
            ApplicationExitInfo.REASON_CRASH,
            ApplicationExitInfo.REASON_CRASH_NATIVE,
            ApplicationExitInfo.REASON_ANR,
            ApplicationExitInfo.REASON_LOW_MEMORY,
            ApplicationExitInfo.REASON_SIGNALED,
            ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE,
            ApplicationExitInfo.REASON_INITIALIZATION_FAILURE,
            ApplicationExitInfo.REASON_DEPENDENCY_DIED -> true
            ApplicationExitInfo.REASON_FREEZER -> true
            ApplicationExitInfo.REASON_UNKNOWN -> info.status != 0
            else -> false
        }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun exitReasonName(reason: Int): String = when (reason) {
        ApplicationExitInfo.REASON_CRASH -> "CRASH (Java)"
        ApplicationExitInfo.REASON_CRASH_NATIVE -> "CRASH_NATIVE (C/GL/Driver)"
        ApplicationExitInfo.REASON_ANR -> "ANR (App travado)"
        ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW_MEMORY (Pouca RAM)"
        ApplicationExitInfo.REASON_SIGNALED -> "SIGNALED (Sinal do SO)"
        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "EXCESSIVE_RESOURCE_USAGE"
        ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "INITIALIZATION_FAILURE"
        ApplicationExitInfo.REASON_DEPENDENCY_DIED -> "DEPENDENCY_DIED"
        ApplicationExitInfo.REASON_FREEZER -> "FREEZER"
        ApplicationExitInfo.REASON_UNKNOWN -> "UNKNOWN"
        else -> "REASON_$reason"
    }
}
