# /mupl/

**/mupl/** is a music playlist app built on code from [scootykins/4webm](https://github.com/scootykins/4webm).
It starts from 4webm's idea and code, which load the webm/mp4 files in a 4chan thread into a playlist, and rewrites them as a native Android app (Kotlin + Media3) and a web app (PWA) for iPhone and PC.

The name is written board-style as /mupl/ for display; identifiers (repository, package `org.mupl.app`, file names) use plain `mupl`. Despite the styling, /mupl/ is not a 4chan board.

This repository is an unofficial personal fork. It is not affiliated with the original 4webm repository, and its author has not reviewed or endorsed it.

## Get it
- **Android**: download the APK from [Releases](https://github.com/g0nd0l4/mupl/releases/latest).
- **Web (iPhone, PC)**: open <https://g0nd0l4.github.io/mupl/>. On iPhone, Safari → Share → Add to Home Screen. 4chan data in the web version comes from a snapshot refreshed about every 30 minutes; the app shows when it was taken (see [web/README.md](web/README.md#4chan-snapshot)).

## Contents
| Path | Description |
|---|---|
| [`android/`](android/README.md) | The Android app (build, install, features, structure) |
| [`android/TRANSLATING.md`](android/TRANSLATING.md) | How to add a UI language (English and Korean are built in; the web app uses the same strings) |
| [`web/`](web/README.md) | The web app (PWA): browse, play, and playlists in a browser, for iPhone and PC |
| [`web/trigger/`](web/trigger/README.md) | A Cloudflare Worker that starts the web app's snapshot workflow every 30 minutes |
| [`web/worker/`](web/worker/README.md) | A Cloudflare Worker relay for 4chan, kept for reference: 4chan refuses it, so the web app uses a snapshot built by GitHub Actions |
| [`legacy/`](legacy/README.md) | The original 4webm Node web app (kept for reference, unmodified) |

## Third-party sources
| Source | What the app uses | Credit |
|---|---|---|
| [4chan](https://www.4chan.org) | Thread and catalog JSON from the public API, plus the attached webm/mp4 files | Shown in the app as a "Source: 4chan.org" link, as the [4chan API terms](https://github.com/4chan/4chan-API) require |
| [VIP (Vidya Intarweb Playlist)](https://www.vipvgm.net/) | The public roster JSON files (`roster.min.json`, `-mellow`, `-source`, `-exiled`) and the audio files they point to, streamed from vipvgm.net | Shown in VIP lists as a "Source: VIP (vipvgm.net) · Cats777" link. VIP is a video game music playlist curated by Cats777 ([aersia.net](https://www.aersia.net)). Support it at [patreon.com/Cats777](https://patreon.com/Cats777) |

VIP's site states "All Tracks © & ℗ Their Respective Owners". The game music it streams is copyrighted by its rights holders. /mupl/ does not host or redistribute these tracks; it only plays them from VIP's servers like VIP's own web player does. Saving a VIP track to the device makes a local copy, and users are responsible for whether that is permitted where they live.

The VIP support was written from scratch against the roster JSON format. It does not include code from [fpgaminer/vip-html5-player](https://github.com/fpgaminer/vip-html5-player) (MIT, © 2014 fpgaminer), the HTML5 player that vipvgm.net is based on, but that project was the reference for how VIP playlists work.

## Disclaimer
- This software is provided **"as is"**, without warranty of any kind, express or implied.
- The maintainer of this repository is **not responsible for any damage, loss, or legal issue** arising from the use, misuse, or inability to use this software.
- Media played or saved through the app is uploaded or hosted by third parties (4chan users, VIP, external sites, etc.). Users are solely responsible for the copyright and legality of that content and for complying with each site's terms of service.
- /mupl/ and its maintainer are not affiliated with 4chan.org, vipvgm.net, or the authors of 4webm.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED. IN NO EVENT SHALL THE MAINTAINER OF THIS REPOSITORY BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR ITS USE.

## License
MIT License, see [LICENSE](LICENSE). The original 4webm code in `legacy/` is © 2018 scootykins and contributors (declared MIT in `legacy/package.json`); the Android app in `android/` is © 2026 g0nd0l4.

Upstream 4webm also shipped 4chan site assets in `static/` (the Yotsuba stylesheets, background gradients, favicon, and a board banner). They are not covered by this license and have been removed from `legacy/static/`, so the legacy app now loads only its own stylesheet; they remain in the upstream commit history inherited from 4webm.

The LICENSE covers this repository's code only. It does not cover content from 4chan or VIP (see [Third-party sources](#third-party-sources)).
