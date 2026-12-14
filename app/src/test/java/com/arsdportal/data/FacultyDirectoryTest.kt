package com.arsdportal.data

import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FacultyDirectoryTest {

    private val html = """
        <html><body><select id="ddlfaculty">
          <option value="0">--Select Faculty--</option>
          <option value="ROUSHAN KUMAR">ROUSHAN KU</option>
          <option value="DR. SUMIT PRASHER">DR. SUMIT PRASHER(PLSP)</option>
          <option value="Mrs. Anju Rustogi">Mrs. Anju Rustogi(ELAR)</option>
        </select></body></html>
    """.trimIndent()

    @Test
    fun directoryReadsTheValueNotTheLabel() {
        val teachers = FacultyDirectory.parse(Jsoup.parse(html))
        assertEquals(3, teachers.size)
        assertTrue(teachers.any { it.name == "ROUSHAN KUMAR" })
        assertTrue(teachers.none { it.name == "ROUSHAN KU" })
    }

    @Test
    fun codeComesFromTheLabel() {
        val teachers = FacultyDirectory.parse(Jsoup.parse(html))
        assertEquals("PLSP", teachers.first { it.name == "DR. SUMIT PRASHER" }.code)
    }

    @Test
    fun aTruncatedNameResolvesToTheFullOne() {
        val teachers = FacultyDirectory.parse(Jsoup.parse(html))
        assertEquals(
            "ROUSHAN KUMAR",
            FacultyDirectory.canonicalName("DR. ROUSHAN KU, Paper Sec: B", teachers)
        )
    }

    @Test
    fun aCodeIdentifiesTheTeacherWhateverTheCasing() {
        val teachers = FacultyDirectory.parse(Jsoup.parse(html))
        assertEquals(
            "DR. SUMIT PRASHER",
            FacultyDirectory.canonicalName("Dr. Sumit Prasher (plsp), Paper Sec: A", teachers)
        )
    }

    @Test
    fun anUnknownTeacherKeepsThePagesOwnNameWithNoCode() {
        val teachers = FacultyDirectory.parse(Jsoup.parse(html))
        assertEquals(
            "DR. SOMEONE ELSE",
            FacultyDirectory.canonicalName("DR. SOMEONE ELSE (ZZZ), Paper Sec: A", teachers)
        )
    }

    @Test
    fun strippingLeavesOnlyTheName() {
        assertEquals("MS. SARUCHI TANDON", FacultyDirectory.stripCode("MS. SARUCHI TANDON (ELST), Paper Sec: A"))
        assertEquals("Dr. Indrajeet Kumar Jha", FacultyDirectory.stripCode("(PLIK) Dr. Indrajeet Kumar Jha"))
    }
}
