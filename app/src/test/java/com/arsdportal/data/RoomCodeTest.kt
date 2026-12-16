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
}
