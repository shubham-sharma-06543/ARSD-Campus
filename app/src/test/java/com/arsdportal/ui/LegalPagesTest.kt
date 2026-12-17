package com.arsdportal.ui

import com.arsdportal.ui.profile.LegalPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The legal pages are text the app promises a student, so they are checked like a promise.
 *
 * Each check here has caught a real way for a page to go wrong: a placeholder that ships because
 * nobody read it again, an address that must never appear in the app's own words, a page whose
 * first line is a paragraph instead of a heading, and a page that no route can reach.
 */
class LegalPagesTest {

    private fun pages() = LegalPage.entries

    @Test
    fun everyPageHasTextAndNoPageOpensOnASubHeading() {
        pages().forEach { page ->
            val body = page.body().trim()
            assertTrue("${page.name} has no text", body.isNotEmpty())
            // LegalScreen draws the title above the text, so a page may open on a heading or on a
            // sentence. It may not open on a sub-heading: that is a page whose first line was lost.
            assertFalse("${page.name} opens on a sub-heading", body.startsWith("### "))
            // The list row and the page heading are the same two strings, so neither may be blank.
            assertTrue("${page.name} has no title", page.title.isNotBlank())
            assertTrue("${page.name} has no subtitle", page.subtitle.isNotBlank())
            // A blank line is a paragraph break, so a doubled one is a gap in the middle of a page.
            assertFalse("${page.name} has a doubled blank line", body.contains("\n\n\n"))
        }
    }

    @Test
    fun noPageLeavesAPlaceholderToShip() {
        pages().forEach { page ->
            val body = page.body()
            assertFalse("${page.name} still holds a bracketed placeholder", body.contains("["))
            assertFalse("${page.name} still asks for a figure", body.contains("to be confirmed", ignoreCase = true))
        }
    }

    /**
     * The notification server is described by what it receives and nothing else. It sits on a
     * domain that belongs to an organisation the app never names, and this is the check that keeps
     * that name out of the app's own words if someone writes it in later.
     */
    @Test
    fun noPageNamesTheOrganisationBehindTheNotificationServer() {
        pages().forEach { page ->
            val body = page.body().lowercase()
            assertFalse("${page.name} names the notification server's organisation", body.contains("divyaability"))
            assertFalse("${page.name} names the notification server's address", body.contains("register.php"))
            assertFalse("${page.name} names the notification server's address", body.contains("unregister.php"))
        }
    }

    /** Every address a page prints is https, because a plain one is not an address to trust. */
    @Test
    fun noPageOffersAPlainHttpAddress() {
        pages().forEach { page ->
            val body = page.body()
            assertFalse("${page.name} prints a plain http address", body.contains("http://"))
        }
    }

    /** The two ways a student deletes what the app holds have to be the two the app really offers. */
    @Test
    fun theDeletionPageNamesBothRealRoutes() {
        val body = LegalPage.DATA_DELETION.body()
        assertTrue(body.contains("Log out"))
        assertTrue(body.contains("Clear storage"))
        // The exported report is the one thing the app cannot delete, and the page says so.
        assertTrue(body.contains("Downloads"))
    }

    @Test
    fun theGrievancePageNamesTheContactAndTheTwoLimits() {
        val body = LegalPage.GRIEVANCE.body()
        // The address comes from the one place that publishes it, so the test does not carry a
        // copy of it: the personal-data guard allows that address only where the app itself shows it.
        assertTrue(body.contains(com.arsdportal.data.LegalContent.DEVELOPER_ADDRESS))
        assertTrue(body.contains("7 days"))
        assertTrue(body.contains("90 days"))
    }

    @Test
    fun everyPageIsReachableByItsOwnRoute() {
        pages().forEach { page ->
            assertNotNull("${page.name} has no route", LegalPage.of(page.route))
            assertEquals("${page.name} is not the page its route draws", page, LegalPage.of(page.route))
        }
    }

    @Test
    fun noTwoPagesShareARoute() {
        val routes = pages().map { it.route }
        assertEquals("two pages share one route", routes.size, routes.toSet().size)
    }
}
