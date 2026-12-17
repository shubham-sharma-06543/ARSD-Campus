package com.arsdportal.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arsdportal.AcademicsTab
import com.arsdportal.AppRoute
import com.arsdportal.AppUiState
import com.arsdportal.PdfExportOutcome
import com.arsdportal.PrimaryTab
import com.arsdportal.R
import com.arsdportal.data.ActivationGuard
import com.arsdportal.data.ArticleDetail
import com.arsdportal.data.CollegeNotice
import com.arsdportal.data.DataFreshness
import com.arsdportal.data.InAppDocument
import com.arsdportal.data.backgroundStatusText
import com.arsdportal.data.certificateStatusText
import com.arsdportal.data.syncStatusText
import com.arsdportal.ui.academics.AcademicsScreen
import com.arsdportal.ui.attendance.AttendanceListScreen
import com.arsdportal.ui.attendance.SubjectDetailScreen
import com.arsdportal.ui.components.SubtleDivider
import com.arsdportal.ui.components.TappableIconButton
import com.arsdportal.ui.theme.LocalSemanticColors
import com.arsdportal.ui.theme.isWideLayout
import com.arsdportal.ui.home.CampusPicturesScreen
import com.arsdportal.ui.home.HomeScreen
import com.arsdportal.ui.profile.AboutScreen
import com.arsdportal.ui.profile.AcademicCalendarScreen
import com.arsdportal.ui.profile.CampusLinksScreen
import com.arsdportal.ui.profile.HelpDeskScreen
import com.arsdportal.ui.profile.ProfileScreen
import com.arsdportal.ui.profile.ScholarshipsScreen
import com.arsdportal.ui.profile.SettingsScreen
import com.arsdportal.ui.profile.SocietiesScreen
import com.arsdportal.ui.viewer.DocumentViewerScreen
import com.arsdportal.ui.viewer.InAppWebScreen
import kotlinx.coroutines.launch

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
    onUndoDeleteSlot: () -> Unit = {},
    onImportTimetable: (String) -> Boolean,
    onRefreshExams: () -> Unit,
    onRefreshDeptTimetables: () -> Unit,
    onRefreshCalendar: () -> Unit,
    onRefreshEvents: () -> Unit = {},
    onRefreshHelpDesk: () -> Unit,
    onRefreshScholarships: () -> Unit,
    onSetThemeMode: (com.arsdportal.data.ThemeMode) -> Unit,
    onSetHighContrast: (Boolean) -> Unit,
    onSetBiometricLock: (Boolean) -> Unit,
    onSetRememberIdentity: (Boolean) -> Unit = {},
    onSetUpdateAlerts: (Boolean) -> Unit = {},
    onSetRecordSyncMinutes: (Int) -> Unit = {},
    onSetRecordNotifications: (Boolean) -> Unit = {},
    onSetTextScale: (Float) -> Unit = {},
    onSetReduceMotion: (Boolean) -> Unit = {},
    onSetAccent: (com.arsdportal.data.AccentPalette) -> Unit = {},
    onSetAmoledBlack: (Boolean) -> Unit = {},
    onSetDynamicColour: (Boolean) -> Unit = {},
    /** How much the offline documents take, for the row that offers to clear them. */
    onReadDocumentCache: suspend () -> Long = { 0L },
    onSetAlerts: (Boolean) -> Unit,
    onSetExamReminders: (Boolean) -> Unit,
    onSetTargetPercent: (Int) -> Unit,
    onClearPublicCache: () -> Unit,
    onExportPdf: suspend () -> PdfExportOutcome,
    onSignOut: () -> Unit,
    onMessage: (String) -> Unit,
    onClearMessage: () -> Unit,
    onRefreshSyllabi: () -> Unit = {},
    // The Study tab: the notes and past papers the view model already fetches, wired to the screen
    // that was written for them and never composed.
    onSearchNotes: (String) -> Unit = {},
    /** Study, opened on a named paper: the one action that jumps from You to a half of Academics. */
    onOpenStudyForSubject: (String) -> Unit = {},
    onRefreshQBank: () -> Unit = {},
    onOpenStudyNote: (com.arsdportal.data.StudyNoteItem) -> Unit = {},
    onOpenQBankPaper: (com.arsdportal.data.QuestionPaperItem) -> Unit = {},
    onRefreshSocieties: () -> Unit = {},
    onSignInAgain: () -> Unit = {},
    onOpenCampusLinks: () -> Unit = {},
    onRefreshDepartments: () -> Unit = {},
    onOpenWebPortal: (String, String, Boolean) -> Unit = { _, _, _ -> },
    portalCookies: String = "",
    onCheckForUpdates: () -> Unit = {},
    onOpenUpdateDialog: () -> Unit = {},
    onDismissUpdateBanner: () -> Unit = {}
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
    // You's two halves are chosen in the bottom bar, so the choice lives here, above both the bar
    // and the screen that draws the half. The halves are not back-stack entries: switching between
    // them pushes nothing, and back from You goes Home like every other tab root.
    var youHalf by rememberSaveable { mutableStateOf(0) }
    // The Study half and the Papers half were rememberSaveable inside their own composables, which
    // are disposed when a document or a paper opens over them - so back from a document landed on
    // the other half. They live here now, the way Attendance's scroll and sort do.
    var studySection by rememberSaveable { mutableStateOf("notes") }
    var papersByFaculty by rememberSaveable { mutableStateOf(false) }
    // Which section of Updates is open. A first visit lands on the first section the tab offers,
    // which is the app's own posts; a student who moved to another section starts where they left
    // it, because the choice is kept beside the tab rather than reset every time the app opens.
    val appContext = LocalContext.current
    var noticesSection by rememberSaveable {
        mutableStateOf(com.arsdportal.ui.feed.UpdatesSectionChoice.startingIndex(appContext))
    }
    // The web portal owns the back step while it has history; the shell owns everything else.
    val webBackStep = remember { mutableStateOf<(() -> Boolean)?>(null) }
    // The Attendance list's sort and scroll position live here, above the screens, because a
    // subject opens as its own screen: the list is disposed while it is open, and without this
    // it came back sorted from the start and scrolled to the top.
    val attendanceListState = rememberLazyListState()
    // Re-tapping the tab that is already open returns that screen's list to the top. The four
    // screens that keep their list state inside themselves are rebuilt through this counter, which
    // is the one thing that resets it; Attendance's list state is hoisted here instead, so it is
    // scrolled directly. The route does not change, so nothing else on the screen moves.
    var reselectTick by remember { mutableStateOf(0) }
    val reselectScope = rememberCoroutineScope()
    val openTab = state.currentRoute.parentTab
    val selectTabOnce: (PrimaryTab) -> Unit = { tab ->
        // The tab is the key: a different tab straight after another is allowed.
        if (activation.allow(key = "tab:" + tab.name)) {
            if (tab == openTab) {
                // The same tab: the screen stays, and its list goes back to the top.
                if (tab == PrimaryTab.ATTENDANCE) {
                    reselectScope.launch { attendanceListState.scrollToItem(0) }
                } else {
                    reselectTick++
                }
            }
            if (tab == PrimaryTab.PROFILE) {
                // Opening You starts on Student Profile. Back out of You goes Home like every
                // other tab root, so there is no tab to remember.
                youHalf = 0
            }
            onSelectPrimaryTab(tab)
        }
    }
    // Which section of Updates a "View all" asked for. It is used once, then dropped, so opening
    // the tab by hand lands on its own default rather than on the last thing a card asked for.
    var requestedUpdatesSection by rememberSaveable { mutableStateOf<String?>(null) }
    // The same idea as requestedUpdatesSection: a tile that names one half of a tab asks for that
    // half, and the request is honoured once.
    var requestedStudySection by rememberSaveable { mutableStateOf<String?>(null) }
    val selectAcademicsTabOnce: (AcademicsTab) -> Unit = { tab ->
        if (activation.allow(key = "academics:" + tab.name)) onSelectAcademicsTab(tab)
    }
    // A paper's own action: Study, on the notes half, with the paper in the search field the tab
    // already has. The search field takes a query, so this needs nothing new.
    //
    // The tab change is one call, and it keeps the page he came from under the tab, so back from
    // Study returns him to You. Before this it was a tab select followed by a sub-tab select, and
    // the tab select threw the return path away: back from a paper's Study went Home.
    val openStudyForPaper: (String) -> Unit = { paperName ->
        if (activation.allow(key = "study:" + paperName)) {
            studySection = "notes"
            onOpenStudyForSubject(paperName)
        }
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

    // Two panes from 600dp up. Below that the app is the one column it has always been.
    val wide = isWideLayout()
    val route = state.currentRoute
    // Back, in one place, so the system gesture and the toolbar arrow cannot drift apart: a detail
    // screen returns to whatever opened it, a tab other than Home returns to Home, and Home is the
    // only screen where back leaves the app.
    //
    // The two rules below - what the screen offers, and what back does - are the only two questions
    // a screen has to answer about navigation, and NavGraph answers both for every route. This
    // screen no longer decides either: it draws what it is told and calls the one back function.
    //
    // While You is open the bottom bar draws You's two halves instead of the five primary tabs:
    // the same bar with different contents, not a second navigation. The halves are not back-stack
    // entries, so switching between them never pushes a screen and back never lands on the other
    // half.
    val inYou = route == AppRoute.Profile
    val backAffordance = NavGraph.backAffordance(route)
    // One back function, called by the gesture and by the top bar's arrow, so the two cannot
    // disagree. A page inside the web portal is stepped back first; when there is no page left, the
    // route is popped, and a tab root goes Home. The arrow drawn wherever the bar is not can never
    // be a tap that does nothing.
    val goBackOnce: () -> Unit = {
        if (webBackStep.value?.invoke() != true) onNavigateBack()
    }
    BackHandler(enabled = NavGraph.canGoBack(state.backStack)) { goBackOnce() }
    val activeTab = route.parentTab
    // A tab root is one of the five tabs, and the five tabs are drawn at a root and nowhere else.
    // Everything else - a paper, a record group, a document, a web page, the settings - is content:
    // the bar is not there, because a bar under content offers tabs that leave it. This is the rule
    // he stated, and NavGraph decides it once for every screen rather than by each screen.
    val showsBottomBar = NavGraph.showsBottomBar(route)
    // A subject is a full-screen detail: no bottom bar under it, its own name in the bar, and a
    // way back that says "Back" instead of an arrow that only a sighted reader can follow.
    val subjectPaper = (route as? AppRoute.SubjectDetail)?.let { detail ->
        state.snapshot?.attendanceById?.get(detail.paperId)
    }
    val barTitle = subjectPaper?.paperName ?: route.title

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    title = {
                        Text(
                            text = barTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() }
                        )
                    },
                    navigationIcon = {
                        // A Back that does nothing is worse than no Back, so the arrow is drawn
                        // wherever the five tabs are not, and it always has a destination: the
                        // route under this one, or Home.
                        when (backAffordance) {
                            BackAffordance.LABELLED_BACK -> TextButton(onClick = goBackOnce) {
                                Text("Back")
                            }
                            BackAffordance.ARROW -> TappableIconButton(onClick = goBackOnce) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Navigate back"
                                )
                            }
                            BackAffordance.NONE -> Unit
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
            // Hidden while a subject is open: the subject is the whole screen, and a bar under it
            // would offer tabs that leave it. Hidden on a wide screen as well, where the same five
            // destinations are drawn down the side: a bar along the bottom of a tablet costs the
            // height that two panes need, and the side rail is where a finger already is on a
            // device held in two hands.
            if (!wide && showsBottomBar) {
                if (inYou) {
                    YouTabBar(
                        activeHalf = youHalf,
                        onSelect = { half ->
                            if (activation.allow(key = "you:" + half)) youHalf = half
                        }
                    )
                } else {
                    BottomTabBar(
                        activeTab = activeTab,
                        // Hidden while Updates is open: a count over the list the student is
                        // reading contradicts the screen. When a notice is marked read does not
                        // change.
                        unreadCount = if (activeTab == PrimaryTab.NOTICES) 0 else state.newNoticeIds.size,
                        onSelect = selectTabOnce
                    )
                }
            }
        },
    ) { innerPadding ->
        Row(
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (wide && NavGraph.isTabRoot(route)) {
                SideTabRail(
                    activeTab = activeTab,
                    unreadCount = if (activeTab == PrimaryTab.NOTICES) 0 else state.newNoticeIds.size,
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
                }
        ) {
            // A tablet hands every card the whole screen: on an 800dp display a card ran 768dp
            // wide and a line of text stretched the full width of the glass. The content column
            // is capped here, once, rather than in each screen, and centred so the cap does not
            // leave the app pinned to the left edge.
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    // A phone column keeps the 600dp cap it has always had. A wide window gets the
                    // room it has, up to the width where a card starts to read as a wall; the two
                    // panes share it between them.
                    .widthIn(max = if (wide) 1280.dp else 600.dp)
                    .fillMaxWidth()
            ) {
                // One screen is composed at a time: a crossfade would draw the outgoing and incoming
                // screens together, so a tap or focus landing in that window would hit the screen
                // on its way out, and both screens would read as one. ScreenMotionHost keeps that
                // promise and still moves: the new screen arrives from the side of the tab it is, or
                // rises into place when it is a screen opened from one, and the old one is never
                // drawn at all. With reduce motion on it is a plain swap on the first frame.
                //
                // A re-tap on the tab that is already open changes reselectTick, which rebuilds the
                // screen the student is looking at. Those screens keep their list state inside
                // themselves, so a rebuild is what puts the list back at the top; nothing outside
                // the screen moves, because the route has not changed and the motion is keyed on it.
                ScreenMotionHost(
                    route = route,
                    backStackDepth = state.backStack.size,
                    modifier = Modifier.fillMaxWidth()
                ) {
                key(reselectTick) {
                    when (route) {
                        AppRoute.Home -> HomeScreen(
                            state = state,
                            onRefresh = onRefreshPortal,
                            onSelectTab = selectTabOnce,
                            onOpenUpdates = { section ->
                                requestedUpdatesSection = section
                                selectTabOnce(PrimaryTab.NOTICES)
                            },
                            onOpenAcademicsTab = { tab ->
                                // One tap that moves tab and sub-tab is one screen change, not two.
                                if (activation.allow()) {
                                    onSelectPrimaryTab(PrimaryTab.ACADEMICS)
                                    onSelectAcademicsTab(tab)
                                }
                            },
                            onOpenStudySyllabus = {
                                if (activation.allow()) {
                                    requestedStudySection = "syllabus"
                                    onSelectPrimaryTab(PrimaryTab.ACADEMICS)
                                    onSelectAcademicsTab(AcademicsTab.STUDY)
                                }
                            },
                            onOpenDocument = openDocumentOnce,
                            onSignInAgain = onSignInAgain,
                            onDownloadBytes = onDownloadDocumentBytes,
                            onOpenNotice = openNoticeOnce,
                            onOpenUpdateDialog = onOpenUpdateDialog,
                            onDismissUpdateBanner = onDismissUpdateBanner,
                            onRefreshEvents = onRefreshEvents,
                            // The college's own page for the event, in the app's viewer: the same
                            // viewer every other college page opens in, and not a signed-in one.
                            onOpenEvent = { title, url -> onOpenWebPortal(title, url, false) }
                        )
                        AppRoute.Attendance -> AttendanceListScreen(
                            state = state,
                            onRefresh = onRefreshPortal,
                            onSelectPaper = { paper -> navigateOnce(AppRoute.SubjectDetail(paper.id)) },
                            onSignInAgain = onSignInAgain,
                            listState = attendanceListState
                        )
                        // No study callbacks: the Attendance flow has no Notes, PYQs or Syllabus
                        // links in it any more. They live in their own tab.
                        is AppRoute.SubjectDetail -> if (wide) {
                            // The list and the subject it opened, side by side: choosing a row
                            // still pushes the same route, so back still returns to the list, and
                            // the list keeps the same scroll position it owns above this point.
                            // Nothing is fetched twice: both panes read the one snapshot.
                            Row(modifier = Modifier.fillMaxSize()) {
                                Box(
                                    Modifier
                                        .weight(0.42f)
                                        .fillMaxHeight()
                                ) {
                                    AttendanceListScreen(
                                        state = state,
                                        onRefresh = onRefreshPortal,
                                        onSelectPaper = { paper ->
                                            navigateOnce(AppRoute.SubjectDetail(paper.id))
                                        },
                                        onSignInAgain = onSignInAgain,
                                        listState = attendanceListState,
                                        selectedPaperId = route.paperId
                                    )
                                }
                                Box(
                                    Modifier
                                        .fillMaxHeight()
                                        .width(1.dp)
                                        .background(LocalSemanticColors.current.hairline)
                                )
                                Box(
                                    Modifier
                                        .weight(0.58f)
                                        .fillMaxHeight()
                                ) {
                                    SubjectDetailScreen(
                                        paperId = route.paperId,
                                        state = state,
                                        onRefresh = onRefreshPortal
                                    )
                                }
                            }
                        } else {
                            SubjectDetailScreen(
                                paperId = route.paperId,
                                state = state,
                                onRefresh = onRefreshPortal
                            )
                        }
                        is AppRoute.Academics -> AcademicsScreen(
                            state = state,
                            onSelectSubTab = selectAcademicsTabOnce,
                            studySection = studySection,
                            onSelectStudySection = { studySection = it },
                            onUpsertSlot = onUpsertSlot,
                            onDeleteSlot = onDeleteSlot,
                            onUndoDeleteSlot = onUndoDeleteSlot,
                            onImportTimetable = onImportTimetable,
                            onRefreshPortal = onRefreshPortal,
                            onRefreshExams = onRefreshExams,
                            onRefreshDeptTimetables = onRefreshDeptTimetables,
                            onOpenDocument = openDocumentOnce,
                            onMessage = onMessage,
                            onRefreshSyllabi = onRefreshSyllabi,
                            studyStartSection = requestedStudySection,
                            onStudySectionConsumed = { requestedStudySection = null },
                            onSearchNotes = onSearchNotes,
                            onRefreshQBank = onRefreshQBank,
                            onOpenStudyNote = onOpenStudyNote,
                            onOpenQBankPaper = onOpenQBankPaper,
                            onOpenWebPortal = onOpenWebPortal,
                            onSignInAgain = onSignInAgain,
                            wide = wide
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
                            onSectionConsumed = { requestedUpdatesSection = null },
                            sectionIndex = noticesSection,
                            onSelectSection = { noticesSection = it }
                        )
                        AppRoute.Profile -> ProfileScreen(
                            state = state,
                            onOpenSettings = { navigateOnce(AppRoute.Settings) },
                            onOpenCampusHub = { navigateOnce(AppRoute.CampusHub) },
                            onOpenRecordSection = { navigateOnce(AppRoute.RecordDetails) },
                            onOpenConnect = { navigateOnce(AppRoute.Connect) },
                            onOpenActions = { navigateOnce(AppRoute.YourActions) },
                            papersByFaculty = papersByFaculty,
                            onSelectPapersView = { papersByFaculty = it },
                            onOpenStudyForPaper = { paper ->
                                openStudyForPaper(paper.paperName.ifBlank { paper.paperCode })
                            },
                            onOpenAbout = { navigateOnce(AppRoute.About) },
                            onOpenLegal = { navigateOnce(AppRoute.Legal) },
                            onOpenCalendar = { navigateOnce(AppRoute.AcademicCalendar) },
                            onExportPdf = onExportPdf,
                            onSignOut = onSignOut,
                            onMessage = onMessage,
                            onRefresh = onRefreshPortal,
                            onCheckForUpdates = onCheckForUpdates,
                            onOpenUpdateDialog = onOpenUpdateDialog,
                            half = youHalf,
                            wide = wide
                        )
                        AppRoute.CampusHub -> com.arsdportal.ui.profile.CampusHubScreen(
                            onOpenCampusLinks = { navigateOnce(AppRoute.CampusLinks) },
                            onOpenHelpDesk = { navigateOnce(AppRoute.HelpDesk) },
                            onOpenScholarships = { navigateOnce(AppRoute.Scholarships) },
                            onOpenSocieties = { navigateOnce(AppRoute.Societies) },
                            onOpenCampusPictures = { navigateOnce(AppRoute.CampusPictures) }
                        )
                        AppRoute.RecordDetails -> com.arsdportal.ui.profile.RecordDetailsScreen(
                            state = state,
                            onMessage = onMessage
                        )
                        AppRoute.Connect -> com.arsdportal.ui.profile.ConnectScreen()
                        AppRoute.YourActions -> com.arsdportal.ui.profile.YourActionsScreen(
                            state = state,
                            onOpenWebPortal = onOpenWebPortal
                        )
                        AppRoute.Settings -> SettingsScreen(
                            state = state,
                            onSetThemeMode = onSetThemeMode,
                            onSetHighContrast = onSetHighContrast,
                            onSetBiometricLock = onSetBiometricLock,
                            onSetAlerts = onSetAlerts,
                            onSetExamReminders = onSetExamReminders,
                            onSetTargetPercent = onSetTargetPercent,
                            onSetRememberIdentity = onSetRememberIdentity,
                            onSetUpdateAlerts = onSetUpdateAlerts,
                            onSetRecordSyncMinutes = onSetRecordSyncMinutes,
                            onSetRecordNotifications = onSetRecordNotifications,
                            onSetTextScale = onSetTextScale,
                            onSetReduceMotion = onSetReduceMotion,
                            onSetAccent = onSetAccent,
                            onSetAmoledBlack = onSetAmoledBlack,
                            onSetDynamicColour = onSetDynamicColour,
                            onReadDocumentCache = onReadDocumentCache,
                            onRefreshNow = onRefreshPortal,
                            onClearPublicCache = onClearPublicCache,
                            onSignInAgain = onSignInAgain,
                            wide = wide
                        )
                        AppRoute.CampusPictures -> CampusPicturesScreen(
                            onDownloadBytes = onDownloadDocumentBytes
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
                            onOpenAboutUs = { navigateOnce(AppRoute.AboutUs) }
                        )
                        AppRoute.Legal -> com.arsdportal.ui.profile.LegalIndexScreen(
                            onOpen = { policy -> navigateOnce(policy) }
                        )
                        // One branch for every page on the Legal and policies list, drawn from
                        // its entry there. A page added to that list needs nothing here.
                        is AppRoute.LegalPage -> com.arsdportal.ui.profile.LegalPageScreen(route)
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
                            onMessage = onMessage,
                            onBackStep = { step -> webBackStep.value = step }
                        )
                    }
                }
                }
            }
        }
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
    val labels = PrimaryTab.entries.map { tab ->
        stringResource(
            when (tab) {
                PrimaryTab.HOME -> R.string.tab_home
                PrimaryTab.ATTENDANCE -> R.string.tab_attendance
                PrimaryTab.ACADEMICS -> R.string.tab_academics
                PrimaryTab.NOTICES -> R.string.tab_notices
                PrimaryTab.PROFILE -> R.string.tab_profile
            }
        )
    }
    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                // The gesture bar and the three-button bar sit under the app on a modern phone, so
                // the tabs are padded clear of them rather than drawn behind them.
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            val density = LocalDensity.current
            val measurer = rememberTextMeasurer()
            val baseStyle = MaterialTheme.typography.labelSmall.copy(
                fontSize = BASE_LABEL_SP.sp,
                letterSpacing = 0.sp
            )
            // What one tab gets: the row's own padding and the four gaps come off the width first.
            val barWidth = maxWidth
            val slot = (barWidth - ROW_PADDING * 2 - GAP * 4) / 5
            val usable = slot - ITEM_PADDING * 2
            // Whether the five names fit on one line each, measured rather than assumed: the text
            // setting is the student's, so "does it fit" is a question about their phone and their
            // setting, not a constant.
            val widest = labels.maxOf { measurer.measure(it, style = baseStyle, maxLines = 1).size.width }
            val allFiveFit = with(density) { widest.toDp() } <= usable
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup()
                    .padding(horizontal = ROW_PADDING, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(GAP),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PrimaryTab.entries.forEachIndexed { index, tab ->
                    val selected = activeTab == tab
                    // Above the point where five names stop fitting, only the open tab is named.
                    // Five words at a large text setting cannot share a phone's width, and a word
                    // broken in half ("Atten / dance") is worse than a name the student can find
                    // again from the mark and the spoken label.
                    val showLabel = allFiveFit || selected
                    TabBarItem(
                        label = labels[index],
                        icon = when (tab) {
                            PrimaryTab.HOME -> Icons.Filled.Home
                            PrimaryTab.ATTENDANCE -> Icons.Filled.CheckCircle
                            PrimaryTab.ACADEMICS -> Icons.AutoMirrored.Filled.MenuBook
                            PrimaryTab.NOTICES -> Icons.Filled.Notifications
                            PrimaryTab.PROFILE -> Icons.Filled.Person
                        },
                        selected = selected,
                        unreadCount = if (tab == PrimaryTab.NOTICES) unreadCount else 0,
                        showLabel = showLabel,
                        labelFontSize = if (showLabel) {
                            // A name is allowed the whole bar when its neighbours draw none: the
                            // slot it sits over is not the room it has.
                            labelSizeFor(
                                labels[index], baseStyle, measurer,
                                if (allFiveFit) usable else barWidth - ROW_PADDING * 2,
                                density
                            )
                        } else {
                            BASE_LABEL_SP.sp
                        },
                        onClick = { onSelect(tab) }
                    )
                }
            }
        }
    }
}

/** The name's size at a normal text setting, before the phone and the setting are taken into account. */
private const val BASE_LABEL_SP = 10f

/**
 * The smallest a selected name may be drawn. It is the normal-size label, so a student who raised
 * their text setting never ends up reading a name smaller than the one at 1x.
 */
private const val MIN_LABEL_SP = 10f

private val ROW_PADDING = 2.dp
private val GAP = 2.dp
private val ITEM_PADDING = 2.dp

/**
 * The size the name is drawn at: the base size when it fits, and a smaller one when it does not.
 *
 * Only the open tab's name is ever shrunk, and only as far as [MIN_LABEL_SP]. The name is never
 * wrapped and never ellipsised: a truncated name is not a name, and the tab is the one place a
 * student looks to know where they are.
 */
private fun labelSizeFor(
    label: String,
    style: TextStyle,
    measurer: TextMeasurer,
    available: Dp,
    density: Density
): TextUnit {
    val width = with(density) { measurer.measure(label, style = style, maxLines = 1).size.width.toDp() }
    if (width <= available || width.value == 0f) return style.fontSize
    val scaled = style.fontSize.value * (available.value / width.value)
    return scaled.coerceAtLeast(MIN_LABEL_SP).sp
}

/**
 * The five destinations down the side of a wide screen.
 *
 * It is the same navigation as the bottom bar, not a second one: the same five tabs in the same
 * order, the same words from the same strings, the same icon for each, the same unread count on
 * Notifications, the same selectable group with the tab role and the selected state, and the same
 * second signal under the name so the open tab is not carried by colour alone. What changes is
 * where it sits: down the side it costs no height, which is the thing a two-pane layout is short
 * of, and it stays put while the pane beside it scrolls.
 *
 * You's two halves are not offered here. On a wide screen both halves are shown at once, so there
 * is no choice between them to put in a bar.
 */
@Composable
internal fun SideTabRail(
    activeTab: PrimaryTab,
    unreadCount: Int,
    onSelect: (PrimaryTab) -> Unit
) {
    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .width(96.dp)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .selectableGroup()
                .padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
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
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .selectable(
                            selected = selected,
                            role = Role.Tab,
                            onClick = { onSelect(tab) }
                        )
                        .padding(horizontal = 2.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(contentAlignment = Alignment.TopEnd) {
                        Icon(
                            imageVector = when (tab) {
                                PrimaryTab.HOME -> Icons.Filled.Home
                                PrimaryTab.ATTENDANCE -> Icons.Filled.CheckCircle
                                PrimaryTab.ACADEMICS -> Icons.AutoMirrored.Filled.MenuBook
                                PrimaryTab.NOTICES -> Icons.Filled.Notifications
                                PrimaryTab.PROFILE -> Icons.Filled.Person
                            },
                            contentDescription = null,
                            tint = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        if (count > 0) {
                            val unreadText = pluralStringResource(R.plurals.unread_notices, count, count)
                            Badge(
                                modifier = Modifier.semantics { contentDescription = unreadText }
                            ) {
                                Text(if (count > 9) "9+" else count.toString())
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            letterSpacing = 0.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                        ),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 3,
                        softWrap = true,
                        textAlign = TextAlign.Center
                    )
                    Box(
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .width(20.dp)
                            .height(3.dp)
                            .clip(MaterialTheme.shapes.extraSmall)
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary
                                else Color.Transparent
                            )
                    )
                }
            }
        }
    }
}

/**
 * You's two halves, drawn in the same bar the five tabs use.
 *
 * While You is open the bar changes contents rather than a second navigation appearing: same height,
 * same item treatment, same selected state, so it reads as the same bar with different contents.
 * The halves are not back-stack entries - switching between them pushes nothing, and back from You
 * goes Home, the same rule the other four tabs follow.
 */
@Composable
internal fun YouTabBar(
    activeHalf: Int,
    onSelect: (Int) -> Unit
) {
    // The half's name comes from the string file, so the bar and any other place that names it
    // cannot drift apart. It used to be typed here while an unread string said "Papers & faculty".
    val papersLabel = stringResource(R.string.you_papers_title)
    val halves = listOf(
        Triple("Student Profile", Icons.Filled.Person, 0),
        Triple(papersLabel, Icons.AutoMirrored.Filled.MenuBook, 1)
    )
    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            // The sentence that used to sit here told the student, in words, that You had two tabs
            // and that Back left them. The bar already says both: two items with the tab role, and
            // an arrow in the top bar. A line explaining the bar was clutter in the one place the
            // screen has no room to spare.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup()
                    .padding(horizontal = 2.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                halves.forEach { (label, icon, index) ->
                    TabBarItem(
                        label = label,
                        icon = icon,
                        selected = activeHalf == index,
                        onClick = { onSelect(index) }
                    )
                }
            }
        }
    }
}

/**
 * One item in the bottom bar: a mark, its name, and the same selected state for every bar.
 *
 * The five tabs and You's two halves are the same bar with different contents, so they are drawn by
 * one function. They were two copies of this drawing, and a change to one - the size of the name,
 * the mark under it - would have left the other behind without anything to catch it.
 */
@Composable
private fun RowScope.TabBarItem(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    unreadCount: Int = 0,
    showLabel: Boolean = true,
    labelFontSize: TextUnit = BASE_LABEL_SP.sp
) {
    val labelStyle = MaterialTheme.typography.labelSmall.copy(
        fontSize = labelFontSize,
        letterSpacing = 0.sp,
        // Colour is not the only signal: the selected name is bold as well.
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
    )
    // One line of the name, reserved by every tab whether it draws a name or not. That is what
    // keeps the five marks on one line: a tab with a name and a tab without it must not push each
    // other up or down.
    val lineHeight: Dp = with(LocalDensity.current) { (labelStyle.fontSize * 1.3f).toDp() }
    Column(
        modifier = Modifier
            .weight(1f)
            .heightIn(min = 56.dp)
            .selectable(
                selected = selected,
                role = Role.Tab,
                onClick = onClick
            )
            // A tab drawn without its name still has to be read out as that tab, so the name goes
            // on the item's own semantics when it is not on the screen.
            .then(if (showLabel) Modifier else Modifier.semantics { contentDescription = label })
            .padding(horizontal = ITEM_PADDING, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            if (unreadCount > 0) {
                // Read before the modifier: a resource lookup is composable, and the lambda inside
                // semantics { } is not.
                val unreadText = pluralStringResource(R.plurals.unread_notices, unreadCount, unreadCount)
                Badge(
                    modifier = Modifier.semantics { contentDescription = unreadText }
                ) {
                    Text(if (unreadCount > 9) "9+" else unreadCount.toString())
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .height(lineHeight)
                // Measured with no width limit and then centred on its own tab: at a large text
                // setting the four neighbouring tabs draw no name, so the space beside this one is
                // empty and the name is allowed to sit across it instead of being cut at the
                // edge of a fifth of the bar.
                .wrapContentWidth(Alignment.CenterHorizontally, unbounded = true),
            contentAlignment = Alignment.Center
        ) {
            if (showLabel) {
                Text(
                    text = label,
                    style = labelStyle,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    // One line, whole. It is measured before it is drawn (labelSizeFor), so the
                    // size it is drawn at is a size it fits at; there is nothing left to wrap or
                    // to cut.
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.Center
                )
            }
        }
        // A second signal beside the tint and the weight: a bar under the selected tab, so colour is
        // never the only thing that says which tab is open.
        Box(
            modifier = Modifier
                .padding(top = 4.dp)
                .width(20.dp)
                .height(3.dp)
                .clip(MaterialTheme.shapes.extraSmall)
                .background(
                    if (selected) MaterialTheme.colorScheme.primary
                    else Color.Transparent
                )
        )
    }
}
