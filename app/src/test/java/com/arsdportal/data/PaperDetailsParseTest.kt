package com.arsdportal.data

import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * PaperDetails.aspx carries the programme's own code and name on every row beside the paper's
 * own, so the parser must read the paper's columns. The markup here is the shape the live page
 * prints: one header row with both pairs of columns, and rows that repeat the programme.
 */
class PaperDetailsParseTest {

    private fun page(vararg rows: String): String = """
        <html><body>
        <table id="gvshow">
          <tr>
            <th>Course Code</th><th>Course Name</th><th>Paper Code</th><th>Paper Name</th>
            <th>Max TH</th><th>MAX TH_IA</th><th>Max PR</th><th>Class Section</th>
            <th>Paper Section</th><th>Discipline</th><th>Faculty with Paper Section</th>
          </tr>
          ${rows.joinToString("\n")}
        </table>
        </body></html>
    """.trimIndent()

    private val programme = "<td>22527</td><td>(NEP) B.A.(HONS.) POLITICAL SCIENCE</td>"

    @Test
    fun `the paper's own code and name win over the programme's`() {
        val doc = Jsoup.parse(
            page(
                "<tr>$programme<td>2344001101</td><td>Programming using C++</td><td>90</td>" +
                    "<td>30</td><td>40</td><td>A</td><td>B</td><td>Computer Science</td>" +
                    "<td>Dr. Roushan Kumar (B)</td></tr>"
            )
        )

        val paper = PortalParser.papers(doc).single()

        assertEquals("2344001101", paper.paperCode)
        assertEquals("Programming using C++", paper.paperName)
        assertEquals("90", paper.maxTheory)
        assertEquals("30", paper.maxIa)
        assertEquals("40", paper.maxPractical)
        assertEquals("A", paper.section)
        assertEquals("B", paper.paperSection)
        assertEquals("Computer Science", paper.discipline)
        assertEquals("Dr. Roushan Kumar", paper.faculty)
    }

    @Test
    fun `three different papers on the same programme do not read the same`() {
        val doc = Jsoup.parse(
            page(
                "<tr>$programme<td>2036000002</td><td>Communication in Everyday Life</td>" +
                    "<td></td><td></td><td>80</td><td>A</td><td>E</td><td>English</td>" +
                    "<td>Dr. Madhav Gopal (E)</td></tr>",
                "<tr>$programme<td>2322101101</td><td>Understanding Political Theory</td>" +
                    "<td>90</td><td>30</td><td></td><td>A</td><td>A</td><td>Political Science</td>" +
                    "<td>Dr. Sumit Prasher (A)</td></tr>"
            )
        )

        val papers = PortalParser.papers(doc)

        assertEquals(2, papers.size)
        assertEquals(
            setOf("Communication in Everyday Life", "Understanding Political Theory"),
            papers.map { it.paperName }.toSet()
        )
        assertTrue(papers.none { it.paperCode == "22527" })
    }

    @Test
    fun `a paper with two teachers keeps both inside one card`() {
        val papersDoc = Jsoup.parse(
            page(
                "<tr>$programme<td>6967000027</td><td>Digital Empowerment</td><td></td><td></td>" +
                    "<td>80</td><td>A</td><td>A</td><td></td><td>Ms. Saruchi Tandon (A)</td></tr>"
            )
        )
        val facultyDoc = Jsoup.parse(
            """
            <html><body><table id="gvshow">
              <tr><th>Paper Code</th><th>PAPER_NAME</th><th>FAC_NAME</th><th>PAPER SECTION</th></tr>
              <tr><td>6967000027</td><td>Digital Empowerment</td><td>Mrs. Anju Rustogi</td><td>A</td></tr>
              <tr><td>6967000027</td><td>Digital Empowerment</td><td>Ms. Saruchi Tandon</td><td>A</td></tr>
            </table></body></html>
            """.trimIndent()
        )

        val papers = PortalParser.papers(papersDoc)
        val faculty = PortalParser.facultyDetails(facultyDoc)
        val merged = PortalParser.mergePapersAndFaculty(papers, faculty).single()

        val names = merged.teachers.map { it.name }.toSet()
        assertTrue(
            "both teachers must survive the merge, saw $names",
            names.containsAll(setOf("Ms. Saruchi Tandon", "Mrs. Anju Rustogi"))
        )
    }
}

/**
 * The date of birth was printed as "DD/08/YYYY" because the app read the placeholder letters the
 * portal writes beside its date dropdowns. These are the two real shapes of that value.
 */
class ProfileDateOfBirthTest {

    @Test
    fun `the basic details span is read as it prints`() {
        val doc = Jsoup.parse(
            """
            <html><body><table>
              <tr><td>Date of Birth</td><td><span id="lbldob">14 Feb 2001</span></td></tr>
            </table></body></html>
            """.trimIndent()
        )

        assertEquals("14 Feb 2001", PortalParser.profile(doc).dateOfBirth)
    }

    @Test
    fun `the three dropdowns are read as values, never as the placeholder row`() {
        val doc = Jsoup.parse(
            """
            <html><body><table>
              <tr><td>Date of Birth</td><td>DD / MM / YYYY</td></tr>
            </table>
            <select id="ddldd"><option>1</option><option selected="selected">20</option></select>
            <select id="ddlmm"><option>7</option><option selected="selected">8</option></select>
            <select id="ddlyy"><option>2005</option><option selected="selected">2006</option></select>
            </body></html>
            """.trimIndent()
        )

        assertEquals("14 February 2001", PortalParser.profile(doc).dateOfBirth)
    }

    @Test
    fun `a placeholder is never returned as a value`() {
        val doc = Jsoup.parse(
            """
            <html><body><table>
              <tr><td>Date of Birth</td><td>DD / MM / YYYY</td></tr>
            </table></body></html>
            """.trimIndent()
        )

        assertEquals("", PortalParser.profile(doc).dateOfBirth)
    }
}
