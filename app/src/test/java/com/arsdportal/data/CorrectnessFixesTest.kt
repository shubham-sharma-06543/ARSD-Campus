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
    fun thePrivacyPolicyNamesDestinationsPlainlyWithoutLeakingSourcePaths() {
        val policy = LegalContent.privacyPolicy
        assertTrue("the notification server's address is missing", policy.contains("divyaability.org"))
        assertTrue("college hosts are missing", policy.contains("arsdcollege.in"))
        assertTrue("university host is missing", policy.contains("du.ac.in"))
        assertFalse(
            "privacy policy should use plain student language instead of internal code paths",
            Regex("""app/src/main/java/|\.kt\b|build\.gradle""").containsMatchIn(policy)
        )
    }

    @Test
    fun supplementaryLegalSectionsExistAndCarryRealContent() {
        assertTrue(LegalContent.grievanceAndContact.contains(LegalContent.DEVELOPER_ADDRESS))
        assertTrue(LegalContent.thirdPartyServices.contains("divyaability.org"))
        assertTrue(LegalContent.accessibilityStatement.contains("TalkBack"))
        assertTrue(LegalContent.copyrightAndTrademark.contains("Shubham Sharma"))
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
