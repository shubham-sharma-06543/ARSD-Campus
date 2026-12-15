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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentType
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
            r.length > 20 -> "Roll number cannot exceed 20 characters."
            else -> null
        }
        nameError = when {
            n.isBlank() -> "Enter your full name."
            n.length > 100 -> "Name cannot exceed 100 characters."
            else -> null
        }
        passError = when {
            password.isBlank() -> "Enter your portal password."
            password.length > 20 -> "Portal password cannot exceed 20 characters."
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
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
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "ARSD Campus",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = "Independent student project · Not an official ARSD College or DU app",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            CleanSurfaceCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = roll,
                        onValueChange = { if (it.length <= 20) roll = it; rollError = null },
                        label = { Text("College roll number") },
                        placeholder = { Text("e.g. 24/12345") },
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
                                contentType = ContentType.Username
                                rollError?.let { error(it) }
                            }
                    )

                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 100) name = it; nameError = null },
                        label = { Text("Student name") },
                        placeholder = { Text("As printed on your college ID card") },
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
                                contentType = ContentType.PersonFullName
                                nameError?.let { error(it) }
                            }
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { if (it.length <= 20) password = it; passError = null },
                        label = { Text("Portal password") },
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
                            IconButton(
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
                                contentType = ContentType.Password
                                passError?.let { error(it) }
                            }
                    )

                    if (!error.isNullOrBlank()) {
                        StatusBanner(message = error, isError = true, announceOnAppear = true)
                    }

                    AccessibleSwitchRow(
                        title = "Remember roll number & name",
                        subtitle = "For quicker sign-in later (password is cleared on log out).",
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
                            .heightIn(min = 52.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite }
                    ) {
                        if (busy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(stage ?: "Signing in")
                        } else {
                            Text("Sign in")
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
                            Text("View saved record offline")
                        }
                    }

                    if (busy) {
                        TextButton(
                            onClick = onCancel,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text("Cancel")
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
                                text = "Theme",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Light, dark, or follow the phone",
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
                        title = "High contrast",
                        subtitle = "Stronger text contrast and border outlines.",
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
                    Text("Generate / reset password")
                }
                TextButton(
                    onClick = { runCatching { uriHandler.openUri(PortalClient.BASE_URL + "Index.aspx") } }
                ) {
                    Text("Portal index")
                }
                TextButton(onClick = { showHelp = !showHelp }) {
                    Text(if (showHelp) "Hide help" else "Login help")
                }
            }

            if (showHelp) {
                CleanSurfaceCard {
                    Text(
                        text = "How portal sign-in works",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "1. Enter your roll number (e.g. 24/12345) and full name exactly as recorded by the college.\n2. First-time students should tap 'Generate / reset password' to set up a portal password.\n3. If login still fails, contact the college student help desk or admin office.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = "An independent student project by Shubham Sharma, not run by the college. Your password goes only to the college sign-in page, never to the developer.",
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
                    Text("Official Portal")
                }
                TextButton(onClick = {
                    legalTitle = "Privacy Policy"
                    legalBody = LegalContent.privacyPolicy
                }) {
                    Text("Privacy")
                }
                TextButton(onClick = {
                    legalTitle = "Terms of Use"
                    legalBody = LegalContent.termsOfUse
                }) {
                    Text("Terms")
                }
                TextButton(onClick = {
                    legalTitle = "About Developer"
                    legalBody = LegalContent.aboutDeveloper
                }) {
                    Text("About")
                }
            }
        }
    }

    if (legalTitle != null && legalBody != null) {
        val title = legalTitle!!
        val body = legalBody!!
        AlertDialog(
            onDismissRequest = { legalTitle = null; legalBody = null },
            title = { Text(title) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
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
                    Text("Close")
                }
            }
        )
    }
}
