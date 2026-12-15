package com.arsdportal.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The mandatory details page prints the shape of the date beside its dropdowns. An earlier build
 * saved "DD/08/YYYY" as the date of birth, and the old guard let it through because it contained
 * digits, so a saved record kept showing it after the parser was fixed.
 */
class DateOfBirthPlaceholderTest {

    @Test
    fun theShapeOfADateIsNotADate() {
        assertTrue(PortalParser.isPlaceholder("DD/08/YYYY"))
        assertTrue(PortalParser.isPlaceholder("DD/08/YY"))
        assertTrue(PortalParser.isPlaceholder("DD/MM/YYYY"))
        assertTrue(PortalParser.isPlaceholder("14 DD 2 MM 2001 YYYY"))
    }

    @Test
    fun aRealDateIsKept() {
        assertFalse(PortalParser.isPlaceholder("14 Feb 2001"))
        assertFalse(PortalParser.isPlaceholder("14/02/2001"))
        assertFalse(PortalParser.isPlaceholder("2001-02-14"))
    }

    @Test
    fun aRealNameOrNumberIsNotMistakenForAPlaceholder() {
        assertFalse(PortalParser.isPlaceholder("24/10001"))
        assertFalse(PortalParser.isPlaceholder("AARAV MEHTA"))
        assertFalse(PortalParser.isPlaceholder("24ARSDBHPS000101"))
    }
}
