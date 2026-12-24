# Antenna for iPhone: requirements (as built)

What the iPhone app (**Antenna**, built from `Sources/Tuner` + `iOS/Sources`) does today: every screen, feature and
behaviour, written as requirements so another platform can be built against it. It describes the app as it is, not a
wish list. The Android phone app (`docs/superpowers/specs/2026-12-24-android-phone-design.md`) is built from this file.

- **Snapshot:** `main` at `4239cca` plus the working tree of 2026-12-24 (which shortens some Settings copy and brings
  AirPlay re-wrapping to iPhone/iPad, still uncommitted). Re-check a requirement against the Swift before porting it
  if the code has moved on.
- **Scope:** the iPhone layout (`tunerCompact`). iPad differences are noted where an Android tablet would care
  (marked **iPad**). Mac-only features (recordings, Sparkle updates, keyboard-driven UI, menu bar) are out of scope
  except where they leak into the iPhone UI.
- **IDs** (`NAV-3`, `PLY-12`…) are stable: refer to them from commits, roadmap items and parity notes. Don't renumber;
  add new ones at the end of a section.
- Values in `code` are the Swift names (`Preferences.swift`) so ports keep the same keys and defaults.

---

## 1. Platform and app

| ID | Requirement |
|---|---|
| APP-1 | iOS/iPadOS 26 or later. Shown as **Antenna** everywhere visible (`Distribution.appName`); code, data folders and bundle IDs stay "Tuner". |
| APP-2 | A media player only: it ships no channels, playlists, logos or links to lists. About says so: "Antenna doesn't provide any channels, movies or shows. You're responsible for the playlists you add." |
| APP-3 | Dark by default. Settings → Appearance → "Follow system appearance" (`followSystemAppearance`, off) lets it follow the system; when off the app is always dark. |
| APP-4 | Accent colour from seven themes (`accent`, default **cyan** `#00d4ff`): cyan, blue, purple, crimson, orange, green, gold. |
| APP-5 | Browsing is portrait only on iPhone. The full-screen player can rotate (see PLY-30). **iPad:** every orientation. |
| APP-6 | Library (SQLite) lives in the app container. Downloads live in `Documents/Downloads` (Files › On My iPhone › Antenna › Downloads), excluded from iCloud backups. |
| APP-7 | Network: plain-HTTP providers must work (ATS `NSAllowsArbitraryLoads` only). Local network permission is used for the AirPlay bridge and Send to TV. |
| APP-8 | Credentials and stream URLs are never logged or written anywhere but the encrypted library; Xtream stream URLs (which contain the password) are resolved per playback/transfer, never stored. |
| APP-9 | Screen stays awake while something plays, whichever engine plays it. Paused, ended or failed playback lets the phone lock as usual. |
| APP-10 | Background audio: a playback audio session is activated when playback starts (not at launch, so opening the app doesn't stop other audio). Sound plays with the ringer switch off. Leaving the app keeps audio playing (the video layer is detached unless PiP is showing it). |

## 2. Navigation and app shell

| ID | Requirement |
|---|---|
| NAV-1 | A bottom tab bar with five tabs: **Home, Live TV, Movies, TV Shows, Search** (Search uses the system search tab role, at the trailing end). **iPad:** a top tab bar that can open as a sidebar, with a sixth **Downloads** tab carrying a badge of active downloads. |
| NAV-2 | Each tab has its own navigation stack (movie/show pages push onto it), kept while switching tabs. |
| NAV-3 | Top bar of every tab: a **Downloads** button (filled icon while anything is downloading) that pushes the Downloads page onto that tab's stack, and a **Settings** (gear) button that opens Settings as a sheet. Screens draw their own headers; the bar has no title. |
| NAV-4 | Tapping the open tab again returns it to its top page (closes a pushed movie/show page, and a pushed Downloads page). |
| NAV-5 | Tapping the Search tab while Search is open puts the cursor in the search field. The first tap into Search leaves the keyboard closed so results and the tab bar stay visible. |
| NAV-6 | Heroes (Home, movie and show pages) run up under the status bar and top bar with no dimming band over their artwork. |
| NAV-7 | The player is one persistent layer above all tabs (one engine view, moved between presentations; playback never restarts when it moves). See PLY-1. |
| NAV-8 | **Banners**: transient in-app notices (reminders, sync results, errors) drop in at the top. iPhone shows only the newest; dismissing it brings back the one before. Swipe up to dismiss (no close button on iPhone). Optional action button (e.g. "Watch"). Errors are styled as errors. A thick material, not glass, on iPhone so the top bar's glass buttons don't show through. |
| NAV-9 | **Offline notice**: a slim notice at the top of Home, Movies, TV Shows and Live TV while there's no network: "You're offline — your downloads are still available", with **Go to Downloads**. |
| NAV-10 | **Trailer overlay**: above everything (player and banners included), a dimmed, blurred backdrop with the trailer at 16:9. YouTube trailers play in YouTube's official embedded player (IFrame API in a web view with an https base URL built from the bundle id), direct links in the system player. ✕ or a tap outside closes it. Opening it pauses the main player; closing it resumes. Fallback card "This trailer can't play here" with **Open in YouTube** when it can't play (API error, or no player within 20 s). |
| NAV-11 | Pull to refresh on **Home, Movies, TV Shows and Live TV** (see SYN-8). |

## 3. Onboarding

| ID | Requirement |
|---|---|
| ONB-1 | While there are no playlists, Home and Live TV show the Welcome screen: "Welcome to Antenna", "Live TV, movies and shows from your IPTV provider, all in one place.", a note that the app provides no channels, and cards to add an **M3U playlist**, an **Xtream Codes** account or a **Stalker portal**, plus **Open M3U File…**. Each opens the playlist editor (ONB-3) for that type. |
| ONB-2 | The Welcome screen never flashes at launch: it waits until the playlist list has loaded once. |
| ONB-3 | **Playlist editor** (sheet; add or edit). Fields by type: **M3U**: Name, Playlist URL or **Choose File…**; a pasted Xtream `get.php` link offers **Use Xtream Codes** (so movies, shows and catch-up work). **Xtream**: Name, Server, Username, Password; pasting a `get.php`/`player_api.php` link into Server fills all three. **Stalker**: Name, Portal URL, MAC address (validated as six hex pairs, `00:1A:79:12:AB:CD`). |
| ONB-4 | Editor → **Advanced Options**: Content (Include Live TV, Include Movies & Shows, Refresh: use Settings / per-playlist interval / manual), Guide (Load provider guide automatically, Guide URL, Extra guide URLs, Guide time shift in hours: "Corrects guides published in the wrong time zone."), Connection (User agent, Backup server URLs, one per line). |
| ONB-5 | **Test Connection** before saving ("Connecting…", then the result). URLs without a scheme get `http://`. Text fields never auto-capitalise (a capitalised username fails the login), each field has an explicit label, and the keyboard type matches the field. |
| ONB-6 | Saving a new playlist syncs it right away (SYN-1). A playlist added from another device by iCloud sync without its password shows "Added from another device" and asks for the password; it stays off until it's entered. |

## 4. Home

| ID | Requirement |
|---|---|
| HOM-1 | **Hero carousel** at the top, edge to edge: up to six recently added titles with artwork, alternating movies and shows, in a stable order (the carousel doesn't jump as details arrive). Each shows backdrop (online metadata first, then the provider's), title logo or title, metadata line ("2019 · Drama · ★ 7.4"), plot, **Play** and **More Info**, and page dots centred under the buttons. |
| HOM-2 | The hero rotates every 8 s. Rotation stops while the player is full screen; a swap due during a scroll waits for the scroll to end (at most 10 s). Swipe sideways to change title. Missing provider details and online metadata for hero items are fetched in the background and fade in. |
| HOM-3 | Shelves below, each only when non-empty, in this order: **Continue Watching**, **Up Next**, **On Now**, Top 10 rows (HOM-7), "Because You Watched …" rows (AI-2), **Recently Added Movies**, **Recently Added Shows**, **Top Rated**, **Your Favorites**. |
| HOM-4 | **Continue Watching**: 16:9 cards with resume points, most recent first, captioned with time left ("12 min left"). Tap resumes. Long press: Resume, Mark as Watched, Remove from Continue Watching. Pictures in order: episode still (online, then provider), show/movie backdrop (online, then provider), posters. |
| HOM-5 | **Up Next**: the next episode of each show whose latest watched episode was finished, played from the start ("S1, E4 · Next Episode"). Long press: Play S1, E4; Go to Show; Mark as Watched; Remove from Continue Watching. Episode lists for watched shows that aren't in the library yet (synced from another device, provider re-upload) are fetched in the background so these rows work without opening the show. |
| HOM-6 | **On Now**: favourite channels (else recently watched) with the programme on now; refreshed every minute. Cards: programme artwork or tinted gradient, channel logo, programme title, time left, progress, red LIVE pill. |
| HOM-7 | **Top 10** (off by default, Settings → AI → Home): "Top 10 Movies" and "Top 10 TV Shows", only titles the playlists have, each with the chart's own rank as a large numeral beside the poster (gaps kept: "1, 3, 4"). Row subtitle names the chart ("This week in Egypt", "Popular now"), never a service name. |
| HOM-8 | Poster cards' long press: Play, Add to/Remove from Favorites, Copy Title, Copy Stream URL. Tap opens the title's page. |
| HOM-9 | Empty states: "Getting Your Library Ready" while playlists sync; "Nothing Here Yet" with **Browse Live TV** when there's nothing personal to show. |

## 5. Live TV

| ID | Requirement |
|---|---|
| LIV-1 | **iPhone:** channels as a vertical list. Each row: logo, optional number (`showChannelNumbers`), name, programme on now with progress, and "Next · 21:00  Title"; "No guide information" when there's none. Tap plays the channel **full screen**. Long press opens the channel menu (LIV-6). **iPad:** preview header + programme guide grid (LIV-10). |
| LIV-2 | **Category bar** above the list: a filter field and buttons on one row, chips scrolling below: All, Favorites, Recent, custom groups, then categories. A source picker ("All Sources" or one playlist) filters the categories. **Categories** opens a searchable browser of every live category grouped by source with counts. |
| LIV-3 | Typing in the filter is debounced before querying (libraries have 20k+ channels). Sort: provider order (default), name, or channel number (`channelSort`). |
| LIV-4 | Category chip long press: Rename…, Use Original Name, Hide Category. If the selected category gets hidden, the list falls back to all channels. |
| LIV-5 | Scopes and their empty states: **Favorites** ("No Favorites Yet"), **Recent** ("Nothing Watched Yet", most recent first; its order stays stable while zapping through it), a **custom group** ("This Group Is Empty"), a filtered list with nothing in it ("No Channels", "Hidden channels and categories are not listed", **Show All Channels**). "Loading channels…" until the first list arrives. |
| LIV-6 | **Channel menu**: Play, Play Full Screen, Add to/Remove from Favorites, Add to Group (with New Group…), Remove from Group, Rename… (and Use Original Name), Hide Channel. |
| LIV-7 | **Programme actions** (from search, guide or programme details): airing → Watch Live / Play from Start (if catch-up covers it); upcoming → Remind Me, Remind Me and Switch Channel, Remove Reminder; past within the archive → Watch (catch-up); Details…. |
| LIV-8 | **Catch-up/timeshift**: Xtream, Flussonic, append/shift and `catchup-source` templates, Stalker. Only offered inside the provider's archive window. Catch-up padding (`catchupPaddingMinutes`, 0) starts programmes early. Shown as a CATCH-UP tag in the player. |
| LIV-9 | **Reminders**: lead time `reminderLeadMinutes` (2; choices "When it starts", N minutes before). At the lead time a banner "<Title> starts soon" / "is on now" with **Watch**, plus a system notification. With auto-switch, the channel opens full screen when the programme starts (within its first 2 minutes). Expired reminders are deleted. See GAP-1. |
| LIV-10 | **iPad guide grid**: sticky time ruler (Earlier / Now / Later), channel column, programme rows (fixed 64 pt rows), ≈300 pt per hour showing 1.5–4 hours, now line refreshed every 30 s, past/current styling. Programmes load lazily for rows on screen. A tap previews the channel in the header; a second tap opens it full screen. |
| LIV-11 | Hide adult content (`hideAdultContent`, off) hides adult categories everywhere, including recommendations. |

## 6. Movies and TV Shows (browse)

| ID | Requirement |
|---|---|
| BRW-1 | One browse page per library: large title, category chips, **Sort & View** menu, search field, and a poster grid paged 200 at a time (the next page loads when its footer scrolls into view). |
| BRW-2 | Sort (`vodSort`, default Recently added): Recently added, Name, Year, Rating, Provider order. Poster size (`posterSize`, 150): Small 120, Medium 150, Large 190. |
| BRW-3 | **Category grouping**: providers' long category lists are grouped into menus (Featured, Languages & Countries, Platforms, Genres, By Year (newest first), Sports, Kids, Quality, More), read from English and Arabic names (`CategoryClassifier`). A group chip shows the chosen category's name while one of its categories is selected. |
| BRW-4 | **Categories organiser** (sheet): Category Names (`categoryNameStyle`: **English When Available** / Arabic When Available / As the Provider Names Them), pin categories (pinned ones become chips first, in pin order, and stay in their group menu), hide categories (hidden ones and their titles are left out everywhere). User renames win over every style. Tap a category to show it and close the sheet. |
| BRW-5 | States: "Loading Movies/TV Shows" ("Your playlists are still syncing."), error "Couldn't Load …" with **Try Again**, empty library, and Stalker's per-category note ("Stalker portals load movies one category at a time"; a Stalker category's items load on first open). |
| BRW-6 | A remembered category that was removed or hidden falls back to All. A new category starts from a blank grid; search/sort changes keep showing old results until the new ones arrive. Search typing is debounced. |

## 7. Movie page

| ID | Requirement |
|---|---|
| MOV-1 | Full-bleed backdrop hero (~64% of the page height) running under the bars, title logo (with the playlist's own title under it) or title text, metadata line, where it comes from ("Playlist › Category"), genres as capsules (up to four), rating with source ("IMDb 8.0", else the provider's unlabelled "★ 7.4"). iPhone omits the side poster. |
| MOV-2 | Buttons: **Play** or **Resume (12 min left)**, **Download** (MOV-5), **Trailer** (when there is one), favourite (heart), and a "…" menu: Remove from Continue Watching, View on IMDb, Copy Title, Copy Stream URL. Buttons collapse to icons when the row is narrow. |
| MOV-3 | Then: Cast shelf (round photos, initials fallback, name and character), **About** (full synopsis plus a label/value grid: cast, director, genre, release date, duration, original title, playlist, category), "More Like This" (AI-2), and a credit line ("Metadata from Cinemeta", plus TVmaze when its pictures are used). |
| MOV-4 | Provider details are fetched lazily and merged; online metadata fills gaps and never blocks the page. Merge rule: the provider wins where it has a value (plot language, real duration); metadata wins for ratings with a named source, cast with photos, and title logo. Details aren't re-fetched for 15 minutes per session. |
| MOV-5 | Download control: "Download"; while downloading a progress ring whose menu offers Pause / Resume / Cancel Download / Show in Downloads; once saved "Downloaded" with Show in Files and Delete Download… (asks first); a failed one offers Try Again / Remove Download. |

## 8. TV show page

| ID | Requirement |
|---|---|
| SER-1 | Hero as MOV-1, with **Play S1, E1** or **Resume S2, E4**: resume the most recent unfinished episode, else the one after the most recently finished, else the first. Favourite, trailer and a "…" menu with **Mark Show as Watched / Unwatched** (asks first). |
| SER-2 | **Season picker** (regular seasons first, specials last). Without a user choice the page follows the next-up episode's season. Beside it **Download** (whole season, asks with the episode count; "Downloading 3 of 10"; "Downloaded"; "Download N More" when partly saved) and a "…": Mark Season as Watched / Unwatched. |
| SER-3 | **Episode cards** (16:9): picture, "E3 · Title", duration, two-line synopsis, progress bar, watched checkmark, IMDb rating, download badge. Provider titles that only restate the number ("Episode 3", "Show S01E03", "1x03") are replaced by the catalogue title. |
| SER-4 | Episode pictures follow `episodeThumbnails` (**show** / blur unwatched / hide). Blurred cards never show the sharp picture, not even while loading. Portrait images sent as stills are rejected; the fallback is the show's artwork with a large episode number. |
| SER-5 | Episode long press: Play from Beginning, Mark as Watched/Unwatched, Download Episode / Pause / Resume / Cancel / Delete Download, Copy Title, View on IMDb (the season list). Marking an episode watched while earlier ones aren't asks "Mark All N as Watched" / "Only This Episode" (TV Time style); unwatched changes only that episode. |
| SER-6 | Episode ratings come from IMDb's public data sets (≈64 MB, downloaded on first use, refreshed weekly). States: loading placeholders shaped like cards, "Couldn't Load Episodes" with Try Again, "No Episodes". Episode lists aren't re-fetched for 15 minutes per session. |

## 9. Search

| ID | Requirement |
|---|---|
| SRC-1 | One field searching channels, what's on TV (guide programmes), movies and shows across all playlists. Results ordered exact title match, then prefix, then the rest. Empty state: "Search Antenna" / "Find channels, what's on TV, movies and shows across all your playlists." |
| SRC-2 | **Recent searches** (`recentSearches`, up to 12, newest first, case-insensitive dedupe, min 2 characters) shown while the field is empty. Remembered when the user presses Return, opens or plays a result. Tap to search again; long press → Remove from Recent Searches. |
| SRC-3 | Guide hits: airing → watch the channel; upcoming → toggle reminder; past with catch-up → Play from Archive. Subtitle "<Channel> · Today, 21:00–22:00". |
| SRC-4 | **Natural search** (AI-3): understood filters (type, years, genre, language, 4K, rating) appear as chips under the field; tapping one turns it off (outlined, struck through), tapping again brings it back. |

## 10. Player

### Presentation

| ID | Requirement |
|---|---|
| PLY-1 | One player, three presentations: **full screen**, **mini player** (floating), hidden. Moving between them only changes the video's frame and corners; playback never restarts. |
| PLY-2 | Closing full screen: **live TV shrinks into the mini player and keeps playing** (button "Minimize", chevron down); movies and episodes slide down, fade and stop (button "Close Player", ✕). |
| PLY-3 | **Mini player**: about 200×112 pt, rounded with a shadow. Tap shows its controls for a few seconds (close, open, pause, mute); double tap opens full screen. Drag it anywhere; it settles in the nearest corner (a flick carries it where it was heading). |
| PLY-4 | **Keep closed titles ready** (`keepWarmMinutes`, 2; choices off, 2, 5, 10, 30, 60 min): a closed movie/episode keeps its stream open, paused, so reopening it continues instantly from the buffer. |

### Full-screen controls (iPhone)

| ID | Requirement |
|---|---|
| PLY-10 | Layout (portrait and landscape): **top**: close/minimise; a glass capsule with Picture in Picture (when possible), AirPlay, and "…" (More); stream speed; on live TV a favourite star at the trailing end. **Middle**: transport, large. **Bottom**: title (and "Channel N" or the episode subtitle; a CATCH-UP tag), a capsule with playback speed (not live), audio & subtitles, and full screen/rotate; then the timeline with times beside it; then, for episodes, **Episodes** and **Next Episode** pills. One even dim over the picture, no panel. |
| PLY-11 | Transport: **−10 s / play-pause / +10 s**; on live TV **previous channel / play-pause / next channel**. The ±10 arrows spin on each tap. Play button becomes **Try Again** after a failure and **Replay** at the end. While loading, the play button carries the spinner. |
| PLY-12 | Controls drift in from the edges and the transport scales up as they appear. Auto-hide after 3 s; no auto-hide while paused (pausing brings them up), failed, ended, while a menu is open, while the user works a control, or while the episode list is open. |
| PLY-13 | Playback speed: 0.5×, 0.75×, 1×, 1.25×, 1.5×, 2×; the button shows a gauge at 1× and the rate otherwise. |
| PLY-14 | "…" menu: **Aspect Ratio** (`VideoAspect` choices), **Audio** submenu (AUD-1…AUD-3 and the sleep timer), **Playback Statistics** toggle. The "…" glyph carries a dot while an audio enhancement is on or a sleep timer runs. |
| PLY-15 | Audio & subtitles menu: audio tracks and subtitle tracks of the stream (with Off). |
| PLY-16 | Hardware buttons set the volume (no on-screen volume slider on iPhone). |

### Gestures

| ID | Requirement |
|---|---|
| PLY-20 | Tap in the middle third toggles the controls at once. Tap on the left/right third waits briefly: a second tap there seeks −10/+10 s instead (YouTube style), and further quick taps keep adding ("20 seconds", "30 seconds"). Feedback: the side lights up as a rounded half-pane, a ripple from the finger, chevrons and the running total. Tapping the video while the episode list is open closes the list first. |
| PLY-21 | Swipe down on the full-screen player: the video follows the finger as a shrinking card; past a quarter of the height or a quick flick closes (PLY-2), otherwise it springs back. In landscape, swipe down returns to portrait instead. Swipe up in portrait goes full screen (landscape). Mostly horizontal drags (the scrubber) and drags while the episode list is open are ignored. **iPad:** swipe down only closes. |

### Orientation (iPhone)

| ID | Requirement |
|---|---|
| PLY-30 | Browsing is portrait. In the full-screen player the phone's rotation is followed (portrait or landscape); the full-screen button and the swipes also switch. Closing the player returns to portrait. With rotation lock on, the button and swipes still work. |

### Episodes, Up Next, skipping

| ID | Requirement |
|---|---|
| PLY-40 | **Episode list in the player** (series only): takes the screen's side (landscape) or height (portrait); season menu, pictures, progress, IMDb ratings. Picking one plays it, resuming. The transport and timeline step aside while it's open. |
| PLY-41 | **Next / previous episode** across seasons (Next Episode pill; media keys, see PLY-60). |
| PLY-42 | **Up Next card** for the last seconds of an episode: next episode with a countdown ring (`upNextCountdown`, 10 s; Off/5/10/15/20/30), **Play Now** and **Cancel**. The ring follows the real time left, so it pauses with the video. Off starts the next episode right away. Cancel stops it rolling into the next one. `autoplayNextEpisode` (on) controls whether it rolls at all. |
| PLY-43 | **Skip Intro / Recap / Credits**: a button bottom-right while a known segment plays; credits of an episode go straight to the next one. Times from chapter markers, TheIntroDB and IntroDB (only the IMDb/TMDB id and season/episode are sent, only while online metadata is on), and learned from the user: skip the same stretch early in two episodes and later episodes offer it. Segments show as brighter stretches on the timeline. Mode `skipSegments`: **Show button** / Skip automatically (with Undo; credits only into a next episode; learned intros only after their button was used twice) / Off. |
| PLY-44 | **Resume**: `resumePlayback` (on) resumes movies and episodes from saved progress, saved every few seconds. |

### Status and reliability

| ID | Requirement |
|---|---|
| PLY-50 | Opening: blurred artwork (finite media) and a spinner, no text. Brief buffering hiccups don't flash a spinner. Failover/reconnect status: "Switching to …", "Reconnecting (2/10)…". Failure card with Try Again (and Close for live); end card with Replay. |
| PLY-51 | **Live watchdog**: a stalled, ended or dropped live stream is noticed after `stallTimeoutSeconds` (12 s, 3–120); with `autoFailover` (on) the player tries the same channel in other playlists, else reconnects up to `maxRetries` (10, 0–50) times. |
| PLY-52 | **Channel banner** top-left for a few seconds after a zap (`showChannelBannerOnZap`, on). |
| PLY-53 | **Stream speed** ("↓ 1.2 MB/s") in a glass capsule (`streamSpeedDisplay`: Always / **With the player buttons** / Off); hidden when the engine can't tell. |
| PLY-54 | **Playback statistics** overlay: Engine, Resolution, Video, Audio, Frame rate, Video bitrate, Audio bitrate, Buffered, Decoder (hardware/software), Dropped, Host, State ("—" when unknown). |
| PLY-55 | Single-connection accounts: the old stream always stops before a new one opens. Downloads pause while the player streams from such an account (DL-5). |

### Engines

| ID | Requirement |
|---|---|
| PLY-56 | Engine `engine`: **Automatic** / mpv / AVFoundation. Automatic: the system player for HLS and MP4; **libmpv** (MPVKit, LGPL build) up front for MKV and raw MPEG-TS, and as the fallback when the system player fails, times out (15 s) or plays sound without picture (HEVC in MPEG-TS HLS). |
| PLY-57 | **Engine memory**: titles/channels the system player couldn't play are remembered (an episode marks its show) so the next start goes straight to mpv; entries expire after 30 days. |
| PLY-58 | Settings: hardware decoding (on), network buffer (`bufferMegabytes`, 150 MB, 16–2048), timeshift buffer (`timeshiftMegabytes`, 256 MB, 0–4096, for pausing and rewinding live TV), default user agent (blank = default; "Some providers only accept specific players, like VLC/3.0.20"), advanced mpv options (`key=value` per line, `#` comments; next stream). |

### System integration

| ID | Requirement |
|---|---|
| PLY-60 | **Now Playing** (lock screen, Control Center, AirPods/headset): title, artwork, progress. Live: next/previous = channel down/up. Episodes: next = next episode; previous restarts unless within the first seconds, then previous episode. Movies/catch-up: ±10 s and scrubbing. |
| PLY-61 | **Picture in Picture**: for system-player video always; for mpv video too with "Picture in Picture for all videos" (`mpvPictureInPicture`, on; mpv renders on the CPU in the background, the window is always 16:9). PiP starts by itself when the user leaves the app during video. |
| PLY-62 | **AirPlay**: route picker in the top bar. System-player streams go natively. mpv streams are reopened in the system player when the format allows; other formats (MKV, raw TS, HEVC in TS) are re-wrapped in-app with FFmpeg (`-c copy`, H.264/HEVC with AAC/AC-3/E-AC-3/MP3) into HLS on the local network, which needs Wi-Fi on the AirPlay device's network (*uncommitted in the snapshot*). While on AirPlay the local picture is replaced by an "on AirPlay" placeholder. |
| PLY-63 | Previous channel: swaps to the channel watched before this one (else the last channel of the previous session, `lastChannelId`). Bound to Q on a hardware keyboard; **there's no touch control for it on iPhone**. |

## 11. Audio

| ID | Requirement |
|---|---|
| AUD-1 | **Dialogue Boost** (`dialogueBoost`, off): centre channel raised, speech band lifted, rumble cut. Works on every stream. |
| AUD-2 | **Night Mode** (`nightMode`) and **Volume Levelling** (`volumeLevelling`), off: on iPhone only for MP4/MOV in the system player (MPVKit's FFmpeg has no compressor/normaliser). The menu says when an enhancement is on but can't apply to this stream. |
| AUD-3 | Enhancements apply live without restarting the stream. Also in Settings → Playback → Audio. |
| AUD-4 | **Sleep timer** (Audio menu): 15/30/45/60/90 min, or the end of the episode/movie (live: end of the programme, when the guide knows it). Time left in the menu. Sound fades over the last 10 s; movies pause, live stops, no next episode starts. Stopping playback cancels it; never remembered. |

## 12. Downloads

| ID | Requirement |
|---|---|
| DL-1 | Download a movie, an episode or a whole season. Downloads run **one at a time in watch order**, resume where they stopped (pause, lost connection, relaunch). |
| DL-2 | **Downloads page**: header "Downloads" with storage used ("1.2 GB on this iPhone") and Pause All / Resume All; then Movies, then TV Shows grouped by show (most recently downloaded first, episodes in watch order; Go to Show, Delete All Episodes…). |
| DL-3 | Each row: landscape artwork (or the poster on a blurred copy), title ("E3 · Pilot" for episodes), state: progress bar with "1.2 GB of 3.4 GB · 4.2 MB/s · 9 min left", queued, paused, failed, "Downloaded · 1.2 GB". iPhone: one round button (pause/resume, try again) and a "…" menu; a finished download plays from its thumbnail. |
| DL-4 | A downloaded title **always plays from the file**, also offline, preferring the library's current records and falling back to what the download remembers when the playlist no longer lists it. |
| DL-5 | Downloads pause automatically while the player streams from an account that allows a single connection, with one banner per launch ("Downloads paused while you watch"), and resume afterwards. The header says why nothing moves (offline, or waiting for the player). |
| DL-6 | Files saved as `Movies/<Title> (<Year>).<ext>` and `TV Shows/<Show>/Season N/<Show> - S01E03 - <Title>.<ext>`, so other players can open them. |
| DL-7 | Settings → Downloads: location shown as "On My iPhone › Antenna › Downloads" with **Show in Files**; storage used; **Delete All Downloads…** (confirms with count and size). Deleting a file that's playing stops it. Unfinished downloads with nothing saved are removed without asking. |
| DL-8 | Empty state "No Downloads" with Browse Movies / Browse TV Shows. One banner when a show's batch finishes. |

## 13. Sync and refresh

| ID | Requirement |
|---|---|
| SYN-1 | Sources: **M3U/M3U8** (URL or file, gzip), **Xtream Codes**, **Stalker/MAG**. Backup server URLs tried in order when the primary fails during sync. Per playlist: enabled, include live / VOD, refresh interval (global / hours / manual), user agent, guide options. |
| SYN-2 | Automatic refresh: stale playlists refresh 3 s after launch, then every 10 min check. Defaults: Live TV and guide `liveRefreshHours` 6, movies and shows `vodRefreshHours` 24; each playlist can override. |
| SYN-3 | Each playlist row shows the account's expiry and "2 of 3 connections in use" where the provider reports them (Xtream). Lenient JSON and retries handle malformed provider responses. |
| SYN-4 | Settings → Playlists: list with status (counts, last synced, errors, "Needs password"), **Refresh All**, **Add Playlist**; per playlist "…": Edit…, Refresh Now, Export M3U…, **Send to TV…**, Move Up/Down, Delete… (confirms: "Its channels, movies, shows and guide are removed…"). Tap a row to edit. |
| SYN-5 | **Send to TV** (to Antenna on Google TV): instructions, a camera QR scanner (asks for the camera on first open; a scan only fills in the address), or type the address shown on the TV; **Send** posts the playlist (with password) directly over the home network; "Sent. Confirm on the TV to add …". Only canonical private IPv4 with a 22-character token; redirects refused. Local-file playlists can't be sent. |
| SYN-6 | **Global guide feeds** (Settings → Playlists): add an XMLTV URL, **Browse Online Guides…** (epgshare01 catalogue by country and network, searchable, one-tap Add), Refresh Guides; each feed shows "Updated … · N programs · N channels", Copy URL, Remove. Used for channels whose own guide has no programmes. |
| SYN-7 | **Guide**: XMLTV (gzip, multi-member), provider guides (Xtream `xmltv.php`, M3U `url-tvg`, Stalker), extra and global feeds, matching by tvg-id or normalised name, per-source time shift. A guide chosen by hand always wins. |
| SYN-8 | **Pull to refresh** (Home, Movies, TV Shows, Live TV): pull and let go runs `pullAction` (**Sync with iCloud**); keep holding the pull runs `pullHoldAction` (**Refresh playlists**) once a ring fills (`pullHoldSeconds`, 2 s, faster the farther the pull). Easing back drains the ring; pulling back up cancels. Choices: Sync with iCloud / Refresh playlists / Nothing; the iCloud action does nothing while sync is off. |
| SYN-9 | **iCloud sync** (off by default; Settings → iCloud Sync): watch progress, favourites, custom groups, hidden/pinned categories, channel names and guide choices, recently watched, recent searches and settings. Playlists with passwords, encrypted per device ("Include Playlist Passwords", on). Devices list (rename this one, remove one, Trust Again after a key change). Folder chosen once in Files. Status, Sync Now, Reset Sync on This Device…. Newest change wins; removing a playlist on one device leaves it on others. Downloads, recordings, reminders and the guide stay local. Sync waits while a playlist editor is open. |

## 14. Metadata and artwork

| ID | Requirement |
|---|---|
| MET-1 | Online metadata (`metadataEnabled`, on): **Cinemeta** (no account) or **TMDB** with the user's key (Validate; language `metadataLanguage`, default device language-region, TMDB only). Adds title logos, backdrops, cast with photos, ratings, trailers, episode pictures and plots. Only titles, years and catalogue IDs are sent (Cinemeta, TMDB, TVmaze). Clear Metadata Cache. TMDB attribution text. |
| MET-2 | Title logos that are black/very dark fall back to text (heroes are dark). |
| MET-3 | **Artwork cache**: posters and backdrops kept on disk (up to 600 MB, oldest out first) regardless of server caching headers, downscaled to display size, kept in memory once loaded. Broken provider image URLs fall through to the next candidate; later candidates fade in over what's showing. |

## 15. On-device AI (Settings → AI, each off by default, nothing leaves the device)

| ID | Requirement |
|---|---|
| AI-1 | **Smart guide matching** (`aiGuideMatching`): channels without an id or exact-name guide match get the closest guide name, ignoring HD/FHD/4K, VIP, backup markers and prefixes like `UK:` / `|AR|`, comparing Arabic and Latin. Numbers and +1 timeshifts must agree; near-ties skipped; a manual choice wins. Toggling refetches/drops automatic matches. |
| AI-2 | **Recommendations** (`aiRecommendations`): "More Like This" on movie/show pages and up to two "Because You Watched …" rows on Home, from genres, cast, directors, categories, titles and plots (English and Arabic), seeded by finished/mostly-watched titles and favourites. Hidden and (with the filter on) adult categories never recommended. |
| AI-3 | **Natural search** (`aiNaturalLanguageSearch`): "90s comedy series", "Arabic movies since 2015", "مسلسلات تركية رومانسية" → filters (type, years, genre, language, 4K, rating). Rule-based, offline, English and Arabic; on Return, an English phrase the rules can't read and that found nothing also asks Apple's on-device model where available. |
| AI-4 | **Top 10 on Home** (`homeTopTen`; chart `homeTopTenRegion`: automatic, worldwide weekly, "Popular now" (TMDB or Cinemeta), or a country's weekly chart). Netflix's public weekly Top 10 for the country, else TMDB trending (with a key) or Cinemeta popular; matched by IMDb/TMDB id or cleaned name and year. Country list read weekly (up to ~30 MB), **never on cellular or Low Data Mode**. |

## 16. Settings (iPhone)

A sheet with a Settings-app–style list (coloured icon tiles) and **Done**:

| Group | Pane | Contents (requirement IDs) |
|---|---|---|
| 1 | **Playlists** | SYN-4, SYN-5, SYN-6 |
| 1 | **iCloud Sync** | SYN-9 |
| 2 | **Playback** | Engine (PLY-56, PLY-58, PLY-61), Buffering (PLY-58), Audio (AUD-1…3), Reliability (PLY-51), Stream speed (PLY-53), Movies & Shows (PLY-44, PLY-42, PLY-43, PLY-4, catch-up padding LIV-8), Network user agent, Advanced mpv Options |
| 2 | **Guide & Library** | Channels (sort, numbers, zap banner, hide adult), Automatic Refresh (SYN-2), Pull to Refresh (SYN-8), Reminders (LIV-9), Library (poster size) |
| 2 | **Metadata** | MET-1, episode pictures (SER-4) |
| 2 | **Downloads** | DL-7 |
| 2 | **AI** | AI-1…AI-4 |
| 2 | **Appearance** | APP-3, APP-4 |
| 3 | **Keyboard Shortcuts** | Hardware keyboard shortcuts (remappable single keys; "These work whenever you're not typing") |
| 3 | **About** | Version, the content disclaimer (APP-2), acknowledgements (every bundled library and its licence, LGPL text), Show Library Folder |

Settings that changed are applied live (observable preferences).

## 17. Accessibility and feel

| ID | Requirement |
|---|---|
| A11Y-1 | Every icon-only control has a spoken label ("Minimize", "Back 10 Seconds", "Number 3, <title>", "Genres: …"). |
| A11Y-2 | Placeholders while loading are quiet shapes, not spinners or text (episode shelves, artwork gradient tiles with initials). |
| A11Y-3 | Shelves and grids scroll smoothly with 100+ cards: no shadows at rest on clipped artwork, blurs baked into small images, pictures decoded at display size. |

---

## Gaps and oddities found while writing this

Behaviour that a port should decide on deliberately rather than copy blindly. None is fixed here.

- **GAP-1 Reminders only fire while the app runs.** `AppModel.reminderTick` is a 15 s in-process loop, and the system
  notification is posted only when the app isn't active. A suspended iPhone app runs neither, so a reminder set for
  tonight won't alert unless the app is open or playing audio in the background. Android can schedule an exact alarm /
  WorkManager job instead; decide whether that's a deliberate difference.
- **GAP-2 `resumeLastChannelOnLaunch`** is stored (default on) but nothing reads it. Either dead or unfinished.
- **GAP-3 AirPlay re-wrapping on iPhone** (PLY-62) is uncommitted in the snapshot; the committed README says "AVFoundation
  streams; others via Screen Mirroring". The Android counterpart (Cast) isn't designed yet either way.
- **GAP-4 Keyboard Shortcuts pane** is shown on iPhone, where a hardware keyboard is rare. Fine to omit on Android phones.

## Android: what already exists

The Google TV app (`android/`) already ports most of the logic below the UI. A phone app reuses these modules as they
are; only the UI and the app shell are new. Status from `docs/android-parity.md` and `docs/android-roadmap.md`.

| Area | Requirements | Android today |
|---|---|---|
| Parsers, providers, models, category grouping, episode navigation, Continue Watching, skip segments, metadata, VOD rating, recent searches | SYN-1, SYN-7, BRW-3, SER-1, HOM-4/5, PLY-43, MET-1, SRC-2 | `:core` (≈1,000 JVM tests, shared vectors) |
| Database, sync, guide ingest, stream resolution, secrets, caches | SYN-1…3, SYN-7, LIV-8 | `:data` (Room, Keystore) |
| Live watchdog, failover, reconnect | PLY-51 | `core/services/LiveWatchdog` + logic inside the TV `PlayerScreen.kt` (needs extracting) |
| Settings store | §16 (subset) | TV `Prefs.kt` (SharedPreferences, Swift names) in the TV app module |
| Downloads, iCloud-equivalent sync, Top 10, recommendations, natural search, smart guide matching, learned intros, audio enhancements, mpv engine, PiP, Cast, reminders, custom groups | DL-*, SYN-9, AI-*, AUD-*, PLY-56/61/62, LIV-9 | Not ported (TV "later" list) |
