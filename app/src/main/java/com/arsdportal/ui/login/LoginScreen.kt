package com.arsdportal.ui.login

import com.arsdportal.ui.theme.ArsdIcons

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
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
import com.arsdportal.ui.components.CompactActionRow
import com.arsdportal.ui.components.CompactDropdownSelector
import com.arsdportal.ui.components.EntryLegalPage
import com.arsdportal.ui.components.EntryLegalReader
import com.arsdportal.ui.components.StatusBanner
import com.arsdportal.ui.components.SubtleDivider
import com.arsdportal.ui.components.TappableIconButton
import com.arsdportal.ui.components.openInCustomTabOrBrowser
import com.arsdportal.ui.profile.ArsdAppMark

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
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val keyboard = LocalSoftwareKeyboardController.current
    val primaryColorArgb = MaterialTheme.colorScheme.primary.toArgb()

    var roll by rememberSaveable { mutableStateOf(savedRoll) }
    var name by rememberSaveable { mutableStateOf(savedName) }
    var lastSyncedRoll by rememberSaveable { mutableStateOf(savedRoll) }
    var lastSyncedName by rememberSaveable { mutableStateOf(savedName) }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    var showHelp by rememberSaveable { mutableStateOf(false) }
    var showDisplayOptions by rememberSaveable { mutableStateOf(false) }
    var themeMenuOpen by rememberSaveable { mutableStateOf(false) }
    var entryLegalPage by rememberSaveable { mutableStateOf<EntryLegalPage?>(null) }

    var rollError by rememberSaveable { mutableStateOf<String?>(null) }
    var nameError by rememberSaveable { mutableStateOf<String?>(null) }
    var passError by rememberSaveable { mutableStateOf<String?>(null) }

    // Keep text fields synchronized when saved identity changes externally, without wiping typed input
    // if the student simply toggles "Remember roll number & name" OFF before signing in.
    LaunchedEffect(savedRoll) {
        if (savedRoll != lastSyncedRoll) {
            val prev = lastSyncedRoll
            lastSyncedRoll = savedRoll
            if (savedRoll.isNotEmpty() || roll == prev) {
                roll = savedRoll
                rollError = null
            }
        }
    }
    LaunchedEffect(savedName) {
        if (savedName != lastSyncedName) {
            val prev = lastSyncedName
            lastSyncedName = savedName
            if (savedName.isNotEmpty() || name == prev) {
                name = savedName
                nameError = null
            }
        }
    }
    val focusManager = LocalFocusManager.current

    fun openExternal(url: String) {
        openInCustomTabOrBrowser(context, url, primaryColorArgb) {
            runCatching { uriHandler.openUri(url) }
        }
    }

    fun cycleThemeMode() {
        val entries = ThemeMode.entries
        val next = entries[(entries.indexOf(themeMode) + 1) % entries.size]
        onSetThemeMode(next)
    }

    fun attemptSignIn() {
        if (busy) return
        val r = roll.trim().replace(Regex("\\s+"), " ")
        val n = name.trim().replace(Regex("\\s+"), " ")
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

    val screenActions = buildList {
        if (busy) {
            add(
                CustomAccessibilityAction("Cancel sign in") {
                    onCancel()
                    true
                }
            )
        } else {
            add(
                CustomAccessibilityAction("Sign in to portal") {
                    attemptSignIn()
                    true
                }
            )
        }
        if (canReturnToSavedRecord && !busy) {
            add(
                CustomAccessibilityAction("View saved record offline") {
                    onBackToSavedRecord()
                    true
                }
            )
        }
        add(
            CustomAccessibilityAction("Generate or reset portal password") {
                openExternal(PortalClient.GENERATE_PASSWORD_URL)
                true
            }
        )
        add(
            CustomAccessibilityAction(if (showHelp) "Hide login help" else "Open login help") {
                showHelp = !showHelp
                true
            }
        )
        add(
            CustomAccessibilityAction("Switch theme, currently ${themeMode.label}") {
                cycleThemeMode()
                true
            }
        )
        add(
            CustomAccessibilityAction(if (highContrast) "Turn off high contrast" else "Turn on high contrast") {
                onSetHighContrast(!highContrast)
                true
            }
        )
    }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp)
                .semantics {
                    paneTitle = "Sign in to ARSD Campus"
                    customActions = screenActions
                },
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Institutional header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier
                        .size(50.dp)
                        .clearAndSetSemantics { }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        ArsdAppMark(size = 32.dp)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "ARSD Campus",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = "ARSD College · Student Portal",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                }
                TappableIconButton(
                    onClick = { showDisplayOptions = !showDisplayOptions }
                ) {
                    Icon(
                        imageVector = ArsdIcons.Tune,
                        contentDescription = if (showDisplayOptions) {
                            "Hide theme and high contrast options"
                        } else {
                            "Theme and high contrast options"
                        }
                    )
                }
            }

            // Re-authentication offline shortcut banner when a saved record exists
            if (canReturnToSavedRecord && !busy) {
                StatusBanner(
                    message = "Your saved academic record is ready offline while you sign in again.",
                    isError = false,
                    actionLabel = "Open saved",
                    onAction = onBackToSavedRecord
                )
            }

            // Collapsible Theme & High Contrast card (always reachable from header or TalkBack actions)
            AnimatedVisibility(visible = showDisplayOptions) {
                CleanSurfaceCard(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                ) {
                    Text(
                        text = "Look & Contrast",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() }
                    )
                    Spacer(Modifier.height(8.dp))
                    val themeStacked = LocalDensity.current.fontScale >= 1.4f
                    if (themeStacked) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Theme",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Light, dark, or follow the phone",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            CompactDropdownSelector(
                                activeLabel = themeMode.label,
                                options = ThemeMode.entries.map { it to it.label },
                                selectedKey = themeMode,
                                onSelect = onSetThemeMode,
                                accessibilityLabel = "Theme",
                                expanded = themeMenuOpen,
                                onExpandedChange = { themeMenuOpen = it },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(
                                    text = "Theme",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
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
                    }
                    Spacer(Modifier.height(6.dp))
                    SubtleDivider()
                    AccessibleSwitchRow(
                        title = "High contrast",
                        subtitle = "Stronger text contrast and border outlines.",
                        checked = highContrast,
                        onCheckedChange = onSetHighContrast
                    )
                }
            }

            // Main Sign-In Card
            CleanSurfaceCard(shadowElevation = 2.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column {
                        Text(
                            text = "Sign in to your portal",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.semantics { heading() }
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Use the roll number, name and password from your college portal.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    OutlinedTextField(
                        value = roll,
                        onValueChange = { if (it.length <= 20) roll = it; rollError = null },
                        label = { Text("College roll number") },
                        placeholder = { Text("Enter your roll number") },
                        leadingIcon = {
                            Icon(ArsdIcons.Badge, contentDescription = null)
                        },
                        trailingIcon = if (roll.isNotEmpty() && !busy) {
                            {
                                TappableIconButton(
                                    onClick = { roll = ""; rollError = null },
                                    modifier = Modifier.focusProperties { canFocus = false }
                                ) {
                                    Icon(
                                        imageVector = ArsdIcons.Clear,
                                        contentDescription = "Clear roll number"
                                    )
                                }
                            }
                        } else null,
                        singleLine = true,
                        enabled = !busy,
                        isError = rollError != null,
                        supportingText = rollError?.let { msg -> { Text(msg) } },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Next,
                            autoCorrect = false
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics {
                                rollError?.let { error(it) }
                                customActions = buildList {
                                    if (roll.isNotEmpty() && !busy) {
                                        add(
                                            CustomAccessibilityAction("Clear roll number") {
                                                roll = ""
                                                rollError = null
                                                true
                                            }
                                        )
                                    }
                                    if (!busy) {
                                        add(
                                            CustomAccessibilityAction("Sign in") {
                                                attemptSignIn()
                                                true
                                            }
                                        )
                                    }
                                }
                            }
                    )

                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 100) name = it; nameError = null },
                        label = { Text("Student name") },
                        placeholder = { Text("As printed on your college ID card") },
                        leadingIcon = {
                            Icon(ArsdIcons.Person, contentDescription = null)
                        },
                        trailingIcon = if (name.isNotEmpty() && !busy) {
                            {
                                TappableIconButton(
                                    onClick = { name = ""; nameError = null },
                                    modifier = Modifier.focusProperties { canFocus = false }
                                ) {
                                    Icon(
                                        imageVector = ArsdIcons.Clear,
                                        contentDescription = "Clear student name"
                                    )
                                }
                            }
                        } else null,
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
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics {
                                nameError?.let { error(it) }
                                customActions = buildList {
                                    if (name.isNotEmpty() && !busy) {
                                        add(
                                            CustomAccessibilityAction("Clear student name") {
                                                name = ""
                                                nameError = null
                                                true
                                            }
                                        )
                                    }
                                    if (!busy) {
                                        add(
                                            CustomAccessibilityAction("Sign in") {
                                                attemptSignIn()
                                                true
                                            }
                                        )
                                    }
                                }
                            }
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { if (it.length <= 20) password = it; passError = null },
                        label = { Text("Portal password") },
                        leadingIcon = {
                            Icon(ArsdIcons.Lock, contentDescription = null)
                        },
                        singleLine = true,
                        enabled = !busy,
                        isError = passError != null,
                        supportingText = passError?.let { msg -> { Text(msg) } },
                        visualTransformation = if (passwordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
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
                                    imageVector = if (passwordVisible) {
                                        ArsdIcons.VisibilityOff
                                    } else {
                                        ArsdIcons.Visibility
                                    },
                                    contentDescription = if (passwordVisible) {
                                        "Hide password"
                                    } else {
                                        "Show password"
                                    }
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics {
                                passError?.let { error(it) }
                                customActions = buildList {
                                    add(
                                        CustomAccessibilityAction(
                                            if (passwordVisible) "Hide password" else "Show password"
                                        ) {
                                            passwordVisible = !passwordVisible
                                            true
                                        }
                                    )
                                    if (password.isNotEmpty() && !busy) {
                                        add(
                                            CustomAccessibilityAction("Clear password") {
                                                password = ""
                                                passError = null
                                                true
                                            }
                                        )
                                    }
                                }
                            }
                    )

                    if (!error.isNullOrBlank()) {
                        StatusBanner(
                            message = error,
                            isError = true,
                            announceOnAppear = true
                        )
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

                    if (busy) {
                        OutlinedButton(
                            onClick = onCancel,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Cancel")
                        }
                    } else if (canReturnToSavedRecord) {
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
                }
            }

            // Structured Portal Help & Password Actions Card
            CleanSurfaceCard {
                Text(
                    text = "Need help signing in?",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() }
                )
                Spacer(Modifier.height(6.dp))
                CompactActionRow(
                    title = "Create or reset portal password",
                    subtitle = "First time here? Set your password using your Roll No., Name & Date of Birth.",
                    icon = ArsdIcons.Key,
                    onClick = { openExternal(PortalClient.GENERATE_PASSWORD_URL) }
                )
                SubtleDivider()
                CompactActionRow(
                    title = if (showHelp) "Hide login help" else "How sign-in works",
                    subtitle = "Tips for roll number, name format & college office contacts.",
                    icon = ArsdIcons.HelpOutline,
                    showsChevron = false,
                    trailingText = if (showHelp) "Hide" else "Show",
                    onClick = { showHelp = !showHelp }
                )
                AnimatedVisibility(visible = showHelp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SubtleDivider()
                        Text(
                            text = "Simple steps to sign in",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "1. Type your College Roll No. (e.g. 24/12345) and full Name just as printed on your college ID card.\n" +
                                "2. First-time students should tap 'Create or reset portal password' above (you will need your Roll No., Name, and Date of Birth).\n" +
                                "3. After signing in the first time, change your starter password on the official portal to keep your account safe.\n" +
                                "4. Still having trouble? Check the ARSD College Contact page on arsdcollege.ac.in or visit the college office during working hours.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Quick verified college links + appearance status chip
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = { openExternal(PortalClient.BASE_URL + "Index.aspx") },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Portal index")
                }
                OutlinedButton(
                    onClick = { openExternal(LegalContent.OFFICIAL_PORTAL) },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Official Portal")
                }
                TextButton(
                    onClick = { openExternal(LegalContent.OFFICIAL_WEBSITE) },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.arsd_college_crest),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("arsdcollege.ac.in")
                }
                TextButton(
                    onClick = { entryLegalPage = EntryLegalPage.PRIVACY },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Privacy Policy")
                }
                TextButton(
                    onClick = { entryLegalPage = EntryLegalPage.TERMS },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Terms")
                }
                TextButton(
                    onClick = { entryLegalPage = EntryLegalPage.DEVELOPER },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("About")
                }
            }

            Text(
                text = "Built by a student (Shubham Sharma) — not run by ARSD College or DU. Your password goes straight to the college site (arsdcollege.in), never to the developer.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    entryLegalPage?.let { page ->
        EntryLegalReader(page = page, onClose = { entryLegalPage = null })
    }
}

