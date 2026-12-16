package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Section claims, proved on invented names in the shapes the sheets print. */
class SectionMarkerTest {

    private fun tokens(name: String) =
        name.uppercase().replace(Regex("[^A-Z0-9]+"), " ").trim().split(' ').filter { it.isNotBlank() }

    @Test
    fun anExplicitMarkerNamesTheSection() {
        assertEquals("A", SectionMarker.fromNameTokens(tokens("B.Sc(H) PH- Sec-A 1st Sem")))
        assertEquals("B", SectionMarker.fromNameTokens(tokens("SECTION-B")))
        assertEquals("B", SectionMarker.fromNameTokens(tokens("SEM 3 SEC B")))
        assertEquals("A", SectionMarker.fromText("Sec-A"))
    }

    @Test
    fun aLetterInsideAWordOrACodeIsNotASection() {
        assertNull(SectionMarker.fromNameTokens(tokens("B.Sc(H)")))
        assertNull(SectionMarker.fromNameTokens(tokens("DSC-B")))
        assertNull(SectionMarker.fromNameTokens(tokens("Physics Hons")))
        assertNull(SectionMarker.fromText("DSC-1-NJ-Th 32"))
    }

    @Test
    fun aTrailingLetterAfterASemesterTokenIsASection() {
        assertEquals("B", SectionMarker.fromNameTokens(tokens("I -B")))
        assertEquals("A", SectionMarker.fromNameTokens(tokens("H 1st Sem A")))
    }

    @Test
    fun aMultiSectionAnnotationClaimsNoSection() {
        val annotation = "(Sec: A-34, B- R-37, C- R-63, D- R- CD5)"
        assertTrue(SectionMarker.isMultiSectionAnnotation(annotation))
        assertNull(SectionMarker.fromText(annotation))
    }

    @Test
    fun oneClassIsNotAMultiSectionAnnotation() {
        assertFalse(SectionMarker.isMultiSectionAnnotation("Sec-A R-T-3"))
        assertFalse(SectionMarker.isMultiSectionAnnotation("UPT I-A R-T-10 DR. SUMIT PRASAR"))
    }
}
