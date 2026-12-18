package com.arsdportal.audit

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.unit.dp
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
import com.arsdportal.data.ThemeMode
import com.arsdportal.ui.academics.ExamsTab
import com.arsdportal.ui.academics.TimetableTab
import com.arsdportal.ui.attendance.AttendanceListScreen
import com.arsdportal.ui.feed.ChannelTab
import com.arsdportal.ui.feed.FeedPostDialog
import com.arsdportal.ui.feed.NoticesWithChannel
import com.arsdportal.ui.home.HomeScreen
import com.arsdportal.ui.profile.ProfileScreen
import com.arsdportal.ui.theme.ArsdCampusTheme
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
@Config(sdk = [34], qualifiers = "w320dp-h640dp-xxhdpi")
open class AuditTapTargets {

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

    private fun render(
        name: String,
        fontScale: Float = 1f,
        widthDp: Int? = null,
        heightDp: Int? = null,
        content: @Composable () -> Unit
    ) {
        try {
            val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
            val startedAt = System.nanoTime()
            activity.setContent {
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(
                        androidx.compose.ui.platform.LocalDensity.current.density,
                        fontScale
                    )
                ) {
                    ArsdCampusTheme(themeMode = ThemeMode.LIGHT) { content() }
                }
            }
            val composeMs = (System.nanoTime() - startedAt) / 1_000_000
            println("COMPOSE|$name|${composeMs}ms")
            pump(400)
            val view = activity.window.decorView
            val windowWidth = if (view.width > 0) view.width else 1179
            val windowHeight = if (view.height > 0) view.height else 2619
            // A smaller screen than the qualifier says, for the pages that have to survive one:
            // a short phone at the largest font, where the words need more room than there is.
            val density = densityOf(view)
            val width = widthDp?.let { Math.round(it * density) } ?: windowWidth
            val height = heightDp?.let { Math.round(it * density) } ?: windowHeight
            view.measure(
                android.view.View.MeasureSpec.makeMeasureSpec(width, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(height, android.view.View.MeasureSpec.EXACTLY)
            )
            view.layout(0, 0, width, height)
            pump(200)
            auditTapTargets(name, view)
            drawView(name, width, height) { canvas -> view.draw(canvas) }
            // Which text size and screen the picture was drawn at, so a picture is never read as
            // if it were the ordinary case when it is the worst one.
            println(
                "RENDER-SETUP|$name|text=${fontScale}x|" +
                    "${Math.round(width / density)}x${Math.round(height / density)}dp"
            )
        } catch (t: Throwable) {
            println("RENDER-FAIL|$name|${t.javaClass.simpleName}: ${t.message}")
        }
    }


    // ---------------------------------------------------------------- the audit

    private fun composeViews(view: android.view.View): List<android.view.View> {
        val found = ArrayList<android.view.View>()
        fun walk(v: android.view.View) {
            if (v.javaClass.name.contains("AndroidComposeView")) found.add(v)
            if (v is android.view.ViewGroup) {
                for (i in 0 until v.childCount) walk(v.getChildAt(i))
            }
        }
        walk(view)
        return found
    }

    // The device density the harness is drawing at, so a measured pixel size becomes a dp size.
    private fun densityOf(host: android.view.View): Float =
        host.resources.displayMetrics.density

    /** The words a node says, taken out of its semantics config, for the reading order. */
    private fun spokenOf(label: String): String {
        val text = Regex("Text : \\[([^\\]]*)\\]").find(label)?.groupValues?.get(1)
        val desc = Regex("ContentDescription : \\[([^\\]]*)\\]").find(label)?.groupValues?.get(1)
        return listOfNotNull(text, desc).joinToString(" ").replace(", ", " ").trim()
    }

    private fun label(config: Any): String =
        config.toString()
            .replace('|', '/')
            .replace(Regex("SemanticsConfiguration@[0-9a-f]+"), "")
            .replace(Regex("AccessibilityAction\\([^)]*\\)"), "")
            .take(300)

    /**
     * Every surface that answers a tap, and how big it actually laid out, read from the semantics
     * tree the app itself publishes. Read by reflection because these are Compose internals, so a
     * rename shows up as a loud "no semantics" line rather than a silently empty audit.
     */
    private fun auditTapTargets(screen: String, view: android.view.View) {
        val onClick = runCatching {
            val actions = Class.forName("androidx.compose.ui.semantics.SemanticsActions")
            actions.getMethod("getOnClick").invoke(actions.getField("INSTANCE").get(null))
        }.getOrNull()
        if (onClick == null) {
            println("TAPSUM|$screen|no semantics")
            return
        }
        val keyClass = Class.forName("androidx.compose.ui.semantics.SemanticsPropertyKey")
        var total = 0
        var undersized = 0
        var unnamed = 0
        val dump = ArrayList<String>()
        val order = ArrayList<Triple<Int, Int, String>>()
        var viewport = "?"
        for (cv in composeViews(view)) {
            val density = densityOf(cv)
            if (viewport == "?") {
                viewport = "${Math.round(cv.width / density)}x${Math.round(cv.height / density)}dp"
            }
            val root = runCatching {
                val owner = cv.javaClass.getMethod("getSemanticsOwner").invoke(cv)
                owner.javaClass.getMethod("getRootSemanticsNode").invoke(owner)
            }.getOrNull() ?: continue
            val stack = ArrayDeque<Any>()
            stack.add(root)
            while (stack.isNotEmpty()) {
                val node = stack.removeLast()
                runCatching { node.javaClass.getMethod("getChildren").invoke(node) as List<*> }
                    .getOrNull()
                    ?.forEach { child -> if (child != null) stack.add(child) }
                val config = runCatching { node.javaClass.getMethod("getConfig").invoke(node) }
                    .getOrNull() ?: continue
                // Where it sits and what it says, for the order a screen reader walks the screen.
                runCatching {
                    val rect = node.javaClass.getMethod("getBoundsInRoot").invoke(node)
                    val top = rect.javaClass.getMethod("getTop").invoke(rect) as Float
                    val left = rect.javaClass.getMethod("getLeft").invoke(rect) as Float
                    val text = spokenOf(label(config))
                    if (text.isNotEmpty()) {
                        order.add(Triple(Math.round(top / density), Math.round(left / density), text))
                    }
                }
                val answers = runCatching {
                    config.javaClass.getMethod("contains", keyClass).invoke(config, onClick) as Boolean
                }.getOrDefault(false)
                if (!answers) continue
                // The visible bounds. A node half scrolled past the edge reads short here, which
                // is why the tall-window pass is the one the numbers come from: nothing is clipped
                // in it, so every size is the size the control really lays out at.
                val rect = runCatching { node.javaClass.getMethod("getBoundsInRoot").invoke(node) }
                    .getOrNull() ?: continue
                val w = runCatching { rect.javaClass.getMethod("getWidth").invoke(rect) as Float }
                    .getOrDefault(0f)
                val h = runCatching { rect.javaClass.getMethod("getHeight").invoke(rect) as Float }
                    .getOrDefault(0f)
                val wDp = Math.round(w / density)
                val hDp = Math.round(h / density)
                total++
                val ok = wDp >= 48 && hDp >= 48
                if (!ok) undersized++
                val spoken = label(config)
                // A control with nothing written on it is a stop in the reading order that says
                // only "button", which is what a screen reader has to work with.
                val named = spoken.contains("Text : [") || spoken.contains("ContentDescription : [") ||
                    spoken.contains("EditableText : [")
                if (!named) unnamed++
                val line = "TAP|$screen|${wDp}x${hDp}dp|${if (ok) "ok" else "SMALL"}|" +
                    "${if (named) "named" else "UNNAMED"}|$spoken"
                dump.add(line)
                println(line)
            }
        }
        println("TAPSUM|$screen|viewport=$viewport|targets=$total|undersized=$undersized|unnamed=$unnamed")
        val readingOrder = order.sortedWith(compareBy({ it.first }, { it.second }))
            .map { "ORDER|$screen|${it.first},${it.second}dp|${it.third}" }
        runCatching {
            File(outDir(), "semantics-$screen.txt").writeText(
                dump.joinToString("\n") + "\n" +
                    readingOrder.joinToString("\n") +
                    "\nTAPSUM|$screen|viewport=$viewport|targets=$total|" +
                    "undersized=$undersized|unnamed=$unnamed\n"
            )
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
        generatedAtText = "15 Dec 2026"
    )

    /** The own channel as he would publish it: two pictures with captions, and one achievement. */
    private fun ownFeed() = CollegeFeed(
        channel = FeedChannel("arsd-updates", "ARSD Campus Updates", null, 12),
        posts = listOf(
            FeedPost(
                "o1", millisOf("2026-12-15T18:00:00+05:30"), "15 Dec, 6:00 pm",
                "The college gate on a winter morning",
                listOf(
                    FeedMedia(
                        FeedMediaKind.PHOTO, "https://example.org/gate.jpg", "gate.jpg",
                        640_000L, "image/jpeg", 1600, 900
                    )
                )
            ),
            FeedPost(
                "o2", millisOf("2026-12-14T10:00:00+05:30"), "14 Dec, 10:00 am",
                "The reading room on the first floor, before the examinations",
                listOf(
                    FeedMedia(
                        FeedMediaKind.PHOTO, "https://example.org/library.jpg", "library.jpg",
                        720_000L, "image/jpeg", 900, 1600
                    )
                )
            ),
            FeedPost(
                "o3", millisOf("2026-12-13T09:00:00+05:30"), "13 Dec, 9:00 am",
                "Achievement: the debate team came second in the inter-college round on 12 December.",
                emptyList()
            )
        ),
        generatedAtText = "15 Dec 2026"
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
            bottomBar = {
                NavigationBar {
                    PrimaryTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = tab == selected,
                            onClick = {},
                            icon = {
                                Icon(
                                    imageVector = when (tab) {
                                        PrimaryTab.HOME -> Icons.Filled.Home
                                        PrimaryTab.ATTENDANCE -> Icons.Filled.CheckCircle
                                        PrimaryTab.ACADEMICS -> Icons.Filled.DateRange
                                        PrimaryTab.NOTICES -> Icons.Filled.Notifications
                                        PrimaryTab.PROFILE -> Icons.Filled.Person
                                    },
                                    contentDescription = null
                                )
                            },
                            label = {
                                // The bar the app really draws: ten sp, no letter spacing, which
                                // is what fits five labels on the narrowest phone.
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = androidx.compose.ui.unit.TextUnit(
                                            10f, androidx.compose.ui.unit.TextUnitType.Sp
                                        ),
                                        letterSpacing = androidx.compose.ui.unit.TextUnit(
                                            0f, androidx.compose.ui.unit.TextUnitType.Sp
                                        )
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(Modifier.padding(innerPadding)) { content() }
        }
    }

    // ---------------------------------------------------------------- the screens

    /** One welcome page, drawn on its own, at whatever text size the caller asks for. */
    @Composable
    private fun welcomePage(index: Int) {
        com.arsdportal.ui.onboarding.FirstLaunchOnboardingScreen(
            onAgreeAndContinue = {},
            onOpenSourceCode = {},
            initialPage = index
        )
    }

    @Test
    fun welcomeOne() = render("welcome-1") { welcomePage(0) }

    @Test
    fun welcomeTwo() = render("welcome-2") { welcomePage(1) }

    @Test
    fun welcomeThree() = render("welcome-3") { welcomePage(2) }

    // The largest text size the phone allows. The words need more room than the screen has here,
    // which is the case that used to end mid-sentence.
    @Test
    fun welcomeOneLarge() = render("welcome-1-large", fontScale = 2f) { welcomePage(0) }

    @Test
    fun welcomeTwoLarge() = render("welcome-2-large", fontScale = 2f) { welcomePage(1) }

    @Test
    fun welcomeThreeLarge() = render("welcome-3-large", fontScale = 2f) { welcomePage(2) }

    // The hardest case there is: the largest text on a short, narrow phone.
    @Test
    fun welcomeTwoSmall() = render("welcome-2-small", fontScale = 2f, widthDp = 240, heightDp = 400) {
        welcomePage(1)
    }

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
    fun subjectDetail() = render("subject-detail") {
        AppFrame("Subject attendance", PrimaryTab.ATTENDANCE) {
            com.arsdportal.ui.attendance.SubjectDetailScreen(
                paperId = "1235|THEORY",
                state = demoState
            )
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
    fun notices() = render("notices") {
        AppFrame("Notices", PrimaryTab.NOTICES) {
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

    @Test
    fun marks() = render("marks") {
        val snap = demoState.snapshot?.copy(
            marks = listOf(
                com.arsdportal.data.MarksRow("1234", "Political Theory", ia = "22", maxIa = "25", tu = "9", maxTu = "10"),
                com.arsdportal.data.MarksRow("1235", "Indian Government and Politics", ia = "18", maxIa = "25", tu = "7", maxTu = "10", classTest = "8", maxClassTest = "10")
            ),
            iaConfirmStatus = "Confirmed",
            iaConfirmDate = "14 Dec 2026"
        )
        AppFrame("Academics", PrimaryTab.ACADEMICS) {
            com.arsdportal.ui.academics.MarksTab(
                state = demoState.copy(snapshot = snap),
                onRefresh = {}
            )
        }
    }

    @Test
    fun papers() = render("papers") {
        val snap = demoState.snapshot?.copy(
            mentor = com.arsdportal.data.Mentor("Dr. Ananya Rao", "Political Science", "arao@example.edu"),
            papers = listOf(
                com.arsdportal.data.PaperDetail(
                    paperCode = "1234",
                    paperName = "Political Theory",
                    paperType = "Core",
                    maxTheory = "90",
                    maxIa = "30",
                    faculty = "Dr. Meera Nair",
                    section = "A"
                )
            )
        )
        AppFrame("Academics", PrimaryTab.ACADEMICS) {
            com.arsdportal.ui.academics.PapersAndFacultyTab(
                state = demoState.copy(snapshot = snap),
                onRefresh = {},
                onOpenSubjectStudy = {},
                onOpenSyllabus = {},
                onMessage = {}
            )
        }
    }

    /** The achievements strip as the Updates tab draws it. Pictures are not on that tab. */
    @Test
    fun updatesAchievements() = render("updates-achievements") {
        val own = demoFeed().copy(own = ownFeed())
        AppFrame("Updates", PrimaryTab.NOTICES) {
            com.arsdportal.ui.home.UpdateAchievementsStrip(
                posts = com.arsdportal.ui.home.achievementsOf(own),
                channelTitle = "ARSD Campus Updates"
            )
        }
    }

    /**
     * Decodes the bundled pictures up front. The real screen decodes them off the main thread, so
     * a screenshot taken straight after composition would show empty boxes; this puts the decoded
     * pictures in the cache first, which is exactly what a phone has after the first frame.
     */
    private fun primeBundledPictures() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        com.arsdportal.data.CampusPhotos.all.forEach { photo ->
            if (com.arsdportal.ui.home.BundledPictures.get(photo.asset) != null) return@forEach
            val bitmap = context.assets.open(
                com.arsdportal.data.CampusPhotos.ASSET_DIR + "/" + photo.asset
            ).use { android.graphics.BitmapFactory.decodeStream(it) }
            if (bitmap != null) com.arsdportal.ui.home.BundledPictures.put(photo.asset, bitmap)
        }
    }

    /** The picture strip on its own, with the fifteen pictures that ship in the app. */
    @Test
    fun homePhotoStrip() = render("home-photo-strip") {
        primeBundledPictures()
        AppFrame("Home", PrimaryTab.HOME) {
            androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().padding(16.dp)) {
                com.arsdportal.ui.home.HomePhotoStrip(
                    banners = com.arsdportal.ui.home.bannersOf(null),
                    channelTitle = "ARSD Campus Updates",
                    onDownloadBytes = null
                )
            }
        }
    }

    /** The See all list: every picture as a row with its caption, drawn with the pictures painted. */
    @Test
    fun photoList() = render("photo-list") {
        primeBundledPictures()
        AppFrame("Home", PrimaryTab.HOME) {
            com.arsdportal.ui.home.PhotoListContent(
                banners = com.arsdportal.ui.home.bannersOf(null),
                onDownloadBytes = null,
                modifier = Modifier.fillMaxSize()
            )
        }
    }

    /** Home with his pictures closing the screen, where three of them sit at the very bottom. */
    @Test
    fun homePictures() = render("home-pictures") {
        AppFrame("Home", PrimaryTab.HOME) {
            HomeScreen(
                state = demoState.copy(feed = demoFeed().copy(own = ownFeed())),
                onRefresh = {},
                onSelectTab = {},
                onOpenAcademicsTab = {},
                onOpenDocument = {},
                onDownloadBytes = null
            )
        }
    }

    /** Home at the largest text size, where every row has to fold into more lines. */
    @Test
    fun homeLarge() = render("home-large", fontScale = 2f) {
        AppFrame("Home", PrimaryTab.HOME) {
            HomeScreen(
                state = demoState.copy(feed = demoFeed().copy(own = ownFeed())),
                onRefresh = {},
                onSelectTab = {},
                onOpenAcademicsTab = {},
                onOpenDocument = {},
                onDownloadBytes = null
            )
        }
    }

    /**
     * A phone signed in for the first time, with nothing saved yet: no record, no feed, no
     * notices, nothing fetched. This is the screen the very first minute of the app shows, and it
     * is the one place where every section has to explain itself instead of drawing data.
     */
    @Test
    fun homeNothingStored() = render("home-nothing-stored") {
        AppFrame("Home", PrimaryTab.HOME) {
            HomeScreen(
                state = AppUiState(onboardingComplete = true, signedIn = true),
                onRefresh = {},
                onSelectTab = {},
                onOpenAcademicsTab = {},
                onOpenDocument = {},
                onDownloadBytes = null
            )
        }
    }

    /** The same first minute at the largest text size. */
    @Test
    fun homeNothingStoredLarge() = render("home-nothing-stored-large", fontScale = 2f) {
        AppFrame("Home", PrimaryTab.HOME) {
            HomeScreen(
                state = AppUiState(onboardingComplete = true, signedIn = true),
                onRefresh = {},
                onSelectTab = {},
                onOpenAcademicsTab = {},
                onOpenDocument = {},
                onDownloadBytes = null
            )
        }
    }

    /** The picture strip at the largest text size: the caption under each picture has to fit. */
    @Test
    fun homePhotoStripLarge() = render("home-photo-strip-large", fontScale = 2f) {
        primeBundledPictures()
        AppFrame("Home", PrimaryTab.HOME) {
            androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().padding(16.dp)) {
                com.arsdportal.ui.home.HomePhotoStrip(
                    banners = com.arsdportal.ui.home.bannersOf(null),
                    channelTitle = "ARSD Campus Updates",
                    onDownloadBytes = null
                )
            }
        }
    }

    /** See all at the largest text size. */
    @Test
    fun photoListLarge() = render("photo-list-large", fontScale = 2f) {
        primeBundledPictures()
        AppFrame("Home", PrimaryTab.HOME) {
            com.arsdportal.ui.home.PhotoListContent(
                banners = com.arsdportal.ui.home.bannersOf(null),
                onDownloadBytes = null,
                modifier = Modifier.fillMaxSize()
            )
        }
    }

    @Test
    fun noticesLarge() = render("notices-large", fontScale = 2f) {
        AppFrame("Notices", PrimaryTab.NOTICES) {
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

    /** The notices screen with the fetch failed and nothing saved: the message and its retry. */
    @Test
    fun noticesError() = render("notices-error", fontScale = 2f) {
        AppFrame("Notices", PrimaryTab.NOTICES) {
            NoticesWithChannel(
                state = demoState.copy(
                    notices = emptyList(),
                    noticesError = "Could not reach the college site. Check your connection and try again.",
                    isOffline = true
                ),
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
    fun attendanceLarge() = render("attendance-large", fontScale = 2f) {
        AppFrame("Attendance", PrimaryTab.ATTENDANCE) {
            AttendanceListScreen(state = demoState, onRefresh = {}, onSelectPaper = {})
        }
    }

    @Test
    fun timetableLarge() = render("timetable-large", fontScale = 2f) {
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
    fun examsLarge() = render("exams-large", fontScale = 2f) {
        AppFrame("Academics", PrimaryTab.ACADEMICS) {
            ExamsTab(
                state = demoState,
                onRefreshExams = {},
                onOpenDocument = {},
                onOpenWebPortal = { _, _, _ -> }
            )
        }
    }

    /** The timetable slot form at the largest text size, empty, as it opens. */
    @Test
    fun slotEditorLarge() = renderDialog("slot-editor-large", fontScale = 2f) {
        com.arsdportal.ui.academics.SlotEditorDialog(
            initialDay = 1,
            existing = null,
            allSlots = classSlots(),
            knownSubjects = listOf("Political Theory", "Hindi"),
            teacherLookup = mapOf("Political Theory" to "Dr. Meera Nair"),
            onDismiss = {},
            onSave = { _, _, _, _, _, _, _ -> }
        )
    }

    /** A dialog lives in its own window, so the window is what gets drawn. */
    private fun renderDialog(name: String, fontScale: Float = 1f, content: @Composable () -> Unit) {
        try {
            val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
            activity.setContent {
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(
                        androidx.compose.ui.platform.LocalDensity.current.density,
                        fontScale
                    )
                ) {
                    ArsdCampusTheme(themeMode = ThemeMode.LIGHT) { content() }
                }
            }
            pump(400)
            val view = ShadowDialog.getLatestDialog()?.window?.decorView
            if (view == null) {
                println("RENDER-FAIL|$name|no dialog window")
                return
            }
            val width = if (view.width > 0) view.width else 1179
            val height = if (view.height > 0) view.height else 2619
            view.measure(
                android.view.View.MeasureSpec.makeMeasureSpec(width, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(height, android.view.View.MeasureSpec.EXACTLY)
            )
            view.layout(0, 0, width, height)
            pump(200)
            auditTapTargets(name, view)
            drawView(name, width, height) { canvas -> view.draw(canvas) }
            println("RENDER-SETUP|$name|text=${fontScale}x")
        } catch (t: Throwable) {
            println("RENDER-FAIL|$name|${t.javaClass.simpleName}: ${t.message}")
        }
    }

    /** Home on its side: a short, wide window, which is what a rotated phone gives. */
    @Test
    fun homeLandscape() = render("home-landscape", widthDp = 640, heightDp = 360) {
        AppFrame("Home", PrimaryTab.HOME) {
            HomeScreen(
                state = demoState.copy(feed = demoFeed().copy(own = ownFeed())),
                onRefresh = {},
                onSelectTab = {},
                onOpenAcademicsTab = {},
                onOpenDocument = {},
                onDownloadBytes = null
            )
        }
    }

    /** The sign-in screen at normal size, empty, as a new student first sees it. */
    @Test
    fun login() = render("login") {
        com.arsdportal.ui.login.LoginScreen(
            busy = false,
            stage = null,
            error = null,
            onSignIn = { _, _, _ -> },
            onCancel = {}
        )
    }

    /** The sign-in screen at the largest text size, with the line a wrong password shows. */
    @Test
    fun loginLarge() = render("login-large", fontScale = 2f) {
        com.arsdportal.ui.login.LoginScreen(
            busy = false,
            stage = null,
            error = "The college did not accept that roll number and password.",
            savedRoll = "26/60001",
            savedName = "AARAV SHARMA",
            onSignIn = { _, _, _ -> },
            onCancel = {}
        )
    }

    // ---- nothing stored yet, on every tab: the first minute after signing in ----

    private val nothingStored = AppUiState(onboardingComplete = true, signedIn = true)

    @Test
    fun attendanceNothingStored() = render("attendance-nothing-stored") {
        AppFrame("Attendance", PrimaryTab.ATTENDANCE) {
            AttendanceListScreen(state = nothingStored, onRefresh = {}, onSelectPaper = {})
        }
    }

    @Test
    fun noticesNothingStored() = render("notices-nothing-stored") {
        AppFrame("Notices", PrimaryTab.NOTICES) {
            NoticesWithChannel(
                state = nothingStored,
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
    fun timetableNothingStored() = render("timetable-nothing-stored") {
        AppFrame("Academics", PrimaryTab.ACADEMICS) {
            TimetableTab(
                state = nothingStored,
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
    fun examsNothingStored() = render("exams-nothing-stored") {
        AppFrame("Academics", PrimaryTab.ACADEMICS) {
            ExamsTab(
                state = nothingStored,
                onRefreshExams = {},
                onOpenDocument = {},
                onOpenWebPortal = { _, _, _ -> }
            )
        }
    }

    @Test
    fun youNothingStored() = render("you-nothing-stored") {
        AppFrame("You", PrimaryTab.PROFILE) {
            ProfileScreen(
                state = nothingStored,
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

    /** The same five screens at the largest text size, with nothing stored. */
    @Test
    fun attendanceNothingStoredLarge() = render("attendance-nothing-stored-large", fontScale = 2f) {
        AppFrame("Attendance", PrimaryTab.ATTENDANCE) {
            AttendanceListScreen(state = nothingStored, onRefresh = {}, onSelectPaper = {})
        }
    }

    @Test
    fun noticesNothingStoredLarge() = render("notices-nothing-stored-large", fontScale = 2f) {
        AppFrame("Notices", PrimaryTab.NOTICES) {
            NoticesWithChannel(
                state = nothingStored,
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

    /** The same tab at the largest text size, where each row needs two or three lines. */
    @Test
    fun youLarge() = render("you-large", fontScale = 2f) {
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
            val splashSize = 512
            val splashBitmap = Bitmap.createBitmap(splashSize, splashSize, Bitmap.Config.ARGB_8888)
            val splashCanvas = Canvas(splashBitmap)
            val splashBg = androidx.core.content.ContextCompat.getDrawable(
                context, com.arsdportal.R.color.window_background_light
            )
            splashBg?.setBounds(0, 0, splashSize, splashSize)
            splashBg?.draw(splashCanvas)
            val splashLogo = androidx.core.content.ContextCompat.getDrawable(
                context, com.arsdportal.R.drawable.ic_splash_logo
            )
            splashLogo?.setBounds(0, 0, splashSize, splashSize)
            splashLogo?.draw(splashCanvas)
            save("splash-logo-512", splashBitmap)
        } catch (t: Throwable) {
            println("RENDER-FAIL|app-icon-512|${t.javaClass.simpleName}: ${t.message}")
        }
    }
}
