# Marquee TV migration

Running checklist for the plan in `AUDIT.md` (approved 2026-12-20 with D1–D6 as recommended).

- [x] Phase 0: design system files
- [x] Phase 1: audit
- [x] Phase 2: theme foundation and token test
- [x] Phase 3: components and previews
- [x] Phase 4: screens
  - [x] 1 Dialogs and menus
  - [x] 2 Favorites
  - [x] 3 Navigation (top tabs)
  - [x] 4 Search
  - [x] 5 Home
  - [x] 6 Movie page
  - [x] 7 TV show page
  - [x] 8 Movies and TV Shows
  - [x] 9 Live TV list
  - [x] 10 TV Guide
  - [x] 11 Settings
  - [x] 12 Add and edit playlist
  - [x] 13 Player
- [x] Phase 5: verification

## Approved decisions & deviations

- **Top tabs (D1):** Search (icon), Home, Live TV, Movies, TV shows and Favorites in the main pill, with Settings as a separate icon pill beside it.
- **Poster shelf gutter (D2):** `PosterGutter = space-4` (16 dp) so the 7th poster peeks 24 dp into the viewport; landscape shelves keep `space-5`.
- **App-specific components (D3):** channel rows, guide cells, poster grids, dialogs, text fields, notices and player controls are built from Marquee tokens (`MarqueeSurface` / `MarqueePanels` / `MarqueeSizes`) with no new colour or typography tokens.
- **Dense category rows (D4):** 40 dp `MarqueeListRow(dense = true)` for Live TV, Movies and TV shows category lists; Settings and menus keep 56 dp.
- **Errors and warnings (D5):** `MarqueeNotice` (`ink` text + rounded error icon) instead of inventing a `danger` token; `live` red stays reserved for live states.
- **Sentence case (D6):** applied across tabs, headings, buttons and menu labels, recorded in `docs/android-parity.md`.
- **Resting shadow:** drawn in the light theme only (`FocusEngine.kt`); invisible on dark `#0B0B0F` and saves GPU draw time on low-end TV hardware.
- **Liquid Glass floating chrome:** top tab bar pills, resting buttons/icon buttons, dialogs, and player floating overlays (options sheet, Up next card, status pill, play/pause indicator) use Liquid Glass (`MarqueeGlass.kt`): live 24 dp backdrop blur with subtle saturation boost on API 31+ (plus `FLAG_BLUR_BEHIND` on dialogs), translucent `material` fallback on API 28–30, convex inner lens sheen, and a curved specular rim highlight. Backdrop recording pauses automatically while scrolling shelves or during playback, and video `SurfaceView` overlays use smoked specular glass without switching off `SurfaceView`.
- **System font & `Icons.Rounded`:** uses the TV's system sans (Roboto/Google Sans) and `androidx.compose.material.icons.Icons.Rounded` rather than bundling Inter or Material Symbols.
- **Light theme:** fully implemented, unit-tested against `tokens.json`, and previewed (`MarqueePreviews.kt`), but not user-selectable until a theme setting is added.
- **Remaining non-designsystem literals:** four `0.dp` edge-to-edge hero top insets (`HomeScreen.kt`, `VodScreens.kt`), `Color.Black` video letterboxing (`PlayerScreen.kt`), and `android.graphics.Color.BLACK`/`WHITE` QR bitmap pixels (`PlaylistsScreen.kt`). Zero `Color(0x` or `.sp` literals outside `designsystem/`.
