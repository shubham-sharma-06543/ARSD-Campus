package com.arsdportal.notifications

import com.arsdportal.AppRoute
import com.arsdportal.data.ChannelNotification
import com.arsdportal.data.ChannelPostType
import com.arsdportal.ui.navigation.ScreenChangeKind
import com.arsdportal.ui.navigation.ScreenMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The three decisions this patch makes that can be checked without a phone: which way a screen
 * change moves, how big a notification picture is allowed to be decoded, and whether a post's
 * picture address is one this phone may fetch at all.
 */
class OpeningMotionAndPictureTest {

    @Test
    fun movingToATabOnTheRightComesInFromTheRight() {
        val motion = ScreenMotion.between(AppRoute.Home, AppRoute.Notices, 1, 1)
        assertEquals(ScreenChangeKind.TAB, motion.kind)
        assertEquals(1, motion.sideways)
    }

    @Test
    fun movingToATabOnTheLeftComesInFromTheLeft() {
        val motion = ScreenMotion.between(AppRoute.Notices, AppRoute.Home, 1, 1)
        assertEquals(ScreenChangeKind.TAB, motion.kind)
        assertEquals(-1, motion.sideways)
    }

    @Test
    fun openingAScreenFromATabRisesAndComingBackSettles() {
        val push = ScreenMotion.between(AppRoute.Profile, AppRoute.Settings, 1, 2)
        assertEquals(ScreenChangeKind.PUSH, push.kind)
        val pop = ScreenMotion.between(AppRoute.Settings, AppRoute.Profile, 2, 1)
        assertEquals(ScreenChangeKind.POP, pop.kind)
    }

    @Test
    fun goingDeeperInsideOneTabIsAPushNotASidewaysMove() {
        val motion = ScreenMotion.between(
            AppRoute.Attendance,
            AppRoute.SubjectDetail("paper-1"),
            1,
            2
        )
        assertEquals(ScreenChangeKind.PUSH, motion.kind)
        assertEquals(0, motion.sideways)
    }

    @Test
    fun aPictureIsDecodedNoBiggerThanTheLimit() {
        // A phone photograph: subsampled hard rather than held whole in memory.
        assertEquals(4, NotificationPicture.sampleSizeFor(4000, 3000, maxEdge = 720))
        // Already small enough: decoded as it is.
        assertEquals(1, NotificationPicture.sampleSizeFor(640, 480, maxEdge = 720))
        // A picture that states no size cannot be subsampled, and must not divide by zero.
        assertEquals(1, NotificationPicture.sampleSizeFor(0, 0, maxEdge = 720))
    }

    @Test
    fun onlyWebAddressesAreFetched() {
        assertEquals(true, NotificationPicture.isFetchable("https://example.org/a.jpg"))
        assertEquals(false, NotificationPicture.isFetchable("file:///data/local/tmp/a.jpg"))
        assertEquals(false, NotificationPicture.isFetchable("content://media/1"))
        assertEquals(false, NotificationPicture.isFetchable(null))
    }

    @Test
    fun aPostWithoutAPictureKeepsThePlainStyle() {
        val note = ChannelNotification(
            channel = ChannelNotification.Channel.POSTS,
            title = "Notice",
            body = "Body",
            tapUrl = null,
            postId = "1",
            type = ChannelPostType.NOTICE,
            pinned = false
        )
        assertNull(note.imageUrl)
    }
}
