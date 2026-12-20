# Marquee TV audit of the Google TV app

Phase 1, 2026-12-20, at `a24975d`. Read from the source in `android/app` and checked on the `antenna-tv` emulator
(API 36, 1920×1080, density 320 = 960×540 dp) with the test kit's library. The player was read, not run. Nothing was
checked on the TCL TV. No app code has changed.

## 1. Decisions needed

Places where the design system conflicts with the app or with itself. Each has a recommendation.

| # | Question | Recommendation |
|---|---|---|
| **D1** | **Top tabs or the left rail?** Marquee has a centred top tab bar with 4–6 tabs. The app has a left rail with 7 sections: Search, Home, Live TV, Movies, TV Shows, Favorites, Settings. | **Top tabs.** Search (icon), Home, Live TV, Movies, TV Shows and Favorites in the pill, and Settings as a separate icon button beside it. All 7 sections stay. This replaces how you move between sections, not the pages or their back stack. Cost: list pages lose about 60 dp of height (roughly one channel row) and gain about 48 dp of width. |
| **D2** | **Poster rows can't peek with the given sizes.** Six 132 dp posters with 20 dp gutters from `safe-x` put the 7th at exactly 960 dp, the screen's edge. "Six fit" and "the last card peeks" can't both be true. | Use `space-4` (16) as the gutter in **poster** shelves: the 7th then shows 24 dp. Landscape shelves keep `space-5` and already show 108 dp of the 4th card. |
| **D3** | **Parts of the app have no Marquee component:** channel row, guide cell, category list, poster grid, text field, dialog/menu, player controls. | Build them in `designsystem/` from existing tokens, with ListRow's focus look. No new colours or type styles. |
| **D4** | **Category lists would show about 7 rows instead of 12.** ListRow is at least 56 dp; today's rows are 38 dp, chosen because providers have dozens of categories. | Add a 40 dp dense ListRow for category lists only. Settings and menus use 56 dp. |
| **D5** | **No error or warning colour.** The app uses three ad-hoc ones for sync errors and "password needed". `live` is reserved for live and recording. | `ink` text with an error icon, so no new token. The alternative is for you to add a `danger` token. |
| **D6** | **Sentence case or the Apple apps' title case?** Marquee wants "Continue watching"; this app copies "Continue Watching" from the Apple apps. | Follow Marquee, and record it in `docs/android-parity.md`. |

Defaults I'll use unless you object:

- **Font:** keep the system font. Inter as a downloadable font needs Play services and a network on first launch, and
  the app is sideloaded too. The README allows Roboto or Google Sans.
- **Blur:** none behind `material`. `Modifier.blur` blurs an element's own content, not what's behind it; blur needs API 31
  (minSdk is 28), and a full-screen fill already costs about 10 ms on the TCL TV. `material` is 72% opaque, so it reads
  without it.
- **Light theme:** built, tested and previewed, but not reachable: the app has no light-mode setting.
- **Icons:** `Icons.Rounded` from the icon library already in use, rather than adding Material Symbols.
- **"Watched":** stays the app's own `completed` flag (business logic). Only the bar hides below 2% and above 95%.
- **Values missing from `tokens.json`:** the 1.02 row scale, 220/90 ms, the easing curve, the sheen and component sizes
  exist only in the READMEs or CSS. They go in `designsystem/` with a comment naming their source. `tokens.json` also
  describes `scale-control` (1.05) as covering list rows; the README's 1.02 wins.
- **Card titles:** `headline` 18/24 as the READMEs say, not the 16/22 in `bundle.css`.

## 2. Stack

| | |
|---|---|
| UI | Compose for TV only: `androidx.tv:tv-material` 1.1.0. No phone Material 3, Leanback or XML layouts |
| Compose | BOM 2026.09.00 |
| Toolchain | Kotlin 2.4.21, AGP 9.5.1, JDK 27, bytecode 26; minSdk 28, target 36, compile 37 |
| Modules | `:core`, `:data`, `:player`, `:app` (all UI) |
| Navigation | `AppShell`: sections in `ModalNavigationDrawer` plus a hand-made page stack (`navigation-compose` is unused) |
| State | State held in the composables; there are no ViewModels |
| Missing | Previews (`ui-tooling`) and unit tests in `:app`. `check-build.sh` runs no `:app` tests |

**Proposed home:** package `app.tuner.tv.designsystem` in `:app`, since all UI is there. The Kotlin theme is written by
hand with a unit test that parses `tokens.json` and compares every value: simpler than a generator for one file of about
50 values. `check-build.sh` and `check-tests-ran.py` get `:app` added.

## 3. Current value → token

### Colour (`ui/Theme.kt` plus literals)

| Current | Used for | Token |
|---|---|---|
| `#0B0B0D` (also `res/values/colors.xml`) | page | `bg` `#0b0b0f` |
| `surface` `#1C1C1F` | open rail, card placeholder, field | `surface-100` (panels), `surface-200` (placeholders) |
| `raised` `#26262A` | dialogs, player options | `surface-100` |
| `glass` white 14% | resting buttons | `material` |
| `glassStrong` white 22–30% | selected pill | `surface-300` |
| white 5–16% | resting rows, guide cells, panels | `surface-200` on `surface-100`, else transparent |
| white | text; focus fill | `ink` / `on-art`; `focus-surface` / `focus-on-art` |
| `secondary` white 64% | metadata | `ink-muted` |
| `tertiary` white 42%: **4.04:1, fails 4.5:1** | captions, notes | `ink-subtle` |
| `onFocus` `#111114`, `Color.Black` | text on focus | `on-focus` / `on-focus-on-art` |
| `accent` `#00D4FF` | progress, favourites, status text | `accent` `#4cc2ff` |
| `live` `#E5383B`, and `#E53935` in the player, white text: **4.23:1** | LIVE | `live` `#ff5a4f` with `on-live` |
| `#FF6B6B`, `#FF6E6E`, `#FFB74D` | errors, warnings | none: D5 |
| fades of `bg` and black, 35–97% | hero, title page, player | `scrim` gradients |

Accent on a focused (white) row is barely visible in either palette, so Live TV's progress bar uses `on-focus` there.

### Type

| Current (size/line, weight) | Used for | Token |
|---|---|---|
| displaySmall 40/46 bold | hero, title page | `hero` 44/48; `title-1` 34/40 |
| headlineMedium 28/36 | player title | `title-2` 28/34 |
| headlineSmall 26/32 bold | page and dialog titles | `title-2` |
| titleLarge 22/28 semibold | playlist name | `title-3` |
| titleMedium 18/24 semibold | **shelf headings** | `title-3` 22/28 |
| titleSmall 15/20 semibold | buttons, card titles, rows | `headline` 18/24 (buttons, cards), `body` (rows) |
| bodyLarge 17/24 | metadata line | `callout` 15/22 |
| bodyMedium 15/21 | synopsis, category rows | `body` 16/24 |
| bodySmall 13/18 | captions | `caption` |
| labelLarge 14, labelMedium 12 | player | `caption`, `overline` |
| Eyebrow 12/16, 1.4 sp tracking | eyebrows, badges | `overline`, +0.08em (0.96 sp); badges +0.04em |
| literal 22 sp | text fields | `title-3` |

### Spacing, sizes and radius

| Current | Token |
|---|---|
| 14, 10, 18, 22, 6 dp (the most common gaps) | nearest of `space-1`…`space-6` (4/8/12/16/20/24) |
| shelf gutter 22, heading to cards 14, between shelves 22 | `space-5` (posters: D2), `space-6`, `space-8` |
| page inset: 96 left (rail), **24 right**, 27 top | `safe-x` 48 both sides, `safe-y` 27 |
| posters 124 wide on shelves, 132 in grids | 132 × 198 |
| landscape 248, channels 220, episodes 260 | 248 × 140 |
| buttons 44 high, 24 side padding | 48, 28 |
| radius 10, 12, 14 (cards, rows) | `radius-md` 12 |
| radius 16, 18 (panels) | `radius-lg` 16 |
| radius 26 (dialogs, options) | `radius-xl` 24 |
| radius 4, 5 (badges); 50%, circles | `radius-sm` 6; `radius-pill` |

About 340 `.dp` literals, 26 `.sp` and 120 raw colours. Most are in LiveScreen, PlaylistsScreen, VodScreens,
Components and PlayerChrome.

## 4. Focus gaps

| Marquee | Today |
|---|---|
| Cards: lift, shadow and sheen, no border | 1.08 and shadow, plus a **2.5 dp white border** and no sheen |
| Controls 1.05, rows 1.02 | 1.06 / 1.08 buttons; rows 1.0, 1.02, 1.03; rail 1.0 |
| 220 ms on the Marquee curve, press 90 ms | **tv-material's fixed 300 ms in, 500 ms out, 120 ms press.** It has no parameter for this, so the wrappers turn its scale off and animate their own |
| Press 0.96 | Not set |
| Poster caption only on focus | Always visible |
| Landscape caption nudges 8 dp | Doesn't move |
| `focus-on-art` is separate from `focus-surface` | One white for both (the same in dark) |
| Disabled controls stay focusable | Not needed yet: nothing is ever disabled |
| Reduce Motion | Compose already shortens its animations when the system's animator scale is 0, but the hero still auto-advances |

**Already right:** white focus fill with dark text, selected and focused as separate states, and cached artwork layers
(`artworkLayer`), which the new hero must keep.

## 5. D-pad and layout gaps

| Marquee | Today |
|---|---|
| Back: up one level, then the tab bar, then exit | Page → section → Home → **exits straight from Home's content**. Live TV, Movies and TV Shows first go back to their category list, which stays |
| Up from the first shelf reaches the tab bar | No tab bar; Left opens the rail (D1) |
| Focused card pinned at `safe-x` | Android TV's default: focus drifts to about half-way along the row, then the row scrolls |
| Each row remembers its card | Only the page as a whole does. Shelves have no `focusRestorer()` |
| Next shelf moves to a fixed baseline | Works on Home only; not on Search or Favorites |
| Hero Play has initial focus | Works |
| Auto-advance only while the hero isn't focused, at most 5 items | Advances **while Play is focused**, with 6 items. Under Marquee's rule it will rarely move by itself, since the hero starts focused; Right from "More info" still changes title |
| Long-press opens actions | Works on cards, channels and categories; not on On Now cards or search's channel results |
| Nothing readable outside the safe area | Home's shelf headings sit about 10–14 dp from the top (27 needed); right edges on Live TV, Movies and Settings are 24 dp in (48 needed); rail icons are about 22 dp in |
| Every page has something to focus | Empty Favorites has nothing, so focus stays in the open rail |

**Accessibility:** a focused card gives TalkBack **nothing**. The emulator's accessibility tree shows an empty node: the
artwork has no description, and the caption sits outside the focusable card. Every poster and landscape card is affected.

## 6. Screens and migration order

Lowest risk first, Home before Settings, player last. One commit each.

| # | Screen (file) | Marquee pieces | No match | Risk |
|---|---|---|---|---|
| 1 | Dialogs and long-press menus (`Organize`, `TitleMenu`) | ListRow, Button | dialog panel, text field | Low. Keep the code that ignores the OK press still held when a menu opens |
| 2 | Favorites | Shelf, PosterCard, LandscapeCard, Badge, Progress | empty state | Low |
| 3 | Navigation (`AppShell`) | Tabs | | **High** (D1). Early because every page's insets depend on it |
| 4 | Search | Shelf, both cards, Button | search field | Medium: the field's Left and Down key handling |
| 5 | Home | Hero, Shelf, both cards, Badge, Progress | | Medium: performance and focus return |
| 6 | Movie page | Button, Badge, Progress | title block, credits | Medium |
| 7 | TV show page | as above, plus LandscapeCard for episodes | season picker (Buttons) | Medium |
| 8 | Movies and TV Shows | PosterCard, ListRow (dense) | grid | Medium: focusing a category selects it |
| 9 | Live TV list | ListRow (dense), Button, Badge, Progress | channel row | Medium: same |
| 10 | TV Guide | Button, Progress | guide cells, time ruler | High: custom paging and focus. Restyle only |
| 11 | Settings | ListRow with switch, Button | playlist panel | Low |
| 12 | Add and edit playlist | Button, ListRow with switch | text field, QR panel | Medium: keyboard handling |
| 13 | Player: options, then controls | ListRow, Badge, Progress | scrubber, spinner, Up Next | **High.** Colours and type only; or leave it out |

`TunerTheme` and `MarqueeTheme` run side by side until step 13, then the old one goes. Screens will look mixed meanwhile.

## 7. Risks

- **Focus could get harder to see on the real TV.** Without the white border, a black shadow on a near-black page is
  almost invisible, leaving scale and the sheen to do the work. Marquee itself asks for focus that is unmistakable
  from 3 m. I'll follow the spec, but check Favorites (step 2) on the TCL TV before going further.
- **Performance.** The TCL TV is at its limit during focus animations (15–17 ms a frame). The sheen, larger shadow and
  moving captions all add drawing. Repeat the `gfxinfo` run from `docs/android-devices.md` after Home, against 6.2% janky.
- **Focus regressions.** Focus return after pages and the player took many small fixes, each explained in comments. They
  move as they are. There are no UI tests, so each screen gets a scripted D-pad run on the emulator.
- **Hidden poster captions.** Providers often send wrong or untitled artwork. Missing art shows the title; *wrong* art
  will have no title until focused.
- **Divergence from Apple.** Tabs, sentence case, hidden captions and the new accent move this app away from the Apple
  apps it was ported from. The TV design spec and `docs/android-parity.md` need updating with step 3.
