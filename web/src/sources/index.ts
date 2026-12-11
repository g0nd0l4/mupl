import { ui } from '../i18n'
import type { ResolvedList } from '../model'
import { parseThread, resolveThread } from './fourchan'
import { SourceError } from './http'
import { parseHttpUrl, resolveUrl } from './playlist'
import { isVip, resolveVip } from './vip'

/** Input (URL, shorthand, vip:name) → track list. Specific sources first, generic URLs last. */
export async function resolveInput(input: string): Promise<ResolvedList> {
  const s = input.trim()
  if (parseThread(s)) return resolveThread(s)
  if (isVip(s)) return resolveVip(s)
  if (parseHttpUrl(s)) return resolveUrl(s)
  throw new SourceError(ui.res('src_unsupported_input'))
}
