import type { ComponentChildren } from 'preact'
import { useEffect, useRef, useState } from 'preact/hooks'
import { t, tp } from '../i18n'
import type { Playlist } from '../model'
import { Icon } from './icons'

/** Native <dialog>: Esc and the backdrop close it, focus is trapped by the browser. */
export function Dialog({ title, onClose, children, actions, wide }: {
  title: string
  onClose: () => void
  children: ComponentChildren
  actions?: ComponentChildren
  wide?: boolean
}) {
  const ref = useRef<HTMLDialogElement>(null)
  useEffect(() => {
    const d = ref.current
    if (d && !d.open) d.showModal()
  }, [])
  return (
    <dialog ref={ref} class={wide ? 'wide' : undefined} onClose={onClose} onClick={(e) => isBackdropClick(e, ref.current) && onClose()}>
      <h2>{title}</h2>
      <div class="dialog-body">{children}</div>
      <div class="dialog-actions">{actions ?? <button type="button" class="text" onClick={onClose}>{t('action_close')}</button>}</div>
    </dialog>
  )
}

/**
 * A click on the backdrop targets the <dialog> itself, but so does a click on its own padding. Only a click
 * outside the dialog's box is a backdrop click. (Keyboard "clicks" have no coordinates: clientX/Y are 0.)
 */
function isBackdropClick(e: MouseEvent, d: HTMLDialogElement | null): boolean {
  if (!d || e.target !== d || (e.clientX === 0 && e.clientY === 0)) return false
  const r = d.getBoundingClientRect()
  return e.clientX < r.left || e.clientX > r.right || e.clientY < r.top || e.clientY > r.bottom
}

export function NameDialog({ title, initial, onDone, onClose }: { title: string; initial: string; onDone: (name: string) => void; onClose: () => void }) {
  const [name, setName] = useState(initial)
  const submit = () => { onDone(name.trim()); onClose() }
  return (
    <Dialog title={title} onClose={onClose} actions={<>
      <button type="button" class="text" onClick={onClose}>{t('action_cancel')}</button>
      <button type="button" class="text" onClick={submit}>{t('action_ok')}</button>
    </>}>
      <input class="field" value={name} autoFocus onInput={(e) => setName(e.currentTarget.value)} onKeyDown={(e) => e.key === 'Enter' && submit()} />
    </Dialog>
  )
}

export function ConfirmDialog({ title, body, confirm, onConfirm, onClose }: { title: string; body: string; confirm: string; onConfirm: () => void; onClose: () => void }) {
  return (
    <Dialog title={title} onClose={onClose} actions={<>
      <button type="button" class="text" onClick={onClose}>{t('action_cancel')}</button>
      <button type="button" class="text danger" onClick={() => { onConfirm(); onClose() }}>{confirm}</button>
    </>}>
      <p>{body}</p>
    </Dialog>
  )
}

export function AddToPlaylistDialog({ playlists, count, onPick, onNew, onClose }: {
  playlists: Playlist[]
  count: number
  onPick: (p: Playlist) => void
  onNew: (name: string) => void
  onClose: () => void
}) {
  const [name, setName] = useState('')
  return (
    <Dialog title={tp('add_to_playlist_title', count)} onClose={onClose}>
      <ul class="pick-list">
        {playlists.map((p) => (
          <li key={p.id}><button type="button" onClick={() => { onPick(p); onClose() }}>{p.name} <span class="muted">{tp('track_count', p.trackIds.length)}</span></button></li>
        ))}
      </ul>
      <div class="row">
        <input class="field" placeholder={t('playlist_new_name_label')} value={name} onInput={(e) => setName(e.currentTarget.value)} />
        <button type="button" class="tonal" onClick={() => { onNew(name.trim()); onClose() }}><Icon name="add" size={18} /> {t('action_create')}</button>
      </div>
    </Dialog>
  )
}

/** Popup menu anchored to a "more" button. */
export function Menu({ items, label }: { items: { label: string; onSelect: () => void; danger?: boolean }[]; label: string }) {
  const [open, setOpen] = useState(false)
  const ref = useRef<HTMLDivElement>(null)
  useEffect(() => {
    if (!open) return
    const close = (e: Event) => !ref.current?.contains(e.target as Node) && setOpen(false)
    const esc = (e: KeyboardEvent) => e.key === 'Escape' && setOpen(false)
    document.addEventListener('pointerdown', close)
    document.addEventListener('keydown', esc)
    return () => { document.removeEventListener('pointerdown', close); document.removeEventListener('keydown', esc) }
  }, [open])
  return (
    <div class="menu" ref={ref}>
      <button type="button" class="icon-btn" aria-label={label} title={label} aria-expanded={open} onClick={(e) => { e.stopPropagation(); setOpen(!open) }}>
        <Icon name="more" />
      </button>
      {open && (
        <ul class="menu-list" role="menu">
          {items.map((it) => (
            <li key={it.label}><button type="button" role="menuitem" class={it.danger ? 'danger' : undefined} onClick={(e) => { e.stopPropagation(); setOpen(false); it.onSelect() }}>{it.label}</button></li>
          ))}
        </ul>
      )}
    </div>
  )
}
