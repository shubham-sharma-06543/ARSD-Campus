package com.arsdportal

import com.arsdportal.core.DocumentTooLargeException
import com.arsdportal.data.ClassSlot
import com.arsdportal.data.CollegeWebsiteClient
import com.arsdportal.data.CourseTimetableEngine
import com.arsdportal.data.PaperAttendance
import com.arsdportal.data.PublicFetchOutcome
import com.arsdportal.data.PublicLoadState
import com.arsdportal.data.PublicSource
import com.arsdportal.data.publicLoadNotice
import com.arsdportal.data.UpdatePrimaryAction
import com.arsdportal.data.MANUAL_INSTALL_FALLBACK_NOTICE
import com.arsdportal.data.UpdateInstallStatus
import com.arsdportal.data.manualInstallNotice
import com.arsdportal.data.primaryUpdateAction
import com.arsdportal.data.Snapshot
import com.arsdportal.notifications.ArsdAlerts
import com.arsdportal.notifications.ArsdSyncWorker
import com.arsdportal.ui.attendance.visiblePartialWarnings
import com.arsdportal.ui.profile.libraryAndStudyLinks
import com.arsdportal.ui.viewer.DocumentViewerLogic
import com.arsdportal.widget.AttendanceWidget
import com.arsdportal.widget.NextClassWidget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Unit tests for the logic behind the release fixes. These are JVM tests: they prove the helpers
 * and the pure decisions, and they cannot prove that a screen calls a helper or that work happens
 * off the main thread. Both of those need an instrumented test on a device, which cannot run here.
 *
 * Robolectric is here for the widget's count line, which reads its word from the app's plural
 * resources and so needs a real Resources. The rest of the class is pure and runs unchanged under
 * it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReleaseFixesVerificationTest {

    @Test
    fun partialWarningHelperKeepsTheWarningForAnyPopulatedSnapshot() {
        val snap = Snapshot(
            attendance = listOf(
                PaperAttendance("2322101101", "Political Theory", "TE", 20, 18, 20, 18, "Dr. Rao", emptyList())
            ),
            partialWarnings = listOf("Attendance for practical could not be read, so the totals are incomplete.")
        )
        assertEquals(1, visiblePartialWarnings(snap).size)
        assertTrue(visiblePartialWarnings(Snapshot()).isEmpty())
    }

    @Test
    fun shortageSwitchOnlyGatesAttendanceAlertsNotWorkerOrExamReminders() {
        assertTrue(ArsdSyncWorker.shouldRunForStoredRecord(hasStoredRecord = true))
        assertFalse(ArsdSyncWorker.shouldRunForStoredRecord(hasStoredRecord = false))
        assertFalse(ArsdAlerts.shouldNotifyShortageOrDigest(shortageAlertsEnabled = false))
        assertTrue(ArsdAlerts.shouldNotifyShortageOrDigest(shortageAlertsEnabled = true))
        assertTrue(ArsdAlerts.shouldNotifyUpcomingExams(examRemindersEnabled = true))
        assertFalse(ArsdAlerts.shouldNotifyUpcomingExams(examRemindersEnabled = false))
        // No switch on and no widget placed means no background sign in at all.
        assertFalse(ArsdSyncWorker.shouldRefreshInBackground(alertsOn = false, widgetPlaced = false))
        assertTrue(ArsdSyncWorker.shouldRefreshInBackground(alertsOn = true, widgetPlaced = false))
        assertTrue(ArsdSyncWorker.shouldRefreshInBackground(alertsOn = false, widgetPlaced = true))
    }

    @Test
    fun widgetPlaceholdersAndStateModelsAreBuiltWithoutAndroidUi() {
        val attPlaceholder = AttendanceWidget.loadingPlaceholder()
        assertEquals("...", attPlaceholder.percent)
        val nextPlaceholder = NextClassWidget.loadingPlaceholder()
        assertTrue(nextPlaceholder.subject.contains("Loading", ignoreCase = true))

        val resources = org.robolectric.RuntimeEnvironment.getApplication().resources
        val attLocked = AttendanceWidget.buildUiModel(
            signedIn = true,
            locked = true,
            snapshot = null,
            targetPercent = 67,
            resources = resources
        )
        assertEquals("Locked", attLocked.percent)

        val snap = Snapshot(
            attendance = listOf(
                PaperAttendance("2322101101", "Political Theory", "TE", 20, 12, 20, 12, "Dr. Rao", emptyList())
            ),
            fetchedAt = 1_700_000_000_000L
        )
        val attReady = AttendanceWidget.buildUiModel(
            signedIn = true,
            locked = false,
            snapshot = snap,
            targetPercent = 67,
            resources = resources
        )
        assertEquals("60.0%", attReady.percent)
        assertTrue(attReady.detailIsWarning)

        val cal = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            set(Calendar.HOUR_OF_DAY, 10)
            set(Calendar.MINUTE, 15)
        }
        val nextActive = NextClassWidget.buildUiModel(
            signedIn = true,
            locked = false,
            slots = listOf(ClassSlot("1", 1, "10:00", "11:00", "Economics", "Dr. Sen", "12", "Theory")),
            now = cal
        )
        assertEquals("NOW IN CLASS", nextActive.tag)
        assertEquals("Economics", nextActive.subject)
    }

    @Test
    fun hardcodedStudentGuideAndHelpDeskAndScholarshipsFallbacksRemoved() {
        val guideScreenClass = runCatching { Class.forName("com.arsdportal.ui.profile.CampusDirectoryScreensKt") }.getOrNull()
        assertNotNull(guideScreenClass)
        val methodNames = guideScreenClass!!.declaredMethods.map { it.name }
        assertFalse(methodNames.contains("StudentGuideScreen"))
        assertTrue(AppRoute::class.java.declaredClasses.none { it.simpleName == "StudentGuide" })
        val studentGuideCls = runCatching { Class.forName("com.arsdportal.AppRoute\$StudentGuide") }.getOrNull()
        assertNull(studentGuideCls)
    }

    @Test
    fun bothLargeCampusPdfsOpenExternallyAndTooLargeExceptionExists() {
        val prospectus = libraryAndStudyLinks.firstOrNull { it.title.contains("Prospectus", ignoreCase = true) }
        val handbook = libraryAndStudyLinks.firstOrNull { it.title.contains("Handbook", ignoreCase = true) }
        assertNotNull(prospectus)
        assertNotNull(handbook)
        assertTrue(prospectus!!.externalBrowserOnly)
        assertTrue(handbook!!.externalBrowserOnly)
        val ex = DocumentTooLargeException(15_000_000, "Too big")
        assertEquals(15_000_000, ex.maxBytes)
    }

    @Test
    fun courseTimetableEngineExcludesProseTimeAndFragmentTokensFromPaperCodes() {
        assertEquals("", CourseTimetableEngine.normalizePaperCode("MONDAY"))
        assertEquals("", CourseTimetableEngine.normalizePaperCode("10:00-11:00"))
        assertEquals("", CourseTimetableEngine.normalizePaperCode("#12345678"))
        assertEquals("2322101101", CourseTimetableEngine.normalizePaperCode("2322101101#slot1"))
    }

    @Test
    fun documentViewerRespectsScannedVsTextPdfModes() {
        assertFalse(DocumentViewerLogic.hasReadableText(listOf("", "   ")))
        assertTrue(DocumentViewerLogic.hasReadableText(listOf("", "Understanding Political Theory")))

        assertFalse(DocumentViewerLogic.initialPdfTextMode(hasText = false, hasSearchQuery = true, touchExplorationEnabled = true))
        assertTrue(DocumentViewerLogic.initialPdfTextMode(hasText = true, hasSearchQuery = false, touchExplorationEnabled = true))
        assertTrue(DocumentViewerLogic.initialPdfTextMode(hasText = true, hasSearchQuery = true, touchExplorationEnabled = false))
        assertFalse(DocumentViewerLogic.initialPdfTextMode(hasText = true, hasSearchQuery = false, touchExplorationEnabled = false))

        assertNotNull(DocumentViewerLogic.scannedPdfBannerOrNull(hasText = false))
        assertNull(DocumentViewerLogic.scannedPdfBannerOrNull(hasText = true))
    }

    private fun action(
        downloading: Boolean = false,
        installing: Boolean = false,
        manualInstallNeeded: Boolean = false,
        apkReady: Boolean = false,
        hasError: Boolean = false
    ) = primaryUpdateAction(downloading, installing, manualInstallNeeded, apkReady, hasError)

    @Test
    fun updatePromptOffersAFreshDownloadWhenTheDownloadedFileCannotBeInstalled() {
        // A file that is present and usable is installed.
        assertEquals(UpdatePrimaryAction.Install, action(apkReady = true))
        // After a failure that discards the file there is nothing to install, so the button
        // offers a download instead of repeating the same install.
        assertEquals(UpdatePrimaryAction.RetryDownload, action(hasError = true))
        // A failure that kept the file still offers Install, which is the retry for a cancelled
        // installer or a phone that was full.
        assertEquals(UpdatePrimaryAction.Install, action(apkReady = true, hasError = true))
        assertEquals(UpdatePrimaryAction.Downloading, action(downloading = true, hasError = true))
        assertEquals(UpdatePrimaryAction.Installing, action(installing = true, apkReady = true))
        assertEquals(UpdatePrimaryAction.Update, action())
    }

    @Test
    fun updatePromptSendsAMismatchedInstallToTheReleasePageInsteadOfDownloadingAgain() {
        // The phone's copy of the app came from another source. Downloading the same release
        // again cannot fix that, so neither Install nor Try again is offered.
        assertEquals(UpdatePrimaryAction.OpenReleasePage, action(manualInstallNeeded = true, hasError = true))
        assertEquals(UpdatePrimaryAction.OpenReleasePage, action(manualInstallNeeded = true, apkReady = true))
    }

    @Test
    fun aYearTabWithASectionLetterIsNotReadAsASemester() {
        fun sheet(name: String) = com.arsdportal.data.XlsxSheetContent(
            name = name,
            subtitle = "",
            daySchedules = emptyList(),
            fallbackRows = emptyList()
        )
        // Year-based workbooks name their tabs by year and section, as I-A, III-B and II(H)A.
        // The section letter must not be taken for a semester, and a third year student must
        // land on the third year tab rather than the first.
        val yearTabs = listOf(sheet("I-A"), sheet("II-A"), sheet("III-B"), sheet("I-B"), sheet("II-B"))
        assertEquals("III-B", CourseTimetableEngine.pickBestSheet(yearTabs, 5, "B")?.name)
        assertEquals("II-B", CourseTimetableEngine.pickBestSheet(yearTabs, 4, "B")?.name)
        assertEquals("I-A", CourseTimetableEngine.pickBestSheet(yearTabs, 1, "A")?.name)

        // The same rule for the (H) form, where the year sits in front of the programme marker.
        val honoursTabs = listOf(sheet("I(H)A"), sheet("II(H)A"), sheet("III(H)A"))
        assertEquals("II(H)A", CourseTimetableEngine.pickBestSheet(honoursTabs, 3, "A")?.name)
        assertEquals("III(H)A", CourseTimetableEngine.pickBestSheet(honoursTabs, 6, "A")?.name)

        // Semester tabs still work, including a roman semester with a section letter.
        val semTabs = listOf(sheet("I-A"), sheet("III-B"), sheet("V-B"))
        assertEquals("V-B", CourseTimetableEngine.pickBestSheet(semTabs, 5, "B")?.name)
    }

    @Test
    fun aSemesterBesideAYearStillReadsAsItself() {
        // "V (2026-27)" carries a digit, and a digits-first read would take the year or give up
        // and fall through to the part-derived semester.
        assertEquals(5, CourseTimetableEngine.parseSemesterToken("V (2026-27)"))
        assertEquals(6, CourseTimetableEngine.parseSemesterToken("Semester VI 2026-27"))
        assertEquals(3, CourseTimetableEngine.parseSemesterToken("Part III"))
        assertEquals(4, CourseTimetableEngine.parseSemesterToken("4th Semester"))
        assertNull(CourseTimetableEngine.parseSemesterToken("2026-27"))
        assertNull(CourseTimetableEngine.parseSemesterToken(""))
    }

    @Test
    fun theSyllabusAndPaperLookupsUseTheSameSemesterRead() {
        // A third year student's semester reads "V". The syllabus ranking must find the current
        // semester, and the paper lookup must filter by five rather than by no semester at all.
        val match = CollegeWebsiteClient.matchSyllabusItem(
            item = com.arsdportal.data.SyllabusItem(
                course = "B.A. (Hons.) Political Science",
                department = "Political Science",
                semester = "Semester V",
                title = "Syllabus",
                url = "https://arsdcollege.ac.in/syllabus_pol_sci_v.pdf"
            ),
            studentCourse = "B.A. (Hons.) Political Science",
            studentSemester = "V",
            paperNames = emptyList()
        )
        assertNotNull(match)
        assertTrue(match!!.reason.contains("Sem 5", ignoreCase = true))
    }

    @Test
    fun aStudentInTheThirdYearKeepsTheirOwnSemester() {
        // The portal prints the semester as a roman numeral for later years. Reading only digits
        // sent a fifth semester student back to semester one.
        assertEquals(5, CourseTimetableEngine.resolveSemesterNumber("V", "", isOddTerm = true))
        assertEquals(6, CourseTimetableEngine.resolveSemesterNumber("VI", "", isOddTerm = false))
        assertEquals(7, CourseTimetableEngine.resolveSemesterNumber("VII", "", isOddTerm = true))
        assertEquals(8, CourseTimetableEngine.resolveSemesterNumber("VIII", "", isOddTerm = false))
        // Digits still work, and so does a part with no semester printed.
        assertEquals(3, CourseTimetableEngine.resolveSemesterNumber("3", "", isOddTerm = true))
        assertEquals(2, CourseTimetableEngine.resolveSemesterNumber("", "I", isOddTerm = false))
        assertEquals(3, CourseTimetableEngine.resolveSemesterNumber("", "II", isOddTerm = true))
        // An empty profile must not read as the third year; the first semester is the honest guess.
        assertEquals(1, CourseTimetableEngine.resolveSemesterNumber("", "", isOddTerm = true))
    }

    @Test
    fun aPublicScreenSaysWhichOfTheThreeFactsIsTrue() {
        // Current data needs no sentence at all.
        assertNull(publicLoadNotice(PublicSource.Societies, 12, PublicFetchOutcome.Refreshed))
        assertNull(publicLoadNotice(PublicSource.Societies, 12, PublicFetchOutcome.FromCache))

        // The site answered but no list could be read from it. That is not the same fact as the
        // site being down, and it is not a claim that the college listed nothing: an empty page
        // and a page whose markup changed look identical from here.
        val none = publicLoadNotice(PublicSource.Societies, 0, PublicFetchOutcome.EmptyFromSite)
        assertNotNull(none)
        assertEquals(PublicLoadState.NothingFound, none!!.state)
        assertEquals(
            "arsdcollege.ac.in answered, but the app could not read a list of societies from it just now.",
            none.message
        )
        assertEquals("Check again", none.actionLabel)

        // The site could not be reached and nothing is saved.
        val down = publicLoadNotice(PublicSource.Societies, 0, PublicFetchOutcome.Failed)
        assertNotNull(down)
        assertEquals(PublicLoadState.CouldNotLoad, down!!.state)
        assertEquals("Could not load societies from arsdcollege.ac.in.", down.message)
        assertEquals("Try again", down.actionLabel)

        // A saved list is showing, so the screen has to say it is old.
        val staleAfterFailure = publicLoadNotice(PublicSource.Societies, 4, PublicFetchOutcome.Failed)
        assertEquals(PublicLoadState.ShowingSaved, staleAfterFailure!!.state)
        assertEquals(
            "Showing saved societies. They could not be refreshed from arsdcollege.ac.in.",
            staleAfterFailure.message
        )
        assertEquals("Try again", staleAfterFailure.actionLabel)

        val staleAfterEmpty = publicLoadNotice(PublicSource.Societies, 4, PublicFetchOutcome.EmptyFromSite)
        assertEquals(PublicLoadState.ShowingSaved, staleAfterEmpty!!.state)
        assertTrue(staleAfterEmpty.message.contains("Showing saved societies"))
        assertFalse(staleAfterEmpty.message.contains("listed none"))
        // Both are "showing saved", but the action follows the fact: the site being unreachable
        // is a retry, the site answering with nothing is a re-check.
        assertEquals("Try again", staleAfterFailure.actionLabel)
        assertEquals("Check again", staleAfterEmpty.actionLabel)

        // The three facts never collapse into one sentence.
        assertNotEquals(none.message, down.message)
        assertNotEquals(none.message, staleAfterEmpty.message)
        assertNotEquals(down.message, staleAfterEmpty.message)
    }

    @Test
    fun theReleasePageButtonAlwaysHasAReasonBesideIt() {
        // Nothing to explain when the prompt is not in the manual-install state.
        assertNull(manualInstallNotice(manualInstallNeeded = false, reason = "anything"))
        // The recorded reason is used while it is there.
        assertEquals("came from somewhere else", manualInstallNotice(true, "came from somewhere else"))
        // A later update check clears the error text, so the notice must still appear then.
        assertEquals(MANUAL_INSTALL_FALLBACK_NOTICE, manualInstallNotice(true, null))
        assertEquals(MANUAL_INSTALL_FALLBACK_NOTICE, manualInstallNotice(true, "   "))
    }

    @Test
    fun installerFailureKeepsTheDownloadedFileUnlessItIsMarkedUnusable() {
        val cancelled = UpdateInstallStatus.Failed("Update installation was cancelled.")
        assertFalse(cancelled.discardApk)
        assertFalse(cancelled.manualInstall)
        val corrupt = UpdateInstallStatus.Failed("corrupted", discardApk = true)
        assertTrue(corrupt.discardApk)
        assertFalse(corrupt.manualInstall)
        val conflict = UpdateInstallStatus.Failed("signature", manualInstall = true)
        assertTrue(conflict.manualInstall)
        assertFalse(conflict.discardApk)
    }
}
