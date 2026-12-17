package com.arsdportal.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * The Hindi file has to stay whole.
 *
 * A phone set to Hindi reads every string from values-hi. A string that exists in English and not
 * there falls back to English, one line at a time, so the app reads half Hindi and half English,
 * which is worse than reading English all the way through. It happened once: the Hindi file covered
 * 59 of 217 strings, and nothing failed. This test is what makes that impossible now, and it fails
 * with the names of the strings that are missing rather than a count.
 *
 * It reads the two files as files, not as compiled resources, so it runs without a phone and can
 * name the exact keys a person has to write.
 */
class HindiCoverageTest {

    /**
     * Strings that stay in English on purpose, with the reason. Anything else must be translated.
     *
     * Adding a name here is the only way to keep a string English, and the reason has to be one a
     * reader would accept, not "not done yet".
     */
    private val keptInEnglish = mapOf(
        "app_name" to "the app's own name, which is a brand and reads the same in both languages",
        "notices_source_arsd" to "the college's own name, which a student reads on the notice itself",
        "notices_source_du" to "the name the college gives that source, quoted as it is written"
    )

    private fun resourceFile(path: String): File {
        val candidates = listOf(
            File("src/main/res/$path"),
            File("app/src/main/res/$path"),
            File("../app/src/main/res/$path")
        )
        return candidates.firstOrNull { it.exists() }
            ?: throw AssertionError("resource file $path not found from ${File(".").absolutePath}")
    }

    private data class Entry(val name: String, val value: String)

    private fun readStrings(path: String): List<Entry> {
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(resourceFile(path))
        val nodes = document.getElementsByTagName("string")
        val out = ArrayList<Entry>(nodes.length)
        for (i in 0 until nodes.length) {
            val element = nodes.item(i) as Element
            out += Entry(element.getAttribute("name"), element.textContent)
        }
        return out
    }

    private fun readPlurals(path: String): Map<String, Map<String, String>> {
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(resourceFile(path))
        val nodes = document.getElementsByTagName("plurals")
        val out = LinkedHashMap<String, Map<String, String>>()
        for (i in 0 until nodes.length) {
            val plural = nodes.item(i) as Element
            val items = plural.getElementsByTagName("item")
            val forms = LinkedHashMap<String, String>()
            for (j in 0 until items.length) {
                val item = items.item(j) as Element
                forms[item.getAttribute("quantity")] = item.textContent
            }
            out[plural.getAttribute("name")] = forms
        }
        return out
    }

    /**
     * The placeholders a string formats with: %1$s, %2$d. Sorted, because the order they appear in
     * is the translator's to choose: Hindi puts the number after the percentage in "%2$s%% तक
     * पहुँचने के लिए अगली %1$d क्लास", and a positional argument is filled by its number, not its
     * position.
     */
    private fun placeholders(value: String): List<String> =
        Regex("%\\d+\\$[a-zA-Z]").findAll(value).map { it.value }.sorted().toList()

    @Test
    fun everyEnglishStringHasAHindiOne() {
        val english = readStrings("values/strings.xml")
        val hindi = readStrings("values-hi/strings.xml").associateBy { it.name }
        val missing = english.map { it.name }.filter { it !in hindi }
        assertTrue(
            "these strings have no Hindi: ${missing.joinToString(", ")}. " +
                "Either translate them in values-hi/strings.xml or list them in keptInEnglish with a reason.",
            missing.isEmpty()
        )
    }

    @Test
    fun theHindiFileHasNothingTheEnglishFileDoesNot() {
        val english = readStrings("values/strings.xml").map { it.name }.toSet()
        val orphans = readStrings("values-hi/strings.xml").map { it.name }.filter { it !in english }
        assertTrue(
            "values-hi/strings.xml has strings that are not in the English file: ${orphans.joinToString(", ")}. " +
                "A key that was renamed or removed in English leaves this one behind, and nothing reads it.",
            orphans.isEmpty()
        )
    }

    @Test
    fun everyHindiStringFormatsTheSameWayAsItsEnglish() {
        val english = readStrings("values/strings.xml").associateBy { it.name }
        val wrong = readStrings("values-hi/strings.xml").mapNotNull { entry ->
            val source = english[entry.name] ?: return@mapNotNull null
            val wanted = placeholders(source.value)
            val got = placeholders(entry.value)
            if (wanted == got) null else "${entry.name}: English has $wanted, Hindi has $got"
        }
        assertTrue(
            "these Hindi strings would crash or print the wrong value, because their placeholders " +
                "do not match the English ones: ${wrong.joinToString("; ")}",
            wrong.isEmpty()
        )
    }

    @Test
    fun everyHindiStringIsActuallyHindi() {
        val english = readStrings("values/strings.xml").associateBy { it.name }
        val copied = readStrings("values-hi/strings.xml").mapNotNull { entry ->
            val source = english[entry.name] ?: return@mapNotNull null
            val same = entry.value.trim() == source.value.trim()
            if (same && entry.name !in keptInEnglish) entry.name else null
        }
        assertTrue(
            "these Hindi strings are still the English words, so a Hindi phone would show English: " +
                copied.joinToString(", "),
            copied.isEmpty()
        )
    }

    @Test
    fun everyEnglishPluralHasBothHindiForms() {
        val english = readPlurals("values/plurals.xml")
        val hindi = readPlurals("values-hi/plurals.xml")
        val missing = ArrayList<String>()
        val wrongPlaceholders = ArrayList<String>()
        english.forEach { (name, forms) ->
            val translated = hindi[name]
            if (translated == null) {
                missing += name
                return@forEach
            }
            forms.keys.forEach { quantity ->
                val value = translated[quantity]
                if (value == null) {
                    missing += "$name ($quantity)"
                } else {
                    val wanted = placeholders(forms.getValue(quantity))
                    val got = placeholders(value)
                    if (wanted != got) wrongPlaceholders += "$name ($quantity): English $wanted, Hindi $got"
                }
            }
        }
        assertTrue(
            "these plurals have no Hindi: ${missing.joinToString(", ")}. A count in Hindi then reads " +
                "English, and the number and the word disagree.",
            missing.isEmpty()
        )
        assertTrue(
            "these Hindi plurals use different placeholders from the English: $wrongPlaceholders",
            wrongPlaceholders.isEmpty()
        )
    }

    @Test
    fun theKeptInEnglishListOnlyNamesStringsThatExist() {
        val english = readStrings("values/strings.xml").map { it.name }.toSet()
        val stale = keptInEnglish.keys.filter { it !in english }
        assertEquals(
            "keptInEnglish names strings that no longer exist: ${stale.joinToString(", ")}",
            emptyList<String>(),
            stale
        )
    }
}
