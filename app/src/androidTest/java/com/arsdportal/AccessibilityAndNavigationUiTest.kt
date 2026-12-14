package com.arsdportal

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.performClick
import com.arsdportal.data.ArticleDetail
import com.arsdportal.data.CollegeNotice
import com.arsdportal.data.ExamEntry
import com.arsdportal.data.ExamResult
import com.arsdportal.data.ExamSheetLink
import com.arsdportal.data.MarksRow
import com.arsdportal.data.PaperAttendance
import com.arsdportal.data.NoticeCategory
import com.arsdportal.data.PaperDetail
import com.arsdportal.data.Profile
import com.arsdportal.data.Snapshot
import com.arsdportal.data.SyllabusItem
import com.arsdportal.data.TentativeChoice
import com.arsdportal.ui.components.AccessibleSwitchRow
import com.arsdportal.ui.login.LoginScreen
import com.arsdportal.ui.navigation.MainAppScaffold
import com.arsdportal.ui.profile.SettingsScreen
import com.arsdportal.ui.onboarding.FirstLaunchOnboardingScreen
import com.arsdportal.ui.theme.ArsdCampusTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AccessibilityAndNavigationUiTest {

    @get:Rule
    val rule = createComposeRule()

    @androidx.compose.runtime.Composable
    private fun ScaffoldHarness(
        state: AppUiState,
        onNavigateBack: () -> Unit = {},
        onSelectAcademicsTab: (AcademicsTab) -> Unit = {},
        onOpenNotice: (CollegeNotice) -> Unit = {}
    ) {
        MainAppScaffold(
            state = state,
            onSelectPrimaryTab = {},
            onSelectAcademicsTab = onSelectAcademicsTab,
            onNavigate = {},
            onNavigateBack = onNavigateBack,
            onRefreshPortal = {},
            onRefreshNotices = {},
            onNoticeQuery = {},
            onNoticeCategory = {},
            onOpenNotice = onOpenNotice,
            onMarkAllNoticesRead = {},
            onOpenDocument = {},
            onLoadArticle = { ArticleDetail(title = "") },
            onDownloadDocumentBytes = { _, _ -> null },
            onUpsertSlot = { _, _, _, _, _, _, _, _ -> },
            onDeleteSlot = {},
            onImportTimetable = { false },
            onRefreshExams = {},
            onRefreshDeptTimetables = {},
            onRefreshCalendar = {},
            onRefreshHelpDesk = {},
            onRefreshScholarships = {},
            onSetThemeMode = {},
            onSetHighContrast = {},
            onSetBiometricLock = {},
            onSetAlerts = {},
            onSetExamReminders = {},
            onSetTargetPercent = {},
            onClearPublicCache = {},
            onExportPdf = { com.arsdportal.PdfExportOutcome.NoRecord },
            onSignOut = {},
            onMessage = {},
            onClearMessage = {}
        )
    }

    @Test
    fun bottomNavigationExposesNativeSelectionWithoutDuplicateStateDescription() {
        val state = AppUiState(
            signedIn = true,
            snapshot = Snapshot(
                profile = Profile(name = "Aarav", collegeRoll = "24/10001"),
                attendance = listOf(PaperAttendance("2322101101", "Political Theory", "Theory", 20, 18, 20, 18, "Dr. Rao", emptyList())),
                fetchedAt = System.currentTimeMillis()
            ),
            backStack = listOf(AppRoute.Attendance)
        )
        rule.setContent {
            ArsdCampusTheme {
                ScaffoldHarness(state = state)
            }
        }

        val noManualStateDesc = SemanticsMatcher("No manual Selected stateDescription") { node ->
            !node.config.contains(SemanticsProperties.StateDescription)
        }
        rule.onNodeWithText("Attendance", useUnmergedTree = false)
            .assertIsSelected()
            .assert(noManualStateDesc)
        rule.onNodeWithText("Home", useUnmergedTree = false)
            .assertIsNotSelected()
            .assert(noManualStateDesc)
    }

    @Test
    fun attendanceTabDoesNotDisplayPaperCode() {
        val state = AppUiState(
            signedIn = true,
            snapshot = Snapshot(
                profile = Profile(name = "Aarav", collegeRoll = "24/10001"),
                attendance = listOf(PaperAttendance("2322101101", "Political Theory", "Theory", 20, 18, 20, 18, "Dr. Rao", emptyList())),
                fetchedAt = System.currentTimeMillis()
            ),
            backStack = listOf(AppRoute.Attendance)
        )
        rule.setContent {
            ArsdCampusTheme {
                ScaffoldHarness(state = state)
            }
        }

        rule.onNodeWithText("Political Theory", substring = true).assertIsDisplayed()
        rule.onNodeWithText("2322101101", substring = true).assertDoesNotExist()
    }

    @Test
    fun populatedAttendanceScreenShowsPartialWarningsBanner() {
        val state = AppUiState(
            signedIn = true,
            snapshot = Snapshot(
                profile = Profile(name = "Aarav", collegeRoll = "24/10001"),
                attendance = listOf(PaperAttendance("2322101101", "Political Theory", "Theory", 20, 18, 20, 18, "Dr. Rao", emptyList())),
                partialWarnings = listOf("Attendance for practical could not be read, so the totals are incomplete."),
                fetchedAt = System.currentTimeMillis()
            ),
            backStack = listOf(AppRoute.Attendance)
        )
        rule.setContent {
            ArsdCampusTheme {
                ScaffoldHarness(state = state)
            }
        }

        rule.onNodeWithText("Attendance for practical could not be read", substring = true).assertIsDisplayed()
        rule.onNodeWithText("Political Theory", substring = true).assertIsDisplayed()
    }

    /** The section row only composes what fits, so a section has to be scrolled into view first. */
    private fun clickSection(label: String) {
        rule.onNodeWithTag("academics_sections").performScrollToNode(hasText(label))
        rule.onNodeWithText(label).performClick()
    }

    @Test
    fun academicsSubTabsSwitchCleanlyWithDuplicatePortalRows() {
        val dupSnap = Snapshot(
            profile = Profile(name = "Aarav", collegeRoll = "24/10001"),
            marks = listOf(
                MarksRow("2342011101", "Programming Using Python", "30", "25", "10", "8"),
                MarksRow("2342011101", "Programming Using Python", "30", "24", "10", "9")
            ),
            classTest = listOf(
                MarksRow("2342011199", "Orphan Class Test", maxClassTest = "15", classTest = "13")
            ),
            papers = listOf(
                PaperDetail("2342011101", "Programming Using Python", "Theory", faculty = "Dr. Sharma", section = "A"),
                PaperDetail("2342011101", "Programming Using Python", "Practical", faculty = "Dr. Verma", section = "A")
            ),
            tentative = listOf(
                TentativeChoice("2342011101", "Programming Using Python", "Core", "1", "A", "1", "1"),
                TentativeChoice("2342011101", "Programming Using Python", "Core", "1", "B", "1", "1")
            ),
            fetchedAt = System.currentTimeMillis()
        )
        val examRes = ExamResult(
            entries = listOf(
                ExamEntry("2342011101", "Programming Using Python", "20-12-2026", "09:30 AM", "B.Sc (H)", "", System.currentTimeMillis() + 86_400_000L),
                ExamEntry("2342011101", "Programming Using Python", "21-12-2026", "09:30 AM", "B.Sc (H)", "", System.currentTimeMillis() + 172_800_000L)
            ),
            allSheets = listOf(
                ExamSheetLink("B.Sc (Hons) · December 2026", "https://misc.exam.du.ac.in/datesheetnd26/assets/NEP/bsc.pdf")
            ),
            fetchedAt = System.currentTimeMillis()
        )
        val syllabusList = listOf(
            SyllabusItem("B.Sc. (Hons.) Computer Science", "Computer Science", "Semester 1", "B.Sc. (Hons.) Computer Science — Semester 1", "https://arsdcollege.ac.in/pdf/cs.pdf")
        )

        rule.setContent {
            var uiState by remember {
                mutableStateOf(
                    AppUiState(
                        signedIn = true,
                        snapshot = dupSnap,
                        exams = examRes,
                        syllabi = syllabusList,
                        backStack = listOf(AppRoute.Academics(AcademicsTab.TIMETABLE))
                    )
                )
            }
            ArsdCampusTheme {
                ScaffoldHarness(
                    state = uiState,
                    onSelectAcademicsTab = { tab ->
                        uiState = uiState.copy(academicsTab = tab, backStack = listOf(AppRoute.Academics(tab)))
                    }
                )
            }
        }

        clickSection("Marks")
        rule.onNodeWithText("Orphan Class Test").assertIsDisplayed()

        clickSection("Papers & Faculty")
        rule.onNodeWithText("Faculty: Dr. Sharma", substring = true).assertIsDisplayed()

        clickSection("Syllabus")
        rule.onNodeWithText("B.Sc. (Hons.) Computer Science").assertIsDisplayed()

        clickSection("Exams")
        rule.onNodeWithText("DU Exam Date Sheets").assertIsDisplayed()

        clickSection("Timetable")
        rule.onNodeWithText("Add class").assertIsDisplayed()
    }

    @Test
    fun secondaryRouteKeepsParentTabSelectedAndShowsBackButton() {
        val state = AppUiState(
            signedIn = true,
            snapshot = Snapshot(
                attendance = listOf(PaperAttendance("2322101101", "Political Theory", "Theory", 20, 18, 20, 18, "Dr. Rao", emptyList()))
            ),
            backStack = listOf(AppRoute.Attendance, AppRoute.SubjectDetail("2322101101|THEORY"))
        )
        var backed = false
        rule.setContent {
            ArsdCampusTheme {
                ScaffoldHarness(state = state, onNavigateBack = { backed = true })
            }
        }

        rule.onNodeWithText("Attendance").assertIsSelected()
        rule.onNodeWithContentDescription("Navigate back").assertIsDisplayed().performClick()
        assertTrue(backed)
    }

    @Test
    fun accessibleSwitchRowUnifiesRoleAndToggleState() {
        var checked = false
        rule.setContent {
            ArsdCampusTheme {
                AccessibleSwitchRow(
                    title = "High contrast",
                    subtitle = "Stronger text contrast",
                    checked = checked,
                    onCheckedChange = { checked = it }
                )
            }
        }
        rule.onNode(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch)
                .and(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.Off))
        ).assertIsDisplayed().performClick()
        assertTrue(checked)
    }

    @Test
    fun loginScreenValidatesBlankFieldsAndTogglesPasswordVisibility() {
        var submitted = false
        rule.setContent {
            ArsdCampusTheme {
                LoginScreen(
                    busy = false,
                    stage = null,
                    error = null,
                    onSignIn = { _, _, _ -> submitted = true },
                    onCancel = {}
                )
            }
        }
        rule.onNodeWithText("Sign in").performClick()
        assertFalse(submitted)
        rule.onNodeWithText("Enter your college roll number.").assertIsDisplayed()
        rule.onNodeWithContentDescription("Show password").performClick()
        rule.onNodeWithContentDescription("Hide password").assertIsDisplayed()
    }

    @Test
    fun firstLaunchOnboardingRequiresCheckboxBeforeAgree() {
        var agreed = false
        rule.setContent {
            ArsdCampusTheme {
                FirstLaunchOnboardingScreen(
                    onAgreeAndContinue = { agreed = true },
                    onExitApp = {}
                )
            }
        }

        rule.onNodeWithText("Get started").performClick()
        rule.onNodeWithText("Agree and continue").assertIsNotEnabled()
        rule.onNode(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox)
                .and(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.Off))
        ).performClick()
        rule.onNode(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox)
                .and(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.On))
        ).assertIsDisplayed()
        rule.onNodeWithText("Agree and continue").assertIsEnabled().performClick()
        assertTrue(agreed)
    }

    private fun homeStateWithTwoNotices(): AppUiState = AppUiState(
        signedIn = true,
        snapshot = Snapshot(
            profile = Profile(name = "Aarav", collegeRoll = "24/10001"),
            fetchedAt = System.currentTimeMillis()
        ),
        notices = listOf(
            CollegeNotice(
                id = "n1",
                title = "Notice one about exams",
                dateText = "12 Dec 2026",
                url = "https://example.org/1",
                category = NoticeCategory.EXAMS,
                attachmentType = "PDF"
            ),
            CollegeNotice(
                id = "n2",
                title = "Notice two about fees",
                dateText = "11 Dec 2026",
                url = "https://example.org/2",
                category = NoticeCategory.GENERAL,
                attachmentType = "PDF"
            )
        )
    )

    @Test
    fun oneTapOnANoticeOpensThatNotice() {
        val opened = mutableListOf<String>()
        rule.setContent {
            ArsdCampusTheme {
                ScaffoldHarness(
                    state = homeStateWithTwoNotices(),
                    onOpenNotice = { opened += it.title }
                )
            }
        }

        rule.onNodeWithText("Notice one about exams").performClick()
        rule.waitForIdle()

        assertEquals(listOf("Notice one about exams"), opened)
    }

    @Test
    fun twoQuickTapsOnTheSameNoticeOpenItOnce() {
        val opened = mutableListOf<String>()
        rule.setContent {
            ArsdCampusTheme {
                ScaffoldHarness(
                    state = homeStateWithTwoNotices(),
                    onOpenNotice = { opened += it.title }
                )
            }
        }

        // A double tap on one row: the second tap is the same spot, so it must not activate again.
        rule.onNodeWithText("Notice one about exams").performClick()
        rule.onNodeWithText("Notice one about exams").performClick()
        rule.waitForIdle()

        assertEquals(listOf("Notice one about exams"), opened)
    }

    @Test
    fun aQuickTapOnAnotherNoticeStillOpensIt() {
        val opened = mutableListOf<String>()
        rule.setContent {
            ArsdCampusTheme {
                ScaffoldHarness(
                    state = homeStateWithTwoNotices(),
                    onOpenNotice = { opened += it.title }
                )
            }
        }

        // Two taps in quick succession on two different rows: the second is a deliberate tap and
        // must not be swallowed.
        rule.onNodeWithText("Notice one about exams").performClick()
        rule.onNodeWithText("Notice two about fees").performClick()
        rule.waitForIdle()

        assertEquals(listOf("Notice one about exams", "Notice two about fees"), opened)
    }

    @Test
    fun theDiagnosticsLineIsALiveRegionBeforeAnythingIsTapped() {
        // No crash record is written and nothing is put on the clipboard: this test only reads
        // the screen, so running the suite on a phone leaves the app's own state alone.
        rule.setContent {
            ArsdCampusTheme {
                SettingsScreen(
                    state = AppUiState(signedIn = true),
                    onSetThemeMode = {},
                    onSetHighContrast = {},
                    onSetBiometricLock = {},
                    onSetAlerts = {},
                    onSetExamReminders = {},
                    onSetTargetPercent = {},
                    onRefreshNow = {},
                    onClearPublicCache = {}
                )
            }
        }
        rule.waitForIdle()

        val politeLiveRegion = SemanticsMatcher("Polite live region") { node ->
            node.config.contains(SemanticsProperties.LiveRegion) &&
                node.config[SemanticsProperties.LiveRegion] == LiveRegionMode.Polite
        }
        // The line exists before any tap, so the first result is a text change on a node that was
        // already there rather than a node appearing.
        assertTrue(rule.onAllNodes(politeLiveRegion).fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun theIconOnlyTabBarStillNamesEveryTabAndStaysTappableAtALargeFont() {
        val state = AppUiState(
            signedIn = true,
            snapshot = Snapshot(
                profile = Profile(name = "Aarav", collegeRoll = "24/10001"),
                fetchedAt = System.currentTimeMillis()
            ),
            backStack = listOf(AppRoute.Home)
        )
        // A font scale well past the point where the labels are dropped, which is the setting this
        // bar has never been checked at on a phone.
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 2.75f, fontScale = 2f)) {
                ArsdCampusTheme {
                    ScaffoldHarness(state = state)
                }
            }
        }
        rule.waitForIdle()

        listOf("Home", "Attendance", "Academics", "Notices", "Profile").forEach { name ->
            val tab = rule.onNodeWithContentDescription(name)
            tab.assertExists()
            // Every tab keeps a full touch target even with no visible label.
            tab.assertHeightIsAtLeast(48.dp)
        }
        rule.onNodeWithContentDescription("Home").assertIsSelected()
        rule.onNodeWithContentDescription("Attendance").assertIsNotSelected()
    }
}
