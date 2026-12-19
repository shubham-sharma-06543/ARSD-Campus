package com.arsdportal.data

import com.arsdportal.core.RequestPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PatchAuditRegressionTest {

    @Test
    fun recordDiffSeparatesTheoryAndPracticalSharingSamePaperCode() {
        val before = Snapshot(
            profile = Profile(name = "Student", collegeRoll = "24/1"),
            attendance = listOf(
                PaperAttendance(paperCode = "DSC101", paperName = "Algorithms", paperType = "TE", held = 10, attended = 8, faculty = "A", months = emptyList()),
                PaperAttendance(paperCode = "DSC101", paperName = "Algorithms Lab", paperType = "PE", held = 6, attended = 6, faculty = "B", months = emptyList())
            ),
            marks = emptyList(),
            papers = emptyList()
        )
        val changes = RecordDiff.between(previous = before, fresh = before)
        assertTrue("Identical theory + practical rows must not trigger false attendance diff", changes.isEmpty)
    }

    @Test
    fun snapshotJsonPreservesPaperTeachersSectionAndBenefitTotal() {
        val snap = Snapshot(
            profile = Profile(name = "Student", collegeRoll = "24/1"),
            attendance = listOf(
                PaperAttendance(
                    paperCode = "DSC101",
                    paperName = "Algorithms",
                    paperType = "'TE'",
                    held = 10,
                    attended = 8,
                    faculty = "Dr. A",
                    months = listOf(
                        AttendanceRow(
                            paperCode = "DSC101",
                            paperName = "Algorithms",
                            paperType = "'TE'",
                            month = "Nov",
                            held = 10,
                            attended = 8,
                            finalHeld = 10,
                            finalAttended = 8,
                            faculty = "Dr. A",
                            totalAttendedWithBenefit = 9
                        )
                    )
                )
            ),
            marks = emptyList(),
            papers = listOf(
                PaperDetail(
                    paperCode = "DSC101",
                    paperName = "Algorithms",
                    paperType = "Core",
                    maxTheory = "90",
                    maxIa = "30",
                    maxPractical = "40",
                    faculty = "Dr. A",
                    facultyCode = "FA",
                    section = "A",
                    paperSection = "P-B",
                    discipline = "Computer Science",
                    teachers = listOf(PaperTeacher("Dr. A", "P-A", "FA"), PaperTeacher("Dr. B", "P-B", "FB"))
                )
            )
        )
        val decoded = SnapshotJson.decode(SnapshotJson.encode(snap))
        assertEquals(9, decoded.attendance.single().months.single().totalAttendedWithBenefit)
        val paper = decoded.papers.single()
        assertEquals("40", paper.maxPractical)
        assertEquals("P-B", paper.paperSection)
        assertEquals("Computer Science", paper.discipline)
        assertEquals(2, paper.teachers.size)
        assertEquals("Dr. B", paper.teachers[1].name)
    }

    @Test
    fun courseTimetableEnginePicksSemester3ForFourSemesterPgWorkbook() {
        val pgTabs = listOf(
            XlsxSheetContent(name = "I", subtitle = "M.A. English Sem I", daySchedules = emptyList(), fallbackRows = emptyList()),
            XlsxSheetContent(name = "II", subtitle = "M.A. English Sem II", daySchedules = emptyList(), fallbackRows = emptyList()),
            XlsxSheetContent(name = "III", subtitle = "M.A. English Sem III", daySchedules = emptyList(), fallbackRows = emptyList()),
            XlsxSheetContent(name = "IV", subtitle = "M.A. English Sem IV", daySchedules = emptyList(), fallbackRows = emptyList())
        )
        assertEquals("III", CourseTimetableEngine.pickBestSheet(pgTabs, targetSem = 3, section = "")?.name)
    }

    @Test
    fun timetableCodecIgnoresEarlierIdParamEndingInDAndPadsEndTime() {
        val link = TimetableCodec.encodeShareUri(
            listOf(ClassSlot("1", 1, "09:30", "10:30", "DSA", "Dr. A", "12", "Theory"))
        )
        val token = link.substringAfter("d=")
        val uriWithIdParam = "arsdcampus://timetable?id=999&v=2&d=$token#top"
        val decoded = TimetableCodec.decodeShareUri(uriWithIdParam)
        assertNotNull(decoded)
        assertEquals(1, decoded!!.size)
        assertEquals("DSA", decoded.single().subject)

        val legacy = TimetableCodec.decodeJson(
            """[{"day":1,"start":"9:05","end":"9:55","subject":"OS"}]"""
        )
        assertEquals("09:05", legacy.single().start)
        assertEquals("09:55", legacy.single().end)
    }

    @Test
    fun resolveSafeHttpsPreservesFragmentWithoutPercentEncodingHash() {
        val url = CollegeWebsiteClient.resolveSafeHttps(
            "https://arsdcollege.ac.in/",
            "uploads/My File.pdf#page=2"
        )
        assertEquals("https://arsdcollege.ac.in/uploads/My%20File.pdf#page=2", url)
    }

    @Test
    fun requestPolicyAllowsGetDowngradedRedirectAcrossHostsWhenNoBodyRemains() {
        assertTrue(RequestPolicy.mayFollowRedirect("https://arsdcollege.in/a", "https://www.arsdcollege.in/b", carriesBody = false))
        assertFalse(RequestPolicy.mayFollowRedirect("https://arsdcollege.in/a", "https://www.arsdcollege.in/b", carriesBody = true))
        assertNull(CollegeWebsiteClient.resolveSafeHttps("https://arsdcollege.ac.in/", "javascript:void(0)"))
    }

    @Test
    fun icsTextEscapesRfc5545SpecialCharactersAndNewlines() {
        val raw = "Economics, Part I; Micro\nRoom 12\\Block B"
        assertEquals("Economics\\, Part I\\; Micro Room 12\\\\Block B", IcsText.escape(raw))
    }

    @Test
    fun clashDetectorFindsOverlapsWithoutFalsePositiveOnAdjacentSlots() {
        val slots = listOf(
            ClassSlot("s1", 1, "09:30", "10:30", "DSA", "", "", "Theory"),
            ClassSlot("s2", 1, "10:30", "11:30", "OS", "", "", "Theory"),
            ClassSlot("s3", 1, "10:00", "11:00", "GE Maths", "", "", "Theory"),
            ClassSlot("s4", 2, "09:30", "10:30", "DBMS", "", "", "Theory")
        )
        val clashes = ClashDetector.clashingSlots(slots)
        assertEquals(listOf("GE Maths"), clashes["s1"])
        assertEquals(listOf("GE Maths"), clashes["s2"])
        assertEquals(listOf("DSA", "OS"), clashes["s3"])
        assertNull(clashes["s4"])
    }

    @Test
    fun attendanceMarksFollowsDuOrdinanceBandsAccurately() {
        assertTrue(AttendanceMarks.carriesAttendanceMarks(PaperCategory.THEORY))
        assertFalse(AttendanceMarks.carriesAttendanceMarks(PaperCategory.PRACTICAL))
        assertEquals(AttendanceMarkAward(6.0, 6), AttendanceMarks.award(85.0, 30))
        assertEquals(AttendanceMarkAward(3.6, 6), AttendanceMarks.award(76.2, 30))
        assertEquals(AttendanceMarkAward(0.0, 6), AttendanceMarks.award(66.5, 30))
        assertEquals(AttendanceMarkAward(5.0, 5), AttendanceMarks.award(86.0, 25))
        assertNull(AttendanceMarks.award(90.0, 40))
    }

    @Test
    fun requestPolicyInstitutionalHostAllowlistRestrictsWebViewerAndExams() {
        assertTrue(RequestPolicy.isCollegeOrUniversityUrl("https://arsdcollege.in/Internet/Student/Home.aspx"))
        assertTrue(RequestPolicy.isCollegeOrUniversityUrl("https://exam.du.ac.in/exam/"))
        assertTrue(RequestPolicy.isCollegeOrUniversityUrl("https://misc.exam.du.ac.in/qbank/"))
        assertFalse(RequestPolicy.isCollegeOrUniversityUrl("http://arsdcollege.in/"))
        assertFalse(RequestPolicy.isCollegeOrUniversityUrl("https://example.com/phishing.pdf"))
        assertFalse(RequestPolicy.isCollegeOrUniversityUrl("https://fake-arsdcollege.in/"))
    }

    @Test
    fun examsRepositorySeasonFoldersOrderHandlesJanFebWrapAndSpring() {
        fun cal(year: Int, month: Int): java.util.Calendar = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.YEAR, year)
            set(java.util.Calendar.MONTH, month)
            set(java.util.Calendar.DAY_OF_MONTH, 15)
        }
        assertEquals(
            "https://misc.exam.du.ac.in/datesheetnd25/",
            ExamsRepository.seasonFolders(cal(2026, java.util.Calendar.JANUARY)).first()
        )
        assertEquals(
            "https://misc.exam.du.ac.in/datesheetnd26/",
            ExamsRepository.seasonFolders(cal(2026, java.util.Calendar.DECEMBER)).first()
        )
        assertEquals(
            "https://misc.exam.du.ac.in/datesheetmj26/",
            ExamsRepository.seasonFolders(cal(2026, java.util.Calendar.MARCH)).first()
        )
    }

    @Test
    fun xlsxWorkbookParserCapsExcessiveColumnSpanWithoutOom() {
        val baos = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(baos).use { zos ->
            fun entry(name: String, xml: String) {
                zos.putNextEntry(java.util.zip.ZipEntry(name))
                zos.write(xml.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            entry(
                "xl/_rels/workbook.xml.rels",
                """<Relationships><Relationship Id="rId1" Target="worksheets/sheet1.xml"/></Relationships>"""
            )
            entry(
                "xl/workbook.xml",
                """<workbook><sheets><sheet name="SemI" r:id="rId1"/></sheets></workbook>"""
            )
            entry(
                "xl/worksheets/sheet1.xml",
                """<worksheet><sheetData><row r="1"><c r="A1" t="inlineStr"><is><t>Period</t></is></c><c r="XFD1" t="inlineStr"><is><t>Far</t></is></c></row></sheetData></worksheet>"""
            )
        }
        val parsed = XlsxWorkbookParser.parse(baos.toByteArray())
        assertEquals(1, parsed.sheets.size)
        assertTrue(parsed.sheets.single().fallbackRows.first().size <= 129)
    }

    @Test
    fun registeredPaperMapUsesOnlyPapersAndFacultyExcludingTentativeMarksAttendance() {
        val snap = Snapshot(
            profile = Profile(name = "Student", collegeRoll = "24/100", semester = "V"),
            papers = listOf(
                PaperDetail("2342013501", "Algorithms", "Core"),
                PaperDetail("2342013501", "Algorithms Lab", "Practical")
            ),
            attendance = listOf(
                PaperAttendance("2342099999", "Old Attendance Subject", "Theory", 10, 8, 10, 8, "Dr. B", emptyList())
            ),
            marks = listOf(
                MarksRow("2342088888", "Old Marks Subject", "30", "25", "10", "8")
            ),
            tentative = listOf(
                TentativeChoice("2346007777", "Next Sem Tentative SEC", "SEC", "1", "", "III", "6")
            )
        )
        val mapped = ExamsRepository.registeredPaperMap(snap)
        assertEquals(mapOf("2342013501" to "Algorithms"), mapped)
        assertFalse(mapped.containsKey("2346007777"))
        assertFalse(mapped.containsKey("2342088888"))
        assertFalse(mapped.containsKey("2342099999"))
        assertTrue(ExamsRepository.SHEET_CACHE_SCHEMA >= 5)
    }
}
