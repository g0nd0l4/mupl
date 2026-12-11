import { defineConfig } from 'vitest/config'
import preact from '@preact/preset-vite'
import { readFileSync } from 'node:fs'

// One version for every platform: the Android app's muplVersion in android/gradle.properties.
const version = /^muplVersion=(\S+)/m.exec(readFileSync('../android/gradle.properties', 'utf8'))?.[1] ?? '0.0.0'

export default defineConfig({
  base: './',
  plugins: [preact()],
  define: { __APP_VERSION__: JSON.stringify(version) },
  server: {
    // The app imports ../LICENSE and the Apache text from android/ (see src/ui/settings.tsx).
    fs: { allow: ['..'] },
    // Development only: the dev server fetches the 4chan API for the page, as the Worker does in production.
    proxy: {
      '/4chan-api': {
        target: 'https://a.4cdn.org',
        changeOrigin: true,
        rewrite: (p) => p.replace(/^\/4chan-api/, ''),
      },
    },
  },
  test: { environment: 'node' },
})
