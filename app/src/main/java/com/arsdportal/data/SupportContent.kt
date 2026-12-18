package com.arsdportal.data

/**
 * What the college's own pages say about support a student can reach, kept in one place so
 * every screen quotes the same facts instead of its own version of them.
 *
 * Read from the college's Well-being page (arsdcollege.ac.in/wellbeing.aspx) and its own
 * notices on 18 December 2026. The college can change any of it; every screen that shows
 * these facts also offers the college's page, which is the authority.
 */
object SupportContent {

    const val WELLBEING_PAGE = "https://arsdcollege.ac.in/wellbeing.aspx"
    const val ANNOUNCEMENTS_PAGE = "https://arsdcollege.ac.in/announcements.aspx"

    // The medical room, as the college describes it.
    const val MEDICAL_ROOM_WHERE = "Ground floor, beside the Administrative Block"
    const val MEDICAL_ROOM_HOURS = "9:00 AM to 5:00 PM, on all working days"
    const val MEDICAL_ROOM_STAFF = "The nursing officer on duty"

    // Confidential counselling, as the college describes it.
    const val COUNSELLING_DAYS = "Monday, Wednesday and Friday"
    const val COUNSELLING_TIME = "12:30 PM to 2:30 PM"
    const val COUNSELLING_ROOM = "NSS Room 61"
    const val COUNSELLOR_NAME = "the college counsellor"
    const val COUNSELLOR_EMAIL = "counsellor@arsd.du.ac.in"

    // The college's "Mental Support during Examination" notice of 11 December 2026 tells students
    // to message this number for a Google Meet link to an online counselling session.
    const val COUNSELLING_WHATSAPP = "7678687819"
    const val COUNSELLING_WHATSAPP_LINK = "https://wa.me/917678687819"

    /** The college's own line for the centre, quoted as it prints it. */
    const val CENTRE_MOTTO = "It's ok to be not okay."
}

/**
 * The 17 December 2026 notice that moved internal assessment and continuous assessment
 * verification to the DU Samarth portal, and the steps a student actually follows there.
 *
 * The notice itself is a photographed sheet of paper on the college's website, which a screen
 * reader cannot read at all. These lines are its content in words, so the deadline reaches a
 * student who cannot see the picture.
 */
object SamarthGuide {

    const val PORTAL_URL = "https://slc.uod.ac.in/index.php/site/login"
    const val NOTICE_DATE = "17 December 2026"
    const val NOTICE_LAST_DATE = "21 December 2026 (Monday)"
    const val NOTICE_SEMESTERS = "Semester I, III, V and VII"
    const val NOTICE_IMAGE_URL =
        "https://arsdcollege.ac.in/Uploads/Announcements/20261217172845_verification%20of%20IA.jpeg"

    /** The path through the Samarth portal, in the order a student taps it. */
    val STEPS: List<String> = listOf(
        "Open the DU Samarth portal and sign in.",
        "Choose \"For Examination Form\".",
        "Open \"Component-wise Result\".",
        "Tap Actions on a paper to see its internal assessment and tutorial marks.",
        "If a mark is wrong, tell the teacher who teaches that paper before the last date."
    )
}
