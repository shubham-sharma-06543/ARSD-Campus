package com.arsdportal.data

import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The date sheets are shown to a student as his exam dates, so the address a sheet came from is part
 * of the claim. These tests pin the one allowlist that decides which addresses the date sheet path
 * may read, and prove that a link off it never becomes a candidate, and so is never fetched.
 */
class ExamHostsTest {

    private val indexUrl = "https://misc.exam.du.ac.in/datesheetnd26/"

    @Test
    fun theUniversityAndCollegeHostsAreAllowed() {
        assertTrue(ExamHosts.allows("https://exam.du.ac.in/exam/"))
        assertTrue(ExamHosts.allows("https://misc.exam.du.ac.in/datesheetnd26/"))
        assertTrue(ExamHosts.allows("https://du.ac.in/x.pdf"))
        assertTrue(ExamHosts.allows("https://arsdcollege.ac.in/notice.pdf"))
        assertTrue(ExamHosts.allows("https://arsdcollege.in/notice.pdf"))
        assertTrue(ExamHosts.allowsHost("exam.du.ac.in"))
    }

    @Test
    fun anyOtherHostIsRefused() {
        assertFalse(ExamHosts.allows("https://evil.example/datesheet.pdf"))
        assertFalse(ExamHosts.allows("https://exam.du.ac.in.evil.example/x.pdf"))
        assertFalse(ExamHosts.allows("https://notdu.ac.in/x.pdf"))
        assertFalse(ExamHosts.allows("https://du.ac.in.evil.example/x.pdf"))
    }

    @Test
    fun aBareHttpAddressIsRefusedEvenOnAnAllowedHost() {
        assertFalse(ExamHosts.allows("http://exam.du.ac.in/exam/"))
        assertFalse(ExamHosts.allows("http://misc.exam.du.ac.in/datesheetnd26/x.pdf"))
    }

    @Test
    fun anAddressThatCannotBeReadIsRefused() {
        assertFalse(ExamHosts.allows(""))
        assertFalse(ExamHosts.allows(null))
        assertFalse(ExamHosts.allows("not a url"))
        assertFalse(ExamHosts.allowsHost(""))
    }

    @Test
    fun anOffHostPdfLinkNeverBecomesASheet() {
        val html = """
            <html><body>
              <a href="assets/NEP/B.A.%20(Hons)%20%C2%B7%20December%202026.pdf">B.A. (Hons) · December 2026</a>
              <a href="https://evil.example/datesheet.pdf">Revised date sheet</a>
              <a href="https://exam.du.ac.in.evil.example/datesheet.pdf">Revised date sheet</a>
              <a href="//evil.example/another.pdf">Another date sheet</a>
            </body></html>
        """.trimIndent()
        val doc = Jsoup.parse(html, indexUrl)

        val sheets = ExamsRepository.discoverAllSheets(doc, indexUrl)
        assertEquals(1, sheets.size)
        assertTrue(sheets.single().url.startsWith("https://misc.exam.du.ac.in/"))
        assertTrue(sheets.none { it.url.contains("evil.example") })

        val candidates = ExamsRepository.rankCandidates(doc, indexUrl, "B.A. (Hons)")
        assertTrue(candidates.none { it.url.contains("evil.example") })
        assertTrue(candidates.any { it.url.startsWith("https://misc.exam.du.ac.in/") })
    }

    @Test
    fun anOffHostIndexLinkIsNotAnIndex() {
        // The index scan takes a link whose address contains "datesheet". A link off the allowed
        // hosts must not be taken, however it is named - it would be the page every sheet is then
        // read from.
        val html = """
            <html><body>
              <a href="https://evil.example/datesheetnd26/">Date sheet December 2026</a>
            </body></html>
        """.trimIndent()
        val doc = Jsoup.parse(html, "https://exam.du.ac.in/exam/")
        val taken = doc.select("a[href]").mapNotNull { a ->
            val resolved = java.net.URL(java.net.URL("https://exam.du.ac.in/exam/"), a.attr("href")).toString()
            if (ExamHosts.allows(resolved)) resolved else null
        }
        assertTrue(taken.isEmpty())
    }
}
