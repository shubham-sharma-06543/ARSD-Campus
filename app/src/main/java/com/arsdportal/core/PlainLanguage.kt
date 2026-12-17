package com.arsdportal.core

/**
 * One place that turns a failure into a sentence a student can act on.
 *
 * A status code, an exception's class and an address are facts for the local log. They are not
 * the student's language: a bare status number tells a student nothing they can do, and it reads
 * as if the app broke rather than the college's site. Every screen that shows a failure asks here,
 * so the wording is the same everywhere and no exception text reaches a screen.
 *
 * The voice is short, human and never blames the student. A failure that trying again will fix
 * opens with [OOPS]; a failure that needs the student to do something (sign in again, free space,
 * check their password) is said plainly and seriously, because a cheerful opener over a real
 * problem reads as though the app is not taking it seriously.
 *
 * Nothing in this file names a code, a host or an exception. The tests check that.
 */
object PlainLanguage {

    /**
     * The friendly opener, used only where the failure is small and trying again is the whole fix.
     * It is a word on its own sentence, so a screen reader reads it as one short breath before the
     * fact rather than as part of it.
     */
    private const val OOPS = "Oops."

    /** The college's own site, in words a student uses. Never its address. */
    private const val COLLEGE_SITE = "the college's website"

    /** The college's site answered, but not with a page the app can use. */
    fun portalUnavailable(httpCode: Int): String = when {
        httpCode == 429 ->
            "$OOPS $COLLEGE_SITE is getting too many visits just now. Wait a few minutes, then try again."
        httpCode == 401 || httpCode == 403 ->
            "The college's website would not let the app in. Sign in again, then try once more."
        httpCode == 404 ->
            "That page is not on $COLLEGE_SITE any more. A newer version of the app may know where it went."
        httpCode in 500..599 ->
            "$OOPS $COLLEGE_SITE is having a problem of its own. Try again in a few minutes."
        else ->
            "$OOPS $COLLEGE_SITE did not answer properly. Try again in a few minutes."
    }

    /** The phone could not reach the site at all. */
    const val NO_CONNECTION =
        "Oops. The phone could not reach the college's website. Check your internet connection, then try again."

    /** Anything the app did not expect. It never carries the exception's own words. */
    const val SOMETHING_WENT_WRONG = "Oops. Something went wrong on this phone. Try again."

    /** A PDF the app was asked to write and could not. */
    const val PDF_NOT_WRITTEN =
        "The PDF could not be written on this phone. Check that there is free space, then try again."

    /** A file the app was asked to save and could not. */
    const val FILE_NOT_SAVED =
        "The file could not be saved to this phone. Check that there is free space, then try again."

    /**
     * The college ended the student's sign-in. Serious and plain: there is nothing wrong with
     * the phone, and the one thing that fixes it is signing in again.
     */
    const val SESSION_ENDED = "The college ended your sign-in. Sign in again to refresh."

    /**
     * The college's site could not be proved genuine, so the app stopped before sending anything.
     * Said plainly: this is a safety decision, not a hiccup, and it must not sound like one.
     */
    const val CERTIFICATE_PROBLEM =
        "The app could not confirm that the college's website is genuine, so it stopped there. " +
            "Try again later, and use the portal in a browser if it keeps happening."

    /** The college did not accept the sign-in details. Plain, with the one thing to check. */
    const val SIGN_IN_REJECTED =
        "The college did not accept that roll number and password. Check them, then try again."

    /** A refresh of the student's own record that did not come back. Small and recoverable. */
    const val COULD_NOT_REFRESH =
        "Oops. The college's portal did not answer just now. Try again in a moment."

    /** The app's own news channel could not be read. Small and recoverable. */
    const val COULD_NOT_READ_CHANNEL =
        "Oops. The app's news channel could not be read just now. Try again in a moment."

    /** The study notes search did not come back. Small and recoverable. */
    const val COULD_NOT_LOAD_NOTES =
        "Oops. Study notes could not be loaded. Check your connection, then try again."

    /** The department timetables list did not come back. Small and recoverable. */
    const val COULD_NOT_LOAD_TIMETABLES =
        "Oops. The department timetables could not be loaded. Try again in a moment."

    /**
     * The sentence for a failure that reached a screen. A failure the app itself wrote words for,
     * such as a rejected password, keeps those words: they are already written for a student.
     */
    fun forFailure(failure: Throwable): String = when (failure) {
        is PortalUnavailableException ->
            if (failure.httpCode > 0) {
                portalUnavailable(failure.httpCode)
            } else {
                // No code came back: the app itself stopped the request, for example because the
                // address it was about to use was not the college's.
                "Oops. The app stopped something it could not send safely. Try again, and sign in again if it keeps happening."
            }
        is NetworkUnavailableException -> NO_CONNECTION
        is CertificateProblemException ->
            // Said as the one fact a student can act on: the site was not reached securely, and
            // trying again is what to do. A transparency failure is named as its own case because
            // it is not a broken server and not a wrong password: the certificate itself is missing
            // a check this version of the phone requires, so waiting a few minutes may not be enough.
            if (failure.transparency) {
                "The college's site could not be reached securely: the proof of identity it carries is missing a check this version of Android now requires, so the app stopped there. Try again in a few minutes, or open the page in your browser."
            } else {
                "The college's site could not be reached securely, so the app stopped there. Try again in a few minutes."
            }
        is SessionExpiredException ->
            "The college ended your sign-in. Sign in again to refresh."
        is LoginFailedException ->
            failure.message?.takeIf { it.isNotBlank() } ?: SIGN_IN_REJECTED
        is DocumentTooLargeException ->
            failure.message?.takeIf { it.isNotBlank() }
                ?: "That file is too large to open in the app."
        is java.io.IOException -> NO_CONNECTION
        else -> SOMETHING_WENT_WRONG
    }
}
