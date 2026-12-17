package com.arsdportal.data

import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Two shapes of the attendance page, because the portal prints a paper-level running
 * total on every month row and the parser used to add those rows together.
 *
 * The bug this pins down: a paper with 25 lectures held across three months, where each
 * month row also carries "Final Lect. Held" 25, used to read as 75 held. A student then
 * looked far below the limit than they were, and the planner gave advice based on a
 * number that was three times too large.
 *
 * The page shapes here are sanitised fixtures, not a capture of a real login. That real
 * check is still outstanding and is recorded in the commit message.
 */
class AttendanceTotalsTest {

    private fun page(rows: String): String = """
        <html><body>
        <table id="gvshow">
            <tr>
                <th>Paper Code</th><th>PAPER_NAME</th><th>PAPER_TYPE</th><th>MONTH</th>
                <th>LECT_HELD</th><th>LECT_ATTD</th><th>Final Lect. Held</th><th>Final Lect. Attended</th>
                <th>Faculty Name</th>
            </tr>
            $rows
        </table>
        </body></html>
    """.trimIndent()

    @Test
    fun paperTotalWinsOverTheSumOfMonthRows() {
        // Three months, 10 + 10 + 5 lectures, and every row repeats the paper total 25.
        val html = page(
            """
            <tr><td>2322101101</td><td>Political Theory</td><td>TE</td><td>Aug</td><td>10</td><td>8</td><td>25</td><td>20</td><td>Dr. Rao</td></tr>
            <tr><td>2322101101</td><td>Political Theory</td><td>TE</td><td>Sep</td><td>10</td><td>8</td><td>25</td><td>20</td><td>Dr. Rao</td></tr>
            <tr><td>2322101101</td><td>Political Theory</td><td>TE</td><td>Oct</td><td>5</td><td>4</td><td>25</td><td>20</td><td>Dr. Rao</td></tr>
            """
        )
        val papers = PortalParser.groupAttendance(PortalParser.attendance(Jsoup.parse(html)))
        assertEquals(1, papers.size)
        val paper = papers.first()
        assertEquals(25, paper.effectiveHeld)
        assertEquals(20, paper.effectiveAttended)
        // The months are still there for the month by month screen.
        assertEquals(25, paper.held)
        assertEquals(20, paper.attended)
        assertEquals(80.0, paper.percentExact, 0.001)
    }

    @Test
    fun monthRowsAreAddedUpWhenThePageHasNoPaperTotal() {
        val html = """
            <html><body>
            <table id="gvshow">
                <tr>
                    <th>Paper Code</th><th>PAPER_NAME</th><th>PAPER_TYPE</th><th>MONTH</th>
                    <th>LECT_HELD</th><th>LECT_ATTD</th><th>Faculty Name</th>
                </tr>
                <tr><td>2322101102</td><td>Indian Government</td><td>TE</td><td>Aug</td><td>12</td><td>9</td><td>Dr. Sen</td></tr>
                <tr><td>2322101102</td><td>Indian Government</td><td>TE</td><td>Sep</td><td>8</td><td>6</td><td>Dr. Sen</td></tr>
            </table>
            </body></html>
        """.trimIndent()
        val papers = PortalParser.groupAttendance(PortalParser.attendance(Jsoup.parse(html)))
        assertEquals(1, papers.size)
        val paper = papers.first()
        assertEquals(20, paper.effectiveHeld)
        assertEquals(15, paper.effectiveAttended)
        assertEquals(75.0, paper.percentExact, 0.001)
    }

    @Test
    fun aPaperTotalBelowTheMonthSumIsStillThePaperTotal() {
        // The reverse case, and the one the app got wrong: two month rows of 20 held each,
        // and a "Final Lect. Held" of 20. The month sum (40) is higher than the paper total
        // (20) because the same month arrived twice, and the app used to overrule the college
        // and show 40 held. The college's own figure is the one it will act on, so 20/15 is
        // what the paper reads, and the month rows stay as they came for the month screen.
        //
        // Both rows carry the same paper total here. This fixture used to print 20/15 on August
        // and 20/10 on September, which reads as a total that went down between the two rows; the
        // parser now trusts the later row's figure, so that fixture would have meant "the attended
        // total was revised down to 10". A revision has its own test; this one is about the paper
        // total beating the month sum.
        val html = page(
            """
            <tr><td>2322101103</td><td>Public Administration</td><td>TE</td><td>Aug</td><td>20</td><td>15</td><td>20</td><td>15</td><td>Dr. Iyer</td></tr>
            <tr><td>2322101103</td><td>Public Administration</td><td>TE</td><td>Sep</td><td>20</td><td>15</td><td>20</td><td>15</td><td>Dr. Iyer</td></tr>
            """
        )
        val paper = PortalParser.groupAttendance(PortalParser.attendance(Jsoup.parse(html))).first()
        assertEquals(20, paper.effectiveHeld)
        assertEquals(15, paper.effectiveAttended)
        assertEquals(75.0, paper.percentExact, 0.001)
        // The month rows are untouched: 20 + 20 held, 15 + 15 attended.
        assertEquals(40, paper.held)
        assertEquals(30, paper.attended)
    }
}
