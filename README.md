# ARSD Campus

[![Android CI](https://github.com/shubham-sharma-06543/ARSD-Campus/actions/workflows/ci.yml/badge.svg)](https://github.com/shubham-sharma-06543/ARSD-Campus/actions/workflows/ci.yml)
[![Latest Release](https://img.shields.io/github/v/release/shubham-sharma-06543/ARSD-Campus?label=Release)](https://github.com/shubham-sharma-06543/ARSD-Campus/releases/latest)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
![Android Min SDK 21](https://img.shields.io/badge/Android-5.0%2B%20(API%2021--35)-3DDC84)

An independent, privacy-first, offline-capable Android companion app for students of **Atma Ram Sanatan Dharma College (ARSD), University of Delhi**, built natively with **Kotlin** and **Jetpack Compose (Material 3)**.

ARSD Campus brings your student portal attendance, internal marks, timetable, NEP 2022/UGCF college Excel timetables, DU exam date sheets, syllabi, study notes, previous year question papers, and official notices together in one clean native app — with **zero intermediary servers**.

> **Download:** Get the latest signed APK from [**GitHub Releases**](https://github.com/shubham-sharma-06543/ARSD-Campus/releases/latest) or update directly inside the app via **Profile → Settings → App updates & GitHub**.

---

## Disclaimer (Please Read)

- **Unofficial Student Project:** ARSD Campus is an independent open-source project built by **Shubham Sharma** to make campus life easier and more accessible. It is **not** officially affiliated with, endorsed by, or maintained by **Atma Ram Sanatan Dharma College** or the **University of Delhi**.
- **Verify Official Records:** Always cross-check critical deadlines, exam forms, attendance shortages, fee receipts, and final results on the official [ARSD College Website](https://arsdcollege.ac.in/), [ARSD Student Portal](https://arsdcollege.in/Internet/Student/Login.aspx), and [DU Examination Portal](https://exam.du.ac.in/).
- **Direct Connection Only:** Your login credentials and academic data stay strictly on your device and connect directly to official college/university websites over HTTPS. No developer server or analytics tracker ever receives your password or personal records.
- **Notice to College Administration:** This client simply renders publicly accessible pages and your own authenticated student portal session in an accessible mobile interface. If any authorized college representative has concerns, please reach out via email at `shubham.ss06543@gmail.com` or open an issue on GitHub.

---

## Killer Features

### 1. Native Student Portal Sync (Direct HTTPS)
- Sign in directly to the ARSD student portal (`arsdcollege.in/Internet/Student/`) — zero third-party backend, zero data collection.
- Smart offline cache lets you view your last synced attendance, marks, timetable, notices, and documents even with zero internet connectivity.
- Export your complete Attendance & Marks summary as a clean **offline PDF report**.

### 2. Smart Attendance Tracker & Interactive What-If Calculator
- Animated overall attendance ring with automatic **Internal Assessment (IA) Bonus Marks** estimate (`out of 6`).
- Detailed subject-wise breakdown for **Theory**, **Practical**, **Tutorial**, and **Benefit Lectures** (Medical, ECA, Sports, NCC, NSS).
- Filter subjects (`All`, `Below Target`, `Theory`, `Practical`, `Tutorial`), sort (`Lowest First`, `Highest First`, `A–Z`), or search instantly.
- **Interactive What-If Predictor:** Use `+` / `−` steppers to simulate attending or missing upcoming classes against configurable targets (`67%`, `75%`, `85%`).
- **Home Screen Attendance Widget:** Check your overall percentage right from your Android launcher.

### 3. Auto Timetable (Beta) — NEP 2022 / Official Excel Parser
- Automatically detects the active academic year & semester parity (**July** / **January** cycle).
- Fetches and parses official ARSD department `.xlsx` timetables natively on-device using an in-house XML/ZIP workbook parser (`XlsxWorkbookParser` + `CourseTimetableEngine`) — no external servers or heavy AI libraries needed.
- Matches your course, semester, section, and merges common **GE / SEC / VAC / AEC (EVS)** schedules with teacher names, room numbers, and timings, letting you preview and import into your personal timetable in one tap.

### 4. Complete Academics Hub (7 Native Sub-Tabs)
- **Timetable:** Personal weekly schedule with Day/Week views, live "Now / Upcoming / Done" timing indicators, QR code & deep-link (`arsdcampus://timetable`) timetable sharing with classmates, and official department sheet links.
- **Auto (Beta):** Course-matched automated timetable builder from live college `.xlsx` workbooks.
- **Marks:** Internal Assessment, Tutorial, Class Test, and Assignment marks matched cleanly per paper.
- **Papers & Faculty:** Combined registered paper list, subject teachers, mentor details, and tentative exam form choices.
- **Syllabus:** NEP-UGCF / DU syllabus search automatically matched to your course & semester, opening PDFs natively inside the app.
- **Notes & PYQs:** Search study materials and University of Delhi Question Bank papers tailored to your subjects.
- **Exams:** Live **DU UG Date Sheets** extracted from `exam.du.ac.in`, highlighting exams matching your subjects with countdowns.

### 5. Official Notices & Built-In Document Viewer
- Unified feed combining **ARSD College** announcements and **DU Examination Branch** circulars.
- Filter by category (`Exams`, `Fees`, `Scholarships`, `Time Table`, `Events`, `General`) or source (`All`, `Unread`, `ARSD`, `DU`), with **"For you"** badges when a notice mentions your course.
- Native **In-App PDF, Article, Image, and Web Portal Viewer** so you rarely need to leave the app to read circulars, syllabi, or prospectus PDFs.

### 6. Campus Utilities, Accessibility & In-App GitHub Updater
- **Campus Utilities:** Academic Calendar & Holiday list, Live College Help Desk (one-tap call/email), Scholarships & Prizes directory, Societies & Clubs list, Department Directory, and Student Guide.
- **Accessibility & Personalization:** Designed carefully for TalkBack & screen readers (semantic headings, grouped hero cards, zero annoying live-region spam), **Light / Dark / System** themes, **High Contrast** mode, and optional **Biometric / Device PIN App Lock**.
- **Built-In GitHub Auto-Updater:** Checks GitHub Releases directly from the app, shows formatted "What's New" release notes, streams APK downloads with a live progress bar, verifies APK integrity (`PK` ZIP header + SHA-256 checksum when provided by GitHub), and launches Android's package installer cleanly via `FileProvider`.

---

## Tech Stack

- **Language:** Kotlin (JVM 17)
- **UI:** Jetpack Compose (Material 3), Navigation/Backstack, Compose Animations, Android AppWidget
- **Security:** `androidx.security:security-crypto` (`EncryptedSharedPreferences` backed by Android Keystore AES-256), `androidx.biometric`, strict HTTPS (`cleartextTrafficPermitted="false"`)
- **Parsing & Docs:** `jsoup` (HTML), `pdfbox-android` (on-device PDF text & page rendering), custom pure-Kotlin `.xlsx` workbook parser (`ZipInputStream` + `XmlPullParser`), `zxing` (QR sharing)
- **Testing:** JUnit 4 + Kotlin Coroutines Test + Compose UI Accessibility & Navigation tests

---

## Security & How Automated Releases Work Without Exposing Keys

Signing keys (`*.jks`, `*.keystore`, `keystore.properties`) are **strictly gitignored** and **never uploaded to the repository**.

Instead, release signing runs securely via **GitHub Actions Encrypted Secrets**:
1. Pushing a release tag (e.g. `v1.0`, `v1.1`) triggers [`.github/workflows/release.yml`](.github/workflows/release.yml).
2. The workflow temporarily decodes the release keystore from GitHub Secrets (`ARSD_KEYSTORE_BASE64`, `ARSD_KEYSTORE_PASS`, `ARSD_KEY_ALIAS`, `ARSD_KEY_PASS`) on an isolated runner, runs all unit tests, builds & signs the APK, computes `SHA256SUMS.txt`, deletes the temporary keystore (`if: always()`), and publishes the signed APK to **GitHub Releases**.
3. Because every release uses the same signing key safely stored in GitHub Secrets, Android users can upgrade seamlessly from `v1.0` to future releases right inside the app without uninstalling!

---

## Build Locally

### Prerequisites
- **JDK 17** (Temurin / Adoptium)
- **Android SDK** (`compileSdk = 35`)
- Create `local.properties` in the project root:
  ```properties
  sdk.dir=C:/path/to/Android/Sdk
  ```

### Commands
```bash
# Run all JVM unit tests
./gradlew :app:testDebugUnitTest

# Compile Android instrumentation tests
./gradlew :app:compileDebugAndroidTestKotlin

# Build Debug APK
./gradlew :app:assembleDebug

# Build Signed Release APK (copy app/keystore.properties.example -> app/keystore.properties first)
./gradlew :app:assembleRelease
```

---

## Contributing & License

Pull requests, bug reports, accessibility improvements, and course timetable edge-case fixes are very welcome!

Licensed under the [**MIT License**](LICENSE) — free for students and open-source contributors.

Built with care by [**Shubham Sharma**](https://github.com/shubham-sharma-06543).
