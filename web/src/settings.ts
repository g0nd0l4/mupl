import { effect, signal } from '@preact/signals'
import { localeSetting, type Locale } from './i18n'
import { load, save } from './storage'

export type ThemeMode = 'system' | 'light' | 'dark'

interface Stored {
  theme: ThemeMode
  locale: 'system' | Locale
  board: string
  keywords: string[]
}

const KEY = 'mupl.settings'
const initial: Stored = { theme: 'system', locale: 'system', board: 'wsg', keywords: [], ...load<Partial<Stored>>(KEY, {}) }

export const theme = signal<ThemeMode>(initial.theme)
export const board = signal(initial.board)
export const customKeywords = signal<string[]>(initial.keywords)
localeSetting.value = initial.locale

effect(() => {
  save(KEY, { theme: theme.value, locale: localeSetting.value, board: board.value, keywords: customKeywords.value } satisfies Stored)
})

effect(() => {
  if (typeof document === 'undefined') return
  const root = document.documentElement
  if (theme.value === 'system') root.removeAttribute('data-theme')
  else root.setAttribute('data-theme', theme.value)
})

export function addKeyword(text: string) {
  const t = text.trim().replace(/\n/g, ' ')
  if (!t || customKeywords.value.some((k) => k.toLowerCase() === t.toLowerCase())) return
  customKeywords.value = [...customKeywords.value, t]
}

export const removeKeyword = (text: string) =>
  (customKeywords.value = customKeywords.value.filter((k) => k.toLowerCase() !== text.toLowerCase()))
