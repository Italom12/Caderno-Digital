import { AnimatePresence, LayoutGroup, motion } from 'framer-motion'
import { FileAudio, FileText, LayoutGrid, List, PenLine, Pin, Trash2 } from 'lucide-react'
import { useState } from 'react'
import { ago, folders, type Note } from '../data/mock'
import { MetricCards } from '../components/MetricCards'
import { NoteThumb } from '../components/NoteThumb'
import { SnapDissolve } from '../components/SnapDissolve'
import { StatusPanel } from '../components/StatusPanel'

type View = 'grade' | 'lista'

const KIND_ICON = { escrita: PenLine, texto: FileText, pdf: FileText, audio: FileAudio }
const KIND_LABEL = { escrita: 'Escrita à mão', texto: 'Texto', pdf: 'PDF', audio: 'Com áudio' }
const spring = { type: 'spring' as const, stiffness: 380, damping: 34 }

/** Tela Notas: painel de status, métricas e a lista de notas (grade ↔ lista com animação de layout). */
export function NotesScreen({
  notes,
  onOpen,
  onDelete,
  onNew,
  onFocus,
}: {
  notes: Note[]
  onOpen: (n: Note) => void
  onDelete: (id: string) => void
  onNew: () => void
  onFocus: () => void
}) {
  const [view, setView] = useState<View>('grade')
  const [dissolving, setDissolving] = useState<Set<string>>(new Set())
  const sorted = [...notes].sort((a, b) => Number(!!b.pinned) - Number(!!a.pinned) || a.editedMin - b.editedMin)

  const startDelete = (id: string) => setDissolving((s) => new Set(s).add(id))
  const finishDelete = (id: string) => {
    setDissolving((s) => {
      const n = new Set(s)
      n.delete(id)
      return n
    })
    onDelete(id)
  }

  return (
    <div className="space-y-6">
      <StatusPanel noteCount={notes.length} onNew={onNew} onFocus={onFocus} />
      <MetricCards total={notes.length * 3 + 2} writtenPages={34} goalPages={50} />

      <div className="flex items-center justify-between pt-2">
        <div>
          <h2 className="text-xl font-semibold">Notas recentes</h2>
          <p className="text-sm text-dim">{notes.length} notas · ordenadas por edição</p>
        </div>
        {/* Alternar grade/lista: a pílula desliza com mola. */}
        <div className="relative flex rounded-full bg-card-2 p-1 ring-1 ring-line">
          {(['grade', 'lista'] as View[]).map((v) => (
            <button key={v} onClick={() => setView(v)} className="relative flex h-9 items-center gap-1.5 rounded-full px-3.5 text-sm" aria-pressed={view === v}>
              {view === v && <motion.span layoutId="view-pill" transition={spring} className="absolute inset-0 rounded-full bg-card shadow-soft ring-1 ring-line" />}
              <span className={'relative flex items-center gap-1.5 ' + (view === v ? 'text-ink' : 'text-dim')}>
                {v === 'grade' ? <LayoutGrid size={15} /> : <List size={15} />}
                {v === 'grade' ? 'Cartões' : 'Lista'}
              </span>
            </button>
          ))}
        </div>
      </div>

      <LayoutGroup>
        <motion.div layout className={view === 'grade' ? 'grid grid-cols-2 gap-4 sm:grid-cols-3 lg:grid-cols-4' : 'flex flex-col gap-2'}>
          <AnimatePresence mode="popLayout">
            {sorted.map((n) => {
              const Icon = KIND_ICON[n.kind]
              const folder = folders.find((f) => f.id === n.folderId)
              return (
                <motion.div
                  key={n.id}
                  layout
                  initial={{ opacity: 0, scale: 0.96 }}
                  animate={{ opacity: 1, scale: 1 }}
                  exit={{ opacity: 0 }}
                  transition={spring}
                >
                  <SnapDissolve active={dissolving.has(n.id)} onDone={() => finishDelete(n.id)}>
                    <motion.div
                      layout
                      transition={spring}
                      onClick={() => onOpen(n)}
                      whileHover={{ y: -3 }}
                      whileTap={{ scale: 0.98 }}
                      className={
                        'group relative cursor-pointer overflow-hidden border border-line bg-card text-ink shadow-soft ' +
                        (view === 'grade' ? 'rounded-[22px]' : 'flex items-center gap-4 rounded-2xl p-2.5 pr-4')
                      }
                    >
                      <motion.div layout transition={spring} className={view === 'grade' ? 'aspect-[5/4] w-full overflow-hidden border-b border-line' : 'h-14 w-11 shrink-0 overflow-hidden rounded-lg ring-1 ring-line'}>
                        <NoteThumb note={n} className="h-full w-full" />
                      </motion.div>
                      <motion.div layout="position" transition={spring} className={view === 'grade' ? 'p-3.5' : 'min-w-0 flex-1'}>
                        <div className="flex items-center gap-1.5">
                          {n.pinned && <Pin size={13} className="shrink-0 text-dim" />}
                          <p className="truncate text-[15px] font-semibold">{n.title}</p>
                        </div>
                        <p className="mt-0.5 flex items-center gap-1.5 truncate text-xs text-dim">
                          <Icon size={12} /> {KIND_LABEL[n.kind]} · {folder?.name} · {ago(n.editedMin)}
                        </p>
                        {view === 'lista' && <p className="mt-1 truncate text-sm text-dim">{n.excerpt}</p>}
                      </motion.div>
                      <button
                        onClick={(e) => {
                          e.stopPropagation()
                          startDelete(n.id)
                        }}
                        aria-label={`Mover ${n.title} para a lixeira`}
                        title="Mover para a lixeira"
                        className={
                          'flex h-8 w-8 items-center justify-center rounded-full bg-ink text-bg transition-opacity sm:opacity-0 sm:group-hover:opacity-100 sm:focus-visible:opacity-100 ' +
                          (view === 'grade' ? 'absolute right-2.5 top-2.5' : 'shrink-0')
                        }
                      >
                        <Trash2 size={14} />
                      </button>
                    </motion.div>
                  </SnapDissolve>
                </motion.div>
              )
            })}
          </AnimatePresence>
        </motion.div>
      </LayoutGroup>
    </div>
  )
}
