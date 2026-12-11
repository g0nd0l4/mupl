import type { Track } from '../model'
import { currentId } from '../player'
import { t } from '../i18n'
import { Menu } from './dialogs'

/** 4chan API terms: show that the data comes from 4chan, with a link. */
export const FourChanCredit = () => <a class="credit" href="https://www.4chan.org/" target="_blank" rel="noopener noreferrer">{t('credit_4chan')}</a>
/** VIP has no such terms; credited like vip-html5-player does. */
export const VipCredit = () => <a class="credit" href="https://www.vipvgm.net/" target="_blank" rel="noopener noreferrer">{t('credit_vip')}</a>

export function Thumb({ src }: { src?: string | null }) {
  return src
    ? <img class="thumb" src={src} alt="" loading="lazy" referrerpolicy="no-referrer" onError={(e) => (e.currentTarget.style.visibility = 'hidden')} />
    : <div class="thumb" />
}

export function TrackRow({ track, onPlay, menu }: { track: Track; onPlay: () => void; menu: { label: string; onSelect: () => void; danger?: boolean }[] }) {
  const current = currentId.value === track.id
  return (
    <li class={`track${current ? ' current' : ''}`}>
      <button type="button" class="track-main" onClick={onPlay}>
        <Thumb src={track.thumbnailUrl} />
        <span class="track-text">
          <span class="title">{track.title}</span>
          {track.subtitle && <span class="sub">{track.subtitle}</span>}
        </span>
      </button>
      <Menu label={t('cd_menu')} items={menu} />
    </li>
  )
}
