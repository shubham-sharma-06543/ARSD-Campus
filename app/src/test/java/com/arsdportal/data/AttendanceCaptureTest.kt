package com.arsdportal.data

import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The shape of the live attendance page, from the capture taken on 16 Dec 2026.
 *
 * Three things here were guessed before the capture and are now facts:
 *
 * - The college's totals are NOT rows in the results grid. They are their own full-width rows in
 *   the outer table: "Total Lect. Delivered: 168" in #lbl_Tot_LD, "Total Lect. Attended (with all
 *   benefit including medical): 123" in #lbl_Tot_LA, and "Percent Attd. (Including Medical):
 *   73.21" in #lbl_percentage, which holds the label and the number in one span.
 * - #lblpercent0 looks like the percentage and is not: it holds the page's abbreviations.
 * - The dropdown's combined value is exactly 'TE','TU', and the page round-trips it as selected.
 *
 * The header row and the summary rows below are verbatim. The grid's data rows are written in the
 * same 19 columns, because the capture was trimmed of the student's own papers.
 */
class AttendanceCaptureTest {

    private val summaryRows = """
        <tr>
            <td colspan="2">
                <span id="lblmsg20" class="lbl">Total Lect. Delivered: </span>
                <span id="lbl_Tot_LD" class="lblmsg">168</span>
            </td>
        </tr>
        <tr>
            <td colspan="2">
                <span id="lblmsg21" class="lbl">Total Lect. Attended (with all benefit including medical):</span>
                <span id="lbl_Tot_LA" class="lblmsg">123</span>
            </td>
        </tr>
        <tr>
            <td colspan="2">
                <span id="lbl_percentage" class="lbl">Percent Attd. (Including Medical): 73.21</span>
            </td>
        </tr>
        <tr>
            <td colspan="2">
                <span id="lblpercent0" class="lbl">Abbreviations: TE= Theory; TU= Tutorial; PR= Practical</span>
            </td>
        </tr>
    """.trimIndent()

    private val gridHeader = """
        <tr>
            <th scope="col">Sr. No.</th><th scope="col">Paper Code</th><th scope="col">PAPER_NAME</th>
            <th scope="col">PAPER_TYPE</th><th scope="col">MONTH</th><th scope="col">--</th>
            <th scope="col">LECT_HELD</th><th scope="col">LECT_ATTD</th><th scope="col">Bft. Med.</th>
            <th scope="col">Bft. ECA</th><th scope="col">Bft. Sports</th><th scope="col">Bft. NCC</th>
            <th scope="col">Bft. NSS</th><th scope="col">Total Attd. Bft.</th><th scope="col">--</th>
            <th scope="col">Final Lect. Held</th><th scope="col">Final Lect. Attended</th>
            <th scope="col">Faculty Code</th><th scope="col">Faculty Name</th>
        </tr>
    """.trimIndent()

    /** A typed page: the grid carries PAPER_TYPE, so the parser reads the type the page printed. */
    private fun typedPage(): String = """
        <html><body>
        <select name="ddlpapertype" id="ddlpapertype" class="txtbox">
            <option value="&lt;-----Select-----&gt;">&lt;-----Select-----&gt;</option>
            <option value="'TE'">Theory</option>
            <option value="'TU'">Tutorial</option>
            <option value="'TE','TU'">Theory &amp; Tutorial (Both)</option>
            <option value="'PE'">Practical</option>
        </select>
        <table>
            $summaryRows
        </table>
        <table id="gvshow">
            $gridHeader
            <tr><td>1</td><td>2322101101</td><td>Political Theory</td><td>TE</td><td>Aug</td><td>--</td><td>10</td><td>8</td><td>0</td><td>0</td><td>0</td><td>0</td><td>0</td><td>8</td><td>--</td><td>10</td><td>8</td><td>PLSP</td><td>Dr. Rao</td></tr>
            <tr><td>2</td><td>2322101101</td><td>Political Theory</td><td>TE</td><td>Sep</td><td>--</td><td>10</td><td>6</td><td>0</td><td>0</td><td>0</td><td>0</td><td>0</td><td>6</td><td>--</td><td>20</td><td>14</td><td>PLSP</td><td>Dr. Rao</td></tr>
            <tr><td>3</td><td>2322101102</td><td>Hindi</td><td>TU</td><td>Aug</td><td>--</td><td>6</td><td>6</td><td>0</td><td>0</td><td>0</td><td>0</td><td>0</td><td>6</td><td>--</td><td>6</td><td>6</td><td>PLSP</td><td>Dr. Sen</td></tr>
        </table>
        </body></html>
    """.trimIndent()

    /** The same rows with no PAPER_TYPE column, which is where the pass label used to duplicate. */
    private fun untypedPage(): String = """
        <html><body>
        <table>
            $summaryRows
        </table>
        <table id="gvshow">
            <tr>
                <th scope="col">Sr. No.</th><th scope="col">Paper Code</th><th scope="col">PAPER_NAME</th>
                <th scope="col">MONTH</th><th scope="col">--</th>
                <th scope="col">LECT_HELD</th><th scope="col">LECT_ATTD</th>
                <th scope="col">Faculty Name</th>
            </tr>
            <tr><td>1</td><td>2322101101</td><td>Political Theory</td><td>Aug</td><td>--</td><td>10</td><td>8</td><td>Dr. Rao</td></tr>
            <tr><td>2</td><td>2322101102</td><td>Hindi</td><td>Aug</td><td>--</td><td>6</td><td>6</td><td>Dr. Sen</td></tr>
        </table>
        </body></html>
    """.trimIndent()

    @Test
    fun theCollegesTotalsAreReadFromTheSpansOutsideTheGrid() {
        val doc = Jsoup.parse(typedPage())
        val totals = PortalParser.collegeAttendanceTotals(doc)
        assertEquals(168, totals?.held)
        assertEquals(123, totals?.attended)
        assertEquals(73.21, totals?.percent ?: 0.0, 0.001)
    }

    @Test
    fun thePercentageIsTakenAfterTheLabelAndNeverFromTheAbbreviations() {
        // #lblpercent0 also starts with "lbl" and carries numbers in its text; reading it would
        // produce a percentage the college never printed.
        val doc = Jsoup.parse(typedPage())
        assertEquals(73.21, PortalParser.collegeAttendancePercent(doc) ?: 0.0, 0.001)
        val abbreviations = doc.selectFirst("#lblpercent0")?.text().orEmpty()
        assertTrue(abbreviations.contains("Abbreviations"))
    }

    @Test
    fun aPageWithoutTheTotalsReadsAsNoTotalsRatherThanZero() {
        val doc = Jsoup.parse("<html><body><table id=\"gvshow\">$gridHeader</table></body></html>")
        assertNull(PortalParser.collegeAttendanceTotals(doc))
    }

    @Test
    fun aPageThatSaysNoRecordFoundIsAnEmptyAnswerAndNotAFault() {
        // The college prints this in #lblmsg when the sign-in has no attendance yet. It is not a
        // parse failure: nothing is missing from the page, there is nothing on it.
        val doc = Jsoup.parse(
            """
            <html><body>
            <table><tr><td colspan="2"><span id="lblmsg" class="lbl">No Record Found</span></td></tr></table>
            <table id="gvshow">$gridHeader</table>
            </body></html>
            """.trimIndent()
        )
        val report = PortalParser.attendanceReport(doc, fallbackType = "TE,TU")
        assertTrue(report.noRecord)
        assertTrue(report.rows.isEmpty())
        assertTrue(report.missingColumns.isEmpty())
        assertEquals(false, report.tableMissing)
    }

    @Test
    fun theCombinedDropdownValueIsTheOneThePageCarries() {
        val doc = Jsoup.parse(typedPage())
        assertEquals(
            listOf("'TE'", "'TU'", "'TE','TU'", "'PE'"),
            PortalParser.attendanceTypeOptions(doc)
        )
        assertEquals("'TE','TU'", PortalParser.attendanceBothOption(doc))
    }

    @Test
    fun theGridGivesOnePaperPerCode() {
        val doc = Jsoup.parse(typedPage())
        val papers = PortalParser.groupAttendance(PortalParser.attendance(doc))
        assertEquals(2, papers.size)
        val theory = papers.first { it.paperCode == "2322101101" }
        // The page printed a paper total of 20 held and 14 attended on the September row.
        assertEquals(20, theory.effectiveHeld)
        assertEquals(14, theory.effectiveAttended)
        assertEquals(2, theory.months.size)
    }

    @Test
    fun aSecondPassOnAnUntypedPageDoesNotDuplicateThePapers() {
        val doc = Jsoup.parse(untypedPage())
        val first = PortalParser.attendanceReport(doc, fallbackType = "TE,TU").rows
        val second = PortalParser.attendanceReport(doc, fallbackType = "PE").rows
        assertEquals(2, first.size)
        assertEquals(2, second.size)
        val merged = PortalParser.mergeAttendanceRows(first, second, "PE")
        assertEquals(2, merged.size)
        assertEquals(2, PortalParser.groupAttendance(merged).size)
    }

    @Test
    fun aRowThePageTypedItselfIsKeptEvenInTheSameMonth() {
        val doc = Jsoup.parse(typedPage())
        val theory = PortalParser.attendanceReport(doc, fallbackType = "TE,TU").rows
        // A practical row for the same paper and month the theory row already covers.
        val practical = theory.first().copy(paperType = "PE")
        val merged = PortalParser.mergeAttendanceRows(theory, listOf(practical), "PE")
        assertEquals(theory.size + 1, merged.size)
    }
}
