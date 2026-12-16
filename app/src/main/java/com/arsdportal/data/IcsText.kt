package com.arsdportal.data

/**
 * Text written into a calendar file.
 *
 * A paper name or a subject name comes from a PDF or a workbook, which is to say from a document the
 * app did not write. Written straight into a VEVENT line, a comma splits a field, a semicolon ends
 * one, and a line break starts a new property - so a crafted name could put its own lines into the
 * file the phone's calendar then reads. This is the one place that escaping happens.
 */
object IcsText {

    /**
     * A value that cannot break out of the line it is written on: control characters go, then the
     * four characters the format gives meaning to are escaped.
     */
    fun escape(raw: String): String {
        val cleaned = StringBuilder(raw.length)
        for (ch in raw) {
            when {
                ch == '\n' || ch == '\r' -> cleaned.append(' ') // a line break would start a property
                ch.code < 0x20 || ch.code == 0x7F -> Unit        // other control characters go
                else -> cleaned.append(ch)
            }
        }
        return cleaned.toString()
            .replace("\\", "\\\\")
            .replace(";", "\\;")
            .replace(",", "\\,")
    }
}
