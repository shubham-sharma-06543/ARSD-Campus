package com.arsdportal.data

import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The mandatory details page carries fields the basic details page does not. Its date row prints
 * the placeholder letters between the values, exactly as his screen reader read it back:
 * "14DD2MM2001YYYY".
 */
class MandatoryDetailsParseTest {

    private val page = """
        <html><body><table>
          <tr><td>Student Name</td><td><span id="lblname">AARAV MEHTA</span></td></tr>
          <tr><td>Student Name in Hindi</td><td><span id="lblnamehindi">आरव मेहता</span></td></tr>
          <tr><td>Mother's Name</td><td><span id="lblmname">KAVITA MEHTA</span></td></tr>
          <tr><td>Gender</td><td><span id="lblgender">Male</span></td></tr>
          <tr><td>Admission Category</td><td><span id="lblcategory">PH</span></td></tr>
          <tr><td>Home State</td><td><span id="lblhomestate">Delhi</span></td></tr>
          <tr><td>Student Mobile No.</td><td><span id="lblmobileno">0000000000</span></td></tr>
          <tr><td>Student Email Id (Personal)</td><td><span id="lblemail">shubham.ss06543@gmail.com</span></td></tr>
          <tr><td>Student Email Id (College)</td><td><span id="lblemail_alt">10001@EXAMPLE.COM</span></td></tr>
          <tr><td>Father's Mobile No.</td><td><span id="lblfmobileno">0000000001</span></td></tr>
          <tr><td>Correspondence Address</td><td><span id="lbladdress_corr">FLAT 1, EXAMPLE NAGAR, SAMPLE CITY - 000000</span></td></tr>
          <tr><td>Exam Type</td><td><span id="lblexamtype">CBCS_NEP</span></td></tr>
          <tr><td>Date of Birth</td><td>14DD2MM2001YYYY</td></tr>
        </table>
        <select id="ddldd"><option selected="selected">20</option></select>
        <select id="ddlmm"><option selected="selected">8</option></select>
        <select id="ddlyy"><option selected="selected">2006</option></select>
        </body></html>
    """.trimIndent()

    @Test
    fun `every field on the mandatory page is read, including the Hindi name`() {
        val p = PortalParser.mandatoryDetails(Jsoup.parse(page))

        assertEquals("आरव मेहता", p.nameHindi)
        assertEquals("KAVITA MEHTA", p.motherName)
        assertEquals("Male", p.gender)
        assertEquals("PH", p.admissionCategory)
        assertEquals("Delhi", p.homeState)
        assertEquals("0000000000", p.studentMobile)
        assertEquals("shubham.ss06543@gmail.com", p.studentEmailPersonal)
        assertEquals("10001@EXAMPLE.COM", p.collegeEmail)
        assertEquals("0000000001", p.fatherMobile)
        assertEquals("FLAT 1, EXAMPLE NAGAR, SAMPLE CITY - 000000", p.correspondenceAddress)
        assertEquals("CBCS_NEP", p.examType)
    }

    @Test
    fun `the merge fills blanks and never overwrites what the basic page gave`() {
        val base = Profile(name = "AARAV MEHTA", collegeRoll = "24/10001", dateOfBirth = "14 Feb 2001")
        val extra = PortalParser.mandatoryDetails(Jsoup.parse(page))

        val merged = PortalParser.mergeProfile(base, extra)

        assertEquals("24/10001", merged.collegeRoll)
        assertEquals("14 Feb 2001", merged.dateOfBirth)
        assertEquals("आरव मेहता", merged.nameHindi)
        assertEquals("Male", merged.gender)
    }

    // The markup the portal really sends on the mandatory page: three label spans holding DD, MM
    // and YYYY, malformed with a stray closing b tag, between the three dropdowns. Any reading of
    // the row's text produces "14 DD 2 MM 2001 YYYY", which is not a date.
    private val realDateRow = """
        <html><body><table>
          <tr><td>
            <span id="lbldate">Date of Birth (DOB) *</span>
            <select id="ddldd"><option>1</option><option selected="selected">20</option></select>
            <span id="lblmsg20">DD</b></span>
            <select id="ddlmm"><option>1</option><option selected="selected">8</option></select>
            <span id="lblmsg21">MM</b></span>
            <select id="ddlyy"><option>2006</option><option selected="selected">2006</option></select>
            <span id="lblmsg22">YYYY</b></span>
          </td></tr>
        </table></body></html>
    """.trimIndent()

    @Test
    fun `the date of birth is the three selected values and never the row text`() {
        val p = PortalParser.mandatoryDetails(Jsoup.parse(realDateRow))
        assertEquals("14 February 2001", p.dateOfBirth)
    }

    @Test
    fun `the basic page's own date of birth is never replaced by the mandatory row`() {
        val basic = PortalParser.profile(
            Jsoup.parse(
                """<html><body><table>
                     <tr><td><span id="lblname">AARAV MEHTA</span></td></tr>
                     <tr><td><span id="lbldob">14 Feb 2001</span></td></tr>
                   </table></body></html>"""
            )
        )
        val merged = PortalParser.mergeProfile(
            basic,
            PortalParser.mandatoryDetails(Jsoup.parse(realDateRow))
        )
        assertEquals("14 Feb 2001", merged.dateOfBirth)
    }
}
