import { LocalizedError, ui } from './i18n'
import type { LibraryState, Track } from './model'

/**
 * Backup zip, compatible with the Android app's BackupManager:
 *   library.json          the whole library
 *   playlists/<name>.m3u8  for other players (remote URLs)
 *   audio/<file>          only in phone backups that include audio; the web app ignores these
 * Written uncompressed (STORED); reading also handles DEFLATE, which the Android app writes.
 */

const enc = new TextEncoder()
const dec = new TextDecoder()

const CRC_TABLE = (() => {
  const t = new Uint32Array(256)
  for (let n = 0; n < 256; n++) {
    let c = n
    for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1
    t[n] = c >>> 0
  }
  return t
})()

export function crc32(data: Uint8Array): number {
  let c = 0xffffffff
  for (let i = 0; i < data.length; i++) c = CRC_TABLE[(c ^ data[i]) & 0xff] ^ (c >>> 8)
  return (c ^ 0xffffffff) >>> 0
}

export function zip(entries: { name: string; data: Uint8Array }[]): Uint8Array {
  const parts: Uint8Array[] = []
  const central: Uint8Array[] = []
  let offset = 0
  for (const e of entries) {
    const name = enc.encode(e.name)
    const crc = crc32(e.data)
    const local = new DataView(new ArrayBuffer(30))
    local.setUint32(0, 0x04034b50, true)
    local.setUint16(4, 20, true)
    local.setUint16(6, 0x0800, true) // UTF-8 names
    local.setUint16(8, 0, true) // STORED
    local.setUint32(14, crc, true)
    local.setUint32(18, e.data.length, true)
    local.setUint32(22, e.data.length, true)
    local.setUint16(26, name.length, true)
    parts.push(new Uint8Array(local.buffer), name, e.data)

    const cd = new DataView(new ArrayBuffer(46))
    cd.setUint32(0, 0x02014b50, true)
    cd.setUint16(4, 20, true)
    cd.setUint16(6, 20, true)
    cd.setUint16(8, 0x0800, true)
    cd.setUint32(16, crc, true)
    cd.setUint32(20, e.data.length, true)
    cd.setUint32(24, e.data.length, true)
    cd.setUint16(28, name.length, true)
    cd.setUint32(42, offset, true)
    central.push(new Uint8Array(cd.buffer), name)
    offset += 30 + name.length + e.data.length
  }
  const cdSize = central.reduce((n, p) => n + p.length, 0)
  const end = new DataView(new ArrayBuffer(22))
  end.setUint32(0, 0x06054b50, true)
  end.setUint16(8, entries.length, true)
  end.setUint16(10, entries.length, true)
  end.setUint32(12, cdSize, true)
  end.setUint32(16, offset, true)
  const all = [...parts, ...central, new Uint8Array(end.buffer)]
  const out = new Uint8Array(all.reduce((n, p) => n + p.length, 0))
  let o = 0
  for (const p of all) {
    out.set(p, o)
    o += p.length
  }
  return out
}

/** Reads one entry by name, using the central directory (sizes in local headers may be 0 with data descriptors). */
export async function readZipEntry(buf: Uint8Array, wanted: string): Promise<Uint8Array | null> {
  const v = new DataView(buf.buffer, buf.byteOffset, buf.byteLength)
  let eocd = -1
  for (let i = buf.length - 22; i >= Math.max(0, buf.length - 22 - 0xffff); i--) {
    if (v.getUint32(i, true) === 0x06054b50) { eocd = i; break }
  }
  if (eocd < 0) return null
  const count = v.getUint16(eocd + 10, true)
  let p = v.getUint32(eocd + 16, true)
  for (let n = 0; n < count && p + 46 <= buf.length; n++) {
    if (v.getUint32(p, true) !== 0x02014b50) return null
    const method = v.getUint16(p + 10, true)
    const csize = v.getUint32(p + 20, true)
    const nameLen = v.getUint16(p + 28, true)
    const extraLen = v.getUint16(p + 30, true)
    const commentLen = v.getUint16(p + 32, true)
    const localOffset = v.getUint32(p + 42, true)
    const name = dec.decode(buf.subarray(p + 46, p + 46 + nameLen))
    if (name === wanted) {
      const lNameLen = v.getUint16(localOffset + 26, true)
      const lExtraLen = v.getUint16(localOffset + 28, true)
      const start = localOffset + 30 + lNameLen + lExtraLen
      const data = buf.subarray(start, start + csize)
      if (method === 0) return data
      if (method === 8) return inflateRaw(data)
      return null
    }
    p += 46 + nameLen + extraLen + commentLen
  }
  return null
}

async function inflateRaw(data: Uint8Array): Promise<Uint8Array> {
  const stream = new Blob([data as BlobPart]).stream().pipeThrough(new DecompressionStream('deflate-raw'))
  return new Uint8Array(await new Response(stream).arrayBuffer())
}

const sanitize = (s: string) => s.replace(/[\\/:*?"<>|]/g, '_').slice(0, 80) || 'playlist'

function m3u(tracks: Track[]): string {
  let s = '#EXTM3U\n'
  for (const t of tracks) {
    if (!t.remoteUrl) continue
    s += `#EXTINF:-1,${t.subtitle ? `${t.subtitle} - ${t.title}` : t.title}\n${t.remoteUrl}\n`
  }
  return s
}

export function exportBackup(state: LibraryState): Uint8Array {
  const entries = [{ name: 'library.json', data: enc.encode(JSON.stringify(state, null, 2)) }]
  const byId = new Map(state.tracks.map((t) => [t.id, t]))
  const used = new Set<string>()
  for (const p of state.playlists) {
    let name = sanitize(p.name)
    for (let n = 2; used.has(name); n++) name = `${sanitize(p.name)} (${n})`
    used.add(name)
    entries.push({ name: `playlists/${name}.m3u8`, data: enc.encode(m3u(p.trackIds.flatMap((id) => byId.get(id) ?? []))) })
  }
  return zip(entries)
}

/** Accepts a backup zip from either app, or a bare library.json. */
export async function importBackup(buf: Uint8Array): Promise<LibraryState> {
  let json: Uint8Array | null
  if (buf[0] === 0x50 && buf[1] === 0x4b) {
    json = await readZipEntry(buf, 'library.json')
    if (!json) throw new LocalizedError(ui.res('backup_no_library'))
  } else json = buf
  const s = JSON.parse(dec.decode(json)) as Partial<LibraryState>
  if (!Array.isArray(s.tracks)) throw new LocalizedError(ui.res('backup_no_library'))
  return { version: s.version ?? 1, tracks: s.tracks, playlists: s.playlists ?? [] }
}
