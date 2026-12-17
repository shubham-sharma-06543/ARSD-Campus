package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The match rules for the college's timetable sheets.
 *
 * The sheet has no legend and the cells are typed by hand, so a rule that works for one
 * department's papers is worth nothing for the other fifteen workbooks. These cases are the ones
 * the rules have to get right, including the ones where the right answer is "do not guess".
 */
class TimetableMatcherTest {

    private val papers = listOf(
        RegisteredPaper("2322101101", "Political Theory", listOf("Dr. Sumit Prasher")),
        RegisteredPaper("2322101102", "Hindi", listOf("Dr. Sushma Rani")),
        RegisteredPaper("2322101103", "Public Administration", listOf("Dr. Iyer")),
        RegisteredPaper("2322101104", "Political Science", listOf("Dr. Sumit Prasher"))
    )

    private fun resolvedName(text: String, teacher: String = ""): String? =
        (TimetableMatcher.resolve(text, teacher, papers) as? TimetableMatch.Resolved)?.paper?.name

    @Test
    fun anExactPaperCodeResolves() {
        assertEquals("Political Theory", resolvedName("2322101101"))
        assertEquals("Hindi", resolvedName("2322 1011 02 / Dr. Sushma Rani"))
    }

    @Test
    fun anExactPaperNameResolvesWhateverTheCaseAndPunctuation() {
        assertEquals("Public Administration", resolvedName("PUBLIC ADMINISTRATION"))
        assertEquals("Public Administration", resolvedName("Public  Administration."))
    }

    @Test
    fun aPieceOfTheCellThatIsExactlyAPaperNameResolves() {
        assertEquals("Political Theory", resolvedName("UPT (Political Theory)"))
        assertEquals("Hindi", resolvedName("Hindi / Dr. Sushma Rani"))
    }

    @Test
    fun aTeacherResolvesOnlyWhenTheyTeachExactlyOneRegisteredPaper() {
        // Dr. Iyer teaches one paper, so the teacher alone resolves it.
        assertEquals("Public Administration", resolvedName("PADM", "Dr. Iyer"))
        // Dr. Sumit Prasher teaches two, so the teacher alone resolves nothing.
        assertEquals(null, resolvedName("UPT", "Dr. Sumit Prasher"))
    }

    @Test
    fun aHeaderOrAPeriodRowIsStillRefused() {
        // The class gate exists to stop headers being claimed as classes. A cell that is exactly a
        // paper's code or name now gets through it; these shapes must not.
        val headers = listOf(
            "PAPER CODE", "Subject", "Teacher Name", "Room", "DAY", "TIME", "I 8:30-9:30",
            "II 9:30-10:30", "GE", "DSC-1"
        )
        for (header in headers) {
            assertEquals(
                header,
                null,
                (TimetableMatcher.resolve(header, "", papers) as? TimetableMatch.Resolved)?.paper?.name
            )
        }
    }

    @Test
    fun aTeacherFusedToTheSubjectDoesNotHideThePapersShortForm() {
        // The real Political Science sheet prints "CGDI III-A R-T-3 Dr.S.N.Dubey", and the subject
        // reaches the matcher with the teacher still glued on. The head is CGDI, not
        // CGDIDRSNDUBEY, so the paper's own short form still finds it.
        val fused = listOf(
            RegisteredPaper(
                "2322101102",
                "Constitutional Government and Democracy in India",
                listOf("Dr. S.N. Dubey")
            )
        )
        assertEquals(
            "Constitutional Government and Democracy in India",
            (TimetableMatcher.resolve("CGDI Dr.S.N.Dubey", "", fused) as? TimetableMatch.Resolved)?.paper?.name
        )
        assertEquals(
            "Constitutional Government and Democracy in India",
            (TimetableMatcher.resolve("CGDI III-A R-T-3 Dr.S.N.Dubey", "", fused) as? TimetableMatch.Resolved)?.paper?.name
        )
    }

    @Test
    fun aTeacherWhoTeachesTwoPapersOnlyDecidesWhenSomethingElseAgrees() {
        // The teacher rung is weak evidence on its own: picking between two papers a teacher
        // teaches would put the wrong class on a student's timetable.
        val shared = listOf(
            RegisteredPaper("1", "Understanding Political Theory", listOf("Dr. Sumit Prasher")),
            RegisteredPaper("2", "Public Administration", listOf("Dr. Sumit Prasher"))
        )
        assertEquals(
            null,
            (TimetableMatcher.resolve("XYZ I-A R-T-10 Dr. Sumit Prasher", "", shared) as? TimetableMatch.Resolved)?.paper?.name
        )
        assertEquals(
            "Public Administration",
            (TimetableMatcher.resolve("Public Administration I-A R-T-10 Dr. Sumit Prasher", "", shared) as? TimetableMatch.Resolved)?.paper?.name
        )
    }

    @Test
    fun theCollegesSpellingDriftStillFindsTheTeacher() {
        // The sheet prints PRASAR where the portal prints Prasher.
        assertEquals("Public Administration", resolvedName("PADM", "DR. IYER"))
        assertEquals(
            TimetableMatcher.teacherKey("Dr. Sumit Prasher"),
            TimetableMatcher.teacherKey("DR. SUMIT PRASAR")
        )
    }

    @Test
    fun theAssignmentKeyIsTheSubjectNotTheRoomOrTheTeacher() {
        // The same class re-posted with a different room keeps its assignment.
        assertEquals(
            TimetableMatcher.assignmentKey("UPT I-A R-T-10 DR. SUMIT PRASAR"),
            TimetableMatcher.assignmentKey("UPT I-A R-T-12 DR. SUMIT PRASAR")
        )
        assertEquals("upt", TimetableMatcher.assignmentKey("UPT I-A R-T-10 DR. SUMIT PRASAR"))
        // A cell that opens with a marker has no leading subject, so the whole cell is the key.
        assertEquals("", TimetableMatcher.assignmentKey(""))
        assertEquals("sec b", TimetableMatcher.assignmentKey("Sec B"))
    }

    @Test
    fun aCodeTheStudentIsNotRegisteredForIsNotGuessed() {
        // A raw code with no registered paper behind it, and no name or teacher to fall back on.
        assertEquals(null, resolvedName("XYZ 999"))
        assertEquals(null, resolvedName("GE-1"))
        assertEquals(null, resolvedName(""))
    }

    @Test
    fun aNameSharedByTwoPapersIsNotResolved() {
        val twins = listOf(
            RegisteredPaper("1", "Political Theory", emptyList()),
            RegisteredPaper("2", "Political Theory", emptyList())
        )
        assertEquals(TimetableMatch.Unresolved, TimetableMatcher.resolve("Political Theory", "", twins))
    }

    @Test
    fun theRegisteredListIsOneEntryPerPaper() {
        val snapshot = Snapshot(
            attendance = listOf(
                PaperAttendance(
                    paperCode = "2322 1011 01",
                    paperName = "Political Theory",
                    paperType = "TE",
                    held = 10,
                    attended = 8,
                    faculty = "Dr. Sumit Prasher",
                    months = emptyList()
                ),
                PaperAttendance(
                    paperCode = "2322101101",
                    paperName = "Political Theory",
                    paperType = "PE",
                    held = 4,
                    attended = 4,
                    faculty = "Dr. Sumit Prasher",
                    months = emptyList()
                )
            )
        )
        val registered = TimetableMatcher.registeredPapers(snapshot)
        assertEquals(1, registered.size)
        assertEquals("Political Theory", registered.first().name)
        assertTrue(registered.first().teachers.contains("Dr. Sumit Prasher"))
    }
}
