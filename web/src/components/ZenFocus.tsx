import { AnimatePresence, motion } from 'framer-motion'
import { ChevronLeft, ChevronRight, Cloud, CloudMoon, CloudSun, Pause, Play, RotateCcw, Sun, Sunset, X } from 'lucide-react'
import { useEffect, useRef, useState } from 'react'

type Time = 'dia' | 'entardecer' | 'noite'
type Weather = 'limpo' | 'nublado'
const TIMES: Time[] = ['dia', 'entardecer', 'noite']
const TIME_LABEL: Record<Time, string> = { dia: 'Dia ensolarado', entardecer: 'Entardecer', noite: 'Noite' }

/** Multiplica a cor pela luz do horário (tons quentes no entardecer, azuis à noite). */
const LIGHT: Record<Time, [number, number, number]> = { dia: [1, 1, 1], entardecer: [1.05, 0.78, 0.62], noite: [0.32, 0.38, 0.62] }
function lit(hex: string, t: Time, extra = 1): string {
  const n = parseInt(hex.slice(1), 16)
  const [lr, lg, lb] = LIGHT[t]
  const c = (v: number, l: number) => Math.max(0, Math.min(255, Math.round(v * l * extra)))
  return `rgb(${c((n >> 16) & 255, lr)},${c((n >> 8) & 255, lg)},${c(n & 255, lb)})`
}

const W = 208
const H = 156
const OX = W / 2
const OY = 40
const N = 12

/** Mapa do terreno: g = grama, p = caminho, a = água, c = canteiro. */
const MAP = [
  'gggggggggggg',
  'gggggggggggg',
  'ggggpppggggg',
  'gggpgggpgggg',
  'ggpggggpgcgg',
  'ggpggggpgcgg',
  'gggpgggpgggg',
  'ggggppppgggg',
  'ggggggpggaaa',
  'ggggggpgaaaa',
  'gggggggpaaaa',
  'gggggggpaaaa',
]
const TREES: [number, number, number][] = [[1, 1, 3], [2, 8, 4], [0, 5, 3], [10, 1, 4], [9, 4, 3], [4, 10, 3], [1, 10, 4], [6, 0, 3]]

function iso(gx: number, gy: number, gz: number) {
  return { x: OX + (gx - gy) * 8, y: OY + (gx + gy) * 4 - gz * 6 }
}

/** Um cubo isométrico com as três faces sombreadas pela luz do horário. */
function cube(ctx: CanvasRenderingContext2D, gx: number, gy: number, gz: number, h: number, color: string, t: Time) {
  const p = iso(gx, gy, gz + h)
  const top = [[p.x, p.y], [p.x + 8, p.y + 4], [p.x, p.y + 8], [p.x - 8, p.y + 4]]
  const drop = h * 6
  const poly = (pts: number[][], fill: string) => {
    ctx.fillStyle = fill
    ctx.beginPath()
    pts.forEach(([x, y], i) => (i ? ctx.lineTo(x, y) : ctx.moveTo(x, y)))
    ctx.closePath()
    ctx.fill()
  }
  poly([[p.x - 8, p.y + 4], [p.x, p.y + 8], [p.x, p.y + 8 + drop], [p.x - 8, p.y + 4 + drop]], lit(color, t, 0.72))
  poly([[p.x + 8, p.y + 4], [p.x, p.y + 8], [p.x, p.y + 8 + drop], [p.x + 8, p.y + 4 + drop]], lit(color, t, 0.56))
  poly(top, lit(color, t))
}

function drawScene(ctx: CanvasRenderingContext2D, t: Time, weather: Weather, time: number) {
  ctx.clearRect(0, 0, W, H)
  // Céu.
  const sky = ctx.createLinearGradient(0, 0, 0, H)
  const skies: Record<Time, [string, string]> = { dia: ['#8ec5ff', '#dff1ff'], entardecer: ['#5b4b8a', '#ff9e6b'], noite: ['#070b1f', '#1b2350'] }
  sky.addColorStop(0, skies[t][0])
  sky.addColorStop(1, skies[t][1])
  ctx.fillStyle = sky
  ctx.fillRect(0, 0, W, H)
  if (t === 'noite') {
    for (let i = 0; i < 40; i++) {
      // Posições espalhadas (sequência de Weyl), sem formar linhas.
      const x = Math.floor(((i * 0.618034 + 0.13) % 1) * W)
      const y = Math.floor(((i * 0.414214 + 0.37) % 1) * 58)
      ctx.globalAlpha = 0.4 + 0.6 * Math.abs(Math.sin(time / 900 + i))
      ctx.fillStyle = '#fff'
      ctx.fillRect(x, y, 1, 1)
    }
    ctx.globalAlpha = 1
  }
  // Sol ou lua.
  ctx.fillStyle = t === 'noite' ? '#e8eefc' : t === 'entardecer' ? '#ffcf70' : '#fff6b0'
  ctx.fillRect(t === 'entardecer' ? 30 : 166, t === 'entardecer' ? 34 : 14, 10, 10)

  // Terreno: uma camada de terra e a superfície por cima, desenhados de trás para a frente.
  for (let s = 0; s < N * 2 - 1; s++) {
    for (let gx = 0; gx < N; gx++) {
      const gy = s - gx
      if (gy < 0 || gy >= N) continue
      cube(ctx, gx, gy, 0, 2, '#7a5236', t)
      const k = MAP[gy][gx]
      if (k === 'a') {
        const wave = Math.sin(time / 500 + gx + gy) > 0.6 ? '#7cc4f2' : '#4f9fdc'
        cube(ctx, gx, gy, 1.7, 0.3, wave, t)
      } else cube(ctx, gx, gy, 2, 0.5, k === 'p' ? '#c9b38a' : k === 'c' ? '#6b4a2e' : (gx + gy) % 3 ? '#5fae4e' : '#56a346', t)
      if (k === 'c') cube(ctx, gx, gy, 2.5, 0.4, '#e2557a', t)
    }
  }
  // Depois o que fica sobre o chão, de trás para a frente (a casa conta pelo canto da frente, 6+5).
  const objects: [number, () => void][] = [[11, () => house(ctx, t)], ...TREES.map(([x, y, h]): [number, () => void] => [x + y, () => tree(ctx, x, y, h, t)])]
  objects.sort((a, b) => a[0] - b[0]).forEach(([, draw]) => draw())
  // Vagalumes à noite.
  if (t === 'noite') {
    for (let i = 0; i < 14; i++) {
      const x = (i * 37 + Math.sin(time / 1200 + i) * 12 + 400) % W
      const y = 70 + ((i * 23) % 60) + Math.cos(time / 900 + i) * 5
      ctx.globalAlpha = 0.5 + 0.5 * Math.sin(time / 300 + i * 2)
      ctx.fillStyle = '#e6ff7a'
      ctx.fillRect(Math.round(x), Math.round(y), 1, 1)
    }
    ctx.globalAlpha = 1
  }
  // Nuvens.
  if (weather === 'nublado') {
    ctx.fillStyle = t === 'noite' ? 'rgba(120,130,170,0.55)' : 'rgba(255,255,255,0.85)'
    for (let i = 0; i < 4; i++) {
      const x = ((time / 60 + i * 70) % (W + 60)) - 40
      const y = 10 + i * 11
      ctx.fillRect(Math.round(x), y, 28, 5)
      ctx.fillRect(Math.round(x) + 6, y - 3, 14, 3)
    }
  }
}

function tree(ctx: CanvasRenderingContext2D, gx: number, gy: number, h: number, t: Time) {
  cube(ctx, gx, gy, 2.5, 1.2, '#6b4a2e', t)
  for (let z = 0; z < h - 1; z++) cube(ctx, gx, gy, 3.7 + z, 1, z % 2 ? '#2f7d3a' : '#3c8f44', t)
}

function house(ctx: CanvasRenderingContext2D, t: Time) {
  for (let x = 5; x < 7; x++) for (let y = 4; y < 6; y++) cube(ctx, x, y, 2.5, 2.4, '#e8dcc8', t)
  for (let x = 5; x < 7; x++) for (let y = 4; y < 6; y++) cube(ctx, x, y, 4.9, 0.9, '#b73b2e', t)
  cube(ctx, 6, 5, 5.8, 0.7, '#a3342a', t)
  // Janela: acende à noite e no entardecer.
  const p = iso(6.6, 6, 3.6)
  ctx.fillStyle = t === 'dia' ? '#3a5a78' : '#ffd36b'
  ctx.fillRect(Math.round(p.x) - 3, Math.round(p.y), 3, 3)
}

const FOCUS = 25 * 60
const BREAK = 5 * 60

/**
 * Modo foco / ambiente zen: cenário isométrico em pixel art, com painel translúcido para trocar
 * o horário e o clima, e um Pomodoro (25/5).
 */
export function ZenFocus({ onClose }: { onClose: () => void }) {
  const canvas = useRef<HTMLCanvasElement>(null)
  const [time, setTime] = useState<Time>('entardecer')
  const [weather, setWeather] = useState<Weather>('limpo')
  const [phase, setPhase] = useState<'foco' | 'pausa'>('foco')
  const [left, setLeft] = useState(FOCUS)
  const [running, setRunning] = useState(false)

  useEffect(() => {
    const ctx = canvas.current?.getContext('2d')
    if (!ctx) return
    let raf = 0
    const loop = (now: number) => {
      drawScene(ctx, time, weather, now)
      raf = requestAnimationFrame(loop)
    }
    raf = requestAnimationFrame(loop)
    return () => cancelAnimationFrame(raf)
  }, [time, weather])

  useEffect(() => {
    if (!running) return
    const id = setInterval(() => {
      setLeft((s) => {
        if (s > 1) return s - 1
        const next = phase === 'foco' ? 'pausa' : 'foco'
        setPhase(next)
        return next === 'foco' ? FOCUS : BREAK
      })
    }, 1000)
    return () => clearInterval(id)
  }, [running, phase])

  const mm = String(Math.floor(left / 60)).padStart(2, '0')
  const ss = String(left % 60).padStart(2, '0')
  const total = phase === 'foco' ? FOCUS : BREAK
  const shift = (d: number) => setTime(TIMES[(TIMES.indexOf(time) + d + TIMES.length) % TIMES.length])
  const TimeIcon = time === 'dia' ? Sun : time === 'entardecer' ? Sunset : CloudMoon

  return (
    <motion.div initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }} className="fixed inset-0 z-[70] flex items-center justify-center bg-black/80 p-4 backdrop-blur-sm">
      <motion.div
        initial={{ scale: 0.94, y: 20 }}
        animate={{ scale: 1, y: 0 }}
        exit={{ scale: 0.94, y: 20 }}
        transition={{ type: 'spring', stiffness: 260, damping: 26 }}
        className="relative w-full max-w-3xl overflow-hidden rounded-[28px] ring-1 ring-white/10"
      >
        <canvas ref={canvas} width={W} height={H} className="pixelated block aspect-[4/3] w-full" aria-label="Cenário de fazenda em pixel art" />
        <button onClick={onClose} aria-label="Fechar modo foco" className="absolute right-4 top-4 flex h-10 w-10 items-center justify-center rounded-full bg-black/40 text-white backdrop-blur-md hover:bg-black/60">
          <X size={18} />
        </button>

        {/* Painel translúcido de controle. */}
        <div className="absolute inset-x-4 bottom-4 rounded-[22px] bg-white/10 p-4 text-white ring-1 ring-white/20 backdrop-blur-xl sm:inset-x-auto sm:left-1/2 sm:w-[30rem] sm:-translate-x-1/2">
          <div className="flex items-center justify-between">
            <p className="text-sm font-semibold">Um céu que muda</p>
            <p className="text-xs text-white/60">{phase === 'foco' ? 'Foco' : 'Pausa'}</p>
          </div>
          <div className="mt-3 grid grid-cols-2 gap-3">
            <div className="rounded-2xl bg-black/20 p-3 text-center">
              <p className="text-[11px] uppercase tracking-wider text-white/50">Horário</p>
              <AnimatePresence mode="wait">
                <motion.div key={time} initial={{ opacity: 0, y: 6 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -6 }} className="my-2 flex justify-center">
                  <TimeIcon size={26} />
                </motion.div>
              </AnimatePresence>
              <div className="flex items-center justify-between">
                <button onClick={() => shift(-1)} aria-label="Horário anterior" className="rounded-full p-1 hover:bg-white/10"><ChevronLeft size={16} /></button>
                <span className="text-sm font-medium">{TIME_LABEL[time]}</span>
                <button onClick={() => shift(1)} aria-label="Próximo horário" className="rounded-full p-1 hover:bg-white/10"><ChevronRight size={16} /></button>
              </div>
            </div>
            <div className="rounded-2xl bg-black/20 p-3 text-center">
              <p className="text-[11px] uppercase tracking-wider text-white/50">Clima</p>
              <div className="my-2 flex justify-center">{weather === 'limpo' ? <CloudSun size={26} /> : <Cloud size={26} />}</div>
              <button onClick={() => setWeather(weather === 'limpo' ? 'nublado' : 'limpo')} className="w-full rounded-full py-1 text-sm font-medium hover:bg-white/10">
                {weather === 'limpo' ? 'Céu limpo' : 'Nublado'}
              </button>
            </div>
          </div>
          {/* Pomodoro. */}
          <div className="mt-3 flex items-center gap-3 rounded-2xl bg-black/25 p-3">
            <p className="font-mono text-3xl font-semibold tabular-nums">{mm}:{ss}</p>
            <div className="h-1.5 flex-1 overflow-hidden rounded-full bg-white/15">
              <motion.div className="h-full rounded-full bg-white" animate={{ width: `${(1 - left / total) * 100}%` }} transition={{ ease: 'linear', duration: 0.9 }} />
            </div>
            <motion.button whileTap={{ scale: 0.9 }} onClick={() => setRunning((v) => !v)} aria-label={running ? 'Pausar' : 'Começar'} className="flex h-10 w-10 items-center justify-center rounded-full bg-white text-black">
              {running ? <Pause size={17} /> : <Play size={17} />}
            </motion.button>
            <button
              onClick={() => {
                setRunning(false)
                setPhase('foco')
                setLeft(FOCUS)
              }}
              aria-label="Recomeçar"
              className="flex h-10 w-10 items-center justify-center rounded-full ring-1 ring-white/25 hover:bg-white/10"
            >
              <RotateCcw size={16} />
            </button>
          </div>
        </div>
      </motion.div>
    </motion.div>
  )
}
