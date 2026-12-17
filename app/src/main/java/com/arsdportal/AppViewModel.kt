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
import com.arsdportal.R
import com.arsdportal.core.CertificateProblemException
import com.arsdportal.core.LoginFailedException
import com.arsdportal.core.NetworkClient
import com.arsdportal.core.NetworkUnavailableException
import com.arsdportal.core.PortalCertificate
import com.arsdportal.core.PortalCertificateState
import com.arsdportal.core.PortalUnavailableException
import com.arsdportal.core.ReadGate
import com.arsdportal.core.RequestCancelledException
import com.arsdportal.core.SessionExpiredException
import com.arsdportal.core.UpdateCheckPolicy
import com.arsdportal.data.AccentPalette
import com.arsdportal.data.AcademicCalendarItem
import com.arsdportal.data.OpenRefresh
import com.arsdportal.data.RecordDiff
import com.arsdportal.data.ProfileImages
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
import com.arsdportal.data.PdfExporter
import com.arsdportal.data.PortalRepository
import com.arsdportal.data.PublicFetchOutcome
import com.arsdportal.data.PublicLoadNotice
import com.arsdportal.data.PublicFetch
import com.arsdportal.data.PublicSource
import com.arsdportal.data.publicLoadNotice
import com.arsdportal.data.withNotice
import com.arsdportal.data.PyqSource
import com.arsdportal.data.QuestionPaperItem
import com.arsdportal.data.ScholarshipInfo
import com.arsdportal.data.SecureStore
import com.arsdportal.data.Snapshot
import com.arsdportal.data.StudyNoteItem
import com.arsdportal.data.SyllabusItem
import com.arsdportal.data.ThemeMode
import com.arsdportal.data.TimetableCodec
import com.arsdportal.data.UpdateCheckResult
import com.arsdportal.data.UpdateStage
import com.arsdportal.data.UpdateInstallState
import com.arsdportal.data.UpdateInstallStatus
import com.arsdportal.data.UpdateStoppedException
import com.arsdportal.data.UpdateWords
import com.arsdportal.notifications.ArsdAlerts
import com.arsdportal.notifications.ChannelPush
import com.arsdportal.notifications.PushRegistration
import com.arsdportal.notifications.ArsdSyncWorker
import com.arsdportal.notifications.UpdateCheckWorker
import com.arsdportal.ui.login.LoginErrorKind
import com.arsdportal.ui.navigation.NavGraph
import com.arsdportal.widget.AttendanceWidget
import com.arsdportal.widget.NextClassWidget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean


/**
 * How far the update download has got.
 *
 * Kept out of AppUiState on purpose. A download reports its progress several times a second, and
 * every report used to replace the whole app state, which redrew every screen that reads it,
 * the worst of it during a download, which is exactly when the phone is already busy. Only the
 * update dialog collects this, so only the update dialog redraws.
 */
data class DownloadProgress(
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val speedBytesPerSecond: Long = 0L,
    val etaSeconds: Long = -1L
)

data class AppUiState(
    val onboardingComplete: Boolean = false,
    /**
     * The one question about attendance alerts has not been answered yet on this phone.
     *
     * It is asked once, after the student is signed in and past the welcome screen, and before Home:
     * the app does not sign in to the portal in the background for a student who was never given the
     * choice. False once answered, whatever the answer was.
     */
    val askAttendanceAlerts: Boolean = false,
    val showFirstLoginWelcome: Boolean = false,
    val signedIn: Boolean = false,
    val loginBusy: Boolean = false,
    val loginStage: String? = null,
    val loginError: String? = null,
    // What kind of failure that is, so the sign-in screen can put a refused password under the
    // field that has to change and a site that did not answer in a banner of its own.
    val loginErrorKind: LoginErrorKind = LoginErrorKind.NONE,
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
    val academicsTab: AcademicsTab = AcademicsTab.TIMETABLE,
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
    /** Why a study-notes search came back with nothing, when it failed rather than found none. */
    val studyNotesError: String? = null,
    /** The class the last delete removed, held so the student can put it back. */
    val lastDeletedSlot: ClassSlot? = null,
    val qbankItems: List<QuestionPaperItem> = emptyList(),
    /** Previous year papers that belong to this student's own papers. */
    val pyqPapers: List<PyqSource.Paper> = emptyList(),
    val pyqLoading: Boolean = false,
    val pyqMessage: String? = null,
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
    val highContrast: Boolean = false,
    /** The app's own text size, a multiplier on the phone's font scale. 1 is the phone's own. */
    val textScale: Float = 1f,
    /** True when the student asked the app to stop animating things. */
    val reduceMotion: Boolean = false,
    /** The accent palette the app paints its primary and tertiary roles with. */
    val accent: AccentPalette = AccentPalette.BLUE,
    /** True-black surfaces for an OLED panel, applied only while the app is dark. */
    val amoledBlack: Boolean = false,
    /** Take the palette from the wallpaper, on Android 12 and above. */
    val dynamicColour: Boolean = false,
    val alertsEnabled: Boolean = true,
    val examRemindersEnabled: Boolean = true,
    val updateAlertsEnabled: Boolean = false,
    val targetAttendancePercent: Int = 67,
    /** How often the record is checked in the background, in minutes; 0 means never. */
    val recordSyncMinutes: Int = 60,
    /** A quiet note when a sync finds a real change in his own record. */
    val recordNotifications: Boolean = true,
    val transientMessage: String? = null,
    val updateState: AppUpdateUiState = AppUpdateUiState(),
    /** What the running version changed, and the few before it, from the app's own list. */
    val whatsNew: List<ChangelogNotes.Entry> = emptyList()
) {
    val currentRoute: AppRoute get() = backStack.lastOrNull() ?: AppRoute.Home
}

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val store = SecureStore(app)

    /** The resources a count is read from, so "1 class" and "3 classes" come from plurals. */
    private fun res() = getApplication<Application>().resources
    private val repo = PortalRepository(store)
    private var loginJob: Job? = null
    private var syncJob: Job? = null
    private var examJob: Job? = null
    private var autoTimetableJob: Job? = null
    private var noticeJob: Job? = null
    private var studyJob: Job? = null
    private var pyqJob: Job? = null
    private var syllabiJob: Job? = null
    private var deptTimetablesJob: Job? = null
    private var updateCheckJob: Job? = null
    private var updateDownloadJob: Job? = null
    private val updateDownloadCancelled = AtomicBoolean(false)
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

    private val _downloadProgress = MutableStateFlow(DownloadProgress())

    /** Only the update dialog reads this, so a progress tick redraws one dialog, not the app. */
    val downloadProgress: StateFlow<DownloadProgress> = _downloadProgress.asStateFlow()

    private val _state = MutableStateFlow(
        AppUiState(
            onboardingComplete = (store.disclaimerAccepted && store.acceptedDisclaimerVersion >= LegalContent.CURRENT_LEGAL_VERSION) || initialSignedIn,
            signedIn = initialSignedIn,
            askAttendanceAlerts = initialSignedIn && !store.attendanceAlertsAsked,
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
            highContrast = store.highContrast,
            textScale = store.textScale,
            reduceMotion = store.reduceMotion,
            accent = store.accent,
            amoledBlack = store.amoledBlack,
            dynamicColour = store.dynamicColour,
            alertsEnabled = store.shortageAlerts,
            examRemindersEnabled = store.examReminders,
            updateAlertsEnabled = store.updateAlerts,
            targetAttendancePercent = store.targetAttendancePercent,
            recordSyncMinutes = store.recordSyncMinutes,
            recordNotifications = store.recordNotifications,
            whatsNew = ChangelogNotes.installed(app, BuildConfig.VERSION_NAME),
            updateState = restoredPendingUpdate
        )
    )
    val state: StateFlow<AppUiState> = _state

    init {
        ExamsRepository.init(app)
        // A quiet, off-thread word to the push endpoint about where this phone is. Failure changes
        // nothing a student sees: every post is in the app either way.
        runCatching { PushRegistration.start(app, store) }
        if (store.biometricLock && !biometricAvailable) {
            store.biometricLock = false
        }
        observeInstallStatus()
        if (store.updateAlerts) {
            UpdateCheckWorker.schedule(app)
        }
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
    }

    private fun restorePendingUpdateState(): AppUpdateUiState {
        val base = AppUpdateUiState(
            checkedAtMillis = store.lastUpdateCheckAt,
            dismissedBannerTag = store.dismissedUpdateTag
        )
        return restorePendingDownload(base) ?: restoreOfferedUpdate(base)
    }

    /** A download that had already finished when the app last closed, still ready to install. */
    private fun restorePendingDownload(base: AppUpdateUiState): AppUpdateUiState? {
        val raw = store.pendingUpdateJson
        if (raw.isBlank()) return null
        return runCatching {
            val o = JSONObject(raw)
            val info = AppUpdateInfo.fromJsonString(o.optString("info")) ?: return@runCatching null
            val path = o.optString("apkPath").trim().takeIf { it.isNotBlank() }
            val needsPerm = o.optBoolean("needsPerm", false)
            val file = path?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
            if (file == null || AppUpdater.compareVersions(info.versionName, BuildConfig.VERSION_NAME) <= 0) {
                store.pendingUpdateJson = ""
                return@runCatching null
            }
            base.copy(
                available = info,
                downloadedApkPath = file.absolutePath,
                downloadedBytes = file.length(),
                totalBytes = file.length(),
                needsInstallPermission = needsPerm,
                // Nothing is opened over the app on its own. The row on Home says an update is
                // ready, and the student opens it when they are ready for it.
                showDialog = false
            )
        }.getOrNull()
    }

    /**
     * The release a background check found while the app was closed. It is shown without asking
     * GitHub again: the check that found it already spent this phone's share of the hour's requests.
     */
    private fun restoreOfferedUpdate(base: AppUpdateUiState): AppUpdateUiState =
        storedOffer()?.let { base.copy(available = it) } ?: base

    /** The release a background check wrote down, if it is still newer than this copy. */
    private fun storedOffer(): AppUpdateInfo? {
        if (store.offeredUpdateJson.isBlank()) return null
        val offered = AppUpdateInfo.fromJsonString(store.offeredUpdateJson)
        if (offered == null ||
            AppUpdater.compareVersions(offered.versionName, BuildConfig.VERSION_NAME) <= 0
        ) {
            store.offeredUpdateJson = ""
            return null
        }
        return offered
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
                val wasOffline = _state.value.isOffline
                _state.update { it.copy(isOffline = false) }
                if (wasOffline) {
                    val cur = _state.value
                    if (cur.signedIn && !cur.sessionExpired) refreshIfStale()
                    if (cur.notices.isEmpty()) loadNotices(force = false)
                    if (cur.exams == null) loadExams(force = false)
                }
            }

            override fun onLost(network: Network) {
                val offline = !NetworkClient.isOnline(getApplication())
                _state.update { it.copy(isOffline = offline) }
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
    //
    // Every stack below is moved by NavGraph and by nothing else. The rules - which screen sits
    // under which, when the bar is drawn, what back does - live there, so this class only asks
    // for the next stack and stores it.

    fun selectPrimaryTab(tab: PrimaryTab) {
        val root = NavGraph.tabRoot(tab, _state.value.academicsTab)
        _state.update { it.copy(backStack = NavGraph.selectTab(tab, it.academicsTab)) }
        loadFor(root)
        if (root is AppRoute.Notices && _state.value.notices.isEmpty()) {
            loadNotices(force = false)
        }
    }

    fun selectAcademicsTab(tab: AcademicsTab) {
        // Switching sub-tabs drops anything the previous one had opened, so back from the new
        // tab cannot walk into a sub-screen of the tab the student just left.
        _state.update {
            it.copy(academicsTab = tab, backStack = NavGraph.withAcademicsTab(it.backStack, tab))
        }
        onEnterAcademics(tab)
    }

    private fun onEnterAcademics(tab: AcademicsTab) {
        when (tab) {
            AcademicsTab.TIMETABLE -> {
                if (_state.value.deptTimetables.isEmpty()) loadDepartmentTimetables(force = false)
                // The college's own timetable sheet is what Timetable is built from, so entering
                // the tab is what asks for it.
                loadAutoTimetable(force = false)
            }
            AcademicsTab.STUDY -> {
                if (_state.value.syllabi.isEmpty()) loadSyllabi(force = false)
                if (_state.value.studyNotes.isEmpty() && !_state.value.studyNotesLoading) {
                    searchStudyNotes(defaultStudyQuery())
                }
                if (_state.value.pyqPapers.isEmpty()) loadPyq()
            }
            AcademicsTab.EXAMS -> loadExams(force = false)
            AcademicsTab.MARKS -> Unit
        }
    }

    fun navigateTo(route: AppRoute) {
        _state.update { cur ->
            cur.copy(
                backStack = NavGraph.open(cur.backStack, route),
                academicsTab = (route as? AppRoute.Academics)?.tab ?: cur.academicsTab
            )
        }
        loadFor(route)
    }

    /**
     * Opens a screen from outside the app: a notification, a widget, a deep link.
     *
     * The pages above it are put underneath it, so a tap that opens an inner screen still has a
     * way back that walks out through the pages a student would have walked in through. A tap that
     * opens a tab is just that tab. Today every notification and deep link in the app names a tab;
     * this is what makes the next one that names a screen safe to add.
     */
    fun openFromIntent(route: AppRoute) {
        _state.update { cur ->
            cur.copy(
                backStack = NavGraph.chainTo(route),
                academicsTab = (route as? AppRoute.Academics)?.tab ?: cur.academicsTab
            )
        }
        loadFor(route)
        if (route is AppRoute.Notices && _state.value.notices.isEmpty()) loadNotices(force = false)
    }

    /** What a screen needs fetched before it can show anything. */
    private fun loadFor(route: AppRoute) {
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
            cur.copy(
                academicsTab = AcademicsTab.STUDY,
                backStack = NavGraph.openTabFromHere(
                    cur.backStack,
                    PrimaryTab.ACADEMICS,
                    AcademicsTab.STUDY
                )
            )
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

    /**
     * The one shape every public page is loaded in.
     *
     * Seven pages read from the college's website: scholarships, the calendar, events, the help
     * desk, the syllabi, the societies and the departments. Each had the same thirty lines: one
     * read at a time, a loading flag, the saved copy kept when a read fails, and the one-line
     * notice that says how current the page is. Written once here, so a fix to one is a fix to all
     * seven and they cannot drift apart.
     *
     * [save] is given the new list, or null when the read failed: null means keep what is already
     * on screen, because a failed refresh must never empty a page that has a good copy.
     */
    private fun <T> loadPublicPage(
        source: PublicSource,
        busy: (AppUiState) -> Boolean,
        setLoading: (AppUiState, Boolean) -> AppUiState,
        savedCount: (AppUiState) -> Int,
        // Null is the ordinary case: a fetch that refreshed or came from the cache needs no
        // notice at all, and withNotice already treats null as "say nothing".
        save: (AppUiState, List<T>?, PublicLoadNotice?) -> AppUiState,
        fetch: suspend () -> PublicFetch<T>
    ): Job? {
        if (busy(_state.value)) return null
        return viewModelScope.launch {
            _state.update { setLoading(it, true) }
            try {
                val fetched = ReadGate.turn { fetch() }
                _state.update { cur ->
                    save(cur, fetched.items, publicLoadNotice(source, fetched.items.size, fetched.outcome))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update { cur ->
                    save(cur, null, publicLoadNotice(source, savedCount(cur), PublicFetchOutcome.Failed))
                }
            } finally {
                _state.update { setLoading(it, false) }
            }
        }
    }

    fun loadScholarships(force: Boolean = false) {
        loadPublicPage(
            source = PublicSource.Scholarships,
            busy = { it.scholarshipsLoading },
            setLoading = { cur, on -> cur.copy(scholarshipsLoading = on) },
            savedCount = { it.scholarships.size },
            save = { cur, items, notice ->
                cur.copy(
                    scholarships = items ?: cur.scholarships,
                    publicNotices = cur.publicNotices.withNotice(PublicSource.Scholarships, notice)
                )
            },
            fetch = { repo.fetchScholarships(force = force) }
        )
    }

    fun loadCalendar(force: Boolean = false) {
        loadPublicPage(
            source = PublicSource.Calendar,
            busy = { it.calendarLoading },
            setLoading = { cur, on -> cur.copy(calendarLoading = on) },
            savedCount = { it.calendarItems.size },
            save = { cur, items, notice ->
                cur.copy(
                    calendarItems = items ?: cur.calendarItems,
                    publicNotices = cur.publicNotices.withNotice(PublicSource.Calendar, notice)
                )
            },
            fetch = { repo.fetchCalendar(force = force) }
        )
    }

    /**
     * Reads the channel feed. The app reads one channel, its own, which every student sees: the
     * college's restricted first-year channel is not read at all. Nothing here is hidden by the
     * student's batch, which is what left a second- or third-year student on an empty Updates tab
     * when the whole read was gated.
     *
     * It is read from the saved copy first, so a student with no network still sees the posts that
     * were already read, with the line saying when they were fetched.
     */
    fun loadFeed(force: Boolean = false) {
        if (_state.value.feedLoading) return
        if (!force && _state.value.feed != null) return
        viewModelScope.launch {
            _state.update { it.copy(feedLoading = true) }
            val cached = CollegeFeedRepository.readCached(getApplication())
            if (cached != null && _state.value.feed == null) {
                _state.update {
                    it.copy(
                        feed = cached,
                        feedFetchedAt = CollegeFeedRepository.cachedAtMillis(getApplication())
                    )
                }
            }
            // The channel read goes through the same gate as the other pages.
            val read = runCatching {
                ReadGate.turn { CollegeFeedRepository.refresh(getApplication()) }
            }.getOrNull()
            when (read) {
                is FeedRead.Read -> {
                    // A post the channel has taken down must not keep a notification in the tray that
                    // opens nothing. Only a read that came from the host says what the channel still
                    // carries: the copy on the phone is the last thing the host said, and cancelling
                    // from it would take back a notification for a post that is still there.
                    if (!read.fromCache) {
                        val live = read.feed.posts.map { it.id }.toSet()
                        runCatching { ChannelPush.withdrawRemoved(getApplication(), live) }
                    }
                    _state.update {
                        // A saved copy that was shown because the host could not be read keeps the time
                        // it was saved at. Stamping it with the current time said "Checked just now"
                        // over posts that could be a day old.
                        it.copy(
                            feed = read.feed,
                            feedProblem = null,
                            feedFetchedAt = if (read.fromCache) {
                                CollegeFeedRepository.cachedAtMillis(getApplication())
                            } else {
                                System.currentTimeMillis()
                            }
                        )
                    }
                }
                is FeedRead.Unreadable -> _state.update { it.copy(feedProblem = read.reason) }
                null -> _state.update { it.copy(feedProblem = com.arsdportal.core.PlainLanguage.COULD_NOT_READ_CHANNEL) }
            }
            _state.update { it.copy(feedLoading = false) }
        }
    }

    fun loadEvents(force: Boolean = false) {
        loadPublicPage(
            source = PublicSource.Events,
            busy = { it.eventsLoading },
            setLoading = { cur, on -> cur.copy(eventsLoading = on) },
            savedCount = { it.events.size },
            save = { cur, items, notice ->
                cur.copy(
                    events = items ?: cur.events,
                    publicNotices = cur.publicNotices.withNotice(PublicSource.Events, notice)
                )
            },
            fetch = { repo.fetchEvents(force = force) }
        )
    }

    fun loadHelpDesk(force: Boolean = false) {
        loadPublicPage(
            source = PublicSource.HelpDesk,
            busy = { it.helpDeskLoading },
            setLoading = { cur, on -> cur.copy(helpDeskLoading = on) },
            savedCount = { it.helpDeskContacts.size },
            save = { cur, items, notice ->
                cur.copy(
                    helpDeskContacts = items ?: cur.helpDeskContacts,
                    publicNotices = cur.publicNotices.withNotice(PublicSource.HelpDesk, notice)
                )
            },
            fetch = { repo.fetchHelpDesk(force = force) }
        )
    }

    fun loadSyllabi(force: Boolean = false) {
        syllabiJob = loadPublicPage(
            source = PublicSource.Syllabi,
            busy = { it.syllabiLoading },
            setLoading = { cur, on -> cur.copy(syllabiLoading = on) },
            savedCount = { it.syllabi.size },
            save = { cur, items, notice ->
                cur.copy(
                    syllabi = items ?: cur.syllabi,
                    publicNotices = cur.publicNotices.withNotice(PublicSource.Syllabi, notice)
                )
            },
            fetch = { repo.fetchSyllabi(force = force) }
        )
    }

    fun loadSocieties(force: Boolean = false) {
        loadPublicPage(
            source = PublicSource.Societies,
            busy = { it.societiesLoading },
            setLoading = { cur, on -> cur.copy(societiesLoading = on) },
            savedCount = { it.societies.size },
            save = { cur, items, notice ->
                cur.copy(
                    societies = items ?: cur.societies,
                    publicNotices = cur.publicNotices.withNotice(PublicSource.Societies, notice)
                )
            },
            fetch = { repo.fetchSocieties(force = force) }
        )
    }

    fun loadDepartments(force: Boolean = false) {
        loadPublicPage(
            source = PublicSource.Departments,
            busy = { it.departmentsLoading },
            setLoading = { cur, on -> cur.copy(departmentsLoading = on) },
            savedCount = { it.departments.size },
            save = { cur, items, notice ->
                cur.copy(
                    departments = items ?: cur.departments,
                    // An empty list is only explained when a read actually ran, so a failed read
                    // leaves this as it was.
                    departmentsFetched = if (items != null) {
                        items.isNotEmpty() || NetworkClient.isOnline(getApplication())
                    } else {
                        cur.departmentsFetched
                    },
                    publicNotices = cur.publicNotices.withNotice(PublicSource.Departments, notice)
                )
            },
            fetch = { repo.fetchDepartments(force = force) }
        )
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
                it.copy(
                    studyNotes = emptyList(),
                    studyQuery = "",
                    studyNotesLoading = false,
                    studyNotesError = null
                )
            }
            return
        }
        studyJob?.cancel()
        studyJob = viewModelScope.launch {
            // The list is cleared as the search starts. Leaving the last query's notes on
            // screen meant a failed search showed them under the new query's name.
            _state.update {
                it.copy(studyQuery = q, studyNotesLoading = true, studyNotesError = null, studyNotes = emptyList())
            }
            try {
                // A search that fails and a search that finds nothing are different news. The
                // failure is kept so the screen can say so instead of drawing "no notes loaded",
                // which would be a statement about the search that never ran.
                val items = try {
                    repo.searchStudyNotes(q)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
                if (items == null) {
                    _state.update {
                        it.copy(
                            studyNotesError = com.arsdportal.core.PlainLanguage.COULD_NOT_LOAD_NOTES
                        )
                    }
                } else {
                    _state.update { it.copy(studyNotes = items, studyNotesError = null) }
                }
            } finally {
                _state.update { it.copy(studyNotesLoading = false) }
            }
        }
    }

    /**
     * Loads previous year papers for whoever is signed in: the course and paper names come
     * from their own portal session, so nothing here is specific to one course. A cached list
     * is shown immediately and never replaced by an empty screen when a fetch fails.
     */
    fun loadPyq(force: Boolean = false) {
        // A second tap while the first search is still out does nothing: the retry the screen
        // offers must not send the same request twice.
        if (pyqJob?.isActive == true) return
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
        pyqJob = viewModelScope.launch {
            _state.update { it.copy(pyqLoading = true) }
            val paperNames = (snap.papers.map { it.paperName } + snap.attendance.map { it.paperName })
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
            // A third year student's semester reads "V", and a digits-only read left this at 0,
            // which means no semester filter at all: papers matched on name alone and could come
            // from another semester.
            val semester = CourseTimetableEngine.parseSemesterToken(snap.profile.semester) ?: 0
            val result = try {
                repo.fetchPyqPapers(snap.profile.courseName, paperNames, semester)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                CollegeWebsiteClient.PyqResult.Failed("Could not read the question paper library.")
            }
            when (result) {
                is CollegeWebsiteClient.PyqResult.Papers -> {
                    store.pyqCache = PyqSource.encodeCache(result.papers)
                    store.pyqCacheAt = System.currentTimeMillis()
                    _state.update {
                        it.copy(
                            pyqLoading = false,
                            pyqPapers = result.papers,
                            pyqMessage = if (result.papers.isEmpty()) {
                                "The library has nothing for your subjects in this semester yet."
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
        _state.update {
            it.copy(
                needsReauth = true,
                loginError = "The college signed you out. Enter your password to sign in again.",
                loginErrorKind = LoginErrorKind.OTHER
            )
        }
    }

    fun dismissReauth() {
        if (_state.value.snapshot != null) {
            _state.update { it.copy(needsReauth = false, loginError = null, loginErrorKind = LoginErrorKind.NONE) }
        }
    }

    suspend fun loadArticleDetail(url: String): ArticleDetail = repo.fetchArticleDetail(url)

    suspend fun downloadDocumentBytes(url: String, bypassCache: Boolean = false): ByteArray? =
        repo.downloadBytes(url, bypassCache = bypassCache)

    fun navigateBack(): Boolean {
        var moved = false
        _state.update { cur ->
            // NavGraph answers both cases: a page under this one is popped, and a tab root goes
            // Home. Home itself has nothing above it, and back there leaves the app.
            val next = NavGraph.back(cur.backStack) ?: return@update cur
            moved = true
            val revealed = next.lastOrNull() as? AppRoute.Academics
            cur.copy(
                backStack = next,
                academicsTab = revealed?.tab ?: cur.academicsTab
            )
        }
        return moved
    }

    // ---- Authentication ----

    fun signIn(roll: String, name: String, password: String) {
        if (loginJob?.isActive == true || _state.value.loginBusy) return
        val cleanRoll = roll.trim()
        val cleanName = name.trim()
        if (cleanRoll.isBlank() || cleanName.isBlank() || password.isBlank()) {
            _state.update {
                it.copy(
                    loginError = "Enter your college roll number, full name, and portal password.",
                    loginErrorKind = LoginErrorKind.OTHER
                )
            }
            return
        }
        loginJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    loginBusy = true,
                    loginStage = "Connecting to portal...",
                    loginError = null,
                    loginErrorKind = LoginErrorKind.NONE
                )
            }
            try {
                val snap = repo.signIn(cleanRoll, cleanName, password) { stage ->
                    _state.update { it.copy(loginStage = stage) }
                }
                val firstLogin = !store.firstLoginWelcomeShown
                _state.update {
                    it.copy(
                        onboardingComplete = true,
                        // The one question about attendance alerts, asked here and only here, so
                        // it lands after the sign-in that made it meaningful and before Home.
                        askAttendanceAlerts = !store.attendanceAlertsAsked,
                        showFirstLoginWelcome = firstLogin,
                        loginBusy = false,
                        loginStage = null,
                        loginErrorKind = LoginErrorKind.NONE,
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
                }
                refreshWidgetsAsync()
                ArsdSyncWorker.schedule(getApplication())
                loadNotices(force = false)
                loadEvents(force = false)
                loadDepartmentTimetables(force = false)
                loadSyllabi(force = false)
                loadExams(force = false)
                loadPyq(force = false)
                searchStudyNotes(defaultStudyQuery())
            } catch (e: LoginFailedException) {
                _state.update {
                    it.copy(
                        loginBusy = false,
                        loginStage = null,
                        loginError = com.arsdportal.core.PlainLanguage.forFailure(e),
                        loginErrorKind = LoginErrorKind.REJECTED
                    )
                }
            } catch (e: CertificateProblemException) {
                // No transient message here. The line it writes lives in the shell, which is not
                // composed while the sign-in screen is up: the message would be set, never seen,
                // and could still be sitting there the next time the shell draws. The sign-in
                // screen's own banner says what happened, and it is the only voice for this.
                // Never continue a session over plain HTTP. The session is closed and what is on
                // screen stays as saved data with its own fetch time.
                repo.clearAuthOnly()
                _state.update { cur ->
                    cur.copy(
                        // The sign-in never finished, so the screen has to be told: it used to keep
                        // its spinner running for as long as the app was open.
                        loginBusy = false,
                        loginStage = null,
                        loginError = com.arsdportal.core.PlainLanguage.forFailure(e),
                        loginErrorKind = LoginErrorKind.UNREACHABLE,
                        syncing = false,
                        syncStage = null,
                        certificateProblem = true,
                        sessionExpired = true,
                        freshness = if (cur.snapshot != null) DataFreshness.CACHED else DataFreshness.FAILED,
                        syncError = null
                    )
                }
            } catch (_: NetworkUnavailableException) {
                // Same reason as the certificate path above: the banner under the fields is where
                // this is said, and the shell's line is not on screen to say it.
                _state.update {
                    it.copy(
                        loginBusy = false,
                        loginStage = null,
                        loginError = com.arsdportal.core.PlainLanguage.NO_CONNECTION,
                        loginErrorKind = LoginErrorKind.UNREACHABLE
                    )
                }
            } catch (e: PortalUnavailableException) {
                _state.update {
                    it.copy(
                        loginBusy = false,
                        loginStage = null,
                        loginError = com.arsdportal.core.PlainLanguage.forFailure(e),
                        loginErrorKind = LoginErrorKind.UNREACHABLE
                    )
                }
            } catch (_: RequestCancelledException) {
                _state.update {
                    it.copy(loginBusy = false, loginStage = null, loginError = null, loginErrorKind = LoginErrorKind.NONE)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update {
                    it.copy(
                        loginBusy = false,
                        loginStage = null,
                        // Not a rejected password: something the app did not expect went wrong,
                        // and telling him to check his details would blame him for it.
                        loginError = com.arsdportal.core.PlainLanguage.SOMETHING_WENT_WRONG,
                        loginErrorKind = LoginErrorKind.OTHER
                    )
                }
            }
        }
    }

    fun cancelSignIn() {
        runCatching { repo.cancelSignIn() }
        loginJob?.cancel()
        _state.update { it.copy(loginBusy = false, loginStage = null, loginErrorKind = LoginErrorKind.NONE) }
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
        showTransient("Signed out. Saved portal data has been cleared from this phone.")
        loginJob?.cancel()
        syncJob?.cancel()
        examJob?.cancel()
        autoTimetableJob?.cancel()
        noticeJob?.cancel()
        studyJob?.cancel()
        pyqJob?.cancel()
        syllabiJob?.cancel()
        deptTimetablesJob?.cancel()
        viewModelScope.launch {
            // Signing out must finish even if the portal cannot be told: the local record is what
            // matters, and a failure here used to end the app instead of the session.
            runCatching { repo.signOut() }
                .onFailure { CrashLog.recordStep(getApplication(), "sign-out", it.toString()) }
            ArsdSyncWorker.cancel(getApplication())
            // The notifications already in the tray are about the student who just left, so they
            // go with the rest of the record instead of staying on the lock screen.
            ArsdAlerts.cancelAll(getApplication())
            // The notification token belongs to the student who just left, not to the phone.
            runCatching { PushRegistration.forget(getApplication(), store) }
            // Signing out leaves nothing behind that describes this student, including the local
            // diagnostics: a crash trace can carry a page address with a roll number in it.
            com.arsdportal.data.CrashLog.clear(getApplication())
            com.arsdportal.data.ProfileImages.forget(getApplication())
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
                    isOffline = !NetworkClient.isOnline(getApplication()),
                    notices = prev.notices,
                    newNoticeIds = prev.newNoticeIds,
                    noticesFetchedAt = prev.noticesFetchedAt,
                    deptTimetables = prev.deptTimetables,
                    events = prev.events,
                    calendarItems = prev.calendarItems,
                    themeMode = store.themeMode,
                    highContrast = store.highContrast,
                    textScale = store.textScale,
                    reduceMotion = store.reduceMotion,
                    accent = store.accent,
                    amoledBlack = store.amoledBlack,
                    dynamicColour = store.dynamicColour,
                    alertsEnabled = store.shortageAlerts,
                    examRemindersEnabled = store.examReminders,
                    updateAlertsEnabled = store.updateAlerts,
                    targetAttendancePercent = store.targetAttendancePercent,
                    recordSyncMinutes = store.recordSyncMinutes,
                    recordNotifications = store.recordNotifications,
                    whatsNew = prev.whatsNew,
                    updateState = prev.updateState
                )
            }
            refreshWidgetsAsync()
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
        if (_state.value.academicsTab == AcademicsTab.TIMETABLE) {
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
        val now = System.currentTimeMillis()
        if (!OpenRefresh.due(lastPublicReadAt, now)) return
        lastPublicReadAt = now
        // The student's own record first. The gate lets two reads through at a time, so starting
        // the pages first put attendance and marks behind four page reads on a slow link.
        if (_state.value.signedIn && store.hasLogin() && syncJob?.isActive != true) {
            refresh(force = true, userInitiated = false)
        }
        loadNotices(force = true)
        loadEvents(force = true)
        loadCalendar(force = true)
        loadScholarships(force = true)
        // The channel is only for a batch it belongs to, so it is read once there is a record to
        // decide that from.
        if (_state.value.snapshot != null) loadFeed(force = true)
        // His own record too. The sign-in itself is what the student asked for; a saved record with
        // no credentials still opens the app, and the pages above are already being read.
        // His own record was started above, before the pages.
    }

    /**
     * How often the phone checks his record while the app is closed. 0 turns the check off without
     * touching the other notifications.
     */
    fun setRecordNotifications(enabled: Boolean) {
        store.recordNotifications = enabled
        _state.update { it.copy(recordNotifications = enabled) }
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
        syncJob = viewModelScope.launch {
            val previousSnap = _state.value.snapshot
            _state.update { it.copy(syncing = true, syncStage = "Connecting to portal...", syncError = null) }
            // The one status channel: a plain line on screen, announced as it changes. Every
            // refresh control ends up here, so a student never taps and hears nothing. The line
            // that starts the refresh is announced before this, so it is not stated twice.
            // The certificate is checked before anything is sent, so a bad certificate is never
            // mistaken for a wrong password or for being offline.
            if (PortalCertificate.check() == PortalCertificateState.PROBLEM) {
                repo.clearAuthOnly()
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
                val snap = ReadGate.turn {
                    repo.refresh(force = force) { stage ->
                        _state.update { it.copy(syncStage = stage) }
                    }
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
                    _state.update { cur ->
                        cur.copy(
                            syncing = false,
                            syncStage = null,
                            sessionExpired = false,
                            snapshot = snap,
                            // A fetch that worked clears the certificate line: the site is reachable
                            // securely again, and a line that stayed up would say otherwise.
                            certificateProblem = false,
                            freshness = if (force || repo.isSyncNeeded(snap.fetchedAt)) DataFreshness.FRESH else DataFreshness.CACHED,
                            syncError = null,
                            exams = if (academicCycleChanged) null else cur.exams,
                            studyNotes = if (academicCycleChanged) emptyList() else cur.studyNotes,
                            autoTimetable = if (academicCycleChanged) null else cur.autoTimetable
                        )
                    }
                    // What actually changed, for the one notification that says so. A sync that
                    // found nothing reports nothing.
                    val changes = RecordDiff.between(previous = previousSnap, fresh = snap)
                    if (!changes.isEmpty) {
                        ArsdAlerts.notifyRecordChanged(getApplication(), store, changes)
                    }
                    // The photograph and the signature are fetched from the portal after the
                    // record, and a student who has uploaded neither keeps the quiet empty state.
                    launch {
                        ProfileImages.refresh(getApplication(), snap.profile.collegeRoll)
                        _state.update {
                            it.copy(
                                hasPhoto = ProfileImages.has(getApplication(), signature = false),
                                hasSignature = ProfileImages.has(getApplication(), signature = true)
                            )
                        }
                    }
                    refreshWidgetsAsync()
                    loadExams(force = academicCycleChanged)
                    if (academicCycleChanged) {
                        loadPyq(force = true)
                        loadSyllabi(force = true)
                        if (_state.value.academicsTab == AcademicsTab.TIMETABLE) {
                            loadAutoTimetable(force = true)
                        }
                    } else if (_state.value.syllabi.isEmpty()) {
                        loadSyllabi(force = false)
                    }
                    if (semChanged) {
                        showTransient("Semester updated to ${snap.profile.semester}. Reading the new exams and syllabus.")
                    } else if (userInitiated) {
                        showTransient("Updated from the portal and every page at " + clockTime())
                    }
                } else {
                    _state.update { it.copy(syncing = false, syncStage = null) }
                }
            } catch (_: SessionExpiredException) {
                repo.clearAuthOnly()
                _state.update { cur ->
                    cur.copy(
                        syncing = false,
                        syncStage = null,
                        sessionExpired = true,
                        freshness = if (cur.snapshot != null) DataFreshness.CACHED else DataFreshness.FAILED,
                        syncError = com.arsdportal.core.PlainLanguage.SESSION_ENDED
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
            } catch (e: CertificateProblemException) {
                // The phone would not accept the college's certificate. That is its own state, not
                // the generic "could not refresh": it is the line that says the site could not be
                // reached securely, and it is set whether or not the student asked for this refresh.
                _state.update { cur ->
                    cur.copy(
                        syncing = false,
                        syncStage = null,
                        certificateProblem = true,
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
                        syncError = if (userInitiated) com.arsdportal.core.PlainLanguage.COULD_NOT_REFRESH else null
                    )
                }
            }
        }
    }

    // ---- Notices ----

    fun loadNotices(force: Boolean = false) {
        if (noticeJob?.isActive == true) return
        noticeJob = viewModelScope.launch {
            _state.update { it.copy(noticesLoading = true, noticesError = null) }
            try {
                val (items, fetchedAt) = ReadGate.turn { repo.fetchNotices(force = force) }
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
                        noticesError = if (items.isEmpty()) "The college website has no notices right now." else null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update { cur ->
                    cur.copy(
                        noticesLoading = false,
                        noticesError = if (cur.notices.isEmpty()) {
                            "Could not load notices from the college website. Check your connection and try again."
                        } else {
                            "Could not refresh notices. Showing saved notices."
                        }
                    )
                }
            }
        }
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
        val cached = _state.value.exams
        val age = if (cached != null) System.currentTimeMillis() - cached.fetchedAt else Long.MAX_VALUE
        val fresh = !force && cached != null && cached.problem.isBlank() && cached.entries.isNotEmpty() &&
            age in 0 until ExamsRepository.CACHE_TTL_MILLIS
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
            _state.update { it.copy(examBusy = true, examProblem = null) }
            val courseLabel = snap.profile.courseName.ifBlank { snap.profile.courseCode }
            val result = try {
                ExamsRepository.read(
                    courseLabel,
                    papers,
                    forceRefresh = force,
                    semester = snap.profile.semester,
                    // The portal's own category for each paper, so a code printed on both the AEC
                    // and the GE sheet resolves to the one he actually holds.
                    categories = snap.papers
                        .filter { it.paperCode.isNotBlank() && it.discipline.isNotBlank() }
                        .associate { it.paperCode.trim() to it.discipline }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                // Throwable, not Exception: running out of memory on a malformed sheet is an Error,
                // and it used to escape this boundary and take the app with it - then again on the
                // next refresh, because the bytes were cached. One bad sheet now means one problem
                // message, not a crash loop.
                ExamResult(problem = "Could not load date sheets from exam.du.ac.in right now.")
            }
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
    }

    // ---- Timetable ----

    fun loadDepartmentTimetables(force: Boolean = false) {
        if (_state.value.deptTimetablesLoading) return
        deptTimetablesJob = viewModelScope.launch {
            _state.update { it.copy(deptTimetablesLoading = true, deptTimetablesError = null) }
            val result = try {
                Result.success(ReadGate.turn { repo.fetchDepartmentTimetables(force = force) })
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Result.failure(t)
            }
            result.onSuccess { links ->
                _state.update {
                    it.copy(
                        deptTimetables = links,
                        deptTimetablesLoading = false,
                        deptTimetablesError = if (links.isEmpty()) com.arsdportal.core.PlainLanguage.COULD_NOT_LOAD_TIMETABLES else null
                    )
                }
            }.onFailure {
                _state.update {
                    it.copy(
                        deptTimetablesLoading = false,
                        deptTimetablesError = com.arsdportal.core.PlainLanguage.COULD_NOT_LOAD_TIMETABLES
                    )
                }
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
        _state.update { cur ->
            val filtered = if (existingId != null) cur.classes.filterNot { it.id == existingId } else cur.classes
            val updated = TimetableCodec.sortSlots(filtered + slot)
            store.timetableJson = TimetableCodec.encodeJson(updated)
            cur.copy(classes = updated)
        }
        refreshWidgetsAsync()
    }

    /**
     * Deletes one class and keeps it, so a wrong tap is one tap away from being undone. The class
     * is held in the screen's own state, not written anywhere, so it is gone when the app is.
     */
    fun deleteClassSlot(id: String) {
        val removed = _state.value.classes.firstOrNull { it.id == id } ?: return
        _state.update { cur ->
            val updated = cur.classes.filterNot { it.id == id }
            store.timetableJson = TimetableCodec.encodeJson(updated)
            cur.copy(classes = updated, lastDeletedSlot = removed)
        }
        refreshWidgetsAsync()
        // No transient message here: the timetable's snackbar carries the message and the Undo
        // action, and two announcements - one of them pointing at a place Undo no longer is -
        // is worse than none.
    }

    /** Puts back the class the last delete removed, in its own place in the week. */
    fun undoDeleteClassSlot() {
        val slot = _state.value.lastDeletedSlot ?: return
        _state.update { cur ->
            if (cur.classes.any { it.id == slot.id }) return@update cur.copy(lastDeletedSlot = null)
            val restored = TimetableCodec.sortSlots(cur.classes + slot)
            store.timetableJson = TimetableCodec.encodeJson(restored)
            cur.copy(classes = restored, lastDeletedSlot = null)
        }
        refreshWidgetsAsync()
        showTransient("Put back ${slot.subject}.")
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
        showTransient("Imported ${res().getQuantityString(R.plurals.timetable_slots, normalized.size, normalized.size)}.")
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
        autoTimetableJob = viewModelScope.launch {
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
                        ?: "Could not make a timetable from the college's files."
                )
            }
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
                type = c.type.ifBlank { "Theory" },
                periodNumber = if (c.periodNumber > 0) c.periodNumber else c.periodLabel.toIntOrNull() ?: 0
            )
        }
        if (candidateSlots.isEmpty()) {
            showTransient("There were no classes with times to import.")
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
            if (addedCount > 0) "Added ${res().getQuantityString(R.plurals.classes, addedCount, addedCount)} to your Timetable."
            else "All ${res().getQuantityString(R.plurals.classes, candidateSlots.size, candidateSlots.size)} are already in your Timetable."
        )
    }

    // ---- Preferences, Security & Export ----

    /** Re-locks when the app leaves the foreground, so a handed-over phone is not open. */
    fun lockNow() {
        _state.update { s ->
            if (s.biometricLock && s.unlocked) s.copy(unlocked = false, lockMessage = null) else s
        }
    }

    fun unlockApp() {
        _state.update { it.copy(unlocked = true, lockMessage = null) }
    }

    fun reportLockFailure(message: String) {
        _state.update { it.copy(unlocked = false, lockMessage = message) }
    }

    fun setThemeMode(mode: ThemeMode) {
        store.themeMode = mode
        _state.update { it.copy(themeMode = mode) }
    }

    fun setHighContrast(enabled: Boolean) {
        store.highContrast = enabled
        _state.update { it.copy(highContrast = enabled) }
    }

    /**
     * The app's own text size.
     *
     * It is a multiplier on the phone's font scale and is applied by the theme, so every screen
     * grows at once. The bottom bar does not hide its labels at a large scale any more - it wraps
     * them and grows - and it reads the same density, so it grows with this setting too.
     */
    fun setTextScale(scale: Float) {
        val clamped = scale.coerceIn(SecureStore.MIN_TEXT_SCALE, SecureStore.MAX_TEXT_SCALE)
        store.textScale = clamped
        _state.update { it.copy(textScale = clamped) }
    }

    /** Turns the app's animations off without changing what any screen shows. */
    fun setReduceMotion(enabled: Boolean) {
        store.reduceMotion = enabled
        _state.update { it.copy(reduceMotion = enabled) }
    }

    /** The accent palette. Applied by the theme, so every screen changes at once. */
    fun setAccent(accent: AccentPalette) {
        store.accent = accent
        _state.update { it.copy(accent = accent) }
    }

    /**
     * True-black surfaces. Remembered whether or not the app is dark right now, so a student who
     * sets it in the evening still has it in the morning when the phone turns dark again.
     */
    fun setAmoledBlack(enabled: Boolean) {
        store.amoledBlack = enabled
        _state.update { it.copy(amoledBlack = enabled) }
    }

    /** The wallpaper palette. Ignored below Android 12 by the theme itself, not by the switch. */
    fun setDynamicColour(enabled: Boolean) {
        store.dynamicColour = enabled
        _state.update { it.copy(dynamicColour = enabled) }
    }

    /**
     * Recomputes whether this phone can lock the app, so a screen lock the student has just set up
     * in Android Settings shows up here instead of staying greyed until the process restarts.
     */
    fun refreshBiometricAvailability() {
        val available = checkBiometricSupport(getApplication())
        if (available != _state.value.biometricAvailable) {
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
        if (enabled) {
            UpdateCheckWorker.schedule(getApplication())
        } else {
            UpdateCheckWorker.cancel(getApplication())
        }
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

    /**
     * The answer to the one question about attendance alerts.
     *
     * The answer is the switch Settings already shows, and it is marked as asked either way, so the
     * screen never comes back. Saying no leaves the background check unscheduled rather than
     * scheduled and silenced.
     */
    fun answerAttendanceAlerts(wantsAlerts: Boolean) {
        store.shortageAlerts = wantsAlerts
        store.attendanceAlertsAsked = true
        _state.update { it.copy(askAttendanceAlerts = false, alertsEnabled = wantsAlerts) }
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

    /**
     * How much the documents kept for offline reading take on this phone, so the row that offers
     * to clear them can say what it will free. Read off the disk, not estimated.
     */
    suspend fun documentCacheBytes(): Long = withContext(Dispatchers.IO) { store.docCacheBytes() }

    fun clearPublicCaches() {
        store.clearPublicCaches()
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
                autoTimetable = null
            )
        }
        showTransient("Saved notices and documents cleared from this phone.")
    }

    suspend fun exportPdfRecord(): PdfExportOutcome {
        val snapshot = _state.value.snapshot ?: return PdfExportOutcome.NoRecord
        return runCatching { PdfExporter.writeAttendanceAndMarks(getApplication(), snapshot) }
            .fold(
                onSuccess = { PdfExportOutcome.Ready(it) },
                onFailure = {
                    PdfExportOutcome.Failed(com.arsdportal.core.PlainLanguage.PDF_NOT_WRITTEN)
                }
            )
    }

    fun acceptDisclaimer() {
        store.disclaimerAccepted = true
        store.acceptedDisclaimerVersion = LegalContent.CURRENT_LEGAL_VERSION
        store.acceptedAtMillis = System.currentTimeMillis()
        _state.update { it.copy(onboardingComplete = true) }
    }

    fun dismissFirstLoginWelcome(openAbout: Boolean = false) {
        store.firstLoginWelcomeShown = true
        _state.update { it.copy(showFirstLoginWelcome = false) }
        if (openAbout) navigateTo(AppRoute.About)
    }

    fun clearTransientMessage() {
        _state.update { it.copy(transientMessage = null) }
    }

    /** The time as a student reads it, used in the status line and its announcement. */
    private fun clockTime(): String =
        java.text.SimpleDateFormat("h:mm a", java.util.Locale.getDefault())
            .format(java.util.Date(System.currentTimeMillis()))

    fun showTransient(msg: String) {
        _state.update { it.copy(transientMessage = msg) }
    }

    fun checkForUpdates(manual: Boolean = true) {
        if (updateCheckJob?.isActive == true) return
        val app = getApplication<Application>()
        if (!NetworkClient.isOnline(app)) {
            if (manual) {
                val msg = UpdateWords.CHECK_OFFLINE
                _state.update { it.copy(updateState = it.updateState.copy(error = msg)) }
                showTransient(msg)
            }
            return
        }
        val now = System.currentTimeMillis()
        // GitHub answers 60 requests an hour to one address, and the college puts every student
        // behind one. So the app asks rarely, and after GitHub says the limit is reached it stays
        // quiet for an hour instead of trying again on the next tap.
        if (UpdateCheckPolicy.inCooldown(store.updateCooldownUntil, now)) {
            if (manual) {
                val msg = UpdateWords.CHECK_REFUSED
                _state.update { it.copy(updateState = it.updateState.copy(checking = false, error = msg)) }
                showTransient(msg)
            }
            return
        }
        val due = if (manual) {
            UpdateCheckPolicy.manualDue(store.lastUpdateCheckAt, now)
        } else {
            UpdateCheckPolicy.automaticDue(store.lastUpdateCheckAt, now)
        }
        if (!due) {
            if (manual) showTransient(UpdateWords.CHECK_AGAIN_SHORTLY)
            return
        }
        updateCheckJob = viewModelScope.launch {
            _state.update { it.copy(updateState = it.updateState.copy(checking = true, error = null)) }
            val result = AppUpdater.checkForUpdate(BuildConfig.VERSION_NAME)
            val checkedAt = System.currentTimeMillis()
            store.lastUpdateCheckAt = checkedAt
            when (result) {
                is UpdateCheckResult.Available -> {
                    val skipped = store.dismissedUpdateTag == result.info.tagName
                    val offeredTag = result.info.tagName
                    // Kept, so the row on Home and the profile row say the same thing after a
                    // restart as they do now.
                    store.offeredUpdateJson = result.info.toJsonString()
                    _state.update { cur ->
                        val prevInfo = cur.updateState.available
                        val sameRelease = prevInfo?.tagName == result.info.tagName
                        // One notification per release, not one per check, and none for a version
                        // the student has already skipped.
                        if (!sameRelease && !skipped) {
                            runCatching {
                                ArsdAlerts.notifyUpdateAvailable(
                                    getApplication(),
                                    result.info.versionName,
                                    result.info.tagName
                                )
                            }
                        }
                        if (!sameRelease) {
                            store.pendingUpdateJson = ""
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
                                // A different release is a different file, so a mismatch recorded for
                                // the old one must not keep this prompt on the release page.
                                manualInstallNeeded = if (sameRelease) cur.updateState.manualInstallNeeded else false,
                                manualInstallReason = if (sameRelease) cur.updateState.manualInstallReason else null,
                                showDialog = manual,
                                error = null
                            )
                        )
                    }
                    // The prompt is already on screen at this point. The change list for the
                    // offered release is read next and dropped in when it arrives, so a slow
                    // network delays the notes rather than the prompt.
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
                    store.offeredUpdateJson = ""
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
                                error = null
                            )
                        )
                    }
                    if (manual) showTransient(UpdateWords.NEWEST)
                }
                UpdateCheckResult.RateLimited -> {
                    // An hour of quiet, remembered across restarts, so a reopen does not spend
                    // the next student's share of the same address's budget.
                    store.updateCooldownUntil = UpdateCheckPolicy.cooldownUntil(checkedAt)
                    val msg = UpdateWords.CHECK_REFUSED
                    _state.update {
                        it.copy(
                            updateState = it.updateState.copy(
                                checking = false,
                                checkedAtMillis = checkedAt,
                                error = msg
                            )
                        )
                    }
                    if (manual) showTransient(msg)
                }
                is UpdateCheckResult.Failed -> {
                    _state.update {
                        it.copy(
                            updateState = it.updateState.copy(
                                checking = false,
                                checkedAtMillis = checkedAt,
                                error = result.message
                            )
                        )
                    }
                    if (manual) showTransient(result.message)
                }
            }
        }
    }

    fun openUpdateDialog() {
        val current = _state.value.updateState
        if (current.available != null) {
            _state.update {
                it.copy(
                    updateState = it.updateState.copy(
                        showDialog = true,
                        error = null,
                        // The card is open again, so the row on Home comes back with it. Skipping a
                        // version hides the row; opening the card by hand is the student asking
                        // about it again, and a card offering the release while Home hides it is
                        // two screens disagreeing.
                        dismissedBannerTag = ""
                    )
                )
            }
            return
        }
        // A background check can find a release while the app is already open, and the tap on its
        // notification arrives here with nothing in the screen yet. Its answer is used before
        // another request is spent asking the same question, which the check budget would refuse.
        val stored = storedOffer()
        if (stored != null) {
            _state.update {
                it.copy(
                    updateState = it.updateState.copy(
                        available = stored,
                        showDialog = true,
                        error = null,
                        dismissedBannerTag = ""
                    )
                )
            }
            return
        }
        checkForUpdates(manual = true)
    }

    /**
     * The card closed with Later. Later means later: the row on Home keeps saying an update is
     * ready, the next scheduled check offers it again, and the version is not silenced. Only Skip
     * this version stops the offers, and Check for updates brings it back.
     */
    fun dismissUpdateDialog() {
        _state.update {
            it.copy(updateState = it.updateState.copy(showDialog = false, error = null))
        }
    }

    /** Never offer this version again, until a check is asked for by hand. */
    fun skipUpdateVersion() {
        val tag = _state.value.updateState.available?.tagName ?: return
        store.dismissedUpdateTag = tag
        _state.update {
            it.copy(
                updateState = it.updateState.copy(
                    showDialog = false,
                    error = null,
                    dismissedBannerTag = tag
                )
            )
        }
    }

    /**
     * The row on Home says "Hide until next time", so nothing is written down: the row is back the
     * next time the app opens, and the update is still offered.
     */
    fun dismissUpdateBanner() {
        val tag = _state.value.updateState.available?.tagName ?: return
        _state.update { it.copy(updateState = it.updateState.copy(dismissedBannerTag = tag)) }
    }

    /** The phone's own page for letting this app install its updates, opened on the student's tap. */
    fun openInstallPermissionSetting() {
        AppUpdater.openInstallPermissionSetting(getApplication<Application>())
    }

    fun downloadAndInstallUpdate() {
        val info = _state.value.updateState.available ?: return
        // A second tap while a download or an install is already running must not start another
        // one. The dialog disables its button, but the tap can still arrive before that lands.
        if (updateDownloadJob?.isActive == true || _state.value.updateState.installing) return
        val app = getApplication<Application>()
        updateDownloadCancelled.set(false)
        UpdateInstallState.reset()
        CrashLog.recordStep(app, "download-start", "v${info.versionName} ${info.apkFileName}")
        updateDownloadJob = viewModelScope.launch {
            _downloadProgress.value = DownloadProgress(totalBytes = info.apkSizeBytes)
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
                        etaSeconds = -1L
                    )
                )
            }
            var lastUiEmit = 0L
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
                            _downloadProgress.value = DownloadProgress(
                                downloadedBytes = read,
                                totalBytes = total,
                                speedBytesPerSecond = speed,
                                etaSeconds = eta
                            )
                        }
                    },
                    isCancelled = { updateDownloadCancelled.get() },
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
            } catch (e: UpdateStoppedException) {
                // The sentence is the app's own, written for a student, so it goes to the card as
                // it stands. Only the step name goes to the log beside it.
                CrashLog.recordStep(app, "download-stopped", "${e.step} ${e.message}")
                _state.update {
                    it.copy(
                        updateState = it.updateState.copy(
                            downloading = false,
                            installing = false,
                            error = e.message,
                            stage = UpdateStage.Failed,
                            failedStep = e.step.name,
                            speedBytesPerSecond = 0L,
                            etaSeconds = -1L
                        )
                    )
                }
            } catch (e: Exception) {
                CrashLog.recordStep(app, "download-failed", e.toString())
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
                // Nothing in this flow may close the app. A failure that is not an Exception is
                // written down and shown in the dialog as an honest message instead.
                CrashLog.recordStep(app, "download-crashed", t.toString())
                runCatching { CrashLog.record(app, Thread.currentThread(), t) }
                _state.update {
                    it.copy(
                        updateState = it.updateState.copy(
                            downloading = false,
                            installing = false,
                            error = UpdateWords.STOPPED_UNEXPECTEDLY,
                            stage = UpdateStage.Failed,
                            failedStep = "Download"
                        )
                    )
                }
            }
        }
    }

    fun cancelUpdateDownload() {
        updateDownloadCancelled.set(true)
        updateDownloadJob?.cancel()
        updateDownloadJob = null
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
        viewModelScope.launch {
            try {
                // The file may have been downloaded in an earlier run, so it is checked again here
                // before the installer sees it: the download path's checks are the only thing that
                // stands between a replaced or truncated file and the installer.
                val problem = withContext(Dispatchers.IO) {
                    AppUpdater.verifyReadyApk(getApplication(), file, info)
                }
                if (problem != null) {
                    runCatching { file.delete() }
                    store.pendingUpdateJson = ""
                    _state.update {
                        it.copy(
                            updateState = it.updateState.copy(
                                downloadedApkPath = null,
                                installing = false,
                                error = problem
                            )
                        )
                    }
                    return@launch
                }
                launchInstallerForFile(info, file)
            } catch (t: Throwable) {
                CrashLog.recordStep(getApplication(), "install-crashed", t.toString())
                _state.update {
                    it.copy(
                        updateState = it.updateState.copy(
                            installing = false,
                            error = UpdateWords.INSTALL_STOPPED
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
        when (val result = runCatching { AppUpdater.launchApkInstaller(app, apkFile) }
            .getOrElse { error ->
                CrashLog.recordStep(app, "install-launch", error.toString())
                InstallLaunchResult.Failed(
                    error.message?.takeIf { it.isNotBlank() }
                        ?: UpdateWords.INSTALL_NOT_STARTED
                )
            }) {
            InstallLaunchResult.Launched -> {
                persistPendingUpdate(info, apkFile.absolutePath, needsPerm = false)
                _state.update {
                    it.copy(
                        updateState = it.updateState.copy(
                            needsInstallPermission = false,
                            installing = true,
                            error = null,
                            stage = UpdateStage.Installing,
                            failedStep = null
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
                            error = result.message,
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
