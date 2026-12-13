import type { ComponentChildren } from 'preact'
import { useEffect, useRef } from 'preact/hooks'

/**
 * A horizontally scrolling row (the keyword chips). Touch and trackpads scroll it natively, and so does
 * Shift+wheel; with a mouse the scrollbar is hidden, so it also scrolls by dragging. The plain vertical wheel
 * is left to the page, so scrolling down past the row is not held up. A click that ends a drag is swallowed
 * so releasing over a chip does not select it.
 */
export function ScrollRow({ class: cls, children }: { class: string; children: ComponentChildren }) {
  const ref = useRef<HTMLDivElement>(null)
  useEffect(() => {
    const el = ref.current
    if (!el) return
    let start: { x: number; left: number; id: number } | null = null
    let dragged = false

    const down = (e: PointerEvent) => {
      dragged = false
      if (e.pointerType !== 'mouse' || e.button !== 0) return
      start = { x: e.clientX, left: el.scrollLeft, id: e.pointerId }
    }
    const move = (e: PointerEvent) => {
      if (!start || e.pointerId !== start.id) return
      const dx = e.clientX - start.x
      if (!dragged && Math.abs(dx) < 5) return
      if (!dragged) {
        dragged = true
        el.setPointerCapture(e.pointerId)
        el.classList.add('dragging')
      }
      el.scrollLeft = start.left - dx
    }
    const up = (e: PointerEvent) => {
      if (!start || e.pointerId !== start.id) return
      start = null
      el.classList.remove('dragging')
      if (el.hasPointerCapture(e.pointerId)) el.releasePointerCapture(e.pointerId)
      // The click that ends a drag arrives right after pointerup, in the same task. If none comes
      // (pointercancel, release elsewhere), the flag must not swallow a later keyboard or touch click.
      if (dragged) setTimeout(() => (dragged = false), 0)
    }
    const click = (e: MouseEvent) => {
      if (!dragged) return
      dragged = false
      e.preventDefault()
      e.stopPropagation()
    }

    el.addEventListener('pointerdown', down)
    el.addEventListener('pointermove', move)
    el.addEventListener('pointerup', up)
    el.addEventListener('pointercancel', up)
    el.addEventListener('click', click, true)
    return () => {
      el.removeEventListener('pointerdown', down)
      el.removeEventListener('pointermove', move)
      el.removeEventListener('pointerup', up)
      el.removeEventListener('pointercancel', up)
      el.removeEventListener('click', click, true)
    }
  }, [])
  return <div ref={ref} class={cls}>{children}</div>
}
