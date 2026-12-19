package com.arsdportal

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.arsdportal.data.CrashLog
import com.arsdportal.data.DaylightTheme
import com.arsdportal.data.Greeting
import com.arsdportal.data.InAppDocument
import com.arsdportal.data.LegalContent
import com.arsdportal.notifications.ArsdAlerts
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.PermissionAsks
import com.arsdportal.ui.components.StatusBanner
import com.arsdportal.ui.components.UpdateDialog
import com.arsdportal.ui.login.LoginScreen
import com.arsdportal.ui.navigation.MainAppScaffold
import com.arsdportal.ui.onboarding.FirstLaunchOnboardingScreen
import com.arsdportal.ui.profile.ArsdAppMark
import com.arsdportal.ui.theme.ArsdCampusTheme
import com.arsdportal.ui.theme.ArsdIcons

class MainActivity : FragmentActivity() {

    companion object {
        /** Set by the attendance notification so a tap lands on the right screen. */
        const val EXTRA_OPEN_TAB = "com.arsdportal.OPEN_TAB"

        /** Request code for the one notification question the update prompt asks. */
        private const val NOTIFICATION_REQUEST_CODE = 4101
        private val startupRecorded = java.util.concurrent.atomic.AtomicBoolean(false)
    }

    private val vm: AppViewModel by viewModels()
    private var ignoreNextStopLock = false
    private lateinit var biometricPrompt: BiometricPrompt

    override fun onCreate(savedInstanceState: Bundle?) {
        // The system splash is installed before anything else, so the window the phone shows while
        // this activity starts is the app's own icon rather than a blank screen. It stays only as
        // long as the app takes to be ready.
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // How long this launch took, timed by the app itself: from the moment the phone started
        // this process to the first frame it can draw. Recorded once per cold process launch so
        // rotations and warm relaunches never skew it.
        if (savedInstanceState == null && startupRecorded.compareAndSet(false, true)) {
            val processStartedAt = if (android.os.Build.VERSION.SDK_INT >= 24) {
                android.os.Process.getStartUptimeMillis()
            } else {
                android.os.SystemClock.uptimeMillis()
            }
            val decor = window.decorView
            decor.viewTreeObserver.addOnPreDrawListener(
                object : android.view.ViewTreeObserver.OnPreDrawListener {
                    override fun onPreDraw(): Boolean {
                        decor.viewTreeObserver.removeOnPreDrawListener(this)
                        val taken = android.os.SystemClock.uptimeMillis() - processStartedAt
                        if (taken > 0L) vm.recordLaunch(taken)
                        return true
                    }
                }
            )
        }
        biometricPrompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    ignoreNextStopLock = false
                    vm.completePendingBiometricAuth()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    ignoreNextStopLock = false
                    val message = errString.toString().ifBlank { "Authentication cancelled." }
                    // A setting that was not confirmed must not change, and a failed check must not
                    // lock the student out of the app they are already using.
                    vm.failPendingBiometricAuth(message, retryHintOnly = false)
                }

                override fun onAuthenticationFailed() {
                    ignoreNextStopLock = false
                    vm.failPendingBiometricAuth("Authentication not recognized. Try again.", retryHintOnly = true)
                }
            }
        )
        if (savedInstanceState == null) {
            handleIncomingIntent(intent)
        }

        // A copy signed with somebody else's key says so in one line and stops there, rather than
        // running their code against this student's record.
        if (!com.arsdportal.core.InstallIntegrity.signedByUs(this, BuildConfig.DEBUG)) {
            setContent {
                androidx.compose.material3.Surface {
                    androidx.compose.material3.Text(
                        text = com.arsdportal.core.InstallIntegrity.MESSAGE,
                        modifier = androidx.compose.ui.Modifier.padding(24.dp),
                        style = androidx.compose.material3.MaterialTheme.typography.bodyLarge
                    )
                }
            }
            return
        }

        setContent {
            val state by vm.state.collectAsState()
            val lifecycleOwner = LocalLifecycleOwner.current

            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_RESUME -> {
                            ignoreNextStopLock = false
                            if (vm.hasPendingBiometricToggle()) {
                                vm.clearPendingBiometricToggle()
                                vm.lockNow()
                            }
                            vm.refreshBiometricAvailability()
                            vm.refreshOnOpen()
                            vm.refreshInstallPermissionFlagIfGranted()
                            vm.refreshUpdateOpenItself()
                            // Every return to the app looks for an update again. The answer is
                            // cached, so this costs nothing until the refresh interval passes.
                            vm.checkForUpdates(manual = false)
                        }
                        Lifecycle.Event.ON_STOP -> {
                            val skipLock = ignoreNextStopLock
                            ignoreNextStopLock = false
                            if (!isChangingConfigurations && !skipLock) {
                                vm.lockNow()
                            }
                        }
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            // Auto theme switches light/dark on Indian college time while preserving whichever palette family the student picked.
            var clockMinutes by remember { mutableIntStateOf(Greeting.minutesNow()) }
            LaunchedEffect(Unit) {
                while (true) {
                    kotlinx.coroutines.delay(60_000L)
                    clockMinutes = Greeting.minutesNow()
                }
            }
            ArsdCampusTheme(
                themeMode = if (state.autoTheme) {
                    DaylightTheme.modeFor(clockMinutes)
                } else {
                    state.themeMode
                },
                highContrast = state.highContrast,
                family = state.themeFamily
            ) {
                PermissionAsks(
                    signedIn = state.signedIn && state.onboardingComplete && (!state.biometricLock || state.unlocked),
                    onAskNotifications = { askForNotificationsOnce(fromPrompt = true) }
                )
                val pageColour by androidx.compose.animation.animateColorAsState(
                    targetValue = MaterialTheme.colorScheme.background,
                    animationSpec = androidx.compose.animation.core.tween(
                        durationMillis = com.arsdportal.ui.theme.motionMillis(220)
                    ),
                    label = "pageColour"
                )
                Surface(color = pageColour) {
                    when {
                        state.signedIn && state.biometricLock && !state.unlocked -> {
                            AppLockScreen(
                                lockMessage = state.lockMessage,
                                onUnlock = { promptAuthentication() }
                            )
                        }
                        !state.signedIn && !state.onboardingComplete -> {
                            FirstLaunchOnboardingScreen(
                                onAgreeAndContinue = vm::acceptDisclaimer,
                                onOpenSourceCode = {
                                    // The repository itself, in the browser, so anyone can read it.
                                    runCatching {
                                        startActivity(
                                            Intent(
                                                Intent.ACTION_VIEW,
                                                Uri.parse("https://github.com/shubham-sharma-06543/ARSD-Campus")
                                            )
                                        )
                                    }
                                },
                                onOpenOfficialSite = {
                                    runCatching {
                                        startActivity(
                                            Intent(
                                                Intent.ACTION_VIEW,
                                                Uri.parse(LegalContent.OFFICIAL_WEBSITE)
                                            )
                                        )
                                    }
                                },
                                onExitApp = { finish() }
                            )
                        }
                        state.needsReauth || !state.signedIn -> {
                            val effectiveRoll = state.savedRoll.ifBlank {
                                if (state.needsReauth) state.snapshot?.profile?.collegeRoll.orEmpty() else ""
                            }
                            val effectiveName = state.savedName.ifBlank {
                                if (state.needsReauth) state.snapshot?.profile?.name.orEmpty() else ""
                            }
                            LoginScreen(
                                busy = state.loginBusy,
                                stage = state.loginStage,
                                error = state.loginError,
                                savedRoll = effectiveRoll,
                                savedName = effectiveName,
                                rememberIdentity = state.rememberIdentity,
                                onSetRememberIdentity = vm::setRememberIdentity,
                                themeMode = state.themeMode,
                                highContrast = state.highContrast,
                                onSetThemeMode = vm::setThemeMode,
                                onSetHighContrast = vm::setHighContrast,
                                canReturnToSavedRecord = state.needsReauth && state.snapshot != null,
                                onBackToSavedRecord = vm::dismissReauth,
                                onSignIn = { roll, name, pass -> vm.signIn(roll, name, pass) },
                                onCancel = { vm.cancelSignIn() }
                            )
                        }
                        else -> {
                            MainAppScaffold(
                                state = state,
                                onSelectPrimaryTab = vm::selectPrimaryTab,
                                onSelectAcademicsTab = vm::selectAcademicsTab,
                                onNavigate = vm::navigateTo,
                                onNavigateBack = vm::navigateBack,
                                onRefreshPortal = vm::refreshEverything,
                                onRefreshNotices = { vm.loadNotices(force = true) },
                                onNoticeQuery = vm::setNoticeQuery,
                                onNoticeCategory = vm::setNoticeCategory,
                                onOpenNotice = { notice ->
                                    vm.markNoticeSeen(notice.id)
                                    vm.openDocument(
                                        title = notice.title,
                                        url = notice.url,
                                        parentTab = state.currentRoute.parentTab,
                                        sourceLabel = notice.source
                                    )
                                },
                                onMarkAllNoticesRead = vm::markAllNoticesSeen,
                                onOpenDocument = { doc ->
                                    vm.openDocument(
                                        title = doc.title,
                                        url = doc.url,
                                        kind = doc.kind,
                                        sourceLabel = doc.sourceLabel,
                                        initialSearchQuery = doc.initialSearchQuery
                                    )
                                },
                                onOpenSubjectStudy = vm::openStudyForSubject,
                                onLoadAutoTimetable = { force, course, sem, sec ->
                                    vm.loadAutoTimetable(force, course, sem, sec)
                                },
                                onImportAutoTimetable = vm::importAutoTimetableToPersonal,
                                onLoadArticle = vm::loadArticleDetail,
                                onDownloadDocumentBytes = vm::downloadDocumentBytes,
                                onOpenCampusLinks = { vm.navigateTo(AppRoute.CampusLinks) },
                                onRefreshDepartments = { vm.loadDepartments(force = true) },
                                onOpenWebPortal = { title, url, auth -> vm.openWebPortal(title, url, auth) },
                                onLoadResults = { part -> vm.loadResults(part = part, force = true) },
                                onSelectResultsPart = vm::selectResultsPart,
                                portalCookies = vm.activePortalCookies(),
                                onSearchStudyNotes = vm::searchStudyNotes,
                                onRefreshDuQBank = vm::loadDuQBank,
                                onOpenStudyNote = vm::openStudyNote,
                                onOpenQBankPaper = vm::openQBankPaper,
                                onUpsertSlot = vm::upsertClassSlot,
                                onDeleteSlot = vm::deleteClassSlot,
                                onImportTimetable = vm::importTimetable,
                                onRefreshExams = { vm.loadExams(force = true) },
                                onRefreshDeptTimetables = { vm.loadDepartmentTimetables(force = true) },
                                onRefreshCalendar = { vm.loadCalendar(force = true) },
                                onRefreshEvents = { vm.loadEvents(force = true) },
                                onRefreshHelpDesk = { vm.loadHelpDesk(force = true) },
                                onRefreshScholarships = { vm.loadScholarships(force = true) },
                                onSetThemeMode = vm::setThemeMode,
                                onSetThemeFamily = vm::setThemeFamily,
                                onSetAutoTheme = vm::setAutoTheme,
                                onOpenThemeGallery = { vm.navigateTo(AppRoute.ThemeGallery) },
                                onSetHighContrast = vm::setHighContrast,
                                onSetBiometricLock = { enabled -> setDeviceLock(enabled) },
                                onSetUpdateAlerts = vm::setUpdateAlertsEnabled,
                                onSetUpdateOpenItself = vm::setUpdateOpenItself,
                                onSetUpdateWifiOnly = vm::setUpdateWifiOnly,
                                onUnskipUpdate = vm::offerSkippedUpdateAgain,
                                onSetRecordSyncMinutes = vm::setRecordSyncMinutes,
                                onSetRecordNotifications = vm::setRecordNotifications,
                                onSetRememberIdentity = vm::setRememberIdentity,
                                onSetAlerts = vm::setAlertsEnabled,
                                onSetExamReminders = vm::setExamRemindersEnabled,
                                onSetTargetPercent = vm::setTargetAttendancePercent,
                                onClearPublicCache = vm::clearPublicCaches,
                                onExportPdf = vm::exportPdfRecord,
                                onSignOut = vm::signOut,
                                onMessage = vm::showTransient,
                                onClearMessage = vm::clearTransientMessage,
                                onRefreshSyllabi = { vm.loadSyllabi(force = true) },
                                onRefreshSocieties = { vm.loadSocieties(force = true) },
                                onSignInAgain = vm::requestReSignIn,
                                onCheckForUpdates = { vm.checkForUpdates(manual = true) },
                                onOpenUpdateDialog = vm::openUpdateDialog,
                                onDismissUpdateBanner = vm::dismissUpdateBanner,
                                onOpenAcademicsSubTab = vm::openAcademicsSubTab
                            )

                            if (state.showFirstLoginWelcome) {
                                AlertDialog(
                                    onDismissRequest = { vm.dismissFirstLoginWelcome(openAbout = false) },
                                    title = { Text("Welcome to ARSD Campus!") },
                                    text = {
                                        Text(
                                            "Everything in ARSD Campus comes from the ARSD student portal, so it is the same information the portal shows, in a form that is easier to read.\n\n" +
                                                "It is built by a student at ARSD, and the college does not run it. If something looks wrong, check the portal and tell us."
                                        )
                                    },
                                    confirmButton = {
                                        TextButton(
                                            onClick = { vm.dismissFirstLoginWelcome(openAbout = false) },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("Continue to dashboard")
                                        }
                                    },
                                    dismissButton = {
                                        TextButton(
                                            onClick = { vm.dismissFirstLoginWelcome(openAbout = true) },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("About this app")
                                        }
                                    }
                                )
                            }

                            // The first open of a new version says what changed, once. It is a
                            // prompt rather than a screen so nothing else has to move for it.
                            if (state.showWhatsNewFor.isNotBlank() && state.whatsNewLines.isNotEmpty()) {
                                AlertDialog(
                                    onDismissRequest = { vm.dismissWhatsNew() },
                                    title = {
                                        Text("What's new in ${state.showWhatsNewFor}")
                                    },
                                    text = {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .verticalScroll(rememberScrollState()),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            state.whatsNewLines.forEach { line ->
                                                Text(text = line)
                                            }
                                        }
                                    },
                                    confirmButton = {
                                        Button(
                                            onClick = { vm.dismissWhatsNew() },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("Got it")
                                        }
                                    }
                                )
                            }

                            if (state.updateState.showDialog && state.updateState.available != null) {
                                UpdateDialog(
                                    updateState = state.updateState,
                                    onStartDownload = vm::downloadAndInstallUpdate,
                                    onCancelDownload = vm::cancelUpdateDownload,
                                    onInstallReadyApk = vm::installReadyUpdateApk,
                                    onRequestNotificationPermission = { askForNotificationsOnce() },
                                    onCheckNow = { vm.checkForUpdates(manual = true) },
                                    onSkipVersion = vm::skipOfferedUpdate,
                                    onDismiss = vm::dismissUpdateDialog
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Keep the activity's intent in step with the latest one, so a second deep link
        // is not lost when the activity is recreated.
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    /**
     * Asks for the notification permission with a plain request. The update prompt calls this when
     * a download starts: the download never waits for the answer, and a phone that refuses still
     * gets the update. A request that cannot be made at all is written to the Diagnostics row
     * rather than closing the app.
     */
    private fun askForNotificationsOnce(fromPrompt: Boolean = false) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (granted) return
        val store = com.arsdportal.data.SecureStore(this)
        if (!fromPrompt && store.pushAskedOnce) return
        store.pushAskedOnce = true
        runCatching {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                NOTIFICATION_REQUEST_CODE
            )
        }.onFailure { CrashLog.recordStep(this, "permission-request", it.toString()) }
    }

    /**
     * The phone's permission is the consent: the moment it is granted, this phone's notification
     * token is registered, with nothing else asked.
     */
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != NOTIFICATION_REQUEST_CODE) return
        // The student's answer is kept, so the app never asks the same question again in a visit
        // and the Permissions list can say what is off without guessing.
        runCatching {
            com.arsdportal.data.PermissionBook.record(
                com.arsdportal.data.SecureStore(this),
                com.arsdportal.data.AppPermissions.NOTIFICATIONS,
                grantResults.firstOrNull() == android.content.pm.PackageManager.PERMISSION_GRANTED
            )
        }
        if (grantResults.firstOrNull() != android.content.pm.PackageManager.PERMISSION_GRANTED) return
        runCatching {
            com.arsdportal.notifications.PushRegistration.start(
                this,
                com.arsdportal.data.SecureStore(this)
            )
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(ArsdAlerts.EXTRA_OPEN_UPDATES, false)) {
            vm.openUpdateDialog()
            return
        }
        if (intent.getStringExtra(EXTRA_OPEN_TAB).equals("attendance", ignoreCase = true)) {
            vm.selectPrimaryTab(PrimaryTab.ATTENDANCE)
            return
        }
        val tabName = intent.getStringExtra(ArsdAlerts.EXTRA_OPEN_TAB)
        if (!tabName.isNullOrBlank()) {
            val targetTab = runCatching { PrimaryTab.valueOf(tabName) }.getOrNull()
            if (targetTab != null) {
                val subName = intent.getStringExtra(ArsdAlerts.EXTRA_ACADEMICS_SUBTAB)
                val subTab = if (targetTab == PrimaryTab.ACADEMICS && !subName.isNullOrBlank()) {
                    runCatching { AcademicsTab.valueOf(subName) }.getOrNull()
                } else null
                if (subTab != null) {
                    vm.openAcademicsSubTab(subTab)
                } else {
                    vm.selectPrimaryTab(targetTab)
                }
            }
        }
        val data: Uri = intent.data ?: return
        if (data.scheme == "arsdcampus" && data.host == "timetable") {
            val encoded = data.toString()
            if (vm.state.value.biometricLock && !vm.state.value.unlocked) {
                vm.queueTimetableImport(encoded)
            } else if (vm.importTimetable(encoded)) {
                vm.openAcademicsSubTab(AcademicsTab.TIMETABLE)
            }
        }
    }

    private fun promptAuthentication() {        val manager = BiometricManager.from(this)
        val authenticators = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else {
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        }

        val canAuth = runCatching { manager.canAuthenticate(authenticators) }.getOrDefault(BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED)
        if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
            vm.reportLockFailure("Device biometric or screen-lock authentication is unavailable.")
            return
        }

        val result = runCatching {
            val info = BiometricPrompt.PromptInfo.Builder()
                .setTitle(getString(R.string.lock_title))
                .setSubtitle(getString(R.string.lock_subtitle))
                .setAllowedAuthenticators(authenticators)
                .build()
            ignoreNextStopLock = true
            biometricPrompt.authenticate(info)
        }

        // Security invariant: NEVER unlock on BiometricPrompt failure.
        result.onFailure {
            ignoreNextStopLock = false
            vm.failPendingBiometricAuth("Could not start authentication prompt. Try again.", retryHintOnly = false)
        }
    }

    /**
     * Changes the device lock only after the student has proved the phone is theirs. The switch
     * moves a security setting, so it is verified both when it goes on and when it goes off, and
     * turning it on locks the app at once instead of waiting for the next time it opens.
     */
    private fun setDeviceLock(enabled: Boolean) {
        if (enabled && !vm.state.value.biometricAvailable) {
            vm.showTransient("Set up a screen lock or fingerprint in Android Settings first.")
            return
        }
        vm.preparePendingBiometricToggle(enabled)
        promptAuthentication()
    }
}

@Composable
private fun AppLockScreen(
    lockMessage: String?,
    onUnlock: () -> Unit
) {
    val lockedPaneTitle = stringResource(R.string.app_locked_title)
    val unlockLabel = stringResource(R.string.unlock_button)
    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(24.dp)
                .semantics {
                    paneTitle = lockedPaneTitle
                    customActions = listOf(
                        CustomAccessibilityAction(unlockLabel) {
                            onUnlock()
                            true
                        }
                    )
                },
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CleanSurfaceCard(shadowElevation = 2.dp) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ArsdAppMark(size = 44.dp)
                    Spacer(Modifier.height(14.dp))
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(52.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = ArsdIcons.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.app_locked_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.semantics { heading() }
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.app_locked_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    if (!lockMessage.isNullOrBlank()) {
                        Spacer(Modifier.height(14.dp))
                        StatusBanner(
                            message = lockMessage,
                            isError = true,
                            announceOnAppear = true
                        )
                    }
                    Spacer(Modifier.height(20.dp))
                    Button(
                        onClick = onUnlock,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                    ) {
                        Text(unlockLabel)
                    }
                }
            }
        }
    }
}
