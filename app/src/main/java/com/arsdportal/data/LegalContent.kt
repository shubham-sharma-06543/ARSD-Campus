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
        "## What stays on your phone\n" +
            "Your attendance, marks, timetable, notices, syllabus and saved papers. They open without a connection, and they are yours to keep or clear.\n" +
            "## What the app sends\n" +
            "Requests to the college's own website and portal, and to GitHub when it looks for a new version. Your password goes to the college, never to the developer.\n" +
            "## Nothing is sold or shared\n" +
            "No analytics, no advertising, no trackers, no account with the developer. Nothing about you is shared with anyone.\n" +
            "## You can delete it\n" +
            "Log out and everything the app stored on the phone goes with it. Clearing saved pages from Settings removes the downloaded pages and keeps your sign-in."

    val termsOfUse: String =
        "## What you can do here\n" +
            "Read your attendance, marks, timetable, date sheets, notices, syllabus and past papers. For anything that changes your record, the app opens the college's own page with you already signed in.\n" +
            "## Your account\n" +
            "Use your own college account. Your password is kept encrypted on your phone and removed when you log out.\n" +
            "## When a page changes\n" +
            "The college can change a page at any time. The app reads the portal each time it syncs, and every screen shows when its information was last fetched. If a page fails to load, that screen says so instead of showing an old value as if it were new."

    val disclaimerAndPurpose: String =
        "## Where this information comes from\n" +
            "Everything here comes from the college portal, so it is the same information the portal shows, in a form that is easier to read. If something looks wrong, check the portal and tell us.\n" +
            "## Who runs this app\n" +
            "ARSD Campus is built by a student at ARSD. The college does not run it."

}
