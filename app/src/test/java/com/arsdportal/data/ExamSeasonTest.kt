package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/**
 * The date sheet folder used to be hardcoded to the December 2026 session, so the app
 * would have pointed at a dead folder the moment the next session started. The folder is
 * now worked out from today's date, and these tests pin the order.
 */
class ExamSeasonTest {

    private fun at(year: Int, month: Int): Calendar =
        Calendar.getInstance().apply { clear(); set(year, month, 15, 12, 0) }

    @Test
    fun decemberLooksAtTheWinterSessionFirst() {
        val folders = ExamsRepository.seasonFolders(at(2026, Calendar.DECEMBER))
        assertEquals("https://misc.exam.du.ac.in/datesheetnd26/", folders.first())
    }

    @Test
    fun juneLooksAtTheSummerSessionFirst() {
        val folders = ExamsRepository.seasonFolders(at(2026, Calendar.JUNE))
        assertEquals("https://misc.exam.du.ac.in/datesheetmj26/", folders.first())
    }

    @Test
    fun januaryBelongsToTheWinterSittingOfTheYearBefore() {
        // The "nd26" folder is the December 2026 sitting, and in January 2027 those are still the
        // exams being held. Building "nd27" pointed at a folder that does not exist yet.
        val folders = ExamsRepository.seasonFolders(at(2027, Calendar.JANUARY))
        assertEquals("https://misc.exam.du.ac.in/datesheetnd26/", folders.first())
        assertEquals("December 2026", ExamsRepository.seasonLabel(at(2027, Calendar.JANUARY)))
    }

    @Test
    fun onlyTheCurrentSeasonIsRead() {
        // Rule 8: the older season folders all answer 404 now, so a fallback that cannot answer is a
        // slower way to fail - and it let a past season's sheet be read as if it were this one's.
        val folders = ExamsRepository.seasonFolders(at(2026, Calendar.NOVEMBER))
        assertEquals(1, folders.size)
        assertTrue(folders.single().contains("nd26"))
    }

    @Test
    fun theFallbackIsTheCurrentSeasonAndNotAFixedFolder() {
        // The property the old constant could not satisfy: the fallback follows the year.
        val thisYear = ExamsRepository.seasonFolders(at(2026, Calendar.DECEMBER)).first()
        val nextYear = ExamsRepository.seasonFolders(at(2027, Calendar.DECEMBER)).first()
        assertTrue(thisYear != nextYear)
        assertTrue(nextYear.contains("nd27"))
    }
}
