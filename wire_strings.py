p = 'app/src/main/java/com/arsdportal/ui/profile/ProfileScreen.kt'
s = open(p).read()
reps = [
    ('SectionHeader("Your studies")', 'SectionHeader(stringResource(R.string.you_section_studies))'),
    ('SectionHeader("Campus")', 'SectionHeader(stringResource(R.string.you_section_campus))'),
    ('SectionHeader("App")', 'SectionHeader(stringResource(R.string.you_section_app))'),
    ('title = if (exporting) "Exporting PDF..." else "Export attendance & marks PDF",',
     'title = if (exporting) stringResource(R.string.you_export_busy) else stringResource(R.string.you_export_title),'),
    ('subtitle = "Generate an offline academic summary",', 'subtitle = stringResource(R.string.you_export_subtitle),'),
    ('Intent.createChooser(send, "Share academic summary")', 'Intent.createChooser(send, shareTitle)'),
    ('title = "Academic calendar & holiday list",', 'title = stringResource(R.string.you_calendar_title),'),
    ('subtitle = "Session calendars, semester & holiday PDFs",', 'subtitle = stringResource(R.string.you_calendar_subtitle),'),
    ('title = "Campus services & portal forms",', 'title = stringResource(R.string.you_services_title),'),
    ('subtitle = "Departments, library, fee payment, FAQs & grievances",', 'subtitle = stringResource(R.string.you_services_subtitle),'),
    ('title = "College help desk & office contacts",', 'title = stringResource(R.string.you_helpdesk_title),'),
    ('subtitle = "Stream help desk, Principal office & email",', 'subtitle = stringResource(R.string.you_helpdesk_subtitle),'),
    ('title = "Scholarships & awards",', 'title = stringResource(R.string.you_scholarships_title),'),
    ('subtitle = "ARSD prizes, NSP & E-District portals",', 'subtitle = stringResource(R.string.you_scholarships_subtitle),'),
    ('title = "Student societies & clubs",', 'title = stringResource(R.string.you_societies_title),'),
    ('subtitle = "Directory of official ARSD societies",', 'subtitle = stringResource(R.string.you_societies_subtitle),'),
    ('title = "Settings",', 'title = stringResource(R.string.you_settings_title),'),
    ('subtitle = "Appearance, notifications, target, privacy & sync",', 'subtitle = stringResource(R.string.you_settings_subtitle),'),
    ('''                            "Update ready (version ${availableUpdate.versionName})"
                        } else {
                            "Check for updates"''',
     '''                            stringResource(R.string.you_update_ready, availableUpdate.versionName)
                        } else {
                            stringResource(R.string.you_check_updates)'''),
    ('state.updateState.checking -> "Checking..."', 'state.updateState.checking -> stringResource(R.string.you_checking)'),
    ('availableUpdate != null -> "Read what changed and install it"', 'availableUpdate != null -> stringResource(R.string.you_update_subtitle_ready)'),
    ('state.updateState.upToDate -> "You are on the newest version."', 'state.updateState.upToDate -> stringResource(R.string.you_update_subtitle_newest)'),
    ('else -> "Ask whether a newer version is ready"', 'else -> stringResource(R.string.you_update_subtitle_ask)'),
    ('title = "About, privacy policy & terms",', 'title = stringResource(R.string.you_about_title),'),
    ('subtitle = "Who built it, what changed, privacy, terms & diagnostics",', 'subtitle = stringResource(R.string.you_about_subtitle),'),
    ('title = "Log out",', 'title = stringResource(R.string.you_logout_title),'),
    ('subtitle = "Clears your saved sign-in and everything synced on this phone",', 'subtitle = stringResource(R.string.you_logout_subtitle),'),
    ('title = { Text("Log out of ARSD Campus?") },', 'title = { Text(stringResource(R.string.you_logout_confirm_title)) },'),
    ('text = { Text("This clears your saved credentials, portal session, cached attendance, marks, and timetable from this device.") },',
     'text = { Text(stringResource(R.string.you_logout_confirm_body)) },'),
    ('Text("Log out", color = MaterialTheme.colorScheme.error)', 'Text(stringResource(R.string.you_logout_title), color = MaterialTheme.colorScheme.error)'),
    ('TextButton(onClick = { confirmLogout = false }) { Text("Cancel") }',
     'TextButton(onClick = { confirmLogout = false }) { Text(stringResource(R.string.you_cancel)) }'),
    ('title = { Text("Your record") },', 'title = { Text(stringResource(R.string.you_record_title)) },'),
    ('Text("Nothing has been synced yet, so there is no record to show.")', 'Text(stringResource(R.string.you_record_empty))'),
    ('TextButton(onClick = onDismiss) { Text("Close") }', 'TextButton(onClick = onDismiss) { Text(stringResource(R.string.you_close)) }'),
    ('''                                    if (open) "Hide details that are not filled"
                                    else "Show details that are not filled (${section.more.size})"''',
     '''                                    if (open) stringResource(R.string.you_hide_more)
                                    else stringResource(R.string.you_show_more, section.more.size)'''),
    ('text = "Signature",', 'text = stringResource(R.string.you_signature),'),
    ('contentDescription = "Your photograph",', 'contentDescription = stringResource(R.string.you_photo_description),'),
    ('contentDescription = "Your signature",', 'contentDescription = stringResource(R.string.you_signature_description),'),
    ('clickable(onClickLabel = "Open your full record")', 'clickable(onClickLabel = openRecordLabel)'),
]
for old, new in reps:
    assert old in s, old[:60]
    s = s.replace(old, new, 1)

s = s.replace('''    val clipboard = LocalClipboardManager.current''',
              '''    val shareTitle = stringResource(R.string.you_share_summary)
    val openRecordLabel = stringResource(R.string.you_open_record)
    val clipboard = LocalClipboardManager.current''', 1)

if 'import androidx.compose.ui.res.stringResource' not in s:
    s = s.replace('import androidx.compose.ui.Modifier', 'import androidx.compose.ui.res.stringResource\nimport androidx.compose.ui.Modifier', 1)
open(p, 'w').write(s)
print("profile screen uses string resources")
