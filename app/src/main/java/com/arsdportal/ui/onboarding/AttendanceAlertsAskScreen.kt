package com.arsdportal.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.theme.Spacing

/**
 * The one question about attendance alerts, asked once after the first sign-in.
 *
 * It asks nothing else and explains nothing beyond what the two answers do: one question, a yes and
 * a no, and a line under each saying what it costs. The answer is kept, so this screen is never
 * shown twice, and the same switch in Settings changes it later.
 *
 * Everything is a column that scrolls, so at 2x text on a 320dp phone the two answers are still
 * reachable by scrolling rather than squeezed off the screen.
 */
@Composable
fun AttendanceAlertsAskScreen(
    onAnswer: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.screen),
        verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards)
    ) {
        Text(
            text = "Attendance alerts",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() }
        )
        Text(
            text = "Should the app check your attendance twice a day in the background and tell you " +
                "when a paper drops below 67%?",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(Spacing.tight))
        // Each answer is one card: the choice, then what it does. No third option, and nothing else
        // asked on this screen.
        CleanSurfaceCard(onClick = { onAnswer(true) }) {
            Text(
                text = "Yes, tell me",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(Spacing.tight))
            Text(
                text = "The app signs in to the portal twice a day and sends a notification if a " +
                    "paper falls below 67%. You can turn this off in Settings at any time.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        CleanSurfaceCard(onClick = { onAnswer(false) }) {
            Text(
                text = "No, not now",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(Spacing.tight))
            Text(
                text = "The app will not check in the background. Everything else works the same, " +
                    "and you can turn alerts on later in Settings.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
