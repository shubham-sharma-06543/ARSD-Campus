package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What the app decides when a login does not work. The portal answers a wrong password in more
 * than one way, and each answer has to become a sentence a student can act on rather than a
 * generic failure.
 */
class LoginFailureTest {

    private val client = PortalClient()

    @Test
    fun theSignedInPortalIsRecognisedByItsLogoutButton() {
        assertTrue(
            client.loginSucceeded(
                "https://arsdcollege.in/Internet/Student/Home.aspx",
                "<input id=\"StudentHeader1_btnlogout\" />"
            )
        )
    }

    @Test
    fun theMandatoryDetailsPageCountsAsSignedIn() {
        assertTrue(
            client.loginSucceeded(
                "https://arsdcollege.in/Internet/Student/Update_Mandatory_Basic_Details.aspx",
                "<form></form>"
            )
        )
    }

    @Test
    fun theLoginPageComingBackIsNotSignedIn() {
        assertFalse(
            client.loginSucceeded(
                "https://arsdcollege.in/Internet/Student/Login.aspx",
                "<input id=\"txtpassword\" />"
            )
        )
    }

    @Test
    fun aWrongPasswordSaysSoPlainly() {
        assertEquals(
            "The college did not accept that roll number, name and password. Check them, then try again.",
            client.loginFailureReason(
                "https://arsdcollege.in/Internet/Student/Login.aspx",
                "<span>Invalid password</span><input id=\"txtpassword\" />"
            )
        )
    }

    @Test
    fun thePasswordResetPageIsNamedInTheMessage() {
        assertEquals(
            "The college did not accept that roll number, name and password. Check them, or generate your password on the portal and try again.",
            client.loginFailureReason(
                "https://arsdcollege.in/Internet/Student/Generate_Std_Password.aspx",
                "<form></form>"
            )
        )
    }

    @Test
    fun anUnrecognisedPageDoesNotBlameTheStudent() {
        assertEquals(
            "The college did not accept that sign-in. Check your details, then try again.",
            client.loginFailureReason(
                "https://arsdcollege.in/Internet/Student/Home.aspx",
                "<html><body>Server busy</body></html>"
            )
        )
    }

    @Test
    fun aSessionThatDiedIsSeenAsTheLoginPage() {
        assertTrue(
            client.isLoginPage(
                "<input id=\"txtpassword\" />",
                "https://arsdcollege.in/Internet/Student/Login.aspx"
            )
        )
        assertFalse(
            client.isLoginPage(
                "<input id=\"StudentHeader1_btnlogout\" />",
                "https://arsdcollege.in/Internet/Student/Home.aspx"
            )
        )
    }
}
