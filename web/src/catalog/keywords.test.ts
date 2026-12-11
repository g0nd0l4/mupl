// Same cases as the Android app's KeywordRankerTest.kt, so the two ports stay in step.
import { describe, expect, it } from 'vitest'
import { customKeyword, defaultKeywords, filterThreads, matches, rank, recommended, type CatalogThread } from './keywords'

const thread = (no: number, subject: string, teaser = '', images = 10): CatalogThread =>
  ({ board: 'wsg', no, subject, teaser, images, replies: images, thumbnailUrl: null, lastModified: no })
const kw = (id: string) => defaultKeywords.find((k) => k.id === id)!

const threads = [
  thread(1, 'Anime Soundtrack Thread', 'Previous: >>123', 150),
  thread(2, 'Gondola Thread', 'one sad dola for anon', 125),
  thread(3, '/feels/ Thread', 'old thread hit the reply limit', 116),
  thread(4, '', 'Punk, Rock, Metal, No AI slop. Previous Thread', 23),
  thread(5, '80s & Synth Music', 'post cool synth music', 103),
  thread(6, '/ftl/ - Fishtank Live #65', '', 80),
  thread(7, 'Home - House', '', 40),
  thread(8, 'Cats', '', 125),
  thread(9, '/vgm/ – Video Game Music', '', 60),
  thread(10, '/ygyl/', 'you groove you lose', 90),
]
const nos = (ts: CatalogThread[]) => ts.map((t) => t.no)

describe('keywords', () => {
  it('user-named keywords match the right threads', () => {
    expect(nos(threads.filter((t) => matches(kw('soundtrack'), t)))).toEqual([1])
    expect(nos(threads.filter((t) => matches(kw('gondola'), t)))).toEqual([2])
    expect(nos(threads.filter((t) => matches(kw('feels'), t)))).toEqual([3])
  })
  it('genre written only in the first post is found', () => {
    expect(matches(kw('rock'), threads[3])).toBe(true)
  })
  it('known false positives are not matched', () => {
    for (const k of defaultKeywords) {
      expect(matches(k, threads[5]), `${k.id} matched Fishtank Live`).toBe(false)
      expect(matches(k, threads[6]), `${k.id} matched Home - House`).toBe(false)
    }
  })
  it('recommended excludes non-music threads and sorts by file count', () => {
    expect(nos(recommended(defaultKeywords, threads))).toEqual([1, 2, 3, 5, 10, 9, 4])
  })
  it('rank hides empty default keywords, keeps empty custom ones first', () => {
    const hits = rank([customKeyword('touhou'), ...defaultKeywords], threads)
    expect(hits[0].keyword.id).toBe('custom:touhou')
    expect(hits[0].threads).toHaveLength(0)
    expect(hits.slice(1).every((h) => h.threads.length > 0)).toBe(true)
    const counts = hits.slice(1).map((h) => h.threads.length)
    expect(counts).toEqual([...counts].sort((a, b) => b - a))
    expect(hits.some((h) => h.keyword.id === 'jazz')).toBe(false)
  })
  it('custom keyword is literal and case-insensitive', () => {
    expect(matches(customKeyword('Synth Music'), threads[4])).toBe(true)
    expect(matches(customKeyword('a.b'), thread(99, 'axb'))).toBe(false)
    expect(matches(customKeyword('a.b'), thread(98, 'A.B mix'))).toBe(true)
  })
  it('filter matches text and thread number', () => {
    expect(nos(filterThreads(threads, 'dola'))).toEqual([2])
    expect(nos(filterThreads(threads, '9'))).toContain(9)
    expect(filterThreads(threads, '  ')).toEqual(threads)
  })
})
