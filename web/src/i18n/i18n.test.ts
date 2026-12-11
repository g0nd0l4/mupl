import { describe, expect, it } from 'vitest'
import { format, pickLocale, resolve, ui } from '.'

describe('i18n', () => {
  it('formats Android placeholders', () => {
    expect(format('%1$d files · %2$d replies', [3, 4])).toBe('3 files · 4 replies')
    expect(format('Downloading %1$d%%', [50])).toBe('Downloading 50%')
    expect(format('%d tracks', [2])).toBe('2 tracks')
  })
  it('picks plural forms per language', () => {
    expect(resolve(ui.plural('track_count', 1), 'en')).toBe('1 track')
    expect(resolve(ui.plural('track_count', 2), 'en')).toBe('2 tracks')
    expect(resolve(ui.plural('track_count', 1), 'ko')).toBe('1곡')
  })
  it('resolves nested text', () => {
    expect(resolve(ui.res('toast_playlist_created', 'Mix', ui.plural('track_count', 3)), 'en')).toBe('Created playlist "Mix" (3 tracks)')
  })
  it('matches browser languages to bundled ones', () => {
    expect(pickLocale(['ko-KR', 'en'])).toBe('ko')
    expect(pickLocale(['fr-FR'])).toBe('en')
  })
})
