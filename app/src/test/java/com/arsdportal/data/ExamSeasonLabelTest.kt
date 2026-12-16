package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

/**
 * Rule 8: the current season only, and the season said in words.
 *
 * The older season folders all answer 404 now, so they are no longer tried at all: a fallback that
 * cannot answer is a slower way to fail, and it also let a past season's sheet be read as if it were
 * this one's.
 */
class ExamSeasonLabelTest {

    private fun at(year: Int, month: Int): Calendar =
        Calendar.getInstance().apply { clear(); set(year, month, 15, 12, 0) }

    @Test
    fun theWinterSittingIsNamedInWords() {
        assertEquals("December 2026", ExamsRepository.seasonLabel(at(2026, Calendar.NOVEMBER)))
        assertEquals("December 2026", ExamsRepository.seasonLabel(at(2026, Calendar.DECEMBER)))
    }

    @Test
    fun theSummerSittingIsNamedInWords() {
        assertEquals("May-June 2026", ExamsRepository.seasonLabel(at(2026, Calendar.JUNE)))
        assertEquals("May-June 2026", ExamsRepository.seasonLabel(at(2026, Calendar.MAY)))
    }

    @Test
    fun januaryIsTheWinterSittingOfTheYearBefore() {
        // The folder and the words agree now: nd26 is the December 2026 sitting, and January 2027 is
        // still that sitting. Before this they disagreed for two months a year.
        assertEquals("December 2026", ExamsRepository.seasonLabel(at(2027, Calendar.JANUARY)))
        assertEquals(
            "https://misc.exam.du.ac.in/datesheetnd26/",
            ExamsRepository.seasonFolders(at(2027, Calendar.JANUARY)).single()
        )
    }

    @Test
    fun theFolderAndTheLabelAgree() {
        val folder = ExamsRepository.seasonFolders(at(2026, Calendar.DECEMBER)).single()
        assertEquals(true, folder.contains("nd26"))
        assertEquals("December 2026", ExamsRepository.seasonLabel(at(2026, Calendar.DECEMBER)))
    }
}
