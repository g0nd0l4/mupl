/// <reference types="vite/client" />
declare const __APP_VERSION__: string
interface ImportMetaEnv {
  /** Base URL of a live 4chan API relay. Default: /4chan-api (dev server proxy) in development. */
  readonly VITE_FOURCHAN_API?: string
  /** Base URL of a published snapshot (scripts/snapshot.mjs). Default: ./snapshot in production builds without a relay. */
  readonly VITE_FOURCHAN_SNAPSHOT?: string
}
