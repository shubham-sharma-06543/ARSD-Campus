package com.arsdportal.ui.profile

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arsdportal.R

/**
 * The app's own mark beside its name, for the top of the About card.
 *
 * The mark is two drawables stacked, so each part takes a colour from the theme instead of a
 * fixed one: the ring follows the text colour and the chip follows the app's primary, which is
 * the same relationship the launcher icon has between chalk and signal. The two shapes are the
 * launcher artwork scaled to fill the box; the launcher's 18 dp safe-zone padding is not wanted
 * here, where nothing is going to crop it.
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
        Box(Modifier.size(40.dp).clearAndSetSemantics { }) {
            Icon(
                painter = painterResource(R.drawable.ic_brand_ring),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxSize()
            )
            Icon(
                painter = painterResource(R.drawable.ic_brand_chip),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxSize()
            )
        }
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
