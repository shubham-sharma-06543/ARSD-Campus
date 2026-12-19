package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression suite built directly from live University of Delhi December 2026 NEP & Clash
 * PDF extracts (ba_hons, bsc_hons, bcom_hons, ba_prog, ge, dse, sec, vac, clash).
 *
 * Ensures multi-line date/time/title wraps, split dual-code semesters, subject-column
 * interleaving, mid-word breaks, admin parenthetical notes, written "Practical" titles,
 * and clash revised dates parse cleanly while keeping every fail-closed check intact.
 */
class RealDuDatesheetFormatsTest {

    @Test
    fun bscHonsInterleavedSubjectAndWrappedTitleWithNoSessionHeader() {
        val text = """
            DATE OF EXAM: 4TH DECEMBER, 2026 (FRIDAY) | TYPE: DISCIPLINE SPECIFIC CORE-13
            DATE START UNIQUE
            OF SUBJECT SEMESTER PAPER DESCRIPTION
            EXAM TIME CODE
            ALGORITHMS AND
            04-12- 09:30 COMPUTER
            5 2342013501 ADVANCED DATA
            2026 AM SCIENCE
            STRUCTURES
            04-12- 09:30 ELECTRONICS
            5 2512013501 EMBEDDED SYSTEMS
            2026 AM SCIENCE
        """.trimIndent()

        val rows = ExamsRepository.parsePdfText(
            text = text,
            sheet = "B.Sc. (Hons) · December 2026",
            sheetUrl = "https://misc.exam.du.ac.in/datesheetnd26/assets/NEP/B.Sc.%20(Hons).pdf",
            targets = listOf("2342013501"),
            hisSemester = "5",
            expectedNames = mapOf("2342013501" to "ALGORITHMS AND ADVANCED DATA STRUCTURES")
        )
        assertEquals(1, rows.size)
        assertEquals("04-12-2026", rows[0].dateText)
        assertEquals("09:30 AM", rows[0].timeText)
    }

    @Test
    fun baHonsWrappedTitlesAndSubjectOnCodeLineAndCrossScriptDevanagari() {
        val text = """
            DATE OF EXAM: 4TH DECEMBER, 2026 (FRIDAY) | TYPE: DISCIPLINE SPECIFIC CORE-13
            WRITING SKILS (1)
            04-12- 09:30 ENVIRONMENT AND
            GEOGRAPHY 5 2292103501
            2026 AM ECOLOGY
            LANGUAGE IN CONTEXT:
            04-12- 09:30
            GERMAN 5 2042123501 ADVANCED READING AND
            2026 AM
            WRITING SKILS (1)
            04-12- 09:30
            HINDI 5 2052103501 पाश्चात्य काव्यशास्त्र
            2026 AM
        """.trimIndent()

        val rows = ExamsRepository.parsePdfText(
            text = text,
            sheet = "B.A. (Hons) · December 2026",
            sheetUrl = "https://misc.exam.du.ac.in/datesheetnd26/assets/NEP/ba_hons.pdf",
            targets = listOf("2292103501", "2042123501", "2052103501"),
            hisSemester = "5",
            expectedNames = mapOf(
                "2292103501" to "ENVIRONMENT AND ECOLOGY",
                "2042123501" to "LANGUAGE IN CONTEXT: ADVANCED READING AND WRITING SKILLS - I",
                "2052103501" to "PASCHATYA KAVYASHASTRA"
            )
        )
        assertEquals(3, rows.size)
        assertTrue(rows.all { it.dateText == "04-12-2026" && it.timeText == "09:30 AM" })
        assertTrue(rows.first { it.code == "2052103501" }.nameUnverified)
    }

    @Test
    fun bcomHonsBlankAfterCodeWrappedAroundCommerceSubject() {
        val text = """
            DATE OF EXAM: 8TH DECEMBER, 2026 (TUESDAY) | TYPE: DISCIPLINE SPECIFIC CORE-7
            BUSINESS
            08-12-2026 09:30 AM COMMERCE 3 2412082301
            MATHEMATICS
        """.trimIndent()

        val rows = ExamsRepository.parsePdfText(
            text = text,
            sheet = "B.Com (Hons) · December 2026",
            sheetUrl = "https://misc.exam.du.ac.in/datesheetnd26/assets/NEP/bcom_hons.pdf",
            targets = listOf("2412082301"),
            hisSemester = "3",
            expectedNames = mapOf("2412082301" to "BUSINESS MATHEMATICS")
        )
        assertEquals(1, rows.size)
        assertEquals("08-12-2026", rows[0].dateText)
        assertEquals("09:30 AM", rows[0].timeText)
    }

    @Test
    fun baProgWrappedTitleAndWrittenPaperNamedPracticalAspects() {
        val text = """
            DATE OF EXAM: 4TH DECEMBER, 2026 (FRIDAY) | SESSION: EVENING | TIME: 02:30 PM TO 05:30 PM
            INTRODUCTORY
            04-12- 02:30
            ECONOMICS 5 2272203501
            2026 PM
            DEVELOPMENT ECONOMICS
            04-12- 02:30 ENTREPRENEURSHIP PRACTICAL ASPECTS OF
            5 2412253501
            2026 PM AND SMALL BUSINESS ENTREPRENEURSHIP
        """.trimIndent()

        val rows = ExamsRepository.parsePdfText(
            text = text,
            sheet = "B.A. (Prog) · December 2026",
            sheetUrl = "https://misc.exam.du.ac.in/datesheetnd26/assets/NEP/ba_prog.pdf",
            targets = listOf("2272203501", "2412253501"),
            hisSemester = "5",
            expectedNames = mapOf(
                "2272203501" to "INTRODUCTORY DEVELOPMENT ECONOMICS",
                "2412253501" to "PRACTICAL ASPECTS OF ENTREPRENEURSHIP"
            )
        )
        assertEquals(2, rows.size)
        assertTrue(rows.all { it.dateText == "04-12-2026" && it.timeText == "02:30 PM" })
    }

    @Test
    fun geMidWordWrapMergesCleanly() {
        val text = """
            DATE OF EXAM: 19TH DECEMBER, 2026 (SATURDAY) | SESSION: MORNING | TIME: 09:30 AM TO 12:30 PM
            19-12- 09:30 TOXIC SUBSTANCES AND H
            BIOMEDICAL SCIENCE 7 3184001003
            2026 AM UMAN HEALTH
        """.trimIndent()

        val rows = ExamsRepository.parsePdfText(
            text = text,
            sheet = "Generic Elective (GE)",
            sheetUrl = "https://misc.exam.du.ac.in/datesheetnd26/assets/NEP/ge.pdf",
            targets = listOf("3184001003"),
            hisSemester = "7",
            expectedNames = mapOf("3184001003" to "TOXIC SUBSTANCES AND HUMAN HEALTH")
        )
        assertEquals(1, rows.size)
        assertEquals("19-12-2026", rows[0].dateText)
        assertEquals("09:30 AM", rows[0].timeText)
    }

    @Test
    fun dseWrappedSubjectCannotImpersonatePaperDescription() {
        val text = """
            DATE OF EXAM: 7TH DECEMBER, 2026 (MONDAY) | SESSION: MORNING | TIME: 09:30 AM TO 12:30 PM
            BANKING, FINANCIAL
            07-12- 09:30
            SERVICES AND 7 6203460016 WEALTH MANAGEMENT
            2026 AM
            INSURANCE
        """.trimIndent()

        val matched = ExamsRepository.parsePdfText(
            text = text,
            sheet = "Discipline Specific Elective (DSE)",
            sheetUrl = "https://misc.exam.du.ac.in/datesheetnd26/assets/NEP/dse.pdf",
            targets = listOf("6203460016"),
            hisSemester = "7",
            expectedNames = mapOf("6203460016" to "WEALTH MANAGEMENT")
        )
        assertEquals(1, matched.size)

        // Fail closed: Subject column "BANKING" must not satisfy an unrelated expected title.
        val mismatched = ExamsRepository.parsePdfText(
            text = text,
            sheet = "Discipline Specific Elective (DSE)",
            sheetUrl = "https://misc.exam.du.ac.in/datesheetnd26/assets/NEP/dse.pdf",
            targets = listOf("6203460016"),
            hisSemester = "7",
            expectedNames = mapOf("6203460016" to "BANKING LAWS")
        )
        assertTrue(mismatched.isEmpty())
    }

    @Test
    fun secAndVacDualCodeSplitSemesterAndAdminNotesAndProseTypo() {
        val secText = """
            Evening Session: For Regular Students, the timings are from 02:30 AM to 03:30 AM.
            DATE OF EXAM: 5TH DECEMBER, 2026 (SATURDAY) | SESSION: EVENING | TIME: 02:30 PM TO 05:30 PM
            COMMUNICATION IN EVERYDAY LIFE
            05-12- 02:30 2036000002 /
            5 (MEANT FOR SOL STUDENTS ONLY
            2026 PM 2036001002
            AD. IN 2022)
        """.trimIndent()

        val secReg = ExamsRepository.parsePdfText(
            text = secText,
            sheet = "Skill Enhancement Course (SEC)",
            sheetUrl = "https://misc.exam.du.ac.in/datesheetnd26/assets/NEP/sec.pdf",
            targets = listOf("2036000002"),
            hisSemester = "5",
            expectedNames = mapOf("2036000002" to "COMMUNICATION IN EVERYDAY LIFE")
        )
        assertEquals(1, secReg.size)
        assertEquals("05-12-2026", secReg[0].dateText)
        assertEquals("02:30 PM", secReg[0].timeText)

        val vacText = """
            DATE OF EXAM: 21ST DECEMBER, 2026 (MONDAY) | SESSION: MORNING | TIME: 09:30 AM TO 12:30 PM
            READING INDIAN FICTION IN
            21-12- 09:30 6967000014 / ENGLISH (FOR REGULAR &
            1
            2026 AM 6967001014 MEANT FOR SOL STUDENTS
            ONLY AD. IN 2022 )
        """.trimIndent()

        val vacReg = ExamsRepository.parsePdfText(
            text = vacText,
            sheet = "Value Addition Course (VAC)",
            sheetUrl = "https://misc.exam.du.ac.in/datesheetnd26/assets/NEP/vac.pdf",
            targets = listOf("6967000014"),
            hisSemester = "1",
            expectedNames = mapOf("6967000014" to "READING INDIAN FICTION IN ENGLISH")
        )
        assertEquals(1, vacReg.size)
        assertEquals("21-12-2026", vacReg[0].dateText)
        assertEquals("09:30 AM", vacReg[0].timeText)
    }

    @Test
    fun clashDatesheetUsesRevisedDateAndScoresBelowRegularSheets() {
        val clashText = """
            Date sheet of Clash Exams in Semester -I Exams November/December-2026
            07-12-2026 2:30 PM 1 2412091101 BUSINESS ORGANISATION AND MANAGEMENT 30-12-2026 9:30 AM
            07-12-2026 9:30 AM 1 2312101101 HISTORY OF INDIA I (FORM THE BEGINNING TO FOURTH CENTURY BCE) 30-12-2026 9:30 AM
        """.trimIndent()

        val rows = ExamsRepository.parsePdfText(
            text = clashText,
            sheet = "notice and datesheet_of_clash_exam_nd26",
            sheetUrl = "https://misc.exam.du.ac.in/datesheetnd26/assets/NEP/clash.pdf",
            targets = listOf("2412091101", "2312101101"),
            hisSemester = "1",
            expectedNames = mapOf(
                "2412091101" to "BUSINESS ORGANISATION AND MANAGEMENT",
                "2312101101" to "HISTORY OF INDIA-I (FROM THE BEGINNING TO FOURTH CENTURY BCE)"
            )
        )
        assertEquals(2, rows.size)
        assertTrue(rows.all { it.dateText == "30-12-2026" && it.timeText.equals("9:30 AM", ignoreCase = true) })

        val regularScore = ExamsRepository.scoreSheet(
            label = "B.A. (Hons) · December 2026",
            course = "B.A. (Hons) History",
            path = "assets/NEP/ba_hons.pdf"
        )
        val clashScore = ExamsRepository.scoreSheet(
            label = "notice and datesheet_of_clash_exam_nd26",
            course = "B.A. (Hons) History",
            path = "assets/NEP/notice and datesheet_of_clash_exam_nd26.pdf"
        )
        assertTrue(regularScore > clashScore)
        assertTrue(ExamsRepository.SHEET_CACHE_SCHEMA >= 4)
    }

    @Test
    fun excludesSolPathsRepeaterAndEssentialRepeatClashSheetsFromAllSheetsAndScoring() {
        val indexHtml = """
            <html><body>
              <a href="assets/NEP/B.A. (Hons) · December 2026.pdf">View datesheet ↗</a>
              <a href="assets/NEP/B.A. (Prog)-SOL · December 2026.pdf">View datesheet ↗</a>
              <a href="assets/SOL SIG CBCS/BA(H) 22-SEM.V-III-I.pdf">View datesheet ↗</a>
              <a href="assets/NEP/notice and datesheet_of_clash_exam_nd26.pdf">View datesheet ↗</a>
              <a href="assets/date sheet DSJ REPEATER.pdf">View datesheet ↗</a>
              <a href="assets/NEP/Generic Elective (GE) · December 2026.pdf">View datesheet ↗</a>
            </body></html>
        """.trimIndent()
        val doc = org.jsoup.Jsoup.parse(indexHtml, "https://misc.exam.du.ac.in/datesheetnd26/")
        val browsable = ExamsRepository.discoverAllSheets(doc, "https://misc.exam.du.ac.in/datesheetnd26/")
        val labels = browsable.map { it.label }
        assertEquals(
            listOf("B.A. (Hons) · December 2026", "Generic Elective (GE) · December 2026"),
            labels
        )
        val ranked = ExamsRepository.rankCandidates(doc, "https://misc.exam.du.ac.in/datesheetnd26/", "B.A. (Hons) History")
        assertEquals(
            listOf("B.A. (Hons) · December 2026", "Generic Elective (GE) · December 2026"),
            ranked.map { it.label }
        )
        assertEquals(0, ExamsRepository.scoreSheet("BA(H) 22-SEM.V-III-I", "B.A. (Hons) History", "assets/SOL SIG CBCS/BA(H) 22-SEM.V-III-I.pdf"))
        assertEquals(0, ExamsRepository.scoreSheet("date sheet DSJ REPEATER", "Journalism", "assets/date sheet DSJ REPEATER.pdf"))
    }

    @Test
    fun dropsSingleCodeSolOnlyAndEssentialRepeatRowsInsideRegularPdf() {
        val text = """
            DATE OF EXAM: 12TH DECEMBER, 2026 (SATURDAY) | SESSION: MORNING | TIME: 09:30 AM TO 12:30 PM
            12-12-2026 09:30 AM 1 2036001002 COMMUNICATION IN EVERYDAY LIFE (SOL STUDENTS ONLY)
            12-12-2026 09:30 AM 1 2322101101 UNDERSTANDING POLITICAL THEORY (ESSENTIAL REPEAT)
        """.trimIndent()
        val rows = ExamsRepository.parsePdfText(
            text = text,
            sheet = "Skill Enhancement Course",
            sheetUrl = "https://misc.exam.du.ac.in/datesheetnd26/assets/NEP/sec.pdf",
            targets = listOf("2036001002", "2322101101"),
            hisSemester = "1",
            expectedNames = mapOf(
                "2036001002" to "COMMUNICATION IN EVERYDAY LIFE",
                "2322101101" to "UNDERSTANDING POLITICAL THEORY"
            )
        )
        assertTrue(rows.isEmpty())
    }

    @Test
    fun failClosedAdversarialWrappedRowsStayDropped() {
        val text = """
            DATE OF EXAM: 11TH DECEMBER, 2026 (FRIDAY)
            11-12- POLITICAL IDEAS AND INSTITUTION IN
            1 2322101102
            2026 SCIENCE EUROPEAN POLITICAL THOUGHT
        """.trimIndent()

        // Both missing time AND wrong geographic region word -> must stay strictly dropped.
        val rows = ExamsRepository.parsePdfText(
            text = text,
            sheet = "B.A. (Hons)",
            sheetUrl = "https://misc.exam.du.ac.in/datesheetnd26/assets/NEP/ba_hons.pdf",
            targets = listOf("2322101102"),
            hisSemester = "1",
            expectedNames = mapOf("2322101102" to "IDEAS AND INSTITUTION IN INDIAN POLITICAL THOUGHT")
        )
        assertTrue(rows.isEmpty())

        // Even with valid time printed, EUROPEAN != INDIAN must stay dropped!
        val timedWrongRegion = text.replace("11-12-", "11-12- 09:30").replace("2026", "2026 AM")
        val wrongRows = ExamsRepository.parsePdfText(
            text = timedWrongRegion,
            sheet = "B.A. (Hons)",
            sheetUrl = "https://misc.exam.du.ac.in/datesheetnd26/assets/NEP/ba_hons.pdf",
            targets = listOf("2322101102"),
            hisSemester = "1",
            expectedNames = mapOf("2322101102" to "IDEAS AND INSTITUTION IN INDIAN POLITICAL THOUGHT")
        )
        assertTrue(wrongRows.isEmpty())
    }

    @Test
    fun formattedSemesterStringsAndVerificationFlagsRoundTripCleanly() {
        val text = """
            DATE OF EXAM: 18TH DECEMBER, 2026 (FRIDAY) | SESSION: MORNING | TIME: 09:30 AM TO 12:30 PM
            18-12-2026 09:30 AM 5 2342013501 DATABASE MANAGEMENT SYSTEMS
        """.trimIndent()
        listOf("Sem 5", "V (2026-27)", "5th").forEach { semText ->
            val rows = ExamsRepository.parsePdfText(
                text = text,
                sheet = "B.Sc. (Hons.) Computer Science",
                sheetUrl = "https://misc.exam.du.ac.in/datesheetnd26/assets/NEP/bsc_cs.pdf",
                targets = listOf("2342013501"),
                hisSemester = semText,
                expectedNames = mapOf("2342013501" to "DATABASE MANAGEMENT SYSTEMS")
            )
            assertEquals("Expected match for $semText", 1, rows.size)
        }

        val original = ExamResult(
            entries = listOf(
                ExamEntry(
                    code = "2342013501",
                    paperName = "DATABASE MANAGEMENT SYSTEMS",
                    dateText = "18-12-2026",
                    timeText = "09:30 AM",
                    sheet = "CS",
                    semesterText = "5",
                    semesterUnverified = true,
                    nameUnverified = true
                )
            ),
            fetchedAt = 12345L
        )
        val decoded = ExamsRepository.decode(ExamsRepository.encode(original))
        assertEquals(original.entries.single(), decoded?.entries?.single())
    }

    @Test
    fun slashSeparatedMultiSemesterRowMatchesListedSemestersOnly() {
        val text = """
            DATE OF EXAM: 15TH DECEMBER, 2026 (TUESDAY) | SESSION: EVENING | TIME: 02:30 PM TO 05:30 PM
            15-12-2026 02:30 PM 1/3/5 2036000002 COMMUNICATION IN EVERYDAY LIFE
        """.trimIndent()
        val matchSem5 = ExamsRepository.parsePdfText(
            text = text,
            sheet = "Skill Enhancement Course",
            sheetUrl = "https://misc.exam.du.ac.in/datesheetnd26/assets/NEP/sec.pdf",
            targets = listOf("2036000002"),
            hisSemester = "V",
            expectedNames = mapOf("2036000002" to "COMMUNICATION IN EVERYDAY LIFE")
        )
        assertEquals(1, matchSem5.size)
        val mismatchSem2 = ExamsRepository.parsePdfText(
            text = text,
            sheet = "Skill Enhancement Course",
            sheetUrl = "https://misc.exam.du.ac.in/datesheetnd26/assets/NEP/sec.pdf",
            targets = listOf("2036000002"),
            hisSemester = "II",
            expectedNames = mapOf("2036000002" to "COMMUNICATION IN EVERYDAY LIFE")
        )
        assertTrue(mismatchSem2.isEmpty())
    }
}
