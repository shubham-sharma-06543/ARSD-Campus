package com.arsdportal.data

import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class CollegeWebsiteAndExamsTest {

    @Test
    fun parsesOfficialAnnouncementsAndDeduplicates() {
        val html = """
            <html><body>
              <div class="announcement-item-card">
                <div class="announcement-left">
                  <div class="date-box-maroon"><span class="day-text">11</span><span class="month-year-text">DEC 26</span></div>
                  <a href="/Uploads/Announcements/admit card.pdf" class="announcement-main-title">Notice regarding Examination Admit card</a>
                </div>
              </div>
              <div class="announcement-item-card">
                <div class="announcement-left">
                  <div class="date-box-maroon"><span class="day-text">11</span><span class="month-year-text">DEC 26</span></div>
                  <a href="/Uploads/Announcements/admit card.pdf" class="announcement-main-title">Notice regarding Examination Admit card</a>
                </div>
              </div>
              <div class="announcement-item-card">
                <div class="announcement-left">
                  <div class="date-box-maroon"><span class="day-text">01</span><span class="month-year-text">DEC 26</span></div>
                  <a href="/Uploads/Announcements/scholarship.jpeg" class="announcement-main-title">Extension of e-district scholarship portal</a>
                </div>
              </div>
            </body></html>
        """.trimIndent()
        val notices = CollegeWebsiteClient.parseNotices(Jsoup.parse(html))
        assertEquals(2, notices.size)
        assertEquals("11 DEC 26", notices[0].dateText)
        assertEquals(NoticeCategory.EXAMS, notices[0].category)
        assertEquals("PDF", notices[0].attachmentType)
        assertTrue(notices[0].url.startsWith("https://arsdcollege.ac.in/"))
        assertEquals(NoticeCategory.SCHOLARSHIPS, notices[1].category)
        assertEquals("Image", notices[1].attachmentType)
    }

    @Test
    fun parsesOfficialDepartmentTimetableLinks() {
        val html = """
            <html><body>
              <a href="time-table/BCOM HONS 2026-27.xlsx">B.Com (Hons) 2026-27</a>
              <a href="time-table/COMPUTER SC (H) 2026-27.xlsx">Computer Sc (H) 2026-27</a>
            </body></html>
        """.trimIndent()
        val links = CollegeWebsiteClient.parseDepartmentTimetables(Jsoup.parse(html))
        assertEquals(2, links.size)
        assertTrue(links[0].url.startsWith("https://arsdcollege.ac.in/time-table/"))
    }

    @Test
    fun examScoringPrioritizesRevisedAndCourseSheets() {
        val revised = ExamsRepository.scoreSheet("Revised B.A. (Hons) · December 2026.pdf", "B.A. (Hons) Political Science")
        val normal = ExamsRepository.scoreSheet("B.A. (Hons) · December 2026.pdf", "B.A. (Hons) Political Science")
        val sol = ExamsRepository.scoreSheet("B.A. (Prog)-SOL · December 2026.pdf", "B.A. (Hons) Political Science")
        assertTrue(revised > normal)
        assertEquals(0, sol)
    }

    @Test
    fun examPdfTextParserExtractsUpcomingOnly() {
        val sampleText = """
            TIME OF COMMENCEMENT: 09:30 AM
            DATE OF EXAM: 20TH DECEMBER, 2026 09:30 AM
            1          2322101101 Understanding Political Theory
            DATE OF EXAM: 05TH DECEMBER, 2025 09:30 AM
            1          2322101102 Constitutional Government
        """.trimIndent()
        val parsed = ExamsRepository.parsePdfText(
            sampleText,
            "B.A. (Hons)",
            "https://misc.exam.du.ac.in/datesheetnd26/assets/NEP/ba.pdf",
            listOf("2322101101", "2322101102"),
            hisSemester = "1",
            expectedNames = mapOf(
                "2322101101" to "Understanding Political Theory",
                "2322101102" to "Constitutional Government"
            )
        )
        assertEquals(2, parsed.size)
        val nowDec2026 = ExamsRepository.millisOf("13-12-2026", "09:30 AM")
        val upcoming = ExamsRepository.upcomingExams(parsed, nowMillis = nowDec2026)
        assertEquals(1, upcoming.size)
        assertEquals("2322101101", upcoming[0].code)
    }

    @Test
    fun snapshotJsonRoundTripPreservesCourseNameAndWarnings() {
        val snap = Snapshot(
            profile = Profile(collegeRoll = "24/10001", name = "Aarav", courseCode = "527", courseName = "B.A. (Hons) Political Science"),
            attendance = listOf(
                PaperAttendance("2322101101", "Political Theory", "Theory", 20, 16, 20, 18, "Dr. Rao", emptyList())
            ),
            marks = listOf(MarksRow("2322101101", "Political Theory", "30", "25", "10", "9")),
            papers = listOf(PaperDetail("2322101101", "Political Theory", faculty = "Dr. Rao", section = "A")),
            fetchedAt = 1700000000000L,
            partialWarnings = listOf("Mentor page unavailable")
        )
        val decoded = SnapshotJson.decode(SnapshotJson.encode(snap))
        assertEquals("B.A. (Hons) Political Science", decoded.profile.courseName)
        assertEquals(18, decoded.attendance[0].effectiveAttended)
        assertEquals(listOf("Mentor page unavailable"), decoded.partialWarnings)
    }

    @Test
    fun parsesScholarshipsTableFromCollegeWebsite() {
        val html = """
            <html><body><table>
              <tr><td>Scholarship Name</td><td>Criteria</td><td>Course</td></tr>
              <tr><td>Taneja Foundation Scholarship</td><td>10 Students</td><td>All</td></tr>
              <tr><td>Principal C.L Suri Memorial Prize</td><td>Best Student</td><td>B.A. (Hons.) Political Science</td></tr>
            </table></body></html>
        """.trimIndent()
        val list = CollegeWebsiteClient.parseScholarships(Jsoup.parse(html))
        assertEquals(2, list.size)
        assertEquals("Taneja Foundation Scholarship", list[0].name)
        assertEquals("B.A. (Hons.) Political Science", list[1].course)
    }

    @Test
    fun parsesAcademicCalendarAndHelpDeskTables() {
        val calHtml = """
            <html><body><table>
              <tr><td>1</td><td>Calendar of Events (2026-27)</td><td><a href="uploads/Calendar of Events.pdf">View</a></td></tr>
              <tr><td>2</td><td>Revised Calendar 2022-23</td><td><a href="uploads/old.pdf">View</a></td></tr>
            </table></body></html>
        """.trimIndent()
        val cal = CollegeWebsiteClient.parseCalendar(Jsoup.parse(calHtml))
        assertEquals(2, cal.size)
        assertTrue(cal[0].isCurrent)
        assertTrue(!cal[1].isCurrent)

        val hdHtml = """
            <html><body><table>
              <tr><td>Name</td><td>Stream</td><td>Contact Information</td></tr>
              <tr><td>Ms. Sample Officer</td><td>Overall &amp; Arts</td><td>0000000001 sample.officer@example.com</td></tr>
            </table></body></html>
        """.trimIndent()
        val contacts = CollegeWebsiteClient.parseHelpDesk(Jsoup.parse(hdHtml))
        assertEquals(1, contacts.size)
        assertEquals("0000000001", contacts[0].phone)
        assertEquals("sample.officer@example.com", contacts[0].email)
    }

    @Test
    fun parsesXlsxWorkbookWithMergedDaySchedule() {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry("xl/workbook.xml"))
            zos.write(
                """<workbook><sheets><sheet name="Sem A" r:id="rId1"/></sheets></workbook>"""
                    .toByteArray(Charsets.UTF_8)
            )
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("xl/_rels/workbook.xml.rels"))
            zos.write(
                """<Relationships><Relationship Id="rId1" Target="worksheets/sheet1.xml"/></Relationships>"""
                    .toByteArray(Charsets.UTF_8)
            )
            zos.closeEntry()

            val strings = listOf(
                "TIME ->",
                "9.30-10.30",
                "MONDAY",
                "Financial Accounting, Kalyani, T-12"
            )
            zos.putNextEntry(ZipEntry("xl/sharedStrings.xml"))
            zos.write(
                ("<sst>" + strings.joinToString("") { "<si><t>$it</t></si>" } + "</sst>")
                    .toByteArray(Charsets.UTF_8)
            )
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
            zos.write(
                """
                <worksheet>
                  <sheetData>
                    <row r="6"><c r="A6" t="s"><v>0</v></c><c r="B6" t="s"><v>1</v></c></row>
                    <row r="7"><c r="B7" t="s"><v>3</v></c></row>
                    <row r="8"><c r="A8" t="s"><v>2</v></c></row>
                  </sheetData>
                  <mergeCells><mergeCell ref="B7:B9"/></mergeCells>
                </worksheet>
                """.trimIndent().toByteArray(Charsets.UTF_8)
            )
            zos.closeEntry()
        }

        val workbook = XlsxWorkbookParser.parse(baos.toByteArray())
        assertEquals(1, workbook.sheets.size)
        assertEquals("Sem A", workbook.sheets[0].name)
        assertEquals(1, workbook.sheets[0].daySchedules.size)
        assertEquals("Monday", workbook.sheets[0].daySchedules[0].dayName)
        assertEquals("9.30-10.30", workbook.sheets[0].daySchedules[0].entries[0].timeLabel)
        assertTrue(workbook.sheets[0].daySchedules[0].entries[0].details.contains("Financial Accounting"))
    }

    @Test
    fun aWorkbookThatDeclaresADoctypeIsRefusedRatherThanParsed() {
        // The four setFeature calls in the parser are each allowed to fail without a word, so the
        // file is refused before an XML parser sees it instead of trusting them. A real college
        // sheet has no document type declaration, so nothing legitimate is lost.
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry("xl/workbook.xml"))
            zos.write(
                """<!DOCTYPE workbook [<!ENTITY xxe SYSTEM "file:///etc/passwd">]>""" +
                    """<workbook><sheets><sheet name="Sem A" r:id="rId1"/></sheets></workbook>"""
                        .toByteArray(Charsets.UTF_8)
            )
            zos.closeEntry()
        }
        assertTrue(XlsxWorkbookParser.parse(baos.toByteArray()).sheets.isEmpty())
    }

    @Test
    fun extractsDuDatesheetFilenameWhenAnchorTextIsGenericAndMatchesAbbreviatedCourse() {
        val label = ExamsRepository.extractSheetLabel(
            "View datesheet ↗",
            "assets/NEP/B.Com (Hons) · December 2026.pdf"
        )
        assertEquals("B.Com (Hons) · December 2026", label)

        val abbreviatedScore = ExamsRepository.scoreSheet(
            "B.A. (Hons) · December 2026",
            "B.A.(H) Pol Science"
        )
        assertTrue(abbreviatedScore > 0)

        val doc = Jsoup.parse(
            """
            <html><body>
              <a href="assets\NEP\B.A. (Hons) · December 2026.pdf">View datesheet ↗</a>
              <a href="assets\NEP\SOL · B.Com · December 2026.pdf">View datesheet ↗</a>
            </body></html>
            """.trimIndent(),
            "https://misc.exam.du.ac.in/datesheetnd26/"
        )
        val candidates = ExamsRepository.rankCandidates(
            doc,
            "https://misc.exam.du.ac.in/datesheetnd26/",
            "B.A.(H) Political Science"
        )
        assertEquals(1, candidates.size)
        assertEquals("B.A. (Hons) · December 2026", candidates[0].label)
        assertTrue(candidates[0].url.startsWith("https://misc.exam.du.ac.in/datesheetnd26/assets/NEP/"))

        val all = ExamsRepository.discoverAllSheets(doc, "https://misc.exam.du.ac.in/datesheetnd26/")
        assertEquals(1, all.size)

        assertTrue(ExamsRepository.isPostgraduateCourse("M.A. Hindi"))
        assertTrue(!ExamsRepository.isPostgraduateCourse("B.A.(H) Political Science"))
    }

    @Test
    fun parsesDuExamNoticesSyllabiAndSocieties() {
        val duHtml = """
            <html><body>
              <div class="list-group">
                <a class="list-group-item" href="/uploads/du_nd26.pdf">
                  <h6>Datesheet for Semester I/III/V Examinations</h6>
                  <small class="text-muted">12 Dec 2026</small>
                  <small class="badge">New</small>
                </a>
              </div>
            </body></html>
        """.trimIndent()
        val duNotices = CollegeWebsiteClient.parseDuExamNotices(
            Jsoup.parse(duHtml, "https://exam.du.ac.in/exam/notifications"),
            NoticeCategory.DU_EXAMS
        )
        assertEquals(1, duNotices.size)
        assertEquals(NoticeCategory.DU_EXAMS, duNotices[0].category)
        assertEquals("exam.du.ac.in", duNotices[0].source)
        assertEquals("PDF", duNotices[0].attachmentType)

        val syllabusHtml = """
            <html><body>
              <div class="course-item">
                <h3>B.A. (Hons.) Political Science</h3>
                <span class="department-tag">Political Science</span>
                <div class="links-grid">
                  <a class="syllabus-btn" href="pdf/UNDERGRADUATE/pol/SEM%201.pdf">SEM 1</a>
                  <a class="syllabus-btn" href="pdf/UNDERGRADUATE/pol/SEM%203.pdf">SEM 3</a>
                </div>
              </div>
            </body></html>
        """.trimIndent()
        val syllabi = CollegeWebsiteClient.parseSyllabi(
            Jsoup.parse(syllabusHtml, "https://arsdcollege.ac.in/under_graduate_courses.aspx"),
            "https://arsdcollege.ac.in/under_graduate_courses.aspx"
        )
        assertEquals(2, syllabi.size)
        assertEquals("B.A. (Hons.) Political Science", syllabi[0].course)
        assertEquals("SEM 1", syllabi[0].semester)

        val socHtml = """
            <html><body>
              <div class="society-card" data-category="Cultural" data-name="Rangayan">
                <span class="society-name">Rangayan</span>
                <a href="rangayan.aspx">Explore</a>
              </div>
            </body></html>
        """.trimIndent()
        val societies = CollegeWebsiteClient.parseSocieties(
            Jsoup.parse(socHtml, "https://arsdcollege.ac.in/student_societies.aspx")
        )
        assertEquals(1, societies.size)
        assertEquals("Rangayan", societies[0].name)
        assertEquals("Cultural", societies[0].category)
    }

    @Test
    fun preservesQueryStringsStripsSidebarAndParsesDepartments() {
        val resolvedEvent = CollegeWebsiteClient.resolveSafeHttps(
            "https://arsdcollege.ac.in/",
            "upcoming_event_details.aspx?id=24"
        )
        assertEquals("https://arsdcollege.ac.in/upcoming_event_details.aspx?id=24", resolvedEvent)

        val resolvedPdf = CollegeWebsiteClient.resolveSafeHttps(
            "https://arsdcollege.ac.in/",
            "pdf/Sem 1 Notes.pdf?v=2"
        )
        assertEquals("https://arsdcollege.ac.in/pdf/Sem%201%20Notes.pdf?v=2", resolvedPdf)

        val pageHtml = """
            <html><body>
              <form>
                <div class="sidebar-widget">
                  <ul class="sidebar-menu"><li><a href="fee.aspx">Sidebar noise item longer than 20 chars</a></li></ul>
                </div>
                <div class="content-section">
                  <h1 class="main-heading">Department of Political Science</h1>
                  <p>Welcome to the Department of Political Science at ARSD College.</p>
                </div>
              </form>
            </body></html>
        """.trimIndent()
        val detail = CollegeWebsiteClient.parseArticleDetail(
            Jsoup.parse(pageHtml, "https://arsdcollege.ac.in/political_science.aspx"),
            "https://arsdcollege.ac.in/political_science.aspx"
        )
        assertEquals("Department of Political Science", detail.title)
        assertTrue(detail.paragraphs.any { it.contains("Department of Political Science at ARSD College") })
        assertTrue(detail.paragraphs.none { it.contains("Sidebar noise") })

        val deptHtml = """
            <html><body>
              <div class="dept-grid">
                <a href="computer_science.aspx" class="dept-card"><h3>Computer Science</h3></a>
                <a href="political_science.aspx" class="dept-card"><h3>Political Science</h3></a>
              </div>
            </body></html>
        """.trimIndent()
        val depts = CollegeWebsiteClient.parseDepartments(
            Jsoup.parse(deptHtml, "https://arsdcollege.ac.in/department.aspx")
        )
        assertEquals(2, depts.size)
        assertEquals("Computer Science", depts[0].name)
        assertEquals("https://arsdcollege.ac.in/computer_science.aspx", depts[0].url)

        // The live page as it actually is: no CSS classes, each department a link wrapping a
        // heading, sitting below a nav menu of plain links that must not be read as departments.
        val liveHtml = """
            <html><body>
              <nav><ul>
                <li><a href="under_graduate_courses.aspx">Under-Graduate Courses</a></li>
                <li><a href="department.aspx">Departments</a></li>
                <li><a href="academic_calendar.aspx">Academic Calender</a></li>
              </ul></nav>
              <h1>Departments</h1>
              <a href="hindi.aspx"><h3> Hindi</h3></a>
              <a href="Sanskrit.aspx"><h3>Sanskrit</h3></a>
              <a href="library.aspx"><h3>Library</h3></a>
              <a href="mailto:principal@example.com">principal@example.com</a>
            </body></html>
        """.trimIndent()
        val live = CollegeWebsiteClient.parseDepartments(
            Jsoup.parse(liveHtml, "https://arsdcollege.ac.in/department.aspx")
        )
        assertEquals(3, live.size)
        assertEquals(listOf("Hindi", "Library", "Sanskrit"), live.map { it.name })
        assertEquals("https://arsdcollege.ac.in/Sanskrit.aspx", live.first { it.name == "Sanskrit" }.url)
        assertTrue(live.none { it.url.contains("department.aspx") })
        assertTrue(live.none { it.url.contains("academic_calendar") })
    }

    @Test
    fun prioritizesNep2022SheetsParsesSlashDatesExtractsCatalogAndEventImages() {
        val nepScore = ExamsRepository.scoreSheet(
            label = "B.A. (Hons) · December 2026",
            course = "B.A.(H) Political Science",
            path = "assets/NEP/B.A. (Hons) · December 2026.pdf",
            preferCbcs = false
        )
        val cbcsScore = ExamsRepository.scoreSheet(
            label = "BA(H) 25-SEM.I,III,V",
            course = "B.A.(H) Political Science",
            path = "assets/CBCS PDF SIG/BA(H) 25-SEM.I,III,V.pdf",
            preferCbcs = false
        )
        assertTrue(nepScore > cbcsScore)

        val pdfText = """
            TIME OF COMMENCEMENT: 9:30 AM TO 12:30 PM
            15/12/2026 09:30 AM
            1          232-210-1101 Ideas and Institutions in Indian Political Thought
            18.12.2026
            1          2181002001 Environmental Science Theory into Practice I 02:30 PM
        """.trimIndent()
        val matched = ExamsRepository.parsePdfText(
            pdfText,
            "B.A. (Hons) · December 2026",
            "https://misc.exam.du.ac.in/datesheetnd26/assets/NEP/ba.pdf",
            listOf("2322101101", "2181002001"),
            hisSemester = "1",
            expectedNames = mapOf(
                "2322101101" to "Ideas and Institutions in Indian Political Thought",
                "2181002001" to "Environmental Science Theory into Practice I"
            )
        )
        assertEquals(2, matched.size)
        assertEquals("15-12-2026", matched[0].dateText)
        // The time printed on the row's own date line is that paper's time.
        assertEquals("09:30 AM", matched[0].timeText)
        assertEquals("18-12-2026", matched[1].dateText)
        assertEquals("02:30 PM", matched[1].timeText)

        val catalog = ExamsRepository.extractCatalogEntries(
            pdfText,
            "B.A. (Hons) · December 2026",
            "https://misc.exam.du.ac.in/datesheetnd26/assets/NEP/ba.pdf"
        )
        assertEquals(2, catalog.size)
        assertTrue(catalog[0].paperName.contains("Indian Political Thought"))

        val roundTrip = ExamsRepository.decode(
            ExamsRepository.encode(ExamResult(entries = matched, catalog = catalog))
        )!!
        assertEquals(2, roundTrip.catalog.size)

        val eventHtml = """
            <html><body>
              <div class="event-card">
                <div class="event-image-container">
                  <img src="uploads/banners/event1.jpeg" class="event-banner-img" />
                </div>
                <h3 class="event-title">AKSA Diwali Mela</h3>
                <a href="upcoming_event_details.aspx?id=15">Read More ...</a>
              </div>
            </body></html>
        """.trimIndent()
        val events = CollegeWebsiteClient.parseEvents(Jsoup.parse(eventHtml, "https://arsdcollege.ac.in/"))
        assertEquals(1, events.size)
        assertEquals("https://arsdcollege.ac.in/uploads/banners/event1.jpeg", events[0].bannerUrl)

        val articleHtml = """
            <html><body>
              <form>
                <div class="event-detail-wrapper">
                  <img class="event-top-banner" src="uploads/banners/event1.jpeg" />
                  <img src="storage/images/naac-a-plus.png" />
                  <img src="uploads/banners/gallery1.jpeg" />
                  <h2 class="event-detail-title">AKSA Diwali Mela</h2>
                  <p>Annual cultural and skill fair organised by ARSD College students.</p>
                </div>
              </form>
            </body></html>
        """.trimIndent()
        val article = CollegeWebsiteClient.parseArticleDetail(
            Jsoup.parse(articleHtml, "https://arsdcollege.ac.in/upcoming_event_details.aspx?id=15"),
            "https://arsdcollege.ac.in/upcoming_event_details.aspx?id=15"
        )
        assertEquals("AKSA Diwali Mela", article.title)
        assertEquals(2, article.imageUrls.size)
        assertTrue(article.imageUrls.none { it.contains("naac-a-plus") })
    }

    @Test
    fun parsesStudyNotesAndDuQBankPdfs() {
        val egHtml = """
            <html><body>
              <div class="panel-info">
                <table class="table">
                  <tr><th>Issue Date</th><th>Title</th></tr>
                  <tr><td>2022</td><td><a href="/handle/123456789/89375">Unit-1 Genesis of Modern Indian Political Thought</a></td></tr>
                </table>
              </div>
            </body></html>
        """.trimIndent()
        val notes = CollegeWebsiteClient.parseStudyNotes(Jsoup.parse(egHtml, "https://egyankosh.ac.in/"))
        assertEquals(1, notes.size)
        assertEquals("https://egyankosh.ac.in/handle/123456789/89375", notes[0].detailUrl)

        val leafHtml = """
            <html><body><a href="/bitstream/123456789/89375/1/Unit-1.pdf">View/Open</a></body></html>
        """.trimIndent()
        assertEquals(
            "https://egyankosh.ac.in/bitstream/123456789/89375/1/Unit-1.pdf",
            CollegeWebsiteClient.parseStudyNotePdf(Jsoup.parse(leafHtml, "https://egyankosh.ac.in/"))
        )

        val qbHtml = """
            <html><body>
              <a href="https://misc.exam.du.ac.in/qbank/web-page-details/6ae976d9b5011">S.No : 3 - UPC :: 2322202401 - SET-1</a>
            </body></html>
        """.trimIndent()
        val qbList = CollegeWebsiteClient.parseDuQBankList(Jsoup.parse(qbHtml, "https://misc.exam.du.ac.in/qbank/"))
        assertEquals(1, qbList.size)
        assertEquals("2322202401", qbList[0].upc)

        val qbDetail = """
            <html><body><embed src="https://misc.exam.du.ac.in/qbank/uploads/questions/1793685209.pdf" /></body></html>
        """.trimIndent()
        assertEquals(
            "https://misc.exam.du.ac.in/qbank/uploads/questions/1793685209.pdf",
            CollegeWebsiteClient.parseDuQBankPdf(Jsoup.parse(qbDetail, "https://misc.exam.du.ac.in/qbank/"))
        )
    }

    @Test
    fun `istDaysUntil uses IST calendar days even when exam is under 24h away`() {
        val ist = java.time.ZoneId.of("Asia/Kolkata")
        val nowMillis = java.time.ZonedDateTime.of(2026, 12, 13, 23, 0, 0, 0, ist).toInstant().toEpochMilli()
        val sameDayMillis = java.time.ZonedDateTime.of(2026, 12, 13, 23, 45, 0, 0, ist).toInstant().toEpochMilli()
        val tomorrowMorningMillis = java.time.ZonedDateTime.of(2026, 12, 14, 9, 30, 0, 0, ist).toInstant().toEpochMilli()
        val twoDaysLaterMillis = java.time.ZonedDateTime.of(2026, 12, 15, 9, 30, 0, 0, ist).toInstant().toEpochMilli()

        assertEquals(0, ExamsRepository.istDaysUntil(sameDayMillis, nowMillis))
        assertEquals(1, ExamsRepository.istDaysUntil(tomorrowMorningMillis, nowMillis))
        assertEquals(2, ExamsRepository.istDaysUntil(twoDaysLaterMillis, nowMillis))
    }

    @Test
    fun `parsesUgcfTableSkippingSerialAndMatchesStudentCourseAndNews`() {
        val ugcfHtml = """
            <html><body>
              <table>
                <tr><td>6</td><td>Syllabus of Mathematics</td><td><a href="uploads/Mathematics-1st-Sem-Syllabus-NEP-2022.pdf">Click here</a></td></tr>
                <tr><td>7</td><td><a href="pdf/Student Handbook 2024-25.pdf">Handbook</a></td></tr>
              </table>
            </body></html>
        """.trimIndent()
        val ugcf = CollegeWebsiteClient.parseSyllabi(
            Jsoup.parse(ugcfHtml, "https://arsdcollege.ac.in/UGCF-2022.aspx"),
            "https://arsdcollege.ac.in/UGCF-2022.aspx",
            "UGCF 2022 Syllabus"
        )
        assertEquals(1, ugcf.size)
        assertEquals("Syllabus of Mathematics", ugcf[0].course)
        assertEquals("NEP UGCF 2022", ugcf[0].semester)

        val newsHtml = """
            <html><body>
              <div class="news-card">
                <img class="news-img" src="Uploads/News/award.jpeg" />
                <h3 class="news-title">ARSD Faculty Wins National Award</h3>
                <a href="NewsDetails.aspx?id=24">Read More ...</a>
              </div>
            </body></html>
        """.trimIndent()
        val events = CollegeWebsiteClient.parseEvents(Jsoup.parse(newsHtml, "https://arsdcollege.ac.in/"))
        assertEquals(1, events.size)
        assertEquals("ARSD Faculty Wins National Award", events[0].title)
        assertEquals("https://arsdcollege.ac.in/Uploads/News/award.jpeg", events[0].bannerUrl)

        val polSem3 = SyllabusItem(
            course = "B.A. (Hons.) Pol. Sc.",
            department = "Department of Political Science",
            semester = "SEM 3",
            title = "B.A. (Hons.) Pol. Sc. — SEM 3",
            url = "https://arsdcollege.ac.in/pdf/pol3.pdf"
        )
        val match = CollegeWebsiteClient.matchSyllabusItem(
            item = polSem3,
            studentCourse = "B.A. (Hons.) Political Science",
            studentSemester = "3",
            paperNames = listOf("Public Administration in India")
        )
        assertTrue(match != null && match.score >= 100 && match.reason.contains("Sem 3"))
    }
}

// The date rules, added after an audit found one paper's date landing on another.
class ExamDateRuleTest {

    private val sheet = "Sheet"
    private val url = "https://example.test/date-sheet.pdf"

    private val names = mapOf(
        "2322101101" to "Understanding Political Theory",
        "2322101102" to "Ideas and Institutions in Indian Political Thought"
    )

    @Test
    fun aCodeWithItsOwnDateKeepsThatDate() {
        val text = "12-05-2026 09:30 AM 1 2322101101 UNDERSTANDING POLITICAL THEORY"
        val entries = ExamsRepository.parsePdfText(
            text, sheet, url, listOf("2322101101"), "1", names
        )
        assertEquals("12-05-2026", entries.single().dateText)
    }

    @Test
    fun aCodeOnItsOwnLineDoesNotBorrowTheDateOfTheRowAbove() {
        // This is the bug: the second paper has no date of its own, and the row above had one.
        val text = """
            12-05-2026 09:30 AM 1 2322101101 UNDERSTANDING POLITICAL THEORY
            2322101102 IDEAS AND INSTITUTIONS IN INDIAN POLITICAL THOUGHT
        """.trimIndent()
        val entries = ExamsRepository.parsePdfText(
            text, sheet, url, listOf("2322101101", "2322101102"), "1", names
        )
        assertEquals(1, entries.size)
        assertEquals("2322101101", entries.single().code)
    }

    @Test
    fun aDatePrintedOnItsOwnLineAppliesToThePapersBelowIt() {
        val text = """
            14-05-2026 09:30 AM
            1          2322101101 UNDERSTANDING POLITICAL THEORY
            1          2322101102 IDEAS AND INSTITUTIONS IN INDIAN POLITICAL THOUGHT
        """.trimIndent()
        val entries = ExamsRepository.parsePdfText(
            text, sheet, url, listOf("2322101101", "2322101102"), "1", names
        )
        assertEquals(2, entries.size)
        assertTrue(entries.all { it.dateText == "14-05-2026" })
    }

    @Test
    fun nameSimilarityHeuristicRemovedAndFragmentCodesExcluded() {
        val hasHeuristic = ExamsRepository::class.java.declaredMethods.any { it.name == "findBestNameMatch" }
        assertTrue(!hasHeuristic)
        assertEquals("", ExamsRepository.cleanPaperCodeDigits("#2322101101"))
        assertEquals("", ExamsRepository.cleanPaperCodeDigits("10:00-11:00"))
        assertEquals("2322101101", ExamsRepository.cleanPaperCodeDigits("2322-1011-01"))

        val textWithFragment = """
            14-05-2026 See notice https://exam.du.ac.in/page.pdf#2322101101 and #2322101102
        """.trimIndent()
        val entries = ExamsRepository.parsePdfText(textWithFragment, sheet, url, listOf("2322101101", "2322101102"))
        assertTrue(entries.isEmpty())
    }
}
