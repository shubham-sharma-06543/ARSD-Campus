package com.arsdportal.notifications

import android.content.Context
import java.io.File

/**
 * A short, local record of what the background check did when it went wrong.
 *
 * It stays on the phone: nothing here is sent anywhere, and it holds no name, no roll number and
 * no record data, only the time and the kind of failure. It exists so a sync that fails has an
 * answer later instead of being a silent gap.
 */
object SyncLog {
    private const val FILE_NAME = "sync.log"
    private const val KEEP_LINES = 200

    fun record(context: Context, line: String) {
        runCatching {
            val file = File(context.filesDir, FILE_NAME)
            val kept = trim(existingLines(file) + stamp(line), KEEP_LINES)
            file.writeText(kept.joinToString("\n"))
        }
    }

    /** The last [keep] lines, so the file cannot grow without end on a phone that syncs for years. */
    internal fun trim(lines: List<String>, keep: Int): List<String> =
        if (lines.size <= keep) lines else lines.takeLast(keep)

    private fun stamp(line: String): String {
        val format = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US)
        return format.format(java.util.Date()) + " " + line
    }

    private fun existingLines(file: File): List<String> =
        if (!file.exists()) emptyList() else file.readLines().filter { it.isNotBlank() }
}
