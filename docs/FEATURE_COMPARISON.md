# Three-Way Feature Comparison & Product Simplification Matrix

**Compared Systems:**
1. **ARSD Campus 1.5** (Existing Kotlin/Compose app)
2. **ARSD Saathi** (`KshavCode/arsd-saathi-app` + `arsd-saathi-json-data` + `arsd-saathi-api`, React Native/Expo reference)
3. **Official ARSD College Sources** (`arsdcollege.ac.in`, `arsdcollege.in/Internet/Student/`, `exam.du.ac.in`)

---

## 1. Feature Comparison Matrix

| Feature | ARSD Campus 1.5 | ARSD Saathi (Reference) | Official Portal / Website | Product Decision for v2.0 |
|---|---|---|---|---|
| **Welcome / Splash Intro Screen** | Separate `WelcomeScreen` before Login | Direct Login screen | Direct Login.aspx | **REMOVE:** Open directly to clean Login screen when unauthenticated. |
| **Student Authentication** | Roll + Name + Password via `HttpURLConnection` | Roll + Name + Password via hidden WebView / Selenium API | `Login.aspx` (`txtrollno`, `txtname`, `txtpassword`) + Password Generator | **RETAIN & OVERHAUL:** Keep lightweight direct `HttpURLConnection` (no WebView!), add validation, duplicate-submit guard, timeout/offline/credential error differentiation, Password Generator link. |
| **Biometric App Lock** | `BiometricPrompt` (broken fallback unlocks on error!) | None | N/A | **FIX & RETAIN:** Verify device biometric support first, never unlock on failure, support retry, mask widget when locked. |
| **Home Dashboard** | Greeting, overall %, weakest paper warning (always shown), expandable "Marks, timetable & the rest", next exam | Hero profile, mentor, theory %, today's remaining classes carousel w/ attendance badges, dev notice, footer links | `Home.aspx` menu links | **REDESIGN:** Compact high-value dashboard: Today's classes (with attendance badge), Overall attendance, Shortage alert (ONLY if <67%), Upcoming exam, Top official notices, Last sync status + manual refresh. |
| **Overall & Subject Attendance** | Overall card + huge cards per paper w/ inline planner sentences + monthly accordion | Subject selector + monthly Theory/Practical grid + overall % labels | `Attendance_Report_Monthly.aspx` (`'TE'`, `'PE'`, `'TU'`), `lbl_percentage` | **REDESIGN:** Compact subject list showing Paper, Type (`TH`/`PR`/`TU`), Attended/Held, `%`. Tap to open Subject Detail with monthly breakdown + medical/ECA/sports/NCC/NSS benefits + planner. |
| **Attendance Predictor / What-If** | `Planner.project()` exists in code, unused in UI | Dedicated Predictor tab + inline tab with +/- steppers + DU marks reward table | 67% rule (DU ordinances) | **ADD / INTEGRATE:** Add clean interactive What-If calculator inside Attendance Subject Detail (and optional quick toggle) clearly labeled as projection, plus DU marks slab reference. |
| **Internal Assessment / Marks** | Separate `Marks` tab; Class Test hidden behind expand button; matched by name | Not scraped | `Submit_Confirmation_Of_IA_Marks.aspx` & `CT_ASSI_CA_Marks_Details.aspx` | **REDESIGN & MERGE:** Move into **Academics -> Marks**. Match Class Test by `paperCode`. Show IA, Tutorial, Class Test & Assignment together cleanly without hide/show clutter. |
| **Papers & Faculty** | 2 duplicate screens (`Papers` tab + `Faculty` under More) | `Check_Student_Faculty_Details.aspx` cards | `PaperDetails.aspx` + `Check_Student_Faculty_Details.aspx` | **MERGE:** Combine into **Academics -> Papers & Faculty** (merging `PaperDetails` + `Check_Student_Faculty_Details` by paper code), plus Mentor card. |
| **Timetable** | Basic add/remove only, hardcoded 60m duration, string sorting | View/Edit/Share tabs, 1h/2h slots, subject picker from attendance+faculty+custom, QR & link share, PDF export | Portal `Home_TTL.aspx` + Website `time_table_academics.aspx` (`.xlsx` dept schedules) | **OVERHAUL:** Day chips (`Mon–Sat`), chronological minute-based sorting, Add/Edit/Delete with start/end time or duration, auto-suggested subjects & teachers, room & type, QR/link import-export, PDF export, and links to official department `.xlsx` timetables! |
| **Exam Datesheet** | Hardcoded `datesheetnd26/`, broken because `courseName` is `""`, `MAX_SHEETS = 6`, 7-day cache | Not present | `exam.du.ac.in/exam/` -> `misc.exam.du.ac.in/datesheet*/` | **FIX & UPGRADE:** Parse `courseName`, discover datesheet index dynamically from `exam.du.ac.in/exam/`, prioritize revised sheets, remove 6-sheet cap, manual refresh, hide past exams from "Next Exam", open official PDF. |
| **Notices & Announcements** | Fake "Read a notice" ML Kit OCR screen | Live scraper of `arsdcollege.ac.in/announcements.aspx` (70+ dated notices + PDF/image links) | `arsdcollege.ac.in/announcements.aspx` + `Notice_Board.aspx` | **REPLACE:** Remove ML Kit OCR completely; implement native Jsoup scraper for `arsdcollege.ac.in/announcements.aspx` with local cache, search, category filters, attachment viewer, and share. |
| **Search / Local Q&A** | Separate `Search` screen with `Answers.kt` | FAQ tree from GitHub JSON | N/A | **SIMPLIFY:** Replace separate Search screen with inline search on Notices & compact Help/FAQ in Profile, or keep lightweight quick-filter where needed without redundant Q&A bot clutter. |
| **Every Page the Portal Has** | `GenericReader` blind table/form dump | Not present | `Home.aspx` menu | **REMOVE:** Replace blind non-functional form dumps with verified direct portal/official links (e.g., Tentative Exam Form summary + official portal link). |
| **Fees** | Hardcoded "no due amount" card + payment link | Footer link to payment portal | `arsdcollege.in/OnlinePayment_ARSD/Student_Login.aspx` | **SIMPLIFY:** Keep verified Fee Payment external link inside Profile/Campus Services with clear security note (payments happen only in browser). |
| **More / Everything Else / Built By / Settings Dialog** | `More` -> `EverythingElse` -> duplicated `About`, `Disclaimer`, `BuiltBy`, `Settings`, `Logout` | Home header + footer + HelpDesk/Scholarship/FAQ | N/A | **CONSOLIDATE:** Eliminate `More` & `EverythingElse` & `BuiltBy` screens. Move Profile, Campus Links, Support/FAQ, About/Credits, Appearance, Security, Notifications, Export, and Logout into clean **Profile** & **Settings** flows. |
| **Home Screen Widget** | `AttendanceWidget` (stale on logout) | None | N/A | **FIX & RETAIN:** Keep `AttendanceWidget`, update immediately on login, sync, biometric lock toggle, and logout. |

---

## 2. Final Information Architecture (5 Primary Destinations)

1. **Home** — Daily overview (Today's Classes, Overall Attendance, Shortage Alert if `< 67%`, Next Exam, Latest Official Notices, Sync Status)
2. **Attendance** — Overall summary + Compact Subject List -> Subject Detail (Monthly grid, Benefit lectures, What-If Predictor)
3. **Academics** — Segmented tabs: `Timetable` | `Marks` | `Papers & Faculty` | `Exams`
4. **Notices** — Official ARSD announcements with search, category filter, offline cache, download/open & share
5. **Profile** — Student record, Mentor, Export PDF, Campus Services & Links, Settings (Theme, High Contrast, Biometric Lock, Notifications, Sync/Cache), About & Logout

**Navigation Rules:**
- Proper Material 3 `NavigationBar` with `NavigationBarItem` (only 5 top-level tabs).
- Secondary screens (`SubjectDetail`, `Settings`, `About`, `CampusLinks`) preserve parent tab selection and provide TopAppBar Back button + `BackHandler` system back support.
