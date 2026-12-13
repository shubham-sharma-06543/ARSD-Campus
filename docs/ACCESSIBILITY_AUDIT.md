# Accessibility Audit (ARSD Campus 1.5 -> v2.0)

**Target Standard:** Android Accessibility Guidelines + WCAG 2.2 Level AA  
**Primary Screen Reader Target:** Android TalkBack, Switch Access, External Keyboard, System Font Scaling, High Contrast

---

## 1. Root-Cause Findings in Baseline (v1.5)

| Severity | File & Location | Observed Issue | Root Cause | Fix in v2.0 |
|---|---|---|---|---|
| **Critical** | `MainActivity.kt:534-541` (`NavItem`) | TalkBack announces *"Attendance, selected, selected"* | Combines `.selectable(selected = selected, role = Role.Tab)` (native selected state) with `stateDescription = if (selected) "Selected" else "Not selected"`, and lacks `selectableGroup()`. | Replace custom row with Material 3 `NavigationBar` + `NavigationBarItem`. Native Compose semantics expose `"Attendance, selected, tab, 2 of 5"` cleanly once. |
| **Critical** | `MainActivity.kt:386` (`FieldBlock`) | Login field labels read twice; error state not announced as field error; password toggle lacks clear action label | `SectionLabel(label)` remains accessible above `BasicTextField`, AND `BasicTextField` adds `contentDescription = label`. | Use Material 3 `OutlinedTextField` with `label`, `isError`, `supportingText`, `semantics { error(...) }`, and `IconButton` with `"Show password"` / `"Hide password"` `contentDescription`. |
| **High** | `MainActivity.kt:571` (`HomeScreen`) | Focus jumps unexpectedly to greeting on every sync/refresh | `LaunchedEffect(snap.fetchedAt) { focus.requestFocus() }`. | Remove focus-stealing `LaunchedEffect` on `fetchedAt`. Only set initial screen heading/pane title cleanly on route transition. |
| **High** | `MainActivity.kt:1352-1364` (`SettingSwitch`) | Switch label read twice, disconnected from toggle state | `Column` text + `Switch(modifier = semantics { contentDescription = title })` not unified. | Make entire `Row` `.toggleable(value, role = Role.Switch, onValueChange)` and apply `clearAndSetSemantics {}` to the inner visual `Switch` so TalkBack reads `"Biometric app lock, off, switch"` in one focus stop. |
| **High** | `MainActivity.kt:1514-1529` (`AddClassDialog`) | Day picker speaks *"Selected: Monday"* as plain text instead of radio state | Uses `clickable` + `"Selected: $name"` prefix instead of `Role.RadioButton` / `selectable`. | Use `selectableGroup()` + `FilterChip` or `Row` with `RadioButton` and `.selectable(selected, role = Role.RadioButton)`. |
| **High** | `MainActivity.kt:913` (`MarksScreen`) | Expandable `"Class test"` button trapped inside `mergeDescendants = true` | `Column(Modifier.semantics(mergeDescendants = true))` wraps child `TextButton`s. | Remove expand/collapse clutter and never wrap interactive buttons inside `mergeDescendants = true` on parent columns. |
| **High** | `MainActivity.kt:1614` (`ProfileGroup`) | Entire multi-field card announced as one long monologue | `Column(Modifier.semantics(mergeDescendants = true))` over 4–5 label/value rows. | Make each label+value row individually navigable (merged per single row), with `heading()` on section headers. |
| **High** | `MainActivity.kt:833-892` (`PaperCard`) | Lengthy verbose cards with repeated stats & hidden click affordance | All metrics + planner text + monthly rows inside one card. | Use compact list rows (`PaperName`, `Attended/Held`, `%`, `Shortage` indicator if `<67%`) that open a structured Subject Detail screen. |
| **Medium** | `Components.kt:85` (`BigNumberCard`) | `contentDescription = spoken` on `Column` breaks `heading()` child semantics | Overrides descendant semantics without `clearAndSetSemantics` or splits. | Separate section `heading()` from metric value, or keep clean readable hierarchy without overriding headings. |
| **Medium** | `MainActivity.kt:425-502` | No `paneTitle`, no back stack, secondary screens lack Back button | Single `Screen` enum replacement; system Back exits app immediately. | Implement `BackHandler` + navigation stack, TopAppBar Up/Back button on secondary screens, and `semantics { paneTitle = ... }` per destination. |
| **Medium** | `Components.kt:236` (`ErrorBanner`) | Errors not announced politely or duplicated across recompositions | Plain `Card` without `liveRegion`. | Use `LiveRegionMode.Polite` on genuine error banners/snackbars with stable state keys. |

---

## 2. Complex Information Accessibility Design

- **Attendance:** Each item exposes concise summary: `"Political Theory, Theory, 18 of 24 lectures, 75 percent"` (or `"below 67 percent"` when short; `"no lectures recorded yet"` when 0 held — never `"0% shortage"`).
- **Progress Bars:** Decorative progress bars carry `clearAndSetSemantics {}` because the exact percentage is already in text, avoiding redundant percentage announcements.
- **Timetable:** Day tabs use `Role.Tab` inside `selectableGroup()`; each class slot reads chronologically: `"9:30 AM to 10:30 AM, Political Theory, Room 35, Theory, Dr. ..."`.
- **Notices:** Notice cards read `"11 Dec 2026, Mental Support during Examination, PDF/Image attachment"` in one clean focus stop.
- **Font Scaling & Contrast:** No fixed pixel heights on text containers (`heightIn(min = ...)` instead of fixed `height`), full support for `200%` system font scale, scrollable forms, and WCAG AA contrast ratios in both Light, Dark, and High-Contrast palettes.
