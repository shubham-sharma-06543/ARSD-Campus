package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** The category a sheet names, which is what breaks a tie between two sheets for one code. */
class SheetCategoryTest {

    @Test
    fun theCategoryIsReadFromTheLabel() {
        assertEquals("AEC", ExamsRepository.categoryOfSheet("Ability Enhancement Course (AEC) · December 2026"))
        assertEquals("SEC", ExamsRepository.categoryOfSheet("Skill Enhancement (SEC) · December 2026"))
        assertEquals("VAC", ExamsRepository.categoryOfSheet("Value Addition (VAC) · December 2026"))
        assertEquals("GE", ExamsRepository.categoryOfSheet("Generic Elective (GE) · December 2026"))
        assertEquals("DSE", ExamsRepository.categoryOfSheet("DISCIPLINE SPECIFIC ELECTIVE · December 2026"))
    }

    @Test
    fun aCourseSheetNamesNoCategory() {
        assertEquals("", ExamsRepository.categoryOfSheet("B.A. (Hons) · December 2026"))
    }
}
