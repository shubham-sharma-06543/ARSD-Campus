package com.arsdportal.data

import com.arsdportal.core.NetworkClient
import com.arsdportal.core.SemesterText
import com.arsdportal.core.RequestCancelledException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Beta Auto-Timetable Engine:
 * Automatically computes current Indian academic year (updating every July & Jan)
 * and Odd/Even semester term, matches the student's ARSD course `.xlsx` workbook,
 * detects section (`A`/`B`/`C`) and year-vs-semester tabs (`I-A`, `III-B`, `II(H)A`),
 * extracts structured subject, time, teacher, room, and merges GE / SEC / VAC / AEC EVS schedules.
 */
object CourseTimetableEngine {

    /**
     * One fetch of a sheet per day. The sheets change a few times a term, so a second download in
     * the same day is cost with no new information. While the cache is under a day old no request
     * is made at all, so a repost in the middle of the day is picked up on the next day's fetch or
     * on a pull to refresh, not before. Catching a mid-day repost would need a conditional request,
     * which is a separate decision.
     */
    const val CACHE_TTL_MILLIS = 24L * 60 * 60 * 1000L
    private const val MAX_XLSX_BYTES = 10_000_000

    data class AcademicSessionInfo(
        val academicYear: String, // e.g. "2026-27"
        val isOddTerm: Boolean,   // true = July-Dec (Sem 1,3,5,7); false = Jan-June (Sem 2,4,6,8)
        val termLabel: String
    )

    data class ParsedCellInfo(
        val subject: String,
        val teacher: String,
        val room: String,
        val type: String,
        val isElectivePlaceholder: Boolean,
        /**
         * The paper named after its category in an elective slot - "HINDI" in "GE-HINDI" - so the
         * slot can be lined up against the elective workbook instead of sitting there unnamed.
         */
        val electiveName: String = ""
    )

    fun currentAcademicSession(nowMillis: Long = System.currentTimeMillis()): AcademicSessionInfo {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).apply {
            timeInMillis = nowMillis
        }
        val year = cal.get(Calendar.YEAR)
        val monthOneBased = cal.get(Calendar.MONTH) + 1
        val isOdd = monthOneBased >= 7
        val startYear = if (isOdd) year else year - 1
        val nextShort = (startYear + 1) % 100
        val yrLabel = String.format(Locale.US, "%d-%02d", startYear, nextShort)
        val termLabel = if (isOdd) "Odd Sem (Jul–Dec)" else "Even Sem (Jan–May)"
        return AcademicSessionInfo(yrLabel, isOdd, termLabel)
    }

    suspend fun buildForStudent(
        snapshot: Snapshot?,
        deptLinksInput: List<DepartmentTimetableLink>,
        courseOverride: String = "",
        semesterOverride: Int? = null,
        sectionOverride: String = "",
        forceDownload: Boolean = false,
        nowMillis: Long = System.currentTimeMillis(),
        store: SecureStore? = null,
        http: NetworkClient = NetworkClient(),
        website: CollegeWebsiteClient = CollegeWebsiteClient(http)
    ): AutoTimetableResult = withContext(Dispatchers.IO) {
        val session = currentAcademicSession(nowMillis)
        val profile = snapshot?.profile ?: Profile()
        val desiredCourse = courseOverride.trim()
            .ifBlank { profile.courseName.ifBlank { profile.courseCode } }

        val links = if (forceDownload || deptLinksInput.isEmpty() || deptLinksInput.any { it.title.equals("VIEW", true) }) {
            try {
                website.fetchDepartmentTimetables().also {
                    if (it.isNotEmpty()) store?.saveDepartmentTimetables(it)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: RequestCancelledException) {
                throw e
            } catch (_: Throwable) {
                deptLinksInput
            }
        } else deptLinksInput

        if (links.isEmpty()) {
            return@withContext AutoTimetableResult(
                sessionLabel = "${session.academicYear} · ${session.termLabel}",
                courseLabel = desiredCourse,
                problem = "Could not load department timetable index from arsdcollege.ac.in. Check internet and tap Refresh.",
                fetchedAt = nowMillis
            )
        }

        if (desiredCourse.isBlank()) {
            return@withContext AutoTimetableResult(
                sessionLabel = "${session.academicYear} · ${session.termLabel}",
                problem = "Select your course above to load your official timetable.",
                fetchedAt = nowMillis
            )
        }

        val warnings = ArrayList<String>()
        val sourceSheets = ArrayList<String>()
        val portalSemStated = parseSemesterToken(profile.semester) != null
        val rawPortalSem = semesterOverride ?: resolveSemesterNumber(profile.semester, profile.part, session.isOddTerm)
        val statedSection = sectionOverride.trim().ifBlank { inferStudentSection(snapshot) }
        val detectedSection = statedSection.uppercase(Locale.US).ifBlank { "A" }
        // Neither of these is the student's own unless the portal said so. A section it does
        // not print, and a semester worked out from the part instead of read, both mean the
        // sheet below may belong to somebody else, and the screen says which sheet it is.
        // The source card already says the semester was worked out from the part and the current
        // term when that is what happened (semesterWasDerived), so there is no second strip saying
        // the same thing. One statement of a fact.
        if (statedSection.isBlank()) {
            warnings.add(
                "Your section is not printed on the portal, so this is section A's timetable. If you are in another section, pick yours above."
            )
        }
        if (semesterOverride == null && parseSemesterToken(profile.semester) == null) {
            warnings.add(
                "Your semester is not printed on the portal, so this is the timetable for semester $rawPortalSem, worked out from your part. Check that it is yours."
            )
        }

        val coreLink = pickCourseWorkbook(links, desiredCourse, session)
            ?: return@withContext AutoTimetableResult(
                sessionLabel = "${session.academicYear} · ${session.termLabel}",
                courseLabel = desiredCourse,
                semester = rawPortalSem,
                section = detectedSection,
                problem = "No matching Excel workbook found for \"$desiredCourse\" on arsdcollege.ac.in yet. Pick your course manually or open Department Sheets.",
                fetchedAt = nowMillis
            )

        val coreBytes = loadBytes(coreLink.url, forceDownload, store, http)
            ?: return@withContext AutoTimetableResult(
                sessionLabel = "${session.academicYear} · ${session.termLabel}",
                courseLabel = desiredCourse,
                semester = rawPortalSem,
                section = detectedSection,
                coreWorkbookTitle = coreLink.title,
                coreWorkbookUrl = coreLink.url,
                problem = "Could not download ${coreLink.title}. Check internet connection and try again.",
                fetchedAt = nowMillis
            )

        if (isLegacyXls(coreBytes)) {
            return@withContext AutoTimetableResult(
                sessionLabel = "${session.academicYear} · ${session.termLabel}",
                courseLabel = desiredCourse,
                semester = rawPortalSem,
                section = detectedSection,
                coreWorkbookTitle = coreLink.title,
                coreWorkbookUrl = coreLink.url,
                problem = "${coreLink.title} is an old-format Excel file, which this app cannot read. Tap 'Open source Excel' below to view it in your browser.",
                fetchedAt = nowMillis
            )
        }

        val coreWorkbook = runCatching { XlsxWorkbookParser.parse(coreBytes) }.getOrNull()
        if (coreWorkbook == null || coreWorkbook.sheets.isEmpty()) {
            return@withContext AutoTimetableResult(
                sessionLabel = "${session.academicYear} · ${session.termLabel}",
                courseLabel = desiredCourse,
                semester = rawPortalSem,
                section = detectedSection,
                coreWorkbookTitle = coreLink.title,
                coreWorkbookUrl = coreLink.url,
                problem = "Could not read sheets from ${coreLink.title}. Try opening the raw sheet directly.",
                fetchedAt = nowMillis
            )
        }

        // If user didn't force semester, verify whether workbook's parity matches portal semester cleanly.
        var targetSem = rawPortalSem
        var targetSheet = pickBestSheet(coreWorkbook.sheets, targetSem, detectedSection)
        if (targetSheet == null && semesterOverride == null) {
            val altSem = if (session.isOddTerm && targetSem % 2 == 0) {
                (targetSem + 1).coerceAtMost(7)
            } else if (!session.isOddTerm && targetSem % 2 == 1) {
                (targetSem + 1).coerceAtMost(8)
            } else targetSem
            if (altSem != targetSem) {
                val altSheet = pickBestSheet(coreWorkbook.sheets, altSem, detectedSection)
                if (altSheet != null) {
                    warnings.add("The portal says semester $targetSem, but the college's sheet is for ${session.termLabel}. The app used the sheet for semester $altSem.")
                    targetSem = altSem
                    targetSheet = altSheet
                }
            }
        }

        val availSections = extractAvailableSections(coreWorkbook.sheets, targetSem)
        val chosenSection = if (availSections.isEmpty() || detectedSection in availSections) {
            detectedSection
        } else {
            availSections.first()
        }
        if (chosenSection != detectedSection) {
            // The section the student is in has no sheet, so another section's is shown. That is
            // somebody else's timetable, and it says so rather than passing for his.
            warnings.add(
                "The college's workbook for semester $targetSem has no section $detectedSection sheet" +
                    (if (availSections.isNotEmpty()) " (it has ${availSections.joinToString(", ")})" else "") +
                    ", so this is section $chosenSection's timetable, not yours."
            )
            targetSheet = pickBestSheet(coreWorkbook.sheets, targetSem, chosenSection) ?: targetSheet
        }
        if (targetSheet == null) {
            targetSheet = coreWorkbook.sheets.firstOrNull { it.daySchedules.isNotEmpty() } ?: coreWorkbook.sheets.first()
            // A sheet that holds several timetables names its semester inside each block, so the
            // block picker below is the one that answers; only a single-timetable sheet is a guess.
            if (splitBlocks(targetSheet).size <= 1) {
                warnings.add(
                    "The college's workbook has no sheet for semester $targetSem, so this is the \"${targetSheet.name}\" sheet instead. Check that it is your semester."
                )
            }
        }

        sourceSheets.add("${coreLink.title} (${targetSheet.name})")

        // The portal prints no section, so say which section this is and where it came from: the
        // sheet's own single section, or an assumption. A section the student cannot see the source
        // of is a section he cannot correct.
        if (statedSection.isBlank() && chosenSection == detectedSection) {
            warnings.add(
                if (availSections.size == 1) {
                    "Your portal record does not print a section. Semester $targetSem has only " +
                        "section $chosenSection in the college's workbook, so that is what is shown."
                } else {
                    "Your portal record does not print a section, and the college's workbook for " +
                        "semester $targetSem has sections ${availSections.joinToString(", ")}. " +
                        "Section $chosenSection is assumed, not read."
                }
            )
        }

        val facultyPapers = buildFacultyLookup(snapshot)
        // One sheet can hold several timetables stacked one under another. The block for this
        // student's semester and section is the one read; when no block says which it is, the
        // sheet is not read at all, because a week built from every block is four semesters in one.
        val chosenBlock = pickBlock(targetSheet, targetSem, chosenSection)
        if (chosenBlock == null) {
            warnings.add(
                "The \"${targetSheet.name}\" sheet holds several timetables and none of them says which semester and section it is, so no periods are shown."
            )
        } else if (chosenBlock.block !== targetSheet) {
            // The section is named only when the block itself stated it, never because it is the
            // section that was asked for.
            val where = "semester $targetSem" +
                (if (chosenBlock.matchedSection && chosenSection.isNotBlank()) " section $chosenSection" else "")
            warnings.add(
                "The \"${targetSheet.name}\" sheet holds several timetables; the one shown is the block for $where."
            )
        }
        // The sheet-level split decides only whether the sheet's semester can be trusted for
        // choosing the sheet. Once a block is chosen, the semester for what is displayed is the
        // block's, so a stacked sheet like the Chemistry workbook - which legitimately holds eight
        // timetables - is not reported to the student as a problem. If no block resolved, the
        // sheet-level evidence is what the student hears.
        targetSheet?.let { sheet ->
            if (chosenBlock == null) {
                val evidence = semesterEvidence(sheet)
                when {
                    evidence.disagrees -> warnings.add(
                        "The \"${sheet.name}\" tab does not agree with itself about its semester: " +
                            "${evidence.count} of its ${evidence.labelled} class labels say one semester and " +
                            "${evidence.runnerUpCount} say another, so the semester is not certain."
                    )
                    evidence.semester == null -> warnings.add(
                        "The \"${sheet.name}\" tab does not state its semester inside the sheet, so " +
                            "semester $targetSem was taken from the tab name. Check it against your portal record."
                    )
                    evidence.semester != targetSem -> warnings.add(
                        "The college's sheet for semester $targetSem states semester ${evidence.semester} in " +
                            "${evidence.count} of its ${evidence.labelled} class labels. It is shown as printed."
                    )
                }
            }
        }

        val extraction = chosenBlock?.let { extractClassesFromSheet(it.block, facultyPapers, snapshot) }
            ?: SheetExtraction(emptyList(), emptyList(), 0)
        val parsedClasses = extraction.classes
        if (parsedClasses.isEmpty()) {
            warnings.add(
                "No class times could be read from the \"${targetSheet.name}\" sheet, so no periods are shown. Tap 'Open source Excel' to look at the sheet itself."
            )
        }

        // Capture placeholder timings (e.g. GE / SEC / VAC slots in the core timetable)
        val hintPool = parsedClasses + extraction.electivePlaceholders
        val geTimeHint = findElectiveSlotHint(hintPool, "GE")
        val secTimeHint = findElectiveSlotHint(hintPool, "SEC")
        val vacTimeHint = findElectiveSlotHint(hintPool, "VAC")

        // Parallel elective + AEC workbook resolution (never crashes whole timetable if one elective fails)
        val electives = ArrayList<AutoElectiveSchedule>()
        val extraAecClasses = ArrayList<AutoTimetableClass>()
        val registeredPapers = collectRegisteredPapers(snapshot)

        if (registeredPapers.isNotEmpty()) {
            coroutineScope {
                val geLink = findAuxWorkbook(links, session, listOf("ge", "generic"), targetSem)
                val secVacLink = findAuxWorkbook(links, session, listOf("sec", "vac"), targetSem)
                val aecLink = findAuxWorkbook(links, session, listOf("aec", "evs", "environmental"), targetSem)

                val geDef = async {
                    if (geLink == null) return@async null
                    loadElectiveMatches(
                        link = geLink,
                        category = "GE",
                        targetSem = targetSem,
                        section = chosenSection,
                        papers = registeredPapers,
                        slotHint = geTimeHint,
                        forceDownload = forceDownload,
                        store = store,
                        http = http
                    )
                }
                val secDef = async {
                    if (secVacLink == null) return@async null
                    loadElectiveMatches(
                        link = secVacLink,
                        category = "SEC/VAC",
                        targetSem = targetSem,
                        section = chosenSection,
                        papers = registeredPapers,
                        slotHint = secTimeHint ?: vacTimeHint,
                        forceDownload = forceDownload,
                        store = store,
                        http = http
                    )
                }
                val aecDef = async {
                    if (aecLink == null) return@async emptyList<AutoTimetableClass>()
                    loadAecEvsClasses(
                        link = aecLink,
                        courseLabel = desiredCourse,
                        targetSem = targetSem,
                        section = chosenSection,
                        papers = registeredPapers,
                        forceDownload = forceDownload,
                        store = store,
                        http = http
                    )
                }

                geDef.await()?.let { (items, warn) ->
                    electives.addAll(items)
                    if (warn != null) warnings.add(warn)
                    if (items.isNotEmpty()) geLink?.title?.let { sourceSheets.add(it) }
                }
                secDef.await()?.let { (items, warn) ->
                    electives.addAll(items)
                    if (warn != null) warnings.add(warn)
                    if (items.isNotEmpty()) secVacLink?.title?.let { sourceSheets.add(it) }
                }
                val aecFound = aecDef.await()
                if (aecFound.isNotEmpty()) {
                    extraAecClasses.addAll(aecFound)
                    aecLink?.title?.let { sourceSheets.add(it) }
                }
            }
        }

        // Merge any parsed AEC EVS classes cleanly with Core classes if not already duplicated
        val mergedClasses = (parsedClasses + extraAecClasses).distinctBy {
            "${it.day}|${it.start}|${it.subject.lowercase(Locale.US)}|${it.room.lowercase(Locale.US)}"
        }.sortedWith(compareBy({ it.day }, { TimetableCodec.minutes(it.start) }, { it.subject }))

        val contentHash = runCatching {
            MessageDigest.getInstance("SHA-256")
                .digest(coreBytes)
                .take(6)
                .joinToString("") { "%02x".format(it) }
        }.getOrDefault("")
        val formattedFetchDate = SimpleDateFormat("d MMM yyyy", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Kolkata")
        }.format(Date(nowMillis))

        AutoTimetableResult(
            sessionLabel = "${session.academicYear} · ${session.termLabel}",
            courseLabel = desiredCourse,
            semester = targetSem,
            section = chosenSection,
            availableSections = availSections,
            coreSheetName = targetSheet.name,
            coreWorkbookTitle = coreLink.title,
            coreWorkbookUrl = coreLink.url,
            classes = mergedClasses,
            electives = electives,
            sourceSheets = sourceSheets.distinct(),
            warnings = warnings.distinct(),
            problem = "",
            fetchedAt = nowMillis,
            sourceUpdatedAt = formattedFetchDate,
            sourceSha256 = contentHash,
            unmatchedCells = extraction.unmatched,
            semesterWasDerived = !portalSemStated && semesterOverride == null
        )
    }

    private fun docTimestampKey(url: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(url.toByteArray(Charsets.UTF_8))
            .take(8)
            .joinToString("") { "%02x".format(it) }
        return "xlsx_$digest"
    }

    private suspend fun loadBytes(
        url: String,
        force: Boolean,
        store: SecureStore?,
        http: NetworkClient
    ): ByteArray? {
        val tsKey = docTimestampKey(url)
        if (!force && store != null) {
            val age = System.currentTimeMillis() - store.publicCacheFetchedAt(tsKey)
            if (age in 0..CACHE_TTL_MILLIS) {
                store.loadCachedDocBytes(url)?.let { return it }
            }
        }
        val fresh = try {
            http.getBytes(url, MAX_XLSX_BYTES, retries = 1)
        } catch (e: CancellationException) {
            throw e
        } catch (e: RequestCancelledException) {
            throw e
        } catch (_: Throwable) {
            null
        }
        if (fresh != null && fresh.isNotEmpty()) {
            store?.saveCachedDocBytes(url, fresh)
            store?.markPublicCacheFetched(tsKey)
            return fresh
        }
        return store?.loadCachedDocBytes(url)
    }

    private fun isLegacyXls(bytes: ByteArray): Boolean =
        bytes.size >= 4 &&
            bytes[0] == 0xD0.toByte() && bytes[1] == 0xCF.toByte() &&
            bytes[2] == 0x11.toByte() && bytes[3] == 0xE0.toByte()

    internal fun resolveSemesterNumber(rawSem: String, rawPart: String, isOddTerm: Boolean): Int {
        // The portal prints the semester either as a digit or as a roman numeral, and a student
        // in the third year has "V" or "VI" there. Reading only digits sent those students back
        // to the first year, which is the one thing this must never do.
        val explicit = parseSemesterToken(rawSem)
        if (explicit != null) return explicit
        val partNum = (Regex("\\d+").find(rawPart)?.value?.toIntOrNull()
            ?: romanToNumber(rawPart)
            ?: 1).coerceIn(1, 4)
        return ((partNum - 1) * 2 + if (isOddTerm) 1 else 2).coerceIn(1, 8)
    }

    /**
     * The semester number in a portal string, whether it prints a digit, a roman numeral, or a
     * year beside one. Digits and roman numerals are read independently: a field like
     * "V (2026-27)" carries both and used to fall through to the part-derived semester.
     */
    internal fun parseSemesterToken(raw: String): Int? = SemesterText.number(raw)

    /** Roman numerals I to VIII, as the portal and the college sheets print them. */
    internal fun romanToNumber(raw: String): Int? = SemesterText.roman(raw)

    /**
     * The section the portal prints for this student, or "" when it prints none. A guess used
     * to be returned as "A" here, which read downstream as though the portal had said A.
     */
    internal fun inferStudentSection(snapshot: Snapshot?): String {
        if (snapshot == null) return ""
        val counts = HashMap<String, Int>()
        fun countSection(raw: String) {
            val cleaned = raw.trim().uppercase(Locale.US)
                .replace("SECTION", "")
                .replace("SEC", "")
                .replace("-", "")
                .trim()
            if (cleaned.isNotEmpty() && cleaned[0] in 'A'..'F' &&
                (cleaned.length == 1 || (cleaned.length == 2 && cleaned[1].isDigit()))
            ) {
                val key = cleaned.take(1)
                counts[key] = (counts[key] ?: 0) + 1
            }
        }
        snapshot.papers.forEach { countSection(it.section) }
        snapshot.tentative.forEach { countSection(it.combination) }
        return counts.maxByOrNull { it.value }?.key.orEmpty()
    }

    internal fun pickCourseWorkbook(
        links: List<DepartmentTimetableLink>,
        courseName: String,
        session: AcademicSessionInfo
    ): DepartmentTimetableLink? {
        val normCourse = CollegeWebsiteClient.normalizeCourseText(courseName)
        val tokens = normCourse.split(' ')
            .filter { it.length >= 2 && it !in setOf("of", "and", "in", "the", "with") }
        val nonDegTokens = tokens.filter { it !in setOf("ba", "bsc", "bcom", "ma", "mcom", "hons", "prog") }
        val isHons = "hons" in tokens
        val isProg = "prog" in tokens

        return links.mapNotNull { link ->
            val hay = CollegeWebsiteClient.normalizeCourseText("${link.title} ${link.url}")
            if (Regex("\\b(?:sec|vac|aec|evs)\\b").containsMatchIn(hay) ||
                (Regex("\\bge\\b").containsMatchIn(hay) && !hay.contains("english"))
            ) {
                return@mapNotNull null
            }
            var score = 0
            nonDegTokens.forEach { tok ->
                if (hay.contains(tok)) score += 45
            }
            listOf("ba", "bsc", "bcom", "ma", "mcom").forEach { deg ->
                if (deg in tokens && hay.contains(deg)) score += 35
            }
            if (isHons && hay.contains("hons")) score += 25
            if (isProg && (hay.contains("prog") || hay.contains("programme"))) score += 25
            if (isHons && !isProg && hay.contains("prog") && !hay.contains("hons")) score -= 45
            if (isProg && !isHons && hay.contains("hons") && !hay.contains("prog")) score -= 45

            // Prefer links matching current academic year & parity
            if (link.title.contains(session.academicYear, true) || link.url.contains(session.academicYear, true)) {
                score += 15
            }
            if (session.isOddTerm && hay.contains("odd")) score += 10
            if (!session.isOddTerm && hay.contains("even")) score += 10

            if (score <= 25) null else score to link
        }.maxByOrNull { it.first }?.second
    }

    /**
     * What a sheet's own contents say its semester is.
     *
     * The semester is stated in the paper labels of the class cells - "BSc(H)Maths- III Sem
     * Riemann-RKB (R-36)" - and not in a header row: in the Mathematics workbook the title block is
     * only the college name and the department. So the evidence is counted, not read once.
     */
    /** A cell that opens with a category and then names something: "GE-HINDI", "SEC: Accounting". */
    private val CATEGORY_PREFIX = Regex(
        "^(GE|SEC|VAC|AEC|DSE)\\b[\\s:/-]*(.+)$",
        RegexOption.IGNORE_CASE
    )

    /** A cell that names a category and not a paper. */
    private val PLACEHOLDER = Regex(
        "^(?:GE|SEC|VAC|AEC|DSE)(?:\\s*/\\s*(?:GE|SEC|VAC|AEC|DSE))?" +
            "(?:\\s*[-–]?\\s*(?:THEORY|PRACTICAL|LAB|TUTORIAL|TUT))?(?:\\s*/\\s*(?:THEORY|PRACTICAL|LAB|TUTORIAL|TUT))?" +
            // A trailing separator is not a name: "GE-" is the same slot as "GE".
            "(?:[\\s\\-–/:.]*)$",
        RegexOption.IGNORE_CASE
    )

    /**
     * The period a cell's label names, I to X, as a number; null when the label is not a period.
     *
     * The sheets print roman numerals, and one workbook prints digits. Anything else - "Slot 3", a
     * blank - is not a period, and the caller falls back to the cell's index.
     */
    internal fun periodNumberFrom(label: String): Int? {
        val t = label.trim().uppercase(Locale.US)
        if (t.isEmpty()) return null
        t.toIntOrNull()?.let { n -> return n.takeIf { it in 1..10 } }
        if (!t.matches(Regex("[IVX]{1,5}"))) return null
        var total = 0
        var previous = 0
        for (c in t.reversed()) {
            val value = when (c) { 'I' -> 1; 'V' -> 5; 'X' -> 10; else -> return null }
            if (value < previous) total -= value else { total += value; previous = value }
        }
        return total.takeIf { it in 1..10 }
    }

    internal data class SemesterEvidence(
        val semester: Int?,
        val count: Int,
        val runnerUp: Int?,
        val runnerUpCount: Int,
        val labelled: Int,
        val disagrees: Boolean
    )

    /**
     * How much of a sheet's labelled cells one semester must account for to count as the sheet's
     * semester. Two thirds: one stray label in a full sheet is a typo, but a sheet split near half
     * and half is a broken sheet and the honest answer is that it disagrees with itself.
     */
    private const val SEMESTER_CONFIDENCE_NUMERATOR = 2
    private const val SEMESTER_CONFIDENCE_DENOMINATOR = 3

    /** Every semester statement in a sheet's text, counted. */
    internal fun semesterEvidence(sheet: XlsxSheetContent): SemesterEvidence {
        val texts = ArrayList<String>()
        texts.add(sheet.subtitle)
        sheet.fallbackRows.forEach { row -> texts.add(row.joinToString(" ")) }
        sheet.daySchedules.forEach { day -> day.entries.forEach { texts.add(it.details) } }
        val counts = HashMap<Int, Int>()
        texts.forEach { text ->
            semesterTokensIn(text).forEach { sem -> counts[sem] = (counts[sem] ?: 0) + 1 }
        }
        val labelled = counts.values.sum()
        if (labelled == 0) return SemesterEvidence(null, 0, null, 0, 0, disagrees = false)
        val ranked = counts.entries.sortedByDescending { it.value }
        val top = ranked.first()
        val second = ranked.getOrNull(1)
        val confident = top.value * SEMESTER_CONFIDENCE_DENOMINATOR >=
            labelled * SEMESTER_CONFIDENCE_NUMERATOR
        return SemesterEvidence(
            semester = if (confident) top.key else null,
            count = top.value,
            runnerUp = second?.key,
            runnerUpCount = second?.value ?: 0,
            labelled = labelled,
            disagrees = !confident
        )
    }

    /** The semesters a piece of sheet text states, as numbers. */
    private fun semesterTokensIn(text: String): List<Int> {
        val upper = text.uppercase(Locale.US)
        val out = ArrayList<Int>()
        Regex("\\bSEM(?:ESTER)?\\.?\\s*[- ]?\\s*([IVX]{1,4}|\\d{1,2})\\b").findAll(upper).forEach { m ->
            parseSemesterToken(m.groupValues[1])?.let { out.add(it) }
        }
        Regex("\\b([IVX]{1,4}|\\d{1,2}(?:ST|ND|RD|TH)?)\\s*SEM(?:ESTER)?\\b").findAll(upper).forEach { m ->
            parseSemesterToken(m.groupValues[1])?.let { out.add(it) }
        }
        return out
    }

    /** The semester a sheet's own contents state, or null when they state none or disagree. */
    internal fun bodySemester(sheet: XlsxSheetContent): Int? = semesterEvidence(sheet).semester

    internal fun pickBestSheet(
        sheets: List<XlsxSheetContent>,
        targetSem: Int,
        section: String
    ): XlsxSheetContent? {
        val valid = sheets.filter { it.daySchedules.isNotEmpty() }.ifEmpty { sheets }
        if (valid.isEmpty()) return null

        val romanSem = arrayOf("", "I", "II", "III", "IV", "V", "VI", "VII", "VIII")[targetSem.coerceIn(1, 8)]
        val secUpper = section.trim().uppercase(Locale.US)

        return valid.mapNotNull { sheet ->
            val rawName = sheet.name.trim()
            val u = rawName.uppercase(Locale.US).replace(Regex("[^A-Z0-9]+"), " ").trim()
            val toks = u.split(' ').filter { it.isNotBlank() }
            var score = 0

            val semesterWord = Regex("\\b(?:SEM|SEMESTER)\\s*(?:$targetSem|$romanSem)\\b").containsMatchIn(u)
            val bareSemesterToken = toks.any {
                it == targetSem.toString() ||
                    it == romanSem ||
                    it == "${targetSem}ST" || it == "${targetSem}ND" || it == "${targetSem}RD" || it == "${targetSem}TH" ||
                    it == "${targetSem}SEM"
            }

            val subtitleNorm = sheet.subtitle.uppercase(Locale.US)
            val subtitleSemHit = Regex("\\b(?:$targetSem(?:ST|ND|RD|TH)?|$romanSem)\\s*SEM").containsMatchIn(subtitleNorm)

            // The body outranks the tab name, always. A sheet whose body states the semester is
            // scored on that statement alone; a tab name is only used when the body says nothing.
            val stated = bodySemester(sheet)
            // A sheet can hold several timetables in one grid: the Chemistry workbook puts all four
            // odd semesters, both sections of each, in a single Sheet1. Such a sheet states one
            // semester per block and none for itself, so reading only its first block gave it that
            // block's semester and every other Chemistry student was refused here - before the
            // block chooser, which does understand a stacked sheet, was ever asked. The set of
            // block semesters is the evidence that this sheet carries the one being asked for.
            val blockSemesters: Set<Int> = if (sheet.daySchedules.size > 1) {
                // Every semester a block names, not the one it "states": a Chemistry block also
                // carries the GE and DSE rows of its semester, so it names two numerals and states
                // none. Asking whether the target is among them is the question that matters, and
                // it is the same question the block chooser asks.
                splitBlocks(sheet).flatMap { semesterTokensIn(blockText(it)) }.toSet()
            } else {
                emptySet()
            }
            // A sheet has to say which semester it is before it can be chosen: in its own cells,
            // in its subtitle, or in the numeral of its name. A section letter is not semester
            // evidence. On its own it used to score 40, which is the pass mark, so a workbook with
            // no sheet for this semester handed the student the first sheet carrying their section
            // letter - another semester's timetable, shown as theirs with no warning.
            if (stated == null && blockSemesters.isEmpty() && !bareSemesterToken && !semesterWord && !subtitleSemHit) {
                return@mapNotNull null
            }
            if (stated != null) {
                // A sheet that states this semester for itself always beats a stacked sheet that
                // merely contains it, so a workbook with both can never hand out the stacked one.
                score += when {
                    stated == targetSem -> 140
                    targetSem in blockSemesters -> 120
                    else -> -60
                }
            } else if (targetSem in blockSemesters) {
                score += 120
            } else {
                // The tab numeral does not mean one thing across the college: in Mathematics the
                // tabs are years (II(H)A holds semester III), in Political Science they are
                // semesters, and in B.Com they are written "1st Sem". So the fallback matches by
                // value only - the numeral written in the tab name has to equal the semester the
                // app needs - and it never converts a year to a semester. No match means no sheet,
                // which becomes the unreadable state, not the nearest sheet.
                if (bareSemesterToken || semesterWord) score += 100
                else if (subtitleSemHit) score += 85
            }

            if (secUpper.isNotBlank()) {
                // A section is read only from a section marker or from a trailing letter token.
                // "B.Sc(H) PH- Sec-A 1st Sem" used to match section B because the "B" of "B.Sc" is
                // a token equal to the letter, so a section-B student was handed section A's sheet
                // whenever the two scored the same and the listing order decided it.
                // One rule for what counts as a section, shared with the block picker and the
                // section list, so the three cannot disagree about the same name.
                val secMatch = SectionMarker.fromNameTokens(toks) == secUpper
                if (secMatch) score += 40
            }
            if (sheet.daySchedules.isNotEmpty()) score += 10
            score to sheet
        }.maxByOrNull { it.first }?.takeIf { it.first >= 40 }?.second
    }

    /**
     * The timetables inside a sheet that holds more than one, or the sheet itself when it holds
     * one.
     *
     * A block starts where the day run starts again. The Chemistry workbook puts all four odd
     * semesters, both sections of each, into one sheet, each block repeating Monday to Saturday,
     * so reading the sheet whole merges every semester into one week. A sheet that merely lists a
     * day twice keeps its single block: a split only counts when every part looks like a week.
     */
    internal fun splitBlocks(sheet: XlsxSheetContent): List<XlsxSheetContent> {
        if (sheet.daySchedules.size <= 1) return listOf(sheet)
        val blocks = ArrayList<MutableList<XlsxDaySchedule>>()
        var previousDay = Int.MAX_VALUE
        sheet.daySchedules.forEach { day ->
            val index = dayNameToNumber(day.dayName) ?: previousDay
            if (blocks.isEmpty() || index <= previousDay) blocks.add(ArrayList())
            blocks.last().add(day)
            previousDay = index
        }
        val weeks = blocks.filter { block -> block.map { it.dayName }.distinct().size >= 3 }
        if (blocks.size <= 1 || weeks.size != blocks.size) return listOf(sheet)
        return blocks.map { sheet.copy(daySchedules = it) }
    }

    /**
     * One block of a stacked sheet, and whether that block itself stated the section. The caller
     * may only name the section when it did.
     */
    internal data class BlockPick(val block: XlsxSheetContent, val matchedSection: Boolean)

    /**
     * The block of a stacked sheet that belongs to this student, or null when no block says which
     * semester and section it is.
     *
     * Null is a real answer: it means the sheet cannot be read for this student, and the caller
     * shows nothing rather than a week made of four semesters.
     */
    internal fun pickBlock(sheet: XlsxSheetContent, targetSem: Int, section: String): BlockPick? {
        val blocks = splitBlocks(sheet)
        if (blocks.size <= 1) return BlockPick(sheet, matchedSection = false)
        val roman = arrayOf("", "I", "II", "III", "IV", "V", "VI", "VII", "VIII")[targetSem.coerceIn(1, 8)]
        val semPattern = Regex("\\b(?:SEM|SEMESTER)\\.?\\s*(?:$targetSem|$roman)\\b", RegexOption.IGNORE_CASE)
        val secPattern = if (section.isBlank()) {
            null
        } else {
            Regex("\\bSEC(?:TION)?\\.?\\s*[- ]?\\s*$section\\b", RegexOption.IGNORE_CASE)
        }
        val forSemester = blocks.filter { block ->
            semPattern.containsMatchIn(blockText(block))
        }
        if (forSemester.isEmpty()) return null
        if (secPattern != null) {
            // A cell that lists every section at once is an annotation, not a claim to any of them,
            // so it is left out of the text the section is read from.
            val forSection = forSemester.filter { secPattern.containsMatchIn(sectionClaimText(it)) }
            // One block naming both the semester and the section is the answer, and only then is
            // the section a fact the caller may state.
            if (forSection.size == 1) return BlockPick(forSection.single(), matchedSection = true)
            if (forSection.size > 1) return null
        }
        // No block named the section. One block for this semester is still unambiguous, and it is
        // reported as matching the semester only, so nothing claims a section it never read.
        return if (forSemester.size == 1) BlockPick(forSemester.single(), matchedSection = false) else null
    }

    private fun blockText(block: XlsxSheetContent): String =
        block.daySchedules.joinToString(" ") { day -> day.entries.joinToString(" ") { it.details } }

    /**
     * The text a block's section may be read from: its cells, minus the ones that list several
     * sections at once. The SEC and VAC workbook annotates whole semesters that way, and reading
     * one of those as "this block is section B" is exactly the wrong-sheet bug.
     */
    private fun sectionClaimText(block: XlsxSheetContent): String =
        block.daySchedules.joinToString(" ") { day ->
            day.entries.map { it.details }
                .filterNot { SectionMarker.isMultiSectionAnnotation(it) }
                .joinToString(" ")
        }

    internal fun extractAvailableSections(sheets: List<XlsxSheetContent>, targetSem: Int): List<String> {
        val valid = sheets.filter { it.daySchedules.isNotEmpty() }.ifEmpty { sheets }
        val romanSem = arrayOf("", "I", "II", "III", "IV", "V", "VI", "VII", "VIII")[targetSem.coerceIn(1, 8)]
        // No year-to-semester arithmetic here either: the tab numeral means different things in
        // different workbooks, so a sheet counts only when the numeral it writes equals the
        // semester itself.

        val sections = LinkedHashSet<String>()
        valid.forEach { sheet ->
            val u = sheet.name.uppercase(Locale.US).replace(Regex("[^A-Z0-9]+"), " ").trim()
            val toks = u.split(' ').filter { it.isNotBlank() }
            val semOk = toks.any {
                it == targetSem.toString() || it == romanSem ||
                    it == "${targetSem}ST" || it == "${targetSem}ND" ||
                    it == "${targetSem}RD" || it == "${targetSem}TH"
            }
            if (semOk) {
                val sec = SectionMarker.fromNameTokens(toks)
                if (sec != null) sections.add(sec)
            }
        }
        return sections.sorted()
    }

    /**
     * What one sheet gave: the classes that belong to a paper this student is registered for, the
     * elective slots (kept only so the elective workbooks can be lined up with them), and the
     * count of entries that named something unrecognisable.
     */
    internal data class SheetExtraction(
        val classes: List<AutoTimetableClass>,
        val electivePlaceholders: List<AutoTimetableClass>,
        val unmatched: Int
    )

    internal fun extractClassesFromSheet(
        sheet: XlsxSheetContent,
        facultyToPaper: Map<String, List<String>>,
        snapshot: Snapshot?
    ): SheetExtraction {
        val out = ArrayList<AutoTimetableClass>()
        val placeholders = ArrayList<AutoTimetableClass>()
        var unmatched = 0
        val registeredNames = collectRegisteredPapers(snapshot).map { it.second }.filter { it.isNotBlank() }
        val registered = TimetableMatcher.registeredPapers(snapshot)
        val abbrLegend = parseLegendAbbreviations(sheet.subtitle)
        // Built once per read rather than per cell: the short forms of every registered paper.
        val paperShortForms = registered.flatMap { TimetableMatcher.shortForms(it.name) }
            .map { it.uppercase(Locale.US).replace("-", "") }
            .toSet()

        // The sheet's own period-to-time header, read once. A cell with no time of its own takes
        // its period's time from here, and a period the header does not name stays untimed.
        val headerTimes = PeriodTimes.fromRows(sheet.fallbackRows + listOf(listOf(sheet.subtitle)))
        // A period label we could not read is a sheet shape we have not seen. Counted once per sheet
        // and left in the log, so it leaves a trace instead of being invisible.
        var indexFallbacks = 0

        for (daySched in sheet.daySchedules) {
            val dayNum = dayNameToNumber(daySched.dayName) ?: continue
            for ((idx, cell) in daySched.entries.withIndex()) {
                // A class whose period the header gives no time for is still a class: it is shown
                // under its day, ordered by its period, with the period named and no time. Losing a
                // class is worse than showing one without a time, and the row says what is known.
                val timed = parseTimeRange(
                    rawTime = cell.timeLabel,
                    rawDetails = cell.details,
                    headerTimes = headerTimes
                )
                val start = timed?.first ?: ""
                val end = timed?.second ?: ""

                val cleanedDetails = cell.details.replace(Regex("\\s*\\[until[^\\]]*]"), "").trim()
                if (cleanedDetails.isBlank() || cleanedDetails == "-" ||
                    cleanedDetails.equals("RECESS", true) || cleanedDetails.equals("BREAK", true)
                ) {
                    continue
                }

                // One cell can hold several departments' classes joined with "&". It is split only
                // when every part is a class on its own; otherwise it stays one entry.
                val parts = CellSplitter.splitCombined(cleanedDetails)
                for (part in parts) {
                    val parsed = parseCellDetails(
                        part, facultyToPaper, registeredNames, abbrLegend, paperShortForms
                    )
                    val entry = AutoTimetableClass(
                        day = dayNum,
                        start = start,
                        end = end,
                        periodLabel = cell.periodLabel,
                        // The printed period, not the index among cells that produced a class: a
                        // free period makes no cell, so an index would number every later class one
                        // too low and place an untimed class a slot early.
                        periodNumber = periodNumberFrom(cell.periodLabel) ?: run {
                            indexFallbacks++
                            idx + 1
                        },
                        subject = parsed.subject,
                        rawDetails = part,
                        teacher = parsed.teacher,
                        room = parsed.room,
                        type = parsed.type,
                        isElectivePlaceholder = parsed.isElectivePlaceholder
                    )
                    // An elective slot (GE, SEC, VAC, AEC) is not one of the student's papers
                    // yet, so it is kept aside for lining up the elective workbook and never
                    // shown as a class.
                    if (parsed.isElectivePlaceholder) {
                        placeholders.add(entry)
                        continue
                    }
                    // A cell is only shown when it names a paper this student is registered
                    // for. A raw code with no registered paper behind it is dropped and
                    // counted, never printed.
                    when (val match = TimetableMatcher.resolve(parsed.subject, parsed.teacher, registered)) {
                        is TimetableMatch.Resolved -> out.add(
                            entry.copy(subject = match.paper.name, teacher = parsed.teacher.ifBlank {
                                match.paper.teachers.firstOrNull().orEmpty()
                            })
                        )
                        TimetableMatch.Unresolved -> {
                            // Not shown anywhere. A class that did not match one of his papers is
                            // counted only, so everything on the screen is real.
                            unmatched++
                        }
                    }
                }
            }
        }
        if (indexFallbacks > 0) {
            android.util.Log.w(
                "CourseTimetableEngine",
                "Sheet \"${sheet.name}\": $indexFallbacks class(es) had no readable period label, so " +
                    "their period came from the cell index."
            )
        }
        return SheetExtraction(
            classes = filterProgrammeSheetIfMultiDiscipline(out, sheet.name, registeredNames),
            electivePlaceholders = placeholders,
            unmatched = unmatched
        )
    }

    private fun parseLegendAbbreviations(subtitle: String): Map<String, String> {
        if (subtitle.isBlank()) return emptyMap()
        val map = HashMap<String, String>()
        Regex("\\b([A-Z]{2,5})\\s*:\\s*([^,;·\\n]+)").findAll(subtitle).forEach { m ->
            val abbr = m.groupValues[1].trim().uppercase(Locale.US)
            val full = m.groupValues[2].trim()
            if (full.length >= 3) map[abbr] = full
        }
        return map
    }

    private fun filterProgrammeSheetIfMultiDiscipline(
        classes: List<AutoTimetableClass>,
        sheetName: String,
        registeredNames: List<String>
    ): List<AutoTimetableClass> {
        val isMultiProg = classes.count { it.rawDetails.contains("DC-1", true) || it.rawDetails.contains("DC-2", true) } >= 3 ||
            sheetName.contains("prog", ignoreCase = true)
        if (!isMultiProg || registeredNames.isEmpty() || classes.size <= 10) return classes

        val paperKeywords = registeredNames.flatMap { name ->
            CollegeWebsiteClient.normalizeCourseText(name).split(' ').filter { it.length >= 4 }
        }.toSet()
        if (paperKeywords.isEmpty()) return classes

        val filtered = classes.filter { cls ->
            if (cls.isElectivePlaceholder) return@filter true
            val norm = CollegeWebsiteClient.normalizeCourseText(cls.rawDetails)
            paperKeywords.any { norm.contains(it) }
        }
        return if (filtered.size >= 2) filtered else classes
    }

    internal fun parseTimeRange(
        rawTime: String,
        rawDetails: String = "",
        headerTimes: Map<String, Pair<String, String>> = emptyMap()
    ): Pair<String, String>? {
        val norm = rawTime.replace('.', ':').lowercase(Locale.US)
        val rangeMatch = Regex("(\\d{1,2}:\\d{2})\\s*(am|pm)?\\s*[-–to]+\\s*(\\d{1,2}:\\d{2})\\s*(am|pm)?")
            .find(norm)
        var start: String? = null
        var end: String? = null

        if (rangeMatch != null) {
            start = to24Hour(rangeMatch.groupValues[1], isPmHint = rangeMatch.groupValues[2] == "pm")
            end = to24Hour(rangeMatch.groupValues[3], isPmHint = rangeMatch.groupValues[4] == "pm")
        } else {
            val single = Regex("(\\d{1,2}:\\d{2})\\s*(am|pm)?").find(norm)
            if (single != null) {
                start = to24Hour(single.groupValues[1], isPmHint = single.groupValues[2] == "pm")
                val sMin = TimetableCodec.minutes(start)
                if (sMin >= 0) end = TimetableCodec.format24(sMin + 60)
            } else {
                // No time in the cell and none printed in it: take the period's time from the
                // sheet's own header, and if the header does not give one, leave the class untimed.
                // Nothing is invented from the slot index: an index is a position in a row, not a
                // statement about when the class meets.
                val period = PeriodTimes.normalisePeriod(norm.trim().split(Regex("\\s+")).firstOrNull().orEmpty())
                val fromHeader = headerTimes[period]
                if (fromHeader != null) {
                    start = fromHeader.first
                    end = fromHeader.second
                }
            }
        }

        val untilMatch = Regex("\\[until\\s*([^\\]]+)]", RegexOption.IGNORE_CASE).find(rawDetails)
        if (untilMatch != null && start != null) {
            val uNorm = untilMatch.groupValues[1].replace('.', ':').lowercase(Locale.US)
            val uTime = Regex("(\\d{1,2}:\\d{2})\\s*(am|pm)?").find(uNorm)
            if (uTime != null) {
                val uEnd = to24Hour(uTime.groupValues[1], isPmHint = uTime.groupValues[2] == "pm")
                if (TimetableCodec.isValidRange(start, uEnd)) end = uEnd
            }
        }

        if (start == null || end == null || !TimetableCodec.isValidRange(start, end)) return null
        return start to end
    }

    private fun to24Hour(hhmm: String, isPmHint: Boolean = false): String {
        val h = hhmm.substringBefore(':').toIntOrNull() ?: return hhmm
        val m = hhmm.substringAfter(':').toIntOrNull() ?: 0
        val fixedH = when {
            h in 1..6 -> h + 12
            isPmHint && h in 7..11 -> h + 12
            else -> h
        }
        return String.format(Locale.US, "%02d:%02d", fixedH, m)
    }

    internal fun parseCellDetails(
        raw: String,
        facultyToPaper: Map<String, List<String>>,
        registeredNames: List<String>,
        abbrLegend: Map<String, String> = emptyMap(),
        paperShortForms: Set<String> = emptySet()
    ): ParsedCellInfo {
        // Strip leading course/semester labels repeated in every CS / BA Prog cell (e.g. "B.Sc. (H) CS 3rd Sem /")
        val normalizedRaw = raw
            .replace(Regex("B\\.?\\s*Sc\\.?\\s*\\(H\\)\\s*CS\\s*\\d+(?:st|nd|rd|th)?\\s*Sem\\s*/?", RegexOption.IGNORE_CASE), "")
            .replace(Regex("B\\.?A\\.?_?prog[- ]*(?:I|II|III|IV|V|VI|VII|VIII|\\d+)(?:st|nd|rd|th)?\\s*(?:DC-?\\d+)?", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\bBAP\\s+(?:I|II|III|IV|V|VI|VII|VIII|\\d+)\\s*(?:DC-?\\d+)?", RegexOption.IGNORE_CASE), "")
            .trim()
        val flat = normalizedRaw.replace('\n', ' ').replace(Regex("\\s+"), " ").trim()
        val upper = flat.uppercase(Locale.US)

        // A slot that says only which category it is, not which paper: "GE", "GE/DSE",
        // "SEC theory/ Lab", "VAC Theory/Lab". Measured shapes from the elective workbooks. Never a
        // paper, and never something to match a paper name against.
        // Three shapes, kept apart on purpose:
        // - the whole cell is a category ("GE", "SEC theory/ Lab"): a slot with no paper named;
        // - the cell starts with a category and then names a paper ("GE-HINDI"): a slot carrying
        //   that paper, which is what a future year's format may look like;
        // - anything else: the class path.
        val categoryOnly = PLACEHOLDER.matches(upper.trim())
        val categoryThenName = if (categoryOnly) null else CATEGORY_PREFIX.matchEntire(upper.trim())
            ?.groupValues?.get(2)?.trim()?.trim(':', '-', '/', ' ', '.')?.trim()
            ?.takeIf { it.isNotBlank() && !PLACEHOLDER.matches(it) }
        val isElectivePlaceholder = categoryOnly || categoryThenName != null

        val type = when {
            Regex("\\b(PRAC|PRACTICAL|LAB|L/P)\\b", RegexOption.IGNORE_CASE).containsMatchIn(flat) -> "Practical"
            Regex("\\b(TUT|TUTORIAL)\\b|\\(\\s*T\\s*\\)", RegexOption.IGNORE_CASE).containsMatchIn(flat) -> "Tutorial"
            else -> "Theory"
        }

        val roomRegex = Regex(
            "(?:R\\.?\\s*No\\.?\\s*-?\\s*[A-Za-z0-9-]+|R-[A-Za-z0-9-]+|Room\\s*no\\.?\\s*-?\\s*[A-Za-z0-9-]+|" +
                "CD\\s*-?\\s*\\d+|T\\s*-?\\s*\\d+|CL\\d+|(?:Physics|Chem(?:istry)?|CS|Comp|Bio)?\\s*Lab\\s*-?\\s*[A-Za-z0-9-]+|\\bBL\\b)",
            RegexOption.IGNORE_CASE
        )
        // Two passes, because the sheets print rooms in shapes the general pattern misses (RR1,
        // RT): the pattern's matches, then any single token that RoomCode recognises. Every room
        // is normalised to one display form, so "R- CD5" and "CD5" are the same room.
        val rawRooms = LinkedHashSet<String>()
        roomRegex.findAll(flat).forEach { rawRooms.add(it.value.trim()) }
        flat.split(Regex("[\\s,;/]+")).filter { it.isNotBlank() }.forEach { tok ->
            // A token that is one of the student's own papers' short forms is a paper, not a room,
            // however much it looks like a department prefix.
            val isPaper = tok.uppercase(Locale.US).replace("-", "") in paperShortForms
            if (!isPaper && RoomCode.isRoom(tok)) rawRooms.add(tok)
        }
        val rooms = rawRooms.map { RoomCode.decode(it) ?: it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
        val room = rooms.joinToString(", ")

        // Strip room tokens, section markers & tutorial tags cleanly to inspect remaining chunks for teacher & subject
        var stripped = flat
        rawRooms.forEach { r -> stripped = stripped.replace(r, " ") }
        stripped = stripped
            .replace(Regex("\\b(?:Tutorial|Theory|Practical|Prac|TUT)\\b|\\(\\s*T\\s*\\)", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("\\b(?:I{1,4}|V|VI|VII|VIII)\\s*-\\s*[A-F]\\b"), " ")
            .replace(Regex("\\bSEC\\s*-\\s*[A-F]\\b", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        val teacherTitleMatch = Regex(
            "(?:Dr\\.?|Prof\\.?|Mr\\.?|Ms\\.?|Mrs\\.?)\\s+[A-Za-z. ]{2,36}"
        ).find(stripped)
        var teacher = teacherTitleMatch?.value?.trim()?.trimEnd(',', '/') ?: ""

        // Check parenthesized faculty initials like "(SA)" or "(JM)" or legend abbreviations
        if (teacher.isBlank()) {
            val parenInit = Regex("\\(([A-Z]{2,5}(?:\\+[A-Z]{2,5})?)\\)").find(stripped)?.groupValues?.getOrNull(1)
            if (!parenInit.isNullOrBlank()) {
                teacher = abbrLegend[parenInit.uppercase(Locale.US)] ?: parenInit
            }
        }

        // Check if any known portal faculty name appears inside stripped text
        if (teacher.isBlank()) {
            val matchedFac = facultyToPaper.keys.firstOrNull { facName ->
                val lastWord = facName.split(' ').lastOrNull { it.length >= 4 } ?: facName
                lastWord.length >= 4 && stripped.contains(lastWord, ignoreCase = true)
            }
            if (matchedFac != null) {
                teacher = matchedFac
            }
        }

        // A sheet that prints only initials ("APS", "CM") names a teacher when the portal's
        // faculty list gives exactly one match, and stays as printed when it does not. A token that
        // is a paper's own abbreviation is never a teacher, and a pair of initials never is.
        if (teacher.isBlank()) {
            val faculty = facultyToPaper.keys.toList()
            if (faculty.isNotEmpty()) {
                val candidates = stripped.split(Regex("\\s+"))
                    .map { it.trim().trim(',', '.', '(', ')', '/') }
                    .filter { it.matches(Regex("[A-Za-z]{2,6}")) }
                    .filterNot { it.uppercase(Locale.US).replace("-", "") in paperShortForms }
                    .filterNot { RoomCode.isRoom(it) }
                teacher = candidates.firstNotNullOfOrNull { TeacherInitials.expand(it, faculty) } ?: ""
            }
        }

        // Split cell into parts and separate subject vs short teacher initials/name
        val parts = normalizedRaw.split('\n', '/', ',')
            .map { it.trim().trim('(', ')') }
            .filter { p ->
                p.isNotBlank() &&
                    !roomRegex.matches(p) &&
                    !p.matches(Regex("\\b(?:I{1,4}|V|VI|VII|VIII)\\s*-\\s*[A-F]\\b")) &&
                    !p.equals("Tutorial", true) && !p.equals("TUT", true) &&
                    !p.equals("Prac", true) && !p.equals("Practical", true)
            }

        var subjectCandidate = stripped
        if (teacher.isNotBlank()) {
            subjectCandidate = subjectCandidate.replace(teacher, " ", ignoreCase = true)
            abbrLegend.entries.firstOrNull { it.value.equals(teacher, true) }?.key?.let { abbr ->
                subjectCandidate = subjectCandidate.replace("($abbr)", " ", ignoreCase = true)
            }
        } else if (parts.size >= 2) {
            val maybeTeacher = parts.firstOrNull {
                it.matches(Regex("[A-Z]{2,5}(?:\\+[A-Z]{2,5})?")) ||
                    it.startsWith("Dr.", true) || it.startsWith("Prof.", true) ||
                    (parts.size >= 3 && it == parts[1])
            }
            if (maybeTeacher != null) {
                teacher = abbrLegend[maybeTeacher.uppercase(Locale.US)] ?: maybeTeacher
                subjectCandidate = parts.filterNot { it == maybeTeacher || roomRegex.containsMatchIn(it) }.joinToString(" · ")
            }
        }

        // Resolve legend abbreviation if teacher is still short initials (2..5 chars)
        if (teacher.matches(Regex("[A-Z]{2,5}"))) {
            abbrLegend[teacher]?.let { teacher = it }
        }

        subjectCandidate = subjectCandidate
            .replace(Regex("\\([A-Z]{2,5}\\)"), " ")
            .replace(Regex("[,/|()]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { parts.firstOrNull().orEmpty().ifBlank { flat.take(36) } }

        // Expand short codes (e.g. UPT -> Understanding Political Theory) via matching portal faculty/papers
        if (teacher.isNotBlank()) {
            val linkedPapers = facultyToPaper.entries.firstOrNull { (fac, _) ->
                fac.contains(teacher, ignoreCase = true) || teacher.contains(fac.substringAfterLast(' '), ignoreCase = true)
            }?.value.orEmpty()
            if (linkedPapers.size == 1 && subjectCandidate.length <= 12 && !isElectivePlaceholder) {
                subjectCandidate = "$subjectCandidate (${linkedPapers.first()})"
            } else if (linkedPapers.size > 1 && subjectCandidate.length <= 12) {
                val initialsMatch = linkedPapers.firstOrNull { paperName ->
                    val acronym = paperName.split(' ').mapNotNull { w -> w.firstOrNull()?.takeIf { it.isLetter() } }
                        .joinToString("").uppercase(Locale.US)
                    acronym.contains(subjectCandidate.filter { it.isLetter() }.uppercase(Locale.US))
                }
                if (initialsMatch != null) subjectCandidate = "$subjectCandidate ($initialsMatch)"
            }
        }

        // If cell matches full registered paper name partially, clean it nicely
        if (subjectCandidate.length <= 4 && registeredNames.isNotEmpty() && !isElectivePlaceholder) {
            val match = registeredNames.firstOrNull { it.contains(subjectCandidate, ignoreCase = true) }
            if (match != null) subjectCandidate = match
        }

        return ParsedCellInfo(
            subject = subjectCandidate.trim(),
            teacher = teacher.trim(),
            room = room.trim(),
            type = type,
            isElectivePlaceholder = isElectivePlaceholder,
            electiveName = categoryThenName.orEmpty()
        )
    }

    private fun buildFacultyLookup(snapshot: Snapshot?): Map<String, List<String>> {
        if (snapshot == null) return emptyMap()
        val map = HashMap<String, MutableSet<String>>()
        snapshot.papers.forEach { p ->
            if (p.faculty.isNotBlank() && p.paperName.isNotBlank()) {
                map.getOrPut(p.faculty.trim()) { LinkedHashSet() }.add(p.paperName.trim())
            }
        }
        snapshot.attendance.forEach { a ->
            if (a.faculty.isNotBlank() && a.paperName.isNotBlank()) {
                map.getOrPut(a.faculty.trim()) { LinkedHashSet() }.add(a.paperName.trim())
            }
        }
        return map.mapValues { it.value.toList() }
    }

    private fun collectRegisteredPapers(snapshot: Snapshot?): List<Pair<String, String>> {
        if (snapshot == null) return emptyList()
        val map = LinkedHashMap<String, String>()
        snapshot.papers.forEach { if (it.paperName.isNotBlank()) map[normalizePaperCode(it.paperCode)] = it.paperName.trim() }
        snapshot.tentative.forEach {
            val c = normalizePaperCode(it.paperCode)
            if (it.paperName.isNotBlank() && !map.containsKey(c)) map[c] = it.paperName.trim()
        }
        snapshot.attendance.forEach {
            val c = normalizePaperCode(it.paperCode)
            if (it.paperName.isNotBlank() && !map.containsKey(c)) map[c] = it.paperName.trim()
        }
        return map.entries.map { it.key to it.value }
    }

    internal fun normalizePaperCode(raw: String): String {
        val t = raw.trim().substringBefore('#').trim()
        if (t.isBlank() || t.contains(':')) return ""
        if (t.contains('E', ignoreCase = true)) {
            runCatching { BigDecimal(t).toBigInteger().toString() }.getOrNull()?.let { return it }
        }
        val clean = t.filter { it.isLetterOrDigit() }.uppercase(Locale.US)
        // Exclude pure word/prose tokens (e.g. MONDAY, SECTION, THEORY) from being treated as paper codes.
        return if (clean.any { it.isDigit() }) clean else ""
    }

    private fun findElectiveSlotHint(classes: List<AutoTimetableClass>, keyword: String): String? {
        val hit = classes.firstOrNull {
            it.isElectivePlaceholder && it.subject.contains(keyword, ignoreCase = true)
        } ?: return null
        return "${hit.start}–${hit.end}"
    }

    private fun findAuxWorkbook(
        links: List<DepartmentTimetableLink>,
        session: AcademicSessionInfo,
        keywords: List<String>,
        sem: Int
    ): DepartmentTimetableLink? {
        return links.filter { link ->
            val norm = "${link.title} ${link.url}".lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), " ")
            keywords.any { kw -> Regex("\\b${Regex.escape(kw.trim())}\\b").containsMatchIn(norm) }
        }.maxByOrNull { link ->
            var s = 0
            if (link.title.contains(session.academicYear, true) || link.url.contains(session.academicYear, true)) s += 20
            if (link.title.contains(sem.toString(), true)) s += 10
            s
        }
    }

    private suspend fun loadElectiveMatches(
        link: DepartmentTimetableLink,
        category: String,
        targetSem: Int,
        section: String,
        papers: List<Pair<String, String>>,
        slotHint: String?,
        forceDownload: Boolean,
        store: SecureStore?,
        http: NetworkClient
    ): Pair<List<AutoElectiveSchedule>, String?> {
        val bytes = loadBytes(link.url, forceDownload, store, http)
            ?: return emptyList<AutoElectiveSchedule>() to "${link.title} could not be downloaded right now."
        if (isLegacyXls(bytes)) {
            return emptyList<AutoElectiveSchedule>() to "${link.title} is an old-format Excel file, which this app cannot read."
        }
        val wb = runCatching { XlsxWorkbookParser.parse(bytes) }.getOrNull()
            ?: return emptyList<AutoElectiveSchedule>() to "${link.title} could not be read. Try again later."

        val romanSem = arrayOf("", "I", "II", "III", "IV", "V", "VI", "VII", "VIII")[targetSem.coerceIn(1, 8)]
        val matchingSheets = wb.sheets.filter { s ->
            val u = s.name.uppercase(Locale.US)
            Regex("\\b(?:$targetSem(?:ST|ND|RD|TH)?|$romanSem)\\b").containsMatchIn(u)
        }.ifEmpty {
            listOfNotNull(pickBestSheet(wb.sheets, targetSem, section = "") ?: wb.sheets.firstOrNull())
        }

        val out = ArrayList<AutoElectiveSchedule>()
        for (sheet in matchingSheets) {
            val rows = sheet.fallbackRows
            if (rows.isEmpty()) continue

            // Header-aware table matching (works for GE III & V SEM + SEC&VAC tables)
            for (row in rows) {
                if (row.size < 3) continue
                val rowJoined = row.joinToString(" | ")
                if (rowJoined.contains("Paper Name", ignoreCase = true) || rowJoined.contains("Paper Code", ignoreCase = true)) continue

                // Find matching code or paper name among student's registered papers
                val rowCodes = row.map { normalizePaperCode(it) }.filter { it.count { c -> c.isDigit() } >= 6 }
                val matchedPaper = papers.firstOrNull { (code, name) ->
                    (code.isNotBlank() && code in rowCodes) ||
                        (name.length >= 5 && row.any { cell -> isPaperNameMatch(cell, name) })
                } ?: continue

                val codeStr = rowCodes.firstOrNull { it == matchedPaper.first }.orEmpty().ifBlank { matchedPaper.first }
                val paperName = row.firstOrNull { it.equals(matchedPaper.second, true) || isPaperNameMatch(it, matchedPaper.second) }
                    ?: matchedPaper.second
                val dept = row.getOrNull(1)?.takeIf { !it.matches(Regex("\\d+")) }.orEmpty()

                // Room + days + teacher typically live in trailing columns after Paper Code
                val tail = row.drop(3).joinToString(" · ")
                val roomForSec = extractSectionRoom(tail, section)
                val days = extractDaysSummary(tail)
                val teacher = row.lastOrNull()?.takeIf { !it.matches(Regex("\\d+(\\.\\d+)?")) }.orEmpty()

                val resolvedCat = when {
                    category != "SEC/VAC" -> category
                    sheet.name.contains("VAC", true) || tail.contains("VAC", true) -> "VAC"
                    else -> "SEC"
                }

                out.add(
                    AutoElectiveSchedule(
                        category = resolvedCat,
                        paperCode = codeStr,
                        paperName = paperName,
                        department = dept,
                        section = section,
                        teacher = teacher,
                        room = roomForSec,
                        daysSummary = days,
                        slotTimeHint = slotHint.orEmpty(),
                        sheetUrl = link.url
                    )
                )
            }
        }
        return out.distinctBy { "${it.category}|${it.paperName}" } to null
    }

    private suspend fun loadAecEvsClasses(
        link: DepartmentTimetableLink,
        courseLabel: String,
        targetSem: Int,
        section: String,
        papers: List<Pair<String, String>>,
        forceDownload: Boolean,
        store: SecureStore?,
        http: NetworkClient
    ): List<AutoTimetableClass> {
        val hasEvs = papers.any { (_, name) ->
            name.contains("environmental", true) || name.contains("evs", true) || name.contains("aec", true)
        }
        if (!hasEvs) return emptyList()

        val bytes = loadBytes(link.url, forceDownload, store, http) ?: return emptyList()
        if (isLegacyXls(bytes)) return emptyList()
        val wb = runCatching { XlsxWorkbookParser.parse(bytes) }.getOrNull() ?: return emptyList()
        val sheet = wb.sheets.firstOrNull { s ->
            val roman = arrayOf("", "I", "II", "III", "IV", "V", "VI", "VII", "VIII")[targetSem.coerceIn(1, 8)]
            Regex("\\b(?:$targetSem|$roman)\\b", RegexOption.IGNORE_CASE).containsMatchIn("${s.name} ${s.subtitle}")
        } ?: wb.sheets.firstOrNull() ?: return emptyList()

        val courseTokens = CollegeWebsiteClient.normalizeCourseText(courseLabel).split(' ')
            .filter { it.length >= 2 && it !in setOf("hons", "prog", "of", "and") }
        val evsPaperName = papers.firstOrNull { (_, n) ->
            n.contains("environmental", true) || n.contains("evs", true)
        }?.second ?: "AEC: Environmental Science"

        // The header row carries the period times; a cell whose own label has none is placed by
        // them, the same way the other timetable reader does it.
        val headerTimes = PeriodTimes.fromRows(sheet.fallbackRows + listOf(listOf(sheet.subtitle)))
        val out = ArrayList<AutoTimetableClass>()
        sheet.daySchedules.forEach { ds ->
            val dayNum = dayNameToNumber(ds.dayName) ?: return@forEach
            ds.entries.forEachIndexed { idx, cell ->
                val segments = cell.details.split('&', '\n').map { it.trim() }.filter { it.isNotBlank() }
                val matchedSeg = segments.firstOrNull { seg ->
                    val segNorm = CollegeWebsiteClient.normalizeCourseText(seg)
                    val hits = courseTokens.count { tok -> segNorm.contains(tok) }
                    val hasSecTag = Regex("\\bsec(?:tion)?\\b").containsMatchIn(segNorm)
                    val secOk = !hasSecTag || Regex("\\bsec(?:tion)?\\b[^\\n&]*\\b${Regex.escape(section.lowercase(Locale.US))}\\b").containsMatchIn(segNorm)
                    hits >= 2 && secOk
                } ?: return@forEachIndexed

                val (start, end) = parseTimeRange(cell.timeLabel, matchedSeg, headerTimes) ?: return@forEachIndexed
                val parsed = parseCellDetails(matchedSeg, emptyMap(), emptyList())
                out.add(
                    AutoTimetableClass(
                        day = dayNum,
                        start = start,
                        end = end,
                        periodLabel = cell.periodLabel,
                        subject = evsPaperName,
                        rawDetails = matchedSeg,
                        teacher = parsed.teacher,
                        room = parsed.room,
                        type = parsed.type
                    )
                )
            }
        }
        return out
    }

    private fun isPaperNameMatch(cell: String, registeredPaperName: String): Boolean {
        val cNorm = CollegeWebsiteClient.normalizeCourseText(cell)
        val pNorm = CollegeWebsiteClient.normalizeCourseText(registeredPaperName)
        if (cNorm.length < 4 || pNorm.length < 4) return false
        if (cNorm == pNorm || cNorm.contains(pNorm) || pNorm.contains(cNorm)) return true
        val pTokens = pNorm.split(' ').filter { it.length >= 4 && it !in setOf("paper", "course", "using", "basics", "indian") }
        return pTokens.size >= 2 && pTokens.count { cNorm.contains(it) } >= pTokens.size
    }

    private fun extractSectionRoom(raw: String, section: String): String {
        val secPattern = Regex("(?:Sec:?[^\\n]*?)\\b$section\\s*[-:]\\s*([A-Za-z0-9 -]{2,18})", RegexOption.IGNORE_CASE)
        secPattern.find(raw)?.groupValues?.getOrNull(1)?.trim()?.trimEnd(',', ')', ';')?.let { return it }
        val roomMatch = Regex("(?:R\\.?\\s*No\\.?\\s*-?\\s*[A-Za-z0-9-]+|R-\\s*[A-Za-z0-9-]+|CD-\\d+|T-?\\d+|Computer Lab\\d+|Lab\\s*[A-Za-z0-9-]+|\\([A-Za-z0-9 -]{2,14}\\))", RegexOption.IGNORE_CASE)
            .find(raw)?.value?.trim('(', ')', ' ')
        return roomMatch.orEmpty()
    }

    private fun extractDaysSummary(raw: String): String {
        val dayMatches = Regex("\\b(?:Mon(?:day)?|Tue(?:s(?:day)?)?|Wed(?:nesday)?|Thu(?:rs(?:day)?)?|Fri(?:day)?|Sat(?:urday)?)\\b", RegexOption.IGNORE_CASE)
            .findAll(raw)
            .map { it.value.take(3).lowercase(Locale.US).replaceFirstChar { c -> c.uppercase(Locale.US) } }
            .distinct()
            .toList()
        return dayMatches.joinToString(", ")
    }

    private fun dayNameToNumber(dayName: String): Int? {
        val u = dayName.trim().uppercase(Locale.US)
        return when {
            u.startsWith("MON") -> 1
            u.startsWith("TUE") -> 2
            u.startsWith("WED") -> 3
            u.startsWith("THU") -> 4
            u.startsWith("FRI") -> 5
            u.startsWith("SAT") -> 6
            u.startsWith("SUN") -> 7
            else -> null
        }
    }
}
