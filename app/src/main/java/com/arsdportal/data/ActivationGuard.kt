package com.arsdportal.data

/**
 * Keeps one tap from becoming two screen changes, without ever eating a deliberate tap elsewhere.
 *
 * Screens here change without an animation, so a second tap on the same spot lands on the screen
 * that replaced the one it was aimed at: a quick double tap opens the tapped row and then whatever
 * the new screen has put under the same finger. That is the bug this guards against.
 *
 * It refuses an activation only when both hold: it arrives inside [windowMillis] of one the app
 * acted on, and it lands within [slopPx] of where that one landed. A fast but deliberate tap
 * somewhere else, such as the Notices tab and then a notice row, is always let through. So is a
 * tap whose position was never seen, because refusing a tap the app cannot explain is worse than
 * letting a rare double tap through.
 *
 * The first tap of a burst is always let through.
 */
class ActivationGuard(
    private val windowMillis: Long = 350L,
    private val slopPx: Float = 0f
) {

    private var lastAcceptedAtMillis: Long? = null
    private var lastAcceptedX = 0f
    private var lastAcceptedY = 0f
    private var lastAcceptedHadPoint = false
    private var lastAcceptedKey: Any? = null
    private var pointerX = 0f
    private var pointerY = 0f
    private var pointerSeen = false

    /** Remembers where the finger went down, so a repeat can be told from a tap elsewhere. */
    fun notePointer(x: Float, y: Float) {
        pointerX = x
        pointerY = y
        pointerSeen = true
    }

    /**
     * True when this activation may go ahead.
     *
     * [key] is what the tap asks for: a tab, a route, a notice. Only a repeat of the same request
     * at the same place inside the window is refused, because that is one gesture arriving twice.
     * A different request is always allowed, however quickly it follows.
     */
    fun allow(nowMillis: Long = System.currentTimeMillis(), key: Any? = null): Boolean {
        // A finger-down is spent by the activation it belongs to. An activation that arrives
        // without a fresh one of its own, such as a tap on the tab bar while the pointer listener
        // only covers the content area, is then position-unknown and is let through rather than
        // compared with the last tap it never replaced. This also keeps the guard correct if the
        // listener is ever moved.
        val hadPointer = pointerSeen
        pointerSeen = false
        val last = lastAcceptedAtMillis
        val withinWindow = last != null && nowMillis - last < windowMillis
        if (withinWindow && key == lastAcceptedKey && hadPointer && lastAcceptedHadPoint &&
            distanceSquared(pointerX, pointerY, lastAcceptedX, lastAcceptedY) <= slopPx * slopPx
        ) {
            return false
        }
        lastAcceptedAtMillis = nowMillis
        lastAcceptedKey = key
        lastAcceptedHadPoint = hadPointer
        if (hadPointer) {
            lastAcceptedX = pointerX
            lastAcceptedY = pointerY
        }
        return true
    }

    /** Forgets the last activation, for a fresh screen or a test. */
    fun reset() {
        lastAcceptedAtMillis = null
        lastAcceptedHadPoint = false
        pointerSeen = false
    }

    private fun distanceSquared(x1: Float, y1: Float, x2: Float, y2: Float): Float {
        val dx = x1 - x2
        val dy = y1 - y2
        return dx * dx + dy * dy
    }
}
