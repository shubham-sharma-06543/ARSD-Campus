package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A paper name reaches the calendar file from a PDF the app did not write. These tests pin the
 * escaping that stops such a name putting its own lines into that file.
 */
class IcsTextTest {

    @Test
    fun anOrdinaryPaperNameIsUnchanged() {
        assertEquals(
            "UNDERSTANDING POLITICAL THEORY Exam",
            IcsText.escape("UNDERSTANDING POLITICAL THEORY Exam")
        )
    }

    @Test
    fun theFormatsOwnCharactersAreEscaped() {
        assertEquals("HINDI OPCHARIK LEKHAN - HINDI\\-B", IcsText.escape("HINDI OPCHARIK LEKHAN - HINDI-B"))
        assertEquals("IDEAS AND INSTITUTIONS\\, PART II", IcsText.escape("IDEAS AND INSTITUTIONS, PART II"))
        assertEquals("A\\; B", IcsText.escape("A; B"))
        assertEquals("back\\\\slash", IcsText.escape("back\\slash"))
    }

    @Test
    fun aLineBreakCannotStartAProperty() {
        val escaped = IcsText.escape("POLITICAL THEORY\r\nBEGIN:VEVENT\nSUMMARY:forged")
        assertFalse(escaped.contains("\n"))
        assertFalse(escaped.contains("\r"))
        assertTrue(escaped.contains("BEGIN:VEVENT"))
        assertEquals(1, escaped.lines().size)
    }

    @Test
    fun controlCharactersAreStripped() {
        val escaped = IcsText.escape("POLI\u0000TICAL\u0007 THEORY\u001B")
        assertEquals("POLITICAL THEORY", escaped)
    }
}
