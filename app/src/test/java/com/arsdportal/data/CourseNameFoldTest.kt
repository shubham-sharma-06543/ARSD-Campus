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
    fun theFoldCannotBridgeADifferentWord() {
        // "Vocation" and "Voc" are different words, not two spellings of one. Folding them together
        // would be a guess about his course, so it is left as a known gap rather than invented here.
        assertNotEquals(
            ExamsRepository.norm("B.A. (Vocation)"),
            ExamsRepository.norm("Bachelor of Vocation (B.Voc)")
        )
    }
}
