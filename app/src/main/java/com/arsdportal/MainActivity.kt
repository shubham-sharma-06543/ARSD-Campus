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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.arsdportal.core.routeNeedsScreenshotProtection
import com.arsdportal.data.CrashLog
import com.arsdportal.notifications.ArsdAlerts
import com.arsdportal.ui.components.PermissionAsks
import com.arsdportal.ui.components.StatusBanner
import com.arsdportal.ui.components.UpdateDialog
import com.arsdportal.ui.login.LoginScreen
import com.arsdportal.ui.navigation.MainAppScaffold
import com.arsdportal.ui.navigation.NavGraph
import com.arsdportal.ui.onboarding.AttendanceAlertsAskScreen
import com.arsdportal.ui.onboarding.AppOpening
import com.arsdportal.ui.onboarding.AppOpeningScreen
import com.arsdportal.ui.onboarding.WelcomeScreen
import com.arsdportal.ui.theme.ArsdCampusTheme
import com.arsdportal.ui.theme.Spacing

class MainActivity : FragmentActivity() {

    companion object {
        /**
         * The extra a notification or a widget sets to open one tab.
         *
         * It is the same key [ArsdAlerts.EXTRA_OPEN_TAB] writes, not a second name for it. There
         * were two constants for this one extra, with two different strings, and this class reads
         * both: a sender that used this one would have been written to a key nothing here reads,
         * and the tap would have opened the app on Home with no sign that the tap was lost.
         */
        const val EXTRA_OPEN_TAB = ArsdAlerts.EXTRA_OPEN_TAB

        /** Request code for the one notification question the update prompt asks. */
        private const val NOTIFICATION_REQUEST_CODE = 4101
    }

    private val vm: AppViewModel by viewModels()
    private var ignoreNextStopLock = false
    /** What to do once the student has proved it is their device, for a security setting change. */
    private var pendingBiometricAction: (() -> Unit)? = null
    private lateinit var biometricPrompt: BiometricPrompt

    override fun onCreate(savedInstanceState: Bundle?) {
        // The system splash is installed before anything else, so the window the phone shows while
        // this activity starts is the app's own icon rather than a blank screen. It stays only as
        // long as the app takes to be ready.
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // From here on a screen of this app is in front of the student, so a failure they would
        // have seen opens the crash screen rather than leaving them with nothing. Cleared when the
        // app leaves the screen, so a background job that fails is only recorded.
        CrashLog.appOnScreen = true

        // How long this launch took, timed by the app itself: from the moment the phone started
        // this process to the first frame it can draw. One read of the platform's own clock, kept
        // on this phone, and it goes nowhere.
        // Android 7 and later can say when the process itself started; Android 6 has no such
        // clock, so there the measurement begins here instead and reads slightly short.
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
        biometricPrompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    ignoreNextStopLock = false
                    val pending = pendingBiometricAction
                    pendingBiometricAction = null
                    if (pending != null) pending() else vm.unlockApp()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    ignoreNextStopLock = false
                    val pending = pendingBiometricAction
                    pendingBiometricAction = null
                    val message = errString.toString().ifBlank { "Authentication cancelled." }
                    // A setting that was not confirmed must not change, and a failed check must not
                    // lock the student out of the app they are already using.
                    if (pending != null) vm.showTransient(message) else vm.reportLockFailure(message)
                }

                override fun onAuthenticationFailed() {
                    ignoreNextStopLock = false
                    if (pendingBiometricAction != null) {
                        vm.showTransient("Not recognized. Try again.")
                    } else {
                        vm.reportLockFailure("Authentication not recognized. Try again.")
                    }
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
            // Collected here so the dialog redraws on its own, without the app state changing.
            val downloadProgress by vm.downloadProgress.collectAsState()
            val lifecycleOwner = LocalLifecycleOwner.current

            // The three things this app actually needs, asked where they belong: after signing
            // in, one at a time, each with its reason said in plain words before the system's own
            // screen, and asked again on a later open while it is still missing. Declining costs
            // only what the line says it costs; the app keeps working.
            PermissionAsks(
                signedIn = state.signedIn && state.onboardingComplete,
                // A notification is only worth asking about once there is something to be told
                // about: the record has synced and the college has posted something. Before that a
                // student has no reason to want one, and a refusal is hard to take back.
                recordReady = state.snapshot != null && (state.notices.isNotEmpty() || state.events.isNotEmpty()),
                onAskNotifications = { askForNotificationsOnce() }
            )

            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_RESUME -> {
                            ignoreNextStopLock = false
                            CrashLog.appOnScreen = true
                            // Coming back is a reason to ask the college what is new, his record
                            // included, with a floor so a quick app switch is not a sign-in.
                            vm.refreshOnOpen()
                            vm.refreshInstallPermissionFlagIfGranted()
                            vm.refreshBiometricAvailability()
                            // Coming back to the app is a good moment to notice a new version.
                            vm.checkForUpdates(manual = false)
                        }
                        // Leaving the app re-arms the lock. It used to stay unlocked for
                        // the life of the process, so a handed-over phone was open.
                        Lifecycle.Event.ON_STOP -> {
                            CrashLog.appOnScreen = false
                            if (!isChangingConfigurations && !ignoreNextStopLock) {
                                vm.lockNow()
                            }
                        }
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            // The student's own record is not for screenshots, the recent-apps thumbnail or a
            // screen recorder; timetable, notices and the public pages stay ordinary.
            val protectWindow = routeNeedsScreenshotProtection(
                route = state.currentRoute,
                locked = state.signedIn && state.biometricLock && !state.unlocked
            )
            LaunchedEffect(protectWindow) {
                if (protectWindow) {
                    window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                }
            }
            ArsdCampusTheme(
                themeMode = state.themeMode,
                highContrast = state.highContrast,
                textScale = state.textScale,
                reduceMotion = state.reduceMotion,
                accent = state.accent,
                amoledBlack = state.amoledBlack,
                dynamicColour = state.dynamicColour
            ) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    // The opening belongs to a cold start only. On a warm app - coming back to it,
                    // a turned phone, a rebuilt screen - this is false before the first frame, so
                    // nobody sees it twice and nothing waits.
                    val showOpening = remember { AppOpening.shouldShow(savedInstanceState != null) }
                    var openingDone by remember { mutableStateOf(!showOpening) }
                    if (!openingDone) {
                        AppOpeningScreen(
                            // Everything this screen could wait for is already in hand: the state
                            // is built before the first frame. What is still loading after it -
                            // notices, marks, events - is shown by the screen it belongs to, in
                            // that screen's own words, rather than behind an opening.
                            ready = true,
                            onFinished = { openingDone = true }
                        )
                    } else when {
                        state.signedIn && state.biometricLock && !state.unlocked -> {
                            AppLockScreen(
                                lockMessage = state.lockMessage,
                                onUnlock = { promptAuthentication() }
                            )
                        }
                        !state.signedIn && !state.onboardingComplete -> {
                            // One action, sign in. Reading the terms is offered, not demanded: the
                            // screen shows them before it asks for a password, and nothing is
                            // ticked on the student's behalf.
                            WelcomeScreen(onSignIn = vm::acceptDisclaimer)
                        }
                        // Asked once, after the sign-in that made it worth asking and before Home:
                        // the background check is not something the app does on a student's behalf
                        // before they have been given the choice.
                        state.askAttendanceAlerts -> {
                            AttendanceAlertsAskScreen(onAnswer = vm::answerAttendanceAlerts)
                        }
                        state.needsReauth || !state.signedIn -> {
                            LoginScreen(
                                busy = state.loginBusy,
                                stage = state.loginStage,
                                error = state.loginError,
                                errorKind = state.loginErrorKind,
                                savedRoll = state.savedRoll,
                                savedName = state.savedName,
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
                                // The notices screen shows the college's notices and the app's own
                                // channel side by side, so its Try again reloads those two and
                                // nothing else.
                                onRefreshNotices = {
                                    vm.loadNotices(force = true)
                                    vm.loadFeed(force = true)
                                },
                                onNoticeQuery = vm::setNoticeQuery,
                                onNoticeCategory = vm::setNoticeCategory,
                                onOpenNotice = { notice ->
                                    vm.markNoticeSeen(notice.id)
                                    vm.openDocument(
                                        title = notice.title,
                                        url = notice.url,
                                        parentTab = PrimaryTab.NOTICES,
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
                                onLoadArticle = vm::loadArticleDetail,
                                onDownloadDocumentBytes = vm::downloadDocumentBytes,
                                onOpenCampusLinks = { vm.navigateTo(AppRoute.CampusLinks) },
                                onRefreshDepartments = { vm.loadDepartments(force = true) },
                                onOpenWebPortal = { title, url, auth -> vm.openWebPortal(title, url, auth) },
                                portalCookies = vm.activePortalCookies(),
                                onUpsertSlot = vm::upsertClassSlot,
                                onDeleteSlot = vm::deleteClassSlot,
                                onUndoDeleteSlot = vm::undoDeleteClassSlot,
                                onImportTimetable = vm::importTimetable,
                                onRefreshExams = { vm.loadExams(force = true) },
                                onRefreshDeptTimetables = { vm.loadDepartmentTimetables(force = true) },
                                onRefreshCalendar = { vm.loadCalendar(force = true) },
                                onRefreshEvents = { vm.loadEvents(force = true) },
                                onRefreshHelpDesk = { vm.loadHelpDesk(force = true) },
                                onRefreshScholarships = { vm.loadScholarships(force = true) },
                                onSetThemeMode = vm::setThemeMode,
                                onSetHighContrast = vm::setHighContrast,
                                onSetBiometricLock = { enabled -> setDeviceLock(enabled) },
                                onSetUpdateAlerts = vm::setUpdateAlertsEnabled,
                                onSetRecordSyncMinutes = vm::setRecordSyncMinutes,
                                onSetRecordNotifications = vm::setRecordNotifications,
                                onSetTextScale = vm::setTextScale,
                                onSetReduceMotion = vm::setReduceMotion,
                                onSetAccent = vm::setAccent,
                                onSetAmoledBlack = vm::setAmoledBlack,
                                onSetDynamicColour = vm::setDynamicColour,
                                onReadDocumentCache = vm::documentCacheBytes,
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
                                onSearchNotes = { vm.searchStudyNotes(it) },
                                onOpenStudyForSubject = vm::openStudyForSubject,
                                onRefreshQBank = vm::loadDuQBank,
                                onOpenStudyNote = vm::openStudyNote,
                                onOpenQBankPaper = vm::openQBankPaper,
                                onRefreshSocieties = { vm.loadSocieties(force = true) },
                                onSignInAgain = vm::requestReSignIn,
                                onCheckForUpdates = { vm.checkForUpdates(manual = true) },
                                onOpenUpdateDialog = vm::openUpdateDialog,
                                onDismissUpdateBanner = vm::dismissUpdateBanner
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
                                        TextButton(onClick = { vm.dismissFirstLoginWelcome(openAbout = false) }) {
                                            Text("Continue to dashboard")
                                        }
                                    },
                                    dismissButton = {
                                        TextButton(onClick = { vm.dismissFirstLoginWelcome(openAbout = true) }) {
                                            Text("About this app")
                                        }
                                    }
                                )
                            }

                            if (state.updateState.showDialog && state.updateState.available != null) {
                                UpdateDialog(
                                    updateState = state.updateState,
                                    progress = downloadProgress,
                                    onStartDownload = vm::downloadAndInstallUpdate,
                                    onCancelDownload = vm::cancelUpdateDownload,
                                    onInstallReadyApk = vm::installReadyUpdateApk,
                                    onRequestNotificationPermission = { askForNotificationsOnce() },
                                    onOpenInstallPermission = vm::openInstallPermissionSetting,
                                    onSkipVersion = vm::skipUpdateVersion,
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
    private fun askForNotificationsOnce() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (granted) return
        // Asked once. A refusal is an answer, and the app does not ask again; turning it on in the
        // phone's own Settings is what brings it back, and that needs no prompt from here.
        val store = com.arsdportal.data.SecureStore(this)
        if (store.pushAskedOnce) return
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
            vm.openFromIntent(AppRoute.Attendance)
            return
        }
        val tabName = intent.getStringExtra(ArsdAlerts.EXTRA_OPEN_TAB)
        if (!tabName.isNullOrBlank()) {
            val targetTab = runCatching { PrimaryTab.valueOf(tabName) }.getOrNull()
            if (targetTab != null) {
                // Academics can be asked for with one of its four halves named; everything else
                // opens its tab. openFromIntent puts the pages above the screen underneath it, so
                // a tap that ever names an inner screen still has a way back.
                val subName = intent.getStringExtra(ArsdAlerts.EXTRA_ACADEMICS_SUBTAB)
                val academicsTab = if (targetTab == PrimaryTab.ACADEMICS && !subName.isNullOrBlank()) {
                    runCatching { AcademicsTab.valueOf(subName) }.getOrNull()
                } else {
                    null
                }
                vm.openFromIntent(NavGraph.tabRoot(targetTab, academicsTab ?: vm.state.value.academicsTab))
            }
        }
        val data: Uri = intent.data ?: return
        if (data.scheme == "arsdcampus" && data.host == "timetable") {
            val encoded = data.toString()
            if (vm.importTimetable(encoded)) {
                vm.openFromIntent(AppRoute.Academics(AcademicsTab.TIMETABLE))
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
            val pending = pendingBiometricAction
            pendingBiometricAction = null
            if (pending != null) {
                vm.showTransient("Could not start the verification prompt.")
            } else {
                vm.reportLockFailure("Could not start authentication prompt. Try again.")
            }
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
        pendingBiometricAction = {
            vm.setBiometricLock(enabled)
            if (enabled) vm.lockNow()
        }
        promptAuthentication()
    }
}

@Composable
private fun AppLockScreen(
    lockMessage: String?,
    onUnlock: () -> Unit
) {
    val lockedPaneTitle = stringResource(R.string.app_locked_title)
    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp)
                .semantics { paneTitle = lockedPaneTitle },
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.app_locked_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!lockMessage.isNullOrBlank()) {
                Spacer(Modifier.height(14.dp))
                StatusBanner(message = lockMessage, isError = true)
            }
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onUnlock,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Spacing.touchTarget)
            ) {
                Text(stringResource(R.string.unlock_button))
            }
        }
    }
}
