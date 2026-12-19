package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimetableCodecTest {

    @Test
    fun timeValidationAndMinuteSortingAreAccurate() {
        assertEquals(570, TimetableCodec.minutes("09:30"))
        assertEquals(810, TimetableCodec.minutes("13:30"))
        assertEquals(-1, TimetableCodec.minutes("25:00"))
        assertEquals(-1, TimetableCodec.minutes("invalid"))
        assertTrue(TimetableCodec.isValidRange("09:30", "10:30"))
        assertFalse(TimetableCodec.isValidRange("10:30", "09:30"))
        assertFalse(TimetableCodec.isValidRange("10:30", "10:30"))
    }

    @Test
    fun formatRespects12And24HourPreferences() {
        assertEquals("9:30 am", TimetableCodec.formatDisplay("09:30", is24Hour = false))
        assertEquals("1:30 pm", TimetableCodec.formatDisplay("13:30", is24Hour = false))
        assertEquals("13:30", TimetableCodec.formatDisplay("13:30", is24Hour = true))
    }

    @Test
    fun slotsSortChronologicallyByMinutes() {
        val s1 = ClassSlot("1", day = 1, start = "13:30", end = "14:30", subject = "Afternoon")
        val s2 = ClassSlot("2", day = 1, start = "08:30", end = "09:30", subject = "Morning")
        val sorted = TimetableCodec.forDay(listOf(s1, s2), dayIndex = 1)
        assertEquals(listOf("Morning", "Afternoon"), sorted.map { it.subject })
    }

    @Test
    fun jsonAndShareUriRoundTripPreserveAllFields() {
        val original = listOf(
            ClassSlot("a", 1, "09:30", "10:30", "Political Theory", "Dr. Rao", "Room 12", "Theory"),
            ClassSlot("b", 2, "11:30", "13:30", "Python Lab", "Prof. Verma", "Lab 2", "Practical")
        )
        val json = TimetableCodec.encodeJson(original)
        val decodedJson = TimetableCodec.decodeJson(json)
        assertEquals(2, decodedJson.size)
        assertEquals("Python Lab", decodedJson[1].subject)
        assertEquals("13:30", decodedJson[1].end)

        val uri = TimetableCodec.encodeShareUri(original)
        assertTrue(uri.startsWith("arsdcampus://timetable?v=2&d="))
        val decodedShare = TimetableCodec.decodeShareUri(uri)
        assertNotNull(decodedShare)
        assertEquals(2, decodedShare!!.size)
        assertEquals("Dr. Rao", decodedShare[0].teacher)
        assertNull(TimetableCodec.decodeShareUri("not-a-valid-token"))
    }
}
