package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The near-name rung of the ladder: one mistyped word in an otherwise identical name. */
class NearNameTest {

    private val papers = listOf(
        RegisteredPaper("1", "Ideas and Institutions in Indian Political Thought"),
        RegisteredPaper("2", "Understanding Political Theory")
    )

    private fun name(cell: String): String? =
        (TimetableMatcher.resolve("$cell I-A R-T-1", "", papers) as? TimetableMatch.Resolved)?.paper?.name

    @Test
    fun aOneWordTypoInALongNameResolves() {
        assertEquals(
            "Ideas and Institutions in Indian Political Thought",
            name("IDEAS AND INSTITUTAION IN INDIAN POLITICAL THOUGHT")
        )
    }

    @Test
    fun aDifferentPaperThatSharesItsFirstWordDoesNot() {
        // Three words, one shared. "Intenational Relations" is not Political Theory.
        assertNull(name("UNDERSTANDING INTENATIONAL RELATIONS"))
        assertNull(name("UNDERSTANDING INTERNATIONAL RELATIONS"))
    }

    @Test
    fun aHeaderOrLabelIsNeverAClass() {
        assertNull(name("COMMERCE"))
        assertNull(name("HINDI"))
    }

    @Test
    fun twoPapersDifferingOnlyByATrailingNumeralStayApart() {
        val two = listOf(
            RegisteredPaper("20", "Political Theory I"),
            RegisteredPaper("21", "Political Theory II")
        )
        assertEquals("political theory i", TimetableMatcher.nameKey("Political Theory I"))
        assertEquals("political theory ii", TimetableMatcher.nameKey("Political Theory II"))
        assertEquals(
            "Political Theory II",
            (TimetableMatcher.resolve("Political Theory II", "", two) as? TimetableMatch.Resolved)?.paper?.name
        )
    }
}
