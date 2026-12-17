package com.arsdportal.data

import org.w3c.dom.Document
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.util.Locale
import java.util.zip.ZipInputStream
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

data class XlsxPeriodCell(
    val periodLabel: String,
    val timeLabel: String,
    val details: String
)

data class XlsxDaySchedule(
    val dayName: String,
    val entries: List<XlsxPeriodCell>
)

data class XlsxSheetContent(
    val name: String,
    val subtitle: String,
    val daySchedules: List<XlsxDaySchedule>,
    val fallbackRows: List<List<String>>
)

data class XlsxWorkbookData(
    val sheets: List<XlsxSheetContent>
)

/**
 * Dependency-free native XLSX parser using ZipInputStream + JAXP DocumentBuilder.
 * Handles multi-sheet workbooks, sharedStrings, and <mergeCell> spans used by
 * ARSD department timetable spreadsheets.
 */
object XlsxWorkbookParser {

    private data class MergeRange(val r1: Int, val c1: Int, val r2: Int, val c2: Int)

    private const val MAX_ZIP_ENTRY_BYTES = 15_000_000
    private const val MAX_TOTAL_ZIP_XML_BYTES = 40_000_000L

    fun parse(bytes: ByteArray): XlsxWorkbookData {
        // A timetable workbook never carries a document type declaration. The four setFeature
        // calls below are each allowed to fail without a word, so the file is refused here instead
        // of trusting them: if the bytes say DOCTYPE, this is not a timetable and it stops before
        // any XML parser sees it. Real college sheets have none, so nothing legitimate is lost.
        if (declaresDoctype(bytes)) return XlsxWorkbookData(sheets = emptyList())
        val zipEntries = HashMap<String, ByteArray>()
        var totalXmlBytes = 0L
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            val buf = ByteArray(8192)
            val baos = java.io.ByteArrayOutputStream()
            while (true) {
                val entry = zis.nextEntry ?: break
                val name = entry.name.trimStart('/').replace('\\', '/').lowercase(Locale.US)
                if (!entry.isDirectory && (name.endsWith(".xml") || name.endsWith(".rels"))) {
                    baos.reset()
                    var entryTotal = 0
                    while (true) {
                        val read = zis.read(buf)
                        if (read <= 0) break
                        entryTotal += read
                        totalXmlBytes += read
                        // A workbook built to be slow, or a file that is not a timetable at all,
                        // stops being read here. It is reported as a file that could not be read
                        // rather than as an exception that closes the app.
                        if (entryTotal > MAX_ZIP_ENTRY_BYTES || totalXmlBytes > MAX_TOTAL_ZIP_XML_BYTES) {
                            return XlsxWorkbookData(sheets = emptyList())
                        }
                        baos.write(buf, 0, read)
                    }
                    zipEntries[name] = baos.toByteArray()
                }
                zis.closeEntry()
            }
        }

        // The XML inside a workbook is compressed, so the check above only sees a declaration
        // written outside the archive. The entries are decompressed by now, and the same check
        // runs on each one before any of them is parsed.
        if (zipEntries.values.any { declaresDoctype(it) }) {
            return XlsxWorkbookData(sheets = emptyList())
        }

        val sharedStrings = zipEntries["xl/sharedstrings.xml"]?.let { parseSharedStrings(it) }.orEmpty()
        val rels = zipEntries["xl/_rels/workbook.xml.rels"]?.let { parseRels(it) }.orEmpty()
        val sheetRefs = zipEntries["xl/workbook.xml"]?.let { parseSheetRefs(it, rels) }.orEmpty()

        val parsedSheets = sheetRefs.mapNotNull { (name, path) ->
            val sheetBytes = zipEntries[path.lowercase(Locale.US)] ?: return@mapNotNull null
            val (rowMap, merges) = parseSheetRowsAndMerges(sheetBytes, sharedStrings)
            buildSheetContent(name, rowMap, merges)
        }

        return XlsxWorkbookData(sheets = parsedSheets)
    }

    /** Whether these bytes contain a document type declaration, in any letter case. */
    private fun declaresDoctype(bytes: ByteArray): Boolean {
        val needle = "<!DOCTYPE".toByteArray(Charsets.US_ASCII)
        var matched = 0
        for (byte in bytes) {
            val value = byte.toInt() and 0xFF
            val upper = if (value in 0x61..0x7A) value - 32 else value
            if (upper == needle[matched].toInt()) {
                matched++
                if (matched == needle.size) return true
            } else {
                matched = if (upper == '<'.code) 1 else 0
            }
        }
        return false
    }

    private fun parseDom(bytes: ByteArray): Document {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
            runCatching { setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        }
        return factory.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val doc = parseDom(bytes)
        val siNodes = doc.getElementsByTagName("si")
        val out = ArrayList<String>(siNodes.length)
        for (i in 0 until siNodes.length) {
            val el = siNodes.item(i) as? Element ?: continue
            val tNodes = el.getElementsByTagName("t")
            val sb = StringBuilder()
            for (j in 0 until tNodes.length) {
                sb.append(tNodes.item(j).textContent.orEmpty())
            }
            out.add(clean(sb.toString()))
        }
        return out
    }

    private fun parseRels(bytes: ByteArray): Map<String, String> {
        val doc = parseDom(bytes)
        val relNodes = doc.getElementsByTagName("Relationship")
        val out = HashMap<String, String>()
        for (i in 0 until relNodes.length) {
            val el = relNodes.item(i) as? Element ?: continue
            val id = el.getAttribute("Id")
            val target = el.getAttribute("Target").trimStart('/').replace('\\', '/')
            if (id.isNotBlank() && target.isNotBlank()) {
                val resolved = if (target.startsWith("xl/", ignoreCase = true)) target else "xl/$target"
                out[id] = resolved.lowercase(Locale.US)
            }
        }
        return out
    }

    private fun parseSheetRefs(bytes: ByteArray, rels: Map<String, String>): List<Pair<String, String>> {
        val doc = parseDom(bytes)
        val nodes = doc.getElementsByTagName("sheet")
        val out = ArrayList<Pair<String, String>>()
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as? Element ?: continue
            val name = el.getAttribute("name").trim()
            val rid = el.getAttribute("r:id").ifBlank { el.getAttribute("id") }
            val path = rels[rid] ?: "xl/worksheets/sheet${i + 1}.xml"
            if (name.isNotBlank()) out.add(name to path)
        }
        return out
    }

    private fun parseSheetRowsAndMerges(
        bytes: ByteArray,
        shared: List<String>
    ): Pair<Map<Int, MutableMap<Int, String>>, List<MergeRange>> {
        val doc = parseDom(bytes)
        val rowMap = sortedMapOf<Int, MutableMap<Int, String>>()
        val merges = ArrayList<MergeRange>()

        val mergeNodes = doc.getElementsByTagName("mergeCell")
        for (i in 0 until mergeNodes.length) {
            val el = mergeNodes.item(i) as? Element ?: continue
            parseMergeRange(el.getAttribute("ref"))?.let { merges.add(it) }
        }

        val rowNodes = doc.getElementsByTagName("row")
        for (i in 0 until rowNodes.length) {
            val rowEl = rowNodes.item(i) as? Element ?: continue
            val fallbackRowNum = rowEl.getAttribute("r").toIntOrNull() ?: (i + 1)
            val cNodes = rowEl.getElementsByTagName("c")
            for (j in 0 until cNodes.length) {
                val cEl = cNodes.item(j) as? Element ?: continue
                val ref = cEl.getAttribute("r")
                val parsed = parseCellRef(ref)
                val rowNum = parsed?.first ?: fallbackRowNum
                val colIdx = parsed?.second ?: j
                val type = cEl.getAttribute("t")

                val value = if (type == "inlineStr") {
                    val tList = cEl.getElementsByTagName("t")
                    buildString {
                        for (k in 0 until tList.length) append(tList.item(k).textContent.orEmpty())
                    }.let(::clean)
                } else {
                    val vEl = cEl.getElementsByTagName("v").item(0)
                    val raw = vEl?.textContent.orEmpty()
                    if (type == "s") {
                        raw.toIntOrNull()?.let { shared.getOrNull(it) }.orEmpty()
                    } else clean(raw)
                }

                if (value.isNotBlank()) {
                    rowMap.getOrPut(rowNum) { sortedMapOf() }[colIdx] = value
                }
            }
        }
        return rowMap to merges
    }

    private fun buildSheetContent(
        name: String,
        rowMap: Map<Int, Map<Int, String>>,
        merges: List<MergeRange>
    ): XlsxSheetContent {
        val allRowsSorted = rowMap.entries.map { (_, cols) ->
            val maxC = cols.keys.maxOrNull() ?: 0
            (0..maxC).map { c -> cols[c].orEmpty() }
        }
        val subtitle = allRowsSorted.take(4)
            .mapNotNull { r -> r.drop(1).firstOrNull { it.isNotBlank() && !it.startsWith("-") } }
            .distinct()
            .joinToString(" · ")

        val timeRowEntry = rowMap.entries.firstOrNull { (_, cols) ->
            val first = cols[0].orEmpty()
            first.contains("TIME", ignoreCase = true) ||
                first.contains("TIMING", ignoreCase = true) ||
                cols.values.count {
                    it.contains("8.30") || it.contains("8:30") ||
                        it.contains("9.30") || it.contains("9:30") ||
                        it.contains("10.30") || it.contains("10:30")
                } >= 2
        }
        val periodRowEntry = rowMap.entries.firstOrNull { (_, cols) ->
            cols[0]?.contains("PERIOD", ignoreCase = true) == true ||
                cols.values.count { it in setOf("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX") } >= 3
        }

        if (timeRowEntry == null) {
            return XlsxSheetContent(
                name = name,
                subtitle = subtitle,
                daySchedules = emptyList(),
                fallbackRows = allRowsSorted.map { r -> r.filter { it.isNotBlank() } }.filter { it.isNotEmpty() }
            )
        }

        val timeRowNum = timeRowEntry.key
        val timeCols = timeRowEntry.value
        val periodCols = periodRowEntry?.value.orEmpty()
        val maxCol = maxOf(timeCols.keys.maxOrNull() ?: 0, periodCols.keys.maxOrNull() ?: 0)

        val rowToBlockStart = HashMap<Int, Int>()
        merges.filter { it.r1 > timeRowNum && it.r2 > it.r1 && it.c1 == 0 }.forEach { m ->
            val start = (m.r1..m.r2).minOfOrNull { rowToBlockStart[it] ?: m.r1 } ?: m.r1
            for (r in m.r1..m.r2) rowToBlockStart[r] = start
        }

        val daysOrder = listOf("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY")
        val rawDayRows = ArrayList<Pair<Int, String>>()
        rowMap.entries.filter { it.key > timeRowNum }.forEach { (rNum, cols) ->
            val first = normalizeDayName(cols[0].orEmpty())
            val d = daysOrder.firstOrNull { first.startsWith(it.take(3)) && first.contains("DAY") }
            if (d != null) {
                rawDayRows.add(rNum to d)
            }
        }

        // Handle centered multi-row day sheets lacking explicit col-A merges (e.g. BCOM HONS):
        // Monday is placed on the middle row of a 3-row block (r7, [r8 MONDAY], r9; r10, [r11 TUESDAY], r12).
        val unmergedCenteredShift = if (rawDayRows.size >= 2) {
            val firstDay = rawDayRows[0].first
            val secondDay = rawDayRows[1].first
            val noColAMerge = !rowToBlockStart.containsKey(firstDay) && !rowToBlockStart.containsKey(secondDay)
            val stride = secondDay - firstDay
            val rowAboveFirstBlank = rowMap[firstDay - 1]?.get(0).isNullOrBlank()
            noColAMerge && stride >= 3 && (firstDay - timeRowNum) >= 2 && rowAboveFirstBlank
        } else false

        val dayPositions = rawDayRows.map { (rNum, d) ->
            val blockStart = rowToBlockStart[rNum] ?: if (unmergedCenteredShift) rNum - 1 else rNum
            blockStart to d
        }

        val lastDayStart = dayPositions.lastOrNull()?.first ?: timeRowNum
        var footerStartRow = rowMap.keys.maxOrNull()?.plus(1) ?: (lastDayStart + 4)
        val legendParts = ArrayList<String>()
        for (rNum in (lastDayStart + 1)..(rowMap.keys.maxOrNull() ?: lastDayStart)) {
            val cols = rowMap[rNum] ?: continue
            val col0 = cols[0].orEmpty()
            val isWideColAMerge = merges.any { it.r1 == rNum && it.c1 == 0 && it.c2 >= 4 }
            val isLegendPrefix = Regex("^(?:Note|Abbreviations|[A-Z]{2,5}\\s*:)", RegexOption.IGNORE_CASE)
                .containsMatchIn(col0)
            if (isWideColAMerge || isLegendPrefix) {
                if (rNum < footerStartRow) footerStartRow = rNum
                cols.values.filter { it.isNotBlank() }.forEach { legendParts.add(it) }
            }
        }

        val colMergeSpan = HashMap<Pair<Int, Int>, Int>()
        merges.filter { it.c2 > it.c1 }.forEach { m ->
            colMergeSpan[m.r1 to m.c1] = m.c2
        }

        val daySchedules = ArrayList<XlsxDaySchedule>()
        dayPositions.forEachIndexed { idx, (startRow, dayUpper) ->
            val blockMinRow = minOf(startRow, if (idx == 0) timeRowNum + 1 else startRow)
            val nextStartRow = dayPositions.getOrNull(idx + 1)?.first ?: footerStartRow

            val bucket = sortedMapOf<Int, MutableList<String>>()
            for (r in blockMinRow until nextStartRow) {
                val cols = rowMap[r] ?: continue
                cols.forEach { (col, text) ->
                    if (col >= 1 && text.isNotBlank()) {
                        val endCol = colMergeSpan[r to col] ?: col
                        val endTimeLabel = timeCols[endCol].orEmpty()
                        val suffix = if (endCol > col && endTimeLabel.isNotBlank()) {
                            val parts = endTimeLabel.split(Regex("[-–—]|\\bto\\b", RegexOption.IGNORE_CASE))
                            val endPart = parts.lastOrNull()?.trim().orEmpty()
                            if (endPart.isNotBlank()) " [until $endPart]" else ""
                        } else ""
                        bucket.getOrPut(col) { ArrayList() }.add(text + suffix)
                    }
                }
            }

            val entries = ArrayList<XlsxPeriodCell>()
            for (col in 1..maxCol) {
                val lines = bucket[col].orEmpty().distinct()
                val time = timeCols[col].orEmpty()
                val rawPeriod = periodCols[col].orEmpty()
                val cleanPeriod = rawPeriod
                    .replace(Regex("[/\\s]*\\d{1,2}[:.]\\d{2}.*"), "")
                    .trim()
                if (lines.isNotEmpty() && (time.isNotBlank() || cleanPeriod.isNotBlank())) {
                    entries.add(
                        XlsxPeriodCell(
                            periodLabel = cleanPeriod.ifBlank { "Slot $col" },
                            // One cell is one class: an embedded newline is spacing the sheet's
                            // author used to fit the text, not a boundary between two classes.
                            timeLabel = time.ifBlank { rawPeriod }.replace(Regex("\\s*\\n\\s*"), " "),
                            // One cell is one class. An embedded newline is the author fitting the
                            // text into the cell, not a boundary between two classes, so it becomes
                            // a space here and the cell is never split by it later.
                            details = lines.joinToString(" ").replace(Regex("\\s{2,}"), " ").trim()
                        )
                    )
                }
            }
            if (entries.isNotEmpty()) {
                daySchedules.add(XlsxDaySchedule(prettyDay(dayUpper), entries))
            }
        }

        val combinedSubtitle = (listOf(subtitle) + legendParts).filter { it.isNotBlank() }.distinct().joinToString(" · ")
        return XlsxSheetContent(
            name = name,
            subtitle = combinedSubtitle,
            daySchedules = daySchedules,
            fallbackRows = allRowsSorted.map { r -> r.filter { it.isNotBlank() } }.filter { it.isNotEmpty() }
        )
    }

    private fun parseCellRef(ref: String): Pair<Int, Int>? {
        val m = Regex("^([A-Za-z]+)(\\d+)$").matchEntire(ref.trim()) ?: return null
        val colLetters = m.groupValues[1].uppercase(Locale.US)
        val rowNum = m.groupValues[2].toIntOrNull() ?: return null
        var col = 0
        for (ch in colLetters) {
            col = col * 26 + (ch - 'A' + 1)
        }
        return rowNum to (col - 1)
    }

    private fun parseMergeRange(ref: String): MergeRange? {
        val parts = ref.split(':')
        if (parts.size != 2) return null
        val a = parseCellRef(parts[0]) ?: return null
        val b = parseCellRef(parts[1]) ?: return null
        return MergeRange(minOf(a.first, b.first), minOf(a.second, b.second), maxOf(a.first, b.first), maxOf(a.second, b.second))
    }

    private fun normalizeDayName(raw: String): String {
        val u = clean(raw).uppercase(Locale.US)
        return when {
            u.startsWith("MON") -> "MONDAY"
            u.startsWith("TUE") -> "TUESDAY"
            u.startsWith("WED") -> "WEDNESDAY"
            u.startsWith("THU") -> "THURSDAY"
            u.startsWith("FRI") -> "FRIDAY"
            u.startsWith("SAT") -> "SATURDAY"
            else -> u
        }
    }

    private fun prettyDay(upper: String): String =
        upper.lowercase(Locale.US).replaceFirstChar { it.uppercase(Locale.US) }

    private fun clean(s: String): String =
        s.replace('\u00a0', ' ').replace(Regex("\\s+"), " ").trim()
}
