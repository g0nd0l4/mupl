/** Ported from the Android app's catalog/Keywords.kt; keep the two in step. */

/** One thread in a 4chan catalog. subject/teaser are plain text (HTML removed). */
export interface CatalogThread {
  board: string
  no: number
  subject: string
  teaser: string
  /** Files in the thread, OP excluded; on /wsg/ mostly webm/mp4. */
  images: number
  replies: number
  thumbnailUrl: string | null
  lastModified: number
}

export const searchText = (t: CatalogThread) => `${t.subject} ${t.teaser}`.toLowerCase()
export const threadTitle = (t: CatalogThread) => t.subject || t.teaser.slice(0, 60) || `#${t.no}`

export interface Keyword {
  id: string
  label: string
  pattern: RegExp
  custom: boolean
}

export interface KeywordHit {
  keyword: Keyword
  threads: CatalogThread[]
}

const kw = (id: string, label: string, pattern: string): Keyword => ({ id, label, pattern: new RegExp(pattern, 'i'), custom: false })

/**
 * Music keywords, matched against the subject and the first post.
 * Patterns with known false positives (\blive\b → "Fishtank Live", \bhouse\b → "Home - House") are left out.
 */
export const defaultKeywords: Keyword[] = [
  kw('soundtrack', 'soundtrack', String.raw`soundtrack|\bost\b|\bbgm\b|\bscore\b`),
  kw('feels', 'feels', String.raw`feels`),
  kw('gondola', 'gondola', String.raw`gondola|\bdola\b`),
  kw('ygyl', 'YGYL', String.raw`\bygyl\b|you groove`),
  kw('vgm', 'VGM', String.raw`\bvgm\b|video ?game music|game music|chiptune`),
  kw('music', 'music', String.raw`music|\bsongs?\b|\btunes\b|playlist|\balbums?\b`),
  kw('synth', 'synth/80s', String.raw`synth|\b80s\b|retrowave|outrun|vaporwave|city ?pop`),
  kw('rock', 'rock/metal', String.raw`\brock\b|metal|\bpunk\b|grunge`),
  kw('electronic', 'electronic', String.raw`industrial|techno|\bedm\b|hyperpop|digicore|breakcore|\bdnb\b|drum ?(and|&|n) ?bass|phonk|trance|dubstep`),
  kw('hiphop', 'hip-hop', String.raw`hip ?hop|\brap\b`),
  kw('anime', 'anime OP/ED', String.raw`anime (soundtrack|op|ed|opening|ending|music|songs?)|\bamv\b|nightcore`),
  kw('comfy', 'comfy/lofi', String.raw`comfy|\bchill|lo-?fi|ambient`),
  kw('sad', 'sad/lonely', String.raw`lonel|\bsad\b|melanchol`),
  kw('dance', 'dance', String.raw`\bdance\b|dancing`),
  kw('jazz', 'jazz/classical', String.raw`jazz|classical|orchestra|\bpiano|\bopera\b`),
  kw('nostalgia', 'nostalgia', String.raw`nostalg|\b(90s|2000s|00s)\b`),
  kw('cover', 'cover/karaoke', String.raw`\bcovers?\b|concert|karaoke`),
]

const escapeRegExp = (s: string) => s.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')

/** A user keyword: literal, case-insensitive substring. */
export function customKeyword(text: string): Keyword {
  const t = text.trim()
  return { id: `custom:${t.toLowerCase()}`, label: t, pattern: new RegExp(escapeRegExp(t), 'i'), custom: true }
}

export const matches = (k: Keyword, t: CatalogThread) => k.pattern.test(searchText(t))

/** More files first, then most recent activity. */
export const sortThreads = (threads: CatalogThread[]) =>
  [...threads].sort((a, b) => b.images - a.images || b.lastModified - a.lastModified)

/** Hits per keyword: empty defaults hidden, custom keywords first, then by match count (stable). */
export function rank(keywords: Keyword[], threads: CatalogThread[]): KeywordHit[] {
  return keywords
    .map((keyword) => ({ keyword, threads: sortThreads(threads.filter((t) => matches(keyword, t))) }))
    .filter((h) => h.threads.length > 0 || h.keyword.custom)
    .sort((a, b) => Number(b.keyword.custom) - Number(a.keyword.custom) || b.threads.length - a.threads.length)
}

/** Threads matching any keyword ("Music picks"). */
export const recommended = (keywords: Keyword[], threads: CatalogThread[]) =>
  sortThreads(threads.filter((t) => keywords.some((k) => matches(k, t))))

export const labelsFor = (keywords: Keyword[], t: CatalogThread) => keywords.filter((k) => matches(k, t)).map((k) => k.label)

export function filterThreads(threads: CatalogThread[], query: string): CatalogThread[] {
  const q = query.trim().toLowerCase()
  return q ? threads.filter((t) => searchText(t).includes(q) || String(t.no) === q) : threads
}
