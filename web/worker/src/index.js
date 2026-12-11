// /mupl/ 4chan API relay (Cloudflare Worker).
// Browsers may only call a.4cdn.org from boards.4chan.org (CORS), so the web app reads catalogs and
// threads through this Worker. It relays only those two read-only JSON endpoints, adds CORS for the
// app's origins, and caches responses so that every visitor together stays within the API rules
// (no more than one request per second, the same thread no more often than every 10 s).
// Media is not relayed: the app plays it straight from i.4cdn.org.
// https://github.com/4chan/4chan-API
//
// Two rate limits (Cloudflare Rate Limiting bindings, see wrangler.toml) keep one client, or someone
// cycling through thread numbers to miss the cache, from flooding the relay or 4chan:
//   PER_IP:   requests per client IP, cache hits included
//   UPSTREAM: requests that reach a.4cdn.org (cache misses), all clients together
// The bindings count per Cloudflare location and are approximate, which is enough to cap abuse.

const UPSTREAM = 'https://a.4cdn.org'
const ROUTES = [
  { re: /^\/([a-z0-9]{1,6})\/catalog\.json$/, ttl: 30 },
  { re: /^\/([a-z0-9]{1,6})\/thread\/(\d{1,12})\.json$/, ttl: 10 },
]

export default {
  async fetch(request, env, ctx) {
    const origin = request.headers.get('Origin') ?? ''
    const allowed = (env.ALLOWED_ORIGINS ?? '').split(',').map((s) => s.trim()).filter(Boolean)
    const cors = allowed.includes(origin) ? { 'Access-Control-Allow-Origin': origin, Vary: 'Origin' } : {}

    if (request.method === 'OPTIONS') {
      return new Response(null, { status: 204, headers: { ...cors, 'Access-Control-Allow-Methods': 'GET', 'Access-Control-Max-Age': '86400' } })
    }
    if (request.method !== 'GET') return new Response('Method not allowed', { status: 405, headers: cors })
    if (!cors['Access-Control-Allow-Origin']) return new Response('Origin not allowed', { status: 403 })

    const url = new URL(request.url)
    const route = ROUTES.find((r) => r.re.test(url.pathname))
    if (!route) return new Response('Not found', { status: 404, headers: cors })

    const ip = request.headers.get('CF-Connecting-IP') ?? 'unknown'
    if (!(await allow(env.PER_IP, ip))) return tooMany(cors)

    // Shared cache keyed by path only, so all visitors share one upstream request per TTL.
    const cacheKey = new Request(`https://mupl-relay.internal${url.pathname}`)
    const cache = caches.default
    let res = await cache.match(cacheKey)
    if (!res) {
      if (!(await allow(env.UPSTREAM, 'a.4cdn.org'))) return tooMany(cors)
      const upstream = await fetch(UPSTREAM + url.pathname, { headers: { 'User-Agent': 'mupl-relay (+https://github.com/g0nd0l4/mupl)' } })
      res = new Response(upstream.body, {
        status: upstream.status,
        headers: { 'Content-Type': 'application/json', 'Cache-Control': `public, max-age=${route.ttl}` },
      })
      if (upstream.ok || upstream.status === 404) ctx.waitUntil(cache.put(cacheKey, res.clone()))
    }
    const out = new Response(res.body, res)
    for (const [k, v] of Object.entries(cors)) out.headers.set(k, v)
    return out
  },
}

/** A missing binding (e.g. an older local wrangler) means no limit rather than a broken relay. */
async function allow(limiter, key) {
  if (!limiter) return true
  const { success } = await limiter.limit({ key })
  return success
}

const tooMany = (cors) =>
  new Response('Too many requests', { status: 429, headers: { ...cors, 'Retry-After': '60', 'Content-Type': 'text/plain' } })
