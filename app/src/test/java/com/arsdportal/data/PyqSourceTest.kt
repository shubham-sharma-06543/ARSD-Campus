package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PyqSourceTest {

    @Test
    fun fileNameCarriesPaperAndSemester() {
        val paper = PyqSource.parseFileName(
            "B.A._H_Political_Science_-_Colonialism_and_Nationalism_in_India_Semester__1st.pdf"
        )
        assertEquals("Colonialism and Nationalism in India", paper?.title)
        assertEquals(1, paper?.semester)
    }

    @Test
    fun coursesAreReadFromTheCards() {
        val html = """
            <html><body>
              <div class="card"><div class="body">
                <h3>POLITICAL SCIENCE (2025-2026) I,III,V,VII</h3>
                <a href="/question-paper/2025-2026-question-papers/semester-iiiivvii-2025-2026/political-science-2025-2026-iiiivvii/" class="card-link">Get More info</a>
              </div></div>
              <div class="card"><div class="body">
                <h3>B COM H (2025-2026) I,III,V,VII</h3>
                <a href="/question-paper/2025-2026-question-papers/semester-iiiivvii-2025-2026/b-com-h-2025-2026-iiiivvii/" class="card-link">Get More info</a>
              </div></div>
            </body></html>
        """.trimIndent()
        val courses = PyqSource.parseCourses(html, PyqSource.INDEX_URL)
        assertEquals(2, courses.size)
        assertTrue(courses[0].label.startsWith("POLITICAL SCIENCE"))
        assertTrue(courses[0].url.startsWith("https://library.ramanujancollege.ac.in/"))
    }

    @Test
    fun papersAreReadFromTheCoursePage() {
        val html = """
            <html><body>
              <a href="/media/question_papers/x/B.A._H_Political_Science_-_Colonialism_and_Nationalism_in_India_Semester__1st.pdf">Download</a>
              <a href="/media/question_papers/x/B.A._H_Political_Science_-_Contemporary_Debates_in_Indian_Politics_Semester__7th.pdf">Download</a>
            </body></html>
        """.trimIndent()
        val papers = PyqSource.parsePapers(html, "https://library.ramanujancollege.ac.in/question-paper/x/")
        assertEquals(2, papers.size)
        assertEquals(1, papers[0].semester)
        assertTrue(papers[0].pdfUrl.endsWith(".pdf"))
    }

    @Test
    fun matchingUsesPaperNameAndSemesterAndDropsTheRest() {
        val papers = listOf(
            PyqSource.Paper("Colonialism and Nationalism in India", 1, "u1", "f1"),
            PyqSource.Paper("Contemporary Debates in Indian Politics", 7, "u2", "f2")
        )
        val matched = PyqSource.matchStudent(
            papers,
            listOf("COLONIALISM AND NATIONALISM IN INDIA"),
            semester = 1
        )
        assertEquals(1, matched.size)
        assertEquals("u1", matched[0].pdfUrl)
    }

    @Test
    fun aPortalMisspellingStillMatchesTheSamePaper() {
        val papers = listOf(
            PyqSource.Paper("Ideas and Institutions in Indian Political Thought", 1, "u1", "f1")
        )
        val matched = PyqSource.matchStudent(
            papers,
            // The portal prints INSTITUTAION.
            listOf("IDEAS AND INSTITUTAION IN INDIAN POLITICAL THOUGHT"),
            semester = 1
        )
        assertEquals(1, matched.size)
    }

    @Test
    fun aDifferentPaperInTheSameSemesterIsNotHis() {
        val papers = listOf(
            PyqSource.Paper("Political Theory Concepts and Debates", 1, "u1", "f1")
        )
        assertTrue(PyqSource.matchStudent(papers, listOf("COLONIALISM AND NATIONALISM IN INDIA"), 1).isEmpty())
    }

    @Test
    fun courseBranchIsPickedByTheStudentsOwnCourseName() {
        val courses = listOf(
            PyqSource.Course("POLITICAL SCIENCE (2025-2026) I,III,V,VII", "u1"),
            PyqSource.Course("B COM H (2025-2026) I,III,V,VII", "u2"),
            PyqSource.Course("B COM P (2025-2026) I,III,V,VII", "u3"),
            PyqSource.Course("BA P (2025-2026) I,III,V,VII", "u4")
        )
        assertEquals("u1", PyqSource.matchCourse(courses, "B.A. (Hons.) Political Science")?.url)
        assertEquals("u2", PyqSource.matchCourse(courses, "B.Com (Hons.)")?.url)
        assertEquals("u3", PyqSource.matchCourse(courses, "B.Com (Prog.)")?.url)
        assertEquals("u4", PyqSource.matchCourse(courses, "B.A. (Prog.)")?.url)
    }

    @Test
    fun aCourseTheLibraryDoesNotCarryIsNotGuessed() {
        val courses = listOf(PyqSource.Course("POLITICAL SCIENCE (2025-2026) I,III,V,VII", "u1"))
        assertNull(PyqSource.matchCourse(courses, "B.Sc. (Hons.) Mathematics"))
    }

    @Test
    fun cachedPapersSurviveARoundTrip() {
        val papers = listOf(
            PyqSource.Paper("Colonialism and Nationalism in India", 1, "https://example.test/a.pdf", "a.pdf"),
            PyqSource.Paper("Ideas and Institutions in Indian Political Thought", 1, "https://example.test/b.pdf", "b.pdf")
        )
        val decoded = PyqSource.decodeCache(PyqSource.encodeCache(papers))
        assertEquals(2, decoded.size)
        assertEquals(papers[0], decoded[0])
        assertEquals(papers[1], decoded[1])
    }
    @Test
    fun theSentenceSaysItIsAScan() {
        val sentence = PyqSource.sentence(PyqSource.Paper("Colonialism and Nationalism in India", 1, "u", "f"))
        assertTrue(sentence.contains("Semester 1"))
        assertTrue(sentence.contains("scanned"))
    }

    @Test
    fun exactMatchOnFirstPaperStillFindsFuzzyMatchForSecondPaper() {
        val papers = listOf(
            PyqSource.Paper("Understanding Political Theory", 1, "u1", "f1"),
            PyqSource.Paper("Ideas and Institutions in Indian Political Thought", 1, "u2", "f2")
        )
        val matched = PyqSource.matchStudent(
            papers = papers,
            studentPaperNames = listOf(
                "UNDERSTANDING POLITICAL THEORY",
                "IDEAS AND INSTITUTAION IN INDIAN POLITICAL THOUGHT"
            ),
            semester = 1
        )
        assertEquals(
            setOf("Understanding Political Theory", "Ideas and Institutions in Indian Political Thought"),
            matched.map { it.title }.toSet()
        )
    }
}
