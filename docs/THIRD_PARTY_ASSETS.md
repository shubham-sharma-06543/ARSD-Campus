# Third-party material inside the app

What ships inside the APK, where each piece came from, and whether its own licence allows it to
ship. A licence on the code does not cover a picture someone else owns, so each item is checked on
its own.

Checked on 17 December 2026 against `dev/2.6.0-app`, commit `d6c2537`.

## 1. Launcher icon: clear

Files: `app/src/main/res/mipmap-*/ic_launcher.png`, `ic_launcher_round.png`,
`ic_launcher_foreground.png`, `ic_launcher_monochrome.png`, and the adaptive icon XML in
`mipmap-anydpi-v26`.

Made by `tools/mkicon.py` in this repository. It draws the letters "ARSD" on the app's navy at
every density, inside the area no launcher shape clips. It is the project's own artwork, not the
college's crest.

The script draws with DejaVu Sans Bold from the build machine. That font file is not in the
repository and is not in the app; only the drawn pixels are used, and the DejaVu licence places no
condition on the output of a font.

Can ship: yes. Project work, covered by AGPL-3.0.

## 2. In-app brand marks: clear

`app/src/main/res/drawable/ic_brand_chip.xml` and `ic_brand_ring.xml` are the same artwork as the
icon, drawn as vector paths. Project work, covered by AGPL-3.0.

## 3. Interface icons: clear, with one attribution gap

`app/src/main/res/drawable/ic_*.xml` (`account_balance`, `description`, `groups`, `menu_book`,
`post_exam`, `post_holiday`, `post_normal`, `post_urgent`, `qr_code`, `school`, `visibility`,
`visibility_off`) are Material Symbols / Material Icons paths by Google. The rest of the icons
come from `androidx.compose.material:material-icons-extended` at runtime.

Both are Apache-2.0, which allows shipping inside an app under any licence, closed or open. The
one condition that matters is that the notice travels with the work. Nothing in the app names
these today, and `app/build.gradle.kts` also strips dependency licence files out of the APK
(`packaging { resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" } }`).

Can ship: yes. Worth closing: a short third-party credit line in the app, which the
third-party services page already being drafted can carry. Not a blocker.

## 4. The college crest: not covered by any licence

File: `app/src/main/res/drawable/arsd_college_crest.jpg`, 160 by 160 pixels, shown on the About
screen only.

Where it came from: nothing in the repository, its history or the commit that added it
(`9b3a1aa`) records a source. Its size matches the college's own header logo at
`https://arsdcollege.ac.in/images/arsd_logo.jpg`, which is where it was found while choosing the
app icon, so treat it as the college's artwork.

Status: the college's, with no permission recorded. AGPL-3.0 cannot cover it and does not:
`TRADEMARKS.md` says the crest belongs to the college, and the README says the same. The app keeps
the crest where it is, on the About screen, under the line "Made by a student. Not an official
ARSD College app."

What would settle it: a written permission from the college for the crest on the About screen.
Until then this stays a permission note and not a licence one. Nothing in the app needs to change
for it.

## 5. The fifteen campus photographs: Ankit Pal's, used with his permission

Files: `app/src/main/assets/campus/01.jpg` to `15.jpg`, about 150 to 380 KB each, with captions in
`data/CampusPhotos.kt`.

Whose they are: Ankit Pal's. He took them and gave permission for them to ship inside the app;
Shubham confirmed this on 17 December 2026. They are not covered by the project's AGPL-3.0. The
licence on the code is Shubham's, and these pictures are someone else's work, so they stay his.

Where the credit appears: on the campus pictures screen (You, Campus, Campus in pictures) as one
line under the last picture, "Photographs by Ankit Pal.", and on the Credits page, where he is
named as the photographer as well as the tester.

What would make it airtight: a short note from Ankit in writing, saying the app may ship them and
on what terms. The permission is recorded here on Shubham's word, dated as above, and that is what
the app can honestly say today.

## 6. Fonts: none

No `.ttf` or `.otf` file is in the app. All text is drawn in the phone's own font. The only font
touched anywhere is DejaVu Sans at build time, for the icon (see 1), and it is not shipped.

## 7. Not in the app

`docs/*.png` and `docs/screens/*.png` are renders written by the test suite. They live in the
repository only and are not in the APK.

`app/google-services.json` is Google's client configuration for Firebase. It is read at build
time and carries no third-party creative work.
