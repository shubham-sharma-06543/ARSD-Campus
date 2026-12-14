package com.arsdportal

import android.Manifest
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import android.app.PendingIntent
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import com.arsdportal.R
import androidx.lifecycle.viewModelScope
import com.arsdportal.core.LoginFailedException
import com.arsdportal.core.NetworkClient
import com.arsdportal.core.NetworkUnavailableException
import com.arsdportal.core.PortalUnavailableException
import com.arsdportal.core.RequestCancelledException
import com.arsdportal.core.SessionExpiredException
import com.arsdportal.data.AcademicCalendarItem
import com.arsdportal.data.AppUpdateUiState
import com.arsdportal.data.AppUpdater
import com.arsdportal.data.ArticleDetail
import com.arsdportal.data.AttendancePlanner
import com.arsdportal.data.AutoTimetableResult
import com.arsdportal.data.CampusEventItem
import com.arsdportal.data.ChangelogNotes
import com.arsdportal.data.ClassSlot
import com.arsdportal.data.CollegeNotice
import com.arsdportal.data.CollegeSocietyItem
import com.arsdportal.data.CollegeWebsiteClient
import com.arsdportal.data.CourseTimetableEngine
import com.arsdportal.data.DataFreshness
import com.arsdportal.data.DepartmentInfo
import com.arsdportal.data.DepartmentTimetableLink
import com.arsdportal.data.DocumentKind
import com.arsdportal.data.ExamResult
import com.arsdportal.data.ExamsRepository
import com.arsdportal.data.HelpDeskContact
import com.arsdportal.data.InAppDocument
import com.arsdportal.data.LegalContent
import com.arsdportal.data.NoticeCategory
import com.arsdportal.data.PdfExporter
import com.arsdportal.data.PortalRepository
import com.arsdportal.data.PyqSource
import com.arsdportal.data.QuestionPaperItem
import com.arsdportal.data.ScholarshipInfo
import com.arsdportal.data.SecureStore
import com.arsdportal.data.ShortageNotifier
import com.arsdportal.data.Snapshot
import com.arsdportal.data.StudyNoteItem
import com.arsdportal.data.SyllabusItem
import com.arsdportal.data.ThemeMode
import com.arsdportal.data.TimetableCodec
import com.arsdportal.data.UpdateCheckResult
import com.arsdportal.notifications.ArsdAlerts
import com.arsdportal.widget.AttendanceWidget
import com.arsdportal.widget.NextClassWidget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

enum class PrimaryTab(val label: String) {
    HOME("Home"),
    ATTENDANCE("Attendance"),
    ACADEMICS("Academics"),
    NOTICES("Notices"),
    PROFILE("Profile")
}

enum class AcademicsTab(val label: String) {
    TIMETABLE("Timetable"),
    AUTO_TIMETABLE("Auto (Beta)"),
    MARKS("Marks"),
    PAPERS("Papers & Faculty"),
    SYLLABI("Syllabus"),
    STUDY("Notes & PYQs"),
    EXAMS("Exams")
}

sealed interface AppRoute {
    val parentTab: PrimaryTab
    val title: String

    data object Home : AppRoute {
        override val parentTab = PrimaryTab.HOME
        override val title = "Home"
    }
    data object Attendance : AppRoute {
        override val parentTab = PrimaryTab.ATTENDANCE
        override val title = "Attendance"
    }
    data class SubjectDetail(val paperId: String) : AppRoute {
        override val parentTab = PrimaryTab.ATTENDANCE
        override val title = "Subject attendance"
    }
    data class Academics(val tab: AcademicsTab = AcademicsTab.TIMETABLE) : AppRoute {
        override val parentTab = PrimaryTab.ACADEMICS
        override val title = "Academics"
    }
    data object Notices : AppRoute {
        override val parentTab = PrimaryTab.NOTICES
        override val title = "Notices"
    }
    data object Profile : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Profile"
    }
    data object Settings : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Settings"
    }
    data object CampusLinks : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Campus services"
    }
    data object HelpDesk : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "College help desk"
    }
    data object Scholarships : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Scholarships & awards"
    }
    data object StudentGuide : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Student guide & FAQs"
    }
    data object AcademicCalendar : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Academic calendar"
    }
    data object Societies : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Societies & clubs"
    }
    data object About : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "About ARSD Campus"
    }
    data class DocumentViewer(
        val document: InAppDocument,
        override val parentTab: PrimaryTab = PrimaryTab.NOTICES
    ) : AppRoute {
        override val title = document.title.ifBlank { "Document viewer" }
    }
    data class WebPortal(
        override val title: String,
        val url: String,
        val authenticatedPortal: Boolean = false,
        override val parentTab: PrimaryTab = PrimaryTab.PROFILE
    ) : AppRoute
}

data class AppUiState(
    val onboardingComplete: Boolean = false,
    val showFirstLoginWelcome: Boolean = false,
    val signedIn: Boolean = false,
    val loginBusy: Boolean = false,
    val loginStage: String? = null,
    val loginError: String? = null,
    val savedRoll: String = "",
    val savedName: String = "",
    val rememberIdentity: Boolean = true,
    val unlocked: Boolean = true,
    /** The saved record is readable, but there are no credentials to refresh it. */
    val needsReauth: Boolean = false,
    val biometricLock: Boolean = false,
    val biometricAvailable: Boolean = false,
    val lockMessage: String? = null,
    val snapshot: Snapshot? = null,
    val syncing: Boolean = false,
    val syncStage: String? = null,
    val freshness: DataFreshness = DataFreshness.NEVER,
    val syncError: String? = null,
    val sessionExpired: Boolean = false,
    val isOffline: Boolean = false,
    val backStack: List<AppRoute> = listOf(AppRoute.Home),
    val academicsTab: AcademicsTab = AcademicsTab.MARKS,
    val classes: List<ClassSlot> = emptyList(),
    val deptTimetables: List<DepartmentTimetableLink> = emptyList(),
    val deptTimetablesLoading: Boolean = false,
    val deptTimetablesError: String? = null,
    val autoTimetable: AutoTimetableResult? = null,
    val autoTimetableLoading: Boolean = false,
    val autoTimetableError: String? = null,
    val autoTimetableCourseOverride: String = "",
    val autoTimetableSemOverride: Int? = null,
    val autoTimetableSectionOverride: String = "",
    val syllabi: List<SyllabusItem> = emptyList(),
    val syllabiLoading: Boolean = false,
    val societies: List<CollegeSocietyItem> = emptyList(),
    val societiesLoading: Boolean = false,
    val departments: List<DepartmentInfo> = emptyList(),
    val departmentsLoading: Boolean = false,
    /** True once a department lookup has actually run, so an empty list can be explained. */
    val departmentsFetched: Boolean = false,
    val studyNotes: List<StudyNoteItem> = emptyList(),
    val studyQuery: String = "",
    val studyNotesLoading: Boolean = false,
    val qbankItems: List<QuestionPaperItem> = emptyList(),
    /** Previous year papers that belong to this student's own papers. */
    val pyqPapers: List<PyqSource.Paper> = emptyList(),
    val pyqLoading: Boolean = false,
    val pyqMessage: String? = null,
    val pyqCourseLabel: String = "",
    val qbankLoading: Boolean = false,
    val scholarships: List<ScholarshipInfo> = emptyList(),
    val scholarshipsLoading: Boolean = false,
    val calendarItems: List<AcademicCalendarItem> = emptyList(),
    val calendarLoading: Boolean = false,
    val events: List<CampusEventItem> = emptyList(),
    val eventsLoading: Boolean = false,
    val helpDeskContacts: List<HelpDeskContact> = emptyList(),
    val helpDeskLoading: Boolean = false,
    val exams: ExamResult? = null,
    val examBusy: Boolean = false,
    val examProblem: String? = null,
    val notices: List<CollegeNotice> = emptyList(),
    val newNoticeIds: Set<String> = emptySet(),
    val noticesFetchedAt: Long = 0L,
    val noticesLoading: Boolean = false,
    val noticesError: String? = null,
    val noticeQuery: String = "",
    val noticeCategory: NoticeCategory = NoticeCategory.ALL,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val highContrast: Boolean = false,
    val alertsEnabled: Boolean = true,
    val targetAttendancePercent: Int = 67,
    val transientMessage: String? = null,
    val updateState: AppUpdateUiState = AppUpdateUiState(),
    /** What the running version changed, and the few before it, from the app's own list. */
    val whatsNew: List<ChangelogNotes.Entry> = emptyList()
) {
    val currentRoute: AppRoute get() = backStack.lastOrNull() ?: AppRoute.Home
    val isSecondaryRoute: Boolean
        get() = when (currentRoute) {
            is AppRoute.SubjectDetail, AppRoute.Settings, AppRoute.CampusLinks,
            AppRoute.HelpDesk, AppRoute.Scholarships, AppRoute.StudentGuide,
            AppRoute.AcademicCalendar, AppRoute.Societies, AppRoute.About,
            is AppRoute.DocumentViewer, is AppRoute.WebPortal -> true
            else -> false
        }
}

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val store = SecureStore(app)
    private val repo = PortalRepository(store)
    private var loginJob: Job? = null
    private var syncJob: Job? = null
    private var examJob: Job? = null
    private var autoTimetableJob: Job? = null
    private var noticeJob: Job? = null
    private var updateCheckJob: Job? = null
    private var updateDownloadJob: Job? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private val biometricAvailable: Boolean = checkBiometricSupport(app)
    private val initialSnap = store.loadSnapshot()
    private val initialNotices = store.loadNotices()
    // A stored record is enough to open the app. When the portal session has expired the
    // password is gone, and treating that as "not signed in" used to hide a perfectly
    // good saved record behind the login screen.
    private val initialSignedIn = store.hasLogin() || store.loadSnapshot() != null
    private val effectiveLock = store.biometricLock && biometricAvailable && initialSignedIn

    private val _state = MutableStateFlow(
        AppUiState(
            onboardingComplete = (store.disclaimerAccepted && store.acceptedDisclaimerVersion >= LegalContent.CURRENT_LEGAL_VERSION) || initialSignedIn,
            signedIn = initialSignedIn,
            savedRoll = if (store.rememberIdentity) store.lastRoll else "",
            savedName = if (store.rememberIdentity) store.lastName else "",
            rememberIdentity = store.rememberIdentity,
            unlocked = !effectiveLock,
            // Opening on a saved record is the point: the record stays on screen and the
            // sign-in prompt appears only when the student asks to refresh.
            needsReauth = false,
            biometricLock = effectiveLock,
            biometricAvailable = biometricAvailable,
            snapshot = initialSnap,
            freshness = if (initialSnap != null && initialSnap.fetchedAt > 0L) DataFreshness.CACHED else DataFreshness.NEVER,
            isOffline = !NetworkClient.isOnline(app),
            classes = TimetableCodec.decodeJson(store.timetableJson),
            deptTimetables = store.loadDepartmentTimetables(),
            autoTimetable = store.loadAutoTimetable(),
            syllabi = store.loadSyllabi(),
            societies = store.loadSocieties(),
            departments = store.loadDepartments(),
            scholarships = store.loadScholarships(),
            calendarItems = store.loadCalendar(),
            events = store.loadEvents(),
            helpDeskContacts = store.loadHelpDesk(),
            exams = store.loadExams(),
            notices = initialNotices.first,
            noticesFetchedAt = initialNotices.second,
            themeMode = store.themeMode,
            highContrast = store.highContrast,
            alertsEnabled = store.shortageAlerts,
            targetAttendancePercent = store.targetAttendancePercent,
            whatsNew = ChangelogNotes.installed(app, BuildConfig.VERSION_NAME),
            updateState = AppUpdateUiState(
                checkedAtMillis = store.lastUpdateCheckAt,
                dismissedBannerTag = store.dismissedUpdateTag
            )
        )
    )
    val state: StateFlow<AppUiState> = _state

    init {
        ExamsRepository.init(app)
        if (store.biometricLock && !biometricAvailable) {
            store.biometricLock = false
        }
        if (initialSignedIn) {
            // The advertised daily check, scheduled once and kept across launches.
            com.arsdportal.work.AttendanceCheckScheduler.schedule(app)
            // His twelve hour sync, which keeps the widgets and reminders fresh while the app is shut.
            com.arsdportal.notifications.ArsdSyncWorker.schedule(app)
            refreshIfStale()
            loadExams(force = false)
            loadSyllabi(force = false)
            loadDepartmentTimetables(force = false)
            if (initialSnap != null && NetworkClient.isOnline(app)) {
                loadDuQBank()
                searchStudyNotes(defaultStudyQuery())
            }
        }
        loadNotices(force = false)
        loadEvents(force = false)
        checkForUpdates(manual = false)
        // A light check while the app is in use, so a new version is noticed without a
        // restart. It never blocks the screen and stops with the process.
        viewModelScope.launch {
            while (true) {
                delay(20 * 60_000L)
                checkForUpdates(manual = false)
            }
        }
        registerConnectivityObserver(app)
    }

    private fun registerConnectivityObserver(context: Context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                val wasOffline = _state.value.isOffline
                _state.value = _state.value.copy(isOffline = false)
                if (wasOffline) {
                    if (_state.value.signedIn && !_state.value.sessionExpired) refreshIfStale()
                    if (_state.value.notices.isEmpty()) loadNotices(force = false)
                    if (_state.value.exams == null) loadExams(force = false)
                }
            }

            override fun onLost(network: Network) {
                _state.value = _state.value.copy(isOffline = !NetworkClient.isOnline(getApplication()))
            }
        }
        val registered = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                cm.registerDefaultNetworkCallback(cb)
            } else {
                val req = NetworkRequest.Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build()
                cm.registerNetworkCallback(req, cb)
            }
            true
        }.getOrDefault(false)
        if (registered) {
            networkCallback = cb
        }
    }

    override fun onCleared() {
        super.onCleared()
        val cb = networkCallback ?: return
        val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        runCatching { cm.unregisterNetworkCallback(cb) }
        networkCallback = null
    }

    private fun checkBiometricSupport(context: Context): Boolean {
        return runCatching {
            val manager = BiometricManager.from(context)
            val authenticators = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            } else {
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            }
            manager.canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
        }.getOrDefault(false)
    }

    // ---- Navigation ----

    fun selectPrimaryTab(tab: PrimaryTab) {
        val root: AppRoute = when (tab) {
            PrimaryTab.HOME -> AppRoute.Home
            PrimaryTab.ATTENDANCE -> AppRoute.Attendance
            PrimaryTab.ACADEMICS -> AppRoute.Academics(_state.value.academicsTab)
            PrimaryTab.NOTICES -> AppRoute.Notices
            PrimaryTab.PROFILE -> AppRoute.Profile
        }
        _state.value = _state.value.copy(backStack = listOf(root))
        if (tab == PrimaryTab.NOTICES && _state.value.notices.isEmpty()) {
            loadNotices(force = false)
        }
        if (tab == PrimaryTab.ACADEMICS) {
            onEnterAcademics(_state.value.academicsTab)
        }
    }

    fun selectAcademicsTab(tab: AcademicsTab) {
        // Switching tabs drops anything the previous tab had opened, so back from the new
        // tab cannot walk into a sub-screen of the tab the student just left.
        val prefix = _state.value.backStack.takeWhile { it !is AppRoute.Academics }
        val currentStack = prefix + AppRoute.Academics(tab)
        _state.value = _state.value.copy(academicsTab = tab, backStack = currentStack)
        onEnterAcademics(tab)
    }

    private fun onEnterAcademics(tab: AcademicsTab) {
        when (tab) {
            AcademicsTab.TIMETABLE -> {
                if (_state.value.deptTimetables.isEmpty()) loadDepartmentTimetables(force = false)
            }
            AcademicsTab.AUTO_TIMETABLE -> {
                if (_state.value.deptTimetables.isEmpty()) loadDepartmentTimetables(force = false)
                loadAutoTimetable(force = false)
            }
            AcademicsTab.SYLLABI -> {
                if (_state.value.syllabi.isEmpty()) loadSyllabi(force = false)
            }
            AcademicsTab.STUDY -> {
                if (_state.value.studyNotes.isEmpty() && !_state.value.studyNotesLoading) {
                    searchStudyNotes(defaultStudyQuery())
                }
                if (_state.value.qbankItems.isEmpty() && !_state.value.qbankLoading) {
                    loadDuQBank()
                }
                if (_state.value.pyqPapers.isEmpty()) loadPyq()
            }
            AcademicsTab.EXAMS -> loadExams(force = false)
            else -> Unit
        }
    }

    fun navigateTo(route: AppRoute) {
        val stack = _state.value.backStack
        if (stack.lastOrNull() == route) return
        val nextTab = (route as? AppRoute.Academics)?.tab ?: _state.value.academicsTab
        _state.value = _state.value.copy(backStack = stack + route, academicsTab = nextTab)
        if (route is AppRoute.Academics) onEnterAcademics(route.tab)
        if (route == AppRoute.Scholarships && _state.value.scholarships.isEmpty()) loadScholarships()
        if (route == AppRoute.AcademicCalendar && _state.value.calendarItems.isEmpty()) loadCalendar()
        if (route == AppRoute.HelpDesk && _state.value.helpDeskContacts.isEmpty()) loadHelpDesk()
        if (route == AppRoute.Societies && _state.value.societies.isEmpty()) loadSocieties()
        if (route == AppRoute.CampusLinks && _state.value.departments.isEmpty()) loadDepartments()
    }

    fun openDocument(
        title: String,
        url: String,
        parentTab: PrimaryTab = _state.value.currentRoute.parentTab,
        kind: DocumentKind = DocumentKind.AUTO,
        sourceLabel: String = "arsdcollege.ac.in",
        initialSearchQuery: String = ""
    ) {
        navigateTo(
            AppRoute.DocumentViewer(
                document = InAppDocument(
                    title = title,
                    url = url,
                    sourceLabel = sourceLabel,
                    kind = kind,
                    initialSearchQuery = initialSearchQuery
                ),
                parentTab = parentTab
            )
        )
    }

    fun openStudyForSubject(subjectName: String) {
        val cleaned = subjectName
            .replace(Regex("\\([^)]*\\)"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        val stack = _state.value.backStack.filterNot { it is AppRoute.SubjectDetail }
            .dropLastWhile { it is AppRoute.Academics } + AppRoute.Academics(AcademicsTab.STUDY)
        _state.value = _state.value.copy(
            academicsTab = AcademicsTab.STUDY,
            backStack = stack
        )
        if (_state.value.qbankItems.isEmpty() && !_state.value.qbankLoading) {
            loadDuQBank()
        }
        if (cleaned.isNotBlank()) {
            searchStudyNotes(cleaned)
        } else if (_state.value.studyNotes.isEmpty()) {
            searchStudyNotes(defaultStudyQuery())
        }
    }

    fun openWebPortal(
        title: String,
        url: String,
        authenticatedPortal: Boolean = false,
        parentTab: PrimaryTab = _state.value.currentRoute.parentTab
    ) {
        navigateTo(
            AppRoute.WebPortal(
                title = title,
                url = url,
                authenticatedPortal = authenticatedPortal,
                parentTab = parentTab
            )
        )
    }

    fun activePortalCookies(): String = repo.activeCookies()

    fun loadScholarships(force: Boolean = false) {
        if (_state.value.scholarshipsLoading) return
        viewModelScope.launch {
            _state.value = _state.value.copy(scholarshipsLoading = true)
            try {
                val items = repo.fetchScholarships(force = force)
                _state.value = _state.value.copy(scholarships = items)
            } finally {
                _state.value = _state.value.copy(scholarshipsLoading = false)
            }
        }
    }

    fun loadCalendar(force: Boolean = false) {
        if (_state.value.calendarLoading) return
        viewModelScope.launch {
            _state.value = _state.value.copy(calendarLoading = true)
            try {
                val items = repo.fetchCalendar(force = force)
                _state.value = _state.value.copy(calendarItems = items)
            } finally {
                _state.value = _state.value.copy(calendarLoading = false)
            }
        }
    }

    fun loadEvents(force: Boolean = false) {
        if (_state.value.eventsLoading) return
        viewModelScope.launch {
            _state.value = _state.value.copy(eventsLoading = true)
            try {
                val items = repo.fetchEvents(force = force)
                _state.value = _state.value.copy(events = items)
            } finally {
                _state.value = _state.value.copy(eventsLoading = false)
            }
        }
    }

    fun loadHelpDesk(force: Boolean = false) {
        if (_state.value.helpDeskLoading) return
        viewModelScope.launch {
            _state.value = _state.value.copy(helpDeskLoading = true)
            try {
                val items = repo.fetchHelpDesk(force = force)
                _state.value = _state.value.copy(helpDeskContacts = items)
            } finally {
                _state.value = _state.value.copy(helpDeskLoading = false)
            }
        }
    }

    fun loadSyllabi(force: Boolean = false) {
        if (_state.value.syllabiLoading) return
        viewModelScope.launch {
            _state.value = _state.value.copy(syllabiLoading = true)
            try {
                val items = repo.fetchSyllabi(force = force)
                _state.value = _state.value.copy(syllabi = items)
            } finally {
                _state.value = _state.value.copy(syllabiLoading = false)
            }
        }
    }

    fun loadSocieties(force: Boolean = false) {
        if (_state.value.societiesLoading) return
        viewModelScope.launch {
            _state.value = _state.value.copy(societiesLoading = true)
            try {
                val items = repo.fetchSocieties(force = force)
                _state.value = _state.value.copy(societies = items)
            } finally {
                _state.value = _state.value.copy(societiesLoading = false)
            }
        }
    }

    fun loadDepartments(force: Boolean = false) {
        if (_state.value.departmentsLoading) return
        viewModelScope.launch {
            _state.value = _state.value.copy(departmentsLoading = true)
            try {
                val items = repo.fetchDepartments(force = force)
                _state.value = _state.value.copy(departments = items, departmentsFetched = true)
            } finally {
                _state.value = _state.value.copy(departmentsLoading = false)
            }
        }
    }

    private fun defaultStudyQuery(): String {
        val snap = _state.value.snapshot ?: return "Political Science"
        val firstPaper = snap.papers.firstOrNull { p ->
            val n = p.paperName.trim()
            n.isNotBlank() && !n.contains("environmental", true)
        }?.paperName ?: snap.papers.firstOrNull()?.paperName.orEmpty()
        val cleanPaper = firstPaper
            .replace(Regex("\\([^)]*\\)"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleanPaper.isNotBlank()) return cleanPaper
        return snap.profile.courseName
            .replace(Regex("B\\.A\\.|B\\.Sc\\.|B\\.Com\\.|\\(Hons\\.?\\)|\\(Prog\\.?\\)", RegexOption.IGNORE_CASE), "")
            .trim()
            .ifBlank { "Political Science" }
    }

    fun searchStudyNotes(query: String = _state.value.studyQuery) {
        val q = query.trim().ifBlank { defaultStudyQuery() }
        if (_state.value.studyNotesLoading) return
        viewModelScope.launch {
            _state.value = _state.value.copy(studyQuery = q, studyNotesLoading = true)
            try {
                val items = runCatching { repo.searchStudyNotes(q) }.getOrElse { emptyList() }
                _state.value = _state.value.copy(studyNotes = items)
            } finally {
                _state.value = _state.value.copy(studyNotesLoading = false)
            }
        }
    }

    /**
     * Loads previous year papers for whoever is signed in: the course and paper names come
     * from their own portal session, so nothing here is specific to one course. A cached list
     * is shown immediately and never replaced by an empty screen when a fetch fails.
     */
    fun loadPyq(force: Boolean = false) {
        if (_state.value.pyqLoading) return
        val snap = _state.value.snapshot ?: return
        val cached = PyqSource.decodeCache(store.pyqCache)
        val cacheAge = System.currentTimeMillis() - store.pyqCacheAt
        if (cached.isNotEmpty() && _state.value.pyqPapers.isEmpty()) {
            _state.value = _state.value.copy(pyqPapers = cached)
        }
        // A fresh cache is used as it is. Walking the library on every visit was slow and
        // pointless, since papers do not change between one visit and the next.
        if (!force && cached.isNotEmpty() && cacheAge in 0 until PYQ_CACHE_TTL_MS) {
            _state.value = _state.value.copy(pyqMessage = null)
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(pyqLoading = true)
            val paperNames = (snap.papers.map { it.paperName } + snap.attendance.map { it.paperName })
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
            val semester = snap.profile.semester.filter { it.isDigit() }.toIntOrNull() ?: 0
            val result = runCatching {
                repo.fetchPyqPapers(snap.profile.courseName, paperNames, semester)
            }.getOrElse {
                CollegeWebsiteClient.PyqResult.Failed("Could not read the question paper library.")
            }
            when (result) {
                is CollegeWebsiteClient.PyqResult.Papers -> {
                    store.pyqCache = PyqSource.encodeCache(result.papers)
                    store.pyqCacheAt = System.currentTimeMillis()
                    _state.value = _state.value.copy(
                        pyqLoading = false,
                        pyqPapers = result.papers,
                        pyqCourseLabel = result.courseLabel,
                        pyqMessage = if (result.papers.isEmpty()) {
                            "The library has nothing for your papers in this semester yet."
                        } else null
                    )
                }
                CollegeWebsiteClient.PyqResult.CourseNotCarried -> {
                    _state.value = _state.value.copy(
                        pyqLoading = false,
                        pyqMessage = "The question paper library does not carry your course yet."
                    )
                }
                is CollegeWebsiteClient.PyqResult.Failed -> {
                    _state.value = _state.value.copy(
                        pyqLoading = false,
                        pyqMessage = result.message
                    )
                }
            }
        }
    }

    fun loadDuQBank() {
        if (_state.value.qbankLoading) return
        viewModelScope.launch {
            _state.value = _state.value.copy(qbankLoading = true)
            try {
                val items = runCatching { repo.fetchLatestDuQBank() }.getOrElse { emptyList() }
                // The university question bank lists every paper it has ever set, for
                // every course. Showing that whole list put other students' papers in
                // front of him, so the list is cut down to the papers he is actually
                // registered for: matched by paper code first, then by paper name.
                // A paper that cannot be matched is left out rather than shown.
                _state.value = _state.value.copy(qbankItems = papersThatAreHis(items))
            } finally {
                _state.value = _state.value.copy(qbankLoading = false)
            }
        }
    }

    /** Paper codes the portal has given us for this student. */
    private fun myPaperCodes(): Set<String> {
        val snap = _state.value.snapshot ?: return emptySet()
        return (snap.papers.map { it.paperCode } +
            snap.marks.map { it.paperCode } +
            snap.attendance.map { it.paperCode })
            .map { it.trim() }
            .filter { it.length >= 4 }
            .toSet()
    }

    /** Paper names as the portal writes them, normalised for comparison. */
    private fun myPaperNames(): List<String> {
        val snap = _state.value.snapshot ?: return emptyList()
        return (snap.papers.map { it.paperName } + snap.attendance.map { it.paperName })
            .map { CollegeWebsiteClient.normalizeCourseText(it) }
            .filter { it.length >= 6 }
            .distinct()
    }

    /**
     * Keeps only question papers that belong to this student. Nothing is guessed: a
     * paper is kept when its code matches one of his, or when its title carries one of
     * his paper names in full. Everything else is dropped.
     */
    private fun papersThatAreHis(items: List<QuestionPaperItem>): List<QuestionPaperItem> {
        val codes = myPaperCodes()
        val names = myPaperNames()
        if (codes.isEmpty() && names.isEmpty()) return emptyList()
        return items.filter { item ->
            val upc = item.upc.trim()
            val codeHit = upc.isNotBlank() && codes.any { code ->
                code == upc || code.endsWith(upc) || upc.endsWith(code)
            }
            val titleNorm = CollegeWebsiteClient.normalizeCourseText(item.title)
            val nameHit = names.any { titleNorm.contains(it) }
            codeHit || nameHit
        }
    }

    fun openStudyNote(note: StudyNoteItem) {
        viewModelScope.launch {
            showTransient("Opening ${note.title.take(32)}...")
            val pdfUrl = runCatching { repo.resolveStudyNotePdf(note.detailUrl) }.getOrNull()
            if (!pdfUrl.isNullOrBlank()) {
                openDocument(
                    title = note.title,
                    url = pdfUrl,
                    parentTab = PrimaryTab.ACADEMICS,
                    kind = DocumentKind.PDF,
                    sourceLabel = "eGyanKosh Study Material"
                )
            } else {
                openWebPortal(note.title, note.detailUrl, false, PrimaryTab.ACADEMICS)
            }
        }
    }

    fun openQBankPaper(item: QuestionPaperItem) {
        viewModelScope.launch {
            showTransient("Opening ${item.upc.ifBlank { "PYQ" }}...")
            val pdfUrl = runCatching { repo.resolveQBankPdf(item.detailUrl) }.getOrNull()
            if (!pdfUrl.isNullOrBlank()) {
                openDocument(
                    title = item.title,
                    url = pdfUrl,
                    parentTab = PrimaryTab.ACADEMICS,
                    kind = DocumentKind.PDF,
                    sourceLabel = "DU Question Bank"
                )
            } else {
                openWebPortal(item.title, item.detailUrl, false, PrimaryTab.ACADEMICS)
            }
        }
    }

    fun requestReSignIn() {
        _state.value = _state.value.copy(
            signedIn = false,
            sessionExpired = false,
            loginError = "Your portal session expired. Enter your password to sign in again."
        )
    }

    suspend fun loadArticleDetail(url: String): ArticleDetail = repo.fetchArticleDetail(url)

    suspend fun downloadDocumentBytes(url: String, bypassCache: Boolean = false): ByteArray? =
        repo.downloadBytes(url, bypassCache = bypassCache)

    fun navigateBack(): Boolean {
        val stack = _state.value.backStack
        if (stack.size <= 1) return false
        _state.value = _state.value.copy(backStack = stack.dropLast(1))
        return true
    }

    // ---- Authentication ----

    fun signIn(roll: String, name: String, password: String) {
        if (loginJob?.isActive == true || _state.value.loginBusy) return
        val cleanRoll = roll.trim()
        val cleanName = name.trim()
        if (cleanRoll.isBlank() || cleanName.isBlank() || password.isBlank()) {
            _state.value = _state.value.copy(
                loginError = "Enter your college roll number, full name, and portal password."
            )
            return
        }
        loginJob = viewModelScope.launch {
            _state.value = _state.value.copy(loginBusy = true, loginStage = "Connecting to portal...", loginError = null)
            try {
                val snap = repo.signIn(cleanRoll, cleanName, password) { stage ->
                    _state.value = _state.value.copy(loginStage = stage)
                }
                val firstLogin = !store.firstLoginWelcomeShown
                _state.value = _state.value.copy(
                    onboardingComplete = true,
                    showFirstLoginWelcome = firstLogin,
                    loginBusy = false,
                    loginStage = null,
                    signedIn = true,
                    needsReauth = false,
                    sessionExpired = false,
                    savedRoll = if (store.rememberIdentity) cleanRoll else "",
                    savedName = if (store.rememberIdentity) cleanName else "",
                    unlocked = true,
                    snapshot = snap,
                    freshness = DataFreshness.FRESH,
                    syncError = null,
                    backStack = listOf(AppRoute.Home)
                )
                AttendanceWidget.refresh(getApplication())
                NextClassWidget.refresh(getApplication())
                loadNotices(force = false)
                loadEvents(force = false)
                loadDepartmentTimetables(force = false)
                loadSyllabi(force = false)
                loadExams(force = false)
                loadDuQBank()
                searchStudyNotes(defaultStudyQuery())
            } catch (e: LoginFailedException) {
                _state.value = _state.value.copy(loginBusy = false, loginStage = null, loginError = e.message)
            } catch (e: NetworkUnavailableException) {
                _state.value = _state.value.copy(
                    loginBusy = false,
                    loginStage = null,
                    loginError = "No internet connection. Check Wi-Fi or mobile data and try again."
                )
            } catch (e: PortalUnavailableException) {
                _state.value = _state.value.copy(
                    loginBusy = false,
                    loginStage = null,
                    loginError = e.message ?: "The college portal is temporarily unavailable."
                )
            } catch (e: RequestCancelledException) {
                // The student cancelled. That is not a failure to report back to them.
                _state.value = _state.value.copy(loginBusy = false, loginStage = null, loginError = null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    loginBusy = false,
                    loginStage = null,
                    loginError = "Could not sign in right now. Please try again shortly."
                )
            }
        }
    }

    fun cancelSignIn() {
        // Cancel the job and the socket. Cancelling only the job leaves the blocking HTTP
        // call running until it times out, which is why Cancel looked like it did nothing.
        runCatching { repo.cancelSignIn() }
        loginJob?.cancel()
        _state.value = _state.value.copy(loginBusy = false, loginStage = null)
    }

    fun setRememberIdentity(enabled: Boolean) {
        store.rememberIdentity = enabled
        if (!enabled) {
            store.lastRoll = ""
            store.lastName = ""
        }
        _state.value = _state.value.copy(
            rememberIdentity = enabled,
            savedRoll = if (enabled) store.lastRoll else "",
            savedName = if (enabled) store.lastName else ""
        )
    }

    fun signOut() {
        loginJob?.cancel()
        syncJob?.cancel()
        examJob?.cancel()
        autoTimetableJob?.cancel()
        viewModelScope.launch {
            repo.signOut()
            val prevNotices = _state.value.notices
            val prevNewNotices = _state.value.newNoticeIds
            val prevNoticesTime = _state.value.noticesFetchedAt
            val prevDepts = _state.value.deptTimetables
            val prevEvents = _state.value.events
            val prevCal = _state.value.calendarItems
            _state.value = AppUiState(
                onboardingComplete = store.disclaimerAccepted && store.acceptedDisclaimerVersion >= LegalContent.CURRENT_LEGAL_VERSION,
                signedIn = false,
                savedRoll = if (store.rememberIdentity) store.lastRoll else "",
                savedName = if (store.rememberIdentity) store.lastName else "",
                rememberIdentity = store.rememberIdentity,
                unlocked = true,
                biometricLock = false,
                biometricAvailable = biometricAvailable,
                notices = prevNotices,
                newNoticeIds = prevNewNotices,
                noticesFetchedAt = prevNoticesTime,
                deptTimetables = prevDepts,
                events = prevEvents,
                calendarItems = prevCal,
                themeMode = store.themeMode,
                highContrast = store.highContrast,
                alertsEnabled = store.shortageAlerts,
                targetAttendancePercent = store.targetAttendancePercent
            )
            AttendanceWidget.refresh(getApplication())
            NextClassWidget.refresh(getApplication())
        }
    }

    // ---- Portal Sync ----

    fun refreshIfStale() {
        if (repo.isSyncNeeded()) refresh(force = false, userInitiated = false)
    }

    fun refresh(force: Boolean = true, userInitiated: Boolean = true) {
        if (!_state.value.signedIn || syncJob?.isActive == true) return
        if (!store.hasLogin()) {
            // The record on screen is still readable, but refreshing it needs a sign-in.
            // Asking to refresh is the student saying they want live data again.
            if (store.loadSnapshot() != null) {
                _state.value = _state.value.copy(needsReauth = true)
            }
            return
        }
        syncJob = viewModelScope.launch {
            val previousSnap = _state.value.snapshot
            _state.value = _state.value.copy(syncing = true, syncStage = "Connecting to portal...", syncError = null)
            try {
                val snap = repo.refresh(force = force) { stage ->
                    _state.value = _state.value.copy(syncStage = stage)
                }
                if (snap != null) {
                    val semChanged = previousSnap != null &&
                        previousSnap.profile.semester.isNotBlank() &&
                        snap.profile.semester.isNotBlank() &&
                        previousSnap.profile.semester != snap.profile.semester
                    val papersChanged = previousSnap != null &&
                        previousSnap.papers.map { it.paperCode }.toSet() != snap.papers.map { it.paperCode }.toSet() &&
                        snap.papers.isNotEmpty()
                    val academicCycleChanged = semChanged || papersChanged
                    if (academicCycleChanged) {
                        store.saveExams(ExamResult())
                    }
                    _state.value = _state.value.copy(
                        syncing = false,
                        syncStage = null,
                        sessionExpired = false,
                        snapshot = snap,
                        freshness = if (force || repo.isSyncNeeded(snap.fetchedAt)) DataFreshness.FRESH else DataFreshness.CACHED,
                        syncError = null,
                        exams = if (academicCycleChanged) null else _state.value.exams,
                        studyNotes = if (academicCycleChanged) emptyList() else _state.value.studyNotes,
                        autoTimetable = if (academicCycleChanged) null else _state.value.autoTimetable
                    )
                    AttendanceWidget.refresh(getApplication())
                    NextClassWidget.refresh(getApplication())
                    notifyShortagesIfChanged(snap)
                    loadExams(force = academicCycleChanged)
                    if (academicCycleChanged) {
                        loadSyllabi(force = true)
                        if (_state.value.academicsTab == AcademicsTab.AUTO_TIMETABLE) {
                            loadAutoTimetable(force = true)
                        }
                    }
                    else if (_state.value.syllabi.isEmpty()) loadSyllabi(force = false)
                    if (userInitiated) {
                        loadNotices(force = true)
                        loadEvents(force = true)
                    }
                    if (semChanged) {
                        showTransient("Semester updated to Sem ${snap.profile.semester} — syncing new exams & syllabi.")
                    } else if (userInitiated) {
                        showTransient("Portal data updated.")
                    }
                } else {
                    _state.value = _state.value.copy(syncing = false, syncStage = null)
                }
            } catch (_: SessionExpiredException) {
                repo.clearAuthOnly()
                _state.value = _state.value.copy(
                    syncing = false,
                    syncStage = null,
                    sessionExpired = true,
                    freshness = if (_state.value.snapshot != null) DataFreshness.CACHED else DataFreshness.FAILED,
                    syncError = "Portal session expired. Sign in again to refresh live records."
                )
            } catch (_: NetworkUnavailableException) {
                _state.value = _state.value.copy(
                    syncing = false,
                    syncStage = null,
                    freshness = if (_state.value.snapshot != null) DataFreshness.OFFLINE else DataFreshness.FAILED,
                    syncError = if (userInitiated) "Offline: showing saved records." else null
                )
            } catch (e: PortalUnavailableException) {
                _state.value = _state.value.copy(
                    syncing = false,
                    syncStage = null,
                    freshness = if (_state.value.snapshot != null) DataFreshness.CACHED else DataFreshness.FAILED,
                    syncError = if (userInitiated) (e.message ?: "College portal is not responding.") else null
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.value = _state.value.copy(
                    syncing = false,
                    syncStage = null,
                    freshness = if (_state.value.snapshot != null) DataFreshness.CACHED else DataFreshness.FAILED,
                    syncError = if (userInitiated) "Could not refresh from the portal right now." else null
                )
            }
        }
    }

    // ---- Notices ----

    fun loadNotices(force: Boolean = false) {
        if (noticeJob?.isActive == true) return
        noticeJob = viewModelScope.launch {
            _state.value = _state.value.copy(noticesLoading = true, noticesError = null)
            try {
                val (items, fetchedAt) = repo.fetchNotices(force = force)
                val seen = store.loadSeenNoticeIds()
                val newIds = if (seen.isEmpty() && items.isNotEmpty()) {
                    store.saveSeenNoticeIds(items.map { it.id }.toSet())
                    emptySet()
                } else {
                    items.map { it.id }.filterNot { it in seen }.toSet()
                }
                _state.value = _state.value.copy(
                    noticesLoading = false,
                    notices = items,
                    newNoticeIds = newIds,
                    noticesFetchedAt = fetchedAt,
                    noticesError = if (items.isEmpty()) "No official notices were found right now." else null
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.value = _state.value.copy(
                    noticesLoading = false,
                    noticesError = if (_state.value.notices.isEmpty()) {
                        "Could not load official notices from arsdcollege.ac.in."
                    } else {
                        "Could not refresh notices. Showing saved notices."
                    }
                )
            }
        }
    }

    fun markNoticeSeen(id: String) {
        val currentNew = _state.value.newNoticeIds
        if (id !in currentNew) return
        val seen = store.loadSeenNoticeIds() + id
        store.saveSeenNoticeIds(seen)
        _state.value = _state.value.copy(newNoticeIds = currentNew - id)
    }

    fun markAllNoticesSeen() {
        val allIds = _state.value.notices.map { it.id }.toSet()
        store.saveSeenNoticeIds(store.loadSeenNoticeIds() + allIds)
        _state.value = _state.value.copy(newNoticeIds = emptySet())
    }

    fun setNoticeQuery(q: String) {
        _state.value = _state.value.copy(noticeQuery = q)
    }

    fun setNoticeCategory(cat: NoticeCategory) {
        _state.value = _state.value.copy(noticeCategory = cat)
    }

    // ---- Exams ----

    fun loadExams(force: Boolean = false) {
        val snap = _state.value.snapshot ?: return
        val cached = _state.value.exams
        val fresh = !force && cached != null && cached.problem.isBlank() && cached.entries.isNotEmpty() &&
            System.currentTimeMillis() - cached.fetchedAt < ExamsRepository.CACHE_TTL_MILLIS
        if (fresh || examJob?.isActive == true) return

        val papers = LinkedHashMap<String, String>()
        snap.papers.forEach { if (it.paperCode.isNotBlank()) papers[it.paperCode.trim()] = it.paperName }
        snap.marks.forEach {
            val code = it.paperCode.trim()
            if (code.isNotBlank() && !papers.containsKey(code)) papers[code] = it.paperName
        }
        snap.attendance.forEach {
            val code = it.paperCode.trim()
            if (code.isNotBlank() && !papers.containsKey(code)) papers[code] = it.paperName
        }
        snap.tentative.forEach {
            val code = it.paperCode.trim()
            if (code.isNotBlank() && !papers.containsKey(code)) papers[code] = it.paperName
        }

        examJob = viewModelScope.launch {
            _state.value = _state.value.copy(examBusy = true, examProblem = null)
            val courseLabel = snap.profile.courseName.ifBlank { snap.profile.courseCode }
            val result = runCatching { ExamsRepository.read(courseLabel, papers) }.getOrElse {
                ExamResult(problem = "Could not load date sheets from exam.du.ac.in right now.")
            }
            val hasUsefulData = result.entries.isNotEmpty() || result.catalog.isNotEmpty() || result.allSheets.isNotEmpty()
            if (hasUsefulData) {
                store.saveExams(result)
                ArsdAlerts.notifyUpcomingExams(getApplication(), store, result)
            }
            _state.value = _state.value.copy(
                examBusy = false,
                exams = if (hasUsefulData || cached == null) result else cached,
                examProblem = result.problem.ifBlank { null }
            )
        }
    }

    // ---- Timetable ----

    fun loadDepartmentTimetables(force: Boolean = false) {
        if (_state.value.deptTimetablesLoading) return
        viewModelScope.launch {
            _state.value = _state.value.copy(deptTimetablesLoading = true, deptTimetablesError = null)
            val result = runCatching { repo.fetchDepartmentTimetables(force = force) }
            result.onSuccess { links ->
                _state.value = _state.value.copy(
                    deptTimetables = links,
                    deptTimetablesLoading = false,
                    deptTimetablesError = if (links.isEmpty()) "Could not load department timetables right now." else null
                )
            }.onFailure {
                _state.value = _state.value.copy(
                    deptTimetablesLoading = false,
                    deptTimetablesError = "Could not load department timetables. Check internet connection."
                )
            }
        }
    }

    fun upsertClassSlot(
        existingId: String?,
        day: Int,
        start: String,
        end: String,
        subject: String,
        teacher: String,
        room: String,
        type: String
    ) {
        if (subject.isBlank() || !TimetableCodec.isValidRange(start, end)) return
        val slot = ClassSlot(
            id = existingId ?: UUID.randomUUID().toString(),
            day = day.coerceIn(1, 7),
            start = TimetableCodec.format24(TimetableCodec.minutes(start)),
            end = TimetableCodec.format24(TimetableCodec.minutes(end)),
            subject = subject.trim(),
            teacher = teacher.trim(),
            room = room.trim(),
            type = type.ifBlank { "Theory" }
        )
        val filtered = if (existingId != null) {
            _state.value.classes.filterNot { it.id == existingId }
        } else _state.value.classes
        val updated = TimetableCodec.sortSlots(filtered + slot)
        store.timetableJson = TimetableCodec.encodeJson(updated)
        _state.value = _state.value.copy(classes = updated)
        NextClassWidget.refresh(getApplication())
    }

    fun deleteClassSlot(id: String) {
        val updated = _state.value.classes.filterNot { it.id == id }
        store.timetableJson = TimetableCodec.encodeJson(updated)
        _state.value = _state.value.copy(classes = updated)
        NextClassWidget.refresh(getApplication())
    }

    fun importTimetable(rawCodeOrLink: String): Boolean {
        val decoded = TimetableCodec.decodeShareUri(rawCodeOrLink) ?: return false
        val normalized = TimetableCodec.sortSlots(decoded.map { it.copy(id = UUID.randomUUID().toString()) })
        store.timetableJson = TimetableCodec.encodeJson(normalized)
        _state.value = _state.value.copy(classes = normalized)
        NextClassWidget.refresh(getApplication())
        showTransient("Imported ${normalized.size} timetable slots.")
        return true
    }

    fun loadAutoTimetable(
        force: Boolean = false,
        courseOverride: String = _state.value.autoTimetableCourseOverride,
        semOverride: Int? = _state.value.autoTimetableSemOverride,
        sectionOverride: String = _state.value.autoTimetableSectionOverride
    ) {
        val cur = _state.value
        val overridesChanged = courseOverride != cur.autoTimetableCourseOverride ||
            semOverride != cur.autoTimetableSemOverride ||
            sectionOverride != cur.autoTimetableSectionOverride
        val activeSession = CourseTimetableEngine.currentAcademicSession().let { "${it.academicYear} · ${it.termLabel}" }
        val cached = cur.autoTimetable
        val cacheFresh = !force && !overridesChanged && cached != null &&
            cached.problem.isBlank() &&
            cached.sessionLabel == activeSession &&
            cached.classes.isNotEmpty() &&
            (System.currentTimeMillis() - cached.fetchedAt < CourseTimetableEngine.CACHE_TTL_MILLIS)

        _state.value = cur.copy(
            autoTimetableCourseOverride = courseOverride,
            autoTimetableSemOverride = semOverride,
            autoTimetableSectionOverride = sectionOverride
        )
        if (cacheFresh) return

        autoTimetableJob?.cancel()
        autoTimetableJob = viewModelScope.launch {
            _state.value = _state.value.copy(autoTimetableLoading = true, autoTimetableError = null)
            val result = runCatching {
                CourseTimetableEngine.buildForStudent(
                    snapshot = _state.value.snapshot,
                    deptLinksInput = _state.value.deptTimetables,
                    courseOverride = courseOverride,
                    semesterOverride = semOverride,
                    sectionOverride = sectionOverride,
                    forceDownload = force,
                    store = store
                )
            }.getOrElse { err ->
                AutoTimetableResult(
                    sessionLabel = activeSession,
                    problem = err.message?.takeIf { it.isNotBlank() }
                        ?: "Could not build timetable from college Excel sheets."
                )
            }
            if (result.problem.isBlank() && result.classes.isNotEmpty()) {
                store.saveAutoTimetable(result)
            }
            _state.value = _state.value.copy(
                autoTimetableLoading = false,
                autoTimetable = result,
                autoTimetableError = result.problem.ifBlank { null },
                deptTimetables = store.loadDepartmentTimetables().ifEmpty { _state.value.deptTimetables }
            )
        }
    }

    fun importAutoTimetableToPersonal() {
        val auto = _state.value.autoTimetable ?: return
        val candidateSlots = auto.classes.mapNotNull { c ->
            if (!TimetableCodec.isValidRange(c.start, c.end) || c.subject.isBlank()) return@mapNotNull null
            ClassSlot(
                id = UUID.randomUUID().toString(),
                day = c.day.coerceIn(1, 7),
                start = c.start,
                end = c.end,
                subject = c.subject,
                teacher = c.teacher,
                room = c.room,
                type = c.type.ifBlank { "Theory" }
            )
        }
        if (candidateSlots.isEmpty()) {
            showTransient("No valid timed slots available to import.")
            return
        }
        val existingKeys = _state.value.classes.map {
            "${it.day}|${it.start}|${it.subject.lowercase(java.util.Locale.US)}"
        }.toSet()
        val added = candidateSlots.filterNot {
            "${it.day}|${it.start}|${it.subject.lowercase(java.util.Locale.US)}" in existingKeys
        }
        val merged = TimetableCodec.sortSlots(_state.value.classes + added)
        store.timetableJson = TimetableCodec.encodeJson(merged)
        _state.value = _state.value.copy(classes = merged)
        NextClassWidget.refresh(getApplication())
        showTransient(
            if (added.isNotEmpty()) "Added ${added.size} classes to your Timetable."
            else "All ${candidateSlots.size} classes are already in your Timetable."
        )
    }

    // ---- Preferences, Security & Export ----

    /** Re-locks when the app leaves the foreground, so a handed-over phone is not open. */
    fun lockNow() {
        val s = _state.value
        if (s.biometricLock && s.unlocked) {
            _state.value = s.copy(unlocked = false, lockMessage = null)
        }
    }

    /** The student asked to sign in again after the session expired. */
    fun requestSignIn() {
        _state.value = _state.value.copy(needsReauth = true)
    }

    fun unlockApp() {
        _state.value = _state.value.copy(unlocked = true, lockMessage = null)
    }

    fun reportLockFailure(message: String) {
        _state.value = _state.value.copy(unlocked = false, lockMessage = message)
    }

    fun setThemeMode(mode: ThemeMode) {
        store.themeMode = mode
        _state.value = _state.value.copy(themeMode = mode)
    }

    fun setHighContrast(enabled: Boolean) {
        store.highContrast = enabled
        _state.value = _state.value.copy(highContrast = enabled)
    }

    fun setBiometricLock(enabled: Boolean) {
        if (enabled && !biometricAvailable) {
            showTransient("Set up fingerprint or screen lock in Android Settings first.")
            return
        }
        store.biometricLock = enabled
        _state.value = _state.value.copy(
            biometricLock = enabled,
            unlocked = true,
            lockMessage = null
        )
        AttendanceWidget.refresh(getApplication())
        NextClassWidget.refresh(getApplication())
    }

    fun setAlertsEnabled(enabled: Boolean) {
        store.shortageAlerts = enabled
        _state.value = _state.value.copy(alertsEnabled = enabled)
    }

    fun setTargetAttendancePercent(percent: Int) {
        val clamped = percent.coerceIn(50, 95)
        store.targetAttendancePercent = clamped
        _state.value = _state.value.copy(targetAttendancePercent = clamped)
    }

    fun clearPublicCaches() {
        store.clearPublicCaches()
        _state.value = _state.value.copy(
            notices = emptyList(),
            newNoticeIds = emptySet(),
            noticesFetchedAt = 0L,
            deptTimetables = emptyList(),
            syllabi = emptyList(),
            societies = emptyList(),
            departments = emptyList(),
            scholarships = emptyList(),
            calendarItems = emptyList(),
            events = emptyList(),
            helpDeskContacts = emptyList(),
            autoTimetable = null
        )
        showTransient("Cached notices and offline documents cleared.")
    }

    suspend fun exportPdfRecord(): File? {
        val snap = _state.value.snapshot ?: return null
        return runCatching { PdfExporter.writeAttendanceAndMarks(getApplication(), snap) }.getOrNull()
    }

    fun acceptDisclaimer() {
        store.disclaimerAccepted = true
        store.acceptedDisclaimerVersion = LegalContent.CURRENT_LEGAL_VERSION
        store.acceptedAtMillis = System.currentTimeMillis()
        _state.value = _state.value.copy(onboardingComplete = true)
    }

    fun dismissFirstLoginWelcome(openAbout: Boolean = false) {
        store.firstLoginWelcomeShown = true
        _state.value = _state.value.copy(showFirstLoginWelcome = false)
        if (openAbout) navigateTo(AppRoute.About)
    }

    fun clearTransientMessage() {
        _state.value = _state.value.copy(transientMessage = null)
    }

    fun showTransient(msg: String) {
        _state.value = _state.value.copy(transientMessage = msg)
    }

    fun checkForUpdates(manual: Boolean = true) {
        if (updateCheckJob?.isActive == true) return
        val app = getApplication<Application>()
        if (!NetworkClient.isOnline(app)) {
            if (manual) {
                val msg = "You are offline. Connect to the internet to check for updates."
                _state.value = _state.value.copy(
                    updateState = _state.value.updateState.copy(error = msg)
                )
                showTransient(msg)
            }
            return
        }
        val now = System.currentTimeMillis()
        // Automatic checks are cheap and quiet, so they run on launch, on coming back to the
        // app and every twenty minutes while it is in use, without a twelve hour wait before
        // a new version can be noticed.
        val minGap = if (manual) 0L else 15 * 60_000L
        if (!manual && (now - store.lastUpdateCheckAt) < minGap && _state.value.updateState.available == null) {
            return
        }
        updateCheckJob = viewModelScope.launch {
            _state.value = _state.value.copy(
                updateState = _state.value.updateState.copy(checking = true, error = null)
            )
            val result = AppUpdater.checkForUpdate(BuildConfig.VERSION_NAME)
            val checkedAt = System.currentTimeMillis()
            store.lastUpdateCheckAt = checkedAt
            when (result) {
                is UpdateCheckResult.Available -> {
                    // A new version shows itself, without a pull to refresh and without a
                    // restart, unless he already said Later for exactly this version.
                    val silenced = store.dismissedUpdateTag == result.info.tagName
                    _state.value = _state.value.copy(
                        updateState = _state.value.updateState.copy(
                            checking = false,
                            checkedAtMillis = checkedAt,
                            upToDate = false,
                            available = result.info,
                            showDialog = if (manual) true else !silenced,
                            error = null
                        )
                    )
                }
                is UpdateCheckResult.UpToDate -> {
                    _state.value = _state.value.copy(
                        updateState = _state.value.updateState.copy(
                            checking = false,
                            checkedAtMillis = checkedAt,
                            upToDate = true,
                            available = null,
                            error = null
                        )
                    )
                    if (manual) showTransient("You are on the newest version.")
                }
                UpdateCheckResult.NoReleaseYet -> {
                    _state.value = _state.value.copy(
                        updateState = _state.value.updateState.copy(
                            checking = false,
                            checkedAtMillis = checkedAt,
                            upToDate = true,
                            available = null,
                            error = null
                        )
                    )
                    if (manual) showTransient("You are on the newest version.")
                }
                is UpdateCheckResult.Failed -> {
                    _state.value = _state.value.copy(
                        updateState = _state.value.updateState.copy(
                            checking = false,
                            checkedAtMillis = checkedAt,
                            // The failure is kept even for an automatic check, so Settings can
                            // say the last check could not run instead of implying it did.
                            error = result.message
                        )
                    )
                    if (manual) showTransient(result.message)
                }
            }
        }
    }

    fun openUpdateDialog() {
        val current = _state.value.updateState
        if (current.available != null) {
            _state.value = _state.value.copy(
                updateState = current.copy(showDialog = true, error = null)
            )
        } else {
            checkForUpdates(manual = true)
        }
    }

    fun dismissUpdateDialog() {
        // Later means later for this version: the prompt does not come back on its own.
        val tag = _state.value.updateState.available?.tagName
        if (!tag.isNullOrBlank()) store.dismissedUpdateTag = tag
        _state.value = _state.value.copy(
            updateState = _state.value.updateState.copy(
                showDialog = false,
                error = null,
                dismissedBannerTag = tag ?: _state.value.updateState.dismissedBannerTag
            )
        )
    }

    fun dismissUpdateBanner() {
        val tag = _state.value.updateState.available?.tagName ?: return
        store.dismissedUpdateTag = tag
        _state.value = _state.value.copy(
            updateState = _state.value.updateState.copy(dismissedBannerTag = tag)
        )
    }

    fun downloadAndInstallUpdate() {
        val info = _state.value.updateState.available ?: return
        if (updateDownloadJob?.isActive == true) return
        val app = getApplication<Application>()
        updateDownloadJob = viewModelScope.launch {
            _state.value = _state.value.copy(
                updateState = _state.value.updateState.copy(
                    downloading = true,
                    downloadedBytes = 0L,
                    totalBytes = info.apkSizeBytes,
                    needsInstallPermission = false,
                    error = null
                )
            )
            var lastUiEmit = 0L
            try {
                val apkFile = AppUpdater.downloadApk(
                    cacheDir = app.cacheDir,
                    info = info,
                    onProgress = { read, total ->
                        val t = System.currentTimeMillis()
                        if (t - lastUiEmit >= 120L || read == total) {
                            lastUiEmit = t
                            _state.value = _state.value.copy(
                                updateState = _state.value.updateState.copy(
                                    downloadedBytes = read,
                                    totalBytes = total
                                )
                            )
                        }
                    },
                    isCancelled = { updateDownloadJob?.isActive == false }
                )
                val launched = AppUpdater.launchApkInstaller(app, apkFile)
                _state.value = _state.value.copy(
                    updateState = _state.value.updateState.copy(
                        downloading = false,
                        downloadedBytes = apkFile.length(),
                        totalBytes = apkFile.length(),
                        downloadedApkPath = apkFile.absolutePath,
                        needsInstallPermission = !launched,
                        error = null
                    )
                )
            } catch (_: CancellationException) {
                _state.value = _state.value.copy(
                    updateState = _state.value.updateState.copy(
                        downloading = false,
                        downloadedBytes = 0L,
                        error = null
                    )
                )
            } catch (_: InterruptedException) {
                _state.value = _state.value.copy(
                    updateState = _state.value.updateState.copy(
                        downloading = false,
                        downloadedBytes = 0L,
                        error = null
                    )
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    updateState = _state.value.updateState.copy(
                        downloading = false,
                        error = e.message?.takeIf { it.isNotBlank() } ?: "Could not download update APK."
                    )
                )
            }
        }
    }

    fun cancelUpdateDownload() {
        updateDownloadJob?.cancel()
        updateDownloadJob = null
        _state.value = _state.value.copy(
            updateState = _state.value.updateState.copy(
                downloading = false,
                downloadedBytes = 0L,
                error = null
            )
        )
    }

    fun installReadyUpdateApk() {
        val path = _state.value.updateState.downloadedApkPath ?: return
        val file = File(path)
        if (!file.exists()) {
            _state.value = _state.value.copy(
                updateState = _state.value.updateState.copy(downloadedApkPath = null)
            )
            downloadAndInstallUpdate()
            return
        }
        val app = getApplication<Application>()
        val launched = AppUpdater.launchApkInstaller(app, file)
        _state.value = _state.value.copy(
            updateState = _state.value.updateState.copy(needsInstallPermission = !launched)
        )
    }

    fun refreshInstallPermissionFlagIfGranted() {
        val us = _state.value.updateState
        if (us.needsInstallPermission &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            getApplication<Application>().packageManager.canRequestPackageInstalls()
        ) {
            installReadyUpdateApk()
        }
    }

    private companion object {
        /** How long a saved paper list is trusted before the library is read again. */
        const val PYQ_CACHE_TTL_MS = 6 * 60 * 60 * 1000L
    }

    private fun notifyShortagesIfChanged(snapshot: Snapshot) {
        // One implementation, shared with the daily background check.
        ShortageNotifier.notifyIfChanged(getApplication(), snapshot, store)
        ArsdAlerts.notifyWeeklyDigestIfChanged(getApplication(), store, snapshot)
    }
}
