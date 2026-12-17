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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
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
import com.arsdportal.data.PublicLoadNotice
import com.arsdportal.ui.components.SavedListNotice
import com.arsdportal.ui.components.publicEmptyTitle
import com.arsdportal.data.CollegeWebsiteClient
import com.arsdportal.data.DocumentKind
import com.arsdportal.data.HelpDeskContact
import com.arsdportal.data.InAppDocument
import com.arsdportal.data.ScholarshipInfo
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.LoadingLine
import com.arsdportal.ui.components.CompactDropdownSelector
import com.arsdportal.ui.components.EmptyOrErrorState
import com.arsdportal.ui.components.PullRefreshHost
import com.arsdportal.ui.components.SearchBarField
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.TappableIconButton
import com.arsdportal.ui.components.safeOpenExternalUri

@Composable
fun SocietiesScreen(
    items: List<CollegeSocietyItem>,
    loading: Boolean,
    onRefresh: () -> Unit,
    onOpenDocument: (InAppDocument) -> Unit,
    notice: PublicLoadNotice? = null
) {
    var query by rememberSaveable { mutableStateOf("") }
    var categoryFilter by rememberSaveable { mutableStateOf("ALL") }
    var categoryMenuOpen by rememberSaveable { mutableStateOf(false) }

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
                    TappableIconButton(onClick = onRefresh, enabled = !loading) {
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
                        title = if (items.isEmpty()) publicEmptyTitle(notice, "No societies loaded") else "No matching societies",
                        body = if (items.isEmpty()) {
                            notice?.message
                                ?: "Pull down or tap Refresh to fetch active student societies from arsdcollege.ac.in."
                        } else {
                            "Try clearing your filter."
                        },
                        actionLabel = if (items.isEmpty()) notice?.actionLabel ?: "Load societies" else "Clear filter",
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
                    if (notice != null && items.isNotEmpty()) {
                        item(key = "soc_notice") { SavedListNotice(notice, onRefresh) }
                    }
                    itemsIndexed(filtered, key = { index, s -> "${s.name}|${s.url}#$index" }) { _, soc ->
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
    onOpenDocument: (InAppDocument) -> Unit,
    notice: PublicLoadNotice? = null
) {
    PullRefreshHost(isRefreshing = loading, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (items.isEmpty() && !loading) {
                Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    EmptyOrErrorState(
                        title = publicEmptyTitle(notice, "No calendar PDFs loaded"),
                        body = notice?.message
                            ?: "Pull down or tap Refresh to fetch official academic calendars and holiday lists from arsdcollege.ac.in.",
                        actionLabel = notice?.actionLabel ?: "Refresh",
                        onAction = onRefresh
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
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
                            TappableIconButton(onClick = onRefresh, enabled = !loading) {
                                Icon(Icons.Filled.Refresh, contentDescription = "Refresh calendar")
                            }
                        }
                    }
                    if (notice != null) {
                        item(key = "cal_notice") { SavedListNotice(notice, onRefresh) }
                    }
                    itemsIndexed(items, key = { index, cal -> "${cal.url}#$index" }) { _, cal ->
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

@Composable
fun HelpDeskScreen(
    liveContacts: List<HelpDeskContact>,
    loading: Boolean,
    onRefresh: () -> Unit,
    notice: PublicLoadNotice? = null
) {
    val context = LocalContext.current

    PullRefreshHost(isRefreshing = loading, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (loading) {
                item { LoadingLine("Reading the college directory.") }
            }
            if (liveContacts.isEmpty() && !loading) {
                item {
                    EmptyOrErrorState(
                        title = publicEmptyTitle(notice, "Help desk directory unavailable"),
                        body = notice?.message
                            ?: "Live help desk contacts could not be fetched from arsdcollege.ac.in right now.",
                        actionLabel = notice?.actionLabel ?: "Refresh",
                        onAction = onRefresh
                    )
                }
            } else {
                if (notice != null && liveContacts.isNotEmpty()) {
                    item { SavedListNotice(notice, onRefresh) }
                }
                item {
                    Text(
                        text = "Live help desk contacts from arsdcollege.ac.in.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                itemsIndexed(liveContacts, key = { index, contact -> "${contact.stream}|${contact.email}|${contact.officerName}#$index" }) { _, contact ->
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
                                TappableIconButton(onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${contact.phone}")))
                                    }
                                }) {
                                    Icon(Icons.Filled.Call, contentDescription = "Call ${contact.officerName}")
                                }
                            }
                                if (contact.email.isNotBlank()) {
                                    TappableIconButton(onClick = {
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
}

@Composable
fun ScholarshipsScreen(
    items: List<ScholarshipInfo>,
    loading: Boolean,
    onRefresh: () -> Unit,
    studentCourse: String = "",
    onOpenWebPortal: (String, String, Boolean) -> Unit = { _, _, _ -> },
    notice: PublicLoadNotice? = null
) {
    val courseTokens = remember(studentCourse) {
        CollegeWebsiteClient.normalizeCourseText(studentCourse)
            .split(' ').filter { it.length >= 3 && it !in setOf("hons", "prog", "course") }.toSet()
    }
    val shown = remember(items, courseTokens) {
        if (courseTokens.isEmpty()) items else items.sortedByDescending { info ->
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
                verticalArrangement = Arrangement.spacedBy(12.dp),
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
                        TappableIconButton(onClick = onRefresh, enabled = !loading) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh scholarships")
                        }
                    }
                }
                if (notice != null && shown.isNotEmpty()) {
                    item(key = "sch_notice") { SavedListNotice(notice, onRefresh) }
                }
                if (shown.isEmpty() && !loading) {
                    item {
                        if (items.isEmpty()) {
                            EmptyOrErrorState(
                                title = publicEmptyTitle(notice, "College scholarships list unavailable"),
                                body = notice?.message
                                    ?: "Live scholarship details could not be loaded from arsdcollege.ac.in right now.",
                                actionLabel = notice?.actionLabel ?: "Refresh",
                                onAction = onRefresh
                            )
                        } else {
                            EmptyOrErrorState(
                                title = "No matching scholarships",
                                body = "No scholarships match your course in the list from arsdcollege.ac.in right now.",
                                actionLabel = "Refresh",
                                onAction = onRefresh
                            )
                        }
                    }
                }
                itemsIndexed(shown, key = { index, item -> "${item.name}|${item.course}|${item.criteria}#$index" }) { _, item ->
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
                    // Not the college's site, so the in-app view is not where it belongs: it
                    // opens in the phone's browser, and the card says so.
                    val nspContext = LocalContext.current
                    CleanSurfaceCard(onClick = {
                        safeOpenExternalUri(nspContext, "https://scholarships.gov.in/")
                    }) {
                        Text("National Scholarship Portal (NSP)", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Opens the National Scholarship Portal",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                item {
                    val edistrictContext = LocalContext.current
                    CleanSurfaceCard(onClick = {
                        safeOpenExternalUri(edistrictContext, "https://edistrict.delhigovt.nic.in/")
                    }) {
                        Text("E-District Delhi Scholarship Portal", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Opens the Delhi e-District portal",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}
