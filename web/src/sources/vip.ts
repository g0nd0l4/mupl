import { ui } from '../i18n'
import type { ResolvedList } from '../model'
import { SourceError, getText } from './http'

/** Vidya Intarweb Playlist (vipvgm.net) rosters. Its JSON allows any origin, so the browser reads it directly. */
export const ROSTERS: Record<string, string> = {
  VIP: 'https://www.vipvgm.net/roster.min.json',
  Mellow: 'https://www.vipvgm.net/roster-mellow.min.json',
  Source: 'https://www.vipvgm.net/roster-source.min.json',
  Exiled: 'https://www.vipvgm.net/roster-exiled.min.json',
}

interface Roster {
  url: string
  ext?: string
  tracks?: { game?: string; title?: string; comp?: string; file: string }[]
}

export const isVip = (input: string) => /^vip:/i.test(input)

export async function resolveVip(input: string): Promise<ResolvedList> {
  const name = input.slice(input.indexOf(':') + 1).trim()
  const key = Object.keys(ROSTERS).find((k) => k.toLowerCase() === name.toLowerCase())
  if (!key) throw new SourceError(ui.res('src_vip_unknown', name, Object.keys(ROSTERS).join(', ')))
  const roster = JSON.parse(await getText(ROSTERS[key])) as Roster
  const ext = roster.ext ?? 'm4a'
  const now = Date.now()
  const tracks = (roster.tracks ?? []).map((t) => ({
    id: `vip:${roster.url}${t.file}`,
    title: t.title ? `${t.game ?? ''} — ${t.title}` : (t.game ?? ''),
    subtitle: t.comp ?? '',
    source: 'vip',
    remoteUrl: `${roster.url}${encodeURIComponent(t.file)}.${ext}`,
    addedAt: now,
  }))
  return { title: `VIP · ${key}`, tracks }
}
