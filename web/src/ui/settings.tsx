import { useRef, useState } from 'preact/hooks'
import mitText from '../../../LICENSE?raw'
import apacheText from '../../../android/app/src/main/res/raw/license_apache_2_0.txt?raw'
import { exportBackup, importBackup } from '../backup'
import { LOCALES, displayName, errorText, localeSetting, t, ui, type Locale } from '../i18n'
import { library, mergeLibrary } from '../library'
import { theme, type ThemeMode } from '../settings'
import { showToast } from '../state'
import { Dialog } from './dialogs'
import { Icon } from './icons'

export const REPO_URL = 'https://github.com/g0nd0l4/mupl'

/** Keep in sync with web/package.json dependencies. */
const OSS = [
  { name: 'Preact', license: 'MIT', url: 'https://github.com/preactjs/preact' },
  { name: 'Preact Signals', license: 'MIT', url: 'https://github.com/preactjs/signals' },
  { name: 'Material Icons', license: 'Apache 2.0', url: 'https://github.com/google/material-design-icons' },
]

type Open = null | 'language' | 'theme' | 'disclaimer' | 'license' | 'oss' | 'apache'

export function SettingsScreen({ onBack }: { onBack: () => void }) {
  const [open, setOpen] = useState<Open>(null)
  const fileInput = useRef<HTMLInputElement>(null)
  const close = () => setOpen(null)
  const themeLabel = (m: ThemeMode) => t(m === 'system' ? 'theme_system' : m === 'light' ? 'theme_light' : 'theme_dark')

  const doExport = () => {
    try {
      const s = library.value
      const blob = new Blob([exportBackup(s) as BlobPart], { type: 'application/zip' })
      const a = document.createElement('a')
      a.href = URL.createObjectURL(blob)
      a.download = `mupl-backup-${new Date().toISOString().slice(0, 10)}.zip`
      a.click()
      setTimeout(() => URL.revokeObjectURL(a.href), 10_000)
      showToast(ui.res('toast_export_done', s.tracks.length, s.playlists.length, 0))
    } catch (e) {
      showToast(ui.res('toast_export_failed', errorText(e)))
    }
  }
  const doImport = async (file: File) => {
    try {
      const incoming = await importBackup(new Uint8Array(await file.arrayBuffer()))
      mergeLibrary(incoming)
      showToast(ui.res('toast_import_done', incoming.tracks.length, incoming.playlists.length, 0))
    } catch (e) {
      showToast(ui.res('toast_import_failed', errorText(e)))
    }
  }

  return (
    <div class="tab settings">
      <div class="row pad">
        <button type="button" class="icon-btn" aria-label={t('cd_back')} title={t('cd_back')} onClick={onBack}><Icon name="back" /></button>
        <h2 class="grow">{t('settings_title')}</h2>
      </div>

      <Item title={t('settings_language')} value={localeSetting.value === 'system' ? t('settings_language_system') : displayName(localeSetting.value)} onClick={() => setOpen('language')} />

      <h3>{t('settings_section_appearance')}</h3>
      <Item title={t('settings_theme')} value={themeLabel(theme.value)} onClick={() => setOpen('theme')} />

      <h3>{t('settings_section_backup')}</h3>
      <p class="muted small pad">{t('export_dialog_body')}</p>
      <Item title={t('menu_export_backup')} onClick={doExport} />
      <Item title={t('menu_import_backup')} onClick={() => fileInput.current?.click()} />
      <input ref={fileInput} type="file" accept=".zip,.json,application/zip,application/json" hidden
        onChange={(e) => { const f = e.currentTarget.files?.[0]; if (f) void doImport(f); e.currentTarget.value = '' }} />

      <h3>{t('settings_section_about')}</h3>
      <Item title={t('settings_version')} value={__APP_VERSION__} />
      <Item title={t('settings_source_code')} value={REPO_URL.replace('https://', '')} href={REPO_URL} />
      <div class="item">
        <div class="item-title">{t('settings_data_sources')}</div>
        <div class="item-value">
          <a href="https://www.4chan.org/" target="_blank" rel="noopener noreferrer">{t('credit_4chan')}</a><br />
          <a href="https://www.vipvgm.net/" target="_blank" rel="noopener noreferrer">{t('credit_vip')}</a>
        </div>
      </div>
      <Item title={t('settings_disclaimer')} onClick={() => setOpen('disclaimer')} />
      <Item title={t('settings_license')} value={t('settings_license_value')} onClick={() => setOpen('license')} />
      <Item title={t('settings_oss_licenses')} value={t('settings_oss_licenses_desc')} onClick={() => setOpen('oss')} />

      {open === 'language' && (
        <Choice title={t('settings_language')} onClose={close}
          options={[['system', t('settings_language_system')], ...LOCALES.map((l) => [l, displayName(l)] as [string, string])]}
          selected={localeSetting.value} onSelect={(v) => (localeSetting.value = v as 'system' | Locale)} />
      )}
      {open === 'theme' && (
        <Choice title={t('settings_theme')} onClose={close}
          options={(['system', 'light', 'dark'] as ThemeMode[]).map((m) => [m, themeLabel(m)])}
          selected={theme.value} onSelect={(v) => (theme.value = v as ThemeMode)} />
      )}
      {open === 'disclaimer' && <Dialog title={t('settings_disclaimer')} onClose={close}><p>{t('disclaimer_text')}</p></Dialog>}
      {open === 'license' && <Dialog title={t('settings_license_value')} onClose={close} wide><pre class="license">{mitText}</pre></Dialog>}
      {open === 'apache' && <Dialog title="Apache License 2.0" onClose={close} wide><pre class="license">{apacheText}</pre></Dialog>}
      {open === 'oss' && (
        <Dialog title={t('settings_oss_licenses')} onClose={close}>
          <ul class="oss">
            {OSS.map((o) => (
              <li key={o.name}><a href={o.url} target="_blank" rel="noopener noreferrer">{o.name}</a> <span class="muted">{o.license}</span></li>
            ))}
          </ul>
          <button type="button" class="text" onClick={() => setOpen('apache')}>Apache License 2.0</button>
        </Dialog>
      )}
    </div>
  )
}

function Item({ title, value, onClick, href }: { title: string; value?: string; onClick?: () => void; href?: string }) {
  const body = <><span class="item-title">{title}</span>{value && <span class="item-value">{value}</span>}</>
  if (href) return <a class="item" href={href} target="_blank" rel="noopener noreferrer">{body}</a>
  if (onClick) return <button type="button" class="item" onClick={onClick}>{body}</button>
  return <div class="item">{body}</div>
}

function Choice({ title, options, selected, onSelect, onClose }: { title: string; options: [string, string][]; selected: string; onSelect: (v: string) => void; onClose: () => void }) {
  return (
    <Dialog title={title} onClose={onClose}>
      <div class="choices" role="radiogroup">
        {options.map(([v, label]) => (
          <label key={v} class="choice">
            <input type="radio" name="choice" checked={v === selected} onChange={() => { onSelect(v); onClose() }} /> {label}
          </label>
        ))}
      </div>
    </Dialog>
  )
}
