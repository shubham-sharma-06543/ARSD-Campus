# ARSD Campus — Full Project Audit (v1.5 Baseline)

**Audit Date:** 2026-12-13  
**Audited Baseline:** ARSD Campus v1.5 (`versionCode = 24`, `applicationId = com.arsdportal`)  
**Tech Stack:** Kotlin 1.9.24, Jetpack Compose (BOM 2024.06.00), Material 3, Android Gradle Plugin 8.5.0, Gradle 8.7, `minSdk = 24`, `targetSdk = 34`, JDK 17.

---

## 1. Executive Summary

ARSD Campus 1.5 is a functional first-generation Android app that connects directly to the Atma Ram Sanatan Dharma (ARSD) College ASP.NET WebForms portal (`https://arsdcollege.in/Internet/Student/`). While its core idea—client-side encrypted storage and direct portal parsing without third-party servers—is sound, the baseline suffers from severe architectural, accessibility, security, product, and portal-integration issues that block it from being a reliable daily student companion.

---

## 2. Inventory of Existing Files & Architecture

| File | Lines | Responsibility | Audit Verdict |
|---|---:|---|---|
| [MainActivity.kt](file:///D:/git_files/ARSD-Campus/app/src/main/java/com/arsdportal/MainActivity.kt) | 1,950 | Entry point, biometric prompt, navigation shell, 15+ screens, dialogs, helpers | **Critical Monolith:** All UI screens and business formatting live in one 1,950-line file; no navigation back stack; duplicate accessibility semantics. |
| [AppState.kt](file:///D:/git_files/ARSD-Campus/app/src/main/java/com/arsdportal/AppState.kt) | 308 | Single global `AndroidViewModel`, `Screen` enum, auth, sync, diff, notifications, timetable, exams | **God ViewModel:** Mixes UI navigation state, notification posting, file export, and background tasks; no cancellation or epoch isolation on logout. |
| [NoticeScreen.kt](file:///D:/git_files/ARSD-Campus/app/src/main/java/com/arsdportal/NoticeScreen.kt) | 115 | On-device ML Kit OCR from gallery images | **Misaligned & Bloated:** Does not fetch college notices; pulls in heavy `play-services-mlkit-text-recognition`; decodes bitmaps on main thread. |
| [PortalScreens.kt](file:///D:/git_files/ARSD-Campus/app/src/main/java/com/arsdportal/PortalScreens.kt) | 171 | Generic ASP.NET page viewer (`PortalPagesScreen`, `PageScreen`) | **Cluttered / Dead-End UX:** Dumps non-functional HTML form fields and buttons as read-only cards; infinite skeleton loading on failure. |
| [Portal.kt](file:///D:/git_files/ARSD-Campus/app/src/main/java/com/arsdportal/data/Portal.kt) | 193 | `HttpURLConnection` cookie jar, WebForms hidden-field POST/GET | **Fragile:** Ignores HTTP 4xx/5xx error semantics, cookie domain/expiry, and `Update_Mandatory_Basic_Details.aspx` post-login redirect. |
| [Parser.kt](file:///D:/git_files/ARSD-Campus/app/src/main/java/com/arsdportal/data/Parser.kt) | 238 | Jsoup HTML table/label parser | **Critical Bug:** Never parses `courseName` (`#lblcoursename`), breaking exam datesheet matching; `int()` strips non-digits (`"12.5"` -> `125`) and silently returns `0`. |
| [Repo.kt](file:///D:/git_files/ARSD-Campus/app/src/main/java/com/arsdportal/data/Repo.kt) | 98 | Orchestrates login, full 7-page fetch, generic pages, sign-out | **All-or-Nothing Fetch:** Failure on optional pages (e.g., Mentor/CT) fails entire login/refresh; fetches only `'TE','TU'` (missing `'PE'` practicals); `signOut()` doesn't clear snapshot/exams/widget. |
| [Store.kt](file:///D:/git_files/ARSD-Campus/app/src/main/java/com/arsdportal/data/Store.kt) | 259 | `EncryptedSharedPreferences` wrapper + manual JSON serialization | **Incomplete Wipe:** `clearLogin()` only removes `password` & `cookies`, leaving previous student's PII, attendance, marks, and exams on disk. |
| [Exams.kt](file:///D:/git_files/ARSD-Campus/app/src/main/java/com/arsdportal/data/Exams.kt) | 327 | DU PDF date sheet fetcher & `PdfBox` parser | **Hardcoded & Broken:** Hardcodes `datesheetnd26/`; never runs usefully because `courseName` is always `""`; `MAX_SHEETS = 6` cap; 7-day cache too long during exam revisions. |
| [Timetable.kt](file:///D:/git_files/ARSD-Campus/app/src/main/java/com/arsdportal/data/Timetable.kt) | 75 | Local JSON encode/decode, `today()` filter, `minutes()`, `pretty()` | **Incomplete:** `today()` sorts by `start` string rather than minutes; `ClassSlot` lacks `endTime`, `teacher`, `type`; no edit UI. |
| [Planner.kt](file:///D:/git_files/ARSD-Campus/app/src/main/java/com/arsdportal/data/Planner.kt) | 58 | 67% attendance safe-miss / must-attend / projection calculator | **Solid Core, Underused:** `project()` exists in code but is never exposed in UI; treats 0-held papers poorly if `safe = false`. |
| [Answers.kt](file:///D:/git_files/ARSD-Campus/app/src/main/java/com/arsdportal/data/Answers.kt) | 159 | Local keyword Q&A engine | **Redundant with Hardcoded Lies:** Hardcodes "The college has not published a timetable" and "fee page did not give an amount"; matches marks by `paperName` instead of `paperCode`. |
| [Exporter.kt](file:///D:/git_files/ARSD-Campus/app/src/main/java/com/arsdportal/data/Exporter.kt) | 84 | `android.graphics.pdf.PdfDocument` export | **UI Thread I/O:** Runs PDF generation synchronously on main thread (`AppState.exportRecord()`). |
| [Generic.kt](file:///D:/git_files/ARSD-Campus/app/src/main/java/com/arsdportal/data/Generic.kt) | 163 | Generic HTML scraper for arbitrary `.aspx` links | **Over-broad:** Produces unusable non-interactive form dumps. |
| [Theme.kt](file:///D:/git_files/ARSD-Campus/app/src/main/java/com/arsdportal/ui/Theme.kt) | 136 | Midnight/Daylight + High Contrast tokens | **Partial M3 Integration:** Uses custom `LocalArsdColors` bypassing standard `MaterialTheme.colorScheme` surfaces/variants; no user theme choice (System/Light/Dark). |
| [Components.kt](file:///D:/git_files/ARSD-Campus/app/src/main/java/com/arsdportal/ui/Components.kt) | 283 | Shared cards, progress bar, list row, sync chip, skeleton | **Over-carded & Semantic Issues:** Every row is wrapped in a bordered `ArsdCard`; `BigNumberCard` overrides child heading semantics. |
| [AttendanceWidget.kt](file:///D:/git_files/ARSD-Campus/app/src/main/java/com/arsdportal/widget/AttendanceWidget.kt) | 97 | Home-screen `AppWidgetProvider` | **Stale After Logout:** `signOut()` never refreshes widget, leaving previous student's attendance visible on launcher. |

---

## 3. Critical Bugs & Deficiencies Summary

1. **Biometric Bypass Vulnerability (`MainActivity.kt:149`):** `.onFailure { onSuccess() }` unlocks the app whenever `BiometricPrompt` throws an exception or fails to initialize.
2. **Broken Exam Datesheet Matching (`Parser.kt:57-70` & `Exams.kt:124`):** `Profile.courseName` is never populated (`""`), causing `Exams.score()` to return `0` for every candidate PDF.
3. **Missing Practical Attendance (`Repo.kt:46`):** Queries only `ddlpapertype = "'TE','TU'"`, missing Practical (`'PE'`) records verified in portal/reference research.
4. **Incomplete Logout (`Store.kt:67`, `AppState.kt:170`):** Previous student's snapshot, exams, roll number, and home-screen widget remain intact after logout; in-flight syncs can write back after logout.
5. **Broken Navigation & Back Stack (`MainActivity.kt:475-520`):** Single `Screen` enum with no back stack; system back button exits app instead of navigating back; secondary screens have no Up/Back button and clear bottom tab selection.
6. **Excessive & Duplicated TalkBack Announcements:** `NavItem` combines `Role.Tab` (`selected = true`) with manual `stateDescription = "Selected"`; `FieldBlock` and `SettingSwitch` duplicate labels; `ProfileGroup` and `MarksScreen` merge unrelated/interactive controls; `HomeScreen` steals accessibility focus on refresh.
7. **Portal Hammering (`MainActivity.kt:179-186`):** Full 7-page re-fetch on every `ON_RESUME` without TTL caching.
8. **Notification Spam (`AppState.kt:277-299`):** Fires shortage notification on every background/foreground refresh even when nothing changed.
9. **False Hardcoded Claims:** Claims college has no timetable (while `https://arsdcollege.ac.in/time_table_academics.aspx` publishes 2026–27 `.xlsx` timetables) and uses a broken OCR screen instead of real official notices (`https://arsdcollege.ac.in/announcements.aspx`).
10. **Settings Menu Defect (`MainActivity.kt:451-467`):** Selecting `Settings` from top-right overflow menu opens an informational `AlertDialog` instead of `Screen.Settings`.
11. **Release Config & Keystore Exposure:** Signing `.jks` and plaintext passwords were bundled in the root directory; release `minifyEnabled` and `checkReleaseBuilds` were disabled.
