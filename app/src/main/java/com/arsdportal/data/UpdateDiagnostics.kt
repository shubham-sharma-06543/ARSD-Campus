package com.arsdportal.data

/**
 * One message a student can copy and send when the updater misbehaves.
 *
 * Everything in it is already on the phone: the version, what the phone is, and the steps the
 * update flow recorded. Nothing is uploaded anywhere - the student chooses to send it, and to
 * whom - and it carries nothing about their account, their record or how they use the app.
 */
object UpdateDiagnostics {

    /**
     * The whole message. A missing part is left out rather than printed as "null", because a
     * message full of empty headings is harder to read than a short one.
     */
    fun message(
        appVersion: String,
        versionCode: Int,
        androidRelease: String,
        androidApi: Int,
        phone: String,
        steps: String?,
        lastCrash: String?
    ): String {
        val lines = ArrayList<String>()
        lines.add("ARSD Campus update report")
        lines.add("")
        lines.add("App: ${appVersion.ifBlank { "unknown" }} ($versionCode)")
        val device = listOf(phone, "Android $androidRelease (API $androidApi)")
            .filter { it.isNotBlank() }
            .joinToString(", ")
        if (device.isNotBlank()) lines.add("Phone: $device")
        var hasRecord = false
        if (!lastCrash.isNullOrBlank()) {
            lines.add("")
            lines.add("Last crash: ${lastCrash.trim().lineSequence().first()}")
            hasRecord = true
        }
        if (!steps.isNullOrBlank()) {
            lines.add("")
            lines.add("Recent update steps:")
            steps.trim().lineSequence().forEach { line ->
                if (line.isNotBlank()) lines.add("- ${line.trim()}")
            }
            hasRecord = true
        }
        if (!hasRecord) {
            lines.add("")
            lines.add("The update flow has not recorded anything on this phone yet.")
        }
        return lines.joinToString("\n")
    }
}
