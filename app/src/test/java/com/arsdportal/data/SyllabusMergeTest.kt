package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Syllabi come from three pages - undergraduate, postgraduate and UGCF - and they share one saved
 * cache. The three are fetched together, so one of them failing is invisible in the combined
 * answer: the other two come back, the read looks successful, and saving it used to drop the failed
 * page's papers out of Study until it answered again.
 *
 * Each page now replaces only its own items, the same rule the notices cache follows.
 */
class SyllabusMergeTest {

    private fun syllabus(page: String, n: Int, title: String = "Paper $n") = SyllabusItem(
        course = page,
        department = "Political Science",
        semester = "I",
        title = title,
        url = "https://arsdcollege.ac.in/syllabus/$page/$n.pdf"
    )

    @Test
    fun aPageThatDidNotAnswerKeepsWhatIsSaved() {
        val cached = listOf(
            syllabus("Undergraduate", 1),
            syllabus("Postgraduate", 2),
            syllabus("UGCF 2022 Syllabus", 3)
        )
        // Only the postgraduate page answered this time.
        val fresh = listOf(syllabus("Postgraduate", 2))
        val merged = mergeSyllabi(fresh, cached)
        assertEquals(3, merged.size)
        assertTrue(
            "the undergraduate page's papers must survive a refresh that never reached it: $merged",
            merged.any { it.course == "Undergraduate" }
        )
        assertTrue(merged.any { it.course == "UGCF 2022 Syllabus" })
    }

    @Test
    fun aPageThatAnsweredReplacesItsOwnItems() {
        val cached = listOf(
            syllabus("Undergraduate", 1, title = "Old title"),
            syllabus("Postgraduate", 2)
        )
        val fresh = listOf(syllabus("Undergraduate", 1, title = "New title"))
        val merged = mergeSyllabi(fresh, cached)
        assertEquals(2, merged.size)
        assertEquals("New title", merged.first { it.course == "Undergraduate" }.title)
        assertTrue(merged.any { it.course == "Postgraduate" })
    }

    @Test
    fun aPageSeenForTheFirstTimeIsAddedWithoutDisturbingTheOthers() {
        val cached = listOf(syllabus("Undergraduate", 1))
        val fresh = listOf(syllabus("UGCF 2022 Syllabus", 3))
        val merged = mergeSyllabi(fresh, cached)
        assertEquals(2, merged.size)
        assertTrue(merged.any { it.course == "Undergraduate" })
        assertTrue(merged.any { it.course == "UGCF 2022 Syllabus" })
    }

    @Test
    fun aPageThatAnsweredWithNothingDoesNotEmptyWhatIsSaved() {
        // A page that parses to no items is treated as not answered, which is the same choice the
        // notices cache makes: an empty answer is not evidence that the page has no papers.
        val cached = listOf(syllabus("Undergraduate", 1), syllabus("Postgraduate", 2))
        val merged = mergeSyllabi(fresh = emptyList(), cached = cached)
        assertEquals(2, merged.size)
    }

    @Test
    fun theSameDocumentIsNotListedTwice() {
        val cached = listOf(syllabus("Undergraduate", 1))
        val fresh = listOf(syllabus("Undergraduate", 1), syllabus("Undergraduate", 2))
        val merged = mergeSyllabi(fresh, cached)
        assertEquals(2, merged.size)
        assertEquals(2, merged.map { it.url }.distinct().size)
    }
}
