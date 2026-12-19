package com.arsdportal.data

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * One rule: a real person's details never enter this repository.
 *
 * The repository is public, so a fixture, a doc or a sample that carries a real phone number, a
 * real email address, a real home address or a real roll number publishes that person to the
 * world. No test needs a real value to prove that a parser reads a field: a made-up value does the
 * same job.
 *
 * The rules are mechanical, so a reviewer never has to judge a line:
 *  - a ten-digit run starting 6, 7, 8 or 9 is shaped like an Indian mobile number;
 *  - an email address outside example.com and example.org is a real address;
 *  - a line naming a street word next to a six-digit PIN that starts with 1-9 is a home address;
 *  - a roll number - NN/NNNNN, an eleven-digit university roll, or an enrolment number - that is
 *    not one of the sample values the fixtures share.
 *
 * It reads every text file in the tree, not only the fixtures: a staff member's number in a table
 * of "Contact Information" is exactly the case the earlier, narrower version of this guard let
 * through, because no field on that line was called "mobile".
 *
 * The exceptions are named here so they cannot quietly spread, and each is a case where the value
 * is not a private person's contact detail:
 *  - a paper code copied from a real DU datesheet is a number, not a phone;
 *  - the developer's own address is allowed only in the files that publish it on purpose, so the
 *    same address pasted into a fixture is still caught;
 *  - GitHub's `users.noreply.github.com` is a machine domain;
 *  - the college's own support page is quoted in full, including the counselling line the college
 *    publishes for students to message, because the app exists to put that line where a student
 *    who cannot read the photographed notice can reach it.
 *
 * A URL is not a mailbox: the user-info part of a URL (`https://example.com@elsewhere/`) is a
 * redirect-spoofing test, so URLs are removed from a line before its addresses are read.
 *
 * A finding names the file, the line and the shape it matched, never the value.
 */
class PersonalDataGuardTest {

    private val indianMobile = Regex("""(?<![0-9])[6-9][0-9]{9}(?![0-9])""")
    private val email = Regex("""(?i)[a-z0-9._%+-]+@[a-z0-9.-]+\.[a-z]{2,}""")
    private val url = Regex("""[a-z][a-z0-9+.-]*://\S+""")
    private val reservedDomain = Regex("""(?i)@example\.(?:com|org)\z""")
    private val machineDomain = Regex("""(?i)@users\.noreply\.github\.com\z""")
    private val streetWord = Regex(
        """(?i)(house no|h\.\s*no|flat|plot|khasra|gali|street|road|colony|nagar|sector|apartment|mohalla|vihar|enclave)"""
    )
    private val realPin = Regex("""(?<![0-9])[1-9][0-9]{5}(?![0-9])""")
    private val collegeRoll = Regex("""(?<![0-9/])[0-9]{2}/[0-9]{4,6}(?![0-9])""")
    private val universityRoll = Regex("""(?<![0-9])2[0-9]{10}(?![0-9])""")
    private val enrolment = Regex("""(?<![0-9A-Z])[0-9]{2}ARS[A-Z]{2,8}[0-9]{4,8}(?![0-9A-Z])""")

    /** Paper codes copied from real datesheets: ten digits, and nobody's phone. */
    private val paperCodes = setOf("6967000027", "6203460016", "6967000014", "6967001014")

    /**
     * The sample series the fixtures share. A roll number outside it is either a real student's or
     * a new sample, and a new sample is added here on purpose so a reviewer sees it.
     */
    private val sampleRolls = setOf(
        "21/99999",
        "24/10001",
        "24/12345",
        "26/60001",
        "26003527001",
        "24ARSDBHPS000101",
        "24ARSDBHPS000104",
        "25ARSDBHPS000104",
        "26ARSDBHPS000101",
        "26ARSDBHPS000901"
    )

    /** Published by the app itself, on purpose, and only in these files. */
    private val publishedOnPurpose = mapOf(
        "shubham.ss06543@gmail.com" to setOf(
            "app/src/main/java/com/arsdportal/data/LegalContent.kt"
        )
    )

    /** The college's own support page, quoted whole: its contact lines are for students. */
    private val publishedByTheCollege = setOf(
        "app/src/main/java/com/arsdportal/data/SupportContent.kt"
    )

    @Test
    fun noFileCarriesARealDetail() {
        val findings = mutableListOf<String>()
        val root = repositoryRoot()
        scannedFiles(root).forEach { file ->
            val shown = file.relativeTo(root).path.replace(File.separatorChar, '/')
            val lines = runCatching { file.readLines() }.getOrNull() ?: return@forEach
            val collegePage = publishedByTheCollege.contains(shown)
            lines.forEachIndexed { index, line ->
                val where = "$shown:${index + 1}"
                if (!collegePage) {
                    indianMobile.findAll(line).forEach { found ->
                        if (found.value !in paperCodes) {
                            findings += "$where holds a ten-digit run shaped like an Indian mobile number"
                        }
                    }
                }
                val withoutUrls = url.replace(line, " ")
                email.findAll(withoutUrls).forEach { found ->
                    val address = found.value.lowercase()
                    val allowed = collegePage ||
                        reservedDomain.containsMatchIn(address) ||
                        machineDomain.containsMatchIn(address) ||
                        publishedOnPurpose[address]?.contains(shown) == true
                    if (!allowed) {
                        findings += "$where holds an email address outside example.com and example.org"
                    }
                }
                if (streetWord.containsMatchIn(line) && realPin.containsMatchIn(line)) {
                    findings += "$where pairs a street word with a real PIN code"
                }
                rollShaped(line).forEach { found ->
                    if (found !in sampleRolls) {
                        findings += "$where holds a roll number outside the sample series"
                    }
                }
            }
        }
        assertTrue(
            "a real person's details in a published file:\n" + findings.joinToString("\n"),
            findings.isEmpty()
        )
    }

    @Test
    fun theGuardRecognisesTheShapesItIsMeantToCatch() {
        val staffRow =
            """<tr><td>Ms. Sample Officer</td><td>Arts</td><td>9812345678 officer@college.example.ac.in</td></tr>"""
        assertTrue(indianMobile.containsMatchIn(staffRow))
        assertTrue(
            email.findAll(staffRow).any { !reservedDomain.containsMatchIn(it.value.lowercase()) }
        )
        val addressLine = "FLAT 4, SAMPLE NAGAR, SOMEWHERE - 123456"
        assertTrue(streetWord.containsMatchIn(addressLine))
        assertTrue(realPin.containsMatchIn(addressLine))
        assertTrue(rollShaped("""<span id="lblcollrollno">27/54321</span>""").isNotEmpty())
        assertTrue(rollShaped("""<span id="lblrollno">27003599999</span>""").isNotEmpty())
        assertTrue(rollShaped("enrolment = \"27ARSDBHPS000777\"").isNotEmpty())
        assertTrue("27/54321" !in sampleRolls)
    }

    @Test
    fun theGuardLeavesTheShapesItIsMeantToAllowAlone() {
        assertTrue(!indianMobile.containsMatchIn("studentMobile = \"0000000000\""))
        assertTrue(!indianMobile.containsMatchIn("examRoll = \"26003527001\""))
        assertTrue(paperCodes.contains("6967000027") && indianMobile.containsMatchIn("6967000027"))
        assertTrue(reservedDomain.containsMatchIn("student@example.com"))
        assertTrue(reservedDomain.containsMatchIn("student@example.org"))
        assertTrue(!realPin.containsMatchIn("FLAT 1, EXAMPLE NAGAR, SAMPLE CITY - 000000"))
        assertTrue(rollShaped("collegeRoll = \"26/60001\"").all { it in sampleRolls })
        assertTrue(email.findAll(url.replace("https://evil.example@arsdcollege.in/login", " ")).none())
    }

    private fun rollShaped(line: String): List<String> =
        collegeRoll.findAll(line).map { it.value }.toList() +
            universityRoll.findAll(line).map { it.value }.toList() +
            enrolment.findAll(line).map { it.value }.toList()

    private fun scannedFiles(root: File): List<File> {
        val files = mutableListOf<File>()
        root.walkTopDown().onEnter { it.name != ".git" && it.name != "build" }.forEach { file ->
            if (!file.isFile) return@forEach
            val path = file.relativeTo(root).path.replace(File.separatorChar, '/')
            if (path == GUARD_PATH) return@forEach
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
        const val GUARD_PATH = "app/src/test/java/com/arsdportal/data/PersonalDataGuardTest.kt"
        val TEXT_FILES = setOf(
            "kt", "kts", "java", "xml", "json", "md", "txt", "html", "csv", "yml", "yaml", "py",
            "properties", "pro", "example", "sh"
        )
    }
}
