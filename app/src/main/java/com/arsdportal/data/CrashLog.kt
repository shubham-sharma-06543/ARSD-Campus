package com.arsdportal.data

import android.content.Context
import android.os.Build
import com.arsdportal.BuildConfig
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Keeps the last crash on the phone so a failure that closes the app can be read back later.
 *
 * The app has no crash reporting service and never sends anything off the device, which also
 * means a crash used to leave nothing behind to look at. This writes the exception and its stack
 * trace into the app's own storage and shows it on the Diagnostics row in Settings, so it can be
 * read out or copied by hand.
 *
 * Nothing in here may throw: it runs while the app is already failing.
 */
object CrashLog {

    private const val DIR = "diagnostics"
    private const val CRASH_FILE = "last-crash.txt"
    private const val HISTORY_FILE = "crash-history.txt"
    private const val STEPS_FILE = "update-steps.txt"
    private const val MAX_CRASH_CHARS = 96 * 1024
    private const val MAX_STEP_LINES = 40
    private const val MAX_HISTORY_LINES = 5

    @Volatile
    private var installed = false

    /** Set once the crash screen has been opened, so a second failure cannot open a second one. */
    @Volatile
    private var crashScreenOpened = false

    /**
     * True while one of the app's own screens is open. A failure a student would have seen opens
     * the crash screen; a failure in a background job while the app is not on screen is recorded
     * and nothing is put in front of them.
     */
    @Volatile
    var appOnScreen = false

    /**
     * Starts recording crashes. Safe to call more than once. The previous handler still runs, so
     * Android closes the app exactly as it would have without this.
     *
     * [showScreen] puts a plain, recoverable screen in front of the student. It runs in its own
     * process, so the process that is closing cannot take it down. It is called only while the app
     * is on screen, and at most once per process. It is given no summary: the line this records is
     * the technical one, and that stays in the file rather than on a screen.
     */
    fun install(context: Context, showScreen: ((Context) -> Unit)? = null) {
        if (installed) return
        installed = true
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching { record(app, thread, throwable) }
            runCatching {
                if (showScreen != null && appOnScreen && !crashScreenOpened) {
                    crashScreenOpened = true
                    showScreen(app)
                }
            }
            if (previous != null) {
                previous.uncaughtException(thread, throwable)
            } else {
                runCatching {
                    android.os.Process.killProcess(android.os.Process.myPid())
                    kotlin.system.exitProcess(10)
                }
            }
        }
    }

    /**
     * True in the crash screen's own process. The record must not be written there: the screen is
     * showing the crash that has just been recorded, and a failure of the screen itself would
     * replace the very trace it is telling the student about.
     */
    fun isCrashScreenProcess(): Boolean = runCatching {
        val name = if (Build.VERSION.SDK_INT >= 28) {
            android.app.Application.getProcessName()
        } else {
            java.io.File("/proc/self/cmdline").readText().substringBefore('\u0000')
        }
        name.endsWith(":crash")
    }.getOrDefault(false)

    /** Writes the crash. Only called from the handler above. */
    fun record(context: Context, thread: Thread, throwable: Throwable) {
        val whenText = timestamp()
        val headline = "$whenText · v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · " +
            describe(throwable)
        val body = StringBuilder()
        body.append(headline).append('\n')
        body.append("Phone: ").append(deviceLine()).append('\n')
        body.append("Thread: ").append(thread.name).append('\n')
        body.append('\n')
        body.append(stackTraceOf(throwable))
        val text = if (body.length > MAX_CRASH_CHARS) {
            body.substring(0, MAX_CRASH_CHARS) + "\n[cut here]"
        } else {
            body.toString()
        }
        writeText(context, CRASH_FILE, text)
        appendLine(context, HISTORY_FILE, headline, MAX_HISTORY_LINES)
    }

    /**
     * Records one step of a flow that failed without closing the app, such as a download that
     * was refused. These lines are what makes a silent failure readable later.
     */
    fun recordStep(context: Context?, step: String, detail: String?) {
        val app = context?.applicationContext ?: return
        runCatching {
            val line = "${timestamp()} · $step · ${oneLine(detail ?: "no detail")}"
            appendLine(app, STEPS_FILE, line, MAX_STEP_LINES)
        }
    }

    /** The whole of the last crash, or null when nothing has been recorded. */
    fun read(context: Context): String? = readFile(context, CRASH_FILE)

    /** The last crash as one line, for a row that has no room for a stack trace. */
    fun lastCrashSummary(context: Context): String? =
        read(context)?.lineSequence()?.firstOrNull()?.trim()?.takeIf { it.isNotBlank() }

    /**
     * When the recorded crash happened, in the words a student reads: "17 December, 8:53 AM".
     *
     * The headline is the technical line, and the technical line never goes on a screen: it carries
     * an exception class, a message, and sometimes a page address with a roll number in it. This
     * takes only its first field, the timestamp, and puts it in plain words. Null when nothing is
     * recorded or the line is not in the shape this wrote, so the screen can simply leave the line
     * out rather than print a guess.
     */
    fun lastCrashWhen(context: Context): String? = runCatching {
        val headline = lastCrashSummary(context) ?: return@runCatching null
        val stamp = headline.substringBefore('·').trim()
        val parsed = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).parse(stamp)
            ?: return@runCatching null
        SimpleDateFormat("d MMMM, h:mm a", Locale.getDefault()).format(parsed)
    }.getOrNull()

    /** The recent failed steps of the update flow, newest last, or null when there are none. */
    fun readSteps(context: Context): String? = readFile(context, STEPS_FILE)

    /** The one-line history of past crashes, newest first. */
    fun readHistory(context: Context): String? = readFile(context, HISTORY_FILE)

    fun clear(context: Context) {
        runCatching { dir(context).listFiles()?.forEach { it.delete() } }
    }

    /** True when there is something on the Diagnostics row worth showing. */
    fun hasAnything(context: Context): Boolean =
        lastCrashSummary(context) != null || readSteps(context) != null

    private fun readFile(context: Context, name: String): String? = runCatching {
        val file = File(dir(context), name)
        if (!file.exists() || file.length() <= 0L) null
        else file.readText().trim().takeIf { it.isNotBlank() }
    }.getOrNull()

    private fun writeText(context: Context, name: String, text: String) {
        runCatching {
            val target = File(dir(context), name)
            val temporary = File(dir(context), "$name.tmp")
            temporary.writeText(text)
            if (target.exists()) target.delete()
            if (!temporary.renameTo(target)) {
                target.writeText(text)
                temporary.delete()
            }
        }
    }

    private fun appendLine(context: Context, name: String, line: String, keep: Int) {
        runCatching {
            val file = File(dir(context), name)
            val existing = if (file.exists()) {
                file.readLines().filter { it.isNotBlank() }
            } else {
                emptyList()
            }
            val updated = (existing + line).takeLast(keep)
            writeText(context, name, updated.joinToString("\n"))
        }
    }

    private fun dir(context: Context): File =
        File(context.applicationContext.filesDir, DIR).apply { if (!exists()) mkdirs() }

    private fun timestamp(): String = runCatching {
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
    }.getOrDefault("unknown time")

    private fun describe(throwable: Throwable): String {
        val name = throwable.javaClass.name
        val message = throwable.message?.takeIf { it.isNotBlank() }?.let { ": ${oneLine(it)}" } ?: ""
        return name + message
    }

    private fun deviceLine(): String = runCatching {
        val model = Build.MODEL ?: "unknown"
        val maker = Build.MANUFACTURER ?: "unknown"
        "$maker $model · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
    }.getOrDefault("unknown phone")

    private fun stackTraceOf(throwable: Throwable): String = runCatching {
        val writer = StringWriter()
        PrintWriter(writer).use { throwable.printStackTrace(it) }
        writer.toString()
    }.getOrDefault(describe(throwable))

    private fun oneLine(text: String): String =
        text.replace('\n', ' ').replace('\r', ' ').trim().let {
            if (it.length > 300) it.take(300) + "..." else it
        }
}
