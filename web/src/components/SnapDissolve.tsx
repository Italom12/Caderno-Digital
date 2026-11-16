import { useEffect, useRef, type ReactNode } from 'react'

interface Particle {
  x: number
  y: number
  vx: number
  vy: number
  size: number
  color: string
  /** Momento (ms) em que a partícula se solta, conforme a varredura passa por ela. */
  start: number
  life: number
}

const DURATION = 1100
const SWEEP = 650

/** Cores do cartão: o fundo dele, o texto e um cinza, tiradas do próprio elemento. */
function sampleColors(el: HTMLElement): string[] {
  const cs = getComputedStyle(el)
  const bg = cs.backgroundColor && cs.backgroundColor !== 'rgba(0, 0, 0, 0)' ? cs.backgroundColor : '#e5e5ea'
  const fg = cs.color || '#111'
  return [bg, bg, bg, fg, '#9ca3af', '#c7c7cc']
}

/**
 * Desintegra o conteúdo em partículas, da esquerda para a direita, e então avisa [onDone].
 * Enquanto [active] é falso, só mostra os filhos. Desenha num canvas por cima da página, para
 * as partículas poderem voar para fora do cartão.
 */
export function SnapDissolve({ active, onDone, children, className = '' }: { active: boolean; onDone: () => void; children: ReactNode; className?: string }) {
  const host = useRef<HTMLDivElement>(null)
  const done = useRef(onDone)
  done.current = onDone

  useEffect(() => {
    if (!active || !host.current) return
    const el = host.current
    const card = (el.firstElementChild as HTMLElement | null) ?? el
    const r = el.getBoundingClientRect()
    const reduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches
    if (reduced) {
      done.current()
      return
    }

    const pad = 160
    const canvas = document.createElement('canvas')
    const dpr = Math.min(window.devicePixelRatio || 1, 2)
    canvas.width = (r.width + pad * 2) * dpr
    canvas.height = (r.height + pad * 2) * dpr
    Object.assign(canvas.style, {
      position: 'fixed',
      left: `${r.left - pad}px`,
      top: `${r.top - pad}px`,
      width: `${r.width + pad * 2}px`,
      height: `${r.height + pad * 2}px`,
      pointerEvents: 'none',
      zIndex: '60',
    })
    document.body.appendChild(canvas)
    const ctx = canvas.getContext('2d')!
    ctx.scale(dpr, dpr)

    const colors = sampleColors(card)
    const step = 5
    const parts: Particle[] = []
    for (let y = 0; y < r.height; y += step) {
      for (let x = 0; x < r.width; x += step) {
        if (Math.random() < 0.35) continue
        parts.push({
          x: pad + x,
          y: pad + y,
          vx: 0.6 + Math.random() * 2.2,
          vy: -0.4 - Math.random() * 1.6,
          size: 2 + Math.random() * 3,
          color: colors[(Math.random() * colors.length) | 0],
          start: (x / r.width) * SWEEP + Math.random() * 90,
          life: 420 + Math.random() * 420,
        })
      }
    }

    const t0 = performance.now()
    let raf = 0
    const frame = (now: number) => {
      const t = now - t0
      // O cartão some atrás da varredura.
      const cut = Math.min(100, (t / SWEEP) * 100)
      el.style.clipPath = `inset(0 0 0 ${cut}%)`
      ctx.clearRect(0, 0, canvas.width, canvas.height)
      for (const p of parts) {
        const age = t - p.start
        if (age < 0 || age > p.life) continue
        const k = age / p.life
        const ease = age / 16
        ctx.globalAlpha = 1 - k
        ctx.fillStyle = p.color
        ctx.fillRect(p.x + p.vx * ease + Math.sin(ease / 6) * 2, p.y + p.vy * ease, p.size * (1 - k * 0.5), p.size * (1 - k * 0.5))
      }
      if (t < DURATION) raf = requestAnimationFrame(frame)
      else {
        canvas.remove()
        done.current()
      }
    }
    raf = requestAnimationFrame(frame)
    return () => {
      cancelAnimationFrame(raf)
      canvas.remove()
      el.style.clipPath = ''
    }
  }, [active])

  return (
    <div ref={host} className={className}>
      {children}
    </div>
  )
}
