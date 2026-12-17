package com.arsdportal.ui.login

/**
 * Why the sign-in screen is showing a failure.
 *
 * A refused password and a college site that did not answer are not the same news, and they ask
 * different things of a student: one is a field to correct, the other is a wait. The screen shows
 * them differently, so the difference is carried as a kind rather than read back out of a sentence.
 */
enum class LoginErrorKind {
    NONE,

    /** The college's sign-in page answered and refused these details. */
    REJECTED,

    /** Nothing came back from the college: no connection, or the site did not answer. */
    UNREACHABLE,

    /** Anything else, including a session that ended while the app was closed. */
    OTHER;

    /** This one belongs under the password field, because the field is what has to change. */
    val onPasswordField: Boolean get() = this == REJECTED

    /** This one belongs in the banner above the button: the fault is not in what was typed. */
    val inBanner: Boolean get() = this == UNREACHABLE || this == OTHER
}
