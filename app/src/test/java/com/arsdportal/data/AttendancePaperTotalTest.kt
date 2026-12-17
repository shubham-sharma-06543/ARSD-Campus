package com.arsdportal.data

import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Which figure a paper's attendance is read from, on any page shape.
 *
 * The portal prints a paper-level running total on the rows it returns ("Final Lect. Held" and
 * "Final Lect. Attended"). The app used to take the highest figure a paper's block ever printed,
 * which is wrong whenever the college revises a paper down: the earlier, larger number survived and
 * a student was told they had more attendance than the portal's own latest figure.
 *
 * The rule these tests pin, in the order it is applied:
 *
 * 1. a row the page labels as the paper's total ("Total", "Grand total", "Overall");
 * 2. otherwise the last row of that paper's block that printed a total, in document order, because
 *    the portal prints the running total as it goes and the last one printed is the latest;
 * 3. otherwise the months added up, when the page carries no total columns at all;
 * 4. and when the rows disagree about whether they carry a total at all, no figure is presented as
 *    the college's: the paper says its total could not be read.
 *
 * Every row here is synthetic. No student's record is in this repository.
 */
class AttendancePaperTotalTest {

    /** A page with the paper-total columns, which is the shape the parser must read. */
    private fun pageWithTotals(rows: String): String = """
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

    /** The same grid without the paper-total columns: only the months are printed. */
    private fun pageWithoutTotals(rows: String): String = """
        <html><body>
        <table id="gvshow">
            <tr>
                <th>Paper Code</th><th>PAPER_NAME</th><th>PAPER_TYPE</th><th>MONTH</th>
                <th>LECT_HELD</th><th>LECT_ATTD</th><th>Faculty Name</th>
            </tr>
            $rows
        </table>
        </body></html>
    """.trimIndent()

    private fun group(html: String): PaperAttendance =
        PortalParser.groupAttendance(PortalParser.attendance(Jsoup.parse(html))).single()

    @Test
    fun theLastRowsPaperTotalIsThePapersLatestState() {
        // Months oldest first, each row carrying the running total as the portal prints it.
        val paper = group(
            pageWithTotals(
                """
                <tr><td>2322101101</td><td>Political Theory</td><td>TE</td><td>Aug</td><td>10</td><td>8</td><td>10</td><td>8</td><td>Dr. Rao</td></tr>
                <tr><td>2322101101</td><td>Political Theory</td><td>TE</td><td>Sep</td><td>10</td><td>6</td><td>20</td><td>14</td><td>Dr. Rao</td></tr>
                <tr><td>2322101101</td><td>Political Theory</td><td>TE</td><td>Oct</td><td>5</td><td>4</td><td>25</td><td>18</td><td>Dr. Rao</td></tr>
                """
            )
        )
        assertEquals(25, paper.effectiveHeld)
        assertEquals(18, paper.effectiveAttended)
        assertFalse(paper.totalIsUnreadable)
        // The month rows are untouched and still add up on their own.
        assertEquals(25, paper.held)
        assertEquals(18, paper.attended)
    }

    @Test
    fun aRowThePageLabelsAsTheTotalIsUsedAndIsNotAddedToTheMonths() {
        // A page that prints the paper's own figures on a labelled row as well as on the months.
        // The labelled row is the paper's figure; adding it to the months would count every
        // lecture twice.
        val paper = group(
            pageWithTotals(
                """
                <tr><td>2322101102</td><td>Indian Government</td><td>TE</td><td>Aug</td><td>10</td><td>8</td><td>10</td><td>8</td><td>Dr. Sen</td></tr>
                <tr><td>2322101102</td><td>Indian Government</td><td>TE</td><td>Sep</td><td>10</td><td>6</td><td>20</td><td>14</td><td>Dr. Sen</td></tr>
                <tr><td>2322101102</td><td>Indian Government</td><td>TE</td><td>Total</td><td>20</td><td>14</td><td>20</td><td>14</td><td>Dr. Sen</td></tr>
                """
            )
        )
        assertEquals(20, paper.effectiveHeld)
        assertEquals(14, paper.effectiveAttended)
        assertFalse(paper.totalIsUnreadable)
        // The months add up to the two month rows only: the total row is not one of them.
        assertEquals(20, paper.held)
        assertEquals(14, paper.attended)
    }

    @Test
    fun aPaperTotalTheCollegeRevisedDownIsTrusted() {
        // The case the old rule got wrong: three rows that each print the paper's total, the last
        // one lower than the ones before it. The latest figure is the one the college will act on.
        val paper = group(
            pageWithTotals(
                """
                <tr><td>2322101103</td><td>Public Administration</td><td>TE</td><td>Aug</td><td>12</td><td>10</td><td>30</td><td>24</td><td>Dr. Iyer</td></tr>
                <tr><td>2322101103</td><td>Public Administration</td><td>TE</td><td>Sep</td><td>12</td><td>9</td><td>30</td><td>24</td><td>Dr. Iyer</td></tr>
                <tr><td>2322101103</td><td>Public Administration</td><td>TE</td><td>Oct</td><td>0</td><td>0</td><td>24</td><td>18</td><td>Dr. Iyer</td></tr>
                """
            )
        )
        assertEquals(24, paper.effectiveHeld)
        assertEquals(18, paper.effectiveAttended)
        assertFalse(paper.totalIsUnreadable)
    }

    @Test
    fun aMonthThatArrivesTwiceKeepsTheLaterRow() {
        // The same month printed twice, the second time revised down. The later row is the later
        // state, so the paper reads 8/6 rather than the 10/8 the first row carried.
        val paper = group(
            pageWithTotals(
                """
                <tr><td>2322101104</td><td>Sociology</td><td>TE</td><td>Aug</td><td>10</td><td>8</td><td>10</td><td>8</td><td>Dr. Bose</td></tr>
                <tr><td>2322101104</td><td>Sociology</td><td>TE</td><td>Aug</td><td>10</td><td>6</td><td>8</td><td>6</td><td>Dr. Bose</td></tr>
                """
            )
        )
        assertEquals(1, paper.months.size)
        assertEquals(8, paper.effectiveHeld)
        assertEquals(6, paper.effectiveAttended)
        assertEquals(8, paper.held)
        assertEquals(6, paper.attended)
    }

    @Test
    fun aMonthThatArrivesTwiceIsCountedOnce() {
        // The guard on the rule above: a month printed twice is one month in the total, not two,
        // and the later row's own figure is the one counted.
        val paper = group(
            pageWithTotals(
                """
                <tr><td>2322101105</td><td>History</td><td>TE</td><td>Aug</td><td>10</td><td>8</td><td>10</td><td>8</td><td>Dr. Bose</td></tr>
                <tr><td>2322101105</td><td>History</td><td>TE</td><td>Aug</td><td>10</td><td>6</td><td>8</td><td>6</td><td>Dr. Bose</td></tr>
                """
            )
        )
        assertEquals(1, paper.months.size)
        assertEquals(8, paper.held)
        assertEquals(6, paper.attended)
        // Not the two rows added together, and not the first row's plain column.
        assertNotEquals(18, paper.held)
        assertNotEquals(10, paper.held)
    }

    @Test
    fun aMonthWithFinalColumnsAndOneWithoutAreBothCountedOnce() {
        // One month revised (final column is that month's correction) and one printed once (its
        // final column is the paper's running total). Each contributes its own figure once.
        val paper = group(
            pageWithTotals(
                """
                <tr><td>2322101106</td><td>Economics</td><td>TE</td><td>Aug</td><td>10</td><td>8</td><td>10</td><td>8</td><td>Dr. Iyer</td></tr>
                <tr><td>2322101106</td><td>Economics</td><td>TE</td><td>Aug</td><td>10</td><td>6</td><td>8</td><td>6</td><td>Dr. Iyer</td></tr>
                <tr><td>2322101106</td><td>Economics</td><td>TE</td><td>Sep</td><td>10</td><td>7</td><td>18</td><td>13</td><td>Dr. Iyer</td></tr>
                """
            )
        )
        assertEquals(2, paper.months.size)
        assertEquals(18, paper.held)
        assertEquals(13, paper.attended)
    }

    @Test
    fun aPageWithoutTheTotalColumnsAddsTheMonthsUp() {
        val paper = group(
            pageWithoutTotals(
                """
                <tr><td>2322101105</td><td>History</td><td>TE</td><td>Aug</td><td>12</td><td>9</td><td>Dr. Nair</td></tr>
                <tr><td>2322101105</td><td>History</td><td>TE</td><td>Sep</td><td>8</td><td>6</td><td>Dr. Nair</td></tr>
                """
            )
        )
        assertEquals(20, paper.effectiveHeld)
        assertEquals(15, paper.effectiveAttended)
        assertFalse(paper.totalIsUnreadable)
    }

    @Test
    fun aBlockThatDisagreesAboutItsOwnTotalIsNotGuessed() {
        // The first row prints a paper total and the last one does not, so the block cannot say
        // which row carries the paper's figure. Nothing is presented as the college's total: the
        // paper says it could not be read, and the months are still there.
        val paper = group(
            pageWithTotals(
                """
                <tr><td>2322101106</td><td>Economics</td><td>TE</td><td>Aug</td><td>10</td><td>8</td><td>30</td><td>24</td><td>Dr. Kapoor</td></tr>
                <tr><td>2322101106</td><td>Economics</td><td>TE</td><td>Sep</td><td>8</td><td>6</td><td></td><td></td><td>Dr. Kapoor</td></tr>
                """
            )
        )
        assertTrue(paper.totalIsUnreadable)
        // The months, which the page did print, are what the card can stand on.
        assertEquals(18, paper.effectiveHeld)
        assertEquals(14, paper.effectiveAttended)
    }
}
