import { render } from 'preact'
import { effect } from '@preact/signals'
import { App } from './app'
import { locale } from './i18n'
import './settings'
import './styles.css'

effect(() => { document.documentElement.lang = locale.value })
render(<App />, document.getElementById('app')!)

// Offline app shell (production only; the dev server serves files directly).
if (import.meta.env.PROD && 'serviceWorker' in navigator) {
  addEventListener('load', () => void navigator.serviceWorker.register('./sw.js'))
}
