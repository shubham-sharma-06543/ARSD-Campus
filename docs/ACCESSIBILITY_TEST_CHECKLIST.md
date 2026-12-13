# Accessibility & TalkBack Verification Checklist

**Note:** Automated Compose UI semantics tests in [AccessibilityAndNavigationUiTest.kt](file:///D:/git_files/ARSD-Campus/app/src/androidTest/java/com/arsdportal/AccessibilityAndNavigationUiTest.kt) verify the Compose semantics tree programmatically. Because an Android device/emulator with live TalkBack was not attached in this build environment, **physical TalkBack manual verification items below remain PENDING on a target device.**

| Area | Verification Step | Status |
|---|---|---|
| **Bottom Navigation** | Enable TalkBack, tap each of the 5 tabs (`Home`, `Attendance`, `Academics`, `Notices`, `Profile`). Confirm TalkBack announces `"Attendance, selected, tab, 2 of 5"` without `"selected, selected"`. | Automated Semantics: **PASS** / Live TalkBack: **PENDING** |
| **Secondary Navigation** | Open `Attendance -> Subject Detail` or `Profile -> Settings`. Confirm parent tab stays selected, TopAppBar displays `"Navigate back"`, and Android Back returns cleanly. | Automated Semantics: **PASS** / Live TalkBack: **PENDING** |
| **Login Form** | Navigate Roll No., Name, Password, Show/Hide button, and Sign In via swipe. Confirm labels read once, errors announce via `semantics { error(...) }`, and `"Show password"` / `"Hide password"` toggles clearly. | Automated Semantics: **PASS** / Live TalkBack: **PENDING** |
| **Settings Switches** | Swipe to `Biometric / device lock`, `High contrast`, `Attendance shortage alerts`. Confirm each row is one focus stop (`Role.Switch`, `On/Off`) without duplicate reading. | Automated Semantics: **PASS** / Live TalkBack: **PENDING** |
| **Attendance List & Detail** | Swipe through subject rows (`Name`, `Category`, `Attended/Held`, `%`). Open Subject Detail and test What-If `+`/`-` steppers and live projected percentage announcement. | Live TalkBack: **PENDING** |
| **Timetable** | Switch days (`Mon–Sun`), open Add/Edit class dialog, verify radio buttons for Day selection, verify chronological reading order. | Live TalkBack: **PENDING** |
| **Marks & Papers** | Confirm Class Test & Assignment appear inline without hidden buttons inside merged containers. | Live TalkBack: **PENDING** |
| **Notices** | Swipe through official notices, test Search field clear button, category filter chips, and Share action. | Live TalkBack: **PENDING** |
| **Profile & Logout** | Confirm each profile field (`Name`, `Roll`, `Course`, `Email`, etc.) is individually navigable (no 5-field monologue card), and logout dialog returns focus cleanly. | Live TalkBack: **PENDING** |
| **Font Scale & Contrast** | Set Android Display & Font Size to largest (`200%`) and toggle High Contrast. Confirm zero clipped text and scrollable forms. | Live TalkBack / Device Check: **PENDING** |
