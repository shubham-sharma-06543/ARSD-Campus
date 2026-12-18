package com.arsdportal.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The rule that keeps the login body on the college's own hosts. If any of these ever pass when
 * they should not, a password can leave for another site.
 */
class RequestPolicyTest {

    @Test
    fun onlyCollegeHostsMayReceiveCredentials() {
        assertTrue(RequestPolicy.maySendCredentialsTo("https://arsdcollege.ac.in/login.php"))
        assertTrue(RequestPolicy.maySendCredentialsTo("https://www.arsdcollege.in/student/login"))
        assertTrue(RequestPolicy.maySendCredentialsTo("https://portal.arsdcollege.ac.in/form"))

        assertFalse(RequestPolicy.maySendCredentialsTo("https://arsdcollege.ac.in.evil.example/login"))
        assertFalse(RequestPolicy.maySendCredentialsTo("https://evil.example/collect"))
        assertFalse(RequestPolicy.maySendCredentialsTo("https://arsdcollege-ac.in/login"))
        assertFalse(RequestPolicy.maySendCredentialsTo("http://arsdcollege.ac.in/login.php"))
    }

    @Test
    fun aFormPostIsNeverRedirectedToAnotherHost() {
        val login = "https://arsdcollege.ac.in/student/login.php"
        // The case this exists for: a 307 to somebody else would re-post the password.
        assertFalse(RequestPolicy.mayFollowRedirect(login, "https://evil.example/collect", carriesBody = true))
        assertFalse(RequestPolicy.mayFollowRedirect(login, "https://arsdcollege.ac.in.evil.example/x", carriesBody = true))
        assertFalse(RequestPolicy.mayFollowRedirect(login, "http://arsdcollege.ac.in/x", carriesBody = true))
        // The college moving the form along its own site is fine.
        assertTrue(RequestPolicy.mayFollowRedirect(login, "https://arsdcollege.ac.in/student/home.php", carriesBody = true))
    }

    @Test
    fun aPlainGetMayFollowTheCollegesLinks() {
        val page = "https://arsdcollege.ac.in/notices"
        assertTrue(RequestPolicy.mayFollowRedirect(page, "https://du.ac.in/notices.pdf", carriesBody = false))
        assertTrue(RequestPolicy.mayFollowRedirect(page, "https://example.org/paper.pdf", carriesBody = false))
        assertFalse(RequestPolicy.mayFollowRedirect(page, "http://example.org/paper.pdf", carriesBody = false))
    }

    @Test
    fun urlConfusionWithBackslashesUserInfoOrWhitespaceIsRejected() {
        val login = "https://arsdcollege.in/Student/Login.aspx"
        assertFalse(RequestPolicy.maySendCredentialsTo("https://evil.com\\@arsdcollege.in/login"))
        assertFalse(RequestPolicy.maySendCredentialsTo("https://evil.com@arsdcollege.in/login"))
        assertFalse(RequestPolicy.maySendCredentialsTo("https://arsdcollege.in\\evil.com/login"))
        assertFalse(RequestPolicy.maySendCredentialsTo("https://arsdcollege.in /login"))
        assertFalse(RequestPolicy.mayFollowRedirect(login, "https://evil.com\\@arsdcollege.in/home", carriesBody = true))
        assertFalse(RequestPolicy.mayFollowRedirect(login, "https://evil.com@arsdcollege.in/home", carriesBody = true))
    }
}
