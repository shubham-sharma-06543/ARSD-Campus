package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/** Room shapes as the sheets print them, including the ones the old pattern missed. */
class RoomCodeTest {

    @Test
    fun thePrintedShapesAllReadAsRooms() {
        assertEquals("R-T-10", RoomCode.decode("R-T-10"))
        assertEquals("R-24", RoomCode.decode("R-24"))
        assertEquals("R-63", RoomCode.decode("R-63"))
        assertEquals("R-1", RoomCode.decode("RR1"))
        assertEquals("R-T", RoomCode.decode("RT"))
        assertEquals("CD5", RoomCode.decode("CD5"))
        assertEquals("CD5", RoomCode.decode("R- CD5"))
        assertEquals("R-T-10", RoomCode.decode("R T 10"))
    }

    @Test
    fun aRoomIsNotAPaperName() {
        assertFalse(RoomCode.isRoom("UPT"))
        assertFalse(RoomCode.isRoom("IIIPT"))
        assertFalse(RoomCode.isRoom("CNI"))
        assertFalse(RoomCode.isRoom("DSC-1"))
        assertFalse(RoomCode.isRoom("SEC"))
        assertNull(RoomCode.decode("Dr."))
        assertNull(RoomCode.decode("Tutorial"))
        assertNull(RoomCode.decode("I-A"))
        // A standalone number is a period index or a strength far more often than a room.
        assertNull(RoomCode.decode("21"))
        assertNull(RoomCode.decode("06"))
        assertNull(RoomCode.decode("1L"))
    }

    @Test
    fun aNumberedHallKeepsItsHall() {
        assertEquals("CL2", RoomCode.decode("CL2"))
        assertEquals("BL1", RoomCode.decode("BL1"))
        assertEquals("R-T-3", RoomCode.decode("R-T-3"))
    }

    @Test
    fun everyMeasuredPrefixIsARoom() {
        // One case per prefix found in the sixteen workbooks, so the set is proved, not asserted.
        assertEquals("CD5", RoomCode.decode("CD-5"))
        assertEquals("CL4", RoomCode.decode("CL4"))
        assertEquals("LAB1", RoomCode.decode("LAB1"))
        assertEquals("SB1", RoomCode.decode("SB-1"))
        assertEquals("NM2", RoomCode.decode("NM2"))
        assertEquals("DC1", RoomCode.decode("DC-1"))
        assertEquals("IMA1", RoomCode.decode("IMA-1"))
        assertEquals("IMI1", RoomCode.decode("IMI-1"))
    }

    @Test
    fun aWordThatMerelyLooksLikeAPrefixIsNotARoom() {
        // "NO-6" is the tail of "Room no. 6", so NO is a word, not a prefix.
        assertNull(RoomCode.decode("NO-6"))
        assertNull(RoomCode.decode("UPT1"))
        assertNull(RoomCode.decode("CNI2"))
    }

    @Test
    fun aPapersShortFormIsNotARoomEvenWhenItLooksLikeOne() {
        // The room shape alone would read these as rooms. A registered paper outranks it.
        val papers = listOf(
            RegisteredPaper("1", "Understanding Political Theory"),
            RegisteredPaper("2", "Colonialism and Nationalism in India")
        )
        val forms = papers.flatMap { TimetableMatcher.shortForms(it.name) }.toSet()
        assertEquals("UNDERSTANDING POLITICAL THEORY", TimetableMatcher.assignmentKey("UPT I-A R-T-10 DR. SUMIT PRASAR", forms).uppercase())
        assertEquals("COLONIALISM AND NATIONALISM IN INDIA", TimetableMatcher.assignmentKey("CNI I-A", forms).uppercase())
    }
}
