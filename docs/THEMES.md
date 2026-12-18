# The theme system

This branch replaces the app's single light/dark palette with a theme system: several complete
looks, each with its own colours, corners, type weight and card treatment, all built so that no
screen has to know about any of them.

## What a theme is

A theme is one resolved `ArsdThemeSpec` (`ui/theme/ArsdThemeSpec.kt`). It holds:

| Part | What it decides |
| --- | --- |
| `colors` | A full Material 3 colour scheme, every role filled, including the surface containers and inverse colours |
| `semantic` | The app's own colours: success, warning, their containers, the hairline edge, muted text |
| `shapes` | Corner radii, from the small chips up to the header card |
| `typography` | Text weight and letter spacing. Sizes never change between themes |
| `surface` | How a card meets the page: an outlined edge, a filled tone, or a soft shadow |
| `hero` | The two ends of the coloured header card on Home, and the two text colours that are readable on both |

A screen reads the theme through `LocalArsdTheme.current`, or through `MaterialTheme` for the
standard roles. Nothing in a screen picks a colour of its own.

## The themes

| Theme | What it is |
| --- | --- |
| **Campus** | The default, unchanged. Warm paper, deep navy accent, thin outlined cards, firm corners |
| **Midnight** | Deep ink blue with a cool silver accent, filled cards, soft corners. For reading at night |
| **Aurora** | Teal flowing into violet, lifted cards, very round corners. The boldest of the set |
| **Sunrise** | Amber and coral on cream, lifted cards, round corners. Bright without glare |
| **Graphite** | Black, white and grey, sharp corners, thin rules. Quiet and plain |
| **Verdant** | Forest green on moss, filled cards, even corners |
| **Orchid** | Plum and magenta, lifted cards, very round corners |
| **Wallpaper** | The palette Android builds from the phone's wallpaper (Android 12 and newer). On an older phone it falls back to Campus rather than to a made-up palette |

Each theme has a light and a dark appearance. The light/dark choice (System, Light, Dark) and the
high-contrast switch apply on top of whichever theme is chosen.

## How contrast is guaranteed

Two mechanisms, and both are needed.

1. **Built in.** Every text colour is derived by `ArsdColorMath.inkOn` or `ensureContrast`, which
   measure the WCAG ratio against the surface the text actually sits on and move the text colour
   until it passes. A seed colour that lands badly produces a readable theme, not a pretty failure.
2. **Checked.** `ThemeContrastTest` walks every theme in light and dark, with high contrast off and
   on, and checks every pair the app draws: text on each surface, each container pair, the accent
   used as text, the app's success and warning colours on their own containers, the header card's
   text against both ends of its gradient, and the 3:1 edges of controls. A theme that fails does
   not ship.

The header card is the case that used to be unsafe: its text was the primary text colour at 88%
alpha over a gradient, so a new palette could quietly drop it below a readable contrast. It now has
its own two opaque text colours, chosen against the harder end of the gradient.

## Accessibility rules this branch keeps

- **Nothing is carried by colour alone.** Every theme chip and every theme card carries its name as
  text; the card says "In use" next to a tick, not only a coloured border.
- **Every control keeps its label, its role and its 48dp target.** The palette button is 48dp with
  the label "Change theme". Each theme card is one radio button whose label is the theme's name and
  description, and whose state says whether it is the theme in use.
- **A theme change is announced.** Picking a theme sets the app's message line, which is a polite
  live region, so a screen reader says "Theme changed to Midnight". A colour change on its own would
  be silent.
- **The picker is a picture plus words, not a picture instead of words.** The preview inside each
  card is cleared from the accessibility tree; the description is what a screen reader reads.
- **Focus order does not change.** The palette button is added to the Home top bar as one more
  action; nothing else in the bar moved.
- **Reduce motion is respected.** `rememberReduceMotion` reads Android's animator scale, and the
  picker's selection animation drops to zero when it is off.
- **Font scale is respected.** Text stays in `sp` at the sizes the app already used; themes vary
  weight and tracking only, and the tests assert no theme lowers a size.

## Adding a theme later

1. Add an entry to `ThemeFamily` in `data/Models.kt` with an `id`, a `label` and the sentence a
   screen reader will read.
2. Add its seeds in `ArsdThemes.seedsOf` and its traits in `ArsdThemes.traitsOf` (corner radii,
   type weight, surface treatment, header pattern).
3. Add its two header-card ends in `ArsdThemes.heroFor`.
4. Run `ThemeContrastTest`. If a pair fails, the test names it and the ratio.

No screen changes, because no screen holds a colour of its own.

## Where the picker is

- The palette button in the Home top bar, one tap to the picker.
- Settings → Appearance: the current theme, the light/dark choice, the high-contrast switch, and
  every theme as a named chip.
- The You tab → Appearance: the same picker, for people who look for settings there.
