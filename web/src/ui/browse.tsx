import { useEffect, useMemo, useState } from 'preact/hooks'
import { customKeyword, defaultKeywords, filterThreads, labelsFor, rank, recommended, sortThreads, threadTitle, type CatalogThread } from '../catalog/keywords'
import { locale, resolve as resolveText, t, tp } from '../i18n'
import { addToPlaylist, createPlaylist, library } from '../library'
import type { Track } from '../model'
import { ROSTERS } from '../sources/vip'
import { addKeyword, board, customKeywords, removeKeyword } from '../settings'
import { ALL, browse, catalog, clearResult, ensureCatalog, loadCatalog, openThread, playAll, playFrom, resolve, setBoard, showToast, snapshotAt } from '../state'
import { ui } from '../i18n'
import { AddToPlaylistDialog, Dialog } from './dialogs'
import { FourChanCredit, Thumb, TrackRow, VipCredit } from './common'
import { Icon, IconButton } from './icons'
import { ScrollRow } from './scrollRow'

export function BrowseTab() {
  const s = browse.value
  const [addTarget, setAddTarget] = useState<Track[] | null>(null)
  const r = s.result

  return (
    <div class="tab">
      <form class="search" onSubmit={(e) => { e.preventDefault(); (document.activeElement as HTMLElement | null)?.blur(); void resolve() }}>
        <input
          class="field" type="search" inputMode="url" autoCapitalize="off" autoCorrect="off" spellcheck={false}
          placeholder={t('browse_input_label')} aria-label={t('browse_input_label')}
          value={s.input} onInput={(e) => (browse.value = { ...browse.value, input: e.currentTarget.value })}
        />
        <button type="submit" class="icon-btn" aria-label={t('cd_load')} title={t('cd_load')}><Icon name="search" /></button>
      </form>
      {s.loading && <div class="progress" />}
      {s.error && <p class="error">{resolveText(s.error)}</p>}

      {!r ? <CatalogPanel /> : (
        <>
          <div class="result-head">
            <button type="button" class="text back" onClick={clearResult}><Icon name="back" size={18} /> {t('browse_back_to_threads')}</button>
            <h2 class="result-title">{r.title}</h2>
            <p class="muted small">{tp('track_count', r.tracks.length)}{r.note ? ` · ${resolveText(r.note)}` : ''}</p>
            {r.tracks.some((x) => x.source === '4chan') && <FourChanCredit />}
            {r.tracks.some((x) => x.source === 'vip') && <VipCredit />}
            <div class="row gap">
              <button type="button" class="filled" disabled={!r.tracks.length} onClick={() => playAll(r.tracks)}>{t('action_play_all')}</button>
              <button type="button" class="outlined" disabled={!r.tracks.length} onClick={() => setAddTarget(r.tracks)}>{t('action_add_to_list')}</button>
            </div>
          </div>
          <ul class="list">
            {r.tracks.map((tr, i) => (
              <TrackRow key={tr.id} track={tr} onPlay={() => playFrom(r.tracks, i)}
                menu={[{ label: t('action_add_to_playlist'), onSelect: () => setAddTarget([tr]) }]} />
            ))}
          </ul>
        </>
      )}

      {addTarget && (
        <AddToPlaylistDialog
          playlists={library.value.playlists} count={addTarget.length}
          onPick={(p) => { addToPlaylist(p.id, addTarget); showToast(ui.plural('toast_tracks_added', addTarget.length)) }}
          onNew={(name) => {
            const finalName = name || t('playlist_new')
            createPlaylist(finalName, addTarget)
            showToast(ui.res('toast_playlist_created', finalName, ui.plural('track_count', addTarget.length)))
          }}
          onClose={() => setAddTarget(null)}
        />
      )}
    </div>
  )
}

/** Board catalog + music keyword chips, ranked by how many threads each matches right now. */
function CatalogPanel() {
  const c = catalog.value
  const custom = customKeywords.value
  useEffect(ensureCatalog, [])
  const keywords = useMemo(() => [...custom.map(customKeyword), ...defaultKeywords], [custom])
  const hits = useMemo(() => rank(keywords, c.threads), [keywords, c.threads])
  const rec = useMemo(() => recommended(keywords, c.threads), [keywords, c.threads])
  const base = c.selected === null ? rec
    : c.selected === ALL ? sortThreads(c.threads)
    : hits.find((h) => h.keyword.id === c.selected)?.threads ?? rec
  const shown = useMemo(() => filterThreads(base, c.query), [base, c.query])
  const [boardEdit, setBoardEdit] = useState(board.value)
  const [kwDialog, setKwDialog] = useState(false)
  const select = (selected: string | null) => (catalog.value = { ...catalog.value, selected })

  return (
    <>
      <div class="row catalog-head">
        <form class="board" onSubmit={(e) => { e.preventDefault(); setBoard(boardEdit) }}>
          <span>/</span>
          <input class="field" value={boardEdit} size={6} aria-label="board"
            onInput={(e) => setBoardEdit(e.currentTarget.value.toLowerCase().replace(/[^a-z0-9]/g, '').slice(0, 6))} />
          <span>/</span>
        </form>
        <div class="grow">
          <div>{tp('catalog_thread_count', c.threads.length)}</div>
          <div class="muted small">{t('catalog_music_picks_count', rec.length)}</div>
          {snapshotAt.value && <div class="muted small">{t('web_snapshot_time', snapshotAt.value.toLocaleString(locale.value, { dateStyle: 'short', timeStyle: 'short' }))}</div>}
          <FourChanCredit />
        </div>
        <IconButton name="refresh" label={t('cd_refresh')} onClick={() => (boardEdit !== board.value ? setBoard(boardEdit) : void loadCatalog(true))} />
      </div>
      <ScrollRow class="chips">
        <button type="button" class={`chip${c.selected === null ? ' on' : ''}`} onClick={() => select(null)}><Icon name="note" size={16} /> {t('chip_music_picks', rec.length)}</button>
        {hits.map((h) => (
          <button type="button" key={h.keyword.id} class={`chip${c.selected === h.keyword.id ? ' on' : ''}`} onClick={() => select(h.keyword.id)}>
            {h.keyword.custom && <Icon name="star" size={16} />} {h.keyword.label} {h.threads.length}
          </button>
        ))}
        <button type="button" class={`chip${c.selected === ALL ? ' on' : ''}`} onClick={() => select(ALL)}>{t('chip_all', c.threads.length)}</button>
        <button type="button" class="chip assist" onClick={() => setKwDialog(true)}><Icon name="add" size={16} /> {t('chip_keyword')}</button>
      </ScrollRow>
      <ScrollRow class="chips">
        {Object.keys(ROSTERS).map((name) => (
          <button type="button" key={name} class="chip assist" onClick={() => void resolve(`vip:${name}`)}>VIP {name}</button>
        ))}
      </ScrollRow>
      <input class="field filter" type="search" placeholder={t('catalog_search_placeholder')} value={c.query}
        onInput={(e) => (catalog.value = { ...catalog.value, query: e.currentTarget.value })} />
      {c.loading && <div class="progress" />}
      {c.error && <p class="error">{resolveText(c.error)}</p>}
      {!c.loading && !c.error && !shown.length && <p class="empty">{t(c.threads.length ? 'catalog_no_match' : 'catalog_load_failed')}</p>}
      <ul class="list">
        {shown.map((th) => <CatalogRow key={th.no} t={th} labels={labelsFor(keywords, th)} />)}
      </ul>
      {kwDialog && <KeywordDialog onClose={() => setKwDialog(false)} />}
    </>
  )
}

function CatalogRow({ t: th, labels }: { t: CatalogThread; labels: string[] }) {
  const tags = labels.length ? '  ·  ' + labels.slice(0, 3).map((l) => `#${l}`).join(' ') : ''
  return (
    <li class="track">
      <button type="button" class="track-main" onClick={() => void openThread(th)}>
        <Thumb src={th.thumbnailUrl} />
        <span class="track-text">
          <span class="title two-lines">{threadTitle(th)}</span>
          {th.subject && th.teaser && <span class="sub">{th.teaser}</span>}
          <span class="stats">{t('catalog_row_stats', th.images, th.replies)}{tags}</span>
        </span>
      </button>
    </li>
  )
}

function KeywordDialog({ onClose }: { onClose: () => void }) {
  const [text, setText] = useState('')
  const add = () => {
    if (!text.trim()) return
    addKeyword(text)
    catalog.value = { ...catalog.value, selected: `custom:${text.trim().toLowerCase()}` }
    setText('')
  }
  return (
    <Dialog title={t('keyword_dialog_title')} onClose={onClose}>
      <p class="muted small">{t('keyword_dialog_hint')}</p>
      <div class="row">
        <input class="field grow" placeholder={t('keyword_dialog_placeholder')} value={text} autoFocus
          onInput={(e) => setText(e.currentTarget.value)} onKeyDown={(e) => e.key === 'Enter' && add()} />
        <button type="button" class="tonal" onClick={add}>{t('action_add')}</button>
      </div>
      <div class="chips wrap">
        {customKeywords.value.map((k) => (
          <span class="chip on" key={k}>{k}
            <button type="button" class="chip-x" aria-label={t('cd_delete_keyword', k)} onClick={() => removeKeyword(k)}><Icon name="close" size={14} /></button>
          </span>
        ))}
      </div>
    </Dialog>
  )
}
