# 4chan API relay

> **Does not work as of 2026-12-11.** Deployed to workers.dev, every request it relayed got 403 (`{}`) from `a.4cdn.org`; the same request from a home connection got 200. 4chan appears to refuse requests from Cloudflare Workers, so this relay is kept for reference only.

Browsers may call `a.4cdn.org` only from `boards.4chan.org` (CORS), so the web app reads catalogs and threads through this Cloudflare Worker.

- Relays only `GET /<board>/catalog.json` and `GET /<board>/thread/<no>.json`; everything else is 404.
- Answers only the origins in `ALLOWED_ORIGINS` (`wrangler.toml`).
- Caches catalogs for 30 s and threads for 10 s, shared by all visitors, to stay within the [4chan API rules](https://github.com/4chan/4chan-API).
- Rate limits: 60 requests per minute per client IP, and 60 requests per minute that reach `a.4cdn.org` (cache misses) across all clients. Over the limit it answers 429. The limits are approximate (counted per Cloudflare location).
- Does not relay media. The app plays files straight from `i.4cdn.org`.

Cloudflare's docs explicitly promise a working Cache API on custom domains; for `*.workers.dev` they only imply it (the `cache.put` notes describe how workers.dev builds cache keys). After deploying, check that the cache works: request the same catalog twice within 30 s and see whether the second response carries a `CF-Cache-Status`/`Age` header, or watch that upstream requests stay near one per TTL in the Worker logs. The Cache API does nothing in the dashboard editor or Playground previews. If it does not hold on workers.dev, attach the Worker to a custom domain.

The rate limit bindings need Wrangler 4.36.0 or later.

## Run and deploy

```powershell
npx wrangler@latest dev        # local, http://localhost:8787
npx wrangler@latest deploy     # to your Cloudflare account
```

Then build the web app against it:

```powershell
$env:VITE_FOURCHAN_API = "https://mupl-4chan-relay.<your-subdomain>.workers.dev"
npm run build
```
