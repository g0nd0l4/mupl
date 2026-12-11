// Writes a snapshot of 4chan boards for the web app, which cannot read the 4chan API itself in a browser
// (CORS allows only boards.4chan.org). Run by .github/workflows/pages.yml on a schedule; the result is
// published with the app on GitHub Pages and read from ./snapshot/.
//
//   node scripts/snapshot.mjs --out dist/snapshot --boards wsg [--previous <url>] [--max-threads N]
//
// Output:
//   index.json                    { generatedAt, boards: { <board>: { <no>: <last_modified> } } }
//   <board>/catalog.json          catalog pages, trimmed to the fields the app reads
//   <board>/thread/<no>.json      thread posts, trimmed the same way
//
// API rules (https://github.com/4chan/4chan-API): at most one request per second. A thread whose
// last_modified has not changed since the previous snapshot is copied from the published snapshot
// (--previous) instead of being requested from 4chan again.
import { mkdirSync, writeFileSync } from 'node:fs'
import { join } from 'node:path'

const args = Object.fromEntries(
  process.argv.slice(2).reduce((acc, a, i, all) => (a.startsWith('--') ? [...acc, [a.slice(2), all[i + 1]]] : acc), []),
)
const OUT = args.out ?? 'dist/snapshot'
const BOARDS = (args.boards ?? 'wsg').split(',').map((b) => b.trim()).filter((b) => /^[a-z0-9]{1,6}$/.test(b))
const PREVIOUS = args.previous?.replace(/\/+$/, '') || null
const MAX_THREADS = args['max-threads'] ? Number(args['max-threads']) : Infinity
const API = 'https://a.4cdn.org'
const UA = 'mupl-snapshot (+https://github.com/g0nd0l4/mupl)'

let lastApiCall = 0
async function api(path) {
  const wait = lastApiCall + 1100 - Date.now()
  if (wait > 0) await new Promise((r) => setTimeout(r, wait))
  try {
    return await fetch(API + path, { headers: { 'User-Agent': UA } })
  } finally {
    lastApiCall = Date.now()
  }
}

async function previousJson(path) {
  if (!PREVIOUS) return null
  try {
    const res = await fetch(`${PREVIOUS}/${path}`, { headers: { 'User-Agent': UA } })
    return res.ok ? await res.json() : null
  } catch {
    return null
  }
}

const pick = (o, keys) => Object.fromEntries(keys.filter((k) => o[k] !== undefined).map((k) => [k, o[k]]))
const CATALOG_KEYS = ['no', 'sub', 'com', 'images', 'replies', 'tim', 'last_modified', 'sticky']
const POST_KEYS = ['no', 'ext', 'tim', 'filename']

function trimCatalog(pages) {
  return pages.map((p) => ({
    threads: (p.threads ?? []).map((t) => {
      const o = pick(t, CATALOG_KEYS)
      if (typeof o.com === 'string' && o.com.length > 600) o.com = o.com.slice(0, 600)
      return o
    }),
  }))
}

function trimThread(thread) {
  const posts = thread.posts ?? []
  return {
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
const stats = { fetched: 0, copied: 0, gone: 0, failed: 0 }

for (const board of BOARDS) {
  const res = await api(`/${board}/catalog.json`)
  if (!res.ok) { console.warn(`catalog /${board}/: HTTP ${res.status}, board skipped`); continue }
  const pages = await res.json()
  write(`${board}/catalog.json`, trimCatalog(pages))

  const threads = pages.flatMap((p) => p.threads ?? []).filter((t) => t.sticky !== 1).slice(0, MAX_THREADS)
  const before = prevIndex.boards?.[board] ?? {}
  const kept = {}
  for (const t of threads) {
    const path = `${board}/thread/${t.no}.json`
    if (before[t.no] === t.last_modified) {
      const old = await previousJson(path)
      if (old) {
        write(path, old)
        kept[t.no] = t.last_modified
        stats.copied++
        continue
      }
    }
    const r = await api(`/${board}/thread/${t.no}.json`)
    if (r.status === 404) { stats.gone++; continue }
    if (!r.ok) { stats.failed++; console.warn(`thread /${board}/${t.no}: HTTP ${r.status}`); continue }
    write(path, trimThread(await r.json()))
    kept[t.no] = t.last_modified
    stats.fetched++
  }
  index.boards[board] = kept
}

write('index.json', index)
console.log(`snapshot ${index.generatedAt}: boards ${Object.keys(index.boards).join(",") || "none"}; threads fetched ${stats.fetched}, copied ${stats.copied}, gone ${stats.gone}, failed ${stats.failed}`)
// Nothing usable: fail, so the previous deployment stays up instead of an empty snapshot.
if (Object.keys(index.boards).length === 0 || (stats.failed > 0 && stats.fetched + stats.copied === 0)) process.exit(1)
