# Antenna for Android phones: design

Status: **first-build UI complete — dark artwork-first cinema redesign** (2026-12-24). The requirements are the iPhone app as built:
[`docs/antenna-ios-requirements.md`](../../antenna-ios-requirements.md) (IDs such as `PLY-21` refer to it). The Google TV
app (`android/app`, design `2026-11-15-google-tv-design.md`) is the other Android target and shares everything below
the UI with this one.

## Decisions (owner, 2026-12-24)

| Question | Decision | Consequence |
|---|---|---|
| Visual language | **Dark artwork-first cinema** *(updated 2026-12-24; replaces plain Material You)* | Obsidian canvas (`#09090D`), ambient color washes extracted from artwork (`ArtworkPalette` in `:core`), hairline borders, floating dark capsule bottom bar, zero fake Liquid Glass sheen. Dark by default with optional "Follow system appearance" and the 7 Apple accent colors (APP-3, APP-4). Marquee TV (`docs/design-system`) stays TV-only. |
| Package and listing | **Same package `app.antenna.player`, one Play listing** | New module `:mobile`, same `applicationId` (`.debug` / `.scratch` suffixes for test copies, as on TV). Play serves the TV build to TVs and the phone build to phones. A phone build and a TV build can't be installed side by side on one device. |
| Shared player logic | **Extract into `:player`; the TV app uses it too** | One playback engine for both apps (phase 1). The TV app is re-checked after the move. |
| First usable build | **What the TV app has today** | See "First build" below. Downloads, PiP, Cast, reminders, sync and AI come after. |

### Version codes

Both builds would otherwise use the commit count (`git rev-list --count HEAD`) as `versionCode`, and Play refuses two
uploads with the same code in one listing. The phone build adds **`PHONE_VERSION_OFFSET = 500_000`**
(`TunerBuild`), so the two never collide and both keep increasing. Change it only before the first Play upload.

## Modules

```
:core     UI-free logic (TunerCore port), plain JVM            shared, unchanged
:data     Room, sync, guide, stream resolution, secrets        shared, unchanged
:player   PlaybackItem + PlaybackController (ExoPlayer,         shared; filled in phase 1 from the TV app's
          watchdog, failover, reconnect, progress, Up Next,     PlayerScreen.kt, which keeps only its TV chrome
          skip segments)
:shared   App services container, Prefs (Swift keys/defaults),  shared; new in phase 1, moved out of :app
          ScreenMemory
:app      Google TV UI (Compose for TV, Marquee TV)             TV only
:mobile   Phone UI (Compose Material 3)                         phone only
```

`:shared` exists because `Prefs` and the services container need the Compose runtime (state reads) and Android
`Context`, which `:data` shouldn't depend on, and they aren't playback, so they don't belong in `:player`.

## Mapping the iPhone shell to Android

| iPhone (requirement) | Android phone |
|---|---|
| Bottom tab bar: Home, Live TV, Movies, TV Shows, Search (NAV-1) | Material 3 `NavigationBar` with the same five destinations, in that order. Search is a normal destination (Android has no search tab role). |
| Per-tab navigation stacks kept while switching (NAV-2) | One back stack per tab (Navigation Compose `saveState`/`restoreState`). System Back pops the current tab's stack, then goes to Home, then leaves the app. |
| Re-tap a tab: back to its top page; re-tap Search: focus the field (NAV-4, NAV-5) | Same, on `NavigationBar` reselect. |
| Top bar with Downloads and Settings (NAV-3) | `TopAppBar` actions: Settings in the first build; Downloads arrives with downloads. |
| Settings as a sheet (§16) | A full-screen Settings destination (Material list → panes), the Android convention. |
| Banners, swipe up to dismiss (NAV-8) | Material `Snackbar` host at the bottom, above the navigation bar. |
| Pull to refresh with "pull" and "pull and hold" actions (SYN-8) | Material 3 `PullToRefreshBox` for the pull. The hold action is an iPhone invention; first build: pull = refresh playlists. |
| Portrait browsing, player follows rotation (APP-5, PLY-30) | Same: the activity is portrait while browsing; the full-screen player unlocks to `fullSensor` and goes immersive in landscape. |
| Persistent player overlay, mini player (PLY-1…PLY-3) | One `PlaybackController` owned by the activity; the full-screen player and the mini player are two presentations of the same `PlayerView`/surface (phase 3). |
| Now Playing (PLY-60) | Media3 `MediaSession` + notification (phase 3). |
| AirPlay (PLY-62) | Google Cast, later. |

## First build (phases 0–4)

Everything the shared code already supports, laid out as the iPhone app does:

- **Onboarding and playlists** (ONB-1…ONB-6, SYN-4 subset): Welcome, add/edit M3U, Xtream and Stalker, first sync,
  refresh, remove.
- **Home** (HOM-1…HOM-6, HOM-8, HOM-9): hero, Continue Watching, Up Next, On Now, recently added, top rated, favourites.
- **Live TV** (LIV-1…LIV-6, LIV-8): the iPhone's now/next channel list with categories, favourites, recent, hide and
  rename, catch-up.
- **Movies and TV Shows** (BRW-1…BRW-6, MOV-1…MOV-4, SER-1…SER-6 without downloads).
- **Search** (SRC-1…SRC-3).
- **Player** (PLY-1…PLY-4, PLY-10…PLY-16, PLY-20, PLY-21, PLY-30, PLY-40…PLY-44, PLY-50…PLY-55, PLY-60).
- **Settings**: Playlists, Playback, Guide & Library, Metadata, Appearance (dynamic colour on/off), About.

## Phases

0. **Shell** *(done 2026-12-24)*: `:mobile` module, dark cinema theme with ambient artwork palette and 7 accents, floating
   capsule tab bar with per-tab nested back stacks and re-tap behaviour, Settings destination, launcher icon. Builds in `check-build.sh`.
1. **Extract** *(done 2026-12-24)*: `:player` and `:shared` out of `:app`, and both apps use them. Checked on the TV
   emulator against the build from before.
2. **Library screens** *(done 2026-12-24)*: onboarding, playlist editor (M3U link or file, Xtream, Stalker, connection
   test), Live TV (On Now strip, filter, sort, source picker, category browser, favourites, recent, rename, hide,
   programmes and catch-up), Home (swipeable hero carousel + ambient wash, Continue Watching, Up Next, On Now,
   Recently Added, Top Rated, Favorites), Movies/Shows browse (grouped category chips, Categories organizer, sort,
   paged poster grid), Movie & Series detail pages (ambient hero, Cast, About, seasons, episode cards), Search
   (recent searches, discovery shelves, multi-kind results). Still to add later: custom groups, reminders, extra guide
   URLs and time shift in the editor.
3. **Player** *(first build done 2026-12-24)*: touch player with gradient scrims, gestures, rotation, tracks, speed,
   aspect, sleep timer, failover/reconnect, channel zap banner, Up Next countdown card, and Episodes drawer. To do:
   mini player, background audio notification, statistics.
4. **Settings** *(done 2026-12-24)*: Playlists, Hidden, Playback, Guide & Library, Metadata, Appearance, and About.

Then, in the order a phone user would miss them: downloads (DL-*), Picture in Picture (PLY-61), reminders with exact
alarms (fixing GAP-1 rather than copying it), Cast, mpv fallback (shared with TV), tablets (the iPad's grid guide and
sidebar), sync, AI features.

## Open questions

- **Tablets.** The iPad has the guide grid and a sidebar; the first build is phone layouts only, stretched on tablets.

## Testing

- `android/scripts/check-build.sh` builds and tests `:mobile` too.
- A phone emulator AVD (`antenna-phone`, Pixel profile, Google APIs arm64) against the test kit, as for TV.
- Owner devices: only `scratch` builds (`app.antenna.player.scratch`), never their own copy.
