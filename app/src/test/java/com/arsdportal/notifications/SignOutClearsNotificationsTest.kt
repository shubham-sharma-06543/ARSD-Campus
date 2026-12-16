package com.arsdportal.notifications

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Signing out has to take the tray with it.
 *
 * The notifications this app posts are about one student's record: a paper below the target, an
 * exam with a date, a change in marks. They sit on the lock screen, where they are readable without
 * unlocking the phone. Signing out already deleted the record, the photograph, the saved documents
 * and the notification token; this checks that the notifications in the tray go too.
 *
 * What a JVM test cannot show is the tray on a real phone. It shows the call empties the phone's
 * notification manager, and that signing out makes that call.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SignOutClearsNotificationsTest {

    private fun post(context: Context, id: Int, title: String) {
        val notification: Notification = NotificationCompat.Builder(context, "attendance")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(title)
            .build()
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(id, notification)
    }

    @Test
    fun signingOutTakesEveryNotificationOutOfTheTray() {
        val context = RuntimeEnvironment.getApplication()
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        post(context, 1001, "Below 67 percent: Political Theory")
        post(context, 1002, "Exam on 18 Dec")
        post(context, 1006, "Your record changed")
        assertEquals(3, shadowOf(manager).size())

        ArsdAlerts.cancelAll(context)

        assertEquals(0, shadowOf(manager).size())
    }

    @Test
    fun signOutIsWiredToThatCall() {
        // The behaviour is the call inside signOut. Read back from the source, because the
        // ViewModel needs a device to build and this is the one line that decides it.
        val source = java.io.File("src/main/java/com/arsdportal/AppViewModel.kt")
            .takeIf { it.isFile }
            ?: java.io.File("app/src/main/java/com/arsdportal/AppViewModel.kt")
        assertTrue("AppViewModel.kt was not found to check", source.isFile)
        val text = source.readText()
        val signOut = text.substringAfter("fun signOut()", "")
        assertTrue("signing out no longer clears the notifications", signOut.contains("ArsdAlerts.cancelAll("))
    }
}
