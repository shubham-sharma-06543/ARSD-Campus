package com.arsdportal.data

/** One row that opens one of the college's own live pages. */
data class CollegeLink(
    val title: String,
    val subtitle: String,
    val url: String,
    val inAppArticle: Boolean = true
)

/**
 * Evergreen directory of official ARSD College pages.
 *
 * Every entry opens the live college website page directly (in-app reader or browser) so the app
 * never carries static dates, committee convenor names, schedules, or year-tagged snapshots that
 * go stale.
 */
object CollegeInfo {

    val CAMPUS_LIFE: List<CollegeLink> = listOf(
        CollegeLink(
            "Well-being and Counselling Centre",
            "Live counselling timings, room details & support on arsdcollege.ac.in",
            "https://arsdcollege.ac.in/wellbeing.aspx"
        ),
        CollegeLink(
            "Committees and Cells",
            "Live directory of college committees and convenors",
            "https://arsdcollege.ac.in/committees.aspx"
        ),
        CollegeLink(
            "Campus and Accessibility Facilities",
            "Live accessibility & campus infrastructure details",
            "https://arsdcollege.ac.in/facilities.aspx"
        ),
        CollegeLink(
            "ARSD College Library Portal",
            "Live library catalogue, timings & digital services",
            "https://library.arsdcollege.ac.in/",
            inAppArticle = false
        )
    )

    val ADMISSIONS: List<CollegeLink> = listOf(
        CollegeLink(
            "Admissions news & updates",
            "Latest official admission notifications on arsdcollege.ac.in",
            "https://arsdcollege.ac.in/admission.aspx"
        ),
        CollegeLink(
            "Undergraduate bulletin",
            "Official undergraduate admission information",
            "https://arsdcollege.ac.in/ug_bulletin.aspx"
        ),
        CollegeLink(
            "Postgraduate bulletin",
            "Official postgraduate admission information",
            "https://arsdcollege.ac.in/pg_bulletin.aspx"
        ),
        CollegeLink(
            "Admission grievance redressal",
            "Admission help & grievance committee details",
            "https://arsdcollege.ac.in/Admission_Grievance_Redressal.aspx"
        ),
        CollegeLink(
            "Central admission committee",
            "Admission committee & contact directory",
            "https://arsdcollege.ac.in/Central_Admission_Committee.aspx"
        ),
        CollegeLink(
            "Admission forms",
            "Official ECA, sports & admission forms",
            "https://arsdcollege.ac.in/admission_forms.aspx"
        )
    )

    val RESEARCH: List<CollegeLink> = listOf(
        CollegeLink(
            "PRABODH in-house research scheme",
            "College-funded teacher and student research projects",
            "https://arsdcollege.ac.in/about_prabodh.aspx"
        ),
        CollegeLink(
            "Undergraduate research publications",
            "Student research papers published with college departments",
            "https://arsdcollege.ac.in/research_UG.aspx"
        ),
        CollegeLink(
            "Research excellence & publications",
            "Official research outputs, projects & patents",
            "https://arsdcollege.ac.in/research_excellence.aspx"
        ),
        CollegeLink(
            "Research facilities & Central Instrument Facility",
            "Equipment, labs & instrument booking information",
            "https://arsdcollege.ac.in/research_cif.aspx"
        ),
        CollegeLink(
            "Research guide & collaborations",
            "Guidelines and institutional partnerships",
            "https://arsdcollege.ac.in/research_guide.aspx"
        )
    )

    val GOVERNANCE: List<CollegeLink> = listOf(
        CollegeLink(
            "Vision and mission",
            "Official college statement and goals",
            "https://arsdcollege.ac.in/vision_and_mission.aspx"
        ),
        CollegeLink(
            "Principal's message",
            "Official message on arsdcollege.ac.in",
            "https://arsdcollege.ac.in/principal_message.aspx"
        ),
        CollegeLink(
            "Governing Body & Administration",
            "Administrative offices and governance details",
            "https://arsdcollege.ac.in/administration.aspx"
        ),
        CollegeLink(
            "Staff Council & Organogram",
            "Institutional structure and council directory",
            "https://arsdcollege.ac.in/staff_council.aspx"
        )
    )

    val QUALITY: List<CollegeLink> = listOf(
        CollegeLink(
            "NIRF",
            "National Institutional Ranking Framework submissions",
            "https://arsdcollege.ac.in/nirf.aspx"
        ),
        CollegeLink(
            "IQAC & NAAC",
            "Internal Quality Assurance Cell & accreditation records",
            "https://arsdcollege.ac.in/iqac.aspx"
        ),
        CollegeLink(
            "Programme and course outcomes",
            "Official learning outcomes by programme",
            "https://arsdcollege.ac.in/pos_cos.aspx"
        )
    )

    val ALUMNI: List<CollegeLink> = listOf(
        CollegeLink(
            "Alumni Association",
            "Official ARSD alumni network and events",
            "https://arsdcollege.ac.in/alumni_association.aspx"
        ),
        CollegeLink(
            "Find your alumni",
            "Alumni directory & registration",
            "https://arsdcollege.ac.in/find-alumni.aspx"
        )
    )
}
