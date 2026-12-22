package com.example.data.diagnostics

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.crashlytics.FirebaseCrashlytics
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Keeps the details of the last crash on the device, so the next launch can show them.
 *
 * The owner can't open the Crashlytics console for this Firebase project, so without this a crash
 * on the TV leaves no trace we can read. Three sources:
 * - uncaught exceptions (written by [install]'s handler just before the process dies),
 * - errors that the app caught and survived ([recordNonFatal]), kept as a short recent list,
 * - Android's own exit record (API 30+): "not responding" (ANR) with the main thread's stack,
 *   native crashes, and kills for lack of memory while the app was on screen.
 */
object CrashLog {
    private const val TAG = "CrashLog"
    private const val DIR = "diagnostics"
    private const val CRASH_FILE = "last_crash.txt"
    private const val ERRORS_FILE = "recent_errors.txt"
    private const val PREFS = "crash_log"
    private const val KEY_LAST_EXIT_TS = "last_exit_ts"
    private const val MAX_REPORT_CHARS = 12_000
    private const val MAX_ERRORS = 8

    @Volatile private var appContext: Context? = null

    /** Wraps the current default handler (Crashlytics') so both see every crash. Call once, early. */
    fun install(context: Context) {
        val app = context.applicationContext
        appContext = app
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                File(dir(app), CRASH_FILE).writeText(buildReport("קריסה", thread.name, error))
            } catch (_: Throwable) {
                // Out of memory or disk: nothing more we can do here.
            }
            if (previous != null) previous.uncaughtException(thread, error) else throw error
        }
    }

    /** An error the app caught and kept running after: logged to Crashlytics and the recent list. */
    fun recordNonFatal(error: Throwable, where: String) {
        val safe = redacted(error)
        Log.w(TAG, "Non-fatal in $where", safe)
        runCatching { FirebaseCrashlytics.getInstance().recordException(safe) }
        val app = appContext ?: return
        runCatching {
            val file = File(dir(app), ERRORS_FILE)
            val entry = buildReport("שגיאה שנתפסה ($where)", Thread.currentThread().name, error, maxFrames = 25)
            val old = if (file.exists()) file.readText().split(ENTRY_SEPARATOR).filter { it.isNotBlank() } else emptyList()
            val kept = (listOf(entry) + old).take(MAX_ERRORS)
            file.writeText(kept.joinToString(ENTRY_SEPARATOR))
        }
    }

    /**
     * The report of a crash that happened since the last call, or null. Reading it clears it, so the
     * dialog shows once per crash. Recent caught errors are appended for context.
     */
    fun takePendingReport(context: Context): String? {
        val app = context.applicationContext
        val parts = mutableListOf<String>()
        runCatching {
            val crash = File(dir(app), CRASH_FILE)
            if (crash.exists()) {
                parts += crash.readText()
                crash.delete()
            }
        }
        if (parts.isEmpty()) {
            runCatching { lastSystemExit(app) }.getOrNull()?.let { parts += it }
        } else {
            // Mark Android's record of this same crash as seen.
            runCatching { lastSystemExit(app) }
        }
        if (parts.isEmpty()) return null
        recentErrors(app)?.let { parts += "שגיאות אחרונות שנתפסו:\n$it" }
        return parts.joinToString("\n\n").take(MAX_REPORT_CHARS * 2)
    }

    /** The last crash and the recent caught errors, for the Settings screen. Never clears anything. */
    fun recentErrors(context: Context): String? = runCatching {
        val file = File(dir(context.applicationContext), ERRORS_FILE)
        if (file.exists()) file.readText().split(ENTRY_SEPARATOR).filter { it.isNotBlank() }
            .joinToString("\n\n").ifBlank { null } else null
    }.getOrNull()

    fun clearRecentErrors(context: Context) {
        runCatching { File(dir(context.applicationContext), ERRORS_FILE).delete() }
    }

    private fun lastSystemExit(context: Context): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return null
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val lastSeen = prefs.getLong(KEY_LAST_EXIT_TS, 0L)
        val exits = am.getHistoricalProcessExitReasons(context.packageName, 0, 5)
        val newest = exits.maxOfOrNull { it.timestamp } ?: return null
        prefs.edit().putLong(KEY_LAST_EXIT_TS, newest).apply()
        if (lastSeen == 0L) return null // First run with this feature: old history isn't news.
        val exit = exits.filter { it.timestamp > lastSeen }.maxByOrNull { it.timestamp } ?: return null
        val visible = exit.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND_SERVICE
        val title = when (exit.reason) {
            ApplicationExitInfo.REASON_ANR -> "האפליקציה לא הגיבה (ANR)"
            ApplicationExitInfo.REASON_CRASH_NATIVE -> "קריסה בקוד מערכת (native)"
            ApplicationExitInfo.REASON_CRASH -> "קריסה"
            ApplicationExitInfo.REASON_LOW_MEMORY -> if (visible) "נסגרה בגלל מחסור בזיכרון" else return null
            ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "נסגרה בגלל שימוש מופרז במשאבים"
            ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "נכשלה בעלייה"
            ApplicationExitInfo.REASON_SIGNALED -> if (visible) "נסגרה על ידי המערכת" else return null
            else -> return null
        }
        val sb = StringBuilder()
        sb.append(title).append('\n')
        sb.append(header(Date(exit.timestamp), "-")).append('\n')
        sb.append("סיבה: ").append(exit.reason).append(" · מצב: ").append(exit.importance)
            .append(" · ").append(exit.description.orEmpty()).append('\n')
        sb.append("זיכרון: pss=").append(exit.pss / 1024).append("MB rss=").append(exit.rss / 1024).append("MB\n")
        if (exit.reason == ApplicationExitInfo.REASON_ANR) {
            runCatching {
                exit.traceInputStream?.bufferedReader()?.use { reader -> sb.append(mainThreadOfAnr(reader.readText())) }
            }
        }
        return redact(sb.toString()).take(MAX_REPORT_CHARS)
    }

    /** The "main" thread block of an ANR trace file: the part that says what blocked the screen. */
    internal fun mainThreadOfAnr(trace: String): String {
        // The thread header starts a line ("main" prio=5 tid=1 ...). Every thread also has a
        // | group="main" line, which must not be mistaken for it.
        val start = mainThreadHeader.find(trace)?.range?.first ?: return trace.take(4_000)
        val end = trace.indexOf("\n\n", start).let { if (it < 0) trace.length else it }
        return trace.substring(start, end).lines().take(60).joinToString("\n")
    }

    internal fun buildReport(title: String, threadName: String, error: Throwable, maxFrames: Int = 60): String {
        val sb = StringBuilder()
        sb.append(title).append('\n')
        sb.append(header(Date(), threadName)).append('\n')
        var current: Throwable? = error
        var depth = 0
        val seen = HashSet<Throwable>()
        while (current != null && depth < 6 && seen.add(current)) {
            if (depth > 0) sb.append("Caused by: ")
            sb.append(current.javaClass.name).append(": ").append(shortMessage(current)).append('\n')
            val frames = current.stackTrace
            frames.take(if (depth == 0) maxFrames else maxFrames / 2).forEach { sb.append("  at ").append(it).append('\n') }
            if (frames.size > maxFrames) sb.append("  … עוד ").append(frames.size - maxFrames).append('\n')
            current = current.cause
            depth++
        }
        return redact(sb.toString()).take(MAX_REPORT_CHARS)
    }

    private val mainThreadHeader = Regex("(?m)^\"main\" ")

    /** The message without credentials, then cut: cutting first could leave half a link unrecognised. */
    private fun shortMessage(error: Throwable): String = redact(error.message.orEmpty().take(4_000)).take(400)

    /** Stands in for an error in logs and reports: its name, clean message and original stack. */
    internal class RedactedError(message: String, cause: Throwable?) : Exception(message, cause)

    /** [error] and its causes with credentials hidden in the messages and the stack traces kept. */
    internal fun redacted(error: Throwable, depth: Int = 0): Throwable =
        RedactedError(
            "${error.javaClass.name}: ${shortMessage(error)}",
            error.cause?.takeIf { it !== error && depth < 5 }?.let { redacted(it, depth + 1) }
        ).apply { stackTrace = error.stackTrace }

    /** user:pass@ in front of a host, with or without a scheme. */
    private val userInfo = Regex("(://|(?<![^\\s\"'(=]))[^\\s/@:\"'(=]+:[^\\s/@]*@(?=[\\w\\[])")
    private val streamCredentials = Regex("(/(?:live|movie|series|timeshift)/)[^/\\s]+/[^/\\s]+", RegexOption.IGNORE_CASE)
    /** http://host/user/pass/1234 (also with .ts / .m3u8): the short form of a live link. */
    private val shortLiveCredentials =
        Regex("(https?://[^/\\s]+/(?:[^/\\s]+/)*?)[^/\\s]+/[^/\\s]+(?=/\\d[-\\w]*(?:\\.\\w+)?(?![-\\w/]|\\.\\w))", RegexOption.IGNORE_CASE)
    private val credentialParams = Regex(
        "((?:\\b[-\\w]{0,40}?(?:username|passw(?:or)?d|token|secret|signature|api[-_]?key)|\\b(?:user|pass|pwd|auth|key|sig))=)[^&\\s]+",
        RegexOption.IGNORE_CASE
    )

    /** Hides the provider user name and password, which sit inside stream links in some errors. */
    internal fun redact(text: String): String =
        text.replace(userInfo, "$1***@")
            .replace(streamCredentials, "$1***/***")
            .replace(shortLiveCredentials, "$1***/***")
            .replace(credentialParams, "$1***")

    private fun header(time: Date, threadName: String): String {
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(time)
        return "Lumina ${BuildConfig.VERSION_NAME} (b${BuildConfig.VERSION_CODE}) · Android ${Build.VERSION.RELEASE} (${Build.VERSION.SDK_INT}) · " +
            "${Build.MANUFACTURER} ${Build.MODEL} · heap ${Runtime.getRuntime().maxMemory() / (1024 * 1024)}MB · $stamp · thread $threadName"
    }

    private fun dir(context: Context): File = File(context.filesDir, DIR).apply { mkdirs() }

    private const val ENTRY_SEPARATOR = "\n=====\n"
}
