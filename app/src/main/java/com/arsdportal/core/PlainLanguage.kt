package com.arsdportal.core

/**
 * One place that turns a failure into a sentence a student can act on.
 *
 * A status code, an exception's class and an address are facts for the local log. They are not
 * the student's language: a bare status number tells a student nothing they can do, and it reads
 * as if the app broke rather than the college's site. Every screen that shows a failure asks here,
 * so the wording is the same everywhere and no exception text reaches a screen.
 *
 * Nothing in this file names a code, a host or an exception. The tests check that.
 */
object PlainLanguage {

    /** The college's site answered, but not with a page the app can use. */
    fun portalUnavailable(httpCode: Int): String = when {
        httpCode == 429 ->
            "The college's site is getting too many requests just now. Wait a few minutes, then try again."
        httpCode == 401 || httpCode == 403 ->
            "The college's site would not let this request through. Sign in again, then try once more."
        httpCode == 404 ->
            "That page is not on the college's site any more. A newer version of the app may know where it went."
        httpCode in 500..599 ->
            "The college's site is having a problem of its own. Try again in a few minutes."
        else ->
            "The college's site did not answer properly. Try again in a few minutes."
    }

    /** The phone could not reach the site at all. */
    const val NO_CONNECTION =
        "The phone could not reach the college's site. Check your internet connection, then try again."

    /** Anything the app did not expect. It never carries the exception's own words. */
    const val SOMETHING_WENT_WRONG = "Something went wrong on this phone. Try again."

    /** A PDF the app was asked to write and could not. */
    const val PDF_NOT_WRITTEN =
        "The PDF could not be written on this phone. Check that there is free space, then try again."

    /** A file the app was asked to save and could not. */
    const val FILE_NOT_SAVED =
        "The file could not be saved to this phone. Check that there is free space, then try again."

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
                "The app stopped a request it could not make safely. Try again, and sign in again if it keeps happening."
            }
        is NetworkUnavailableException -> NO_CONNECTION
        is CertificateProblemException ->
            "The college's site could not be verified, so the app stopped there. This is usually temporary; try again later."
        is SessionExpiredException ->
            "Your session with the college ended. Sign in again to refresh."
        is LoginFailedException ->
            failure.message?.takeIf { it.isNotBlank() } ?: "The college did not accept that sign-in."
        is DocumentTooLargeException ->
            failure.message?.takeIf { it.isNotBlank() }
                ?: "That file is too large to open in the app."
        is java.io.IOException -> NO_CONNECTION
        else -> SOMETHING_WENT_WRONG
    }
}
