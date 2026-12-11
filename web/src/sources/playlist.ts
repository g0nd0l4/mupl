import { ui } from '../i18n'
import type { ResolvedList, Track } from '../model'
import { SourceError, getText } from './http'
import { htmlToText } from './html'

/** Generic http(s) URL: an M3U/M3U8 or XSPF playlist, or a single audio/video file. */
const MEDIA_EXTS = new Set(['mp3', 'm4a', 'aac', 'ogg', 'opus', 'oga', 'flac', 'wav', 'webm', 'mp4', 'mka'])

export function parseHttpUrl(input: string): URL | null {
  try {
    const u = new URL(input)
    return u.protocol === 'http:' || u.protocol === 'https:' ? u : null
  } catch {
    return null
  }
}

const single = (url: string, title: string, subtitle = ''): Track => ({
  id: `url:${url}`, title, subtitle, source: 'url', remoteUrl: url, addedAt: Date.now(),
})

const lastSegment = (u: URL) => decodeURIComponent(u.pathname.split('/').filter(Boolean).pop() ?? '')

export async function resolveUrl(input: string): Promise<ResolvedList> {
  const url = parseHttpUrl(input)
  if (!url) throw new SourceError(ui.res('src_bad_url'))
  const name = lastSegment(url)
  const ext = name.includes('.') ? name.split('.').pop()!.toLowerCase() : ''
  if (MEDIA_EXTS.has(ext)) return { title: name, tracks: [single(input, name)] }

  const text = await getText(input)
  const head = text.trimStart().slice(0, 512)
  let tracks: Track[]
  if (head.startsWith('#EXTM3U') || ext === 'm3u' || ext === 'm3u8') tracks = parseM3u(text, input)
  else if (head.includes('<playlist')) tracks = parseXspf(text)
  else throw new SourceError(ui.res('src_not_playlist'))
  if (!tracks.length) throw new SourceError(ui.res('src_playlist_empty'))
  return { title: name || url.host, tracks }
}

export function parseM3u(text: string, base: string): Track[] {
  const out: Track[] = []
  let pending: string | null = null
  for (const raw of text.split(/\r?\n/)) {
    const line = raw.trim()
    if (!line) continue
    if (/^#EXTINF/i.test(line)) {
      pending = line.includes(',') ? line.slice(line.indexOf(',') + 1).trim() || null : null
    } else if (!line.startsWith('#')) {
      let abs = line
      try { abs = new URL(line, base).toString() } catch { /* keep as written */ }
      out.push(single(abs, pending ?? abs.split('/').pop() ?? abs))
      pending = null
    }
  }
  return out
}

export function parseXspf(text: string): Track[] {
  const tag = (block: string, name: string) => {
    const m = new RegExp(`<${name}[^>]*>([\\s\\S]*?)</${name}>`, 'i').exec(block)
    return m ? htmlToText(m[1].replace(/^<!\[CDATA\[|\]\]>$/g, '')) : ''
  }
  return [...text.matchAll(/<track\b[^>]*>([\s\S]*?)<\/track>/gi)].flatMap((m) => {
    const loc = tag(m[1], 'location')
    return loc ? [single(loc, tag(m[1], 'title') || loc.split('/').pop() || loc, tag(m[1], 'creator'))] : []
  })
}
