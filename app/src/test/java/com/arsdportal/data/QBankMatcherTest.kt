package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QBankMatcherTest {

    private val papers = listOf(
        PaperDetail("2322101101", "Political Theory"),
        PaperDetail("2322101201", "Indian Government and Politics")
    )

    private fun item(title: String, upc: String) =
        QuestionPaperItem(title = title, upc = upc, detailUrl = "https://example.test/$upc")

    @Test
    fun exactCodeMatches() {
        val match = QBankMatcher.match(item("2322101101 Political Theory 2023", "2322101101"), papers)
        assertEquals("2322101101", match?.paperCode)
        assertEquals("Political Theory", match?.paperName)
        assertEquals("2023", match?.year)
    }

    @Test
    fun codeMatchesAcrossFormatting() {
        val match = QBankMatcher.match(item("Political Theory", "2322 1011 01"), papers)
        assertEquals("2322101101", match?.paperCode)
    }

    @Test
    fun shorterCodeWithTheSamePrefixDoesNotMatch() {
        assertNull(QBankMatcher.match(item("Some other paper", "2322109999"), papers))
    }

    @Test
    fun longerCodeThatEndsWithHisDoesNotMatch() {
        assertNull(QBankMatcher.match(item("Some other paper", "992322101101"), papers))
    }

    @Test
    fun nameIsUsedOnlyWhenThePagePrintsNoCode() {
        val match = QBankMatcher.match(item("Political Theory question paper 2022", ""), papers)
        assertEquals("2322101101", match?.paperCode)
        assertNull(QBankMatcher.match(item("Political Theory and Practice 2022", ""), papers))
    }

    @Test
    fun sentenceReadsAsOneLineWithNoCode() {
        val match = QBankMatcher.match(item("2322101101 Political Theory 2023", "2322101101"), papers)
        assertEquals("2023 question paper for Political Theory", QBankMatcher.sentence(item("", ""), match))
        assertEquals(
            "Question paper from the university question bank",
            QBankMatcher.sentence(item("", ""), null)
        )
    }

    @Test
    fun displayTitleDropsTheLeadingCode() {
        assertEquals("Political Theory 2023", QBankMatcher.displayTitle("2322101101 - Political Theory 2023"))
        assertEquals("Question paper", QBankMatcher.displayTitle("2322101101"))
    }
}
