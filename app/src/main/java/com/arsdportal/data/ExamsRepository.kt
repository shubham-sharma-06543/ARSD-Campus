package com.arsdportal.data

import android.content.Context
import com.arsdportal.core.NetworkClient
import com.arsdportal.core.SemesterText
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.io.ByteArrayInputStream
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Dynamically discovers DU UG examination date sheets from https://exam.du.ac.in/exam/
 * (with fallback to misc.exam.du.ac.in), prioritizes revised/updated sheets matching
 * the student's course, and extracts exam dates for registered 10-digit paper codes.
 */
object ExamsRepository {

    const val EXAM_PORTAL_INDEX = "https://exam.du.ac.in/exam/"
    /**
     * The university publishes one folder per season, named for the season and the year
     * (nd for November-December, mj for May-June). Worked out from today's date so the
     * fallback does not expire with the session it was written for.
     */
    fun seasonFolders(now: java.util.Calendar = java.util.Calendar.getInstance()): List<String> {
        val yy = now.get(java.util.Calendar.YEAR) % 100
        val month = now.get(java.util.Calendar.MONTH) + 1
        // January and February belong to the winter sitting of the year before: the "nd26" folder is
        // the December 2026 sitting, and on 1 January 2027 it is still that sitting's exams. Building
        // "nd27" for those two months pointed the app at a folder that does not exist yet, while
        // seasonLabel called the same sitting December 2026 - the two disagreed for two months a year.
        val folder = when {
            month >= 9 -> "nd$yy"
            month <= 2 -> "nd${yy - 1}"
            else -> "mj$yy"
        }
        // One folder, the current season's. The older seasons used to be tried as fallbacks, and all
        // of them answer 404 now: a fallback that cannot answer is a slower way to fail, and it also
        // let a past season's sheet be read as if it were this one's.
        return listOf("https://misc.exam.du.ac.in/datesheet$folder/")
    }

    /**
     * The season the list is for, in words, so the screen can say it once.
     *
     * The folder name carries it - nd26 is the November-December sitting of 2026, mj26 the May-June
     * one - and a student should not have to read a folder name to know which sitting he is looking at.
     */
    fun seasonLabel(now: java.util.Calendar = java.util.Calendar.getInstance()): String {
        val yy = now.get(java.util.Calendar.YEAR) % 100
        val month = now.get(java.util.Calendar.MONTH) + 1
        val winter = month >= 9 || month <= 2
        val year = if (month >= 9) 2000 + yy else if (month <= 2) 1999 + yy else 2000 + yy
        return if (winter) "December $year" else "May-June $year"
    }

    val FALLBACK_INDEX: String get() = seasonFolders().first()
    val FALLBACK_PG_INDEX: String get() = seasonFolders().first() + "pg/"
    /**
     * How long a date sheet is trusted before the app reads it again. A date sheet changes a few
     * times a term, so twelve hours was waste: every refresh and every background sync fetched it
     * again. Three days keeps it current without the repeat.
     */
    const val CACHE_TTL_MILLIS = 3 * 24 * 60 * 60 * 1000L

    // A paper code is a run of digits. The university prints eight or ten for most programmes,
    // and shorter ones for older and certificate courses, so the window is wide rather than
    // exact. Six is the floor because four digits is a year, and every date sheet is full of
    // those.
    private const val PAPER_CODE_MIN = 6
    private const val PAPER_CODE_MAX = 12

    private const val MAX_SHEET_BYTES = 25_000_000
    // Every Regular date sheet the university publishes for the sitting is scanned, not only the
    // ones that name the student's programme: a paper code can sit in another programme's sheet.
    // The bytes are cached on the phone after the first pass, so the cost is paid once.
    // The university's live folder holds 41 sheets totalling about 70.5 MB, so a first read could
    // pull the lot. This is a ceiling for one refresh, not a target: a sheet over what is left is
    // skipped and named rather than fetched. With the text cached, only the first read pays bytes.
    internal const val MAX_TOTAL_BYTES = 45_000_000
    // A real sheet parses in well under a second. These are ceilings for a file built to be slow:
    // one sheet may hold the read for twenty seconds, the whole read for three minutes, and what
    // did not fit is named on the screen.
    internal const val MAX_SHEET_PARSE_MILLIS = 20_000L
    internal const val MAX_READ_MILLIS = 180_000L
    private val ist: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")
    private val http = NetworkClient()
    @Volatile private var cacheStore: SecureStore? = null

    @Synchronized
    fun init(context: Context) {
        runCatching { PDFBoxResourceLoader.init(context.applicationContext) }
        if (cacheStore == null) {
            cacheStore = runCatching { SecureStore(context.applicationContext) }.getOrNull()
        }
    }

    suspend fun read(
        course: String,
        papers: Map<String, String>,
        forceRefresh: Boolean = false,
        // His own semester, as the portal states it. The university prints one paper code for
        // several semesters, so a sitting can only be his if the semester agrees.
        semester: String = "",
        // The category the portal gives each paper - AEC, SEC, VAC, GE, DSE - keyed by code. Hindi
        // is published on both the AEC and the GE sheet, and this is what decides which is his.
        categories: Map<String, String> = emptyMap()
    ): ExamResult = withContext(Dispatchers.IO) {
        val normalizedPapers = LinkedHashMap<String, String>()
        val unusableCodes = ArrayList<String>()
        papers.forEach { (rawCode, name) ->
            val digits = cleanPaperCodeDigits(rawCode)
            if (digits.length in PAPER_CODE_MIN..PAPER_CODE_MAX) {
                if (!normalizedPapers.containsKey(digits)) normalizedPapers[digits] = name
            } else {
                // Not a code the sheets can print, so this paper can never be matched. It used
                // to be dropped here without a word, and the screen showed nothing for the
                // paper rather than saying why.
                unusableCodes.add(name.ifBlank { rawCode.trim() }.ifBlank { "an unnamed paper" })
            }
        }
        val targets = normalizedPapers.keys.toList()
        val hisSemester = arabicSemester(semester)
        // The CBCS sheets carry the eight-digit codes and the NEP sheets the longer ones. A
        // course whose codes are all eight digits is a CBCS course; one with a mix still
        // prefers the CBCS sheets when most of its codes are eight digits, where before any
        // odd code in the list sent it to the NEP sheets.
        val preferCbcs = targets.isNotEmpty() && targets.count { it.length == 8 } * 2 >= targets.size
        val indexUrl = discoverActiveDatesheetIndex(course)
        val html = runCatching {
            http.get(indexUrl, retries = 2, hostGuard = ExamHosts::allows).body
        }.getOrNull()
            ?: return@withContext ExamResult(
                sourceIndexUrl = indexUrl,
                problem = "Could not reach the Delhi University date sheet page."
            )

        val doc = Jsoup.parse(html, indexUrl)
        val candidates = rankCandidates(doc, indexUrl, course, preferCbcs = preferCbcs)
        val browsableSheets = discoverAllSheets(doc, indexUrl)
        if (candidates.isEmpty() && browsableSheets.isEmpty()) {
            return@withContext ExamResult(
                allSheets = browsableSheets,
                sourceIndexUrl = indexUrl,
                fetchedAt = System.currentTimeMillis(),
                problem = "No date sheet PDFs were found on the university index."
            )
        }

        val ranked = if (candidates.isNotEmpty()) candidates else {
            browsableSheets.take(4).map { SheetCandidate(it.label, it.url, 10) }
        }
        // The course sheet cannot hold an elective paper. AEC, SEC, VAC, GE and DSE papers are
        // published as their own sheets under the same folder, and a student holding one of them
        // was told nothing because that sheet was never fetched. They are appended after the
        // ranked course sheets, from the page's own link list rather than a list of categories
        // baked in here.
        val electiveSheets = browsableSheets
            .filter { isElectiveSheetLabel(it.label) }
            .filterNot { link -> ranked.any { it.url == link.url } }
            .map { SheetCandidate(it.label, it.url, 0) }
        val scanList = ranked + electiveSheets

        val found = LinkedHashMap<String, ExamEntry>()
        val catalog = LinkedHashMap<String, ExamEntry>()
        val read = ArrayList<String>()
        val skipped = ArrayList<String>()
        val garbled = ArrayList<String>()
        val noTime = ArrayList<ExamNoTimePaper>()
        val versions = ArrayList<SheetVersion>()
        val excludedNonRegular = ArrayList<String>()
        var total = 0
        val readStartedAt = System.currentTimeMillis()

        for (sheet in scanList) {
            if (targets.isNotEmpty() && found.keys.containsAll(targets)) break
            if (total >= MAX_TOTAL_BYTES) {
                skipped.add(sheet.label)
                continue
            }
            // The whole read has a budget too, so one slow sheet cannot leave the screen waiting
            // with no end. What is left unread is named, not silently missing.
            if (System.currentTimeMillis() - readStartedAt > MAX_READ_MILLIS) {
                skipped.add(sheet.label)
                continue
            }
            val key = cacheKey(sheet.url)
            // The cache holds the sheet's text, not its PDF. The PDF is the part that did not fit -
            // the 17.3 MB elective sheet was over the per-document cache limit, so it was downloaded
            // and parsed again on every refresh - while its text is a fraction of that and skips the
            // parse as well.
            val cachedText = if (!forceRefresh) cacheStore?.loadCachedSheetText(key) else null
            val text = if (!cachedText.isNullOrBlank()) {
                cachedText
            } else {
                val bytes = runCatching {
                    http.getBytes(sheet.url, MAX_SHEET_BYTES, retries = 2, hostGuard = ExamHosts::allows)
                }.getOrNull()
                if (bytes == null) {
                    skipped.add(sheet.label)
                    continue
                }
                total += bytes.size
                val fresh = runCatching { textOf(bytes) }.getOrNull()
                if (fresh.isNullOrBlank()) {
                    skipped.add(sheet.label)
                    continue
                }
                cacheStore?.saveCachedSheetText(key, fresh)
                fresh
            }
            read.add(sheet.label)
            // A sheet whose headings came out garbled is still read: its dates and codes are real.
            // It is named on the screen so the gap in its headings is not mistaken for a gap in the
            // university's sheet.
            if (headingsLookGarbled(text)) garbled.add(sheet.label)
            // Which sheet, and which version of it. Read from the file itself: the print stamp, and
            // the date prefix the university puts on a reissued file.
            versions.add(
                SheetVersion(
                    label = sheet.label,
                    printedOn = printedStampOf(text),
                    fileDated = fileDateOf(sheet.url)
                )
            )

            // Both parse calls sit inside the same guard as the read. A file that gets this far can
            // still be shaped so the parser throws, and an unguarded throw here ended the whole
            // refresh - with the bytes cached, so the next refresh ended the same way. A sheet that
            // fails to parse is a skipped sheet, named on the screen, not a dead app.
            val sheetDeadline = minOf(
                System.currentTimeMillis() + MAX_SHEET_PARSE_MILLIS,
                readStartedAt + MAX_READ_MILLIS
            )
            var parsedCleanly = true
            val sheetNoTimeCodes = ArrayList<String>()
            val parsedRows = if (targets.isNotEmpty()) {
                val rows = runCatching {
                    parsePdfText(
                        text, sheet.label, sheet.url, targets, hisSemester, normalizedPapers,
                        excludedNonRegular = excludedNonRegular,
                        noTimeCodes = sheetNoTimeCodes,
                        deadlineAtMillis = sheetDeadline
                    )
                }
                if (rows.isFailure) parsedCleanly = false
                rows.getOrElse { emptyList() }
            } else emptyList()
            val catalogRows = if (catalog.size < 450) {
                val rows = runCatching {
                    extractCatalogEntries(text, sheet.label, sheet.url, maxRows = 450 - catalog.size)
                }
                if (rows.isFailure) parsedCleanly = false
                rows.getOrElse { emptyList() }
            } else emptyList()
            // A parse that ran out of its budget is not a clean read, even when it returned: what
            // came back is a fraction of the sheet, and half a date sheet is worse than a named
            // sheet the student can open himself.
            if (System.currentTimeMillis() > sheetDeadline) parsedCleanly = false
            if (parsedCleanly) {
                // A code dropped for a blank time on this sheet, unless the same sheet gave it a
                // sitting on another date. Collected with the sheet it came from, so the reason can
                // name both the paper and the file.
                for (code in sheetNoTimeCodes.distinct()) {
                    if (parsedRows.none { digitsOnly(it.code) == digitsOnly(code) }) {
                        noTime.add(ExamNoTimePaper(code, sheet.label))
                    }
                }
                for (e in parsedRows) {
                    // Keyed by paper and date: the same paper really does sit on more than one
                    // date in these sheets, and keeping only the first hid the right one.
                    val key = "${e.code}|${e.dateText}"
                    if (!found.containsKey(key)) found[key] = e
                }
                for (row in catalogRows) {
                    val key = "${row.code}|${row.dateText}"
                    if (!catalog.containsKey(key)) catalog[key] = row
                }
            } else {
                read.remove(sheet.label)
                if (sheet.label !in skipped) skipped.add(sheet.label)
            }
        }

        // Exact digit normalization fallback (never borrow another paper's date by name)
        // found is keyed "code|date", so asking whether it contains a bare code never matched and
        // this fallback never ran.
        val foundCodes = found.values.map { digitsOnly(it.code) }.toSet()
        val missingTargets = targets.filter { digitsOnly(it) !in foundCodes }
        if (missingTargets.isNotEmpty() && catalog.isNotEmpty()) {
            val byCode = catalog.values
                .filter { it.code.isNotBlank() }
                .groupBy { digitsOnly(it.code) }
            for (code in missingTargets) {
                val same = byCode[digitsOnly(code)]?.firstOrNull() ?: continue
                // Keyed the way every other row in this map is keyed. A bare code was written
                // here, which left one map with two key shapes; anything that asks this map
                // whether it holds a code (the early break above) then gets a different answer
                // depending on which path the row came in by.
                found["$code|${same.dateText}"] = same.copy(
                    code = code,
                    paperName = normalizedPapers[code]?.ifBlank { same.paperName } ?: same.paperName
                )
            }
        }

        val resolved = found.values
            .map { it.copy(paperName = normalizedPapers[it.code]?.ifBlank { it.paperName } ?: it.paperName) }

        // One code can sit on two sheets: Hindi is published for AEC and for GE. Where the portal
        // names the paper's category, only the sheet of that category is his. Where it does not,
        // both are kept and each row carries its sheet's name, so nothing is picked silently.
        val entries = resolved
            .groupBy { digitsOnly(it.code) }
            .flatMap { (code, rows) ->
                val wanted = categories[code]?.let { categoryOfSheet(it) }.orEmpty()
                if (wanted.isBlank() || rows.size == 1) rows
                else {
                    val preferred = rows.filter { categoryOfSheet(it.sheet) == wanted }
                    if (preferred.isNotEmpty()) preferred else rows
                }
            }
            .sortedBy { if (it.whenMillis == 0L) Long.MAX_VALUE else it.whenMillis }

        // A paper that found its sitting on another sheet, or in the catalog fallback above, is not
        // short of anything, so it is not named as having no printed time.
        val sittingCodes = found.values.map { digitsOnly(it.code) }.toSet()
        val noTimePapers = noTime.filter { digitsOnly(it.paperCode) !in sittingCodes }

        val problem = when {
            entries.isNotEmpty() -> ""
            targets.isEmpty() && unusableCodes.isNotEmpty() ->
                "The paper codes on your portal are not the shape the university's date sheets print, so no date can be found for: ${unusableCodes.joinToString(", ")}. The college's own sheets are below."
            targets.isEmpty() && catalog.isNotEmpty() ->
                "No paper codes found on your portal yet — search the extracted schedule below."
            targets.isEmpty() ->
                "No paper codes found on your portal yet — browse official date sheets below."
            read.isEmpty() -> "Date sheet PDFs could not be downloaded or read right now."
            skipped.isNotEmpty() -> "Some date sheet PDFs could not be read; search or open sheets below."
            else -> "Your paper codes were not found in the scanned sheets; try searching below."
        }

        // `found` is keyed "code|date" and a paper can sit on more than one date, so a bare code
        // is never a key in it. Asking it here returned every target every time, and the screen
        // drew "No exam date has been published for this paper yet" for papers whose date was in
        // the list right above it.
        val missing = missingPapers(targets, found.values)

        ExamResult(
            entries = entries,
            missing = missing,
            unusableCodes = unusableCodes,
            sheetsRead = read,
            skippedSheets = skipped,
            noTimePapers = noTimePapers,
            garbledSheets = garbled,
            sheetVersions = versions,
            seasonLabel = seasonLabel(),
            excludedNonRegular = excludedNonRegular.size,
            allSheets = browsableSheets,
            catalog = catalog.values.sortedBy { if (it.whenMillis == 0L) Long.MAX_VALUE else it.whenMillis },
            sourceIndexUrl = indexUrl,
            fetchedAt = System.currentTimeMillis(),
            problem = problem
        )
    }

    internal fun discoverActiveDatesheetIndex(course: String = ""): String {
        val wantPg = isPostgraduateCourse(course)
        val html = runCatching {
            http.get(EXAM_PORTAL_INDEX, retries = 2, hostGuard = ExamHosts::allows).body
        }.getOrNull()
        if (html != null) {
            val doc = Jsoup.parse(html, EXAM_PORTAL_INDEX)
            val candidateIndexes = doc.select("a[href]")
                .mapNotNull { a ->
                    val href = a.attr("href").trim()
                    val resolved = runCatching { URL(URL(EXAM_PORTAL_INDEX), encodePath(href)).toString() }.getOrNull()
                        ?: return@mapNotNull null
                    val lower = resolved.lowercase(Locale.US)
                    if (!lower.startsWith("https://")) return@mapNotNull null
                    // A link off the university's hosts is not an index, however it is named.
                    if (!ExamHosts.allows(resolved)) return@mapNotNull null
                    if (!lower.contains("datesheet")) return@mapNotNull null
                    if (lower.contains(".pdf") || lower.contains(".html") || lower.contains(".php") || lower.contains("spc")) return@mapNotNull null
                    val isPgLink = lower.contains("/pg")
                    if (isPgLink != wantPg) return@mapNotNull null
                    val score = indexSessionScore(lower)
                    resolved to score
                }
                .distinctBy { it.first }
                .sortedByDescending { it.second }
            candidateIndexes.firstOrNull()?.first?.let { return it }
        }
        val seasonCandidates = seasonFolders().map { if (wantPg) "${it}pg/" else it }
        for (url in seasonCandidates) {
            if (!ExamHosts.allows(url)) continue
            if (runCatching {
                    http.get(url, retries = 0, hostGuard = ExamHosts::allows).code in 200..299
                }.getOrDefault(false)
            ) {
                return url
            }
        }
        return if (wantPg) FALLBACK_PG_INDEX else FALLBACK_INDEX
    }

    /** The portal prints the semester as a Roman numeral; the sheets print it as a number. */
    internal enum class NameVerdict {
        SAME,
        DIFFERENT,
        /** One side names no paper at all, so there is nothing to check the row against. */
        UNKNOWN,
        /**
         * The two names are written in different scripts: the portal transliterates a Hindi paper
         * into Latin letters while the sheet prints it in Devanagari. The names cannot be compared,
         * which is not the same news as a different name.
         */
        UNVERIFIABLE
    }

    private fun nameWords(raw: String): List<String> =
        raw.lowercase(Locale.US).map { if (it.isLetterOrDigit()) it else ' ' }
            .joinToString("").split(' ').filter { it.isNotBlank() }

    /**
     * Whether the name printed on a sheet row is the paper the portal names for that code. Case,
     * spacing, punctuation and a name broken across a line wrap are the same paper. A different
     * name is not, and neither side is thrown away on that account.
     */
    internal fun samePaperName(rowName: String, portalName: String): NameVerdict {
        val a = nameWords(rowName)
        val b = nameWords(portalName)
        if (a.isEmpty() || b.isEmpty()) return NameVerdict.UNKNOWN
        if (a == b) return NameVerdict.SAME
        // A paper the portal transliterates and the sheet prints in Devanagari cannot be compared
        // by its words at all, so the row is neither confirmed nor rejected on the name.
        // Any non-Latin script, not only Devanagari: Sanskrit and Hindi are printed in Devanagari,
        // Punjabi in Gurmukhi, Urdu in Arabic script, and the portal names the same paper in
        // English. Two different scripts cannot be compared by their words at all.
        if (nonLatinRe.containsMatchIn(rowName) != nonLatinRe.containsMatchIn(portalName)) {
            return NameVerdict.UNVERIFIABLE
        }
        // A name broken by a line wrap or cut short is the same paper: it is a prefix of the
        // other one. A name that merely shares some words with it is not.
        val (short, long) = if (a.size <= b.size) a to b else b to a
        if (long.subList(0, short.size) == short) return NameVerdict.SAME
        if (short.size >= 2 && long.containsAll(short)) return NameVerdict.SAME
        // The portal misspells its own paper names ("INSTITUTAION" for "INSTITUTION"). One word
        // that differs by a letter or two, in names of the same length, is a spelling of the same
        // paper. Two different words, or a different word count, is a different paper.
        if (a.size == b.size) {
            val differing = a.indices.filter { a[it] != b[it] }
            if (differing.size == 1) {
                val x = a[differing[0]]
                val y = b[differing[0]]
                if (x.length >= 5 && y.length >= 5 && editDistance(x, y) <= 2) return NameVerdict.SAME
            }
        }
        // The sheet prints a subject column and the semester before the paper name, and a long
        // name wraps onto the next line, so the row's own words are the name's beginning with
        // something in front of it. Find where the portal's name starts in the row and compare
        // from there, allowing one misspelled word. A row that stops early because of a line wrap
        // is still the same paper; a row that disagrees on a word is not.
        val start = a.indexOfFirst { word ->
            word == b.first() || (word.length >= 5 && editDistance(word, b.first()) <= 2)
        }
        if (start >= 0) {
            var i = start
            var j = 0
            var agrees = true
            while (j < b.size && i < a.size) {
                val x = a[i]
                val y = b[j]
                val match = x == y || (x.length >= 5 && y.length >= 5 && editDistance(x, y) <= 2)
                if (!match) {
                    agrees = false
                    break
                }
                i++
                j++
            }
            if (agrees) return NameVerdict.SAME
        }
        return NameVerdict.DIFFERENT
    }

    private val nonLatinRe = Regex("[^\\p{ASCII}]")

    /**
     * Whether a row whose paper name cannot be compared across scripts may still be shown, on its
     * code, semester and printed time alone. His Hindi AEC paper is the case: the portal prints
     * "HINDI OPCHARIK LEKHAN - HINDI-B" and the sheet prints the same code in Devanagari, so the
     * names cannot be checked against each other. It is a switch rather than a rule because the
     * owner decides the trade, and the rest of the fail-closed rule does not move either way.
     */

    private fun editDistance(x: String, y: String): Int {
        var prev = IntArray(y.length + 1) { it }
        var cur = IntArray(y.length + 1)
        for (i in 1..x.length) {
            cur[0] = i
            for (j in 1..y.length) {
                val cost = if (x[i - 1] == y[j - 1]) 0 else 1
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + cost)
            }
            val t = prev; prev = cur; cur = t
        }
        return prev[y.length]
    }

    /**
     * The semester the portal states, as the digits the sheets print.
     *
     * This used to be its own reader that accepted only a bare numeral or a bare roman
     * numeral, while the timetable read the same field with a parser that understood
     * "Semester V". The two now share one reader, so a portal printing "Semester V" reads as
     * 5 in both places instead of as nothing here.
     */
    internal fun arabicSemester(raw: String): String = SemesterText.arabic(raw)

    internal fun isPostgraduateCourse(course: String): Boolean {
        val c = course.trim().uppercase(Locale.US)
        return c.startsWith("M.A") || c.startsWith("M.SC") || c.startsWith("M.COM") ||
            c.startsWith("MA ") || c.startsWith("MSC ") || c.startsWith("MCOM ") ||
            c.contains("MASTER")
    }

    internal fun indexSessionScore(url: String): Int {
        val m = Regex("datesheet(mj|nd)(\\d{2})", RegexOption.IGNORE_CASE).find(url) ?: return 0
        val term = m.groupValues[1].lowercase(Locale.US)
        val yy = m.groupValues[2].toIntOrNull() ?: 0
        val termScore = if (term == "nd") 2 else 1
        var score = yy * 10 + termScore
        if (url.contains("misc.exam.du.ac.in")) score += 5
        if (url.endsWith("/")) score += 2
        return score
    }

    data class SheetCandidate(val label: String, val url: String, val score: Int)

    private val solWordRe = Regex("\\bsol\\b", RegexOption.IGNORE_CASE)
    private val ncwebWordRe = Regex("\\bncweb\\b", RegexOption.IGNORE_CASE)

    private fun isExcludedDistanceLabel(label: String): Boolean =
        solWordRe.containsMatchIn(label) || ncwebWordRe.containsMatchIn(label)

    private inline fun collectSheetLinks(
        doc: Document,
        baseUrl: String,
        crossinline onLink: (label: String, path: String, url: String) -> Unit
    ) {
        val seen = HashSet<String>()
        for (a in doc.select("a[href]")) {
            val href = a.attr("href").trim()
            if (!href.substringBefore('#').substringBefore('?').lowercase(Locale.US).endsWith(".pdf")) continue
            val path = href.replace('\\', '/')
            val label = extractSheetLabel(a.text(), path)
            val encoded = encodePath(path)
            val url = runCatching { URL(URL(baseUrl), encoded).toString() }.getOrNull() ?: continue
            if (!url.startsWith("https://", ignoreCase = true)) continue
            // The page can link anywhere. A sheet is only ever read from the university's own
            // hosts, so a link to anyone else's PDF is dropped here, before it can be fetched,
            // cached or shown as an exam date.
            if (!ExamHosts.allows(url)) continue
            if (!seen.add(url)) continue
            onLink(label, path, url)
        }
    }

    internal fun discoverAllSheets(doc: Document, baseUrl: String): List<ExamSheetLink> {
        val out = ArrayList<ExamSheetLink>()
        collectSheetLinks(doc, baseUrl) { label, _, url ->
            if (!isExcludedDistanceLabel(label)) {
                out.add(ExamSheetLink(label = label, url = url))
            }
        }
        return out
    }

    internal fun extractSheetLabel(anchorText: String, path: String): String {
        val fileLabel = path.substringBefore('?').substringAfterLast('/')
            .substringBeforeLast('.')
            .replace(Regex("\\s+"), " ")
            .trim()
        val textClean = anchorText.replace("↗", "").replace(Regex("\\s+"), " ").trim()
        if (textClean.isBlank() ||
            textClean.equals("View datesheet", ignoreCase = true) ||
            textClean.equals("View", ignoreCase = true) ||
            textClean.equals("Download", ignoreCase = true) ||
            textClean.equals("Click here", ignoreCase = true)
        ) {
            return fileLabel.ifBlank { textClean }
        }
        return if (fileLabel.isNotBlank() && !textClean.contains(fileLabel.take(10), ignoreCase = true)) {
            fileLabel
        } else textClean
    }

    internal fun rankCandidates(
        doc: Document,
        baseUrl: String,
        course: String,
        preferCbcs: Boolean = false
    ): List<SheetCandidate> {
        val out = ArrayList<SheetCandidate>()
        val rest = ArrayList<SheetCandidate>()
        collectSheetLinks(doc, baseUrl) { label, path, url ->
            val score = scoreSheet(label, course, path, preferCbcs)
            if (score > 0) {
                out.add(SheetCandidate(label, url, score))
            } else if (!isSheetForAnotherSitting(label, path, course)) {
                // A sheet that names no programme of his is still worth reading: his paper code may
                // be printed in it. It is read after the sheets that do name his course.
                rest.add(SheetCandidate(label, url, 0))
            }
        }
        return out.sortedByDescending { it.score } + rest
    }

    /**
     * A course name folded to the form two spellings of the same course share.
     *
     * The university writes one course several ways on one page - "B.Com (Hons)" and "B.Com (Hons) -
     * SOL", "B.A. (Vocation)" on a file named "Bachelor of Vocation (B.Voc)" - and one of its titles
     * carries a Cyrillic А in "B.А. (HONS.)", which looks identical and compares as a different
     * letter. Folding here means: decompose, drop the accents, map the letters that are drawn the
     * same in another alphabet onto the Latin one, then keep letters and digits.
     *
     * The fold cannot turn "Vocation" into "Voc": that is a different word, not a different spelling,
     * and inventing a synonym would be a guess about his course.
     */
    internal fun norm(s: String): String {
        val decomposed = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFKD)
        val out = StringBuilder(decomposed.length)
        for (ch in decomposed) {
            // Combining accents, which NFKD has just separated from their letter.
            if (ch.code in 0x0300..0x036F) continue
            out.append(homoglyphOf(ch) ?: ch)
        }
        val folded = out.toString().lowercase(Locale.US).replace("&", "and").filter { it.isLetterOrDigit() }
        return courseAliases[folded] ?: folded
    }

    /**
     * Two names the university uses for one course, stated rather than inferred.
     *
     * The page lists "B.A. (Vocation)" while the file is named "Bachelor of Vocation (B.Voc)". No fold
     * can turn one into the other - they are different words - so the equivalence is written down
     * here, with its reason, instead of being guessed by a fuzzy match. A second pair goes in this
     * same map; there is no synonym engine and there should not be one for two names.
     */
    private val courseAliases = mapOf(
        "bavocation" to "bvoc",
        "bachelorofvocationbvoc" to "bvoc"
    )

    /** Letters another alphabet draws exactly like a Latin one, mapped back to the Latin letter. */
    private fun homoglyphOf(ch: Char): Char? = when (ch) {
        'А' -> 'A'; 'В' -> 'B'; 'Е' -> 'E'; 'К' -> 'K'; 'М' -> 'M'; 'Н' -> 'H'
        'О' -> 'O'; 'Р' -> 'P'; 'С' -> 'C'; 'Т' -> 'T'; 'У' -> 'Y'; 'Х' -> 'X'
        'а' -> 'a'; 'е' -> 'e'; 'о' -> 'o'; 'р' -> 'p'; 'с' -> 'c'; 'у' -> 'y'; 'х' -> 'x'
        'Α' -> 'A'; 'Β' -> 'B'; 'Ε' -> 'E'; 'Ζ' -> 'Z'; 'Η' -> 'H'; 'Ι' -> 'I'; 'Κ' -> 'K'
        'Μ' -> 'M'; 'Ν' -> 'N'; 'Ο' -> 'O'; 'Ρ' -> 'P'; 'Τ' -> 'T'; 'Υ' -> 'Y'; 'Χ' -> 'X'
        else -> null
    }

    /**
     * Words that mark a sheet as belonging to another kind of candidate than a regular student of
     * this semester: an ex-student, a reappear or improvement paper. A regular sheet may say
     * "Regular" and is welcome; it is the absence of these words that matters.
     */
    /**
     * A paper that is only practical has no written sitting in these sheets. "Practical" and "lab"
     * in a row's own words mark it; nothing here names a subject.
     */
    private val PRACTICAL_ONLY_RE = Regex("practical|\\blab\\b", RegexOption.IGNORE_CASE)

    private val EXAM_TYPE_OTHER_RE =
        Regex("ex[- ]?student|exstudent|re-?appear|improvement|erstwhile")

    /**
     * A sheet that belongs to a different sitting entirely: SOL, NCWEB, ex-students, reappear or
     * improvement candidates. His sitting is the regular one, and a code printed in one of these
     * can fall on a different day, so they are never read at all.
     */
    /**
     * Whether a sheet's label names an elective category rather than a course.
     *
     * Read from the label the university prints, not from a fixed list of URLs: the folder name
     * changes every season, the words on the link do not.
     */
    /** The category a sheet or a portal record names, as one of AEC, SEC, VAC, GE, DSE, or blank. */
    internal fun categoryOfSheet(label: String): String {
        val u = label.uppercase()
        return when {
            Regex("\\bAEC\\b|ABILITY ENHANCEMENT").containsMatchIn(u) -> "AEC"
            Regex("\\bSEC\\b|SKILL ENHANCEMENT").containsMatchIn(u) -> "SEC"
            Regex("\\bVAC\\b|VALUE ADDITION").containsMatchIn(u) -> "VAC"
            Regex("\\bGE\\b|GENERIC ELECTIVE").containsMatchIn(u) -> "GE"
            Regex("\\bDSE\\b|DISCIPLINE SPECIFIC ELECTIVE").containsMatchIn(u) -> "DSE"
            else -> ""
        }
    }

    /**
     * The cache key for one sheet.
     *
     * The URL alone would serve a sheet parsed by an older reader after a parsing change, silently
     * showing shapes the current code no longer produces. The version is bumped whenever the reader
     * changes what it can understand, so an old cache is simply not found and the sheet is read
     * again - a cache that heals itself instead of one that has to be cleared by hand.
     */
    internal fun cacheKey(url: String): String = "exam-sheet-v$SHEET_PARSER_VERSION|$url"

    /** Bumped when the reader's understanding changes, never for an unrelated change. */
    private const val SHEET_PARSER_VERSION = 3

    internal fun isElectiveSheetLabel(label: String): Boolean {
        val u = label.uppercase()
        return Regex("\\b(AEC|SEC|VAC|GE|DSE|GENERIC ELECTIVE|SKILL ENHANCEMENT|VALUE ADDITION|" +
            "ABILITY ENHANCEMENT|DISCIPLINE SPECIFIC ELECTIVE)\\b").containsMatchIn(u)
    }

    internal fun isSheetForAnotherSitting(label: String, path: String, course: String): Boolean {
        val l = norm(label)
        val p = path.lowercase(Locale.US)
        if (EXAM_TYPE_OTHER_RE.containsMatchIn(l) || EXAM_TYPE_OTHER_RE.containsMatchIn(p)) return true
        if (solWordRe.containsMatchIn(label) && !solWordRe.containsMatchIn(course)) return true
        if (ncwebWordRe.containsMatchIn(label) && !ncwebWordRe.containsMatchIn(course)) return true
        return false
    }

    internal fun scoreSheet(
        label: String,
        course: String,
        path: String = "",
        preferCbcs: Boolean = false
    ): Int {
        val l = norm(label)
        if (l.isEmpty()) return 0
        val p = path.lowercase(Locale.US)
        val c = norm(course)
        if (solWordRe.containsMatchIn(label) && !solWordRe.containsMatchIn(course)) return 0
        // His sitting is the regular one. A sheet for ex-students, reappear or improvement
        // candidates is a different exam for the same paper, so it scores nothing at all.
        if (EXAM_TYPE_OTHER_RE.containsMatchIn(l) || EXAM_TYPE_OTHER_RE.containsMatchIn(p)) return 0
        if (ncwebWordRe.containsMatchIn(label) && !ncwebWordRe.containsMatchIn(course)) return 0

        var s = 0
        val isNep = p.contains("/nep/") || l.contains("nep")
        val isCbcs = p.contains("cbcs") || l.contains("cbcs")
        if (!preferCbcs) {
            if (isNep) s += 40
            if (isCbcs) s -= 40
        } else if (isCbcs) {
            s += 35
        }
        if (l.contains("revised") || l.contains("updated") || l.contains("corrigendum")) s += 15
        if (l.contains("generic")) {
            s += 20
        } else if (l.contains("abilityenhancement") || l.contains("skillenhancement") ||
            l.contains("valueaddition") || l.contains("disciplinespecificelective") ||
            l.contains("skillbasedcourse")
        ) {
            s += 30
        }

        if (c.isEmpty()) {
            // If portal hasn't provided courseName yet, still match NEP core UG & elective sheets.
            if (l.contains("bahons") || l.contains("baprog") || l.contains("bcom") || l.contains("bsc")) s += 20
            return s.coerceAtLeast(0)
        }

        val hons = c.contains("hons") || c.contains("honours") ||
            c.startsWith("bah") || c.startsWith("bcomh") || c.startsWith("bsch")
        val prog = c.contains("prog") || c.startsWith("bap") || c.startsWith("bcomp") || c.startsWith("bscp")
        val degree = when {
            c.contains("bcom") -> if (hons) "bcomhons" else "bcom"
            c.contains("bsc") || c.contains("bachelorofscience") -> if (hons) "bschons" else "bsc"
            c.contains("bvoc") || c.contains("bachelorofvocation") -> "bvoc"
            c.contains("bba") || c.contains("bachelorofbusiness") -> "bba"
            c.contains("bms") || c.contains("businessmanagement") -> "bms"
            c.contains("journalism") -> "journalism"
            c.startsWith("ma") || c.startsWith("msc") || c.startsWith("mcom") || c.contains("master") -> "pg"
            else -> if (hons) "bahons" else if (prog) "baprog" else ""
        }
        if (degree.isNotEmpty()) {
            val hit = when (degree) {
                "bcomhons" -> l.contains("bcomhons") || l.contains("bcomh")
                "bcom" -> l.contains("bcom") && !l.contains("hons")
                "bschons" -> l.contains("bschons") || l.contains("bsch")
                "bsc" -> l.contains("bsc") && !l.contains("hons")
                "bahons" -> l.contains("bahons") || (l.contains("bah") && !l.contains("baprog") && !l.contains("bsc"))
                "baprog" -> l.contains("baprog")
                "pg" -> true
                else -> l.contains(degree)
            }
            if (hit) s += 60
        }
        return s.coerceAtLeast(0)
    }

    /**
     * A link from the university's page, ready to resolve.
     *
     * The December 2026 page writes its hrefs with backslashes - "assets\NEP\B.A. (Hons) · December
     * 2026.pdf" - and resolved literally the server answers 404 for all 41 of them. Backslashes
     * become forward slashes here, once, so every caller resolves the same address; the spaces,
     * middle dots, commas and parentheses are then percent-encoded segment by segment.
     */
    internal fun encodePath(path: String): String {
        val normalized = path.replace('\\', '/')
        val qIdx = normalized.indexOf('?')
        val pathOnly = if (qIdx >= 0) normalized.substring(0, qIdx) else normalized
        val query = if (qIdx >= 0) normalized.substring(qIdx) else ""
        val schemeIdx = pathOnly.indexOf("://")
        val prefix = if (schemeIdx > 0) {
            val hostEnd = pathOnly.indexOf('/', schemeIdx + 3)
            if (hostEnd > 0) pathOnly.substring(0, hostEnd) else return path
        } else ""
        val rel = if (prefix.isNotEmpty()) pathOnly.substring(prefix.length) else pathOnly
        val encodedRel = rel.split('/').joinToString("/") { seg ->
            if (seg.isEmpty() || seg.contains("%")) seg
            else URLEncoder.encode(seg, "UTF-8").replace("+", "%20")
        }
        return prefix + encodedRel + query
    }

    // A date sheet is a handful of pages. These caps are not about real sheets: they bound what a
    // malformed or hostile file can make the reader hold. A PDF well under the size limit can
    // expand to hundreds of megabytes of text, and running out of memory is an Error rather than an
    // Exception - it killed the app, and because the bytes were cached it killed it again on the
    // next refresh.
    internal const val MAX_SHEET_PAGES = 60
    internal const val MAX_SHEET_TEXT_CHARS = 4_000_000
    internal const val MAX_SHEET_TEXT_LINES = 60_000

    /**
     * The sheet's text, cut to what a date sheet could possibly need. Pages are capped before they
     * are read, and the text and its line count after, so neither the read nor the parse can be
     * grown without limit by the file itself.
     */
    internal fun textOf(bytes: ByteArray): String {
        PDDocument.load(ByteArrayInputStream(bytes), MemoryUsageSetting.setupTempFileOnly()).use { doc ->
            val stripper = PDFTextStripper()
            stripper.sortByPosition = true
            if (doc.numberOfPages > MAX_SHEET_PAGES) {
                stripper.startPage = 1
                stripper.endPage = MAX_SHEET_PAGES
            }
            return capSheetText(stripper.getText(doc))
        }
    }

    /** The caps themselves, separated from the reader so they can be measured. */
    /**
     * Whether a sheet's text layer came out garbled.
     *
     * The December 2024 extra-credit file extracts as "fan ra!qratlldq" and "T`ie8day": its headings
     * are broken while its dates, codes and times are intact. Measured over the five real files, the
     * share of long words carrying characters no word carries is 0.029 to 0.051 for the four clean
     * ones and 0.147 for that one, so the line is drawn at a tenth with room on both sides.
     *
     * It is used to say so, never to skip the file: a sheet with a broken heading still holds real
     * dates, and dropping it would hide them.
     */
    /**
     * The print stamp a sheet carries, as the date it was printed, or "" when it carries none.
     *
     * The December 2026 B.Com (Prog) file begins "Printed: 29-10-2026 09:37:32 AM IST". It is the only
     * statement of a file's age inside the file, and it is what makes a stale sheet visible.
     */
    internal fun printedStampOf(text: String): String =
        Regex("Printed\\s*:?\\s*(\\d{2})[-/.](\\d{2})[-/.](\\d{4})", RegexOption.IGNORE_CASE)
            .find(text)
            ?.let { "${it.groupValues[1]}-${it.groupValues[2]}-${it.groupValues[3]}" }
            .orEmpty()

    /**
     * The date a sheet's file name starts with, as yyyy-mm-dd, or "" when it starts with none.
     *
     * A reschedule is published as a new file with a dated prefix - "2025-07-16-NEP-UGCF-2022.pdf" -
     * so the prefix is the version the list is reading.
     */
    internal fun fileDateOf(url: String): String {
        val name = url.substringBefore('?').substringAfterLast('/')
        val m = Regex("^(\\d{4})-(\\d{2})-(\\d{2})").find(name) ?: return ""
        return "${m.groupValues[1]}-${m.groupValues[2]}-${m.groupValues[3]}"
    }

    /**
     * Whether a row's own words limit it to students who are not regular students of this college.
     *
     * The December 2026 SEC sheet prints three Communication in Everyday Life rows marked "(MEANT FOR
     * SOL STUDENTS ONLY AD. IN 2022)" - the same paper code a regular student holds, on a sitting that
     * is not his. One of them looked, for a moment, like his paper for tomorrow.
     *
     * The limit is read from the row and the lines that belong to it, never from a guess about the
     * programme name: "REGULAR & SOL" is a sitting for both and is kept; "SOL STUDENTS ONLY" is not.
     */
    internal fun isNonRegularRow(context: String): Boolean {
        val c = context.uppercase(Locale.US)
        if (EXAM_TYPE_OTHER_RE.containsMatchIn(c)) return true
        // "MEANT FOR SOL STUDENTS ONLY", "FOR NCWEB STUDENTS ONLY", "SOL STUDENTS ONLY AD. IN 2022".
        if (Regex("\\b(?:SOL|NCWEB|NON[- ]?COLLEGIATE)\\b[^.]{0,60}?\\bONLY\\b").containsMatchIn(c)) return true
        if (Regex("\\bMEANT\\s+FOR\\s+(?:THE\\s+)?(?:SOL|NCWEB)\\b").containsMatchIn(c)) return true
        return false
    }

    internal fun headingsLookGarbled(text: String): Boolean {
        var tokens = 0
        var junk = 0
        for (word in text.split(' ', '\n', '\t')) {
            if (word.isEmpty() || word.none { it.isLetter() }) continue
            tokens++
            if (word.length >= 4 && word.any { !isWordChar(it) }) junk++
        }
        // The share is the evidence, measured over the five real files: 0.029 to 0.051 for the
        // four clean ones and 0.147 for the broken one. The floor only stops a handful of words
        // from being judged at all; at forty it also stopped a real file's own headings from being
        // judged, because the excerpt of them is short. Twelve is enough to have a share.
        return tokens >= 12 && junk * 10 > tokens
    }

    private fun isWordChar(c: Char): Boolean =
        c.isLetter() || c.isDigit() ||
            c == '-' || c == '\'' || c == '’' || c == '.' || c == ',' || c == ':' || c == ';' ||
            c == '/' || c == '(' || c == ')' || c == '&' || c == '“' || c == '”' || c == '%' ||
            c == '#' || c == '+' || c == '=' || c == '|' || c == '_' || c == '’'

    internal fun capSheetText(text: String): String {
        var out = if (text.length > MAX_SHEET_TEXT_CHARS) text.substring(0, MAX_SHEET_TEXT_CHARS) else text
        var lines = 0
        var cut = -1
        for (i in out.indices) {
            if (out[i] == '\n') {
                lines++
                if (lines > MAX_SHEET_TEXT_LINES) { cut = i; break }
            }
        }
        if (cut >= 0) out = out.substring(0, cut)
        return out
    }

    // The sheet side has to accept the same shapes as the portal side, or a shorter code is
    // never seen on the sheet and the paper is never matched.
    private val codeRe = Regex("\\b(?:\\d{$PAPER_CODE_MIN,$PAPER_CODE_MAX}|\\d{3}-\\d{3}-\\d{4})\\b")
    /** A run of digits too long to be one code: the sheet has printed two codes with nothing between. */
    private val gluedRunRe = Regex("\\d{${PAPER_CODE_MAX + 1},}")

    /**
     * The paper codes on one line.
     *
     * A sheet sometimes glues two codes into one cell with no separator - the December 2024
     * extra-credit file prints "208100101912081001002" (21 digits), which no single-code pattern
     * matches, so the row was invisible. The run is not split by guessing where one code ends: each
     * of his own codes is looked for inside the run, so a match is a code he actually holds and
     * never an invented one.
     */
    internal fun codesOn(line: String, targets: Set<String>): List<Pair<String, String>> {
        val out = LinkedHashSet<Pair<String, String>>()
        for (m in codeRe.findAll(line)) out.add(m.value to m.value.filter { it.isDigit() })
        for (run in gluedRunRe.findAll(line)) {
            for (t in targets) {
                val digits = digitsOnly(t)
                if (digits.length in PAPER_CODE_MIN..PAPER_CODE_MAX && run.value.contains(digits)) {
                    out.add(run.value to digits)
                }
            }
        }
        // A code the text layer printed with a letter inside it - the South Campus sheets give
        // "6t013921" for 61013921 and "610r334s" for 61013345. The letter is only read as a digit
        // when the result is one of his own codes, so the search space is his codes and nothing is
        // invented: a run that does not spell one of them stays unreadable.
        for (run in alnumRunRe.findAll(line)) {
            val printed = run.value
            if (printed.length !in PAPER_CODE_MIN..PAPER_CODE_MAX) continue
            if (!printed.any { it.isLetter() } || !printed.any { it.isDigit() }) continue
            for (t in targets) {
                val digits = digitsOnly(t)
                if (digits.length != printed.length) continue
                val spells = digits.indices.all { i -> printed[i] == digits[i] || printed[i].isLetter() }
                if (spells) out.add(printed to digits)
            }
        }
        return out.toList()
    }

    /** A run of letters and digits that could be a paper code: six to twelve characters. */
    private val alnumRunRe = Regex("\\b[A-Za-z0-9]{6,12}\\b")
    private val fullDateRe = Regex("\\b(\\d{1,2})[-/.](\\d{1,2})[-/.](\\d{4})\\b")
    private val partDateRe = Regex("^(\\d{2})-(\\d{2})-$")
    /** The first half of a wrapped date, at the start of its line, time or no time. */
    private val PARTIAL_DATE_AT_START = Regex("^\\d{2}-\\d{2}-")
    /** The second half: a year at the start of its line, meridiem or no meridiem. */
    private val YEAR_AT_START = Regex("^\\d{4}(?!\\d)")
    // A sheet prints a time as 9:00 AM, 9.00 AM, 09:00 hrs, or 14:30 on a 24-hour clock. The
    // meridiem is optional for a colon, because a 24-hour sheet prints none. A dot needs one:
    // "13.12.2026" is a date, and a dotted time with nothing after it cannot be told from one.
    private const val MERIDIEM = "(?:AM|PM|A\\.M\\.?|P\\.M\\.?|HRS|HOURS|H\\.RS)"
    private val timeRe = Regex(
        "\\b(\\d{1,2})(?::(\\d{2})\\s*($MERIDIEM)?|\\.(\\d{2})\\s*($MERIDIEM))\\b",
        RegexOption.IGNORE_CASE
    )

    private fun minuteOf(m: MatchResult): String = m.groupValues[2].ifBlank { m.groupValues[4] }

    private fun meridiemOf(m: MatchResult): String = m.groupValues[3].ifBlank { m.groupValues[5] }

    /**
     * A time the sheet states plainly: one with AM, PM or hrs, or an hour past 12 that can only
     * be a 24-hour clock. A bare "02:30" is left alone, because these sheets print that for an
     * afternoon paper and the section heading says which; the caller waits for it.
     */
    internal fun statedTime(text: String): MatchResult? {
        val m = timeRe.find(text) ?: return null
        val hour = m.groupValues[1].toIntOrNull() ?: return null
        return if (meridiemOf(m).isNotBlank() || hour > 12 || hour == 0) m else null
    }
    private val bareTimeRe = Regex("\\b(\\d{1,2}:\\d{2})\\b")
    private val meridiemRe = Regex("^(AM|PM)$", RegexOption.IGNORE_CASE)
    private val headerRe = Regex("DATE\\s*OF\\s*EXAM\\s*:?\\s*(.+)", RegexOption.IGNORE_CASE)
    /**
     * The December 2026 CBCS sheets state the time once, in the page header - "TIME OF COMMENCEMENT
     * : 9:30 AM TO 12:30 PM" - and every row under it carries none. That header is the sitting for
     * the rows below it, so it is read as the header time; without it fourteen pages of rows had no
     * time and were dropped.
     */
    private val commencementRe = Regex("TIME\\s+OF\\s+COMMENCEMENT\\s*:?\\s*(.+)", RegexOption.IGNORE_CASE)
    /**
     * A date written as a day, a month and a year.
     *
     * The South Campus sheets write it as "04th Dec.,2026" - a comma before the period - and as
     * "04tnDec.,2026", with the ordinal mangled and no space before the month. Nine of the 41 sheets
     * on the December 2026 page use one of those, and the reader's stricter form matched none of
     * them, so every paper in nine programmes was invisible. The ordinal is optional, the space before
     * the month is optional, and any punctuation between the month and the year is allowed; the month
     * name is still checked against the twelve, so a loose match cannot invent a date.
     */
    private val headerDateRe = Regex(
        "(\\d{1,2})(?:[A-Za-z]{2})?\\s*([A-Za-z]{3,})[.,]*\\s*(\\d{4})",
        RegexOption.IGNORE_CASE
    )
    private val yearRe = Regex("^\\d{4}$")
    private val months = listOf(
        "january", "february", "march", "april", "may", "june",
        "july", "august", "september", "october", "november", "december"
    )
    private val shortMonths = listOf(
        "jan", "feb", "mar", "apr", "may", "jun",
        "jul", "aug", "sep", "oct", "nov", "dec"
    )

    private fun parseMonthIndex(raw: String): Int {
        val m = raw.trim().lowercase(Locale.US)
        val full = months.indexOf(m)
        if (full >= 0) return full + 1
        val abbr = shortMonths.indexOf(m.take(3))
        return if (abbr >= 0) abbr + 1 else 0
    }

    private fun parseInlineDate(line: String): String? {
        fullDateRe.find(line)?.let { m ->
            val d = m.groupValues[1].padStart(2, '0')
            val mo = m.groupValues[2].padStart(2, '0')
            val y = m.groupValues[3]
            return "$d-$mo-$y"
        }
        headerDateRe.find(line)?.let { m ->
            val mo = parseMonthIndex(m.groupValues[2])
            if (mo > 0) {
                val d = m.groupValues[1].padStart(2, '0')
                return "$d-${mo.toString().padStart(2, '0')}-${m.groupValues[3]}"
            }
        }
        return null
    }

    internal fun parsePdfText(
        text: String,
        sheet: String,
        sheetUrl: String,
        targets: List<String>,
        hisSemester: String = "",
        // The paper names the portal gives for these codes, so a row can be checked against the
        // paper it claims to be and not only against its code.
        expectedNames: Map<String, String> = emptyMap(),
        // Rows the sheet limits to students who are not regular students here. Collected rather than
        // silently dropped, so the screen can say once what it left out.
        excludedNonRegular: MutableList<String>? = null,
        // Codes whose row was dropped because the sheet printed no time for the sitting. Collected so
        // the screen can say why a paper he holds has no date, instead of leaving it unexplained.
        noTimeCodes: MutableList<String>? = null,
        // Wall-clock time after which the parse stops and returns what it has. A deliberately slow
        // sheet held the whole refresh open with nothing on screen and no way out; the caller sets
        // this per sheet and for the whole read, and names the sheet it had to stop.
        deadlineAtMillis: Long = 0L
    ): List<ExamEntry> {
        val targetSet = targets.toSet()
        val out = ArrayList<ExamEntry>()
        val lines = text.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
        var headerDate: String? = null
        var headerTime: String? = null
        var pendingDate: String? = null
        var pendingTime: String? = null
        // Rows whose own date is the first half of a wrapped date, waiting for the year line. They
        // are emitted when it arrives, in the order they were read, and dropped if it never does.
        val heldRows = ArrayList<ExamEntry>()
        // The live sheets print a row's own time in its own column, so the time and the paper
        // code land on different lines: "23-12-   02:30   COMPUTER" then the code underneath.
        // The time is carried to the code that follows it in the same section, and a section
        // change clears it, so one paper's time can never land on another paper.
        var carryTime: String? = null
        var sectionMeridiem: String? = null

        // A date belongs to the paper codes printed on its own line, or to the codes below a
        // line that printed nothing but a date. It is never carried over from the previous
        // paper row: that is how one paper's date ended up on another paper.
        var announcedDate: String? = null
        // The CBCS sheets print a subject's semester once, on the first row of its block, and leave
        // it blank on every row below. Those rows were dropped for printing nothing, which is how a
        // paper he holds went missing from the list. Measured on the December 2026 BA(H) sheet: 75
        // of 539 code rows print no semester, and 71 of those sit in a block whose semester is known.
        // The semester is carried down within one date block and one subject group only, and the row
        // says it was carried rather than printed.
        var blockSubject = ""
        var blockSemester = ""
        // The time a block states once for all its rows - the SOL sheets stack a weekday, a date and a
        // time in one right-hand column, so the time can sit on the line under the date.
        var blockTime: String? = null
        // A sheet that states more than one session time has no single hour that belongs to every
        // row, so the top-of-document time is not used as a fallback on it. Measured over the 41
        // sheets on the December 2026 page: every one states a single time, so this guard costs
        // nothing today and stops the first two-session sheet from being read with the morning hour
        // on an evening paper.
        val statedSessionTimes = Regex(
            "(?:TIME\\s+OF\\s+COMMENCEMENT|DATE\\s+OF\\s+EXAM)[^0-9]{0,40}" +
                "(\\d{1,2}[:.]\\d{2}\\s*(?:AM|PM|A\\.M\\.?|P\\.M\\.?))",
            RegexOption.IGNORE_CASE
        ).findAll(text).map { it.groupValues[1].uppercase(Locale.US).replace(".", "") }.toSet()
        val headerTimeApplies = statedSessionTimes.size <= 1
        for ((lineIdx, rawLine) in lines.withIndex()) {
            // Checked every so often rather than every line: cheap, and fine enough to stop a slow
            // sheet from holding the refresh open.
            if (deadlineAtMillis > 0L && (lineIdx and 511) == 0 &&
                System.currentTimeMillis() > deadlineAtMillis
            ) break
            val line = stripUrlFragments(rawLine)
            if (line.isEmpty()) continue
            var rowDate: String? = null
            var rowTime: String? = null
            val codesOnLine = codesOn(line, targetSet)
            headerRe.find(line)?.let { m ->
                val rest = m.groupValues[1]
                headerDate = parseInlineDate(rest)
                headerTime = statedTime(rest)?.value?.uppercase(Locale.US)
                // Each section states its own session and time, so both are read fresh here. A
                // morning time from an earlier section must never be carried into an evening one.
                sectionMeridiem = when {
                    rest.contains("EVENING", true) -> "PM"
                    rest.contains("MORNING", true) -> "AM"
                    headerTime != null -> headerTime?.takeLast(2)
                    else -> null
                }
                pendingDate = null
                pendingTime = null
                carryTime = null
                announcedDate = null
            }
            // A banner that states the semester for the section under it, printed and not inferred.
            if (codesOnLine.isEmpty()) {
                Regex("\\bSEM(?:ESTER)?\\.?\\s*[-:]?\\s*(I{1,3}|IV|V|VI{0,3}|\\d{1,2})\\b", RegexOption.IGNORE_CASE)
                    .find(line)
                    ?.groupValues
                    ?.get(1)
                    ?.let { SemesterText.arabic(it) }
                    ?.takeIf { it.isNotBlank() }
                    ?.let { blockSemester = it }
            }
            commencementRe.find(line)?.let { m ->
                statedTime(m.groupValues[1])?.let { t ->
                    headerTime = t.value.uppercase(Locale.US)
                    sectionMeridiem = headerTime?.takeLast(2)
                }
            }
            // A line that states the commencement of the examinations as a whole is not any one
            // paper's time, so it neither sets nor carries a time for the rows below it.
            val documentWide = line.contains("COMMENCEMENT", true)
            val timed = if (documentWide) null else statedTime(line)
            if (timed != null) {
                rowTime = timed.value.uppercase(Locale.US)
                pendingTime = null
            } else if (pendingTime != null && meridiemRe.matches(line)) {
                rowTime = "$pendingTime ${line.uppercase(Locale.US)}"
                pendingTime = null
            } else if (documentWide) {
                pendingTime = null
            } else {
                pendingTime = bareTimeRe.find(line)?.value
                // A bare "02:30" on the row's own line takes its AM or PM from the section it
                // sits in, which the sheet states as SESSION: MORNING or EVENING.
                if (pendingTime != null && sectionMeridiem != null) {
                    rowTime = "$pendingTime $sectionMeridiem"
                    pendingTime = null
                }
            }
            if (rowTime != null) carryTime = rowTime
            var ownDate = parseInlineDate(line)
            var completedByYear = false
            if (ownDate == null && pendingDate != null && codesOnLine.isEmpty() && YEAR_AT_START.containsMatchIn(line)) {
                // The NEP sheets wrap a date across two lines: "20-12-  09:30" and, under it,
                // "2026   AM". Both halves carry something else on the same line, so neither is a
                // bare date and neither is a bare year; the year is read where it starts.
                ownDate = pendingDate + YEAR_AT_START.find(line)!!.value
                completedByYear = true
            }
            // The first half of a wrapped date, whether or not a time shares its line.
            PARTIAL_DATE_AT_START.find(line)?.let { pendingDate = it.value }
            if (ownDate != null) {
                // Rows that sit between the two halves of a wrapped date are held until the year
                // arrives, and completed here. A held row never invents a date: if the block ends
                // first, it is dropped exactly as it was before this rule existed.
                // Only a date that was itself completed from a year line can complete a held row.
                // A full date line is a new block, and a held row must never take its date: that
                // would put a paper on a day the sheet never printed against it.
                if (completedByYear && pendingDate != null && heldRows.isNotEmpty()) {
                    for (held in heldRows) {
                        val completed = pendingDate + ownDate.takeLast(4)
                        out.add(held.copy(dateText = completed, whenMillis = millisOf(completed, held.timeText)))
                    }
                }
                heldRows.clear()
                pendingDate = null
                if (codesOnLine.isEmpty()) {
                    // A new block starts here. Anything still held was waiting on a year that this
                    // date line says is not coming, so it is dropped, not given this block's date.
                    if (heldRows.isNotEmpty() && ownDate != announcedDate) heldRows.clear()
                    announcedDate = ownDate
                    // A date separator starts a new block, so nothing is carried across it - except a
                    // semester printed on the date line itself, which the South Campus sheets do
                    // ("04th Dec.,2026      III"). That one is printed, not inferred, so it governs
                    // the rows under it without a label.
                    blockSubject = ""
                    blockSemester = Regex("(?:^|\\s)(\\d{1,2}|I{1,3}|IV|V|VI{0,3})\\s*$")
                        .find(line)
                        ?.groupValues
                        ?.get(1)
                        ?.let { SemesterText.arabic(it) }
                        .orEmpty()
                    // The block's time: stated on the date line, or on the line directly under it.
                    // Never the line above - that is the previous block's end time, and taking it was
                    // what made the first attempt at this rule read the wrong shift.
                    blockTime = statedTime(line)?.value?.uppercase(Locale.US)
                        ?: lines.getOrNull(lineIdx + 1)
                            ?.takeIf { !codeRe.containsMatchIn(it) }
                            ?.let { statedTime(it)?.value?.uppercase(Locale.US) }
                } else {
                    rowDate = ownDate
                }
            }
            for ((rawCode, code) in codesOnLine) {
                // The block's subject and semester are read from every row that prints them,
                // including rows for papers that are not his: the sheet states the semester once
                // per subject block, and the row that states it often belongs to another paper.
                // Reading it only from his own rows is why a row with no semester of its own was
                // dropped even though the block above it had printed one.
                // The same paper code is printed for several semesters on these sheets, so the
                // number printed just before the code on the row decides whether it is his
                // sitting at all.
                val beforeCode = line.substring(0, line.indexOf(rawCode).coerceAtLeast(0))
                // The CBCS sheets print the semester as a roman numeral ("III") where the NEP sheets
                // print a number, so both are read and turned into the same digit. Without this,
                // every row of the December 2026 CBCS sheet was dropped: 0 of its 539 code rows
                // print a digit semester and 464 print a roman one.
                val semPrinted = Regex("(?:^|\\s)(\\d{1,2})\\s*$").find(beforeCode)?.groupValues?.get(1)
                    ?: Regex("(?:^|\\s)(I{1,3}|IV|V|VI{0,3})\\s*$").find(beforeCode)?.groupValues?.get(1)
                val printedSemester = semPrinted?.let { SemesterText.arabic(it) }.orEmpty()
                // The subject column, which is what a block is grouped by: everything before the
                // semester column when the row prints one, and the whole left column when it does
                // not. A row that names no subject of its own continues the block above it.
                val subjectPrinted = if (semPrinted != null) {
                    beforeCode.substring(0, beforeCode.lastIndexOf(semPrinted)).trim()
                } else {
                    beforeCode.trim()
                }
                // What marks a new block is a semester appearing, not a change of subject name:
                // the sheet prints the semester once, on whichever paper opens the block, and that
                // row is usually not the student's own. A row that prints a semester starts a block
                // with that semester. A row that names a new subject and prints no semester starts
                // a block whose semester is unknown, so the rows under it are dropped rather than
                // borrowing the semester above them. A row that prints neither continues the block.
                // A weekday in the left column is the date's own line ("Friday   61013921  IT
                // Tools"), not a subject: it must not end the block the date opened.
                val weekdayOnly = Regex(
                    "^(mon|tue|wed|thu|fri|sat|sun)[a-z]*\\.?$",
                    RegexOption.IGNORE_CASE
                ).matches(subjectPrinted)
                val newSubject = subjectPrinted.length >= 2 && subjectPrinted != blockSubject && !weekdayOnly
                if (printedSemester.isNotBlank()) {
                    blockSubject = subjectPrinted
                    blockSemester = printedSemester
                } else if (newSubject) {
                    blockSubject = subjectPrinted
                    blockSemester = ""
                }
                if (code !in targetSet) continue
                // The row's own words, plus the wrapped lines that belong to it: a description in
                // this sheet runs onto the lines below and carries the limiting phrase with it.
                val rowContext = buildString {
                    append(line)
                    for (k in 1..2) {
                        val j = lineIdx + k
                        if (j >= lines.size) break
                        val next = lines[j]
                        if (next.isEmpty() || codeRe.containsMatchIn(next)) break
                        append(' ').append(next)
                    }
                }
                if (isNonRegularRow(rowContext)) {
                    excludedNonRegular?.add(sheet)
                    continue
                }
                // The live sheets print one paper code several times, on different dates and in
                // different sessions (the same Generic Elective paper sits on the 19th at 9:30
                // and on the 23rd at 2:30). Dropping every repeat after the first is what showed
                // a morning time for a paper held in the evening, so a repeat is dropped only
                // when it is the same paper on the same date.
                val carriedPartial = if (rowDate == null && announcedDate == null && headerDate == null) pendingDate else null
                val date = rowDate ?: announcedDate ?: headerDate ?: carriedPartial ?: continue
                if (out.any { it.code == code && it.dateText == date }) continue
                // Carried only when the block's semester is known; a row in a block that never
                // prints one stays dropped, because there is nothing to carry.
                val semesterCarried = printedSemester.isBlank() && blockSemester.isNotBlank()
                val rowSemester = if (printedSemester.isNotBlank()) printedSemester else blockSemester
                // Fail closed: a row is shown only when every check passes. A row with no
                // semester printed, or with a semester that is not his, is dropped rather than
                // shown with a caveat, because a wrong exam date costs him an exam.
                if (hisSemester.isBlank() || rowSemester.isBlank()) continue
                if (rowSemester.trimStart('0') != hisSemester.trimStart('0')) continue
                // A subject that has no written paper has no sitting to show.
                if (PRACTICAL_ONLY_RE.containsMatchIn(line)) continue
                // The name on the sheet has to be this paper's name too. Case, spacing,
                // punctuation and a line wrap are not a difference; a genuinely different name
                // for the same code stays visible instead of one of them being picked.
                // The name has to agree too. When the portal gives no name for the code there is
                // nothing to check against, and an unchecked row is not shown.
                // The sheet prints a long paper name in its own column, and that column wraps:
                // the first half sits on the line above the code and the rest on the line below.
                // When the code's own line carries no name, the name is read from those lines, and
                // only from a line that holds no paper code of its own, so one paper's name can
                // never be attached to another paper.
                var rowName = extractPaperDesc(line, rawCode)
                if (rowName.length < 4) {
                    val neighbours = listOf(
                        if (lineIdx > 0) lines[lineIdx - 1] else "",
                        if (lineIdx + 1 < lines.size) lines[lineIdx + 1] else ""
                    )
                    for (candidate in neighbours) {
                        if (candidate.isEmpty() || codeRe.containsMatchIn(candidate)) continue
                        val cleaned = extractPaperDesc(candidate, "")
                        if (cleaned.length >= 4) {
                            rowName = cleaned
                            break
                        }
                    }
                }
                val verdict = samePaperName(
                    rowName,
                    expectedNames[code].orEmpty()
                )
                // A name that agrees, or one that cannot be compared because the two sides are written
                // in different scripts, is kept; the row then says the name was not confirmed. A name
                // that disagrees, or a row with no name to check at all, is dropped.
                val nameAcceptable = verdict == NameVerdict.SAME ||
                    verdict == NameVerdict.UNVERIFIABLE
                if (!nameAcceptable) continue
                // The name could not be checked across scripts, so the row is kept on the checks
                // that did run and the screen says the name was not confirmed.
                val nameUnverified = verdict == NameVerdict.UNVERIFIABLE
                // Only the time printed with this row or with the heading it sits under is used.
                // A time stated once for the whole document is not any one paper's time, and
                // using it is how a morning default reached an evening paper. A row with no
                // printed time keeps an empty time and the screen says it is not published.
                val time = rowTime ?: carryTime ?: blockTime
                    ?: (if (headerTimeApplies) headerTime else null)
                    ?: ""
                // No printed time means no sitting to show: a paper without a time would put an
                // exam in his calendar that he cannot sit.
                if (time.isBlank()) {
                    noTimeCodes?.add(code)
                    continue
                }
                // Every argument is named: the last three are Booleans, and a positional list that
                // slipped by one would put the name flag into the carried flag without a word from
                // the compiler.
                val entry = ExamEntry(
                    code = code,
                    paperName = extractPaperDesc(line, rawCode),
                    dateText = date,
                    timeText = time,
                    sheet = sheet,
                    sheetUrl = sheetUrl,
                    whenMillis = millisOf(date, time),
                    semesterCarried = semesterCarried,
                    nameUnverified = nameUnverified
                )
                // A row that is only half dated is held, not shown: a date of "20-12-" is not a
                // date, and a row shown with one would put an exam on the wrong day.
                if (carriedPartial != null) heldRows.add(entry) else out.add(entry)
            }
        }
        return out
    }

    internal fun extractCatalogEntries(
        text: String,
        sheet: String,
        sheetUrl: String,
        maxRows: Int = 300
    ): List<ExamEntry> {
        val out = ArrayList<ExamEntry>()
        val seen = HashSet<String>()
        val lines = text.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
        var docTime: String? = null
        var headerDate: String? = null
        var headerTime: String? = null
        var announcedDate: String? = null

        for (i in lines.indices) {
            if (out.size >= maxRows) break
            val line = stripUrlFragments(lines[i])
            if (line.isEmpty()) continue
            var rowDate: String? = null
            var rowTime: String? = null
            if (docTime == null && line.contains("COMMENCEMENT", true)) {
                statedTime(line)?.let { docTime = it.value.uppercase(Locale.US) }
            }
            headerRe.find(line)?.let { m ->
                val rest = m.groupValues[1]
                headerDate = parseInlineDate(rest)
                headerTime = statedTime(rest)?.value?.uppercase(Locale.US)
                announcedDate = null
            }
            statedTime(line)?.let { rowTime = it.value.uppercase(Locale.US) }
            val codesOnLine = codeRe.findAll(line).map { it.value }.toList()
            val ownDate = parseInlineDate(line)
            if (ownDate != null) {
                if (codesOnLine.isEmpty()) announcedDate = ownDate else rowDate = ownDate
            }

            for (rawCode in codesOnLine) {
                val code = rawCode.filter { it.isDigit() }
                if (code.length !in PAPER_CODE_MIN..PAPER_CODE_MAX) continue
                val date = rowDate ?: announcedDate ?: headerDate ?: continue
                val key = "$code|$date"
                if (!seen.add(key)) continue
                val time = rowTime ?: headerTime ?: docTime ?: ""
                var desc = extractPaperDesc(line, rawCode)
                if (desc.length < 4 && i + 1 < lines.size && !codeRe.containsMatchIn(lines[i + 1])) {
                    val nextClean = lines[i + 1].replace(fullDateRe, "").replace(timeRe, "").trim()
                    if (nextClean.length in 4..90) desc = nextClean
                }
                out.add(ExamEntry(code, desc, date, time, sheet, sheetUrl, millisOf(date, time)))
                if (out.size >= maxRows) break
            }
        }
        return out
    }

    private fun extractPaperDesc(line: String, rawCode: String): String {
        // An empty needle would put a space between every letter, so a line with no code of its
        // own is stripped of its date and time only.
        val withoutCode = if (rawCode.isEmpty()) line else line.replace(rawCode, " ")
        val stripped = withoutCode
            .replace(fullDateRe, " ")
            .replace(timeRe, " ")
            .replace(Regex("\\s+"), " ")
            .trim(' ', '-', ':', '|', '/')
        return if (stripped.length >= 4) stripped.take(85) else ""
    }

    private fun stripUrlFragments(line: String): String =
        line.replace(Regex("https?://\\S+", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("#[A-Za-z0-9_-]+"), " ")
            .trim()

    /** Extracts paper code digits only from actual code strings, excluding URL #fragments and prose. */
    internal fun cleanPaperCodeDigits(raw: String): String {
        val beforeFrag = raw.trim().substringBefore('#').trim()
        if (beforeFrag.isEmpty() || beforeFrag.contains(':')) return ""
        val compacted = beforeFrag.replace("-", "").replace(" ", "")
        return if (compacted.all { it.isDigit() }) compacted else ""
    }

    /** The digits of a paper code, so a sheet printing 12345678 and a portal printing 1234 5678 agree. */
    internal fun digitsOnly(raw: String): String {
        val digits = raw.substringBefore('#').filter { it.isDigit() }
        return digits.trimStart('0').ifEmpty { digits }
    }

    internal fun millisOf(dateText: String, timeText: String): Long {
        val hm = timeRe.find(timeText)
        val hhmm = if (hm != null) {
            val minute = minuteOf(hm)
            val mer = meridiemOf(hm).uppercase(Locale.US)
            var h = hm.groupValues[1].toInt()
            when {
                mer.startsWith("P") -> if (h < 12) h += 12
                mer.startsWith("A") -> if (h == 12) h = 0
                // No meridiem, or "hrs": a 24-hour sheet, and the hour stands as printed.
            }
            val mins = minute.toIntOrNull()
            if (h !in 0..23 || mins == null || mins !in 0..59) "00:00"
            else "${h.toString().padStart(2, '0')}:$minute"
        } else "00:00"
        val fmt = SimpleDateFormat("dd-MM-yyyy HH:mm", Locale.US).apply {
            timeZone = ist
            isLenient = false
        }
        return runCatching { fmt.parse("$dateText $hhmm")?.time ?: 0L }.getOrDefault(0L)
    }

    /** True when the sheet printed a clock time for this sitting. */
    internal fun hasPrintedTime(entry: ExamEntry): Boolean = statedTime(entry.timeText) != null

    /**
     * The papers the sheets gave no sitting to. A paper is only missing when nothing was found for
     * its code, compared on digits alone: the portal and the sheet print the same code with
     * different spacing, and the found rows are keyed by code and date, so a bare code is never a
     * key in them. Kept as its own function so the rule can be tested without a network.
     */
    internal fun missingPapers(targets: List<String>, found: Collection<ExamEntry>): List<String> {
        val sitting = found.mapTo(HashSet()) { digitsOnly(it.code) }
        return targets.filter { digitsOnly(it) !in sitting }
    }

    fun upcomingExams(entries: List<ExamEntry>, nowMillis: Long = System.currentTimeMillis()): List<ExamEntry> =
        entries
            // A row the sheet prints without a time was stored as 00:00, so from 00:01 on the
            // morning of the exam it stopped counting as upcoming and disappeared from Home and
            // from the date sheet on the one day it mattered. A sitting with no printed time is
            // now kept for the whole of its day; one with a time still ends when it starts.
            .filter { entry ->
                if (hasPrintedTime(entry)) entry.whenMillis >= nowMillis
                else istDaysUntil(entry.whenMillis, nowMillis) >= 0
            }
            .sortedBy { it.whenMillis }

    /** Calendar-day difference in Asia/Kolkata so an exam tomorrow morning never shows "Today". */
    /**
     * How far away a sitting is, in the words a student uses: "Today", "Tomorrow", "In 8 days".
     *
     * One function, because the same sentence was written twice - on Home's exam card and on the exam
     * row - and two copies of a countdown are two chances to disagree about what "today" means.
     */
    fun examCountdown(whenMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        if (whenMillis <= 0L) return ""
        val days = istDaysUntil(whenMillis, nowMillis)
        return when {
            days <= 0 -> "Today"
            days == 1 -> "Tomorrow"
            else -> "In $days days"
        }
    }

    fun istDaysUntil(targetMillis: Long, nowMillis: Long = System.currentTimeMillis()): Int {
        if (targetMillis <= 0L) return -1
        val nowCal = java.util.Calendar.getInstance(ist).apply {
            timeInMillis = nowMillis
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val targetCal = java.util.Calendar.getInstance(ist).apply {
            timeInMillis = targetMillis
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        return ((targetCal.timeInMillis - nowCal.timeInMillis) / (24L * 60 * 60 * 1000L)).toInt()
    }

    /**
     * The shape of a saved date sheet. A saved sheet is only usable when it was produced by the
     * parser that is running now: an older copy can hold a sitting that today's rules reject, such
     * as another semester's row, and showing it after an update is how a paper moved to the wrong
     * date on his phone.
     */
    internal const val SHEET_CACHE_SCHEMA = 2

    fun encode(r: ExamResult): String {
        val o = JSONObject()
        o.put("schema", SHEET_CACHE_SCHEMA)
        o.put("fetchedAt", r.fetchedAt)
        o.put("problem", r.problem)
        o.put("sourceIndexUrl", r.sourceIndexUrl)
        o.put("missing", JSONArray(r.missing))
        o.put("unusable", JSONArray(r.unusableCodes))
        o.put("sheets", JSONArray(r.sheetsRead))
        o.put("skipped", JSONArray(r.skippedSheets))
        val noTimeArr = JSONArray()
        r.noTimePapers.forEach { p ->
            noTimeArr.put(JSONObject().apply {
                put("code", p.paperCode)
                put("sheet", p.sheet)
            })
        }
        o.put("noTime", noTimeArr)
        o.put("garbled", JSONArray(r.garbledSheets))
        val versionsArr = JSONArray()
        r.sheetVersions.forEach { v ->
            versionsArr.put(JSONObject().apply {
                put("label", v.label)
                put("printed", v.printedOn)
                put("fileDated", v.fileDated)
            })
        }
        o.put("versions", versionsArr)
        o.put("season", r.seasonLabel)
        o.put("excluded", r.excludedNonRegular)
        val arr = JSONArray()
        r.entries.forEach { e ->
            arr.put(JSONObject().apply {
                put("code", e.code)
                put("name", e.paperName)
                put("date", e.dateText)
                put("time", e.timeText)
                put("sheet", e.sheet)
                put("sheetUrl", e.sheetUrl)
                put("when", e.whenMillis)
                put("carried", e.semesterCarried)
            })
        }
        o.put("entries", arr)
        val sheetsArr = JSONArray()
        r.allSheets.forEach { sh ->
            sheetsArr.put(JSONObject().apply {
                put("label", sh.label)
                put("url", sh.url)
            })
        }
        o.put("allSheets", sheetsArr)
        val catArr = JSONArray()
        r.catalog.take(450).forEach { e ->
            catArr.put(JSONObject().apply {
                put("code", e.code)
                put("name", e.paperName)
                put("date", e.dateText)
                put("time", e.timeText)
                put("sheet", e.sheet)
                put("sheetUrl", e.sheetUrl)
                put("when", e.whenMillis)
                put("carried", e.semesterCarried)
            })
        }
        o.put("catalog", catArr)
        return o.toString()
    }

    fun decode(s: String): ExamResult? = runCatching {
        val o = JSONObject(s)
        // A sheet saved by an older parser is dropped rather than shown, so the app reads the
        // sheets again with the rules it has now.
        if (o.optInt("schema", 0) < SHEET_CACHE_SCHEMA) return null
        val arr = o.optJSONArray("entries") ?: JSONArray()
        val entries = ArrayList<ExamEntry>()
        for (i in 0 until arr.length()) {
            val e = arr.optJSONObject(i) ?: continue
            entries.add(
                ExamEntry(
                    code = e.optString("code"),
                    paperName = e.optString("name"),
                    dateText = e.optString("date"),
                    timeText = e.optString("time"),
                    sheet = e.optString("sheet"),
                    sheetUrl = e.optString("sheetUrl"),
                    whenMillis = e.optLong("when"),
                    semesterCarried = e.optBoolean("carried", false)
                )
            )
        }
        val missing = ArrayList<String>()
        o.optJSONArray("missing")?.let { for (i in 0 until it.length()) it.optString(i).takeIf { v -> v.isNotBlank() }?.let(missing::add) }
        val unusable = ArrayList<String>()
        o.optJSONArray("unusable")?.let { for (i in 0 until it.length()) it.optString(i).takeIf { v -> v.isNotBlank() }?.let(unusable::add) }
        val sheets = ArrayList<String>()
        o.optJSONArray("sheets")?.let { for (i in 0 until it.length()) it.optString(i).takeIf { v -> v.isNotBlank() }?.let(sheets::add) }
        val skipped = ArrayList<String>()
        o.optJSONArray("skipped")?.let { for (i in 0 until it.length()) it.optString(i).takeIf { v -> v.isNotBlank() }?.let(skipped::add) }
        val allSheets = ArrayList<ExamSheetLink>()
        o.optJSONArray("allSheets")?.let { sa ->
            for (i in 0 until sa.length()) {
                val obj = sa.optJSONObject(i) ?: continue
                val label = obj.optString("label")
                val url = obj.optString("url")
                if (label.isNotBlank() && url.isNotBlank()) allSheets.add(ExamSheetLink(label, url))
            }
        }
        val catalog = ArrayList<ExamEntry>()
        o.optJSONArray("catalog")?.let { ca ->
            for (i in 0 until ca.length()) {
                val e = ca.optJSONObject(i) ?: continue
                catalog.add(
                    ExamEntry(
                        code = e.optString("code"),
                        paperName = e.optString("name"),
                        dateText = e.optString("date"),
                        timeText = e.optString("time"),
                        sheet = e.optString("sheet"),
                        sheetUrl = e.optString("sheetUrl"),
                        whenMillis = e.optLong("when")
                    )
                )
            }
        }
        ExamResult(
            entries = entries,
            missing = missing,
            unusableCodes = unusable,
            sheetsRead = sheets,
            skippedSheets = skipped,
            // Absent in a result cached before this field existed, which reads as none.
            noTimePapers = (0 until (o.optJSONArray("noTime")?.length() ?: 0)).mapNotNull { i ->
                o.optJSONArray("noTime")?.optJSONObject(i)?.let { p ->
                    ExamNoTimePaper(paperCode = p.optString("code"), sheet = p.optString("sheet"))
                }
            },
            garbledSheets = (0 until (o.optJSONArray("garbled")?.length() ?: 0)).mapNotNull {
                o.optJSONArray("garbled")?.optString(it)
            },
            seasonLabel = o.optString("season"),
            excludedNonRegular = o.optInt("excluded", 0),
            sheetVersions = (0 until (o.optJSONArray("versions")?.length() ?: 0)).mapNotNull { i ->
                o.optJSONArray("versions")?.optJSONObject(i)?.let { v ->
                    SheetVersion(
                        label = v.optString("label"),
                        printedOn = v.optString("printed"),
                        fileDated = v.optString("fileDated")
                    )
                }
            },
            allSheets = allSheets,
            catalog = catalog,
            sourceIndexUrl = o.optString("sourceIndexUrl"),
            fetchedAt = o.optLong("fetchedAt"),
            problem = o.optString("problem")
        )
    }.getOrNull()
}
