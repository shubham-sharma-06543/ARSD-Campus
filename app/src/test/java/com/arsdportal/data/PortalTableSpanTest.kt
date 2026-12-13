package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The portal prints grouped headers over the marks columns. Before the grid reader, a spanned
 * header shifted every column after it, so the IA value appeared under Tutorial. These tests
 * hold the column indexes in place.
 */
class PortalTableSpanTest {

    @Test
    fun spannedHeaderKeepsBodyCellsOnTheirOwnColumn() {
        val html = """
            <table>
              <tr><th>Paper</th><th colspan="2">Marks</th><th>Section</th></tr>
              <tr><td>Political Science</td><td>12</td><td>14</td><td>A</td></tr>
            </table>
        """.trimIndent()
        val (header, body) = PortalParser.tableGrid(html)
        assertEquals(listOf("Paper", "Marks", "Marks", "Section"), header)
        assertEquals(1, body.size)
        assertEquals(listOf("Political Science", "12", "14", "A"), body[0])
        assertEquals(3, header.indexOfFirst { it.equals("Section", ignoreCase = true) })
    }

    @Test
    fun rowspanRepeatsTheValueOnEveryRowItCovers() {
        val html = """
            <table>
              <tr><th>Paper</th><th>Marks</th><th>Section</th></tr>
              <tr><td rowspan="2">History</td><td>10</td><td>B</td></tr>
              <tr><td>11</td><td>B</td></tr>
            </table>
        """.trimIndent()
        val (header, body) = PortalParser.tableGrid(html)
        assertEquals(listOf("Paper", "Marks", "Section"), header)
        assertEquals(2, body.size)
        assertEquals(listOf("History", "10", "B"), body[0])
        assertEquals(listOf("History", "11", "B"), body[1])
    }

    @Test
    fun missingTrailingCellsComeBackEmptyRatherThanShifting() {
        val html = """
            <table>
              <tr><th>Paper</th><th>Marks</th><th>Section</th></tr>
              <tr><td>History</td><td>10</td></tr>
            </table>
        """.trimIndent()
        val (_, body) = PortalParser.tableGrid(html)
        assertEquals(listOf("History", "10", ""), body[0])
    }
}
