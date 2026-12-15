package com.arsdportal.data

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What the app keeps on the phone has to stay small enough that a year of use does not grow it
 * without limit. These are the two largest things it stores, measured rather than assumed: the
 * student's record with a full year of attendance rows, and the date sheet with the largest
 * catalogue it will keep. The budgets are deliberately generous; the point is that a growth bug
 * turns a test red instead of filling a phone.
 */
class StorageBudgetTest {

    private fun aYearOfAttendance(): Snapshot {
        val months = listOf(
            "January", "February", "March", "April", "May", "June",
            "July", "August", "September", "October", "November", "December"
        )
        val papers = (1..12).map { index ->
            PaperAttendance(
                paperCode = "23221011%02d".format(index),
                paperName = "Paper number $index with a long and realistic title",
                paperType = "Theory",
                held = 144,
                attended = 120,
                faculty = "Some Teacher Name",
                months = months.map { month ->
                    AttendanceRow(
                        paperCode = "23221011%02d".format(index),
                        paperName = "Paper number $index with a long and realistic title",
                        paperType = "Theory",
                        month = month,
                        held = 12,
                        attended = 10,
                        finalHeld = 12,
                        finalAttended = 10,
                        faculty = "Some Teacher Name",
                        medical = 1,
                        eca = 0,
                        sports = 0,
                        ncc = 0,
                        nss = 0
                    )
                }
            )
        }
        return Snapshot(
            profile = Profile(
                name = "AARAV MEHTA",
                nameHindi = "आरव मेहता",
                collegeRoll = "24/10001",
                examRoll = "2400100101",
                enrolment = "24ARSDBHPS000101",
                courseName = "(NEP) B.A.(HONS.) POLITICAL SCIENCE",
                semester = "I",
                dateOfBirth = "14 Feb 2001",
                studentEmailPersonal = "shubham.ss06543@gmail.com",
                correspondenceAddress = "FLAT 1, EXAMPLE NAGAR, SAMPLE CITY - 000000"
            ),
            attendance = papers,
            fetchedAt = 1_766_000_000_000L
        )
    }

    @Test
    fun aFullYearOfAttendanceFitsInAQuarterOfAMegabyte() {
        val bytes = SnapshotJson.encode(aYearOfAttendance()).toByteArray().size
        assertTrue("the saved record grew to $bytes bytes", bytes < 250_000)
    }

    @Test
    fun theDateSheetStaysWithinItsCatalogueBudget() {
        val catalog = (1..450).map { index ->
            ExamEntry(
                code = "23221011%02d".format(index),
                paperName = "A paper name that is long enough to be realistic",
                dateText = "23-12-2026",
                timeText = "02:30 PM",
                sheet = "Generic Elective (GE) · December 2026",
                sheetUrl = "https://misc.exam.du.ac.in/datesheetnd26/assets/NEP/Generic%20Elective.pdf",
                whenMillis = 1_766_000_000_000L
            )
        }
        val result = ExamResult(entries = catalog.take(20), catalog = catalog, fetchedAt = 1_766_000_000_000L)
        val bytes = ExamsRepository.encode(result).toByteArray().size
        assertTrue("the saved date sheet grew to $bytes bytes", bytes < 400_000)
    }

    @Test
    fun theDateSheetIsWrittenWithItsCatalogueCappedRatherThanInFull() {
        val catalog = (1..900).map { index ->
            ExamEntry(
                code = "23221011%02d".format(index % 100),
                paperName = "Paper $index",
                dateText = "23-12-2026",
                timeText = "02:30 PM",
                sheet = "Sheet",
                sheetUrl = "",
                whenMillis = 0L
            )
        }
        val encoded = ExamsRepository.encode(ExamResult(catalog = catalog))
        val decoded = ExamsRepository.decode(encoded)
        assertTrue(decoded != null && decoded.catalog.size <= 450)
    }
}
