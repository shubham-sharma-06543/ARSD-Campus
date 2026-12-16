package com.arsdportal.core

/**
 * A count and the word it counts, agreeing in number: "1 notice", "3 notices".
 *
 * Written once because it was wrong in six places at the same time: a screen that said "1 notices"
 * or "1 of 3 papers have marks" reads as a machine talking, and a student notices that before they
 * notice anything else on the screen.
 */
fun counted(count: Int, singular: String, plural: String = singular + "s"): String =
    "$count ${if (count == 1) singular else plural}"
