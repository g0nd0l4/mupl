import { LocalizedError, ui } from '../i18n'

export class SourceError extends LocalizedError {}

export async function getText(url: string, init?: RequestInit): Promise<string> {
  let res: Response
  try {
    res = await fetch(url, init)
  } catch (e) {
    // fetch rejects without a status on network and CORS failures.
    throw new SourceError(ui.raw(`${(e as Error).message}: ${url}`), { cause: e })
  }
  if (res.status === 404) throw new SourceError(ui.res('src_not_found', url))
  if (!res.ok) throw new SourceError(ui.res('src_http_error', res.status, url))
  return res.text()
}
