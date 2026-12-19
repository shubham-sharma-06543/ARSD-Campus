package com.arsdportal.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.arsdportal.R
import com.arsdportal.data.CollegeInfo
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
    val externalBrowserOnly: Boolean = false,
    val brandDrawable: Int? = null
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
    OfficialLink("DU CRL E-Resources", "Subscribed academic databases", CollegeWebsiteClient.DU_E_RESOURCES_URL),
    OfficialLink("Prospectus (2026-27)", "Opens the prospectus to download", "https://arsdcollege.ac.in/pdf/ARSDC%20Prospectus%202026-27-1.pdf", externalBrowserOnly = true),
    OfficialLink("Student Handbook (~66 MB)", "Opens the student handbook to download", "https://arsdcollege.ac.in/pdf/Student%20Handbook%202024-25.pdf", externalBrowserOnly = true)
)

private val portalAndExamLinks = listOf(
    OfficialLink("ARSD College Website", "Official college website (arsdcollege.ac.in)", CollegeWebsiteClient.BASE_SITE, externalBrowserOnly = true, brandDrawable = R.drawable.arsd_college_crest),
    OfficialLink("ARSD Student Portal", "Official ARSD student portal login", CollegeWebsiteClient.ARSD_STUDENT_PORTAL_URL, externalBrowserOnly = true),
    OfficialLink("Online Fee Payment", "Pay college fees via bank/UPI in browser tab", CollegeWebsiteClient.ARSD_FEE_PAYMENT_URL, externalBrowserOnly = true),
    OfficialLink("DU Official Results", "Check semester statement of marks", CollegeWebsiteClient.DU_RESULTS_URL),
    OfficialLink("DU Samarth Student Portal", "Check IA & CA marks, admit cards, exam forms", CollegeWebsiteClient.DU_SAMARTH_URL, externalBrowserOnly = true, brandDrawable = R.drawable.ic_brand_samarth),
    OfficialLink("DU Revaluation Portal", "Apply for re-evaluation or rechecking", CollegeWebsiteClient.DU_REVALUATION_URL),
    OfficialLink("ARSD College on Instagram", "Official college account (@_arsdcollege_)", "https://www.instagram.com/_arsdcollege_/", externalBrowserOnly = true, brandDrawable = R.drawable.ic_brand_instagram),
    OfficialLink("ARSD College on YouTube", "Official college YouTube channel", "https://youtube.com/@arsdcollegeuniversityofdel4142", externalBrowserOnly = true),
    OfficialLink("ARSD College on LinkedIn", "Official college LinkedIn page", "https://www.linkedin.com/school/atma-ram-sanatan-dharma-college/", externalBrowserOnly = true),
    OfficialLink("ARSD College on X", "Official college handle (@arsdcollegedu)", "https://x.com/arsdcollegedu", externalBrowserOnly = true),
    OfficialLink("ARSD College on Facebook", "Official college Facebook page", "https://www.facebook.com/share/1BgSTVqEyi/", externalBrowserOnly = true),
    OfficialLink("ARSD Campus Updates (Telegram)", "Telegram group chat (ARSD Campus Updates)", CollegeWebsiteClient.ARSD_CAMPUS_UPDATES_TELEGRAM_URL, externalBrowserOnly = true, brandDrawable = R.drawable.ic_brand_telegram),
    OfficialLink("ARSD Telegram Channel", "College updates channel on Telegram", CollegeWebsiteClient.TELEGRAM_CHANNEL_URL, externalBrowserOnly = true, brandDrawable = R.drawable.ic_brand_telegram),
    OfficialLink("ARSD WhatsApp Channel", "College updates channel on WhatsApp", CollegeWebsiteClient.WHATSAPP_CHANNEL_URL, externalBrowserOnly = true, brandDrawable = R.drawable.ic_brand_whatsapp),
    OfficialLink("ARSD DIGITAL Helpdesk", "WhatsApp helpdesk group chat", CollegeWebsiteClient.HELPDESK_WHATSAPP_GROUP_URL, externalBrowserOnly = true, brandDrawable = R.drawable.ic_brand_whatsapp),
    OfficialLink("ARSD DIGITAL (Instagram)", "@arsd_digital on Instagram", CollegeWebsiteClient.ARSD_DIGITAL_INSTAGRAM_URL, externalBrowserOnly = true, brandDrawable = R.drawable.ic_brand_instagram),
    OfficialLink("Update Basic Details", "Edit portal contact/basic details", "https://arsdcollege.in/Internet/Student/Update_Mandatory_Basic_Details.aspx", authenticatedPortal = true),
    OfficialLink("Change Portal Password", "Update your student portal password", "https://arsdcollege.in/Internet/Student/Change_Password.aspx", authenticatedPortal = true)
)

private val supportAndGrievanceLinks = listOf(
    OfficialLink("Frequently Asked Questions (FAQ)", "Official ARSD student portal & admission FAQs", CollegeWebsiteClient.FAQ_URL, inAppArticle = true),
    OfficialLink("Principal ARSD Internship Scheme", "Student internship scheme details", CollegeWebsiteClient.INTERNSHIP_URL, inAppArticle = true),
    OfficialLink("Grievance Redressal", "Official student grievance mechanism", CollegeWebsiteClient.GRIEVANCE_URL, inAppArticle = true),
    OfficialLink("Public Grievances Officer", "Nodal officer & contact details", CollegeWebsiteClient.NODAL_OFFICER_URL, inAppArticle = true),
    OfficialLink("Anti-Ragging Committee", "ARSD anti-ragging helplines & committee", CollegeWebsiteClient.ANTI_RAGGING_URL, inAppArticle = true),
    OfficialLink("Internal Complaints Committee", "ICC committee & support", CollegeWebsiteClient.ICC_URL, inAppArticle = true),
    OfficialLink("SC/ST/OBC Cell", "Student welfare & grievance cell", CollegeWebsiteClient.SC_ST_OBC_URL, inAppArticle = true),
    OfficialLink("IA Monitoring Committee", "Internal assessment monitoring & redressal", CollegeWebsiteClient.IA_MONITORING_URL, inAppArticle = true)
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
            add("FORMS" to "Forms, fees & official socials")
            add("ADMISSIONS" to "Admissions & add-on courses")
            add("RESEARCH" to "Research & PRABODH")
            add("GOVERNANCE" to "Governance, IQAC & alumni")
            add("LIBRARY" to "Library & handbooks")
            add("SUPPORT" to "Support, FAQs & grievances")
            add("DEPTS" to "Academic departments")
            if (nonNativePortalLinks.isNotEmpty()) add("PORTAL" to "Additional portal pages")
        }
    }
    LaunchedEffect(nonNativePortalLinks.isEmpty()) {
        if (nonNativePortalLinks.isEmpty() && selectedSection == "PORTAL") {
            selectedSection = "ALL"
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
    val admissionAndAddonLinks = remember {
        CollegeInfo.ADMISSIONS + com.arsdportal.data.CollegeLink(
            "Add-on courses at ARSD (PDF)",
            "Skill and certificate courses alongside a degree",
            CollegeInfo.ADD_ON_COURSES_PDF
        )
    }
    val filteredAdmissions = remember(q) {
        if (q.isEmpty()) admissionAndAddonLinks else admissionAndAddonLinks.filter {
            it.title.contains(q, true) || it.subtitle.contains(q, true)
        }
    }
    val filteredResearch = remember(q) {
        if (q.isEmpty()) CollegeInfo.RESEARCH else CollegeInfo.RESEARCH.filter {
            it.title.contains(q, true) || it.subtitle.contains(q, true)
        }
    }
    val governanceAndAlumniLinks = remember {
        CollegeInfo.GOVERNANCE + CollegeInfo.QUALITY + CollegeInfo.ALUMNI
    }
    val filteredGovernance = remember(q) {
        if (q.isEmpty()) governanceAndAlumniLinks else governanceAndAlumniLinks.filter {
            it.title.contains(q, true) || it.subtitle.contains(q, true)
        }
    }
    val filteredPortal = remember(nonNativePortalLinks, q) {
        if (q.isEmpty()) nonNativePortalLinks else nonNativePortalLinks.filter { it.title.contains(q, true) }
    }

    fun openCollegeDirectoryLink(link: com.arsdportal.data.CollegeLink) {
        if (link.url.endsWith(".pdf", ignoreCase = true)) {
            onOpenDocument(
                InAppDocument(
                    title = link.title,
                    url = link.url,
                    sourceLabel = "College Document",
                    kind = DocumentKind.PDF
                )
            )
        } else {
            onOpenWebPortal(link.title, link.url, false)
        }
    }

    fun openLink(link: OfficialLink) {
        when {
            link.externalBrowserOnly -> openInCustomTabOrBrowser(context, link.url, toolbarColor, onMessage)
            link.url.endsWith(".pdf", ignoreCase = true) -> onOpenDocument(
                InAppDocument(
                    title = link.title,
                    url = link.url,
                    sourceLabel = "College Document",
                    kind = DocumentKind.PDF
                )
            )
            link.inAppArticle -> onOpenDocument(
                InAppDocument(
                    title = link.title,
                    url = link.url,
                    sourceLabel = "College Website",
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
            item { SectionHeader("Forms, fees & official socials") }
            itemsIndexed(filteredForms, key = { idx, it -> "pe_${idx}_${it.url}" }) { _, link ->
                CleanSurfaceCard {
                    CompactActionRow(
                        title = link.title,
                        subtitle = link.detail,
                        icon = if (link.brandDrawable == null) Icons.Filled.AccountBalance else null,
                        painter = link.brandDrawable?.let { painterResource(it) },
                        onClick = { openLink(link) }
                    )
                }
            }
        }

        if ((selectedSection == "ALL" || selectedSection == "ADMISSIONS") && filteredAdmissions.isNotEmpty()) {
            item { SectionHeader("Admissions & add-on courses") }
            itemsIndexed(filteredAdmissions, key = { idx, it -> "adm_${idx}_${it.url}" }) { _, link ->
                CleanSurfaceCard {
                    CompactActionRow(
                        title = link.title,
                        subtitle = link.subtitle,
                        icon = Icons.Filled.School,
                        onClick = { openCollegeDirectoryLink(link) }
                    )
                }
            }
        }

        if ((selectedSection == "ALL" || selectedSection == "RESEARCH") && filteredResearch.isNotEmpty()) {
            item { SectionHeader("Research & PRABODH") }
            itemsIndexed(filteredResearch, key = { idx, it -> "res_${idx}_${it.url}" }) { _, link ->
                CleanSurfaceCard {
                    CompactActionRow(
                        title = link.title,
                        subtitle = link.subtitle,
                        icon = Icons.Filled.Description,
                        onClick = { openCollegeDirectoryLink(link) }
                    )
                }
            }
        }

        if ((selectedSection == "ALL" || selectedSection == "GOVERNANCE") && filteredGovernance.isNotEmpty()) {
            item { SectionHeader("Governance, IQAC & alumni") }
            itemsIndexed(filteredGovernance, key = { idx, it -> "gov_${idx}_${it.url}" }) { _, link ->
                CleanSurfaceCard {
                    CompactActionRow(
                        title = link.title,
                        subtitle = link.subtitle,
                        icon = Icons.Filled.AccountBalance,
                        onClick = { openCollegeDirectoryLink(link) }
                    )
                }
            }
        }

        if ((selectedSection == "ALL" || selectedSection == "LIBRARY") && filteredLib.isNotEmpty()) {
            item { SectionHeader("Library, question papers & handbooks") }
            itemsIndexed(filteredLib, key = { idx, it -> "ls_${idx}_${it.url}" }) { _, link ->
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
            itemsIndexed(filteredSupport, key = { idx, it -> "sg_${idx}_${it.url}" }) { _, link ->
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

        if (selectedSection == "ALL" || selectedSection == "DEPTS") {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.weight(1f).padding(end = 8.dp)) {
                        SectionHeader("Academic departments (${filteredDepts.size})")
                    }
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
                itemsIndexed(filteredDepts, key = { idx, d -> "dept_${idx}_${d.url}|${d.name}" }) { _, dept ->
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
                                        sourceLabel = "College Website",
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
            itemsIndexed(filteredPortal, key = { idx, it -> "pl_${idx}_${it.path}" }) { _, link ->
                CleanSurfaceCard {
                    CompactActionRow(
                        title = link.title,
                        subtitle = "Opens inside the app, already signed in",
                        icon = Icons.Filled.Public,
                        onClick = { onOpenWebPortal(link.title, PortalClient.URL_STUDENT + link.path, true) }
                    )
                }
            }
        }

        val nothingVisible = when (selectedSection) {
            "FORMS" -> filteredForms.isEmpty()
            "ADMISSIONS" -> filteredAdmissions.isEmpty()
            "RESEARCH" -> filteredResearch.isEmpty()
            "GOVERNANCE" -> filteredGovernance.isEmpty()
            "LIBRARY" -> filteredLib.isEmpty()
            "SUPPORT" -> filteredSupport.isEmpty()
            "DEPTS" -> filteredDepts.isEmpty()
            "PORTAL" -> filteredPortal.isEmpty()
            else -> filteredForms.isEmpty() && filteredAdmissions.isEmpty() &&
                filteredResearch.isEmpty() && filteredGovernance.isEmpty() &&
                filteredLib.isEmpty() && filteredSupport.isEmpty() &&
                filteredDepts.isEmpty() && filteredPortal.isEmpty()
        }
        if (q.isNotEmpty() && nothingVisible) {
            item {
                EmptyOrErrorState(
                    title = "No matching campus services",
                    body = "Try clearing your search or switching Category.",
                    actionLabel = "Reset filter",
                    onAction = {
                        serviceQuery = ""
                        selectedSection = "ALL"
                    }
                )
            }
        }
    }
}
