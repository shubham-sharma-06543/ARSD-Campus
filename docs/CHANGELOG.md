# Changelog

## [4.3.0] - 2026-12-19 (Updates that finish on their own)

### Changed
- **The update installs itself**: on Android 12 and later the app now installs its own update without a confirmation, and the prompt says plainly which of the two will happen on this phone.
- **Every step is named**: checking, downloading with real speed and time left, checking the file, installing, and done. Nothing is carried by a spinner alone.
- **A stopped download carries on**: closing the app or losing the network no longer throws away what was already downloaded. The prompt says where it stopped and continues from there.
- **One permissions screen**: every permission the app uses is listed in Settings with what it enables, what stops working without it, and its current state. Each one can be changed from there.

### Fixed
- **Not enough space is caught before the download**, not after it, and the message gives the space needed and the space free.
- **A release whose version cannot be read** now says so instead of quietly reporting the app as up to date.
- **After an update, the app can come back on its own**: on Android 14 and later the app asks once for the setting that allows it, and always leaves a notification as the fallback.
- **The update bar appears on every screen and every open**, so an update is never silently missed.

## [4.2.1] - 2026-12-19 (Accurate Exam Date Sheets)

### Fixed
- **Only your current registered papers are checked for exam dates**: Upcoming semester selections (such as pre-selected SEC/VAC subjects) and older records no longer appear in your exam dates.
- **Subjects without a date sheet are skipped cleanly**: Practical, project, or other subjects without a written university exam are skipped instead of showing an unmatched warning card.
- **Better date sheet & syllabus accuracy**: Improved matching for multi-semester date sheet rows (`1/3/5`), improved NEP date sheet ordering, and automatic cleanup of old cached exam lists after updating.

## [4.2.0] - 2026-12-19 (Custom Themes, Live Results & Stability Upgrade)

### Added
- **5 Color Themes & Auto Day/Night Mode**: Pick your favorite look (**Campus**, **Monsoon**, **Terracotta**, **Saffron**, or **Indigo**) in Settings, or turn on automatic Light-by-day and Dark-by-night switching.
- **Live University Results**: View your semester SGPA, CGPA, and result status directly inside the **Academics** tab.
- **Live Campus & Student Guides**: Campus facilities, student committees, and the well-being centre now load live from the official ARSD website instead of fixed pages.

### Improved
- **Cleaner Visual Look & App Icon**: Refreshed the app icon, consistent rounded icons across all screens, responsive menus at large font sizes, and clearer, simpler English across every screen.
- **India Time (IST) Everywhere**: Home greetings, next-class cards, and campus events always stay accurate in Indian Standard Time (`IST`), no matter your phone timezone.
- **More Degree Support**: Automatic timetables, datesheets, and past question papers now work smoothly for **BBA**, **BMS**, **B.Voc**, and **M.Sc** students too.
- **Better Performance & Battery Life**: Screens refresh smartly only when data is out of date, keeping loading fast and battery usage low.

### Fixed
- **Crash & Reliability Fixes**: Improved PDF loading safety, large Excel timetable parsing, January–February exam folder lookup, safe logout cleanup, and Android 6+ download compatibility.
- **Share & Contact Alerts**: Shows a helpful message if no email, phone, or share app is available on the phone.

## [4.1.3] - 2026-12-18 (Community Links, Brand Icons, TalkBack Refresh & Notices Fix)

### Fixed
- **Notices tab stays selected after reading a notice**: Opening a notice or PDF from Updates -> Notices and pressing Back no longer switches back to the first Updates channel tab.
- **Home Hero freshness chip & TalkBack refresh**: Removed the visible circular Refresh button from the Home Hero card for a cleaner visual header while keeping a visually hidden, TalkBack-focusable 48 dp Refresh control announcing the exact last updated time (`Refresh, last updated ...` / `Refresh, not synced yet`) alongside a non-truncating right-aligned `Updated` pill and existing pull-to-refresh.

### Added
- **Top Bar brand badges & expanded Portals, Channels and Developer menu**: Added custom vector icons for DU Samarth, Telegram, WhatsApp, Instagram, LinkedIn and GitHub, integrated **ARSD Campus Updates** (`t.me`), **ARSD DIGITAL Helpdesk** (`WhatsApp Group`), and **ARSD DIGITAL** (`@arsd_digital` on Instagram), and added Shubham Sharma's developer links right inside the quick-access menu.
- **Consistent icons across You, Settings, About, Campus Links, Help & Diagnostics**, making every list row scannable at a glance.

## [4.1.2] - 2026-12-18 (ARSD College Crest Icon & Developer Links)

### Changed
- **ARSD College crest icon in the top bar and official links menu**, replacing the generic globe website icon with the college's circular crest avatar for one-tap access to arsdcollege.ac.in.
- **Upgraded About the Developer section** with direct one-tap links and handles for Shubham Sharma's Portfolio (`shubham-sharma-06543.github.io`), Instagram (`@btw.shub.544`), LinkedIn (`in/shubham-sharma-fullstack`), GitHub, Telegram, and developer email with copy fallback.

## [4.1.1] - 2026-12-18 (Full Stability, Parser, Updater & Accessibility Audit)

### Fixed
- **Safer portal sign-in and background updates**: Harder host/redirect checks, safer post-logout task cancellation, clearer in-app update error messages, automatic versioned APK cleanup, and fallback prompts when update notifications are turned off.
- **More accurate exam date sheets, class test marks, PYQs and timetables**: Normalized semester tokens (`Sem 5`, `V`, `5th`) during datesheet parsing, safer Class Test/Assignment table column matching, multi-paper fuzzy matching for PYQs, word-boundary timetable workbook matching without false degree matches, and preserved uncoded paper names.
- **Cleaner TalkBack navigation and large-font layouts**: Fixed nested TalkBack focus stops on Notices and Attendance cards, prevented narrow-screen dropdown crushes across Login, Attendance, Settings and Campus Links, added system-bar insets and PDF render error fallbacks, and fixed a Hindi college name typo.

## [4.1.0] - 2026-12-18 (College Attendance Figures, Regular-Only Datesheets & Eye-Comfort Light Mode)

### Added
- **Official portals and community channels right from the top bar and Campus Links**, giving one-tap access to the ARSD College website, ARSD Student Portal, DU Samarth Portal, Telegram channel and WhatsApp channel with full 48 dp touch targets and TalkBack descriptions.
- **College header and student avatar restored at the top of Home**, showing Atma Ram Sanatan Dharma College above your greeting alongside your profile picture or initials.

### Changed
- **Eye-comfort Light Mode**, replacing harsh stark white surfaces with warm low-glare paper neutrals while preserving High Contrast and Dark modes untouched.

### Fixed
- **Each paper type now keeps the college's own attendance percentage** (Theory, Practical, Tutorial shown separately with two decimals as printed on the portal), while keeping the app's combined count clearly labelled underneath for target planning across Home, Attendance, the widget, PDF export and weekly digest.
- **DU datesheets stay Regular-only and free of duplicate papers**, filtering out SOL-only, NCWEB-only, Repeater, Ex-Student, Reappear, Improvement and Essential Repeat / Clash duplicates so every subject keeps its single true regular exam date.

## [4.0.0] - 2026-12-18 (Complete Redesign, Faster Sync & Splash Fix)

Tested and reviewed with Ankit Pal, who spotted the app-opening splash logo clipping and quality issue fixed in this release.

### Added
- **Redesigned welcome, sign-in, Home, Attendance, Academics, Notices and You screens** in clean plain English with clear visual hierarchy, progress rings, score progress bars, exam countdown badges and consistent 48 dp touch targets across the entire app.
- **Full TalkBack custom actions across every tab**, including one-swipe actions to open/share notices, edit/delete timetable classes, import auto timetables, refresh marks, add exams to calendar and adjust what-if attendance counts without extra clicks.
- **Rate-limit fallback and ETag caching for app updates**, so checking for new versions keeps working reliably even on shared college Wi-Fi.
- **Crisp vector splash emblem for app opening**, paired with proper light and dark launch backgrounds so the opening logo never blurs or clips on any screen size (thanks to Ankit Pal for spotting this).

### Fixed
- **Sign-in stays responsive after offline checks or security certificate errors**, and saved session prompts prefill your remembered roll number and name cleanly.
- **Exams tab no longer marks matched papers as missing or duplicates fallback rows**, and fixes singular/plural sheet count text.
- **Background sync and notification warnings now honour the record-changes alert toggle**, and offline retries continue keeping saved exam reminders and widgets updated.
- **Update dialog no longer loops layout measurement** and keeps download progress and Install controls reachable on small screens at 2x text sizes.
- **Duplicate portal rows across Marks, Papers, Attendance, Notices and Campus directories** use stable composite keys so switching tabs or filtering never crashes.

## [2.5.35] - 2026-12-16 (Eight Things That Were Wrong)

### Fixed
- **Updates opens on something for every student.** The app read the channel feed only for the 2026 first-year batch, so a second- or third-year student landed on an empty tab while the app's own channel had posts for them. The feed is now read for everyone, and only the college's own first-year channel is kept to that batch. The section names say which feed each one is.
- **A failed read no longer says the college posted nothing.** When the channel could not be read, the tab said "this channel has not posted anything yet". It now says what actually happened and offers one tap to try again, on Updates and on Home.
- **Every error is in words a student can use.** Status codes, file names and programming words are gone from the screens ("The college's site is having a problem of its own. Try again in a few minutes."). The details stay in the local log, where a bug report can find them.
- **The Coming Soon tab is gone,** and so is the welcome page that promised it. A shipped app carries no placeholder.
- **The bottom bar and the Updates sections keep their names at a large text size.** The names used to be hidden or cut in half from one and a half times text; they now wrap and the bar grows to hold them.
- **Signing out clears the notifications already in the tray,** so the last student's attendance and exam lines do not stay on the lock screen.
- **The two notification switches now do what they say.** Attendance shortage and summary alerts, and exam reminders, were on out of the box while nothing ever ran to send them. Each one now starts its own background check: the interval you set, or twice a day when you leave it off.
- **Two lines in the privacy policy are corrected.** It names the file that actually reads the feed, and the address of the notification server.

## [2.5.34] - 2026-12-16 (Your Password Stays With The College)

### Fixed
- **Your sign-in details can no longer be sent to another site.** The form that carries the roll number, the name and the password is now only ever posted to the college's own hosts, and a redirect can no longer carry it to a different address. Before, a page or a redirect naming another host could have taken the password there.
- **Signing out takes the notification token off the server, not only off Firebase.** The app tells the server to forget the token before it clears the phone, and a failed call does not hold up the sign-out.

## [2.5.33] - 2026-12-16 (Everything Stays Where You Left It)

### Fixed
- **Turning the phone no longer throws away what you were doing.** A dialog you had open, the tab you had chosen, a post you were reading, the picture list, and a timetable slot you were half way through typing all stay where they were. Before, a rotation closed the dialog, emptied the form, and a slot you were editing came back as a new one.
- **Every picture on Home answers a tap.** The three pictures in the strip were cards that showed a ripple and did nothing at all. A tap opens the picture list.
- **The class form says what is wrong where you can see it.** At the largest text size the message about a missing subject sat below the fold, so Save looked like it did nothing.
- **A picture caption stops breaking its words in the middle.** At the largest text size the cards in the strip are wider, so the words fit.
- **A closed page, and a widget that cannot draw, can no longer close the app.**

## [2.5.32] - 2026-12-16 (A New Face, And A Screen That Says It Is Working)

### Changed
- **A new app icon.** The cap, the ARSD letters and the book, drawn clean in white on one flat purple, sitting inside the safe area so no launcher shape can cut into them. The square and round icons for older phones are drawn separately, and the single-colour layer is unchanged.
- **The welcome pages show the app instead of describing it.** The first page draws a real day: three classes, their times, the attendance figure. The second page puts a mark beside each of the five things the app is given. The third introduces the part that waits on the college's approval, with the Coming Soon label beside the sentence about it, and the address no longer wraps three ways.

### Fixed
- **Screens that wait now say they are waiting.** Reading the channel showed a still line of text with nothing moving, and the college directory screens showed a bar with nothing said. Both now show a progress line with words, and the words are announced once when the wait starts, so a slow screen no longer looks like a frozen one.

## [2.5.31] - 2026-12-16 (Pictures In Their Place)

### Changed
- **The pictures have left the Updates tab.** They sat above the notices, so reaching a notice meant going past every photo first. Updates is notices, posts and achievements again, and nothing is in the way.
- **The pictures are on Home, at the very end,** as a short strip with a "See all" button. "See all" opens the whole set as a list of rows, one picture and its caption at a time, never a grid. Nothing advances on its own, and each picture is one stop in the reading order.

## [2.5.30] - 2026-12-16 (Who Helped, And How Fast It Opens)

Designed and tested with Ankit Pal, who suggested the campus photo idea, the outside sources idea and the startup work, and who reviewed the design.

### Added
- **Fifteen campus pictures ship inside the app.** They are in the Updates photo strip from a first install, in order, with a caption written for each one, and no connection needed. Pictures published on the app's own channel appear above them.
- **A Credits and testers page,** its own row in the You tab, naming Ankit Pal and what he contributed.
- **The app now times its own start.** Settings, under diagnostics, shows how long the last launch took on this phone, from tapping the icon to the app being on screen, and the slowest of the last five. It is measured on the phone and kept there; nothing is sent anywhere.

### Fixed
- **A stray line at the top of this changelog is gone.**

## [2.5.29] - 2026-12-16 (It Starts On Its Own Icon)

Designed and tested with Ankit Pal, who suggested the campus photo idea, the outside sources idea and the startup work, and who reviewed the design.

### Added
- **The phone's own splash screen.** Tapping the icon now shows the app's icon on the app's own background from the first moment, instead of a blank window, and it leaves the instant the app can draw. Nothing waits on purpose.
- **A campus photo strip at the top of Updates.** Pictures published on the app's own channel, each with the caption written for it. A picture with no caption is not shown at all. A photo keeps its own shape: it is fitted inside a 16:9 window and letterboxed rather than cropped, so nothing is cut off. "See all" shows the full set as a plain list.
- **Three pictures at the end of Home,** under "Campus in pictures", and nothing else on Home changes.
- **An achievements strip** above the posts on Updates: a post that uses the word achievement appears as a card with its words and its date.
## [2.5.28] - 2026-12-16 (Nothing Cut Off)

### Fixed
- **The welcome pages scroll when the words need more room.** With a large text size, the second page ended mid-sentence behind the dots and the Next button, and the last two items could not be reached at all. The page now scrolls, and the dots and the button stay outside it, so nothing is ever drawn over a sentence.
- **The You tab leaves a little room at the bottom,** so the last row ends above the tab bar instead of against it.

### Changed
- **The build draws each welcome page at the normal text size and at the largest one,** so a page that runs out of room is caught here instead of on your phone.
 origin/main

## [2.5.27] - 2026-12-16 (Plain Words)

### Changed
- **The welcome screen is three short pages.** What the app does, what it takes from you and why, one line per item, and that the whole app is open source with a button that opens the repository. Skip on every page, dots for position, and it shows once.
- **The privacy page names the file that handles each kind of data,** so anyone can read the code and check the claim instead of trusting it.
- **The notification path handles failure properly.** A refused token is dropped and asked for again instead of sitting broken; a network failure or a server error is retried after fifteen minutes, then longer each time, up to six hours; only one attempt runs at a time, so nothing spins in the background.
- **The README now describes this app as it is,** including what leaves the phone and where each kind of data is handled.

## [2.5.26] - 2026-12-16 (Waiting On Approval)

### Changed
- **The college's channel content is gone from the app.** The Updates screen keeps three tabs and opens on "Updates", your own channel. A new last tab, "Coming Soon", says: "Some features are currently restricted. They will come back once the college approves the app", and that it is a good feature that returns with approval. The "Notices" tab, which reads the college's public website, is unchanged. No college channel post is shown anywhere, and the home screen carries the same line.
- **The app icon is the artwork you chose:** the cap, the ARSD book and the college, with a single-colour layer for themed icons and a copy at every screen density.
- **Background sync is off until you turn it on.** The app no longer refreshes your record in the background by default; the Settings switch turns it on and sets how often.
- **Notifications follow the phone's own permission.** If you have already allowed notifications, this phone registers quietly; if you have not, the app asks once, and a refusal is the end of it until you turn it on in the phone's Settings. Signing out deletes the token from the phone and from Firebase.
- **The signature is no longer fetched.** The photograph still appears; a signature left from an older version is removed from the phone.
- **Five legal pages in plain text, reachable from About:** Privacy Policy, Terms and Conditions, Disclaimer, About Us, and Data and permissions. They say what this build actually does, what is stored and how it is encrypted, what leaves the phone, every permission and what a refusal costs, and how to delete everything. The text is selectable.

## [2.5.25] - 2026-12-16 (Said In Words)

### Fixed
- **The projected attendance line says which way it is going.** On a paper's page the projected figure was coloured amber or green with nothing in words to say which, so it read as a bare number. It now ends with "below 80%" or "on track", the same way the rest of the attendance screens already do.

## [2.5.24] - 2026-12-16 (Bigger Targets)

### Fixed
- **Buttons and chips are bigger, so a tap lands where you meant it.** The small icon buttons in the top bars and on the cards were 40dp square and are now 48dp, and the filter chips were 32dp tall and now take 48dp.
- **The Refresh button on the timetable screen could vanish.** Beside the longer button, at large text on a narrow screen, it was squeezed to nothing and could not be tapped at all. The two buttons now drop onto separate lines when they do not fit.
- **The photograph on the profile screen no longer holds the screen up.** It is read and decoded in the background and appears when it is ready.

## [2.5.23] - 2026-12-16 (Nothing Left Behind)

### Changed
- **The documents the app saves for you are stored encrypted on the phone.** Portal documents kept for offline reading used to sit as plain files. They are now sealed with a key that lives in the phone's own keystore, like the photograph and the signature.
- **Signing out removes them.** The saved documents now go with the rest when you sign out, instead of staying on the phone.

## [2.5.22] - 2026-12-15 (Locked Down)

### Changed
- **The photograph and the signature are stored encrypted on the phone.** They used to sit as plain image files. They are now sealed with a key that lives in the phone's own keystore and never leaves it, so what sits on disk is not an image another app can open.
- **Signing out now takes the saved photograph, the signature and the app's local diagnostics with it.**
- **The app speaks HTTPS and nothing else.** The plain-HTTP exception for the college's own host is gone, and so is the code that used it. A certificate the phone will not accept is now reported as a problem with the college's site instead of being worked around.
- **A copy that was not signed by this app refuses to run,** and says so in one line. This raises the cost of a repackaged APK; it cannot stop a rooted phone from patching the check.

## [2.5.21] - 2026-12-15 (The Mark, Not A Dot)

### Changed
- **The launcher icon is the app's own mark now: ARSD, in the app's navy.** The old one read as a dot at launcher size. The wordmark is drawn at every screen density, sits inside the area no launcher shape clips, and has a single-colour layer so Android's themed icons do not turn it into a blob. The same mark appears on the splash and as the picture on the "new version" notification.
- **The college's own crest is on the About screen,** at a size where its motto can actually be read, with the line "Student-made app. Not an official ARSD College app."

## [2.5.20] - 2026-12-15 (One Tap Is One Tap)

### Fixed
- **A second tap in the same place is no longer swallowed.** The app refuses an activation that repeats within a third of a second at the same spot, to stop one gesture firing twice. It did not know what was being asked for, so a tap on another control in the same place a moment later was silently dropped, which is the "it needs two taps" he kept meeting. It now refuses only a repeat of the same request, and a tap on a different tab, card or notice always lands.

## [2.5.19] - 2026-12-15 (Notifications, Answered)

### New
- **The three things the app needs are asked for after you sign in, one at a time, each with its reason:** notifications, so it can tell you when the college posts something new; keeping the background check running, so you are not left with old data; and installing the next version for you. Saying no costs only that, and the app keeps working. Anything still missing is asked again next time you open the app.

### Fixed
- **The app now actually asks Firebase for its push token.** It used to wait to be told one, which never happened, so the endpoint was never told where this phone is. It asks on start, and the endpoint hears about the phone on the first launch.
- **A new version now raises its own notification,** once per version, not on every check. Tapping it opens the update screen.
- **The You tab tells a system block from a retry:** "Notifications: blocked in system settings" with a tap that opens the app's notification settings, or "Notifications: off, tap to retry" when the app itself has not managed to register.
- **The You tab says whether notifications can reach this phone:** "Notifications: on", or "Notifications: off, tap to retry" with the reason and when it last tried. Tapping it tries again. No record data is in that line.

## [2.5.18] - 2026-12-15 (A Check That Cannot Take The App Down)

### Fixed
- **A background check that fails no longer risks the app.** If the network or the college's server breaks mid-check, the check ends quietly, the last good record stays on screen, and a short note is kept on the phone for later. Nothing is sent anywhere.
- **The attendance sort label no longer gets cut off.** It reads "Lowest %" instead of "Lowest % first", which was too long for a narrow phone with large text.

## [2.5.17] - 2026-12-15 (Fewer Fetches, One Word Per Tab)

### New
- **Posts can now reach the phone as notifications.** The app tells a small endpoint on the app's own site where this phone is, once a day, so a new post can arrive as a notification. Nothing else is sent: no name, no roll number, no record, and no report back about what was read. If the endpoint cannot be reached, the app says nothing and tries again later; every post is in the app either way.

### Changed
- **The version you are running is on the You tab.** The app's version and build number sit at the top of the app section, so "which build am I on" is answerable without hunting.
- **The date sheet is read every three days, not on every refresh.** A date sheet does not change between one tap and the next. The app keeps the copy it has and shows when it was last checked, so an old sheet is never mistaken for a fresh one.
- **The three section names are one word each** ("College", "Updates", "Notices"), so none of them breaks in the middle on a narrow phone with large text. The full channel name is the heading of the section itself.

## [2.5.16] - 2026-12-15 (Three Sections, One Swipe)

### Changed
- **Updates has three sections now: College channel, Updates, then Notices.** Events is gone from it. The college's first-year channel is still the one open when you arrive, and each section carries its full name as its own heading.
- **All three sections fit on one row.** The tab names are short, "College channel", "Updates" and "Notices", so nothing sits off the edge waiting to be swiped to.

### Fixed
- **A swipe moves one section and stays there.** Switching sections used to hang, and a swipe could land on a section nobody asked for. A swipe now moves exactly one section.
- **One tap switches the section.** Tapping a tab sometimes needed a second tap before it took; the tab now changes on the first one.

## [2.5.15] - 2026-12-15 (Updates, In Four Parts)

### New
- **The Notices tab is now Updates, and it holds four things.** The college's first-year channel, the college website's notices, the ARSD Campus Updates channel, and events each have their own section across the top, in that order. Swipe sideways between them, or tap the one you want. The college's channel is the one open when you arrive.
- **A section with nothing in it says so,** in words, instead of showing an empty panel.

### Changed
- **Home leads with what is yours.** The ARSD Campus Updates channel comes first, then your exams, then the college's first-year channel, and the college website's notices and events are last. Each is its own block with its own heading, newest first, and every card shows its own date.
- **"View all" opens the section it came from,** instead of always the first one.
- **A post from a channel you write is never shown inside the college's block,** and the other way round.

## [2.5.14] - 2026-12-15 (A Post Says Where It Came From)

### Changed
- **A post opens with its title first.** The title sits above the date, and the date is a line under it rather than a heading of its own.
- **A post names the channel it came from.** The lines around a post used to say "the college"; they now name the channel itself, so a post from one channel is never described as another's. A pinned post says "Pinned", without claiming who pinned it.

## [2.5.13] - 2026-12-15 (Your Own Record, When You Open It)

### New
- **One quiet note when your record actually changes.** A check that finds a change in your attendance, marks or exams says so once, in a single line naming what changed, and stays silent for a check that found nothing. It is quiet by design, opens the page that changed, and has its own switch in Settings.

### Changed
- **Opening the app brings your own record up to date too.** Attendance, marks, exams and your profile are read again when the app opens or comes back to the front, not only when Refresh is pressed. There is a two minute floor, so closing and reopening the app does not sign in to the portal again. Your saved copy stays on screen while the new one arrives, and a college site that does not answer still says so in one line.
- **The background check is yours to set.** Settings now carries one setting for how often the phone checks your record while the app is closed: half an hour, an hour, two hours, four hours, or off. An hour is the default, because every check is a sign-in to the portal and the college's server is small.

## [2.5.12] - 2026-12-15 (What Is New, When You Open It)

### Changed
- **A video or a voice note opens in the phone's own app.** It is read from the channel and handed over as a file, the same way a document already is, and the row says what it is, its size and how long it runs. It used to open a browser page instead.
- **The app asks the college what is new when you open it.** Notices, the events row, the calendar, the scholarships and the channel are read again when the app comes to the front, instead of being served from a copy that can be hours old. The saved copy stays on screen while the new one arrives, so nothing opens blank, and coming back within five minutes does not fetch again.
- **The channel is read when the app opens,** not only when Refresh is pressed. It used to be read only from that button, which left the Home section empty until it was tapped.
- **Notices opens on the college's channel.** The tab named after the channel is the one already selected when Notices is opened, instead of the notices list beside it. A batch the channel is not for sees no such tab and the screen it had before.
- **Your record keeps its own clock.** Attendance, marks and your profile are not signed in again on every open; they follow the schedule they already had.

## [2.5.11] - 2026-12-15 (The College's Own Channel)

### New
- **The college's channel sits beside the notices.** Notices now has a second tab, and the tab carries the channel's own name, "ARSD College 1st Year (2026-2030 Batch)", so a post is never mistaken for the app's own words. A batch the channel is not for sees the single tab it had before, with no empty second one.
- **Home shows the channel's newest posts.** The channel's picture, its name and the three latest posts, with View all opening the tab. Each row says the exact date and time the college posted it.
- **A post opens in full.** Its date and time, its whole caption, the links it carries as their own stops with the address in words, and what came with it, one row each.
- **A photo opens on its own,** as large as the screen allows, with the picture described for a screen reader.
- **A document opens in whichever app on the phone reads that kind of file,** read from the channel and handed over as a file.
- **A file the channel could not host says so.** Its name and size are shown, and the row states that it is too large for the app to open, instead of offering a button that cannot work.
- **The channel's whole history is in the list.** Every post the college has published is
  there, newest first, and the line under the last one says when the channel was last read.
- **The channel is read once and kept.** A copy stays on the phone, so the posts a student has already read are still there when the network is not, and the line under them says when they were read.

### Fixed
- **Refresh refreshes everything.** Every page that reads something online now refreshes from the one Refresh control on every tab: the college's notices, the channel, the calendar, the events row, scholarships, the help desk, the societies, the departments, the question bank, the department timetables, the exams and the syllabi, and then the portal record. Eight of those pages used to be left behind by it.
- **The refresh is announced once,** as "Updating from the portal and every page", and the line it ends on says when that happened.

## [2.5.10.3] - 2026-12-15 (Every Sheet, Every Language)

### Fixed
- **A paper printed in another script is your paper.** The portal names a paper in English and the sheet prints it in the language it is taught in, in Hindi or Sanskrit in Devanagari, Punjabi in Gurmukhi, Urdu in Arabic script. The app compared the two names as words, found nothing in common and dropped the row. When the two names are in different scripts it now holds the row to the checks that do apply: the paper code, the semester, the printed time, the regular exam type and a paper that is not practical only. The rule is not about AEC or Hindi; it holds for any paper in any language.
- **Every regular date sheet the university publishes is read, not only your own programme's.** A paper code can sit in another programme's sheet, so a sheet that names a different course is now read too, after the sheets that name yours. The sheets of another sitting, SOL, NCWEB, ex-students, reappear and improvement, are never read, because the same code can fall on a different day there.
- **The app stopped warning you about rows that are right.** A paper whose name is printed in another script used to carry a line telling you to check the college date sheet before relying on it. That is a correct row, so the warning is gone. The only row that still carries a note is one where the sheet itself prints no semester, and that note now says just that.

## [2.5.10.2] - 2026-12-15 (The Details You Filled In)

### Fixed
- **Your record reads the details you actually filled in.** The mandatory-details page keeps its facts in form controls, and the app was reading only the printable labels, which stay blank until you submit. So a gender you had chosen, your mother's name, the college email address, your father's mobile and email, your correspondence address and your home state all read "Not given" while the portal held every one of them. The app now reads the inputs, the textarea and the three dropdowns where those values live.
- **Your admission category reads in plain words.** It showed a fragment of the page's own dropdown list instead of the chosen value. It now reads the selected option, so the category is what the portal says it is, with the code in words beside it.
- **A gender letter is a gender, not a placeholder.** The guard against the date placeholder letters DD, MM and YYYY was also eating a single "M" or "F", which is how the portal stores a gender.

## [2.5.10.1] - 2026-12-15 (Your Papers, in Your Own Words)

### Fixed
- **Your Hindi AEC paper is on the date sheet again.** The portal prints the paper as "HINDI OPCHARIK LEKHAN - HINDI-B" and the sheet prints the same code in Devanagari, so the app could not compare the two names and dropped the row. When a name cannot be compared across scripts, the row is now held to the checks that do apply: the code, the semester, the printed time, the regular exam type and a paper that is not practical only. A name that differs in the same script is still dropped.
- **A paper the portal misspells is still your paper.** The portal prints "IDEAS AND INSTITUTAION" where the sheet prints "INSTITUTION", and a name that wraps onto the next line was read as no name at all. One misspelled word, or a name cut short by a line wrap, is now the same paper. Two different words are not.
- **Your next exams are on Home again.** They sit in their own row, above the shortcuts, with the date, the time and the days to go. The Today card no longer answers with an exam, so one date is stated once.
- **The timetable is on Home once.** The Timetable tile in the shortcuts is gone, because the Today card above it already answers that question.
- **A profile field is one stop for a screen reader.** It read the label and then the value as two separate swipes, which felt like the same field twice. Each field is now one stop that reads "Name, Shubham Sharma".
- **The record shows your name once.** The portal's Hindi-script copies of your name, your father's name and your mother's name are no longer shown beside the English ones.
- **Your photograph and signature belong to the record.** The signature was drawn on the You tab itself; it is now inside the record dialog, under its own heading, beside the photograph.
- **The You tab opens with one entry.** Instead of your name and course read out on a screen that is a list of places to go, it shows your picture and one row, "My basic details", which opens the record.
- **The record closes from the top left,** where a reader looks for it, instead of a button after the whole record has been read out.
- **A tab's name is no longer announced as the page title.** It was read out over the visible heading and kept being announced inside a full-screen document.

## [2.5.10] - 2026-12-15 (It Says What It Is Doing)

### Fixed
- **The app tells you what it is doing, in words.** Every load, every failure and every finished sync goes through one line under the title, and that line is announced as it changes: signing in, updating from the portal, reading the date sheet, loading notices, past papers, the syllabus and the rest. Tapping Update used to say nothing at all; the download, its progress and its result are announced now, and signing out says so too.
- **A saved date sheet is used only by the version that made it.** The app kept a saved copy that outlived a fix to the rules, which is how a 9:30 morning time came back for a 2:30 paper. A saved copy now carries the rules that produced it, and one made by older rules is thrown away instead of shown.
- **A date sheet row counts only when every part of it agrees.** The semester in digits or roman, the printed time, the paper code, the paper name, the exam type and the kind of paper all have to match. Ex-student, reappear and improvement sheets never contribute, a practical or lab paper is never shown as a written exam, and a row that fails any check shows nothing rather than something wrong.
- **Your photograph and signature are read from where the portal keeps them.** The app asked for them under a path that answers 404 and treated that as "you never uploaded one", so a student who had uploaded both saw neither. It now reads the address the portal prints for them.
- **A saved date of birth that is only the shape of a date is dropped.** The placeholder guard now catches DD/08/YYYY as well as DD/MM/YYYY, so a value saved by an older version cannot keep showing over the real one.
- **The About paragraph on the sign-in screen reads on its own.** It began "He found several parts...", and nothing on that screen said who he was.

### Changed
- **One banner, one set of facts.** Home and Settings take the sync banner from the same decision, so one fault cannot read one way on one screen and another way on the other. The You tab keeps none, because it is about your record rather than about syncing.
- **Settings says when Android is blocking notifications,** with a button that opens the app's own settings, instead of three switches that read on while nothing can arrive.
- **One refresh button on the sync card.** When a sync has failed the button itself says "Try again", and the message above it carries only the sentence.
- **The You tab spins once while refreshing,** and the clear-storage row says in full words what it removes, with the list of what stays in the confirmation.
- **Question papers and office contacts each have one home:** papers under Academics beside their subject, contacts in the help desk screen.
- **A new app mark,** and the identity line on the welcome screen, in the two places it belongs.
- **The You tab reads the same in Hindi.**

## [2.5.9] - 2026-12-15 (The Right Sitting, and a Record You Can Read)

### Fixed
- **Only your own exam sitting is yours.** The university prints one paper code for several semesters, so a code and a date were never enough. A sitting now counts only when the paper code, the semester and the paper name all agree. Programming using C++ appears four times in the December sheet and the app now keeps the one that is yours: semester 1 keeps 23 December at 2:30 PM, semester 5 keeps 24 December, semester 7 keeps 19 and 26 December. A name that differs only by case, spacing, punctuation or a line wrap is the same paper.
- **An exam time is only the time the sheet prints for it.** A time stated once for the whole document used to reach a paper held in another session, which is where a 9:30 morning time came from for a 2:30 paper. Only the time printed on the row or under its own heading is used now, and a paper with no printed time says it has none.
- **A row the sheet does not settle says so.** If the sheet prints no semester, or a different paper name for the code, the row stays on screen with a plain sentence saying so, and it is not offered for your calendar.
- **Your date of birth is never put together from another page.** The mandatory details page prints the letters DD, MM and YYYY between its date dropdowns, so its row reads "14 DD 2 MM 2001 YYYY". The app now reads only the three selected values there, and never that row's text.
- **A placeholder can no longer survive an update.** A record saved by an older version is checked field by field when it is read back, so DD/MM/YYYY, DD, NILL or NA can never come back as a value.

### New
- **Your photograph and your signature.** Both are read from the college portal after you sign in, kept on your phone, and shown in your identity area. A student who has uploaded neither sees neither, and the app says nothing about it, because a picture that was never uploaded is not a problem.

### Changed
- **Your record reads like a record.** Fields the portal fills are shown in full words; a field you have not filled says "Not given" instead of showing the portal's own token, and it is still there because another student may have it. Each section keeps what you open it for, and the rest sits under "Show details that are not filled".
- **Every screen says when its information was fetched.** One line under the title gives the time of the last fetch from the portal, or says that what you see is saved data from a given time and has not been fetched since. A passing message uses that same line for a few seconds instead of covering a card.
- **A certificate problem is its own state.** If the college site's security certificate cannot be trusted, the app says so in one calm line, keeps the saved data with its own fetch time, and fetches nothing new. Your password and your session are never sent over plain HTTP; only a picture, which holds no secret, can still arrive that way.
- **The app no longer tells you not to trust it.** It said the app's information could be out of date and to check the college's own pages instead, while that information comes from those pages. It now says where the information comes from, and who runs the app: built by a student at ARSD, and the college does not run it.

## [2.5.8] - 2026-12-15 (The Right Paper, the Right Time)

### Fixed
- **Your papers are your papers.** Every card used to read the same programme name and code, because the portal prints its own course columns beside each paper's. The card now shows the paper's own name and code, its class section, its discipline, its maximum theory, internal assessment and practical marks, and every teacher the portal lists with that teacher's own paper section. A paper with two teachers keeps both on the one card.
- **An exam keeps its own time.** A paper printed on more than one date, or in more than one session, used to be cut down to the first one it met, which showed a morning time for a paper held in the evening. Each paper now keeps its own date and session, a time printed in the sheet's own column is read even when it wraps onto the next line, and a paper with no published time says so instead of borrowing another session's.
- **Your date of birth is your date of birth.** The profile showed "DD/08/YYYY", because the portal prints those placeholder letters beside its date fields. Placeholder letters are now treated as no value at all, the real date is read from the page, and the same guard covers every field, so a placeholder can never appear as data again.
- **Marks say what is missing.** A paper with no internal assessment or no tutorial now says there is no such component, instead of "Not published" for something the college was never going to publish.
- **Attendance names every column in full,** and the total attended with benefit is kept as its own figure rather than folded into another count.

## [2.5.7] - 2026-12-15 (What Is Next, and Nothing Repeated)

### Changed
- **Home answers the question you open it for.** The first card after the greeting says what is happening now or next: the class running now or the next one today, with its time, its room and how many are left after it, and tapping it opens the timetable. When no class is left, the same card answers with the next exam and the days to it.
- **Home states each fact once.** The attendance card gives one percentage with the shortage line only when a paper is really below your target, and the pill agrees with that line. One circular is shown with how many others are waiting, instead of three rows that repeat the Notices tab.
- **Home closes on something.** The last line names the version and says plainly that this is an independent student project, instead of ending on empty space.
- **Attendance says the whole truth in one sentence.** It used to say "safe overall" while Home said shortage for the same record; now one line gives both, names the paper that is below target and its percentage, and the colour follows the worst fact.
- **The bottom tabs keep their labels readable at a large text size.** Past a font scale of 1.3 the bar shows icons only, and each icon carries its tab name, rather than squeezing a word until it is cut off.
- **Storage stays small.** Exported files are capped at the newest six and 25 MB, and a page of pictures in an article is decoded at a size a low-end phone can hold instead of four full-size images.

## [2.5.6] - 2026-12-15 (One Rhythm)

### Changed
- **One spacing scale across the app.** Cards on every screen sit twelve dp apart, screens keep a sixteen dp margin, and the steps are written down in one file so a new screen picks one instead of inventing a number.
- **The college name on Home is written in ordinary case** instead of in capitals.

## [2.5.5] - 2026-12-15 (A Welcome, Not a Warning)

### Changed
- **The first screen welcomes you.** It says what the app does in four short lines, what you need to sign in, and gives one way forward. The legal text is gone from it and lives under About.
- **Terms, privacy and the disclaimer read properly now:** short sections with headings, what stays on the phone, what is sent to the college, that nothing is sold or shared, and how to delete it.
- **One icon set.** Every row and button icon is a Material icon, so nothing looks hand-drawn next to the rest.
- **Home's shortcuts are four, in two even rows** (Timetable, Syllabus, Marks, Notes and PYQs), and each tile keeps its height at any text size.
- **Sign-in fields behave like fields:** the roll number and name no longer autocorrect, the password keeps its show and hide control, and each error stays attached to its field.
- **No jargon, no "companion":** About says plainly what the app is, and the empty timetable says what to do next.

## [2.5.4] - 2026-12-15 (Quieter Screens)

### Changed
- **The first screen is a welcome and the notice,** not an essay. The feature bullets and the long explanation are gone, and who made the app is one tap away.
- **A subject card says one thing about its numbers.** The counted line carries the benefit lectures when there are any, and the raw pair underneath is gone.
- **The marks card states the confirmation once** instead of echoing the portal, and the exam form button says what it opens.
- **Rows announce themselves as buttons,** so a row and a button sound the same everywhere in the app.
- **No technical words where a student reads:** the notice header no longer prints web addresses, the timetable tab and the campus rows describe what opens instead of naming a file format, and the viewer says what went wrong instead of naming a renderer.

## [2.5.3] - 2026-12-15 (Updates From Where You Look For Them)

### Changed
- **Check for updates moved to the You tab,** under App, between Settings and About. The row says when a newer version is ready and opens it; otherwise it asks and answers plainly, in the row and in a short message: you are on the newest version, or what went wrong. The copy in Settings is gone.
- **Home stops repeating the record.** It greets you and says how fresh the data is; your roll number, course and semester stay on the You tab.
- **The notice search box says what it searches** instead of naming a file format.

## [2.5.2] - 2026-12-15 (The Small Print, Properly)

### Changed
- **Terms and Conditions, Privacy Policy and the Disclaimer are their own screens.** Each opens from its own row on About and reads top to bottom, written for this app: what it keeps on the phone, what leaves it, what it does not promise, and where the official record lives.
- **About keeps its content,** including the plain statement that this is an independent student project and not an official college product.
- **Home greets you and says how fresh the data is,** and no longer repeats your roll number, course and semester, which are on the You tab.
- **Shorter notes in Settings** where two sentences were saying one thing.

## [2.5.1] - 2026-12-15 (A Word When an Update Is Ready)

### New
- **Update alerts.** A switch in Settings, under Notifications, turns on a check every twelve hours that says in the notification shade when a newer version is ready, names it, and opens the app on it when tapped. The switch appears after your first successful sync, and turning it on is the only moment the app asks to send notifications. If notifications are refused, the banner on Home still tells you an update is waiting.
- **Help and feedback, from About.** Write what happened and the app opens your email with the report and its version filled in, or copies it instead. Nothing is sent unless you send it, and nothing here needs an account. The project on GitHub is a separate row, and it says that posting there needs a GitHub account.

### Changed
- **About is a short page.** The long statements open from their own rows: why the app exists, that it is not official, the notice to the college, privacy and terms.
- **Plain words everywhere a student reads.** The update prompt, About, the timetable tab, the first-run points and the messages shown when something cannot be opened no longer name protocols, formats, repositories, build numbers, checksums or certificates. They say what happened and what to do.
- The timetable tab is called Auto.

## [2.5.0] - 2026-12-14 (The You Tab)

### Changed
- **The fifth tab is called You and does one job: your record.** The card at the top shows your name, roll number, course and semester, and tapping it opens the full record in a dialog where every line copies itself. The attendance percentage is no longer pinned to it.
- **Your studies, Campus and App sit under it in that order.** Export attendance and marks PDF and the academic calendar under Your studies; campus services, help desk, scholarships and societies in one Campus list; Settings, About and Log out under App. The Campus Hub tile on Home is gone, so the campus list has one door.
- **Settings is one row, one place, five sections:** Appearance, Notifications, Attendance target, Privacy & security, and Sync & storage. A refused notification permission is now one line with one button instead of two. Privacy & security holds the device lock and Remember roll number & name. Sync & storage holds the last sync, Sync now, the single Check for updates row, and Clear saved college pages, whose confirmation names what goes and what stays.
- **Each setting has one control.** The attendance target left the subject screen's planner, which now reads it instead of changing it. The settings gear in the top bar is gone, the version line is out of Settings, and the change list no longer fills Settings.
- **About carries what belongs to the app itself:** the version, this version's changes, the terms, and Diagnostics behind its own row.
- **The login screen has theme and high contrast,** because a student who is signed out cannot reach Settings at all.

## [2.4.30] - 2026-12-14 (Who Built It)

### Changed
- **The About screen says who built the app, in one sentence and in one place.** It is the only place in the app that does, and the older entries in this change list now describe what was built instead of who it is for.
- **The document viewer's text tab is called Page text,** which says what it shows instead of who it is for.

## [2.4.29] - 2026-12-14 (What the App Says About Itself)

### Fixed
- **The app no longer describes itself in terms of who it is for.** About, the legal pages, the first-run screens and the document viewer now say what the app does instead. The profile header no longer invents a name, initials or a college name when the portal printed none.
- **Clearing saved pages no longer deletes your exported PDF.** It never said it did, and it did it without asking. The clear now names exactly what goes and asks first, and your exported PDF, your sign-in and your settings stay.
- **The device lock switch works as soon as you set a screen lock.** Whether the phone can lock the app was decided once at start-up, so a lock set up afterwards left the switch greyed until the app restarted. It is now checked on every return to the app, and turning it on or off asks you to confirm it is you: turning it on locks the app immediately, and a check that fails changes nothing.
- **An export that fails to write says so,** instead of reading as nothing to export, and a refused notification permission for exam reminders now offers Open App Settings the way the attendance switch does.
- **The Diagnostics result is announced from the first tap,** and a large font setting now has a check that every tab keeps its name and a full touch target.

## [2.4.28] - 2026-12-14 (The Saved Copy Stays)

### Fixed
- **Every public list keeps its saved copy now, events included.** Events were the last list that could erase a student's saved events when the college page answered with nothing, and the section still said the college had listed none. All six lists now make the same decision in one place: a real answer replaces the saved list, an answer with nothing in it keeps it, and a failed fetch keeps it.
- **The screen no longer claims the college listed nothing.** A page that is genuinely empty and a page whose markup changed look identical to the app, so the sentence now says the app could not read a list from the page just now, and the saved list stays on screen under it.
- **The Diagnostics row says what a tap did.** Copy, Clear and the two detail toggles leave a line saying what happened, and that line is always present so the result is announced as a change rather than as something appearing. The update-steps result now sits under the update-steps row instead of inside the crash record.

## [2.4.27] - 2026-12-14 (Keep the Last Good Copy)

### Fixed
- **An empty answer from the college site no longer deletes the saved list.** For scholarships, the academic calendar, help desk contacts, syllabi and societies, a page that answered with nothing and a page the app failed to understand look identical, so the saved copy is now kept and the screen says it could not be refreshed. A markup change on the site can no longer leave a student with nothing to read.

## [2.4.26] - 2026-12-14 (What Is Still Coming Up)

### Fixed
- **The app no longer says the college listed no events when it listed only past ones.** The college's event list is stored exactly as it was read, and what is still ahead is decided when the screen is drawn. When nothing is ahead, the section says that in its own words, that the list has a number of events and all of them have already happened, instead of claiming the college listed none.
- **An event with no readable date is kept,** rather than being dropped as if it had already passed.
- **A public list that comes back empty no longer leaves the old copy on screen.** For scholarships, the academic calendar, events, help desk, syllabi and societies, a successful answer that lists nothing now clears the saved copy, so the screen says the site listed nothing instead of showing an older list under that sentence.

## [2.4.25] - 2026-12-14 (A Tab Tap Is a Tap)

### Fixed
- **A tap on the bottom tabs right after a row is no longer ignored.** The guard that stops a double tap from opening the wrong item only knew where taps in the content area landed, so a tab tap that followed a row tap inside a third of a second was read as a repeat of the row tap and dropped. A tap now has to bring its own touch position before it can be treated as a repeat.
- **This is the last change to tap handling until a phone result comes back.** The guard has never run on a device, so the next report of the wrong item opening will be settled by the Diagnostics row and by what was tapped, not by another guess.

## [2.4.24] - 2026-12-14 (A Double Tap, Not a Missed Tap)

### Fixed
- **A quick second tap somewhere else is no longer ignored.** The guard that stops a double tap from opening the item next to the one you tapped measured time only, so tapping the Notices tab and then a notice straight away could drop the notice tap, with nothing on screen to say why. It now ignores a repeat only when the second tap lands where the first one did, within a finger's width and inside a third of a second, so a fast but deliberate tap anywhere else always works.

## [2.4.23] - 2026-12-14 (One Tap Opens One Thing)

### Fixed
- **A quick double tap no longer opens the item next to the one you tapped.** The first tap opened the row and the screen changed straight away, so the second tap landed on whatever the new screen had put under your finger. A second tap that arrives within half a second of one the app acted on is now ignored, and it is ignored in one place, so it holds on every list in the app rather than on one screen.

## [2.4.22] - 2026-12-14 (An Updater That Says Where It Is)

### Changed
- **The update prompt shows what it is doing.** While it downloads it shows how much is done, how fast it is going and roughly how long is left, then says it is checking the download, then that it is ready to install.
- **A download that is picked up again is checked, not stitched together.** A half-finished download now remembers which file it came from, and if the release changed in the meantime it starts again rather than joining two versions of the file.
- **It stops before it starts when there is no room.** The prompt says how much space the update needs and how much the phone has, instead of failing partway through.
- **Every failure names the step it stopped at.** A download limited by GitHub, a checksum that does not match, a phone with no room, an installer that refuses: each has its own sentence and a way forward, and a checksum mismatch says the file was deleted and nothing was installed.
- **The prompt says what it checks before installing,** and says so plainly when a release published no checksum at all.

## [2.4.21] - 2026-12-14 (The Update That Cannot Close the App)

### Fixed
- **Tapping Update no longer closes the app.** The prompt asked for the notification permission by registering a launcher the moment it appeared, on the tap that opened it. The question is now a plain request, asked once, and the download starts whether it is answered, refused or never shown at all.
- **Every step of an update now fails to a message instead of a dead app.** Starting the download, reading the change list, cancelling, dismissing the prompt and starting the installer all report a failure in the prompt rather than closing the app.
- **The app keeps the last crash on the phone.** A new Diagnostics row in Settings shows the last crash and what the update flow did, with copy and clear. Nothing is sent anywhere.

## [2.4.20] - 2026-12-14 (The Right Year's Timetable)

### Fixed
- **A second year student is no longer shown the third year timetable.** Some timetable sheets name their tabs by year rather than by semester, as I-A or III-B, and the app was reading that number as a semester. A student in the second year could be given the third year's classes.
- **The notification question is asked once,** instead of every time you tap Update or Try again.
- **The study screen no longer offers a Search button that does nothing** when the search box is empty.

## [2.4.19] - 2026-12-14 (Updates That Say What They Will Do)

### Fixed
- **The update prompt asks to notify you, and says what the install will do.** The app can only reopen itself after installing if it is allowed to notify, and it used to ask only when attendance alerts were switched on. It now asks when the update starts, and the prompt says plainly that the app closes to install and comes back on its own, and to open it from your home screen if it does not.
- **The study tab no longer searches for a course you may not be taking.** With nothing to search for, it used to fall back to one particular course and show that course's material. It now waits for you to pick one of your own subjects or type a topic.

## [2.4.18] - 2026-12-14 (Right Semester, and the App Comes Back)

### Fixed
- **A student in a later year gets their own semester.** The semester was read as a number only, so a portal that prints it as a roman numeral was read as the first year. That affected the timetable, the syllabus ranking and the paper lookup, which in turn could show a paper from another semester.
- **The app opens itself again after an update.** Android closes the app when it replaces the package, which left you on the home screen looking for the icon. It now comes back on its own, and where the system refuses that, it leaves a notification saying the update is installed that opens the app when tapped.

## [2.4.17] - 2026-12-14 (The Department List, and Two Portal Fixes)

### Fixed
- **The department list is there now.** The college site publishes fifteen departments, each with its own page, and the app was reporting that no list was published. Tapping a department opens its page.
- **A paper keeps its full name.** The portal shortens a paper's name on some month rows, and attendance labelled the whole paper with the shortened one.
- **A dead portal link is no longer offered.** The student menu still lists an update page that answers not found, so the app was sending you to a page that does not exist.

## [2.4.16] - 2026-12-14 (The Change List, Read Properly)

### Fixed
- **No more sentences cut off in the change list.** Every line was being cut at two hundred characters, so a line read aloud stopped mid-word. The prompt now shows whole lines.
- **The prompt says it is reading the change list while it waits,** instead of saying it could not be read and then correcting itself.
- **The change list is read from that release, not from the newest version of the file,** so editing an old entry no longer changes what an older update prompt shows.

## [2.4.15] - 2026-12-14 (What Changed, Right There in the Prompt)

### Fixed
- **The update prompt shows the change list itself.** It used to show a "Full Changelog" line with a web address, so finding out what changed meant leaving the app and opening a browser. The notes now appear in the prompt, with the version name above them, and every line is there to read by scrolling rather than cut off.
- **A web address can no longer stand in for a change list.** If the notes for a release cannot be read, the prompt says so plainly instead of showing a link as if it were the notes.
- **What's new in Settings names its versions.** Each card now starts with the version number, so "the version you are running" also says which version that is.

## [2.4.14] - 2026-12-14 (One Rule for Empty Lists)

### Fixed
- **The departments list no longer contradicts itself.** When the college site answered but listed no departments, the screen said it could not be reached and then offered Check again. It now uses the same wording rule as the other lists.
- **Home warns when the events on screen are saved copies.** A failed refresh used to leave saved events showing with no sign they were old. The warning now appears whether or not there are events.
- **Scholarships no longer says the list is unavailable when it is only filtered.** With a course filter and no match, the screen said the live list could not be loaded. It now says no scholarships match the course.

## [2.4.13] - 2026-12-14 (Lists Say What Happened)

### Fixed
- **A list that is not current now says why.** Societies, academic calendar, help desk, scholarships, departments and syllabi used to show either a bare empty screen or an old list with no sign it was old. Each now tells three cases apart: the college site could not be reached, the site answered but listed nothing, or a saved copy is being shown.
- **The action matches the reason.** Try again when the site was the problem, Check again when it answered but listed nothing, so the button no longer invites the same failure again.
- **A saved copy is labelled above the list,** so it is the first thing read rather than something found after the list.
- **Campus news and events says when it could not be loaded** on Home, instead of the section quietly disappearing and reading as no events today.

## [2.4.12] - 2026-12-14 (The Copy Button Says When It Fails)

### Fixed
- **Copying the release address now says when it did not work.** If the phone refused the clipboard, the tap did nothing and said nothing. It now says the address could not be copied and points at the releases page to open on another device.
- **The copy button sits at the top of the update prompt.** At a large text setting it could start below the release notes, so the way out of a mismatched update was the last thing in reach. It is now the first.

## [2.4.11] - 2026-12-14 (The Prompt Explains Itself)

### Fixed
- **The update prompt keeps its explanation on screen.** When a release cannot install over the app on your phone, the sentence saying why used to sit in the error line, which checking for updates clears. Checking again brought the button back with nothing beside it. The explanation now stays for as long as the button does.
- **The release address can be copied instead of read out.** On a phone with no browser, the message used to say a full web address aloud. It now asks you to copy it, with a Copy release address button, and says when the address is on the clipboard.

## [2.4.10] - 2026-12-14 (The Update Prompt Lets Go)

### Fixed
- **A later update can be downloaded again after a mismatch.** When one release could not install over the app on your phone, the prompt stayed on Open release page for every release after it, so nothing could be downloaded inside the app. A release with a new version now starts fresh.
- **The prompt says when no browser opened.** On a phone with no browser, tapping Open release page did nothing and said nothing. It now says that no browser opened and shows the address to open on another device.

## [2.4.9] - 2026-12-14 (A Way Out of a Failed Update)

### Fixed
- **A failed update now says what will actually help.** When Android refuses the file because the copy of the app on your phone came from a different source, the prompt used to offer the same install again, which failed the same way, and the only other button was Later. It now says that the app on the phone came from somewhere else, and offers one button that opens the release page, so this release can be installed once from a browser, or the old app uninstalled first.
- **A full phone keeps the update it already downloaded.** When the install failed for want of space, the app threw the file away and asked for the download again. It keeps the file, says the phone is out of space, and offers Install again once space is cleared.
- **A corrupted download is thrown away.** If the file itself cannot be installed, the prompt offers a fresh download instead of trying the same bad file again.

## [2.4.8] - 2026-12-14 (Even Tiles on Home)

### Fixed
- **The four tiles on Home stay level with each other.** At a large text setting a tile whose label wrapped stood taller than the one beside it. Each pair now shares one height.

## [2.4.7] - 2026-12-14 (Headings That Fit)

### Fixed
- **The college name and your greeting can use two lines.** At a large text setting they were cut short and ended in three dots.
- **The tiles on Home can use two lines** for their title and their second line, so a long label is readable instead of cut.
- **The two buttons on a subject card are the same height.** When one label wrapped and the other did not, they looked like two different kinds of button.

## [2.4.6] - 2026-12-14 (Comfortable Section Buttons)

### Fixed
- **The section buttons are easier to hit.** They were about forty units tall instead of the forty eight that Android asks for, which made them a smaller target to find by touch. They are that size now at normal text and still grow with the text setting.
- **Tapping a section you can already see no longer moves the row.** The row now scrolls only when the section is off screen.
- **The two buttons on a subject card no longer cut their labels off.** "Notes & PYQs" and "Syllabus" wrap onto a second line at a large text setting instead of ending in three dots.

## [2.4.5] - 2026-12-14 (The Section Buttons Say Where You Are)

### Fixed
- **The row of section buttons moves to the section you are on.** Coming back to Academics, or opening it straight on Marks from the home screen, used to leave the row at the start, so the section being read was off screen and nothing looked selected. The row now scrolls to it.
- **Each section button says it is a tab, and which one.** They were plain buttons, so each one announced a name and nothing else. Each one now reports that it is a tab, whether it is the current one, and its position, for example the second of seven.
- **Tapping a section no longer swaps the button under your finger for a different one.** The current section and the others were two different kinds of button; they are now one kind with a different fill and border.

### Changed
- **A correction to the last change list.** It said the section names wrap onto a second line when they need to. Inside a scrolling row each button is measured with as much width as it wants, so they do not wrap. The entry now says what the row actually does.

## [2.4.4] - 2026-12-14 (The Section Buttons Fit Any Text Size)

### Changed
- **The buttons that switch sections inside Academics work with large text.** They were a fixed height tab strip, so at a large font setting the words were cut off with an ellipsis. They are now buttons that grow with their text and the row scrolls sideways, so every section name stays readable at any text size.

### Fixed
- **The older change list entry now describes what was built.** The entry for the version before this one said that each icon speaks its tab name. It now says the icons carry their tab name as a label, which is what the app does.

## [2.4.3] - 2026-12-14 (One Screen at a Time)

### Fixed
- **A correction to the last change list.** It said that at a large font setting each icon speaks its tab name. What was actually built is that the icons carry their tab name as a label. Nobody has listened to it on a phone yet, so it is described as built rather than as heard.
- **One screen at a time.** Moving between the main tabs, and between the sections inside Academics, used a short fade that kept the screen you left and the screen you arrived on together for a moment. A tap in that moment could land on the screen you had just left, and both screens could be read at once. Screens now change in one step, with nothing left over.

## [2.4.2] - 2026-12-14 (Bigger Text, and Reminders You Can Turn Off)

### Added
- **Exam reminders have their own switch.** Until now the only way to stop exam reminders was to turn off attendance alerts, which stopped everything. Attendance alerts and exam reminders are two separate settings, and each asks for notification permission on its own.

### Changed
- **The bottom bar works with large text.** At a large font setting the five tab labels did not fit and were being squeezed into smaller, tighter text that still clipped. At that setting the bar now shows the five icons only, and each icon carries its tab name as a label.
- **Your teacher's name is kept.** When the papers page already named the teacher for a paper, the app could replace that name with "Two teachers listed" because the faculty page showed two codes for it. A name the app already has is now kept.
- **The app does not sign in to the portal in the background when nothing needs it.** With both notification switches off and no widget on your home screen, the background refresh now does nothing instead of signing in. A widget on the home screen keeps the refresh running so it stays current, and the settings screen says so.

## [2.4.1] - 2026-12-14 (Accuracy, Policy & Sighted UX Fixes)

### Fixed
- **Partial attendance warnings now appear over populated records.** Attendance, Subject Detail, Marks, Papers, and Profile screens now show partial-sync warnings whenever any part of the fetch failed.
- **Exam dates never borrow across paper names.** Removed heuristic name matching so only exact normalized paper-code digits map exam dates, and excluded URL/anchor fragment codes from paper codes.
- **Attendance shortage switch only controls shortage & weekly summary alerts.** Exam reminders and background home-screen widget updates keep running even when shortage alerts are switched off.
- **Off-main-thread home-screen widgets.** Attendance and Next Class widgets render an immediate placeholder on update and read encrypted storage asynchronously off the main thread.
- **No bundled college numbers or fabricated rules.** Removed compiled-in help desk contacts, bundled scholarship list, written student guide, and the unofficial 6-mark attendance slab across UI and PDF export.
- **Marks, teachers, updater notes, large PDFs & scan notices.** Preserved fractional IA marks, fixed coded-vs-uncoded teacher matching, capped release note length keeping newest items, marked Prospectus for external browser opening with clear size-limit errors, hid the fake text tab on scanned PDFs, and fixed bottom navigation tab wrapping/overlap with crisp single-tap cards.

## [2.4.0] - 2026-12-14 (Institutional Redesign, Updater Hardening & Reliability Audit)

### Added
- **Official ARSD FAQ and Contact parity.** Added direct links for Frequently Asked Questions, College Contact Directory, Grievance Redressal, and the Internal Assessment Monitoring Committee inside Campus Services.
- **Offline fallback banner on sign-in.** When an expired session prompts you to sign in again, a new button lets you return cleanly to your saved offline record.
- **CI lint gate.** GitHub Actions now enforces Android Lint checks on every push and pull request alongside unit tests and instrumentation test compilation.

### Improved
- **Cleaner institutional ARSD visual identity.** Unified dark navy and crimson surfaces, matched launch window backgrounds to prevent flash, strengthened high-contrast semantic colors, and removed cluttered header photos.
- **Navigation polish.** Fixed the Academics tab underline bug, gave dropdowns and switches their proper roles, grouped PDF accessible text by paragraphs, added widget speech summaries, and replaced unstable list keys.
- **Smarter, faster document viewing.** Moved PDF opening onto background threads, cached rendered PDF pages cleanly, bounded XLSX zip parsing, and routed fee payments and large handbooks straight to the browser.
- **Resilient in-app updater.** Added HTTP Range resume downloads, strict size and signing-certificate checks, background installation launch, and Android Settings permission return recovery.

### Fixed
- **Timetable and portal parsing accuracy.** Fixed AM-to-PM range parsing in department Excel sheets, nested table row bleed in portal screens, calendar year detection, and cookie serialization decoding inside WebView.
- **Thread-safe background sync and state management.** Shared sync locks across UI and WorkManager, serialized atomic UI state updates, and unified shortage, weekly digest, exam, and update notifications.

## [2.3.15] - 2026-12-14 (A Next Class Widget, Alerts, and Two Buttons Gone)

### Added
- **A widget that shows your next class.** You can keep it on your home screen and see which class is coming without opening the app.
- **Alerts that arrive on their own.** The app can warn you when a subject is running short, send a short weekly summary of where you stand, and remind you a day and a half before an exam. These arrive even when the app is closed.
- **The app follows your phone's language, with Hindi included.** The labels on the screens now come from your phone's language setting instead of being fixed in English.
- **The app locks itself when you leave it.** If you switch away and come back, it asks for your fingerprint again, so nobody else can read your marks.
- **You stay signed in without a connection.** What the app last read from the portal is still there when the phone is offline, instead of a blank screen.
- **A warning when a lecture was counted twice.** If the portal adds the same lecture twice, the app now says so instead of quietly showing a wrong percentage.
- **Saving a notice or a paper works on older phones.** Downloads now work on Android 6 to 9, where they used to fail.

### Removed
- **Reading a paper aloud, and reading the text inside it, are gone.** You asked for both to be removed. A past paper still opens and shows its pages, and the screen still tells you plainly when a paper is a scan with no usable text inside it.

### Fixed
- **The app now says it needs Android 6 or newer.** That is what the new alerts and widget actually need, and it is now stated honestly instead of claiming support for older phones.
- **The twelve hour background refresh now actually runs.** It was built but never started, so the widget and the reminders could go stale; it now runs while the app is shut.

## [2.3.14] - 2026-12-14 (A Scanned Paper Can Be Read Out)

### Added
- **The app can read a scanned paper itself.** Every past paper is a scan, and the text inside those files scrambles the reading order, so the text tab used to show nothing useful. A scanned paper now offers "Read the paper": the app renders each page and recognises the text on the phone, shows real page-by-page progress, and then shows what it found, which can be read out and which can be searched. Nothing leaves the phone; the recognition model is part of the app.
- If the app cannot read any text from a paper, it says so and offers the pages instead, rather than showing an empty box.

## [2.3.13] - 2026-12-14 (The Change List Comes From The App, Not The Network)

### Fixed
- **The update screen now says what changed, always.** It used to read the change list from the release page, so when that page said nothing the screen showed a title and no list. The list now comes from the copy inside the app, which carries every release, so the version he is about to install shows its own changes whether or not the network answers. If a version somehow has no shipped list, the screen says so instead of showing a blank box.
- **What's new in Settings uses the same shipped list**, so the running version and the ones before it read the same way.
- **The app cannot silently lose this again.** Two tests check that the shipped list has notes for the running version and that every version in it reads as plain lines with no markup.

## [2.3.12] - 2026-12-14 (The Paper List Is Reused, And Home Agrees With It)

### Fixed
- **The past paper list is reused instead of being fetched again on every visit.** A saved list is now trusted for six hours, so opening the tab is instant and the library is not walked again for the same answer. The saved list was already being written; nothing was reading its age.
- **The number on Home matches the list it opens.** Home counted past papers from the old university bank while the section below showed the library, so the two could disagree. Home now counts the same list.

## [2.3.11] - 2026-12-14 (Nothing Partial Looks Whole, And No Claim The App Cannot Back)

### Fixed
- **A partly read attendance record now says so.** When one paper type could not be read, the app kept the totals it had and said nothing, so an incomplete total looked complete. It now names the part that is missing.
- **Warnings the app already produced are actually shown.** They were saved with the record but never appeared on a screen. They now appear on Home, where he lands first.
- **The help desk screen no longer claims to be synced when it is not.** When the college website cannot be read, the contacts shown are written into the app, and the screen now says that and tells him to check them.
- **The written student guide is labelled as written.** It is not fetched from the college website and it is not dated, so the screen now says that and points him at the notice board for the current rule.
- **The attendance marks slab is no longer stated as a university rule.** It is the slab this app uses, and the attendance screen and the exported summary now say that and tell him to check his handbook for the official rule.

### Build
- Lint is now a gate: a release cannot ship past a real lint error, and CI runs the same check on every push.

## [2.3.10] - 2026-12-14 (An Exam Date Is Never Borrowed)

### Fixed
- **A paper can no longer inherit another paper's exam date.** When a code appeared on a line of its own, the date sheet reader carried the date of the row above it forward, so a paper could show a date that belonged to a different paper. That date also went into the calendar entry. A date now belongs to the papers printed on its own line, or to the papers below a line that printed nothing but a date. If a paper has no date of its own, the app shows no date instead of a borrowed one.
- **The marks confirmation survives a restart.** The portal's "IA and TU confirm status" and its date were read and shown but never saved, so they disappeared whenever the app restarted. They are kept with the rest of the saved record now.

## [2.3.9] - 2026-12-14 (One Name For Each Teacher, And No Invented Departments)

### Fixed
- **A teacher is spelled the same way on every screen.** The college's own staff list, which lives inside the portal's timetable module and is the only complete list anywhere, is now read with each sync and kept on the phone. Every paper's teacher and the mentor are named through it, so the same person no longer appears under three different spellings, and a shortened name in one place resolves to the full one. A failed fetch keeps the list that was already saved.
- **The Departments screen no longer offers something that does not exist.** The college's department page carries no directory at all, so the screen used to show a button that could never produce a list. It now says plainly that the college has not published one, and only offers a check when nothing has been looked up yet.

## [2.3.8] - 2026-12-13 (Past Papers From A Source That Has Them, And An Update Screen You Can Read)

### Added
- **Past papers for your own papers, from a library that actually carries them.** The college's question paper page answers "no records" for every combination and the university's own repositories are gone, so the app now reads the Ramanujan College library instead. After you sign in it takes your own course, semester and paper names from your portal page, finds the matching course branch in the library, and matches papers by printed name and semester. Nothing about any one course is built in: a B.Com student gets B.Com papers by the same rule. Each row is one spoken sentence, and it says the paper is a scan, because the text inside a scanned paper does not read cleanly. The list is cached, so a second visit is instant, and a failed fetch leaves what was already there instead of emptying the screen.

### Fixed
- **The update screen carries the whole change list.** It used to offer a link to read what changed. Every change for the release is now written on the screen itself, one per line, in plain words, with nothing to look up.
- **You can see what you just got.** After updating from inside the app, Settings keeps the change list for the version you are running.
- **Check for updates answers in one sentence.** Settings has a plain action that says you are on the newest version, or that a new version is ready, or that it could not check. It no longer mentions any service, file format, checksum or build number.
- **A paper with two teachers now says so.** Where the portal names two teachers for one paper and nothing on either page says which one takes your group, the row reads "Two teachers listed" instead of picking one. Teacher identity is compared by staff code, not by name, because the same name is printed in three different casings across the portal's pages.
- **The NILL sentinel is no longer treated as a section.** The portal prints NILL to mean "this paper has no section of its own", and comparing against it rejected real teachers.
- **A failed update check is reported instead of swallowed.** A rate limit, a blocked network, an HTML answer where data was expected, or a dropped connection all say the check could not run. None of them claim you are up to date.

## [2.3.7] - 2026-12-13 (Papers, Faculty and Marks, Read Correctly)

### Fixed
- **Section was read from the wrong column.** The app printed the portal's paper section, which is NILL on every paper, instead of the class section, which is A. Every row used to say Section NILL.
- **Faculty names no longer carry a code.** The portal packs a teacher into one string, for example "DR. SUMIT PRASHER (PLSP), Paper Sec: A", and the app printed all of it, so the code was read aloud. Only the name is shown now. The mentor name had the same problem with a code in front of it and is cleaned the same way.
- **Marks confirmation is shown.** The marks page prints IA and TU confirm status and date, and the app threw them away. They now appear above the marks list, in the portal's own words, so he can see whether the college has confirmed the marks before he is asked to press anything.
- **Two profile fields that were missing.** Date of birth and the college email are now read from the portal and shown on the Profile tab.
- **Teachers are no longer dropped for a section mismatch.** The papers page prints his class section and the faculty page prints a paper section; the app compared the two and rejected real teachers. Only the paper identity is compared now.

## [2.3.6] - 2026-12-13 (Update Flow)

### Fixed
- **Updating is now one system screen.** The app used to fire an open-with intent at the downloaded file, which on many phones opened a chooser or a file manager before the installer. The file now goes straight into an install session, so the only thing in the way is the single confirmation Android requires for any app that did not come from the store.
- **The prompt appears on its own.** It is checked when the app opens, when you come back to it, and every twenty minutes while it is in use, so a new version does not need a restart or a pull to refresh to be noticed.
- **Later means later for that version.** Saying Later no longer brings the same prompt back on its own; the next version still shows itself.
- **Plain words only.** The update screen no longer mentions a repository, a release, a file format, a checksum or a version number to compare. It lists what changed in a few short lines, says how big the download is, shows real progress while it downloads, and offers one retry if a download fails. A failed download never touches the app you already have.
- **A failed install says so.** If the installer reports a failure, the update screen shows it and offers the same single retry, instead of leaving you wondering whether the tap registered.

## [2.3.5] - 2026-12-13 (Question Papers That Are Actually Yours)

### Fixed
- **Question papers were matched to the wrong papers.** The screen compared the first three digits of a paper code with the paper's own code, so every paper in the university that started with the same three digits counted as his, and the keyword fallback let a longer code that merely ended with his through. A paper now has to be the same paper: the code has to match in full, or, when the page prints no code, the name has to match in full after years and filler words are removed. Anything else is not his and is not shown under his papers.
- **Each row now reads as one sentence.** "2023 question paper for Political Theory" is what is heard, with the whole row as the action that opens it. No code, no title with a code stuck in front of it, no second line to decode. Rows from the wider bank say they are from the bank and show a cleaned title underneath.
- **An honest empty state.** When nothing in the bank carries one of his paper codes the screen says so, instead of quietly showing the whole university list as if it were his.
- **The Home tile stopped claiming a count it did not have.** It showed the size of the whole university bank as "PYQs ready"; it now counts only papers that match his own.

## [2.3.4] - 2026-12-13 (Papers and Faculty, Codes Off Screen, HTTPS Redirects)

### Fixed
- **A paper could show a teacher who never taught him.** The papers page and the faculty page do not describe the same rows: the faculty page can list a paper once per section or once per teacher. The merge took the first row with a matching code, so another section's teacher could land on his paper, and it appended every row it could not match as a paper of its own. A faculty row is now used only when it names the same paper and does not contradict the section the portal printed for him, and rows that cannot be matched are dropped instead of shown. If two different teachers match one paper, the field stays empty rather than naming one of them.
- **Attendance could name the wrong teacher for a paper.** Month rows can disagree if a paper changed hands mid semester. The first non-empty name used to win; now a teacher is named only when every row for that paper agrees.
- **The in-app browser checked only the first URL.** A server redirect never passes through the URL hook, so an https page could walk the WebView onto an unencrypted address. Every page that actually loads is now checked before it is left on screen, and an unencrypted one is stopped and reported.
- **Paper codes appear only inside Papers.** They were also printed on Marks rows, tentative exam selections, exam date sheet rows, elective cards and the calendar entry written for an exam. All of those are gone.
- **Course codes are off every screen.** The profile header and the profile field list showed the course code, and the list joined code and name with a dash. Both now show the course name only.

## [2.3.3] - 2026-12-13 (Back Button)

### Fixed
- **Back no longer closes the app from a tab.** The handler was only active when there was a screen to pop, so on Attendance, Academics, Notices or Profile the system back gesture left the app entirely. The rule is now written once, in one place: a detail screen returns to whatever opened it, a tab other than Home returns to Home, and Home is the only screen where back leaves the app. The toolbar arrow uses the same rule, so the gesture and the arrow cannot disagree.
- **Switching tabs in Academics no longer leaves the old tab's sub-screen in the back stack.** Back after switching tabs used to reopen a screen from the tab the student had just left. The new tab now starts from a clean level.

## [2.3.2] - 2026-12-13 (Daily Attendance Check, Real Sign-In Cancel)

### Added
- **A daily attendance check that runs without the app open.** Until now an alert could only appear during a sync while the app was in front of you, which is when it is least useful. A WorkManager job now reads the portal about once a day, only when there is a network and only when credentials are saved, and raises the same alert the app does. The notification code moved into one shared `ShortageNotifier`, so the in-app sync and the background check can never disagree about whether an alert has already been sent. A signed-out phone does nothing.

### Fixed
- **Cancel now cancels the sign-in.** Cancel stopped the coroutine, but the login is a blocking `HttpURLConnection`, so the request carried on until its own timeout and the button looked dead. The client now carries a cancel flag checked before each request and again when the response headers arrive, and a cancel is treated as a cancel rather than a failure the student has to read about.

## [2.3.1] - 2026-12-13 (Launcher Icon, Lock, Session Expiry, Attendance Totals, PYQ Filtering)

### Fixed
- **Launcher icon:** the manifest had no `android:icon` and there was no mipmap folder, so the app showed the default Android robot on the home screen. There is now an adaptive icon (a book whose spine forms an A) with raster fallbacks for Android 7 and 8.
- **Dark mode launch flash:** `themes.xml` was Material.Light only, so launching in dark mode flashed white. Added `values-night` with a dark window background.
- **App lock never re-armed:** it unlocked once per process, so a phone handed to someone else stayed open on the last screen. `ON_STOP` now locks again. The biometric prompt stays fail-closed: only an explicit success unlocks, and a thrown exception leaves the app locked.
- **Saved record hidden after session expiry:** `clearAuthOnly()` removes the password and `hasLogin()` needs it, so the next launch showed the login screen and the cached record became unreachable. A stored record now opens the app with the expired-session notice, and the sign-in screen appears only when a refresh is asked for. The widget follows the same rule.
- **Attendance double counting:** the portal repeats a paper-level running total on every month row, and the parser added those rows together, so a paper with 25 lectures held could read as 75. A paper total is now preferred when the page provides one, and only a page without that column falls back to adding the months up. Regression tests cover both shapes and a paper total lower than the months.
- **Previous year papers showed other students' papers:** the DU question bank was listed for every course the university has ever set. The list is now cut to the student's registered paper codes and paper names, unmatched papers are dropped, and the list opens on his own papers.
- **Downloads on Android 9 and older:** documents went into the app's private folder while the message said Downloads. They now go to the real Downloads folder when storage permission is granted, and the message says where the file went when it is not.
- **Date sheet fallback folder** was hardcoded to the December 2026 session; it is now worked out from today's date.
- **Smaller:** removed an unnecessary `!!` after a null check, `onNewIntent` now calls `setIntent`, and the attendance alert opens the Attendance tab instead of doing nothing when tapped.

### Changed
- **Academics is less crowded:** the seven tab row is now four destinations (Marks, Papers, Timetable, Notes and PYQs) with the rest behind one overflow control, and the section opens on Marks.
- Attendance alert title moved into `strings.xml`, which is the start of moving user-facing strings out of code.

### Note
- `versionCode` 101, `versionName` 2.3.1, application id and signing unchanged, so this installs over 1.0 in place.

## [2.3.0] - 2026-12-13 (DU Date Sheets Fix, Connectivity Resilience, In-App Hub & Viewer Upgrades)

### Fixed
- **DU Exam Date Sheets (Critical Fix — `ExamsRepository`):** Live DU date sheet pages (`misc.exam.du.ac.in/datesheetnd26/`) render generic `"View datesheet ↗"` anchor labels linking to course-named PDFs (for example `assets\NEP\B.Com (Hons) · December 2026.pdf`). Added `extractSheetLabel()` to extract course titles from the PDF filename when anchor text is generic, added abbreviated `(H)` / `(P)` course normalization (`B.A.(H)` / `B.A.(P)`), added `/pg/` datesheet index selection for Master's students (`M.A.`, `M.Sc.`, `M.Com.`), raised `MAX_SHEET_BYTES` to 25 MB (fixing skipped 17 MB `DISCIPLINE SPECIFIC ELECTIVE` PDF), prioritized `/NEP/` sheets over CBCS, added slash/dot/textual date parsing + paper-name fallback + full searchable paper catalog inside `ExamsTab`, and enabled offline caching of scanned date sheets.
- **Course-Personalized Notes & PYQs Hub (`AcademicsTab.STUDY`, `CollegeWebsiteClient`):**
  - Added automatic study material search via open `eGyanKosh` units (`egyankosh.ac.in/simple-search`) pre-filled from the student's registered papers/course with 1-tap subject chips and direct in-app PDF reading.
  - Added live **DU Question Bank (`misc.exam.du.ac.in/qbank/`)** PYQ feed matching the student's registered UPC prefix (`Course Match` badge) with direct PDF opening in `DocumentViewerScreen`, plus in-app search links for full DU QBank & ARSD Question Papers.
- **Line-by-Line PDF Text, Semester-Change Auto-Resync & Native UI Polish (`DocumentViewerScreen`, `AppViewModel`, `Theme`, `HomeScreen`, `ProfileScreens`, `NoticesScreen`):**
  - Enabled `PDFTextStripper.sortByPosition = true` and split the PDF text into individual focusable lines inside `LazyColumn` so a page is stepped through cleanly line by line (Line 1 -> Line 2 -> Line 3) instead of reading an entire page in one chunk.
  - Added automatic semester/paper change detection in `AppViewModel.refresh()` to invalidate stale exam date sheets and auto-refresh DU date sheets, syllabi, and study notes when a student advances to a new semester.
  - Upgraded Material 3 theme accents (`tertiary` crimson accent, tonal hero surfaces), Home Overall Attendance card with `IA Marks` / `Shortage` pill, Digital Student ID Card on Profile, and pill badges on Notices.
- **In-App WebPortal & Native Consolidation (`InAppWebScreen`, `CampusLinksScreen`, `ProfileScreens`, `AboutScreen`, `HomeScreen`):**
  - Added sandboxed HTTPS-only `InAppWebScreen` (`AppRoute.WebPortal`) with active portal session cookie syncing (cleared on logout) and automatic PDF/XLSX/Image interception into `DocumentViewerScreen` so interactive forms (Fee Payment, DU Results, DU Samarth, Change Password, Basic Details, Tentative Exam Form, Question Banks) run inside the app instead of kicking users out to a browser.
  - Filtered out redundant portal links already covered by native screens (`Home.aspx`, `STD_Basic_Details.aspx`, `Attendance_Report_Monthly.aspx`, IA/CT marks, Papers/Faculty, Mentor), de-cluttered `HomeScreen` to a clean 3-tile quick strip, added distinct vector icons (`res/drawable/ic_*.xml`), and formatted `AboutScreen`, `SettingsScreen`, `LoginScreen`, and `OnboardingScreen` legal sections (`Privacy Policy`, `Terms of Use`, `Disclaimer`, `Notice to Admin`) as clean multi-paragraph `bodyMedium` blocks with wrapping developer link buttons.
- **Website Images & Event Banners (`CollegeWebsiteClient`, `HomeScreen`, `DocumentViewerScreen`):**
  - Fixed `parseArticleDetail()` selector matching (`.news-detail-container`, `.event-detail-wrapper`) and added `bannerUrl` extraction on campus events plus multi-image extraction (`imageUrls`) while filtering decorative badges/logos, rendering event thumbnails on `HomeScreen` and full tap-to-zoom photos in `DocumentViewerScreen`.
- **Connectivity, Retries & Session Expiration Resilience (`NetworkClient`, `PortalRepository`, `AppViewModel`):**
  - Added automatic exponential-backoff retries (`retries = 1` on `postForm`, `retries = 2` on `get` & `getBytes`) for socket resets/timeouts and transient HTTP `429/502/503/504` gateway responses, forcing `Connection: close` on retry attempts.
  - Fixed `Attendance_Report_Monthly.aspx` ASP.NET `__VIEWSTATE` handling by keeping a clean landing page document and adding a clean retry fallback per attendance category (`TE`/`PE`/`TU`).
  - Replaced session-expiry `signOut()` wipes with `clearAuthOnly()` + a `"Session expired — cached records shown"` banner (`Sign in` action) so offline attendance snapshots, marks, and personal timetables are never erased on timeout.
  - Added `ConnectivityManager.NetworkCallback` observer (API 21–35 compatible) for live offline status and automatic stale sync recovery when connectivity returns.

### Added
- **Browse All Official DU Date Sheets (`ExamsTab`):** Exposed searchable `allSheets` list (40+ regular DU date sheets) so students can always view any date sheet PDF directly inside the app even if paper codes are not yet matched.
- **Course & Semester Syllabi Hub (`AcademicsTab.SYLLABI`):** Scrapes `under_graduate_courses.aspx`, `post_graduate_courses.aspx`, and `UGCF-2022.aspx` with student-course prioritization, search filter, offline cache, and in-app PDF viewing.
- **DU Official Exam & Result Notifications (`NoticesScreen`):** Added concurrent fetching from `https://exam.du.ac.in/exam/notifications?category=STUDENT` and `RESULT`, alongside `DU Exams` and `DU Results` filter chips.
- **Offline Document Disk Cache & In-App Reader Upgrades (`SecureStore`, `PortalRepository`, `DocumentViewerScreen`, `CollegeWebsiteClient`):**
  - Added bounded LRU disk cache (`filesDir/doc_cache`, up to 25 files / 40 MB) so previously opened Date Sheets, Syllabi, Academic Calendars, Notices, and `.xlsx` timetables open instantly offline (`Reload` bypasses cache for fresh copies).
  - Fixed `resolveSafeHttps()` query-string encoding (`?id=...`) so event and news detail links never break, and updated `parseArticleDetail()` to strip `.sidebar-menu`, `.page-breadcrumb`, and navigation chrome so ARSD website pages open cleanly inside the app.
  - Upgraded `DocumentViewerScreen` with **Save to Downloads** for `.xlsx` spreadsheets and improved `Retry` + `Open in Chrome tab` error layout.
- **Full Campus Hub, Departments Directory & Academic Upgrades (`CampusLinksScreen`, `AcademicsScreen`, `HomeScreen`, `AttendanceScreens`, `AppScaffold`, `PdfExporter`):**
  - Added live **Academic Departments Directory** (`department.aspx`), **Library & E-Resources**, **DU Results / Samarth / Revaluation / QBank**, **ARSD Question Papers**, **Principal ARSD Internship Scheme**, and **Grievances / ICC / SC-ST-OBC Cell / Anti-Ragging** all organized in `CampusLinksScreen` (opening college info pages directly in-app).
  - Added quick-access **DU Results**, **DU Question Bank**, **ARSD Question Papers**, and **DU Samarth (Admit Card)** chips to `ExamsTab`, plus **Syllabi**, **Notices**, and **Campus Hub** quick tiles on `HomeScreen`.
  - Added Material 3 unread count `Badge` on the `Notices` bottom navigation tab, overall safe-miss / must-attend + DU IA Attendance Marks (`rewardMarks`) on `AttendanceListScreen`, and Class Test / Assignment marks + DU IA Attendance Marks in `PdfExporter`.
- **Student Societies, Grievances & In-App Viewer Upgrades (`SocietiesScreen`, `CampusLinksScreen`, `DocumentViewerScreen`):**
  - Added searchable `Student societies & clubs` directory (`student_societies.aspx`), Nodal Public Grievances Officer & Anti-Ragging Committee links, and Android Chrome Custom Tabs launch (`openInCustomTabOrBrowser`) with zero extra library dependencies.
  - Upgraded `DocumentViewerScreen` with **Save to Downloads** (API 29+ `MediaStore.Downloads` without storage permission dialogs), **PDF text search** inside PDFs (up to 80 pages), and `Fit / 1.4x / 1.9x` horizontal-scroll PDF zoom.

## [2.2.0] - 2026-12-13 (Android 5–15/16 Support, Pre-Login Transparency & Developer Statement)

### Added
- **Universal Android Support (`minSdk = 21` to `targetSdk = 35` / Android 16 compatibility):** Enabled Android 5.0 (Lollipop) through latest Android 15/16 devices with `multiDexEnabled = true`, predictive back (`enableOnBackInvokedCallback="true"`), edge-to-edge enforcement, and Keystore recovery across OS upgrades (`SecureStore`).
- **Pre-Login First-Launch Onboarding (`FirstLaunchOnboardingScreen`):** Lightweight 2-step transparency screen shown once on first install before Login:
  - Step 1 explains app purpose, the developer's own story, and independent student-project status (no artificial Splash timer).
  - Step 2 displays the Important Notice, direct links to Privacy Policy, Terms of Use, and Notice to College Administration dialogs, a default-unchecked `Role.Checkbox`, and `Agree and continue` / `Exit app` actions.
  - Persistent local flags (`disclaimerAccepted`, `acceptedDisclaimerVersion`, `acceptedAtMillis`, `firstLoginWelcomeShown`) preserved across logout in `SecureStore`.
- **First-Login Welcome Dialog & Legal Hub (`LegalContent`, `LoginScreen`, `SettingsScreen`, `AboutScreen`):**
  - Clear unofficial project notice and Privacy/Terms/About/Official Portal links directly on LoginScreen.
  - One-time post-login welcome popup (`Welcome to ARSD Campus!`).
  - Complete **About the Developer** (Shubham Sharma — B.A. (Hons.) Political Science, ARSD College), **Purpose & Official Disclaimer**, **Notice to College Administration** (with direct developer contact), **Privacy Policy**, and **Terms of Use** added to both `AboutScreen` and `SettingsScreen`.

### Fixed
- Replaced Java 8 collection methods (`Map.putIfAbsent`, `Collection.removeIf`) and `Context.deleteSharedPreferences` fallback paths so Android 5/6 devices never hit `NoSuchMethodError` (`NewApi = 0` in Android Lint).

## [2.1.0] - 2026-12-13 (In-App Viewers, Stability & UX Refinement)

### Added
- **In-App Notice, Document & Spreadsheet Viewer (`DocumentViewerScreen`):** Opens official PDFs (`PdfRenderer` with white page backing + zoom + PDFBox **PDF text** mode for the text view), images (`BitmapFactory` bounded decode + pinch/tap zoom + `FileProvider` share), `.xlsx` department timetables (`XlsxWorkbookParser` using JAXP DOM + `ZipInputStream` with sheet tabs, day schedule cards, and 1-tap `+ Add` into personal timetable), and `arsdcollege.ac.in` event/news articles directly inside the app.
- **Live Academic Calendar & Holiday Lists (`AcademicCalendarScreen`):** Scrapes `academic_calendar.aspx` (highlighting current 2025–27 calendars and holiday lists) with offline caching and in-app PDF viewing.
- **Live Campus Events & Help Desk Sync:** Home screen surfaces upcoming events from `arsdcollege.ac.in` and Help Desk syncs live contacts from `help_desk.aspx` with verified offline fallback.
- **Notice "NEW" Badges & Mark-Read State:** Tracks seen notice IDs across syncs so newly published announcements show a `NEW` indicator.
- **Native Pull-to-Refresh (`PullRefreshHost`):** Swipe-down refresh on Home, Attendance, Marks, Papers & Faculty, Exams, Notices, Academic Calendar, Help Desk, and Scholarships.
- **Timetable & Exam Upgrades:** DU standard period quick-slot chips, native `TimePickerDialog`, overlap/conflict detection, weekly overview toggle, course-matched department sheet pinning + search filter, exam countdowns, and "Add to Calendar" (`CalendarContract.Events`) support.
- **Student Profile ID Header & Remember Identity Opt-In:** Initials header card with quick Attendance % badge, tap-to-copy student fields, and optional roll number + name memory on Login (passwords are never stored after logout).

### Changed & Fixed
- **Attendance Tab Cleanliness:** Removed `paperCode` from Attendance cards and Subject Detail subtitle per user review; added `Tutorial` filter chip, sort options (`Lowest % first`, `A–Z`, `Highest % first`), search bar (when >6 subjects), credit benefit indicators, and clearer status phrasing (`Can miss X` / `Need X more`).
- **Marks Tab Bug Fix:** Merged orphan `CT_ASSI_CA_Marks_Details.aspx` class test entries so subjects with Class Test marks uploaded before IA marks still appear; added IA summary header card.
- **Academics Sub-Tab & Stability Crash Fixes:** Replaced unindexed `LazyColumn` keys with collision-proof `itemsIndexed` keys across `Marks`, `Papers & Faculty`, `Exams`, `Timetable`, `Attendance`, `Notices`, and `Profile` lists so duplicate paper codes/names returned by ASP.NET portal pages never trigger `IllegalArgumentException: Key was already used`; hardened `PullRefreshHost` against stuck refresh states; added mutex-guarded `PdfRenderer` closing in `DocumentViewerScreen` and `CancellationException` rethrowing in `AppViewModel`; scoped `BiometricManager` / `BiometricPrompt` flags safely for Android API < 30; and wrapped `FileProvider` PDF share/calendar/URL intents cleanly.
- **Home Exam Prefetch & Loading States:** Prefetches DU exam date sheets automatically on launch/sign-in/refresh; added explicit loading/error states for Department Timetables; added gzip compression (`NetworkClient`) and eliminated redundant attendance GET round-trips in `PortalRepository`.
- **Row reading ergonomics:** Merged read-only multi-line cards (`semantics(mergeDescendants = true)`) while keeping independent action buttons separate, and added descriptive `Decrease`/`Increase` labels on Attendance What-If steppers.

## [2.0.0] - 2026-12-13 (Major Overhaul)

### Added
- **Official College Notices (`NoticesScreen`):** Live Jsoup integration with `https://arsdcollege.ac.in/announcements.aspx`, search, category filtering (`All`, `Exams`, `Scholarships`, `Events`, `General`), attachment type badges, offline cache, and share action.
- **Campus Resources & Support (`HelpDeskScreen`, `ScholarshipsScreen`, `StudentGuideScreen`, `AboutScreen`):** Verified official stream dealing assistants & Principal office contacts (1-tap Call/Email), live-parsed college scholarships & awards (`scholarships.aspx`), structured DU/NEP Student Guide (67% undertaking rules, IA marks slab, library limits, Samarth portal), dynamic `Home.aspx` portal menu links + `Change_Password.aspx` / `Update_Mandatory_Basic_Details.aspx` links, and a comprehensive About Us screen.
- **5-Tab Information Architecture & Back Stack:** `Home`, `Attendance`, `Academics` (`Timetable`, `Marks`, `Papers & Faculty`, `Exams`), `Notices`, and `Profile` with `BackHandler` and TopAppBar Up navigation preserving parent tab selection.
- **Interactive Attendance What-If Planner:** Subject Detail screen with `+`/`-` future class steppers, configurable threshold (`67%`, `75%`, `85%`), DU attendance marks reward slab reference, and monthly breakdown (including Medical/ECA/Sports/NCC/NSS benefit lectures).
- **Upgraded Timetable:** Minute-based chronological sorting, Add/Edit/Delete with start & end time validation, quick `+1h / +1.5h / +2h` presets, auto-suggested subjects & teachers, device 12h/24h preference, QR code & deep-link (`arsdcampus://timetable`) sharing via ZXing, and verified official department `.xlsx` timetable links from `arsdcollege.ac.in/time_table_academics.aspx`.
- **Dynamic DU Exam Datesheets:** Discovers active session datesheet index from `https://exam.du.ac.in/exam/`, prioritizes revised/updated PDFs, removes the 6-sheet limit, adds manual refresh, and separates upcoming vs completed exams.
- **Theme Preferences:** System Default, Light, and Dark modes alongside High Contrast mode.
- **Automated Test Suite:** Unit tests for attendance math, HTML/PDF parsing, timetable codec, JSON round-trips, and Jetpack Compose UI and navigation tests.

### Fixed
- **Security (Critical):** Removed biometric unlock bypass (`.onFailure { onSuccess() }`); verified device biometric support before enabling; wiped all account-bound data, session cookies, and home-screen widget immediately on logout with `sessionEpoch` race protection; enforced HTTPS-only `network_security_config.xml` and host-scoped cookies; gitignored signing keystores.
- **Announcement fixes (Critical):** Fixed the duplicate `"Attendance, selected, selected"` announcement by adopting Material 3 `NavigationBarItem`; unified the switch row (`Role.Switch`); replaced manual `"Selected:"` radio rows with `Role.RadioButton`; removed focus-stealing `LaunchedEffect(snap.fetchedAt)`; broke up multi-field merged Profile cards and fixed merged clickable buttons on Marks.
- **Portal Parsing, Auth & Sync:** Verified live `Login.aspx` POST behavior (`Generate_Std_Password.aspx` HTTP 404 invalid-login redirect now maps cleanly to `LoginFailedException`, added `Origin` header & browser-exact maxlength validation), fixed missing `#lblcoursename` parsing that broke Exam Datesheet matching; added Practical (`'PE'`) and Tutorial (`'TU'`) attendance queries alongside Theory (`'TE'`); fixed `strictInt()` decimal bug; added partial-failure resilience so optional page errors do not fail login/refresh; replaced `ON_RESUME` full re-fetch with 6-hour TTL; prevented duplicate shortage notification spam.
- **Settings Menu Bug:** Top bar / Profile settings now navigate to the real Settings screen instead of an info dialog.

### Removed
- ML Kit OCR `NoticeScreen` and `play-services-mlkit-text-recognition` dependency (replaced by real college notices, significantly reducing APK size).
- `WelcomeScreen`, `MoreScreen`, `EverythingElseScreen`, `BuiltByScreen`, non-functional `Text size` card, `PortalPagesScreen` / `GenericReader` raw form dumps, and `Answers` local Q&A bot.
