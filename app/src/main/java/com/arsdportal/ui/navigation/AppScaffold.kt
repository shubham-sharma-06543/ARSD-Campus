package com.arsdportal.ui.navigation

import com.arsdportal.ui.theme.ArsdIcons
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arsdportal.AcademicsTab
import com.arsdportal.AppRoute
import com.arsdportal.AppUiState
import com.arsdportal.PrimaryTab
import com.arsdportal.R
import com.arsdportal.data.ActivationGuard
import com.arsdportal.data.ArticleDetail
import com.arsdportal.data.CollegeNotice
import com.arsdportal.data.CollegeWebsiteClient
import com.arsdportal.data.DataFreshness
import com.arsdportal.data.InAppDocument
import com.arsdportal.data.LegalContent
import com.arsdportal.PdfExportOutcome
import com.arsdportal.data.QuestionPaperItem
import com.arsdportal.data.StudyNoteItem
import com.arsdportal.data.backgroundStatusText
import com.arsdportal.data.certificateStatusText
import com.arsdportal.data.syncStatusText
import com.arsdportal.ui.academics.AcademicsScreen
import com.arsdportal.ui.academics.AdmitCardScreen
import com.arsdportal.ui.academics.IaVerificationScreen
import com.arsdportal.ui.academics.ResultsScreen
import com.arsdportal.ui.attendance.AttendanceListScreen
import com.arsdportal.ui.attendance.SubjectDetailScreen
import com.arsdportal.ui.components.SubtleDivider
import com.arsdportal.ui.components.openInCustomTabOrBrowser
import com.arsdportal.ui.home.HomeScreen
import com.arsdportal.ui.notices.NoticesScreen
import com.arsdportal.ui.profile.AboutScreen
import com.arsdportal.ui.profile.LegalScreen
import com.arsdportal.ui.profile.AcademicCalendarScreen
import com.arsdportal.ui.profile.CampusLinksScreen
import com.arsdportal.ui.profile.AdmissionsScreen
import com.arsdportal.ui.profile.CollegeInfoScreen
import com.arsdportal.ui.profile.CommitteesScreen
import com.arsdportal.ui.profile.ResearchScreen
import com.arsdportal.ui.profile.FacilitiesScreen
import com.arsdportal.ui.profile.LibraryScreen
import com.arsdportal.ui.profile.HelpDeskScreen
import com.arsdportal.ui.profile.ProfileScreen
import com.arsdportal.ui.profile.ScholarshipsScreen
import com.arsdportal.ui.profile.SettingsScreen
import com.arsdportal.ui.theme.IconStyle
import com.arsdportal.ui.theme.LocalArsdTheme
import com.arsdportal.ui.theme.ThemeGalleryScreen
import com.arsdportal.ui.theme.ThemePaletteButton
import com.arsdportal.ui.profile.SocietiesScreen
import com.arsdportal.ui.profile.WellbeingScreen
import com.arsdportal.ui.viewer.DocumentViewerScreen
import com.arsdportal.ui.viewer.InAppWebScreen
import java.io.File
import com.arsdportal.ui.components.TappableIconButton
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.Surface
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement

@Suppress("UNUSED_PARAMETER")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppScaffold(
    state: AppUiState,
    onSelectPrimaryTab: (PrimaryTab) -> Unit,
    onSelectAcademicsTab: (AcademicsTab) -> Unit,
    onNavigate: (AppRoute) -> Unit,
    onNavigateBack: () -> Unit,
    onRefreshPortal: () -> Unit,
    onRefreshNotices: () -> Unit,
    onNoticeQuery: (String) -> Unit,
    onNoticeCategory: (com.arsdportal.data.NoticeCategory) -> Unit,
    onOpenNotice: (CollegeNotice) -> Unit,
    onMarkAllNoticesRead: () -> Unit,
    onOpenDocument: (InAppDocument) -> Unit,
    onLoadArticle: suspend (String) -> ArticleDetail,
    onDownloadDocumentBytes: suspend (String, Boolean) -> ByteArray?,
    onUpsertSlot: (String?, Int, String, String, String, String, String, String) -> Unit,
    onDeleteSlot: (String) -> Unit,
    onImportTimetable: (String) -> Boolean,
    onRefreshExams: () -> Unit,
    onRefreshDeptTimetables: () -> Unit,
    onRefreshCalendar: () -> Unit,
    onRefreshEvents: () -> Unit = {},
    onRefreshHelpDesk: () -> Unit,
    onRefreshScholarships: () -> Unit,
    onSetThemeMode: (com.arsdportal.data.ThemeMode) -> Unit,
    onSetHighContrast: (Boolean) -> Unit,
    /** Applies a whole theme from the picker; the screen owns what that means. */
    onSetThemeFamily: (com.arsdportal.data.ThemeFamily) -> Unit = {},
    /** Opens the theme picker, from the palette button or from Settings. */
    onOpenThemeGallery: () -> Unit = {},
    /** Turns the day/night switch on or off. */
    onSetAutoTheme: (Boolean) -> Unit = {},
    onSetBiometricLock: (Boolean) -> Unit,
    onSetRememberIdentity: (Boolean) -> Unit = {},
    onSetUpdateAlerts: (Boolean) -> Unit = {},
    onSetRecordSyncMinutes: (Int) -> Unit = {},
    onSetRecordNotifications: (Boolean) -> Unit = {},
    onSetAlerts: (Boolean) -> Unit,
    onSetExamReminders: (Boolean) -> Unit,
    onSetTargetPercent: (Int) -> Unit,
    onClearPublicCache: () -> Unit,
    onExportPdf: suspend () -> PdfExportOutcome,
    onSignOut: () -> Unit,
    onMessage: (String) -> Unit,
    onClearMessage: () -> Unit,
    onRefreshSyllabi: () -> Unit = {},
    onRefreshSocieties: () -> Unit = {},
    onSignInAgain: () -> Unit = {},
    onOpenCampusLinks: () -> Unit = {},
    onLoadResults: (String?) -> Unit = {},
    onSelectResultsPart: (String) -> Unit = {},
    onRefreshDepartments: () -> Unit = {},
    onOpenWebPortal: (String, String, Boolean) -> Unit = { _, _, _ -> },
    portalCookies: String = "",
    onSearchStudyNotes: (String) -> Unit = {},
    onRefreshDuQBank: () -> Unit = {},
    onOpenStudyNote: (StudyNoteItem) -> Unit = {},
    onOpenQBankPaper: (QuestionPaperItem) -> Unit = {},
    onOpenSubjectStudy: (String) -> Unit = {},
    onLoadAutoTimetable: (Boolean, String, Int?, String) -> Unit = { _, _, _, _ -> },
    onImportAutoTimetable: () -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
    onOpenUpdateDialog: () -> Unit = {},
    onDismissUpdateBanner: () -> Unit = {},
    onOpenAcademicsSubTab: (AcademicsTab) -> Unit = { tab ->
        onSelectPrimaryTab(PrimaryTab.ACADEMICS)
        onSelectAcademicsTab(tab)
    }
) {
    // One tap is one screen change. A second tap on the same spot lands on the screen that
    // replaced the one it was aimed at, so a quick double tap opens the tapped row and then
    // whatever the new screen has put under the same finger. Screens change here without an
    // animation, so nothing else swallows that second tap; it is dropped once, here, for every
    // row in the app rather than in each row separately.
    //
    // The guard is told where the finger went down, and refuses a repeat only inside a finger's
    // width of the last one. A fast but deliberate tap somewhere else, such as the Notices tab
    // and then a notice row, is always let through: refusing a tap the app cannot explain is the
    // silent no-op this whole app has been getting rid of.
    val tapSlopPx = with(LocalDensity.current) { 40.dp.toPx() }
    val activation = remember(tapSlopPx) { ActivationGuard(slopPx = tapSlopPx) }
    val selectTabOnce: (PrimaryTab) -> Unit = { tab ->
        // The tab is the key: a different tab straight after another is allowed.
        if (activation.allow(key = "tab:" + tab.name)) onSelectPrimaryTab(tab)
    }
    // Keeps the active Updates sub-tab when opening a notice/document and pressing Back,
    // while still honoring one-shot "View all" navigation from Home.
    var activeUpdatesSection by rememberSaveable { mutableStateOf(com.arsdportal.ui.feed.UpdatesSection.OWN) }
    var requestedUpdatesSection by rememberSaveable { mutableStateOf<String?>(null) }
    val selectAcademicsTabOnce: (AcademicsTab) -> Unit = { tab ->
        if (activation.allow(key = "academics:" + tab.name)) onSelectAcademicsTab(tab)
    }
    val navigateOnce: (AppRoute) -> Unit = { target ->
        if (activation.allow(key = "route:" + target.toString())) onNavigate(target)
    }
    val openNoticeOnce: (CollegeNotice) -> Unit = { notice ->
        if (activation.allow(key = "notice:" + notice.id)) onOpenNotice(notice)
    }
    val openDocumentOnce: (InAppDocument) -> Unit = { document ->
        if (activation.allow()) onOpenDocument(document)
    }
    // A passing message is a moment, not a place for a fact. It uses the same fixed line as the
    // sync status for a few seconds and then gives the line back, so nothing ever floats over a
    // card and nothing that matters exists only while a message is up.
    LaunchedEffect(state.transientMessage) {
        if (state.transientMessage == null) return@LaunchedEffect
        kotlinx.coroutines.delay(4000)
        onClearMessage()
    }

    val route = state.currentRoute
    // Back, in one place, so the system gesture and the toolbar arrow cannot drift apart:
    // a detail screen returns to whatever opened it, a tab other than Home returns to
    // Home, and Home is the only screen where back leaves the app. Before this, back on
    // any tab closed the app, because the handler was only enabled with a stack to pop.
    val canPop = state.backStack.size > 1
    val backFromTabRoot = !canPop && route != AppRoute.Home
    BackHandler(enabled = canPop || backFromTabRoot) {
        if (canPop) onNavigateBack() else onSelectPrimaryTab(PrimaryTab.HOME)
    }
    val activeTab = route.parentTab
    val showBack = state.isSecondaryRoute
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val isTablet = screenWidthDp >= 600
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val toolbarColor = MaterialTheme.colorScheme.surface.toArgb()
    var quickLinksMenuOpen by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    title = {
                        if (!showBack) {
                            Column {
                                Text(
                                    text = route.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.semantics { heading() }
                                )
                                Text(
                                    text = if (route == AppRoute.Home) {
                                        "Atma Ram Sanatan Dharma College"
                                    } else {
                                        "ARSD College · DU"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Text(
                                text = route.title,
                                style = MaterialTheme.typography.headlineSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.semantics { heading() }
                            )
                        }
                    },
                    navigationIcon = {
                        if (showBack) {
                            TappableIconButton(onClick = { onNavigateBack() }) {
                                Icon(
                                    imageVector = ArsdIcons.ArrowBack,
                                    contentDescription = "Navigate back"
                                )
                            }
                        }
                    },
                    actions = {
                        if (!showBack) {
                            // One tap to the theme picker, on the screen a student lands on.
                            // Its own 48dp target with a label that says what it does; the rest
                            // of this bar is unchanged.
                            if (route == AppRoute.Home) {
                                ThemePaletteButton(
                                    onClick = {
                                        if (activation.allow(key = "theme")) onOpenThemeGallery()
                                    }
                                )
                            }
                            TappableIconButton(
                                onClick = {
                                    openInCustomTabOrBrowser(
                                        context,
                                        CollegeWebsiteClient.BASE_SITE,
                                        toolbarColor,
                                        onMessage
                                    )
                                }
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.arsd_college_crest),
                                    contentDescription = "Open ARSD College website",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                )
                            }
                            TappableIconButton(
                                onClick = {
                                    openInCustomTabOrBrowser(
                                        context,
                                        CollegeWebsiteClient.DU_SAMARTH_URL,
                                        toolbarColor,
                                        onMessage
                                    )
                                }
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_brand_samarth),
                                    contentDescription = "Open DU Samarth portal",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                )
                            }
                            if (screenWidthDp >= 360) {
                                TappableIconButton(
                                    onClick = {
                                        openInCustomTabOrBrowser(
                                            context,
                                            CollegeWebsiteClient.ARSD_CAMPUS_UPDATES_TELEGRAM_URL,
                                            toolbarColor,
                                            onMessage
                                        )
                                    }
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_brand_telegram),
                                        contentDescription = "Open ARSD Campus Updates on Telegram",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                    )
                                }
                                TappableIconButton(
                                    onClick = {
                                        openInCustomTabOrBrowser(
                                            context,
                                            CollegeWebsiteClient.WHATSAPP_CHANNEL_URL,
                                            toolbarColor,
                                            onMessage
                                        )
                                    }
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_brand_whatsapp),
                                        contentDescription = "Open ARSD WhatsApp channel",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                    )
                                }
                            }
                            if (screenWidthDp >= 420) {
                                TappableIconButton(
                                    onClick = {
                                        openInCustomTabOrBrowser(
                                            context,
                                            CollegeWebsiteClient.ARSD_DIGITAL_INSTAGRAM_URL,
                                            toolbarColor,
                                            onMessage
                                        )
                                    }
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_brand_instagram),
                                        contentDescription = "Open ARSD DIGITAL on Instagram",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                    )
                                }
                            }
                            Box {
                                TappableIconButton(
                                    onClick = { quickLinksMenuOpen = true }
                                ) {
                                    Icon(
                                        imageVector = ArsdIcons.MoreVert,
                                        contentDescription = "Official portals, channels and developer menu"
                                    )
                                }
                                DropdownMenu(
                                    expanded = quickLinksMenuOpen,
                                    onDismissRequest = { quickLinksMenuOpen = false }
                                ) {
                                    Text(
                                        text = "Portals & Official Sites",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text("ARSD College Website", style = MaterialTheme.typography.bodyMedium)
                                                Text("arsdcollege.ac.in", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        },
                                        leadingIcon = {
                                            Image(
                                                painter = painterResource(id = R.drawable.arsd_college_crest),
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .clip(CircleShape)
                                            )
                                        },
                                        onClick = {
                                            quickLinksMenuOpen = false
                                            openInCustomTabOrBrowser(context, CollegeWebsiteClient.BASE_SITE, toolbarColor, onMessage)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text("ARSD Student Portal", style = MaterialTheme.typography.bodyMedium)
                                                Text("arsdcollege.in", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        },
                                        leadingIcon = { Icon(ArsdIcons.AccountBalance, contentDescription = null) },
                                        onClick = {
                                            quickLinksMenuOpen = false
                                            openInCustomTabOrBrowser(context, CollegeWebsiteClient.ARSD_STUDENT_PORTAL_URL, toolbarColor, onMessage)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text("DU Samarth Portal", style = MaterialTheme.typography.bodyMedium)
                                                Text("slc.uod.ac.in", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        },
                                        leadingIcon = {
                                            Image(
                                                painter = painterResource(id = R.drawable.ic_brand_samarth),
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.size(24.dp).clip(CircleShape)
                                            )
                                        },
                                        onClick = {
                                            quickLinksMenuOpen = false
                                            openInCustomTabOrBrowser(context, CollegeWebsiteClient.DU_SAMARTH_URL, toolbarColor, onMessage)
                                        }
                                    )
                                    HorizontalDivider()
                                    Text(
                                        text = "Updates & Student Groups",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text("ARSD Campus Updates", style = MaterialTheme.typography.bodyMedium)
                                                Text("Telegram updates group", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        },
                                        leadingIcon = {
                                            Image(
                                                painter = painterResource(id = R.drawable.ic_brand_telegram),
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.size(24.dp).clip(CircleShape)
                                            )
                                        },
                                        onClick = {
                                            quickLinksMenuOpen = false
                                            openInCustomTabOrBrowser(context, CollegeWebsiteClient.ARSD_CAMPUS_UPDATES_TELEGRAM_URL, toolbarColor, onMessage)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text("ARSD Telegram Channel", style = MaterialTheme.typography.bodyMedium)
                                                Text("Official updates channel", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        },
                                        leadingIcon = {
                                            Image(
                                                painter = painterResource(id = R.drawable.ic_brand_telegram),
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.size(24.dp).clip(CircleShape)
                                            )
                                        },
                                        onClick = {
                                            quickLinksMenuOpen = false
                                            openInCustomTabOrBrowser(context, CollegeWebsiteClient.TELEGRAM_CHANNEL_URL, toolbarColor, onMessage)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text("ARSD WhatsApp Channel", style = MaterialTheme.typography.bodyMedium)
                                                Text("Official WhatsApp updates", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        },
                                        leadingIcon = {
                                            Image(
                                                painter = painterResource(id = R.drawable.ic_brand_whatsapp),
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.size(24.dp).clip(CircleShape)
                                            )
                                        },
                                        onClick = {
                                            quickLinksMenuOpen = false
                                            openInCustomTabOrBrowser(context, CollegeWebsiteClient.WHATSAPP_CHANNEL_URL, toolbarColor, onMessage)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text("ARSD DIGITAL Helpdesk", style = MaterialTheme.typography.bodyMedium)
                                                Text("WhatsApp helpdesk group", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        },
                                        leadingIcon = {
                                            Image(
                                                painter = painterResource(id = R.drawable.ic_brand_whatsapp),
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.size(24.dp).clip(CircleShape)
                                            )
                                        },
                                        onClick = {
                                            quickLinksMenuOpen = false
                                            openInCustomTabOrBrowser(context, CollegeWebsiteClient.HELPDESK_WHATSAPP_GROUP_URL, toolbarColor, onMessage)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text("ARSD DIGITAL", style = MaterialTheme.typography.bodyMedium)
                                                Text("@arsd_digital on Instagram", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        },
                                        leadingIcon = {
                                            Image(
                                                painter = painterResource(id = R.drawable.ic_brand_instagram),
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.size(24.dp).clip(CircleShape)
                                            )
                                        },
                                        onClick = {
                                            quickLinksMenuOpen = false
                                            openInCustomTabOrBrowser(context, CollegeWebsiteClient.ARSD_DIGITAL_INSTAGRAM_URL, toolbarColor, onMessage)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("All Campus Links", style = MaterialTheme.typography.bodyMedium) },
                                        leadingIcon = { Icon(ArsdIcons.Link, contentDescription = null) },
                                        onClick = {
                                            quickLinksMenuOpen = false
                                            navigateOnce(AppRoute.CampusLinks)
                                        }
                                    )
                                    HorizontalDivider()
                                    Text(
                                        text = "Developer · Shubham Sharma",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text("Developer Portfolio", style = MaterialTheme.typography.bodyMedium)
                                                Text("shubham-sharma-06543.github.io", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        },
                                        leadingIcon = { Icon(ArsdIcons.Language, contentDescription = null) },
                                        onClick = {
                                            quickLinksMenuOpen = false
                                            openInCustomTabOrBrowser(context, LegalContent.DEVELOPER_PORTFOLIO, toolbarColor, onMessage)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text("Developer Instagram", style = MaterialTheme.typography.bodyMedium)
                                                Text("@btw.shub.544", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        },
                                        leadingIcon = {
                                            Image(
                                                painter = painterResource(id = R.drawable.ic_brand_instagram),
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.size(24.dp).clip(CircleShape)
                                            )
                                        },
                                        onClick = {
                                            quickLinksMenuOpen = false
                                            openInCustomTabOrBrowser(context, LegalContent.DEVELOPER_INSTAGRAM, toolbarColor, onMessage)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text("Developer LinkedIn", style = MaterialTheme.typography.bodyMedium)
                                                Text("in/shubham-sharma-fullstack", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        },
                                        leadingIcon = {
                                            Image(
                                                painter = painterResource(id = R.drawable.ic_brand_linkedin),
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.size(24.dp).clip(CircleShape)
                                            )
                                        },
                                        onClick = {
                                            quickLinksMenuOpen = false
                                            openInCustomTabOrBrowser(context, LegalContent.DEVELOPER_LINKEDIN, toolbarColor, onMessage)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text("Developer GitHub", style = MaterialTheme.typography.bodyMedium)
                                                Text("github.com/shubham-sharma-06543", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        },
                                        leadingIcon = {
                                            Image(
                                                painter = painterResource(id = R.drawable.ic_brand_github),
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.size(24.dp).clip(CircleShape)
                                            )
                                        },
                                        onClick = {
                                            quickLinksMenuOpen = false
                                            openInCustomTabOrBrowser(context, LegalContent.DEVELOPER_GITHUB, toolbarColor, onMessage)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text("Email Developer", style = MaterialTheme.typography.bodyMedium)
                                                Text(LegalContent.DEVELOPER_ADDRESS, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        },
                                        leadingIcon = { Icon(ArsdIcons.Email, contentDescription = null) },
                                        onClick = {
                                            quickLinksMenuOpen = false
                                            val mailIntent = android.content.Intent(
                                                android.content.Intent.ACTION_SENDTO,
                                                android.net.Uri.parse(LegalContent.DEVELOPER_EMAIL)
                                            )
                                            val opened = runCatching { context.startActivity(mailIntent) }.isSuccess
                                            if (!opened) {
                                                clipboard.setText(AnnotatedString(LegalContent.DEVELOPER_ADDRESS))
                                                onMessage("No email app found. Email copied: ${LegalContent.DEVELOPER_ADDRESS}")
                                            }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("About Developer & App", style = MaterialTheme.typography.bodyMedium) },
                                        leadingIcon = { Icon(ArsdIcons.Person, contentDescription = null) },
                                        onClick = {
                                            quickLinksMenuOpen = false
                                            navigateOnce(AppRoute.About)
                                        }
                                    )
                                }
                            }
                        }
                    },
                )
                SubtleDivider()
                SyncStatusRow(
                    // A message the student's own tap produced wins for a few seconds; otherwise
                    // the line says what the app is doing right now, or when it last fetched.
                    message = state.transientMessage ?: backgroundStatusText(
                        loginBusy = state.loginBusy,
                        syncing = state.syncing,
                        examBusy = state.examBusy,
                        noticesLoading = state.noticesLoading,
                        studyNotesLoading = state.studyNotesLoading,
                        pyqLoading = state.pyqLoading,
                        syllabiLoading = state.syllabiLoading,
                        calendarLoading = state.calendarLoading,
                        eventsLoading = state.eventsLoading,
                        scholarshipsLoading = state.scholarshipsLoading,
                        helpDeskLoading = state.helpDeskLoading,
                        deptTimetablesLoading = state.deptTimetablesLoading,
                        autoTimetableLoading = state.autoTimetableLoading,
                        qbankLoading = state.qbankLoading,
                        noticesError = state.noticesError,
                        examProblem = state.examProblem
                    ),
                    fetchedAt = state.snapshot?.fetchedAt ?: 0L,
                    freshness = state.freshness,
                    certificateProblem = state.certificateProblem
                )
            }
        },
        bottomBar = {
            if (!showBack && !isTablet) {
                BottomTabBar(
                    activeTab = activeTab,
                    unreadCount = state.newNoticeIds.size,
                    onSelect = selectTabOnce
                )
            }
        },
    ) { innerPadding ->
        Row(
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (isTablet && !showBack) {
                SideNavRail(
                    activeTab = activeTab,
                    unreadCount = state.newNoticeIds.size,
                    onSelect = selectTabOnce
                )
            }
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    // No pane title here. It was read out as the screen's name on top of the visible
                    // heading, and it kept being announced inside a full-screen document, where the
                    // tab's name is not what the reader is looking at. The title Text above carries
                    // the heading semantics instead.
                    .semantics { }
                    // Where the finger went down, so the activation guard can tell a double tap on one
                    // row from two quick taps on two different ones. The initial pass runs before a
                    // row consumes the tap, so nothing hides it from here.
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                event.changes.forEach { change ->
                                    if (change.changedToDown()) {
                                        activation.notePointer(change.position.x, change.position.y)
                                    }
                                }
                            }
                        }
                    },
                contentAlignment = Alignment.TopCenter
            ) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .widthIn(max = 840.dp)
                ) {
            // One screen is composed at a time: a fade would draw the outgoing and incoming screens
            // together, so a tap or focus landing in that window would hit the screen
            // on its way out, and both screens would read as one.
            when (route) {
                AppRoute.Home -> HomeScreen(
                    state = state,
                    onRefresh = onRefreshPortal,
                    onSelectTab = selectTabOnce,
                    onOpenUpdates = { section ->
                        if (activation.allow(key = "tab:" + PrimaryTab.NOTICES.name)) {
                            requestedUpdatesSection = section
                            runCatching {
                                com.arsdportal.ui.feed.UpdatesSection.valueOf(section)
                            }.getOrNull()?.let { activeUpdatesSection = it }
                            onSelectPrimaryTab(PrimaryTab.NOTICES)
                        }
                    },
                    onOpenAcademicsTab = { tab ->
                        if (activation.allow()) {
                            onOpenAcademicsSubTab(tab)
                        }
                    },
                    onOpenDocument = openDocumentOnce,
                    onSignInAgain = onSignInAgain,
                    onDownloadBytes = onDownloadDocumentBytes,
                    onOpenNotice = openNoticeOnce,
                    onOpenUpdateDialog = onOpenUpdateDialog,
                    onDismissUpdateBanner = onDismissUpdateBanner,
                    onRefreshEvents = onRefreshEvents,
                    onMessage = onMessage
                )
                AppRoute.Attendance -> AttendanceListScreen(
                    state = state,
                    onRefresh = onRefreshPortal,
                    onSelectPaper = { paper -> navigateOnce(AppRoute.SubjectDetail(paper.id)) },
                    onSignInAgain = onSignInAgain
                )
                is AppRoute.SubjectDetail -> SubjectDetailScreen(
                    paperId = route.paperId,
                    state = state,
                    onOpenStudy = onOpenSubjectStudy,
                    onOpenSyllabus = {
                        if (activation.allow()) {
                            onOpenAcademicsSubTab(AcademicsTab.SYLLABI)
                        }
                    }
                )
                is AppRoute.Academics -> AcademicsScreen(
                    state = state,
                    onSelectSubTab = selectAcademicsTabOnce,
                    onUpsertSlot = onUpsertSlot,
                    onDeleteSlot = onDeleteSlot,
                    onImportTimetable = onImportTimetable,
                    onRefreshPortal = onRefreshPortal,
                    onRefreshExams = onRefreshExams,
                    onRefreshDeptTimetables = onRefreshDeptTimetables,
                    onOpenDocument = openDocumentOnce,
                    onMessage = onMessage,
                    onRefreshSyllabi = onRefreshSyllabi,
                    onOpenWebPortal = onOpenWebPortal,
                    onSearchStudyNotes = onSearchStudyNotes,
                    onRefreshDuQBank = onRefreshDuQBank,
                    onOpenStudyNote = onOpenStudyNote,
                    onOpenQBankPaper = onOpenQBankPaper,
                    onOpenSubjectStudy = onOpenSubjectStudy,
                    onLoadAutoTimetable = onLoadAutoTimetable,
                    onImportAutoTimetable = onImportAutoTimetable,
                    onOpenIaVerification = { navigateOnce(AppRoute.IaVerification) },
                    onOpenResults = { navigateOnce(AppRoute.Results) },
                    onSignInAgain = onSignInAgain
                )
                AppRoute.Notices -> com.arsdportal.ui.feed.NoticesWithChannel(
                    state = state,
                    onRefresh = onRefreshNotices,
                    onQueryChange = onNoticeQuery,
                    onCategoryChange = onNoticeCategory,
                    onOpenNotice = openNoticeOnce,
                    onMarkAllRead = onMarkAllNoticesRead,
                    onDownloadBytes = onDownloadDocumentBytes,
                    startSection = requestedUpdatesSection?.let { name ->
                        runCatching {
                            com.arsdportal.ui.feed.UpdatesSection.valueOf(name)
                        }.getOrNull()
                    },
                    selectedSection = activeUpdatesSection,
                    onSelectSection = { activeUpdatesSection = it },
                    onSectionConsumed = { requestedUpdatesSection = null },
                    onMessage = onMessage
                )
                AppRoute.Profile -> ProfileScreen(
                    state = state,
                    onOpenSettings = { navigateOnce(AppRoute.Settings) },
                    onOpenCampusLinks = { navigateOnce(AppRoute.CampusLinks) },
                    onOpenCalendar = { navigateOnce(AppRoute.AcademicCalendar) },
                    onOpenHelpDesk = { navigateOnce(AppRoute.HelpDesk) },
                    onOpenScholarships = { navigateOnce(AppRoute.Scholarships) },
                    onOpenPrivacy = { navigateOnce(AppRoute.Privacy) },
                    onOpenTerms = { navigateOnce(AppRoute.Terms) },
                    onOpenDisclaimer = { navigateOnce(AppRoute.Disclaimer) },
                    onOpenAbout = { navigateOnce(AppRoute.About) },
                    onOpenCredits = { navigateOnce(AppRoute.Credits) },
                    onExportPdf = onExportPdf,
                    onSignOut = onSignOut,
                    onMessage = onMessage,
                    onOpenSocieties = { navigateOnce(AppRoute.Societies) },
                    onOpenWellbeing = { navigateOnce(AppRoute.Wellbeing) },
                    onOpenLibrary = { navigateOnce(AppRoute.Library) },
                    onOpenAdmitCard = { navigateOnce(AppRoute.AdmitCard) },
                    onOpenAdmissions = { navigateOnce(AppRoute.Admissions) },
                    onOpenResearch = { navigateOnce(AppRoute.Research) },
                    onOpenCollege = { navigateOnce(AppRoute.CollegeProfile) },
                    onOpenCommittees = { navigateOnce(AppRoute.Committees) },
                    onOpenFacilities = { navigateOnce(AppRoute.Facilities) },
                    onOpenResults = { navigateOnce(AppRoute.Results) },
                    onRefresh = onRefreshPortal,
                    onSignInAgain = onSignInAgain,
                    onCheckForUpdates = onCheckForUpdates,
                    onOpenUpdateDialog = onOpenUpdateDialog,
                    onOpenThemeGallery = onOpenThemeGallery
                )
                AppRoute.Admissions -> AdmissionsScreen(onOpenWebPortal = onOpenWebPortal)
                AppRoute.Research -> ResearchScreen(onOpenWebPortal = onOpenWebPortal)
                AppRoute.CollegeProfile -> CollegeInfoScreen(onOpenWebPortal = onOpenWebPortal)
                AppRoute.AdmitCard -> AdmitCardScreen(onOpenWebPortal = onOpenWebPortal)
                AppRoute.Library -> LibraryScreen(onOpenWebPortal = onOpenWebPortal)
                AppRoute.Committees -> CommitteesScreen(onOpenWebPortal = onOpenWebPortal)
                AppRoute.Facilities -> FacilitiesScreen(onOpenWebPortal = onOpenWebPortal)
                AppRoute.Wellbeing -> WellbeingScreen(
                    onOpenWebPortal = onOpenWebPortal,
                    onMessage = onMessage
                )
                AppRoute.Results -> ResultsScreen(
                    state = state,
                    onLoad = onLoadResults,
                    onSelectPart = onSelectResultsPart,
                    onOpenWebPortal = onOpenWebPortal,
                    onSignInAgain = onSignInAgain
                )
                AppRoute.IaVerification -> IaVerificationScreen(
                    studentSemester = state.snapshot?.profile?.semester.orEmpty(),
                    onOpenWebPortal = onOpenWebPortal
                )
                AppRoute.Settings -> SettingsScreen(
                    state = state,
                    onSetThemeMode = onSetThemeMode,
                    onSetThemeFamily = onSetThemeFamily,
                    onOpenThemeGallery = onOpenThemeGallery,
                    onSetHighContrast = onSetHighContrast,
                    onSetBiometricLock = onSetBiometricLock,
                    onSetAlerts = onSetAlerts,
                    onSetExamReminders = onSetExamReminders,
                    onSetTargetPercent = onSetTargetPercent,
                    onSetRememberIdentity = onSetRememberIdentity,
                    onSetUpdateAlerts = onSetUpdateAlerts,
                    onSetRecordSyncMinutes = onSetRecordSyncMinutes,
                    onSetRecordNotifications = onSetRecordNotifications,
                    onRefreshNow = onRefreshPortal,
                    onClearPublicCache = onClearPublicCache,
                    onSignInAgain = onSignInAgain
                )
                AppRoute.ThemeGallery -> ThemeGalleryScreen(
                    currentFamily = state.themeFamily,
                    themeMode = state.themeMode,
                    highContrast = state.highContrast,
                    autoTheme = state.autoTheme,
                    onSelectFamily = onSetThemeFamily,
                    onSelectThemeMode = onSetThemeMode,
                    onSetHighContrast = onSetHighContrast,
                    onSetAutoTheme = onSetAutoTheme
                )
                AppRoute.CampusLinks -> CampusLinksScreen(
                    portalLinks = state.snapshot?.portalLinks.orEmpty(),
                    departments = state.departments,
                    departmentsFetched = state.departmentsFetched,
                    departmentsLoading = state.departmentsLoading,
                    departmentsNotice = state.publicNotices[com.arsdportal.data.PublicSource.Departments],
                    onRefreshDepartments = onRefreshDepartments,
                    onOpenDocument = openDocumentOnce,
                    onOpenWebPortal = onOpenWebPortal,
                    studentCourse = state.snapshot?.profile?.let { it.courseName.ifBlank { it.courseCode } }.orEmpty(),
                    onMessage = onMessage
                )
                AppRoute.AcademicCalendar -> AcademicCalendarScreen(
                    items = state.calendarItems,
                    loading = state.calendarLoading,
                    onRefresh = onRefreshCalendar,
                    onOpenDocument = openDocumentOnce,
                    notice = state.publicNotices[com.arsdportal.data.PublicSource.Calendar]
                )
                AppRoute.HelpDesk -> HelpDeskScreen(
                    liveContacts = state.helpDeskContacts,
                    loading = state.helpDeskLoading,
                    onRefresh = onRefreshHelpDesk,
                    notice = state.publicNotices[com.arsdportal.data.PublicSource.HelpDesk]
                )
                AppRoute.Scholarships -> ScholarshipsScreen(
                    items = state.scholarships,
                    loading = state.scholarshipsLoading,
                    onRefresh = onRefreshScholarships,
                    studentCourse = state.snapshot?.profile?.let { it.courseName.ifBlank { it.courseCode } }.orEmpty(),
                    onOpenWebPortal = onOpenWebPortal,
                    notice = state.publicNotices[com.arsdportal.data.PublicSource.Scholarships]
                )
                AppRoute.Societies -> SocietiesScreen(
                    items = state.societies,
                    loading = state.societiesLoading,
                    onRefresh = onRefreshSocieties,
                    onOpenDocument = openDocumentOnce,
                    notice = state.publicNotices[com.arsdportal.data.PublicSource.Societies]
                )
                AppRoute.About -> AboutScreen(
                    state = state,
                    onOpenWebPortal = onOpenWebPortal,
                    onOpenTerms = { navigateOnce(AppRoute.Terms) },
                    onOpenPrivacy = { navigateOnce(AppRoute.Privacy) },
                    onOpenDisclaimer = { navigateOnce(AppRoute.Disclaimer) },
                    onOpenAboutUs = { navigateOnce(AppRoute.AboutUs) },
                    onOpenPermissions = { navigateOnce(AppRoute.Permissions) },
                    onOpenGrievance = { navigateOnce(AppRoute.Grievance) },
                    onOpenThirdParties = { navigateOnce(AppRoute.ThirdParties) },
                    onOpenAccessibility = { navigateOnce(AppRoute.Accessibility) },
                    onOpenCopyright = { navigateOnce(AppRoute.Copyright) }
                )
                AppRoute.Credits -> LegalScreen(
                    title = "Credits and testers",
                    body = com.arsdportal.data.LegalContent.credits
                )
                AppRoute.Grievance -> LegalScreen(
                    title = "Grievance and contact",
                    body = com.arsdportal.data.LegalContent.grievanceAndContact
                )
                AppRoute.ThirdParties -> LegalScreen(
                    title = "Third-party services",
                    body = com.arsdportal.data.LegalContent.thirdPartyServices
                )
                AppRoute.Accessibility -> LegalScreen(
                    title = "Accessibility statement",
                    body = com.arsdportal.data.LegalContent.accessibilityStatement
                )
                AppRoute.Copyright -> LegalScreen(
                    title = "Copyright and trademark",
                    body = com.arsdportal.data.LegalContent.copyrightAndTrademark
                )
                AppRoute.Terms -> LegalScreen(
                    title = "Terms and Conditions",
                    body = com.arsdportal.data.LegalContent.termsOfUse
                )
                AppRoute.Privacy -> LegalScreen(
                    title = "Privacy Policy",
                    body = com.arsdportal.data.LegalContent.privacyPolicy
                )
                AppRoute.Disclaimer -> LegalScreen(
                    title = "Disclaimer",
                    body = com.arsdportal.data.LegalContent.disclaimerAndPurpose
                )
                AppRoute.AboutUs -> LegalScreen(
                    title = "About Us",
                    body = com.arsdportal.data.LegalContent.aboutUs +
                        "\nVersion " + com.arsdportal.BuildConfig.VERSION_NAME +
                        ", build " + com.arsdportal.BuildConfig.VERSION_CODE + ".\n"
                )
                AppRoute.Permissions -> LegalScreen(
                    title = "Data and permissions",
                    body = com.arsdportal.data.LegalContent.permissionsAndDeletion
                )
                is AppRoute.DocumentViewer -> DocumentViewerScreen(
                    document = route.document,
                    studentSemester = state.snapshot?.profile?.semester.orEmpty(),
                    onDownloadBytes = onDownloadDocumentBytes,
                    onLoadArticle = onLoadArticle,
                    onOpenNestedDocument = openDocumentOnce,
                    onImportSlot = { day, start, end, subject, teacher, room, type ->
                        onUpsertSlot(null, day, start, end, subject, teacher, room, type)
                    },
                    onMessage = onMessage
                )
                is AppRoute.WebPortal -> InAppWebScreen(
                    title = route.title,
                    initialUrl = route.url,
                    portalCookies = portalCookies,
                    authenticatedPortal = route.authenticatedPortal,
                    onOpenDocument = openDocumentOnce,
                    onMessage = onMessage
                )
            }
                }
            }
        }
    }
}

/**
 * The tab icon in the style the theme asks for: filled for a theme with weight, outlined for one
 * with a lighter hand. The label under it is what names the tab either way, so the icon is
 * decoration and never the only thing carrying the meaning.
 */
private fun tabIcon(tab: PrimaryTab, style: IconStyle): androidx.compose.ui.graphics.vector.ImageVector =
    when (tab) {
        PrimaryTab.HOME ->
            if (style == IconStyle.OUTLINED) ArsdIcons.Home else ArsdIcons.Home
        PrimaryTab.ATTENDANCE ->
            if (style == IconStyle.OUTLINED) ArsdIcons.CheckCircle else ArsdIcons.CheckCircle
        PrimaryTab.ACADEMICS ->
            if (style == IconStyle.OUTLINED) ArsdIcons.DateRange else ArsdIcons.DateRange
        PrimaryTab.NOTICES ->
            if (style == IconStyle.OUTLINED) ArsdIcons.Notifications else ArsdIcons.Notifications
        PrimaryTab.PROFILE ->
            if (style == IconStyle.OUTLINED) ArsdIcons.Person else ArsdIcons.Person
    }

@Composable
private fun SideNavRail(
    activeTab: PrimaryTab,
    unreadCount: Int,
    onSelect: (PrimaryTab) -> Unit
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        PrimaryTab.entries.forEach { tab ->
            val selected = tab == activeTab
            val labelRes = when (tab) {
                PrimaryTab.HOME -> R.string.tab_home
                PrimaryTab.ATTENDANCE -> R.string.tab_attendance
                PrimaryTab.ACADEMICS -> R.string.tab_academics
                PrimaryTab.NOTICES -> R.string.tab_notices
                PrimaryTab.PROFILE -> R.string.tab_profile
            }
            val label = stringResource(labelRes)
            val count = if (tab == PrimaryTab.NOTICES) unreadCount else 0
            NavigationRailItem(
                selected = selected,
                onClick = { onSelect(tab) },
                icon = {
                    BadgedBox(
                        badge = {
                            if (count > 0) {
                                Badge(modifier = Modifier.clearAndSetSemantics {}) {
                                    Text(if (count > 9) "9+" else count.toString())
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = tabIcon(tab, LocalArsdTheme.current.iconStyle),
                            // 22dp, not Material's 24: the row icons on the screens above are
                            // 18 to 20dp, and at 24 a rounded glyph reads a full weight heavier
                            // than the list it sits under. The touch target is the bar item's,
                            // still 48dp or more, so nothing gets harder to hit.
                            modifier = Modifier.size(22.dp),
                            contentDescription = if (count > 0) {
                                "$label, $count unread notice${if (count == 1) "" else "s"}"
                            } else null
                        )
                    }
                },
                label = { Text(label, maxLines = 2, softWrap = true) }
            )
        }
    }
}

/**
 * One fixed line under the title that never covers the content. It carries what a student needs
 * to be able to read at any moment: when the information on screen was last fetched from the
 * portal, and whether it is live or saved.
 */
@Composable
private fun SyncStatusRow(
    message: String?,
    fetchedAt: Long,
    freshness: DataFreshness,
    certificateProblem: Boolean
) {
    val liveFormat = remember { java.text.SimpleDateFormat("h:mm a", java.util.Locale.getDefault()) }
    val savedFormat = remember { java.text.SimpleDateFormat("d MMM, h:mm a", java.util.Locale.getDefault()) }
    val savedClock = if (fetchedAt > 0L) savedFormat.format(java.util.Date(fetchedAt)) else ""
    val text = message ?: if (certificateProblem) {
        certificateStatusText(savedClock, hasSavedData = fetchedAt > 0L)
    } else {
        syncStatusText(
            fetchedAt = fetchedAt,
            freshness = freshness,
            liveClock = liveFormat.format(java.util.Date(fetchedAt)),
            savedClock = savedClock
        )
    }
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .semantics { liveRegion = LiveRegionMode.Polite }
    )
}

/**
 * The bar at the bottom of the app: five tabs, each one an icon and its name.
 *
 * It used to hide the names once the text size reached 1.3x, because five words did not fit across
 * a phone and a cut-off word is not a label. Hiding them is not a fix either: a sighted student who
 * turned the text up was left with five pictures and no words, which is the setting a low-vision
 * student is most likely to be using. So the names always show, each one wraps onto a second or a
 * third line instead of being cut, and the bar grows to hold them. Every tab keeps its own selected
 * state and the tab role, so a screen reader still reads "Attendance, tab, selected".
 */
@Composable
internal fun BottomTabBar(
    activeTab: PrimaryTab,
    unreadCount: Int,
    onSelect: (PrimaryTab) -> Unit
) {
    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
        // The label's own scale: capped at 1.2x, and then stepped down if even that will not fit
        // five names across this phone. Measured rather than guessed, on the longest name, so a
        // narrow phone gets a slightly smaller label instead of a word broken in half.
        val labelMeasurer = rememberTextMeasurer()
        val labelStyle = MaterialTheme.typography.labelSmall
        val barFontScale = LocalDensity.current.fontScale
        val longestLabel = stringResource(R.string.tab_attendance)
        val screenWidth = LocalConfiguration.current.screenWidthDp.dp
        val labelScale = with(LocalDensity.current) {
            val width = screenWidth.toPx()
            if (width <= 0f) {
                barFontScale.coerceAtMost(1.2f)
            } else {
                // 4% of headroom: the measurer and the drawn text disagree by about a
                // character at the edge, and a label that fits in theory still wraps on screen.
                val perItem = (width - 4.dp.toPx() - 8.dp.toPx()) / 5f * 0.96f
                val ceiling = barFontScale.coerceAtMost(1.2f)
                var candidate = ceiling
                while (candidate > 0.7f) {
                    val measured = labelMeasurer.measure(
                        text = longestLabel,
                        style = labelStyle,
                        density = Density(this.density, fontScale = candidate),
                        maxLines = 1
                    )
                    if (measured.size.width <= perItem) break
                    candidate -= 0.05f
                }
                candidate.coerceAtLeast(0.7f)
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // The gesture bar and the three-button bar sit under the app on a modern phone, so
                // the tabs are padded clear of them rather than drawn behind them.
                .windowInsetsPadding(WindowInsets.navigationBars)
                .selectableGroup()
                .padding(horizontal = 2.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PrimaryTab.entries.forEach { tab ->
                val selected = activeTab == tab
                val labelRes = when (tab) {
                    PrimaryTab.HOME -> R.string.tab_home
                    PrimaryTab.ATTENDANCE -> R.string.tab_attendance
                    PrimaryTab.ACADEMICS -> R.string.tab_academics
                    PrimaryTab.NOTICES -> R.string.tab_notices
                    PrimaryTab.PROFILE -> R.string.tab_profile
                }
                val label = stringResource(labelRes)
                val count = if (tab == PrimaryTab.NOTICES) unreadCount else 0
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                        .selectable(
                            selected = selected,
                            role = Role.Tab,
                            onClick = { onSelect(tab) }
                        )
                        .semantics(mergeDescendants = true) {
                            if (count > 0) {
                                contentDescription = "$label, $count unread notice${if (count == 1) "" else "s"}"
                            }
                        }
                        .padding(horizontal = 2.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    BadgedBox(
                        badge = {
                            if (count > 0) {
                                Badge(
                                    modifier = Modifier.clearAndSetSemantics {}
                                ) {
                                    Text(if (count > 9) "9+" else count.toString())
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = tabIcon(tab, LocalArsdTheme.current.iconStyle),
                            modifier = Modifier.size(22.dp),
                            contentDescription = null,
                            tint = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    // A navigation label is furniture, not body text: it grows with the text
                    // setting up to about 1.2x and stops there. Above that, five names across a
                    // phone cannot fit, and the only ways to fit them are to break a word in half
                    // ("Attendan/ce") or to abbreviate it - both worse for the low-vision student
                    // this setting exists for than a label that stops growing. The screen above
                    // keeps scaling in full; only this fixed strip is capped.
                    val barDensity = LocalDensity.current
                    CompositionLocalProvider(
                        LocalDensity provides Density(
                            density = barDensity.density,
                            fontScale = labelScale
                        )
                    ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        // The name is never cut. It wraps, and the bar grows with it, which is the
                        // only way five names and a large text setting can both be true.
                        maxLines = 3,
                        softWrap = true,
                        textAlign = TextAlign.Center
                    )
                    }
                }
            }
        }
    }
}
