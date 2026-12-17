package com.arsdportal.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.arsdportal.data.CollegeWebsiteClient
import com.arsdportal.data.DepartmentInfo
import com.arsdportal.data.DocumentKind
import com.arsdportal.data.InAppDocument
import com.arsdportal.data.PortalClient
import com.arsdportal.data.PortalLink
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactActionRow
import com.arsdportal.ui.components.CompactDropdownSelector
import com.arsdportal.data.PublicLoadNotice
import com.arsdportal.ui.components.EmptyOrErrorState
import com.arsdportal.ui.components.SavedListNotice
import com.arsdportal.ui.components.publicEmptyTitle
import com.arsdportal.ui.components.SearchBarField
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.openInCustomTabOrBrowser
import java.util.Locale
import com.arsdportal.ui.components.TappableIconButton

internal data class OfficialLink(
    val title: String,
    val detail: String,
    val url: String,
    val inAppArticle: Boolean = false,
    val authenticatedPortal: Boolean = false,
    val externalBrowserOnly: Boolean = false
)

private val nativePortalPaths = setOf(
    "home.aspx",
    "std_basic_details.aspx",
    "attendance_report_monthly.aspx",
    "submit_confirmation_of_ia_marks.aspx",
    "ct_assi_ca_marks_details.aspx",
    "paperdetails.aspx",
    "check_student_faculty_details.aspx",
    "mentor_details.aspx",
    "std_tentative_exam_form_new.aspx",
    "update_mandatory_basic_details.aspx",
    "change_password.aspx"
)

internal val libraryAndStudyLinks = listOf(
    OfficialLink("College Library", "Library department, timings & services", CollegeWebsiteClient.LIBRARY_URL, inAppArticle = true),
    OfficialLink("Library Infrastructure & E-Resources", "Digital resources, DELNET & N-LIST", CollegeWebsiteClient.LIBRARY_FACILITIES_URL, inAppArticle = true),
    OfficialLink("Library website", "The library's own site: membership, notices & study material", CollegeWebsiteClient.LIBRARY_SITE_URL, externalBrowserOnly = true),
    OfficialLink("DU CRL E-Resources", "Subscribed academic databases", CollegeWebsiteClient.DU_E_RESOURCES_URL),
    OfficialLink("Prospectus (2026-27)", "Opens the prospectus to download", "https://arsdcollege.ac.in/pdf/ARSDC%20Prospectus%202026-27-1.pdf", externalBrowserOnly = true),
    OfficialLink("Student Handbook (~66 MB)", "Opens the student handbook to download", "https://arsdcollege.ac.in/pdf/Student%20Handbook%202024-25.pdf", externalBrowserOnly = true)
)

private val portalAndExamLinks = listOf(
    OfficialLink("Online Fee Payment", "Pay college fees by bank or UPI in your browser", CollegeWebsiteClient.ARSD_FEE_PAYMENT_URL, externalBrowserOnly = true),
    OfficialLink("DU Official Results", "Check semester statement of marks", CollegeWebsiteClient.DU_RESULTS_URL),
    OfficialLink("DU Samarth Student Portal", "Admit cards, exam forms & marksheets", CollegeWebsiteClient.DU_SAMARTH_URL),
    OfficialLink("DU Revaluation Portal", "Apply for re-evaluation or rechecking", CollegeWebsiteClient.DU_REVALUATION_URL),
    OfficialLink("Update Basic Details", "Edit portal contact/basic details", "https://arsdcollege.in/Internet/Student/Update_Mandatory_Basic_Details.aspx", authenticatedPortal = true),
    OfficialLink("Change Portal Password", "Update your student portal password", "https://arsdcollege.in/Internet/Student/Change_Password.aspx", authenticatedPortal = true)
)

private val supportAndGrievanceLinks = listOf(
    OfficialLink("Well-Being & Counselling", "Medical room, counsellor and mental health support", CollegeWebsiteClient.WELLBEING_URL, inAppArticle = true),
    OfficialLink("Frequently Asked Questions (FAQ)", "Official ARSD student portal & admission FAQs", CollegeWebsiteClient.FAQ_URL, inAppArticle = true),
    OfficialLink("Principal ARSD Internship Scheme", "Student internship scheme details", CollegeWebsiteClient.INTERNSHIP_URL, inAppArticle = true),
    OfficialLink("Grievance Redressal", "Official student grievance mechanism", CollegeWebsiteClient.GRIEVANCE_URL, inAppArticle = true),
    OfficialLink("Public Grievances Officer", "Nodal officer & contact details", CollegeWebsiteClient.NODAL_OFFICER_URL, inAppArticle = true),
    OfficialLink("Anti-Ragging Committee", "ARSD anti-ragging helplines & committee", CollegeWebsiteClient.ANTI_RAGGING_URL, inAppArticle = true),
    OfficialLink("Internal Complaints Committee", "ICC committee & support", CollegeWebsiteClient.ICC_URL, inAppArticle = true),
    OfficialLink("SC/ST/OBC Cell", "Student welfare & grievance cell", CollegeWebsiteClient.SC_ST_OBC_URL, inAppArticle = true),
    OfficialLink("IA Monitoring Committee", "Internal assessment monitoring & redressal", CollegeWebsiteClient.IA_MONITORING_URL, inAppArticle = true)
)

private val campusLifeLinks = listOf(
    OfficialLink("Placement Cell", "Placements, internships and the placement brochure", CollegeWebsiteClient.PLACEMENT_CELL_URL, externalBrowserOnly = true),
    OfficialLink("Sports", "Physical education department, games and grounds", CollegeWebsiteClient.SPORTS_URL, inAppArticle = true),
    OfficialLink("NSS", "National Service Scheme unit and its activities", CollegeWebsiteClient.NSS_URL, inAppArticle = true),
    OfficialLink("NCC", "National Cadet Corps unit and enrolment", CollegeWebsiteClient.NCC_URL, inAppArticle = true),
    OfficialLink("Campus facilities", "Classrooms, labs, medical room and sports grounds", CollegeWebsiteClient.FACILITIES_URL, inAppArticle = true)
)

@Composable
fun CampusLinksScreen(
    portalLinks: List<PortalLink>,
    departments: List<DepartmentInfo> = emptyList(),
    departmentsLoading: Boolean = false,
    departmentsFetched: Boolean = false,
    onRefreshDepartments: () -> Unit = {},
    onOpenDocument: (InAppDocument) -> Unit,
    onOpenWebPortal: (String, String, Boolean) -> Unit = { _, _, _ -> },
    studentCourse: String = "",
    onMessage: (String) -> Unit = {},
    departmentsNotice: PublicLoadNotice? = null
) {
    val context = LocalContext.current
    val toolbarColor = MaterialTheme.colorScheme.surface.toArgb()
    val nonNativePortalLinks = remember(portalLinks) {
        portalLinks.filter { link ->
            val file = link.path.substringAfterLast('/').substringBefore('?').lowercase(Locale.US)
            file !in nativePortalPaths
        }
    }
    var serviceQuery by rememberSaveable { mutableStateOf("") }
    var selectedSection by rememberSaveable { mutableStateOf("ALL") }
    var sectionMenuOpen by rememberSaveable { mutableStateOf(false) }

    val sectionOptions = remember(nonNativePortalLinks.isNotEmpty()) {
        buildList {
            add("ALL" to "All services")
            add("FORMS" to "Forms, fees & results")
            add("LIBRARY" to "Library & handbooks")
            add("SUPPORT" to "Support, FAQs & grievances")
            add("CAMPUS" to "Campus life")
            add("DEPTS" to "Academic departments")
            if (nonNativePortalLinks.isNotEmpty()) add("PORTAL" to "Other portal pages")
        }
    }
    val activeSectionLabel = sectionOptions.firstOrNull { it.first == selectedSection }?.second ?: "All services"
    val q = serviceQuery.trim()
    val filteredForms = remember(q) {
        if (q.isEmpty()) portalAndExamLinks else portalAndExamLinks.filter {
            it.title.contains(q, true) || it.detail.contains(q, true)
        }
    }
    val filteredLib = remember(q) {
        if (q.isEmpty()) libraryAndStudyLinks else libraryAndStudyLinks.filter {
            it.title.contains(q, true) || it.detail.contains(q, true)
        }
    }
    val filteredSupport = remember(q) {
        if (q.isEmpty()) supportAndGrievanceLinks else supportAndGrievanceLinks.filter {
            it.title.contains(q, true) || it.detail.contains(q, true)
        }
    }
    val filteredCampus = remember(q) {
        if (q.isEmpty()) campusLifeLinks else campusLifeLinks.filter {
            it.title.contains(q, true) || it.detail.contains(q, true)
        }
    }
    val courseTokens = remember(studentCourse) {
        CollegeWebsiteClient.normalizeCourseText(studentCourse)
            .split(' ').filter { it.length >= 4 && it !in setOf("hons", "prog", "course") }.toSet()
    }
    val filteredDepts = remember(departments, q, courseTokens) {
        val base = if (q.isEmpty()) departments else departments.filter { it.name.contains(q, true) }
        if (courseTokens.isEmpty()) base else base.sortedByDescending { d ->
            val norm = CollegeWebsiteClient.normalizeCourseText(d.name)
            courseTokens.count { norm.contains(it) }
        }
    }
    val filteredPortal = remember(nonNativePortalLinks, q) {
        if (q.isEmpty()) nonNativePortalLinks else nonNativePortalLinks.filter { it.title.contains(q, true) }
    }

    fun openLink(link: OfficialLink) {
        when {
            link.externalBrowserOnly -> openInCustomTabOrBrowser(context, link.url, toolbarColor, onMessage)
            link.url.endsWith(".pdf", ignoreCase = true) -> onOpenDocument(
                InAppDocument(
                    title = link.title,
                    url = link.url,
                    sourceLabel = "arsdcollege.ac.in",
                    kind = DocumentKind.PDF
                )
            )
            link.inAppArticle -> onOpenDocument(
                InAppDocument(
                    title = link.title,
                    url = link.url,
                    sourceLabel = "arsdcollege.ac.in",
                    kind = DocumentKind.ARTICLE
                )
            )
            else -> onOpenWebPortal(link.title, link.url, link.authenticatedPortal)
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            SearchBarField(
                query = serviceQuery,
                onQueryChange = { serviceQuery = it },
                placeholder = "Search forms, library, FAQs, or departments",
                clearDescription = "Clear services search",
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            CompactDropdownSelector(
                activeLabel = activeSectionLabel,
                options = sectionOptions,
                selectedKey = selectedSection,
                onSelect = { selectedSection = it },
                accessibilityLabel = "Campus service category",
                expanded = sectionMenuOpen,
                onExpandedChange = { sectionMenuOpen = it }
            )
        }

        if ((selectedSection == "ALL" || selectedSection == "FORMS") && filteredForms.isNotEmpty()) {
            item { SectionHeader("Forms, fees & results") }
            itemsIndexed(filteredForms, key = { index, link -> "pe_${link.url}#$index" }) { _, link ->
                CleanSurfaceCard {
                    CompactActionRow(
                        title = link.title,
                        subtitle = link.detail,
                        icon = Icons.Filled.AccountBalance,
                        onClick = { openLink(link) }
                    )
                }
            }
        }

        if ((selectedSection == "ALL" || selectedSection == "LIBRARY") && filteredLib.isNotEmpty()) {
            item { SectionHeader("Library, question papers & handbooks") }
            itemsIndexed(filteredLib, key = { index, link -> "ls_${link.url}#$index" }) { _, link ->
                CleanSurfaceCard {
                    CompactActionRow(
                        title = link.title,
                        subtitle = link.detail,
                        icon = Icons.AutoMirrored.Filled.MenuBook,
                        onClick = { openLink(link) }
                    )
                }
            }
        }

        if ((selectedSection == "ALL" || selectedSection == "SUPPORT") && filteredSupport.isNotEmpty()) {
            item { SectionHeader("Student support, FAQs & grievances") }
            itemsIndexed(filteredSupport, key = { index, link -> "sg_${link.url}#$index" }) { _, link ->
                CleanSurfaceCard {
                    CompactActionRow(
                        title = link.title,
                        subtitle = link.detail,
                        icon = Icons.Filled.Description,
                        onClick = { openLink(link) }
                    )
                }
            }
        }

        if ((selectedSection == "ALL" || selectedSection == "CAMPUS") && filteredCampus.isNotEmpty()) {
            item { SectionHeader("Campus life & placements") }
            items(filteredCampus, key = { "cl_${it.url}" }) { link ->
                CleanSurfaceCard {
                    CompactActionRow(
                        title = link.title,
                        subtitle = link.detail,
                        icon = Icons.Filled.School,
                        onClick = { openLink(link) }
                    )
                }
            }
        }

        if (selectedSection == "ALL" || selectedSection == "DEPTS") {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader("Academic departments (${filteredDepts.size})")
                    TappableIconButton(onClick = onRefreshDepartments, enabled = !departmentsLoading) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh departments directory")
                    }
                }
            }
            if (departmentsLoading && departments.isEmpty()) {
                item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            } else if (departmentsNotice != null && departments.isEmpty()) {
                item {
                    EmptyOrErrorState(
                        title = publicEmptyTitle(departmentsNotice, "No department list published"),
                        body = departmentsNotice.message,
                        actionLabel = departmentsNotice.actionLabel,
                        onAction = onRefreshDepartments
                    )
                }
            } else if (departments.isEmpty() && departmentsFetched) {
                item {
                    EmptyOrErrorState(
                        title = "No department list published",
                        body = "The college website has not published a department directory yet."
                    )
                }
            } else if (departments.isEmpty()) {
                item {
                    CleanSurfaceCard {
                        CompactActionRow(
                            title = "Load department directory",
                            subtitle = "Checks the college website for a published list",
                            icon = Icons.Filled.School,
                            onClick = onRefreshDepartments
                        )
                    }
                }
            } else {
                if (departmentsNotice != null) {
                    item(key = "dept_notice") { SavedListNotice(departmentsNotice, onRefreshDepartments) }
                }
                itemsIndexed(filteredDepts, key = { index, d -> "dept_${d.url}|${d.name}#$index" }) { _, dept ->
                    val isMine = courseTokens.isNotEmpty() && courseTokens.any {
                        CollegeWebsiteClient.normalizeCourseText(dept.name).contains(it)
                    }
                    CleanSurfaceCard(
                        borderColor = if (isMine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ) {
                        CompactActionRow(
                            title = if (isMine) "Department of ${dept.name} (My course)" else "Department of ${dept.name}",
                            subtitle = "Open department overview in app",
                            icon = Icons.Filled.School,
                            onClick = {
                                onOpenDocument(
                                    InAppDocument(
                                        title = "Department of ${dept.name}",
                                        url = dept.url,
                                        sourceLabel = "arsdcollege.ac.in",
                                        kind = DocumentKind.ARTICLE
                                    )
                                )
                            }
                        )
                    }
                }
            }
        }

        if ((selectedSection == "ALL" || selectedSection == "PORTAL") && filteredPortal.isNotEmpty()) {
            item { SectionHeader("Additional portal pages") }
            itemsIndexed(filteredPortal, key = { index, link -> "pl_${link.path}#$index" }) { _, link ->
                CleanSurfaceCard {
                    CompactActionRow(
                        title = link.title,
                        subtitle = "Opens the portal page inside the app, signed in as you.",
                        onClick = { onOpenWebPortal(link.title, PortalClient.URL_STUDENT + link.path, true) }
                    )
                }
            }
        }

        val nothingVisible = filteredForms.isEmpty() && filteredLib.isEmpty() &&
            filteredSupport.isEmpty() && filteredDepts.isEmpty() && filteredPortal.isEmpty()
        // Something is always said here. With a search, the words are about the search; with no
        // search, they are about the section, because a category with nothing in it used to leave
        // the screen completely empty.
        if (nothingVisible) {
            item {
                if (q.isNotEmpty()) {
                    EmptyOrErrorState(
                        title = "No matching campus services",
                        body = "Nothing here matches \"$q\". Try a shorter search, or switch Category.",
                        actionLabel = "Clear search",
                        onAction = {
                            serviceQuery = ""
                            selectedSection = "ALL"
                        }
                    )
                } else {
                    EmptyOrErrorState(
                        title = "Nothing in this section yet",
                        body = "This category has no links right now. The other categories still do.",
                        actionLabel = "Show all",
                        onAction = { selectedSection = "ALL" }
                    )
                }
            }
        }
    }
}
