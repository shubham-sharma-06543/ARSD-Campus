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
        // A hyphen is not one of the format's own characters. RFC 5545 section 3.3.11 escapes the
        // backslash, the semicolon, the comma and the line break, and nothing else, so "HINDI-B"
        // stays "HINDI-B". Escaping it here put a backslash in front of a paper name in the file a
        // student sends to someone else, and some clients show it.
        assertEquals("HINDI OPCHARIK LEKHAN - HINDI-B", IcsText.escape("HINDI OPCHARIK LEKHAN - HINDI-B"))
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
