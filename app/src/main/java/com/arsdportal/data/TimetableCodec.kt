package com.arsdportal.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.Calendar
import java.util.Locale
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * Timetable storage, validation, chronological sorting, formatting, and compact
 * share-link / QR-code serialization (`arsdcampus://timetable?v=2&d=...`).
 */
object TimetableCodec {

    val dayNames = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
    val shortDayNames = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    val classTypes = listOf("Theory", "Practical", "Tutorial")

    fun encodeJson(list: List<ClassSlot>): String {
        val arr = JSONArray()
        sortSlots(list).forEach { c ->
            arr.put(JSONObject().apply {
                put("id", c.id)
                put("day", c.day)
                put("start", c.start)
                put("end", c.end)
                put("subject", c.subject)
                put("teacher", c.teacher)
                put("room", c.room)
                put("type", c.type)
                put("periodNumber", c.periodNumber)
            })
        }
        return arr.toString()
    }

    fun decodeJson(text: String?): List<ClassSlot> {
        if (text.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(text)
            val list = ArrayList<ClassSlot>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val start = o.optString("start").trim()
                val startMin = minutes(start)
                if (startMin < 0) continue
                val legacyDuration = o.optInt("duration", 60).coerceIn(15, 360)
                val rawEnd = o.optString("end").trim()
                val end = if (minutes(rawEnd) > startMin) rawEnd else format24(startMin + legacyDuration)
                val subject = o.optString("subject").trim()
                if (subject.isBlank()) continue
                list.add(
                    ClassSlot(
                        id = o.optString("id").ifBlank { "$i-$start" },
                        day = o.optInt("day", 1).coerceIn(1, 7),
                        start = format24(startMin),
                        end = end,
                        subject = subject,
                        teacher = o.optString("teacher").trim(),
                        room = o.optString("room").trim(),
                        type = o.optString("type").ifBlank { "Theory" },
                        periodNumber = o.optInt("periodNumber", 0)
                    )
                )
            }
            sortSlots(list)
        }.getOrElse { emptyList() }
    }

    fun sortSlots(list: List<ClassSlot>): List<ClassSlot> {
        // A timed class sits at its start; an untimed one sits where its period would be, so it is
        // in its place in the day rather than above the first class of the morning.
        val timedStarts = list.filter { minutes(it.start) >= 0 }.map { minutes(it.start) }.sorted()
        fun key(slot: ClassSlot): Int {
            val own = minutes(slot.start)
            if (own >= 0) return own
            if (slot.periodNumber > 0 && timedStarts.isNotEmpty()) {
                return timedStarts[(slot.periodNumber - 1).coerceIn(0, timedStarts.lastIndex)]
            }
            return Int.MAX_VALUE
        }
        return list.sortedWith(
            compareBy({ it.day }, { key(it) }, { minutes(it.end) }, { it.subject })
        )
    }

    fun todayIndex(calendar: Calendar = Calendar.getInstance()): Int {
        val day = calendar.get(Calendar.DAY_OF_WEEK)
        return if (day == Calendar.SUNDAY) 7 else day - 1
    }

    fun forDay(list: List<ClassSlot>, dayIndex: Int): List<ClassSlot> =
        sortSlots(list.filter { it.day == dayIndex })

    fun today(list: List<ClassSlot>, calendar: Calendar = Calendar.getInstance()): List<ClassSlot> =
        forDay(list, todayIndex(calendar))

    /** Strict HH:mm parser (00:00..23:59). Returns -1 if invalid. */
    fun minutes(time: String): Int {
        val m = Regex("^(\\d{1,2}):(\\d{2})$").matchEntire(time.trim()) ?: return -1
        val h = m.groupValues[1].toIntOrNull() ?: return -1
        val min = m.groupValues[2].toIntOrNull() ?: return -1
        if (h !in 0..23 || min !in 0..59) return -1
        return h * 60 + min
    }

    fun isValidRange(start: String, end: String): Boolean {
        val s = minutes(start)
        val e = minutes(end)
        return s >= 0 && e > s
    }

    fun format24(totalMinutes: Int): String {
        val clamped = totalMinutes.coerceIn(0, 23 * 60 + 59)
        val h = clamped / 60
        val m = clamped % 60
        return String.format(Locale.US, "%02d:%02d", h, m)
    }

    fun formatDisplay(time: String, is24Hour: Boolean): String {
        val total = minutes(time)
        if (total < 0) return time
        val h24 = total / 60
        val m = total % 60
        if (is24Hour) {
            return String.format(Locale.US, "%02d:%02d", h24, m)
        }
        val suffix = if (h24 < 12) "AM" else "PM"
        val h12 = if (h24 % 12 == 0) 12 else h24 % 12
        return String.format(Locale.US, "%d:%02d %s", h12, m, suffix)
    }

    fun formatRange(slot: ClassSlot, is24Hour: Boolean): String =
        "${formatDisplay(slot.start, is24Hour)} – ${formatDisplay(slot.end, is24Hour)}"

    /** Encodes a timetable into a compact `arsdcampus://timetable?v=2&d=...` URI for QR/link sharing. */
    fun encodeShareUri(list: List<ClassSlot>): String {
        val payload = encodeJson(list).toByteArray(Charsets.UTF_8)
        val deflater = Deflater(Deflater.BEST_COMPRESSION)
        deflater.setInput(payload)
        deflater.finish()
        val out = ByteArrayOutputStream()
        val buf = ByteArray(512)
        while (!deflater.finished()) {
            val count = deflater.deflate(buf)
            out.write(buf, 0, count)
        }
        deflater.end()
        val encoded = base64UrlEncode(out.toByteArray())
        return "arsdcampus://timetable?v=2&d=$encoded"
    }

    /** Decodes either a full `arsdcampus://timetable?v=2&d=...` link or raw `d=` token. */
    fun decodeShareUri(input: String): List<ClassSlot>? {
        val trimmed = input.trim()
        if (trimmed.isBlank()) return null
        val token = when {
            trimmed.contains("d=") -> trimmed.substringAfter("d=").substringBefore('&')
            else -> trimmed
        }
        return runCatching {
            val compressed = base64UrlDecode(token) ?: return null
            val inflater = Inflater()
            try {
                inflater.setInput(compressed)
                val out = ByteArrayOutputStream()
                val buf = ByteArray(1024)
                while (!inflater.finished()) {
                    val count = inflater.inflate(buf)
                    if (count == 0 && (inflater.needsInput() || inflater.needsDictionary())) break
                    out.write(buf, 0, count)
                    if (out.size() > 256 * 1024) return null
                }
                val json = String(out.toByteArray(), Charsets.UTF_8)
                val parsed = decodeJson(json)
                if (parsed.isEmpty()) null else parsed
            } finally {
                inflater.end()
            }
        }.getOrNull()
    }

    private const val B64_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"

    private fun base64UrlEncode(bytes: ByteArray): String {
        val sb = StringBuilder((bytes.size * 4 + 2) / 3)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val hasB1 = i + 1 < bytes.size
            val hasB2 = i + 2 < bytes.size
            val b1 = if (hasB1) bytes[i + 1].toInt() and 0xFF else 0
            val b2 = if (hasB2) bytes[i + 2].toInt() and 0xFF else 0
            val triplet = (b0 shl 16) or (b1 shl 8) or b2
            sb.append(B64_ALPHABET[(triplet ushr 18) and 0x3F])
            sb.append(B64_ALPHABET[(triplet ushr 12) and 0x3F])
            if (hasB1) sb.append(B64_ALPHABET[(triplet ushr 6) and 0x3F])
            if (hasB2) sb.append(B64_ALPHABET[triplet and 0x3F])
            i += 3
        }
        return sb.toString()
    }

    private fun base64UrlDecode(input: String): ByteArray? {
        val clean = input.trim().trimEnd('=')
        if (clean.isEmpty()) return null
        val out = ByteArrayOutputStream()
        var buffer = 0
        var bits = 0
        for (ch in clean) {
            val v = when (ch) {
                in 'A'..'Z' -> ch - 'A'
                in 'a'..'z' -> ch - 'a' + 26
                in '0'..'9' -> ch - '0' + 52
                '-', '+' -> 62
                '_', '/' -> 63
                else -> return null
            }
            buffer = (buffer shl 6) or v
            bits += 6
            if (bits >= 8) {
                bits -= 8
                out.write((buffer ushr bits) and 0xFF)
            }
        }
        return out.toByteArray()
    }
}
