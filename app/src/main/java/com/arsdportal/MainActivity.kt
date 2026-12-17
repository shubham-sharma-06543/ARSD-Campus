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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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

class MainActivity : FragmentActivity() {

    companion object {
        /** Set by the attendance notification so a tap lands on the right screen. */
        const val EXTRA_OPEN_TAB = "com.arsdportal.OPEN_TAB"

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
            val lifecycleOwner = LocalLifecycleOwner.current

            // The three things this app actually needs, asked where they belong: after signing
            // in, one at a time, each with its reason said in plain words before the system's own
            // screen, and asked again on a later open while it is still missing. Declining costs
            // only what the line says it costs; the app keeps working.
            PermissionAsks(
                signedIn = state.signedIn && state.onboardingComplete,
                onAskNotifications = { askForNotificationsOnce() }
            )

            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_RESUME -> {
                            ignoreNextStopLock = false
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

            ArsdCampusTheme(
                themeMode = state.themeMode,
                highContrast = state.highContrast
            ) {
                Surface(color = MaterialTheme.colorScheme.background) {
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
                                onRefreshNotices = vm::refreshEverything,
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
                                onOpenSubjectStudy = vm::openStudyForSubject,
                                onLoadAutoTimetable = { force, course, sem, sec ->
                                    vm.loadAutoTimetable(force, course, sem, sec)
                                },
                                onImportAutoTimetable = vm::importAutoTimetableToPersonal,
                                onLoadArticle = vm::loadArticleDetail,
                                onDownloadDocumentBytes = vm::downloadDocumentBytes,
                                onOpenCampusLinks = { vm.navigateTo(AppRoute.CampusLinks) },
                                onRefreshDepartments = vm::refreshEverything,
                                onOpenWebPortal = { title, url, auth -> vm.openWebPortal(title, url, auth) },
                                portalCookies = vm.activePortalCookies(),
                                onSearchStudyNotes = vm::searchStudyNotes,
                                onRefreshDuQBank = vm::refreshEverything,
                                onOpenStudyNote = vm::openStudyNote,
                                onOpenQBankPaper = vm::openQBankPaper,
                                onUpsertSlot = vm::upsertClassSlot,
                                onDeleteSlot = vm::deleteClassSlot,
                                onImportTimetable = vm::importTimetable,
                                onRefreshExams = vm::refreshEverything,
                                onRefreshDeptTimetables = vm::refreshEverything,
                                onRefreshCalendar = vm::refreshEverything,
                                onRefreshEvents = vm::refreshEverything,
                                onRefreshHelpDesk = vm::refreshEverything,
                                onRefreshScholarships = vm::refreshEverything,
                                onSetThemeMode = vm::setThemeMode,
                                onSetHighContrast = vm::setHighContrast,
                                onSetBiometricLock = { enabled -> setDeviceLock(enabled) },
                                onSetUpdateAlerts = vm::setUpdateAlertsEnabled,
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
                                onRefreshSyllabi = vm::refreshEverything,
                                onRefreshSocieties = vm::refreshEverything,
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
                                    onStartDownload = vm::downloadAndInstallUpdate,
                                    onCancelDownload = vm::cancelUpdateDownload,
                                    onInstallReadyApk = vm::installReadyUpdateApk,
                                    onRequestNotificationPermission = { askForNotificationsOnce() },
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
            vm.selectPrimaryTab(PrimaryTab.ATTENDANCE)
            return
        }
        val tabName = intent.getStringExtra(ArsdAlerts.EXTRA_OPEN_TAB)
        if (!tabName.isNullOrBlank()) {
            val targetTab = runCatching { PrimaryTab.valueOf(tabName) }.getOrNull()
            if (targetTab != null) {
                vm.selectPrimaryTab(targetTab)
                val subName = intent.getStringExtra(ArsdAlerts.EXTRA_ACADEMICS_SUBTAB)
                if (targetTab == PrimaryTab.ACADEMICS && !subName.isNullOrBlank()) {
                    runCatching { AcademicsTab.valueOf(subName) }.getOrNull()?.let { vm.selectAcademicsTab(it) }
                }
            }
        }
        val data: Uri = intent.data ?: return
        if (data.scheme == "arsdcampus" && data.host == "timetable") {
            val encoded = data.toString()
            if (vm.importTimetable(encoded)) {
                vm.selectPrimaryTab(PrimaryTab.ACADEMICS)
                vm.selectAcademicsTab(AcademicsTab.TIMETABLE)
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
                                imageVector = Icons.Outlined.Lock,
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
