/** localStorage that never throws: private windows and blocked storage fall back to memory. */
const memory = new Map<string, string>()

export function load<T>(key: string, fallback: T): T {
  try {
    const raw = localStorage.getItem(key)
    if (raw != null) return JSON.parse(raw) as T
  } catch { /* fall through */ }
  const m = memory.get(key)
  return m != null ? (JSON.parse(m) as T) : fallback
}

export function save(key: string, value: unknown): void {
  const raw = JSON.stringify(value)
  memory.set(key, raw)
  try { localStorage.setItem(key, raw) } catch { /* memory only */ }
}
