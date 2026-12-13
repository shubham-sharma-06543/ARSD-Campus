# ARSD Campus v2.0 — Architecture

## 1. Architectural Overview

ARSD Campus v2.0 follows a layered, package-by-feature architecture inside `com.arsdportal`:

```
app/src/main/java/com/arsdportal/
├── MainActivity.kt              # Single FragmentActivity host, edge-to-edge, deep-link handling, BiometricPrompt
├── AppViewModel.kt              # Central state machine, navigation back stack, job lifecycle, notifications
├── core/
│   └── NetworkClient.kt         # HTTPS-only client, host-scoped cookie jar, timeouts, status validation
├── data/
│   ├── Models.kt                # Domain models (Profile, PaperAttendance, MarksRow, ClassSlot, CollegeNotice, etc.)
│   ├── PortalClient.kt          # ASP.NET WebForms login, hidden-field POST/GET, session detection
│   ├── PortalParser.kt          # Jsoup HTML parser (profile, multi-type attendance, marks, classTest, papers+faculty)
│   ├── PortalRepository.kt      # Cache-first coordination, 6h TTL, partial-failure resilience, logout epoch guard
│   ├── CollegeWebsiteClient.kt  # Public Jsoup scrapers for arsdcollege.ac.in notices & dept timetables
│   ├── ExamsRepository.kt       # Dynamic DU datesheet index discovery & PdfBox parsing on Dispatchers.IO
│   ├── AttendancePlanner.kt     # Pure 67%/configurable threshold math, safe skips, required classes, DU marks slab
│   ├── TimetableCodec.kt        # Minute-based sorting, strict HH:mm validation, Deflater/Base64Url QR share URI
│   ├── SecureStore.kt           # AES-256 EncryptedSharedPreferences + SnapshotJson serializer
│   └── PdfExporter.kt           # Dispatchers.IO PDF summary generator
├── ui/
│   ├── theme/Theme.kt           # Material 3 Light/Dark/System + High Contrast color schemes & typography
│   ├── components/CommonUi.kt   # Shared surfaces, accessible switch/action rows, QR bitmap generator
│   ├── navigation/AppScaffold.kt# 5-tab Material 3 NavigationBar + BackHandler + secondary route Up navigation
│   ├── login/LoginScreen.kt     # Accessible login form with validation, autofill-friendly fields, password toggle
│   ├── home/HomeScreen.kt       # Daily student dashboard
│   ├── attendance/AttendanceScreens.kt # Compact subject list + SubjectDetail with What-If planner & monthly grid
│   ├── academics/AcademicsScreen.kt    # Segmented Timetable, Marks, Papers & Faculty, and Exams tabs
│   ├── notices/NoticesScreen.kt        # Official arsdcollege.ac.in notices with search & category filter
│   └── profile/ProfileScreens.kt       # Profile, Settings, Campus Links, About & Logout
└── widget/
    └── AttendanceWidget.kt      # Launcher widget synchronized with login, biometric lock, and logout
```

---

## 2. Data & Synchronization Flow

1. **Authentication:** `PortalClient.login()` fetches `Login.aspx`, captures ASP.NET hidden fields (`__VIEWSTATE`, `__VIEWSTATEGENERATOR`, `__EVENTVALIDATION`), submits credentials over HTTPS, and handles both `Home.aspx` and `Update_Mandatory_Basic_Details.aspx` redirects.
2. **Partial-Failure Resilience:** `PortalRepository.fetchSnapshot()` fetches Profile + Attendance (`'TE'`, `'PE'`, `'TU'` dynamically via `#ddlpapertype`), then independently fetches Marks, Class Tests, Papers (`PaperDetails.aspx`), Faculty (`Check_Student_Faculty_Details.aspx`), Mentor, and Tentative Exam Form. Optional page failures record concise warnings without discarding core records or cached snapshots.
3. **Cache & TTL:**
   - Portal snapshot auto-refreshes on `ON_RESUME` only if older than **6 hours** (`AUTO_SYNC_TTL_MS`), preventing portal hammering.
   - Official notices (`arsdcollege.ac.in/announcements.aspx`) cache for **1 hour** (`NOTICES_TTL_MS`).
   - DU exam date sheets cache for **12 hours** (`CACHE_TTL_MS`) with manual refresh always available.
4. **Logout Isolation:** `PortalRepository.signOut()` increments `sessionEpoch` before clearing storage so any in-flight network call discards its result and never writes previous-student data after logout. `AttendanceWidget.refresh()` runs immediately after sign-out.
