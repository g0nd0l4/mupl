import { t } from '../i18n'
import { cycleRepeat, muted, next, now, prev, seek, setVolume, toggleMute, toggleShuffle, togglePlay, volume, volumeSupported } from '../player'
import { IconButton } from './icons'

const fmt = (s: number) => `${Math.floor(s / 60)}:${String(Math.floor(s % 60)).padStart(2, '0')}`

export function MiniPlayer() {
  const n = now.value
  if (!n.track) return null
  return (
    <section class="player" aria-label="player">
      <div class="np-title">{n.track.title}</div>
      {n.track.subtitle && <div class="np-sub">{n.track.subtitle}</div>}
      <div class="seek">
        <span class="time">{fmt(n.position)}</span>
        <input type="range" min={0} max={n.duration || 0} step={0.5} value={Math.min(n.position, n.duration || 0)}
          disabled={!n.duration} aria-label="seek" onInput={(e) => seek(Number(e.currentTarget.value))} />
        <span class="time">{n.duration ? fmt(n.duration) : '–:––'}</span>
      </div>
      <div class="controls">
        <IconButton name="shuffle" label={t('cd_shuffle')} active={n.shuffle} onClick={toggleShuffle} />
        <IconButton name="prev" label={t('cd_previous')} onClick={prev} />
        <IconButton name={n.playing ? 'pause' : 'play'} label={t('cd_play_pause')} onClick={togglePlay} size={36} />
        <IconButton name="next" label={t('cd_next')} onClick={next} />
        <IconButton name={n.repeat === 'one' ? 'repeatOne' : 'repeat'} label={t('cd_repeat')} active={n.repeat !== 'off'} onClick={cycleRepeat} />
      </div>
      {volumeSupported && <Volume />}
    </section>
  )
}

/** Hidden on iOS, where only the hardware buttons change the volume (see player.ts). */
function Volume() {
  const off = muted.value || volume.value === 0
  return (
    <div class="volume">
      <IconButton name={off ? 'volumeOff' : 'volume'} label={t(off ? 'player_unmute' : 'player_mute')} onClick={toggleMute} />
      <input type="range" min={0} max={1} step={0.01} value={muted.value ? 0 : volume.value} aria-label={t('player_volume')}
        onInput={(e) => setVolume(Number(e.currentTarget.value))} />
    </div>
  )
}
