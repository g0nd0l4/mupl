# 4chan API relay

Browsers may call `a.4cdn.org` only from `boards.4chan.org` (CORS), so the web app reads catalogs and threads through this Cloudflare Worker.

- Relays only `GET /<board>/catalog.json` and `GET /<board>/thread/<no>.json`; everything else is 404.
- Answers only the origins in `ALLOWED_ORIGINS` (`wrangler.toml`).
- Caches catalogs for 30 s and threads for 10 s, shared by all visitors, to stay within the [4chan API rules](https://github.com/4chan/4chan-API).
- Does not relay media. The app plays files straight from `i.4cdn.org`.

## Run and deploy

```powershell
npx wrangler dev        # local, http://localhost:8787
npx wrangler deploy     # to your Cloudflare account
```

Then build the web app against it:

```powershell
$env:VITE_FOURCHAN_API = "https://mupl-4chan-relay.<your-subdomain>.workers.dev"
npm run build
```
