package com.arsdportal.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The in-app browser's two host rules, as plain facts.
 *
 * These are the two checks audit 8 found open: any https page was allowed to load, and the cookie
 * domain check accepted anything that merely ended in "arsdcollege.in".
 */
class PortalHostsTest {

    @Test
    fun collegeAndUniversityPagesAreAllowed() {
        assertTrue(PortalHosts.isAllowed("https://arsdcollege.in/"))
        assertTrue(PortalHosts.isAllowed("https://arsdcollege.ac.in/announcements.aspx"))
        assertTrue(PortalHosts.isAllowed("https://www.arsdcollege.ac.in/"))
        assertTrue(PortalHosts.isAllowed("https://exam.du.ac.in/exam/notifications?category=STUDENT"))
        assertTrue(PortalHosts.isAllowed("https://misc.exam.du.ac.in/qbank/"))
        assertTrue(PortalHosts.isAllowed("https://slc.uod.ac.in/"))
    }

    @Test
    fun otherSitesAreNotAllowed() {
        assertFalse(PortalHosts.isAllowed("https://example.com/"))
        assertFalse(PortalHosts.isAllowed("https://google.com/search?q=arsdcollege.in"))
        assertFalse(PortalHosts.isAllowed(""))
        assertFalse(PortalHosts.isAllowed("not a url"))
    }

    @Test
    fun aLookalikeHostIsNotAllowed() {
        // The letters are the same at the end; the site is not.
        assertFalse(PortalHosts.isAllowed("https://evilarsdcollege.in/"))
        assertFalse(PortalHosts.isAllowed("https://arsdcollege.in.example.com/"))
        assertFalse(PortalHosts.isAllowed("https://arsdcollege.ac.in.evil.net/"))
        assertFalse(PortalHosts.isAllowed("https://notdu.ac.in/"))
    }

    @Test
    fun aCookieDomainMustBeTheCollegeItselfOrASubdomainOfIt() {
        assertTrue(PortalHosts.isCollegeCookieDomain("arsdcollege.in"))
        assertTrue(PortalHosts.isCollegeCookieDomain(".arsdcollege.in"))
        assertTrue(PortalHosts.isCollegeCookieDomain("portal.arsdcollege.in"))
        assertTrue(PortalHosts.isCollegeCookieDomain("arsdcollege.ac.in"))
        assertFalse(PortalHosts.isCollegeCookieDomain("evilarsdcollege.in"))
        assertFalse(PortalHosts.isCollegeCookieDomain("arsdcollege.in.evil.net"))
        assertFalse(PortalHosts.isCollegeCookieDomain(""))
    }
}
