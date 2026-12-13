import { describe, expect, it } from 'vitest'
import { parseCatalog, parseThread } from './fourchan'
import { htmlToText } from './html'
import { parseM3u, parseXspf } from './playlist'

describe('4chan', () => {
  it('parses thread URLs and shorthands', () => {
    expect(parseThread('https://boards.4chan.org/wsg/thread/123456#p1')).toEqual({ board: 'wsg', no: '123456' })
    expect(parseThread('/wsg/123')).toEqual({ board: 'wsg', no: '123' })
    expect(parseThread('https://boards.4chan.org/WSG/thread/123')).toEqual({ board: 'wsg', no: '123' })
    expect(parseThread('wsg/thread/123')).toEqual({ board: 'wsg', no: '123' })
    expect(parseThread('vip:VIP')).toBeNull()
  })
  it('turns post HTML into text', () => {
    expect(htmlToText('Rock &amp; roll<br>line two <span class="quote">&gt;&gt;123</span>&#039;s')).toBe("Rock & roll\nline two >>123's")
  })
  it('parses a catalog, skipping stickies', () => {
    const pages = [{ threads: [
      { no: 1, sticky: 1, sub: 'Rules' },
      { no: 2, sub: 'Gondola &amp; friends', com: 'a<br>b', images: 5, replies: 7, tim: 99, last_modified: 10 },
    ] }]
    const [t] = parseCatalog('wsg', pages)
    expect(parseCatalog('wsg', pages)).toHaveLength(1)
    expect(t).toMatchObject({ no: 2, subject: 'Gondola & friends', teaser: 'a b', images: 5, thumbnailUrl: 'https://i.4cdn.org/wsg/99s.jpg' })
  })
})

describe('playlists', () => {
  it('reads M3U titles and resolves relative paths', () => {
    const tracks = parseM3u('#EXTM3U\n#EXTINF:-1,Artist - Song\nsong.mp3\nhttps://x.org/b.ogg\n', 'https://host/list/p.m3u')
    expect(tracks.map((t) => [t.title, t.remoteUrl])).toEqual([
      ['Artist - Song', 'https://host/list/song.mp3'],
      ['b.ogg', 'https://x.org/b.ogg'],
    ])
  })
  it('reads XSPF tracks', () => {
    const xml = '<playlist><trackList><track><location>https://a/1.mp3</location><title>One</title><creator>Me</creator></track><track><title>no location</title></track></trackList></playlist>'
    expect(parseXspf(xml).map((t) => [t.title, t.subtitle])).toEqual([['One', 'Me']])
  })
})
