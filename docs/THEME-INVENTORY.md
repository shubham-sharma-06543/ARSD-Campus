# Screen inventory, under the theme system

Every screen a student can reach, what it is built from, and what the theme system does and does
not reach yet. The numbers in the last section are counted from the code, not estimated.

## How to read the status

- **Themed** - every colour, corner and text style comes from the theme. Nothing to do.
- **Partly** - reads the theme for most of it, but has a colour, a fixed size or a layout that
  will not survive a different palette or a large font.
- **Owed a look** - nothing wrong known, but nobody has looked at it in the new themes yet.

## Screens

| Screen | File | What it is built from | Status |
| --- | --- | --- | --- |
| Welcome, 3 pages | `ui/onboarding/OnboardingScreen.kt` | Its own page layout, `CleanSurfaceCard` for the panels | Owed a look |
| Login | `ui/login/LoginScreen.kt` | Own layout, theme dropdown, `CleanSurfaceCard` | Owed a look |
| App lock | `ui/login/LoginScreen.kt` (AppLockScreen) | Own layout | Owed a look |
| Home | `ui/home/HomeScreen.kt` | Header card (theme `hero`), `CleanSurfaceCard`, banners, photo strip | Themed except the photo strip |
| Home banners | `ui/home/HomeBanners.kt` | Own cards, fixed heights | Partly |
| Attendance list | `ui/attendance/AttendanceScreens.kt` | `CleanSurfaceCard`, semantic success/warning | Themed |
| Subject detail | `ui/attendance/AttendanceScreens.kt` | Cards, progress bars, month grid | Partly (grid has fixed cell sizes) |
| Academics, 7 tabs | `ui/academics/*.kt` | Tab row, cards, tables, dialogs | Partly (tables and the tab row have fixed heights) |
| Updates and Notices | `ui/feed/NoticesWithChannel.kt`, `ui/feed/FeedPostView.kt` | Cards, chips, post dialog | Partly (post media has fixed heights) |
| You (profile) | `ui/profile/ProfileScreen.kt` | Identity card, rows, record dialog | Themed |
| Settings | `ui/profile/SettingsScreen.kt` | Sections of `CleanSurfaceCard`, switch rows, chips | Themed |
| Diagnostics | `ui/profile/DiagnosticsSection.kt` | Rows inside Settings | Owed a look |
| Themes (new) | `ui/theme/ThemeGallery.kt` | Live previews per theme | Themed by construction |
| Campus services | `ui/profile/CampusLinksScreen.kt`, `CampusDirectoryScreens.kt` | Cards, chips, lists | Owed a look |
| Scholarships, calendar, help desk, societies | `ui/profile/*.kt` | Lists and cards | Owed a look |
| About | `ui/profile/AboutScreen.kt`, `BrandLockup.kt` | Own layout, crest image | Owed a look |
| Legal screens (9) | `ui/profile/LegalScreen.kt` | One shared scroll of text | Themed |
| Document viewer | `ui/viewer/DocumentViewerScreen.kt` | PDF pages, own toolbar | Partly (page background is white by design) |
| In-app web | `ui/viewer/InAppWebScreen.kt` | WebView chrome | Owed a look |
| Update dialog | `ui/components/UpdateDialog.kt` | Dialog with its own cards | Partly |

## Shared components

| Component | Where | Status |
| --- | --- | --- |
| `CleanSurfaceCard` | `components/CommonUi.kt` | Themed: edge, fill and lift come from the theme |
| `CompactActionRow`, `SectionHeader`, `SubtleDivider` | `components/CommonUi.kt` | Themed |
| `AccessibleSwitchRow`, `CompactDropdownSelector` | `components/CommonUi.kt` | Themed |
| `DecorativeProgressBar` | `components/CommonUi.kt` | Themed, and its animation now obeys reduce motion |
| `LoadingLine`, `PortalStatusBanners` | `components/CommonUi.kt` | Themed |
| `TappableIconButton` | `components/CommonUi.kt` | Themed; 48dp fixed on purpose |
| Tab bar, side rail, top bar | `ui/navigation/AppScaffold.kt` | Themed, including the per-theme icon style |

## What the code says about small screens and large fonts

Counted across `app/src/main/java/com/arsdportal/ui`:

- **161** fixed `height(n.dp)` calls. A fixed height is the thing that clips at a large font
  scale, and the ones inside rows of text are the ones to look at first.
- **29** `maxLines = 1` labels. Each is a place where a long title is cut rather than wrapped.
- **749** literal `n.dp` values in screens, against a `Spacing` scale that exists for exactly this.
  Most are harmless one-offs (a 1dp divider); the ones that are not are the spacing decisions that
  make a screen look assembled rather than designed.
- The app already adapts at `screenWidthDp >= 600` with a navigation rail, and the tab bar wraps
  its labels instead of hiding them.

## What the renders cover

- `renderpass/RenderDirect`: home, attendance, timetable, updates (light and dark), exams, You,
  channel, every theme on Home, and the picker at normal size, at 2x text and with high contrast.
- `audit/AuditTapTargets`: welcome (3 pages, normal and 2x), login (normal and 2x), home (normal,
  2x, narrow-and-large, landscape), notices, exams, marks, papers, updates, photo strip, empty
  states for four screens, and You at 2x.
