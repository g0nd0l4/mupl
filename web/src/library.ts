import { signal } from '@preact/signals'
import { emptyLibrary, type LibraryState, type Playlist, type Track } from './model'
import { load, save } from './storage'

/**
 * Library (tracks + playlists) kept in the browser, in the same JSON shape as the Android app's library.json.
 * Ported from LibraryStore.kt, minus saved files: the web app streams.
 */
const KEY = 'mupl.library'
export const library = signal<LibraryState>(normalize(load(KEY, emptyLibrary())))

function normalize(s: Partial<LibraryState>): LibraryState {
  return { version: s.version ?? 1, tracks: s.tracks ?? [], playlists: s.playlists ?? [] }
}

function update(fn: (s: LibraryState) => LibraryState) {
  const next = fn(library.value)
  library.value = next
  save(KEY, next)
}

/** crypto.randomUUID exists only in secure contexts (https, localhost); plain-http LAN testing lacks it. */
function newId(): string {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') return crypto.randomUUID()
  const b = new Uint8Array(16)
  crypto.getRandomValues(b)
  b[6] = (b[6] & 0x0f) | 0x40
  b[8] = (b[8] & 0x3f) | 0x80
  const h = [...b].map((x) => x.toString(16).padStart(2, '0')).join('')
  return `${h.slice(0, 8)}-${h.slice(8, 12)}-${h.slice(12, 16)}-${h.slice(16, 20)}-${h.slice(20)}`
}

const isSaved = (t: Track) => !!(t.localFile || t.localUri)
const byNewest = (a: Track, b: Track) => b.addedAt - a.addedAt

export function upsertTracks(tracks: Track[]) {
  update((s) => {
    const byId = new Map(s.tracks.map((t) => [t.id, t]))
    for (const t of tracks) {
      const old = byId.get(t.id)
      // Keep a phone backup's saved-file fields when the same track arrives again as a stream.
      byId.set(t.id, old && isSaved(old) && !isSaved(t) ? { ...t, localFile: old.localFile, localUri: old.localUri, addedAt: old.addedAt } : t)
    }
    return { ...s, tracks: [...byId.values()].sort(byNewest) }
  })
}

export function removeTrack(id: string) {
  update((s) => ({
    ...s,
    tracks: s.tracks.filter((t) => t.id !== id),
    playlists: s.playlists.map((p) => ({ ...p, trackIds: p.trackIds.filter((x) => x !== id) })),
  }))
}

export function createPlaylist(name: string, initial: Track[] = []): Playlist {
  const p: Playlist = { id: newId(), name: name.trim() || 'Playlist', trackIds: [] }
  update((s) => ({ ...s, playlists: [...s.playlists, p] }))
  if (initial.length) addToPlaylist(p.id, initial)
  return p
}

const mapPlaylist = (id: string, fn: (p: Playlist) => Playlist) =>
  update((s) => ({ ...s, playlists: s.playlists.map((p) => (p.id === id ? fn(p) : p)) }))

export const renamePlaylist = (id: string, name: string) => mapPlaylist(id, (p) => ({ ...p, name }))
export const deletePlaylist = (id: string) => update((s) => ({ ...s, playlists: s.playlists.filter((p) => p.id !== id) }))

export function addToPlaylist(id: string, tracks: Track[]) {
  upsertTracks(tracks)
  mapPlaylist(id, (p) => ({ ...p, trackIds: [...new Set([...p.trackIds, ...tracks.map((t) => t.id)])] }))
}

export const removeFromPlaylist = (id: string, trackId: string) =>
  mapPlaylist(id, (p) => ({ ...p, trackIds: p.trackIds.filter((x) => x !== trackId) }))

export function moveInPlaylist(id: string, from: number, to: number) {
  mapPlaylist(id, (p) => {
    if (from < 0 || to < 0 || from >= p.trackIds.length || to >= p.trackIds.length) return p
    const ids = [...p.trackIds]
    ids.splice(to, 0, ids.splice(from, 1)[0])
    return { ...p, trackIds: ids }
  })
}

/** Backup import: keep what exists, add what is new; playlists with the same id get their tracks merged. */
export function mergeLibrary(incoming: LibraryState) {
  update((s) => mergeStates(s, incoming))
}

export function mergeStates(s: LibraryState, incoming: LibraryState): LibraryState {
  const tracks = new Map(s.tracks.map((t) => [t.id, t]))
  for (const t of incoming.tracks ?? []) {
    const old = tracks.get(t.id)
    if (!old || (!isSaved(old) && isSaved(t))) tracks.set(t.id, t)
  }
  const playlists = new Map(s.playlists.map((p) => [p.id, p]))
  for (const p of incoming.playlists ?? []) {
    const old = playlists.get(p.id)
    playlists.set(p.id, old ? { ...old, trackIds: [...new Set([...old.trackIds, ...p.trackIds])] } : p)
  }
  return { ...s, tracks: [...tracks.values()].sort(byNewest), playlists: [...playlists.values()] }
}
