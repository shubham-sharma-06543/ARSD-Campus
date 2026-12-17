package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Notices come from three lists - the college's own page and the university's two - and they share
 * one saved cache. A refresh that reached only one of them used to save that one over the whole
 * cache, so the college's page being down for an hour emptied the college's notices off the phone.
 */
class NoticeMergeTest {

    private fun notice(id: String, category: NoticeCategory, title: String = "Notice $id") =
        CollegeNotice(
            id = id,
            title = title,
            dateText = "15 Dec 2026",
            url = "https://arsdcollege.ac.in/notice/$id",
            category = category,
            attachmentType = ""
        )

    @Test
    fun aListThatDidNotAnswerKeepsWhatIsSaved() {
        val cached = listOf(
            notice("c1", NoticeCategory.GENERAL),
            notice("c2", NoticeCategory.EXAMS),
            notice("d1", NoticeCategory.DU_EXAMS)
        )
        // Only the university's exams list answered this time.
        val fresh = listOf(notice("d1", NoticeCategory.DU_EXAMS))
        val merged = mergeNotices(fresh, cached)
        assertTrue(
            "the college's notices must survive a refresh that never reached them: $merged",
            merged.any { it.id == "c1" } && merged.any { it.id == "c2" }
        )
        assertEquals(3, merged.size)
    }

    @Test
    fun aListThatAnsweredReplacesItsOwnCopy() {
        val cached = listOf(
            notice("c1", NoticeCategory.GENERAL, title = "Old title"),
            notice("d1", NoticeCategory.DU_EXAMS)
        )
        val fresh = listOf(notice("c1", NoticeCategory.GENERAL, title = "New title"))
        val merged = mergeNotices(fresh, cached)
        assertEquals(2, merged.size)
        assertEquals("New title", merged.first { it.id == "c1" }.title)
        assertTrue(merged.any { it.id == "d1" })
    }

    @Test
    fun theTwoUniversityListsAreKeptApart() {
        val cached = listOf(
            notice("e1", NoticeCategory.DU_EXAMS),
            notice("r1", NoticeCategory.DU_RESULTS)
        )
        // The results list answered; the exams list did not.
        val merged = mergeNotices(listOf(notice("r2", NoticeCategory.DU_RESULTS)), cached)
        assertTrue("the exams list keeps its saved notices", merged.any { it.id == "e1" })
        assertTrue("the results list is replaced by its own answer", merged.any { it.id == "r2" })
        assertTrue("the replaced results notice is gone", merged.none { it.id == "r1" })
    }

    @Test
    fun aNoticeIsNotListedTwice() {
        val one = notice("c1", NoticeCategory.GENERAL)
        val merged = mergeNotices(listOf(one), listOf(one))
        assertEquals(1, merged.size)
    }
}
