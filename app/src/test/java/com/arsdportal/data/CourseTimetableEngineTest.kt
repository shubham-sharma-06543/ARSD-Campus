package com.arsdportal.data

import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class CourseTimetableEngineTest {

    @Test
    fun `currentAcademicSession switches odd and even semesters every July and Jan`() {
        val ist = ZoneId.of("Asia/Kolkata")
        val dec2026 = ZonedDateTime.of(2026, 12, 13, 12, 0, 0, 0, ist).toInstant().toEpochMilli()
        val feb2027 = ZonedDateTime.of(2027, 2, 10, 12, 0, 0, 0, ist).toInstant().toEpochMilli()
        val jul2027 = ZonedDateTime.of(2027, 7, 20, 12, 0, 0, 0, ist).toInstant().toEpochMilli()

        val s1 = CourseTimetableEngine.currentAcademicSession(dec2026)
        assertEquals("2026-27", s1.academicYear)
        assertTrue(s1.isOddTerm)

        val s2 = CourseTimetableEngine.currentAcademicSession(feb2027)
        assertEquals("2026-27", s2.academicYear)
        assertFalse(s2.isOddTerm)

        val s3 = CourseTimetableEngine.currentAcademicSession(jul2027)
        assertEquals("2027-28", s3.academicYear)
        assertTrue(s3.isOddTerm)
    }

    @Test
    fun `parseDepartmentTimetables extracts course name instead of VIEW anchor text`() {
        val html = """
            <html><body><table>
              <tr><td>1</td><td>POLITICAL SCIENCE (HONS.) 2026-27</td><td><a href="time-table/Pol%20Sc%20(H)%202026-27.xlsx">VIEW</a></td></tr>
              <tr><td>2</td><td>GE III &amp; V SEMESTER 2026-27</td><td><a href="time-table/GE%20III%20%26%20V%20SEM%202026-27.xlsx">VIEW</a></td></tr>
            </table></body></html>
        """.trimIndent()
        val links = CollegeWebsiteClient.parseDepartmentTimetables(
            Jsoup.parse(html, "https://arsdcollege.ac.in/time_table_academics.aspx")
        )
        assertEquals(2, links.size)
        assertTrue(links.any { it.title == "POLITICAL SCIENCE (HONS.) 2026-27" })
        assertTrue(links.none { it.title == "VIEW" })
    }

    @Test
    fun `picks matching workbook and handles year vs semester and section sheets`() {
        val session = CourseTimetableEngine.AcademicSessionInfo("2026-27", isOddTerm = true, "Odd Sem")
        val links = listOf(
            DepartmentTimetableLink("POLITICAL SCIENCE (HONS.) 2026-27", "https://arsdcollege.ac.in/time-table/Pol.xlsx"),
            DepartmentTimetableLink("B.COM. (HONS.) 2026-27", "https://arsdcollege.ac.in/time-table/BComH.xlsx"),
            DepartmentTimetableLink("B.COM. (PROGRAMME) 2026-27", "https://arsdcollege.ac.in/time-table/BComP.xlsx"),
            DepartmentTimetableLink("GE III & V SEMESTER 2026-27", "https://arsdcollege.ac.in/time-table/GE.xlsx")
        )
        assertEquals(
            "POLITICAL SCIENCE (HONS.) 2026-27",
            CourseTimetableEngine.pickCourseWorkbook(links, "B.A. (Hons.) Political Science", session)?.title
        )
        assertEquals(
            "B.COM. (HONS.) 2026-27",
            CourseTimetableEngine.pickCourseWorkbook(links, "B.Com (H)", session)?.title
        )
        val linksWithBaProg = links + DepartmentTimetableLink("B.A. (PROGRAMME) 2026-27", "https://arsdcollege.ac.in/time-table/BAProg.xlsx")
        assertEquals(
            "B.A. (PROGRAMME) 2026-27",
            CourseTimetableEngine.pickCourseWorkbook(linksWithBaProg, "B.A. (Programme)", session)?.title
        )

        val polSheets = listOf("I-A", "I -B", "III- A", "III-B", "V-A").map {
            XlsxSheetContent(it, "", emptyList(), emptyList())
        }
        assertEquals("III- A", CourseTimetableEngine.pickBestSheet(polSheets, 3, "A")?.name)
        assertEquals("I -B", CourseTimetableEngine.pickBestSheet(polSheets, 1, "B")?.name)
        assertEquals(listOf("A", "B"), CourseTimetableEngine.extractAvailableSections(polSheets, 3))

        // Maths (H) uses Part/Year Roman tabs: I(H)A, II(H)A, III(H)A, IV(H)
        val mathsSheets = listOf("I(H)A", "I(A)B", "II(H)A", "II(H)B", "III(H)A", "IV(H)").map {
            XlsxSheetContent(it, "", emptyList(), emptyList())
        }
        assertEquals("II(H)B", CourseTimetableEngine.pickBestSheet(mathsSheets, 3, "B")?.name)
    }

    @Test
    fun `parses period times, room, faculty, short-code expansion, and UPC scientific notation`() {
        assertEquals("08:30" to "09:30", CourseTimetableEngine.parseTimeRange("I / 8:30-9:30"))
        assertEquals("13:30" to "14:30", CourseTimetableEngine.parseTimeRange("VI / 1.30-2.30"))
        assertEquals("09:30" to "10:30", CourseTimetableEngine.parseTimeRange("9.30 am"))
        assertEquals("10:30" to "12:30", CourseTimetableEngine.parseTimeRange("III / 10:30-11:30", "Lab [until 12:30]"))

        val facLookup = mapOf(
            "Dr. Sumit Prasar" to listOf("Understanding Political Theory")
        )
        val parsed = CourseTimetableEngine.parseCellDetails(
            "UPT / I-A / Tutorial / R-T-10 / DR. SUMIT PRASAR",
            facLookup,
            listOf("Understanding Political Theory")
        )
        assertEquals("Tutorial", parsed.type)
        assertEquals("R-T-10", parsed.room)
        assertTrue(parsed.teacher.contains("Sumit Prasar", ignoreCase = true))
        assertTrue(parsed.subject.contains("Understanding Political Theory"))

        val ge = CourseTimetableEngine.parseCellDetails("GE", emptyMap(), emptyList())
        assertTrue(ge.isElectivePlaceholder)

        val csParsed = CourseTimetableEngine.parseCellDetails(
            "B.Sc. (H) CS 3rd Sem / Data Mining / (SA), (R-2)",
            emptyMap(),
            emptyList(),
            abbrLegend = mapOf("SA" to "Dr. S. Arora")
        )
        assertEquals("Data Mining", csParsed.subject)
        assertEquals("R-2", csParsed.room)
        assertEquals("Dr. S. Arora", csParsed.teacher)

        assertEquals("2344000005", CourseTimetableEngine.normalizePaperCode("2.344000005E9"))
    }
}
