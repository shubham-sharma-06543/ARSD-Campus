package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A category with a paper named after it is still an elective slot, and still names the paper. */
class ElectiveSlotTest {

    private fun parse(cell: String) =
        CourseTimetableEngine.parseCellDetails(cell, emptyMap(), emptyList())

    @Test
    fun aCategoryWithAPaperNamedIsASlotCarryingThatName() {
        val parsed = parse("GE-HINDI")
        assertTrue(parsed.isElectivePlaceholder)
        assertEquals("HINDI", parsed.electiveName)
    }

    @Test
    fun aBareCategoryIsASlotWithNoName() {
        val bare = parse("GE-")
        assertTrue(bare.isElectivePlaceholder)
        assertEquals("", bare.electiveName)
        val plain = parse("GE")
        assertTrue(plain.isElectivePlaceholder)
        assertEquals("", plain.electiveName)
    }

    @Test
    fun aPaperIsNotASlot() {
        assertFalse(parse("UPT I-A R-T-10 DR. SUMIT PRASAR").isElectivePlaceholder)
    }

    @Test
    fun aSeparatorIsNotAName() {
        val slash = parse("GE/HINDI")
        assertTrue(slash.isElectivePlaceholder)
        assertEquals("HINDI", slash.electiveName)
    }

    @Test
    fun aWordThatMerelyStartsWithACategoryIsNotASlot() {
        assertFalse(parse("GEOLOGY I-A R-T-1").isElectivePlaceholder)
    }
}
