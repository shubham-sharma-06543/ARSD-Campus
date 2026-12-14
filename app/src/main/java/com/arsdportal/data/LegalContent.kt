package com.arsdportal.data

/**
 * Centralized institutional disclaimer, developer story, Notice to College Administration,
 * Privacy Policy, and Terms of Use. Kept honest and aligned strictly with actual app behavior.
 */
object LegalContent {

    const val CURRENT_LEGAL_VERSION = 1

    const val TAGLINE = "Independent Student Project · Not affiliated with ARSD College or DU"
    const val DEVELOPER_EMAIL = "mailto:shubham.ss06543@gmail.com"
    const val OFFICIAL_WEBSITE = "https://arsdcollege.ac.in/"
    const val OFFICIAL_PORTAL = "https://arsdcollege.in/Internet/Student/Login.aspx"

    val aboutDeveloper: String =
        "Shubham Sharma is a student of B.A. (Hons.) Political Science at Atma Ram Sanatan Dharma College (ARSD), University of Delhi.\n\n" +
            "As a visually impaired student, he faced several accessibility and usability issues while using the existing college portal. Some features were also difficult to access or did not always work properly. These experiences inspired him to develop this app as a personal student project.\n\n" +
            "This app is designed for everyone, with or without disabilities. The main aim is to make college information and services easier to access through a simple, reliable, and user-friendly interface."

    val whyCreated: String =
        "This app was developed as a personal student project after experiencing accessibility and usability issues with the existing college portal.\n\n" +
            "The aim is to make college information and services easier to access through a simple and accessible interface for everyone.\n\n" +
            "This app is not intended to replace, compete with, or negatively affect any official college platform. The official college website, portal, and application remain the primary sources of college information and services.\n\n" +
            "This project is simply an effort to improve the everyday digital experience of students."

    val disclaimerAndPurpose: String =
        "This app is an independent student project created with the intention of helping students. It is not intended to harm, criticise, mislead, or negatively affect the college, its management, staff, students, or reputation in any way.\n\n" +
            "The official college website (arsdcollege.ac.in), student portal (arsdcollege.in), and official university platforms remain the primary and authorised sources of college information and services. This app is not intended to replace or compete with any official college platform. Its purpose is simply to make information and services already available on the portal easier to access and use.\n\n" +
            "This is NOT an official application of Atma Ram Sanatan Dharma College (ARSD) or the University of Delhi and does not claim any official affiliation, approval, or endorsement.\n\n" +
            "The project aims to respect the college's policies, applicable laws, privacy, security, and intellectual property rights. For important academic decisions, exams, attendance undertakings, or fee deadlines, students should always verify against official college records."

    val noticeToAdministration: String =
        "This application was developed as a personal student project with the sole intention of improving accessibility and usability for students.\n\n" +
            "There is no intention to harm the college, misuse its services, misrepresent its identity, or interfere with its official platforms.\n\n" +
            "The developer respects Atma Ram Sanatan Dharma College, its administration, faculty, staff, policies, and official digital platforms.\n\n" +
            "If the college administration has any concerns, objections, or suggestions regarding this project, the developer welcomes direct discussion and is willing to cooperate, modify features, or discontinue components where requested."

    val privacyPolicy: String =
        "1. Direct Connection Only: ARSD Campus has zero intermediary developer servers, zero analytics, and zero advertising SDKs. All requests connect over HTTPS directly from your device to arsdcollege.in, arsdcollege.ac.in, exam.du.ac.in, misc.exam.du.ac.in, durslt.du.ac.in, slc.uod.ac.in, egyankosh.ac.in, library.ramanujancollege.ac.in, and GitHub (only for optional app update checks and downloads).\n\n" +
            "2. Credentials & Local Encryption: Your college credentials and portal session cookies are never collected, viewed, or transmitted to the developer or any third party. On your device, session cookies and cached sign-in credentials (kept only while signed in so your portal session can refresh without constant re-typing) are stored inside Android Keystore AES-256 EncryptedSharedPreferences.\n\n" +
            "3. Complete Removal on Log Out: Tapping Log Out wipes your saved password, active session cookies, cached attendance, marks, timetable, auto-timetable, exams, faculty directory, PYQ cache, offline PDF exports, and home-screen widget data from the device.\n\n" +
            "4. Optional Identity Memory & Permissions: You may optionally keep only your Roll Number and Name prefilled on the login screen for faster re-login (passwords are always cleared on logout). Device lock uses Android BiometricPrompt locally; notifications are optional and offline PDF/timetable exports stay on your device unless you explicitly share them."

    val termsOfUse: String =
        "• ARSD Campus is an unofficial, independent student-built companion intended solely for convenience and accessibility.\n" +
            "• You agree to sign in using only your own authorized ARSD student account and to respect official ARSD College and University of Delhi portal rules.\n" +
            "• Sensitive actions that alter records (exam forms, fee payments, portal passwords, or profile updates) intentionally redirect to official college or university websites.\n" +
            "• Portal schedules, exam date sheets, internal marks, and notices are parsed from official pages on a best-effort basis; always cross-check critical academic dates and shortages with official college announcements.\n" +
            "• Provided 'as-is' without warranty; the developer may update or remove features to preserve compatibility or respond to institutional requests."
}
