package com.arsdportal.data

/**
 * Centralized institutional disclaimer, developer story, Notice to College Administration,
 * Privacy Policy, and Terms of Use. Kept honest and aligned strictly with actual app behavior.
 */
object LegalContent {

    const val CURRENT_LEGAL_VERSION = 1

    const val TAGLINE = "Built by a student at ARSD · The college does not run this app"
    const val DEVELOPER_EMAIL = "mailto:shubham.ss06543@gmail.com"
    const val OFFICIAL_WEBSITE = "https://arsdcollege.ac.in/"
    const val OFFICIAL_PORTAL = "https://arsdcollege.in/Internet/Student/Login.aspx"

    // The same paragraph is used on the sign-in dialog and on About, so it has to stand on its own.
    // It deliberately does not name the developer: the one sentence that names him belongs on About
    // and on the welcome screen, and nowhere else, and About prints it directly above this.
    val aboutDeveloper: String =
        "This app was built as a personal student project by a student at Atma Ram Sanatan Dharma College.\n\n" +
            "The app is for every student of the college. The aim is to make college information and services simpler to reach through one clear, reliable interface."

    val whyCreated: String =
        "ARSD Campus shows your attendance, marks, timetable and papers straight from the ARSD student portal. It is built by a student at ARSD, and the college does not run it.\n\n" +
            "It started because several parts of the portal are slow and awkward to work through on a phone. The aim is one clear place for the things a student needs every day, for every student of the college.\n\n" +
            "For anything that changes your record, the app opens the college's own page with you already signed in."

    val noticeToAdministration: String =
        "This application was developed as a personal student project with the sole intention of making the college's information and services easier to use for students.\n\n" +
            "There is no intention to harm the college, misuse its services, misrepresent its identity, or interfere with its official platforms.\n\n" +
            "The developer respects Atma Ram Sanatan Dharma College, its administration, faculty, staff, policies, and official digital platforms.\n\n" +
            "If the college administration has any concerns, objections, or suggestions regarding this project, the developer welcomes direct discussion and is willing to cooperate, modify features, or discontinue components where requested."

    val privacyPolicy: String =
        "## What is stored on your phone
" +
            "Your roll number, your name, your portal password and your portal session cookies. Your attendance, marks, timetable, exam dates, teacher list and saved question papers. Your photograph, if the portal has one. The portal documents you open, so they work offline. A local note of the last crash, so a failure can be read back on the Diagnostics row.
" +
            "## How it is protected
" +
            "The roll number, name, password, cookies and your academic record are encrypted with a key that is generated inside the phone's keystore and cannot be read out of it. Your photograph is encrypted with a second key of the same kind, and the saved portal documents with a third. The local crash note and ordinary display preferences are plain files inside the app's own storage, which another app cannot read.
" +
            "Your signature is not downloaded by this version. Anything left by an earlier version is deleted from the phone.
" +
            "## What leaves your phone
" +
            "Requests to the college's own sites (arsdcollege.in, arsdcollege.ac.in) and to the University of Delhi (du.ac.in), made as your own signed-in session. Requests to GitHub for the app's update check and for the college's public feed file. The notification token is sent to divyaability.org only when the phone's notification permission is granted, and it carries no name, no roll number and no record.
" +
            "Nothing else leaves the phone. There is no analytics, no advertising, no crash reporting service and no account with the developer.
" +
            "## What is never collected
" +
            "Contacts, location, messages, call logs, the other apps on your phone, your files outside the app, and anything from the microphone or camera. The app asks for none of them.
" +
            "## How long it is kept, and how to delete it
" +
            "Everything stays on your phone until you sign out or clear it. Signing out deletes your record, your photograph, your saved documents, the local crash note and the notification token, and asks Firebase to forget the token. Clearing the app's storage in the phone's Settings deletes the rest. There is no copy anywhere else to delete.
"

    val termsOfUse: String =
        "## What this app is for
" +
            "Personal, non-commercial use by students of Atma Ram Sanatan Dharma College. It is not for resale, not for a business, and not for presenting college data as your own service.
" +
            "## Your account, your credentials
" +
            "You sign in with your own roll number, name and portal password. Use your own account only. Never use another student's credentials, and do not share yours.
" +
            "## No promise of availability or accuracy
" +
            "The app is offered as it is. It may be unavailable, it may show a figure that the college's own page would show differently, and it may stop working if the college changes its website, its portal or its session handling. For anything that changes your record, the college's own page is the authority, and the app opens it for you signed in.
" +
            "## Changes to the app
" +
            "Features may change, and a feature may be withdrawn. The app is not affiliated with the college, and the college may ask for a change or for the app to stop; where that happens, the app follows.
" +
            "## Misuse
" +
            "Do not use the app to attack, overload or probe the college's systems, to reach another student's record, to copy the college's material for commercial use, or to break any law. Such use is not permitted and is not what this app is for.
"

    val disclaimerAndPurpose: String =
        "## Not an official app
" +
            "ARSD Campus is not affiliated with, endorsed by, or an official application of Atma Ram Sanatan Dharma College or the University of Delhi. The college's name, marks and crest belong to the college. The crest is shown on this app's About screen only to say which college the app is for.
" +
            "## Where the data comes from
" +
            "Every figure the app shows is read from the college's own pages through your own signed-in session, at the moment the app asks for it. The app does not invent, estimate or fill in a value the college has not published, and when it cannot read something it says so instead of showing a guess.
" +
            "## Built by a student
" +
            "This is a personal student project, made because parts of the portal are slow and awkward on a phone. It is offered to other students free of charge.
"

    /** Who made the app, why, and how to reach him. Version and build are added where it is shown. */
    val aboutUs: String =
        "## Who made it
" +
            "Built by Shubham Sharma, a student of Atma Ram Sanatan Dharma College, University of Delhi. A friend helped with the artwork.
" +
            "## Why
" +
            "Because the portal is slow and awkward to work through on a phone, and the things a student needs every day are scattered across it. The aim is one clear place for attendance, marks, timetable, papers and notices, for every student of the college, at no cost.
" +
            "## Contact
" +
            "Write to shubham.ss06543@gmail.com for a bug, a question, or anything the college would like changed.
" +
            "## This copy
" +
            "Version and build number are shown at the top of this screen.
"

    /** Every permission the app asks for, why, and what a refusal costs. */
    val permissionsAndDeletion: String =
        "## Permissions this app asks for
" +
            "**Internet.** To reach the college's sites, the update check and the notification service. Refusing it leaves the app with nothing to show.
" +
            "**Network state.** To tell you when you are offline instead of blaming the college. Refusing it only makes that message less precise.
" +
            "**Notifications (Android 13 and newer).** To tell you about a change in your record, an exam reminder, a finished download or a new version. This is also the permission that lets the app register this phone for notifications. Refusing it means no notifications; the app keeps working, and it does not ask again until you turn it on in the phone's Settings.
" +
            "**Battery optimisation exemption (asked only if you use reminders).** So a reminder is not held back by the phone's power saving. Refusing it means a reminder can arrive late.
" +
            "**Biometric unlock (asked only if you turn the app lock on).** To open the app with your fingerprint or face. Refusing it leaves the app lock off.
" +
            "**Install unknown apps (asked only when you update).** So an update you downloaded can be installed. Refusing it means you install the update yourself from your Downloads folder.
" +
            "**Storage, Android 9 and older only.** To save a document you exported into your Downloads folder. Refusing it means the export cannot be written.
" +
            "## Deleting your data
" +
            "Signing out deletes your record, your photograph, your saved documents, the local crash note and the notification token. To delete everything at once, clear the app's storage in the phone's Settings, or uninstall the app. There is no copy on any server run by the developer.
"

}
