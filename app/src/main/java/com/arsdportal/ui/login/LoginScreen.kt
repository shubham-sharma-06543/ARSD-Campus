package com.arsdportal.ui.login

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.arsdportal.R
import com.arsdportal.data.LegalContent
import com.arsdportal.data.PortalClient
import com.arsdportal.data.ThemeMode
import com.arsdportal.ui.components.AccessibleSwitchRow
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactDropdownSelector
import com.arsdportal.ui.components.StatusBanner
import com.arsdportal.ui.components.SubtleDivider
import com.arsdportal.ui.components.TappableIconButton
import com.arsdportal.ui.theme.Spacing

@Composable
fun LoginScreen(
    busy: Boolean,
    stage: String?,
    error: String?,
    savedRoll: String = "",
    savedName: String = "",
    rememberIdentity: Boolean = true,
    onSetRememberIdentity: (Boolean) -> Unit = {},
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    highContrast: Boolean = false,
    onSetThemeMode: (ThemeMode) -> Unit = {},
    onSetHighContrast: (Boolean) -> Unit = {},
    canReturnToSavedRecord: Boolean = false,
    onBackToSavedRecord: () -> Unit = {},
    onSignIn: (String, String, String) -> Unit,
    onCancel: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    val keyboard = LocalSoftwareKeyboardController.current

    var roll by rememberSaveable { mutableStateOf(savedRoll) }
    var name by rememberSaveable { mutableStateOf(savedName) }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var showHelp by rememberSaveable { mutableStateOf(false) }
    var legalTitle by rememberSaveable { mutableStateOf<String?>(null) }
    var legalBody by rememberSaveable { mutableStateOf<String?>(null) }
    var rollError by rememberSaveable { mutableStateOf<String?>(null) }
    var nameError by rememberSaveable { mutableStateOf<String?>(null) }
    var passError by rememberSaveable { mutableStateOf<String?>(null) }
    var themeMenuOpen by rememberSaveable { mutableStateOf(false) }

    fun attemptSignIn() {
        if (busy) return
        val r = roll.trim()
        val n = name.trim()
        rollError = when {
            r.isBlank() -> "Enter your college roll number."
            r.length > 20 -> "Your roll number is too long. Check it and try again."
            else -> null
        }
        nameError = when {
            n.isBlank() -> "Enter your full name."
            n.length > 100 -> "Name cannot exceed 100 characters."
            else -> null
        }
        // Typing is capped at 20 characters, so there is no "too long" case to report.
        passError = when {
            password.isBlank() -> "Enter your portal password."
            else -> null
        }
        if (rollError == null && nameError == null && passError == null) {
            keyboard?.hide()
            onSignIn(r, n, password)
        }
    }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp)
                .semantics { paneTitle = "Sign in to ARSD Campus" },
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            LoginHeader()

            // Said before the password is asked for, not in small print at the bottom: this is a
            // student's own app and the college has nothing to do with it.
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.login_unofficial),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }

            CleanSurfaceCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = roll,
                        onValueChange = { if (it.length <= 20) roll = it; rollError = null },
                        label = { Text(stringResource(R.string.login_roll_label)) },
                        placeholder = { Text(stringResource(R.string.login_roll_hint)) },
                        singleLine = true,
                        enabled = !busy,
                        isError = rollError != null,
                        supportingText = rollError?.let { msg -> { Text(msg) } },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Next,
                            autoCorrect = false
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics {
                                rollError?.let { error(it) }
                            }
                    )

                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 100) name = it; nameError = null },
                        label = { Text(stringResource(R.string.login_name_label)) },
                        placeholder = { Text(stringResource(R.string.login_name_hint)) },
                        singleLine = true,
                        enabled = !busy,
                        isError = nameError != null,
                        supportingText = nameError?.let { msg -> { Text(msg) } },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Next,
                            autoCorrect = false
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics {
                                nameError?.let { error(it) }
                            }
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { if (it.length <= 20) password = it; passError = null },
                        label = { Text(stringResource(R.string.login_password_label)) },
                        singleLine = true,
                        enabled = !busy,
                        isError = passError != null,
                        supportingText = passError?.let { msg -> { Text(msg) } },
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { attemptSignIn() }
                        ),
                        trailingIcon = {
                            TappableIconButton(
                                onClick = { passwordVisible = !passwordVisible },
                                enabled = !busy
                            ) {
                                Icon(
                                    painter = painterResource(
                                        id = if (passwordVisible) R.drawable.ic_visibility_off else R.drawable.ic_visibility
                                    ),
                                    contentDescription = if (passwordVisible) "Hide password" else "Show password"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics {
                                passError?.let { error(it) }
                            }
                    )

                    if (!error.isNullOrBlank()) {
                        StatusBanner(message = error, isError = true, announceOnAppear = true)
                    }

                    AccessibleSwitchRow(
                        title = stringResource(R.string.login_remember),
                        subtitle = stringResource(R.string.login_remember_hint),
                        checked = rememberIdentity,
                        enabled = !busy,
                        onCheckedChange = onSetRememberIdentity
                    )

                    Button(
                        onClick = { attemptSignIn() },
                        enabled = !busy,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Spacing.touchTarget)
                            .semantics { liveRegion = LiveRegionMode.Polite }
                    ) {
                        if (busy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(stage ?: stringResource(R.string.login_signing_in))
                        } else {
                            Text(stringResource(R.string.login_sign_in))
                        }
                    }

                    if (canReturnToSavedRecord && !busy) {
                        OutlinedButton(
                            onClick = onBackToSavedRecord,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text(stringResource(R.string.login_view_saved))
                        }
                    }

                    if (busy) {
                        TextButton(
                            onClick = onCancel,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text(stringResource(R.string.login_cancel))
                        }
                    }

                    // Appearance is here as well as in Settings because a student who is signed
                    // out, or whose session ended, cannot reach Settings at all.
                    Spacer(Modifier.height(4.dp))
                    SubtleDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = stringResource(R.string.login_theme),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.login_theme_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        CompactDropdownSelector(
                            activeLabel = themeMode.label,
                            options = ThemeMode.entries.map { it to it.label },
                            selectedKey = themeMode,
                            onSelect = onSetThemeMode,
                            accessibilityLabel = "Theme",
                            expanded = themeMenuOpen,
                            onExpandedChange = { themeMenuOpen = it },
                            modifier = Modifier.width(136.dp)
                        )
                    }
                    AccessibleSwitchRow(
                        title = stringResource(R.string.login_high_contrast),
                        subtitle = stringResource(R.string.login_high_contrast_hint),
                        checked = highContrast,
                        onCheckedChange = onSetHighContrast
                    )
                }
            }

            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextButton(
                    onClick = { runCatching { uriHandler.openUri(PortalClient.GENERATE_PASSWORD_URL) } }
                ) {
                    Text(stringResource(R.string.login_reset_password))
                }
                TextButton(
                    onClick = { runCatching { uriHandler.openUri(PortalClient.BASE_URL + "Index.aspx") } }
                ) {
                    Text(stringResource(R.string.login_portal_index))
                }
                TextButton(onClick = { showHelp = !showHelp }) {
                    Text(if (showHelp) "Hide help" else "Login help")
                }
            }

            if (showHelp) {
                CleanSurfaceCard {
                    Text(
                        text = stringResource(R.string.login_help_title),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.login_help_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = stringResource(R.string.login_password_promise),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextButton(
                    onClick = { runCatching { uriHandler.openUri(LegalContent.OFFICIAL_PORTAL) } }
                ) {
                    Text(stringResource(R.string.login_official_portal))
                }
                // Privacy and terms live on their own screens under About, so they are not
                // offered a second time here.
                TextButton(onClick = {
                    legalTitle = "About the developer"
                    legalBody = LegalContent.aboutDeveloper
                }) {
                    Text(stringResource(R.string.login_about))
                }
            }
        }
    }

    val dialogTitle = legalTitle
    val dialogBody = legalBody
    if (dialogTitle != null && dialogBody != null) {
        val title = dialogTitle
        val body = dialogBody
        AlertDialog(
            onDismissRequest = { legalTitle = null; legalBody = null },
            title = { Text(title) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    body.split("\n\n", "\n").map { it.trim() }.filter { it.isNotEmpty() }.forEach { para ->
                        Text(
                            text = para,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { legalTitle = null; legalBody = null }) {
                    Text(stringResource(R.string.login_close))
                }
            }
        )
    }
}

/**
 * The badge and the app's name. At a large text size the two cannot share a line: the name was
 * breaking in half around the badge ("ARSD / Campus" beside a square that stayed in the middle).
 * The badge moves above the name instead, so the name keeps the full width and stays whole.
 */
@Composable
private fun LoginHeader() {
    val badge: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .size(48.dp)
                // The theme's own corner, not a number written here: the badge was the only
                // rounded thing in the app with a radius of its own.
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.primary)
                .clearAndSetSemantics { },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "AR",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary
            )
        }
    }
    val titles: @Composable () -> Unit = {
        Column {
            Text(
                text = "ARSD Campus",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = stringResource(R.string.login_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
    if (LocalDensity.current.fontScale >= 1.5f) {
        Column(Modifier.padding(top = 8.dp)) {
            badge()
            Spacer(Modifier.height(10.dp))
            titles()
        }
    } else {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 8.dp)
        ) {
            badge()
            Spacer(Modifier.width(12.dp))
            titles()
        }
    }
}
