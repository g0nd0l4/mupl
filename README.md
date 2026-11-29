# /mupl/

**/mupl/** is an Android music playlist app built on code from [scootykins/4webm](https://github.com/scootykins/4webm).
It starts from 4webm's idea and code, which load the webm/mp4 files in a 4chan thread into a playlist, and rewrites them as a native Android app (Kotlin + Media3).

The name is written board-style as /mupl/ for display; identifiers (repository, package `org.mupl.app`, file names) use plain `mupl`. Despite the styling, /mupl/ is not a 4chan board.

This repository is an unofficial personal fork. It is not affiliated with the original 4webm repository, and its author has not reviewed or endorsed it.

## Contents
| Path | Description |
|---|---|
| [`android/`](android/README.md) | The Android app (build, install, features, structure) |
| [`legacy/`](legacy/README.md) | The original 4webm Node web app (kept for reference, unmodified) |

## Disclaimer
- This software is provided **"as is"**, without warranty of any kind, express or implied.
- The maintainer of this repository is **not responsible for any damage, loss, or legal issue** arising from the use, misuse, or inability to use this software.
- Media played or saved through the app is uploaded by third parties (4chan users, external sites, etc.). Users are solely responsible for the copyright and legality of that content and for complying with each site's terms of service.
- /mupl/ and its maintainer are not affiliated with 4chan.org, vipvgm.net, or the authors of 4webm.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED. IN NO EVENT SHALL THE MAINTAINER OF THIS REPOSITORY BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR ITS USE.

## License
MIT License, see [LICENSE](LICENSE). The original 4webm code in `legacy/` is © 2018 scootykins and contributors (declared MIT in `legacy/package.json`); the Android app in `android/` is © 2026 g0nd0l4.

Some files in `legacy/static/` (the Yotsuba stylesheets, favicon and banner) came with upstream 4webm and appear to be 4chan site assets. They are not covered by this license.

Thread data and media come from [4chan](https://www.4chan.org) through its public API; the app credits 4chan as the source, as the [4chan API terms](https://github.com/4chan/4chan-API) require.
