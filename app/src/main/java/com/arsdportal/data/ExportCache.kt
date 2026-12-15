package com.arsdportal.data

import android.content.Context
import java.io.File

/**
 * The one place the app writes files it hands to another app: an exported record, a timetable,
 * a shared page.
 *
 * These live in the cache directory because they are copies. Nothing reads them back, so they are
 * kept only long enough to be shared: the newest few stay, everything older is dropped before a new
 * export is written. Without a cap every export a student ever makes would stay on the phone until
 * he logs out.
 */
object ExportCache {
    /** How many exported files are kept. */
    private const val MAX_FILES = 6

    /** The most the export folder may hold, in bytes. */
    private const val MAX_BYTES = 25_000_000L

    fun dir(context: Context): File = dir(context.cacheDir)

    fun dir(cacheDir: File): File {
        val dir = File(cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        prune(dir)
        return dir
    }

    private fun prune(dir: File) {
        val files = dir.listFiles()?.sortedByDescending { it.lastModified() } ?: return
        var total = 0L
        files.forEachIndexed { index, file ->
            total += file.length()
            if (index >= MAX_FILES || total > MAX_BYTES) file.delete()
        }
    }
}
