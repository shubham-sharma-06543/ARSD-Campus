package com.arsdportal.data

import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The result page's own markup, as the portal serves it, trimmed to the parts the app reads.
 *
 * The ids are the portal's, not invented: lblcollrollno, lblexam_session, lblcourse_name,
 * ddlpart, ddlsem and the four txt_ boxes are what the live page carries.
 */
class ResultEntryParserTest {

    private fun page(
        part: String = "I",
        sem: String = "I",
        sgpaMax: String = "",
        sgpaObt: String = "",
        cgpaMax: String = "",
        cgpaObt: String = "",
        semOptions: List<String> = listOf("--", "I", "II")
    ): String {
        val semOpts = semOptions.joinToString("") { value ->
            val selected = if (value == sem) """ selected="selected"""" else ""
            """<option value="$value"$selected>$value</option>"""
        }
        return """
            <html><body><form>
            <table>
                <tr><td><span id="lblheading">Result Entry (SGPA and CGPA)</span></td></tr>
                <tr><td><span id="Label2">College Name</span></td>
                    <td><select name="ddlcollege" id="ddlcollege" disabled="disabled">
                        <option selected="selected" value="003">Atma Ram Sanatan Dharma College</option>
                    </select></td></tr>
                <tr><td><span id="lblcollege_rollno7">Exam Session</span></td>
                    <td><span id="lblexam_session">Nov-Dec 2026</span></td></tr>
                <tr><td><span id="lblcollege">College Rollno</span></td>
                    <td><span id="lblcollrollno">26/60001</span></td></tr>
                <tr><td><span id="lblcollege_rollno6">Univ. Rollno</span></td>
                    <td><span id="lblrollno">26003527001</span></td></tr>
                <tr><td><span id="Label4">Course Code and Name</span></td>
                    <td><span id="lblcourse_code">22527</span>
                        <span id="lbla1">-||-</span>
                        <span id="lblcourse_name">(NEP) B.A.(HONS.) POLITICAL SCIENCE </span></td></tr>
                <tr><td></td><td><span id="lblmsg3">Part : </span><span id="lblpart">$part</span>
                    <span id="lbla2">, </span><span id="lblmsg2">Sem : </span><span id="lblsem">$sem</span></td></tr>
                <tr><td>Part</td><td><select name="ddlpart" id="ddlpart">
                    <option value="--">--</option>
                    <option value="I">I</option><option value="II">II</option>
                    <option value="III">III</option><option value="IV">IV</option>
                </select></td></tr>
                <tr><td>Sem</td><td><select name="ddlsem" id="ddlsem">$semOpts</select></td></tr>
                <tr><td>SGPA Entry (Sem Wise)</td><td>Max SGPA
                    <input name="txt_sgpa_max" id="txt_sgpa_max" type="text" value="$sgpaMax" />
                    Obtained SGPA
                    <input name="txt_sgpa_obt" id="txt_sgpa_obt" type="text" value="$sgpaObt" /></td></tr>
                <tr><td>CGPA Entry (Year Wise)</td><td>Max CGPA
                    <input name="txt_cgpa_max" id="txt_cgpa_max" type="text" value="$cgpaMax" />
                    Obtained CGPA
                    <input name="txt_cgpa_obt" id="txt_cgpa_obt" type="text" value="$cgpaObt" /></td></tr>
            </table>
            <input type="submit" name="btnsubmit" id="btnsubmit" value="Save &amp; Submit" />
            </form></body></html>
        """.trimIndent()
    }

    @Test
    fun readsTheHeaderThePortalPrints() {
        val entry = PortalParser.resultEntry(Jsoup.parse(page()))
        assertEquals("Nov-Dec 2026", entry.examSession)
        assertEquals("26/60001", entry.collegeRoll)
        assertEquals("26003527001", entry.universityRoll)
        assertEquals("22527", entry.courseCode)
        assertEquals("(NEP) B.A.(HONS.) POLITICAL SCIENCE", entry.courseName)
        assertEquals("I", entry.part)
        assertEquals("I", entry.semester)
    }

    @Test
    fun offersEveryPartButNeverThePlaceholder() {
        val entry = PortalParser.resultEntry(Jsoup.parse(page()))
        assertEquals(listOf("I", "II", "III", "IV"), entry.partOptions)
        assertEquals(listOf("I", "II"), PortalParser.resultSemesterOptions(Jsoup.parse(page())))
    }

    @Test
    fun blankFiguresStayBlankSoTheyNeverReadAsZero() {
        val entry = PortalParser.resultEntry(Jsoup.parse(page(sgpaMax = "10")))
        assertEquals("10", entry.maxSgpa)
        assertEquals("", entry.obtainedSgpa)
        assertEquals("", entry.obtainedCgpa)
        assertFalse(entry.hasAnyResult)
    }

    @Test
    fun aPublishedResultIsReadAsPublished() {
        val entry = PortalParser.resultEntry(
            Jsoup.parse(page(sgpaMax = "10", sgpaObt = "8.4", cgpaMax = "10", cgpaObt = "8.1"))
        )
        assertEquals("8.4", entry.obtainedSgpa)
        assertEquals("8.1", entry.obtainedCgpa)
        assertTrue(entry.hasAnyResult)
    }

    @Test
    fun aPageWithoutTheIdsFallsBackToTheLabelBesideIt() {
        val html = """
            <html><body><table>
                <tr><td>Exam Session</td><td>May-June 2026</td></tr>
                <tr><td>College Rollno</td><td>26/60001</td></tr>
            </table></body></html>
        """.trimIndent()
        val entry = PortalParser.resultEntry(Jsoup.parse(html))
        assertEquals("May-June 2026", entry.examSession)
        assertEquals("26/60001", entry.collegeRoll)
        assertTrue(entry.partOptions.isEmpty())
    }
}
