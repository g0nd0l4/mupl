# /mupl/ (web)

The web version of /mupl/: a PWA for iPhone (Safari → Share → Add to Home Screen) and any desktop browser. It does what the Android app does except saving files: browse a 4chan board catalog with the music keyword chips, open threads, VIP rosters, M3U/XSPF and media URLs, play them as a queue, and keep a library and playlists.

> Provided "as is"; see the [disclaimer in the root README](../README.md#disclaimer).

## How it reaches the sources
| Source | From the browser | How the app handles it |
|---|---|---|
| 4chan API (`a.4cdn.org`) | Blocked: CORS allows only `boards.4chan.org` | Relayed by the Worker in [`worker/`](worker/README.md) (by the dev server during development). Set its URL with `VITE_FOURCHAN_API` when building |
| 4chan media (`i.4cdn.org`) | 403 when the request names another site as the Referer | The page sends no Referer (`<meta name="referrer" content="no-referrer">`) and plays files directly; nothing is relayed |
| VIP (`vipvgm.net`) | Allowed (`Access-Control-Allow-Origin: *`) | Read directly |

Measured 2026-12-03. Playing 4chan media without a Referer works around 4chan's hotlink protection, which blocks embedding from other sites; whether that fits 4chan's intent is for whoever deploys the app to judge.

## Differences from the Android app
- No saving: tracks always stream, so a track stops playing once its thread is deleted.
- Library and playlists live in the browser's local storage. Clearing site data removes them; export a backup first.
- Backups are interchangeable. A zip exported here imports on Android and the reverse (the web app ignores the `audio/` files in a phone backup).
- Keyboard: Space plays/pauses, Alt+← / Alt+→ go to the previous/next track.
- `?q=` loads something on start, for example `?q=/wsg/123456` or `?q=vip:VIP`.

## Shared with the Android app
- **Strings**: `npm run strings` (also run by `dev`, `build`, `test`) generates `src/i18n/generated/strings.ts` from `android/app/src/main/res/values*/strings.xml`. A language added for Android (see [TRANSLATING.md](../android/TRANSLATING.md)) appears here on the next build.
- **Version**: read from `muplVersion` in `android/gradle.properties`.
- **Keyword ranking**: `src/catalog/keywords.ts` is a port of `Keywords.kt`, and its tests repeat `KeywordRankerTest`. Change both together.
- **Icon**: `npm run icons` renders `public/icons/` from the Android launcher icon (needs Python and Pillow).

## Develop
Requires Node 20+.

```powershell
cd web
npm install
npm run dev      # http://localhost:5173, with the 4chan API proxied by the dev server
npm test         # unit tests (Vitest)
npm run build    # type check + production build in dist/
```

## Deploy
1. Deploy the relay (see [`worker/README.md`](worker/README.md)) and add the web app's origin to its `ALLOWED_ORIGINS`.
2. Build with the relay URL and publish `dist/` to any static host (GitHub Pages, Cloudflare Pages, …):

```powershell
$env:VITE_FOURCHAN_API = "https://mupl-4chan-relay.<your-subdomain>.workers.dev"
npm run build
```

## Structure
| Path | Role |
|---|---|
| `src/sources/` | Input → track list: 4chan threads and catalogs, VIP rosters, M3U/XSPF and media URLs |
| `src/catalog/keywords.ts` | Music keyword matching and ranking for the catalog |
| `src/player.ts` | Queue player on one `<audio>` element (shuffle, repeat, skip on error, Media Session for lock screen and media keys) |
| `src/library.ts` | Library and playlists in local storage, same JSON as Android's `library.json` |
| `src/backup.ts` | Backup zip export/import, compatible with the Android app |
| `src/i18n/` | Translations generated from the Android strings, plurals via `Intl.PluralRules` |
| `src/ui/` | Screens: Browse, Library, Playlists, Settings, mini player |
| `public/sw.js` | Offline app shell (the app's own files only) |
| `worker/` | Cloudflare Worker relaying 4chan catalog and thread JSON |

## Not verified yet
- iPhone Safari: playing webm (Opus/Vorbis), and moving to the next track while the screen is off.
- The Worker relay does not work: deployed to workers.dev on 2026-12-11, every relayed catalog and thread request got 403 from `a.4cdn.org`, while the same request from a home connection got 200. 4chan appears to refuse requests that come from Cloudflare Workers. The Worker was deleted. Until another relay exists, 4chan works only through the dev server (`npm run dev`, which requests from your own connection); VIP and playlist URLs work in any build.
