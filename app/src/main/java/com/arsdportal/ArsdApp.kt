package com.arsdportal

import android.app.Application
import com.arsdportal.data.CrashLog
import com.arsdportal.ui.crash.CrashScreenActivity

/**
 * Starts the on-phone crash record before anything else in the app runs, so a failure during
 * start-up is kept too. Nothing here leaves the device.
 *
 * A failure a student would have seen opens [CrashScreenActivity] in its own process, so they get
 * a plain screen with a way back instead of the app disappearing.
 */
class ArsdApp : Application() {

    override fun onCreate() {
        super.onCreate()
        // The crash screen runs in its own process and shows a record that is already written, so
        // that process does not install the recorder: a failure of the screen must not replace it.
        if (CrashLog.isCrashScreenProcess()) return
        CrashLog.install(this) { context, summary -> CrashScreenActivity.show(context, summary) }
    }
}
