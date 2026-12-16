package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The same course written several ways.
 *
 * The university's own page and files disagree with themselves: "B.Com (Hons)" and "B.Com (Hons) -
 * SOL" for one course, "B.A. (Vocation)" on a file named "Bachelor of Vocation (B.Voc)", and one title
 * that carries a Cyrillic А in "B.А. (HONS.)" - a letter that looks identical and compares as a
 * different character.
 */
class CourseNameFoldTest {

    @Test
    fun aCyrillicLetterThatLooksLatinIsFolded() {
        val withCyrillic = "B.\u0410. (HONS.)"
        val withLatin = "B.A. (Hons)"
        assertEquals(ExamsRepository.norm(withLatin), ExamsRepository.norm(withCyrillic))
    }

    @Test
    fun accentsAndPunctuationDoNotSeparateTwoSpellings() {
        assertEquals(ExamsRepository.norm("B.A. (Hons)"), ExamsRepository.norm("B.A. (Hons.)"))
        assertEquals(ExamsRepository.norm("B.Com (Hons)"), ExamsRepository.norm("B.COM  (HONS)"))
        assertEquals(ExamsRepository.norm("B.Sc. Physical Education"), ExamsRepository.norm("B.Sc Physical Education"))
    }

    @Test
    fun anAmpersandReadsAsAnd() {
        assertEquals(ExamsRepository.norm("Banking & Insurance"), ExamsRepository.norm("Banking and Insurance"))
    }

    @Test
    fun theSolVariantStillScoresAsItsOwnSitting() {
        // Folding must not make a SOL sheet look like a regular one: the SOL word is what keeps them
        // apart, and it survives the fold.
        assertTrue(ExamsRepository.norm("B.Com (Hons) - SOL").contains("sol"))
        assertNotEquals(
            ExamsRepository.norm("B.Com (Hons)"),
            ExamsRepository.norm("B.Com (Hons) - SOL")
        )
    }

    @Test
    fun theOneStatedPairOfNamesForOneCourseAgrees() {
        // "Vocation" and "Voc" are different words, so no fold can join them. The university's page
        // calls the course "B.A. (Vocation)" and its file is named "Bachelor of Vocation (B.Voc)", so
        // that one equivalence is written down as a stated pair, not inferred.
        assertEquals("bvoc", ExamsRepository.norm("B.A. (Vocation)"))
        assertEquals("bvoc", ExamsRepository.norm("Bachelor of Vocation (B.Voc)"))
        assertEquals(
            ExamsRepository.norm("B.A. (Vocation)"),
            ExamsRepository.norm("Bachelor of Vocation (B.Voc)")
        )
    }

    @Test
    fun anUnrelatedCourseIsNotAliased() {
        // The map holds one pair. Nothing else may be swept into it by a loose match.
        assertNotEquals("bvoc", ExamsRepository.norm("B.A. (Hons)"))
        assertNotEquals("bvoc", ExamsRepository.norm("B.Com (Prog)"))
    }
}
