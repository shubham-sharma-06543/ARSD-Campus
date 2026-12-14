package com.arsdportal.data

import android.content.Context

/**
 * What each version of the app changed, read from the change list that ships with the app.
 *
 * Reads the bundled changelog markdown, parses releases once and caches them in memory, and
 * labels entries clearly for the running version and recent releases.
 */
object ChangelogNotes {

    private const val ASSET = "changelog.md"

    @Volatile
    private var cachedSections: Pair<String, List<Pair<String, String>>>? = null

    data class Entry(val version: String, val label: String, val lines: List<String>)

    fun readRaw(context: Context): String = runCatching {
        context.assets.open(ASSET).bufferedReader().use { it.readText() }
    }.getOrDefault("")

    private fun parsedSections(context: Context): List<Pair<String, String>> {
        val raw = readRaw(context)
        if (raw.isBlank()) return emptyList()
        cachedSections?.takeIf { it.first == raw }?.let { return it.second }
        return parse(raw).also { cachedSections = raw to it }
    }

    private fun normalizeVer(v: String): String =
        v.trim().removePrefix("v").removePrefix("V").substringBefore('-')

    /**
     * The change list for the running version and the ones before it, newest first. A version
     * with nothing readable in it is skipped rather than shown empty.
     */
    fun installed(context: Context, runningVersion: String, previous: Int = 3): List<Entry> {
        val sections = parsedSections(context)
        if (sections.isEmpty()) return emptyList()
        val target = normalizeVer(runningVersion)
        val index = sections.indexOfFirst { normalizeVer(it.first) == target }
        val ordered = if (index >= 0) sections.drop(index) else sections
        val labels = listOf(
            "The version you are running",
            "The version before that",
            "Two versions ago",
            "Three versions ago"
        )
        return ordered.take(previous + 1).mapIndexedNotNull { position, (version, body) ->
            val lines = AppUpdater.plainNotes(body, "")
            if (lines.isEmpty()) null
            else Entry(version, labels.getOrElse(position) { "An earlier version" }, lines)
        }
    }

    /**
     * The change list for one version, from the copy that ships inside the app. This is the
     * source the update screen uses, so the list is there whether or not the network answers.
     */
    fun notesFor(context: Context, versionName: String): List<String> {
        val wanted = normalizeVer(versionName)
        val body = parsedSections(context).firstOrNull { normalizeVer(it.first) == wanted }?.second ?: return emptyList()
        return AppUpdater.plainNotes(body, "")
    }

    /** Splits the change list into (version, body) pairs. Version strings never leave this file. */
    fun parse(markdown: String): List<Pair<String, String>> {
        val out = ArrayList<Pair<String, String>>()
        var version: String? = null
        val body = StringBuilder()
        fun flush() {
            val v = version ?: return
            out.add(v to body.toString())
            body.setLength(0)
        }
        markdown.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.startsWith("## ")) {
                flush()
                version = Regex("\\d+(\\.\\d+)+").find(trimmed)?.value
                body.setLength(0)
            } else if (version != null) {
                body.appendLine(line)
            }
        }
        flush()
        return out
    }
}
