# Test & Verification Report (ARSD Campus v2.3)

**Date:** 2026-12-13  
**Branch:** `dev/v2-overhaul`  
**Build Command:** `.\gradlew.bat :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin :app:lintDebug :app:assembleDebug :app:assembleRelease --console=plain`  
**Outcome:** `BUILD SUCCESSFUL in 6m 5s` (0 Kotlin compilation warnings, 0 Lint errors, `NewApi = 0` for `minSdk 21`..`targetSdk 35`)

---

## 1. Automated JVM Unit Tests (`:app:testDebugUnitTest`)

**Total:** 33 tests | **Passed:** 33 | **Failed:** 0 | **Errors:** 0 | **Skipped:** 0

| Test Suite | Tests | Passed | Scope Covered |
|---|---:|---:|---|
| [NetworkClientTest.kt](file:///D:/git_files/ARSD-Campus/app/src/test/java/com/arsdportal/core/NetworkClientTest.kt) | 3 | 3 | HTTPS-only enforcement (`http://` blocked for GET & POST), host-scoped & expiry-aware cookie restoration |
| [AttendancePlannerTest.kt](file:///D:/git_files/ARSD-Campus/app/src/test/java/com/arsdportal/data/AttendancePlannerTest.kt) | 7 | 7 | 0-held non-shortage handling, 67% boundary, exact safe-miss & must-attend math, custom 75% target, what-if projection, DU attendance marks slab, overall snapshot aggregation |
| [CollegeWebsiteAndExamsTest.kt](file:///D:/git_files/ARSD-Campus/app/src/test/java/com/arsdportal/data/CollegeWebsiteAndExamsTest.kt) | 13 | 13 | Official `announcements.aspx` HTML fixture parsing & deduplication, `time_table_academics.aspx` `.xlsx` link parsing, `scholarships.aspx`, `academic_calendar.aspx`, `help_desk.aspx`, native `XlsxWorkbookParser` (`<mergeCell>` + sharedStrings), revised exam sheet scoring & NEP-over-CBCS priority, DU PDF text extraction (hyphenated codes, slash/dot/textual dates, catalog extraction) & upcoming exam filtering, `SnapshotJson` & `ExamResult` round-trips, DU generic `"View datesheet ↗"` filename label extraction + `(H)/(P)` & PG matching, `exam.du.ac.in` notices, UG/PG syllabi, student societies, query-string URL preservation, sidebar-stripped article parsing with multi-image extraction, event `bannerUrl`, departments directory, eGyanKosh study notes, and DU QBank PYQ PDF parsing |
| [PortalParserTest.kt](file:///D:/git_files/ARSD-Campus/app/src/test/java/com/arsdportal/data/PortalParserTest.kt) | 6 | 6 | `strictInt()` decimal safety, `#lblcoursename` profile parsing, Theory/Practical separation & month deduplication, `#lblmsg` empty handling, `PaperDetails` + `Check_Student_Faculty_Details` merge, `Home.aspx` menu link parsing |
| [TimetableCodecTest.kt](file:///D:/git_files/ARSD-Campus/app/src/test/java/com/arsdportal/data/TimetableCodecTest.kt) | 4 | 4 | Strict `HH:mm` validation, 12h/24h formatting, minute-based chronological sorting, JSON & compressed QR share URI round-trip |

---

## 2. Instrumentation / Compose Accessibility UI Tests

- **File:** [AccessibilityAndNavigationUiTest.kt](file:///D:/git_files/ARSD-Campus/app/src/androidTest/java/com/arsdportal/AccessibilityAndNavigationUiTest.kt)
- **Compilation (`:app:compileDebugAndroidTestKotlin`):** **PASSED** (0 errors, 0 warnings)
- **Test Cases Written (7):**
  1. `bottomNavigationExposesNativeSelectionWithoutDuplicateStateDescription`
  2. `attendanceTabDoesNotDisplayPaperCode`
  3. `academicsSubTabsSwitchCleanlyWithDuplicatePortalRows`
  4. `secondaryRouteKeepsParentTabSelectedAndShowsBackButton`
  5. `accessibleSwitchRowUnifiesRoleAndToggleState`
  6. `loginScreenValidatesBlankFieldsAndTogglesPasswordVisibility`
  7. `firstLaunchOnboardingRequiresCheckboxBeforeAgree`
- **Device Execution Status:** **NOT EXECUTED** (`adb devices` returned 0 connected devices/emulators in this environment).

---

## 3. Static Analysis (`:app:lintDebug` & `:app:lintVitalRelease`)

- `:app:lintVitalRelease`: **PASSED**
- `:app:lintDebug`: **PASSED** (0 Errors, 31 Warnings, 0 `NewApi` compatibility errors across `minSdk = 21`..`targetSdk = 35`)

---

## 4. Build Outputs & Size Comparison

| Artifact | v1.5 Baseline | v2.3 Universal (API 21–35) | Change |
|---|---:|---:|---:|
| **Debug APK** ([app-debug.apk](file:///D:/git_files/ARSD-Campus/app/build/outputs/apk/debug/app-debug.apk)) | 20,389,677 bytes (~19.45 MB) | 20,860,651 bytes (~19.89 MB) | +0.45 MB |
| **Signed Release APK** ([app-release.apk](file:///D:/git_files/ARSD-Campus/app/build/outputs/apk/release/app-release.apk)) | 17,062,428 bytes (~16.27 MB) | **8,897,266 bytes (~8.49 MB)** | **-47.9% (-8.17 MB)** |

---

## 5. Pending / Not Performed in This Environment

1. **Authenticated Student Portal End-to-End Test:** Could not run live sign-in against `https://arsdcollege.in/Internet/Student/Login.aspx` because no authorized test student credentials were provided.
2. **Live TalkBack & Device Instrumentation Run:** Could not execute `:app:connectedDebugAndroidTest` or manual TalkBack swipe/focus testing because no Android emulator or physical device was attached. See [ACCESSIBILITY_TEST_CHECKLIST.md](file:///D:/git_files/ARSD-Campus/docs/ACCESSIBILITY_TEST_CHECKLIST.md).
