package com.arsdportal.ui

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import com.arsdportal.AppUiState
import com.arsdportal.data.AppUpdateInfo
import com.arsdportal.data.AppUpdateUiState
import com.arsdportal.data.CollegeNotice
import com.arsdportal.data.LegalContent
import com.arsdportal.data.NoticeCategory
import com.arsdportal.data.Profile
import com.arsdportal.data.Snapshot
import com.arsdportal.notifications.ArsdSyncWorker
import com.arsdportal.ui.components.UpdateDialog
import com.arsdportal.ui.feed.NoticesWithChannel
import com.arsdportal.ui.feed.UpdatesSection
import com.arsdportal.ui.notices.NoticesScreen
import com.arsdportal.ui.profile.AboutScreen
import com.arsdportal.ui.profile.SettingsScreen
import com.arsdportal.ui.theme.ArsdCampusTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class NoticesAndProfileAccessibilityTest {

    private fun collectNodes(view: android.view.View): List<SemanticsNode> {
        val result = mutableListOf<SemanticsNode>()
        fun walkViews(v: android.view.View) {
            if (v.javaClass.name.contains("AndroidComposeView")) {
                val owner = v.javaClass.getMethod("getSemanticsOwner").invoke(v)
                val root = owner.javaClass.getMethod("getRootSemanticsNode").invoke(owner) as SemanticsNode
                fun walkNode(n: SemanticsNode) {
                    result += n
                    n.children.forEach { walkNode(it) }
                }
                walkNode(root)
            }
            if (v is android.view.ViewGroup) {
                for (i in 0 until v.childCount) walkViews(v.getChildAt(i))
            }
        }
        walkViews(view)
        return result
    }

    private fun pump() {
        val looper = Shadows.shadowOf(Looper.getMainLooper())
        looper.idle()
        looper.idleFor(Duration.ofMillis(300))
        looper.idle()
    }

    @Test
    fun noticesScreen_exposesOpenAndShareCustomActionsAndHandlesDuplicateNotices() {
        var openedTitle: String? = null
        val dupA = CollegeNotice("n1", "Semester Dates Released", "18 Dec 2026", "https://example.edu/1.pdf", NoticeCategory.DU_EXAMS, "PDF")
        val dupB = CollegeNotice("n2", "Semester Dates Released", "18 Dec 2026", "https://example.edu/1.pdf", NoticeCategory.DU_EXAMS, "PDF")
        val state = AppUiState(
            signedIn = true,
            snapshot = Snapshot(profile = Profile(name = "Aarav Sharma", courseName = "B.A. Political Science")),
            notices = listOf(dupA, dupB),
            newNoticeIds = setOf("n1"),
            noticesFetchedAt = System.currentTimeMillis() - 60_000L
        )
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()
        activity.setContent {
            ArsdCampusTheme {
                NoticesScreen(
                    state = state,
                    onRefresh = {},
                    onQueryChange = {},
                    onCategoryChange = {},
                    onOpenNotice = { openedTitle = it.title },
                    onMarkAllRead = {}
                )
            }
        }
        pump()
        val nodes = collectNodes(activity.window.decorView)
        val actions = nodes.flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
        val openAction = actions.firstOrNull { it.label == "Open notice" }
        assertTrue("Expected Open notice custom action", openAction != null)
        assertTrue(openAction!!.action())
        assertEquals("Semester Dates Released", openedTitle)
        assertTrue("Expected Share notice custom action", actions.any { it.label == "Share notice" })
    }

    @Test
    fun settingsAndWorker_respectRecordNotificationsToggleWhenSyncIntervalIsOff() {
        assertEquals(
            ArsdSyncWorker.ALERT_CHECK_MINUTES,
            ArsdSyncWorker.intervalMinutes(
                recordSyncMinutes = 0,
                shortageAlerts = false,
                examReminders = false,
                recordNotifications = true
            )
        )

        val state = AppUiState(
            signedIn = true,
            alertsEnabled = false,
            examRemindersEnabled = false,
            updateAlertsEnabled = false,
            recordNotifications = true
        )
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()
        activity.setContent {
            ArsdCampusTheme {
                SettingsScreen(
                    state = state,
                    onSetThemeMode = {},
                    onSetHighContrast = {},
                    onSetBiometricLock = {},
                    onSetAlerts = {},
                    onSetExamReminders = {},
                    onSetTargetPercent = {},
                    onSetRememberIdentity = {},
                    onRefreshNow = {},
                    onClearPublicCache = {}
                )
            }
        }
        pump()
        val text = collectNodes(activity.window.decorView)
            .mapNotNull { it.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { t -> t.text } }
            .joinToString(" ")
        assertTrue("Expected permission warning when only recordNotifications is enabled", text.contains("Android did not allow notifications"))
    }

    @Test
    fun updateDialogAndChannelTabs_renderCleanlyWithoutCrashing() {
        val state = AppUiState(
            signedIn = true,
            updateState = AppUpdateUiState(
                available = AppUpdateInfo(
                    tagName = "v2.5.36",
                    versionName = "2.5.36",
                    releaseTitle = "ARSD Campus 2.5.36",
                    changelog = "- Improved Academics & Updates accessibility",
                    publishedDate = "2026-12-18",
                    htmlUrl = "https://github.com/shubham-sharma-06543/ARSD-Campus/releases/tag/v2.5.36",
                    apkDownloadUrl = "https://github.com/shubham-sharma-06543/ARSD-Campus/releases/download/v2.5.36/app-release.apk",
                    apkFileName = "app-release.apk",
                    apkSizeBytes = 12_500_000L
                ),
                showDialog = true,
                availableNotes = listOf("Improved Academics & Updates accessibility")
            )
        )
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()
        activity.setContent {
            ArsdCampusTheme {
                NoticesWithChannel(
                    state = state,
                    onRefresh = {},
                    onQueryChange = {},
                    onCategoryChange = {},
                    onOpenNotice = {},
                    onMarkAllRead = {},
                    startSection = UpdatesSection.OWN
                )
                UpdateDialog(
                    updateState = state.updateState,
                    onStartDownload = {},
                    onCancelDownload = {},
                    onInstallReadyApk = {},
                    onRequestNotificationPermission = {},
                    onDismiss = {}
                )
            }
        }
        pump()
        val activityText = collectNodes(activity.window.decorView)
            .mapNotNull { it.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { t -> t.text } }
            .joinToString(" ")
        assertTrue("Expected Updates tab content", activityText.contains("The app's own channel"))

        val dialogDecor = org.robolectric.shadows.ShadowDialog.getLatestDialog()?.window?.decorView
        assertTrue("Expected UpdateDialog window", dialogDecor != null)
        val dialogText = collectNodes(dialogDecor!!)
            .mapNotNull { it.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { t -> t.text } }
            .joinToString(" ")
        assertTrue(dialogText.contains("Update ARSD Campus"))
        assertTrue(dialogText.contains("Improved Academics & Updates accessibility"))
    }

    @Test
    fun aboutScreenDisplaysVerifiedDeveloperLinksAndContactOptions() {
        assertEquals("https://shubham-sharma-06543.github.io/", LegalContent.DEVELOPER_PORTFOLIO)
        assertEquals("https://www.linkedin.com/in/shubham-sharma-fullstack/", LegalContent.DEVELOPER_LINKEDIN)
        assertEquals("https://instagram.com/btw.shub.544", LegalContent.DEVELOPER_INSTAGRAM)
        assertEquals("mailto:${LegalContent.DEVELOPER_ADDRESS}", LegalContent.DEVELOPER_EMAIL)

        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()
        activity.setContent {
            ArsdCampusTheme {
                AboutScreen(state = AppUiState())
            }
        }
        pump()
        val text = collectNodes(activity.window.decorView)
            .mapNotNull { it.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { t -> t.text } }
            .joinToString(" ")
        assertTrue(text.contains("shubham-sharma-06543.github.io"))
        assertTrue(text.contains("@btw.shub.544"))
        assertTrue(text.contains("linkedin.com/in/shubham-sharma-fullstack"))
        assertTrue(text.contains(LegalContent.DEVELOPER_ADDRESS))
    }

    @Test
    fun noticesWithChannel_keepsSelectedNoticesTabAcrossChildDisposal() {
        var viewingNotice by mutableStateOf(false)
        var selectedSection by mutableStateOf(UpdatesSection.OWN)

        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()
        activity.setContent {
            ArsdCampusTheme {
                if (!viewingNotice) {
                    NoticesWithChannel(
                        state = AppUiState(signedIn = true),
                        onRefresh = {},
                        onQueryChange = {},
                        onCategoryChange = {},
                        onOpenNotice = {},
                        onMarkAllRead = {},
                        selectedSection = selectedSection,
                        onSelectSection = { selectedSection = it }
                    )
                }
            }
        }
        pump()

        val initialNodes = collectNodes(activity.window.decorView)
        val noticesTab = initialNodes.first { node ->
            node.config.contains(SemanticsActions.OnClick) &&
                node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == "Notices" }
        }
        noticesTab.config[SemanticsActions.OnClick].action?.invoke()
        pump()
        assertEquals(UpdatesSection.WEBSITE, selectedSection)

        viewingNotice = true
        pump()
        viewingNotice = false
        pump()

        // The tab is found the same way it was found the first time: it is the node a student
        // taps, so it carries the click action as well as the label. The earlier version of this
        // lookup only asked for the label, which is a weaker question than the one above it and
        // can match a node that is not the tab at all.
        //
        // It also waits, with a bound, for the tree to be rebuilt. A state change schedules a
        // recomposition, but the semantics tree only reflects it once the new composition has
        // been measured, and this test reads the tree by hand rather than through a compose test
        // rule that would wait for idle. On a busy JVM the measure lands after the read, which is
        // why this passed on its own and failed in a full run.
        var restoredNoticesTab: SemanticsNode? = null
        var attempt = 0
        while (attempt < 20) {
            val candidates = collectNodes(activity.window.decorView).filter { node ->
                node.config.getOrNull(SemanticsActions.OnClick) != null &&
                    node.config.getOrNull(SemanticsProperties.Text).orEmpty()
                        .any { it.text == "Notices" }
            }
            if (candidates.size > 1) {
                println("NOTICES-TABS-FOUND ${candidates.size} at attempt $attempt")
                candidates.forEach { node ->
                    println("  | selected=${node.config.getOrNull(SemanticsProperties.Selected)}")
                }
            }
            val tab = candidates.firstOrNull {
                it.config.getOrNull(SemanticsProperties.Selected) != null
            }
            if (tab != null && tab.config.getOrNull(SemanticsProperties.Selected) == true) {
                restoredNoticesTab = tab
                break
            }
            restoredNoticesTab = tab ?: restoredNoticesTab
            pump()
            attempt++
        }
        assertTrue(
            "Expected a Notices tab in the tree after the child was disposed",
            restoredNoticesTab != null
        )
        assertEquals(true, restoredNoticesTab!!.config.getOrNull(SemanticsProperties.Selected))
    }
}
