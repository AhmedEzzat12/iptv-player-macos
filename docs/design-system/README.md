# Marquee TV

Marquee TV is a design system for a Google TV (Android TV) app. It borrows the ideas that make Apple TV's interface feel calm and physical: content first, focus you can feel from the couch, depth instead of decoration. It is built for Android and does not use any Apple assets, fonts or names. It targets Jetpack Compose for TV (`androidx.tv:tv-material`), and every value here maps directly to a Compose parameter.

**Units.** Every length is in **dp on the 960 × 540 dp TV canvas**. At 1080p that is 2 px per dp. The tokens are written as `px` only because the page renders them in a browser, so read `16px` as `16.dp` (or `16.sp` for type).

---

## Principles

1. **Content is the interface.** Key art fills the screen. The UI stays out of the way: there are no boxes around content, no card borders and no chrome that competes with posters.
2. **Focus is the cursor.** There is no pointer, so the focused element must be unmistakable from 3 m away. Focus is shown by **lift**: the element scales up, casts a deep shadow and catches a light sheen. It is never shown by a thin outline alone.
3. **Depth, not decoration.** Hierarchy comes from scale, shadow and translucent material (`material` plus blur). It never comes from gradients, colour blocks or borders.
4. **Readable from the sofa.** The smallest text is 12 dp and is only used for uppercase labels. Body text is 16 dp. Synopses are clamped to 2 or 3 lines.
5. **Predictable D-pad paths.** Directions always move focus spatially, rows remember their last focused item, and disabled items stay focusable so the path never jumps.

## Canvas and layout

- **Canvas:** 960 × 540 dp.
- **Overscan-safe area:** `safe-x` (48) on the left and right, `safe-y` (27) on the top and bottom. Artwork may bleed to the edges, but text and controls never leave the safe area.
- **Shelves (rows):** a `title-3` heading, then `space-6`, then the cards with a `space-5` gutter. The last visible card is cut off by the screen edge on purpose: this **peek** tells the viewer the row scrolls. Shelves are separated by `space-8`, which also leaves room for the focus lift.
- **Card sizes:** poster 132 × 198 (2:3), so six fit per row. Landscape 248 × 140 (16:9), so three and a half fit and the last one peeks.
- **Scrolling:** the focused card keeps its row position (pinned to the left edge at `safe-x`) while content scrolls underneath it. Vertical moves bring the next shelf up to a fixed baseline.

## Colour

The system is **dark first**. The dark theme is the default, and the light theme exists for daytime and ambient modes.

- `bg` is the canvas. `surface-100` is used for sheets and settings pages. `surface-200` is the placeholder colour a card shows before its art loads.
- `focus-surface` / `on-focus` is the focus colour: white in dark mode, near-black in light mode. Only one element on the screen uses it at a time.
- `material` is translucent and always paired with `backdrop-filter: blur(30px)`, or a `Modifier.blur` scrim in Compose. Use it for the nav bar and for resting buttons over art.
- `accent` (sky blue) is reserved for progress, selected toggles and links, and is never used for big fills. `live` (red) is reserved for live and recording states.
- Text on artwork uses `on-art` over a `scrim` gradient, and a focused control on artwork uses `focus-on-art` / `on-focus-on-art`. These are the same in either theme because key art is always dark.
- `art-*` colours are **placeholders for mockups only**.

Every text token meets 4.5:1 on `bg`, `surface-100` and `surface-200` in both themes. The weakest pair is `ink-subtle` on `surface-200` at 4.63:1 (dark) and 4.76:1 (light).

## Typography

The typeface is **Inter** (Google Fonts). In production you can swap in Google Sans or Roboto without changing the scale. The scale is in two groups:

| Style | Size / line | Weight | Use |
|---|---|---|---|
| hero | 44 / 48 | 700 | Billboard title when there is no title art |
| title-1 | 34 / 40 | 700 | Detail page title |
| title-2 | 28 / 34 | 600 | Full-screen section header |
| title-3 | 22 / 28 | 600 | Shelf headings |
| headline | 18 / 24 | 600 | Card titles, button labels |
| body | 16 / 24 | 400 | Synopsis, list rows |
| callout | 15 / 22 | 500 | Metadata rows |
| caption | 13 / 18 | 500 | Badges, time left |
| overline | 12 / 16 | 700 | Uppercase eyebrow, +0.08em tracking |

Use sentence case everywhere except `overline`.

## The focus engine

This is the heart of the system. Every focusable element has a resting state and a focused state, and focus changes are animated.

| | Cards | Controls (buttons, tabs, rows) |
|---|---|---|
| Scale | `scale-focus` 1.08 | `scale-control` 1.05 (rows 1.02) |
| Shadow | `shadow-rest` → `shadow-focus` | none → `shadow-focus` |
| Fill | artwork unchanged, plus a white sheen | `material` → `focus-surface`, text → `on-focus` |
| Caption | posters: fades in under the card. Landscape: always shown, nudges down 8 dp | n/a |
| Press (OK) | `scale-press` 0.96 for 90 ms, then back | same |

**Motion.** Focus changes take 220 ms on `cubic-bezier(0.2, 0.9, 0.25, 1)`, which is quick to respond and settles softly. A press takes 90 ms. The sheen is a static radial highlight from the top left that fades in on focus. Under Reduce Motion, scale and shadow change instantly with no transition.

**Compose for TV mapping (tv-material):**

```kotlin
Card(
  onClick = onOpen,
  scale = CardDefaults.scale(focusedScale = 1.08f, pressedScale = 0.96f),
  shape = CardDefaults.shape(RoundedCornerShape(12.dp)),
  glow = CardDefaults.glow(focusedGlow = Glow(Color.Black.copy(alpha = .6f), 24.dp)),
) { /* key art */ }

Button(
  onClick = onPlay,
  scale = ButtonDefaults.scale(focusedScale = 1.05f),
  shape = ButtonDefaults.shape(CircleShape),
  colors = ButtonDefaults.colors(
    containerColor = Material, contentColor = Ink,
    focusedContainerColor = FocusSurface, focusedContentColor = OnFocus),
)
```

## D-pad behaviour

- **Initial focus:** the hero's first button, or the first card of "Continue watching" when there is no hero.
- **Rows remember** their last focused index, so going up and back down returns to the same card (`Modifier.focusRestorer()`).
- **Top nav:** pressing Up from the first shelf moves focus to the tab bar, and pressing Back from anywhere returns there first. A tab is *selected* (`surface-300` pill) separately from being *focused* (`focus-surface` pill).
- **Back** never exits the app from inside a page. It moves up one level, then to the tab bar, and only then exits.
- **Long-press OK** opens the context actions (add to list, mark watched).

## Voice and content

Keep copy short, calm and concrete. Buttons use a verb and stay under three words: "Play", "Resume", "Add to list". Metadata is separated by a middle dot: "2025 · Drama · 2 seasons". Time left is written as "38 min left" or "1 h 12 min left". There are no exclamation marks and no emoji. The only uppercase is the `overline` eyebrow ("NEW SEASON", "LIVE NOW").

## Iconography

The system uses **Material Symbols Rounded** at 24 dp, weight 500 and fill 1 for playback icons (play, pause, add, check, settings, search). Icons follow their text colour (`ink`, or `on-focus` when focused). There is no logo yet, so the product name is set in `title-2` until a mark exists.

## Accessibility

- Every focus state relies on scale, fill and shadow together, never on colour alone.
- Every text pair meets 4.5:1, and focus fills reach 16:1 or better.
- With Reduce Motion on, all transitions are dropped. Scale still applies, but instantly.
- TalkBack: each card announces its title, type and progress ("The Harbour, episode, 38 minutes left").

## Components

- **Buttons:** Button, Tabs (top nav)
- **Content:** PosterCard, LandscapeCard, Shelf, Hero
- **Status:** Badge, Progress
- **Lists:** ListRow (settings, with switch)

The components are CSS classes in `components/bundle.css`, prefixed `mq-`. Add `is-focused` to show the focused state in mocks. Hover also simulates focus.
