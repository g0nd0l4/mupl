import { computed, effect, signal } from '@preact/signals'
import type { Track } from './model'
import { load as loadStored, save as saveStored } from './storage'

/**
 * Queue player on one <audio> element. webm/mp4 files with a video track play as audio only.
 * Media from i.4cdn.org must be requested without a Referer: 4chan answers 403 to requests that name another
 * site as the referrer. Media elements have no referrerpolicy attribute, so index.html sets
 * <meta name="referrer" content="no-referrer"> for the whole page.
 * The Media Session API supplies the lock-screen and hardware media keys.
 * Volume: iOS ignores HTMLMediaElement.volume (only the hardware buttons change it), so volumeSupported is
 * false there and the UI hides the volume control.
 */
export type RepeatMode = 'off' | 'all' | 'one'

export interface NowPlaying {
  track: Track | null
  playing: boolean
  position: number
  duration: number
  shuffle: boolean
  repeat: RepeatMode
}

export const now = signal<NowPlaying>({ track: null, playing: false, position: 0, duration: 0, shuffle: false, repeat: 'off' })

/** Only changes when the track changes, so list rows do not re-render on every timeupdate. */
export const currentId = computed(() => now.value.track?.id ?? null)

const VOLUME_KEY = 'mupl.volume'
const storedVolume = loadStored(VOLUME_KEY, { volume: 1, muted: false })
const storedLevel = Number(storedVolume?.volume)
export const volume = signal<number>(Number.isFinite(storedLevel) ? Math.min(1, Math.max(0, storedLevel)) : 1)
export const muted = signal<boolean>(!!storedVolume?.muted)
effect(() => saveStored(VOLUME_KEY, { volume: volume.value, muted: muted.value }))

/** False where scripts cannot change the volume (iOS): setting it is ignored and reads back unchanged. */
export const volumeSupported = (() => {
  if (typeof Audio === 'undefined') return false
  try {
    const probe = new Audio()
    probe.volume = 0.5
    return probe.volume === 0.5
  } catch {
    return false
  }
})()

let audio: HTMLAudioElement | null = null
let queue: Track[] = []
/** Play order: indices into queue. Identity unless shuffle is on. */
let order: number[] = []
let pos = 0
let failuresInARow = 0

const set = (patch: Partial<NowPlaying>) => (now.value = { ...now.value, ...patch })

function el(): HTMLAudioElement {
  if (audio) return audio
  const a = new Audio()
  a.preload = 'auto'
  effect(() => {
    a.volume = volume.value
    a.muted = muted.value
  })
  a.addEventListener('play', () => set({ playing: true }))
  a.addEventListener('pause', () => set({ playing: false }))
  a.addEventListener('timeupdate', () => set({ position: a.currentTime }))
  a.addEventListener('durationchange', () => set({ duration: Number.isFinite(a.duration) ? a.duration : 0 }))
  a.addEventListener('playing', () => (failuresInARow = 0))
  a.addEventListener('ended', () => (now.value.repeat === 'one' ? restart() : advance(1, true)))
  // A file that will not play (deleted thread, no audio track, unsupported codec) is skipped,
  // unless every track in the queue has failed in a row.
  a.addEventListener('error', () => {
    failuresInARow++
    if (failuresInARow < queue.length) advance(1, true)
    else set({ playing: false })
  })
  audio = a
  setupMediaSession()
  return a
}

function shuffled(n: number, first: number): number[] {
  const rest = [...Array(n).keys()].filter((i) => i !== first)
  for (let i = rest.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1))
    ;[rest[i], rest[j]] = [rest[j], rest[i]]
  }
  return [first, ...rest]
}

/** Plays tracks from startIndex. Returns false when that track cannot be streamed (no remote URL). */
export function play(tracks: Track[], startIndex: number): boolean {
  const first = tracks[startIndex]
  if (!first?.remoteUrl) return false
  const playable = tracks.filter((t) => t.remoteUrl)
  const start = playable.indexOf(first)
  queue = playable
  order = now.value.shuffle ? shuffled(queue.length, start) : [...queue.keys()]
  pos = now.value.shuffle ? 0 : start
  failuresInARow = 0
  load()
  return true
}

function load() {
  const a = el()
  const track = queue[order[pos]]
  set({ track, position: 0, duration: 0 })
  a.src = track.remoteUrl!
  // AbortError only means a newer load() replaced this one; any other rejection (for example iOS refusing to
  // start playback without a user gesture) leaves the player paused until the user presses play.
  void a.play().catch((e: unknown) => {
    if ((e as DOMException | undefined)?.name !== 'AbortError') set({ playing: false })
  })
  updateMetadata(track)
}

function restart() {
  const a = el()
  a.currentTime = 0
  void a.play()
}

/** Moves through the play order. At the end: wraps when repeating all, otherwise stops (auto) or stays. */
function advance(step: number, auto = false) {
  if (!queue.length) return
  let next = pos + step
  if (next >= order.length || next < 0) {
    if (now.value.repeat === 'all') next = (next + order.length) % order.length
    else {
      if (auto) set({ playing: false })
      return
    }
  }
  pos = next
  load()
}

export const next = () => advance(1)

export function prev() {
  // Like most players: past the first few seconds, "previous" restarts the track.
  if (audio && audio.currentTime > 3) restart()
  else advance(-1)
}

export function togglePlay() {
  const a = el()
  if (!now.value.track) return
  if (a.paused) void a.play()
  else a.pause()
}

export function seek(seconds: number) {
  if (audio) audio.currentTime = seconds
}

export const setVolume = (v: number) => {
  volume.value = Math.min(1, Math.max(0, v))
  if (v > 0) muted.value = false
}
/** Unmuting at volume 0 would stay silent, so it also brings the volume back up. */
export function toggleMute() {
  if (muted.value || volume.value === 0) {
    muted.value = false
    if (volume.value === 0) volume.value = 0.5
  } else {
    muted.value = true
  }
}

export function toggleShuffle() {
  const shuffle = !now.value.shuffle
  if (queue.length) {
    const current = order[pos]
    order = shuffle ? shuffled(queue.length, current) : [...queue.keys()]
    pos = shuffle ? 0 : current
  }
  set({ shuffle })
}

export function cycleRepeat() {
  const order: RepeatMode[] = ['off', 'all', 'one']
  set({ repeat: order[(order.indexOf(now.value.repeat) + 1) % order.length] })
}

function updateMetadata(t: Track) {
  if (!('mediaSession' in navigator)) return
  navigator.mediaSession.metadata = new MediaMetadata({
    title: t.title,
    artist: t.subtitle,
    album: '/mupl/',
    artwork: t.thumbnailUrl ? [{ src: t.thumbnailUrl }] : [],
  })
}

function setupMediaSession() {
  if (!('mediaSession' in navigator)) return
  const ms = navigator.mediaSession
  const handlers: [MediaSessionAction, MediaSessionActionHandler][] = [
    ['play', () => void audio?.play()],
    ['pause', () => audio?.pause()],
    ['nexttrack', () => next()],
    ['previoustrack', () => prev()],
    ['seekto', (d) => d.seekTime != null && seek(d.seekTime)],
  ]
  for (const [action, h] of handlers) {
    try { ms.setActionHandler(action, h) } catch { /* action not supported by this browser */ }
  }
}
