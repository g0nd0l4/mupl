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
The UI is in English (default) and Korean, and follows the system language. You can pick another one in the app's Settings (gear icon) → App language, on any Android version; on Android 13+ the system's per-app language setting works too. To add a language, see [TRANSLATING.md](TRANSLATING.md).

## Settings
The gear icon in the top bar opens Settings:
- App language: system default or any bundled translation (the list is generated from the `values-*` folders)
- Appearance: theme (system/light/dark) and dynamic color (Android 12+)
- Saving and storage: keep original files instead of extracting audio, saved-audio and cache size, clear cache
- Backup: export and import (moved here from the Library menu)
- About: version, source code, data sources, disclaimer, license, and open-source licenses (Apache 2.0 text bundled in `res/raw/`)

## Structure
| Path | Role |
|---|---|
| `source/` | `Source` implementations that turn an input into a `List<Track>` |
| `playback/PlaybackService.kt` | Media3 `MediaSessionService`: background playback, notification, video tracks disabled, skips tracks that fail |
| `save/AudioRemuxer.kt` | Remuxes audio only with `MediaExtractor` + `MediaMuxer` (Opus/Vorbis → webm, AAC → m4a). Keeps the original file on failure and refuses files with no audio track |
| `save/TrackSaver.kt` | Sequential download → remux → library entry, with per-session remuxed/original/no-audio/failed stats. Caps each track at 200 MB (checks both Content-Length and the bytes received, and deletes the partial file when over) |
| `library/LibraryStore.kt` | Stores tracks and playlists in a single `files/library.json` |
| `settings/` | `SettingsStore` (theme, dynamic color, keep original) and `AppLocales` (in-app language: LocaleManager on 13+, context wrapping on older) |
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

Build output goes to `%LOCALAPPDATA%\mupl-build\` so that a cloud-synced checkout does not sync or break the build outputs (see `build.gradle.kts`).
- release: `%LOCALAPPDATA%\mupl-build\app\outputs\apk\release\app-release.apk`
- debug: `%LOCALAPPDATA%\mupl-build\app\outputs\apk\debug\app-debug.apk`

The release build is signed with the debug key for personal installs. Replace it with your own keystore before distributing.

## Versioning
Versions are written `x.y.z` (tags `vx.y.z`):

| Part | Meaning | When it goes up | Resets |
|---|---|---|---|
| `x` | Official release | `0` while pre-release, `1` at the first official release | `y` and `z` to 0 |
| `y` | Feature improvements | A release that adds or improves a feature | `z` to 0 |
| `z` | Bug fixes | A release that only fixes bugs | — |

Example: `0.1.0` → bug fix `0.1.1` → bug fix `0.1.2` → new feature `0.2.0` → official release `1.0.0`. This matches [Semantic Versioning](https://semver.org/) ordering, so GitHub and Android sort releases correctly.

The version is set in one place, `muplVersion` in `gradle.properties`. The build derives `versionName` from it and `versionCode` as `x*10000 + y*100 + z` (for example `0.2.1` → 201), so `y` and `z` must stay below 100. The build fails if the value is not `x.y.z`.

Release steps:
1. Bump `muplVersion` and commit (`Release x.y.z`).
2. Build the APK (`.\gradlew.bat clean testDebugUnitTest assembleRelease`).
3. Tag the commit `vx.y.z`, push the tag, and attach the APK to a GitHub release named `vx.y.z`.

## Known limitations (measured on an emulator, 2026-11-28)
- When `MediaMuxer` (WebM) rewrites the OpusHead, it sets Opus pre-skip to 0 and breaks the multistream channel mapping (3+ channels). The app therefore patches the original pre-skip back in, and keeps the original file for Opus with 3+ channels.
- When a backup is imported, tracks that are not already in an existing playlist are appended at the end, not at their original position.

## Install
- USB: `adb install -r $env:LOCALAPPDATA\mupl-build\app\outputs\apk\release\app-release.apk`
- Or copy the APK to the phone, allow "Install unknown apps", and open it
