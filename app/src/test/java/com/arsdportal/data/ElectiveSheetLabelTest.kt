package com.arsdportal.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The sheets a course sheet cannot stand in for, recognised by the words the university prints. */
class ElectiveSheetLabelTest {

    @Test
    fun theCategorySheetsAreRecognised() {
        assertTrue(ExamsRepository.isElectiveSheetLabel("Ability Enhancement Course (AEC) · December 2026"))
        assertTrue(ExamsRepository.isElectiveSheetLabel("Skill Enhancement (SEC) · December 2026"))
        assertTrue(ExamsRepository.isElectiveSheetLabel("Value Addition (VAC) · December 2026"))
        assertTrue(ExamsRepository.isElectiveSheetLabel("Generic Elective (GE) · December 2026"))
        assertTrue(ExamsRepository.isElectiveSheetLabel("DISCIPLINE SPECIFIC ELECTIVE · December 2026"))
    }

    @Test
    fun aCourseSheetIsNotACategorySheet() {
        assertFalse(ExamsRepository.isElectiveSheetLabel("B.A. (Hons) · December 2026"))
        assertFalse(ExamsRepository.isElectiveSheetLabel("B.Com (Prog) · December 2026"))
    }
}
