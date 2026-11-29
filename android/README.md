# /mupl/ (Android)

An Android music playlist app built on code from [scootykins/4webm](https://github.com/scootykins/4webm). The original Node app is kept in `../legacy/` for reference.

> This software is provided "as is", and the maintainer is not responsible for any consequences of its use. Users are responsible for the copyright of the content they play or save and for complying with each site's terms of service. See the [disclaimer in the root README](../README.md#disclaimer) for the full text.

## Browse (catalog + music keywords)
The Browse tab loads a board catalog (default `/wsg/`, cached for 30 s) and recommends music threads.
- Keyword chips: soundtrack, feels, gondola, YGYL, VGM, music, synth/80s, rock/metal, electronic, hip-hop, anime OP/ED, comfy/lofi, sad/lonely, dance, jazz/classical, nostalgia, cover/karaoke. They are matched by regex against each thread's subject and first post, sorted by the number of threads that currently match, and hidden when nothing matches.
- "Music picks" lists threads that match any keyword, sorted by file count. "All" shows the whole catalog.
- "+ Keyword" adds a custom keyword (substring, case-insensitive). Custom keywords stay at the front even with zero matches.
- Keyword definitions and ranking live in `catalog/Keywords.kt` (no Android dependency). `KeywordRankerTest` covers real title shapes and known false positives (Fishtank Live, Home - House).

## Sources
- 4chan threads: a URL (`boards.4chan.org/wsg/thread/123`), the shorthand `/wsg/123`, or Share → /mupl/ from a browser. The app collects webm and mp4 files and calls the API at most once per second. As the [4chan API terms](https://github.com/4chan/4chan-API) require, the catalog and 4chan thread views show a "Source: 4chan.org" link.
- VIP ([Vidya Intarweb Playlist](https://www.vipvgm.net/), video game music curated by Cats777): `vip:VIP`, `vip:Mellow`, `vip:Source`, `vip:Exiled`, or the VIP chips on the Browse tab. The app reads vipvgm.net's public roster JSON and streams tracks from its servers; VIP lists show a "Source: VIP (vipvgm.net) · Cats777" link; the tracks are copyrighted by their respective owners. See [Third-party sources](../README.md#third-party-sources).
- Generic URLs: M3U/M3U8, XSPF, or a single audio/video file
- Device files: `+` on the Library tab (SAF, persistent permission)

## Languages
The UI is in English (default) and Korean, and follows the system language. On Android 13+ you can also pick it per app in Settings → Apps → /mupl/ → Language. To add a language, see [TRANSLATING.md](TRANSLATING.md).

## Structure
| Path | Role |
|---|---|
| `source/` | `Source` implementations that turn an input into a `List<Track>` |
| `playback/PlaybackService.kt` | Media3 `MediaSessionService`: background playback, notification, video tracks disabled, skips tracks that fail |
| `save/AudioRemuxer.kt` | Remuxes audio only with `MediaExtractor` + `MediaMuxer` (Opus/Vorbis → webm, AAC → m4a). Keeps the original file on failure and refuses files with no audio track |
| `save/TrackSaver.kt` | Sequential download → remux → library entry, with per-session remuxed/original/no-audio/failed stats. Caps each track at 200 MB (checks both Content-Length and the bytes received, and deletes the partial file when over) |
| `library/LibraryStore.kt` | Stores tracks and playlists in a single `files/library.json` |
| `i18n/UiText.kt` | Translatable text returned by non-UI code (`UiText`, `LocalizedException`) and resolved by the UI |
| `res/values*/strings.xml` | UI strings: `values/` English (default), `values-ko/` Korean. Checked by `StringResourcesTest` |
| `backup/BackupManager.kt` | Zip backup: `library.json` + `playlists/*.m3u8` + optionally `audio/*` |

## Build
Requires JDK 17+ and the Android SDK (platform 37.2).

```powershell
cd android
.\gradlew.bat assembleRelease
.\gradlew.bat assembleDebug
```

Build output goes to `%LOCALAPPDATA%\mupl-build\` to keep it out of Nextcloud sync (see `build.gradle.kts`).
- release: `%LOCALAPPDATA%\mupl-build\app\outputs\apk\release\app-release.apk`
- debug: `%LOCALAPPDATA%\mupl-build\app\outputs\apk\debug\app-debug.apk`

The release build is signed with the debug key for personal installs. Replace it with your own keystore before distributing.

## Known limitations (measured on an emulator, 2026-11-28)
- When `MediaMuxer` (WebM) rewrites the OpusHead, it sets Opus pre-skip to 0 and breaks the multistream channel mapping (3+ channels). The app therefore patches the original pre-skip back in, and keeps the original file for Opus with 3+ channels.
- When a backup is imported, tracks that are not already in an existing playlist are appended at the end, not at their original position.

## Install
- USB: `adb install -r $env:LOCALAPPDATA\mupl-build\app\outputs\apk\release\app-release.apk`
- Or copy the APK to the phone, allow "Install unknown apps", and open it
