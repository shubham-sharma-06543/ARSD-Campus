package com.arsdportal.data

/**
 * Centralized institutional disclaimer, developer story, Notice to College Administration,
 * Privacy Policy, and Terms of Use. Kept honest and aligned strictly with actual app behavior.
 */
object LegalContent {

    /**
     * Who helped, said plainly: a name and what the person did, and nothing about them that they
     * did not choose to have written here.
     */
    val credits = """
        Credits and testers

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
        "## What is stored on your phone\n\n" +
            "Your roll number, name, portal password and session cookies, and your attendance, marks, timetable, exam dates, teacher list and saved question papers.\n\n" +
            "## How it is protected\n\n" +
            "All of that is encrypted with a key generated inside the phone's keystore, which cannot be read out of it. Your display preferences and the app's settings are encrypted the same way.\n\n" +
            "Your photograph and your signature, when the college holds them, are encrypted with a second key of the same kind. Saved portal documents are encrypted with a third.\n\n" +
            "Two things are plain files inside the app's own storage, which another app cannot read: the local crash note, and the log of the last sync steps.\n\n" +
            "## What leaves your phone\n\n" +
            "Your record: requests to the college's student portal, arsdcollege.in, made as your own signed-in session. Only those requests carry your session.\n\n" +
            "Read anonymously, as any visitor would: the college's own website (arsdcollege.ac.in and www.arsdcollege.in), the University of Delhi's sites and libraries (du.ac.in and its subdomains, including exam.du.ac.in, misc.exam.du.ac.in, crl.du.ac.in, durslt.du.ac.in and slc.uod.ac.in), and eGyanKosh (egyankosh.ac.in). None of those reads carries your session.\n\n" +
            "GitHub: the update check, and the app's own updates channel. That channel is the developer's own, written by him and mirrored into the app's repository; it is not a college feed.\n\n" +
            "Google Firebase and the notification service: when you allow notifications, Firebase issues this phone a delivery token and the token is sent to the app's notification service at divyaability.org, which the divyaability foundation runs, so an announcement can reach this phone. What is sent is the token alone, a delivery address for one phone; it carries no name, no roll number and no record, and nothing is read back from it.\n\n" +
            "Nothing else leaves the phone. There is no analytics, no advertising, no crash reporting service and no account with the developer. The build carries no analytics library at all.\n\n" +
            "## What is never collected\n\n" +
            "Contacts, location, messages, call logs, the other apps on your phone, your files outside the app, and anything from the microphone or camera. None of these permissions is requested; the full list is on the Data and permissions page.\n\n" +
            "## How long it is kept, and how to delete it\n\n" +
            "Everything stays on your phone until you sign out or clear it. Signing out deletes your record, your photograph, your saved documents, the local crash note and the notification token, and it tells the notification service to forget the token and asks Firebase to delete it. Clearing the app's storage in the phone's Settings deletes the rest.\n\n" +
            "One copy is outside your phone while notifications are on: the delivery token, held by the notification service so it can reach this phone. Signing out removes it, and it stops being usable when it expires. There is no copy of your record on any server.\n\n"

    val termsOfUse: String =
        "## What this app is for\n\n" +
            "Personal, non-commercial use by students of Atma Ram Sanatan Dharma College. It is not for resale, not for a business, and not for presenting college data as your own service.\n\n" +
            "## Your account, your credentials\n\n" +
            "You sign in with your own roll number, name and portal password. Use your own account only. Never use another student's credentials, and do not share yours.\n\n" +
            "## No promise of availability or accuracy\n\n" +
            "The app is offered as it is. It may be unavailable, it may show a figure the college's own page would show differently, and it may stop working if the college changes its website, its portal or its session handling. For anything that changes your record, the college's own page is the authority, and the app opens it for you signed in.\n\n" +
            "## Changes to the app\n\n" +
            "Features may change, and a feature may be withdrawn. The app is not affiliated with the college, and the college may ask for a change or for the app to stop; where that happens, the app follows.\n\n" +
            "## Misuse\n\n" +
            "Do not use the app to attack, overload or probe the college's systems, to reach another student's record, to copy the college's material for commercial use, or to break any law. Such use is not permitted and is not what this app is for.\n\n"

    val disclaimerAndPurpose: String =
        "## Not an official app\n\n" +
            "ARSD Campus is not affiliated with, endorsed by, or an official application of Atma Ram Sanatan Dharma College or the University of Delhi. The college's name, marks and crest belong to the college. The crest is shown on this app's About screen only to say which college the app is for.\n\n" +
            "## Where the data comes from\n\n" +
            "Your attendance, marks, papers, exam form choices and profile are read from the college's student portal through your own signed-in session, at the moment the app asks for them.\n\n" +
            "The rest comes from elsewhere, and each part says where it came from on the screen that shows it: exam dates from the University of Delhi's own date sheets; syllabi, notices, campus pages and timetables from the college's public website and the university's sites; question papers from a public question-paper library run by another college; and offline copies of pages the app saved on an earlier read, which the app marks as saved when it shows them.\n\n" +
            "The attendance planner is the one place the app calculates rather than reads: it works out how many classes you can miss or must attend from the figures the college published. It never changes a figure the college published.\n\n" +
            "The app does not invent or estimate a value the college has not published, and when it cannot read something it says so instead of showing a guess.\n\n" +
            "## Built by a student\n\n" +
            "This is a personal student project, made because parts of the portal are slow and awkward on a phone. It is offered to other students free of charge.\n\n"

    /** Who made the app, why, and how to reach him. */
    val aboutUs: String =
        "## Who made it\n\n" +
            "Built by Shubham Sharma, a student of Atma Ram Sanatan Dharma College, University of Delhi. A friend helped with the artwork.\n\n" +
            "## Why\n\n" +
            "Because the portal is slow and awkward to work through on a phone, and the things a student needs every day are scattered across it. The aim is one clear place for attendance, marks, timetable, papers and notices, for every student of the college, at no cost.\n\n" +
            "## Contact\n\n" +
            "Write to shubham.ss06543@gmail.com for a bug, a question, or anything the college would like changed.\n\n" +
            "## This copy\n\n" +
            "The version and build number of this copy are shown below.\n\n"

    /** Every permission the app asks for, why, and what a refusal costs. */
    val permissionsAndDeletion: String =
        "## Permissions this app asks for\n\n" +
            "Internet: to reach the college's sites, the update check and the notification service. Without it the app has nothing to show.\n\n" +
            "Network state: to tell you when you are offline instead of blaming the college. Without it that message is only less precise.\n\n" +
            "Notifications (Android 13 and newer): to tell you about a change in your record, an exam reminder, a finished download or a new version. This is also the permission that lets the app register this phone for notifications. Without it there are no notifications; the app keeps working, and it does not ask again until you turn it on in the phone's Settings.\n\n" +
            "Battery optimisation exemption (offered to any signed-in student, most useful if you use reminders): so a reminder or a background check is not held back by power saving. Without it a reminder can arrive late.\n\n" +
            "Biometric unlock (asked only if you turn the app lock on): to open the app with your fingerprint or face. Without it the app lock stays off.\n\n" +
            "Install unknown apps (offered to any signed-in student, needed when you install an update): so an update you downloaded can be installed. Without it you install the update yourself from your Downloads folder.\n\n" +
            "Storage, Android 9 and older only: to save a document you exported into your Downloads folder. Without it the export cannot be written.\n\n" +
            "## Deleting your data\n\n" +
            "Signing out deletes your record, your photograph, your saved documents, the local crash note and the notification token, and tells the notification service to forget the token. To delete everything at once, clear the app's storage in the phone's Settings, or uninstall the app.\n\n"
}
