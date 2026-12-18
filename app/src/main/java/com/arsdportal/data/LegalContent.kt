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

        Ankit Pal suggested the campus photo idea, the idea of reading public sources outside the college, and the work on how the app starts — including spotting the app-opening splash logo framing and quality issue fixed in version 4.0.0. He reviewed the design and tested the app.

        Thank you, Ankit.
    """.trimIndent()


    const val CURRENT_LEGAL_VERSION = 1

    const val TAGLINE = "Built by a student at ARSD · The college does not run this app"
    const val DEVELOPER_ADDRESS = "shubham.ss06543@gmail.com"
    const val DEVELOPER_EMAIL = "mailto:$DEVELOPER_ADDRESS"
    const val DEVELOPER_PORTFOLIO = "https://shubham-sharma-06543.github.io/"
    const val DEVELOPER_LINKEDIN = "https://www.linkedin.com/in/shubham-sharma-fullstack/"
    const val DEVELOPER_INSTAGRAM = "https://instagram.com/btw.shub.544"
    const val DEVELOPER_GITHUB = "https://github.com/shubham-sharma-06543"
    const val DEVELOPER_TELEGRAM = "https://t.me/shubham-sharma-06543"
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
            "Your roll number, name, portal password and session cookies, along with your attendance, marks, timetable, exam dates, teacher list and saved question papers, stay in the app's private encrypted storage on your device.\n\n" +
            "## How it is protected\n\n" +
            "Your saved details, portal cookies, photograph and cached documents are encrypted on this phone using keys locked inside Android Keystore so other apps cannot read them.\n\n" +
            "Display preferences (such as theme and contrast) and local diagnostic crash notes stay in private app files that only this app can access.\n\n" +
            "## What leaves your phone\n\n" +
            "Requests to the college's own sites (arsdcollege.in, arsdcollege.ac.in) and to the University of Delhi (du.ac.in, exam.du.ac.in) go directly from your phone using HTTPS and your own signed-in session.\n\n" +
            "Requests to GitHub check whether a newer release is available and read the college's public updates feed.\n\n" +
            "If you allow notifications, your phone's Firebase notification delivery token alone is registered with the developer's notification relay at divyaability.org so announcements can reach your phone. No name, roll number or academic data is sent with it.\n\n" +
            "Nothing else leaves your phone. There is no analytics SDK, no advertising tracker, no commercial crash-reporting server and no separate developer account.\n\n" +
            "## What is never collected\n\n" +
            "Contacts, location, SMS, call logs, other installed apps, unrelated files on your phone, or anything from your camera or microphone.\n\n" +
            "## How long it is kept, and how to delete it\n\n" +
            "Everything stays on your phone until you sign out or clear app storage. Signing out deletes your portal credentials, saved record, photograph, cached documents, local crash notes and notification registration.\n\n"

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
            "ARSD Campus is not affiliated with, endorsed by, or an official application of Atma Ram Sanatan Dharma College or the University of Delhi. The college's name, marks and crest belong to the college. The crest is shown in this app's top bar and About screen only to say which college the app is for.\n\n" +
            "## Where the data comes from\n\n" +
            "Every figure the app shows is read from the college's own pages through your own signed-in session, at the moment the app asks for it. The app does not invent, estimate or fill in a value the college has not published, and when it cannot read something it says so instead of showing a guess.\n\n" +
            "## Built by a student\n\n" +
            "This is a personal student project, made because parts of the portal are slow and awkward on a phone. It is offered to other students free of charge.\n\n"

    /** Who made the app, why, and how to reach him. */
    val aboutUs: String =
        "## Who made it\n\n" +
            "Built by Shubham Sharma, a student of Atma Ram Sanatan Dharma College, University of Delhi. A friend helped with the artwork.\n\n" +
            "## Why\n\n" +
            "Because the portal is slow and awkward to work through on a phone, and the things a student needs every day are scattered across it. The aim is one clear place for attendance, marks, timetable, papers and notices, for every student of the college, at no cost.\n\n" +
            "## Contact & Links\n\n" +
            "Email: $DEVELOPER_ADDRESS\n" +
            "Portfolio: $DEVELOPER_PORTFOLIO\n" +
            "LinkedIn: $DEVELOPER_LINKEDIN\n" +
            "Instagram: $DEVELOPER_INSTAGRAM\n" +
            "GitHub: $DEVELOPER_GITHUB\n\n" +
            "## This copy\n\n" +
            "The version and build number of this copy are shown below.\n\n"

    /** Every permission the app asks for, why, and what a refusal costs. */
    val permissionsAndDeletion: String =
        "## Permissions this app asks for\n\n" +
            "Internet: to reach the college's sites, the update check and the notification service. Without it the app has nothing to show.\n\n" +
            "Network state: to tell you when you are offline instead of blaming the college. Without it that message is only less precise.\n\n" +
            "Notifications (Android 13 and newer): to tell you about a change in your record, an exam reminder, a finished download or a new version. This is also the permission that lets the app register this phone for notifications. Without it there are no notifications; the app keeps working, and it does not ask again until you turn it on in the phone's Settings.\n\n" +
            "Battery optimisation exemption (asked only if you use reminders): so a reminder is not held back by power saving. Without it a reminder can arrive late.\n\n" +
            "Biometric unlock (asked only if you turn the app lock on): to open the app with your fingerprint or face. Without it the app lock stays off.\n\n" +
            "Install unknown apps (asked only when you update): so an update you downloaded can be installed. Without it you install the update yourself from your Downloads folder.\n\n" +
            "Storage, Android 9 and older only: to save a document you exported into your Downloads folder. Without it the export cannot be written.\n\n" +
            "## Deleting your data\n\n" +
            "Signing out deletes your record, your photograph, your saved documents, the local crash note and the notification token. To delete everything at once, clear the app's storage in the phone's Settings, or uninstall the app. There is no copy on any server run by the developer.\n\n"

    val grievanceAndContact: String =
        "## Questions, complaints or deletion requests\n\n" +
            "If you are a student, parent or college official with a question, correction, takedown request or concern about your data, write directly to $DEVELOPER_ADDRESS.\n\n" +
            "## What we can change vs what the college portal holds\n\n" +
            "Because the app only displays records straight from ARSD College and University of Delhi websites, any error in your attendance, internal assessment marks or exam details must be corrected on the official ARSD portal by your teacher or college administration.\n\n" +
            "If something in the app itself is broken, confusing or wrong, report it from You -> About ARSD Campus -> Help and feedback -> Report a problem, or email $DEVELOPER_ADDRESS.\n\n"

    val thirdPartyServices: String =
        "## College & University platforms\n\n" +
            "ARSD Student Portal (arsdcollege.in), ARSD College website (arsdcollege.ac.in), and University of Delhi websites (du.ac.in, exam.du.ac.in, misc.exam.du.ac.in). Your sign-in session stays solely between your phone and these official hosts.\n\n" +
            "## App updates & announcements\n\n" +
            "GitHub (github.com) serves public app release notes and update APKs. Firebase Cloud Messaging (Google) and the app's notification relay at divyaability.org handle optional announcement push delivery using only your device push token when notifications are allowed.\n\n" +
            "## No advertising or analytics partners\n\n" +
            "This app includes zero third-party ad networks, tracking pixels or behavioural analytics services.\n\n"

    val accessibilityStatement: String =
        "## How this app is built for accessibility\n\n" +
            "ARSD Campus is designed for both sighted students and screen-reader (TalkBack) users, large system fonts and high-contrast themes.\n\n" +
            "Screens use explicit headings, grouped cards, custom TalkBack actions for quick open/share/refresh gestures, polite live-region announcements, minimum 48dp touch targets and text-readable views for PDFs.\n\n" +
            "## Honest limitations\n\n" +
            "Some official PDF notices and scanned question papers uploaded by the college do not contain selectable text. Most app screens are written in simple English, with partial Hindi labels.\n\n" +
            "If you face any TalkBack focus trap, missing label or unreadable screen, please write to $DEVELOPER_ADDRESS with the screen name so it can be fixed.\n\n"

    val copyrightAndTrademark: String =
        "## College and University property\n\n" +
            "Atma Ram Sanatan Dharma College, its name, crest, circulars, syllabi, timetables and campus notices belong to the college. University of Delhi date sheets and question banks belong to the University of Delhi.\n\n" +
            "## Unofficial student app\n\n" +
            "ARSD Campus is an independent student project created by Shubham Sharma and is not affiliated with, approved by or operated by ARSD College or the University of Delhi. Any college request to alter or remove content will be respected promptly.\n\n"
}
