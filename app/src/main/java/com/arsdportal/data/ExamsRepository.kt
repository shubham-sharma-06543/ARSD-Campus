package com.arsdportal.data

import android.content.Context
import com.arsdportal.core.NetworkClient
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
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
        val yyNum = now.get(java.util.Calendar.YEAR) % 100
        val yy = yyNum.toString().padStart(2, '0')
        val prevYy = ((yyNum + 99) % 100).toString().padStart(2, '0')
        val month = now.get(java.util.Calendar.MONTH) + 1
        val order = when {
            month <= 2 -> listOf("nd$prevYy", "mj$yy", "nd$yy", "mj$prevYy")
            month >= 9 -> listOf("nd$yy", "mj$yy", "nd$prevYy", "mj$prevYy")
            else -> listOf("mj$yy", "nd$yy", "mj$prevYy", "nd$prevYy")
        }
        return order.map { "https://misc.exam.du.ac.in/datesheet$it/" }
    }

    val FALLBACK_INDEX: String get() = seasonFolders().first()
    val FALLBACK_PG_INDEX: String get() = seasonFolders().first() + "pg/"
    /**
     * How long a date sheet is trusted before the app reads it again. A date sheet changes a few
     * times a term, so twelve hours was waste: every refresh and every background sync fetched it
     * again. Three days keeps it current without the repeat.
     */
    const val CACHE_TTL_MILLIS = 3 * 24 * 60 * 60 * 1000L

    private const val MAX_SHEET_BYTES = 25_000_000
    // Every Regular date sheet the university publishes for the sitting is scanned, not only the
    // ones that name the student's programme: a paper code can sit in another programme's sheet.
    // The bytes are cached on the phone after the first pass, so the cost is paid once.
    private const val MAX_TOTAL_BYTES = 200_000_000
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

    /**
     * Collects only the papers listed under the portal's "Papers & Faculty" section so
     * next-semester tentative selections, past marks, or lagged attendance rows never leak
     * into exam date matching.
     */
    fun registeredPaperMap(snapshot: Snapshot): Map<String, String> {
        val papers = LinkedHashMap<String, String>()
        snapshot.papers.forEach { p ->
            val code = p.paperCode.trim()
            if (code.isNotBlank() && !papers.containsKey(code)) {
                papers[code] = p.paperName.trim()
            }
        }
        return papers
    }

    suspend fun read(
        course: String,
        papers: Map<String, String>,
        forceRefresh: Boolean = false,
        // His own semester, as the portal states it. The university prints one paper code for
        // several semesters, so a sitting can only be his if the semester agrees.
        semester: String = ""
    ): ExamResult = withContext(Dispatchers.IO) {
        val normalizedPapers = LinkedHashMap<String, String>()
        papers.forEach { (rawCode, name) ->
            val digits = cleanPaperCodeDigits(rawCode)
            if (digits.length in 8..10 && !normalizedPapers.containsKey(digits)) {
                normalizedPapers[digits] = name
            }
        }
        val targets = normalizedPapers.keys.toList()
        val hisSemester = arabicSemester(semester)
        val preferCbcs = targets.isNotEmpty() && targets.all { it.length == 8 }
        val indexUrl = discoverActiveDatesheetIndex(course)
        val html = try {
            http.get(indexUrl, retries = 2).body
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: com.arsdportal.core.RequestCancelledException) {
            throw e
        } catch (_: Throwable) {
            null
        }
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

        val scanList = when {
            candidates.isEmpty() -> browsableSheets.take(4).map { SheetCandidate(it.label, it.url, 10) }
            targets.isEmpty() -> candidates.take(4)
            else -> candidates
        }

        val found = LinkedHashMap<String, ExamEntry>()
        val catalog = LinkedHashMap<String, ExamEntry>()
        val read = ArrayList<String>()
        val skipped = ArrayList<String>()
        var total = 0

        for (sheet in scanList) {
            kotlin.coroutines.coroutineContext.ensureActive()
            val foundCodes = found.values.mapTo(HashSet()) { it.code }
            if (targets.isNotEmpty() && foundCodes.containsAll(targets)) break
            if (!com.arsdportal.core.RequestPolicy.isCollegeOrUniversityUrl(sheet.url)) {
                skipped.add(sheet.label)
                continue
            }
            if (total >= MAX_TOTAL_BYTES) {
                skipped.add(sheet.label)
                continue
            }
            val cachedBytes = if (!forceRefresh) cacheStore?.loadCachedDocBytes(sheet.url) else null
            val bytes = cachedBytes ?: try {
                http.getBytes(sheet.url, MAX_SHEET_BYTES, readTimeoutMs = 90_000, retries = 2)?.also { fresh ->
                    cacheStore?.saveCachedDocBytes(sheet.url, fresh)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: com.arsdportal.core.RequestCancelledException) {
                throw e
            } catch (_: Throwable) {
                null
            }
            if (bytes == null) {
                skipped.add(sheet.label)
                continue
            }
            total += bytes.size
            val text = try {
                kotlin.coroutines.coroutineContext.ensureActive()
                textOf(bytes)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Throwable) {
                null
            }
            if (text.isNullOrBlank()) {
                skipped.add(sheet.label)
                continue
            }
            read.add(sheet.label)

            if (targets.isNotEmpty()) {
                for (e in parsePdfText(
                    text, sheet.label, sheet.url, targets, hisSemester, normalizedPapers
                )) {
                    // Within one regular sheet, keep each (code, date) pair; across different
                    // sheets, a paper already matched in a higher-priority (e.g. Revised) sheet
                    // must not be duplicated by an older or supplementary sheet.
                    if (e.code in foundCodes) continue
                    val key = "${e.code}|${e.dateText}"
                    if (!found.containsKey(key)) found[key] = e
                }
            }
            if (catalog.size < 450) {
                for (row in extractCatalogEntries(text, sheet.label, sheet.url, maxRows = 450 - catalog.size)) {
                    val key = "${row.code}|${row.dateText}"
                    if (!catalog.containsKey(key)) catalog[key] = row
                }
            }
        }

        val entries = found.values
            .map { it.copy(paperName = normalizedPapers[it.code]?.ifBlank { it.paperName } ?: it.paperName) }
            .sortedBy { if (it.whenMillis == 0L) Long.MAX_VALUE else it.whenMillis }

        val problem = when {
            entries.isNotEmpty() -> ""
            targets.isEmpty() && catalog.isNotEmpty() ->
                "No paper codes found in Papers & Faculty yet — search the extracted schedule below."
            targets.isEmpty() ->
                "No paper codes found in Papers & Faculty yet — browse official date sheets below."
            read.isEmpty() -> "Date sheet PDFs could not be downloaded or read right now."
            skipped.isNotEmpty() -> "Some date sheet PDFs could not be read; search or open sheets below."
            else -> "No written exam dates found for your current Papers & Faculty list."
        }

        val finalFoundCodes = found.values.mapTo(HashSet()) { it.code }
        ExamResult(
            entries = entries,
            missing = targets.filter { it !in finalFoundCodes },
            sheetsRead = read,
            skippedSheets = skipped,
            allSheets = browsableSheets,
            catalog = catalog.values.sortedBy { if (it.whenMillis == 0L) Long.MAX_VALUE else it.whenMillis },
            sourceIndexUrl = indexUrl,
            fetchedAt = System.currentTimeMillis(),
            problem = problem
        )
    }

    internal fun discoverActiveDatesheetIndex(course: String = ""): String {
        val wantPg = isPostgraduateCourse(course)
        val html = runCatching { http.get(EXAM_PORTAL_INDEX, retries = 2).body }.getOrNull()
        if (html != null) {
            val doc = Jsoup.parse(html, EXAM_PORTAL_INDEX)
            val candidateIndexes = doc.select("a[href]")
                .mapNotNull { a ->
                    val href = a.attr("href").trim()
                    val resolved = runCatching { URL(URL(EXAM_PORTAL_INDEX), encodePath(href)).toString() }.getOrNull()
                        ?: return@mapNotNull null
                    val lower = resolved.lowercase(Locale.US)
                    if (!lower.startsWith("https://")) return@mapNotNull null
                    if (!lower.contains("datesheet")) return@mapNotNull null
                    if (lower.contains(".pdf") || lower.contains(".html") || lower.contains(".php") || lower.contains("spc")) return@mapNotNull null
                    val isPgLink = lower.contains("/pg") || lower.contains("_pg")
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
            if (runCatching { http.get(url, retries = 0).code in 200..299 }.getOrDefault(false)) {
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

    private val adminBracketNoteRe = Regex(
        "\\((?:MEANT\\s+FOR|FOR\\s+REGULAR|AD\\.\\s*IN)[^)]*\\)?",
        RegexOption.IGNORE_CASE
    )
    private val orphanAdminTailRe = Regex(
        "\\b(?:MEANT\\s+FOR\\s+SOL\\b[^)]*|SOL\\s+STUDENTS\\s+ONLY[^)]*|ONLY\\s+AD\\.\\s*IN\\s+\\d{4}[^)]*)\\)?",
        RegexOption.IGNORE_CASE
    )

    private fun stripAdminNotes(raw: String): String =
        raw.replace(adminBracketNoteRe, " ")
            .replace(orphanAdminTailRe, " ")

    private fun nameWords(raw: String): List<String> =
        stripAdminNotes(raw).lowercase(Locale.US).map { if (it.isLetterOrDigit()) it else ' ' }
            .joinToString("").split(' ').filter { it.isNotBlank() }

    private fun isAdjacentTransposition(x: String, y: String): Boolean {
        if (x.length < 4 || x.length != y.length) return false
        var first = -1
        var second = -1
        for (i in x.indices) {
            if (x[i] != y[i]) {
                when {
                    first < 0 -> first = i
                    second < 0 -> second = i
                    else -> return false
                }
            }
        }
        return first >= 0 && second == first + 1 && x[first] == y[second] && x[second] == y[first]
    }

    private fun romanDigitEqual(x: String, y: String): Boolean =
        (x == "1" && y == "i") || (x == "i" && y == "1") ||
            (x == "2" && y == "ii") || (x == "ii" && y == "2") ||
            (x == "3" && y == "iii") || (x == "iii" && y == "3") ||
            (x == "4" && y == "iv") || (x == "iv" && y == "4")

    private fun tokensAgree(x: String, y: String): Boolean =
        x == y ||
            romanDigitEqual(x, y) ||
            (x.length >= 5 && y.length >= 5 && editDistance(x, y) <= 2) ||
            isAdjacentTransposition(x, y)

    /**
     * Whether the name printed on a sheet row is the paper the portal names for that code. Case,
     * spacing, punctuation and a name broken across a line wrap are the same paper. A different
     * name is not, and neither side is thrown away on that account.
     */
    private fun containsNonLatinLetter(raw: String): Boolean =
        raw.any { ch -> ch.isLetter() && ch.code > 0x024F }

    internal fun samePaperName(rowName: String, portalName: String): NameVerdict {
        val a = nameWords(rowName)
        val b = nameWords(portalName)
        if (a.isEmpty() || b.isEmpty()) return NameVerdict.UNKNOWN
        if (a == b) return NameVerdict.SAME
        if (containsNonLatinLetter(rowName) != containsNonLatinLetter(portalName)) {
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
            if (differing.size == 1 && tokensAgree(a[differing[0]], b[differing[0]])) {
                return NameVerdict.SAME
            }
        }
        // The sheet prints a subject column and the semester before the paper name, and a long
        // name wraps onto the next line, so the row's own words are the name's beginning with
        // something in front of it. Find where the portal's name starts in the row and compare
        // from there, allowing one misspelled word. A row that stops early because of a line wrap
        // is still the same paper; a row that disagrees on a word is not.
        val start = a.indexOfFirst { word -> tokensAgree(word, b.first()) }
        if (start >= 0) {
            var i = start
            var j = 0
            var agrees = true
            while (j < b.size && i < a.size) {
                if (!tokensAgree(a[i], b[j])) {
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

    internal var acceptUnverifiableNames: Boolean = true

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

    internal fun arabicSemester(raw: String): String {
        val v = raw.trim().uppercase(Locale.US)
        if (v.isEmpty()) return ""
        v.toIntOrNull()?.let { return it.toString() }
        when (v) {
            "I" -> return "1"; "II" -> return "2"; "III" -> return "3"; "IV" -> return "4"
            "V" -> return "5"; "VI" -> return "6"; "VII" -> return "7"; "VIII" -> return "8"
        }
        if (v.contains("PART")) return ""
        return CourseTimetableEngine.parseSemesterToken(raw)?.toString().orEmpty()
    }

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

    private val solWordRe = Regex("(?:^|[^a-z0-9])sol(?:[^a-z0-9]|$)", RegexOption.IGNORE_CASE)
    private val ncwebWordRe = Regex("(?:^|[^a-z0-9])ncweb(?:[^a-z0-9]|$)", RegexOption.IGNORE_CASE)
    private val regularWordRe = Regex("(?:^|[^a-z0-9])regular(?:[^a-z0-9]|$)", RegexOption.IGNORE_CASE)

    private fun isExcludedDistanceSheet(label: String, path: String = ""): Boolean {
        val hasDistance = solWordRe.containsMatchIn(label) ||
            solWordRe.containsMatchIn(path) ||
            ncwebWordRe.containsMatchIn(label) ||
            ncwebWordRe.containsMatchIn(path)
        if (!hasDistance) return false
        // PG occasionally publishes a combined "(Regular, SOL)" sheet for M.Com/Sanskrit;
        // UG SOL sheets (including SOL SIG CBCS) are SOL-only and never carry "Regular".
        val explicitlyRegular = regularWordRe.containsMatchIn(label)
        return !explicitlyRegular
    }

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
            if (!seen.add(url)) continue
            onLink(label, path, url)
        }
    }

    internal fun discoverAllSheets(doc: Document, baseUrl: String): List<ExamSheetLink> {
        val out = ArrayList<ExamSheetLink>()
        collectSheetLinks(doc, baseUrl) { label, path, url ->
            if (!isSheetForAnotherSitting(label, path, "")) {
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

    private fun norm(s: String): String =
        s.lowercase(Locale.US).replace("&", "and").filter { it.isLetterOrDigit() }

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

    private val EXAM_TYPE_OTHER_RE = Regex(
        "ex[- ]?student|exstudent|re-?appear|repeater|essential[- ]?repeat|improvement|erstwhile|" +
            "leftover|centenary[- ]?chance|special[- ]?chance|clash",
        RegexOption.IGNORE_CASE
    )
    private val SOL_ONLY_ROW_RE = Regex(
        "(?:meant\\s+for\\s+sol|sol\\s+students\\s+only)",
        RegexOption.IGNORE_CASE
    )
    private val ESSENTIAL_REPEAT_ROW_RE = Regex(
        "essential\\s*repeat",
        RegexOption.IGNORE_CASE
    )

    /**
     * A sheet that belongs to a different sitting entirely: SOL, NCWEB, ex-students, reappear,
     * essential repeat/clash, or improvement candidates. ARSD is a regular college, so SOL-only
     * and repeat/clash schedules are never shown or read for regular students.
     */
    internal fun isSheetForAnotherSitting(label: String, path: String, course: String): Boolean {
        val l = norm(label)
        val p = path.lowercase(Locale.US)
        if (EXAM_TYPE_OTHER_RE.containsMatchIn(label) ||
            EXAM_TYPE_OTHER_RE.containsMatchIn(l) ||
            EXAM_TYPE_OTHER_RE.containsMatchIn(p)
        ) return true
        if (isExcludedDistanceSheet(label, path) && !solWordRe.containsMatchIn(course) && !ncwebWordRe.containsMatchIn(course)) {
            return true
        }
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
        if (isSheetForAnotherSitting(label, path, course)) return 0

        var s = 0
        val isClash = l.contains("clash")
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
            return if (isClash) s.coerceAtMost(5).coerceAtLeast(1) else s.coerceAtLeast(0)
        }

        val hons = c.contains("hons") || c.contains("honours") ||
            c.startsWith("bah") || c.startsWith("bcomh") || c.startsWith("bsch")
        val prog = c.contains("prog") || c.startsWith("bap") || c.startsWith("bcomp") || c.startsWith("bscp")
        val degree = when {
            c.contains("bcom") -> if (hons) "bcomhons" else "bcom"
            c.contains("bsc") || c.contains("bachelorofscience") -> if (hons) "bschons" else "bsc"
            c.contains("bvoc") || c.contains("vocational") -> "bvoc"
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
                "bvoc" -> l.contains("bvoc") || l.contains("vocational")
                "pg" -> {
                    val subjectWords = Regex("[a-z]{4,}").findAll(course.lowercase(Locale.US))
                        .map { it.value }
                        .filter { it !in setOf("master", "science", "arts", "commerce", "hons", "honours") }
                        .toList()
                    subjectWords.isNotEmpty() && subjectWords.any { l.contains(it) }
                }
                else -> l.contains(degree)
            }
            if (hit) s += 60 else if (degree == "pg") s += 20
        }
        if (isClash) return s.coerceAtMost(5).coerceAtLeast(1)
        return s.coerceAtLeast(0)
    }

    private fun encodePath(path: String): String {
        val qIdx = path.indexOf('?')
        val pathOnly = if (qIdx >= 0) path.substring(0, qIdx) else path
        val query = if (qIdx >= 0) path.substring(qIdx) else ""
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

    private fun textOf(bytes: ByteArray): String {
        PDDocument.load(ByteArrayInputStream(bytes), MemoryUsageSetting.setupTempFileOnly()).use { doc ->
            val stripper = PDFTextStripper()
            stripper.sortByPosition = true
            return stripper.getText(doc)
        }
    }

    private val codeRe = Regex("\\b(?:\\d{8,10}|\\d{3}-\\d{3}-\\d{4})\\b")
    private val fullDateRe = Regex("\\b(\\d{1,2})[-/.](\\d{1,2})[-/.](\\d{4})\\b")
    private val inlinePartDateRe = Regex("(?:^|\\s)(\\d{2}-\\d{2}-)(?=\\s|$)")
    private val timeRe = Regex("\\b(\\d{1,2}:\\d{2})\\s*(AM|PM)\\b", RegexOption.IGNORE_CASE)
    private val bareTimeRe = Regex("\\b(\\d{1,2}:\\d{2})\\b")
    private val meridiemRe = Regex("^(AM|PM)$", RegexOption.IGNORE_CASE)
    private val headerRe = Regex("DATE\\s*OF\\s*EXAM\\s*:?\\s*(.+)", RegexOption.IGNORE_CASE)
    private val headerDateRe = Regex("(\\d{1,2})(?:ST|ND|RD|TH)?\\s+([A-Za-z]+),?\\s*(\\d{4})", RegexOption.IGNORE_CASE)
    private val lineYearPrefixRe = Regex("^(\\d{4})(?:\\s+(AM|PM))?(?=\\s|$)", RegexOption.IGNORE_CASE)
    private val proseTimingRe = Regex("commencement|timings\\s+are", RegexOption.IGNORE_CASE)
    private val lineSemPrefixRe = Regex("^([1-8])(?=\\s|$)")
    private val tableHeaderRe = Regex(
        "UNIQUE\\s+PAPER\\s+CODE|PAPER\\s+DESCRIPTION|^DATE(?:\\s+OF)?\\s+EXAM|^START\\s+TIME$|^PRINTED:",
        RegexOption.IGNORE_CASE
    )
    private val leadingDateBareTimeRe = Regex("^\\s*(?:\\d{2}-\\d{2}-\\s+)?\\d{1,2}:\\d{2}(?=\\s|$)")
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

    private fun parseInlineDate(line: String, preferLast: Boolean = false): String? {
        val matches = fullDateRe.findAll(line).toList()
        if (matches.isNotEmpty()) {
            val m = if (preferLast) matches.last() else matches.first()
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

    private data class BlockFragment(
        val rawText: String,
        val words: List<String>,
        val isMixedCol: Boolean,
        val isAfterCode: Boolean
    )

    private fun cleanRowFragment(raw: String, stripLeadingSem: Boolean = false): String {
        var s = raw
            .replace(fullDateRe, " ")
            .replace(timeRe, " ")
            .replace(inlinePartDateRe, " ")
            .replace(lineYearPrefixRe, " ")
            .replace(leadingDateBareTimeRe, " ")
            .replace(bareTimeRe, " ")
            .replace(codeRe, " ")
        if (stripLeadingSem) {
            s = s.replace(lineSemPrefixRe, " ")
        }
        return s.replace(Regex("\\s+"), " ").trim(' ', '-', ':', '|', '/')
    }

    private fun extractRowFragments(
        lines: List<String>,
        lineIdx: Int,
        sectionStartIdx: Int,
        codeMatch: MatchResult
    ): List<BlockFragment> {
        val line = lines[lineIdx]
        val afterRaw = line.substring(codeMatch.range.last + 1).trimStart(' ', '/', '-')
        val afterClean = afterRaw
            .replace(fullDateRe, " ")
            .replace(timeRe, " ")
            .replace(codeRe, " ")
            .replace(Regex("\\s+"), " ")
            .trim(' ', '-', ':', '|', '/')
        val afterIsDualSlash = line.substring(codeMatch.range.last + 1).trimStart().startsWith("/")

        // Walk backward to the start of THIS row (stop before previous code row, YYYY AM/PM line,
        // section header, or table column headers). Once we pass THIS row's DD-MM- / full date
        // line, allow at most 1 wrapped overflow line just above it.
        val beforeIndices = ArrayList<Int>()
        var seenOwnDateLine = fullDateRe.containsMatchIn(line) || inlinePartDateRe.containsMatchIn(line)
        var k = lineIdx - 1
        var steps = 0
        while (k >= sectionStartIdx && steps < 3) {
            val l = lines[k]
            if (headerRe.containsMatchIn(l) || tableHeaderRe.containsMatchIn(l)) break
            val hasYearPrefix = lineYearPrefixRe.containsMatchIn(l)
            val hasCode = codeRe.containsMatchIn(l)
            // If this line is a wrapped dual-code partner (`... code1 /` separated by semester line),
            // stop before it unless we didn't see our own date/title yet.
            if (hasYearPrefix) break
            if (hasCode) {
                val isDualPartnerAbove = k == lineIdx - 2 &&
                    lineYearPrefixRe.containsMatchIn(line) &&
                    lineSemPrefixRe.containsMatchIn(lines[lineIdx - 1])
                if (!isDualPartnerAbove) break
                k--
                steps++
                continue
            }
            val hasDate = fullDateRe.containsMatchIn(l) || inlinePartDateRe.containsMatchIn(l)
            beforeIndices.add(k)
            if (seenOwnDateLine) {
                // Allow at most 1 pure overflow line above the row's date line.
                if (hasDate) break
                break
            }
            if (hasDate) seenOwnDateLine = true
            k--
            steps++
        }
        beforeIndices.reverse()

        // Walk forward inside the current row (stop before section/table headers, next row's date,
        // or next row's paper code).
        val afterIndices = ArrayList<Int>()
        var seenYearLine = false
        var f = lineIdx + 1
        var fSteps = 0
        while (f < lines.size && fSteps < 3) {
            val l = lines[f]
            if (headerRe.containsMatchIn(l) || tableHeaderRe.containsMatchIn(l)) break
            if (fullDateRe.containsMatchIn(l) || inlinePartDateRe.containsMatchIn(l)) break
            val hasCode = codeRe.containsMatchIn(l)
            if (hasCode) {
                // Dual-code partner line `YYYY AM code2 ...` inside same row.
                if (afterIsDualSlash && f <= lineIdx + 2 && lineYearPrefixRe.containsMatchIn(l)) {
                    afterIndices.add(f)
                    seenYearLine = true
                    f++
                    fSteps++
                    continue
                }
                break
            }
            afterIndices.add(f)
            if (seenYearLine) break
            if (lineYearPrefixRe.containsMatchIn(l)) seenYearLine = true
            f++
            fSteps++
        }

        val out = ArrayList<BlockFragment>()
        for (bi in beforeIndices) {
            val rawLine = lines[bi]
            val mixed = fullDateRe.containsMatchIn(rawLine) || inlinePartDateRe.containsMatchIn(rawLine)
            val cleaned = cleanRowFragment(rawLine, stripLeadingSem = bi == lineIdx - 1)
            val words = nameWords(cleaned)
            if (cleaned.isNotBlank() && words.isNotEmpty()) {
                out.add(BlockFragment(cleaned, words, isMixedCol = mixed, isAfterCode = false))
            } else if (containsNonLatinLetter(cleaned)) {
                out.add(BlockFragment(cleaned, emptyList(), isMixedCol = mixed, isAfterCode = false))
            }
        }
        if (afterClean.isNotBlank()) {
            out.add(BlockFragment(afterClean, nameWords(afterClean), isMixedCol = false, isAfterCode = true))
        }
        for (ai in afterIndices) {
            val rawLine = lines[ai]
            val mixed = lineYearPrefixRe.containsMatchIn(rawLine)
            val cleaned = cleanRowFragment(rawLine, stripLeadingSem = afterIsDualSlash && ai == lineIdx + 1)
            val words = nameWords(cleaned)
            if (cleaned.isNotBlank() && words.isNotEmpty()) {
                out.add(BlockFragment(cleaned, words, isMixedCol = mixed, isAfterCode = false))
            } else if (containsNonLatinLetter(cleaned)) {
                out.add(BlockFragment(cleaned, emptyList(), isMixedCol = mixed, isAfterCode = false))
            }
        }
        return out
    }

    private fun joinFragmentsWithMidWordMerge(
        fragments: List<BlockFragment>,
        expectedWords: List<String>
    ): String {
        if (fragments.isEmpty()) return ""
        val sb = StringBuilder()
        var prevRaw = ""
        for (frag in fragments) {
            val cur = frag.rawText
            if (cur.isEmpty()) continue
            if (sb.isEmpty()) {
                sb.append(cur)
            } else {
                val tail = prevRaw.substringAfterLast(' ')
                val head = cur.substringBefore(' ')
                val merged = (tail + head).lowercase(Locale.US).filter { it.isLetterOrDigit() }
                val shouldGlue = tail.isNotEmpty() && head.isNotEmpty() &&
                    tail.all { it.isLetter() } && head.all { it.isLetter() } &&
                    tail.lowercase(Locale.US) !in expectedWords &&
                    head.lowercase(Locale.US) !in expectedWords &&
                    expectedWords.any { tokensAgree(merged, it) }
                if (!shouldGlue) sb.append(' ')
                sb.append(cur)
            }
            prevRaw = cur
        }
        return sb.toString().trim()
    }

    private fun matchOrderedFragments(
        fragments: List<BlockFragment>,
        expectedWords: List<String>
    ): Boolean {
        if (fragments.isEmpty() || expectedWords.isEmpty()) return false
        // Build word lists with mid-word boundary merges (e.g. "TOXIC SUBSTANCES AND H" + "UMAN HEALTH").
        val mergedWordLists = fragments.map { it.words.toMutableList() }.toMutableList()
        for (i in 0 until mergedWordLists.lastIndex) {
            val a = mergedWordLists[i]
            val b = mergedWordLists[i + 1]
            if (a.isNotEmpty() && b.isNotEmpty()) {
                val w1 = a.last()
                val w2 = b.first()
                if (w1.all { it.isLetter() } && w2.all { it.isLetter() }) {
                    val combined = w1 + w2
                    if (w1 !in expectedWords && w2 !in expectedWords &&
                        expectedWords.any { tokensAgree(combined, it) }
                    ) {
                        a[a.lastIndex] = combined
                        b.removeAt(0)
                    }
                }
            }
        }
        val afterCodeIdx = fragments.indexOfFirst { it.isAfterCode && it.words.isNotEmpty() }

        for (startFrag in fragments.indices) {
            if (afterCodeIdx >= 0 && startFrag > afterCodeIdx) break
            val startWords = mergedWordLists[startFrag]
            for (startTok in startWords.indices) {
                if (!tokensAgree(startWords[startTok], expectedWords[0])) continue
                var j = 0
                var fi = startFrag
                var ti = startTok
                var usedMixedSkip = false
                var matchedAfterCode = afterCodeIdx < 0
                var aborted = false
                while (fi < fragments.size && j < expectedWords.size) {
                    val words = mergedWordLists[fi]
                    if (ti >= words.size) {
                        fi++
                        ti = 0
                        continue
                    }
                    if (fi > startFrag && ti == 0 && fragments[fi].isMixedCol) {
                        val matchPos = words.indexOfFirst { tokensAgree(it, expectedWords[j]) }
                        if (matchPos < 0) {
                            // Pure Subject-column text on a date/year column line (e.g. COMPUTER / SCIENCE).
                            usedMixedSkip = true
                            fi++
                            ti = 0
                            continue
                        }
                        if (matchPos > 0) {
                            // Skip leading Subject words before the Description column resumes.
                            usedMixedSkip = true
                            ti = matchPos
                        }
                    }
                    while (ti < words.size && j < expectedWords.size) {
                        if (!tokensAgree(words[ti], expectedWords[j])) {
                            aborted = true
                            break
                        }
                        if (fi == afterCodeIdx) matchedAfterCode = true
                        j++
                        ti++
                    }
                    if (aborted) break
                    fi++
                    ti = 0
                }
                if (aborted || !matchedAfterCode) continue
                if (j == expectedWords.size) return true
                if (!usedMixedSkip && j >= 2 && j == fragments.drop(startFrag).sumOf { it.words.size } - startTok) {
                    return true
                }
            }
        }
        return false
    }

    private fun verifyBlockPaperName(
        fragments: List<BlockFragment>,
        rawDirectLine: String,
        expectedName: String
    ): NameVerdict {
        if (expectedName.isBlank()) return NameVerdict.UNKNOWN
        val afterDirect = fragments.firstOrNull { it.isAfterCode }?.rawText.orEmpty()
        if (afterDirect.isNotBlank()) {
            val v = samePaperName(afterDirect, expectedName)
            if (v == NameVerdict.SAME || v == NameVerdict.UNVERIFIABLE) return v
        } else if (rawDirectLine.isNotBlank()) {
            // Check raw direct line only when no mixed-column lines contradict, e.g. non-Latin on line.
            if (containsNonLatinLetter(rawDirectLine) != containsNonLatinLetter(expectedName)) {
                return NameVerdict.UNVERIFIABLE
            }
        }
        val expectedWords = nameWords(expectedName)
        if (expectedWords.isEmpty()) return NameVerdict.UNKNOWN
        val allText = joinFragmentsWithMidWordMerge(fragments, expectedWords)
        if (allText.isNotBlank()) {
            val pureOnly = fragments.filter { !it.isMixedCol }
            if (pureOnly.isNotEmpty()) {
                val pureJoined = joinFragmentsWithMidWordMerge(pureOnly, expectedWords)
                if (samePaperName(pureJoined, expectedName) == NameVerdict.SAME) return NameVerdict.SAME
            }
            val allVerdict = samePaperName(allText, expectedName)
            if (allVerdict == NameVerdict.SAME) return NameVerdict.SAME
            if (allVerdict == NameVerdict.UNVERIFIABLE &&
                containsNonLatinLetter(allText) != containsNonLatinLetter(expectedName)
            ) {
                return NameVerdict.UNVERIFIABLE
            }
        }
        if (matchOrderedFragments(fragments, expectedWords)) return NameVerdict.SAME
        return NameVerdict.DIFFERENT
    }

    private fun resolveBlockDate(
        lines: List<String>,
        lineIdx: Int,
        rowDate: String?,
        pendingDate: String?,
        announcedDate: String?,
        headerDate: String?
    ): String? {
        if (rowDate != null) return rowDate
        if (pendingDate != null) {
            for (k in (lineIdx + 1)..minOf(lines.lastIndex, lineIdx + 2)) {
                val l = lines[k]
                if (headerRe.containsMatchIn(l) || fullDateRe.containsMatchIn(l) || inlinePartDateRe.containsMatchIn(l)) break
                lineYearPrefixRe.find(l)?.let { yr ->
                    return pendingDate + yr.groupValues[1]
                }
            }
        }
        return announcedDate ?: headerDate
    }

    private fun resolveBlockTime(
        lines: List<String>,
        lineIdx: Int,
        rowTime: String?,
        pendingTime: String?,
        carryTime: String?,
        headerTime: String?
    ): String {
        if (rowTime != null) return rowTime
        if (pendingTime != null) {
            for (k in (lineIdx + 1)..minOf(lines.lastIndex, lineIdx + 2)) {
                val l = lines[k]
                if (headerRe.containsMatchIn(l) || fullDateRe.containsMatchIn(l) ||
                    inlinePartDateRe.containsMatchIn(l) || bareTimeRe.containsMatchIn(l)
                ) break
                lineYearPrefixRe.find(l)?.groupValues?.get(2)?.takeIf { it.isNotEmpty() }?.let { mer ->
                    return "$pendingTime ${mer.uppercase(Locale.US)}"
                }
                meridiemRe.find(l)?.let { mer ->
                    return "$pendingTime ${mer.value.uppercase(Locale.US)}"
                }
            }
        }
        return carryTime ?: headerTime ?: ""
    }

    private fun resolveRowSemester(
        lines: List<String>,
        lineIdx: Int,
        codeMatch: MatchResult,
        preferredSemester: String = ""
    ): String {
        val line = lines[lineIdx]
        val beforeCode = line.substring(0, codeMatch.range.first)
        fun extractSemFromPrefix(prefix: String): String? {
            Regex("(?:^|\\s)([1-8](?:\\s*[/,&]\\s*[1-8])+)\\s*$").find(prefix)?.groupValues?.get(1)?.let { multi ->
                val parts = multi.split('/', ',', '&').map { it.trim() }.filter { it.isNotEmpty() }
                if (preferredSemester.isNotBlank() && preferredSemester in parts) return preferredSemester
                return parts.firstOrNull()
            }
            return Regex("(?:^|\\s)([1-8])\\s*$").find(prefix)?.groupValues?.get(1)
        }
        extractSemFromPrefix(beforeCode)?.let { return it }
        // Dual-code on same line: "5 2036000002 / 2036001002"
        if (beforeCode.trimEnd().endsWith("/")) {
            val beforeSlash = beforeCode.substringBeforeLast('/')
            val priorCode = codeRe.findAll(beforeSlash).lastOrNull()
            if (priorCode != null) {
                val beforePrior = beforeSlash.substring(0, priorCode.range.first)
                extractSemFromPrefix(beforePrior)?.let { return it }
            }
        }
        // Dual-code wrapped across lines (e.g. SEC/VAC "code1 /" -> "1" -> "2026 AM code2").
        val afterCode = line.substring(codeMatch.range.last + 1)
        if (afterCode.trimStart().startsWith("/") && lineIdx + 1 < lines.size) {
            val next = lines[lineIdx + 1]
            if (!codeRe.containsMatchIn(next) && !headerRe.containsMatchIn(next) &&
                !fullDateRe.containsMatchIn(next) && !inlinePartDateRe.containsMatchIn(next)
            ) {
                lineSemPrefixRe.find(next)?.groupValues?.get(1)?.let { return it }
            }
        }
        if (lineIdx >= 2 && codeRe.containsMatchIn(lines[lineIdx - 2]) &&
            lines[lineIdx - 2].contains('/')
        ) {
            val mid = lines[lineIdx - 1]
            if (!codeRe.containsMatchIn(mid) && !headerRe.containsMatchIn(mid) &&
                !fullDateRe.containsMatchIn(mid) && !inlinePartDateRe.containsMatchIn(mid)
            ) {
                lineSemPrefixRe.find(mid)?.groupValues?.get(1)?.let { return it }
            }
        }
        return ""
    }

    internal fun parsePdfText(
        text: String,
        sheet: String,
        sheetUrl: String,
        targets: List<String>,
        hisSemester: String = "",
        // The paper names the portal gives for these codes, so a row can be checked against the
        // paper it claims to be and not only against its code.
        expectedNames: Map<String, String> = emptyMap()
    ): List<ExamEntry> {
        val targetSet = targets.toSet()
        val out = ArrayList<ExamEntry>()
        val lines = text.split('\n').map { stripUrlFragments(it.trim()) }.filter { it.isNotEmpty() }
        var headerDate: String? = null
        var headerTime: String? = null
        var pendingDate: String? = null
        var pendingTime: String? = null
        var carryTime: String? = null
        var sectionMeridiem: String? = null
        var announcedDate: String? = null
        var sectionStartIdx = 0

        for ((lineIdx, line) in lines.withIndex()) {
            var rowDate: String? = null
            var rowTime: String? = null
            val codesOnLine = codeRe.findAll(line).toList()
            headerRe.find(line)?.let { m ->
                val rest = m.groupValues[1]
                headerDate = parseInlineDate(rest)
                headerTime = timeRe.find(rest)?.value?.uppercase(Locale.US)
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
                sectionStartIdx = lineIdx + 1
            }

            val isProseTimingNote = proseTimingRe.containsMatchIn(line)
            val fullDatesOnLine = fullDateRe.findAll(line).toList()
            val timesOnLine = if (isProseTimingNote) emptyList() else timeRe.findAll(line).toList()
            val isClashRow = fullDatesOnLine.size >= 2 && codesOnLine.isNotEmpty()

            if (timesOnLine.isNotEmpty()) {
                rowTime = (if (isClashRow) timesOnLine.last() else timesOnLine.first()).value.uppercase(Locale.US)
                pendingTime = null
            } else if (pendingTime != null && meridiemRe.matches(line)) {
                rowTime = "$pendingTime ${line.uppercase(Locale.US)}"
                pendingTime = null
            } else if (pendingTime != null && lineYearPrefixRe.find(line)?.groupValues?.get(2)?.isNotEmpty() == true) {
                val mer = lineYearPrefixRe.find(line)!!.groupValues[2].uppercase(Locale.US)
                rowTime = "$pendingTime $mer"
                pendingTime = null
            } else if (isProseTimingNote) {
                pendingTime = null
            } else {
                bareTimeRe.find(line)?.value?.let { bt ->
                    pendingTime = bt
                    if (sectionMeridiem != null) {
                        rowTime = "$bt $sectionMeridiem"
                        pendingTime = null
                    }
                }
            }
            if (rowTime != null) carryTime = rowTime

            var ownDate = parseInlineDate(line, preferLast = isClashRow)
            if (ownDate == null && pendingDate != null) {
                lineYearPrefixRe.find(line)?.let { yr ->
                    ownDate = pendingDate + yr.groupValues[1]
                }
            }
            val newPartDate = inlinePartDateRe.find(line)?.groupValues?.get(1)
            if (newPartDate != null && ownDate == null) {
                pendingDate = newPartDate
            }
            if (ownDate != null) {
                pendingDate = null
                if (codesOnLine.isEmpty()) announcedDate = ownDate else rowDate = ownDate
            }

            for (codeMatch in codesOnLine) {
                val rawCode = codeMatch.value
                val code = rawCode.filter { it.isDigit() }
                if (code !in targetSet) continue
                val date = resolveBlockDate(lines, lineIdx, rowDate, pendingDate, announcedDate, headerDate)
                    ?: continue
                if (out.any { it.code == code && it.dateText == date }) continue

                val normalizedHisSem = arabicSemester(hisSemester)
                val rowSemester = resolveRowSemester(lines, lineIdx, codeMatch, normalizedHisSem.trimStart('0'))
                if (normalizedHisSem.isBlank() || rowSemester.isBlank()) continue
                if (rowSemester.trimStart('0') != normalizedHisSem.trimStart('0')) continue

                val expectedName = expectedNames[code].orEmpty()
                val fragments = extractRowFragments(lines, lineIdx, sectionStartIdx, codeMatch)
                val blockText = joinFragmentsWithMidWordMerge(fragments, nameWords(expectedName))
                val beforeThisCode = line.substring(0, codeMatch.range.first).trimEnd()
                val isPartnerAfterSlash = beforeThisCode.endsWith("/") ||
                    (lineIdx >= 2 && lines[lineIdx - 2].contains('/') && lineYearPrefixRe.containsMatchIn(line))
                val rowMentionsSol = SOL_ONLY_ROW_RE.containsMatchIn(line) || SOL_ONLY_ROW_RE.containsMatchIn(blockText)
                val rowMentionsRegular = regularWordRe.containsMatchIn(line) || regularWordRe.containsMatchIn(blockText)
                if (rowMentionsSol && !rowMentionsRegular) {
                    // In regular SEC/VAC sheets, "code1 / code2 (MEANT FOR SOL STUDENTS ONLY)" pairs
                    // regular code1 before '/' with SOL-only code2 after '/'. Only code1 is regular.
                    val isFirstRegularHalf = !isPartnerAfterSlash &&
                        line.substring(codeMatch.range.last + 1).trimStart().startsWith("/")
                    if (!isFirstRegularHalf) continue
                }
                if (ESSENTIAL_REPEAT_ROW_RE.containsMatchIn(line) || ESSENTIAL_REPEAT_ROW_RE.containsMatchIn(blockText)) {
                    continue
                }
                // Practical-only papers have no written sitting, unless the registered portal paper
                // itself is a written course containing "Practical" (e.g. "Practical Aspects...").
                if (PRACTICAL_ONLY_RE.containsMatchIn(line) && !PRACTICAL_ONLY_RE.containsMatchIn(expectedName)) {
                    continue
                }
                if (PRACTICAL_ONLY_RE.containsMatchIn(blockText) && !PRACTICAL_ONLY_RE.containsMatchIn(expectedName)) {
                    continue
                }

                val verdict = verifyBlockPaperName(fragments, extractPaperDesc(line, rawCode), expectedName)
                val nameAcceptable = verdict == NameVerdict.SAME ||
                    (acceptUnverifiableNames && verdict == NameVerdict.UNVERIFIABLE)
                if (!nameAcceptable) continue
                val nameUnverified = verdict == NameVerdict.UNVERIFIABLE

                val time = resolveBlockTime(lines, lineIdx, rowTime, pendingTime, carryTime, headerTime)
                if (time.isBlank()) continue

                val displayDesc = fragments.firstOrNull { it.isAfterCode }?.rawText
                    ?.takeIf { it.length >= 4 }
                    ?: blockText.takeIf { it.length >= 4 }
                    ?: extractPaperDesc(line, rawCode)
                out.add(
                    ExamEntry(
                        code, displayDesc.take(85), date, time, sheet, sheetUrl,
                        millisOf(date, time), rowSemester, false, nameUnverified
                    )
                )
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
            val isProse = proseTimingRe.containsMatchIn(line)
            if (docTime == null && isProse && line.contains("COMMENCEMENT", true)) {
                timeRe.find(line)?.let { docTime = it.value.uppercase(Locale.US) }
            }
            headerRe.find(line)?.let { m ->
                val rest = m.groupValues[1]
                headerDate = parseInlineDate(rest)
                headerTime = timeRe.find(rest)?.value?.uppercase(Locale.US)
                announcedDate = null
            }
            val codesOnLine = codeRe.findAll(line).map { it.value }.toList()
            val fullDates = fullDateRe.findAll(line).toList()
            val times = if (isProse) emptyList() else timeRe.findAll(line).toList()
            val isClashRow = fullDates.size >= 2 && codesOnLine.isNotEmpty()
            if (times.isNotEmpty()) {
                rowTime = (if (isClashRow) times.last() else times.first()).value.uppercase(Locale.US)
            }
            val ownDate = parseInlineDate(line, preferLast = isClashRow)
            if (ownDate != null) {
                if (codesOnLine.isEmpty()) announcedDate = ownDate else rowDate = ownDate
            }

            val isSolOnlyCatalogLine = SOL_ONLY_ROW_RE.containsMatchIn(line) &&
                !regularWordRe.containsMatchIn(line) && !line.contains('/')
            if (isSolOnlyCatalogLine || ESSENTIAL_REPEAT_ROW_RE.containsMatchIn(line)) continue
            for (rawCode in codesOnLine) {
                val code = rawCode.filter { it.isDigit() }
                if (code.length !in 8..10) continue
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
        val compacted = beforeFrag.replace("-", "").replace(" ", "").replace("\u00A0", "")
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
            var h = hm.groupValues[1].split(':')[0].toInt()
            val m = hm.groupValues[1].split(':')[1]
            val pm = hm.groupValues[2].equals("PM", true)
            if (pm && h < 12) h += 12
            if (!pm && h == 12) h = 0
            "${h.toString().padStart(2, '0')}:$m"
        } else "00:00"
        val fmt = SimpleDateFormat("dd-MM-yyyy HH:mm", Locale.US).apply {
            timeZone = ist
            isLenient = false
        }
        return runCatching { fmt.parse("$dateText $hhmm")?.time ?: 0L }.getOrDefault(0L)
    }

    fun upcomingExams(entries: List<ExamEntry>, nowMillis: Long = System.currentTimeMillis()): List<ExamEntry> =
        entries.filter { it.whenMillis >= nowMillis }.sortedBy { it.whenMillis }

    /** Calendar-day difference in Asia/Kolkata so an exam tomorrow morning never shows "Today". */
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
    internal const val SHEET_CACHE_SCHEMA = 5

    fun encode(r: ExamResult): String {
        val o = JSONObject()
        o.put("schema", SHEET_CACHE_SCHEMA)
        o.put("fetchedAt", r.fetchedAt)
        o.put("problem", r.problem)
        o.put("sourceIndexUrl", r.sourceIndexUrl)
        o.put("missing", JSONArray(r.missing))
        o.put("sheets", JSONArray(r.sheetsRead))
        o.put("skipped", JSONArray(r.skippedSheets))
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
                put("sem", e.semesterText)
                put("semUnverified", e.semesterUnverified)
                put("nameUnverified", e.nameUnverified)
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
                put("sem", e.semesterText)
                put("semUnverified", e.semesterUnverified)
                put("nameUnverified", e.nameUnverified)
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
                    semesterText = e.optString("sem"),
                    semesterUnverified = e.optBoolean("semUnverified", false),
                    nameUnverified = e.optBoolean("nameUnverified", false)
                )
            )
        }
        val missing = ArrayList<String>()
        o.optJSONArray("missing")?.let { for (i in 0 until it.length()) it.optString(i).takeIf { v -> v.isNotBlank() }?.let(missing::add) }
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
            sheetsRead = sheets,
            skippedSheets = skipped,
            allSheets = allSheets,
            catalog = catalog,
            sourceIndexUrl = o.optString("sourceIndexUrl"),
            fetchedAt = o.optLong("fetchedAt"),
            problem = o.optString("problem")
        )
    }.getOrNull()
}
