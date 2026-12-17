package com.arsdportal.data

import com.arsdportal.core.DocumentTooLargeException
import com.arsdportal.core.LoginFailedException
import com.arsdportal.core.NetworkUnavailableException
import com.arsdportal.core.PlainLanguage
import com.arsdportal.core.PortalUnavailableException
import com.arsdportal.notifications.ArsdSyncWorker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The checks behind the 2.5.35 correctness batch that can be made without a phone.
 *
 * These are JVM tests. They prove the wording rules, the scheduling decision and the published
 * text; they cannot prove that a screen uses them, and where that matters the source is read back
 * instead of trusting a comment.
 */
class CorrectnessFixesTest {

    // ---------------------------------------------------------------- item 3: plain errors

    @Test
    fun noFailureSentenceCarriesACodeOrAnExceptionName() {
        val sentences = listOf(
            PlainLanguage.portalUnavailable(500),
            PlainLanguage.portalUnavailable(502),
            PlainLanguage.portalUnavailable(503),
            PlainLanguage.portalUnavailable(504),
            PlainLanguage.portalUnavailable(429),
            PlainLanguage.portalUnavailable(403),
            PlainLanguage.portalUnavailable(404),
            PlainLanguage.portalUnavailable(400),
            PlainLanguage.portalUnavailable(0),
            PlainLanguage.NO_CONNECTION,
            PlainLanguage.SOMETHING_WENT_WRONG,
            PlainLanguage.PDF_NOT_WRITTEN,
            PlainLanguage.FILE_NOT_SAVED,
            PlainLanguage.forFailure(PortalUnavailableException("raw", 503, "https://arsdcollege.in")),
            PlainLanguage.forFailure(NetworkUnavailableException("raw")),
            PlainLanguage.forFailure(IllegalStateException("java.net.SocketException: broken pipe")),
            PlainLanguage.forFailure(RuntimeException("HTTP 503 from api.github.com")),
            PlainLanguage.forFailure(DocumentTooLargeException(1_048_576, ""))
        )
        sentences.forEach { sentence ->
            assertTrue("empty sentence", sentence.isNotBlank())
            assertFalse("a status code reached a student: $sentence", Regex("""\bHTTP\b""").containsMatchIn(sentence))
            assertFalse("a status code reached a student: $sentence", Regex("""\b[45]\d\d\b""").containsMatchIn(sentence))
            assertFalse("an exception name reached a student: $sentence", sentence.contains("Exception"))
            assertFalse("a host reached a student: $sentence", sentence.contains("api.github.com"))
        }
    }

    @Test
    fun aServerProblemTellsTheStudentToTryAgainRatherThanWhoIsAtFault() {
        assertTrue(PlainLanguage.portalUnavailable(503).contains("Try again", ignoreCase = true))
        assertTrue(PlainLanguage.portalUnavailable(500).contains("college", ignoreCase = true))
        assertTrue(PlainLanguage.NO_CONNECTION.contains("internet connection", ignoreCase = true))
    }

    @Test
    fun aRejectedSignInKeepsTheSentenceTheAppWroteForIt() {
        assertEquals(
            "Invalid roll number, student name, or password.",
            PlainLanguage.forFailure(LoginFailedException("Invalid roll number, student name, or password."))
        )
    }

    @Test
    fun noUserFacingSourceStringShowsAStatusCode() {
        val findings = mutableListOf<String>()
        mainSources().forEach { file ->
            file.readLines().forEachIndexed { index, line ->
                if (Regex("""["'][^"']*\bHTTP\s+\d""").containsMatchIn(line)) {
                    findings += "${file.name}:${index + 1} shows a status code in a sentence"
                }
            }
        }
        assertTrue("status codes in the app's own sentences:\n" + findings.joinToString("\n"), findings.isEmpty())
    }

    // ---------------------------------------------------------------- item 7: the two switches

    @Test
    fun aNotificationSwitchThatIsOnSchedulesItsOwnCheck() {
        assertEquals(
            ArsdSyncWorker.ALERT_CHECK_MINUTES,
            ArsdSyncWorker.intervalMinutes(recordSyncMinutes = 0, shortageAlerts = true, examReminders = false)
        )
        assertEquals(
            ArsdSyncWorker.ALERT_CHECK_MINUTES,
            ArsdSyncWorker.intervalMinutes(recordSyncMinutes = 0, shortageAlerts = false, examReminders = true)
        )
    }

    @Test
    fun theStudentsOwnIntervalWinsWhenItIsSet() {
        assertEquals(
            60,
            ArsdSyncWorker.intervalMinutes(recordSyncMinutes = 60, shortageAlerts = true, examReminders = true)
        )
        assertEquals(
            240,
            ArsdSyncWorker.intervalMinutes(recordSyncMinutes = 240, shortageAlerts = false, examReminders = false)
        )
    }

    @Test
    fun withEverythingOffNothingIsScheduled() {
        assertNull(
            ArsdSyncWorker.intervalMinutes(recordSyncMinutes = 0, shortageAlerts = false, examReminders = false)
        )
    }

    @Test
    fun bothSwitchesStillAnswerToThemselves() {
        assertTrue(com.arsdportal.notifications.ArsdAlerts.shouldNotifyShortageOrDigest(shortageAlertsEnabled = true))
        assertFalse(com.arsdportal.notifications.ArsdAlerts.shouldNotifyShortageOrDigest(shortageAlertsEnabled = false))
        assertTrue(com.arsdportal.notifications.ArsdAlerts.shouldNotifyUpcomingExams(examRemindersEnabled = true))
        assertFalse(com.arsdportal.notifications.ArsdAlerts.shouldNotifyUpcomingExams(examRemindersEnabled = false))
    }

    // ---------------------------------------------------------------- item 4: no placeholder

    @Test
    fun nothingInTheAppStillPromisesAComingSoonTab() {
        val findings = mutableListOf<String>()
        mainSources().forEach { file ->
            file.readLines().forEachIndexed { index, line ->
                if (line.contains("Coming Soon") || line.contains("comes back once the college approves")) {
                    findings += "${file.name}:${index + 1} still promises a Coming Soon part"
                }
            }
        }
        assertTrue("the placeholder is still in the app:\n" + findings.joinToString("\n"), findings.isEmpty())
    }

    // ---------------------------------------------------------------- item 8: the privacy policy

    @Test
    fun thePrivacyPolicyNamesTheFileThatReadsTheFeedAndEveryDestination() {
        val policy = LegalContent.privacyPolicy
        // The policy used to name the app's own source files, including one that no longer exists.
        // A page written for a student describes what the app does, not which file does it, and the
        // six-page rewrite dropped every file name, so the test checks the claim instead: the app
        // reads the college's public announcement channel, and says so without a path.
        assertTrue(
            "the policy no longer says the app reads the college's announcements",
            policy.contains("announcement", ignoreCase = true)
        )
        assertFalse(
            "the policy names an internal source file again",
            policy.contains(".kt")
        )
        // The policy used to name the server's host and the foundation behind it. It now says only
        // that a small notification server receives the token: no organisation, no owner and no
        // address, because the page the app talks to does not establish whose server it is.
        assertTrue(
            "the policy no longer says where the token goes",
            policy.contains("with a small notification server")
        )
        assertFalse("the policy names an organisation again", policy.contains("DivyaAbility"))
        assertFalse("the policy prints a server address", policy.contains(".org"))
    }

    @Test
    fun everyFileThePrivacyPolicyNamesExists() {
        val root = repositoryRoot()
        val named = Regex("""app/src/main/java/com/arsdportal/[A-Za-z0-9_/]+\.kt""")
        val missing = named.findAll(LegalContent.privacyPolicy)
            .map { it.value }
            .distinct()
            .filter { !File(root, it).isFile }
            .toList()
        assertTrue("the privacy policy names files that do not exist: $missing", missing.isEmpty())
    }

    // ---------------------------------------------------------------- the removed channel

    @Test
    fun theCollegeRestrictedChannelCannotComeBackThroughTheParser() {
        // The gate object that decided who saw the college's first-year channel is gone, and the
        // parser reads one channel only. If either comes back, this fails before it ships.
        val feedSource = mainSources().first { it.name == "CollegeFeed.kt" }.readText()
        assertFalse(
            "the parser reads the college's channel at the root again",
            feedSource.contains("root.optJSONObject(\"channel\")") ||
                feedSource.contains("root.optJSONArray(\"posts\")")
        )
        assertTrue(
            "the parser no longer reads the app's own channel",
            feedSource.contains("root.optJSONObject(\"announcements\")")
        )
        mainSources().forEach { file ->
            assertFalse(
                "${file.name} still carries the channel gate",
                file.readText().contains("FeedGate")
            )
        }
    }

    @Test
    fun noScreenOffersASectionForTheCollegeChannel() {
        val findings = mutableListOf<String>()
        mainSources().forEach { file ->
            file.readLines().forEachIndexed { index, line ->
                if (line.contains("UpdatesSection.COLLEGE") || line.contains("\"Coming Soon\"")) {
                    findings += "${file.name}:${index + 1} offers a section for the removed channel"
                }
            }
        }
        assertTrue(findings.joinToString("\n"), findings.isEmpty())
    }

    // ---------------------------------------------------------------- helpers

    private fun mainSources(): List<File> {
        val root = repositoryRoot()
        val dir = File(root, "app/src/main/java")
        return dir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
    }

    private fun repositoryRoot(): File {
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        var steps = 0
        while (dir != null && steps < 6) {
            if (File(dir, "settings.gradle.kts").isFile) return dir
            dir = dir.parentFile
            steps++
        }
        throw AssertionError("no settings.gradle.kts above ${System.getProperty("user.dir")}")
    }
}
