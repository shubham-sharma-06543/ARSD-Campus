package com.arsdportal.data

import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What the exam path caches, and how much one refresh may cost.
 *
 * The university's live folder lists 41 sheets totalling about 70.5 MB, and the discipline specific
 * elective sheet alone is 17.3 MB - over the per-document cache limit, so under the old PDF cache the
 * one sheet most students need was downloaded again on every refresh. These tests pin the two things
 * that fixed it: the cache key (which decides whether a cached read is found at all) and the ceiling
 * on one refresh.
 */
class ExamSheetCacheTest {

    @Test
    fun theCacheKeyCarriesTheReaderVersion() {
        val key = ExamsRepository.cacheKey("https://misc.exam.du.ac.in/datesheetnd26/a.pdf")
        assertTrue(key.startsWith("exam-sheet-v"))
        assertTrue(key.contains("https://misc.exam.du.ac.in/datesheetnd26/a.pdf"))
    }

    @Test
    fun twoSheetsNeverShareACacheEntry() {
        val a = ExamsRepository.cacheKey("https://misc.exam.du.ac.in/datesheetnd26/bahons.pdf")
        val b = ExamsRepository.cacheKey("https://misc.exam.du.ac.in/datesheetnd26/aec.pdf")
        assertNotEquals(a, b)
    }

    @Test
    fun oneRefreshIsCappedWellBelowTheWholeFolder() {
        // 70.5 MB is what the live folder holds. A single refresh must not be willing to pull all of
        // it: this fails if the ceiling is ever raised back to the whole folder.
        assertTrue(ExamsRepository.MAX_TOTAL_BYTES < 70_500_000)
        assertTrue(ExamsRepository.MAX_TOTAL_BYTES <= 45_000_000)
    }

    @Test
    fun theTextThatIsCachedIsSmallerThanTheSheetThatProducedIt() {
        // The cache stores text, and the text is capped, so the cached entry for a sheet cannot be
        // anywhere near the 17.3 MB PDF that used to be skipped for being too large.
        val capped = ExamsRepository.capSheetText("A".repeat(ExamsRepository.MAX_SHEET_TEXT_CHARS + 1_000))
        assertTrue(capped.length <= ExamsRepository.MAX_SHEET_TEXT_CHARS)
        assertTrue(capped.toByteArray(Charsets.UTF_8).size < 17_300_000)
    }
}
