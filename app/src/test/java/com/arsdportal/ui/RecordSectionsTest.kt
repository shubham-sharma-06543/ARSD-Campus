package com.arsdportal.ui

import com.arsdportal.data.Profile
import com.arsdportal.ui.profile.recordSections
import com.arsdportal.ui.profile.recordValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordSectionsTest {

    private val full = Profile(
        name = "AARAV MEHTA",
        collegeRoll = "62590",
        courseName = "B.A. (Hons.) Political Science",
        semester = "I",
        dateOfBirth = "14 Feb 2001",
        studentMobile = "0000000000",
        studentEmailPersonal = "shubham.ss06543@gmail.com",
        fathersName = "RAJESH SHARMA",
        homeState = "Delhi",
        nameHindi = "आरव मेहता"
    )

    @Test
    fun aFieldWithAValueStaysInTheSectionAndAnEmptyOneMovesToTheSecondGroup() {
        val identity = recordSections(full).first { it.title == "Identity" }
        assertTrue(identity.rows.any { it.first == "Student name" && it.second == "AARAV MEHTA" })
        // He asked for English only: the portal's Hindi-script copies of the same three names are
        // not shown, so the record has one name per person rather than two.
        assertTrue(identity.rows.none { it.first.contains("in Hindi") })
        assertTrue(identity.more.any { it.first == "Exam roll number" })
        assertTrue(identity.more.none { it.first == "Student name" })
    }

    @Test
    fun everyFieldStaysVisibleEvenWhenItIsEmpty() {
        val labels = recordSections(full).flatMap { it.rows + it.more }.map { it.first }
        assertTrue(labels.contains("Mother's name"))
        assertTrue(labels.contains("Correspondence address"))
        assertTrue(labels.contains("Father's email address"))
    }

    @Test
    fun theEssentialsStayOnTheSectionEvenWhenEmpty() {
        val identity = recordSections(Profile()).first { it.title == "Identity" }
        assertTrue(identity.rows.any { it.first == "Student name" && it.second == "Not given" })
        assertTrue(identity.rows.any { it.first == "College roll number" })
    }

    @Test
    fun aPortalTokenIsNeverShownAsAValue() {
        assertEquals("Not given", recordValue("NILL"))
        assertEquals("Not given", recordValue("DD/MM/YYYY"))
        assertEquals("Not given", recordValue("  "))
        assertEquals("14 Feb 2001", recordValue("14 Feb 2001"))
    }

    @Test
    fun aMissingProfileHasNoSections() {
        assertTrue(recordSections(null).isEmpty())
    }
}
