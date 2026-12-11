import { computed, signal } from '@preact/signals'
import { LOCALES, STRINGS, type Locale, type PluralKey, type StringKey } from './generated/strings'

export { LOCALES, type Locale, type StringKey, type PluralKey }

/** Translatable text returned by non-UI code and resolved when shown (like the Android app's UiText). */
export type UiText =
  | { kind: 'raw'; text: string }
  | { kind: 'res'; key: StringKey; args: Arg[] }
  | { kind: 'plural'; key: PluralKey; count: number; args: Arg[] }
type Arg = string | number | UiText

export const ui = {
  raw: (text: string): UiText => ({ kind: 'raw', text }),
  res: (key: StringKey, ...args: Arg[]): UiText => ({ kind: 'res', key, args }),
  plural: (key: PluralKey, count: number, ...args: Arg[]): UiText => ({ kind: 'plural', key, count, args }),
}

/** Error carrying translatable text. */
export class LocalizedError extends Error {
  constructor(public readonly text: UiText, options?: { cause?: unknown }) {
    super(text.kind === 'raw' ? text.text : text.key, options)
  }
}

export function errorText(e: unknown): UiText {
  if (e instanceof LocalizedError) return e.text
  if (e instanceof Error) return ui.raw(e.message || e.name)
  return ui.raw(String(e))
}

/** 'system' follows the browser's languages. */
export const localeSetting = signal<'system' | Locale>('system')

export function pickLocale(preferred: readonly string[]): Locale {
  for (const p of preferred) {
    const lower = p.toLowerCase()
    const exact = LOCALES.find((l) => l.toLowerCase() === lower)
    if (exact) return exact
    const base = LOCALES.find((l) => l.toLowerCase() === lower.split('-')[0])
    if (base) return base
  }
  return 'en'
}

export const locale = computed<Locale>(() =>
  localeSetting.value === 'system' ? pickLocale(typeof navigator === 'undefined' ? [] : navigator.languages) : localeSetting.value,
)

/** Android format strings: %1$s, %2$d, %s, %d and %%. */
export function format(template: string, args: (string | number)[]): string {
  let next = 0
  return template.replace(/%(?:(\d+)\$)?([sd%])/g, (_, pos: string | undefined, type: string) => {
    if (type === '%') return '%'
    const v = args[pos ? Number(pos) - 1 : next++]
    return v === undefined ? '' : String(v)
  })
}

export function resolve(text: UiText, loc: Locale = locale.value): string {
  if (text.kind === 'raw') return text.text
  const args = text.args.map((a) => (typeof a === 'object' ? resolve(a, loc) : a))
  const pack = STRINGS[loc] ?? STRINGS.en
  if (text.kind === 'res') return format(pack.strings[text.key] ?? STRINGS.en.strings[text.key] ?? text.key, args)
  const forms = pack.plurals[text.key] ?? STRINGS.en.plurals[text.key] ?? {}
  const cat = new Intl.PluralRules(loc).select(text.count) as keyof typeof forms
  const tpl = forms[cat] ?? forms.other ?? text.key
  return format(tpl, args.length ? args : [text.count])
}

/** Reads the current locale, so components re-render when it changes. */
export const t = (key: StringKey, ...args: Arg[]) => resolve(ui.res(key, ...args), locale.value)
export const tp = (key: PluralKey, count: number, ...args: Arg[]) => resolve(ui.plural(key, count, ...(args.length ? args : [count])), locale.value)

/** The language's name in that language (English, 한국어). */
export function displayName(tag: string): string {
  try {
    const name = new Intl.DisplayNames([tag], { type: 'language' }).of(tag) ?? tag
    return name.charAt(0).toLocaleUpperCase(tag) + name.slice(1)
  } catch {
    return tag
  }
}
