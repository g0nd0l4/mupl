import { useState } from 'preact/hooks'
import { playAll, playFrom } from '../state'
import { t, tp } from '../i18n'
import { createPlaylist, deletePlaylist, library, moveInPlaylist, removeFromPlaylist, renamePlaylist } from '../library'
import type { Playlist, Track } from '../model'
import { ConfirmDialog, Menu, NameDialog } from './dialogs'
import { TrackRow } from './common'
import { Icon } from './icons'

export function PlaylistsTab() {
  const [openId, setOpenId] = useState<string | null>(null)
  const [creating, setCreating] = useState(false)
  const lib = library.value
  const open = lib.playlists.find((p) => p.id === openId)
  if (open) return <PlaylistDetail playlist={open} onBack={() => setOpenId(null)} />
  return (
    <div class="tab">
      <div class="row gap pad">
        <button type="button" class="tonal" onClick={() => setCreating(true)}><Icon name="add" size={18} /> {t('playlist_new')}</button>
      </div>
      {!lib.playlists.length && <p class="empty">{t('playlists_empty')}</p>}
      <ul class="list">
        {lib.playlists.map((p) => (
          <li class="track" key={p.id}>
            <button type="button" class="track-main" onClick={() => setOpenId(p.id)}>
              <span class="thumb icon-thumb"><Icon name="playlists" /></span>
              <span class="track-text"><span class="title">{p.name}</span><span class="sub">{tp('track_count', p.trackIds.length)}</span></span>
            </button>
          </li>
        ))}
      </ul>
      {creating && <NameDialog title={t('playlist_new')} initial="" onDone={(n) => createPlaylist(n || t('playlist_new'))} onClose={() => setCreating(false)} />}
    </div>
  )
}

function PlaylistDetail({ playlist, onBack }: { playlist: Playlist; onBack: () => void }) {
  const byId = new Map(library.value.tracks.map((x) => [x.id, x]))
  const tracks = playlist.trackIds.flatMap((id) => byId.get(id) ?? []) as Track[]
  const [renaming, setRenaming] = useState(false)
  const [deleting, setDeleting] = useState(false)
  return (
    <div class="tab">
      <div class="result-head">
        <button type="button" class="text back" onClick={onBack}><Icon name="back" size={18} /> {t('tab_playlists')}</button>
        <div class="row">
          <h2 class="result-title grow">{playlist.name}</h2>
          <Menu label={t('cd_menu')} items={[
            { label: t('action_rename'), onSelect: () => setRenaming(true) },
            { label: t('action_delete_playlist'), onSelect: () => setDeleting(true), danger: true },
          ]} />
        </div>
        <p class="muted small">{tp('track_count', tracks.length)}</p>
        <div class="row gap">
          <button type="button" class="filled" disabled={!tracks.length} onClick={() => playAll(tracks)}>{t('action_play_all')}</button>
        </div>
      </div>
      <ul class="list">
        {tracks.map((tr, i) => (
          <TrackRow key={tr.id} track={tr} onPlay={() => playFrom(tracks, i)} menu={[
            ...(i > 0 ? [{ label: t('action_move_up'), onSelect: () => moveInPlaylist(playlist.id, i, i - 1) }] : []),
            ...(i < tracks.length - 1 ? [{ label: t('action_move_down'), onSelect: () => moveInPlaylist(playlist.id, i, i + 1) }] : []),
            { label: t('action_remove_from_playlist'), onSelect: () => removeFromPlaylist(playlist.id, tr.id), danger: true },
          ]} />
        ))}
      </ul>
      {renaming && <NameDialog title={t('action_rename')} initial={playlist.name} onDone={(n) => n && renamePlaylist(playlist.id, n)} onClose={() => setRenaming(false)} />}
      {deleting && (
        <ConfirmDialog title={t('action_delete_playlist')} body={t('delete_playlist_body', playlist.name)} confirm={t('action_delete')}
          onConfirm={() => { deletePlaylist(playlist.id); onBack() }} onClose={() => setDeleting(false)} />
      )}
    </div>
  )
}
