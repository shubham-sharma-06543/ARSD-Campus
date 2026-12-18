package com.arsdportal.renderpass

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.arsdportal.AcademicsTab
import com.arsdportal.AppUiState
import com.arsdportal.PdfExportOutcome
import com.arsdportal.PrimaryTab
import com.arsdportal.data.ClassSlot
import com.arsdportal.data.CollegeFeed
import com.arsdportal.data.CollegeNotice
import com.arsdportal.data.DataFreshness
import com.arsdportal.data.ExamEntry
import com.arsdportal.data.ExamResult
import com.arsdportal.data.FeedChannel
import com.arsdportal.data.FeedMedia
import com.arsdportal.data.FeedMediaKind
import com.arsdportal.data.FeedPost
import com.arsdportal.data.NoticeCategory
import com.arsdportal.data.PaperAttendance
import com.arsdportal.data.Profile
import com.arsdportal.data.Snapshot
import com.arsdportal.data.ThemeFamily
import com.arsdportal.data.ThemeMode
import com.arsdportal.ui.academics.AcademicsScreen
import com.arsdportal.ui.academics.ExamsTab
import com.arsdportal.ui.academics.ResultsScreen
import com.arsdportal.ui.academics.TimetableTab
import com.arsdportal.ui.attendance.AttendanceListScreen
import com.arsdportal.ui.feed.ChannelTab
import com.arsdportal.ui.feed.FeedPostDialog
import com.arsdportal.ui.feed.NoticesWithChannel
import com.arsdportal.ui.home.HomeScreen
import com.arsdportal.ui.profile.ProfileScreen
import com.arsdportal.ui.profile.AboutScreen
import com.arsdportal.ui.profile.SettingsScreen
import com.arsdportal.ui.profile.CampusLinksScreen
import com.arsdportal.data.PortalLink
import com.arsdportal.data.StudyNoteItem
import com.arsdportal.data.QuestionPaperItem
import com.arsdportal.data.SyllabusItem
import com.arsdportal.ui.academics.StudyAndPyqTab
import com.arsdportal.ui.academics.SyllabusTab
import com.arsdportal.ui.profile.AdmissionsScreen
import com.arsdportal.ui.profile.ResearchScreen
import com.arsdportal.ui.profile.FacilitiesScreen
import com.arsdportal.ui.profile.LibraryScreen
import com.arsdportal.ui.profile.CommitteesScreen
import com.arsdportal.ui.profile.WellbeingScreen
import com.arsdportal.ui.navigation.BottomTabBar
import com.arsdportal.ui.theme.ArsdCampusTheme
import com.arsdportal.ui.theme.ArsdIcons
import com.arsdportal.ui.theme.ThemeGalleryScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.Shadows
import org.robolectric.shadows.ShadowDialog
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * The design renders, drawn straight from the activity's view tree.
 *
 * Compose's own test rule never reports itself idle on this machine, so nothing can be captured
 * through it. This class instead starts a real activity, lets the main looper run the frames, and
 * draws the decor view into a bitmap. Same pixels, none of the idling machinery.
 *
 * The data is invented for the picture: it is not the college's and it is not a student's.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h873dp-xxhdpi")
class RenderDirect {

    private fun now(): Long = System.currentTimeMillis()

    private fun millisOf(text: String): Long {
        val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US)
        format.timeZone = TimeZone.getTimeZone("Asia/Kolkata")
        return format.parse(text)?.time ?: 0L
    }

    private fun outDir(): File =
        File("build/reports/tests/testDebugUnitTest/renders").apply { mkdirs() }

    private fun save(name: String, bitmap: Bitmap) {
        val file = File(outDir(), "$name.png")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("RENDER-OK|$name|${bitmap.width}x${bitmap.height}|${file.length()}")
    }

    private fun pump(millis: Long) {
        val looper = Shadows.shadowOf(Looper.getMainLooper())
        looper.idle()
        looper.idleFor(java.time.Duration.ofMillis(millis))
        looper.idle()
    }

    private fun drawView(name: String, width: Int, height: Int, draw: (Canvas) -> Unit) {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.WHITE)
        draw(Canvas(bitmap))
        save(name, bitmap)
    }

    /**
     * Draw one screen.
     *
     * [heightFactor] lays the screen out on a frame that many times taller than a phone and draws
     * all of it in one image. It is not a scrolled viewport - the bottom bar sits at the bottom of
     * the tall image, not partway down - but it is the only way this harness can show what is
     * below the fold, and for a screen made of cards and lists that is where the wrapping and the
     * clipping either hold up or do not. A picture from it is honest about that: the frame is
     * tall, and the report says so.
     */
    private fun render(
        name: String,
        theme: ThemeMode = ThemeMode.LIGHT,
        fontScale: Float = 1f,
        family: ThemeFamily = ThemeFamily.DEFAULT,
        heightFactor: Float = 1f,
        content: @Composable () -> Unit
    ) {
        // The app's own rule, mirrored here so the picture cannot flatter the layout: above 1.3
        // the bar shows icons only, and each icon carries its tab name.
        try {
            val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
            activity.setContent {
                val base = androidx.compose.ui.platform.LocalDensity.current
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalDensity provides
                        androidx.compose.ui.unit.Density(base.density, fontScale = fontScale)
                ) {
                    ArsdCampusTheme(themeMode = theme, family = family) { content() }
                }
            }
            pump(400)
            val view = activity.window.decorView
            val width = if (view.width > 0) view.width else 1179
            val baseHeight = if (view.height > 0) view.height else 2619
            val height = (baseHeight * heightFactor).toInt()
            view.measure(
                android.view.View.MeasureSpec.makeMeasureSpec(width, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(height, android.view.View.MeasureSpec.EXACTLY)
            )
            view.layout(0, 0, width, height)
            // Longer than a frame: a scrolling control row animates itself to the selected item,
            // and at 1.5x that animation was still running when the picture was taken, which made
            // the row look as if it never scrolls.
            pump(1500)
            drawView(name, width, height) { canvas -> view.draw(canvas) }
        } catch (t: Throwable) {
            println("RENDER-FAIL|$name|${t.javaClass.simpleName}: ${t.message}")
        }
    }

    // ---------------------------------------------------------------- sample data

    private fun profile() = Profile(
        collegeRoll = "26/60001",
        examRoll = "26003527001",
        enrolment = "26ARSDBHPS000101",
        name = "AARAV SHARMA",
        fathersName = "RAJESH SHARMA",
        courseCode = "22527",
        courseName = "(NEP) B.A. (HONS.) POLITICAL SCIENCE",
        part = "I",
        semester = "III",
        examType = "CBCS_NEP",
        gender = "Male",
        homeState = "Delhi",
        studentMobile = "0000000000",
        collegeEmail = "60001@ARSD.DU.AC.IN",
        dateOfBirth = "12 Mar 2006"
    )

    private fun attendanceRows() = listOf(
        PaperAttendance("1234", "Political Theory", "Theory", 32, 28, 32, 28, "Dr. Meera Nair", emptyList()),
        PaperAttendance("1235", "Indian Government and Politics", "Theory", 30, 19, 30, 19, "Dr. A. K. Verma", emptyList()),
        PaperAttendance("1236", "Comparative Government and Politics", "Theory", 28, 22, 28, 22, "Ms. Sana Qureshi", emptyList()),
        PaperAttendance("1237", "Introduction to Political Economy", "Theory", 24, 20, 24, 20, "Dr. R. Iyer", emptyList())
    )

    private fun classSlots() = listOf(
        ClassSlot("s1", 1, "09:30", "10:20", "Political Theory", "Dr. Meera Nair", "21", "Theory"),
        ClassSlot("s2", 1, "10:30", "11:20", "Indian Government and Politics", "Dr. A. K. Verma", "21", "Theory"),
        ClassSlot("s3", 1, "12:30", "13:20", "Hindi", "Dr. S. Yadav", "8", "Theory"),
        ClassSlot("s4", 2, "09:30", "10:20", "Comparative Government and Politics", "Ms. Sana Qureshi", "22", "Theory"),
        ClassSlot("s5", 2, "11:30", "12:20", "Introduction to Political Economy", "Dr. R. Iyer", "22", "Theory"),
        ClassSlot("s6", 2, "14:30", "15:20", "Hindi", "Dr. S. Yadav", "8", "Theory"),
        ClassSlot("s7", 3, "10:30", "11:20", "Political Theory", "Dr. Meera Nair", "21", "Theory"),
        ClassSlot("s8", 3, "12:30", "13:20", "Indian Government and Politics", "Dr. A. K. Verma", "21", "Theory"),
        ClassSlot("s9", 4, "09:30", "10:20", "Introduction to Political Economy", "Dr. R. Iyer", "22", "Theory"),
        ClassSlot("s10", 4, "11:30", "12:20", "Comparative Government and Politics", "Ms. Sana Qureshi", "22", "Theory"),
        ClassSlot("s11", 5, "09:30", "10:20", "Political Theory", "Dr. Meera Nair", "21", "Theory"),
        ClassSlot("s12", 5, "14:30", "15:20", "Hindi", "Dr. S. Yadav", "8", "Theory")
    )

    private fun noticeItems() = listOf(
        CollegeNotice("n1", "Date sheet for the December examinations, regular students", "15 Dec 2026",
            "https://www.arsdcollege.ac.in/notices/date-sheet.pdf", NoticeCategory.EXAMS, "PDF"),
        CollegeNotice("n2", "Second list of students for the college scholarship", "14 Dec 2026",
            "https://www.arsdcollege.ac.in/notices/scholarship.pdf", NoticeCategory.SCHOLARSHIPS, "PDF"),
        CollegeNotice("n3", "Internal assessment marks are on the portal", "13 Dec 2026",
            "https://www.arsdcollege.ac.in/notices/ia-marks", NoticeCategory.DU_RESULTS, ""),
        CollegeNotice("n4", "Library timings during the examination weeks", "11 Dec 2026",
            "https://www.arsdcollege.ac.in/notices/library.pdf", NoticeCategory.GENERAL, "PDF")
    )

    private fun demoFeed() = CollegeFeed(
        channel = FeedChannel("arsd-2026", "ARSD College 1st Year (2026-2030 Batch)", null, 209),
        posts = listOf(
            FeedPost("p1", millisOf("2026-12-15T09:12:00+05:30"), "",
                "The date sheet for the December examinations is out. Check your paper code, the date " +
                    "and the reporting time on the college site.", emptyList()),
            FeedPost("p2", millisOf("2026-12-14T16:40:00+05:30"), "",
                "The annual sports day will be held next week. Students who want to take part should " +
                    "give their names to their class teacher by Friday.",
                listOf(FeedMedia(FeedMediaKind.PHOTO, "https://example.org/photo.jpg", "sports-day.jpg",
                    812_345L, "image/jpeg", 1080, 1350))),
            FeedPost("p3", millisOf("2026-12-13T11:05:00+05:30"), "",
                "The library will stay open till 6 pm during the examination weeks. The reading room on " +
                    "the first floor is open for group study.",
                listOf(FeedMedia(FeedMediaKind.DOCUMENT, null, "library-timings.pdf", 2_480_000L,
                    "application/pdf", 0, 0, hosted = false)))
        ),
        generatedAtText = "15 Dec 2026",
        own = CollegeFeed(
            channel = FeedChannel("arsd-own", "ARSD Campus Updates", null, 1),
            posts = listOf(
                FeedPost("o1", millisOf("2026-12-15T19:23:02+05:30"), "",
                    "Normal: Welcome to ARSD Campus!\nPreview: Your college life, now just a tap away.\n" +
                        "Description: ARSD Campus is built for students, by a student. Every circular, " +
                        "exam date and holiday in one place, with the app read aloud as you go.\n\n" +
                        "This is just the beginning.\n\nPinned: Yes",
                    emptyList())
            ),
            generatedAtText = "15 Dec 2026"
        )
    )

    private fun examResult() = ExamResult(
        entries = listOf(
            ExamEntry("1234", "Political Theory", "18 Dec 2026", "2:30 pm",
                "B.A. (Hons.) Political Science, Semester III", "", millisOf("2026-12-18T14:30:00+05:30"), "III"),
            ExamEntry("1235", "Indian Government and Politics", "20 Dec 2026", "9:30 am",
                "B.A. (Hons.) Political Science, Semester III", "", millisOf("2026-12-20T09:30:00+05:30"), "III"),
            ExamEntry("1236", "Comparative Government and Politics", "22 Dec 2026", "2:30 pm",
                "B.A. (Hons.) Political Science, Semester III", "", millisOf("2026-12-22T14:30:00+05:30"), "III"),
            ExamEntry("1237", "Introduction to Political Economy", "24 Dec 2026", "9:30 am",
                "B.A. (Hons.) Political Science, Semester III", "", millisOf("2026-12-24T09:30:00+05:30"), "III")
        ),
        sheetsRead = listOf("B.A. (Hons.) Political Science"),
        fetchedAt = now() - 5 * 60 * 1000L
    )

    private val demoState by lazy {
        AppUiState(
            onboardingComplete = true,
            signedIn = true,
            snapshot = Snapshot(profile = profile(), attendance = attendanceRows(), fetchedAt = now() - 4 * 60 * 1000L),
            freshness = DataFreshness.FRESH,
            classes = classSlots(),
            notices = noticeItems(),
            noticesFetchedAt = now() - 4 * 60 * 1000L,
            feed = demoFeed(),
            feedFetchedAt = now() - 4 * 60 * 1000L,
            exams = examResult(),
            noticeCategory = NoticeCategory.ALL
        )
    }

    // ---------------------------------------------------------------- the app around a screen

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun AppFrame(title: String, selected: PrimaryTab, content: @Composable () -> Unit) {
        Scaffold(
            topBar = { TopAppBar(title = { Text(title) }) },
            // The app's own bar, not a copy of it: an earlier version of this harness drew its
            // own NavigationBar with alwaysShowLabel, so every render showed a bar that hid the
            // names above 1.3x - a rule the app does not have. What is drawn here is what ships.
            bottomBar = {
                BottomTabBar(activeTab = selected, unreadCount = 0, onSelect = {})
            }
        ) { innerPadding ->
            Box(Modifier.padding(innerPadding)) { content() }
        }
    }

    // ---------------------------------------------------------------- the screens

    @Test
    fun home() = render("home") {
        AppFrame("Home", PrimaryTab.HOME) {
            HomeScreen(
                state = demoState,
                onRefresh = {},
                onSelectTab = {},
                onOpenAcademicsTab = {},
                onOpenDocument = {},
                onDownloadBytes = null
            )
        }
    }

    @Test
    fun attendance() = render("attendance") {
        AppFrame("Attendance", PrimaryTab.ATTENDANCE) {
            AttendanceListScreen(state = demoState, onRefresh = {}, onSelectPaper = {})
        }
    }

    @Test
    fun timetable() = render("timetable") {
        AppFrame("Academics", PrimaryTab.ACADEMICS) {
            TimetableTab(
                state = demoState,
                onUpsertSlot = { _, _, _, _, _, _, _, _ -> },
                onDeleteSlot = {},
                onImportTimetable = { false },
                onRefreshDeptTimetables = {},
                onOpenDocument = {},
                onMessage = {}
            )
        }
    }

    @Test
    fun updates() = render("updates") {
        AppFrame("Updates", PrimaryTab.NOTICES) {
            NoticesWithChannel(
                state = demoState,
                onRefresh = {},
                onQueryChange = {},
                onCategoryChange = {},
                onOpenNotice = {},
                onMarkAllRead = {},
                onDownloadBytes = null
            )
        }
    }

    @Test
    fun updatesDark() = render("updates-dark", ThemeMode.DARK) {
        AppFrame("Updates", PrimaryTab.NOTICES) {
            NoticesWithChannel(
                state = demoState,
                onRefresh = {},
                onQueryChange = {},
                onCategoryChange = {},
                onOpenNotice = {},
                onMarkAllRead = {},
                onDownloadBytes = null
            )
        }
    }

    @Test
    fun updatesOwnChannel() = render("updates-own") {
        AppFrame("Updates", PrimaryTab.NOTICES) {
            NoticesWithChannel(
                state = demoState,
                onRefresh = {},
                onQueryChange = {},
                onCategoryChange = {},
                onOpenNotice = {},
                onMarkAllRead = {},
                onDownloadBytes = null,
                startSection = com.arsdportal.ui.feed.UpdatesSection.OWN
            )
        }
    }

    /** The same screens with text at one and a half times its size, as a large font setting does. */
    @Test
    fun homeLargeText() = render("home-large-text", fontScale = 1.5f) {
        AppFrame("Home", PrimaryTab.HOME) {
            HomeScreen(
                state = demoState,
                onRefresh = {},
                onSelectTab = {},
                onOpenAcademicsTab = {},
                onOpenDocument = {},
                onDownloadBytes = null
            )
        }
    }

    @Test
    fun updatesLargeText() = render("updates-large-text", fontScale = 1.5f) {
        AppFrame("Updates", PrimaryTab.NOTICES) {
            NoticesWithChannel(
                state = demoState,
                onRefresh = {},
                onQueryChange = {},
                onCategoryChange = {},
                onOpenNotice = {},
                onMarkAllRead = {},
                onDownloadBytes = null
            )
        }
    }

    @Test
    fun updatesLargeTextDark() = render("updates-large-text-dark", ThemeMode.DARK, fontScale = 1.5f) {
        AppFrame("Updates", PrimaryTab.NOTICES) {
            NoticesWithChannel(
                state = demoState,
                onRefresh = {},
                onQueryChange = {},
                onCategoryChange = {},
                onOpenNotice = {},
                onMarkAllRead = {},
                onDownloadBytes = null
            )
        }
    }

    @Test
    fun attendanceLargeText() = render("attendance-large-text", fontScale = 1.5f) {
        AppFrame("Attendance", PrimaryTab.ATTENDANCE) {
            AttendanceListScreen(state = demoState, onRefresh = {}, onSelectPaper = {})
        }
    }

    /** A narrow phone, with the same large text: the worst case for a clipped label. */
    @Test
    @Config(sdk = [34], qualifiers = "w320dp-h640dp-xxhdpi")
    fun updatesNarrowLargeText() = render("updates-narrow-large-text", fontScale = 1.5f) {
        AppFrame("Updates", PrimaryTab.NOTICES) {
            NoticesWithChannel(
                state = demoState,
                onRefresh = {},
                onQueryChange = {},
                onCategoryChange = {},
                onOpenNotice = {},
                onMarkAllRead = {},
                onDownloadBytes = null
            )
        }
    }

    @Test
    fun academicsLargeText() = render("academics-large-text", fontScale = 1.5f) {
        AppFrame("Academics", PrimaryTab.ACADEMICS) {
            ExamsTab(
                state = demoState,
                onRefreshExams = {},
                onOpenDocument = {},
                onOpenWebPortal = { _, _, _ -> }
            )
        }
    }

    @Test
    fun youLargeText() = render("you-large-text", fontScale = 1.5f) {
        AppFrame("You", PrimaryTab.PROFILE) {
            ProfileScreen(
                state = demoState,
                onOpenSettings = {},
                onOpenCampusLinks = {},
                onOpenCalendar = {},
                onOpenHelpDesk = {},
                onOpenScholarships = {},
                onOpenAbout = {},
                onExportPdf = { PdfExportOutcome.NoRecord },
                onSignOut = {},
                onMessage = {}
            )
        }
    }

    @Test
    fun youLargeTextDark() = render("you-large-text-dark", ThemeMode.DARK, fontScale = 1.5f) {
        AppFrame("You", PrimaryTab.PROFILE) {
            ProfileScreen(
                state = demoState,
                onOpenSettings = {},
                onOpenCampusLinks = {},
                onOpenCalendar = {},
                onOpenHelpDesk = {},
                onOpenScholarships = {},
                onOpenAbout = {},
                onExportPdf = { PdfExportOutcome.NoRecord },
                onSignOut = {},
                onMessage = {}
            )
        }
    }

    @Test
    fun exams() = render("exams") {
        AppFrame("Academics", PrimaryTab.ACADEMICS) {
            ExamsTab(
                state = demoState,
                onRefreshExams = {},
                onOpenDocument = {},
                onOpenWebPortal = { _, _, _ -> }
            )
        }
    }

    // The screens the earlier passes never looked at. Wellbeing first: it is reachable from the
    // You tab and it is all cards and long prose, which is where a palette is most likely to go
    // wrong without anyone noticing.
    @Test
    fun wellbeing() = render("wellbeing") {
        AppFrame("Wellbeing", PrimaryTab.PROFILE) {
            WellbeingScreen(onOpenWebPortal = { _, _, _ -> }, onMessage = {})
        }
    }

    @Test
    fun wellbeingDark() = render("wellbeing-dark", ThemeMode.DARK, family = ThemeFamily.MONSOON) {
        AppFrame("Wellbeing", PrimaryTab.PROFILE) {
            WellbeingScreen(onOpenWebPortal = { _, _, _ -> }, onMessage = {})
        }
    }

    @Test
    fun library() = render("library") {
        AppFrame("Library", PrimaryTab.PROFILE) {
            LibraryScreen(onOpenWebPortal = { _, _, _ -> })
        }
    }

    @Test
    fun committees() = render("committees") {
        AppFrame("Committees", PrimaryTab.PROFILE) {
            CommitteesScreen(onOpenWebPortal = { _, _, _ -> })
        }
    }

    // Library and Committees in the two states a student actually meets them: the Monsoon palette
    // at night, and text at one and a half times its size.
    @Test
    fun libraryDark() = render("library-dark", ThemeMode.DARK, family = ThemeFamily.MONSOON) {
        AppFrame("Library", PrimaryTab.PROFILE) {
            LibraryScreen(onOpenWebPortal = { _, _, _ -> })
        }
    }

    @Test
    fun libraryLargeText() = render("library-large-text", fontScale = 1.5f) {
        AppFrame("Library", PrimaryTab.PROFILE) {
            LibraryScreen(onOpenWebPortal = { _, _, _ -> })
        }
    }

    @Test
    fun committeesDark() = render("committees-dark", ThemeMode.DARK, family = ThemeFamily.MONSOON) {
        AppFrame("Committees", PrimaryTab.PROFILE) {
            CommitteesScreen(onOpenWebPortal = { _, _, _ -> })
        }
    }

    @Test
    fun committeesLargeText() = render("committees-large-text", fontScale = 1.5f) {
        AppFrame("Committees", PrimaryTab.PROFILE) {
            CommitteesScreen(onOpenWebPortal = { _, _, _ -> })
        }
    }

    @Test
    fun facilities() = render("facilities") {
        AppFrame("Facilities", PrimaryTab.PROFILE) {
            FacilitiesScreen(onOpenWebPortal = { _, _, _ -> })
        }
    }

    @Test
    fun facilitiesLargeText() = render("facilities-large-text", fontScale = 1.5f) {
        AppFrame("Facilities", PrimaryTab.PROFILE) {
            FacilitiesScreen(onOpenWebPortal = { _, _, _ -> })
        }
    }

    @Test
    fun admissions() = render("admissions") {
        AppFrame("Admissions", PrimaryTab.PROFILE) {
            AdmissionsScreen(onOpenWebPortal = { _, _, _ -> })
        }
    }

    @Test
    fun research() = render("research") {
        AppFrame("Research", PrimaryTab.PROFILE) {
            ResearchScreen(onOpenWebPortal = { _, _, _ -> })
        }
    }

    // The grouping and the pointer on Facilities, at 1.5x, laid out tall enough to show the part
    // that a phone-sized frame puts below the fold.
    @Test
    fun facilitiesLargeTextTall() =
        render("facilities-large-text-tall", fontScale = 1.5f, heightFactor = 3f) {
            AppFrame("Facilities", PrimaryTab.PROFILE) {
                FacilitiesScreen(onOpenWebPortal = { _, _, _ -> })
            }
        }

    // The three screens that are almost entirely below the fold, so a top frame would have shown
    // a title and a third of a card.
    @Test
    fun aboutTall() = render("about-tall", heightFactor = 3f) {
        AppFrame("About", PrimaryTab.PROFILE) {
            AboutScreen(state = demoState)
        }
    }

    @Test
    fun settingsTall() = render("settings-tall", heightFactor = 3f) {
        AppFrame("Settings", PrimaryTab.PROFILE) {
            SettingsScreen(
                state = demoState,
                onSetThemeMode = {},
                onSetHighContrast = {},
                onSetBiometricLock = {},
                onSetAlerts = {},
                onSetExamReminders = {},
                onSetTargetPercent = {},
                onSetRememberIdentity = {},
                onRefreshNow = {},
                onClearPublicCache = {}
            )
        }
    }

    @Test
    fun campusLinksTall() = render("campus-links-tall", heightFactor = 3f) {
        AppFrame("Campus links", PrimaryTab.PROFILE) {
            CampusLinksScreen(
                portalLinks = listOf(
                    PortalLink("Results", "paperdetails.aspx"),
                    PortalLink("Attendance", "attendance_report_monthly.aspx")
                ),
                onOpenDocument = {},
                onOpenWebPortal = { _, _, _ -> }
            )
        }
    }

    // The last three Academics tabs nobody has pictured, in tall frames so the whole screen is in
    // the picture rather than the first third of it.
    @Test
    fun studyAndPyqTall() = render("study-and-pyq-tall", heightFactor = 3f) {
        AppFrame("Academics", PrimaryTab.ACADEMICS) {
            StudyAndPyqTab(
                state = demoState,
                onSearchNotes = {},
                onRefreshQBank = {},
                onOpenStudyNote = {},
                onOpenQBankPaper = {},
                onOpenDocument = {},
                onOpenWebPortal = { _, _, _ -> }
            )
        }
    }

    @Test
    fun syllabusTall() = render("syllabus-tall", heightFactor = 3f) {
        AppFrame("Academics", PrimaryTab.ACADEMICS) {
            SyllabusTab(
                state = demoState,
                onRefreshSyllabi = {},
                onOpenDocument = {}
            )
        }
    }

    @Test
    fun timetableTall() = render("timetable-tall", heightFactor = 3f) {
        AppFrame("Academics", PrimaryTab.ACADEMICS) {
            TimetableTab(
                state = demoState,
                onUpsertSlot = { _, _, _, _, _, _, _, _ -> },
                onDeleteSlot = {},
                onImportTimetable = { false },
                onRefreshDeptTimetables = {},
                onOpenDocument = {},
                onMessage = {}
            )
        }
    }

    // The same two tabs with something in them. The empty state is what the first render showed,
    // and the empty state is not what a student sees once the screen has loaded.
    @Test
    fun studyAndPyqPopulatedTall() = render("study-and-pyq-populated-tall", heightFactor = 3f) {
        AppFrame("Academics", PrimaryTab.ACADEMICS) {
            StudyAndPyqTab(
                state = demoState.copy(
                    studyNotes = listOf(
                        StudyNoteItem(
                            "Political Theory: an introduction",
                            "2024",
                            "https://egyankosh.ac.in/handle/123456789/1"
                        ),
                        StudyNoteItem(
                            "Indian Government and Politics, block 2",
                            "2023",
                            "https://egyankosh.ac.in/handle/123456789/2"
                        )
                    ),
                    qbankItems = listOf(
                        QuestionPaperItem("Political Science, Paper 1", "22527", "https://example.invalid/1"),
                        QuestionPaperItem("Political Science, Paper 2", "22528", "https://example.invalid/2")
                    )
                ),
                onSearchNotes = {},
                onRefreshQBank = {},
                onOpenStudyNote = {},
                onOpenQBankPaper = {},
                onOpenDocument = {},
                onOpenWebPortal = { _, _, _ -> }
            )
        }
    }

    @Test
    fun syllabusPopulatedTall() = render("syllabus-populated-tall", heightFactor = 3f) {
        AppFrame("Academics", PrimaryTab.ACADEMICS) {
            SyllabusTab(
                state = demoState.copy(
                    syllabi = listOf(
                        SyllabusItem(
                            "B.A. (Hons.) Political Science",
                            "Political Science",
                            "Semester 1",
                            "Political Theory",
                            "https://example.invalid/s1.pdf"
                        ),
                        SyllabusItem(
                            "B.A. (Hons.) Political Science",
                            "Political Science",
                            "Semester 2",
                            "Indian Government and Politics",
                            "https://example.invalid/s2.pdf"
                        )
                    )
                ),
                onRefreshSyllabi = {},
                onOpenDocument = {}
            )
        }
    }

    // Dark coverage. Only Wellbeing, Library, Committees and Updates had ever been seen in the
    // Monsoon palette; these are the screens he will actually sit in at night.
    @Test
    fun homeDark() = render("home-dark", ThemeMode.DARK, family = ThemeFamily.MONSOON) {
        AppFrame("Home", PrimaryTab.HOME) {
            HomeScreen(
                state = demoState,
                onRefresh = {},
                onSelectTab = {},
                onOpenAcademicsTab = {},
                onOpenDocument = {},
                onDownloadBytes = null
            )
        }
    }

    /**
     * The whole Academics screen, not a single tab, so the section row is in the picture. Each tab
     * gets its own render because the row shows which one is selected.
     */
    private fun academicsDarkTab(name: String, tab: AcademicsTab, fontScale: Float = 1f) =
        render(name, ThemeMode.DARK, fontScale = fontScale, family = ThemeFamily.MONSOON, heightFactor = 3f) {
            AppFrame("Academics", PrimaryTab.ACADEMICS) {
                AcademicsScreen(
                    state = demoState.copy(academicsTab = tab),
                    onSelectSubTab = {},
                    onUpsertSlot = { _, _, _, _, _, _, _, _ -> },
                    onDeleteSlot = {},
                    onImportTimetable = { false },
                    onRefreshPortal = {},
                    onRefreshExams = {},
                    onRefreshDeptTimetables = {},
                    onOpenDocument = {},
                    onMessage = {}
                )
            }
        }

    @Test
    fun academicsDarkMarks() = academicsDarkTab("academics-dark-marks", AcademicsTab.MARKS)

    @Test
    fun academicsDarkPapers() = academicsDarkTab("academics-dark-papers", AcademicsTab.PAPERS)

    @Test
    fun academicsDarkTimetable() = academicsDarkTab("academics-dark-timetable", AcademicsTab.TIMETABLE)

    @Test
    fun academicsDarkSyllabus() = academicsDarkTab("academics-dark-syllabus", AcademicsTab.SYLLABI)

    @Test
    fun academicsDarkStudy() = academicsDarkTab("academics-dark-study", AcademicsTab.STUDY)

    @Test
    fun academicsDarkExams() = academicsDarkTab("academics-dark-exams", AcademicsTab.EXAMS)

    @Test
    fun academicsDarkAuto() = academicsDarkTab("academics-dark-auto", AcademicsTab.AUTO_TIMETABLE)

    @Test
    fun academicsDarkTall() =
        render("academics-dark-tall", ThemeMode.DARK, family = ThemeFamily.MONSOON, heightFactor = 3f) {
            AppFrame("Academics", PrimaryTab.ACADEMICS) {
                ExamsTab(
                    state = demoState,
                    onRefreshExams = {},
                    onOpenDocument = {},
                    onOpenWebPortal = { _, _, _ -> }
                )
            }
        }

    @Test
    fun facilitiesDark() = render("facilities-dark", ThemeMode.DARK, family = ThemeFamily.MONSOON) {
        AppFrame("Facilities", PrimaryTab.PROFILE) {
            FacilitiesScreen(onOpenWebPortal = { _, _, _ -> })
        }
    }

    @Test
    fun settingsDarkTall() =
        render("settings-dark-tall", ThemeMode.DARK, family = ThemeFamily.MONSOON, heightFactor = 3f) {
            AppFrame("Settings", PrimaryTab.PROFILE) {
                SettingsScreen(
                    state = demoState,
                    onSetThemeMode = {},
                    onSetHighContrast = {},
                    onSetBiometricLock = {},
                    onSetAlerts = {},
                    onSetExamReminders = {},
                    onSetTargetPercent = {},
                    onSetRememberIdentity = {},
                    onRefreshNow = {},
                    onClearPublicCache = {}
                )
            }
        }

    @Test
    fun aboutDarkTall() =
        render("about-dark-tall", ThemeMode.DARK, family = ThemeFamily.MONSOON, heightFactor = 3f) {
            AppFrame("About", PrimaryTab.PROFILE) {
                AboutScreen(state = demoState)
            }
        }

    // 1.5x in the same Monsoon dark, tall frames: the four screens he uses at night, at the text
    // size a large-text setting produces.
    @Test
    fun homeLargeDark() =
        render("home-large-dark", ThemeMode.DARK, fontScale = 1.5f, family = ThemeFamily.MONSOON, heightFactor = 3f) {
            AppFrame("Home", PrimaryTab.HOME) {
                HomeScreen(
                    state = demoState,
                    onRefresh = {},
                    onSelectTab = {},
                    onOpenAcademicsTab = {},
                    onOpenDocument = {},
                    onDownloadBytes = null
                )
            }
        }

    @Test
    fun academicsLargeDark() =
        render("academics-large-dark", ThemeMode.DARK, fontScale = 1.5f, family = ThemeFamily.MONSOON, heightFactor = 3f) {
            AppFrame("Academics", PrimaryTab.ACADEMICS) {
                AcademicsScreen(
                    state = demoState.copy(academicsTab = AcademicsTab.EXAMS),
                    onSelectSubTab = {},
                    onUpsertSlot = { _, _, _, _, _, _, _, _ -> },
                    onDeleteSlot = {},
                    onImportTimetable = { false },
                    onRefreshPortal = {},
                    onRefreshExams = {},
                    onRefreshDeptTimetables = {},
                    onOpenDocument = {},
                    onMessage = {}
                )
            }
        }

    @Test
    fun settingsLargeDark() =
        render("settings-large-dark", ThemeMode.DARK, fontScale = 1.5f, family = ThemeFamily.MONSOON, heightFactor = 4f) {
            AppFrame("Settings", PrimaryTab.PROFILE) {
                SettingsScreen(
                    state = demoState,
                    onSetThemeMode = {},
                    onSetHighContrast = {},
                    onSetBiometricLock = {},
                    onSetAlerts = {},
                    onSetExamReminders = {},
                    onSetTargetPercent = {},
                    onSetRememberIdentity = {},
                    onRefreshNow = {},
                    onClearPublicCache = {}
                )
            }
        }

    @Test
    fun marksDark() = academicsDarkTab("marks-dark", AcademicsTab.MARKS)

    @Test
    fun marksLargeDark() = academicsDarkTab("marks-large-dark", AcademicsTab.MARKS, fontScale = 1.5f)

    @Test
    fun papersDark() = academicsDarkTab("papers-dark", AcademicsTab.PAPERS)

    @Test
    fun papersLargeDark() = academicsDarkTab("papers-large-dark", AcademicsTab.PAPERS, fontScale = 1.5f)

    @Test
    fun resultsDark() =
        render("results-dark", ThemeMode.DARK, family = ThemeFamily.MONSOON, heightFactor = 3f) {
            AppFrame("Results", PrimaryTab.ACADEMICS) {
                ResultsScreen(
                    state = demoState,
                    onLoad = {},
                    onSelectPart = {},
                    onOpenWebPortal = { _, _, _ -> }
                )
            }
        }

    @Test
    fun resultsLargeDark() =
        render("results-large-dark", ThemeMode.DARK, fontScale = 1.5f, family = ThemeFamily.MONSOON, heightFactor = 4f) {
            AppFrame("Results", PrimaryTab.ACADEMICS) {
                ResultsScreen(
                    state = demoState,
                    onLoad = {},
                    onSelectPart = {},
                    onOpenWebPortal = { _, _, _ -> }
                )
            }
        }

    @Test
    fun aboutLargeDark() =
        render("about-large-dark", ThemeMode.DARK, fontScale = 1.5f, family = ThemeFamily.MONSOON, heightFactor = 4f) {
            AppFrame("About", PrimaryTab.PROFILE) {
                AboutScreen(state = demoState)
            }
        }

    @Test
    fun you() = render("you") {
        AppFrame("You", PrimaryTab.PROFILE) {
            ProfileScreen(
                state = demoState,
                onOpenSettings = {},
                onOpenCampusLinks = {},
                onOpenCalendar = {},
                onOpenHelpDesk = {},
                onOpenScholarships = {},
                onOpenAbout = {},
                onExportPdf = { PdfExportOutcome.NoRecord },
                onSignOut = {},
                onMessage = {}
            )
        }
    }

    /**
     * The channel's own tab. The tab row here is the app's own row with the channel tab chosen:
     * the tab a student reaches by tapping it, which this machine cannot tap.
     */
    @Test
    fun channelTab() = render("channel") {
        AppFrame("Notices", PrimaryTab.NOTICES) {
            androidx.compose.foundation.layout.Column(Modifier.fillMaxSize()) {
                TabRow(selectedTabIndex = 1) {
                    Tab(selected = false, onClick = {}, text = { Text("College notices") })
                    Tab(
                        selected = true,
                        onClick = {},
                        text = { Text(demoFeed().channel.title) }
                    )
                }
                ChannelTab(
                    feed = demoFeed(),
                    problem = null,
                    fetchedAt = demoState.feedFetchedAt,
                    onOpenPost = {},
                    onDownloadBytes = null
                )
            }
        }
    }

    /** One post, opened. A dialog lives in its own window, so that window is what is drawn. */
    @Test
    fun post() {
        try {
            val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
            activity.setContent {
                ArsdCampusTheme(themeMode = ThemeMode.LIGHT) {
                    FeedPostDialog(
                        post = demoFeed().posts[1],
                        channelTitle = demoFeed().channel.title,
                        onClose = {},
                        onDownloadBytes = null
                    )
                }
            }
            pump(400)
            val dialog = ShadowDialog.getLatestDialog()
            val view = dialog?.window?.decorView
            if (view == null) {
                println("RENDER-FAIL|post|no dialog window")
            } else {
                val width = if (view.width > 0) view.width else 1179
                val height = if (view.height > 0) view.height else 2619
                view.measure(
                    android.view.View.MeasureSpec.makeMeasureSpec(width, android.view.View.MeasureSpec.EXACTLY),
                    android.view.View.MeasureSpec.makeMeasureSpec(height, android.view.View.MeasureSpec.EXACTLY)
                )
                view.layout(0, 0, width, height)
                pump(200)
                drawView("post", width, height) { canvas -> view.draw(canvas) }
            }
        } catch (t: Throwable) {
            println("RENDER-FAIL|post|${t.javaClass.simpleName}: ${t.message}")
        }
    }

    /** A post carrying a file the host would not take, so the "too large" row is looked at. */
    @Test
    fun postTooLarge() {
        try {
            val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
            activity.setContent {
                ArsdCampusTheme(themeMode = ThemeMode.LIGHT) {
                    FeedPostDialog(
                        post = demoFeed().posts[2],
                        channelTitle = demoFeed().channel.title,
                        onClose = {},
                        onDownloadBytes = null
                    )
                }
            }
            pump(400)
            val view = ShadowDialog.getLatestDialog()?.window?.decorView
            if (view == null) {
                println("RENDER-FAIL|post-too-large|no dialog window")
            } else {
                val width = if (view.width > 0) view.width else 1179
                val height = if (view.height > 0) view.height else 2619
                view.measure(
                    android.view.View.MeasureSpec.makeMeasureSpec(width, android.view.View.MeasureSpec.EXACTLY),
                    android.view.View.MeasureSpec.makeMeasureSpec(height, android.view.View.MeasureSpec.EXACTLY)
                )
                view.layout(0, 0, width, height)
                pump(200)
                drawView("post-too-large", width, height) { canvas -> view.draw(canvas) }
            }
        } catch (t: Throwable) {
            println("RENDER-FAIL|post-too-large|${t.javaClass.simpleName}: ${t.message}")
        }
    }

    /** The launcher icon at 512x512, the way a store shows it: background, then the art over it. */
    @Test
    fun appIcon() {
        try {
            val context = androidx.test.core.app.ApplicationProvider
                .getApplicationContext<android.content.Context>()
            val size = 512
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val background = androidx.core.content.ContextCompat.getDrawable(
                context, com.arsdportal.R.color.ic_launcher_background
            )
            background?.setBounds(0, 0, size, size)
            background?.draw(canvas)
            val foreground = androidx.core.content.ContextCompat.getDrawable(
                context, com.arsdportal.R.mipmap.ic_launcher_foreground
            )
            foreground?.setBounds(0, 0, size, size)
            foreground?.draw(canvas)
            save("app-icon-512", bitmap)
        } catch (t: Throwable) {
            println("RENDER-FAIL|app-icon-512|${t.javaClass.simpleName}: ${t.message}")
        }
    }

    // ---------------------------------------------------------------- every theme, on the screen
    //
    // One render per theme, so a theme is looked at rather than assumed: the same Home screen in
    // each look, plus the picker itself. These are the pictures the theme work was judged on.

    @Test
    fun themeCampusLight() = render("theme-campus-light") {
        AppFrame("Home", PrimaryTab.HOME) {
            HomeScreen(
                state = demoState,
                onRefresh = {},
                onSelectTab = {},
                onOpenUpdates = {},
                onOpenAcademicsTab = {},
                onOpenDocument = {},
                onSignInAgain = {},
                onDownloadBytes = null,
                onOpenNotice = {},
                onOpenUpdateDialog = {},
                onDismissUpdateBanner = {},
                onRefreshEvents = {}
            )
        }
    }

    @Test
    fun themeMidnightDark() = render("theme-midnight-dark", ThemeMode.DARK, family = ThemeFamily.MONSOON) {
        AppFrame("Home", PrimaryTab.HOME) {
            HomeScreen(
                state = demoState,
                onRefresh = {},
                onSelectTab = {},
                onOpenUpdates = {},
                onOpenAcademicsTab = {},
                onOpenDocument = {},
                onSignInAgain = {},
                onDownloadBytes = null,
                onOpenNotice = {},
                onOpenUpdateDialog = {},
                onDismissUpdateBanner = {},
                onRefreshEvents = {}
            )
        }
    }

    @Test
    fun themeAuroraLight() = render("theme-aurora-light", family = ThemeFamily.INDIGO) {
        AppFrame("Home", PrimaryTab.HOME) {
            HomeScreen(
                state = demoState,
                onRefresh = {},
                onSelectTab = {},
                onOpenUpdates = {},
                onOpenAcademicsTab = {},
                onOpenDocument = {},
                onSignInAgain = {},
                onDownloadBytes = null,
                onOpenNotice = {},
                onOpenUpdateDialog = {},
                onDismissUpdateBanner = {},
                onRefreshEvents = {}
            )
        }
    }

    @Test
    fun themeSunriseLight() = render("theme-sunrise-light", family = ThemeFamily.MARIGOLD) {
        AppFrame("Home", PrimaryTab.HOME) {
            HomeScreen(
                state = demoState,
                onRefresh = {},
                onSelectTab = {},
                onOpenUpdates = {},
                onOpenAcademicsTab = {},
                onOpenDocument = {},
                onSignInAgain = {},
                onDownloadBytes = null,
                onOpenNotice = {},
                onOpenUpdateDialog = {},
                onDismissUpdateBanner = {},
                onRefreshEvents = {}
            )
        }
    }

    @Test
    fun themeGraphiteDark() = render("theme-graphite-dark", ThemeMode.DARK, family = ThemeFamily.INK) {
        AppFrame("Home", PrimaryTab.HOME) {
            HomeScreen(
                state = demoState,
                onRefresh = {},
                onSelectTab = {},
                onOpenUpdates = {},
                onOpenAcademicsTab = {},
                onOpenDocument = {},
                onSignInAgain = {},
                onDownloadBytes = null,
                onOpenNotice = {},
                onOpenUpdateDialog = {},
                onDismissUpdateBanner = {},
                onRefreshEvents = {}
            )
        }
    }

    @Test
    fun themeVerdantLight() = render("theme-verdant-light", family = ThemeFamily.PEACOCK) {
        AppFrame("Home", PrimaryTab.HOME) {
            HomeScreen(
                state = demoState,
                onRefresh = {},
                onSelectTab = {},
                onOpenUpdates = {},
                onOpenAcademicsTab = {},
                onOpenDocument = {},
                onSignInAgain = {},
                onDownloadBytes = null,
                onOpenNotice = {},
                onOpenUpdateDialog = {},
                onDismissUpdateBanner = {},
                onRefreshEvents = {}
            )
        }
    }

    @Test
    fun themeOrchidDark() = render("theme-orchid-dark", ThemeMode.DARK, family = ThemeFamily.ROSE) {
        AppFrame("Home", PrimaryTab.HOME) {
            HomeScreen(
                state = demoState,
                onRefresh = {},
                onSelectTab = {},
                onOpenUpdates = {},
                onOpenAcademicsTab = {},
                onOpenDocument = {},
                onSignInAgain = {},
                onDownloadBytes = null,
                onOpenNotice = {},
                onOpenUpdateDialog = {},
                onDismissUpdateBanner = {},
                onRefreshEvents = {}
            )
        }
    }

    @Test
    fun themeGallery() = render("theme-gallery") {
        ThemeGalleryScreen(
            currentFamily = ThemeFamily.CAMPUS,
            themeMode = ThemeMode.LIGHT,
            highContrast = false,
            onSelectFamily = {},
            onSelectThemeMode = {},
            onSetHighContrast = {}
        )
    }

    @Test
    fun themeGalleryLargeTextDark() = render("theme-gallery-large-text-dark", ThemeMode.DARK, fontScale = 2f) {
        ThemeGalleryScreen(
            currentFamily = ThemeFamily.MONSOON,
            themeMode = ThemeMode.DARK,
            highContrast = false,
            onSelectFamily = {},
            onSelectThemeMode = {},
            onSetHighContrast = {}
        )
    }

    @Test
    fun themeGalleryLargeTextLight() = render("theme-gallery-large-text-light", fontScale = 2f) {
        ThemeGalleryScreen(
            currentFamily = ThemeFamily.CAMPUS,
            themeMode = ThemeMode.LIGHT,
            highContrast = false,
            onSelectFamily = {},
            onSelectThemeMode = {},
            onSetHighContrast = {}
        )
    }

    @Test
    fun themeGalleryHighContrast() = render("theme-gallery-high-contrast", family = ThemeFamily.INK) {
        ThemeGalleryScreen(
            currentFamily = ThemeFamily.INK,
            themeMode = ThemeMode.LIGHT,
            highContrast = true,
            onSelectFamily = {},
            onSelectThemeMode = {},
            onSetHighContrast = {}
        )
    }
}
