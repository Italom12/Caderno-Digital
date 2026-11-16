import { AnimatePresence, motion } from 'framer-motion'
import { Database, FileArchive, FileAudio, FileText, Image, NotebookPen, RotateCcw, Trash2, type LucideIcon } from 'lucide-react'
import { useMemo, useState } from 'react'
import { AnimatedNumber } from '../components/AnimatedNumber'
import { formatSize, storage, STORAGE_TOTAL, type StorageCategory } from '../data/mock'

const COLS = 32
const ROWS = 6
const CELLS = COLS * ROWS
const ICONS: Record<string, LucideIcon> = { notas: NotebookPen, pdfs: FileText, audios: FileAudio, imagens: Image, cache: Database, lixeira: Trash2 }

/** Um bloco da grade: textura de pontinhos na cor da categoria; ao sumir, solta partículas. */
function Cell({ color, dim, gone, delay }: { color: string; dim: boolean; gone: boolean; delay: number }) {
  return (
    <div className="relative aspect-square">
      <AnimatePresence>
        {!gone && (
          <motion.div
            initial={{ opacity: 0, scale: 0.6 }}
            animate={{ opacity: dim ? 0.22 : 1, scale: 1 }}
            exit={{ opacity: 0, scale: 0.2, y: -6, rotate: 20 }}
            transition={{ duration: 0.35, delay }}
            className="absolute inset-[1px] rounded-[3px]"
            style={{
              backgroundColor: color + '33',
              backgroundImage: `radial-gradient(${color} 0.9px, transparent 1.1px)`,
              backgroundSize: '4px 4px',
              boxShadow: `inset 0 0 0 1px ${color}55`,
            }}
          />
        )}
      </AnimatePresence>
      <AnimatePresence>
        {gone &&
          [0, 1, 2].map((k) => (
            <motion.span
              key={k}
              initial={{ opacity: 1, x: 0, y: 0 }}
              animate={{ opacity: 0, x: (k - 1) * 10 + 4, y: -14 - k * 6 }}
              transition={{ duration: 0.6, delay: delay + 0.05 * k, ease: 'easeOut' }}
              className="absolute left-1/2 top-1/2 h-1 w-1 rounded-[1px]"
              style={{ background: color }}
            />
          ))}
      </AnimatePresence>
    </div>
  )
}

/**
 * Armazenamento: grade de blocos de partículas por categoria, com contador animado. Limpar o
 * cache ou esvaziar a lixeira dissolve os blocos daquela categoria e o total diminui.
 */
export function StorageScreen() {
  const [cleared, setCleared] = useState<Set<string>>(new Set())
  const [hover, setHover] = useState<string | null>(null)
  // Esvaziar a lixeira apaga para sempre: pede um segundo toque para confirmar.
  const [confirming, setConfirming] = useState(false)
  const cats = storage
  const used = cats.filter((c) => !cleared.has(c.id)).reduce((s, c) => s + c.size, 0)

  // Distribui as células proporcionalmente ao tamanho de cada categoria (sobre o total reservado).
  const layout = useMemo(() => {
    const out: (StorageCategory | null)[] = []
    for (const c of cats) {
      const n = Math.round((c.size / STORAGE_TOTAL) * CELLS)
      for (let i = 0; i < n; i++) out.push(c)
    }
    while (out.length < CELLS) out.push(null)
    return out.slice(0, CELLS)
  }, [cats])

  const clear = (kind: 'cache' | 'lixeira') => {
    if (kind === 'lixeira' && !confirming) {
      setConfirming(true)
      return
    }
    setConfirming(false)
    setCleared((s) => new Set(s).add(kind))
  }

  return (
    <div className="space-y-6">
      <div className="rounded-[28px] bg-[#0c0c0e] p-5 text-white ring-1 ring-white/10 sm:p-6">
        <div className="flex flex-wrap items-end justify-between gap-4">
          <div>
            <p className="text-sm text-white/55">Espaço usado pelo Caderno Digital</p>
            <p className="mt-1 text-4xl font-semibold tabular-nums tracking-tight">
              <AnimatedNumber value={used} format={(v) => formatSize(v)} />
              <span className="ml-2 text-lg font-normal text-white/40">de {formatSize(STORAGE_TOTAL)}</span>
            </p>
          </div>
          <button
            onClick={() => setCleared(new Set())}
            className="flex h-10 items-center gap-2 rounded-full px-4 text-sm text-white/70 ring-1 ring-white/15 hover:bg-white/10"
          >
            <RotateCcw size={15} /> Analisar de novo
          </button>
        </div>

        {/* A grade de blocos. */}
        <div className="mt-6 grid gap-[2px]" style={{ gridTemplateColumns: `repeat(${COLS}, minmax(0, 1fr))` }}>
          {layout.map((c, i) => {
            const col = i % COLS
            return c ? (
              <Cell key={i} color={c.color} dim={hover !== null && hover !== c.id} gone={cleared.has(c.id)} delay={(col / COLS) * 0.5 + ((i * 37) % 17) / 110} />
            ) : (
              <div key={i} className="aspect-square rounded-[3px] bg-white/[0.04]" />
            )
          })}
        </div>

        <div className="mt-6 grid gap-2 sm:grid-cols-2 lg:grid-cols-3">
          {cats.map((c) => {
            const Icon = ICONS[c.id] ?? FileArchive
            const off = cleared.has(c.id)
            return (
              <motion.div
                key={c.id}
                onHoverStart={() => setHover(c.id)}
                onHoverEnd={() => setHover(null)}
                animate={{ opacity: off ? 0.45 : 1 }}
                className="flex items-center gap-3 rounded-2xl bg-white/[0.04] p-3 ring-1 ring-white/[0.06]"
              >
                <span className="flex h-9 w-9 items-center justify-center rounded-xl" style={{ background: c.color + '22', color: c.color }}>
                  <Icon size={17} />
                </span>
                <div className="min-w-0 flex-1">
                  <p className="truncate text-sm">{c.label}</p>
                  <p className="text-xs tabular-nums text-white/45">
                    <AnimatedNumber value={off ? 0 : c.size} format={(v) => formatSize(v)} />
                  </p>
                </div>
                {c.clearable && (
                  <motion.button
                    whileTap={{ scale: 0.94 }}
                    disabled={off}
                    onClick={() => clear(c.clearable!)}
                    className={'h-8 rounded-full px-3 text-xs font-semibold disabled:bg-white/10 disabled:text-white/40 ' + (c.clearable === 'lixeira' && confirming ? 'bg-red-500 text-white' : 'bg-white text-black')}
                  >
                    {off ? 'Limpo' : c.clearable === 'cache' ? 'Limpar cache' : confirming ? 'Apagar para sempre?' : 'Esvaziar lixeira'}
                  </motion.button>
                )}
              </motion.div>
            )
          })}
        </div>
        <p className="mt-4 text-xs text-white/40">
          O cache se refaz sozinho quando as miniaturas forem necessárias. Esvaziar a lixeira apaga as notas dela para sempre.
        </p>
      </div>
    </div>
  )
}
