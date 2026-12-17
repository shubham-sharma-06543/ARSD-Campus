package com.arsdportal.data

import com.arsdportal.data.ProfileImages.PictureFetch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.HttpURLConnection

/**
 * A refresh that could not reach the portal must not delete a photograph that is already on the
 * phone. Before this, every failure - offline, a timeout, a 500 - was read as "this student has not
 * uploaded a picture", and the saved face was removed on the strength of it.
 */
class ProfilePictureFetchTest {

    @Test
    fun aPictureThePortalDoesNotHaveIsDropped() {
        assertEquals(
            PictureFetch.NotUploaded,
            ProfileImages.pictureOutcomeFor(HttpURLConnection.HTTP_NOT_FOUND, null)
        )
        assertTrue(ProfileImages.shouldDropSavedPicture(PictureFetch.NotUploaded))
    }

    @Test
    fun aTwoHundredThatIsNotAnImageIsCouldNotTell() {
        // This used to read as "no picture uploaded", and that deleted the face already on the
        // phone whenever a proxy answered with a page. Only a 404 is the portal saying the student
        // uploaded nothing; a 200 that is not an image is the app not knowing what it got.
        assertEquals(
            PictureFetch.Unknown,
            ProfileImages.pictureOutcomeFor(HttpURLConnection.HTTP_OK, "text/html; charset=utf-8")
        )
        assertFalse(ProfileImages.shouldDropSavedPicture(PictureFetch.Unknown))
    }

    @Test
    fun aPictureIsOnlyEverReadFromTheCollegesOwnHosts() {
        assertTrue(ProfileImages.isPortalPictureAddress("https://arsdcollege.in/Photo/24_10001_Photo.jpg"))
        assertTrue(ProfileImages.isPortalPictureAddress("https://www.arsdcollege.in/Photo/x.jpg"))
        // A redirect to anywhere else, an insecure address, and a lookalike domain are all refused.
        assertFalse(ProfileImages.isPortalPictureAddress("https://evil.example/x.jpg"))
        assertFalse(ProfileImages.isPortalPictureAddress("https://arsdcollege.in.evil.example/x.jpg"))
        assertFalse(ProfileImages.isPortalPictureAddress("http://arsdcollege.in/Photo/x.jpg"))
    }

    @Test
    fun aServerProblemNeverDeletesASavedFace() {
        assertEquals(PictureFetch.Unknown, ProfileImages.pictureOutcomeFor(500, "text/html"))
        assertEquals(PictureFetch.Unknown, ProfileImages.pictureOutcomeFor(403, null))
        assertEquals(PictureFetch.Unknown, ProfileImages.pictureOutcomeFor(429, null))
        assertEquals(PictureFetch.Unknown, ProfileImages.pictureOutcomeFor(302, null))
        assertFalse(ProfileImages.shouldDropSavedPicture(PictureFetch.Unknown))
    }

    @Test
    fun aPictureThatArrivedIsKept() {
        assertEquals(
            PictureFetch.Stored,
            ProfileImages.pictureOutcomeFor(HttpURLConnection.HTTP_OK, "image/jpeg")
        )
        assertFalse(ProfileImages.shouldDropSavedPicture(PictureFetch.Stored))
    }
}
