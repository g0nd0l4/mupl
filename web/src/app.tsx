import { useEffect, useState } from 'preact/hooks'
import { resolve as resolveText, t, type StringKey } from './i18n'
import { next, prev, togglePlay } from './player'
import { browse, resolve, toast } from './state'
import { BrowseTab } from './ui/browse'
import { Icon, type IconName } from './ui/icons'
import { LibraryTab } from './ui/library'
import { MiniPlayer } from './ui/player'
import { PlaylistsTab } from './ui/playlists'
import { SettingsScreen } from './ui/settings'

type Tab = 'browse' | 'library' | 'playlists'
const TABS: { id: Tab; label: StringKey; icon: IconName }[] = [
  { id: 'browse', label: 'tab_browse', icon: 'browse' },
  { id: 'library', label: 'tab_library', icon: 'library' },
  { id: 'playlists', label: 'tab_playlists', icon: 'playlists' },
]

export function App() {
  const [tab, setTab] = useState<Tab>('browse')
  const [settings, setSettings] = useState(false)

  // ?q=/wsg/123 (or a thread URL, vip:VIP, a playlist URL) loads it on start, like 4webm's URL trick.
  useEffect(() => {
    const q = new URLSearchParams(location.search).get('q')
    if (q) void resolve(q)
  }, [])
  // Loading something always shows it.
  const loading = browse.value.loading
  useEffect(() => { if (loading) { setTab('browse'); setSettings(false) } }, [loading])

  // Keyboard: space = play/pause, Alt+←/→ = previous/next (ignored while typing).
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      const el = e.target as HTMLElement
      if (el.closest('input, textarea, select, button, dialog')) return
      if (e.key === ' ') { e.preventDefault(); togglePlay() }
      else if (e.altKey && e.key === 'ArrowRight') next()
      else if (e.altKey && e.key === 'ArrowLeft') prev()
    }
    addEventListener('keydown', onKey)
    return () => removeEventListener('keydown', onKey)
  }, [])

  const tabLabel = t(TABS.find((x) => x.id === tab)!.label)
  useEffect(() => { document.title = settings ? `/mupl/ - ${t('settings_title')}` : `/mupl/ - ${tabLabel}` })

  return (
    <div class="app">
      <header class="topbar">
        <h1>/mupl/<span class="muted"> - {settings ? t('settings_title') : tabLabel}</span></h1>
        {!settings && <button type="button" class="icon-btn" aria-label={t('cd_settings')} title={t('cd_settings')} onClick={() => setSettings(true)}><Icon name="settings" /></button>}
      </header>
      <main class="content">
        {settings ? <SettingsScreen onBack={() => setSettings(false)} />
          : tab === 'browse' ? <BrowseTab />
          : tab === 'library' ? <LibraryTab />
          : <PlaylistsTab />}
      </main>
      <MiniPlayer />
      <nav class="tabs">
        {TABS.map((x) => (
          <button type="button" key={x.id} class={tab === x.id && !settings ? 'on' : undefined} aria-current={tab === x.id && !settings ? 'page' : undefined}
            onClick={() => { setTab(x.id); setSettings(false) }}>
            <Icon name={x.icon} />
            <span>{t(x.label)}</span>
          </button>
        ))}
      </nav>
      {toast.value && <div class="toast" role="status">{resolveText(toast.value)}</div>}
    </div>
  )
}
