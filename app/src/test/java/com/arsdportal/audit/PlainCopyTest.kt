package com.arsdportal.audit

import com.arsdportal.core.CertificateProblemException
import com.arsdportal.core.DocumentTooLargeException
import com.arsdportal.core.LoginFailedException
import com.arsdportal.core.NetworkUnavailableException
import com.arsdportal.core.PlainLanguage
import com.arsdportal.core.PortalUnavailableException
import com.arsdportal.core.SessionExpiredException
import com.arsdportal.data.UpdateWords
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The app's words, checked as words.
 *
 * Shubham's rule for this app is easy English: a first-year student who has never used a college
 * portal has to understand a line on the first read. The words that break that rule are the ones
 * that leak out of the code - sync, session, cache, fetch, certificate - because whoever writes
 * them knows what they mean.
 *
 * This test reads the copy the app can put in front of a student: every string and plural in the
 * resource files, every sentence the update flow holds, every sentence a failure turns into, and
 * the string literals in the screens that draw text. It fails if a banned word appears in any of
 * them.
 *
 * Two things are deliberately not banned. "Portal" is the thing this app is for, and a sentence
 * that explains the portal needs the word. Words the student already meets on the phone itself -
 * Android, PDF, Wi-Fi, PIN - are not computer words to them.
 *
 * What the scan skips, and why:
 *  - `${...}` inside a literal is code, not words. It is removed before the check, so a template
 *    like "N pages" is checked as "N pages" and the field name inside it is not read as copy.
 *  - Diagnostics deliberately speaks to whoever reads a crash record, so that screen is not copy.
 *  - A literal that is a WebView flag rather than a sentence is listed in [notCopy] by its exact
 *    text. That list is for code, never for a sentence a student reads.
 */
class PlainCopyTest {

    /**
     * Words a student has no use for. The list is the one the copy was swept against: any one of
     * them on a screen is a bug, whatever the sentence around it is trying to explain.
     */
    private val technical = listOf(
        "sync",
        "synced",
        "syncing",
        "cache",
        "cached",
        "token",
        "server",
        "request",
        "requests",
        "parse",
        "parsed",
        "fetch",
        "fetched",
        "fetching",
        "endpoint",
        "api",
        "session",
        "sessions",
        "certificate",
        "credential",
        "credentials",
        "redirect",
        "redirects",
        "decode",
        "decoded",
        "corrupt",
        "corrupted",
        "workbook",
        "payload",
        "json",
        "http",
        "exception",
        "backend",
        "database"
    )

    private val banned = Regex("\\b(" + technical.joinToString("|") + ")\\b", RegexOption.IGNORE_CASE)

    /** Exact literals that are not sentences. Code, not copy. */
    private val notCopy = setOf(
        "Required for API 21-23 WebView compatibility",
        "Required for API 21-22 WebView compatibility"
    )

    /** Files whose literals are all drawn on a screen, or turned into a notification. */
    private val copySources = setOf(
        "AppViewModel.kt",
        "MainActivity.kt",
        "core/PlainLanguage.kt",
        "data/UpdateWords.kt",
        "data/SyncStatusText.kt",
        "data/PublicLoadNotice.kt",
        "data/RecordChanges.kt",
        "data/PdfExporter.kt",
        "notifications/ArsdAlerts.kt",
        "notifications/ChannelPush.kt"
    )

    private fun repoRoot(): File {
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null) {
            if (File(dir, "settings.gradle.kts").isFile) return dir
            dir = dir.parentFile
        }
        throw AssertionError("no settings.gradle.kts above ${System.getProperty("user.dir")}")
    }

    private fun unescape(text: String): String = text
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")

    /** Every string and plural the resource files hold, with the key it is filed under. */
    private fun resourceCopy(): List<Pair<String, String>> {
        val root = repoRoot()
        val out = ArrayList<Pair<String, String>>()
        val string = Regex("<string name=\"([^\"]+)\">(.*?)</string>", RegexOption.DOT_MATCHES_ALL)
        val plural = Regex("<plurals name=\"([^\"]+)\">(.*?)</plurals>", RegexOption.DOT_MATCHES_ALL)
        val item = Regex("<item quantity=\"[^\"]+\">(.*?)</item>", RegexOption.DOT_MATCHES_ALL)
        for (path in listOf("app/src/main/res/values/strings.xml", "app/src/main/res/values/plurals.xml")) {
            val file = File(root, path)
            assertTrue("the resource file is missing at ${file.absolutePath}", file.isFile)
            val text = file.readText()
            string.findAll(text).forEach { out.add("$path#${it.groupValues[1]}" to unescape(it.groupValues[2])) }
            plural.findAll(text).forEach { block ->
                item.findAll(block.groupValues[2]).forEach { line ->
                    out.add("$path#${block.groupValues[1]}" to unescape(line.groupValues[1]))
                }
            }
        }
        return out
    }

    /** Every sentence the update flow can say, taken from the object itself. */
    private fun updateCopy(): List<Pair<String, String>> {
        val fields = UpdateWords::class.java.declaredFields
            .filter { it.type == String::class.java }
            .mapNotNull { field ->
                runCatching {
                    field.isAccessible = true
                    field.get(UpdateWords) as? String
                }.getOrNull()
            }
        val built = listOf(
            UpdateWords.progress(0),
            UpdateWords.progress(40),
            UpdateWords.progress(100),
            UpdateWords.notEnoughSpace("18.4 MB", "3.1 MB"),
            UpdateWords.stoppedPartWay("4.2 MB", "12.3 MB"),
            UpdateWords.stoppedPartWay("", "12.3 MB"),
            UpdateWords.finished("2.6.0"),
            UpdateWords.finished("")
        )
        return (fields + built).map { "UpdateWords" to it }
    }

    /** Every sentence a failure turns into, including the one for a failure with no words. */
    private fun failureCopy(): List<Pair<String, String>> {
        val sentences = ArrayList<String>()
        sentences.add(PlainLanguage.NO_CONNECTION)
        sentences.add(PlainLanguage.SOMETHING_WENT_WRONG)
        sentences.add(PlainLanguage.PDF_NOT_WRITTEN)
        sentences.add(PlainLanguage.FILE_NOT_SAVED)
        for (code in listOf(0, 400, 401, 403, 404, 429, 500, 503, 999)) {
            sentences.add(PlainLanguage.portalUnavailable(code))
            sentences.add(PlainLanguage.forFailure(PortalUnavailableException("x", code, "")))
        }
        sentences.add(PlainLanguage.forFailure(NetworkUnavailableException("x")))
        sentences.add(PlainLanguage.forFailure(CertificateProblemException("x")))
        sentences.add(PlainLanguage.forFailure(SessionExpiredException()))
        sentences.add(PlainLanguage.forFailure(LoginFailedException("x")))
        sentences.add(PlainLanguage.forFailure(DocumentTooLargeException(1, "x")))
        sentences.add(PlainLanguage.forFailure(IllegalStateException("x")))
        return sentences.map { "PlainLanguage" to it }
    }

    /**
     * The string literals in the screens and the other copy files, with `file:line` so a failure
     * says where to look. Interpolation is code and is removed first.
     */
    private fun kotlinCopy(): List<Pair<String, String>> {
        val main = File(repoRoot(), "app/src/main/java/com/arsdportal")
        assertTrue("the source tree is missing at ${main.absolutePath}", main.isDirectory)
        val interpolation = Regex("\\$\\{[^}]*\\}")
        val literal = Regex("\"((?:[^\"\\\\]|\\\\.)*)\"")
        val out = ArrayList<Pair<String, String>>()
        for (file in main.walkTopDown()) {
            if (!file.isFile || file.extension != "kt") continue
            val relative = file.relativeTo(main).invariantSeparatorsPath
            val scanned = relative.contains("/ui/") || relative.startsWith("widget/") ||
                copySources.contains(relative)
            if (!scanned) continue
            // Diagnostics speaks to whoever reads a crash record, not to a student.
            if (relative.endsWith("DiagnosticsSection.kt")) continue
            for ((index, line) in file.readLines().withIndex()) {
                val trimmed = line.trim()
                if (trimmed.startsWith("*") || trimmed.startsWith("//") || trimmed.startsWith("/*")) {
                    continue
                }
                for (match in literal.findAll(line)) {
                    val text = interpolation.replace(match.groupValues[1], " ").trim()
                    if (text.length < 4 || !text.contains(' ')) continue
                    if (notCopy.contains(text)) continue
                    out.add("$relative:${index + 1}" to text)
                }
            }
        }
        return out
    }

    @Test
    fun noUserFacingLineUsesAWordFromTheCode() {
        val all = resourceCopy() + updateCopy() + failureCopy() + kotlinCopy()
        // A scan that quietly stops finding anything would pass every time.
        assertTrue("nothing was collected to check", all.size > 250)
        val found = all.filter { (_, text) -> banned.containsMatchIn(text) }
        assertTrue(
            "these lines say a word a student has no use for:\n" +
                found.joinToString("\n") { (where, text) ->
                    val words = banned.findAll(text).map { it.value }.toSet().joinToString(", ")
                    "  $where  [$words]  $text"
                },
            found.isEmpty()
        )
    }

    @Test
    fun theCheckItselfCatchesTheWordsItWasBuiltFor() {
        // The list is only worth having if it fails on the sentences it was written for, and if it
        // still lets a plain sentence through.
        assertTrue(banned.containsMatchIn("Your record is synced to this phone."))
        assertTrue(banned.containsMatchIn("The portal session ended."))
        assertTrue(banned.containsMatchIn("Could not fetch the page."))
        assertTrue(!banned.containsMatchIn("Pull down to read your record from the college portal."))
    }
}
