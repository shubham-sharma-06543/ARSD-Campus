package com.arsdportal.data

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A regular student's sitting is the regular one. A sheet written for ex-students, reappear or
 * improvement candidates is the same paper in a different exam, so it must never be read for him.
 * Nothing here names a subject: the rule is about the kind of candidate, so it holds for every
 * paper and every course.
 */
class ExamTypeSheetTest {

    private val course = "B.A.(H) Political Science"

    @Test
    fun aRegularSheetScores() {
        val regular = ExamsRepository.scoreSheet(
            label = "B.A. (Hons) · December 2026",
            course = course,
            path = "assets/NEP/B.A. (Hons) · December 2026.pdf"
        )
        assertTrue(regular > 0)
    }

    @Test
    fun anExStudentSheetScoresNothing() {
        val exStudent = ExamsRepository.scoreSheet(
            label = "B.A. (Hons) · December 2026 · Ex-Student",
            course = course,
            path = "assets/NEP/BA Hons December 2026 Ex-Student.pdf"
        )
        assertTrue(exStudent == 0)
    }

    @Test
    fun aReappearOrImprovementSheetScoresNothing() {
        assertTrue(
            ExamsRepository.scoreSheet(
                label = "B.A. (Hons) · December 2026 · Reappear",
                course = course
            ) == 0
        )
        assertTrue(
            ExamsRepository.scoreSheet(
                label = "B.A. (Hons) · December 2026 · Improvement",
                course = course
            ) == 0
        )
    }
}
