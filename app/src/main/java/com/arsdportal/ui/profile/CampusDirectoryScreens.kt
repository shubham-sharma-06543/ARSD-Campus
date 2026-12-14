package com.arsdportal.ui.profile

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.arsdportal.data.AcademicCalendarItem
import com.arsdportal.data.CollegeSocietyItem
import com.arsdportal.data.CollegeWebsiteClient
import com.arsdportal.data.DocumentKind
import com.arsdportal.data.HelpDeskContact
import com.arsdportal.data.InAppDocument
import com.arsdportal.data.ScholarshipInfo
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactDropdownSelector
import com.arsdportal.ui.components.EmptyOrErrorState
import com.arsdportal.ui.components.PullRefreshHost
import com.arsdportal.ui.components.SearchBarField
import com.arsdportal.ui.components.SectionHeader

@Composable
fun SocietiesScreen(
    items: List<CollegeSocietyItem>,
    loading: Boolean,
    onRefresh: () -> Unit,
    onOpenDocument: (InAppDocument) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var categoryFilter by rememberSaveable { mutableStateOf("ALL") }
    var categoryMenuOpen by remember { mutableStateOf(false) }

    val categories = remember(items) {
        listOf("ALL") + items.map { it.category }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val categoryOptions = remember(categories, items.size) {
        categories.map { cat -> cat to if (cat == "ALL") "All categories (${items.size})" else cat }
    }
    val activeCatLabel = categoryOptions.firstOrNull { it.first == categoryFilter }?.second ?: "All categories (${items.size})"
    val filtered = remember(items, query, categoryFilter) {
        val byCat = if (categoryFilter == "ALL") items else items.filter { it.category == categoryFilter }
        val q = query.trim()
        if (q.isEmpty()) byCat else byCat.filter {
            it.name.contains(q, true) || it.category.contains(q, true)
        }
    }

    PullRefreshHost(isRefreshing = loading, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SearchBarField(
                        query = query,
                        onQueryChange = { query = it },
                        placeholder = "Filter society or category",
                        clearDescription = "Clear societies filter",
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onRefresh, enabled = !loading) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh societies directory")
                    }
                }
                if (categories.size > 2) {
                    CompactDropdownSelector(
                        activeLabel = activeCatLabel,
                        options = categoryOptions,
                        selectedKey = categoryFilter,
                        onSelect = { categoryFilter = it },
                        accessibilityLabel = "Society category",
                        expanded = categoryMenuOpen,
                        onExpandedChange = { categoryMenuOpen = it }
                    )
                }
            }

            if (filtered.isEmpty() && !loading) {
                Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    EmptyOrErrorState(
                        title = if (items.isEmpty()) "No societies loaded" else "No matching societies",
                        body = if (items.isEmpty()) {
                            "Pull down or tap Refresh to fetch active student societies from arsdcollege.ac.in."
                        } else {
                            "Try clearing your filter."
                        },
                        actionLabel = if (items.isEmpty()) "Load societies" else "Clear filter",
                        onAction = {
                            if (items.isEmpty()) onRefresh() else {
                                query = ""
                                categoryFilter = "ALL"
                            }
                        }
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item(key = "soc_header") {
                        SectionHeader("Student societies & clubs (${filtered.size})")
                    }
                    items(filtered, key = { s -> "${s.name}|${s.url}" }) { soc ->
                        CleanSurfaceCard(
                            onClick = {
                                onOpenDocument(
                                    InAppDocument(
                                        title = soc.name,
                                        url = soc.url,
                                        sourceLabel = "arsdcollege.ac.in",
                                        kind = DocumentKind.ARTICLE
                                    )
                                )
                            }
                        ) {
                            Text(
                                text = soc.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = soc.category,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AcademicCalendarScreen(
    items: List<AcademicCalendarItem>,
    loading: Boolean,
    onRefresh: () -> Unit,
    onOpenDocument: (InAppDocument) -> Unit
) {
    PullRefreshHost(isRefreshing = loading, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (items.isEmpty() && !loading) {
                Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    EmptyOrErrorState(
                        title = "No calendar PDFs loaded",
                        body = "Pull down or tap Refresh to fetch official academic calendars and holiday lists from arsdcollege.ac.in.",
                        actionLabel = "Refresh",
                        onAction = onRefresh
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "ARSD & DU session calendars",
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = onRefresh, enabled = !loading) {
                                Icon(Icons.Filled.Refresh, contentDescription = "Refresh calendar")
                            }
                        }
                    }
                    items(items, key = { it.url }) { cal ->
                        CleanSurfaceCard(
                            onClick = {
                                onOpenDocument(
                                    InAppDocument(
                                        title = cal.title,
                                        url = cal.url,
                                        sourceLabel = "Academic Calendar",
                                        kind = DocumentKind.PDF
                                    )
                                )
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = cal.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                if (cal.isCurrent) {
                                    Surface(
                                        shape = MaterialTheme.shapes.extraSmall,
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = "Current",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private val verifiedHelpDeskContacts = listOf(
    HelpDeskContact("Overall & Arts", "Ms. Sample Officer", "0000000001", "sample.officer@example.com"),
    HelpDeskContact("Commerce", "Ms. Sample Officer", "0000000002", "sample.officer2@example.com"),
    HelpDeskContact("Science", "Mr. Sample Officer", "0000000003", "sample.officer3@example.com"),
    HelpDeskContact("College Office / Principal", "ARSD College Office (10 AM – 4 PM)", "+911124113436", "principal@example.com")
)

@Composable
fun HelpDeskScreen(
    liveContacts: List<HelpDeskContact>,
    loading: Boolean,
    onRefresh: () -> Unit
) {
    val context = LocalContext.current
    val mergedContacts = remember(liveContacts) {
        if (liveContacts.isEmpty()) verifiedHelpDeskContacts
        else {
            val base = liveContacts.toMutableList()
            val office = verifiedHelpDeskContacts.last()
            if (base.none { it.email.equals(office.email, ignoreCase = true) }) base.add(office)
            base
        }
    }

    PullRefreshHost(isRefreshing = loading, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (loading) {
                item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            }
            item {
                Text(
                    text = if (liveContacts.isEmpty()) {
                        "Showing bundled college directory because live help desk data was unavailable. Pull down to refresh."
                    } else {
                        "Live directory from arsdcollege.ac.in, plus College Office."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(mergedContacts, key = { "${it.stream}|${it.email}|${it.officerName}" }) { contact ->
                CleanSurfaceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                                .semantics(mergeDescendants = true) {}
                        ) {
                            Text(
                                text = contact.stream,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = contact.officerName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = listOf(contact.phone, contact.email).filter { it.isNotBlank() }.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row {
                            if (contact.phone.isNotBlank()) {
                                IconButton(onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${contact.phone}")))
                                    }
                                }) {
                                    Icon(Icons.Filled.Call, contentDescription = "Call ${contact.officerName}")
                                }
                            }
                            if (contact.email.isNotBlank()) {
                                IconButton(onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${contact.email}")))
                                    }
                                }) {
                                    Icon(Icons.Filled.Email, contentDescription = "Email ${contact.officerName}")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private val fallbackScholarships = listOf(
    ScholarshipInfo("National Scholarship Portal (NSP)", "Academic & income criteria", "All courses"),
    ScholarshipInfo("E-District Delhi / State Portals", "Resident, category & income criteria", "All courses"),
    ScholarshipInfo("Taneja Foundation Scholarship", "10 Students (Merit + Need)", "All courses"),
    ScholarshipInfo("Sultan Chand Dropadi Devi Memorial", "Best Student", "B.Com. (Hons.)"),
    ScholarshipInfo("Dr. Usha Aggarwal Tejaswi", "Best Student", "B.Com. (Prog.)"),
    ScholarshipInfo("Principal C.L. Suri Memorial Prize", "Best Student", "B.A. (Hons.) Political Science"),
    ScholarshipInfo("Sanjeev Arora Memorial Prize", "Best Student", "B.Sc. (Hons.) Computer Science"),
    ScholarshipInfo("Jitender Arora Memorial Prize", "Best Student", "B.A. (Prog.)")
)

@Composable
fun ScholarshipsScreen(
    items: List<ScholarshipInfo>,
    loading: Boolean,
    onRefresh: () -> Unit,
    studentCourse: String = "",
    onOpenWebPortal: (String, String, Boolean) -> Unit = { _, _, _ -> }
) {
    val base = if (items.isNotEmpty()) items else fallbackScholarships
    val courseTokens = remember(studentCourse) {
        CollegeWebsiteClient.normalizeCourseText(studentCourse)
            .split(' ').filter { it.length >= 3 && it !in setOf("hons", "prog", "course") }.toSet()
    }
    val shown = remember(base, courseTokens) {
        if (courseTokens.isEmpty()) base else base.sortedByDescending { info ->
            val norm = CollegeWebsiteClient.normalizeCourseText(info.course)
            when {
                courseTokens.any { norm.contains(it) } -> 2
                info.course.contains("all", true) -> 1
                else -> 0
            }
        }
    }

    PullRefreshHost(isRefreshing = loading, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ARSD College scholarships & prizes",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onRefresh, enabled = !loading) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh scholarships")
                        }
                    }
                }
                items(shown, key = { "${it.name}|${it.course}|${it.criteria}" }) { item ->
                    val isForCourse = courseTokens.isNotEmpty() && courseTokens.any {
                        CollegeWebsiteClient.normalizeCourseText(item.course).contains(it)
                    }
                    CleanSurfaceCard(
                        borderColor = if (isForCourse) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.semantics(mergeDescendants = true) {}
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            if (isForCourse) {
                                Surface(
                                    shape = MaterialTheme.shapes.extraSmall,
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = "For your course",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Course: ${item.course} · Criteria: ${item.criteria}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                item {
                    CleanSurfaceCard(onClick = {
                        onOpenWebPortal("National Scholarship Portal", "https://scholarships.gov.in/", false)
                    }) {
                        Text("National Scholarship Portal (NSP)", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Apply or track central/state scholarships inside the app",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                item {
                    CleanSurfaceCard(onClick = {
                        onOpenWebPortal("E-District Delhi Portal", "https://edistrict.delhigovt.nic.in/", false)
                    }) {
                        Text("E-District Delhi Scholarship Portal", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Track Delhi SC/ST/OBC/Minority fee reimbursement in app",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

private data class GuideItem(val title: String, val body: String)

private val studentGuideItems = listOf(
    GuideItem(
        "67% Attendance Rule & Short-Attendance Undertakings",
        "University of Delhi norms require at least 67% attendance to appear in end-semester examinations without undertaking requirements. Between 40% and 67%, students typically submit an undertaking during admit card stamping; below 40%, stricter college verification rules apply."
    ),
    GuideItem(
        "Internal Assessment Attendance Marks (6 Marks)",
        "Standard DU attendance reward slab: >=85% = 6.0 marks, 80–85% = 4.8 marks, 75–80% = 3.6 marks, 70–75% = 2.4 marks, 67–70% = 1.2 marks, below 67% = 0 marks."
    ),
    GuideItem(
        "NEP-UGCF Paper Categories (DSC / GE / AEC / SEC / VAC)",
        "Core papers are DSCs. Generic Electives (GE) come from outside your main discipline (7 semesters of GE in one field can qualify for a Minor). AEC covers Environmental Science or languages; SEC & VAC focus on practical skills."
    ),
    GuideItem(
        "Admit Cards, Exam Forms & Results (Samarth Portal)",
        "Semester exam forms, admit cards, and final marksheets/results are issued on the DU Samarth Student Portal (slc.uod.ac.in). Always check college notices for admit card stamping schedules."
    ),
    GuideItem(
        "ARSD Library Timings & Borrowing Limits",
        "Mon–Fri: 9:00 AM to 5:30 PM (Office: 9:30 AM – 4:00 PM), Sat: 9:00 AM to 4:30 PM. Borrowing allowance: Prog. courses 3 books, Hons. courses 4 books, Masters 5 books."
    ),
    GuideItem(
        "Admin Office Timings & Student ID Replacement",
        "Admin office handles student queries between 10:00 AM and 4:00 PM on working days. Keep your college ID card safe; replacement requires an application and FIR copy as per college rules."
    )
)

@Composable
fun StudentGuideScreen() {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "guide_provenance") {
            Text(
                text = "Curated reference notes based on University of Delhi & ARSD handbook rules. Always check official notices for current circulars.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        items(studentGuideItems, key = { it.title }) { item ->
            CleanSurfaceCard {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = item.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
