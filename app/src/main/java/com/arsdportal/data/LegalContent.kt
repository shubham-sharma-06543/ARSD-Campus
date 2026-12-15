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
            "He found several parts of the existing college portal slow and awkward to work through, and that experience is what led him to build this app as a personal student project.\n\n" +
            "The app is for every student of the college. The aim is to make college information and services simpler to reach through one clear, reliable interface."

    val whyCreated: String =
        "This app was developed as a personal student project after finding several parts of the existing college portal slow and awkward to use.\n\n" +
            "The aim is to make college information and services easier to reach through one simple, consistent interface for every student.\n\n" +
            "This app is not intended to replace, compete with, or negatively affect any official college platform. The official college website, portal, and application remain the primary sources of college information and services.\n\n" +
            "This project is simply an effort to improve the everyday digital experience of students."

    val disclaimerAndPurpose: String =
        "This app is an independent student project created with the intention of helping students. It is not intended to harm, criticise, mislead, or negatively affect the college, its management, staff, students, or reputation in any way.\n\n" +
            "The official college website (arsdcollege.ac.in), student portal (arsdcollege.in), and official university platforms remain the primary and authorised sources of college information and services. This app is not intended to replace or compete with any official college platform. Its purpose is simply to make information and services already available on the portal easier to access and use.\n\n" +
            "This is NOT an official application of Atma Ram Sanatan Dharma College (ARSD) or the University of Delhi and does not claim any official affiliation, approval, or endorsement.\n\n" +
            "The project aims to respect the college's policies, applicable laws, privacy, security, and intellectual property rights. For important academic decisions, exams, attendance undertakings, or fee deadlines, students should always verify against official college records."

    val noticeToAdministration: String =
        "This application was developed as a personal student project with the sole intention of making the college's information and services easier to use for students.\n\n" +
            "There is no intention to harm the college, misuse its services, misrepresent its identity, or interfere with its official platforms.\n\n" +
            "The developer respects Atma Ram Sanatan Dharma College, its administration, faculty, staff, policies, and official digital platforms.\n\n" +
            "If the college administration has any concerns, objections, or suggestions regarding this project, the developer welcomes direct discussion and is willing to cooperate, modify features, or discontinue components where requested."

    val privacyPolicy: String =
        "## What the app keeps on your phone\n" +
            "Your roll number, your name, and the session the college portal gives you after you sign in. The session and your saved sign-in are encrypted on the phone with Android's own keystore. Attendance, marks, timetable, notices, syllabus and question papers the app has fetched are saved on the phone so they open without a connection.\n" +
            "## What leaves your phone\n" +
            "Requests to the college website, the college portal, the University of Delhi pages, and to GitHub when the app looks for a new version. Nothing else. The developer never receives your password, your session, your attendance, your marks or your name.\n" +
            "## What the app does not do\n" +
            "No analytics, no advertising, no crash reporting off the phone, no account with the developer, no third-party trackers. The last crash is written to a file on the phone and stays there unless you copy it or send it yourself from Help and feedback.\n" +
            "## Permissions it can ask for\n" +
            "Notifications, only if you turn on alerts or exam reminders, and only at the moment you turn them on. Your screen lock or fingerprint, only if you turn on the device lock. Installing an update, only when you tap install. Each can be refused and the app carries on without it.\n" +
            "## How to delete what it keeps\n" +
            "Log out. That removes your saved sign-in, the portal session and everything the app fetched. Clearing saved college pages from Settings removes the fetched pages and downloads but keeps your sign-in and your exported PDF."

    val termsOfUse: String =
        "## What this app is\n" +
            "An independent student project that reads the college's public pages and your own portal pages so you can see them in one place, on your phone.\n" +
            "## Your account\n" +
            "Sign in with your own student account and nobody else's, and keep your password to yourself. The app keeps it encrypted on your phone only so the portal session can be renewed, and removes it when you log out.\n" +
            "## What it does not promise\n" +
            "The college can change its pages at any time. When that happens a list can be out of date or unreadable, and the app says so instead of inventing an answer. Attendance, marks and dates shown here are a copy of what the college last published, so check anything that matters against the college's own page before you act on it.\n" +
            "## Changes that touch your record\n" +
            "Exam forms, marks confirmation, your details and your password are changed on the college's own page, opened inside the app. The app never sends those changes itself.\n" +
            "## Changes to the app\n" +
            "Features may be added, changed or removed to keep the app working, or at the college's request."

    val disclaimerAndPurpose: String =
        "## Not an official app\n" +
            "ARSD Campus is an independent student project. It is not made, approved or endorsed by Atma Ram Sanatan Dharma College or the University of Delhi, and it does not speak for either.\n" +
            "## The official sources come first\n" +
            "The college website, the student portal and the University's own pages are the authoritative record. Where this app and an official page disagree, the official page is right.\n" +
            "## No warranty\n" +
            "The app is provided as it is. It can stop working when a page changes, and it can be unavailable. The developer is not responsible for a decision taken on a copy of data shown here.\n" +
            "## Good faith\n" +
            "The app is built to help students reach information the college already publishes. It does not intend to harm, misrepresent or compete with the college, and it will be changed or withdrawn if the college asks."

