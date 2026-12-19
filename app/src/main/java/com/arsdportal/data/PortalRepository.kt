package com.arsdportal.data

import com.arsdportal.core.CertificateProblemException
import com.arsdportal.core.RequestCancelledException
import com.arsdportal.core.SessionExpiredException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

/**
 * Coordinates authenticated portal syncing, public college website scraping,
 * cache TTLs, partial-failure resilience, and logout race protection.
 */
class PortalRepository(
    private val store: SecureStore,
    private val portal: PortalClient = PortalClient(),
    private val website: CollegeWebsiteClient = CollegeWebsiteClient()
) {

    private val syncMutex get() = sharedSyncMutex
    private val sessionEpoch get() = sharedSessionEpoch

    init {
        val saved = store.cookies
        if (saved.isNotBlank()) portal.restoreCookies(saved)
    }

    fun isSyncNeeded(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val snap = store.loadSnapshot() ?: return true
        if (snap.fetchedAt <= 0L) return true
        val age = nowMillis - snap.fetchedAt
        return age < 0L || age >= AUTO_SYNC_TTL_MS
    }

    /** Stops a login stuck on the network. Safe to call when nothing is running. */
    fun cancelSignIn() = portal.cancelLogin()

    suspend fun signIn(
        roll: String,
        name: String,
        password: String,
        onStage: (String) -> Unit = {}
    ): Snapshot =
        withContext(Dispatchers.IO) {
            syncMutex.withLock {
                portal.beginOperation()
                val epoch = sessionEpoch.get()
                onStage("Signing in to ARSD portal...")
                portal.login(roll, name, password)
                if (sessionEpoch.get() != epoch) throw SessionExpiredException()
                val snap = fetchSnapshot(onStage)
                if (sessionEpoch.get() != epoch) throw SessionExpiredException()
                store.roll = roll
                store.studentName = name
                if (store.rememberIdentity) {
                    store.lastRoll = roll
                    store.lastName = name
                }
                store.password = password
                store.cookies = portal.exportCookies()
                store.saveSnapshot(snap)
                snap
            }
        }

    /**
     * Refreshes portal records safely. Never overwrites existing valid cached data
     * if the network or portal fails, and aborts saving if user signed out mid-sync.
     */
    suspend fun refresh(force: Boolean = false, onStage: (String) -> Unit = {}): Snapshot? =
        withContext(Dispatchers.IO) {
            if (!store.hasLogin()) return@withContext null
            if (!force && !isSyncNeeded()) return@withContext store.loadSnapshot()

            syncMutex.withLock {
                portal.beginOperation()
                val epoch = sessionEpoch.get()
                if (!store.hasLogin()) return@withLock null
                val snap = try {
                    fetchSnapshot(onStage)
                } catch (e: SessionExpiredException) {
                    if (!store.hasLogin() || sessionEpoch.get() != epoch) throw e
                    onStage("Refreshing session...")
                    portal.login(store.roll, store.studentName, store.password)
                    if (sessionEpoch.get() != epoch) throw SessionExpiredException()
                    store.cookies = portal.exportCookies()
                    fetchSnapshot(onStage)
                }
                if (sessionEpoch.get() != epoch || !store.hasLogin()) {
                    throw SessionExpiredException()
                }
                store.cookies = portal.exportCookies()
                store.saveSnapshot(snap)
                snap
            }
        }

    private fun attendanceTypeLabel(option: String): String = when {
        option.contains("TE") && option.contains("TU") -> "theory and tutorial"
        option.contains("TE") -> "theory"
        option.contains("TU") -> "tutorial"
        option.contains("PE") -> "practical"
        else -> option.replace("'", "")
    }

    private fun cachedTeachers(): List<FacultyDirectory.Teacher> =
        store.teacherDirectory.lineSequence().mapNotNull { line ->
            val parts = line.split('\t')
            if (parts.size < 2 || parts[0].isBlank()) null
            else FacultyDirectory.Teacher(name = parts[0], code = parts[1])
        }.toList()

    private fun Throwable.rethrowCritical() {
        if (this is SessionExpiredException ||
            this is RequestCancelledException ||
            this is CancellationException ||
            this is CertificateProblemException
        ) throw this
    }

    private fun fetchSnapshot(onStage: (String) -> Unit = {}): Snapshot {
        val warnings = ArrayList<String>()
        val previous = store.loadSnapshot()

        onStage("Syncing student profile...")
        val profileDoc = portal.studentGet("STD_Basic_Details.aspx")
        // The mandatory details page holds the fields the basic details page does not: the Hindi
        // names, the mother's name, the parents' contacts and the correspondence address. It is
        // read best effort, so a page that refuses can never empty a record that is already there.
        val mandatoryProfile = runCatching {
            PortalParser.mandatoryDetails(portal.studentGet("Update_Mandatory_Basic_Details.aspx"))
        }.onFailure { it.rethrowCritical() }.getOrElse { Profile() }
        val parsedProfile = PortalParser.mergeProfile(
            PortalParser.profile(profileDoc),
            mandatoryProfile
        )
        val profile = if (parsedProfile.name.isBlank() && parsedProfile.collegeRoll.isBlank() && previous != null) {
            warnings.add("Student profile page returned empty details; kept saved profile.")
            previous.profile
        } else parsedProfile

        onStage("Syncing attendance records...")
        val attendanceRows = ArrayList<AttendanceRow>()
        val typeFigures = ArrayList<AttendanceTypeFigure>()
        val attLandingDoc = runCatching { portal.studentGet("Attendance_Report_Monthly.aspx") }
            .onFailure { it.rethrowCritical() }
            .getOrNull()
        val optionTypes = if (attLandingDoc != null) {
            PortalParser.attendanceTypeOptions(attLandingDoc)
        } else {
            listOf("'TE'", "'PE'", "'TU'")
        }
        var attSuccess = false
        val failedTypes = ArrayList<String>()
        for (opt in optionTypes) {
            val res = runCatching {
                val doc = try {
                    portal.studentPost(
                        "Attendance_Report_Monthly.aspx",
                        mapOf("ddlpapertype" to opt),
                        "btnsearch",
                        "Search Details",
                        initialDoc = attLandingDoc
                    )
                } catch (e: SessionExpiredException) {
                    throw e
                } catch (e: RequestCancelledException) {
                    throw e
                } catch (e: CancellationException) {
                    throw e
                } catch (e: CertificateProblemException) {
                    throw e
                } catch (_: Exception) {
                    portal.studentPost(
                        "Attendance_Report_Monthly.aspx",
                        mapOf("ddlpapertype" to opt),
                        "btnsearch",
                        "Search Details",
                        initialDoc = null
                    )
                }
                val rows = PortalParser.attendance(doc, fallbackType = opt.replace("'", ""))
                doc to rows
            }
            res.exceptionOrNull()?.rethrowCritical()
            res.onSuccess { (doc, rows) ->
                attSuccess = true
                attendanceRows.addAll(rows)
                val type = opt.replace("'", "")
                val hasRecordedClasses = rows.any { it.finalHeld > 0 || it.held > 0 }
                typeFigures.add(
                    AttendanceTypeFigure(
                        paperType = type,
                        label = PaperCategory.fromCode(type).label,
                        collegePercent = if (hasRecordedClasses) PortalParser.attendancePercentage(doc) else null,
                        hasRows = hasRecordedClasses
                    )
                )
            }
            if (res.isFailure) failedTypes.add(attendanceTypeLabel(opt))
        }
        val attendance = if (attSuccess) {
            // A partial read must never look whole: the totals below only cover the parts that
            // were actually read, so the app says which part is missing.
            if (failedTypes.isNotEmpty()) {
                warnings.add(
                    "Attendance for ${failedTypes.joinToString(", ")} could not be read, so the totals are incomplete."
                )
            }
            PortalParser.groupAttendance(attendanceRows)
        } else {
            warnings.add("Attendance page could not be refreshed.")
            previous?.attendance ?: emptyList()
        }

        val attendanceTypes = if (typeFigures.isNotEmpty()) {
            typeFigures.sortedByDescending { it.hasRows }.distinctBy { it.label }
        } else {
            previous?.attendanceTypes ?: emptyList()
        }

        onStage("Syncing IA & class test marks...")
        var iaConfirmStatus = previous?.iaConfirmStatus.orEmpty()
        var iaConfirmDate = previous?.iaConfirmDate.orEmpty()
        val marks = runCatching {
            val marksPage = portal.studentGet("Submit_Confirmation_Of_IA_Marks.aspx")
            val confirmation = PortalParser.iaConfirmation(marksPage)
            iaConfirmStatus = confirmation.first
            iaConfirmDate = confirmation.second
            PortalParser.marks(marksPage)
        }.getOrElse {
            it.rethrowCritical()
            warnings.add("Internal assessment marks could not be refreshed.")
            previous?.marks ?: emptyList()
        }

        val classTest = runCatching {
            PortalParser.classTest(portal.studentGet("CT_ASSI_CA_Marks_Details.aspx"))
        }.getOrElse {
            it.rethrowCritical()
            previous?.classTest ?: emptyList()
        }

        onStage("Syncing papers & mentor details...")

        val papersDocResult = runCatching {
            PortalParser.papers(portal.studentGet("PaperDetails.aspx"))
        }
        papersDocResult.exceptionOrNull()?.rethrowCritical()
        val facultyDocResult = runCatching {
            PortalParser.facultyDetails(portal.studentGet("Check_Student_Faculty_Details.aspx"))
        }
        facultyDocResult.exceptionOrNull()?.rethrowCritical()
        var papers = if (papersDocResult.isSuccess || facultyDocResult.isSuccess) {
            PortalParser.mergePapersAndFaculty(
                papersDocResult.getOrElse { emptyList() },
                facultyDocResult.getOrElse { emptyList() }
            )
        } else {
            warnings.add("Papers and faculty list could not be refreshed.")
            previous?.papers ?: emptyList()
        }

        // The timetable module carries the college's own staff list, and it is the only complete
        // one: the public site has no faculty directory at all. It is used to give every screen
        // the same spelling of a teacher's name. A failed fetch keeps the cached list.
        val teachers = runCatching {
            val directory = FacultyDirectory.parse(
                portal.studentGet("TeacherWiseTimeTableReport1.aspx")
            )
            if (directory.isNotEmpty()) {
                store.teacherDirectory = directory.joinToString("\n") { "${it.name}\t${it.code}" }
                store.teacherDirectoryAt = System.currentTimeMillis()
                directory
            } else {
                cachedTeachers()
            }
        }.getOrElse {
            it.rethrowCritical()
            cachedTeachers()
        }
        if (teachers.isNotEmpty()) {
            papers = papers.map { paper ->
                if (paper.faculty.isBlank() || paper.faculty.equals("Two teachers listed", true)) paper
                else paper.copy(faculty = FacultyDirectory.canonicalName(paper.faculty, teachers))
            }
        }

        val mentor = runCatching {
            PortalParser.mentor(portal.studentGet("Mentor_Details.aspx"))
        }.getOrElse {
            it.rethrowCritical()
            previous?.mentor ?: Mentor()
        }.let { resolved ->
            if (resolved.name.isBlank() || teachers.isEmpty()) resolved
            else resolved.copy(name = FacultyDirectory.canonicalName(resolved.name, teachers))
        }

        val tentative = runCatching {
            PortalParser.tentative(portal.studentGet("Std_Tentative_Exam_Form_New.aspx"))
        }.getOrElse {
            it.rethrowCritical()
            previous?.tentative ?: emptyList()
        }

        val portalLinks = runCatching {
            PortalParser.portalLinks(portal.studentGet("Home.aspx"))
        }.getOrElse {
            it.rethrowCritical()
            previous?.portalLinks ?: emptyList()
        }

        return Snapshot(
            profile = profile,
            attendance = attendance,
            marks = marks,
            papers = papers,
            fetchedAt = System.currentTimeMillis(),
            mentor = mentor,
            tentative = tentative,
            classTest = classTest,
            partialWarnings = warnings,
            portalLinks = portalLinks,
            iaConfirmStatus = iaConfirmStatus,
            iaConfirmDate = iaConfirmDate,
            attendanceTypes = attendanceTypes
        )
    }

    /**
     * Reads the student's SGPA and CGPA from the portal's result page.
     *
     * Posts back only the part and semester dropdowns, never the Save button, so this read can
     * never write a result on the student's behalf.
     */
    suspend fun fetchResults(part: String? = null): ResultEntry = withContext(Dispatchers.IO) {
        val epoch = sessionEpoch.get()
        syncMutex.withLock {
            portal.beginOperation()
            val first = portal.studentGet("STD_Result_Entry.aspx")
            val header = PortalParser.resultEntry(first)
            val targetPart = part.orEmpty().trim().ifBlank { header.part.trim() }
            if (targetPart.isBlank()) {
                return@withLock header.copy(fetchedAt = System.currentTimeMillis())
            }
            val partDoc = if (targetPart.equals(header.part.trim(), ignoreCase = true)) {
                first
            } else {
                portal.studentPostBack(
                    "STD_Result_Entry.aspx",
                    "ddlpart",
                    mapOf("ddlpart" to targetPart),
                    first
                )
            }
            val partState = PortalParser.resultEntry(partDoc)
            val semesters = ArrayList<ResultSemester>()
            var yearMaxCgpa = partState.maxCgpa
            var yearObtainedCgpa = partState.obtainedCgpa
            PortalParser.resultSemesterOptions(partDoc).forEach { semester ->
                val semDoc = portal.studentPostBack(
                    "STD_Result_Entry.aspx",
                    "ddlsem",
                    mapOf("ddlpart" to targetPart, "ddlsem" to semester),
                    partDoc
                )
                val parsed = PortalParser.resultEntry(semDoc)
                semesters.add(
                    ResultSemester(
                        semester = semester,
                        maxSgpa = parsed.maxSgpa,
                        obtainedSgpa = parsed.obtainedSgpa,
                        maxCgpa = parsed.maxCgpa,
                        obtainedCgpa = parsed.obtainedCgpa
                    )
                )
                if (yearMaxCgpa.isBlank() && parsed.maxCgpa.isNotBlank()) yearMaxCgpa = parsed.maxCgpa
                if (yearObtainedCgpa.isBlank() && parsed.obtainedCgpa.isNotBlank()) {
                    yearObtainedCgpa = parsed.obtainedCgpa
                }
            }
            if (sessionEpoch.get() != epoch || !store.hasLogin()) {
                throw SessionExpiredException()
            }
            store.cookies = portal.exportCookies()
            partState.copy(
                part = targetPart,
                semester = partState.semester,
                maxCgpa = yearMaxCgpa,
                obtainedCgpa = yearObtainedCgpa,
                semesters = semesters,
                fetchedAt = System.currentTimeMillis()
            )
        }
    }

    suspend fun fetchNotices(force: Boolean = false): Pair<List<CollegeNotice>, Long> =
        withContext(Dispatchers.IO) {
            val (cached, fetchedAt) = store.loadNotices()
            val age = System.currentTimeMillis() - fetchedAt
            val fresh = cached.isNotEmpty() && age in 0 until NOTICES_TTL_MS
            if (!force && fresh) return@withContext cached to fetchedAt

            coroutineScope {
                val collegeDef = async {
                    runCatching { website.fetchNotices() }
                        .onFailure { if (it is CancellationException || it is RequestCancelledException) throw it }
                }
                val duDef = async {
                    runCatching { website.fetchDuExamNotices() }
                        .onFailure { if (it is CancellationException || it is RequestCancelledException) throw it }
                }
                val collegeRes = collegeDef.await()
                val duRes = duDef.await()
                if (collegeRes.isFailure && duRes.isFailure && cached.isEmpty()) {
                    throw collegeRes.exceptionOrNull()
                        ?: duRes.exceptionOrNull()
                        ?: IllegalStateException("Unable to load notices.")
                }
                val merged = (collegeRes.getOrDefault(emptyList()) + duRes.getOrDefault(emptyList()))
                    .distinctBy { "${it.title.lowercase(Locale.US)}|${it.url}" }
                val now = System.currentTimeMillis()
                if (merged.isNotEmpty()) {
                    store.saveNotices(merged, now)
                    merged to now
                } else {
                    cached to fetchedAt
                }
            }
        }

    private fun isPublicFresh(key: String): Boolean {
        val at = store.publicCacheFetchedAt(key)
        if (at <= 0L) return false
        val age = System.currentTimeMillis() - at
        return age in 0 until PUBLIC_CACHE_TTL_MS
    }

    suspend fun fetchDepartmentTimetables(force: Boolean = false): List<DepartmentTimetableLink> =
        withContext(Dispatchers.IO) {
            val cached = store.loadDepartmentTimetables()
            val hasStaleGenericTitles = cached.any { it.title.equals("VIEW", ignoreCase = true) }
            if (!force && cached.isNotEmpty() && !hasStaleGenericTitles && isPublicFresh("dept_timetables")) {
                return@withContext cached
            }
            val attempt = runCatching { website.fetchDepartmentTimetables() }
            attempt.exceptionOrNull()?.let { if (it is CancellationException) throw it }
            val latest = attempt.getOrNull().orEmpty()
            if (latest.isNotEmpty()) {
                store.saveDepartmentTimetables(latest)
                store.markPublicCacheFetched("dept_timetables")
                latest
            } else cached
        }

    suspend fun fetchScholarships(force: Boolean = false): PublicFetch<ScholarshipInfo> =
        withContext(Dispatchers.IO) {
            val cached = store.loadScholarships()
            if (!force && cached.isNotEmpty() && isPublicFresh("scholarships")) {
                return@withContext PublicFetch(cached, PublicFetchOutcome.FromCache)
            }
            val attempt = runCatching { website.fetchScholarships() }
            attempt.exceptionOrNull()?.let { if (it is CancellationException) throw it }
            val latest = attempt.getOrNull().orEmpty()
            val decision = publicFetchDecision(latest, cached, attempt.isFailure)
            if (decision.outcome == PublicFetchOutcome.Refreshed) {
                store.saveScholarships(decision.items)
                store.markPublicCacheFetched("scholarships")
            }
            decision
        }

    suspend fun fetchCalendar(force: Boolean = false): PublicFetch<AcademicCalendarItem> =
        withContext(Dispatchers.IO) {
            val cached = store.loadCalendar()
            if (!force && cached.isNotEmpty() && isPublicFresh("calendar")) {
                return@withContext PublicFetch(cached, PublicFetchOutcome.FromCache)
            }
            val attempt = runCatching { website.fetchCalendar() }
            attempt.exceptionOrNull()?.let { if (it is CancellationException) throw it }
            val latest = attempt.getOrNull().orEmpty()
            val decision = publicFetchDecision(latest, cached, attempt.isFailure)
            if (decision.outcome == PublicFetchOutcome.Refreshed) {
                store.saveCalendar(decision.items)
                store.markPublicCacheFetched("calendar")
            }
            decision
        }

    suspend fun fetchEvents(force: Boolean = false): PublicFetch<CampusEventItem> =
        withContext(Dispatchers.IO) {
            val cached = store.loadEvents()
            if (!force && cached.isNotEmpty() && isPublicFresh("events")) {
                return@withContext PublicFetch(cached, PublicFetchOutcome.FromCache)
            }
            val attempt = runCatching { website.fetchEvents() }
            attempt.exceptionOrNull()?.let { if (it is CancellationException) throw it }
            val latest = attempt.getOrNull().orEmpty()
            val decision = publicFetchDecision(latest, cached, attempt.isFailure)
            if (decision.outcome == PublicFetchOutcome.Refreshed) {
                store.saveEvents(decision.items)
                store.markPublicCacheFetched("events")
            }
            decision
        }

    suspend fun fetchHelpDesk(force: Boolean = false): PublicFetch<HelpDeskContact> =
        withContext(Dispatchers.IO) {
            val cached = store.loadHelpDesk()
            if (!force && cached.isNotEmpty() && isPublicFresh("help_desk")) {
                return@withContext PublicFetch(cached, PublicFetchOutcome.FromCache)
            }
            val attempt = runCatching { website.fetchHelpDesk() }
            attempt.exceptionOrNull()?.let { if (it is CancellationException) throw it }
            val latest = attempt.getOrNull().orEmpty()
            val decision = publicFetchDecision(latest, cached, attempt.isFailure)
            if (decision.outcome == PublicFetchOutcome.Refreshed) {
                store.saveHelpDesk(decision.items)
                store.markPublicCacheFetched("help_desk")
            }
            decision
        }

    suspend fun fetchSyllabi(force: Boolean = false): PublicFetch<SyllabusItem> =
        withContext(Dispatchers.IO) {
            val cached = store.loadSyllabi()
            if (!force && cached.isNotEmpty() && isPublicFresh("syllabi")) {
                return@withContext PublicFetch(cached, PublicFetchOutcome.FromCache)
            }
            val attempt = runCatching { website.fetchSyllabi() }
            attempt.exceptionOrNull()?.let { if (it is CancellationException) throw it }
            val latest = attempt.getOrNull().orEmpty()
            val decision = publicFetchDecision(latest, cached, attempt.isFailure)
            if (decision.outcome == PublicFetchOutcome.Refreshed) {
                store.saveSyllabi(decision.items)
                store.markPublicCacheFetched("syllabi")
            }
            decision
        }

    suspend fun fetchSocieties(force: Boolean = false): PublicFetch<CollegeSocietyItem> =
        withContext(Dispatchers.IO) {
            val cached = store.loadSocieties()
            if (!force && cached.isNotEmpty() && isPublicFresh("societies")) {
                return@withContext PublicFetch(cached, PublicFetchOutcome.FromCache)
            }
            val attempt = runCatching { website.fetchSocieties() }
            attempt.exceptionOrNull()?.let { if (it is CancellationException) throw it }
            val latest = attempt.getOrNull().orEmpty()
            val decision = publicFetchDecision(latest, cached, attempt.isFailure)
            if (decision.outcome == PublicFetchOutcome.Refreshed) {
                store.saveSocieties(decision.items)
                store.markPublicCacheFetched("societies")
            }
            decision
        }

    suspend fun fetchDepartments(force: Boolean = false): PublicFetch<DepartmentInfo> =
        withContext(Dispatchers.IO) {
            val cached = store.loadDepartments()
            if (!force && cached.isNotEmpty() && isPublicFresh("departments")) {
                return@withContext PublicFetch(cached, PublicFetchOutcome.FromCache)
            }
            val attempt = runCatching { website.fetchDepartments() }
            attempt.exceptionOrNull()?.let { if (it is CancellationException) throw it }
            val latest = attempt.getOrNull().orEmpty()
            when {
                latest.isNotEmpty() -> {
                    store.saveDepartments(latest)
                    store.markPublicCacheFetched("departments")
                    PublicFetch(latest, PublicFetchOutcome.Refreshed)
                }
                // This page lists departments in its own HTML, so a fetch that succeeds and finds
                // none means the page was not understood, not that the college has no departments.
                // Saying "nothing listed" here would be a claim the app cannot back.
                else -> PublicFetch(cached, PublicFetchOutcome.Failed)
            }
        }

    suspend fun searchStudyNotes(query: String): List<StudyNoteItem> =
        website.searchStudyNotes(query)

    suspend fun resolveStudyNotePdf(detailUrl: String): String? =
        website.resolveStudyNotePdf(detailUrl)

    /** Question papers for this student from the library that actually carries them. */
    suspend fun fetchPyqPapers(
        courseName: String,
        paperNames: List<String>,
        semester: Int
    ): CollegeWebsiteClient.PyqResult = website.fetchPyqPapers(courseName, paperNames, semester)

    suspend fun fetchLatestDuQBank(): List<QuestionPaperItem> =
        website.fetchLatestDuQBank()

    suspend fun resolveQBankPdf(detailUrl: String): String? =
        website.resolveQBankPdf(detailUrl)

    suspend fun fetchArticleDetail(url: String): ArticleDetail =
        website.fetchArticleDetail(url)

    suspend fun downloadBytes(
        url: String,
        maxBytes: Int = 15_000_000,
        bypassCache: Boolean = false
    ): ByteArray? = withContext(Dispatchers.IO) {
        val cached = if (!bypassCache) store.loadCachedDocBytes(url) else null
        if (cached != null) return@withContext cached
        val fresh = runCatching { website.downloadBytes(url, maxBytes) }
            .onFailure { if (it is CancellationException || it is RequestCancelledException) throw it }
            .getOrNull()
        if (fresh != null) {
            store.saveCachedDocBytes(url, fresh)
            fresh
        } else {
            store.loadCachedDocBytes(url)
        }
    }

    fun activeCookies(): String = store.cookies

    suspend fun clearAuthOnly() {
        sessionEpoch.incrementAndGet()
        withContext(Dispatchers.IO) {
            portal.clearSession()
            store.clearAuthOnly()
        }
    }

    fun beginSignOutSession() {
        sessionEpoch.incrementAndGet()
        portal.cancelLogin()
    }

    suspend fun signOut() {
        // Bump epoch and wipe local credentials FIRST so logout never blocks on a hanging network call.
        sessionEpoch.incrementAndGet()
        portal.cancelLogin()
        withContext(Dispatchers.IO) {
            val savedCookies = store.cookies
            store.clearAccountData()
            runCatching {
                android.webkit.CookieManager.getInstance().removeAllCookies(null)
                android.webkit.CookieManager.getInstance().flush()
            }
            portal.clearSession()
            if (savedCookies.isNotBlank()) {
                // Best-effort remote logout runs detached so slow/hanging sockets never stall sign-out.
                CoroutineScope(Dispatchers.IO).launch {
                    withTimeoutOrNull(3_000L) {
                        val tempPortal = PortalClient()
                        tempPortal.restoreCookies(savedCookies)
                        tempPortal.signOutBestEffort()
                    }
                }
            }
        }
    }

    companion object {
        const val AUTO_SYNC_TTL_MS = 6 * 60 * 60 * 1000L
        const val NOTICES_TTL_MS = 60 * 60 * 1000L
        const val PUBLIC_CACHE_TTL_MS = 6 * 60 * 60 * 1000L
        private val sharedSyncMutex = Mutex()
        private val sharedSessionEpoch = AtomicLong(1L)
    }
}
