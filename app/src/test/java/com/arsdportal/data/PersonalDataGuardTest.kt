package com.arsdportal.data

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Keeps a real person's details out of the sources this repository publishes. The repository is
 * public, so a fixture that carries a real mobile number, a personal email address or a home
 * address publishes that person's details to the world, and no test needs real data to prove that
 * a parser reads a field: a made-up value does the same job.
 *
 * The rules are narrow on purpose, so ordinary test data keeps passing:
 *  - a field whose name says mobile, holding ten digits that start with 6 to 9;
 *  - an email address on a consumer mail domain rather than on example.com;
 *  - an address line that pairs a street word with a real six-digit PIN code.
 *
 * A finding prints the file and line and what shape it matched, never the value itself.
 */
class PersonalDataGuardTest {

    private val mobileField = Regex("""(?i)(mobile|mobileno)""")
    private val indianMobile = Regex("""(?<![0-9])[6-9][0-9]{9}(?![0-9])""")
    private val consumerMail = Regex(
        """(?i)[a-z0-9._%+-]+@(?:gmail|googlemail|yahoo|ymail|outlook|hotmail|live|rediffmail|icloud|proton|protonmail|zoho)\.[a-z.]{2,6}"""
    )
    private val streetWord = Regex(
        """(?i)(house no|h\.\s*no|flat|plot|khasra|gali|street|road|colony|nagar|sector|apartment|mohalla|vihar|enclave)"""
    )
    private val realPin = Regex("""(?<![0-9])[1-9][0-9]{5}(?![0-9])""")

    @Test
    fun noSourceFileCarriesRealPersonalData() {
        val findings = mutableListOf<String>()
        scannedFiles().forEach { file ->
            file.readLines().forEachIndexed { index, line ->
                val where = "${file.path.substringAfter("ARSD-Campus/")}:${index + 1}"
                if (mobileField.containsMatchIn(line) && indianMobile.containsMatchIn(line)) {
                    findings += "$where holds a number shaped like a real Indian mobile number"
                }
                if (consumerMail.containsMatchIn(line)) {
                    findings += "$where holds an email address on a consumer mail domain"
                }
                if (streetWord.containsMatchIn(line) && realPin.containsMatchIn(line)) {
                    findings += "$where looks like a street address with a real PIN code"
                }
            }
        }
        assertTrue(
            "real personal data in the published sources:\n" + findings.joinToString("\n"),
            findings.isEmpty()
        )
    }

    @Test
    fun theGuardRecognisesTheShapesItIsMeantToCatch() {
        val mobileLine = "studentMobile = \"9876543210\""
        assertTrue(mobileField.containsMatchIn(mobileLine) && indianMobile.containsMatchIn(mobileLine))
        assertTrue(consumerMail.containsMatchIn("some.student@gmail.com"))
        val addressLine = "FLAT 4, SAMPLE NAGAR, SOMEWHERE - 123456"
        assertTrue(streetWord.containsMatchIn(addressLine) && realPin.containsMatchIn(addressLine))
        assertTrue(!indianMobile.containsMatchIn("studentMobile = \"0000000000\""))
    }

    private fun scannedFiles(): List<File> {
        val root = repositoryRoot()
        val files = mutableListOf<File>()
        root.walkTopDown().onEnter { it.name != ".git" && it.name != "build" }.forEach { file ->
            if (!file.isFile) return@forEach
            val path = file.path.replace(File.separatorChar, '/')
            if (file.name == "PersonalDataGuardTest.kt") return@forEach
            if (file.extension !in setOf("kt", "kts", "java", "xml", "json", "md", "txt", "html", "csv", "yml", "yaml")) {
                return@forEach
            }
            val isSource = path.contains("/src/test/") || path.contains("/src/androidTest/")
            val isDoc = path.contains("/docs/")
            if ((isSource || isDoc) && file.length() < 2_000_000) files += file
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
}
