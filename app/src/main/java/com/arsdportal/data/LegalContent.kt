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
    const val CURRENT_LEGAL_VERSION = 3

    const val TAGLINE = "Built by a student at ARSD · The college does not run this app"
    const val DEVELOPER_ADDRESS = "shubham.ss06543@gmail.com"
    const val DEVELOPER_EMAIL = "mailto:" + DEVELOPER_ADDRESS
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

    /** The Privacy Policy, in the student's words: short sections, plain sentences. */
    val privacyPolicy: String = """
        ## Welcome to ARSD Campus!

        We're glad to have you here!

        ARSD Campus was created with a simple idea: college life should be easier, more organized and more accessible for everyone. While we work towards making your academic experience better, respecting your privacy is equally important to us.

        Your personal information is yours, and we believe it should remain under your control.

        We have written this Privacy Policy in simple language so that everyone can understand how the app works, what information it uses and how your privacy is respected.

        You don't need to understand technology to understand your privacy.

        ## Our Privacy Promise

        • No advertisements.

        • No unnecessary permissions.

        • No separate account to create.

        • No advertising or activity tracking.

        • No selling of your personal information.

        • No separate cloud database for your academic records.

        • Free to use, without paid subscriptions.

        • Control over your locally stored information.

        We believe an application should make your life easier without asking for more information than it actually needs.

        ## 1. What Information Does the App Use?

        ARSD Campus uses information already available in your college student portal to provide you with a personalized academic experience.

        This includes:

        • Your name and roll number.

        • Your course and semester.

        • Your student profile photograph.

        • Your attendance and marks.

        • Your subjects and teachers.

        • Your class timetable.

        • Your examination dates and paper details.

        • Documents you choose to save from the student portal.

        • Your student portal password and sign-in information.

        The application uses this information to bring your academic records together in one convenient place.

        You do not need to provide any additional personal information or create a new account.

        ## 2. Where Is My Information Stored?

        Your personal and academic information is stored directly on your phone.

        Unlike applications that maintain a separate online database of their users, ARSD Campus does not upload your academic records to its own cloud database.

        This also means that you can access previously loaded information, such as your attendance, marks and timetable, even when you do not have an internet connection.

        Whether you are travelling, sitting in a classroom or experiencing poor internet connectivity, your previously saved academic information remains available.

        An internet connection is needed to bring in new information: when you refresh your records yourself, and for the background check described in section 5, which signs in to the portal twice a day by default.

        ## 3. Is My Information Protected?

        Yes. Your personal information, academic records, saved documents and login details are stored in an encrypted format on your phone.

        Think of encryption as a digital lock that helps protect your information from unauthorized access.

        The key used to protect this information is created and securely managed by your phone's built-in security system. It stays on your device and is not sent to our servers.

        You do not need to configure anything yourself. The application takes care of this automatically.

        For the best protection, we recommend keeping your phone updated and using its normal security settings. Phones with modified or disabled security protections may offer a lower level of protection.

        ## 4. Why Does the App Remember My Password?

        We understand that entering your college login details every time you want to check your attendance or marks can become inconvenient.

        ARSD Campus securely remembers your student portal password on your phone so that you can access your account and refresh your academic information without repeatedly signing in.

        Your password is used to connect to your own college student portal. It is not sent to our notification server, GitHub or other unrelated services.

        Whenever you sign out, your saved password is removed from the application.

        ## 5. What Happens When the App Checks for Updates?

        ARSD Campus can check your academic records for changes while you are not using the app.

        This check is on from the start. By default, the app signs in to your own student portal account twice a day and looks for a change in your attendance, marks or exams, so that an attendance alert or an exam reminder can reach you. Every check is a sign-in to the portal, using the login details you saved in the app.

        You can change this whenever you want:

        • Turning off both notification switches, "Attendance alerts and the weekly summary" and "Exam reminders", stops the background check.

        • The app's own setting, "Check my record", sets how often the check runs: every 30 minutes, every hour, every 2 hours, every 4 hours, or Off. If you set an interval, the check runs on that interval even with both switches off.

        • With both switches off and "Check my record" set to Off, the app does not sign in to the portal in the background.

        All of these are in Settings. The application uses your own student portal account for these checks, and for nothing else.

        ## 6. How Does the App Connect to the Internet?

        ARSD Campus brings together information from several existing websites and services so that you do not have to visit each one separately.

        Here is where the application connects and why.

        ### College Student Portal

        The application connects to the college student portal to retrieve your personal academic information, including attendance, marks and student profile details.

        It uses your own account, just as you would when visiting the student portal yourself.

        ### College and University Websites

        The application connects to the college's public website and Delhi University websites, including exam.du.ac.in and misc.exam.du.ac.in.

        These websites provide information such as examination schedules, timetables and other academic resources.

        ### Study Materials and Previous Year Papers

        The application connects to publicly available educational resources, including eGyanKosh and an external college library, to help you access study materials and previous year question papers.

        Your student portal login details are not shared with these websites.

        ### Application Updates and Announcements

        The application uses GitHub to check whether a newer version of ARSD Campus is available and to retrieve the app's own public announcement channel. That channel belongs to the app, not to the college, and it is not a college feed.

        Your personal academic information is not included in these requests.

        ### External Links

        Some features provide access to useful websites, such as scholarship portals and other student services.

        When you choose to open one of these links, the application takes you to the relevant website through its built-in browser.

        Those websites have their own privacy policies and services.

        Like any website you visit, external services may receive basic connection information, such as your IP address.

        ## 7. How Do Notifications Work?

        Notifications help you stay informed about important announcements without constantly checking the application.

        If you allow notifications, the app shares a small technical identifier, called a notification token, with the notification server hosted at divyaability.org by DivyaAbility Foundation.

        You can think of this token as a delivery address that helps notifications reach your phone.

        The token itself does not contain:

        • Your name.

        • Your roll number.

        • Your student portal password.

        • Your marks or attendance.

        • Your personal academic records.

        Google's Firebase notification service is also used to deliver notifications to your device.

        The application does not download information from the DivyaAbility Foundation server. Its connection to that server is used to register your notification token.

        Receiving notifications is your choice. You can manage or disable them at any time through your phone's settings.

        ## 8. What Information Do We Never Ask For?

        ARSD Campus respects your personal space.

        The application does not request access to or collect:

        • Your phone contacts.

        • Your location.

        • Your private messages.

        • Your call history.

        • Your microphone.

        • Your camera.

        • Information about other applications installed on your phone.

        • Your personal files outside the application's storage.

        There is one exception, and it is on Android 9 and older only: when you save a portal document or an exported report into your phone's Downloads folder, the app asks for the storage permission. It asks only at that moment and uses it for nothing else. If you do not grant it, the file is saved inside the app instead.

        We do not use advertising systems, activity tracking tools, analytics services or online crash reporting services.

        There is no need to share information about your personal life just to access your college records.

        ## 9. Does the App Keep Any Technical Information?

        Like most applications, ARSD Campus keeps a small amount of basic technical information on your phone to help its features work properly.

        This includes:

        • A note about the most recent crash, and a short history of recent crashes.

        • A short log of the steps a download, an update or another flow went through when it did not finish.

        • A log of the background checks the app has run.

        • A saved copy of the announcement feed, so the last posts can be shown before a new copy arrives.

        • A count of notifications.

        These records stay on your phone. They are kept as ordinary files inside the app's own storage rather than in the encrypted store, so that a problem can still be read when the app cannot open normally. Other applications cannot normally read them, and they are not sent to any online reporting service.

        A crash record includes the address of the page that was open when the app closed, and a college page address can contain a roll number. That is one reason signing out removes the crash records.

        ## 10. How Long Is My Information Saved?

        Your academic information remains on your phone so that it is available whenever you need it.

        It stays there until you sign out or clear the application's storage.

        To avoid using unnecessary space on your phone, the application automatically manages saved portal documents.

        It keeps up to 25 saved documents or 40 MB of documents. When this limit is reached, older documents are removed first to make room for newer ones.

        Your notification delivery token may remain on the notification server until it expires.

        ## 11. What Happens When I Download a Report?

        When you export a report as a PDF, it is saved in your phone's Downloads folder.

        You can open it, print it, share it or keep it for future reference.

        Once exported, the PDF becomes a regular document on your phone and is no longer protected by the application's own encryption.

        It belongs to you, and you decide what happens to it.

        Signing out of ARSD Campus does not delete these exported documents. You can remove them yourself whenever you no longer need them.

        ## 12. What Happens When I Sign Out?

        If you decide to sign out, the application removes your locally saved personal information.

        This includes:

        • Your student profile.

        • Your saved password and sign-in information.

        • Your attendance and marks.

        • Your profile photograph.

        • Your saved portal documents.

        • Your locally stored notification token.

        • The most recent crash record.

        • Sign-in information saved in the application's built-in browser.

        You can sign in again whenever you wish to access your academic records.

        Your original academic records remain safe with the college. Signing out of ARSD Campus does not change or delete anything from your official college account.

        Your notification token may remain on the notification server until it expires.

        ## 13. Can I Remove All Information From My Phone?

        Absolutely.

        If you want to remove all remaining information stored by the application, simply follow these steps:

        1. Open your phone's Settings.

        2. Go to Apps.

        3. Select ARSD Campus.

        4. Open Storage.

        5. Select Clear Data or Clear Storage.

        This removes the application's remaining locally stored information and preferences.

        If you have previously exported PDF reports, you can also delete them separately from your Downloads folder.

        You do not need to contact the developer or submit a request to remove your locally stored academic information.

        ## 14. Your Choices Matter

        We believe that you should be able to decide how you use the application.

        You can:

        • Enable or disable notifications.

        • Enable or disable automatic background updates.

        • Choose how frequently your records are refreshed.

        • Access previously saved information offline.

        • Sign out whenever you want.

        • Remove locally stored information.

        • Manage your exported documents.

        These choices are yours to make.

        ## 15. Changes to This Privacy Policy

        As ARSD Campus grows, new features and improvements may be introduced.

        This Privacy Policy may be updated to explain any changes in how the application uses or protects information.

        We encourage you to review this page whenever you install a major application update.

        Our aim is to keep privacy information clear, understandable and transparent.

        ## 16. A Note About ARSD Campus

        ARSD Campus is an independent student-developed application created to make college life more convenient.

        It is not an official application of Atma Ram Sanatan Dharma College or the University of Delhi.

        The application helps you access existing academic resources and your own college records without replacing the official college systems.

        Your original academic records continue to be maintained by the college and university.

        ## 17. Questions, Suggestions or Concerns?

        We understand that privacy matters, and you may occasionally have questions about how the application works.

        If you have any concerns, suggestions or questions regarding your information, you are welcome to contact the developer.

        Every question is welcome, whether it is technical or not.

        We believe that open communication is an important part of building trust within the student community.

        Developer: Shubham Sharma

        Contact: ${DEVELOPER_ADDRESS}

        ## A Personal Note from the Developer

        As a student myself, I understand how frustrating it can be to visit multiple websites, repeatedly enter login details and search for important academic information.

        ARSD Campus was created to solve those everyday problems.

        I wanted to build something that is not only useful, but also simple, accessible and respectful of every student's privacy.

        This project is not about advertisements, collecting personal information or making students pay for basic academic convenience. It is about using technology to make our college experience a little better.

        Thank you for being a part of this journey and for giving ARSD Campus a place in your everyday college life.

        Your trust matters, and so does your privacy.

        Your information. Your device. Your choice.

        Made by a student. Built for students. Designed for everyone.
    """.trimIndent()

    /** The Terms and Conditions, section by section. */
    val termsOfUse: String = """
        ## Welcome to ARSD Campus!

        We're happy to have you here!

        College life comes with enough responsibilities already. Finding your attendance, checking your marks, managing your timetable and keeping track of examinations shouldn't be another challenge.

        That's why ARSD Campus was created — to bring your everyday academic needs together in one simple, convenient and accessible application.

        These Terms & Conditions explain how the application works, what you can expect from it and how we can keep it useful for everyone.

        Don't worry, we've kept everything simple and easy to understand.

        ## 1. An App Made for Students

        ARSD Campus is designed for students of Atma Ram Sanatan Dharma College to make their everyday academic experience easier.

        With ARSD Campus, you can access your academic records, explore study resources, check examination schedules and stay connected with important college updates.

        The application is:

        • Completely free to use.

        • Free from advertisements.

        • Available without any paid subscription.

        • Designed for personal and academic use.

        • Developed independently by a student.

        There are no premium plans or hidden charges for using the application's features.

        The application and college resources are intended for personal and educational use, not for resale or unauthorized commercial activities.

        ## 2. Getting Started Is Simple

        You do not need to create a new account to use ARSD Campus.

        Simply sign in using your existing college details:

        • Your roll number.

        • Your name.

        • Your student portal password.

        The application connects to your existing student portal account to retrieve your academic information.

        You should always use your own account and avoid sharing your login details with others.

        If your college portal password changes, you may need to sign in again using your updated password.

        ## 3. Why You Don't Have to Sign In Every Time

        We know how inconvenient it can be to enter the same login details repeatedly.

        To make things easier, ARSD Campus securely remembers your password on your phone using encryption, which works like a digital lock for your information.

        This allows the application to refresh your academic records without asking you to enter your password every time.

        Your saved password is removed whenever you sign out.

        You can learn more about how your information is stored and protected in our Privacy Policy.

        ## 4. Your Academic Information, Even Without Internet

        ARSD Campus allows you to access previously saved academic information without an active internet connection.

        For example, you may be able to check your previously loaded timetable, attendance or marks while travelling or when your internet connection is unavailable.

        However, information viewed offline reflects the last successful update.

        You will need an internet connection to retrieve the latest information from the college or university.

        ## 5. Automatic Updates

        You don't always have to open the student portal manually to check whether something has changed.

        ARSD Campus checks your academic records in the background. This check is on from the start: by default the application signs in to your own student portal account twice a day and looks for a change in your attendance, marks or exams, so that attendance alerts and exam reminders can reach you.

        You stay in control of it:

        • Turning off both notification switches, "Attendance alerts and the weekly summary" and "Exam reminders", stops the background check.

        • "Check my record" in Settings sets how often the check runs, from every 30 minutes to every 4 hours, or Off.

        • If you set an interval, the check runs on that interval even with both switches off. With both switches off and "Check my record" set to Off, the application does not sign in to the portal in the background.

        You can change this or stop it at any time. It's your account, your phone and your choice.

        ## 6. Staying Updated With Notifications

        Notifications are designed to help you stay informed about relevant announcements and updates.

        You can choose whether or not to receive notifications from ARSD Campus.

        If you prefer a quieter experience, you can manage or disable notifications through your phone's settings.

        Notifications are provided for convenience. Their delivery may depend on your internet connection, phone settings and the notification service.

        For important deadlines and announcements, we encourage you to check official college and university sources as well.

        ## 7. Understanding Your Academic Information

        ARSD Campus brings together information from your student portal and publicly available college and university resources.

        Every effort is made to present this information clearly and accurately.

        However, sometimes information may be delayed, temporarily unavailable or displayed differently because of changes to the original websites.

        For example, if the college updates your attendance, the application may need to refresh before the new percentage appears.

        If you notice a difference between the application and the official college website, always refer to the official website.

        The college and university remain the official sources of your academic information.

        ## 8. Your Official College Records Remain Unchanged

        ARSD Campus helps you view and understand your academic information.

        It does not independently change your attendance, marks, subjects or other official academic records.

        Whenever an action needs to be completed through the college's official system, the application opens the relevant student portal page for you using your existing sign-in session.

        This ensures that official academic activities continue to take place through the college's own systems.

        ## 9. Helpful Features for Better Planning

        Some features in ARSD Campus are designed to help you make more informed academic decisions.

        For example, the Attendance Planner helps you understand how attending or missing future classes might affect your attendance percentage.

        Similarly, examination matching helps identify relevant examination schedules based on your subjects and semester.

        These features are helpful tools for planning and convenience.

        They are not official academic decisions, and their results should be checked against official college or university information whenever necessary.

        ## 10. Sometimes Things May Not Work as Expected

        ARSD Campus depends on information provided by existing college and university websites.

        Occasionally, some features may become temporarily unavailable because of:

        • College website maintenance.

        • Student portal updates.

        • Internet connectivity issues.

        • Changes to university websites.

        • Application maintenance or technical difficulties.

        Since these external websites are not managed by the application developer, uninterrupted access cannot always be guaranteed.

        ARSD Campus is offered as it is, with ongoing efforts to improve its reliability and overall experience.

        Your patience and understanding are appreciated whenever something does not work as expected.

        ## 11. Using ARSD Campus Responsibly

        This application was created to benefit the student community.

        We simply ask everyone to use it responsibly and respectfully.

        Please remember to:

        • Use only your own student account.

        • Respect the privacy of other students.

        • Avoid attempting to access someone else's academic information.

        • Avoid intentionally disrupting or overloading college websites.

        • Respect the college's educational materials and resources.

        • Avoid unauthorized commercial use of college content.

        • Follow applicable laws while using the application.

        Together, we can keep ARSD Campus helpful and available for everyone.

        ## 12. An Application That Will Continue to Evolve

        ARSD Campus is an ongoing student project.

        As the application develops, you may see new features, accessibility improvements, performance enhancements and other useful changes.

        Some existing features may also be modified or removed if they are no longer supported or suitable.

        The goal is to continue improving the experience based on genuine student needs.

        If the college requests changes to the application, removal of certain content or discontinuation of the project, those requests will be respected.

        ## 13. Independent, but Respectful of Our Institution

        ARSD Campus is an independently developed student initiative.

        It is not an official application of Atma Ram Sanatan Dharma College or the University of Delhi, nor is it officially affiliated with or endorsed by either institution.

        The application is designed to complement existing college services, not replace them.

        We respect the college's systems, identity, academic resources and decisions.

        ## 14. You Are Always Free to Leave

        Using ARSD Campus is entirely optional.

        You can sign out, clear your locally stored information or uninstall the application whenever you wish.

        There is no subscription to cancel, no membership to terminate and no separate account to close.

        Your original student portal account and official college records remain unaffected.

        You can continue using the college's official websites independently, just as before.

        ## 15. Your Feedback Makes a Difference

        ARSD Campus is built around real student experiences, and your feedback is an important part of its development.

        If you discover a problem, notice incorrect information, experience an accessibility issue or have an idea for a useful feature, you are always welcome to share it.

        You don't need technical knowledge to provide feedback.

        Every suggestion is an opportunity to make the application better for the student community.

        ## 16. Changes to These Terms

        These Terms & Conditions may be updated as the application introduces new features or changes how existing features work.

        Any updated terms will be made available within the application.

        We aim to keep them simple, transparent and easy to understand.

        ## 17. Get in Touch

        If you have any questions about these terms, the application or its features, feel free to contact the developer.

        Developer: Shubham Sharma

        Contact: ${DEVELOPER_ADDRESS}

        ## A Personal Note from the Developer

        ARSD Campus is more than just a development project for me.

        As a student myself, I understand the everyday challenges of managing college information, navigating multiple websites and finding the right academic resources at the right time.

        I wanted to create something that could genuinely make a difference in our everyday college experience.

        Something useful, accessible and available to every student without advertisements, subscriptions or unnecessary complications.

        This application is a small contribution to our student community and a reflection of what technology can achieve when it is built around real human needs.

        Thank you for using ARSD Campus, sharing your feedback and being a part of this journey.

        Let's make college life a little simpler, together.

        Made by a student. Built for students. Designed for everyone.
    """.trimIndent()

    /** The Disclaimer: what the app is not, and where each figure comes from. */
    val disclaimerAndPurpose: String = """
        ## Welcome to ARSD Campus!

        One college. Countless experiences. One simpler way to stay connected.

        ARSD Campus was created to make accessing college information easier, faster and more convenient for students.

        Before you explore everything the application has to offer, we'd like to explain a few important things about how it works, where its information comes from and what makes it an independent student initiative.

        We've kept everything straightforward so that you know exactly what to expect.

        ## 1. A Student Initiative, Not an Official College Application

        ARSD Campus is an independently developed application created by a student of Atma Ram Sanatan Dharma College.

        It is not an official application of Atma Ram Sanatan Dharma College or the University of Delhi.

        The application is not officially affiliated with, sponsored by, managed by or endorsed by either institution.

        It was created with the intention of improving the everyday academic experience of fellow students.

        Think of ARSD Campus as your convenient college companion, rather than a replacement for the college's official website or student portal.

        ## 2. Respecting Our College's Identity

        The name Atma Ram Sanatan Dharma College is used to help students understand which institution this application is designed for.

        The college's official name, logo, crest and other identity elements belong to their respective owners.

        The college crest appears only on the application's About screen to identify the institution.

        Its appearance does not imply official approval, affiliation or endorsement.

        ARSD Campus respects the identity, reputation and independence of both the college and the University of Delhi.

        ## 3. Where Does All This Information Come From?

        ARSD Campus brings together information that is already available through existing academic resources.

        Instead of making you visit several different websites, the application helps you access relevant information from one convenient place.

        ### Your Student Profile

        Your name, roll number, course, semester and profile photograph are retrieved from your existing student portal account.

        ### Attendance and Marks

        Your attendance and marks are retrieved directly from your own college student portal.

        The application does not independently decide or modify these records.

        ### Class Timetable

        Timetable information is retrieved from the college's publicly available timetable pages.

        ### Examination Schedules

        Examination schedules are obtained from date sheets published by the University of Delhi.

        The application uses your subject paper codes and semester to help identify relevant examinations.

        ### Subjects and Teachers

        Information about your subjects, papers and teachers is retrieved from the relevant college resources available to the application.

        ### Previous Year Question Papers

        Previous year examination papers are obtained from publicly accessible academic libraries.

        ### Study Materials

        Educational resources are provided through publicly available study libraries and relevant external websites.

        ### College Announcements

        Available announcements are brought together from existing public college information sources, including the app's own public announcement channel. That channel belongs to the app, not to the college.

        The application does not independently issue official college announcements.

        ### College Events

        Events listed on the college's public website are shown on the Home screen, with the date, time, title and venue the college printed. They are listed soonest first while an event is still to come. When none is, the most recent past events are shown instead, newest first. An event opens the college's own page for it when the college published one.

        ## 4. Real Information, Not Made-Up Information

        ARSD Campus is designed to display information obtained from existing sources.

        If certain information is unavailable or cannot be retrieved, the application is designed to let you know rather than invent a value.

        For example, if your latest attendance cannot be retrieved, the application may show previously saved information or indicate that the latest information is unavailable.

        The purpose is to keep your experience useful while remaining transparent about what information is available.

        ## 5. Understanding the Attendance Planner

        Have you ever wondered how many classes you need to attend to improve your attendance percentage?

        Or how missing a future class might affect it?

        The Attendance Planner was created to help you explore these questions.

        It uses your available attendance information to calculate possible future attendance percentages.

        However, these calculations are estimates intended to help you plan.

        They do not change your actual attendance, guarantee examination eligibility or represent an official decision by the college.

        Your official attendance records and applicable college or university requirements remain the final authority.

        ## 6. Finding Your Examination Dates

        University examination date sheets can sometimes be lengthy and difficult to navigate.

        ARSD Campus helps simplify this process by matching your subject paper codes and semester with the examination schedules published by the university.

        This makes finding your relevant examinations easier.

        However, examination dates, timings and schedules may occasionally change.

        Automatic matching may also require confirmation in certain cases.

        Before appearing for an examination, always verify the following through the official university date sheet and relevant college notices:

        • Examination date.

        • Examination timing.

        • Subject and paper code.

        • Applicable examination session.

        • Examination centre and other instructions.

        The application is here to assist you, while official university information remains the final authority.

        ## 7. Information May Take Time to Update

        The application depends on information published by the college, university and other external academic resources.

        Sometimes, changes may not appear immediately.

        For example, a teacher may update your marks or attendance, but the application may need a successful refresh before displaying the latest information.

        Similarly, if the university releases a revised examination schedule, the updated information may take time to become available within the application.

        Previously saved information may also remain visible when you are offline.

        We encourage you to refresh the application regularly when checking important academic details.

        ## 8. Your Official Academic Records Are What Matter

        ARSD Campus is designed to make information easier to access and understand.

        It does not replace official academic records, university documents, college decisions or institutional notices.

        For important academic matters, always rely on the official college or university sources.

        If any information displayed in ARSD Campus differs from official information, the official information should be followed.

        This includes attendance eligibility, marks, examination dates, academic deadlines and other important academic requirements.

        ## 9. External Websites and Educational Resources

        ARSD Campus may provide convenient access to other websites, educational materials and student services.

        These resources are maintained by their respective organizations.

        The application developer does not control their content, availability or future changes.

        Educational materials, question papers and other third-party content remain the property of their respective owners.

        They are made accessible through the application to support students in their academic journey.

        ## 10. Accessibility Matters

        Every student deserves convenient access to academic information.

        ARSD Campus is developed with accessibility in mind, with the goal of making college resources easier to use for students with different needs, including students who use screen readers and other assistive technologies.

        Accessibility is an ongoing effort, and there may still be areas that can be improved.

        If you experience difficulty using any feature, your feedback is always welcome.

        The aim is to build an experience that becomes more inclusive with every improvement.

        ## 11. Free for the Student Community

        ARSD Campus is offered completely free of charge.

        There are no advertisements, paid subscriptions or premium membership requirements.

        This project was not created to make students pay for access to their own academic information.

        It was created to make that experience simpler and more convenient.

        ## 12. Respecting College and University Decisions

        ARSD Campus respects the policies, decisions and digital resources of Atma Ram Sanatan Dharma College and the University of Delhi.

        If the college requests a change to the application, removal of particular content or discontinuation of the project, those requests will be respected.

        The intention has always been to support the student community while respecting the institution's existing systems and responsibilities.

        ## 13. Questions, Feedback or Corrections?

        No application is perfect, and every project has room to grow.

        If you notice incorrect information, outdated content, technical difficulties or accessibility issues, please feel free to contact the developer.

        Your feedback can help improve the experience for you and other students.

        Developer: Shubham Sharma

        Contact: ${DEVELOPER_ADDRESS}

        ## The Story Behind ARSD Campus

        College information should be easy to access.

        As a student myself, I have experienced the challenges of navigating multiple websites, repeatedly signing in to the student portal, searching through lengthy examination date sheets and finding information that should ideally be available in just a few moments.

        I wanted to create a better experience.

        Not another complicated platform, but something that could genuinely help students in their everyday lives.

        ARSD Campus brings together technology, accessibility and real student experiences with one simple purpose: making college life a little easier.

        This is an independent student project built with curiosity, dedication and a genuine desire to contribute to the college community.

        It is not intended to replace the college's official services or speak on behalf of the institution.

        It is simply an effort to make existing academic resources more convenient and accessible for everyone.

        Thank you for trusting this initiative, supporting its development and being a part of its journey.

        One campus. One community. A simpler student experience.

        Made by a student. Built for students. Designed for everyone.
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
