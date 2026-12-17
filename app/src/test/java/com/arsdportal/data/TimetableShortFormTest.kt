package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The short forms derived from a paper's own name, proved on invented papers rather than the
 * student's, so the rule is general and not fitted to one department.
 */
class TimetableShortFormTest {

    private fun name(text: String, papers: List<RegisteredPaper>): String? =
        (TimetableMatcher.resolve(text, "", papers) as? TimetableMatch.Resolved)?.paper?.name

    @Test
    fun aThreeWordNameGivesThreeLetters() {
        val papers = listOf(RegisteredPaper("1", "Understanding Political Theory"))
        // The three letters the sheet prints are one of the derived forms, not a coincidence.
        assertEquals(
            listOf("UPT", "UPT", "UNPOTH", "UND").toSet(),
            TimetableMatcher.shortForms("Understanding Political Theory")
        )
        assertEquals("Understanding Political Theory", name("UPT I-A R-T-10 DR. SUMIT PRASAR", papers))
    }

    @Test
    fun stopWordsDropOutAndFiveLettersRemain() {
        val papers = listOf(RegisteredPaper("2", "Ideas and Institutions in Indian Political Thought"))
        assertEquals(
            "Ideas and Institutions in Indian Political Thought",
            name("IIIPT", papers)
        )
        // The form is IIIPT, so the cell has to carry it or a truncation of it.
        assertEquals(
            "Ideas and Institutions in Indian Political Thought",
            name("IIIPT I-A R-T-3", papers)
        )
    }

    @Test
    fun twoPapersProducingTheSameShortFormResolveNothing() {
        val papers = listOf(
            RegisteredPaper("3", "Political Theory"),
            RegisteredPaper("4", "Public Theory")
        )
        // Both derive PT, so the sheet's PT names neither of them for certain.
        assertNull(name("PT I-A R-T-1", papers))
    }

    @Test
    fun aCategoryCodeIsNotAPaperShortForm() {
        val papers = listOf(RegisteredPaper("5", "Generic Elective Studies"))
        assertNull(name("GE", papers))
        assertNull(name("DSC-1-NJ-Th 32", papers))
        assertNull(name("SEC A", papers))
    }

    @Test
    fun aTruncationOfTheFormIsNotTheForm() {
        val papers = listOf(RegisteredPaper("6", "Colonialism and Nationalism in India"))
        // CNI is the derived form and names the one paper.
        assertEquals("Colonialism and Nationalism in India", name("CNI I-A", papers))
        // "CN" is a truncation of it and names nothing. Measured over the college's sixteen real
        // workbooks, no cell prints a truncation of a paper's short form: the only strict prefixes
        // in the whole set are teacher initials and room codes ("NM" before "NM1", "RS" before
        // "RSM"), which are not papers at all. So the strict rule costs no real class, and a
        // prefix rule would only buy noise.
        assertNull(name("CN", papers))
    }

    @Test
    fun aTwoLetterFormDoesNotClaimALongerToken() {
        val papers = listOf(RegisteredPaper("7", "Political Theory"))
        // "Political Theory" derives PT. A cell token that merely begins with PT is not that paper.
        assertNull(name("PTCD III-A Tutorial R-T-3", papers))
        assertEquals("Political Theory", name("PT I-A R-T-1", papers))
    }

    @Test
    fun theSheetMayPrintMoreThanTheForm() {
        val papers = listOf(RegisteredPaper("8", "Modern Indian Political Thought"))
        assertEquals("Modern Indian Political Thought", name("MIPT V-A R-T-3 Tutorial Dr. Bhawna", papers))
    }

    @Test
    fun aPeriodNumeralIsNotAShortForm() {
        val papers = listOf(RegisteredPaper("9", "Ideas and Institutions in Indian Political Thought"))
        // "III" is the third period of the day, not the paper whose form starts with those letters.
        assertNull(name("III", papers))
        assertNull(name("VII", papers))
    }

    @Test
    fun aCourseWordOrCategoryCodeNeverNamesAPaper() {
        val papers = listOf(
            RegisteredPaper("10", "Communication in Everyday Life"),
            RegisteredPaper("11", "Generic Elective Studies"),
            RegisteredPaper("12", "Economics of Everything")
        )
        // COM, GE and ECO all fit a derived form by their letters, and none of them is a paper.
        assertNull(name("COM", papers))
        assertNull(name("GE", papers))
        assertNull(name("ECO", papers))
        assertNull(name("BCOM I-A", papers))
    }
}
