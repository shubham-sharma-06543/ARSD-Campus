package com.arsdportal

import android.graphics.BitmapFactory
import com.arsdportal.data.CampusPhotos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * The pictures that ship in the app, checked as they will be read on a phone: every one present,
 * every one decoding to a real image, and every one carrying words. A picture that cannot be read
 * or has no caption would leave a blank box or a bare image on someone's screen, which is the one
 * thing this strip must never do.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CampusPhotosAssetTest {

    @Test
    fun everyBundledPictureIsInTheAppAndDecodes() {
        val context = RuntimeEnvironment.getApplication()
        assertEquals(15, CampusPhotos.all.size)
        CampusPhotos.all.forEach { photo ->
            assertTrue("${photo.asset} has no caption", photo.caption.isNotBlank())
            val bitmap = context.assets.open(CampusPhotos.ASSET_DIR + "/" + photo.asset).use {
                BitmapFactory.decodeStream(it)
            }
            assertNotNull("${photo.asset} did not decode", bitmap)
            assertTrue("${photo.asset} is empty", bitmap!!.width > 0 && bitmap.height > 0)
        }
    }
}
