package com.arsdportal.ui.onboarding

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * The first thing a student sees: three short pages, one idea each, and a way past them at any
 * point. No legal text lives here; the legal pages are under About, for whoever goes looking.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun FirstLaunchOnboardingScreen(
    onAgreeAndContinue: () -> Unit,
    onOpenSourceCode: () -> Unit = {},
    /** Which page the first frame shows. The render harness draws each page with it. */
    initialPage: Int = 0,
    @Suppress("UNUSED_PARAMETER") onExitApp: () -> Unit = {}
) {
    val pages = 3
    val pager = rememberPagerState(initialPage = initialPage, pageCount = { pages })
    val scope = rememberCoroutineScope()

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            // A way out from the first page, so nobody is walked through anything.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onAgreeAndContinue, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Skip")
                }
            }

            HorizontalPager(
                state = pager,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) { page ->
                when (page) {
                    0 -> OnboardingPage(
                        visual = { DayVisual() },
                        title = "Your college day, in one place",
                        lines = listOf(
                            "Attendance, marks, timetable, exam dates and papers, all in one app.",
                            "It reads them from the college's own portal, with your own login."
                        ),
                        spokenPage = "Page 1 of 3. Your college day, in one place."
                    )
                    1 -> OnboardingPage(
                        visual = { PermissionsVisual() },
                        title = "What it takes, and why",
                        lines = listOf(
                            "Your roll number and name: to sign you in as yourself.",
                            "Your portal password: sent only to the college, and stored encrypted on this phone.",
                            "Your attendance, marks and timetable: kept on the phone so they open without a connection.",
                            "Your photograph: shown on your profile, encrypted on the phone.",
                            "A notification token: only if you allow notifications."
                        ),
                        spokenPage = "Page 2 of 3. What it takes, and why."
                    )
                    else -> OnboardingPage(
                        visual = { OpenSourceVisual() },
                        title = "You do not have to take our word for it",
                        lines = listOf(
                            "The whole app is open source at",
                            "github.com/shubham-sharma-06543/ARSD-Campus"
                        ),
                        spokenPage = "Page 3 of 3. The code is public, and one part is coming soon.",
                        action = {
                            TextButton(
                                onClick = onOpenSourceCode,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Open the source code")
                            }
                        },
                        // The chip belongs to this sentence, not to the page: it labels the one
                        // part that is waiting, so it sits beside it and nowhere else.
                        footer = { ComingSoonNote() }
                    )
                }
            }

            Dots(count = pages, current = pager.currentPage)

            Spacer(Modifier.height(12.dp))
            val last = pager.currentPage == pages - 1
            Button(
                onClick = {
                    if (last) {
                        onAgreeAndContinue()
                    } else {
                        scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
            ) {
                Text(if (last) "Get started" else "Next")
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun OnboardingPage(
    visual: @Composable () -> Unit,
    title: String,
    lines: List<String>,
    spokenPage: String,
    action: (@Composable () -> Unit)? = null,
    footer: (@Composable () -> Unit)? = null
) {
    // The page fades in as it arrives, which says "this is the next thing" without moving long
    // enough to be a distraction.
    val shown by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 320),
        label = "onboarding_page"
    )
    // A page scrolls when its words need more room than the screen has, which happens at a large
    // font size and on a short phone. The dots and the button sit below this, outside it, so no
    // sentence is ever cut in half by them and nothing is left where only a swipe can find it.
    // When the words do fit, the height floor is the page itself, so they stay centred.
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(vertical = 8.dp)
                .alpha(shown)
                .semantics { contentDescription = spokenPage },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            visual()
            Spacer(Modifier.height(20.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(Modifier.height(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                lines.forEach { line ->
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            if (action != null) {
                Spacer(Modifier.height(12.dp))
                action()
            }
            if (footer != null) {
                Spacer(Modifier.height(20.dp))
                footer()
            }
        }
    }
}

@Composable
private fun Dots(count: Int, current: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = "Page ${current + 1} of $count"
            },
        horizontalArrangement = Arrangement.Center
    ) {
        repeat(count) { index ->
            val selected = index == current
            Box(
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .size(if (selected) 10.dp else 8.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant
                    )
            )
        }
    }
}

/** The first page's picture: what a day looks like once it is in one place. */
@Composable
private fun DayVisual() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Today",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "78%",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
        listOf(
            "9:30" to "Political Theory",
            "11:30" to "Indian Government",
            "2:30" to "Comparative Politics"
        ).forEach { pair ->
            // The time and the subject are one thought, so they are one stop: "9:30, Political
            // Theory" rather than two swipes through a table.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.semantics(mergeDescendants = true) { }
            ) {
                Text(
                    text = pair.first,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(56.dp)
                )
                Text(
                    text = pair.second,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

/** The second page's picture: the five things the app is given, each with its own mark. */
@Composable
private fun PermissionsVisual() {
    // Five marks are decoration: the five lines below already say what each one stands for. Left
    // as they are they would be five empty stops in the reading order, so the row carries no
    // semantics at all and the page reads as the heading, then the five lines.
    Row(
        modifier = Modifier.clearAndSetSemantics { },
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        listOf(
            Icons.Filled.Person,
            Icons.Filled.Lock,
            Icons.Filled.DateRange,
            Icons.Filled.AccountCircle,
            Icons.Filled.Notifications
        ).forEach { mark ->
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = mark,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

/** The third page's picture: the code, and the one part that waits on the college. */
@Composable
private fun OpenSourceVisual() {
    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(androidx.compose.foundation.shape.CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Code,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(36.dp)
        )
    }
}

/** The chip and the sentence it belongs to: the one part that waits on the college. */
@Composable
private fun ComingSoonNote() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Coming Soon",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 14.dp, vertical = 6.dp)
        )
        Text(
            text = "One part of the app waits on the college's approval. It is marked Coming Soon in Updates, and it comes back the moment they approve it.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
