package com.arsdportal.ui.onboarding

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.SubtleDivider
import com.arsdportal.ui.profile.ArsdAppMark
import com.arsdportal.ui.theme.LocalSemanticColors
import kotlinx.coroutines.launch

/**
 * First-launch introduction: three focused pages presenting what ARSD Campus does, how student
 * credentials stay encrypted on-device, and how the app supports both visual clarity and TalkBack
 * screen-reader navigation with custom actions.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun FirstLaunchOnboardingScreen(
    onAgreeAndContinue: () -> Unit,
    onOpenSourceCode: () -> Unit = {},
    onOpenOfficialSite: () -> Unit = {},
    /** Which page the first frame shows. Used by screenshot and tap-target audits. */
    initialPage: Int = 0,
    @Suppress("UNUSED_PARAMETER") onExitApp: () -> Unit = {}
) {
    val pages = 3
    val safeInitial = initialPage.coerceIn(0, pages - 1)
    val pager = rememberPagerState(initialPage = safeInitial, pageCount = { pages })
    val scope = rememberCoroutineScope()
    val currentPage = pager.currentPage
    val isFirst = currentPage == 0
    val isLast = currentPage == pages - 1

    val pageActions = buildList {
        if (!isLast) {
            add(
                CustomAccessibilityAction("Next page") {
                    scope.launch { pager.animateScrollToPage(currentPage + 1) }
                    true
                }
            )
        }
        if (!isFirst) {
            add(
                CustomAccessibilityAction("Previous page") {
                    scope.launch { pager.animateScrollToPage(currentPage - 1) }
                    true
                }
            )
        }
        add(
            CustomAccessibilityAction("Skip to sign in") {
                onAgreeAndContinue()
                true
            }
        )
        add(
            CustomAccessibilityAction("Open source code on GitHub") {
                onOpenSourceCode()
                true
            }
        )
        add(
            CustomAccessibilityAction("Visit official ARSD website") {
                onOpenOfficialSite()
                true
            }
        )
    }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .semantics {
                    paneTitle = "Welcome to ARSD Campus, page ${currentPage + 1} of $pages"
                    customActions = pageActions
                }
        ) {
            // Top bar: ARSD mark on the left, Skip button on the right (always >= 48dp touch target).
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ArsdAppMark(size = 28.dp)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "ARSD Campus",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "For ARSD Students",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(
                    onClick = onAgreeAndContinue,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Skip")
                }
            }

            HorizontalPager(
                state = pager,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalAlignment = Alignment.Top
            ) { page ->
                when (page) {
                    0 -> OnboardingPageContainer {
                        DayPreviewCard()
                        Spacer(Modifier.height(14.dp))
                        PageHeading(
                            eyebrow = "ATMA RAM SANATAN DHARMA COLLEGE",
                            title = "Your college day, in one simple app"
                        )
                        Spacer(Modifier.height(8.dp))
                        PageBody(
                            "Check attendance, marks, class timetable, exam dates, and college notices in one place — and read your saved copy even without internet."
                        )
                    }

                    1 -> OnboardingPageContainer {
                        PageHeading(
                            eyebrow = "YOUR PRIVACY",
                            title = "Safe on your phone. Never shared."
                        )
                        Spacer(Modifier.height(14.dp))
                        SecurityLedgerCard()
                    }

                    else -> OnboardingPageContainer {
                        PageHeading(
                            eyebrow = "MADE FOR EVERYONE",
                            title = "Built by a student. Made for everyone."
                        )
                        Spacer(Modifier.height(10.dp))
                        DualAudienceCard()
                        Spacer(Modifier.height(10.dp))
                        PageBody(
                            "A student project — not run by ARSD College or DU. Anyone can check how this app works by reading its code on GitHub."
                        )
                        Spacer(Modifier.height(10.dp))
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = onOpenSourceCode,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Code,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Read code on GitHub")
                            }
                            TextButton(
                                onClick = onOpenOfficialSite,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Language,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("arsdcollege.ac.in")
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            PageDotsIndicator(count = pages, current = currentPage)
            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isFirst) {
                    OutlinedButton(
                        onClick = { scope.launch { pager.animateScrollToPage(currentPage - 1) } },
                        shape = MaterialTheme.shapes.medium,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Back", maxLines = 1, softWrap = false)
                    }
                }
                Button(
                    onClick = {
                        if (isLast) {
                            onAgreeAndContinue()
                        } else {
                            scope.launch { pager.animateScrollToPage(currentPage + 1) }
                        }
                    },
                    shape = MaterialTheme.shapes.medium,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .weight(if (isFirst) 1f else 1.35f)
                        .heightIn(min = 52.dp)
                ) {
                    Text(if (isLast) "Get started" else "Next", maxLines = 1, softWrap = false)
                    if (!isLast) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun OnboardingPageContainer(content: @Composable () -> Unit) {
    val alpha by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 260),
        label = "onboarding_fade"
    )
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(vertical = 10.dp)
                .alpha(alpha),
            verticalArrangement = Arrangement.Center
        ) {
            content()
        }
    }
}

@Composable
private fun PageHeading(eyebrow: String, title: String) {
    Text(
        text = eyebrow,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.tertiary,
        fontWeight = FontWeight.Bold
    )
    Spacer(Modifier.height(4.dp))
    Text(
        text = title,
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.semantics { heading() }
    )
}

@Composable
private fun PageBody(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun PageDotsIndicator(count: Int, current: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = "Page ${current + 1} of $count"
            },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(count) { index ->
            val selected = index == current
            val width by animateDpAsState(
                targetValue = if (selected) 24.dp else 8.dp,
                animationSpec = tween(durationMillis = 220),
                label = "dot_width"
            )
            val color by animateColorAsState(
                targetValue = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                animationSpec = tween(durationMillis = 220),
                label = "dot_color"
            )
            Box(
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .height(8.dp)
                    .width(width)
                    .clip(CircleShape)
                    .background(color)
                    .clearAndSetSemantics { }
            )
        }
    }
}

/**
 * Purely illustrative preview of a student's day inside ARSD Campus.
 * Cleared from semantics so TalkBack does not announce sample figures as a student's own record.
 */
@Composable
private fun DayPreviewCard() {
    val sem = LocalSemanticColors.current
    CleanSurfaceCard(
        shadowElevation = 2.dp,
        modifier = Modifier.clearAndSetSemantics { }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Example Day",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Today's classes · Works offline",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = sem.successContainer
            ) {
                Text(
                    text = "78% · On track",
                    style = MaterialTheme.typography.labelSmall,
                    color = sem.success,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        SubtleDivider()
        Spacer(Modifier.height(10.dp))
        listOf(
            Triple("09:30", "Political Theory", "Room 21 · Theory"),
            Triple("11:30", "Indian Government", "Room 21 · Theory"),
            Triple("14:30", "Comparative Politics", "Room 14 · Tutorial")
        ).forEachIndexed { idx, (time, subject, meta) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(28.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(
                            if (idx == 0) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        )
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = time,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.widthIn(min = 46.dp)
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        text = subject,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SecurityLedgerCard() {
    CleanSurfaceCard(shadowElevation = 1.dp) {
        val items = listOf(
            Triple(
                Icons.Outlined.Badge,
                "Roll number & name",
                "Used only to open your own college portal account."
            ),
            Triple(
                Icons.Outlined.Lock,
                "Portal password",
                "Locked safely on this phone and sent only to the college's website (arsdcollege.in)."
            ),
            Triple(
                Icons.Outlined.CloudDone,
                "Saved record & photo",
                "Your attendance, marks, timetable and photo stay safely on your phone for offline viewing."
            ),
            Triple(
                Icons.Outlined.NotificationsNone,
                "Alerts (your choice)",
                "Only turned on if you allow them — no ads and no tracking."
            )
        )
        items.forEachIndexed { index, (icon, title, detail) ->
            LedgerItemRow(icon = icon, title = title, detail = detail)
            if (index < items.lastIndex) {
                Spacer(Modifier.height(10.dp))
                SubtleDivider()
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun LedgerItemRow(icon: ImageVector, title: String, detail: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.Top
    ) {
        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier
                .size(36.dp)
                .clearAndSetSemantics { }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DualAudienceCard() {
    CleanSurfaceCard(
        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        borderColor = MaterialTheme.colorScheme.outlineVariant
    ) {
        LedgerItemRow(
            icon = Icons.Outlined.Visibility,
            title = "Easy to read and use",
            detail = "Clean text, Light & Dark themes, and an optional High Contrast mode."
        )
        Spacer(Modifier.height(10.dp))
        SubtleDivider()
        Spacer(Modifier.height(10.dp))
        LedgerItemRow(
            icon = Icons.Outlined.AccessibilityNew,
            title = "Built for TalkBack too",
            detail = "Clear headings, spoken status updates, easy-to-tap buttons, and custom TalkBack actions."
        )
    }
}
