import { ui } from '../i18n'
import type { CatalogThread } from '../catalog/keywords'
import type { ResolvedList, Track } from '../model'
import { SourceError, getText } from './http'
import { htmlToText } from './html'

/**
 * 4chan threads and catalogs. Ported from the Android app's FourChanSource.kt.
 * Browsers may not call a.4cdn.org from another site (CORS allows only boards.4chan.org). So JSON comes from
 * - development: the dev server's proxy (/4chan-api), live;
 * - production: a snapshot published with the app (./snapshot/, written by scripts/snapshot.mjs on a
 *   schedule), unless VITE_FOURCHAN_API names a live relay.
 * Media plays straight from i.4cdn.org (see player.ts). https://github.com/4chan/4chan-API
 */
const env = import.meta.env ?? {}
const relay = (env.VITE_FOURCHAN_API as string | undefined)?.trim() || null
/** Base URL of the published snapshot, or null when JSON comes live from a relay or the dev proxy. */
export const SNAPSHOT_BASE: string | null =
  (env.VITE_FOURCHAN_SNAPSHOT as string | undefined)?.trim() || (env.PROD && !relay ? './snapshot' : null)
const API_BASE = relay ?? '/4chan-api'

export interface SnapshotIndex { generatedAt: string; boards: Record<string, Record<string, number>> }
let snapshotIndex: { at: number; value: Promise<SnapshotIndex> } | null = null

/** The snapshot's index (time and boards), re-read at most once a minute. null when not in snapshot mode. */
export function getSnapshotIndex(): Promise<SnapshotIndex> | null {
  if (!SNAPSHOT_BASE) return null
  if (!snapshotIndex || Date.now() - snapshotIndex.at > 60_000) {
    const value = getText(`${SNAPSHOT_BASE}/index.json`, { cache: 'no-cache' }).then((t) => JSON.parse(t) as SnapshotIndex)
    value.catch(() => (snapshotIndex = null))
    snapshotIndex = { at: Date.now(), value }
  }
  return snapshotIndex.value
}

/** Reads JSON from the snapshot (no rate limit: same site) or from 4chan through the relay (rate limited). */
async function getJson(path: string): Promise<string> {
  if (!SNAPSHOT_BASE) return rateLimited(() => getText(`${API_BASE}${path}`))
  return getText(`${SNAPSHOT_BASE}${path}`, { cache: 'no-cache' })
}

const boardList = (index: SnapshotIndex) => Object.keys(index.boards).map((b) => `/${b}/`).join(', ') || '-'

/**
 * In snapshot mode, checks the index before requesting a file: a missing file is not always a 404
 * (a static host may answer it with index.html), so the index decides what exists.
 */
async function requireInSnapshot(board: string, no?: string): Promise<void> {
  const index = await getSnapshotIndex()
  if (!index) return
  const threads = index.boards[board]
  if (!threads) throw new SourceError(ui.res('web_snapshot_board_missing', `/${board}/`, boardList(index)))
  if (no != null && !(no in threads)) throw new SourceError(ui.res('web_snapshot_thread_missing', `/${board}/${no}`, boardList(index)))
}

const MEDIA_EXTS = new Set(['.webm', '.mp4'])
const BOARD_RE = /^[a-z0-9]{1,6}$/
const CATALOG_TTL_MS = 30_000
// boards.4chan.org/wsg/thread/123 (also 4channel and 4webm domains), the shorthand /wsg/123, wsg/thread/123
const URL_RE = /(?:4chan|4channel|4webm)\.org\/(\w+)\/thread\/(\d+)/
const SHORT_RE = /^\/?(\w{1,6})\/(?:thread\/)?(\d+)\/?$/

export function parseThread(input: string): { board: string; no: string } | null {
  const m = URL_RE.exec(input) ?? SHORT_RE.exec(input.trim())
  return m ? { board: m[1].toLowerCase(), no: m[2] } : null
}

// API rule: at most one request per second, shared across the app.
let chain: Promise<unknown> = Promise.resolve()
let lastRequestAt = 0
function rateLimited<T>(fn: () => Promise<T>): Promise<T> {
  const run = async () => {
    const wait = lastRequestAt + 1000 - Date.now()
    if (wait > 0) await new Promise((r) => setTimeout(r, wait))
    try {
      return await fn()
    } finally {
      lastRequestAt = Date.now()
    }
  }
  const p = chain.then(run, run)
  chain = p.catch(() => undefined)
  return p
}

interface Post {
  no: number
  sub?: string
  com?: string
  ext?: string
  tim?: number
  filename?: string
  sticky?: number
  images?: number
  replies?: number
  last_modified?: number
}

export async function resolveThread(input: string): Promise<ResolvedList> {
  const ref = parseThread(input)
  if (!ref) throw new SourceError(ui.res('src_4chan_bad_url'))
  const { board, no } = ref
  await requireInSnapshot(board, no)
  let body: string
  try {
    body = await getJson(`/${board}/thread/${no}.json`)
  } catch (e) {
    throw new SourceError(ui.res('src_4chan_fetch_failed', e instanceof SourceError ? e.text : String(e)), { cause: e })
  }
  const posts = (JSON.parse(body) as { posts?: Post[] }).posts
  if (!Array.isArray(posts)) throw new SourceError(ui.res('src_unexpected_response'))
  const op = posts[0]
  const subject = (op?.sub && htmlToText(op.sub)) || (op?.com && htmlToText(op.com).slice(0, 60)) || `No.${no}`
  const now = Date.now()
  const tracks: Track[] = posts.flatMap((p) => {
    if (!p.ext || !MEDIA_EXTS.has(p.ext) || p.tim == null) return []
    return [{
      id: `4chan:${board}:${p.tim}`,
      title: p.filename ? htmlToText(p.filename) : String(p.tim),
      subtitle: `/${board}/ · ${subject}`,
      source: '4chan',
      remoteUrl: `https://i.4cdn.org/${board}/${p.tim}${p.ext}`,
      thumbnailUrl: `https://i.4cdn.org/${board}/${p.tim}s.jpg`,
      addedAt: now,
    }]
  })
  return { title: `/${board}/ - ${subject}`, tracks, note: ui.res(tracks.length ? 'src_4chan_note' : 'src_4chan_no_media') }
}

const catalogCache = new Map<string, { at: number; threads: CatalogThread[] }>()

/** Whole board catalog. Cached for 30 s so the same endpoint is not called again within 10 s (API rule). */
export async function fetchCatalog(board: string, force = false): Promise<CatalogThread[]> {
  const b = board.trim().replace(/^\/+|\/+$/g, '').toLowerCase()
  if (!BOARD_RE.test(b)) throw new SourceError(ui.res('src_bad_board', board))
  const cached = catalogCache.get(b)
  const now = Date.now()
  if (cached && (now - cached.at < CATALOG_TTL_MS || (force && now - cached.at < 10_000))) return cached.threads
  await requireInSnapshot(b)
  const body = await getJson(`/${b}/catalog.json`)
  const threads = parseCatalog(b, JSON.parse(body))
  catalogCache.set(b, { at: now, threads })
  return threads
}

export function parseCatalog(board: string, pages: unknown): CatalogThread[] {
  if (!Array.isArray(pages)) throw new SourceError(ui.res('src_unexpected_response'))
  return pages.flatMap((page: { threads?: Post[] }) =>
    (page.threads ?? []).flatMap((t) => {
      if (typeof t.no !== 'number' || t.sticky === 1) return []
      return [{
        board,
        no: t.no,
        subject: t.sub ? htmlToText(t.sub) : '',
        teaser: t.com ? htmlToText(t.com).replace(/\s+/g, ' ').slice(0, 200) : '',
        images: t.images ?? 0,
        replies: t.replies ?? 0,
        thumbnailUrl: t.tim != null ? `https://i.4cdn.org/${board}/${t.tim}s.jpg` : null,
        lastModified: t.last_modified ?? 0,
      }]
    }),
  )
}
