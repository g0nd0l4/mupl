# /mupl/ (web)

The web version of /mupl/: a PWA for iPhone (Safari → Share → Add to Home Screen) and any desktop browser. It does what the Android app does except saving files: browse a 4chan board catalog with the music keyword chips, open threads, VIP rosters, M3U/XSPF and media URLs, play them as a queue, and keep a library and playlists.

**Open it:** <https://g0nd0l4.github.io/mupl/>

> Provided "as is"; see the [disclaimer in the root README](../README.md#disclaimer).

## How it reaches the sources
| Source | From the browser | How the app handles it |
|---|---|---|
| 4chan API (`a.4cdn.org`) | Blocked: CORS allows only `boards.4chan.org` | Production: read from a snapshot published with the app (see [4chan snapshot](#4chan-snapshot)). Development: proxied live by the dev server |
| 4chan media (`i.4cdn.org`) | 403 when the request names another site as the Referer | The page sends no Referer (`<meta name="referrer" content="no-referrer">`) and plays files directly; nothing is relayed |
| VIP (`vipvgm.net`) | Allowed (`Access-Control-Allow-Origin: *`) | Read directly |

Measured 2026-12-03. Playing 4chan media without a Referer works around 4chan's hotlink protection, which blocks embedding from other sites; whether that fits 4chan's intent is for whoever deploys the app to judge.

## Differences from the Android app
- 4chan comes from a snapshot: the catalog is up to about 30 minutes old, and only threads in the snapshot's catalog open. Other boards and older threads need the Android app.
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

## 4chan snapshot
A browser cannot read the 4chan API from another site, and a relay on Cloudflare Workers is refused by 4chan (403, see [`worker/`](worker/README.md)). So [`.github/workflows/pages.yml`](../.github/workflows/pages.yml) fetches the data on GitHub's runners (which 4chan answered with 200 on 2026-12-11) and publishes it with the app:

- Every 30 minutes, started by the Cloudflare Worker in [`trigger/`](trigger/README.md): GitHub's own schedule is best effort and fired only 2 of about 70 expected runs in 35 hours, so it is kept only as a 3-hourly fallback. Also on pushes that change the web app, and on demand (Actions → pages → Run workflow).
- `scripts/snapshot.mjs` writes `dist/snapshot/`: each board's catalog and every thread in it, trimmed to the fields the app reads (the /wsg/ catalog is about 36 KB instead of 300 KB).
- A thread whose `last_modified` has not changed is copied from the published snapshot rather than requested again; new or changed threads are requested at most one per 1.1 s.
- If requesting a thread fails, the previous copy stays (and is requested again next run). The catalog lists only threads that are in the snapshot.
- Boards: `SNAPSHOT_BOARDS` in the workflow (default `wsg`).
- If no board can be fetched, the run fails and the previous deployment stays up.

Try it locally:

```powershell
npm run build
node scripts/snapshot.mjs --out dist/snapshot --boards wsg --max-threads 10
npm run preview   # http://localhost:4173
```

## Deploy
GitHub Pages, by the workflow above: set the repository's Pages source to "GitHub Actions". For another static host, publish `dist/` with a `snapshot/` written by the script. To use a live relay instead of a snapshot, build with `VITE_FOURCHAN_API` set to its URL.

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
| `scripts/snapshot.mjs` | Writes the 4chan snapshot (catalogs and threads) for production |
| `trigger/` | Cloudflare Worker that starts the snapshot workflow every 30 minutes |
| `worker/` | Cloudflare Worker relay, kept for reference: 4chan refuses it |

## Not verified yet
- iPhone Safari: playing webm (Opus/Vorbis), and moving to the next track while the screen is off.
- The Worker relay does not work: deployed to workers.dev on 2026-12-11, every relayed catalog and thread request got 403 from `a.4cdn.org`, while the same request from a home connection got 200. 4chan appears to refuse requests that come from Cloudflare Workers. The Worker was deleted. The snapshot replaces it.
