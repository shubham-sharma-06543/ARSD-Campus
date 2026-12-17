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
    fun aPageWhereAPictureShouldBeMeansNoPictureWasUploaded() {
        assertEquals(
            PictureFetch.NotUploaded,
            ProfileImages.pictureOutcomeFor(HttpURLConnection.HTTP_OK, "text/html; charset=utf-8")
        )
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
