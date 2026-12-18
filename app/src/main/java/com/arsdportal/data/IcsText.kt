package com.arsdportal.data

/**
 * Escapes calendar text values written into RFC 5545 VEVENT lines so commas,
 * semicolons, backslashes, and line breaks in PDF/workbook titles never corrupt events.
 */
object IcsText {

    fun escape(raw: String): String {
        val cleaned = StringBuilder(raw.length)
        for (ch in raw) {
            when {
                ch == '\n' || ch == '\r' -> cleaned.append(' ')
                ch.code < 0x20 || ch.code == 0x7F -> Unit
                else -> cleaned.append(ch)
            }
        }
        return cleaned.toString()
            .replace("\\", "\\\\")
            .replace(";", "\\;")
            .replace(",", "\\,")
    }
}
