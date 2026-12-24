# End-to-end testing with the local test kit

The test kit runs Tuner against realistic, fully local providers: an extended-M3U playlist with an XMLTV
guide, and an Xtream Codes panel. Nothing touches the internet. Every channel, movie and episode has its
name burned into the picture in large letters, plus a running timecode and a distinctive beep. That way you
can tell at a glance which stream is playing and whether it is moving.

| Path | What it is |
|---|---|
| `scripts/testkit/make_media.sh` | Generates the media into `TestMedia/` (git-ignored) with `/opt/homebrew/bin/ffmpeg` |
| `scripts/testkit/make_art.swift` | Draws procedural cinematic posters and backdrops (no real titles or logos) for screenshots |
| `scripts/testkit/server.py` | Python 3 stdlib-only HTTP server on `127.0.0.1:8765` that serves the playlist, guide, Xtream API and streams |

## 1. Generate the media (once)

```sh
scripts/testkit/make_media.sh
```

A first run takes about 75 s and writes about 92 MB. The script is idempotent: files that already exist are skipped. To rebuild
something, delete it (or the whole `TestMedia/`) and run the script again. Optional overrides: `FFMPEG=/path/to/ffmpeg` and
`TESTKIT_MEDIA=/other/dir` (the server reads the same variable).

What it creates:

- `channels/feed{1-4}-*.ts`: four 64 s, 1280x720 25 fps H.264 + AAC "channel" clips. 64 s is exactly 1600 video frames and 3000 AAC
  frames, so the loop is seamless.
- `hls/feed{1-4}/`: the same clips cut into 2 s HLS segments (VOD playlists).
- `movies/`: three 90 s movies. `1001` is a plain MP4 (+faststart). `1002` is an MP4 with 2 audio tracks and 2 `mov_text`
  subtitle tracks. `1003` is an MKV with 2 audio tracks and 2 SRT subtitle tracks.
  Plus four 60 s MP4s titled after the Blender Foundation's open movies (`1004`–`1007`: Big Buck Bunny, Sintel, Tears of
  Steel, Elephants Dream; CC BY) in the "Open Movies (CC BY)" category. The files are synthetic clips; the real titles
  let online metadata match them. TMDB finds them, but Cinemeta's search doesn't index them, so without a TMDB key
  they correctly show "no match".
- `series/`: two series with 2 seasons each: Signal Lost (3 + 3 episodes) and The Test Pattern Bakery (10 + 3, so episode lists
  overflow and scroll). 30 s each, `SxxEyy` and title burned in.
- Chapter markers (`CHAPTERS` in `server.py`, written by a remux, also into media generated before they existed):
  Matroska Nights (MKV, read by mpv: Cold Open, Opening 5–20 s, Part One, End Credits from 76 s), Big Buck Test (MP4,
  read by AVFoundation, Arabic titles: مقدمة 4–16 s, شارة النهاية from 78 s) and every Signal Lost episode
  (Previously 0–3 s, Intro 3–10 s, Episode, Credits from 18 s). Check with `ffprobe -show_chapters <file>`.
- `img/`: posters (400x600), backdrops (1280x720), episode stills (640x360) and channel logos (400x400; News and Movies are
  solid, Sports and Kids are transparent).

This ffmpeg build has no `drawtext` (no libfreetype), so a small bitmap-font renderer inside the script draws all text to PNG,
and ffmpeg's `overlay` composites it. The script imports its titles from the catalog in `server.py`, so the picture always matches
what the playlist and API report.

## 2. Start the server

```sh
python3 scripts/testkit/server.py            # http://127.0.0.1:8765
python3 scripts/testkit/server.py 9000       # other port (or TESTKIT_PORT=9000)
TZ=America/New_York python3 scripts/testkit/server.py   # pretend the Xtream panel is in another timezone
```

Open <http://127.0.0.1:8765/> for a summary of the endpoints. The server logs one line per request, with the User-Agent and
what the request resolved to. Live streams log a second line when they end:

```
17:54:49  403 GET  /ua/3.ts [Forbidden: User-Agent must contain 'TunerTestKit' (referer missing)]  UA=Lavf/61.7.100
17:54:49  200 GET  /ua/3.ts [ua-locked: UA ok, referer ok; feed=3 live-ts join=1.7s behind live, loop 57]  UA=TunerTestKit/1.0 ...
17:55:21  200 GET  /timeshift/test/test/30/2026-10-01:17-25/1.ts [xtream timeshift 1 feed=1 archive start=2026-10-01 14:25:00 UTC (server-local 2026-10-01 17:25) dur=30min 52.6MB]
17:55:20  END /stream/1.ts: 70.1s, 2.1MB (client closed)
```

Stop it with Ctrl-C.

Downloads finish instantly on localhost. To watch their progress, or to test pausing while you stream on a
one-connection account (set the source's connections to 1), slow movie and episode files down:

```sh
TESTKIT_VOD_RATE=150000 python3 scripts/testkit/server.py   # bytes per second
```

Movie and episode files honour `Range` requests, so resuming a download can be tested too (the server log shows
`206 … Range:<offset>-`).

## 3. Add the sources in Tuner

**M3U source**
- Playlist URL: `http://127.0.0.1:8765/playlist.m3u`
- EPG: picked up automatically from the header (`url-tvg="http://127.0.0.1:8765/epg.xml.gz"`). If you need to enter it by hand,
  use `http://127.0.0.1:8765/epg.xml.gz` (gzip) or `http://127.0.0.1:8765/epg.xml` (plain).

**Xtream Codes source**
- Server: `http://127.0.0.1:8765`
- Username: `test`
- Password: `test` (any other credentials get `{"user_info":{"auth":0}}`, and media and EPG URLs return 401)
- EPG: `http://127.0.0.1:8765/xmltv.php?username=test&password=test` (what Tuner derives on its own)
- To test "paste a link": `http://127.0.0.1:8765/get.php?username=test&password=test&type=m3u_plus&output=ts`. This is also a
  complete M3U of the Xtream catalog. Use `output=m3u8` for HLS live URLs.

## 4. Telling the channels apart

There are four "feeds" (broadcast clips). Each one shows its name in a big top banner, a `HH:MM:SS:FF` clip timecode at the
bottom, and a bar that sweeps left and right (so stutter is easy to see). Each also beeps once per second at its own pitch:

| Feed | Burned-in name | Background | Beep | tvg-id / epg_channel_id |
|---|---|---|---|---|
| 1 | TUNER NEWS | animated blue gradient | 440 Hz | `news.tuner` |
| 2 | TUNER SPORTS | `testsrc2` pattern | 554 Hz | `sports.tuner` |
| 3 | TUNER MOVIES | SMPTE HD colour bars | 659 Hz | `movies.tuner` |
| 4 | TUNER KIDS | orange cellular automaton | 880 Hz | `kids.tuner` |

The live streams follow the wall clock like a real broadcast. The channels went "on air" one hour before the server started, so
every client tuning in sees the same moment. Two players on the same channel show the same timecode, to within the
1–3 s start-up burst. The clip loops every 64 s and the timecode wraps with it. On each loop the server rewrites PTS, DTS, PCR
and continuity counters, so the stream never jumps backwards and no discontinuity is signalled.

## 5. M3U playlist: what each entry exercises

| # | Name in list | Group | URL | Exercises |
|---|---|---|---|---|
| 101 | Tuner News | News | `/stream/1.ts` | Raw MPEG-TS live; catchup `append` (`?utc={utc}&lutc={lutc}`, 3 days) |
| 102 | Tuner News (Backup HLS) | News | `/stream/1.m3u8` | Live HLS; same tvg-id as 101, so it is a failover alternate |
| 103 | Tuner News (Flaky - stalls after 20s) | News | `/flaky/1.ts` | Sends 20 s of live TS, then stops sending but keeps the socket open for 60 s. Tests the watchdog "no progress" detection and failover to 101/102. Its logo URL is deliberately a 404 (tests the logo fallback). |
| 201 | Tuner Sports | Sports | `/stream/2.m3u8` | Live HLS sliding window (6 x 2 s, `PROGRAM-DATE-TIME`); catchup returns a VOD HLS playlist |
| 202 | Tuner Sports 4K (Dead - 404) | Sports | `/dead/2.ts` | Always 404. Same tvg-id as 201, so failover should land on Tuner Sports. |
| 301 | Tuner Movies (UA locked) | Entertainment | `/ua/3.ts` | `#EXTVLCOPT:http-user-agent=TunerTestKit/1.0 (UA-locked channel)` plus `http-referrer=http://tuner.test/`. The server returns **403 unless the User-Agent contains `TunerTestKit`**. The Referer is only checked in the log (`referer ok` / `missing` / `WRONG`). |
| 302 | Tuner Kids | Entertainment | `/stream/4.ts` | Raw TS + catchup. `tvg-name="Tuner Kids, Family & Fun"` has a comma inside a quoted attribute. |
| – | Big Buck Test (2021), Matroska Nights (2019) | Movies | `/movie/test/test/1001.mp4`, `/1003.mkv` | `/movie/` lines are routed into the VOD library, with the year split from the title |
| – | Signal Lost S01 E01..E03 | Series | `/series/test/test/2101.mp4`… | `/series/` + `SxxEyy` names are grouped into a series |

The guide (`/epg.xml[.gz]`) is generated at request time for every tvg-id. It runs from now−12 h to now+36 h with no gaps, in
30, 45 and 60 min programmes. Programmes have titles, sub-titles, descriptions, categories, icons (on about a third), `xmltv_ns` and
`onscreen` episode numbers, `<credits>`, `<rating>` and `<new/>` / `<previously-shown/>`. One title,
`Q&A: Ask the <Experts>`, checks entity decoding. The schedule is a fixed function of each UTC day, so repeated downloads agree. Every
description states its own air time, e.g. `Airs 14:30-15:00 UTC (30 min)`, which lets you check the guide's timezone
rendering. The guide also has a guide-only `weather.tuner` channel that no stream carries.

## 6. Xtream catalog

| Kind | Id | Name | Notes |
|---|---|---|---|
| live | 1 | Tuner News | `tv_archive=1`, `tv_archive_duration="3"` (string) |
| live | 2 | Tuner Sports | `tv_archive=1`, `tv_archive_duration=3` (number) |
| live | 3 | Tuner Movies | no archive |
| live | 4 | Tuner Kids | archive 7 days |
| live | 5 | Tuner Sports 4K | **dead**: `/live/test/test/5.ts` returns 404; shares `epg_channel_id` `sports.tuner` with 2, so it exercises failover |
| movie | 1001 | Big Buck Test (2021) | plain MP4, has a `youtube_trailer` id (needs internet to actually play) |
| movie | 1002 | The Multitrack Mystery (2023) | MP4: audio `eng` (low single beep, 330 Hz) + `spa` (high double beep, 990 Hz); subtitles `eng` + `spa` (`mov_text`) |
| movie | 1003 | Matroska Nights (2019) | MKV: audio `eng` + `fre`, SRT subtitles `eng` + `fre`. **AVFoundation cannot open MKV.** Expect mpv to play it and AVFoundation to fail cleanly or fall back. |
| series | 1 | Signal Lost (2024) | episodes 2101–2106; `episodes` is a `{"1": [...], "2": [...]}` map; `episode_num` is a string |
| series | 2 | The Test Pattern Bakery (2022) | episodes 2201–2206; `episodes` is a list of lists (a real panel quirk); `episode_num` is a number |

Categories: live `1` News, `2` Sports, `3` Entertainment, `4` Empty Category (no streams); VOD `10`, `11`, `12` (empty);
series `20`, `21`. Other realistic quirks: numeric ids alongside string `category_id` / `rating` / `added`, PHP-style `\/`
escaped slashes, `is_adult` as `"0"` or `0`, and `category_id` filtering. `get_vod_info` / `get_series_info` with an unknown id
return `{"info":[],...}`. Unknown actions return `[]`. `active_cons` counts the live streams currently open. `get_short_epg` and
`get_simple_data_table` are implemented (base64 titles) even though Tuner does not use them.

Live URLs: `/live/test/test/<id>.ts`, `/live/test/test/<id>.m3u8`, and the short form `/test/test/<id>`. Movies are at
`/movie/test/test/<id>.<ext>`; any extension is accepted and the real file is served, which the log notes. Episodes are at
`/series/test/test/<id>.mp4`. All files support HTTP Range (206 / 416), which AVPlayer needs for MP4.

## 7. Catchup / timeshift

- **M3U (`append`)**: Tuner requests `/stream/<n>.ts?utc=START&lutc=NOW` (or `.m3u8?...`). When `utc` is more than 30 s in the
  past, the server returns the archive as a finite stream:
  - For `.ts`, a seekable MPEG-TS (`Content-Length` + Range) of `lutc − utc` seconds, capped at 3 h.
  - For `.m3u8`, a VOD HLS playlist (`EXT-X-ENDLIST`).
- **Xtream**: `/timeshift/test/test/<minutes>/<YYYY-MM-DD:HH-MM>/<id>.ts` (also `.m3u8` and `/streaming/timeshift.php`). The
  start time is read as **server-local time**. `server_info.time_now` is server-local and `timestamp_now` is UTC, which is how
  Tuner computes `serverTimeOffset`. To check the conversion, run the server with a different `TZ`, play a past programme, and
  compare the `archive start=… UTC` in the log with the programme's start in the guide (its description also states the
  UTC air time).
- Archive content is the feed as it was "broadcast" at that time, so the picture shows the same channel name. The proof that the
  right programme was requested is the logged start time and duration.

## 8. Suggested checklist

1. **M3U sync**: 7 channels in 3 groups plus 2 movies and 1 series (3 episodes). Logos appear, except Flaky's (404 → fallback).
2. **Guide**: all four channels show programmes; the "now" line lines up with the `Airs … UTC` text.
3. **Zapping**: TS (101, 302) and HLS (102, 201) start within a few seconds. The banner matches the channel you picked and the
   timecode and sweeping bar keep moving. On AVFoundation, raw `.ts` is not expected to play. Use the HLS entries or the Xtream
   `.m3u8` format.
4. **Failover**: play 202 (404) and expect a switch to 201. Play 103, wait about 20 s, and expect the watchdog to switch to 101 or 102.
5. **User-Agent**: play 301. It works only if the per-channel UA is sent; the log shows `UA ok, referer ok`.
6. **Catchup**: on 101/201/302 pick a past programme. The log shows `archive start=…` with the programme's UTC start, and the stream
   can be sought.
7. **Xtream**: log in. Expiry is about 30 days out and max connections is 2. Check 4 live channels with archive, the dead id 5, 3 movies
   with posters, backdrops, plot and duration, and 2 series with seasons and episode stills. Try both the `.ts` and `.m3u8` live formats.
8. **Tracks**: on movie 1002, switching audio changes the beep (low single ↔ high double), and the subtitles read `[ENG] Subtitle n` /
   `[SPA] Subtítulo n`. MP4 muxers always flag the first subtitle track as enabled, so English subtitles may show by default.
9. **Resume / seek**: movies and episodes show a frame-accurate timecode, so a resumed position is easy to verify.
10. **Bad credentials**: an Xtream source with password `nope` must fail login with a clear error.
11. **AI features** (Settings → AI): with **Understand natural searches** on, "comedy movies" and "90s comedy series"
    show chips under the search field and filter movies/shows (tap a chip to turn it off); a library title like
    "Signal Lost" stays a plain search. Finish an episode of a show whose episodes were opened once: Home's
    **Up Next** row offers "S1, E2 · Next Episode". **Smart guide matching** needs a guide whose
    names differ from the playlist's (e.g. a playlist entry `VIP DE: ZDF HD` and a guide channel `ZDF`): off, no
    guide; on, ZDF's programmes after the guide refresh. With **Recommendations** on, Elephants Dream's page shows
    "More Like This" (Sintel, Tears of Steel, Big Buck Bunny). Turning each off restores the old behaviour at once.
12. **Top 10 rows**: the test kit's made-up titles won't match real charts. Add a scratch M3U whose movies/shows are
    named after this week's Netflix titles (VOD URLs with `/movie/` or `/series/` pointing at the test kit), turn on
    Settings → AI → Home → Top 10 (chart: Worldwide), and Home shows the matched titles ranked 1, 2, 3…
13. **Skip Intro / Skip Credits** (chapters; no network needed): play Signal Lost S1E1. "Skip Recap", then "Skip
    Intro" appear bottom-right (alone for 6 s while the controls are hidden, always with them); the timeline shows the
    stretches; Skip Intro (or K on the Mac) jumps to 0:10. From 0:18 "Skip Credits" goes to S1E2 (set Settings → Playback
    → "Up Next" countdown to Off or 5 s, otherwise the Up Next card takes the spot from 0:20). Matroska Nights (mpv) and
    Big Buck Test (Arabic chapter titles) show Skip Intro and Skip Credits (to the end). With "Skip automatically",
    the intro is skipped with "Skipped intro · Undo"; Undo goes back and only offers the button. **Learned intros**
    need real-length episodes (a 20 s+ skip that ends in the first quarter doesn't fit a 30 s clip); unit tests cover
    them. **Online**: the test kit's
    titles aren't in the databases; with a real show, the subsystem log shows counts and status codes:
    `/usr/bin/log stream --predicate 'subsystem == "app.tuner.macos" AND category == "SkipSegments"'`.
14. **Audio enhancements** (player Audio menu, or Settings → Playback → Audio): play movie 1002 (MP4, AVFoundation).
    The test kit's beeps are pure tones, so judge by level, not clarity: **Night Mode** makes the beep clearly louder
    (quiet material gets +9 dB) without clipping; **Volume Levelling** brings it up over a few seconds; **Dialogue
    Boost** barely changes pure tones (it lifts 2–3 kHz and cuts the lows), so judge it with real speech: put a local
    film clip in a scratch M3U. Switching any of them must not restart the movie (the timecode keeps running). The
    MKV movie 1003 plays in mpv: the same checks apply there. Then play an HLS channel (102 or 201) with one on: the
    stats overlay shows mpv (Automatic engine); turn them all off and it reopens in AVFoundation. The mpv chain can
    be tried on its own: `mpv --af='<MPVAudioFilterChain value>' <file>`. Logs:
    `/usr/bin/log stream --predicate 'subsystem == "app.tuner.macos" AND category == "AVEngine"'` shows
    "Audio tap attached to N track(s)".
15. **Sleep timer**: Audio menu → Sleep Timer → End of Movie on movie 1002, seek to the last 20 s: the menu shows the
    time left, the beep fades over the last 10 s and the movie stops without autoplay. On an episode, End of Episode
    hides the Up Next card. 15 Minutes on a live channel counts down by the clock and stops the channel; stopping the
    player yourself cancels it.
16. **Artwork cache**: posters appear without a placeholder flash when scrolling back; the files are in
    `~/Library/Caches/<bundle id>/Artwork` (Settings → Metadata → Clear Metadata Cache empties it).

## 9. Quick command-line checks

```sh
curl -s http://127.0.0.1:8765/playlist.m3u | head
curl -s http://127.0.0.1:8765/epg.xml.gz | gunzip | head
curl -s 'http://127.0.0.1:8765/player_api.php?username=test&password=test' | python3 -m json.tool
curl -s -D - -o /dev/null -H 'Range: bytes=0-1' http://127.0.0.1:8765/movie/test/test/1001.mp4   # 206
gtimeout 20 ffprobe -v error -show_entries stream=codec_name http://127.0.0.1:8765/stream/1.ts
ffprobe -v error -show_entries format=format_name http://127.0.0.1:8765/stream/2.m3u8
mpv http://127.0.0.1:8765/stream/4.ts
```

## 10. Timing the library queries

The test kit's catalog is small; query speed needs a real-sized library. `PerfBenchmark` (TunerCore tests) times what
Home, the browse pages, Search, Live TV, the show page, Top 10, the recommender, a sync pass and resync writes run, and
prints resident memory per phase. It copies the file it's given to a temporary folder first (migrations and writes
never touch the original) and prints only timings and counts:

```sh
PERF_DB=/path/to/copy/tuner.sqlite scripts/test.sh -c release -Xswiftc -enable-testing --filter PerfBenchmark
```

Use a copy of a library, never the maintainer's live `~/Library/Application Support/Tuner/tuner.sqlite`, and never
commit one (it holds provider data). Debug builds are several times slower; compare release runs only.

## Limitations

- No Stalker/MAG portal emulation, and no HTTPS.
- Only four distinct feeds. Backup, flaky and dead entries reuse them (the banner always names the feed).
- Credentials are fixed (`test` / `test`). Every Xtream account sees the same catalog.
- A 64 s loop means the visible timecode is clip time, not wall-clock time. Use the server log to verify catchup start times.
- The MKV movie needs mpv; AVFoundation playback of raw `.ts` URLs is not expected to work (use HLS).

## Testing automatic updates (Sparkle)

Never against the real feed or your own keychain. Use a throwaway key and a local feed:

1. Make an Ed25519 key in a scratch folder (CryptoKit: `Curve25519.Signing.PrivateKey()`; base64 of
   `rawRepresentation` is the private key `sign_update --ed-key-file` reads, base64 of the public key's
   `rawRepresentation` is `SUPublicEDKey`).
2. `SPARKLE_PUBLIC_KEY=<public> BUILD_DIR=<scratch>/old scripts/build-app.sh release`, then give the copy its own bundle id
   (`app.tuner.macos.scratch`) and an `LSEnvironment` with `TUNER_DATA_DIR=<scratch>/lib` and
   `TUNER_UPDATE_FEED=http://127.0.0.1:8799/appcast.xml` (Sparkle relaunches through Launch Services, which drops
   variables from the shell but applies `LSEnvironment`). Re-sign: `codesign --force --deep -s -`.
3. Copy it as the "new" version with a higher `CFBundleShortVersionString`/`CFBundleVersion`, re-sign, zip with
   `ditto -c -k --sequesterRsrc --keepParent`, and write the feed:
   `SPARKLE_PRIVATE_KEY=<private> APPCAST_DOWNLOAD_URL=http://127.0.0.1:8799/Tuner.zip scripts/make-appcast.sh <version> <build> <zip>`
   (it writes `build/appcast.xml`). Serve both with `python3 -m http.server 8799 --bind 127.0.0.1`.
4. `open -n <scratch>/old/Tuner.app`, then Tuner → Check for Updates… → Install Update → Install and Relaunch. The app at
   the same path should report the new version. A zip modified after signing, or signed with another key, must be
   refused ("The update is improperly signed").
5. Delete the key, `defaults delete app.tuner.macos.scratch` and `~/Library/Caches/app.tuner.macos.scratch`.

## Testing the iPhone/iPad app

- **Does it still compile?** `iOS/scripts/check-build.sh` (unsigned build for a generic iOS device). `scripts/release.sh`
  runs it before every release.
- **Simulator:** `cd iOS && xcodegen generate`, then build the `TunerIOS` scheme for a simulator
  (`xcodebuild -project TunerIOS.xcodeproj -scheme TunerIOS -destination 'platform=iOS Simulator,name=<device>' build`)
  and install it with `xcrun simctl install booted <…>/Debug-iphonesimulator/Tuner.app`. The test kit works as on the
  Mac (`http://127.0.0.1:8765` is the Mac itself from the simulator).
- **Scratch library:** `SIMCTL_CHILD_TUNER_DATA_DIR=<scratch>/lib xcrun simctl launch --terminate-running-process booted <bundle id>`.
- **Debug launch arguments** (Debug builds only, `iOS/Sources/Support/DebugLaunch.swift`): `-TunerDebugAddM3U <url>`,
  `-TunerDebugAddLink <link or message>` (parses via `ProviderInput` and stays on the onboarding progress screen),
  `-TunerDebugPlayMovie <name>`, `-TunerDebugPlayChannel <name>` play the first match full screen and log
  `TunerDebug: t+6s engine=… phase=… video=… hw=…` every 6 s (`-TunerDebugReportSeconds 42` for longer), so each engine
  can be checked from `xcrun simctl spawn booted log show --predicate 'process == "Tuner"'`. Boolean preferences take
  plist syntax: `-hardwareDecoding "<false/>"`. `-TunerDebugBanners YES` posts three sample banners: on iPhone only
  the newest shows, edge to edge, and a swipe up dismisses it (the one before comes back while it's still due).
- **HEVC in MPEG-TS** (AVFoundation plays the sound only, so the app must switch to mpv): make one from a test-kit feed
  with `ffmpeg -i TestMedia/channels/feed2-sports.ts -c:v libx265 -c:a copy -f hls -hls_segment_type mpegts …` and serve
  it with `python3 -m http.server`.
- **A real device:** run the `TunerIOS` scheme from Xcode (`cd iOS && xcodegen generate`, open `TunerIOS.xcodeproj`),
  or install the TestFlight build; screenshots with
  `xcrun devicectl device capture screenshot --device <udid> --destination shot.png`. Picture in Picture, background
  audio, AirPlay and hardware decoding can only be checked on a device.
- The simulator's display lags several seconds behind input: take a second screenshot before deciding a tap failed.
- The Debug build installs as `app.antenna.player` (the store bundle id), not an older `app.tuner.ios.*` copy that
  may still be on the simulator: launch that id, or you're testing old code.
## Testing the Mac App Store app (Antenna)

The store build is the `TunerMac` scheme in `iOS/project.yml` (sandboxed, `TUNER_APP_STORE`, mpv linked in). Test it
as a scratch copy with its own bundle ID, so its sandbox container is separate from everything else.

```sh
cd iOS && xcodegen generate
xcodebuild -project TunerIOS.xcodeproj -scheme TunerMac -configuration Release -destination 'generic/platform=macOS' \
  -derivedDataPath ../.build/xcode-mac CODE_SIGNING_ALLOWED=NO build
cd .. && git checkout Package.resolved          # Xcode adds MPVKit to it
cp -R .build/xcode-mac/Build/Products/Release/Antenna.app <scratch>/
plutil -replace CFBundleIdentifier -string app.antenna.player.scratch <scratch>/Antenna.app/Contents/Info.plist
for f in <scratch>/Antenna.app/Contents/Frameworks/*.framework; do codesign --force --options runtime -s - "$f"; done
codesign --force --options runtime -s - --entitlements AppStore/Mac/Tuner.entitlements <scratch>/Antenna.app
codesign -d --entitlements - <scratch>/Antenna.app | grep app-sandbox    # must print a line
```

- Sign with `--options runtime` (the hardened runtime, as in TestFlight and the App Store): without it, code that
  only crashes under the hardened runtime runs fine here. That's how build 1.9.3 (127) passed this test and then
  crashed on every play in TestFlight (mpv's built-in Lua scripts, JIT-compiled by LuaJIT).
- **Never launch it if the last command prints nothing.** Without the sandbox it opens the real
  `~/Library/Application Support/Tuner/` library. (`AppStore/Mac/Tuner.entitlements` is written by XcodeGen from
  `project.yml`; if it's an empty `<dict/>`, regenerate.)
- Launch `<scratch>/Antenna.app/Contents/MacOS/Antenna`. Its library lands in
  `~/Library/Containers/app.antenna.player.scratch/`. Add the test kit's M3U from the Welcome screen and play
  `Matroska Nights` (mpv) and an HLS channel (AVFoundation).
- AirPlay converter: in `Matroska Nights` press AirPlay. The log should show `Bridge ready on …`
  (`/usr/bin/log show --last 2m --predicate 'subsystem == "app.tuner.macos" AND category == "AirPlayBridge"'`) and the
  player switches to Apple's (AirPlay route menu and PiP in the top bar). The files are in the container's
  `Data/tmp/tuner-airplay-*/`; `ffprobe http://<ip>:<port>/index.m3u8` should list h264 + aac and the full duration.
- Check: no Recordings in the sidebar, Settings or shortcut help (`/`); no Updates section in About; About lists the
  bundled libraries; Settings → Sync asks for a folder. Sandbox denials:
  `/usr/bin/log show --last 5m --predicate 'sender == "Sandbox" AND eventMessage CONTAINS "Antenna"'`
  (`system-info vfs.disk-space` denials come from system frameworks and are harmless).
- Don't test downloads there: the Movies entitlement writes to the real `~/Movies/Antenna Downloads`.
- Afterwards: quit it by PID, `rm -rf ~/Library/Containers/app.antenna.player.scratch` (macOS keeps a protected
  metadata file; that's fine) and `defaults delete app.antenna.player.scratch`.

## Re-selecting a section

Open a movie or show page, then click the same section in the sidebar (Mac; also ⌘1–6) or tap the open tab again
(iPhone/iPad, including Downloads opened from the iPhone top bar): the section goes back to its top page. A click
that switches sections must not do anything extra.

## Screen stays on

`ScreenAwake` logs each change: `/usr/bin/log show --last 5m --info --predicate 'category == "ScreenAwake"'` (Mac),
or `xcrun simctl spawn booted log show … --info` for the simulator. Play an mpv title (the MKV) and expect
`Keep the screen on: true`, then pause or let it end and expect `false`. On the Mac, `pmset -g assertions` lists
"… is playing video" while it's on.

## Quick reopen (kept-warm stream)

Start the test kit with `TESTKIT_VOD_RATE=400000`, play a movie, close it and open it again within the time set in
Settings → Playback → Keep closed titles ready (2 minutes by default). The
server log shows no new request for the file on the reopen, playback continues where it was without a spinner, and
the `PlayerSlot` log (`… --info --predicate 'category == "PlayerSlot"'`) says `Kept mv:… warm`, then
`Continued mv:… from the kept-warm stream`. Play something else instead, or wait out that time, and it logs
`Closed the kept-warm …`. Live channels, local files and PiP/AirPlay playback are never kept, and nothing is kept with the setting off.

## Pull to refresh (iPhone/iPad)

In the simulator, drive it with the simulator tool's `touch_path`, starting below Home's hero (the hero carousel
takes the drag): a quick deep pull and release must not refresh (no `player_api.php` requests in the test kit log),
and a pull held for the hold time must (`get_live_streams` and friends appear). Grab the hint with
`xcrun simctl io booted screenshot` in a loop while the touch runs.

## Swipes (iPad, and the Mac's mouse)

- **iPad simulator:** build `TunerIOS` for an iPad and play a movie (`-TunerDebugPlayMovie`). A short drag down
  springs back; a long one closes the player, in portrait and after `rotate` in landscape. On Home the hero moves on
  by itself every 8 s, so check that a swipe to the right steps *back* a dot (only the swipe can do that).
- **Mac:** in a scratch copy, `defaults write app.tuner.macos.scratch mouseSwipes -bool true` (or Settings →
  Playback → Swipe with the mouse). Background `app_drag` raw input doesn't reach SwiftUI gestures in an inactive
  app, so drive the drags with full-screen control (`left_mouse_down`, a few `mouse_move`s, `left_mouse_up`). The
  hero stops rotating while the pointer is over it. With the setting off the same drags do nothing.

## Send to TV

Needs the Google TV emulator (`android/scripts/emulator.sh`, debug app installed) or a scratch build on a TV.

1. On the TV app: Settings → Add a Playlist. The QR code and the address (`http://<ip>:8790/<token>`) appear.
2. iPhone/iPad on the same network as a real TV: Settings → Playlists → "…" → Send to TV…, scan the code. The TV
   asks "Add this playlist?". A second send with the same code says it was used or expired.
3. Against the emulator (its address isn't reachable from other devices): `adb forward tcp:8790 tcp:8790`, then POST
   the JSON to `http://127.0.0.1:8790/<token>` with curl (`PlaylistShareTests` checks the JSON the app sends).
   `favicon.ico` requests are ignored; 5 other wrong requests from one address make the TV ignore that address.

## TV long-press (holding OK)

`adb shell input keyevent --longpress` sends a press with a single repeat, but a held remote button keeps repeating
until it's released, and long-press menus open mid-hold. Debug builds of the TV app have a hook that replays a real
hold into whichever app window has focus (the page, or the dialog once it opens):

    adb shell settings put global hidden_api_policy 1   # emulator only: the hook finds windows through a hidden API
    adb shell am broadcast -a app.tuner.tv.debug.HOLD -p app.antenna.player.debug --ei ms 2000

With a channel focused on Live TV, its menu should open and stay open after the release (before the fix, the
release chose the first row). The hook is in `android/app/src/debug`, so release and scratch builds don't have it.

## Testing iCloud sync

Sync only needs a folder both copies can read and write, so tests use a plain scratch folder instead of iCloud Drive
(never the maintainer's `iCloud Drive/Tuner Sync`). `TUNER_SYNC_DIR=<folder>` makes the app use that folder and turns
sync on (Settings → Sync shows the path; the toggle is locked). Without it, a scratch library (`TUNER_DATA_DIR`)
defaults to `<data dir>/Sync`, so a test copy never writes to iCloud Drive even if sync is switched on.

1. **Mac:** build and re-bundle a scratch copy as in "Testing the app end to end" (CLAUDE.md), and add
   `TUNER_SYNC_DIR=<scratch>/sync` next to `TUNER_DATA_DIR=<scratch>/lib-mac` in its `LSEnvironment` (or launch the
   binary from a shell with both variables set).
2. **Simulator:** install a Debug build and launch it with the same folder (simulator apps can read host paths):
   `SIMCTL_CHILD_TUNER_DATA_DIR=<scratch>/lib-ios SIMCTL_CHILD_TUNER_SYNC_DIR=<scratch>/sync xcrun simctl launch --terminate-running-process booted <bundle id>`,
   or pass the launch argument `-TunerSyncDir <scratch>/sync` (Debug builds).
3. **Two Mac copies** work too: two scratch bundles with different bundle ids (each has its own device id in its
   defaults) and different `TUNER_DATA_DIR`s, the same `TUNER_SYNC_DIR`.
4. Add the test kit's Xtream panel (`http://127.0.0.1:8765`, `test`/`test`; in the background, paste
   `http://127.0.0.1:8765/player_api.php?username=test&password=test` into Server) on one copy only. If that copy syncs
   before the other has ever synced, the other first shows it with "Needs password"; within about 2–4 minutes (the
   first copy's next pass seals the password for the newcomer, the newcomer's next pass opens it; nothing needs to be
   in front) it turns on by itself. Check the library: `sqlite3 <lib>/tuner.sqlite "SELECT needsPassword, enabled FROM source"`. With "Include Playlist Passwords"
   off, enter `test` by hand. The M3U playlist (`http://127.0.0.1:8765/playlist.m3u`) has no secret and arrives ready.
   Check `grep -c '"secret"' <scratch>/sync/*.json` is 0 and `sealedSecret.keys` lists only the other device's id.
5. Reset: on the copy that should receive passwords, Settings → Sync → Reset Sync on This Device. Its old file leaves
   the folder and a new one (new id) appears; within a pass or two of the other copy, its playlists have their
   passwords again (`SELECT needsPassword, enabled FROM source`).
   Devices: rename this device in Settings → Sync, then Remove the other copy there. Its file disappears and the
   removal shows in this copy's `removedDevices`; at its next pass the removed copy turns sync off and doesn't
   write its file again.
6. Reinstall (iPhone/iPad): `xcrun simctl uninstall booted <bundle id>`, install and launch again with the same
   `-TunerSyncDir`: the folder must still have one file for the simulator, with the same device id (it's in the
   Keychain).
7. Check: favourite a channel, hide a category, pin a movie category, make a group, watch a movie halfway, change the
   accent colour on one copy → Sync Now on the other. Then undo them (unfavourite, delete the group, remove the
   progress from Continue Watching) and check they disappear. Removing a playlist on one copy must leave it on the
   other. Episodes: watch one halfway and finish another on one copy, close the player and wait ~5 s (progress goes
   out 3 s after playback stops), then Sync Now on the other: the show resumes at the same point and Up Next offers
   the episode after the finished one.
   Two server addresses: add the test kit's panel as `http://127.0.0.1:8765` on one copy and `http://localhost:8765`
   (same username) on the other; after a pass, Settings → Sync on either shows the "same account with different
   server addresses" notice.
8. The files are readable JSON: `python3 -m json.tool <scratch>/sync/<deviceId>.json`. They must never contain a
   readable password (passwords and full links only appear sealed; give a test M3U link a `&token=secret123` and check
   `grep -c secret123 <scratch>/sync/*.json` is 0) or a stream URL. Corrupt one
   (`echo '{' > <scratch>/sync/broken.json`): Settings → Sync lists it as skipped and the rest still syncs.
9. Logs: `/usr/bin/log stream --predicate 'subsystem == "app.tuner.macos" AND category == "Sync"'` (counts only).
10. Afterwards: remove `<scratch>/sync`, the scratch libraries (the Mac copy's `sync-key` is inside its
   `TUNER_DATA_DIR`), and the scratch defaults (`defaults delete app.tuner.macos.scratch`, which also forgets the
   scratch copy's sync device id). The simulator keeps its sync id and key in its Keychain:
   `xcrun simctl keychain booted reset` clears them.

**Mini player (iPhone/iPad):** play a channel, swipe the player down: the mini player appears bottom-right. A tap
shows close, open, pause and mute for about 4 s (the simulator panel lags; leave a second between taps or they count
as a double tap, which opens the player). Drag it towards another corner: it settles there. ✕ stops playback.

**Picture in Picture for mpv (iPhone/iPad):** test on an **iPad** simulator: the iPhone simulator reports PiP as
unsupported for every player. Launch a Debug build with `-TunerDebugPlayMovie "Matroska Nights"` (MKV, plays with mpv)
or `-TunerDebugPlayChannel "Tuner News" -TunerDebugEngine mpv`, press Home: the video moves into the PiP window and keeps
playing (drawn on the CPU in the background), in a 16:9 window; live shows LIVE. Opening the app again switches back to
OpenGL. The simulator draws OpenGL in software, so switches and the first frames take seconds there (instant on a
device), and it reads pixels back instead of sharing IOSurfaces. With the setting off, mpv videos have no PiP button.

**Picture in Picture for mpv (Mac):** in a scratch copy play `Matroska Nights` (mpv) and press P or the PiP button in
the top bar. The PiP window must show the whole picture (not a zoomed-in corner), follow resizing, answer play/pause
and close back into the player, which draws again. The window can be captured with `screencapture -l <id>`; its id
is in the window list (owner `com.apple.PIPAgent`).

The engine itself is covered by `scripts/test.sh` (`CloudSyncTests`, `CloudSyncRoundTripTests`: two in-memory
libraries syncing through a temporary folder).
