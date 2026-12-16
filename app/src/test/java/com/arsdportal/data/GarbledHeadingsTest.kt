package com.arsdportal.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A sheet whose text layer came out broken.
 *
 * The December 2024 extra-credit file extracts its headings as "fan ra!qratlldq" and "T`ie8day" while
 * its dates, codes and times are intact. Measured over the five real files, the share of long words
 * carrying characters no word carries is 0.029 to 0.051 for the four clean ones and 0.147 for that
 * one, so the line sits at a tenth with room on both sides.
 *
 * The detection says so on the screen. It never skips the file: a broken heading still sits above real
 * dates, and dropping the sheet would hide them.
 */
class GarbledHeadingsTest {

    @Test
    fun aBrokenHeadingIsDetected() {
        // Lines copied from the Dec 2024 file's own extraction.
        val text = """
            fan ra!qratlldq
            UNIVERSITY OF DELHI
            SEMESTER EXAMINATIONS - IJANUARY-2025l
            ®flfiq=-sttq]Efl:Toqi.vgviThR.c;an®fivapq=g\irEqvGcq-2022FO_R`.q_xqi(.
            c_RIE®Iq:@j4:RT2i3tlIIiirsEMasqEfR]q=xfl:wis]jq:g\itijfl:qxfy:2025
            r-Sd-bie-c-t7Brpt-tl
            28th January, 2025 (T`ie8day)     DSE/GE
        """.trimIndent()
        assertTrue(ExamsRepository.headingsLookGarbled(text))
    }

    @Test
    fun aCleanSheetIsNotFlagged() {
        val text = """
            UNIVERSITY OF DELHI
            SEMESTER EXAMINATIONS - (DECEMBER-2026)
            Date-Sheet for B.A. (Hons) Choice Based Credit System (CBCS-LOCF)
            TIME OF COMMENCEMENT : 9:30 AM TO 12:30 PM
            CORE SUBJECTS: Applied Psychology, Arabic, Bengali, Economics, English, French,
            Geography, German, Hindi, Hindi Patrakarita Evam Jansanchar, History, Italian,
            Journalism, Hindustani Music, Karnataka Music, Percussion Music, Persian, Philosophy,
            Political Science, Psychology, Punjabi, Sanskrit, Social Work, Sociology, Spanish, Urdu.
            Subject                Sem.    Unique       Description
                                   Paper Code
            04th December, 2026 (Friday)                Skill Enhancement Course (SEC)
            Applied Psychology      III    12113301     Stress Management
        """.trimIndent()
        assertFalse(ExamsRepository.headingsLookGarbled(text))
    }

    @Test
    fun aTinySheetIsNotJudgedOnTooLittleText() {
        assertFalse(ExamsRepository.headingsLookGarbled("fan ra!qratlldq"))
    }
}
