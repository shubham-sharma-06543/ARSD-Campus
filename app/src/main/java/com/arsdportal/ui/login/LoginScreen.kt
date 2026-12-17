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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
import com.arsdportal.ui.components.AutofillKind
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.CompactDropdownSelector
import com.arsdportal.ui.components.EntryLegalPage
import com.arsdportal.ui.components.EntryLegalReader
import com.arsdportal.ui.components.StatusBanner
import com.arsdportal.ui.components.SubtleDivider
import com.arsdportal.ui.components.TappableIconButton
import com.arsdportal.ui.components.autofillField
import com.arsdportal.ui.theme.Spacing

/**
 * The sign-in screen: the three things the college's portal asks for, and nothing else.
 *
 * A wrong password and a college site that did not answer are shown differently. A refused
 * password is about the field, so the password field carries the words and takes the focus back;
 * a site that did not answer is not the student's mistake, so it is said in a banner above the
 * button, with a way to try again. What was typed stays in the fields throughout, including while
 * the app is signing in, so nothing has to be typed twice.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LoginScreen(
    busy: Boolean,
    stage: String?,
    error: String?,
    errorKind: LoginErrorKind = LoginErrorKind.NONE,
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
    // Not rememberSaveable, on purpose: saved instance state is written into a Bundle the system
    // may keep, and a password does not belong there. Losing it after a process death costs one
    // retype, because it is already in the encrypted store.
    var password by remember { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var showHelp by rememberSaveable { mutableStateOf(false) }
    var legalPage by rememberSaveable { mutableStateOf<EntryLegalPage?>(null) }
    var rollError by rememberSaveable { mutableStateOf<String?>(null) }
    var nameError by rememberSaveable { mutableStateOf<String?>(null) }
    var passError by rememberSaveable { mutableStateOf<String?>(null) }
    var themeMenuOpen by rememberSaveable { mutableStateOf(false) }
    // A refused password stays on screen until the student changes something; the moment they do,
    // the old sentence is about details that no longer exist and would be a lie under the field.
    var serverErrorShown by rememberSaveable { mutableStateOf(true) }

    val rollFocus = remember { FocusRequester() }
    val nameFocus = remember { FocusRequester() }
    val passwordFocus = remember { FocusRequester() }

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
        // The first thing that needs changing is where the cursor goes, so a student who cannot
        // see the red field still lands on the field that is wrong.
        when {
            rollError != null -> runCatching { rollFocus.requestFocus() }
            nameError != null -> runCatching { nameFocus.requestFocus() }
            passError != null -> runCatching { passwordFocus.requestFocus() }
            else -> {
                keyboard?.hide()
                onSignIn(r, n, password)
            }
        }
    }

    // The college refused the details: the password field is the one to change, so it takes the
    // focus and the sentence lands under it rather than in a banner at the bottom of the screen.
    LaunchedEffect(errorKind, error) {
        if (errorKind.onPasswordField) {
            serverErrorShown = true
            passError = null
            runCatching { passwordFocus.requestFocus() }
        }
    }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screen, vertical = Spacing.screen)
                .semantics { paneTitle = "Sign in to ARSD Campus" },
            verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards)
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
                    modifier = Modifier.padding(horizontal = Spacing.betweenCards, vertical = Spacing.medium)
                )
            }

            CleanSurfaceCard {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards)) {
                    OutlinedTextField(
                        value = roll,
                        onValueChange = {
                            if (it.length <= 20) roll = it
                            rollError = null
                            serverErrorShown = false
                        },
                        label = { Text(stringResource(R.string.login_roll_label)) },
                        placeholder = { Text(stringResource(R.string.login_roll_hint)) },
                        singleLine = true,
                        // Readable, not editable, while signing in: the words stay on screen and a
                        // reader can still read them back, instead of the field greying out.
                        readOnly = busy,
                        isError = rollError != null,
                        supportingText = rollError?.let { msg -> { Text(msg) } },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Next,
                            autoCorrect = false
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(rollFocus)
                            .autofillField(AutofillKind.USERNAME) { filled ->
                                roll = filled
                                rollError = null
                                serverErrorShown = false
                            }
                            .semantics {
                                rollError?.let { error(it) }
                            }
                    )

                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            if (it.length <= 100) name = it
                            nameError = null
                            serverErrorShown = false
                        },
                        label = { Text(stringResource(R.string.login_name_label)) },
                        placeholder = { Text(stringResource(R.string.login_name_hint)) },
                        singleLine = true,
                        readOnly = busy,
                        isError = nameError != null,
                        supportingText = nameError?.let { msg -> { Text(msg) } },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Next,
                            autoCorrect = false
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(nameFocus)
                            .semantics {
                                nameError?.let { error(it) }
                            }
                    )

                    // A refused password replaces the reassurance under the field, so the field
                    // says one thing at a time: either what is wrong, or where the password goes.
                    val passwordMessage = passError
                        ?: error?.takeIf { errorKind.onPasswordField && serverErrorShown }
                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            if (it.length <= 20) password = it
                            passError = null
                            serverErrorShown = false
                        },
                        label = { Text(stringResource(R.string.login_password_label)) },
                        singleLine = true,
                        readOnly = busy,
                        isError = passwordMessage != null,
                        supportingText = {
                            Text(
                                text = passwordMessage ?: stringResource(R.string.login_password_kept),
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                            )
                        },
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { attemptSignIn() }
                        ),
                        trailingIcon = {
                            TappableIconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    painter = painterResource(
                                        id = if (passwordVisible) R.drawable.ic_visibility_off else R.drawable.ic_visibility
                                    ),
                                    contentDescription = stringResource(
                                        if (passwordVisible) R.string.login_hide_password else R.string.login_show_password
                                    )
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(passwordFocus)
                            .autofillField(AutofillKind.PASSWORD) { filled ->
                                password = filled
                                passError = null
                                serverErrorShown = false
                            }
                            .semantics {
                                passwordMessage?.let { error(it) }
                            }
                    )

                    // A site that did not answer, or anything else the app could not explain. It is
                    // not about a field, so it sits above the button with the way to try again.
                    if (errorKind.inBanner && !error.isNullOrBlank()) {
                        val canRetry = errorKind == LoginErrorKind.UNREACHABLE
                        val retry: (() -> Unit)? = if (canRetry) ({ attemptSignIn() }) else null
                        StatusBanner(
                            message = error,
                            isError = true,
                            actionLabel = if (canRetry) stringResource(R.string.login_try_again) else null,
                            onAction = retry,
                            announceOnAppear = true
                        )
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
                            Spacer(Modifier.width(Spacing.medium))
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
                                .heightIn(min = Spacing.touchTarget)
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
                    Spacer(Modifier.height(Spacing.tight))
                    SubtleDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f).padding(end = Spacing.medium)) {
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

            // The terms and the privacy policy, as buttons rather than as words inside a sentence:
            // a link inside a paragraph is one stop that a reader cannot tell is a link.
            Text(
                text = stringResource(R.string.login_agree),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.insideCard)
            ) {
                TextButton(
                    onClick = { legalPage = EntryLegalPage.TERMS },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.legal_terms))
                }
                TextButton(
                    onClick = { legalPage = EntryLegalPage.PRIVACY },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.legal_privacy))
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.insideCard)
            ) {
                TextButton(
                    onClick = { runCatching { uriHandler.openUri(PortalClient.GENERATE_PASSWORD_URL) } },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.login_reset_password))
                }
                TextButton(
                    onClick = { showHelp = !showHelp },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        stringResource(
                            if (showHelp) R.string.login_help_hide else R.string.login_help_show
                        )
                    )
                }
                TextButton(
                    onClick = { legalPage = EntryLegalPage.DEVELOPER },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.login_about))
                }
            }

            if (showHelp) {
                CleanSurfaceCard {
                    Text(
                        text = stringResource(R.string.login_help_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(Spacing.tight))
                    Text(
                        text = stringResource(R.string.login_help_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    // The two pages a student needs when sign-in still fails, kept with the help
                    // rather than in the row above, so the row stays three things long.
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.insideCard)
                    ) {
                        TextButton(
                            onClick = { runCatching { uriHandler.openUri(LegalContent.OFFICIAL_PORTAL) } },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(stringResource(R.string.login_official_portal))
                        }
                        TextButton(
                            onClick = { runCatching { uriHandler.openUri(PortalClient.BASE_URL + "Index.aspx") } },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(stringResource(R.string.login_portal_index))
                        }
                    }
                }
            }

            Text(
                text = stringResource(R.string.login_credit),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    legalPage?.let { page ->
        EntryLegalReader(page = page, onClose = { legalPage = null })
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
                text = stringResource(R.string.app_name),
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
        Column(Modifier.padding(top = Spacing.insideCard)) {
            badge()
            Spacer(Modifier.height(Spacing.medium))
            titles()
        }
    } else {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = Spacing.insideCard)
        ) {
            badge()
            Spacer(Modifier.width(Spacing.betweenCards))
            titles()
        }
    }
}
