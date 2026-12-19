package com.arsdportal.data

/** One row that opens one of the college's own pages. */
data class CollegeLink(
    val title: String,
    val subtitle: String,
    val url: String
)

/**
 * The college's own information pages, grouped the way the college groups them.
 *
 * Every address here was read from the college's menus on 18 December 2026. These are links to
 * the college's pages rather than copies of them, because a bulletin or a committee list changes
 * and a copy inside the app would quietly go stale.
 */
object CollegeInfo {

    const val ADD_ON_COURSES_PDF = "https://arsdcollege.ac.in/course/Add-On_Courses_ARSD_Report.pdf"

    /** Admissions, in the order a student meets them. */
    val ADMISSIONS: List<CollegeLink> = listOf(
        CollegeLink(
            "Latest news and updates",
            "What the college has posted about admissions now",
            "https://arsdcollege.ac.in/admission.aspx"
        ),
        CollegeLink(
            "Undergraduate bulletin 2026",
            "The college's undergraduate admission information",
            "https://arsdcollege.ac.in/ug_bulletin.aspx"
        ),
        CollegeLink(
            "Postgraduate bulletin 2026",
            "The college's postgraduate admission information",
            "https://arsdcollege.ac.in/pg_bulletin.aspx"
        ),
        CollegeLink(
            "Admission grievance redressal",
            "Where to take a problem with an admission",
            "https://arsdcollege.ac.in/Admission_Grievance_Redressal.aspx"
        ),
        CollegeLink(
            "Central admission committee 2026-2027",
            "The committee that handles admissions this year",
            "https://arsdcollege.ac.in/Central_Admission_Committee.aspx"
        ),
        CollegeLink(
            "Admission forms",
            "The college's own forms, including the ECA and sports undertakings",
            "https://arsdcollege.ac.in/admission_forms.aspx"
        )
    )

    /** Research at the college, starting with the two things a student can take part in. */
    val RESEARCH: List<CollegeLink> = listOf(
        CollegeLink(
            "PRABODH, the in-house research scheme",
            "The college's own scheme, which funds teachers and students to research together",
            "https://arsdcollege.ac.in/about_prabodh.aspx"
        ),
        CollegeLink(
            "Undergraduate research publication",
            "Papers published by ARSD students, with the journal and the year",
            "https://arsdcollege.ac.in/research_UG.aspx"
        ),
        CollegeLink(
            "Research excellence",
            "What the college counts as its research work",
            "https://arsdcollege.ac.in/research_excellence.aspx"
        ),
        CollegeLink(
            "Research publications",
            "The college's published papers",
            "https://arsdcollege.ac.in/research_publication.aspx"
        ),
        CollegeLink(
            "Research projects",
            "Projects running at the college",
            "https://arsdcollege.ac.in/research_projects.aspx"
        ),
        CollegeLink(
            "Patents",
            "Patents filed by the college",
            "https://arsdcollege.ac.in/research_patent.aspx"
        ),
        CollegeLink(
            "Research facilities",
            "The equipment and laboratories research uses",
            "https://arsdcollege.ac.in/research_facilities.aspx"
        ),
        CollegeLink(
            "Central Instrument Facility",
            "The shared instruments, and how they are booked",
            "https://arsdcollege.ac.in/research_cif.aspx"
        ),
        CollegeLink(
            "Star College Scheme",
            "The DBT scheme the college runs under",
            "https://arsdcollege.ac.in/research_star_college_scheme.aspx"
        ),
        CollegeLink(
            "Conferences at ARSD",
            "Conferences the college has held",
            "https://arsdcollege.ac.in/research_conferences.aspx"
        ),
        CollegeLink(
            "Research guide",
            "The college's guide to doing research here",
            "https://arsdcollege.ac.in/research_guide.aspx"
        ),
        CollegeLink(
            "Collaborations",
            "Institutions the college works with",
            "https://arsdcollege.ac.in/research_collaborations.aspx"
        )
    )

    /** How the college is run. */
    val GOVERNANCE: List<CollegeLink> = listOf(
        CollegeLink(
            "Vision and mission",
            "What the college says it is for",
            "https://arsdcollege.ac.in/vision_and_mission.aspx"
        ),
        CollegeLink(
            "Principal's welcome",
            "The Principal's own message",
            "https://arsdcollege.ac.in/principal_message.aspx"
        ),
        CollegeLink(
            "Chairperson's message",
            "The Governing Body chairperson's message",
            "https://arsdcollege.ac.in/chairperson_message.aspx"
        ),
        CollegeLink(
            "Governing Body",
            "Who sits on the college's Governing Body",
            "https://arsdcollege.ac.in/governing_body.aspx"
        ),
        CollegeLink(
            "Administration",
            "The college's administrative offices",
            "https://arsdcollege.ac.in/administration.aspx"
        ),
        CollegeLink(
            "Organogram",
            "How the offices fit together",
            "https://arsdcollege.ac.in/ORGANOGRAM.aspx"
        ),
        CollegeLink(
            "Staff Council",
            "The college's Staff Council",
            "https://arsdcollege.ac.in/staff_council.aspx"
        ),
        CollegeLink(
            "Milestones",
            "The college's history, in dates",
            "https://arsdcollege.ac.in/milestones_arsd.aspx"
        ),
        CollegeLink(
            "Hall of Fame",
            "Students and staff the college honours",
            "https://arsdcollege.ac.in/hall-of-fame.aspx"
        )
    )

    /** The college's quality record: the papers an inspector, or a future employer, would ask for. */
    val QUALITY: List<CollegeLink> = listOf(
        CollegeLink(
            "NIRF",
            "The college's National Institutional Ranking Framework submissions",
            "https://arsdcollege.ac.in/nirf.aspx"
        ),
        CollegeLink(
            "IQAC",
            "The Internal Quality Assurance Cell",
            "https://arsdcollege.ac.in/iqac.aspx"
        ),
        CollegeLink(
            "IQAC committee",
            "Who sits on the IQAC",
            "https://arsdcollege.ac.in/iqac_committee.aspx"
        ),
        CollegeLink(
            "NAAC IIQA",
            "The college's NAAC submission",
            "https://arsdcollege.ac.in/naac_iiqa.aspx"
        ),
        CollegeLink(
            "Self Study Report",
            "The college's self study report for NAAC",
            "https://arsdcollege.ac.in/self_study_report.aspx"
        ),
        CollegeLink(
            "AQAR reports",
            "The college's yearly quality reports",
            "https://arsdcollege.ac.in/aqar_reports_iqac.aspx"
        ),
        CollegeLink(
            "College distinctiveness",
            "What the college says sets it apart",
            "https://arsdcollege.ac.in/college_distinctiveness.aspx"
        ),
        CollegeLink(
            "Best practices",
            "The practices the college reports to NAAC",
            "https://arsdcollege.ac.in/best_practices.aspx"
        ),
        CollegeLink(
            "Programme and course outcomes",
            "What each programme is meant to leave you able to do",
            "https://arsdcollege.ac.in/pos_cos.aspx"
        )
    )

    val ALUMNI: List<CollegeLink> = listOf(
        CollegeLink(
            "Alumni Association",
            "The college's alumni association",
            "https://arsdcollege.ac.in/alumni_association.aspx"
        ),
        CollegeLink(
            "Distinguished alumni",
            "Alumni the college honours",
            "https://arsdcollege.ac.in/alumni_distinguished.aspx"
        ),
        CollegeLink(
            "Find your alumni",
            "Look up former students",
            "https://arsdcollege.ac.in/find-alumni.aspx"
        ),
        CollegeLink(
            "Confluentia",
            "The college's alumni meet",
            "https://arsdcollege.ac.in/Confluentia.aspx"
        ),
        CollegeLink(
            "Support the college",
            "Ways alumni give back",
            "https://arsdcollege.ac.in/support-us.aspx"
        )
    )
}
