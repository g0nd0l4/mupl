// Cloudflare Worker with a cron trigger that starts the "pages" workflow (.github/workflows/pages.yml), which
// rebuilds the 4chan snapshot and publishes the web app. GitHub's own `schedule` trigger is best effort and
// ran 2 of about 70 expected times in 35 hours (2026-12-11 to 12-13), so the snapshot went stale.
// The Worker only calls the GitHub API; it never contacts 4chan. It has no public URL (workers_dev = false).
//
// Secret: GITHUB_TOKEN, a fine-grained token limited to this repository with "Actions: Read and write".
export default {
  async scheduled(event, env, ctx) {
    ctx.waitUntil(dispatch(env))
  },
}

async function dispatch(env) {
  if (!env.GITHUB_TOKEN) throw new Error('GITHUB_TOKEN secret is not set')
  const url = `https://api.github.com/repos/${env.REPOSITORY}/actions/workflows/${env.WORKFLOW}/dispatches`
  const res = await fetch(url, {
    method: 'POST',
    headers: {
      Authorization: `Bearer ${env.GITHUB_TOKEN}`,
      Accept: 'application/vnd.github+json',
      'X-GitHub-Api-Version': '2022-11-28',
      'User-Agent': 'mupl-snapshot-trigger',
      'Content-Type': 'application/json',
    },
    body: JSON.stringify({ ref: env.REF }),
  })
  // 204 No Content on success. Anything else is logged (visible with `wrangler tail` and in the dashboard).
  if (res.status !== 204) throw new Error(`dispatch failed: HTTP ${res.status} ${(await res.text()).slice(0, 300)}`)
  console.log(`dispatched ${env.WORKFLOW} on ${env.REF}`)
}
