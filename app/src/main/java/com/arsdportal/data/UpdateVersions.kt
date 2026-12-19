package com.arsdportal.data

/**
 * Reads version names and release tags, and says which one is newer.
 *
 * Releases here are tagged `v4.2.1` while the app calls itself `4.2.1`, so the two have to be
 * comparable without caring about the leading letter. The comparison is by number, segment by
 * segment, which is the only way `4.10` comes out newer than `4.9` instead of older. A plain
 * string compare would stop every update after 4.9 and nothing would ever say so.
 */
object UpdateVersions {

    /** A whole string that is just a version, such as `4.2.1` or `5`. */
    private val PLAIN = Regex("\\d+(\\.\\d+)*")

    /** A version inside a longer name, such as `ARSD-Campus-v4.2.1`. One dot is required. */
    private val DOTTED = Regex("\\d+(\\.\\d+)+")

    /**
     * The version inside a tag, or an empty string when there is none to read.
     *
     * `v4.2.1`, `V4.2.1`, ` 4.2.1 ` and `.../releases/tag/v4.2.1` all give `4.2.1`, and a longer
     * name keeps its last dotted number. A tag with no readable version gives nothing: the caller
     * must then say it could not read the release rather than report the app as up to date, since
     * a tag this cannot read is exactly how updates would stop without anyone noticing.
     */
    fun normalize(raw: String): String {
        val trimmed = raw.trim().substringAfterLast('/').trim()
        if (trimmed.isEmpty()) return ""
        val bare = trimmed.removePrefix("v").removePrefix("V").trim()
        if (PLAIN.matches(bare)) return bare
        return DOTTED.find(bare)?.value.orEmpty()
    }

    /** The number segments of a version, or an empty list when there is no version in it. */
    fun parts(raw: String): List<Int> {
        val cleaned = normalize(raw)
        if (cleaned.isEmpty()) return emptyList()
        return cleaned.split('.').map { segment -> segment.toIntOrNull() ?: 0 }
    }

    /**
     * Positive when [remote] is newer than [current], negative when older, zero when they are the
     * same. A string with no readable version compares equal to everything, so callers check
     * [normalize] first and treat an unreadable tag as its own case.
     */
    fun compare(remote: String, current: String): Int {
        val remoteParts = parts(remote)
        val currentParts = parts(current)
        if (remoteParts.isEmpty() || currentParts.isEmpty()) return 0
        val longest = maxOf(remoteParts.size, currentParts.size)
        for (index in 0 until longest) {
            val remotePart = remoteParts.getOrElse(index) { 0 }
            val currentPart = currentParts.getOrElse(index) { 0 }
            if (remotePart != currentPart) return remotePart.compareTo(currentPart)
        }
        return 0
    }

    fun isNewer(remote: String, current: String): Boolean = compare(remote, current) > 0

    /**
     * The oldest app build number that Android will let install itself without a tap on the
     * Android version given.
     *
     * Android raises this floor with almost every release, so it is kept here as a table a test
     * can read rather than as a comment nobody runs. Zero means this Android version has no
     * silent install at all, which is everything before Android 12.
     *
     * Source: SessionParams.setRequireUserAction, which lists the target level each Android
     * version requires for USER_ACTION_NOT_REQUIRED to be honoured.
     */
    fun minimumTargetSdkForSilentInstall(deviceSdk: Int): Int = when {
        deviceSdk < 31 -> 0
        deviceSdk == 31 -> 29
        deviceSdk == 32 -> 29
        deviceSdk == 33 -> 30
        deviceSdk == 34 -> 31
        deviceSdk == 35 -> 33
        deviceSdk == 36 -> 34
        deviceSdk == 37 -> 35
        // A later Android will want more than this build asks for, so the app falls back to the
        // ordinary confirmation instead of promising a quiet install it cannot deliver. Raise
        // this the day compileSdk moves past 35.
        else -> 36
    }

    /**
     * Whether Android can install this app's own update without the student tapping anything.
     * Holding the permission and asking for no user action are both required; either one missing
     * means the ordinary confirmation appears, which is handled rather than treated as failure.
     */
    fun silentInstallAllowed(deviceSdk: Int, targetSdk: Int, holdsPermission: Boolean): Boolean {
        if (!holdsPermission) return false
        val floor = minimumTargetSdkForSilentInstall(deviceSdk)
        if (floor == 0) return false
        return targetSdk >= floor
    }
}
