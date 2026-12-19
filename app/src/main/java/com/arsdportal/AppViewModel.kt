package com.arsdportal

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.arsdportal.core.CertificateProblemException
import com.arsdportal.core.LoginFailedException
import com.arsdportal.core.NetworkClient
import com.arsdportal.core.NetworkUnavailableException
import com.arsdportal.core.PortalCertificate
import com.arsdportal.core.PortalCertificateState
import com.arsdportal.core.PortalUnavailableException
import com.arsdportal.core.RequestCancelledException
import com.arsdportal.core.SessionExpiredException
import com.arsdportal.data.AcademicCalendarItem
import com.arsdportal.data.OpenRefresh
import com.arsdportal.data.RecordDiff
import com.arsdportal.data.ProfileImages
import com.arsdportal.data.ResultEntry
import com.arsdportal.data.AppUpdateInfo
import com.arsdportal.data.AppUpdateUiState
import com.arsdportal.data.AppUpdater
import com.arsdportal.data.ArticleDetail
import com.arsdportal.data.AutoTimetableResult
import com.arsdportal.data.CampusEventItem
import com.arsdportal.data.ChangelogNotes
import com.arsdportal.data.CrashLog
import com.arsdportal.data.LaunchTimes
import com.arsdportal.data.ClassSlot
import com.arsdportal.data.CollegeFeed
import com.arsdportal.data.CollegeFeedRepository
import com.arsdportal.data.FeedRead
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
import com.arsdportal.data.InstallLaunchResult
import com.arsdportal.data.LegalContent
import com.arsdportal.data.NoticeCategory
import com.arsdportal.data.PaperDetail
import com.arsdportal.data.PdfExporter
import com.arsdportal.data.PortalRepository
import com.arsdportal.data.PublicFetchOutcome
import com.arsdportal.data.PublicLoadNotice
import com.arsdportal.data.PublicSource
import com.arsdportal.data.QBankMatcher
import com.arsdportal.data.publicLoadNotice
import com.arsdportal.data.withNotice
import com.arsdportal.data.PyqSource
import com.arsdportal.data.QuestionPaperItem
import com.arsdportal.data.ScholarshipInfo
import com.arsdportal.data.SecureStore
import com.arsdportal.data.Snapshot
import com.arsdportal.data.StudyNoteItem
import com.arsdportal.data.SyllabusItem
import com.arsdportal.data.ThemeFamily
import com.arsdportal.data.ThemeMode
import com.arsdportal.data.TimetableCodec
import com.arsdportal.data.UpdateCancelToken
import com.arsdportal.data.UpdateCheckResult
import com.arsdportal.data.UpdateCopy
import com.arsdportal.data.UpdateInstall
import com.arsdportal.data.UpdatePacing
import com.arsdportal.data.UpdateStage
import com.arsdportal.data.UpdateInstallState
import com.arsdportal.data.UpdateInstallStatus
import com.arsdportal.notifications.ArsdAlerts
import com.arsdportal.notifications.ChannelPush
import com.arsdportal.notifications.PushRegistration
import com.arsdportal.notifications.ArsdSyncWorker
import com.arsdportal.notifications.UpdateCheckWorker
import com.arsdportal.widget.AttendanceWidget
import com.arsdportal.widget.NextClassWidget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.UUID

enum class PrimaryTab(val label: String) {
    HOME("Home"),
    ATTENDANCE("Attendance"),
    ACADEMICS("Academics"),
    NOTICES("Notices"),
    PROFILE("You")
}

enum class AcademicsTab(val label: String) {
    TIMETABLE("Timetable"),
    AUTO_TIMETABLE("Auto"),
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
        override val title = "You"
    }
    data object Results : AppRoute {
        override val parentTab = PrimaryTab.ACADEMICS
        override val title = "Results (SGPA & CGPA)"
    }
    data object Settings : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Settings"
    }
    data object ThemeGallery : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Themes"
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
    data object AcademicCalendar : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Academic calendar"
    }
    data object Societies : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Societies & clubs"
    }
    data object Terms : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Terms and Conditions"
    }
    data object Privacy : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Privacy Policy"
    }
    data object Disclaimer : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Disclaimer"
    }
    data object AboutUs : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "About Us"
    }
    data object Permissions : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Data and permissions"
    }
    data object About : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "About ARSD Campus"
    }
    data object Credits : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Credits and testers"
    }
    data object Grievance : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Grievance and contact"
    }
    data object ThirdParties : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Third-party services"
    }
    data object Accessibility : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Accessibility statement"
    }
    data object Copyright : AppRoute {
        override val parentTab = PrimaryTab.PROFILE
        override val title = "Copyright and trademark"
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
    // Whether the portal has a photograph and a signature for this student. Both are fetched
    // after sign-in and kept on the phone; a student who has uploaded neither sees neither.
    val hasPhoto: Boolean = false,
    val hasSignature: Boolean = false,
    // The college site's certificate could not be trusted. Nothing new can be fetched until the
    // college fixes it; what is on screen is saved data and says so.
    val certificateProblem: Boolean = false,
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
    /** The college's own channel, for the batch the enrollment names. */
    val feed: CollegeFeed? = null,
    val feedLoading: Boolean = false,
    val feedProblem: String? = null,
    val feedFetchedAt: Long = 0L,
    val eventsLoading: Boolean = false,
    val helpDeskContacts: List<HelpDeskContact> = emptyList(),
    /** One sentence per public screen when its list is not simply current. */
    val publicNotices: Map<PublicSource, PublicLoadNotice> = emptyMap(),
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
    /** The whole look the student picked; see [ThemeFamily]. */
    val themeFamily: ThemeFamily = ThemeFamily.DEFAULT,
    /**
     * Light by day and dark by night, on Indian time. Off unless enabled; decides only
     * light or dark, never which palette family is active.
     */
    val autoTheme: Boolean = false,
    val highContrast: Boolean = false,
    val alertsEnabled: Boolean = true,
    val examRemindersEnabled: Boolean = true,
    val updateAlertsEnabled: Boolean = false,
    /**
     * Whether the app may bring itself to the front after an update finishes. Off on a phone
     * that has not granted it, so the switch never claims something the phone will not do.
     */
    val updateOpenItself: Boolean = false,
    val targetAttendancePercent: Int = 67,
    /** How often the record is checked in the background, in minutes; 0 means never. */
    val recordSyncMinutes: Int = 60,
    /** A quiet note when a sync finds a real change in his own record. */
    val recordNotifications: Boolean = true,
    val transientMessage: String? = null,
    val updateState: AppUpdateUiState = AppUpdateUiState(),
    /** Updates wait for Wi-Fi instead of using the student's mobile data. */
    val updateWifiOnly: Boolean = false,
    /** The version whose "what's new" is being shown, or an empty string when nothing is. */
    val showWhatsNewFor: String = "",
    /** What that version changed, as lines the prompt can read out. */
    val whatsNewLines: List<String> = emptyList(),
    /** What the running version changed, and the few before it, from the app's own list. */
    val whatsNew: List<ChangelogNotes.Entry> = emptyList(),
    /** The SGPA and CGPA the college portal holds, as of the last read. */
    val results: ResultEntry? = null,
    val resultsLoading: Boolean = false,
    /** Why the results screen has nothing new to show, in the student's own terms. */
    val resultsProblem: String? = null
) {
    val currentRoute: AppRoute get() = backStack.lastOrNull() ?: AppRoute.Home
    val isSecondaryRoute: Boolean
        get() = when (currentRoute) {
            is AppRoute.SubjectDetail, AppRoute.Settings, AppRoute.ThemeGallery, AppRoute.CampusLinks,
            AppRoute.Results,
            AppRoute.HelpDesk, AppRoute.Scholarships,
            AppRoute.AcademicCalendar, AppRoute.Societies, AppRoute.About,
            AppRoute.Terms, AppRoute.Privacy, AppRoute.Disclaimer,
            AppRoute.AboutUs, AppRoute.Permissions, AppRoute.Credits,
            AppRoute.Grievance, AppRoute.ThirdParties, AppRoute.Accessibility, AppRoute.Copyright,
            is AppRoute.DocumentViewer, is AppRoute.WebPortal -> true
            else -> false
        }
}

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val store = SecureStore(app)
    private val repo = PortalRepository(store)
    @Volatile private var loginJob: Job? = null
    @Volatile private var syncJob: Job? = null
    @Volatile private var examJob: Job? = null
    @Volatile private var resultsJob: Job? = null
    @Volatile private var autoTimetableJob: Job? = null
    @Volatile private var noticeJob: Job? = null
    @Volatile private var feedJob: Job? = null
    @Volatile private var studyJob: Job? = null
    @Volatile private var pyqJob: Job? = null
    @Volatile private var syllabiJob: Job? = null
    @Volatile private var deptTimetablesJob: Job? = null
    @Volatile private var scholarshipsJob: Job? = null
    @Volatile private var calendarJob: Job? = null
    @Volatile private var eventsJob: Job? = null
    @Volatile private var helpDeskJob: Job? = null
    @Volatile private var societiesJob: Job? = null
    @Volatile private var departmentsJob: Job? = null
    @Volatile private var qbankJob: Job? = null
    @Volatile private var studyOpenJob: Job? = null
    @Volatile private var updateCheckJob: Job? = null
    @Volatile private var updateDownloadJob: Job? = null
    @Volatile private var activeDownloadCancelToken: UpdateCancelToken? = null
    @Volatile private var manualUpdateRequested = false
    @Volatile private var pendingBiometricToggle: Boolean? = null
    @Volatile private var pendingTimetableImport: String? = null
    private val accountEpoch = java.util.concurrent.atomic.AtomicLong(0L)
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    /** When the public pages were last read because the app came to the front. */
    private var lastPublicReadAt = 0L

    private val biometricAvailable: Boolean = checkBiometricSupport(app)
    private val initialSnap = store.loadSnapshot()
    private val initialNotices = store.loadNotices()
    private val initialPyq = PyqSource.decodeCache(store.pyqCache)
    private val restoredPendingUpdate = restorePendingUpdateState()
    // A stored record is enough to open the app. When the portal session has expired the
    // password is gone, and treating that as "not signed in" used to hide a perfectly
    // good saved record behind the login screen.
    private val initialSignedIn = store.hasLogin() || initialSnap != null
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
            hasPhoto = ProfileImages.has(app, signature = false),
            hasSignature = ProfileImages.has(app, signature = true),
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
            pyqPapers = initialPyq,
            notices = initialNotices.first,
            noticesFetchedAt = initialNotices.second,
            themeMode = store.themeMode,
            themeFamily = store.themeFamily,
            autoTheme = store.autoTheme,
            highContrast = store.highContrast,
            alertsEnabled = store.shortageAlerts,
            examRemindersEnabled = store.examReminders,
            updateAlertsEnabled = store.updateAlerts,
            updateOpenItself = store.updateOpenItself &&
                UpdateInstall.canOpenItselfWhenUpdateFinishes(app),
            targetAttendancePercent = store.targetAttendancePercent,
            recordSyncMinutes = store.recordSyncMinutes,
            recordNotifications = store.recordNotifications,
            whatsNew = ChangelogNotes.installed(app, BuildConfig.VERSION_NAME),
            results = store.loadResults(),
            updateWifiOnly = store.updateWifiOnly,
            updateState = restoredPendingUpdate.copy(
                wifiOnly = store.updateWifiOnly,
                skippedTag = store.skippedUpdateTag
            )
        )
    )
    val state: StateFlow<AppUiState> = _state

    init {
        ExamsRepository.init(app)
        if (initialSignedIn) {
            runCatching { PushRegistration.start(app, store) }
        }
        if (store.biometricLock && !biometricAvailable) {
            store.biometricLock = false
        }
        observeInstallStatus()
        // The background check runs whether or not the student wants a notification for it: the
        // answer is what makes the bar appear on the next open, and it costs one request twice a
        // day. The switch below only decides whether the shade is used.
        UpdateCheckWorker.schedule(app)
        if (initialSignedIn) {
            ArsdSyncWorker.schedule(app)
            loadExams(force = false)
            loadSyllabi(force = false)
            loadDepartmentTimetables(force = false)
            if (initialSnap != null && NetworkClient.isOnline(app)) {
                loadPyq(force = false)
                searchStudyNotes(defaultStudyQuery())
            }
        }
        refreshOnOpen()
        checkForUpdates(manual = false)
        registerConnectivityObserver(app)
        maybeShowWhatsNew()
    }

    /**
     * After an update, the first open of the new version says what changed. A fresh install
     * records the version without a prompt: there is nothing to compare against, and a new
     * student is already meeting the welcome screen.
     */
    private fun maybeShowWhatsNew() {
        val running = BuildConfig.VERSION_NAME
        val seen = runCatching { store.lastWhatsNewVersion }.getOrDefault("")
        if (seen.isBlank() || seen == running) {
            if (seen.isBlank()) runCatching { store.lastWhatsNewVersion = running }
            return
        }
        val lines = runCatching {
            ChangelogNotes.installed(getApplication(), running).firstOrNull()?.lines.orEmpty()
        }.getOrDefault(emptyList())
        if (lines.isEmpty()) {
            runCatching { store.lastWhatsNewVersion = running }
            return
        }
        _state.update { it.copy(showWhatsNewFor = running, whatsNewLines = lines) }
    }

    /** The student has read what changed, so it is not shown again for this version. */
    fun dismissWhatsNew() {
        runCatching { store.lastWhatsNewVersion = BuildConfig.VERSION_NAME }
        _state.update { it.copy(showWhatsNewFor = "", whatsNewLines = emptyList()) }
    }

    private fun restorePendingUpdateState(): AppUpdateUiState {
        val base = AppUpdateUiState(
            checkedAtMillis = store.lastUpdateCheckAt,
            installsItself = UpdateInstall.canAskForSilentInstall(getApplication())
        ).withKnownRelease()
        val raw = store.pendingUpdateJson
        if (raw.isBlank()) return restorePausedDownload(base)
        val parsed = runCatching {
            val o = JSONObject(raw)
            val info = AppUpdateInfo.fromJsonString(o.optString("info")) ?: return@runCatching null
            val path = o.optString("apkPath").trim().takeIf { it.isNotBlank() }
            val needsPerm = o.optBoolean("needsPerm", false)
            val file = path?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
            if (file == null || AppUpdater.compareVersions(info.versionName, BuildConfig.VERSION_NAME) <= 0) {
                store.pendingUpdateJson = ""
                if (file != null) runCatching { file.delete() }
                return@runCatching null
            }
            base.copy(
                available = info,
                downloadedApkPath = file.absolutePath,
                downloadedBytes = file.length(),
                totalBytes = file.length(),
                needsInstallPermission = needsPerm,
                showDialog = needsPerm
            )
        }.getOrNull()
        return parsed ?: restorePausedDownload(base)
    }

    /**
     * The release the last check found, read back from disk. Opening the app therefore shows the
     * update bar immediately; the check that follows only confirms it is still the newest.
     */
    private fun AppUpdateUiState.withKnownRelease(): AppUpdateUiState {
        val raw = store.updateKnownJson
        if (raw.isBlank()) return this
        val info = AppUpdateInfo.fromJsonString(raw) ?: run {
            store.updateKnownJson = ""
            return this
        }
        if (AppUpdater.compareVersions(info.versionName, BuildConfig.VERSION_NAME) <= 0) {
            store.updateKnownJson = ""
            return this
        }
        return copy(available = info)
    }

    /**
     * A download that the app closing stopped leaves its half file behind. Reading it here means
     * the prompt can say where it stopped and the next tap carries on, instead of the update
     * quietly starting again from nothing on a slow connection.
     */
    private fun restorePausedDownload(base: AppUpdateUiState): AppUpdateUiState {
        val raw = store.updateDownloadJson
        if (raw.isBlank()) return base
        val parsed = runCatching {
            val o = JSONObject(raw)
            val info = AppUpdateInfo.fromJsonString(o.optString("info")) ?: return@runCatching null
            if (AppUpdater.compareVersions(info.versionName, BuildConfig.VERSION_NAME) <= 0) {
                return@runCatching null
            }
            val part = AppUpdater.partFileFor(getApplication<Application>().cacheDir, info)
            val have = if (part.exists()) part.length() else 0L
            if (have <= 0L) return@runCatching null
            base.copy(
                available = info,
                pausedBytes = have,
                downloadedBytes = have,
                totalBytes = if (info.apkSizeBytes > 0L) info.apkSizeBytes else have
            )
        }.getOrNull()
        if (parsed == null) store.updateDownloadJson = ""
        return parsed ?: base
    }

    private fun persistPendingUpdate(info: AppUpdateInfo?, apkPath: String?, needsPerm: Boolean) {
        if (info == null || apkPath.isNullOrBlank()) {
            store.pendingUpdateJson = ""
            return
        }
        store.pendingUpdateJson = JSONObject().apply {
            put("info", info.toJsonString())
            put("apkPath", apkPath)
            put("needsPerm", needsPerm)
        }.toString()
    }

    private fun observeInstallStatus() {
        viewModelScope.launch {
            UpdateInstallState.status.collect { st ->
                when (st) {
                    UpdateInstallStatus.Idle -> Unit
                    UpdateInstallStatus.PendingUserAction -> {
                        _state.update {
                            it.copy(
                                updateState = it.updateState.copy(
                                    installing = true,
                                    error = null,
                                    stage = UpdateStage.Installing,
                                    failedStep = null
                                )
                            )
                        }
                    }
                    UpdateInstallStatus.Success -> {
                        store.pendingUpdateJson = ""
                        _state.update {
                            it.copy(
                                updateState = it.updateState.copy(
                                    installing = false,
                                    downloadedApkPath = null,
                                    needsInstallPermission = false,
                                    manualInstallNeeded = false,
                                    manualInstallReason = null,
                                    showDialog = false,
                                    error = null,
                                    stage = UpdateStage.Idle,
                                    failedStep = null
                                )
                            )
                        }
                        showTransient("ARSD Campus updated.")
                    }
                    is UpdateInstallStatus.Failed -> {
                        if (st.discardApk) {
                            // The file cannot be installed. Drop it and its saved record so the
                            // prompt offers a fresh download instead of retrying the same file.
                            // Deleting cache files is disk work, so it stays off the main thread.
                            withContext(Dispatchers.IO) {
                                UpdateInstallState.cleanPendingApk(getApplication())
                            }
                        }
                        _state.update {
                            val us = it.updateState
                            it.copy(
                                updateState = when {
                                    st.discardApk -> us.copy(
                                        installing = false,
                                        downloadedApkPath = null,
                                        downloadedBytes = 0L,
                                        totalBytes = 0L,
                                        needsInstallPermission = false,
                                        manualInstallNeeded = false,
                                        manualInstallReason = null,
                                        error = st.message,
                                        stage = UpdateStage.Failed,
                                        failedStep = "Install"
                                    )
                                    st.manualInstall -> us.copy(
                                        installing = false,
                                        manualInstallNeeded = true,
                                        manualInstallReason = st.message,
                                        error = null,
                                        stage = UpdateStage.ReadyToInstall,
                                        failedStep = null
                                    )
                                    else -> us.copy(
                                        installing = false,
                                        error = st.message,
                                        stage = UpdateStage.Failed,
                                        failedStep = "Install"
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    private fun refreshWidgetsAsync() {
        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            AttendanceWidget.refresh(app)
            NextClassWidget.refresh(app)
        }
    }

    private fun registerConnectivityObserver(context: Context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                viewModelScope.launch {
                    val wasOffline = _state.value.isOffline
                    _state.update { it.copy(isOffline = false) }
                    if (wasOffline) {
                        val cur = _state.value
                        if (cur.signedIn && !cur.sessionExpired) refreshIfStale()
                        if (cur.notices.isEmpty()) loadNotices(force = false)
                        if (cur.exams == null) loadExams(force = false)
                    }
                }
            }

            override fun onLost(network: Network) {
                viewModelScope.launch {
                    val offline = !NetworkClient.isOnline(getApplication())
                    _state.update { it.copy(isOffline = offline) }
                }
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
        _state.update { it.copy(backStack = listOf(root)) }
        if (tab == PrimaryTab.NOTICES) {
            ChannelPush.resetUnreadCount(getApplication())
            if (_state.value.notices.isEmpty()) {
                loadNotices(force = false)
            }
        }
        if (tab == PrimaryTab.ACADEMICS) {
            onEnterAcademics(_state.value.academicsTab)
        }
    }

    fun openAcademicsSubTab(tab: AcademicsTab) {
        _state.update { it.copy(academicsTab = tab, backStack = listOf(AppRoute.Academics(tab))) }
        onEnterAcademics(tab)
    }

    fun selectAcademicsTab(tab: AcademicsTab) {
        // Switching tabs drops anything the previous tab had opened, so back from the new
        // tab cannot walk into a sub-screen of the tab the student just left.
        val prefix = _state.value.backStack.takeWhile { it !is AppRoute.Academics }
        val currentStack = prefix + AppRoute.Academics(tab)
        _state.update { it.copy(academicsTab = tab, backStack = currentStack) }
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
                if (_state.value.pyqPapers.isEmpty()) loadPyq()
            }
            AcademicsTab.EXAMS -> loadExams(force = false)
            else -> Unit
        }
    }

    fun navigateTo(route: AppRoute) {
        _state.update { cur ->
            if (cur.backStack.lastOrNull() == route) return@update cur
            val nextTab = (route as? AppRoute.Academics)?.tab ?: cur.academicsTab
            cur.copy(backStack = cur.backStack + route, academicsTab = nextTab)
        }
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
        _state.update { cur ->
            val stack = cur.backStack.filterNot { it is AppRoute.SubjectDetail }
                .dropLastWhile { it is AppRoute.Academics } + AppRoute.Academics(AcademicsTab.STUDY)
            cur.copy(academicsTab = AcademicsTab.STUDY, backStack = stack)
        }
        if (_state.value.pyqPapers.isEmpty()) loadPyq()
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
        if (!force && (scholarshipsJob?.isActive == true || _state.value.scholarshipsLoading)) return
        if (force) scholarshipsJob?.cancel()
        lateinit var launched: Job
        launched = viewModelScope.launch {
            _state.update { it.copy(scholarshipsLoading = true) }
            try {
                val fetched = repo.fetchScholarships(force = force)
                _state.update {
                    it.copy(
                        scholarships = fetched.items,
                        publicNotices = it.publicNotices.withNotice(
                            PublicSource.Scholarships,
                            publicLoadNotice(PublicSource.Scholarships, fetched.items.size, fetched.outcome)
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update {
                    it.copy(
                        publicNotices = it.publicNotices.withNotice(
                            PublicSource.Scholarships,
                            publicLoadNotice(PublicSource.Scholarships, it.scholarships.size, PublicFetchOutcome.Failed)
                        )
                    )
                }
            } finally {
                if (scholarshipsJob === launched) {
                    _state.update { it.copy(scholarshipsLoading = false) }
                }
            }
        }
        scholarshipsJob = launched
    }

    /**
     * Reads SGPA and CGPA from the college portal's result page for one part.
     * Guarded by [accountEpoch] so an in-flight read cannot leak across sign-out or account switch.
     */
    fun loadResults(part: String? = null, force: Boolean = false) {
        val target = part?.trim().orEmpty()
        if (resultsJob?.isActive == true) {
            if (!force) return
            resultsJob?.cancel()
        }
        if (!store.hasLogin() && !_state.value.signedIn) {
            _state.update {
                it.copy(resultsProblem = "Sign in to read your results from the college portal.")
            }
            return
        }
        val epoch = accountEpoch.get()
        lateinit var launched: Job
        launched = viewModelScope.launch {
            _state.update { it.copy(resultsLoading = true, resultsProblem = null) }
            try {
                val entry = repo.fetchResults(target.ifBlank { null })
                if (accountEpoch.get() != epoch || !_state.value.signedIn) return@launch
                store.saveResults(entry)
                _state.update { it.copy(results = entry, resultsProblem = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: SessionExpiredException) {
                if (accountEpoch.get() != epoch) return@launch
                _state.update {
                    it.copy(
                        sessionExpired = true,
                        resultsProblem = "The portal session has expired. Sign in again to read your results."
                    )
                }
            } catch (_: Exception) {
                if (accountEpoch.get() != epoch) return@launch
                _state.update {
                    it.copy(resultsProblem = "The college portal did not return your results just now.")
                }
            } finally {
                if (resultsJob === launched) {
                    _state.update { it.copy(resultsLoading = false) }
                }
            }
        }
        resultsJob = launched
    }

    /** Switches the results screen to another part (year). */
    fun selectResultsPart(part: String) = loadResults(part = part, force = true)

    fun loadCalendar(force: Boolean = false) {
        if (!force && (calendarJob?.isActive == true || _state.value.calendarLoading)) return
        if (force) calendarJob?.cancel()
        lateinit var launched: Job
        launched = viewModelScope.launch {
            _state.update { it.copy(calendarLoading = true) }
            try {
                val fetched = repo.fetchCalendar(force = force)
                _state.update {
                    it.copy(
                        calendarItems = fetched.items,
                        publicNotices = it.publicNotices.withNotice(
                            PublicSource.Calendar,
                            publicLoadNotice(PublicSource.Calendar, fetched.items.size, fetched.outcome)
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update {
                    it.copy(
                        publicNotices = it.publicNotices.withNotice(
                            PublicSource.Calendar,
                            publicLoadNotice(PublicSource.Calendar, it.calendarItems.size, PublicFetchOutcome.Failed)
                        )
                    )
                }
            } finally {
                if (calendarJob === launched) {
                    _state.update { it.copy(calendarLoading = false) }
                }
            }
        }
        calendarJob = launched
    }

    fun loadFeed(force: Boolean = false) {
        if (!force && (_state.value.feedLoading || _state.value.feed != null)) return
        if (force) feedJob?.cancel()
        lateinit var launched: Job
        launched = viewModelScope.launch {
            _state.update { it.copy(feedLoading = true) }
            try {
                val cached = CollegeFeedRepository.readCached(getApplication())
                if (cached != null && _state.value.feed == null) {
                    _state.update {
                        it.copy(
                            feed = cached,
                            feedFetchedAt = CollegeFeedRepository.cachedAtMillis(getApplication())
                        )
                    }
                }
                val read = try {
                    CollegeFeedRepository.refresh(getApplication())
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
                when (read) {
                    is FeedRead.Read -> _state.update {
                        it.copy(feed = read.feed, feedProblem = null, feedFetchedAt = System.currentTimeMillis())
                    }
                    is FeedRead.Unreadable -> _state.update { it.copy(feedProblem = read.reason) }
                    null -> _state.update { it.copy(feedProblem = "The channel could not be read just now.") }
                }
            } finally {
                if (feedJob === launched) {
                    _state.update { it.copy(feedLoading = false) }
                }
            }
        }
        feedJob = launched
    }

    fun loadEvents(force: Boolean = false) {
        if (!force && (eventsJob?.isActive == true || _state.value.eventsLoading)) return
        if (force) eventsJob?.cancel()
        lateinit var launched: Job
        launched = viewModelScope.launch {
            _state.update { it.copy(eventsLoading = true) }
            try {
                val fetched = repo.fetchEvents(force = force)
                _state.update {
                    it.copy(
                        events = fetched.items,
                        publicNotices = it.publicNotices.withNotice(
                            PublicSource.Events,
                            publicLoadNotice(PublicSource.Events, fetched.items.size, fetched.outcome)
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update {
                    it.copy(
                        publicNotices = it.publicNotices.withNotice(
                            PublicSource.Events,
                            publicLoadNotice(PublicSource.Events, it.events.size, PublicFetchOutcome.Failed)
                        )
                    )
                }
            } finally {
                if (eventsJob === launched) {
                    _state.update { it.copy(eventsLoading = false) }
                }
            }
        }
        eventsJob = launched
    }

    fun loadHelpDesk(force: Boolean = false) {
        if (!force && (helpDeskJob?.isActive == true || _state.value.helpDeskLoading)) return
        if (force) helpDeskJob?.cancel()
        lateinit var launched: Job
        launched = viewModelScope.launch {
            _state.update { it.copy(helpDeskLoading = true) }
            try {
                val fetched = repo.fetchHelpDesk(force = force)
                _state.update {
                    it.copy(
                        helpDeskContacts = fetched.items,
                        publicNotices = it.publicNotices.withNotice(
                            PublicSource.HelpDesk,
                            publicLoadNotice(PublicSource.HelpDesk, fetched.items.size, fetched.outcome)
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update {
                    it.copy(
                        publicNotices = it.publicNotices.withNotice(
                            PublicSource.HelpDesk,
                            publicLoadNotice(PublicSource.HelpDesk, it.helpDeskContacts.size, PublicFetchOutcome.Failed)
                        )
                    )
                }
            } finally {
                if (helpDeskJob === launched) {
                    _state.update { it.copy(helpDeskLoading = false) }
                }
            }
        }
        helpDeskJob = launched
    }

    fun loadSyllabi(force: Boolean = false) {
        if (force) syllabiJob?.cancel()
        else if (syllabiJob?.isActive == true || _state.value.syllabiLoading) return
        lateinit var launched: Job
        launched = viewModelScope.launch {
            _state.update { it.copy(syllabiLoading = true) }
            try {
                val fetched = repo.fetchSyllabi(force = force)
                _state.update {
                    it.copy(
                        syllabi = fetched.items,
                        publicNotices = it.publicNotices.withNotice(
                            PublicSource.Syllabi,
                            publicLoadNotice(PublicSource.Syllabi, fetched.items.size, fetched.outcome)
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update {
                    it.copy(
                        publicNotices = it.publicNotices.withNotice(
                            PublicSource.Syllabi,
                            publicLoadNotice(PublicSource.Syllabi, it.syllabi.size, PublicFetchOutcome.Failed)
                        )
                    )
                }
            } finally {
                if (syllabiJob === launched) {
                    _state.update { it.copy(syllabiLoading = false) }
                }
            }
        }
        syllabiJob = launched
    }

    fun loadSocieties(force: Boolean = false) {
        if (!force && (societiesJob?.isActive == true || _state.value.societiesLoading)) return
        if (force) societiesJob?.cancel()
        lateinit var launched: Job
        launched = viewModelScope.launch {
            _state.update { it.copy(societiesLoading = true) }
            try {
                val fetched = repo.fetchSocieties(force = force)
                _state.update {
                    it.copy(
                        societies = fetched.items,
                        publicNotices = it.publicNotices.withNotice(
                            PublicSource.Societies,
                            publicLoadNotice(PublicSource.Societies, fetched.items.size, fetched.outcome)
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update {
                    it.copy(
                        publicNotices = it.publicNotices.withNotice(
                            PublicSource.Societies,
                            publicLoadNotice(PublicSource.Societies, it.societies.size, PublicFetchOutcome.Failed)
                        )
                    )
                }
            } finally {
                if (societiesJob === launched) {
                    _state.update { it.copy(societiesLoading = false) }
                }
            }
        }
        societiesJob = launched
    }

    fun loadDepartments(force: Boolean = false) {
        if (!force && (departmentsJob?.isActive == true || _state.value.departmentsLoading)) return
        if (force) departmentsJob?.cancel()
        lateinit var launched: Job
        launched = viewModelScope.launch {
            _state.update { it.copy(departmentsLoading = true) }
            try {
                val online = NetworkClient.isOnline(getApplication())
                val fetched = repo.fetchDepartments(force = force)
                _state.update {
                    it.copy(
                        departments = fetched.items,
                        departmentsFetched = fetched.items.isNotEmpty() || online,
                        publicNotices = it.publicNotices.withNotice(
                            PublicSource.Departments,
                            publicLoadNotice(PublicSource.Departments, fetched.items.size, fetched.outcome)
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update {
                    it.copy(
                        publicNotices = it.publicNotices.withNotice(
                            PublicSource.Departments,
                            publicLoadNotice(PublicSource.Departments, it.departments.size, PublicFetchOutcome.Failed)
                        )
                    )
                }
            } finally {
                if (departmentsJob === launched) {
                    _state.update { it.copy(departmentsLoading = false) }
                }
            }
        }
        departmentsJob = launched
    }

    private fun defaultStudyQuery(): String {
        val snap = _state.value.snapshot ?: return ""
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
            .ifBlank { "" }
    }

    fun searchStudyNotes(query: String = _state.value.studyQuery) {
        val q = query.trim().ifBlank { defaultStudyQuery() }
        if (q.isBlank()) {
            // Nothing to search for and nothing of the student's own to fall back on. Searching
            // for an invented subject would show every student the same course, so the screen is
            // left empty and says so.
            studyJob?.cancel()
            _state.update {
                it.copy(studyNotes = emptyList(), studyQuery = "", studyNotesLoading = false)
            }
            return
        }
        studyJob?.cancel()
        lateinit var launched: Job
        launched = viewModelScope.launch {
            val epoch = accountEpoch.get()
            _state.update { it.copy(studyQuery = q, studyNotesLoading = true) }
            try {
                val items = try {
                    repo.searchStudyNotes(q)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    emptyList()
                }
                if (accountEpoch.get() == epoch) {
                    _state.update { it.copy(studyNotes = items) }
                }
            } finally {
                if (studyJob === launched) {
                    _state.update { it.copy(studyNotesLoading = false) }
                }
            }
        }
        studyJob = launched
    }

    /**
     * Loads previous year papers for whoever is signed in: the course and paper names come
     * from their own portal session, so nothing here is specific to one course. A cached list
     * is shown immediately and never replaced by an empty screen when a fetch fails.
     */
    fun loadPyq(force: Boolean = false) {
        if (_state.value.pyqLoading && !force) return
        val snap = _state.value.snapshot ?: return
        val cached = PyqSource.decodeCache(store.pyqCache)
        val cacheAge = System.currentTimeMillis() - store.pyqCacheAt
        if (cached.isNotEmpty() && _state.value.pyqPapers.isEmpty()) {
            _state.update { it.copy(pyqPapers = cached) }
        }
        // A fresh cache is used as it is. Walking the library on every visit was slow and
        // pointless, since papers do not change between one visit and the next.
        if (!force && cached.isNotEmpty() && cacheAge in 0 until PYQ_CACHE_TTL_MS) {
            _state.update { it.copy(pyqMessage = null) }
            return
        }
        pyqJob?.cancel()
        val epoch = accountEpoch.get()
        lateinit var launched: Job
        launched = viewModelScope.launch {
            _state.update { it.copy(pyqLoading = true) }
            val paperNames = (snap.papers.map { it.paperName } + snap.attendance.map { it.paperName })
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
            val semester = CourseTimetableEngine.parseSemesterToken(snap.profile.semester) ?: 0
            val result = try {
                repo.fetchPyqPapers(snap.profile.courseName, paperNames, semester)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                CollegeWebsiteClient.PyqResult.Failed("Could not read the question paper library.")
            }
            if (accountEpoch.get() != epoch || pyqJob !== launched) return@launch
            when (result) {
                is CollegeWebsiteClient.PyqResult.Papers -> {
                    store.pyqCache = PyqSource.encodeCache(result.papers)
                    store.pyqCacheAt = System.currentTimeMillis()
                    _state.update {
                        it.copy(
                            pyqLoading = false,
                            pyqPapers = result.papers,
                            pyqCourseLabel = result.courseLabel,
                            pyqMessage = if (result.papers.isEmpty()) {
                                "The library has nothing for your papers in this semester yet."
                            } else null
                        )
                    }
                }
                CollegeWebsiteClient.PyqResult.CourseNotCarried -> {
                    _state.update {
                        it.copy(
                            pyqLoading = false,
                            pyqMessage = "The question paper library does not carry your course yet."
                        )
                    }
                }
                is CollegeWebsiteClient.PyqResult.Failed -> {
                    _state.update {
                        it.copy(
                            pyqLoading = false,
                            pyqMessage = result.message
                        )
                    }
                }
            }
        }
        pyqJob = launched
    }

    fun loadDuQBank() {
        if (qbankJob?.isActive == true || _state.value.qbankLoading) return
        val epoch = accountEpoch.get()
        lateinit var launched: Job
        launched = viewModelScope.launch {
            _state.update { it.copy(qbankLoading = true) }
            try {
                val items = try {
                    repo.fetchLatestDuQBank()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    emptyList()
                }
                if (accountEpoch.get() == epoch) {
                    _state.update { it.copy(qbankItems = papersThatAreHis(items)) }
                }
            } finally {
                if (qbankJob === launched) {
                    _state.update { it.copy(qbankLoading = false) }
                }
            }
        }
        qbankJob = launched
    }

    /** Student's papers normalized cleanly for strict QBankMatcher matching. */
    private fun studentPapersForQBank(): List<PaperDetail> {
        val snap = _state.value.snapshot ?: return emptyList()
        val byCode = LinkedHashMap<String, PaperDetail>()
        snap.papers.forEach { p ->
            val key = QBankMatcher.normalizeCode(p.paperCode).ifBlank { QBankMatcher.normalizeTitle(p.paperName) }
            if (key.isNotBlank()) byCode[key] = p
        }
        snap.marks.forEach { m ->
            val key = QBankMatcher.normalizeCode(m.paperCode).ifBlank { QBankMatcher.normalizeTitle(m.paperName) }
            if (key.isNotBlank() && !byCode.containsKey(key)) {
                byCode[key] = PaperDetail(paperCode = m.paperCode, paperName = m.paperName)
            }
        }
        snap.attendance.forEach { a ->
            val key = QBankMatcher.normalizeCode(a.paperCode).ifBlank { QBankMatcher.normalizeTitle(a.paperName) }
            if (key.isNotBlank() && !byCode.containsKey(key)) {
                byCode[key] = PaperDetail(paperCode = a.paperCode, paperName = a.paperName)
            }
        }
        return byCode.values.toList()
    }

    private fun papersThatAreHis(items: List<QuestionPaperItem>): List<QuestionPaperItem> {
        val papers = studentPapersForQBank()
        if (papers.isEmpty()) return emptyList()
        return items.filter { QBankMatcher.match(it, papers) != null }
    }

    fun openStudyNote(note: StudyNoteItem) {
        val epoch = accountEpoch.get()
        studyOpenJob?.cancel()
        studyOpenJob = viewModelScope.launch {
            showTransient("Opening ${note.title.take(32)}...")
            val pdfUrl = try {
                repo.resolveStudyNotePdf(note.detailUrl)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (accountEpoch.get() != epoch || !_state.value.signedIn) return@launch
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
        val epoch = accountEpoch.get()
        studyOpenJob?.cancel()
        studyOpenJob = viewModelScope.launch {
            showTransient("Opening ${item.upc.ifBlank { "PYQ" }}...")
            val pdfUrl = try {
                repo.resolveQBankPdf(item.detailUrl)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (accountEpoch.get() != epoch || !_state.value.signedIn) return@launch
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
        val snapProfile = _state.value.snapshot?.profile
        _state.update { cur ->
            cur.copy(
                needsReauth = true,
                savedRoll = cur.savedRoll.ifBlank { snapProfile?.collegeRoll.orEmpty() },
                savedName = cur.savedName.ifBlank { snapProfile?.name.orEmpty() },
                loginError = "Your portal session expired. Enter your password to sign in again."
            )
        }
    }

    fun dismissReauth() {
        if (_state.value.snapshot != null) {
            _state.update { cur ->
                cur.copy(
                    needsReauth = false,
                    loginError = null,
                    savedRoll = if (store.rememberIdentity) store.lastRoll else "",
                    savedName = if (store.rememberIdentity) store.lastName else ""
                )
            }
        }
    }

    suspend fun loadArticleDetail(url: String): ArticleDetail = repo.fetchArticleDetail(url)

    suspend fun downloadDocumentBytes(url: String, bypassCache: Boolean = false): ByteArray? =
        repo.downloadBytes(url, bypassCache = bypassCache)

    fun navigateBack(): Boolean {
        var popped = false
        _state.update { cur ->
            val stack = cur.backStack
            if (stack.size <= 1) return@update cur
            popped = true
            val nextStack = stack.dropLast(1)
            val revealed = nextStack.lastOrNull() as? AppRoute.Academics
            cur.copy(
                backStack = nextStack,
                academicsTab = revealed?.tab ?: cur.academicsTab
            )
        }
        return popped
    }

    // ---- Authentication ----

    fun signIn(roll: String, name: String, password: String) {
        if (loginJob?.isActive == true || _state.value.loginBusy) return
        val cleanRoll = roll.trim().replace(Regex("\\s+"), " ")
        val cleanName = name.trim().replace(Regex("\\s+"), " ")
        if (cleanRoll.isBlank() || cleanName.isBlank() || password.isBlank()) {
            _state.update {
                it.copy(loginError = "Enter your college roll number, full name, and portal password.")
            }
            return
        }
        if (!NetworkClient.isOnline(getApplication())) {
            _state.update {
                it.copy(
                    isOffline = true,
                    loginBusy = false,
                    loginStage = null,
                    loginError = "No internet connection. Connect to Wi-Fi or mobile data and try again."
                )
            }
            return
        }
        loginJob = viewModelScope.launch {
            val prevRoll = _state.value.snapshot?.profile?.collegeRoll?.trim().orEmpty()
            val epoch = accountEpoch.incrementAndGet()
            _state.update {
                it.copy(
                    loginBusy = true,
                    loginStage = "Connecting to ARSD portal...",
                    loginError = null,
                    certificateProblem = false
                )
            }
            try {
                val snap = repo.signIn(cleanRoll, cleanName, password) { stage ->
                    _state.update { it.copy(loginStage = stage) }
                }
                val newRoll = snap.profile.collegeRoll.trim().ifBlank { cleanRoll }
                val switchedAccount = prevRoll.isNotBlank() && !prevRoll.equals(newRoll, ignoreCase = true)
                if (switchedAccount) {
                    resultsJob?.cancel()
                    store.timetableJson = ""
                    store.saveExams(ExamResult())
                    store.saveAutoTimetable(AutoTimetableResult())
                    store.clearResults()
                    store.pyqCache = ""
                    store.pyqCacheAt = 0L
                    store.lastShortageSignature = ""
                    store.lastExamReminderSignature = ""
                    store.lastWeeklyDigestAt = 0L
                    store.teacherDirectory = ""
                    store.teacherDirectoryAt = 0L
                    com.arsdportal.data.ProfileImages.forget(getApplication())
                }
                val firstLogin = !store.firstLoginWelcomeShown
                _state.update { cur ->
                    cur.copy(
                        onboardingComplete = true,
                        showFirstLoginWelcome = firstLogin,
                        loginBusy = false,
                        loginStage = null,
                        loginError = null,
                        certificateProblem = false,
                        signedIn = true,
                        needsReauth = false,
                        sessionExpired = false,
                        savedRoll = if (store.rememberIdentity) cleanRoll else "",
                        savedName = if (store.rememberIdentity) cleanName else "",
                        unlocked = true,
                        snapshot = snap,
                        hasPhoto = if (switchedAccount) false else cur.hasPhoto,
                        hasSignature = if (switchedAccount) false else cur.hasSignature,
                        classes = if (switchedAccount) emptyList() else cur.classes,
                        exams = if (switchedAccount) null else cur.exams,
                        autoTimetable = if (switchedAccount) null else cur.autoTimetable,
                        results = if (switchedAccount) null else cur.results,
                        resultsLoading = if (switchedAccount) false else cur.resultsLoading,
                        resultsProblem = if (switchedAccount) null else cur.resultsProblem,
                        pyqPapers = if (switchedAccount) emptyList() else cur.pyqPapers,
                        pyqCourseLabel = if (switchedAccount) "" else cur.pyqCourseLabel,
                        pyqMessage = if (switchedAccount) null else cur.pyqMessage,
                        qbankItems = if (switchedAccount) emptyList() else cur.qbankItems,
                        studyNotes = if (switchedAccount) emptyList() else cur.studyNotes,
                        studyQuery = if (switchedAccount) "" else cur.studyQuery,
                        freshness = DataFreshness.FRESH,
                        syncError = null,
                        backStack = listOf(AppRoute.Home)
                    )
                }
                refreshWidgetsAsync()
                ArsdSyncWorker.schedule(getApplication())
                runCatching { PushRegistration.start(getApplication(), store) }
                launch {
                    ProfileImages.refresh(getApplication(), snap.profile.collegeRoll)
                    if (accountEpoch.get() == epoch && _state.value.signedIn) {
                        _state.update {
                            it.copy(
                                hasPhoto = ProfileImages.has(getApplication(), signature = false),
                                hasSignature = ProfileImages.has(getApplication(), signature = true)
                            )
                        }
                    }
                }
                loadFeed(force = false)
                loadNotices(force = false)
                loadEvents(force = false)
                loadDepartmentTimetables(force = false)
                loadSyllabi(force = false)
                loadExams(force = false)
                loadPyq(force = false)
                searchStudyNotes(defaultStudyQuery())
            } catch (e: LoginFailedException) {
                _state.update { it.copy(loginBusy = false, loginStage = null, loginError = com.arsdportal.core.PlainLanguage.forFailure(e)) }
            } catch (e: CertificateProblemException) {
                // Never continue a session over plain HTTP. Reset loginBusy so the form stays usable.
                repo.clearAuthOnly()
                _state.update { cur ->
                    cur.copy(
                        loginBusy = false,
                        loginStage = null,
                        loginError = com.arsdportal.core.PlainLanguage.forFailure(e),
                        syncing = false,
                        syncStage = null,
                        certificateProblem = true,
                        sessionExpired = cur.signedIn,
                        freshness = if (cur.snapshot != null) DataFreshness.CACHED else DataFreshness.FAILED,
                        syncError = null
                    )
                }
            } catch (_: NetworkUnavailableException) {
                if (_state.value.snapshot != null) {
                    showTransient("No connection, so nothing new was fetched. Showing saved data.")
                }
                _state.update {
                    it.copy(
                        loginBusy = false,
                        loginStage = null,
                        loginError = "No internet connection. Check Wi-Fi or mobile data and try again."
                    )
                }
            } catch (e: PortalUnavailableException) {
                _state.update {
                    it.copy(
                        loginBusy = false,
                        loginStage = null,
                        loginError = com.arsdportal.core.PlainLanguage.forFailure(e)
                    )
                }
            } catch (_: RequestCancelledException) {
                _state.update { it.copy(loginBusy = false, loginStage = null, loginError = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update {
                    it.copy(
                        loginBusy = false,
                        loginStage = null,
                        loginError = "Could not sign in right now. Please try again shortly."
                    )
                }
            }
        }
    }

    fun cancelSignIn() {
        runCatching { repo.cancelSignIn() }
        loginJob?.cancel()
        _state.update { it.copy(loginBusy = false, loginStage = null) }
    }

    fun setRememberIdentity(enabled: Boolean) {
        store.rememberIdentity = enabled
        if (!enabled) {
            store.lastRoll = ""
            store.lastName = ""
        }
        _state.update {
            it.copy(
                rememberIdentity = enabled,
                savedRoll = if (enabled) store.lastRoll else "",
                savedName = if (enabled) store.lastName else ""
            )
        }
    }

    fun signOut() {
        accountEpoch.incrementAndGet()
        pendingBiometricToggle = null
        pendingTimetableImport = null
        loginJob?.cancel()
        syncJob?.cancel()
        examJob?.cancel()
        resultsJob?.cancel()
        autoTimetableJob?.cancel()
        noticeJob?.cancel()
        feedJob?.cancel()
        studyJob?.cancel()
        pyqJob?.cancel()
        syllabiJob?.cancel()
        deptTimetablesJob?.cancel()
        scholarshipsJob?.cancel()
        calendarJob?.cancel()
        eventsJob?.cancel()
        helpDeskJob?.cancel()
        societiesJob?.cancel()
        departmentsJob?.cancel()
        qbankJob?.cancel()
        studyOpenJob?.cancel()

        repo.beginSignOutSession()
        val app = getApplication<Application>()
        store.clearAccountData()
        ArsdSyncWorker.cancel(app)
        ArsdAlerts.cancelAll(app)
        ChannelPush.resetUnreadCount(app)
        com.arsdportal.data.CrashLog.clear(app)
        com.arsdportal.data.ProfileImages.forget(app)

        _state.update { prev ->
            AppUiState(
                onboardingComplete = store.disclaimerAccepted && store.acceptedDisclaimerVersion >= LegalContent.CURRENT_LEGAL_VERSION,
                signedIn = false,
                savedRoll = if (store.rememberIdentity) store.lastRoll else "",
                savedName = if (store.rememberIdentity) store.lastName else "",
                rememberIdentity = store.rememberIdentity,
                unlocked = true,
                biometricLock = false,
                biometricAvailable = biometricAvailable,
                isOffline = !NetworkClient.isOnline(app),
                notices = prev.notices,
                newNoticeIds = prev.newNoticeIds,
                noticesFetchedAt = prev.noticesFetchedAt,
                deptTimetables = prev.deptTimetables,
                events = prev.events,
                calendarItems = prev.calendarItems,
                themeMode = store.themeMode,
                themeFamily = store.themeFamily,
                autoTheme = store.autoTheme,
                highContrast = store.highContrast,
                alertsEnabled = store.shortageAlerts,
                examRemindersEnabled = store.examReminders,
                updateAlertsEnabled = store.updateAlerts,
                updateOpenItself = store.updateOpenItself &&
                    UpdateInstall.canOpenItselfWhenUpdateFinishes(app),
                targetAttendancePercent = store.targetAttendancePercent,
                recordSyncMinutes = store.recordSyncMinutes,
                recordNotifications = store.recordNotifications,
                whatsNew = prev.whatsNew,
                results = null,
                resultsLoading = false,
                resultsProblem = null,
                updateState = prev.updateState,
                transientMessage = "Signed out. Saved portal data has been cleared from this phone."
            )
        }
        refreshWidgetsAsync()
        viewModelScope.launch {
            try {
                PushRegistration.forget(app, store)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                Unit
            }
            try {
                repo.signOut()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                Unit
            }
        }
    }

    // ---- Portal Sync ----

    /**
     * Every page that reads something online, refreshed from one Refresh. Each loader keeps its
     * own saved copy, so a page whose host is down stays readable instead of emptying.
     */
    private fun refreshEveryPage() {
        loadNotices(force = true)
        loadEvents(force = true)
        loadFeed(force = true)
        loadScholarships(force = true)
        loadCalendar(force = true)
        loadHelpDesk(force = true)
        loadSocieties(force = true)
        loadDepartments(force = true)
        loadDuQBank()
        loadDepartmentTimetables(force = true)
        // The date sheet answers to its own three-day age, not to a refresh: it does not change
        // between one tap and the next, and re-reading it on every refresh was pure waste.
        loadExams(force = false)
        loadSyllabi(force = true)
        if (_state.value.academicsTab == AcademicsTab.AUTO_TIMETABLE) {
            loadAutoTimetable(force = true)
        }
    }

    fun refreshIfStale() {
        // Background auto-sync only runs when credentials exist; saved offline records stay visible until user taps Refresh.
        if (store.hasLogin() && repo.isSyncNeeded()) {
            refresh(force = false, userInitiated = false)
        }
    }

    /**
     * Everything, read again because the app came to the front: what the college has published and
     * the student's own record. Opening the app is him asking what is true now, not for the copy he
     * read this morning.
     *
     * The saved copy is on screen the whole time. Every loader keeps its own copy and replaces it
     * only when a real answer arrives, and the record does the same, so a slow college site leaves
     * the screen readable and says in one line what happened.
     *
     * A floor of a couple of minutes stops a student who closes and reopens the app from signing in
     * to the portal again for nothing.
     */
    fun refreshOnOpen() {
        val cur = _state.value
        if (!cur.onboardingComplete) return
        if (cur.signedIn && cur.biometricLock && !cur.unlocked) return
        val now = System.currentTimeMillis()
        if (!OpenRefresh.due(lastPublicReadAt, now)) return
        lastPublicReadAt = now
        loadNotices(force = false)
        loadEvents(force = false)
        loadCalendar(force = false)
        loadScholarships(force = false)
        if (_state.value.snapshot != null) loadFeed(force = false)
        if (_state.value.signedIn && store.hasLogin() && syncJob?.isActive != true) {
            refreshIfStale()
        }
    }

    /**
     * How often the phone checks his record while the app is closed. 0 turns the check off without
     * touching the other notifications.
     */
    fun setRecordNotifications(enabled: Boolean) {
        store.recordNotifications = enabled
        _state.update { it.copy(recordNotifications = enabled) }
        if (_state.value.signedIn) {
            ArsdSyncWorker.schedule(getApplication())
        } else {
            ArsdSyncWorker.cancel(getApplication())
        }
    }

    fun setRecordSyncMinutes(minutes: Int) {
        val clean = minutes.coerceIn(0, 480)
        store.recordSyncMinutes = clean
        _state.update { it.copy(recordSyncMinutes = clean) }
        // Off means "not on my clock". A notification switch that is still on keeps the check
        // running on its own schedule, and schedule() is where that rule lives.
        ArsdSyncWorker.schedule(getApplication())
    }

    /**
     * The one Refresh. Every page that reads something online is refreshed from it, on every tab,
     * and the portal record follows. One line is announced either way, so a tap is never silent.
     */
    fun refreshEverything() {
        refresh(force = true, userInitiated = true)
    }

    fun refresh(force: Boolean = true, userInitiated: Boolean = true) {
        // Every page first, before the sign-in guards: a reader who is signed out still gets the
        // public pages refreshed, which is what the old per-tab buttons did for their own page.
        if (userInitiated) {
            refreshEveryPage()
            showTransient("Updating from the portal and every page.")
        }
        if (!_state.value.signedIn || syncJob?.isActive == true) return
        if (!store.hasLogin()) {
            if (userInitiated && store.loadSnapshot() != null) {
                _state.update { it.copy(needsReauth = true) }
            }
            return
        }
        val epoch = accountEpoch.get()
        syncJob = viewModelScope.launch {
            val previousSnap = _state.value.snapshot
            _state.update { it.copy(syncing = true, syncStage = "Connecting to portal...", syncError = null) }
            val certState = withContext(Dispatchers.IO) { PortalCertificate.check() }
            if (certState == PortalCertificateState.PROBLEM) {
                _state.update { cur ->
                    cur.copy(
                        syncing = false,
                        syncStage = null,
                        certificateProblem = true,
                        freshness = if (cur.snapshot != null) DataFreshness.CACHED else DataFreshness.FAILED,
                        syncError = null
                    )
                }
                return@launch
            }
            try {
                val snap = repo.refresh(force = force) { stage ->
                    _state.update { it.copy(syncStage = stage) }
                }
                if (accountEpoch.get() != epoch || !_state.value.signedIn) return@launch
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
                    _state.update { cur ->
                        cur.copy(
                            syncing = false,
                            syncStage = null,
                            certificateProblem = false,
                            sessionExpired = false,
                            snapshot = snap,
                            freshness = if (force || repo.isSyncNeeded(snap.fetchedAt)) DataFreshness.FRESH else DataFreshness.CACHED,
                            syncError = null,
                            exams = if (academicCycleChanged) null else cur.exams,
                            studyNotes = if (academicCycleChanged) emptyList() else cur.studyNotes,
                            autoTimetable = if (academicCycleChanged) null else cur.autoTimetable
                        )
                    }
                    val changes = RecordDiff.between(previous = previousSnap, fresh = snap)
                    if (!changes.isEmpty) {
                        ArsdAlerts.notifyRecordChanged(getApplication(), store, changes)
                    }
                    launch {
                        ProfileImages.refresh(getApplication(), snap.profile.collegeRoll)
                        if (accountEpoch.get() == epoch && _state.value.signedIn) {
                            _state.update {
                                it.copy(
                                    hasPhoto = ProfileImages.has(getApplication(), signature = false),
                                    hasSignature = ProfileImages.has(getApplication(), signature = true)
                                )
                            }
                        }
                    }
                    refreshWidgetsAsync()
                    loadExams(force = academicCycleChanged)
                    if (academicCycleChanged) {
                        loadPyq(force = true)
                        loadSyllabi(force = true)
                        if (_state.value.academicsTab == AcademicsTab.AUTO_TIMETABLE) {
                            loadAutoTimetable(force = true)
                        }
                    } else if (_state.value.syllabi.isEmpty()) {
                        loadSyllabi(force = false)
                    }
                    if (semChanged) {
                        showTransient("Semester updated to Sem ${snap.profile.semester} — syncing new exams & syllabi.")
                    } else if (userInitiated) {
                        showTransient("Updated from the portal and every page at " + clockTime())
                    }
                } else {
                    _state.update { it.copy(syncing = false, syncStage = null) }
                }
            } catch (e: CertificateProblemException) {
                _state.update { cur ->
                    cur.copy(
                        syncing = false,
                        syncStage = null,
                        certificateProblem = true,
                        freshness = if (cur.snapshot != null) DataFreshness.CACHED else DataFreshness.FAILED,
                        syncError = com.arsdportal.core.PlainLanguage.forFailure(e)
                    )
                }
            } catch (_: SessionExpiredException) {
                repo.clearAuthOnly()
                _state.update { cur ->
                    cur.copy(
                        syncing = false,
                        syncStage = null,
                        sessionExpired = true,
                        freshness = if (cur.snapshot != null) DataFreshness.CACHED else DataFreshness.FAILED,
                        syncError = "Portal session expired. Sign in again to refresh live records."
                    )
                }
            } catch (e: LoginFailedException) {
                repo.clearAuthOnly()
                _state.update { cur ->
                    cur.copy(
                        syncing = false,
                        syncStage = null,
                        sessionExpired = true,
                        freshness = if (cur.snapshot != null) DataFreshness.CACHED else DataFreshness.FAILED,
                        syncError = com.arsdportal.core.PlainLanguage.forFailure(e)
                    )
                }
            } catch (_: RequestCancelledException) {
                _state.update { it.copy(syncing = false, syncStage = null) }
            } catch (_: NetworkUnavailableException) {
                _state.update { cur ->
                    cur.copy(
                        syncing = false,
                        syncStage = null,
                        freshness = if (cur.snapshot != null) DataFreshness.OFFLINE else DataFreshness.FAILED,
                        syncError = if (userInitiated) "Offline: showing saved records." else null
                    )
                }
            } catch (e: PortalUnavailableException) {
                _state.update { cur ->
                    cur.copy(
                        syncing = false,
                        syncStage = null,
                        freshness = if (cur.snapshot != null) DataFreshness.CACHED else DataFreshness.FAILED,
                        syncError = if (userInitiated) com.arsdportal.core.PlainLanguage.forFailure(e) else null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update { cur ->
                    cur.copy(
                        syncing = false,
                        syncStage = null,
                        freshness = if (cur.snapshot != null) DataFreshness.CACHED else DataFreshness.FAILED,
                        syncError = if (userInitiated) "Could not refresh from the portal right now." else null
                    )
                }
            }
        }
    }

    // ---- Notices ----

    fun loadNotices(force: Boolean = false) {
        if (force) noticeJob?.cancel()
        else if (noticeJob?.isActive == true) return
        val epoch = accountEpoch.get()
        lateinit var launched: Job
        launched = viewModelScope.launch {
            _state.update { it.copy(noticesLoading = true, noticesError = null) }
            try {
                val (items, fetchedAt) = repo.fetchNotices(force = force)
                if (accountEpoch.get() != epoch || noticeJob !== launched) return@launch
                val seen = store.loadSeenNoticeIds()
                val newIds = if (seen.isEmpty() && items.isNotEmpty()) {
                    store.saveSeenNoticeIds(items.map { it.id }.toSet())
                    emptySet()
                } else {
                    items.map { it.id }.filterNot { it in seen }.toSet()
                }
                _state.update {
                    it.copy(
                        noticesLoading = false,
                        notices = items,
                        newNoticeIds = newIds,
                        noticesFetchedAt = fetchedAt,
                        noticesError = if (items.isEmpty()) "No official notices were found right now." else null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (noticeJob === launched) {
                    _state.update { cur ->
                        cur.copy(
                            noticesLoading = false,
                            noticesError = if (cur.notices.isEmpty()) {
                                "Could not load official notices from arsdcollege.ac.in."
                            } else {
                                "Could not refresh notices. Showing saved notices."
                            }
                        )
                    }
                }
            }
        }
        noticeJob = launched
    }

    fun markNoticeSeen(id: String) {
        val currentNew = _state.value.newNoticeIds
        if (id !in currentNew) return
        val seen = store.loadSeenNoticeIds() + id
        store.saveSeenNoticeIds(seen)
        _state.update { it.copy(newNoticeIds = it.newNoticeIds - id) }
    }

    fun markAllNoticesSeen() {
        val allIds = _state.value.notices.map { it.id }.toSet()
        store.saveSeenNoticeIds(store.loadSeenNoticeIds() + allIds)
        _state.update { it.copy(newNoticeIds = emptySet()) }
    }

    fun setNoticeQuery(q: String) {
        _state.update { it.copy(noticeQuery = q) }
    }

    fun setNoticeCategory(cat: NoticeCategory) {
        _state.update { it.copy(noticeCategory = cat) }
    }

    // ---- Exams ----

    fun loadExams(force: Boolean = false) {
        val snap = _state.value.snapshot ?: return
        val papers = ExamsRepository.registeredPaperMap(snap)
        val allowedCodes = papers.keys.mapNotNull {
            ExamsRepository.cleanPaperCodeDigits(it).takeIf { d -> d.length in 8..10 }
        }.toSet()
        val cached = _state.value.exams
        val cacheMatchesPapersOnly = cached != null && cached.entries.all {
            ExamsRepository.cleanPaperCodeDigits(it.code) in allowedCodes
        }
        val age = if (cached != null) System.currentTimeMillis() - cached.fetchedAt else Long.MAX_VALUE
        val fresh = !force && cached != null && cacheMatchesPapersOnly &&
            cached.problem.isBlank() && cached.entries.isNotEmpty() &&
            age in 0 until ExamsRepository.CACHE_TTL_MILLIS
        if (force) examJob?.cancel()
        else if (fresh || examJob?.isActive == true) return

        val epoch = accountEpoch.get()
        lateinit var launched: Job
        launched = viewModelScope.launch {
            _state.update { it.copy(examBusy = true, examProblem = null) }
            val courseLabel = snap.profile.courseName.ifBlank { snap.profile.courseCode }
            val result = try {
                ExamsRepository.read(
                    courseLabel,
                    papers,
                    forceRefresh = force,
                    semester = snap.profile.semester
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ExamResult(problem = "Could not load date sheets from exam.du.ac.in right now.")
            }
            if (accountEpoch.get() != epoch || examJob !== launched) return@launch
            val hasUsefulData = result.entries.isNotEmpty() || result.catalog.isNotEmpty() || result.allSheets.isNotEmpty()
            if (hasUsefulData) {
                store.saveExams(result)
                ArsdAlerts.notifyUpcomingExams(getApplication(), store, result)
            }
            _state.update { cur ->
                cur.copy(
                    examBusy = false,
                    exams = if (hasUsefulData || cached == null) result else cached,
                    examProblem = result.problem.ifBlank { null }
                )
            }
        }
        examJob = launched
    }

    // ---- Timetable ----

    fun loadDepartmentTimetables(force: Boolean = false) {
        if (force) deptTimetablesJob?.cancel()
        else if (deptTimetablesJob?.isActive == true || _state.value.deptTimetablesLoading) return
        lateinit var launched: Job
        launched = viewModelScope.launch {
            _state.update { it.copy(deptTimetablesLoading = true, deptTimetablesError = null) }
            val result = try {
                Result.success(repo.fetchDepartmentTimetables(force = force))
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Result.failure(t)
            }
            if (deptTimetablesJob !== launched) return@launch
            result.onSuccess { links ->
                _state.update {
                    it.copy(
                        deptTimetables = links,
                        deptTimetablesLoading = false,
                        deptTimetablesError = if (links.isEmpty()) "Could not load department timetables right now." else null
                    )
                }
            }.onFailure {
                _state.update {
                    it.copy(
                        deptTimetablesLoading = false,
                        deptTimetablesError = "Could not load department timetables. Check internet connection."
                    )
                }
            }
        }
        deptTimetablesJob = launched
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
        _state.update { cur ->
            val filtered = if (existingId != null) cur.classes.filterNot { it.id == existingId } else cur.classes
            val updated = TimetableCodec.sortSlots(filtered + slot)
            store.timetableJson = TimetableCodec.encodeJson(updated)
            cur.copy(classes = updated)
        }
        refreshWidgetsAsync()
    }

    fun deleteClassSlot(id: String) {
        _state.update { cur ->
            val updated = cur.classes.filterNot { it.id == id }
            store.timetableJson = TimetableCodec.encodeJson(updated)
            cur.copy(classes = updated)
        }
        refreshWidgetsAsync()
    }

    fun importTimetable(rawCodeOrLink: String): Boolean {
        // A link can arrive from any other app on the phone, so it is only taken while someone is
        // signed in, and only when it looks like a timetable rather than something enormous.
        if (!_state.value.signedIn) return false
        val decoded = TimetableCodec.decodeShareUri(rawCodeOrLink) ?: return false
        if (decoded.size > MAX_IMPORTED_SLOTS) return false
        val normalized = TimetableCodec.sortSlots(decoded.map { it.copy(id = UUID.randomUUID().toString()) })
        store.timetableJson = TimetableCodec.encodeJson(normalized)
        _state.update { it.copy(classes = normalized) }
        refreshWidgetsAsync()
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
        val age = if (cached != null) System.currentTimeMillis() - cached.fetchedAt else Long.MAX_VALUE
        val cacheFresh = !force && !overridesChanged && cached != null &&
            cached.problem.isBlank() &&
            cached.sessionLabel == activeSession &&
            cached.classes.isNotEmpty() &&
            age in 0 until CourseTimetableEngine.CACHE_TTL_MILLIS

        _state.update {
            it.copy(
                autoTimetableCourseOverride = courseOverride,
                autoTimetableSemOverride = semOverride,
                autoTimetableSectionOverride = sectionOverride
            )
        }
        if (cacheFresh) return

        autoTimetableJob?.cancel()
        val epoch = accountEpoch.get()
        lateinit var launched: Job
        launched = viewModelScope.launch {
            _state.update { it.copy(autoTimetableLoading = true, autoTimetableError = null) }
            val result = try {
                CourseTimetableEngine.buildForStudent(
                    snapshot = _state.value.snapshot,
                    deptLinksInput = _state.value.deptTimetables,
                    courseOverride = courseOverride,
                    semesterOverride = semOverride,
                    sectionOverride = sectionOverride,
                    forceDownload = force,
                    store = store
                )
            } catch (e: CancellationException) {
                throw e
            } catch (err: Exception) {
                AutoTimetableResult(
                    sessionLabel = activeSession,
                    problem = err.message?.takeIf { it.isNotBlank() }
                        ?: "Could not build timetable from college Excel sheets."
                )
            }
            if (accountEpoch.get() != epoch || autoTimetableJob !== launched) return@launch
            if (result.problem.isBlank() && result.classes.isNotEmpty()) {
                store.saveAutoTimetable(result)
            }
            _state.update { stateNow ->
                stateNow.copy(
                    autoTimetableLoading = false,
                    autoTimetable = result,
                    autoTimetableError = result.problem.ifBlank { null },
                    deptTimetables = store.loadDepartmentTimetables().ifEmpty { stateNow.deptTimetables }
                )
            }
        }
        autoTimetableJob = launched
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
        var addedCount = 0
        _state.update { cur ->
            val existingKeys = cur.classes.map {
                "${it.day}|${it.start}|${it.subject.lowercase(java.util.Locale.US)}"
            }.toSet()
            val added = candidateSlots.filterNot {
                "${it.day}|${it.start}|${it.subject.lowercase(java.util.Locale.US)}" in existingKeys
            }
            addedCount = added.size
            val merged = TimetableCodec.sortSlots(cur.classes + added)
            store.timetableJson = TimetableCodec.encodeJson(merged)
            cur.copy(classes = merged)
        }
        refreshWidgetsAsync()
        showTransient(
            if (addedCount > 0) "Added $addedCount classes to your Timetable."
            else "All ${candidateSlots.size} classes are already in your Timetable."
        )
    }

    // ---- Preferences, Security & Export ----

    /** Re-locks when the app leaves the foreground, so a handed-over phone is not open. */
    fun lockNow() {
        _state.update { s ->
            if (s.biometricLock && s.unlocked) s.copy(unlocked = false, lockMessage = null) else s
        }
    }

    fun queueTimetableImport(rawCodeOrLink: String) {
        pendingTimetableImport = rawCodeOrLink
    }

    fun preparePendingBiometricToggle(enabled: Boolean) {
        pendingBiometricToggle = enabled
    }

    fun hasPendingBiometricToggle(): Boolean = pendingBiometricToggle != null

    fun clearPendingBiometricToggle() {
        pendingBiometricToggle = null
    }

    fun completePendingBiometricAuth() {
        val toggle = pendingBiometricToggle
        pendingBiometricToggle = null
        if (toggle != null) {
            setBiometricLock(toggle)
            if (toggle) lockNow()
        } else {
            unlockApp()
        }
    }

    fun failPendingBiometricAuth(message: String, retryHintOnly: Boolean = false) {
        val toggle = pendingBiometricToggle
        if (!retryHintOnly) pendingBiometricToggle = null
        if (toggle != null) {
            showTransient(message)
        } else {
            reportLockFailure(message)
        }
    }

    fun unlockApp() {
        _state.update { it.copy(unlocked = true, lockMessage = null) }
        val deferredTimetable = pendingTimetableImport
        pendingTimetableImport = null
        if (!deferredTimetable.isNullOrBlank() && importTimetable(deferredTimetable)) {
            openAcademicsSubTab(AcademicsTab.TIMETABLE)
        }
    }

    fun reportLockFailure(message: String) {
        _state.update { it.copy(unlocked = false, lockMessage = message) }
    }

    fun setThemeMode(mode: ThemeMode) {
        store.themeMode = mode
        _state.update { it.copy(themeMode = mode) }
    }

    /** Applies a theme immediately and posts a polite live-region confirmation for screen readers. */
    fun setThemeFamily(family: ThemeFamily) {
        val previous = _state.value.themeFamily
        store.themeFamily = family
        _state.update {
            it.copy(
                themeFamily = family,
                transientMessage = if (family == previous) {
                    it.transientMessage
                } else {
                    "Theme changed to ${family.label}"
                }
            )
        }
    }

    /** Toggles IST day/night auto theme (7 am light, 6 pm dark). */
    fun setAutoTheme(enabled: Boolean) {
        store.autoTheme = enabled
        _state.update {
            it.copy(
                autoTheme = enabled,
                transientMessage = if (enabled) {
                    "Auto theme on: light by day, dark from 6 in the evening"
                } else {
                    "Auto theme off"
                }
            )
        }
    }

    fun setHighContrast(enabled: Boolean) {
        store.highContrast = enabled
        _state.update { it.copy(highContrast = enabled) }
    }

    /**
     * Recomputes whether this phone can lock the app, so a screen lock the student has just set up
     * in Android Settings shows up here instead of staying greyed until the process restarts.
     */
    fun refreshBiometricAvailability() {
        val available = checkBiometricSupport(getApplication())
        if (!available && _state.value.biometricLock) {
            store.biometricLock = false
            _state.update {
                it.copy(
                    biometricAvailable = false,
                    biometricLock = false,
                    unlocked = true,
                    lockMessage = null
                )
            }
        } else if (available != _state.value.biometricAvailable) {
            _state.update { it.copy(biometricAvailable = available) }
        }
    }

    fun setBiometricLock(enabled: Boolean) {
        if (enabled && !checkBiometricSupport(getApplication())) {
            showTransient("Set up fingerprint or screen lock in Android Settings first.")
            return
        }
        store.biometricLock = enabled
        _state.update {
            it.copy(
                biometricLock = enabled,
                unlocked = true,
                lockMessage = null
            )
        }
        refreshWidgetsAsync()
    }

    fun setExamRemindersEnabled(enabled: Boolean) {
        store.examReminders = enabled
        _state.update { it.copy(examRemindersEnabled = enabled) }
        // A reminder is only real if something looks for the exam, so the switch starts and stops
        // the background check with it instead of leaving it to another setting.
        if (_state.value.signedIn) {
            ArsdSyncWorker.schedule(getApplication())
        } else {
            ArsdSyncWorker.cancel(getApplication())
        }
    }

    /**
     * The update-alert switch. Turning it on is the only moment the app asks for the notification
     * permission, and the background check starts only once it is on.
     */
    /** Keeps how long this launch took, on this phone only, for the diagnostics line. */
    fun recordLaunch(millis: Long) {
        viewModelScope.launch(Dispatchers.IO) { runCatching { LaunchTimes.record(store, millis) } }
    }

    fun setUpdateAlertsEnabled(enabled: Boolean) {
        store.updateAlerts = enabled
        _state.update { it.copy(updateAlertsEnabled = enabled) }
        // The check keeps running either way, so an update is still offered in the app; this
        // switch decides only whether it is also announced in the notification shade.
        UpdateCheckWorker.schedule(getApplication())
    }

    /**
     * The switch for opening the app after an update. On Android 14 and later the phone only
     * allows this once the student turns it on in a system setting, so turning it on here opens
     * that setting rather than pretending it is already on.
     */
    fun setUpdateWifiOnly(enabled: Boolean) {
        store.updateWifiOnly = enabled
        _state.update {
            it.copy(
                updateWifiOnly = enabled,
                updateState = it.updateState.copy(wifiOnly = enabled)
            )
        }
    }

    fun setUpdateOpenItself(enabled: Boolean) {
        val app = getApplication<Application>()
        store.updateOpenItself = enabled
        if (!enabled) {
            _state.update { it.copy(updateOpenItself = false) }
            return
        }
        if (UpdateInstall.canOpenItselfWhenUpdateFinishes(app)) {
            _state.update { it.copy(updateOpenItself = true) }
            return
        }
        _state.update { it.copy(updateOpenItself = false) }
        UpdateInstall.openItselfSettingsIntent(app)?.let { intent ->
            runCatching { app.startActivity(intent) }
                .onFailure { CrashLog.recordStep(app, "open-itself-settings", it.toString()) }
        }
    }

    /** Re-reads the phone's answer after the student comes back from that setting. */
    fun refreshUpdateOpenItself() {
        val allowed = UpdateInstall.canOpenItselfWhenUpdateFinishes(getApplication())
        _state.update { it.copy(updateOpenItself = store.updateOpenItself && allowed) }
    }

    fun setAlertsEnabled(enabled: Boolean) {
        store.shortageAlerts = enabled
        _state.update { it.copy(alertsEnabled = enabled) }
        // This switch gates the shortage and weekly-summary notifications; the check itself is
        // scheduled by whatever still needs it, which schedule() works out.
        if (_state.value.signedIn) {
            ArsdSyncWorker.schedule(getApplication())
        } else {
            ArsdSyncWorker.cancel(getApplication())
        }
    }

    fun setTargetAttendancePercent(percent: Int) {
        val clamped = percent.coerceIn(50, 95)
        store.targetAttendancePercent = clamped
        _state.update { it.copy(targetAttendancePercent = clamped) }
    }

    fun clearPublicCaches() {
        store.clearPublicCaches()
        CollegeFeedRepository.clearCache(getApplication())
        _state.update {
            it.copy(
                notices = emptyList(),
                publicNotices = emptyMap(),
                newNoticeIds = emptySet(),
                noticesFetchedAt = 0L,
                deptTimetables = emptyList(),
                syllabi = emptyList(),
                societies = emptyList(),
                departments = emptyList(),
                departmentsFetched = false,
                scholarships = emptyList(),
                calendarItems = emptyList(),
                events = emptyList(),
                helpDeskContacts = emptyList(),
                autoTimetable = null,
                feed = null,
                feedFetchedAt = 0L,
                feedProblem = null
            )
        }
        showTransient("Cached notices and offline documents cleared.")
    }

    suspend fun exportPdfRecord(): PdfExportOutcome {
        val snapshot = _state.value.snapshot ?: return PdfExportOutcome.NoRecord
        return try {
            PdfExportOutcome.Ready(PdfExporter.writeAttendanceAndMarks(getApplication(), snapshot))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            PdfExportOutcome.Failed(com.arsdportal.core.PlainLanguage.PDF_NOT_WRITTEN)
        }
    }

    fun acceptDisclaimer() {
        store.disclaimerAccepted = true
        store.acceptedDisclaimerVersion = LegalContent.CURRENT_LEGAL_VERSION
        store.acceptedAtMillis = System.currentTimeMillis()
        _state.update { it.copy(onboardingComplete = true) }
        refreshOnOpen()
        checkForUpdates(manual = false)
    }

    fun dismissFirstLoginWelcome(openAbout: Boolean = false) {
        store.firstLoginWelcomeShown = true
        _state.update { it.copy(showFirstLoginWelcome = false) }
        if (openAbout) navigateTo(AppRoute.About)
    }

    fun clearTransientMessage() {
        _state.update { it.copy(transientMessage = null) }
    }

    /** The time as a student reads it, in college time with lowercase am/pm. */
    private fun clockTime(): String =
        com.arsdportal.ui.components.ClockText.time(System.currentTimeMillis())

    fun showTransient(msg: String) {
        _state.update { it.copy(transientMessage = msg) }
    }

    fun checkForUpdates(manual: Boolean = true) {
        if (!manual && !_state.value.onboardingComplete) return
        if (!manual && _state.value.signedIn && _state.value.biometricLock && !_state.value.unlocked) return
        if (updateCheckJob?.isActive == true) {
            if (manual) manualUpdateRequested = true
            return
        }
        val app = getApplication<Application>()
        if (!NetworkClient.isOnline(app)) {
            if (manual) {
                _state.update {
                    it.copy(updateState = it.updateState.copy(error = UpdateCopy.OFFLINE))
                }
                showTransient(UpdateCopy.OFFLINE)
            }
            return
        }
        val now = System.currentTimeMillis()
        // The automatic check is paced and carries this phone's own small offset, so a hall of
        // phones opening at the same moment does not arrive at GitHub as one burst. A manual
        // check is the student asking, so it always goes now.
        if (!manual && now < store.nextUpdateCheckAt) return
        manualUpdateRequested = manual
        updateCheckJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    updateState = it.updateState.copy(
                        checking = true,
                        error = null,
                        stage = UpdateStage.Checking,
                        failedStep = null
                    )
                )
            }
            val result = AppUpdater.checkForUpdate(BuildConfig.VERSION_NAME, app)
            val checkedAt = System.currentTimeMillis()
            store.lastUpdateCheckAt = checkedAt
            store.nextUpdateCheckAt = checkedAt + UpdatePacing.nextDelayMillis()
            val showInteractive = manualUpdateRequested
            manualUpdateRequested = false
            when (result) {
                is UpdateCheckResult.Available -> {
                    // This exact release already went through the installer and the app still
                    // calls itself the older version, which means its build number was not
                    // raised. Offering it again would download it forever, so say so instead.
                    if (result.info.tagName.equals(store.updateInstalledTag, ignoreCase = true)) {
                        store.updateDownloadJson = ""
                        _state.update {
                            it.copy(
                                updateState = it.updateState.copy(
                                    checking = false,
                                    checkedAtMillis = checkedAt,
                                    available = null,
                                    upToDate = false,
                                    stage = UpdateStage.Failed,
                                    error = UpdateCopy.INSTALLED_BUT_STILL_OLD
                                )
                            )
                        }
                        if (showInteractive) showTransient(UpdateCopy.INSTALLED_BUT_STILL_OLD)
                        return@launch
                    }
                    val offeredTag = result.info.tagName
                    store.updateKnownJson = result.info.toJsonString()
                    _state.update { cur ->
                        val prevInfo = cur.updateState.available
                        val sameRelease = prevInfo?.tagName == offeredTag
                        val alreadyNotified = store.lastNotifiedUpdateTag.equals(offeredTag, ignoreCase = true)
                        // One notification per release, even across cold restarts.
                        if (!sameRelease && !alreadyNotified) {
                            runCatching {
                                ArsdAlerts.notifyUpdateAvailable(
                                    getApplication(),
                                    result.info.versionName,
                                    offeredTag
                                )
                                store.lastNotifiedUpdateTag = offeredTag
                            }
                        }
                        if (!sameRelease) {
                            store.pendingUpdateJson = ""
                            store.updateDownloadJson = ""
                        }
                        cur.copy(
                            updateState = cur.updateState.copy(
                                checking = false,
                                checkedAtMillis = checkedAt,
                                upToDate = false,
                                available = result.info,
                                availableNotes = emptyList(),
                                availableNotesPending = true,
                                downloadedApkPath = if (sameRelease) cur.updateState.downloadedApkPath else null,
                                needsInstallPermission = if (sameRelease) cur.updateState.needsInstallPermission else false,
                                // A different release is a different file, so a mismatch recorded
                                // for the old one must not keep this prompt on the download page.
                                manualInstallNeeded = if (sameRelease) cur.updateState.manualInstallNeeded else false,
                                manualInstallReason = if (sameRelease) cur.updateState.manualInstallReason else null,
                                // A check the student asked for opens the prompt. A check the app
                                // did on its own raises a bar instead, which can be reached at any
                                // time without taking the screen away from what they were doing.
                                showDialog = when {
                                    showInteractive -> true
                                    cur.updateState.downloading || cur.updateState.installing -> true
                                    sameRelease && cur.updateState.showDialog -> true
                                    else -> false
                                },
                                stage = UpdateStage.Idle,
                                error = null
                            )
                        )
                    }
                    // The bar is already up at this point. The change list for the offered release
                    // is read next and dropped in when it arrives, so a slow network delays the
                    // notes rather than the news that an update exists.
                    val notes = AppUpdater.fetchNotesForVersion(
                        versionName = result.info.versionName,
                        limit = null,
                        tagName = offeredTag
                    )
                    _state.update { cur ->
                        if (cur.updateState.available?.tagName != offeredTag) cur
                        else cur.copy(
                            updateState = cur.updateState.copy(
                                availableNotes = notes,
                                availableNotesPending = false
                            )
                        )
                    }
                }
                is UpdateCheckResult.UpToDate,
                UpdateCheckResult.NoReleaseYet -> {
                    store.pendingUpdateJson = ""
                    store.updateDownloadJson = ""
                    store.updateKnownJson = ""
                    store.updateInstalledTag = ""
                    _state.update {
                        it.copy(
                            updateState = it.updateState.copy(
                                checking = false,
                                checkedAtMillis = checkedAt,
                                upToDate = true,
                                available = null,
                                availableNotes = emptyList(),
                                availableNotesPending = false,
                                downloadedApkPath = null,
                                needsInstallPermission = false,
                                pausedBytes = 0L,
                                stage = UpdateStage.Idle,
                                error = null
                            )
                        )
                    }
                    if (showInteractive) showTransient(UpdateCopy.UP_TO_DATE)
                }
                is UpdateCheckResult.Failed -> {
                    _state.update {
                        it.copy(
                            updateState = it.updateState.copy(
                                checking = false,
                                checkedAtMillis = checkedAt,
                                stage = if (it.updateState.available == null) {
                                    UpdateStage.Failed
                                } else {
                                    it.updateState.stage
                                },
                                error = result.message
                            )
                        )
                    }
                    if (showInteractive) showTransient(result.message)
                }
            }
        }
    }

    fun openUpdateDialog() {
        val current = _state.value.updateState
        if (current.available != null) {
            _state.update { it.copy(updateState = it.updateState.copy(showDialog = true, error = null)) }
        } else {
            checkForUpdates(manual = true)
        }
    }

    fun dismissUpdateDialog() {
        val tag = _state.value.updateState.available?.tagName
        // "Later" is remembered for this visit, not forever. An update that is waiting is said
        // again the next time the app opens, because otherwise it would never be mentioned again.
        _state.update {
            it.copy(
                updateState = it.updateState.copy(
                    showDialog = false,
                    error = null,
                    dismissedBannerTag = tag ?: it.updateState.dismissedBannerTag
                )
            )
        }
    }

    /**
     * "Skip this version" means this one release, not updates in general. The tag is kept so the
     * same release stops being offered, and the Profile row keeps a way back to it.
     */
    fun skipOfferedUpdate() {
        val tag = _state.value.updateState.available?.tagName ?: return
        store.skippedUpdateTag = tag
        _state.update {
            it.copy(
                updateState = it.updateState.copy(
                    showDialog = false,
                    error = null,
                    skippedTag = tag,
                    dismissedBannerTag = tag
                )
            )
        }
    }

    /** Undoes a skip, so the version the student passed on is offered again. */
    fun offerSkippedUpdateAgain() {
        store.skippedUpdateTag = ""
        _state.update {
            it.copy(
                updateState = it.updateState.copy(
                    skippedTag = "",
                    dismissedBannerTag = "",
                    showDialog = it.updateState.available != null
                )
            )
        }
        if (_state.value.updateState.available == null) checkForUpdates(manual = true)
    }

    fun dismissUpdateBanner() {
        val tag = _state.value.updateState.available?.tagName ?: return
        _state.update { it.copy(updateState = it.updateState.copy(dismissedBannerTag = tag)) }
    }

    fun downloadAndInstallUpdate() {
        val info = _state.value.updateState.available ?: return
        // A second tap while a download or an install is already running must not start another
        // one. The dialog disables its button, but the tap can still arrive before that lands.
        if (updateDownloadJob?.isActive == true || _state.value.updateState.installing) return
        val app = getApplication<Application>()
        // Offline, the download used to start and then fail a minute later with a generic
        // sentence. Saying it before anything starts is the same news, delivered in time to act on.
        if (!NetworkClient.isOnline(app)) {
            _state.update {
                it.copy(
                    updateState = it.updateState.copy(
                        downloading = false,
                        installing = false,
                        error = UpdateCopy.OFFLINE,
                        stage = UpdateStage.Failed,
                        failedStep = null
                    )
                )
            }
            showTransient(UpdateCopy.OFFLINE)
            return
        }
        val previousJob = updateDownloadJob
        val cancelToken = UpdateCancelToken()
        activeDownloadCancelToken = cancelToken
        UpdateInstallState.reset()
        updateDownloadJob = viewModelScope.launch {
            withContext(Dispatchers.IO) {
                CrashLog.recordStep(app, "download-start", "v${info.versionName} ${info.apkFileName}")
            }
            if (previousJob != null) {
                try {
                    previousJob.cancelAndJoin()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    Unit
                }
            }
            if (cancelToken.isCancelled) return@launch
            _state.update {
                it.copy(
                    updateState = it.updateState.copy(
                        downloading = true,
                        installing = false,
                        downloadedBytes = 0L,
                        totalBytes = info.apkSizeBytes,
                        needsInstallPermission = false,
                        manualInstallNeeded = false,
                        manualInstallReason = null,
                        error = null,
                        stage = UpdateStage.Downloading,
                        failedStep = null,
                        speedBytesPerSecond = 0L,
                        etaSeconds = -1L,
                        pausedBytes = 0L,
                        installsItself = UpdateInstall.canAskForSilentInstall(app),
                        checksumPublished = !info.apkSha256.isNullOrBlank()
                    )
                )
            }
            var lastUiEmit = 0L
            // Written to disk a few times a minute, not on every block: the part file itself is
            // the real progress, and this only records which release it belongs to.
            var lastPersistAt = 0L
            // Speed is measured over a window rather than per chunk, so the number a reader sees
            // does not jump around on every 32 KB block.
            var speedWindowStarted = 0L
            var speedWindowBytes = 0L
            var speed = 0L
            try {
                val apkFile = AppUpdater.downloadApk(
                    context = app,
                    cacheDir = app.cacheDir,
                    info = info,
                    onProgress = { read, total ->
                        val now = System.currentTimeMillis()
                        if (speedWindowStarted == 0L) {
                            speedWindowStarted = now
                            speedWindowBytes = read
                        } else if (now - speedWindowStarted >= 600L) {
                            val gained = read - speedWindowBytes
                            if (gained > 0L) speed = gained * 1000L / (now - speedWindowStarted)
                            speedWindowStarted = now
                            speedWindowBytes = read
                        }
                        val eta = if (speed > 0L && total > read) (total - read) / speed else -1L
                        if (now - lastUiEmit >= 120L || (total > 0L && read == total)) {
                            lastUiEmit = now
                            _state.update { cur ->
                                if (!cur.updateState.downloading) cur
                                else cur.copy(
                                    updateState = cur.updateState.copy(
                                        downloadedBytes = read,
                                        totalBytes = total,
                                        speedBytesPerSecond = speed,
                                        etaSeconds = eta
                                    )
                                )
                            }
                        }
                        if (now - lastPersistAt >= 5000L) {
                            lastPersistAt = now
                            runCatching {
                                store.updateDownloadJson = JSONObject().apply {
                                    put("info", info.toJsonString())
                                    put("bytes", read)
                                }.toString()
                            }
                        }
                    },
                    cancelToken = cancelToken,
                    onStage = { stage ->
                        _state.update { cur ->
                            cur.copy(updateState = cur.updateState.copy(stage = stage))
                        }
                    }
                )
                launchInstallerForFile(info, apkFile)
            } catch (_: CancellationException) {
                _state.update {
                    it.copy(
                        updateState = it.updateState.copy(
                            downloading = false,
                            installing = false,
                            downloadedBytes = 0L,
                            error = null,
                            stage = UpdateStage.Idle,
                            failedStep = null,
                            speedBytesPerSecond = 0L,
                            etaSeconds = -1L
                        )
                    )
                }
            } catch (_: InterruptedException) {
                _state.update {
                    it.copy(
                        updateState = it.updateState.copy(
                            downloading = false,
                            installing = false,
                            downloadedBytes = 0L,
                            error = null,
                            stage = UpdateStage.Idle,
                            failedStep = null,
                            speedBytesPerSecond = 0L,
                            etaSeconds = -1L
                        )
                    )
                }
            } catch (e: com.arsdportal.data.UpdateActionException) {
                withContext(Dispatchers.IO) { CrashLog.recordStep(app, "download-failed", e.toString()) }
                if (e.discardApk) {
                    withContext(Dispatchers.IO) { UpdateInstallState.cleanPendingApk(app) }
                }
                _state.update { cur ->
                    val us = cur.updateState
                    cur.copy(
                        updateState = us.copy(
                            downloading = false,
                            installing = false,
                            downloadedApkPath = if (e.discardApk) null else us.downloadedApkPath,
                            manualInstallNeeded = e.manualInstall || us.manualInstallNeeded,
                            manualInstallReason = if (e.manualInstall) e.message else us.manualInstallReason,
                            error = if (e.manualInstall) null else e.message,
                            stage = if (e.manualInstall) UpdateStage.ReadyToInstall else UpdateStage.Failed,
                            failedStep = if (e.manualInstall) null else "Download",
                            speedBytesPerSecond = 0L,
                            etaSeconds = -1L
                        )
                    )
                }
            } catch (e: Exception) {
                withContext(Dispatchers.IO) { CrashLog.recordStep(app, "download-failed", e.toString()) }
                _state.update {
                    it.copy(
                        updateState = it.updateState.copy(
                            downloading = false,
                            installing = false,
                            error = com.arsdportal.core.PlainLanguage.forFailure(e),
                            stage = UpdateStage.Failed,
                            failedStep = "Download",
                            speedBytesPerSecond = 0L,
                            etaSeconds = -1L
                        )
                    )
                }
            } catch (t: Throwable) {
                withContext(Dispatchers.IO) {
                    CrashLog.recordStep(app, "download-crashed", t.toString())
                    runCatching { CrashLog.record(app, Thread.currentThread(), t) }
                }
                _state.update {
                    it.copy(
                        updateState = it.updateState.copy(
                            downloading = false,
                            installing = false,
                            error = "The update stopped before it finished. Tap Try again. " +
                                "What happened is on the Diagnostics row in Settings.",
                            stage = UpdateStage.Failed,
                            failedStep = "Download"
                        )
                    )
                }
            }
        }
    }

    fun cancelUpdateDownload() {
        activeDownloadCancelToken?.cancel()
        updateDownloadJob?.cancel()
        // Stopping is not throwing away: the part file stays, so tapping Update again carries on
        // from here rather than starting the whole download over.
        val kept = _state.value.updateState.downloadedBytes
        _state.update {
            it.copy(
                updateState = it.updateState.copy(
                    downloading = false,
                    installing = false,
                    pausedBytes = kept,
                    downloadedBytes = kept,
                    error = null,
                    stage = UpdateStage.Idle,
                    failedStep = null,
                    speedBytesPerSecond = 0L,
                    etaSeconds = -1L
                )
            )
        }
    }

    fun installReadyUpdateApk() {
        val info = _state.value.updateState.available ?: return
        if (_state.value.updateState.installing) return
        val path = _state.value.updateState.downloadedApkPath ?: return
        val file = File(path)
        if (!file.exists() || file.length() <= 0L) {
            store.pendingUpdateJson = ""
            _state.update { it.copy(updateState = it.updateState.copy(downloadedApkPath = null)) }
            downloadAndInstallUpdate()
            return
        }
        _state.update { it.copy(updateState = it.updateState.copy(installing = true, error = null)) }
        viewModelScope.launch {
            try {
                launchInstallerForFile(info, file)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                CrashLog.recordStep(getApplication(), "install-crashed", t.toString())
                _state.update {
                    it.copy(
                        updateState = it.updateState.copy(
                            installing = false,
                            error = "The installer could not be started. Tap Install again. " +
                                "What happened is on the Diagnostics row in Settings."
                        )
                    )
                }
            }
        }
    }

    private suspend fun launchInstallerForFile(info: AppUpdateInfo, apkFile: File) {
        val app = getApplication<Application>()
        _state.update {
            it.copy(
                updateState = it.updateState.copy(
                    downloading = false,
                    downloadedBytes = apkFile.length(),
                    totalBytes = apkFile.length(),
                    downloadedApkPath = apkFile.absolutePath,
                    installing = true,
                    manualInstallNeeded = false,
                    manualInstallReason = null,
                    error = null,
                    stage = UpdateStage.Installing,
                    failedStep = null,
                    speedBytesPerSecond = 0L,
                    etaSeconds = -1L
                )
            )
        }
        val launchResult = try {
            AppUpdater.launchApkInstaller(app, apkFile)
        } catch (e: CancellationException) {
            throw e
        } catch (error: Exception) {
            withContext(Dispatchers.IO) { CrashLog.recordStep(app, "install-launch", error.toString()) }
            InstallLaunchResult.Failed(
                error.message?.takeIf { it.isNotBlank() }
                    ?: "The installer could not be started. Tap Install again."
            )
        }
        when (launchResult) {
            is InstallLaunchResult.Launched -> {
                persistPendingUpdate(info, apkFile.absolutePath, needsPerm = false)
                store.updateDownloadJson = ""
                _state.update {
                    it.copy(
                        updateState = it.updateState.copy(
                            needsInstallPermission = false,
                            installing = true,
                            error = null,
                            stage = UpdateStage.Installing,
                            failedStep = null,
                            installsItself = launchResult.silent
                        )
                    )
                }
            }
            InstallLaunchResult.NeedsUnknownSourcesPermission -> {
                persistPendingUpdate(info, apkFile.absolutePath, needsPerm = true)
                _state.update {
                    it.copy(
                        updateState = it.updateState.copy(
                            needsInstallPermission = true,
                            installing = false,
                            error = null,
                            stage = UpdateStage.ReadyToInstall,
                            failedStep = null
                        )
                    )
                }
            }
            is InstallLaunchResult.Failed -> {
                persistPendingUpdate(info, apkFile.absolutePath, needsPerm = false)
                _state.update {
                    it.copy(
                        updateState = it.updateState.copy(
                            needsInstallPermission = false,
                            installing = false,
                            error = launchResult.message,
                            stage = UpdateStage.Failed,
                            failedStep = "Install"
                        )
                    )
                }
            }
        }
    }

    fun refreshInstallPermissionFlagIfGranted() {
        val cur = _state.value
        val us = cur.updateState
        if (cur.unlocked &&
            us.needsInstallPermission &&
            !us.installing &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            getApplication<Application>().packageManager.canRequestPackageInstalls()
        ) {
            installReadyUpdateApk()
        }
    }

    private companion object {
        /** A week holds far fewer classes than this; anything larger is not a timetable. */
        const val MAX_IMPORTED_SLOTS = 400

        /** How long a saved paper list is trusted before the library is read again. */
        const val PYQ_CACHE_TTL_MS = 6 * 60 * 60 * 1000L
    }
}

/** What happened when the student asked for a PDF of their record. */
sealed interface PdfExportOutcome {
    data class Ready(val file: File) : PdfExportOutcome
    /** Nothing has been synced yet, so there is no record to write. */
    data object NoRecord : PdfExportOutcome
    /** There is a record, but writing the file failed. Not the same fact as no record. */
    data class Failed(val message: String) : PdfExportOutcome
}
