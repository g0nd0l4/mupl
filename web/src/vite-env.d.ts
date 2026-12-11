/// <reference types="vite/client" />
declare const __APP_VERSION__: string
interface ImportMetaEnv {
  /** Base URL of the 4chan API relay (the Worker in web/worker/). Default: /4chan-api (dev server proxy). */
  readonly VITE_FOURCHAN_API?: string
}
