package com.arsdportal.data

/**
 * Keeps one tap from becoming two screen changes.
 *
 * Screens here change without an animation, so a second tap that arrives just after the first
 * lands on the screen that replaced the one it was aimed at: a quick double tap opens the tapped
 * row and then whatever the new screen has put under the same finger. Nothing else in the app
 * swallows that second tap, so it is dropped in one place instead of in every row.
 *
 * The first tap of a burst is always let through. Only a repeat inside [windowMillis] is refused,
 * and a tap that the app never acted on leaves nothing behind, so a tap that does nothing is not
 * made worse by this.
 */
class ActivationGuard(private val windowMillis: Long = 450L) {

    private var lastAcceptedAtMillis: Long? = null

    /** True when this activation may go ahead. */
    fun allow(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val last = lastAcceptedAtMillis
        if (last != null && nowMillis - last < windowMillis) return false
        lastAcceptedAtMillis = nowMillis
        return true
    }

    /** Forgets the last activation, for a fresh screen or a test. */
    fun reset() {
        lastAcceptedAtMillis = null
    }
}
