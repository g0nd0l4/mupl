import { deflateRawSync } from 'node:zlib'
import { describe, expect, it } from 'vitest'
import { crc32, exportBackup, importBackup, readZipEntry } from './backup'
import { mergeStates } from './library'
import type { LibraryState } from './model'

const state: LibraryState = {
  version: 1,
  tracks: [{ id: 'vip:a', title: 'Song', subtitle: 'Comp', source: 'vip', remoteUrl: 'https://v/a.m4a', addedAt: 2 }],
  playlists: [{ id: 'p1', name: 'Mix/1', trackIds: ['vip:a'] }],
}

/** A zip laid out like java.util.zip.ZipOutputStream writes it: DEFLATE, data descriptor, zero sizes in the local header. */
function androidStyleZip(name: string, data: Uint8Array): Uint8Array {
  const n = new TextEncoder().encode(name)
  const comp = deflateRawSync(data)
  const crc = crc32(data)
  const local = Buffer.alloc(30); local.writeUInt32LE(0x04034b50, 0); local.writeUInt16LE(20, 4); local.writeUInt16LE(8, 6); local.writeUInt16LE(8, 8); local.writeUInt16LE(n.length, 26)
  const desc = Buffer.alloc(16); desc.writeUInt32LE(0x08074b50, 0); desc.writeUInt32LE(crc, 4); desc.writeUInt32LE(comp.length, 8); desc.writeUInt32LE(data.length, 12)
  const cd = Buffer.alloc(46); cd.writeUInt32LE(0x02014b50, 0); cd.writeUInt16LE(8, 8); cd.writeUInt16LE(8, 10); cd.writeUInt32LE(crc, 16); cd.writeUInt32LE(comp.length, 20); cd.writeUInt32LE(data.length, 24); cd.writeUInt16LE(n.length, 28)
  const cdOffset = 30 + n.length + comp.length + 16
  const end = Buffer.alloc(22); end.writeUInt32LE(0x06054b50, 0); end.writeUInt16LE(1, 8); end.writeUInt16LE(1, 10); end.writeUInt32LE(46 + n.length, 12); end.writeUInt32LE(cdOffset, 16)
  return new Uint8Array(Buffer.concat([local, n, comp, desc, cd, n, end]))
}

describe('backup', () => {
  it('round-trips its own zip', async () => {
    const zip = exportBackup(state)
    expect(await importBackup(zip)).toEqual(state)
    const m3u = new TextDecoder().decode((await readZipEntry(zip, 'playlists/Mix_1.m3u8'))!)
    expect(m3u).toBe('#EXTM3U\n#EXTINF:-1,Comp - Song\nhttps://v/a.m4a\n')
  })
  it('reads an Android backup (DEFLATE + data descriptor)', async () => {
    const zip = androidStyleZip('library.json', new TextEncoder().encode(JSON.stringify(state)))
    expect(await importBackup(zip)).toEqual(state)
  })
  it('accepts a bare library.json and rejects other files', async () => {
    expect((await importBackup(new TextEncoder().encode(JSON.stringify(state)))).tracks).toHaveLength(1)
    await expect(importBackup(new TextEncoder().encode('{}'))).rejects.toThrow()
  })
  it('merge keeps existing entries and joins playlists', () => {
    const merged = mergeStates(state, { version: 1, tracks: [{ ...state.tracks[0], title: 'other' }, { id: 'b', title: 'B', subtitle: '', source: 'url', addedAt: 5 }], playlists: [{ id: 'p1', name: 'x', trackIds: ['b'] }] })
    expect(merged.tracks.map((t) => t.id)).toEqual(['b', 'vip:a'])
    expect(merged.tracks[1].title).toBe('Song')
    expect(merged.playlists[0].trackIds).toEqual(['vip:a', 'b'])
  })
})
