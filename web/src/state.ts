import { signal } from '@preact/signals'
import type { CatalogThread } from './catalog/keywords'
import { errorText, ui, type UiText } from './i18n'
import type { ResolvedList, Track } from './model'
import { play } from './player'
import { fetchCatalog, getSnapshotIndex } from './sources/fourchan'
import { resolveInput } from './sources'
import { board } from './settings'

/** App state shared by the screens, the counterpart of the Android MainViewModel's flows. */
export const browse = signal<{ input: string; loading: boolean; error: UiText | null; result: ResolvedList | null }>({
  input: '', loading: false, error: null, result: null,
})

/** selected: null = music picks, ALL = everything, otherwise a keyword id. */
export const ALL = '*'
export const catalog = signal<{
  loading: boolean
  error: UiText | null
  threads: CatalogThread[]
  fetchedAt: number
  selected: string | null
  query: string
}>({ loading: false, error: null, threads: [], fetchedAt: 0, selected: null, query: '' })

export const toast = signal<UiText | null>(null)
let toastTimer: ReturnType<typeof setTimeout> | undefined
export function showToast(msg: UiText) {
  toast.value = msg
  clearTimeout(toastTimer)
  toastTimer = setTimeout(() => (toast.value = null), 3500)
}

/** Only the most recent resolve() may write its result; an older, slower one is dropped. */
let latestResolve = 0

export async function resolve(input = browse.value.input) {
  if (!input.trim()) return
  const id = ++latestResolve
  browse.value = { ...browse.value, input, loading: true, error: null }
  try {
    const result = await resolveInput(input)
    if (id === latestResolve) browse.value = { ...browse.value, loading: false, result }
  } catch (e) {
    if (id === latestResolve) browse.value = { ...browse.value, loading: false, error: errorText(e) }
  }
}

/** Plays from a list, or explains why the tapped track cannot play on the web. */
export function playFrom(tracks: Track[], index: number) {
  if (!play(tracks, index)) showToast(ui.res('web_cannot_play'))
}

/** "Play all": starts at the first track the browser can stream. */
export function playAll(tracks: Track[]) {
  const first = tracks.findIndex((t) => t.remoteUrl)
  playFrom(tracks, Math.max(0, first))
}

/** Back to the catalog. Also cancels a load in progress, so its result does not open afterwards. */
export function clearResult() {
  latestResolve++
  browse.value = { ...browse.value, loading: false, result: null, error: null }
}

/** When the 4chan snapshot was written (web build only); null when the data is live. */
export const snapshotAt = signal<Date | null>(null)

export function ensureCatalog() {
  const c = catalog.value
  if (!c.loading && (!c.threads.length || Date.now() - c.fetchedAt > 5 * 60_000)) void loadCatalog()
}

export async function loadCatalog(force = false) {
  if (catalog.value.loading) return
  // A board switch while this load runs makes its result stale (setBoard starts a new load).
  const forBoard = board.value
  catalog.value = { ...catalog.value, loading: true, error: null }
  try {
    const threads = await fetchCatalog(forBoard, force)
    if (board.value !== forBoard) return
    catalog.value = { ...catalog.value, loading: false, threads, fetchedAt: Date.now() }
    const index = await getSnapshotIndex()?.catch(() => null)
    snapshotAt.value = index ? new Date(index.generatedAt) : null
  } catch (e) {
    if (board.value !== forBoard) return
    catalog.value = { ...catalog.value, loading: false, error: errorText(e) }
  }
}

export function setBoard(b: string) {
  const v = b.trim().replace(/^\/+|\/+$/g, '').toLowerCase()
  if (!v || v === board.value) return
  board.value = v
  catalog.value = { loading: false, error: null, threads: [], fetchedAt: 0, selected: null, query: '' }
  void loadCatalog()
}

export const openThread = (t: CatalogThread) => resolve(`/${t.board}/${t.no}`)
