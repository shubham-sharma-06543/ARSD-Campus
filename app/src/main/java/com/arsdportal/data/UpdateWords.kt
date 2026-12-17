package com.arsdportal.data

/**
 * Every sentence the update flow says to a student, in one place.
 *
 * The rule this file exists for: nothing here names a file type, a permission, a hash or a
 * package. A student reading the update card is told what happened and what to do next, and
 * nothing else. `UpdateWordingTest` reads this list and fails if one of those words comes back, so
 * the promise survives the next change to the updater.
 *
 * Version numbers are the one exception, and they are deliberate: the card's summary line, the
 * notification and the "Update ready (version 2.6.0)" line in You all name the version, because a
 * student compares it with the one on the app they are running. Those come from the release rather
 * than from this file, so no sentence here has to carry a number itself.
 *
 * The sentences for a step that is going right live here too, because the card, the row on Home
 * and the notification have to agree with each other.
 */
object UpdateWords {

    // ---- The card ----

    /** The one line at the top of the update card. */
    const val CARD_TITLE = "A new version is ready"

    const val WHATS_NEW = "What's new"

    /** Said once, before the download starts, so the app closing is not a surprise. */
    const val APP_CLOSES = "The app closes to install the update and opens again by itself."

    /** The phone's own permission, in one line, with the button that opens its page. */
    const val INSTALL_PERMISSION =
        "Your phone needs your OK once, so this app can install its own updates. " +
            "Nothing else on your phone changes."
    const val OPEN_SETTING = "Open the setting"

    /**
     * The app has spent the requests one address gets in an hour. Nothing is wrong with the phone,
     * so the sentence does not blame it, and it says when to come back.
     */
    const val CHECK_REFUSED =
        "Could not check for updates right now. This phone has asked too many times in the last " +
            "hour. Try again in a little while."

    const val CHECK_OFFLINE = "You are offline. Connect to the internet to check for updates."

    const val CHECK_AGAIN_SHORTLY = "Checked a few minutes ago. Try again shortly."

    const val NEWEST = "You are on the newest version."

    const val INSTALL_NOT_STARTED = "The install could not be started. Tap Install again."

    const val INSTALL_STOPPED = "The update stopped before it finished. Tap Try again. " +
        "What happened is on the Diagnostics row in Settings."

    const val READING_CHANGES = "Reading what changed in this version."

    const val NO_CHANGES_LISTED = "This version does not list its changes."

    // ---- While it works ----

    const val VERIFYING = "Downloaded. Checking the file before installing."

    const val WAITING_FOR_PHONE = "Waiting for your OK on the phone's install screen."

    // True wherever it appears: in the normal flow the download goes straight on to the phone's
    // own install screen, and after a restart the Install button under this line starts the same
    // hand-over. Either way the confirmation is the phone's, not the app's.
    const val READY_TO_INSTALL =
        "Downloaded and checked. The install carries on in the phone's own screen, where you " +
            "confirm it."

    /** Announced in whole steps, so a screen reader hears a few lines and not a hundred. */
    fun progress(percent: Int): String = "Downloading, $percent percent done."

    // ---- When it stops ----

    fun notEnoughSpace(needed: String, free: String): String =
        "There is not enough space on this phone for this update. It needs about $needed and " +
            "$free is free. Free some space, then tap Try again."

    /** Nothing arrived at all, so there is no size to quote and no place to carry on from. */
    const val STOPPED_BEFORE_ANYTHING = "The download stopped before anything arrived. Tap Try again."

    fun stoppedPartWay(done: String, total: String): String =
        if (done.isBlank()) {
            // A size of zero formats as an empty string, and "stopped at  of 12.3 MB" is not a
            // sentence a student should read. The zero case has its own words.
            STOPPED_BEFORE_ANYTHING
        } else {
            "The download stopped at $done of $total. Tap Try again to carry on from there."
        }

    const val DOWNLOAD_FAILED = "The download did not finish. Tap Try again."

    const val SERVER_BUSY = "The download server is busy right now. Wait a minute, then tap Try again."

    const val SERVER_REFUSED =
        "The update could not be downloaded just now. Try again in a few minutes."

    const val TOO_LARGE =
        "This update is larger than the app will download. Install it once from the app's " +
            "updates page instead."

    const val NOT_AN_UPDATE = "What arrived was not an update, so it was removed. Tap Try again."

    const val CHANGED_ON_THE_WAY =
        "The downloaded update did not match the copy the app published, so it was removed and " +
            "nothing was installed. Tap Try again."

    const val UNREADABLE =
        "The downloaded update could not be read on this phone, so nothing was installed. " +
            "Tap Try again."

    const val NOT_OURS = "That file is not an ARSD Campus update, so nothing was installed."

    const val OLDER =
        "The update offered is older than the app on this phone, so it was not installed. " +
            "Check for updates again later."

    const val DIFFERENT_SIGNATURE =
        "This update is not signed the same way as the app on this phone, so it was not " +
            "installed. Install the update once from the app's updates page."

    const val NO_FILE = "The update is no longer on this phone. Download it again."

    const val INSTALL_FAILED = "The update could not be installed. Tap Install again."

    /**
     * The app on the phone came from somewhere else, so no download can replace it. Uninstalling
     * is not offered as the way out: that would take the student's sign-in and synced record with
     * it, and installing once from the page keeps both.
     */
    const val INSTALL_FROM_ELSEWHERE =
        "The app on this phone was installed from somewhere else, so this update cannot replace " +
            "it. Install the update once from the app's updates page, and keep this copy."

    const val INSTALL_CANCELLED = "Nothing was installed. Tap Install when you are ready."

    const val NOT_ENOUGH_SPACE_TO_INSTALL =
        "There is not enough space on this phone to install the update. Free some space, then " +
            "tap Install again. The download is still here."

    const val INSTALL_UNUSABLE =
        "The downloaded update cannot be installed on this phone. Download it again."

    const val INSTALLER_UNAVAILABLE =
        "The phone's install screen did not open. Tap Install again."

    const val NO_BROWSER =
        "No browser opened on this phone. Copy the address, then open it on a phone or computer " +
            "that has one and install the update from there."

    const val COPY_ADDRESS = "Copy the address"

    const val ADDRESS_COPIED = "Address copied. It is on the clipboard now."

    const val COPY_FAILED =
        "Could not copy the address. The address is below. Select it and copy it, or open the " +
            "ARSD Campus updates page in a browser on another device."

    const val OPEN_UPDATES_PAGE = "Open the updates page"

    const val LATER = "Later"

    const val SKIP_VERSION = "Skip this version"

    const val CANCEL = "Cancel"

    /** A failure the app could not describe in its own words. Never the exception's own text. */
    const val STOPPED_UNEXPECTEDLY = INSTALL_STOPPED

    fun finished(version: String): String =
        if (version.isBlank()) "The update is installed." else "Version $version is installed."
}
