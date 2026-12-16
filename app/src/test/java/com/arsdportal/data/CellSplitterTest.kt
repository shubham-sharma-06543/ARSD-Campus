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

    @Test
    fun twoSubjectsWithTwoSemestersAreTwoClasses() {
        val cell = "BSc Prog Chem I Sem EVS Theory VN & BSc Elect (H) III Sem EVS Theory NM"
        assertEquals(2, CellSplitter.splitCombined(cell).size)
    }

    @Test
    fun theSameClassTwiceStaysWhole() {
        val cell = "BSc Phy (H) Sec A EVS Theory R-1 VN & BSc Phy (H) Sec A EVS Theory R-1 AS"
        assertEquals(1, CellSplitter.splitCombined(cell).size)
    }

    @Test
    fun aRoomNumberAndANamedLabArePlaces() {
        assertEquals("ROOM-NO:6", CellSplitter.placeOf("EVS Theory Room no-6 VN"))
        assertEquals("LAB:BIOLAB", CellSplitter.placeOf("GE Practical biolab NM"))
        assertEquals("ROOM:R-1", CellSplitter.placeOf("EVS Practical R-1 SMB"))
    }
}
