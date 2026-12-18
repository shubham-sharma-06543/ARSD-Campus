package com.arsdportal.data

/**
 * What the college's own pages say about the library, the committees and the campus itself.
 *
 * Read from library.arsdcollege.ac.in (home and services pages), the college's library
 * e-resources page, committees.aspx and facilities.aspx on 18 December 2026. The college
 * changes these; every screen that shows them also opens the college's page, which is the
 * authority.
 */
object LibraryInfo {

    const val LIBRARY_SITE = "https://library.arsdcollege.ac.in/"
    const val E_RESOURCES_PAGE = "https://arsdcollege.ac.in/library-e-resources/"

    /** The library's circulation counter hours, from its own services page. */
    const val CIRCULATION_HOURS = "9:30 am to 4:30 pm"
    const val READING_ROOM_HOURS = "9:30 am to 5:30 pm"

    /** Two counters, split by subject, as the library's own page describes them. */
    const val GROUND_FLOOR_COUNTER =
        "Commerce, Political Science, History, Economics and Computer Science"
    const val FIRST_FLOOR_COUNTER =
        "Hindi, English, Science, Sanskrit and Mathematics"

    /** The library's rules, in its own words where it matters. */
    val RULES: List<String> = listOf(
        "Borrow books by showing your identity card.",
        "An overdue book costs Rs 1.00 a day.",
        "Check the pages before the book is issued and get any damage signed at the counter; " +
            "you are responsible for damage found when you return it.",
        "Reference books, journals, newspapers and magazines stay inside the library."
    )

    /** The two rules that name students who are served differently. */
    val ACCESS_RULES: List<String> = listOf(
        "Students who are physically challenged, or from SC, ST, OBC (non-creamy layer) or EWS, " +
            "may also borrow from the students' aid fund collection.",
        "Physically challenged students are entitled to be served first at the counter."
    )

    /** The reading room, the e-library and the computers, as the library lists them. */
    val SERVICES: List<String> = listOf(
        "Reading room for students, and a separate reading area for faculty on the first floor.",
        "Electronic library with 10 computers for subscribed and open access resources.",
        "Eight computers in the reading area for e-resources.",
        "Book reservation at the reference desk: one book at a time, held for a day after the " +
            "library tells you it has come back."
    )

    /** What the library subscribes to, as its services page lists them. */
    val E_RESOURCES: List<String> = listOf(
        "EBSCO", "Wiley Library Online", "Taylor and Francis", "Indiastat", "EconLit",
        "JSTOR", "Emerald", "Scopus", "Web of Science"
    )

    /**
     * The computer cabin for visually impaired students, from the college's own page: ten
     * desktops with NVDA installed. The heading above it already says what the cabin is, so the
     * sentence carries only what the heading does not.
     */
    const val DIVYANGJAN_CABIN =
        "Ten desktop computers with the NVDA screen reader installed."

    /** The reading links the college lists for visually impaired students. */
    val VISUALLY_IMPAIRED_RESOURCES: List<String> = listOf(
        "LibriVox", "Digitalbook.io", "Lit2Go", "Open Culture", "Sugamya Pustakalaya",
        "Vargshikshak"
    )
}

/** One row of the college's committees and cells page, with the convenor it names. */
data class CollegeCommittee(val name: String, val convenor: String)

object CommitteesInfo {

    const val PAGE_URL = "https://arsdcollege.ac.in/committees.aspx"

    /**
     * The college's own list, in its own order. It is the college's list, not a selection:
     * a student looking for the cell that handles their problem should find every one.
     */
    val COMMITTEES: List<CollegeCommittee> = listOf(
        CollegeCommittee("Grievance Redressal Cell", "Prof. Vikas Kumar"),
        CollegeCommittee("SC/ST/OBC Cell", "Mr. Deepankar"),
        CollegeCommittee("Internal Complaint Committee", "Prof. Anjali Gupta"),
        CollegeCommittee("North East Student Welfare Society", "Prof. N. P. Singh"),
        CollegeCommittee("Anti-Ragging Committee", "Dr. Om Prakash Yadav"),
        CollegeCommittee("Anti-Tobacco Committee", "Dr. Geeta Devi"),
        CollegeCommittee("Women Development Cell", "Dr. Syed Mubin Zehra"),
        CollegeCommittee("Placement Cell", "Dr. Ashutosh Vishwa Bandhu"),
        CollegeCommittee("DBT Star College Scheme", "Prof. Vinita Tuli"),
        CollegeCommittee("Skill Development Cell", "Mr. Ravinder Pant"),
        CollegeCommittee("Technology Business Incubator", "Mr. Manvendra Yadav"),
        CollegeCommittee("National Productivity Council", "Prof. Manika Jain"),
        CollegeCommittee("AISHE: All India Survey on Higher Education", "Dr. Anjani Kumar Singh"),
        CollegeCommittee("NIRF", "Prof. Vinita Tuli"),
        CollegeCommittee("Admission Committee", "Prof. Vinita Tuli"),
        CollegeCommittee("Examination Committee", "Prof. Vikas Kumar"),
        CollegeCommittee("National Service Scheme (NSS)", "Dr. Geeta Devi"),
        CollegeCommittee("National Cadet Corps (NCC), Boys' Wing", "Prof. (Captain) Sandeep"),
        CollegeCommittee("National Cadet Corps (NCC), Girls' Wing", "Prof. Neeta Azad"),
        CollegeCommittee("SPARDHA: The Competitive Exam Society", "Mr. Abhash Kumar"),
        CollegeCommittee(
            "H. O. P. E.: Mental Health Awareness and Well-Being Society",
            "Dr. Vijika Pandey Singh"
        ),
        CollegeCommittee("180 DC", "Dr. Barun Kumar Jha"),
        CollegeCommittee("TEDx", "Dr. Sonam Datta"),
        CollegeCommittee("PARITANTRIKA: The Eco Club", "Dr. Kanchan Shrivastava"),
        CollegeCommittee("YUG: Yoga for Ultimate Joy Society", "Prof. Neeta Azad"),
        CollegeCommittee("VIVID: Gender and Identity Forum", "Dr. Swati Jharwal"),
        CollegeCommittee("Research and Development Cell", "Prof. Vinita Tuli"),
        CollegeCommittee("Committee for PRABODH", "Prof. Vinita Tuli"),
        CollegeCommittee("ICT Committee", "Mr. Manvendra Yadav"),
        CollegeCommittee("Website Committee", "Prof. Vinita Tuli"),
        CollegeCommittee("Visibility and Communication Cell", "Prof. Anjali Gupta"),
        CollegeCommittee("Media Cell", "Dr. Priyanka Kulhari"),
        CollegeCommittee("Screening Committee for Promotion", "Prof. Vinita Tuli"),
        CollegeCommittee(
            "Committee for Principal ARSDC Internship Scheme",
            "Prof. Manika Jain"
        ),
        CollegeCommittee("Center for Excellence", "Prof. Vinita Tuli"),
        CollegeCommittee("IPR Committee", "Prof. Anjali Gupta")
    )
}

/**
 * The admit card stamping the college announced for the November-December 2026 examinations.
 *
 * Two notices, the second correcting the venue of the first. Both windows have passed, so the
 * screen built on this says so rather than presenting a schedule that is already over.
 */
object AdmitCardInfo {

    const val NOTICE_DATE = "26 November 2026"
    const val VENUE_CHANGE_DATE = "30 November 2026"
    const val NOTICE_IMAGE_URL =
        "https://arsdcollege.ac.in/Uploads/Announcements/20261126162801_admitcard%20notice.jpeg"
    const val VENUE_IMAGE_URL =
        "https://arsdcollege.ac.in/Uploads/Announcements/20261201102727_change%20of%20venue%20admit%20card.jpeg"

    /** The last day any stream was called, so the screen can tell that the window has closed. */
    const val LAST_DAY_YEAR = 2026
    const val LAST_DAY_MONTH = 12
    const val LAST_DAY_DAY = 2

    data class Slot(val stream: String, val whenText: String, val venue: String)

    /**
     * The corrected schedule: Arts and Commerce moved from the Multipurpose Hall to the Commerce
     * Department on 30 November. Science was not changed by the second notice.
     */
    val SCHEDULE: List<Slot> = listOf(
        Slot("Science, all courses", "30 November 2026, Monday, 10:00 am to 4:00 pm", "Commerce Department"),
        Slot("Arts, all courses", "1 December 2026, Tuesday, 10:00 am to 4:00 pm", "Commerce Department"),
        Slot("Commerce, all courses", "2 December 2026, Wednesday, 10:00 am to 4:00 pm", "Commerce Department")
    )
}

object FacilitiesInfo {

    const val PAGE_URL = "https://arsdcollege.ac.in/facilities.aspx"

    /**
     * The campus as the college describes it, without the numbers a student cannot use, split the
     * way a student would ask the question: do I need a room or a ground.
     */
    val INDOORS: List<String> = listOf(
        "Classrooms with projectors, research and teaching laboratories, computer labs, and " +
            "seminar halls with ICT facilities.",
        "Boys' and girls' common rooms, with a sanitary dispenser in the girls' room.",
        "A photocopy and printing centre."
    )

    val OUTDOORS: List<String> = listOf(
        "An atrium that seats 500, with lawns and a cricket ground.",
        "Courts for basketball, volleyball and badminton, table tennis, and an open gymnasium.",
        "Parking for students and faculty."
    )

    /**
     * The two rooms that have a screen of their own. A bullet saying they exist sends a student
     * hunting for the screen that says when they are open and who to contact; one line of pointer
     * does the same job without the hunt.
     */
    const val ROOMS_POINTER =
        "The medical room and the counsellor's room, with their hours and who to contact, are " +
            "described on the Wellbeing screen."

    /**
     * Where the college is. Kept out of the campus list because it is not a facility: it is the
     * thing a student needs before the list means anything, and as the last of eight bullets it
     * was the first line to fall off the bottom of the screen.
     */
    const val LOCATION = "Ring Road, Dhaula Kuan. Reachable by Delhi Metro."

    /**
     * The accessibility facilities the college itself lists. This is the list a disabled student
     * needs before deciding whether a building is usable, so it is kept in the college's words.
     */
    val ACCESSIBILITY: List<String> = listOf(
        "Ramps",
        "Wheelchairs",
        "Tactile pathways",
        "Customized washrooms",
        "Teaching aids in the library"
    )
}
