package com.arsdportal.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.arsdportal.data.AppPermission
import com.arsdportal.data.AppPermissions
import com.arsdportal.data.PermissionBook
import com.arsdportal.data.PermissionStatus
import com.arsdportal.data.SecureStore
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.SectionHeader
import com.arsdportal.ui.components.SubtleDivider

/**
 * Every permission in one place, in the student's words.
 *
 * The state is read again whenever the screen comes back, because the answer can only be changed
 * in the phone's own settings and the app has no other way to know it changed. Each row says what
 * the permission lets the app do, what stops working without it, and whether it is on.
 */
@Composable
fun PermissionsSection(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val store = remember(context) { runCatching { SecureStore(context) }.getOrNull() }
    var tick by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) tick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val rows = remember(tick) {
        AppPermissions.all.map { permission ->
            Triple(
                permission,
                AppPermissions.status(context, permission.id),
                store?.let { PermissionBook.answer(it, permission.id) }.orEmpty()
            )
        }
    }
    SectionHeader("Permissions", modifier)
    CleanSurfaceCard {
        Column(modifier = Modifier.padding(vertical = 4.dp)) {
            Text(
                text = "What this app is allowed to do, and what each one is for. A permission can " +
                    "only be changed in your phone's settings, so a row that is off offers the " +
                    "setting that turns it on.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            rows.forEachIndexed { index, (permission, status, answer) ->
                if (index > 0) SubtleDivider()
                PermissionRow(
                    permission = permission,
                    status = status,
                    answered = answer.isNotBlank(),
                    onOpenSettings = {
                        AppPermissions.settingsIntent(context, permission.id)?.let { intent ->
                            runCatching { context.startActivity(intent) }
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun PermissionRow(
    permission: AppPermission,
    status: PermissionStatus,
    answered: Boolean,
    onOpenSettings: () -> Unit
) {
    val canOpenSettings = status == PermissionStatus.Missing ||
        AppPermissions.settingsIntent(LocalContext.current, permission.id) != null
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = permission.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() }
            )
            Text(
                text = AppPermissions.statusText(status),
                style = MaterialTheme.typography.labelMedium,
                color = if (status == PermissionStatus.Granted) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
        Text(
            text = permission.enables,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (status == PermissionStatus.Missing && permission.without.isNotBlank()) {
            Text(
                text = permission.without,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        if (status == PermissionStatus.Missing && !answered) {
            Text(
                text = "The app has not asked you about this yet.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (status == PermissionStatus.Missing && canOpenSettings) {
            TextButton(
                onClick = onOpenSettings,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Open the setting")
            }
        }
    }
}
