package com.arsdportal.data

import com.arsdportal.core.RequestCancelledException
import com.arsdportal.core.SessionExpiredException
import com.arsdportal.core.formatPercent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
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
/** The combined Theory + Tutorial dropdown value the college's attendance page documents. */
private const val COMBINED_THEORY_TUTORIAL = "'TE','TU'"

/** Practical, asked for on its own only when the combined pass brought none. */
private const val PRACTICAL_ONLY = "'PE'"

/** One attendance request, what it parsed, and the college's own overall percentage if printed. */
private class AttendancePass(
    val option: String,
    val report: PortalParser.ParseReport<AttendanceRow>,
    val college: PortalParser.CollegeTotals?
)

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
            portal.beginOperation()
            syncMutex.withLock {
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

            portal.beginOperation()
            syncMutex.withLock {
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

    /**
     * One sentence when the college's own total and the app's sum disagree, and nothing when
     * they agree or when the page did not print a total. The college's figure is the one it will
     * act on, so the sentence says that rather than leaving the student to pick.
     */
    private fun attendanceTotalMismatch(
        pass: AttendancePass?,
        grouped: List<PaperAttendance>
    ): String? {
        if (pass == null) return null
        val appHeld = grouped.sumOf { it.effectiveHeld }
        val appAttended = grouped.sumOf { it.effectiveAttended }
        if (appHeld <= 0) return null
        val appPercent = appAttended * 100.0 / appHeld
        val collegeHeld = pass.college?.held
        val collegeAttended = pass.college?.attended
        val collegePercent = pass.college?.percent
        return when {
            collegeHeld != null && collegeAttended != null -> {
                if (collegeHeld == appHeld && collegeAttended == appAttended) return null
                val college = collegePercent?.let { " (${formatPercent(it)})" }.orEmpty()
                "The college's own total reads $collegeHeld held and $collegeAttended attended$college. " +
                    "Your subjects add up to $appHeld held and $appAttended attended. " +
                    "The college's figures are the ones it will act on."
            }
            collegePercent != null -> {
                if (kotlin.math.abs(collegePercent - appPercent) < 0.05) return null
                "The college's own total reads ${formatPercent(collegePercent)}. " +
                    "Your subjects add up to ${formatPercent(appPercent)}. " +
                    "The college's figure is the one it will act on."
            }
            else -> null
        }
    }

    private fun attendanceTypeLabel(option: String): String = when {
        option.contains("TE") && option.contains("TU") -> "theory and tutorial"
        option.contains("TE") -> "theory"
        option.contains("TU") -> "tutorial"
        option.contains("PE") -> "practical"
        else -> option.replace("'", "")
    }

    /** "a" / "a and b" / "a, b and c", so a warning reads as a sentence. */
    private fun joinNames(items: Collection<String>): String = when (items.size) {
        0 -> ""
        1 -> items[0]
        2 -> "${items.first()} and ${items.last()}"
        else -> items.dropLast(1).joinToString(", ") + " and " + items.last()
    }

    private fun cachedTeachers(): List<FacultyDirectory.Teacher> =
        store.teacherDirectory.lineSequence().mapNotNull { line ->
            val parts = line.split('\t')
            if (parts.size < 2 || parts[0].isBlank()) null
            else FacultyDirectory.Teacher(name = parts[0], code = parts[1])
        }.toList()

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
        }.getOrElse { Profile() }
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
        val attLandingDoc = runCatching { portal.studentGet("Attendance_Report_Monthly.aspx") }.getOrNull()
        val optionTypes = if (attLandingDoc != null) {
            PortalParser.attendanceTypeOptions(attLandingDoc)
        } else {
            listOf("'TE'", "'PE'", "'TU'")
        }
        var attSuccess = false
        val failedTypes = ArrayList<String>()
        // Headings the attendance page did not have. Collected across the paper-type passes so
        // the screen is told once, not once per type.
        val missingAttendanceColumns = LinkedHashSet<String>()
        var attendanceTableMissing = false

        fun readPass(opt: String, recordFailure: Boolean = true): AttendancePass? {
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
                } catch (_: Exception) {
                    portal.studentPost(
                        "Attendance_Report_Monthly.aspx",
                        mapOf("ddlpapertype" to opt),
                        "btnsearch",
                        "Search Details",
                        initialDoc = null
                    )
                }
                val report = PortalParser.attendanceReport(doc, fallbackType = opt.replace("'", ""))
                AttendancePass(opt, report, PortalParser.collegeAttendanceTotals(doc))
            }
            val err = res.exceptionOrNull()
            if (err is SessionExpiredException) throw err
            if (err is RequestCancelledException) throw err
            if (err is CancellationException) throw err
            res.onSuccess { pass ->
                attSuccess = true
                // The parser decides whether these rows can be added as they are or have to be
                // merged: a page that prints its own paper types sends distinct rows, and a page
                // that does not sends the same papers again under the pass's label.
                val merged = PortalParser.addAttendanceRows(attendanceRows.toList(), pass.report)
                attendanceRows.clear()
                attendanceRows.addAll(merged)
                if (pass.report.tableMissing) attendanceTableMissing = true
                missingAttendanceColumns.addAll(pass.report.missingColumns)
            }
            if (res.isFailure && recordFailure) failedTypes.add(attendanceTypeLabel(opt))
            return res.getOrNull()
        }

        // Theory and Tutorial come back in one request, because the college's own dropdown takes
        // a combined value and answers with both in one grid. Practical is a second request, and
        // only when the first pass did not already bring a practical row: asking again for rows
        // the page just sent only doubles the wait.
        val bothOption = PortalParser.attendanceBothOption(attLandingDoc) ?: COMBINED_THEORY_TUTORIAL
        val passes = ArrayList<AttendancePass>()
        val combinedPass = readPass(bothOption, recordFailure = false)
        if (combinedPass != null && combinedPass.report.noRecord) {
            // The page said it has no record for this sign-in. That is the answer: asking three
            // more paper types for the same nothing only makes the sync slower, and a warning
            // strip would report a fault that did not happen.
            passes.add(combinedPass)
        } else if (combinedPass != null && combinedPass.report.rows.isNotEmpty()) {
            passes.add(combinedPass)
            val sawPractical = combinedPass.report.rows.any {
                PaperCategory.fromCode(it.paperType) == PaperCategory.PRACTICAL
            }
            if (!sawPractical) readPass(PRACTICAL_ONLY)?.let { passes.add(it) }
        } else {
            // The combined value brought nothing back this time (a refused post, or a page that
            // only answers one paper type at a time). Read one type per request instead of
            // showing an empty record: slower, but the record is the point.
            optionTypes.filter { it != bothOption }.forEach { opt ->
                readPass(opt)?.let { passes.add(it) }
            }
        }
        // The college's totals are the whole term's and do not change with the paper type: the
        // captured page returns 168, 123 and 73.21 for Theory, Tutorial, Practical and the
        // combined option alike. So any pass that read the page carries the record's total, and
        // the comparison is guarded instead on whether the app's own sum is whole (below).
        val totalsPass = passes.firstOrNull { it.college != null }
        val attendance = if (attSuccess) {
            // A partial read must never look whole: the totals below only cover the parts that
            // were actually read, so the app says which part is missing.
            if (failedTypes.isNotEmpty()) {
                warnings.add(
                    "Attendance for ${failedTypes.joinToString(", ")} could not be read, so the totals are incomplete."
                )
            }
            // A heading the page no longer carries used to read as zero, which looks exactly
            // like a student who has not attended anything. Say which heading is missing.
            if (attendanceTableMissing) {
                warnings.add(
                    "The attendance page had no attendance table on it this time, so no attendance is shown."
                )
            }
            if (missingAttendanceColumns.isNotEmpty()) {
                warnings.add(
                    "The attendance page has no column for ${joinNames(missingAttendanceColumns)}, so those numbers show as zero. A heading on the page may have been renamed."
                )
            }
            val grouped = PortalParser.groupAttendance(attendanceRows)
            // "No record found" on a page that answered before is a page that returned nothing
            // this time, not a student whose attendance was erased. The saved record stays and
            // the strip says what happened, because an emptied screen looks like a real answer.
            val noRecordThisTime = grouped.isEmpty() && passes.any { it.report.noRecord }
            val keptRecord = previous?.attendance.orEmpty()
            // The college prints its own overall total on the same page. When it disagrees with
            // what the subjects add up to, one strip says so: two numbers that quietly mean
            // different things are worse than one that admits it is out. A partial read is not a
            // disagreement, so a failed pass silences the comparison rather than explaining a
            // gap in the app's sum.
            if (noRecordThisTime) {
                if (keptRecord.isNotEmpty()) {
                    warnings.add(
                        "The college returned no attendance this time, so the record saved from the last read is shown."
                    )
                }
                keptRecord
            } else {
                if (failedTypes.isEmpty() && !attendanceTableMissing) {
                    attendanceTotalMismatch(totalsPass, grouped)?.let { warnings.add(it) }
                }
                grouped
            }
        } else {
            warnings.add("Attendance page could not be refreshed.")
            previous?.attendance ?: emptyList()
        }

        onStage("Syncing IA & class test marks...")
        var iaConfirmStatus = previous?.iaConfirmStatus.orEmpty()
        var iaConfirmDate = previous?.iaConfirmDate.orEmpty()
        val marks = runCatching {
            val marksPage = portal.studentGet("Submit_Confirmation_Of_IA_Marks.aspx")
            val confirmation = PortalParser.iaConfirmation(marksPage)
            iaConfirmStatus = confirmation.first
            iaConfirmDate = confirmation.second
            val report = PortalParser.marksReport(marksPage)
            if (report.tableMissing) {
                warnings.add("The marks page had no marks table on it this time, so no marks are shown.")
            }
            if (report.missingColumns.isNotEmpty()) {
                warnings.add(
                    "The marks page has no column for ${joinNames(report.missingColumns)}, so those marks are blank. A heading on the page may have been renamed."
                )
            }
            report.rows
        }.getOrElse {
            if (it is SessionExpiredException) throw it
            warnings.add("Internal assessment marks could not be refreshed.")
            previous?.marks ?: emptyList()
        }

        val classTest = runCatching {
            PortalParser.classTest(portal.studentGet("CT_ASSI_CA_Marks_Details.aspx"))
        }.getOrElse {
            if (it is SessionExpiredException) throw it
            previous?.classTest ?: emptyList()
        }

        onStage("Syncing papers & mentor details...")

        val papersDocResult = runCatching {
            PortalParser.papers(portal.studentGet("PaperDetails.aspx"))
        }
        if (papersDocResult.exceptionOrNull() is SessionExpiredException) {
            throw papersDocResult.exceptionOrNull()!!
        }
        val facultyDocResult = runCatching {
            PortalParser.facultyDetails(portal.studentGet("Check_Student_Faculty_Details.aspx"))
        }
        if (facultyDocResult.exceptionOrNull() is SessionExpiredException) {
            throw facultyDocResult.exceptionOrNull()!!
        }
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
            if (it is SessionExpiredException) throw it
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
            if (it is SessionExpiredException) throw it
            previous?.mentor ?: Mentor()
        }.let { resolved ->
            if (resolved.name.isBlank() || teachers.isEmpty()) resolved
            else resolved.copy(name = FacultyDirectory.canonicalName(resolved.name, teachers))
        }

        val tentative = runCatching {
            PortalParser.tentative(portal.studentGet("Std_Tentative_Exam_Form_New.aspx"))
        }.getOrElse {
            if (it is SessionExpiredException) throw it
            previous?.tentative ?: emptyList()
        }

        val portalLinks = runCatching {
            PortalParser.portalLinks(portal.studentGet("Home.aspx"))
        }.getOrElse {
            if (it is SessionExpiredException) throw it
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
            iaConfirmDate = iaConfirmDate
        )
    }

    suspend fun fetchNotices(force: Boolean = false): Pair<List<CollegeNotice>, Long> =
        withContext(Dispatchers.IO) {
            val (cached, fetchedAt) = store.loadNotices()
            val age = System.currentTimeMillis() - fetchedAt
            val fresh = cached.isNotEmpty() && age in 0 until NOTICES_TTL_MS
            if (!force && fresh) return@withContext cached to fetchedAt

            coroutineScope {
                val collegeDef = async { runCatching { website.fetchNotices() } }
                val duDef = async { runCatching { website.fetchDuExamNotices() } }
                val collegeRes = collegeDef.await()
                val duRes = duDef.await()
                if (collegeRes.isFailure && duRes.isFailure && cached.isEmpty()) {
                    throw collegeRes.exceptionOrNull()
                        ?: duRes.exceptionOrNull()
                        ?: IllegalStateException("Unable to load notices.")
                }
                val answered = collegeRes.getOrDefault(emptyList()) + duRes.getOrDefault(emptyList())
                val now = System.currentTimeMillis()
                // Each of the three lists is replaced only by its own answer. The college's page
                // being down for an hour used to empty the college's notices off the phone, because
                // the university's two lists still answered and were saved over the whole cache.
                val merged = mergeNotices(answered, cached)
                if (answered.isNotEmpty()) {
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
            val latest = runCatching { website.fetchDepartmentTimetables() }.getOrElse { emptyList() }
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
            if (decision.outcome != PublicFetchOutcome.Refreshed) {
                return@withContext decision
            }
            // The three pages are fetched together, so one of them failing is invisible in the
            // combined answer: the other two come back, the read looks successful, and saving it
            // would drop the failed page's papers out of Study until it answered again. Each page
            // replaces only its own items.
            val merged = mergeSyllabi(latest, cached)
            store.saveSyllabi(merged)
            store.markPublicCacheFetched("syllabi")
            PublicFetch(merged, PublicFetchOutcome.Refreshed)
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
        val fresh = website.downloadBytes(url, maxBytes)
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
            if (savedCookies.isNotBlank()) {
                withTimeoutOrNull(3_000L) {
                    val tempPortal = PortalClient()
                    tempPortal.restoreCookies(savedCookies)
                    tempPortal.signOutBestEffort()
                }
            }
            portal.clearSession()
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

/**
 * The saved list, with each of its three sources replaced only by a fresh answer from that
 * source. A source that failed, or that answered with nothing the app could read, keeps what
 * is already on the phone: a page the app could not understand and a page with nothing on it
 * look identical from here, and only one of them means the college posted nothing.
 */
/**
 * The syllabi cache, with each of its three pages replaced only by its own answer.
 *
 * The undergraduate, postgraduate and UGCF pages are fetched together and share one cache. A
 * failure in one of them was invisible in the combined answer: the other two came back, the read
 * counted as successful, and the combined list replaced the whole cache - so the page that did not
 * answer lost its papers until it answered again. Each page's items now replace only that page's.
 */
internal fun mergeSyllabi(
    fresh: List<SyllabusItem>,
    cached: List<SyllabusItem>
): List<SyllabusItem> {
    fun pageOf(s: SyllabusItem): String = s.course.trim().uppercase(Locale.US)
    val freshGroups = fresh.groupBy(::pageOf)
    val cachedGroups = cached.groupBy(::pageOf)
    // The pages keep the order the cache already had, and a page seen for the first time is added
    // after them, so a refresh does not reshuffle the list a student is reading.
    val pages = LinkedHashSet<String>()
    pages.addAll(cachedGroups.keys)
    pages.addAll(freshGroups.keys)
    val merged = ArrayList<SyllabusItem>(fresh.size + cached.size)
    for (page in pages) {
        val answered = freshGroups[page].orEmpty()
        merged.addAll(if (answered.isNotEmpty()) answered else cachedGroups[page].orEmpty())
    }
    return merged.distinctBy { it.url }
}

internal fun mergeNotices(
    fresh: List<CollegeNotice>,
    cached: List<CollegeNotice>
): List<CollegeNotice> {
    fun groupOf(n: CollegeNotice): String = when (n.category) {
        NoticeCategory.DU_EXAMS -> "du_exams"
        NoticeCategory.DU_RESULTS -> "du_results"
        else -> "college"
    }
    val freshGroups = fresh.groupBy(::groupOf)
    val cachedGroups = cached.groupBy(::groupOf)
    val merged = ArrayList<CollegeNotice>(fresh.size + cached.size)
    for (group in listOf("college", "du_exams", "du_results")) {
        val answered = freshGroups[group].orEmpty()
        merged.addAll(if (answered.isNotEmpty()) answered else cachedGroups[group].orEmpty())
    }
    return merged.distinctBy { "${it.title.lowercase(Locale.US)}|${it.url}" }
}
