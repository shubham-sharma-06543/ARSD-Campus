package com.arsdportal.core

/**
 * How often the app may ask GitHub whether a newer version is out.
 *
 * GitHub's release API answers 60 requests an hour to one address without a token, and the
 * college's Wi-Fi puts every student behind one address. A phone that asked on every open spent
 * that budget on a handful of students and the rest saw "could not check for updates".
 *
 * So: an automatic check at most every six hours, a manual tap at most every five minutes, and
 * after GitHub says the limit is reached, an hour of quiet before asking again. The answer is kept
 * either way, so the banner still shows what the last check found.
 */
object UpdateCheckPolicy {

    const val AUTOMATIC_MIN_GAP_MS = 6 * 60 * 60 * 1000L
    const val MANUAL_MIN_GAP_MS = 5 * 60 * 1000L
    const val RATE_LIMIT_COOLDOWN_MS = 60 * 60 * 1000L

    fun automaticDue(lastCheckAt: Long, now: Long): Boolean =
        lastCheckAt <= 0L || now - lastCheckAt >= AUTOMATIC_MIN_GAP_MS

    fun manualDue(lastCheckAt: Long, now: Long): Boolean =
        lastCheckAt <= 0L || now - lastCheckAt >= MANUAL_MIN_GAP_MS

    fun inCooldown(cooldownUntil: Long, now: Long): Boolean = cooldownUntil > now

    fun cooldownUntil(now: Long): Long = now + RATE_LIMIT_COOLDOWN_MS
}
