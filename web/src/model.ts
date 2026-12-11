import type { UiText } from './i18n'

/**
 * Same shape as the Android app's Track (library.json), so backups move between them.
 * The web app only streams: localFile/localUri entries from a phone backup are kept but play from remoteUrl.
 */
export interface Track {
  id: string
  title: string
  subtitle: string
  source: string
  remoteUrl?: string | null
  thumbnailUrl?: string | null
  localFile?: string | null
  localUri?: string | null
  addedAt: number
}

export interface Playlist {
  id: string
  name: string
  trackIds: string[]
}

export interface LibraryState {
  version: number
  tracks: Track[]
  playlists: Playlist[]
}

export interface ResolvedList {
  title: string
  tracks: Track[]
  note?: UiText
}

export const emptyLibrary = (): LibraryState => ({ version: 1, tracks: [], playlists: [] })
