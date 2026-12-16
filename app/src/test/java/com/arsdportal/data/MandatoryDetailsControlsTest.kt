package com.arsdportal.data

import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The live mandatory-details page keeps its facts in form controls, not in the printable labels:
 * the labels are blank until the student submits. Read from the real page on 15 Dec 2026, the
 * values sit in txtfname, txtmname, txtmobileno, txtemail, txtemail_alt, txtfmobileno, txtfemail,
 * txtaddress_local and the dropdowns ddlgendar, ddlcat and ddlstate.
 */
class MandatoryDetailsControlsTest {

    private val page = """
        <html><body><form>
        <table>
          <tr><td>College Roll No.</td><td><span id="lblrollno">24/10001</span></td></tr>
          <tr><td>Student Name</td><td><span id="lblname">AARAV MEHTA</span></td></tr>
          <tr><td>Gender *</td><td>
            <select id="ddlgendar"><option selected="selected" value="M">M</option>
              <option value="F">F</option><option value="OTHER">OTHER</option></select></td></tr>
          <tr><td>Admission Category</td><td>
            <select id="ddlcat"><option value="GE">GE</option><option value="PH">PH</option>
              <option selected="selected" value="SC">SC</option></select></td></tr>
          <tr><td>Date of Birth (DOB) *</td><td>
            <select id="ddldd"><option>1</option><option selected="selected">14</option></select>
            <select id="ddlmm"><option>1</option><option selected="selected">2</option></select>
            <select id="ddlyy"><option>2000</option><option selected="selected">2001</option></select>
            DD MM YYYY</td></tr>
          <tr><td>Home State *</td><td>
            <select id="ddlstate"><option>--</option><option>Andhra Pradesh</option>
              <option selected="selected">Karnataka</option></select></td></tr>
          <tr><td>Father's Name (English) *</td><td><input id="txtfname" value="MOHAN MEHTA"/></td></tr>
          <tr><td>Mother's Name (English) *</td><td><input id="txtmname" value="KAVITA MEHTA"/></td></tr>
          <tr><td>Student Mobile No. *</td><td><input id="txtmobileno" value="0000000000"/></td></tr>
          <tr><td>Student Email Id (Personal) *</td><td><input id="txtemail" value="STUDENT@EXAMPLE.COM"/></td></tr>
          <tr><td>Student Email Id (College)</td><td><input id="txtemail_alt" value="10001@EXAMPLE.COM"/></td></tr>
          <tr><td>Father's Mobile No. *</td><td><input id="txtfmobileno" value="0000000001"/></td></tr>
          <tr><td>Father's Email Id *</td><td><input id="txtfemail" value="FATHER@EXAMPLE.COM"/></td></tr>
          <tr><td>Correspondence Address *</td><td><textarea id="txtaddress_local">FLAT 1, EXAMPLE NAGAR, SAMPLE CITY - 000000</textarea></td></tr>
        </table>
        </form></body></html>
    """.trimIndent()

    private fun parsed(): Profile = PortalParser.mandatoryDetails(Jsoup.parse(page))

    @Test
    fun theFieldsHeFilledAreReadFromTheirControls() {
        val p = parsed()
        assertEquals("Male", p.gender)
        assertEquals("KAVITA MEHTA", p.motherName)
        assertEquals("10001@EXAMPLE.COM", p.collegeEmail)
        assertEquals("0000000001", p.fatherMobile)
        assertEquals("FATHER@EXAMPLE.COM", p.fatherEmail)
        assertEquals("Karnataka", p.homeState)
        assertEquals("0000000000", p.studentMobile)
        assertEquals("MOHAN MEHTA", p.fathersName)
        assertEquals("FLAT 1, EXAMPLE NAGAR, SAMPLE CITY - 000000", p.correspondenceAddress)
        assertEquals("14 February 2001", p.dateOfBirth)
    }

    @Test
    fun theAdmissionCategoryIsTheSelectedCodeInPlainWords() {
        assertEquals("SC (Scheduled Caste)", parsed().admissionCategory)
    }

    @Test
    fun theDisabilityCategoryStillExpandsInPlainWords() {
        assertEquals("PH (Physically Handicapped)", PortalParser.plainCategory("PH"))
    }

    @Test
    fun aCategoryWithNoKnownExpansionIsShownExactlyAsPrinted() {
        assertEquals("XYZ", PortalParser.plainCategory("XYZ"))
    }

    @Test
    fun anEmptyControlFallsBackToTheLabelAndThenToNothing() {
        val html = """<html><body><table>
            <tr><td>Home State</td><td><select id="ddlstate"><option selected="selected"></option></select></td></tr>
            <tr><td>Gender</td><td><span id="lblgender"></span></td></tr>
            </table></body></html>"""
        val p = PortalParser.mandatoryDetails(Jsoup.parse(html))
        assertEquals("", p.homeState)
        assertEquals("", p.gender)
    }
}
