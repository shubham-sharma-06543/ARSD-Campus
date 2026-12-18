package com.arsdportal.data

import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PortalParserTest {

    @Test
    fun strictIntDoesNotConcatenateDecimals() {
        assertEquals(12, PortalParser.strictInt("12.5"))
        assertEquals(45, PortalParser.strictInt("45"))
        assertNull(PortalParser.strictInt("-"))
        assertNull(PortalParser.strictInt("N/A"))
        assertNull(PortalParser.strictInt(""))
    }

    @Test
    fun profileParsesCourseNameAndAllBasicFields() {
        val html = """
            <html><body><table>
                <tr><td>College Roll No.</td><td><span id="lblrollno">24/10001</span></td></tr>
                <tr><td>Name</td><td><span id="lblname">AARAV SHARMA</span></td></tr>
                <tr><td>Enrollment No.</td><td><span id="lbleno">24ARSD001</span></td></tr>
                <tr><td>Course</td><td><span id="lblcoursecode">527</span></td></tr>
                <tr><td>Course Name</td><td><span id="lblcoursename">B.A. (Hons) Political Science</span></td></tr>
                <tr><td>Part</td><td><span id="lblpart">II</span></td></tr>
                <tr><td>Semester</td><td><span id="lblsem">III</span></td></tr>
            </table></body></html>
        """.trimIndent()
        val p = PortalParser.profile(Jsoup.parse(html))
        assertEquals("24/10001", p.collegeRoll)
        assertEquals("AARAV SHARMA", p.name)
        assertEquals("24ARSD001", p.enrolment)
        assertEquals("527", p.courseCode)
        assertEquals("B.A. (Hons) Political Science", p.courseName)
        assertEquals("II", p.part)
        assertEquals("III", p.semester)
    }

    @Test
    fun attendanceSeparatesTheoryAndPracticalAndDeduplicatesMonths() {
        val html = """
            <html><body>
            <select id="ddlpapertype">
                <option value="0">--Select--</option>
                <option value="'TE'">Theory</option>
                <option value="'PE'">Practical</option>
            </select>
            <table id="gvshow">
                <tr>
                    <th>Paper Code</th><th>PAPER_NAME</th><th>PAPER_TYPE</th><th>MONTH</th>
                    <th>LECT_HELD</th><th>LECT_ATTD</th><th>Final Lect. Held</th><th>Final Lect. Attended</th>
                    <th>Faculty Name</th><th>Bft. Med.</th>
                </tr>
                <tr><td>2322101101</td><td>Political Theory</td><td>TE</td><td>Oct</td><td>20</td><td>16</td><td>20</td><td>18</td><td>Dr. Rao</td><td>2</td></tr>
                <tr><td>2322101101</td><td>Political Theory</td><td>TE</td><td>Oct</td><td>20</td><td>16</td><td>20</td><td>18</td><td>Dr. Rao</td><td>2</td></tr>
                <tr><td>2322101101</td><td>Political Theory</td><td>PE</td><td>Oct</td><td>10</td><td>9</td><td>10</td><td>9</td><td>Dr. Rao</td><td>0</td></tr>
            </table>
            </body></html>
        """.trimIndent()
        val doc = Jsoup.parse(html)
        assertEquals(listOf("'TE'", "'PE'"), PortalParser.attendanceTypeOptions(doc))
        val rows = PortalParser.attendance(doc)
        val grouped = PortalParser.groupAttendance(rows)
        assertEquals(2, grouped.size)
        val theory = grouped.first { it.category == PaperCategory.THEORY }
        val practical = grouped.first { it.category == PaperCategory.PRACTICAL }
        assertEquals(18, theory.effectiveAttended)
        assertEquals(20, theory.effectiveHeld)
        assertEquals(2, theory.totalBenefit)
        assertEquals(9, practical.effectiveAttended)
        assertEquals(10, practical.effectiveHeld)
    }

    @Test
    fun theCollegesOwnPercentageIsReadFromItsLabel() {
        fun pct(html: String): Double? = PortalParser.attendancePercentage(Jsoup.parse(html))
        assertEquals(53.91, pct("""<html><body><span id="lbl_percentage">53.91 %</span></body></html>""")!!, 0.001)
        assertEquals(53.91, pct("""<html><body><span id="lbl_percentage">Percentage : 53.91</span></body></html>""")!!, 0.001)
        assertEquals(53.91, pct("""<html><body><span id="lbl_percentage">69 / 128 = 53.91%</span></body></html>""")!!, 0.001)
        assertNull(pct("""<html><body><span id="lblmsg">No Record Found!</span></body></html>"""))
        assertNull(pct("""<html><body><span id="lbl_percentage">--</span></body></html>"""))
        assertNull(pct("""<html><body><span id="lbl_percentage">140.5</span></body></html>"""))
    }

    @Test
    fun attendanceRespectsNoRecordMessage() {
        val html = """<html><body><span id="lblmsg">No Record Found!</span></body></html>"""
        assertTrue(PortalParser.attendance(Jsoup.parse(html)).isEmpty())
    }

    @Test
    fun mergePapersAndFacultyCombinesByPaperCode() {
        val papers = listOf(PaperDetail("2322101101", "Political Theory", maxTheory = "90", maxIa = "70"))
        val faculty = listOf(PaperDetail("2322101101", "Political Theory", faculty = "Dr. Sharma", facultyCode = "F12", section = "A"))
        val merged = PortalParser.mergePapersAndFaculty(papers, faculty)
        assertEquals(1, merged.size)
        assertEquals("Dr. Sharma", merged[0].faculty)
        assertEquals("F12", merged[0].facultyCode)
        assertEquals("A", merged[0].section)
        assertEquals("90", merged[0].maxTheory)
    }

    @Test
    fun mergeUsesFacultyRowWhenThePrintedSectionsDiffer() {
        // The papers page prints his class section, the faculty page prints a paper section.
        // They are different columns on different pages, so a difference between them is not
        // a reason to drop a teacher: the portal itself prints B for one of his papers.
        val papers = listOf(PaperDetail("2322101101", "Political Theory", section = "A"))
        val faculty = listOf(PaperDetail("2322101101", "Political Theory", faculty = "Dr. Sharma", section = "B"))
        val merged = PortalParser.mergePapersAndFaculty(papers, faculty)
        assertEquals(1, merged.size)
        assertEquals("Dr. Sharma", merged[0].faculty)
    }

    @Test
    fun facultyCellKeepsOnlyTheName() {
        assertEquals("DR. SUMIT PRASHER", PortalParser.facultyName("DR. SUMIT PRASHER (PLSP), Paper Sec: A"))
        assertEquals("MS. SARUCHI TANDON", PortalParser.facultyName("MS. SARUCHI TANDON (ELST), Paper Sec: A"))
        assertEquals("Dr. Indrajeet Kumar Jha", PortalParser.facultyName("(PLIK) Dr. Indrajeet Kumar Jha"))
        assertEquals("PLSP", PortalParser.facultyCode("DR. SUMIT PRASHER (PLSP), Paper Sec: A"))
    }

    @Test
    fun papersReadTheClassSectionNotThePaperSection() {
        val html = """
            <html><body><table>
              <tr><th>Course Code</th><th>Paper Code</th><th>Paper Name</th><th>Class Section</th><th>Paper Section (If any)</th><th>Faculty with Paper Section</th></tr>
              <tr><td>22527</td><td>2322101101</td><td>UNDERSTANDING POLITICAL THEORY</td><td>A</td><td>NILL</td><td>DR. SUMIT PRASHER (PLSP), Paper Sec: A</td></tr>
            </table></body></html>
        """.trimIndent()
        val papers = PortalParser.papers(Jsoup.parse(html))
        assertEquals(1, papers.size)
        assertEquals("A", papers[0].section)
        assertEquals("DR. SUMIT PRASHER", papers[0].faculty)
    }

    @Test
    fun marksConfirmationFieldsAreRead() {
        val html = """
            <html><body><table>
              <tr><td>IA &amp; TU Confirm Status</td><td>Nil</td></tr>
              <tr><td>IA &amp; TU Confirm Date</td><td>Nil</td></tr>
            </table></body></html>
        """.trimIndent()
        val confirmation = PortalParser.iaConfirmation(Jsoup.parse(html))
        assertEquals("Nil", confirmation.first)
        assertEquals("Nil", confirmation.second)
    }

    @Test
    fun mergeDropsFacultyRowsThatMatchNoPaper() {
        val papers = listOf(PaperDetail("2322101101", "Political Theory"))
        val faculty = listOf(
            PaperDetail("2322101101", "Political Theory", faculty = "Dr. Sharma", section = "A"),
            PaperDetail("2322109900", "Some Other Paper", faculty = "Dr. Not His", section = "A")
        )
        val merged = PortalParser.mergePapersAndFaculty(papers, faculty)
        assertEquals(1, merged.size)
        assertEquals("Dr. Sharma", merged[0].faculty)
    }

    @Test
    fun mergeKeepsBothTeachersOnOnePaper() {
        val papers = listOf(PaperDetail("2322101101", "Political Theory"))
        val faculty = listOf(
            PaperDetail("2322101101", "Political Theory", faculty = "Dr. One"),
            PaperDetail("2322101101", "Political Theory", faculty = "Dr. Two")
        )
        val merged = PortalParser.mergePapersAndFaculty(papers, faculty)
        assertEquals(1, merged.size)
        // Both teachers belong to the one paper, so both are kept on its card. Collapsing them
        // into a note hid a teacher the portal had given him.
        assertEquals(setOf("Dr. One", "Dr. Two"), merged[0].teachers.map { it.name }.toSet())
        assertEquals("Dr. One, Dr. Two", merged[0].faculty)
    }

    @Test
    fun mergeShowsNothingWhenThePapersPageDidNotLoad() {
        val faculty = listOf(PaperDetail("2322101101", "Political Theory", faculty = "Dr. Sharma"))
        assertTrue(PortalParser.mergePapersAndFaculty(emptyList(), faculty).isEmpty())
    }

    @Test
    fun attendanceNamesATeacherOnlyWhenEveryMonthAgrees() {
        fun row(month: String, faculty: String) = AttendanceRow(
            paperCode = "2322101101",
            paperName = "Political Theory",
            paperType = "TE",
            month = month,
            held = 10,
            attended = 8,
            finalHeld = 30,
            finalAttended = 24,
            faculty = faculty
        )
        val agrees = PortalParser.groupAttendance(listOf(row("Aug", "Dr. Sharma"), row("Sep", "Dr. Sharma")))
        assertEquals("Dr. Sharma", agrees.single().faculty)

        val disagrees = PortalParser.groupAttendance(listOf(row("Aug", "Dr. Sharma"), row("Sep", "Dr. Verma")))
        assertEquals("", disagrees.single().faculty)
    }

    @Test
    fun aPaperGroupedByCodeIsNamedWithTheLongestNameThePortalPrinted() {
        // The portal prints HINDI OPCHARIK LEKHAN - B in October and ... - HINDI-B in November
        // for the same code. The group used to take the first row's name, so the label was the
        // shortened one.
        fun row(month: String, name: String) = AttendanceRow(
            paperCode = "2322101105",
            paperName = name,
            paperType = "TE",
            month = month,
            held = 10,
            attended = 8,
            finalHeld = 20,
            finalAttended = 16,
            faculty = ""
        )
        val grouped = PortalParser.groupAttendance(
            listOf(
                row("Oct", "HINDI OPCHARIK LEKHAN - B"),
                row("Nov", "HINDI OPCHARIK LEKHAN - HINDI-B")
            )
        )
        assertEquals(1, grouped.size)
        assertEquals("HINDI OPCHARIK LEKHAN - HINDI-B", grouped.single().paperName)
    }

    @Test
    fun aPortalMenuEntryThatAnswers404IsNotOffered() {
        val html = """
            <html><body>
              <a href="Attendance_New.aspx">Attendance</a>
              <a href="Update_Email_Id_Mobile_No.aspx">Update Email Id / Mobile No</a>
              <a href="IA_Details.aspx">Internal Assessment</a>
            </body></html>
        """.trimIndent()
        val links = PortalParser.portalLinks(Jsoup.parse(html, "https://arsdcollege.in/Internet/Student/Home.aspx"))
        assertTrue(links.any { it.path.contains("Attendance_New.aspx") })
        assertTrue(links.none { it.path.contains("Update_Email_Id_Mobile_No.aspx") })
    }

    @Test
    fun theTeacherNamedOnThePapersPageIsKeptEvenWhenTheFacultyPageListsTwo() {
        // Digital Empowerment: the papers page names his teacher with the code ELST, while the
        // faculty page lists the paper twice because it covers two groups. The papers page is his
        // own record, so that name is kept instead of being replaced by an ambiguity note.
        val papers = listOf(
            PaperDetail("6967000027", "DIGITAL EMPOWERMENT", faculty = "MS. SARUCHI TANDON", facultyCode = "ELST")
        )
        val faculty = listOf(
            PaperDetail("6967000027", "DIGITAL EMPOWERMENT", faculty = "Mrs. Anju Rustogi", facultyCode = "ELAR"),
            PaperDetail("6967000027", "DIGITAL EMPOWERMENT", faculty = "Ms. Saruchi Tandon", facultyCode = "ELST")
        )
        val merged = PortalParser.mergePapersAndFaculty(papers, faculty)
        assertEquals(
            setOf("MS. SARUCHI TANDON", "Mrs. Anju Rustogi"),
            merged.single().teachers.map { it.name }.toSet()
        )
        assertTrue(merged.single().faculty.contains("MS. SARUCHI TANDON"))
        assertTrue(merged.single().faculty.contains("Mrs. Anju Rustogi"))
    }

    @Test
    fun twoTeachersWithNothingToTellThemApartAreNamedAsSuch() {
        // Nothing names a teacher on the papers page, and the faculty page lists two codes for the
        // paper, so the app says so rather than choosing one.
        val papers = listOf(PaperDetail("6967000027", "DIGITAL EMPOWERMENT"))
        val faculty = listOf(
            PaperDetail("6967000027", "DIGITAL EMPOWERMENT", faculty = "Mrs. Anju Rustogi", facultyCode = "ELAR"),
            PaperDetail("6967000027", "DIGITAL EMPOWERMENT", faculty = "Ms. Saruchi Tandon", facultyCode = "ELST")
        )
        val merged = PortalParser.mergePapersAndFaculty(papers, faculty)
        assertEquals(
            setOf("Mrs. Anju Rustogi", "Ms. Saruchi Tandon"),
            merged.single().teachers.map { it.name }.toSet()
        )
        assertEquals("Mrs. Anju Rustogi, Ms. Saruchi Tandon", merged.single().faculty)
    }

    @Test
    fun teacherIdentityIsTheCodeNotTheName() {
        // The same teacher is printed with different casings on different pages, and for one
        // teacher the code is his full name.
        val papers = listOf(PaperDetail("2344001101", "PROGRAMMING USING C++"))
        val faculty = listOf(
            PaperDetail("2344001101", "PROGRAMMING USING C++", faculty = "DR. ROUSHAN KUMAR", facultyCode = "Roushan Kumar")
        )
        assertEquals("DR. ROUSHAN KUMAR", PortalParser.mergePapersAndFaculty(papers, faculty).single().faculty)
    }

    @Test
    fun theNoSectionSentinelIsRecognised() {
        assertTrue(PortalParser.isNoSection("NILL"))
        assertTrue(PortalParser.isNoSection("nil"))
        assertTrue(PortalParser.isNoSection("-"))
        assertTrue(PortalParser.isNoSection(""))
        assertTrue(!PortalParser.isNoSection("A"))
    }
    @Test
    fun portalLinksExtractsHomeMenuItemsAndSkipsLoginLogout() {
        val html = """
            <html><body>
              <a href="STD_Basic_Details.aspx">Basic Details</a>
              <a href="Attendance_Report_Monthly.aspx">Monthly Attendance</a>
              <a href="Change_Password.aspx">Change Password</a>
              <a href="Login.aspx">Logout</a>
              <a href="https://example.com/ext.aspx">External</a>
            </body></html>
        """.trimIndent()
        val links = PortalParser.portalLinks(Jsoup.parse(html))
        assertEquals(3, links.size)
        assertEquals("Change_Password.aspx", links[2].path)
    }

    @Test
    fun attendanceSkipsTotalSummaryRowsAndSnapshotRoundTripsExtendedProfile() {
        val html = """
            <html><body>
            <table id="gvshow">
                <tr>
                    <th>Paper Code</th><th>PAPER_NAME</th><th>PAPER_TYPE</th><th>MONTH</th>
                    <th>LECT_HELD</th><th>LECT_ATTD</th>
                </tr>
                <tr><td>2322101101</td><td>Political Theory</td><td>TE</td><td>Oct</td><td>20</td><td>16</td></tr>
                <tr><td></td><td>Grand Total</td><td></td><td></td><td>20</td><td>16</td></tr>
            </table>
            </body></html>
        """.trimIndent()
        val rows = PortalParser.attendance(Jsoup.parse(html))
        assertEquals(1, rows.size)
        assertEquals("Political Theory", rows.single().paperName)

        val original = Snapshot(
            profile = Profile(
                collegeRoll = "24/10001",
                name = "AARAV SHARMA",
                dateOfBirth = "15-08-2005",
                collegeEmail = "24.10001@arsd.du.ac.in"
            ),
            fetchedAt = 1_700_000_000_000L
        )
        val restored = SnapshotJson.decode(SnapshotJson.encode(original))
        assertEquals("15-08-2005", restored.profile.dateOfBirth)
        assertEquals("24.10001@arsd.du.ac.in", restored.profile.collegeEmail)
    }

    @Test
    fun codedAndUncodedFacultyRowsForSameTeacherDoNotReportTwoTeachers() {
        val papers = listOf(PaperDetail("2322101101", "Political Theory"))
        val faculty = listOf(
            PaperDetail("2322101101", "Political Theory", faculty = "DR. SHARMA", facultyCode = "plsp", section = "A"),
            PaperDetail("2322101101", "Political Theory", faculty = "Dr. Sharma", facultyCode = "", section = "A")
        )
        val merged = PortalParser.mergePapersAndFaculty(papers, faculty)
        assertEquals(1, merged.size)
        assertEquals("DR. SHARMA", merged.single().faculty)
        assertEquals("plsp", merged.single().facultyCode)
    }

    @Test
    fun distinctFacultyCodesCaseInsensitivelyReportTwoTeachersListed() {
        val papers = listOf(PaperDetail("2322101101", "Political Theory"))
        val sameCodeDifferentCase = listOf(
            PaperDetail("2322101101", "Political Theory", faculty = "DR. SHARMA", facultyCode = "plsp"),
            PaperDetail("2322101101", "Political Theory", faculty = "Dr. Sharma", facultyCode = "PLSP")
        )
        assertEquals("DR. SHARMA", PortalParser.mergePapersAndFaculty(papers, sameCodeDifferentCase).single().faculty)

        val twoTeachers = listOf(
            PaperDetail("2322101101", "Political Theory", faculty = "Dr. Sharma", facultyCode = "PLSP"),
            PaperDetail("2322101101", "Political Theory", faculty = "Dr. Verma", facultyCode = "PLSV")
        )
        assertEquals("Dr. Sharma, Dr. Verma", PortalParser.mergePapersAndFaculty(papers, twoTeachers).single().faculty)
    }

    @Test
    fun strictDecimalPreservesFractionalIaMarksAndFormatsCleanly() {
        assertEquals(12.5, PortalParser.strictDecimal("12.5")!!, 0.001)
        assertEquals(24.75, PortalParser.strictDecimal("24.75")!!, 0.001)
        assertNull(PortalParser.strictDecimal("-"))
        assertNull(PortalParser.strictDecimal("N/A"))
        assertEquals("12.5", PortalParser.formatMark(12.5))
        assertEquals("25", PortalParser.formatMark(25.0))
        assertEquals("24.5", PortalParser.formatMark(12.5 + 12.0))
    }

    @Test
    fun cleanPaperCodeExcludesFragmentCodes() {
        assertEquals("", PortalParser.cleanPaperCode("#12345678"))
        assertEquals("", PortalParser.cleanPaperCode("#FRAG01"))
        assertEquals("2322101101", PortalParser.cleanPaperCode("2322101101#section"))
    }

    @Test
    fun aSavedProfileFromAnOlderBuildLosesItsPlaceholders() {
        val saved = Profile(
            name = "Aarav Mehta",
            fathersName = "NILL",
            dateOfBirth = "DD/MM/YYYY",
            category = "DD",
            semester = "I",
            homeState = "Delhi"
        )
        val clean = PortalParser.sanitizeProfile(saved)
        assertEquals("Aarav Mehta", clean.name)
        assertEquals("", clean.fathersName)
        assertEquals("", clean.dateOfBirth)
        assertEquals("", clean.category)
        assertEquals("I", clean.semester)
        assertEquals("Delhi", clean.homeState)
    }

    @Test
    fun classTestColumnMatchingDoesNotConfuseSubjectOrMaxCtColumns() {
        val html = """
            <html><body><table>
              <tr>
                <th>Paper Code</th>
                <th>PAPER_NAME</th>
                <th>Subject</th>
                <th>Section</th>
                <th>Max CT</th>
                <th>CT</th>
                <th>Max Assignment</th>
                <th>Assignment</th>
              </tr>
              <tr>
                <td>2342011101</td>
                <td>Data Structures</td>
                <td>CS</td>
                <td>A</td>
                <td>10</td>
                <td>9</td>
                <td>15</td>
                <td>14</td>
              </tr>
            </table></body></html>
        """.trimIndent()
        val parsed = PortalParser.classTest(Jsoup.parse(html))
        assertEquals(1, parsed.size)
        val row = parsed.single()
        assertEquals("10", row.maxClassTest)
        assertEquals("9", row.classTest)
        assertEquals("15", row.maxAssignment)
        assertEquals("14", row.assignment)
    }
}
