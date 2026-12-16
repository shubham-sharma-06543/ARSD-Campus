package com.arsdportal.data

/**
 * Centralized institutional disclaimer, developer story, Notice to College Administration,
 * Privacy Policy, and Terms of Use. Kept honest and aligned strictly with actual app behavior.
 *
 * The student-facing text here was rewritten against the shipped code. Every factual sentence in it
 * was checked against this app: the keys, the plain files, the hosts the app contacts, what signing
 * out deletes, and what the cache keeps. If a sentence here stops being true, it changes here first.
 */
object LegalContent {

    /**
     * Who helped, said plainly: a name and what the person did, and nothing about them that they
     * did not choose to have written here.
     */
    val credits = """
        Ankit Pal - app tester. He looks at the design and suggests new ideas.

        Yash Deval - accessibility tester. He goes through the app's interface and reports what works and what does not with a screen reader. He is a B.A. (Hons) Political Science student.

        Thank you, Ankit. Thank you, Yash.
    """.trimIndent()


    /**
     * The version of the legal text a student has accepted. It is bumped whenever a sentence in the
     * privacy policy, the terms or the disclaimer changes in a way a student should read again.
     */
    const val CURRENT_LEGAL_VERSION = 2

    const val TAGLINE = "Built by a student at ARSD · The college does not run this app"
    const val DEVELOPER_EMAIL = "mailto:shubham.ss06543@gmail.com"
    const val OFFICIAL_WEBSITE = "https://arsdcollege.ac.in/"
    const val OFFICIAL_PORTAL = "https://arsdcollege.in/Internet/Student/Login.aspx"

    // The same paragraph is used on the sign-in dialog and on About, so it has to stand on its own.
    // It deliberately does not name the developer: the one sentence that names him belongs on About
    // and on the welcome screen, and nowhere else, and About prints it directly above this.
    // Rendered as plain prose, one paragraph per line: About prints these lines as they are.
    val aboutDeveloper: String = """
        This app was built by a student at Atma Ram Sanatan Dharma College, as a personal project, for other students of the college. The college does not run it, and it is not an official app. The aim is simple: the things a student needs every day, in one place, without fighting the portal on a phone.
    """.trimIndent()

    val whyCreated: String = """
        ARSD Campus shows your attendance, marks, timetable, papers and exam dates, most of it read from the college's own student portal through your own login. It started because several parts of the portal are slow and awkward on a phone, and because the things a student needs each week are scattered across the portal, the college website, the university's exam site and a Telegram channel.

        For anything that changes your record, the app opens the college's own page with you already signed in. It never changes your record itself.
    """.trimIndent()

    val noticeToAdministration: String = """
        This app signs in to the student portal with each student's own credentials, on the student's own instruction, and reads that student's own record. It does not read another student's data, it does not change any record, and for anything that changes a record it opens the college's own page. It is a personal student project with no commercial interest.

        There is no intention to harm, misuse or misrepresent the college, or to interfere with its platforms. It respects the administration and its policies, and any part of the app can be discussed, changed or withdrawn if the college asks.
    """.trimIndent()

    val privacyPolicy: String = """
        ## What this app keeps on your phone

        Your roll number, name, college course and semester. Your portal password and the session cookie the portal gives you. Your attendance, marks, timetable, exam dates, paper list and teacher list. The photograph the portal shows for you. Any portal document you save in the app.

        All of this is encrypted, using a key that is generated inside your phone's keystore and does not leave it. Your display preferences and the app's settings are encrypted the same way. Your photograph and signature are sealed with a second key of the same kind, and saved portal documents with a third.

        One consequence you should know: because the app keeps your password, it can refresh your record without asking you to sign in again. That is why it works offline and why a background check can run. On a phone that has been rooted, this protection is weaker than on a normal phone.

        ## What is not encrypted

        Three small things are kept as ordinary files inside the app's own storage, which other apps cannot read: the last crash note, a short log of background checks, and a count of notifications. None of them holds your name, your roll number or your marks.

        ## What leaves your phone

        Your requests to the college's student portal, arsdcollege.in, signed in as you, using your own session. These are the only requests that carry your login.

        Anonymous requests, with no login attached, to the college's public website (arsdcollege.ac.in and www.arsdcollege.in), to the University of Delhi's exam pages and library servers (exam.du.ac.in, misc.exam.du.ac.in, crl.du.ac.in, durslt.du.ac.in, slc.uod.ac.in and related Delhi University sites), to a study notes library at egyankosh.ac.in, and to another college's library server that hosts previous year papers.

        Anonymous requests to GitHub, for the app's update check and for the updates channel the app shows. That channel is the developer's own, written by him on his own Telegram channel and mirrored into the app's repository; it is not a college feed.

        Your phone's notification token, sent to divyaability.org, the DivyaAbility Foundation's server, so that announcements can reach you. This happens only after you allow notifications. The token is a delivery address for your phone. It carries no name, no roll number and no marks, and the app never reads anything back from that server. Google's Firebase service, which delivers notifications, also receives the information it needs to reach your phone.

        Links you tap yourself, such as the scholarship portal or the e-District portal, open in the app's browser and go where you send them.

        ## What this app never collects

        Your contacts, your location, your messages, your call log, the other apps on your phone, your files outside the app, your camera and your microphone. The app does not ask for any of these permissions. There is no analytics, no advertising and no crash reporting service, and the app has no account for you to create.

        ## How long things are kept

        Your record and your documents stay on your phone until you sign out or clear the app's storage. Saved portal documents are dropped oldest first once the app is holding twenty five of them or forty megabytes. Your notification token stays on the notification server until it expires, or until the app tells the server to delete it when you sign out.

        An exported report is a normal PDF in your Downloads folder. It is yours, it is not encrypted, and the app cannot delete it for you.

        ## How to delete everything

        Signing out deletes your record, your photograph, your saved documents, the crash note and the notification token from your phone, clears the app's browser cookies, tells the notification server to forget the token, and asks Firebase to delete this phone's token. Clearing the app's storage in your phone's Settings removes everything else the app holds. Your exported PDF stays in Downloads until you delete it.
    """.trimIndent()

    val termsOfUse: String = """
        ## What this app is for

        Personal use by students of Atma Ram Sanatan Dharma College. It is free, it has no ads, and it is not for resale or for presenting college data as your own service.

        ## Your account

        You sign in with your own roll number, name and portal password, and you use your own account only. The app keeps your password on your phone, encrypted, so it can refresh your record without asking again. Signing out removes it.

        ## The background check

        If you turn on the background check, the app signs in to the portal on the interval you choose and looks for a change in your record. It is off until you turn it on, and you can set it to never.

        ## No promise of availability

        The app is offered as it is. It may be unavailable, and it may show a figure the college's own page would show differently. For anything that changes your record, the college's page is the authority, and the app opens it for you signed in.

        ## Changes

        Features may change and a feature may be withdrawn. The app is not affiliated with the college, and if the college asks for a change, or for the app to stop, the app follows.

        ## Misuse

        Do not use the app to attack, overload or probe the college's systems, to reach another student's record, to copy the college's material for commercial use, or to break any law.
    """.trimIndent()

    val disclaimerAndPurpose: String = """
        ## Not an official app

        ARSD Campus is not affiliated with, endorsed by, or an official application of Atma Ram Sanatan Dharma College or the University of Delhi. The college's name, marks and crest belong to the college. The crest appears on this app's About screen only, to say which college the app is for.

        ## Where the numbers come from

        Most of what the app shows is read from the college's own pages through your own signed-in session. Exam dates come from the university's published date sheets, matched to the paper codes your portal already shows. The timetable comes from the college's public timetable pages. Previous year papers come from a public paper library. Some pages are kept as offline copies after an earlier read, and the app marks them as saved when it shows them. When the app cannot read something, it says so instead of showing a guess.

        Two things are worked out rather than read: the attendance planner projects what a future absence or attendance would do to your percentage, and the exam match infers which sitting is yours from your paper code and your semester. Both are marked as such on the screen. Everything else is shown as the college or the university published it.

        ## Built by a student

        This is a personal student project, made because parts of the portal are slow and awkward on a phone. It is offered to other students free of charge.
    """.trimIndent()

    /** Who made the app, why, and how to reach him. Rendered as plain prose, then the build line. */
    val aboutUs: String = """
        Built by Shubham Sharma, a student of Atma Ram Sanatan Dharma College, University of Delhi. Contact him at shubham.ss06543@gmail.com for a bug, a question, or anything the college would like changed.
    """.trimIndent()

    /** Every permission the app asks for, why, and what a refusal costs. */
    val permissionsAndDeletion: String = """
        ## Permissions this app asks for

        Internet. To reach the college, the university and the update check. Without it there is nothing to show.

        Network state. To tell you when you are offline instead of blaming the college.

        Notifications, on Android 13 and newer. For a change in your record, an exam reminder, a post from the channel, a finished download and a new version. This is also the permission that lets your phone register for notifications. Without it the app keeps working and simply stays quiet.

        Battery optimisation exemption. Offered to any signed-in student, so a background check or a reminder is not held back by power saving. You can refuse it, and a check may then run late.

        Biometric unlock. Only if you turn the app lock on.

        Install unknown apps. Offered to any signed-in student, so an update you downloaded can be installed. You can refuse it and install the update yourself from Downloads.

        Storage, on Android 9 and older only. To write an exported report into your Downloads folder.

        ## Deleting your data

        Signing out deletes your record, your photograph, your saved documents, the crash note and the notification token from your phone, and tells the notification server to forget the token. Clearing the app's storage in Settings, or uninstalling the app, removes everything else. An exported report is a file you made, in Downloads, and stays until you delete it.
    """.trimIndent()
}
