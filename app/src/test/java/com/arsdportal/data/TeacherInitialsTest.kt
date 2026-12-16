package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Teacher initials, proved on invented faculty lists. */
class TeacherInitialsTest {

    private val faculty = listOf(
        "Dr. Sumit Prasar",
        "Prof. Anamika Prasad",
        "Dr. Charu Mathur",
        "Dr. Sumit Prasad"
    )

    @Test
    fun initialsAreTheFirstLettersOfTheName() {
        assertEquals("SP", TeacherInitials.initialsOf("Dr. Sumit Prasar"))
        assertEquals("AP", TeacherInitials.initialsOf("Prof. Anamika Prasad"))
    }

    @Test
    fun aUniqueInitialsSetNamesItsTeacher() {
        assertEquals("Dr. Charu Mathur", TeacherInitials.expand("CM", faculty))
    }

    @Test
    fun twoTeachersWithTheSameInitialsResolveNothing() {
        // SP is both Sumit Prasar and Sumit Prasad, so the sheet's SP names neither for certain.
        assertNull(TeacherInitials.expand("SP", faculty))
    }

    @Test
    fun aPairOfInitialsIsNotOneTeacher() {
        assertNull(TeacherInitials.expand("MK+BS(1)", faculty))
    }

    @Test
    fun aSingleLetterOrUnknownSetResolvesNothing() {
        assertNull(TeacherInitials.expand("S", faculty))
        assertNull(TeacherInitials.expand("ZZ", faculty))
    }
}
