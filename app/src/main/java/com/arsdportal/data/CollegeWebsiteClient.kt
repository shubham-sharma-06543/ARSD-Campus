package com.arsdportal.data

import com.arsdportal.core.NetworkClient
import com.arsdportal.core.ReadGate
import com.arsdportal.core.RequestCancelledException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/**
 * Fetches official college announcements and department timetable links from
 * https://arsdcollege.ac.in/ over HTTPS using Jsoup (no WebView required).
 */
class CollegeWebsiteClient(private val http: NetworkClient = NetworkClient()) {

    /**
     * A page from the college's public site, over HTTPS. There is no plain-HTTP fallback left
     * anywhere in the app: a certificate the phone will not accept is reported as a problem with
     * the college's site, not worked around by sending the request in the open.
     */
    private suspend fun publicPage(url: String, retries: Int = 1): com.arsdportal.core.HttpResponse =
        ReadGate.turn { http.get(url, retries = retries) }

    suspend fun fetchNotices(): List<CollegeNotice> = withContext(Dispatchers.IO) {
        val res = publicPage(ANNOUNCEMENTS_URL, retries = 1)
        parseNotices(Jsoup.parse(res.body, ANNOUNCEMENTS_URL))
    }

    suspend fun fetchDepartmentTimetables(): List<DepartmentTimetableLink> = withContext(Dispatchers.IO) {
        val res = publicPage(TIMETABLE_URL, retries = 1)
        parseDepartmentTimetables(Jsoup.parse(res.body, TIMETABLE_URL))
    }

    suspend fun fetchScholarships(): List<ScholarshipInfo> = withContext(Dispatchers.IO) {
        val res = publicPage(SCHOLARSHIPS_URL, retries = 1)
        parseScholarships(Jsoup.parse(res.body, SCHOLARSHIPS_URL))
    }

    suspend fun fetchCalendar(): List<AcademicCalendarItem> = withContext(Dispatchers.IO) {
        val res = publicPage(ACADEMIC_CALENDAR_URL, retries = 1)
        parseCalendar(Jsoup.parse(res.body, ACADEMIC_CALENDAR_URL))
    }

    suspend fun fetchEvents(): List<CampusEventItem> = withContext(Dispatchers.IO) {
        val res = publicPage(BASE_SITE, retries = 1)
        parseEvents(Jsoup.parse(res.body, BASE_SITE))
    }

    suspend fun fetchHelpDesk(): List<HelpDeskContact> = withContext(Dispatchers.IO) {
        val res = publicPage(HELP_DESK_URL, retries = 1)
        parseHelpDesk(Jsoup.parse(res.body, HELP_DESK_URL))
    }

    suspend fun fetchDuExamNotices(): List<CollegeNotice> = withContext(Dispatchers.IO) {
        coroutineScope {
            val studentDef = async {
                runCatching {
                    val res = publicPage(DU_STUDENT_NOTIF_URL, retries = 1)
                    parseDuExamNotices(
                        Jsoup.parse(res.body, DU_STUDENT_NOTIF_URL),
                        NoticeCategory.DU_EXAMS,
                        DU_STUDENT_NOTIF_URL
                    )
                }.onFailure { if (it is CancellationException || it is RequestCancelledException) throw it }
            }
            val resultDef = async {
                runCatching {
                    val res = publicPage(DU_RESULT_NOTIF_URL, retries = 1)
                    parseDuExamNotices(
                        Jsoup.parse(res.body, DU_RESULT_NOTIF_URL),
                        NoticeCategory.DU_RESULTS,
                        DU_RESULT_NOTIF_URL
                    )
                }.onFailure { if (it is CancellationException || it is RequestCancelledException) throw it }
            }
            val s = studentDef.await()
            val r = resultDef.await()
            if (s.isFailure && r.isFailure) {
                throw s.exceptionOrNull() ?: IllegalStateException("Unable to load DU examination notices.")
            }
            (s.getOrDefault(emptyList()) + r.getOrDefault(emptyList()))
                .distinctBy { "${it.title.lowercase(Locale.US)}|${it.url}" }
        }
    }

    suspend fun fetchSyllabi(): List<SyllabusItem> = withContext(Dispatchers.IO) {
        coroutineScope {
            val ugDef = async {
                runCatching {
                    val res = publicPage(UG_COURSES_URL, retries = 1)
                    parseSyllabi(Jsoup.parse(res.body, UG_COURSES_URL), UG_COURSES_URL, "Undergraduate")
                }.onFailure { if (it is CancellationException || it is RequestCancelledException) throw it }
            }
            val pgDef = async {
                runCatching {
                    val res = publicPage(PG_COURSES_URL, retries = 1)
                    parseSyllabi(Jsoup.parse(res.body, PG_COURSES_URL), PG_COURSES_URL, "Postgraduate")
                }.onFailure { if (it is CancellationException || it is RequestCancelledException) throw it }
            }
            val ugcfDef = async {
                runCatching {
                    val res = publicPage(UGCF_URL, retries = 1)
                    parseSyllabi(Jsoup.parse(res.body, UGCF_URL), UGCF_URL, "UGCF 2022 Syllabus")
                }.onFailure { if (it is CancellationException || it is RequestCancelledException) throw it }
            }
            val a = ugDef.await()
            val b = pgDef.await()
            val c = ugcfDef.await()
            if (a.isFailure && b.isFailure && c.isFailure) {
                throw a.exceptionOrNull() ?: IllegalStateException("Unable to load course syllabi.")
            }
            (a.getOrDefault(emptyList()) + b.getOrDefault(emptyList()) + c.getOrDefault(emptyList()))
                .distinctBy { it.url }
        }
    }

    suspend fun fetchSocieties(): List<CollegeSocietyItem> = withContext(Dispatchers.IO) {
        val res = publicPage(SOCIETIES_URL, retries = 1)
        parseSocieties(Jsoup.parse(res.body, SOCIETIES_URL))
    }

    suspend fun fetchDepartments(): List<DepartmentInfo> = withContext(Dispatchers.IO) {
        val res = publicPage(DEPARTMENTS_URL, retries = 1)
        parseDepartments(Jsoup.parse(res.body, DEPARTMENTS_URL))
    }

    suspend fun searchStudyNotes(query: String): List<StudyNoteItem> = withContext(Dispatchers.IO) {
        // A blank query means the caller had nothing to search for. Substituting a course here
        // would hand every student the same subject, so the search runs with what it was given.
        val cleanQ = query.trim()
        val url = "$EGYANKOSH_SEARCH_URL?query=${URLEncoder.encode(cleanQ, "UTF-8")}"
        val res = publicPage(url, retries = 1)
        parseStudyNotes(Jsoup.parse(res.body, EGYANKOSH_BASE))
    }

    suspend fun resolveStudyNotePdf(detailUrl: String): String? = withContext(Dispatchers.IO) {
        val res = publicPage(detailUrl, retries = 1)
        parseStudyNotePdf(Jsoup.parse(res.body, detailUrl))
    }

    suspend fun fetchLatestDuQBank(): List<QuestionPaperItem> = withContext(Dispatchers.IO) {
        val res = publicPage(DU_QBANK_URL, retries = 1)
        parseDuQBankList(Jsoup.parse(res.body, DU_QBANK_URL))
    }

    suspend fun resolveQBankPdf(detailUrl: String): String? = withContext(Dispatchers.IO) {
        val res = publicPage(detailUrl, retries = 1)
        parseDuQBankPdf(Jsoup.parse(res.body, detailUrl))
    }

    /** What a question paper lookup produced. Failure is a result, never an empty list. */
    sealed interface PyqResult {
        data class Papers(
            val papers: List<PyqSource.Paper>,
            val courseLabel: String,
            val sessionLabels: List<String>
        ) : PyqResult
        data object CourseNotCarried : PyqResult
        data class Failed(val message: String) : PyqResult
    }

    /**
     * Walks the question paper library for this student: the session list, then the course
     * branch that matches the course on their own portal page, then the papers, which are
     * matched by printed paper name and semester. Nothing here is specific to one course.
     */
    suspend fun fetchPyqPapers(
        courseName: String,
        paperNames: List<String>,
        semester: Int,
        maxSessions: Int = 2
    ): PyqResult = withContext(Dispatchers.IO) {
        val index = runCatching { publicPage(PyqSource.INDEX_URL, retries = 1).body }
            .onFailure { if (it is CancellationException || it is RequestCancelledException) throw it }
            .getOrElse {
                return@withContext PyqResult.Failed("The question paper library could not be reached.")
            }
        // The page prints sessions oldest first, so the newest are at the end.
        val sessions = PyqSource.parseSessions(index).reversed()
        if (sessions.isEmpty()) {
            return@withContext PyqResult.Failed("The question paper library did not list any sessions.")
        }
        var matchedCourse: PyqSource.Course? = null
        var hadAnySessionSuccess = false
        var hadMatchedCourseNetworkFailure = false
        val collected = LinkedHashMap<String, PyqSource.Paper>()
        val usedSessions = ArrayList<String>()
        for (session in sessions) {
            if (usedSessions.size >= maxSessions) break
            val sessionPage = runCatching { publicPage(session.url, retries = 1).body }
                .onFailure { if (it is CancellationException || it is RequestCancelledException) throw it }
                .getOrNull() ?: continue
            hadAnySessionSuccess = true
            val course = PyqSource.matchCourse(
                PyqSource.parseCourses(sessionPage, session.url),
                courseName
            ) ?: continue
            val coursePage = runCatching { publicPage(course.url, retries = 1).body }
                .onFailure { if (it is CancellationException || it is RequestCancelledException) throw it }
                .getOrNull()
            if (coursePage == null) {
                hadMatchedCourseNetworkFailure = true
                continue
            }
            if (matchedCourse == null) matchedCourse = course
            val papers = PyqSource.parsePapers(coursePage, course.url)
            PyqSource.matchStudent(papers, paperNames, semester)
                .forEach { if (!collected.containsKey(it.pdfUrl)) collected[it.pdfUrl] = it }
            usedSessions.add(session.label)
        }
        val course = matchedCourse
        when {
            course != null -> PyqResult.Papers(collected.values.toList(), course.label, usedSessions)
            !hadAnySessionSuccess || hadMatchedCourseNetworkFailure ->
                PyqResult.Failed("Found your course in the PYQ archive, but could not download its papers right now.")
            else -> PyqResult.CourseNotCarried
        }
    }

    suspend fun fetchArticleDetail(url: String): ArticleDetail = withContext(Dispatchers.IO) {
        val res = publicPage(url, retries = 1)
        parseArticleDetail(Jsoup.parse(res.body, res.finalUrl), res.finalUrl)
    }

    suspend fun downloadBytes(url: String, maxBytes: Int = 15_000_000): ByteArray? = withContext(Dispatchers.IO) {
        http.getBytes(url, maxBytes)
    }

    companion object {
        const val BASE_SITE = "https://arsdcollege.ac.in/"
        const val ANNOUNCEMENTS_URL = "https://arsdcollege.ac.in/announcements.aspx"
        const val TIMETABLE_URL = "https://arsdcollege.ac.in/time_table_academics.aspx"
        const val SCHOLARSHIPS_URL = "https://arsdcollege.ac.in/scholarships.aspx"
        const val HELP_DESK_URL = "https://arsdcollege.ac.in/help_desk.aspx"
        const val ACADEMIC_CALENDAR_URL = "https://arsdcollege.ac.in/academic_calendar.aspx"
        const val DU_STUDENT_NOTIF_URL = "https://exam.du.ac.in/exam/notifications?category=STUDENT"
        const val DU_RESULT_NOTIF_URL = "https://exam.du.ac.in/exam/notifications?category=RESULT"
        const val UG_COURSES_URL = "https://arsdcollege.ac.in/under_graduate_courses.aspx"
        const val PG_COURSES_URL = "https://arsdcollege.ac.in/post_graduate_courses.aspx"
        const val UGCF_URL = "https://arsdcollege.ac.in/UGCF-2022.aspx"
        const val SOCIETIES_URL = "https://arsdcollege.ac.in/student_societies.aspx"
        const val LIBRARY_URL = "https://arsdcollege.ac.in/library.aspx"
        const val LIBRARY_FACILITIES_URL = "https://arsdcollege.ac.in/library_Infrastructure_and_facilities.aspx"
        const val DEPARTMENTS_URL = "https://arsdcollege.ac.in/department.aspx"
        const val GRIEVANCE_URL = "https://arsdcollege.ac.in/grievance_redressal.aspx"
        const val ANTI_RAGGING_URL = "https://arsdcollege.ac.in/anti_ragging_committee.aspx"
        const val NODAL_OFFICER_URL = "https://arsdcollege.ac.in/nodal_public_grievances_officer.aspx"
        const val ICC_URL = "https://arsdcollege.ac.in/internal_complaints_committee.aspx"
        const val SC_ST_OBC_URL = "https://arsdcollege.ac.in/sc_st_obc_cell.aspx"
        const val IA_MONITORING_URL = "https://arsdcollege.ac.in/internal_assessment_monitoring_committee.aspx"
        const val INTERNSHIP_URL = "https://arsdcollege.ac.in/principal_arsd_internship_scheme.aspx"
        const val AWARDS_URL = "https://arsdcollege.ac.in/awards_and_scholarships.aspx"
        const val FAQ_URL = "https://arsdcollege.ac.in/faq.aspx"
        const val CONTACT_URL = "https://arsdcollege.ac.in/contact.aspx"
        const val QUESTION_PAPERS_URL = "https://arsdcollege.ac.in/questionpapers.aspx"
        const val DU_QBANK_URL = "https://misc.exam.du.ac.in/qbank/"
        const val DU_RESULTS_URL = "https://durslt.du.ac.in/AC_INTERNET_INDEX/Online_Fee_Payment/Std_Rslt_Index.aspx"
        const val DU_REVALUATION_URL = "https://exam.du.ac.in/exam/revaluation"
        const val DU_SAMARTH_URL = "https://slc.uod.ac.in/index.php/site/login"
        const val ARSD_STUDENT_PORTAL_URL = "https://arsdcollege.in/Internet/Index.aspx"
        const val TELEGRAM_CHANNEL_URL = "https://t.me/+LW_cssKjwRNiM2I1"
        const val ARSD_CAMPUS_UPDATES_TELEGRAM_URL = "https://t.me/+z1-RTmc2fb04ZGM1"
        const val WHATSAPP_CHANNEL_URL = "https://whatsapp.com/channel/0029VbDTscu2phHM2witQY1J"
        const val HELPDESK_WHATSAPP_GROUP_URL = "https://chat.whatsapp.com/GetAiy1Jqb4KQz9o3ViCsz?s=cl&p=a&iam=2"
        const val ARSD_DIGITAL_INSTAGRAM_URL = "https://www.instagram.com/arsd_digital?exln=dHJ0aDBtdHNma3k3"
        const val DU_E_RESOURCES_URL = "https://crl.du.ac.in/sub.database/SUBS.E-RESOURCE.htm"
        const val ARSD_FEE_PAYMENT_URL = "https://www.arsdcollege.in/OnlinePayment_ARSD/Student_Login.aspx"
        const val EGYANKOSH_BASE = "https://egyankosh.ac.in/"
        const val EGYANKOSH_SEARCH_URL = "https://egyankosh.ac.in/simple-search"

        fun parseNotices(doc: Document): List<CollegeNotice> {
            val seen = HashSet<String>()
            val out = ArrayList<CollegeNotice>()
            doc.select(".announcement-item-card").forEach { card ->
                val link = card.selectFirst("a.announcement-main-title") ?: return@forEach
                val title = clean(link.text())
                val href = link.attr("href").trim()
                if (title.isBlank() || href.isBlank()) return@forEach

                val fullUrl = resolveSafeHttps(BASE_SITE, href) ?: return@forEach
                val key = "${title.lowercase(Locale.US)}|$fullUrl"
                if (!seen.add(key)) return@forEach

                val day = clean(card.selectFirst(".day-text")?.text())
                val monthYear = clean(card.selectFirst(".month-year-text")?.text())
                val dateText = listOf(day, monthYear).filter { it.isNotBlank() }.joinToString(" ")
                val ext = fullUrl.substringAfterLast('.', "").substringBefore('?').uppercase(Locale.US)
                val attachmentType = when (ext) {
                    "PDF" -> "PDF"
                    "JPEG", "JPG", "PNG", "WEBP" -> "Image"
                    "XLSX", "XLS" -> "Excel"
                    else -> "Link"
                }

                out.add(
                    CollegeNotice(
                        id = fullUrl.hashCode().toString(),
                        title = title,
                        dateText = dateText.ifBlank { "Recent" },
                        url = fullUrl,
                        category = inferCategory(title),
                        attachmentType = attachmentType
                    )
                )
            }
            return out
        }

        fun parseDepartmentTimetables(doc: Document): List<DepartmentTimetableLink> {
            val seen = HashSet<String>()
            val out = ArrayList<DepartmentTimetableLink>()
            doc.select("a[href]").forEach { a ->
                val href = a.attr("href").trim()
                val lower = href.lowercase(Locale.US)
                if (!lower.contains("time-table/") && !lower.endsWith(".xlsx") && !lower.endsWith(".xls")) {
                    return@forEach
                }
                val url = resolveSafeHttps(BASE_SITE, href) ?: return@forEach
                if (!seen.add(url)) return@forEach
                val anchorText = clean(a.text())
                val isGenericAnchor = anchorText.isBlank() ||
                    anchorText.equals("VIEW", ignoreCase = true) ||
                    anchorText.equals("Download", ignoreCase = true) ||
                    anchorText.equals("Open", ignoreCase = true) ||
                    anchorText.equals("Click here", ignoreCase = true)
                val rowCourse = if (isGenericAnchor) {
                    a.closest("tr")?.select("td, th")
                        ?.map { clean(it.text()) }
                        ?.firstOrNull { cell ->
                            cell.isNotBlank() &&
                                !cell.matches(Regex("\\d+\\.?")) &&
                                !cell.equals(anchorText, ignoreCase = true)
                        }.orEmpty()
                } else ""
                val rawName = when {
                    rowCourse.isNotBlank() -> rowCourse
                    !isGenericAnchor -> anchorText
                    else -> href.substringAfterLast('/').substringBeforeLast('.')
                }
                if (rawName.isBlank()) return@forEach
                out.add(DepartmentTimetableLink(title = rawName, url = url))
            }
            return out.sortedBy { it.title }
        }

        fun parseScholarships(doc: Document): List<ScholarshipInfo> {
            val out = ArrayList<ScholarshipInfo>()
            doc.select("table tr").forEach { tr ->
                val cells = tr.select("td").map { clean(it.text()) }
                if (cells.size >= 3 && cells[0].isNotBlank() && !cells[0].equals("Scholarship Name", true)) {
                    out.add(ScholarshipInfo(name = cells[0], criteria = cells[1], course = cells[2]))
                }
            }
            return out
        }

        fun parseCalendar(doc: Document): List<AcademicCalendarItem> {
            val seen = HashSet<String>()
            val out = ArrayList<AcademicCalendarItem>()
            val session = CourseTimetableEngine.currentAcademicSession()
            val startYear = session.academicYear.substringBefore('-').toIntOrNull()
                ?: java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
            val currentMarkers = listOf(
                session.academicYear,
                "$startYear-${startYear + 1}",
                "$startYear-${(startYear + 1) % 100}"
            )
            doc.select("table tr").forEach { tr ->
                val cells = tr.select("td")
                if (cells.size < 2) return@forEach
                val link = tr.selectFirst("a[href]") ?: return@forEach
                val href = link.attr("href").trim()
                val title = clean(cells.getOrNull(1)?.text()).ifBlank { clean(cells[0].text()) }
                if (title.isBlank() || href.isBlank()) return@forEach
                val url = resolveSafeHttps(ACADEMIC_CALENDAR_URL, href) ?: return@forEach
                if (!seen.add(url)) return@forEach
                val current = currentMarkers.any { marker -> title.contains(marker) } ||
                    Regex("(?<!\\d-)$startYear(?!-\\d)").containsMatchIn(title)
                out.add(AcademicCalendarItem(title = title, url = url, isCurrent = current))
            }
            return out
        }

        fun parseEvents(doc: Document): List<CampusEventItem> {
            val seen = HashSet<String>()
            val out = ArrayList<CampusEventItem>()
            doc.select("a[href*='upcoming_event_details.aspx']").forEach { a ->
                val href = a.attr("href").trim()
                val url = resolveSafeHttps(BASE_SITE, href) ?: return@forEach
                if (!seen.add(url)) return@forEach
                val card = a.closest(".event-card, .card, .item, div.row, div") ?: a.parent()
                val rawTitle = clean(card?.selectFirst("h3, h4, h5, .event-title")?.text())
                    .ifBlank { clean(a.text()) }
                val title = rawTitle.replace(Regex("Read More\\s*\\.*", RegexOption.IGNORE_CASE), "").trim()
                if (title.isBlank() || title.equals("Read More", true)) return@forEach
                val fullText = clean(card?.text())
                val dateMatch = Regex("Date:\\s*([^⏰📍]+)").find(fullText)?.groupValues?.getOrNull(1)?.trim() ?: ""
                val timeMatch = Regex("Time:\\s*([^📍]+)").find(fullText)?.groupValues?.getOrNull(1)?.trim() ?: ""
                val venueMatch = Regex("Venue:\\s*([^|]+)").find(fullText)?.groupValues?.getOrNull(1)?.trim() ?: ""
                val id = url.substringAfter("id=", url.hashCode().toString())
                val bannerSrc = card?.selectFirst("img.event-banner-img, .event-image-container img, img[src]")
                    ?.attr("src")?.trim().orEmpty()
                val bannerUrl = if (bannerSrc.isNotBlank() && !isIgnoredDecorImage(bannerSrc)) {
                    resolveSafeHttps(BASE_SITE, bannerSrc).orEmpty()
                } else ""
                out.add(
                    CampusEventItem(
                        id = id,
                        title = title,
                        dateText = dateMatch,
                        timeText = timeMatch,
                        venue = venueMatch,
                        summary = "",
                        url = url,
                        bannerUrl = bannerUrl
                    )
                )
            }
            // Also include official ARSD College News cards (NewsDetails.aspx) with their campus photos.
            doc.select("a[href*='NewsDetails.aspx']").forEach { a ->
                val href = a.attr("href").trim()
                val url = resolveSafeHttps(BASE_SITE, href) ?: return@forEach
                if (!seen.add(url)) return@forEach
                val card = a.closest(".news-card, .card, div") ?: a.parent()
                val rawTitle = clean(card?.selectFirst(".news-title, h3, h4, h5")?.text())
                    .ifBlank { clean(a.text()) }
                val title = rawTitle.replace(Regex("Read More\\s*\\.*", RegexOption.IGNORE_CASE), "").trim()
                if (title.isBlank() || title.equals("Read More", true)) return@forEach
                val id = "news_${url.substringAfter("id=", url.hashCode().toString())}"
                val imgSrc = card?.selectFirst("img.news-img, .news-image-wrapper img, img[src]")
                    ?.attr("src")?.trim().orEmpty()
                val bannerUrl = if (imgSrc.isNotBlank() && !isIgnoredDecorImage(imgSrc)) {
                    resolveSafeHttps(BASE_SITE, imgSrc).orEmpty()
                } else ""
                out.add(
                    CampusEventItem(
                        id = id,
                        title = title,
                        dateText = "College News",
                        timeText = "",
                        venue = "ARSD Campus",
                        summary = "News",
                        url = url,
                        bannerUrl = bannerUrl
                    )
                )
            }
            return out
        }

        fun parseHelpDesk(doc: Document): List<HelpDeskContact> {
            val out = ArrayList<HelpDeskContact>()
            doc.select("table tr").forEach { tr ->
                val cells = tr.select("td")
                if (cells.size < 3) return@forEach
                val name = clean(cells[0].text())
                val stream = clean(cells[1].text())
                if (name.isBlank() || name.equals("Name", true)) return@forEach
                val contactText = clean(cells[2].text())
                val phone = Regex("(\\d{10})").find(contactText)?.groupValues?.getOrNull(1) ?: ""
                val email = Regex("([A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,})")
                    .find(contactText)?.groupValues?.getOrNull(1) ?: ""
                if (phone.isNotBlank() || email.isNotBlank()) {
                    out.add(HelpDeskContact(stream = stream, officerName = name, phone = phone, email = email))
                }
            }
            return out
        }

        fun parseArticleDetail(doc: Document, sourceUrl: String): ArticleDetail {
            val rawContainer = doc.selectFirst(
                ".news-detail-container, .event-detail-wrapper, #ContentPlaceHolder1_pnlDetails, .news-detail, .event-detail, .content-section, .col-lg-9, .col-md-9, main, form"
            ) ?: doc.body()
            val container = rawContainer?.clone()
            container?.select(
                ".sidebar-widget, .sidebar-menu, .mobile-sidebar-toggle, .page-breadcrumb, nav, header, footer, script, style"
            )?.remove()

            val title = clean(
                container?.selectFirst("h1, h2, h3, .event-title, .news-detail-title, .news-title, .event-detail-title, .main-heading")?.text()
            ).ifBlank { clean(doc.title()) }
            val rawImgs = container?.select(
                "img.event-top-banner, img.news-detail-image, img[id*='Banner'], img[id*='Image'], .news-detail-image-wrapper img, img[src]"
            )?.mapNotNull { img ->
                val src = img.attr("src").trim()
                if (src.isBlank() || isIgnoredDecorImage(src)) return@mapNotNull null
                resolveSafeHttps(sourceUrl, src)
            }?.distinct()?.take(6).orEmpty()
            val imageUrl = rawImgs.firstOrNull().orEmpty()

            val fullText = clean(container?.text())
            val dateText = Regex("(?:Published On|Date):\\s*([0-9]{1,2}\\s+[A-Za-z]+\\s+20\\d{2})")
                .find(fullText)?.groupValues?.getOrNull(1) ?: ""

            val paragraphs = container?.select("p, li, tr")
                ?.map { el ->
                    if (el.tagName().equals("tr", true)) {
                        el.select("th, td").joinToString(" · ") { clean(it.text()) }
                    } else {
                        clean(el.text())
                    }
                }
                ?.filter {
                    it.length > 15 &&
                        !it.startsWith("©") &&
                        !it.contains("Show Menu", true) &&
                        !it.contains("Show Quick Links", true)
                }
                ?.distinct()
                .orEmpty()
                .ifEmpty {
                    listOf(fullText.take(2000)).filter { it.isNotBlank() }
                }

            val attachments = container?.select("a[href]")
                ?.mapNotNull { a ->
                    val href = a.attr("href").trim()
                    if (!href.endsWith(".pdf", true) && !href.endsWith(".jpeg", true) &&
                        !href.endsWith(".jpg", true) && !href.endsWith(".png", true)
                    ) return@mapNotNull null
                    if (href.contains("Student Handbook", true) || href.contains("Prospectus", true) ||
                        href.contains("Code-of-Professional", true)
                    ) return@mapNotNull null
                    val abs = resolveSafeHttps(sourceUrl, href) ?: return@mapNotNull null
                    val label = clean(a.text()).ifBlank { abs.substringAfterLast('/') }
                    label to abs
                }
                ?.distinctBy { it.second }
                .orEmpty()

            return ArticleDetail(
                title = title.ifBlank { "College Notice" },
                dateText = dateText,
                imageUrl = imageUrl,
                imageUrls = rawImgs,
                paragraphs = paragraphs,
                attachmentUrls = attachments,
                sourceUrl = sourceUrl
            )
        }

        private fun isIgnoredDecorImage(src: String): Boolean {
            val l = src.lowercase(Locale.US)
            return l.startsWith("data:") ||
                l.contains("naac-a-plus") ||
                l.contains("nirf-rank") ||
                l.contains("logo") ||
                l.contains("azadi") ||
                l.contains("g20") ||
                l.contains("favicon") ||
                l.endsWith(".svg")
        }

        fun parseDuExamNotices(
            doc: Document,
            category: NoticeCategory,
            baseUrl: String = DU_STUDENT_NOTIF_URL
        ): List<CollegeNotice> {
            val seen = HashSet<String>()
            val out = ArrayList<CollegeNotice>()
            val items = doc.select(".list-group a.list-group-item").ifEmpty {
                doc.select("a.list-group-item")
            }
            items.forEach { a ->
                val href = a.attr("href").trim()
                if (href.isBlank()) return@forEach
                val fullUrl = resolveSafeHttps(baseUrl, href) ?: return@forEach
                val rawTitle = clean(
                    a.selectFirst("h6, h5, .mb-1")?.text()
                ).ifBlank { clean(a.text()) }
                if (rawTitle.isBlank()) return@forEach
                val badge = clean(a.selectFirst("small.badge, .badge")?.text())
                val title = if (badge.isNotBlank() && !rawTitle.contains(badge, true)) {
                    "$rawTitle ($badge)"
                } else {
                    rawTitle
                }
                val key = "${title.lowercase(Locale.US)}|$fullUrl"
                if (!seen.add(key)) return@forEach
                val dateText = clean(a.selectFirst("small.text-muted, .text-muted")?.text())
                val ext = fullUrl.substringAfterLast('.', "").substringBefore('?').uppercase(Locale.US)
                val attachmentType = when (ext) {
                    "PDF" -> "PDF"
                    "JPEG", "JPG", "PNG", "WEBP" -> "Image"
                    "XLSX", "XLS" -> "Excel"
                    else -> if (fullUrl.contains(".pdf", ignoreCase = true)) "PDF" else "Link"
                }
                out.add(
                    CollegeNotice(
                        id = "du_${fullUrl.hashCode()}",
                        title = title,
                        dateText = dateText.ifBlank { "DU Official" },
                        url = fullUrl,
                        category = category,
                        attachmentType = attachmentType,
                        source = "exam.du.ac.in"
                    )
                )
            }
            return out
        }

        fun parseSyllabi(
            doc: Document,
            baseUrl: String,
            defaultCourseLabel: String = "Syllabus"
        ): List<SyllabusItem> {
            val seen = HashSet<String>()
            val out = ArrayList<SyllabusItem>()

            for (item in doc.select(".course-item")) {
                val course = clean(item.selectFirst("h3, h2, .course-title")?.text())
                    .ifBlank { defaultCourseLabel }
                val dept = clean(item.selectFirst(".department-tag, .dept")?.text())
                val links = item.select(".links-grid a.syllabus-btn, a[href]")
                for (a in links) {
                    val href = a.attr("href").trim()
                    if (!href.contains(".pdf", ignoreCase = true)) continue
                    if (isNonSyllabusPdf(href)) continue
                    val url = resolveSafeHttps(baseUrl, href) ?: continue
                    if (!seen.add(url)) continue
                    val sem = clean(a.text()).ifBlank { "Syllabus" }
                    out.add(
                        SyllabusItem(
                            course = course,
                            department = dept,
                            semester = sem,
                            title = "$course — $sem",
                            url = url
                        )
                    )
                }
            }

            if (out.isEmpty()) {
                doc.select("a[href]").forEach { a ->
                    val href = a.attr("href").trim()
                    if (!href.contains(".pdf", ignoreCase = true)) return@forEach
                    if (isNonSyllabusPdf(href)) return@forEach
                    val url = resolveSafeHttps(baseUrl, href) ?: return@forEach
                    if (!seen.add(url)) return@forEach
                    val rawAnchor = clean(a.text())
                    val label = if (rawAnchor.isBlank() || rawAnchor.equals("Click here", true) || rawAnchor.equals("View", true)) {
                        "NEP UGCF 2022"
                    } else {
                        rawAnchor
                    }
                    // UGCF table rows begin with a numeric S.No. cell ("1", "2", ...); skip it for the descriptive title cell.
                    val descriptiveCell = a.closest("tr")?.select("td, th")
                        ?.map { clean(it.text()) }
                        ?.firstOrNull { cellText ->
                            cellText.isNotBlank() &&
                                !cellText.matches(Regex("\\d+\\.?")) &&
                                !cellText.equals(rawAnchor, ignoreCase = true)
                        }
                    val rowCourse = descriptiveCell
                        ?.takeIf { !it.equals(label, true) }
                        ?: defaultCourseLabel
                    out.add(
                        SyllabusItem(
                            course = rowCourse,
                            department = if (defaultCourseLabel.contains("UGCF", true)) "NEP 2022" else "",
                            semester = label,
                            title = if (rowCourse == defaultCourseLabel) label else "$rowCourse — $label",
                            url = url
                        )
                    )
                }
            }
            return out
        }

        private fun isNonSyllabusPdf(href: String): Boolean =
            href.contains("Handbook", true) ||
                href.contains("Prospectus", true) ||
                href.contains("Code-of-", true) ||
                href.contains("Add-On_Courses", true)

        data class SyllabusMatch(val score: Int, val reason: String)

        fun normalizeCourseText(raw: String): String {
            return raw.lowercase(Locale.US)
                .replace("pol. sc.", "political science")
                .replace("pol.sc.", "political science")
                .replace("computer sc.", "computer science")
                .replace("comp. sc.", "computer science")
                .replace("b. com", "bcom")
                .replace("b.com", "bcom")
                .replace("b. sc.", "bsc")
                .replace("b.sc.", "bsc")
                .replace("b. sc", "bsc")
                .replace("b.sc", "bsc")
                .replace("b. a.", "ba")
                .replace("b.a.", "ba")
                .replace("b. a", "ba")
                .replace("b.b.a.", "bba")
                .replace("b.b.a", "bba")
                .replace("b.m.s.", "bms")
                .replace("b.m.s", "bms")
                .replace("b.voc.", "bvoc")
                .replace("b.voc", "bvoc")
                .replace("m. sc.", "msc")
                .replace("m.sc.", "msc")
                .replace("m. sc", "msc")
                .replace("m.sc", "msc")
                .replace("m. com", "mcom")
                .replace("m.com", "mcom")
                .replace("m. a.", "ma")
                .replace("m.a.", "ma")
                .replace("m. a", "ma")
                .replace("hons.", " hons ")
                .replace("(h)", " hons ")
                .replace("prog.", " prog ")
                .replace("programme", " prog ")
                .replace(Regex("[^a-z0-9\\s]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
        }

        private val SYLLABUS_STOP_WORDS = setOf(
            "the", "and", "for", "with", "of", "in", "to", "using", "based",
            "hons", "prog", "course", "paper", "theory", "practical", "tutorial",
            "basic", "basics", "introduction", "principles", "core", "major", "minor",
            "generic", "elective", "skill", "enhancement", "ability", "value", "added",
            "dept", "department", "arsd", "sem", "semester"
        )

        fun matchSyllabusItem(
            item: SyllabusItem,
            studentCourse: String,
            studentSemester: String,
            paperNames: List<String>
        ): SyllabusMatch? {
            val hay = normalizeCourseText("${item.course} ${item.department} ${item.semester} ${item.url}")
            val hayWords = hay.split(' ').filter { it.isNotBlank() }.toSet()
            val normCourse = normalizeCourseText(studentCourse)
            val normCourseWords = normCourse.split(' ').filter { it.isNotBlank() }.toSet()
            val degrees = setOf("ba", "bsc", "bcom", "bba", "bms", "bvoc", "ma", "msc", "mcom")
            val courseTokens = normCourseWords
                .filter { it.length >= 2 && it !in SYLLABUS_STOP_WORDS && it !in degrees }
            val degreeMatch = degrees.firstOrNull { it in normCourseWords }

            var score = 0
            val reasons = ArrayList<String>(2)

            if (courseTokens.isNotEmpty()) {
                val hits = courseTokens.count { tok -> tok in hayWords }
                if (hits == courseTokens.size) {
                    score += 80
                    if (degreeMatch != null && degreeMatch in hayWords) score += 20
                    reasons.add("My course")
                } else if (hits > 0 && courseTokens.any { it.length >= 5 && it in hayWords }) {
                    score += hits * 22
                    if (degreeMatch != null && degreeMatch !in hayWords) score -= 15
                    if (score > 20) reasons.add("Related course")
                }
            } else if (degreeMatch != null && degreeMatch in hayWords) {
                val wantHons = "hons" in normCourseWords
                val wantProg = "prog" in normCourseWords
                val hasHons = "hons" in hayWords
                val hasProg = "prog" in hayWords
                val parityMatches = when {
                    wantHons -> hasHons || !hasProg
                    wantProg -> hasProg || !hasHons
                    else -> !hasHons
                }
                if (parityMatches) {
                    score += 85
                    reasons.add("My course")
                }
            }

            // Check direct paper-name match (helpful for GE / SEC / VAC / AEC / DSE / single-subject PDFs)
            val haySubjectWords = normalizeCourseText("${item.course} ${item.semester} ${item.title}")
                .split(' ')
                .filter { it.isNotBlank() }
                .toSet()
            for (paper in paperNames) {
                val pTokens = normalizeCourseText(paper).split(' ')
                    .filter { it.length >= 4 && it !in SYLLABUS_STOP_WORDS }
                if (pTokens.isEmpty()) continue
                val pHits = pTokens.count { it in haySubjectWords }
                if (pHits == pTokens.size || (pTokens.size >= 2 && pHits >= 2)) {
                    score += 55
                    reasons.add(paper.trim().take(24))
                    break
                }
            }

            // Boost current semester (Arabic or Roman numerals, including UGCF Ist/IInd style)
            val semDigits = CourseTimetableEngine.parseSemesterToken(studentSemester)
            val semMatched = if (semDigits != null && semDigits in 1..8) {
                val roman = arrayOf("", "i", "ii", "iii", "iv", "v", "vi", "vii", "viii")[semDigits]
                val ord = arrayOf("", "ist", "iind", "iiird", "ivth", "vth", "vith", "viith", "viiith")[semDigits]
                val semText = "${item.semester} ${item.course}".lowercase(Locale.US)
                semText.contains("sem $semDigits") ||
                    semText.contains("sem$semDigits") ||
                    semText.contains("semester $semDigits") ||
                    Regex("\\bsem(?:ester)?\\s+$roman\\b").containsMatchIn(semText) ||
                    Regex("\\b$ord\\b").containsMatchIn(semText) ||
                    semText.contains("all sem") ||
                    semText.trim() == "$semDigits"
            } else false

            if (score <= 0) return null
            if (semMatched) {
                score += 40
                reasons.add(0, "Sem $semDigits")
            }
            return SyllabusMatch(score = score, reason = reasons.distinct().take(2).joinToString(" · "))
        }

        fun parseSocieties(doc: Document): List<CollegeSocietyItem> {
            val seen = HashSet<String>()
            val out = ArrayList<CollegeSocietyItem>()
            doc.select(".society-card").forEach { card ->
                val name = clean(card.selectFirst(".society-name")?.text())
                    .ifBlank { clean(card.attr("data-name")) }
                    .ifBlank { clean(card.text()) }
                if (name.isBlank()) return@forEach
                val category = clean(card.attr("data-category")).ifBlank { "Student Society" }
                val href = card.selectFirst("a[href]")?.attr("href")?.trim().orEmpty()
                val url = if (href.isNotBlank()) resolveSafeHttps(BASE_SITE, href) ?: SOCIETIES_URL else SOCIETIES_URL
                if (seen.add(name.lowercase(Locale.US))) {
                    out.add(CollegeSocietyItem(name = name, category = category, url = url))
                }
            }
            if (out.isEmpty()) {
                doc.select("main a[href], .card a[href]").forEach { a ->
                    val name = clean(a.text())
                    val href = a.attr("href").trim()
                    if (name.length < 3 || href.isBlank() || href.startsWith("#")) return@forEach
                    val url = resolveSafeHttps(BASE_SITE, href) ?: return@forEach
                    if (seen.add(name.lowercase(Locale.US))) {
                        out.add(CollegeSocietyItem(name = name, category = "Student Society", url = url))
                    }
                }
            }
            return out
        }

        fun parseDepartments(doc: Document): List<DepartmentInfo> {
            val seen = HashSet<String>()
            val out = ArrayList<DepartmentInfo>()
            // The live page lists each department as a link wrapping a heading, e.g.
            // <a href="hindi.aspx"><h3>Hindi</h3></a>. Nav links carry no heading, so requiring
            // one separates the directory from the menu without naming a CSS class that can move.
            doc.select("a[href]:has(h3), a[href]:has(h4)").forEach { a ->
                val href = a.attr("href").trim()
                if (href.isBlank() || href.startsWith("#")) return@forEach
                // Structure, not the file extension: a link that wraps a heading and points at
                // this site is a department, whatever the page is called now or later.
                val url = resolveSafeHttps(DEPARTMENTS_URL, href) ?: return@forEach
                if (url.substringBefore('?').equals(DEPARTMENTS_URL, ignoreCase = true)) return@forEach
                // The heading is the name; the link's own text can start with an icon glyph.
                // The live page prefixes names with an icon glyph from a private use area, which
                // would otherwise sort and read as part of the department's name.
                val name = clean(a.selectFirst("h3, h4")?.text())
                    .replace(Regex("[\uE000-\uF8FF]"), "")
                    .replace(Regex("\\s+"), " ")
                    .trim()
                    .ifBlank { clean(a.text()).replace(Regex("[\uE000-\uF8FF]"), "").trim() }
                if (name.isBlank()) return@forEach
                if (seen.add(url)) {
                    out.add(DepartmentInfo(name = name, url = url))
                }
            }
            return out.sortedBy { it.name }
        }

        fun parseStudyNotes(doc: Document): List<StudyNoteItem> {
            val seen = HashSet<String>()
            val out = ArrayList<StudyNoteItem>()
            doc.select(".panel-info table tr, table[summary*='dspace'] tr").forEach { tr ->
                val link = tr.selectFirst("a[href*='/handle/']") ?: return@forEach
                val title = clean(link.text())
                val href = link.attr("href").trim()
                if (title.isBlank() || href.isBlank()) return@forEach
                val url = resolveSafeHttps(EGYANKOSH_BASE, href) ?: return@forEach
                if (!seen.add(url)) return@forEach
                val year = clean(tr.selectFirst("td")?.text()).take(12)
                out.add(StudyNoteItem(title = title, year = year, detailUrl = url))
            }
            if (out.isEmpty()) {
                doc.select("a[href*='/handle/']").forEach { link ->
                    val title = clean(link.text())
                    val href = link.attr("href").trim()
                    if (title.length < 4 || href.isBlank()) return@forEach
                    val url = resolveSafeHttps(EGYANKOSH_BASE, href) ?: return@forEach
                    if (!seen.add(url)) return@forEach
                    out.add(StudyNoteItem(title = title, year = "", detailUrl = url))
                }
            }
            return out.take(30)
        }

        fun parseStudyNotePdf(doc: Document): String? {
            val href = doc.selectFirst("a[href*='bitstream'][href$='.pdf'], a[href*='bitstream']")
                ?.attr("href")?.trim().orEmpty()
            if (href.isBlank()) return null
            return resolveSafeHttps(EGYANKOSH_BASE, href)
        }

        fun parseDuQBankList(doc: Document): List<QuestionPaperItem> {
            val seen = HashSet<String>()
            val out = ArrayList<QuestionPaperItem>()
            doc.select("a[href*='web-page-details']").forEach { a ->
                val href = a.attr("href").trim()
                val text = clean(a.text())
                if (href.isBlank() || text.isBlank()) return@forEach
                val url = resolveSafeHttps(DU_QBANK_URL, href) ?: return@forEach
                if (!seen.add(url)) return@forEach
                val upc = Regex("\\b\\d{8,10}\\b").find(text.substringBefore('#'))?.value.orEmpty()
                out.add(QuestionPaperItem(title = text, upc = upc, detailUrl = url))
            }
            return out
        }

        fun parseDuQBankPdf(doc: Document): String? {
            val embed = doc.selectFirst("embed[src*='.pdf'], iframe[src*='.pdf'], a[href*='/uploads/questions/'][href$='.pdf']")
            val src = embed?.attr("src")?.ifBlank { embed.attr("href") }?.trim().orEmpty()
            if (src.isBlank()) return null
            return resolveSafeHttps(DU_QBANK_URL, src)
        }

        private fun inferCategory(title: String): NoticeCategory {
            val t = title.lowercase(Locale.US)
            return when {
                t.contains("exam") || t.contains("admit card") || t.contains("hall ticket") ||
                    t.contains("datesheet") || t.contains("date sheet") || t.contains("practical") ||
                    t.contains("internal assessment") || t.contains("revaluation") ||
                    t.contains("re-evaluation") || t.contains("special chance") -> NoticeCategory.EXAMS
                t.contains("scholarship") || t.contains("e-district") || t.contains("nsp") ||
                    t.contains("fee concession") || t.contains("freeship") || t.contains("book aid") -> NoticeCategory.SCHOLARSHIPS
                t.contains("seminar") || t.contains("workshop") || t.contains("competition") ||
                    t.contains("conference") || t.contains("fest") || t.contains("dialogue") ||
                    t.contains("nss") || t.contains("ncc") || t.contains("internship") -> NoticeCategory.EVENTS
                else -> NoticeCategory.GENERAL
            }
        }

        internal fun resolveSafeHttps(base: String, href: String): String? {
            val fixed = href.replace('\\', '/').trim()
            if (fixed.isBlank() || fixed.startsWith("#") || fixed.startsWith("javascript:", true)) return null
            val qIdx = fixed.indexOf('?')
            val hIdx = fixed.indexOf('#')
            val splitIdx = listOf(qIdx, hIdx).filter { it >= 0 }.minOrNull() ?: -1
            val rawPathPart = if (splitIdx >= 0) fixed.substring(0, splitIdx) else fixed
            val suffixPart = if (splitIdx >= 0) fixed.substring(splitIdx) else ""
            val normalizedProto = if (rawPathPart.startsWith("//")) "https:$rawPathPart" else rawPathPart
            val absPrefixMatch = Regex("^(https?://[^/]+)(/.*)?$", RegexOption.IGNORE_CASE).matchEntire(normalizedProto)
            val encodedPath = if (absPrefixMatch != null) {
                val schemeAndHost = absPrefixMatch.groupValues[1]
                val tailPath = absPrefixMatch.groupValues[2]
                schemeAndHost + encodePathSegments(tailPath)
            } else {
                encodePathSegments(normalizedProto)
            }
            val resolved = runCatching { URL(URL(base), encodedPath + suffixPart).toString() }.getOrNull() ?: return null
            return if (resolved.startsWith("https://", ignoreCase = true)) resolved else null
        }

        private fun encodePathSegments(path: String): String {
            if (path.isEmpty()) return ""
            return path.split('/').joinToString("/") { seg ->
                if (seg.isEmpty() || seg == "." || seg == ".." || Regex("^[A-Za-z0-9\\-._~%]+$").matches(seg)) seg
                else URLEncoder.encode(seg, "UTF-8").replace("+", "%20").replace("%25", "%")
            }
        }

        private fun clean(s: String?): String =
            (s ?: "").replace('\u00a0', ' ').replace(Regex("\\s+"), " ").trim()
    }
}
