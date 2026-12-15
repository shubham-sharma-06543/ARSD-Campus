package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The picture lives at /Photo/ on the college site, not under /Internet/Photo/. The portal's own
 * markup writes "../../Photo/..." from a page one directory down, and the read on 15 Dec 2026
 * showed /Photo/ answering 200 image/jpeg while /Internet/Photo/ answered 404.
 */
class ProfileImagesUrlTest {

    @Test
    fun thePhotoIsReadFromThePathThePortalPrints() {
        assertEquals(
            "https://arsdcollege.in/Photo/24_10001_Photo.jpg",
            ProfileImages.urlFor("24/10001", signature = false)
        )
    }

    @Test
    fun theSignatureSitsBesideThePhoto() {
        assertEquals(
            "https://arsdcollege.in/Photo/24_10001_Signature.jpg",
            ProfileImages.urlFor("24/10001", signature = true)
        )
    }

    @Test
    fun aRollWithoutASlashIsUsedAsPrinted() {
        assertEquals(
            "https://arsdcollege.in/Photo/2400100101_Photo.jpg",
            ProfileImages.urlFor("2400100101", signature = false)
        )
    }
}
