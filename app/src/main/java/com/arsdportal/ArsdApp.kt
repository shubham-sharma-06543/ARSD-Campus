package com.arsdportal

import android.app.Application
import com.arsdportal.data.CrashLog

/**
 * Starts the on-phone crash record before anything else in the app runs, so a failure during
 * start-up is kept too. Nothing here leaves the device.
 */
class ArsdApp : Application() {

    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
    }
}
