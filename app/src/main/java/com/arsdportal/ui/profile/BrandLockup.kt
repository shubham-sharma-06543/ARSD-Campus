package com.arsdportal.ui.profile

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arsdportal.ui.components.AppMark

/**
 * The app's own mark beside its name, for the top of the About card.
 *
 * The mark is [AppMark], the same drawing the welcome and sign-in screens show: the launcher
 * artwork on the app's primary colour, taken from the theme rather than fixed to the icon's own
 * colours.
 *
 * The row is one stop: the name and the line under it are read together, and the mark is
 * decoration, so it carries no description of its own.
 */
@Composable
fun BrandLockup(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically
    ) {
        // The one app mark, the same one the welcome and sign-in screens show and the same one on
        // the launcher icon. About used to draw its own version of it, in its own two colours.
        AppMark(size = 44.dp)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                text = "ARSD Campus",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Attendance, timetable and marks from your portal.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}
