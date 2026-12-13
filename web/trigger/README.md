# Snapshot trigger

A Cloudflare Worker that starts the `pages` workflow ([`.github/workflows/pages.yml`](../../.github/workflows/pages.yml)) every 30 minutes, at minutes 7 and 37 (UTC). That workflow rebuilds the 4chan snapshot and publishes the web app.

GitHub's own `schedule` trigger is best effort: from 2026-12-11 to 12-13 it fired 2 of about 70 expected runs. The workflow keeps a 3-hourly schedule only as a fallback.

- Only calls the GitHub API (`POST /repos/g0nd0l4/mupl/actions/workflows/pages.yml/dispatches`). It never contacts 4chan.
- No public URL (`workers_dev = false`); it runs only on its cron trigger.
- Failures are logged: `npx wrangler@latest tail mupl-snapshot-trigger`, or the Worker's logs in the Cloudflare dashboard.

## Token
The Worker needs a GitHub token in the secret `GITHUB_TOKEN`:

1. GitHub → Settings → Developer settings → Personal access tokens → Fine-grained tokens → Generate new token.
2. Repository access: **Only select repositories** → `g0nd0l4/mupl`.
3. Permissions → Repository permissions → **Actions: Read and write**. Nothing else.
4. Store it (paste it when asked; it is not echoed):

```powershell
cd web/trigger
npx wrangler@latest secret put GITHUB_TOKEN
```

The token can start and cancel workflow runs in this repository; it cannot change code or settings. When it expires, create a new one and run the command again.

## Deploy

```powershell
cd web/trigger
npx wrangler@latest deploy
```
