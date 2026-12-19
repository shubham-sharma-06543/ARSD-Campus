package com.arsdportal.ui

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.snapshots.Snapshot as ComposeSnapshot
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import com.arsdportal.AppUiState
import com.arsdportal.data.CollegeInfo
import com.arsdportal.data.FeedGate
import com.arsdportal.data.ResultEntry
import com.arsdportal.data.ResultEntryCodec
import com.arsdportal.data.ResultSemester
import com.arsdportal.data.ThemeFamily
import com.arsdportal.data.ThemeMode
import com.arsdportal.data.parseEventDateMillis
import com.arsdportal.ui.academics.ResultsScreen
import com.arsdportal.ui.components.ClockText
import com.arsdportal.ui.theme.ArsdCampusTheme
import com.arsdportal.ui.theme.ThemeGalleryScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.time.Duration
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ThemeGalleryAndFeatureFixesTest {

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
        repeat(6) {
            ComposeSnapshot.sendApplyNotifications()
            looper.idle()
            looper.idleFor(Duration.ofMillis(50))
        }
        ComposeSnapshot.sendApplyNotifications()
        looper.idle()
    }

    private fun textOf(node: SemanticsNode): String {
        val texts = node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }
        val desc = node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
        return (texts + desc).joinToString(" ")
    }

    @Test
    fun collegeDirectoryLinks_containLiveUrlsWithoutStaleYearTags() {
        val all = CollegeInfo.CAMPUS_LIFE + CollegeInfo.ADMISSIONS +
            CollegeInfo.RESEARCH + CollegeInfo.GOVERNANCE +
            CollegeInfo.QUALITY + CollegeInfo.ALUMNI
        assertTrue(all.isNotEmpty())
        all.forEach { link ->
            assertFalse("Stale year in ${link.title}", link.title.contains("2026"))
            assertFalse("Stale year in ${link.title}", link.title.contains("2025"))
            assertFalse("Stale year in ${link.title}", link.title.contains("2024"))
            assertTrue("Expected https URL for ${link.title}", link.url.startsWith("https://"))
        }
        assertTrue(CollegeInfo.CAMPUS_LIFE.any { it.url.endsWith("/wellbeing.aspx") && it.inAppArticle })
        assertTrue(CollegeInfo.CAMPUS_LIFE.any { it.url.endsWith("/committees.aspx") && it.inAppArticle })
        assertTrue(CollegeInfo.CAMPUS_LIFE.any { it.url.endsWith("/facilities.aspx") && it.inAppArticle })
    }

    @Test
    fun feedGateAndClockText_workDynamicallyInIst() {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata"))
        val startYear = cal.get(Calendar.YEAR) - if (cal.get(Calendar.MONTH) < Calendar.JULY) 1 else 0
        val currentPrefix = (startYear % 100).toString().padStart(2, '0')
        assertTrue(FeedGate.visible("$currentPrefix/12345", "I"))
        assertFalse(FeedGate.visible("21/99999", "VI"))
        assertTrue(FeedGate.visible("", "II"))

        val millis = parseEventDateMillis("25 Dec 2026")
        assertTrue(millis != null && ClockText.stamp(millis).lowercase().contains("am"))
        assertTrue(millis != null && (ClockText.time(millis).endsWith("am") || ClockText.time(millis).endsWith("pm")))
    }

    @Test
    fun themeGallery_rendersAndTriggersFamilySelectionAndAutoSwitch() {
        var selectedFamily: ThemeFamily? = null
        var toggledAuto: Boolean? = null

        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            ArsdCampusTheme(family = ThemeFamily.MONSOON) {
                ThemeGalleryScreen(
                    currentFamily = ThemeFamily.MONSOON,
                    themeMode = ThemeMode.SYSTEM,
                    highContrast = false,
                    autoTheme = false,
                    onSelectFamily = { selectedFamily = it },
                    onSelectThemeMode = {},
                    onSetHighContrast = {},
                    onSetAutoTheme = { toggledAuto = it }
                )
            }
        }
        pump()

        val nodes = collectNodes(activity.window.decorView)
        val allText = nodes.joinToString(" ") { textOf(it) }
        assertTrue(allText.contains("Campus"))
        assertTrue(allText.contains("Monsoon"))
        assertTrue(allText.contains("Saffron"))

        val indigoNode = nodes.first {
            it.config.contains(SemanticsActions.OnClick) &&
                it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
                    .any { d -> d.startsWith("Indigo.") }
        }
        indigoNode.config[SemanticsActions.OnClick].action?.invoke()
        assertEquals(ThemeFamily.INDIGO, selectedFamily)

        val autoSwitch = nodes.first {
            it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
                .any { d -> d == "Light by day, dark by night" }
        }
        autoSwitch.config[SemanticsActions.OnClick].action?.invoke()
        assertEquals(true, toggledAuto)
    }

    @Test
    fun resultsStorageAndViewModel_clearCachedResultsAndRefreshRespectsCacheTtl() {
        val entry = ResultEntry(
            examSession = "Nov-Dec 2026",
            courseCode = "22527",
            courseName = "(NEP) B.A.(HONS.) POLITICAL SCIENCE",
            collegeRoll = "24/10001",
            part = "I",
            maxSgpa = "10",
            obtainedSgpa = "8.4",
            maxCgpa = "10",
            obtainedCgpa = "8.1",
            partOptions = listOf("I", "II"),
            semesters = listOf(ResultSemester(semester = "I", maxSgpa = "10", obtainedSgpa = "8.4")),
            recognised = true,
            fetchedAt = 1_766_000_000_000L
        )
        val roundTripped = ResultEntryCodec.decode(ResultEntryCodec.encode(entry))
        assertEquals(entry, roundTripped)

        fun mainFile(rel: String): java.io.File =
            java.io.File("src/main/java/$rel").takeIf { it.isFile }
                ?: java.io.File("app/src/main/java/$rel")

        val vmSource = mainFile("com/arsdportal/AppViewModel.kt").readText()
        val signOutBody = vmSource.substringAfter("fun signOut()").substringBefore("fun loadNotices")
        assertTrue("signOut must cancel resultsJob", signOutBody.contains("resultsJob?.cancel()"))
        assertTrue("signOut must clear results state", signOutBody.contains("results = null"))

        val signInBody = vmSource.substringAfter("fun signIn(").substringBefore("fun signOut()")
        assertTrue("account switch must clear results cache", signInBody.contains("store.clearResults()"))
        assertTrue("account switch must clear results state", signInBody.contains("if (switchedAccount) null else cur.results"))

        val refreshOnOpenBody = vmSource.substringAfter("fun refreshOnOpen()").substringBefore("fun setRecordNotifications")
        assertFalse("refreshOnOpen should respect cache TTL instead of force=true", refreshOnOpenBody.contains("loadNotices(force = true)"))
        assertTrue("refreshOnOpen should use refreshIfStale", refreshOnOpenBody.contains("refreshIfStale()"))

        val clearPublicBody = vmSource.substringAfter("fun clearPublicCaches()").substringBefore("suspend fun exportPdfRecord")
        assertTrue("clearPublicCaches must clear CollegeFeedRepository cache", clearPublicBody.contains("CollegeFeedRepository.clearCache"))
        assertTrue("clearPublicCaches must reset feed state", clearPublicBody.contains("feed = null"))

        val loadResultsBody = vmSource.substringAfter("fun loadResults(").substringBefore("fun loadCalendar(")
        assertTrue("loadResults must capture accountEpoch", loadResultsBody.contains("accountEpoch.get()"))

        val storeSource = mainFile("com/arsdportal/data/SecureStore.kt").readText()
        val clearAccountBody = storeSource.substringAfter("fun clearAccountData()")
        assertTrue("clearAccountData must remove results_json", clearAccountBody.contains("results_json"))
    }

    @Test
    fun resultsScreen_showsBlankUnpublishedClearlyNeverAsZero() {
        val unpublished = ResultEntry(
            examSession = "Nov-Dec 2026",
            courseName = "(NEP) B.A. (HONS.) POLITICAL SCIENCE",
            collegeRoll = "24/10001",
            part = "I",
            maxSgpa = "10",
            semesters = listOf(ResultSemester(semester = "I", maxSgpa = "10", obtainedSgpa = "")),
            recognised = true,
            fetchedAt = System.currentTimeMillis()
        )
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            ArsdCampusTheme {
                ResultsScreen(
                    state = AppUiState(signedIn = true, results = unpublished),
                    onLoad = {},
                    onSelectPart = {},
                    onOpenWebPortal = { _, _, _ -> }
                )
            }
        }
        pump()

        val allText = collectNodes(activity.window.decorView).joinToString(" ") { textOf(it) }
        assertTrue(allText.contains("No result has been published for you yet"))
        assertTrue(allText.contains("Not published yet"))
    }
}
