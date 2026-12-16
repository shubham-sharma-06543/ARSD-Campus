package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Cells holding several classes, proved on the shapes the elective sheets actually print. */
class CellSplitterTest {

    @Test
    fun threeClassesInOneCellAreThreeClasses() {
        val cell = "BSc Phy (H) Sec A EVS Practical BL SMB & BSc Maths (H) sec A S EVS Theory R 06 VN & " +
            "BSc Maths (H) sec B EVS Practical R- 63 AS"
        assertEquals(3, CellSplitter.splitCombined(cell).size)
    }

    @Test
    fun aPlusSignIsNotAnAmpersand() {
        assertEquals(1, CellSplitter.splitCombined("MK+BS(1)").size)
    }

    @Test
    fun aHalfThatIsNotAClassKeepsTheWholeCell() {
        // "Tutorial" names no subject, so the cell is not two classes and stays one entry.
        assertEquals(1, CellSplitter.splitCombined("EVS Theory R 06 & Tutorial").size)
        assertEquals(1, CellSplitter.splitCombined("A & B").size)
    }

    @Test
    fun anAmpersandInsideParenthesesIsNotASplit() {
        assertEquals(1, CellSplitter.splitCombined("EVS Theory (A & B) Sec A").size)
    }

    @Test
    fun aClassNeedsASubjectAndAPlace() {
        assertTrue(CellSplitter.looksLikeClass("BSc Phy (H) Sec A EVS Practical BL SMB"))
        assertFalse(CellSplitter.looksLikeClass("Sec A"))
        assertFalse(CellSplitter.looksLikeClass("R-T-10"))
    }
}
