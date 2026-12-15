package com.arsdportal.data

import com.arsdportal.core.PortalCertificate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Plain HTTP may only ever carry a page that holds nothing of the student's. These are the two
 * halves of that rule: a public college address can be rewritten for a no-secret fetch, and an
 * address that is not the college's cannot.
 */
class PublicFallbackTest {

    @Test
    fun aCollegePageCanBeRewrittenForAPlainFetch() {
        assertEquals(
            "http://arsdcollege.ac.in/index.aspx",
            PortalCertificate.withoutTls("https://arsdcollege.ac.in/index.aspx")
        )
        assertEquals(
            "http://arsdcollege.in/Internet/Photo/62590_Photo.jpg",
            PortalCertificate.withoutTls("https://arsdcollege.in/Internet/Photo/62590_Photo.jpg")
        )
    }

    @Test
    fun anAddressThatIsAlreadyPlainIsNotRewrittenAgain() {
        assertNull(PortalCertificate.withoutTls("http://arsdcollege.ac.in/index.aspx"))
    }

    @Test
    fun aPlainFetchIsRefusedForAnyAddressOutsideTheCollege() {
        // The rewrite itself only changes the scheme; the refusal happens where the request is
        // made, and it happens before anything is sent.
        var refused = false
        try {
            com.arsdportal.core.NetworkClient().getPublicOverPlainHttp("https://example.test/page")
        } catch (_: com.arsdportal.core.PortalUnavailableException) {
            refused = true
        }
        assertTrue(refused)
    }
}
