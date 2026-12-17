# ARSD Campus v2.0 — Implementation Plan

## Target Architecture & Package Layout (`com.arsdportal`)

1. **`core/`**
   - `NetworkClient.kt`: Centralized HTTPS-only HTTP client (`HttpURLConnection` with strict timeouts, host allowlist, cookie jar scoped to approved hosts, HTTP status validation, retry/backoff for transient GETs).
   - `AppDispatchers.kt`: Injectable coroutine dispatchers for testability.
2. **`data/`**
   - `Models.kt`: Clean domain models (`Profile`, `AttendanceRow`, `PaperAttendance`, `MarksRow`, `PaperDetail`, `Mentor`, `TentativeChoice`, `CollegeNotice`, `DepartmentTimetableLink`, `ClassSlot`, `ExamEntry`, `ExamResult`, `Snapshot`, `SyncMetadata`, `PortalError`).
   - `PortalClient.kt` & `PortalParser.kt`: reads a student's own signed-in pages and reports a wrong roll number, name or password as a failed sign-in rather than a crash, so the screen can say what to fix; multi-type attendance query (`'TE'`, `'PE'`, `'TU'`), partial-failure-resilient fetching (`PaperDetails.aspx` + `Check_Student_Faculty_Details.aspx` merge, `#lblcoursename` profile parsing, strict numeric parsing).
   - `CollegeWebsiteClient.kt`: Public Jsoup scrapers for `https://arsdcollege.ac.in/announcements.aspx` (Notices) and `https://arsdcollege.ac.in/time_table_academics.aspx` (Department `.xlsx` timetable links).
   - `ExamsRepository.kt`: Dynamic datesheet discovery via `https://exam.du.ac.in/exam/` (fallback `https://misc.exam.du.ac.in/datesheetnd26/`), revised sheet prioritization, `PdfBox` text extraction on `Dispatchers.IO`, 12-hour cache + manual refresh.
   - `AttendancePlanner.kt`: Exact 67% (configurable threshold) calculation, safe-miss / must-attend / what-if projection, 0-held safety, DU attendance marks slab helper.
   - `TimetableCodec.kt`: Minute-based sorting, strict time validation (`HH:mm` / `12h` formatting per device 24h pref), start/end time & duration, compressed QR/deep-link share codec (`arsdcampus://timetable?d=...`), JSON persistence.
   - `SecureStore.kt`: `EncryptedSharedPreferences` store with account-scoped clearing on logout, TTL metadata, and UI preferences (`themeMode`, `highContrast`, `biometricLock`, `shortageAlerts`, `targetAttendancePercent`).
   - `PortalRepository.kt`: Cache-first coordination, 6-hour auto-sync TTL (no `ON_RESUME` hammering), single-flight sync guard, session epoch guard against logout race conditions, meaningful-change shortage notifications.
   - `PdfExporter.kt`: Runs `PdfDocument` export strictly on `Dispatchers.IO`.
3. **`ui/`**
   - `theme/Theme.kt`: Native Material 3 color schemes (System / Light / Dark + High Contrast), balanced typography, clean shapes (avoiding over-rounded AI-style clutter).
   - `components/CommonUi.kt`: Accessible TopAppBar, compact list rows, status chips, error/empty/loading states, accessible switch/radio rows, `QrCodeImage` (using `zxing:core`).
   - `navigation/AppNav.kt`: 5-tab `NavigationBar` (`Home`, `Attendance`, `Academics`, `Notices`, `Profile`), explicit route back stack with `BackHandler`, parent tab selection preservation on secondary screens (`SubjectDetail`, `Settings`, `About`, `CampusLinks`), `paneTitle` semantics.
   - Feature screens (`ui/login/`, `ui/home/`, `ui/attendance/`, `ui/academics/`, `ui/notices/`, `ui/profile/`).
4. **`widget/`**
   - `AttendanceWidget.kt`: Updated on sign-in, sync, biometric toggle, and sign-out.
5. **Tests (`app/src/test/` & `app/src/androidTest/`)**
   - Unit tests for `PortalParser`, `AttendancePlanner`, `TimetableCodec`, `CollegeWebsiteClient` (notices/timetable HTML fixtures), `ExamsRepository` (datesheet PDF text fixtures), `PortalRepository` (sync/logout race & partial-failure tests), and Compose UI / Accessibility semantics tests.
