package com.arsdportal.data

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * One rule: a real person's contact details never enter this repository.
 *
 * The repository is public, so a fixture, a doc or a sample that carries a real phone number, a
 * real email address or a real home address publishes that person to the world. No test needs a
 * real value to prove that a parser reads a field: a made-up value does the same job.
 *
 * The rule is mechanical, so a reviewer never has to judge a line:
 *  - a ten-digit run starting with 6, 7, 8 or 9 is shaped like an Indian mobile number;
 *  - an email address on any domain other than example.com or example.org is a real address;
 *  - a line naming a street word next to a six-digit PIN that starts with 1-9 is a home address.
 *
 * It applies to every text file in the tree - tests, main sources, docs, scripts and config - not
 * only to fixtures and not only when a line happens to say "mobile". A staff member's number in a
 * table of "Contact Information" is exactly the case an earlier version of this guard let through.
 *
 * The exceptions are named here so they cannot quietly spread, and each is a case where the value
 * is not a person's contact detail: addresses on example.com or example.org, GitHub's own
 * `users.noreply.github.com` machine domain, `app/google-services.json` (which Firebase generates,
 * and whose numbers are project ids rather than phones), and the developer's own address, which is
 * allowed only in the two files that publish it on purpose - so the same address pasted into a
 * fixture is still caught.
 *
 * A finding names the file, the line and the shape it matched, never the value.
 */
class PersonalDataGuardTest {

    private val indianMobile = Regex("""(?<![0-9])[6-9][0-9]{9}(?![0-9])""")
    private val email = Regex("""(?i)[a-z0-9._%+-]+@[a-z0-9.-]+\.[a-z]{2,}""")
    private val reservedDomain = Regex("""(?i)@example\.(?:com|org)\z""")
    private val machineDomain = Regex("""(?i)@users\.noreply\.github\.com\z""")
    private val streetWord = Regex(
        """(?i)(house no|h\.\s*no|flat|plot|khasra|gali|street|road|colony|nagar|sector|apartment|mohalla|vihar|enclave)"""
    )
    private val realPin = Regex("""(?<![0-9])[1-9][0-9]{5}(?![0-9])""")

    /** Published by the app itself, on purpose, and only in these files. */
    private val publishedOnPurpose = mapOf(
        "shubham.ss06543@gmail.com" to setOf(
            "app/src/main/java/com/arsdportal/data/LegalContent.kt",
            "app/src/main/java/com/arsdportal/ui/profile/ConnectScreen.kt"
        )
    )

    /** Generated, not written by hand. */
    private val generated = setOf("app/google-services.json")

    @Test
    fun noFileCarriesARealContactDetail() {
        val findings = mutableListOf<String>()
        val root = repositoryRoot()
        scannedFiles(root).forEach { file ->
            val shown = file.relativeTo(root).path.replace(File.separatorChar, '/')
            val lines = runCatching { file.readLines() }.getOrNull() ?: return@forEach
            lines.forEachIndexed { index, line ->
                val where = "$shown:${index + 1}"
                if (indianMobile.containsMatchIn(line)) {
                    findings += "$where holds a ten-digit run shaped like an Indian mobile number"
                }
                email.findAll(line).forEach { found ->
                    val address = found.value.lowercase()
                    val allowed = reservedDomain.containsMatchIn(address) ||
                        machineDomain.containsMatchIn(address) ||
                        publishedOnPurpose[address]?.contains(shown) == true
                    if (!allowed) {
                        findings += "$where holds an email address outside example.com and example.org"
                    }
                }
                if (streetWord.containsMatchIn(line) && realPin.containsMatchIn(line)) {
                    findings += "$where pairs a street word with a real PIN code"
                }
            }
        }
        assertTrue(
            "a real person's contact details in a published file:\n" + findings.joinToString("\n"),
            findings.isEmpty()
        )
    }

    @Test
    fun theGuardRecognisesTheShapesItIsMeantToCatch() {
        val staffRow = """<tr><td>Ms. Sample Officer</td><td>Arts</td><td>9812345678 officer@college.example.ac.in</td></tr>"""
        assertTrue(indianMobile.containsMatchIn(staffRow))
        assertTrue(
            email.findAll(staffRow).any { !reservedDomain.containsMatchIn(it.value.lowercase()) }
        )
        assertTrue(streetWord.containsMatchIn("FLAT 4, SAMPLE NAGAR, SOMEWHERE - 123456"))
        assertTrue(realPin.containsMatchIn("FLAT 4, SAMPLE NAGAR, SOMEWHERE - 123456"))
    }

    @Test
    fun theGuardLeavesTheShapesItIsMeantToAllowAlone() {
        assertTrue(!indianMobile.containsMatchIn("studentMobile = \"0000000000\""))
        assertTrue(!indianMobile.containsMatchIn("examRoll = \"26003527001\""))
        assertTrue(reservedDomain.containsMatchIn("student@example.com"))
        assertTrue(reservedDomain.containsMatchIn("student@example.org"))
        assertTrue(!realPin.containsMatchIn("FLAT 1, EXAMPLE NAGAR, SAMPLE CITY - 000000"))
    }

    private fun scannedFiles(root: File): List<File> {
        val files = mutableListOf<File>()
        root.walkTopDown().onEnter { it.name != ".git" && it.name != "build" }.forEach { file ->
            if (!file.isFile) return@forEach
            val path = file.relativeTo(root).path.replace(File.separatorChar, '/')
            if (path == "app/src/test/java/com/arsdportal/data/PersonalDataGuardTest.kt") return@forEach
            if (path in generated) return@forEach
            if (file.extension.lowercase() !in TEXT_FILES) return@forEach
            if (file.length() < 2_000_000) files += file
        }
        return files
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

    private companion object {
        val TEXT_FILES = setOf(
            "kt", "kts", "java", "xml", "json", "md", "txt", "html", "csv", "yml", "yaml", "py",
            "properties", "pro", "example", "sh"
        )
    }
}
