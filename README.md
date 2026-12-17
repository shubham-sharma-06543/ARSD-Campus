# ARSD Campus

[![Android CI](https://github.com/shubham-sharma-06543/ARSD-Campus/actions/workflows/ci.yml/badge.svg)](https://github.com/shubham-sharma-06543/ARSD-Campus/actions/workflows/ci.yml)
[![Latest Release](https://img.shields.io/github/v/release/shubham-sharma-06543/ARSD-Campus?label=Release)](https://github.com/shubham-sharma-06543/ARSD-Campus/releases/latest)
[![License: AGPL v3](https://img.shields.io/badge/License-AGPL_v3-blue.svg)](LICENSE)
![Android 6.0+](https://img.shields.io/badge/Android-6.0%2B%20(API%2023--35)-3DDC84)

An Android app for students of Atma Ram Sanatan Dharma College, University of Delhi. It shows
attendance, marks, timetable, exam dates, syllabi and papers from the college's own student
portal, in one place, and keeps the last copy on the phone so it opens without a connection.

Kotlin and Jetpack Compose. One APK for every phone: no native libraries, no splits.

> **Download:** the latest signed APK is on [GitHub Releases](https://github.com/shubham-sharma-06543/ARSD-Campus/releases/latest), or update from inside the app.

## Licence, in plain words

You may use this app, change it and share it. If you pass it on, or run it as a service, your changes have to stay open under the same licence. The college's name and crest are not covered by this licence and remain the college's.

The full terms are in `LICENSE`. The name and crest are covered by `TRADEMARKS.md`. Pictures and other outside material the app ships are listed, with where each came from, in `docs/THIRD_PARTY_ASSETS.md`.

## Not an official app

ARSD Campus is a personal student project by **Shubham Sharma**. It is not affiliated with,
endorsed by, or maintained by Atma Ram Sanatan Dharma College or the University of Delhi. The
college's name and crest belong to the college; the crest appears on the About screen only to say
which college the app is for.

For anything that changes your record, the college's own pages are the authority, and the app
opens them for you signed in.

## What it does

- **Portal data.** Attendance with a what-if planner, internal marks, the timetable (including the
  NEP/UGCF spreadsheets the college publishes), exam dates, syllabi and previous year papers, all
  read from the portal through your own session.
- **Offline.** The last copy of each of those stays on the phone, so the app opens and reads
  without a connection. Exports an attendance and marks report as a PDF.
- **Notices.** The college's public notices, read from its website.
- **Updates.** The app checks GitHub for a newer version and installs it over itself, signed with
  the same key as every release so far.

## What it stores, and where it goes

Everything about a student stays on the phone, encrypted with keys that live in the Android
keystore and cannot be read out of it:

| What | Where it is handled |
| --- | --- |
| Roll number, name, portal password, session cookies, academic record | `data/SecureStore.kt` |
| Photograph | `data/ProfileImages.kt` |
| Saved portal documents | the document cache in `data/SecureStore.kt` |
| Local crash note (plain file, app-private) | `data/CrashLog.kt` |

Requests leave the phone for the college's sites and `du.ac.in` (as the student's own session,
`core/NetworkClient.kt`), for GitHub (update check and the public feed file,
`data/AppUpdater.kt`, `data/CollegeFeedParser.kt`), and to a small notification server, for the
notification token, only when the phone's notification permission is granted
(`notifications/PushRegistration.kt`).

There is no analytics, no advertising and no crash reporting service. The dependencies are listed
in `app/build.gradle.kts` and nothing else is in the build.

Signing out deletes the record, the photograph, the saved documents, the crash note and the
notification token.

## Build

```bash
./gradlew :app:assembleRelease     # signed release, needs the keystore properties
./gradlew :app:testDebugUnitTest   # unit tests, including the screen audit harness
```

The release build needs `keystore.properties` and the keystore file; neither is in this
repository, and no key or password is committed.

## Licence

GNU Affero General Public License v3.0 (AGPL-3.0). The full text is in `LICENSE`. Copyright 2026 Shubham Sharma.

The licence covers the code in this repository. It does not cover the college's name or crest, which belong to the college and are described in `TRADEMARKS.md`, and it does not cover outside material the app ships, which is listed in `docs/THIRD_PARTY_ASSETS.md`.
