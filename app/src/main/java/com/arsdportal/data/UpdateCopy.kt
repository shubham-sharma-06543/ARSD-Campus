package com.arsdportal.data

/**
 * Every word the updater says, in one place.
 *
 * The updater is read by students, some of them with a screen reader, so the wording is plain
 * English and it is the same in the dialog, the bar, the notification and the settings row. No
 * step is ever named by a word a student would have to look up, and nothing is explained by a
 * spinner or a colour alone: each state has a sentence.
 */
object UpdateCopy {

    const val TITLE = "Update ARSD Campus"
    const val AVAILABLE_TITLE = "Update available"
    const val CHECKING = "Checking for updates"
    const val UP_TO_DATE = "You have the newest version."
    const val OFFLINE = "No internet. We will try again when you are back online."
    const val CHECK_FAILED = "Could not check for updates right now. We will try again later."
    const val UNREADABLE_RELEASE =
        "A new version is out, but its version number could not be read. Open the download page " +
            "and install it once from there."
    const val NO_FILE_YET = "The newest version has nothing to download yet. Try again later."

    const val DOWNLOADING = "Downloading"
    const val CHECKING_FILE = "Downloaded. Checking the file before installing."
    const val READY = "Ready to install"
    const val INSTALLING = "Installing"
    const val UPDATED = "Updated"

    const val ASK_ANDROID_ONCE = "Android will ask you to confirm this one install."
    const val INSTALLS_ITSELF = "This installs by itself. The app closes for a moment and comes back."
    const val NEEDS_INSTALL_PERMISSION =
        "Allow installs from this app in your phone settings, then tap Install."

    const val BUTTON_UPDATE = "Update"
    const val BUTTON_LATER = "Later"
    const val BUTTON_SKIP = "Skip this version"
    const val BUTTON_CHECK_NOW = "Check now"
    const val BUTTON_UPDATE_NOW = "Update now"
    const val BUTTON_CANCEL = "Cancel"
    const val BUTTON_TRY_AGAIN = "Try again"
    const val BUTTON_INSTALL = "Install"
    const val BUTTON_ALLOW_AND_INSTALL = "Allow and install"
    const val BUTTON_OPEN_DOWNLOAD_PAGE = "Open the download page"
    const val BUTTON_COPY_ADDRESS = "Copy the address"
    const val BUTTON_DOWNLOAD_ON_DATA = "Download on mobile data"

    const val DOWNLOAD_STOPPED_UNKNOWN =
        "The download stopped before it finished. Tap Try again and it will carry on from where it stopped."
    const val DOWNLOAD_NOT_A_FILE =
        "The file that arrived was not an app, so it was deleted. Tap Try again."
    const val DOWNLOAD_WRONG_APP =
        "The file that arrived belongs to a different app, so it was deleted. Tap Try again."
    const val DOWNLOAD_OLDER =
        "The file that arrived was an older version, so it was deleted. Tap Try again."
    const val DOWNLOAD_CHANGED =
        "The file did not arrive the way it was published, so it was deleted and nothing was " +
            "installed. Tap Try again."
    const val DOWNLOAD_BUSY = "The download is busy right now. Try again in a minute."
    const val WAITING_FOR_WIFI =
        "Waiting for Wi-Fi. This update will download by itself the next time you are on Wi-Fi."
    const val WIFI_ONLY_TITLE = "Download updates only on Wi-Fi"
    const val WIFI_ONLY_SUBTITLE =
        "An update is about 13 MB. With this on, it waits for Wi-Fi instead of using your mobile " +
            "data, and you can still download it on data from the update screen."
    const val DOWNLOAD_FAILED = "Could not download the update right now. Try again in a moment."
    const val DOWNLOAD_TOO_BIG =
        "That file is far bigger than this app should ever be, so nothing was kept. Tap Try again."
    const val FILE_GONE = "The downloaded update is no longer on this phone. Tap Update to get it again."
    const val INSTALL_FAILED = "The update could not be installed. Tap Install to try again."
    const val INSTALL_CANCELLED = "The install was cancelled. Tap Install when you are ready."
    const val INSTALL_CONFLICT =
        "This version cannot be installed over the copy on this phone, because that copy came from " +
            "somewhere else. If you installed the app from another place before, uninstall that " +
            "copy first and then install this one. Or open the download page and install it once " +
            "from there."
    const val INSTALL_NEEDS_SPACE =
        "There is not enough free space to install the update. Free some space, then tap Install again."
    const val INSTALL_CONFIRM_NEEDED = "Tap Install again to open the confirmation."
    const val INSTALL_PROMPT_GONE = "Android could not show its confirmation. Tap Install to try again."
    const val INSTALL_BAD_FILE =
        "The downloaded update could not be used, so it was deleted. Tap Try again."
    const val INSTALL_TOO_OLD_BUILD =
        "This version of the app cannot install updates by itself on this phone. Open the download " +
            "page and install it once from there."
    const val INSTALLED_BUT_STILL_OLD =
        "The update was installed, but the app still reports the older version. Open the download " +
            "page and install this version once from there."

    const val NOTIFICATION_UPDATE_READY_TITLE = "A new version is ready"
    const val NOTIFICATION_UPDATED_TITLE = "ARSD Campus updated"
    const val NOTIFICATION_OPEN = "Open"

    const val OPEN_ITSELF_TITLE = "Open the app when an update finishes"
    const val OPEN_ITSELF_SUBTITLE =
        "After an update, the app can open itself instead of waiting for you to find it. Android " +
            "asks once for this, and only when the screen is off or locked does it open without a tap."
    const val OPEN_ITSELF_ON = "On. The app opens itself when an update finishes."
    const val OPEN_ITSELF_OFF = "Off. After an update, tap the notification to open the app."
    const val OPEN_ITSELF_ASK = "Let the app open itself when an update finishes"
    const val OPEN_ITSELF_WHY =
        "Android can bring the app back by itself after an update, but it needs your permission " +
            "once. Without it, a notification waits for you instead."
    const val OPEN_ITSELF_SETTINGS_MISSING =
        "This phone has no setting for that, so an update ends with a notification to tap."

    /** The name of each step, for a reader who asks where the update is. */
    fun stageLabel(stage: UpdateStage): String = when (stage) {
        UpdateStage.Idle -> ""
        UpdateStage.Checking -> CHECKING
        UpdateStage.Downloading -> DOWNLOADING
        UpdateStage.Verifying -> CHECKING_FILE
        UpdateStage.ReadyToInstall -> READY
        UpdateStage.Installing -> INSTALLING
        UpdateStage.Failed -> CHECK_FAILED
    }

    /** How long ago the app last asked, said the way a person would say it. */
    fun checkedAgo(nowMillis: Long, checkedAtMillis: Long): String {
        if (checkedAtMillis <= 0L || checkedAtMillis > nowMillis) return "Not checked yet"
        val seconds = (nowMillis - checkedAtMillis) / 1000L
        return when {
            seconds < 60L -> "Checked just now"
            seconds < 3600L -> {
                val minutes = (seconds / 60L).toInt()
                "Checked $minutes ${if (minutes == 1) "minute" else "minutes"} ago"
            }
            seconds < 24L * 3600L -> {
                val hours = (seconds / 3600L).toInt()
                "Checked $hours ${if (hours == 1) "hour" else "hours"} ago"
            }
            seconds < 48L * 3600L -> "Checked yesterday"
            else -> {
                val days = (seconds / (24L * 3600L)).toInt()
                "Checked $days days ago"
            }
        }
    }

    fun skippedVersion(version: String): String =
        if (version.isBlank()) "You skipped this version. Tap to see it again."
        else "You skipped version $version. Tap to see it again."

    fun updatedTo(version: String): String =
        if (version.isBlank()) "The app is updated." else "Updated to version $version."

    fun pausedAt(percent: Int): String =
        "Download paused at $percent percent. Tap Update to carry on from there."

    fun progress(read: String, total: String, percent: Int, speed: String, eta: String): String {
        val parts = ArrayList<String>(5)
        parts.add("Downloading")
        if (read.isNotBlank() && total.isNotBlank()) parts.add("$read of $total")
        parts.add("$percent percent")
        if (speed.isNotBlank()) parts.add(speed)
        if (eta.isNotBlank()) parts.add(eta)
        return parts.joinToString(", ")
    }

    fun needsSpaceForDownload(needed: String, free: String): String =
        "This update needs about $needed free to download and install, and this phone has $free " +
            "free. Free some space, then tap Try again."

    fun stoppedAt(read: String, total: String): String =
        "The download stopped at $read of $total. Tap Try again and it will carry on from there."

    /** What a download will cost in data, said before it starts rather than after. */
    fun meteredWarning(size: String): String =
        if (size.isBlank()) "This download will use your mobile data."
        else "This download will use about $size of your mobile data."

    fun downloadAvailable(version: String, size: String): String = when {
        version.isBlank() && size.isBlank() -> "A newer version of the app is ready to install."
        size.isBlank() -> "Version $version is ready to install."
        else -> "Version $version is ready. About $size to download."
    }

    fun updateReadyNotification(version: String): String =
        if (version.isBlank()) "A newer version is ready. Tap to see what changed and install it."
        else "Version $version is ready. Tap to see what changed and install it."

    fun updatedNotification(version: String): String =
        if (version.isBlank()) "The update is installed. Tap to open the app."
        else "Version $version is installed. Tap to open the app."

    fun installingLine(installsItself: Boolean): String =
        if (installsItself) INSTALLS_ITSELF else ASK_ANDROID_ONCE
}
