import { motion, useMotionValue, useSpring, useTransform } from 'framer-motion'
import { Brain, CircleHelp } from 'lucide-react'
import { useEffect, useRef, useState } from 'react'

export const AI_LEVELS = ['Resumo rápido', 'Resumo', 'Explicar', 'Estudar', 'Análise profunda'] as const
export type AiLevel = (typeof AI_LEVELS)[number]
const RECOMMENDED = 1

/** Faíscas em pixel (roxo e azul) que vivem dentro da parte preenchida da trilha. */
function useSparks(canvas: React.RefObject<HTMLCanvasElement | null>, fill: () => number) {
  useEffect(() => {
    const c = canvas.current
    if (!c) return
    const ctx = c.getContext('2d')!
    const dpr = Math.min(window.devicePixelRatio || 1, 2)
    let raf = 0
    const parts: { x: number; y: number; v: number; life: number; hue: string; s: number }[] = []
    const resize = () => {
      c.width = c.clientWidth * dpr
      c.height = c.clientHeight * dpr
    }
    resize()
    const ro = new ResizeObserver(resize)
    ro.observe(c)
    const tick = () => {
      const w = c.width
      const h = c.height
      const edge = fill() * w
      ctx.clearRect(0, 0, w, h)
      // Mais faíscas quanto mais preenchida a trilha.
      const spawn = 1 + Math.floor(fill() * 5)
      for (let i = 0; i < spawn; i++) {
        parts.push({
          x: Math.random() * Math.max(edge, 1),
          y: Math.random() * h,
          v: (0.3 + Math.random()) * dpr,
          life: 1,
          hue: Math.random() < 0.55 ? '#c084fc' : '#60a5fa',
          s: (Math.random() < 0.7 ? 2 : 3) * dpr,
        })
      }
      for (let i = parts.length - 1; i >= 0; i--) {
        const p = parts[i]
        p.x += p.v
        p.life -= 0.02
        if (p.life <= 0 || p.x > edge) {
          parts.splice(i, 1)
          continue
        }
        ctx.globalAlpha = p.life
        ctx.fillStyle = p.hue
        // Alinha à grade de pixels para o visual "pixelado".
        const g = 2 * dpr
        ctx.fillRect(Math.round(p.x / g) * g, Math.round(p.y / g) * g, p.s, p.s)
      }
      raf = requestAnimationFrame(tick)
    }
    raf = requestAnimationFrame(tick)
    return () => {
      cancelAnimationFrame(raf)
      ro.disconnect()
    }
  }, [canvas, fill])
}

/**
 * Controle do nível de inteligência do assistente: um cérebro brilhante que desliza numa
 * trilha escura; a parte preenchida ganha degradê roxo/azul com faíscas pixeladas.
 */
export function BrainSlider({ value, onChange }: { value: number; onChange: (i: number) => void }) {
  const track = useRef<HTMLDivElement>(null)
  const canvas = useRef<HTMLCanvasElement>(null)
  const steps = AI_LEVELS.length - 1
  const pos = useMotionValue(value / steps)
  const smooth = useSpring(pos, { stiffness: 380, damping: 30 })
  const left = useTransform(smooth, (v) => `${v * 100}%`)
  const [dragging, setDragging] = useState(false)
  const fillRef = useRef(() => smooth.get())
  useSparks(canvas, fillRef.current)

  useEffect(() => {
    if (!dragging) pos.set(value / steps)
  }, [value, steps, pos, dragging])

  const pick = (clientX: number, commit: boolean) => {
    const r = track.current!.getBoundingClientRect()
    const v = Math.min(1, Math.max(0, (clientX - r.left) / r.width))
    if (commit) {
      const i = Math.round(v * steps)
      pos.set(i / steps)
      onChange(i)
    } else pos.set(v)
  }

  return (
    <div className="rounded-[22px] bg-[#111113] p-5 text-white ring-1 ring-white/10">
      <div className="flex items-center justify-between">
        <p className="text-lg text-white/55">
          Nível <span className="ml-1 font-semibold text-white">{AI_LEVELS[value]}</span>
        </p>
        <CircleHelp size={18} className="text-white/40" aria-label="Quanto maior, mais detalhada e mais demorada a resposta" />
      </div>
      <div className="mt-4 flex justify-between text-sm text-white/45">
        <span>Mais rápido</span>
        <span>Mais inteligente</span>
      </div>
      <div
        ref={track}
        role="slider"
        tabIndex={0}
        aria-label="Nível de inteligência do assistente"
        aria-valuemin={0}
        aria-valuemax={steps}
        aria-valuenow={value}
        aria-valuetext={AI_LEVELS[value]}
        onKeyDown={(e) => {
          if (e.key === 'ArrowRight') onChange(Math.min(steps, value + 1))
          if (e.key === 'ArrowLeft') onChange(Math.max(0, value - 1))
        }}
        onPointerDown={(e) => {
          ;(e.target as HTMLElement).setPointerCapture(e.pointerId)
          setDragging(true)
          pick(e.clientX, false)
        }}
        onPointerMove={(e) => dragging && pick(e.clientX, false)}
        onPointerUp={(e) => {
          setDragging(false)
          pick(e.clientX, true)
        }}
        className="relative mt-3 h-11 cursor-pointer touch-none rounded-xl bg-white/[0.06] outline-none focus-visible:ring-2 focus-visible:ring-violet-400"
      >
        <motion.div className="absolute inset-y-0 left-0 overflow-hidden rounded-xl" style={{ width: left }}>
          <div className="absolute inset-0 bg-gradient-to-r from-violet-600/10 via-fuchsia-500/35 to-sky-400/40" />
        </motion.div>
        <canvas ref={canvas} className="pointer-events-none absolute inset-0 h-full w-full rounded-xl" />
        {Array.from({ length: steps + 1 }, (_, i) => (
          <span key={i} className="absolute top-1/2 h-1.5 w-1.5 -translate-x-1/2 -translate-y-1/2 rounded-full bg-white/25" style={{ left: `${(i / steps) * 100}%` }} />
        ))}
        <motion.div className="absolute top-1/2 -translate-x-1/2 -translate-y-1/2" style={{ left }}>
          <motion.div
            animate={{ scale: dragging ? 1.18 : 1 }}
            className="flex h-10 w-10 items-center justify-center rounded-full"
            style={{ filter: 'drop-shadow(0 0 10px rgba(236,72,153,0.9)) drop-shadow(0 0 22px rgba(168,85,247,0.7))' }}
          >
            <Brain size={30} className="text-pink-300" fill="#f9a8d4" fillOpacity={0.5} strokeWidth={2.2} />
          </motion.div>
        </motion.div>
      </div>
      <div className="relative mt-2 h-6">
        <span className="absolute -translate-x-1/2 text-sm text-white/45" style={{ left: `${(RECOMMENDED / steps) * 100}%` }}>
          Recomendado
        </span>
      </div>
    </div>
  )
}
