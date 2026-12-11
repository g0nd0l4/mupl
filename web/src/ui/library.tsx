import { useState } from 'preact/hooks'
import { t, ui } from '../i18n'
import { addToPlaylist, createPlaylist, library, removeTrack } from '../library'
import type { Track } from '../model'
import { play } from '../player'
import { showToast } from '../state'
import { AddToPlaylistDialog, ConfirmDialog } from './dialogs'
import { TrackRow } from './common'

/** Every track that a playlist references or that was added from Browse. The web app streams; nothing is downloaded. */
export function LibraryTab() {
  const tracks = library.value.tracks
  const [addTarget, setAddTarget] = useState<Track[] | null>(null)
  const [deleting, setDeleting] = useState<Track | null>(null)
  return (
    <div class="tab">
      <div class="row gap pad">
        <button type="button" class="filled" disabled={!tracks.length} onClick={() => play(tracks, 0)}>{t('action_play_all_count', tracks.length)}</button>
      </div>
      {!tracks.length && <p class="empty">{t('library_empty')}</p>}
      <ul class="list">
        {tracks.map((tr, i) => (
          <TrackRow key={tr.id} track={tr} onPlay={() => play(tracks, i)} menu={[
            { label: t('action_add_to_playlist'), onSelect: () => setAddTarget([tr]) },
            { label: t('action_delete'), onSelect: () => setDeleting(tr), danger: true },
          ]} />
        ))}
      </ul>
      {addTarget && (
        <AddToPlaylistDialog playlists={library.value.playlists} count={addTarget.length}
          onPick={(p) => { addToPlaylist(p.id, addTarget); showToast(ui.plural('toast_tracks_added', addTarget.length)) }}
          onNew={(name) => { const n = name || t('playlist_new'); createPlaylist(n, addTarget); showToast(ui.res('toast_playlist_created', n, ui.plural('track_count', addTarget.length))) }}
          onClose={() => setAddTarget(null)} />
      )}
      {deleting && (
        <ConfirmDialog title={t('action_delete')} body={t('delete_track_body', deleting.title)} confirm={t('action_delete')}
          onConfirm={() => removeTrack(deleting.id)} onClose={() => setDeleting(null)} />
      )}
    </div>
  )
}
