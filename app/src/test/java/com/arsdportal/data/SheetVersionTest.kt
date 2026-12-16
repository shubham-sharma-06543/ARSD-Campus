package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Which sheet the list came from, and which version of it.
 *
 * Nothing inside these PDFs says "tentative" or "rescheduled" - measured across the five real files,
 * not one carries such a marker. A reschedule arrives as a separate notification PDF and as a dated
 * filename, so the provenance has to come from outside the rows: the file's date prefix where it has
 * one, and the print stamp the file carries.
 */
class SheetVersionTest {

    @Test
    fun thePrintStampIsRead() {
        // Line 1 of the December 2026 B.Com (Prog) file.
        val text = "Printed: 29-10-2026 09:37:32 AM IST\n\n\nUNIVERSITY OF DELHI"
        assertEquals("29-10-2026", ExamsRepository.printedStampOf(text))
    }

    @Test
    fun aSheetWithNoPrintStampSaysNothing() {
        assertEquals("", ExamsRepository.printedStampOf("UNIVERSITY OF DELHI\nSEMESTER EXAMINATIONS"))
    }

    @Test
    fun theDatedFileNameIsRead() {
        // The June 2025 files carry their date in the name, which is how a reissue is published.
        assertEquals(
            "2025-07-16",
            ExamsRepository.fileDateOf("https://exam.du.ac.in/userfiles/downloads/datesheet/2025-jun/2025-07-16-NEP-UGCF-2022.pdf")
        )
    }

    @Test
    fun aFileWithNoDateInItsNameSaysNothing() {
        assertEquals(
            "",
            ExamsRepository.fileDateOf("https://misc.exam.du.ac.in/datesheetnd26/assets/CBCS%20PDF%20SIG/BA(H)%2025-SEM.I,III,V.pdf")
        )
    }

    @Test
    fun theQueryStringDoesNotHideTheName() {
        assertEquals(
            "2024-12-26",
            ExamsRepository.fileDateOf("https://exam.du.ac.in/x/2024-12-26-date%20sheet.pdf?v=2")
        )
    }
}
