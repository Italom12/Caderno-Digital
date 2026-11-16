import { AnimatePresence, motion } from 'framer-motion'
import { Ellipsis, Plus, Share2, Star, X } from 'lucide-react'
import { useState } from 'react'
import type { Folder, Note } from '../data/mock'
import { NoteThumb } from './NoteThumb'

/** Cores das ilustrações dimensionais: fundo da pasta, aba e brilho do vidro. */
export const FOLDER_TONES = {
  azul: { back: 'linear-gradient(160deg,#7fb2ff,#3b6fe0)', tab: '#5d93f5', glow: 'rgba(96,165,250,0.45)' },
  roxo: { back: 'linear-gradient(160deg,#c4a6ff,#7c4ddb)', tab: '#a07af0', glow: 'rgba(167,139,250,0.45)' },
  fosco: { back: 'linear-gradient(160deg,#d9dbe1,#8e939d)', tab: '#b8bcc5', glow: 'rgba(148,163,184,0.4)' },
} as const

const spring = { type: 'spring' as const, stiffness: 300, damping: 24 }

/** Onde cada folha pousa no leque, da esquerda para a direita. */
// x e y em porcentagem do tamanho da própria folha, para valer em qualquer largura de cartão.
const FAN = [
  { x: '-118%', y: '-52%', r: -16 },
  { x: '-40%', y: '-70%', r: -5 },
  { x: '40%', y: '-70%', r: 5 },
  { x: '118%', y: '-52%', r: 16 },
]
/** Com a pasta fechada, as folhas ficam espiando por cima do vidro. */
const REST = [
  { x: '-30%', y: '0%', r: -7 },
  { x: '-10%', y: '-6%', r: -2 },
  { x: '10%', y: '-6%', r: 2 },
  { x: '30%', y: '0%', r: 7 },
]

/**
 * Cartão de pasta em vidro fosco. Ao passar o mouse ou tocar, as miniaturas das notas de
 * dentro se abrem em leque por cima da superfície fosca, e aparecem os controles rápidos e o
 * botão de fechar.
 */
export function FolderCard({
  folder,
  notes,
  onOpenNote,
  onOpenFolder,
}: {
  folder: Folder
  notes: Note[]
  onOpenNote: (n: Note) => void
  onOpenFolder: (f: Folder) => void
}) {
  const [hover, setHover] = useState(false)
  const [pinnedOpen, setPinnedOpen] = useState(false)
  const open = hover || pinnedOpen
  const tone = FOLDER_TONES[folder.tone]
  const sheets = notes.slice(0, 4)

  return (
    <motion.div
      layout
      onHoverStart={() => setHover(true)}
      onHoverEnd={() => setHover(false)}
      className="relative aspect-[1.12] select-none"
      style={{ zIndex: open ? 20 : 1 }}
    >
      {/* Fundo da pasta com a aba: a ilustração dimensional. */}
      <div className="absolute inset-0">
        <div className="absolute left-0 top-0 h-[22%] w-[44%] rounded-t-[18px]" style={{ background: tone.tab }} />
        <div className="absolute inset-x-0 bottom-0 top-[12%] rounded-[22px]" style={{ background: tone.back }} />
      </div>

      {/* As folhas: espiando quando fechada, em leque quando aberta. */}
      <div className="absolute inset-x-0 top-[20%] flex justify-center">
        {sheets.map((n, i) => {
          const slot = sheets.length === 1 ? 1 : i
          const to = open ? FAN[slot] : REST[slot]
          return (
            <motion.button
              key={n.id}
              onClick={(e) => {
                e.stopPropagation()
                if (open) onOpenNote(n)
                else setPinnedOpen(true)
              }}
              aria-label={`Abrir ${n.title}`}
              className="absolute aspect-[3/4] w-[34%] origin-bottom overflow-hidden rounded-xl bg-white shadow-[0_8px_24px_rgba(0,0,0,0.22)] ring-1 ring-black/5"
              animate={{ x: to.x, y: to.y, rotate: to.r, scale: open ? 1 : 0.9 }}
              whileHover={open ? { scale: 1.08 } : undefined}
              transition={{ ...spring, delay: open ? i * 0.035 : 0 }}
              style={{ zIndex: i }}
            >
              <NoteThumb note={n} className="h-full w-full" />
            </motion.button>
          )
        })}
      </div>

      {/* O vidro fosco da frente. */}
      <motion.div
        onClick={() => setPinnedOpen((v) => !v)}
        className="absolute inset-x-0 bottom-0 z-10 h-[58%] cursor-pointer overflow-hidden rounded-[22px] border border-glass-line bg-glass backdrop-blur-xl"
        animate={{ boxShadow: open ? `0 18px 50px ${tone.glow}` : '0 8px 24px rgba(0,0,0,0.12)' }}
        transition={{ duration: 0.3 }}
      >
        <div className="pointer-events-none absolute inset-x-0 top-0 h-10 bg-gradient-to-b from-white/35 to-transparent dark:from-white/10" />
        <div className="absolute inset-x-4 bottom-3.5 flex items-end justify-between gap-2">
          <div className="min-w-0">
            <p className="truncate text-[15px] font-semibold text-ink">{folder.name}</p>
            <p className="text-xs text-dim">
              {notes.length} {notes.length === 1 ? 'nota' : 'notas'}
            </p>
          </div>
          <AnimatePresence mode="wait" initial={false}>
            {open ? (
              <motion.div
                key="controles"
                initial={{ opacity: 0, scale: 0.8, y: 6 }}
                animate={{ opacity: 1, scale: 1, y: 0 }}
                exit={{ opacity: 0, scale: 0.8, y: 6 }}
                transition={spring}
                className="flex items-center gap-1.5"
                onClick={(e) => e.stopPropagation()}
              >
                <RoundIcon label="Favoritar"><Star size={15} /></RoundIcon>
                <RoundIcon label="Compartilhar"><Share2 size={15} /></RoundIcon>
                <RoundIcon label="Abrir pasta" onClick={() => onOpenFolder(folder)}><Plus size={15} /></RoundIcon>
                <RoundIcon
                  label="Fechar"
                  solid
                  onClick={() => {
                    setPinnedOpen(false)
                    setHover(false)
                  }}
                >
                  <X size={15} />
                </RoundIcon>
              </motion.div>
            ) : (
              <motion.span key="mais" initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }}>
                <RoundIcon label="Mais opções" solid><Ellipsis size={15} /></RoundIcon>
              </motion.span>
            )}
          </AnimatePresence>
        </div>
      </motion.div>
    </motion.div>
  )
}

function RoundIcon({ children, label, solid, onClick }: { children: React.ReactNode; label: string; solid?: boolean; onClick?: () => void }) {
  return (
    <motion.button
      whileTap={{ scale: 0.88 }}
      onClick={onClick}
      aria-label={label}
      title={label}
      className={
        'flex h-8 w-8 items-center justify-center rounded-full transition-colors ' +
        (solid ? 'bg-ink text-bg' : 'bg-white/70 text-ink ring-1 ring-black/5 hover:bg-white dark:bg-white/10 dark:ring-white/10 dark:hover:bg-white/20')
      }
    >
      {children}
    </motion.button>
  )
}
