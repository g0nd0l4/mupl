// Writes a snapshot of 4chan boards for the web app, which cannot read the 4chan API itself in a browser
// (CORS allows only boards.4chan.org). Run by .github/workflows/pages.yml on a schedule; the result is
// published with the app on GitHub Pages and read from ./snapshot/.
//
//   node scripts/snapshot.mjs --out dist/snapshot --boards wsg [--previous <url>] [--max-threads N]
//
// Output:
//   index.json                    { generatedAt, boards: { <board>: { <no>: <last_modified> } } }
//   <board>/catalog.json          catalog pages, trimmed to the fields the app reads, listing only the
//                                 threads that are in the snapshot
//   <board>/thread/<no>.json      { lm: <last_modified>, posts: [...] }, posts trimmed the same way
//
// API rules (https://github.com/4chan/4chan-API): at most one request per second. A thread whose
// last_modified has not changed since the previous snapshot is copied from the published snapshot
// (--previous) instead of being requested from 4chan again. If requesting a thread fails, the previous
// copy is kept, so a passing 4chan error does not remove the thread from the web app.
import { mkdirSync, writeFileSync } from 'node:fs'
import { join } from 'node:path'

const args = Object.fromEntries(
  process.argv.slice(2).reduce((acc, a, i, all) => (a.startsWith('--') ? [...acc, [a.slice(2), all[i + 1]]] : acc), []),
)
const OUT = args.out ?? 'dist/snapshot'
const BOARDS = (args.boards ?? 'wsg').split(',').map((b) => b.trim().toLowerCase()).filter((b) => /^[a-z0-9]{1,6}$/.test(b))
const PREVIOUS = args.previous?.replace(/\/+$/, '') || null
const maxArg = Number(args['max-threads'])
const MAX_THREADS = Number.isInteger(maxArg) && maxArg > 0 ? maxArg : Infinity
const API = 'https://a.4cdn.org'
const UA = 'mupl-snapshot (+https://github.com/g0nd0l4/mupl)'
const TIMEOUT_MS = 30_000

let lastApiCall = 0
/** GET from the 4chan API, one request per 1.1 s. Returns { status, data } or { status, error }; never throws. */
async function api(path) {
  const wait = lastApiCall + 1100 - Date.now()
  if (wait > 0) await new Promise((r) => setTimeout(r, wait))
  try {
    const res = await fetch(API + path, { headers: { 'User-Agent': UA }, signal: AbortSignal.timeout(TIMEOUT_MS) })
    if (!res.ok) return { status: res.status, error: `HTTP ${res.status}` }
    return { status: res.status, data: await res.json() }
  } catch (e) {
    return { status: 0, error: String(e?.message ?? e) }
  } finally {
    lastApiCall = Date.now()
  }
}

/** JSON from the previously published snapshot, or null. Never throws. */
async function previousJson(path) {
  if (!PREVIOUS) return null
  try {
    const res = await fetch(`${PREVIOUS}/${path}`, { headers: { 'User-Agent': UA }, signal: AbortSignal.timeout(TIMEOUT_MS) })
    return res.ok ? await res.json() : null
  } catch {
    return null
  }
}

const pick = (o, keys) => Object.fromEntries(keys.filter((k) => o[k] !== undefined).map((k) => [k, o[k]]))
const CATALOG_KEYS = ['no', 'sub', 'com', 'images', 'replies', 'tim', 'last_modified', 'sticky']
const POST_KEYS = ['no', 'ext', 'tim', 'filename']

/**
 * Shortens post HTML to about `visible` characters of text without cutting inside a tag or an entity, so the
 * app's htmlToText still strips every tag. The app matches keywords on the first 200 characters of text.
 */
function shortenHtml(html, visible = 400) {
  let seen = 0
  for (let i = 0; i < html.length; i++) {
    const c = html[i]
    if (c === '<') {
      const end = html.indexOf('>', i)
      if (end < 0) return html.slice(0, i)
      if (/^<br\b/i.test(html.slice(i, i + 3))) seen++
      i = end
    } else if (c === '&') {
      const m = /^&(#x[0-9a-f]+|#\d+|[a-z]+);/i.exec(html.slice(i, i + 12))
      seen++
      if (m) i += m[0].length - 1
    } else {
      seen++
    }
    if (seen >= visible) return html.slice(0, i + 1)
  }
  return html
}

function trimCatalog(pages, keep) {
  return pages.map((p) => ({
    threads: (p.threads ?? []).filter((t) => keep.has(t.no)).map((t) => {
      const o = pick(t, CATALOG_KEYS)
      if (typeof o.com === 'string') o.com = shortenHtml(o.com)
      return o
    }),
  }))
}

function trimThread(thread, lm) {
  const posts = thread.posts ?? []
  return {
    lm,
    posts: posts.flatMap((p, i) => {
      if (i === 0) return [pick(p, [...POST_KEYS, 'sub', 'com'])]
      return p.ext ? [pick(p, POST_KEYS)] : []
    }),
  }
}

const write = (path, data) => {
  const file = join(OUT, path)
  mkdirSync(join(file, '..'), { recursive: true })
  writeFileSync(file, JSON.stringify(data))
}

const prevIndex = (await previousJson('index.json')) ?? { boards: {} }
const index = { generatedAt: new Date().toISOString(), boards: {} }
const stats = { fetched: 0, copied: 0, keptOld: 0, gone: 0, failed: 0 }

for (const board of BOARDS) {
  const cat = await api(`/${board}/catalog.json`)
  if (!Array.isArray(cat.data)) { console.warn(`catalog /${board}/: ${cat.error ?? 'unexpected response'}, board skipped`); continue }
  const pages = cat.data

  const threads = pages.flatMap((p) => p.threads ?? []).filter((t) => typeof t.no === 'number' && t.sticky !== 1).slice(0, MAX_THREADS)
  const before = prevIndex.boards?.[board] ?? {}
  const kept = {}
  for (const t of threads) {
    const path = `${board}/thread/${t.no}.json`
    const lm = t.last_modified ?? 0
    // Unchanged since the previous snapshot: copy it, but only if the copy really is that version (the CDN
    // in front of the published site may still serve an older file).
    if (before[t.no] === lm) {
      const old = await previousJson(path)
      if (old?.lm === lm && Array.isArray(old.posts)) {
        write(path, old)
        kept[t.no] = lm
        stats.copied++
        continue
      }
    }
    const r = await api(`/${board}/thread/${t.no}.json`)
    if (r.status === 404) { stats.gone++; continue }
    if (Array.isArray(r.data?.posts)) {
      write(path, trimThread(r.data, lm))
      kept[t.no] = lm
      stats.fetched++
      continue
    }
    // 4chan failed for this thread: keep the previous copy, labelled with its own last_modified.
    console.warn(`thread /${board}/${t.no}: ${r.error ?? 'unexpected response'}`)
    const old = before[t.no] != null ? await previousJson(path) : null
    if (Array.isArray(old?.posts)) {
      write(path, old)
      kept[t.no] = old.lm ?? before[t.no]
      stats.keptOld++
    } else {
      stats.failed++
    }
  }
  // The catalog lists only threads that are in the snapshot, so every thread shown in the app opens.
  write(`${board}/catalog.json`, trimCatalog(pages, new Set(Object.keys(kept).map(Number))))
  index.boards[board] = kept
}

write('index.json', index)
console.log(
  `snapshot ${index.generatedAt}: boards ${Object.keys(index.boards).join(',') || 'none'}; threads fetched ${stats.fetched}, ` +
    `copied ${stats.copied}, kept old ${stats.keptOld}, gone ${stats.gone}, failed ${stats.failed}`,
)
// Nothing usable: fail, so the previous deployment stays up instead of an empty snapshot.
const total = Object.values(index.boards).reduce((n, b) => n + Object.keys(b).length, 0)
if (total === 0) process.exit(1)
