import { AnimatePresence, motion } from 'framer-motion'
import { ChevronRight, FileText, Folder as FolderIcon, Search } from 'lucide-react'
import { useMemo, useState } from 'react'
import { ago, folderPath, folders, notesUnder, type Folder, type Note } from '../data/mock'
import { FOLDER_TONES, FolderCard } from '../components/FolderCard'

const TONE_ICON: Record<Folder['tone'], string> = { azul: 'text-blue-500', roxo: 'text-violet-500', fosco: 'text-slate-400' }

/** Uma linha da árvore de pastas, com as subpastas recolhíveis. */
function TreeItem({
  folder,
  depth,
  current,
  onPick,
  counts,
}: {
  folder: Folder
  depth: number
  current: string | null
  onPick: (id: string) => void
  counts: Map<string, number>
}) {
  const children = folders.filter((f) => f.parentId === folder.id)
  const [open, setOpen] = useState(depth === 0)
  const active = current === folder.id
  return (
    <li>
      <div
        className={
          'group flex h-9 items-center gap-1.5 rounded-xl pr-2 text-sm transition-colors ' +
          (active ? 'bg-card-2 font-medium text-ink' : 'text-dim hover:bg-card-2/60 hover:text-ink')
        }
        style={{ paddingLeft: 6 + depth * 16 }}
      >
        <button
          aria-label={open ? 'Recolher' : 'Expandir'}
          onClick={() => setOpen((v) => !v)}
          className={'flex h-6 w-6 items-center justify-center rounded-md ' + (children.length ? '' : 'invisible')}
        >
          <motion.span animate={{ rotate: open ? 90 : 0 }} transition={{ type: 'spring', stiffness: 400, damping: 28 }}>
            <ChevronRight size={14} />
          </motion.span>
        </button>
        <button onClick={() => onPick(folder.id)} className="flex min-w-0 flex-1 items-center gap-2 text-left">
          <FolderIcon size={16} className={TONE_ICON[folder.tone]} fill="currentColor" fillOpacity={0.18} />
          <span className="truncate">{folder.name}</span>
        </button>
        <span className="text-xs text-faint">{counts.get(folder.id) ?? 0}</span>
      </div>
      <AnimatePresence initial={false}>
        {open && children.length > 0 && (
          <motion.ul
            initial={{ height: 0, opacity: 0 }}
            animate={{ height: 'auto', opacity: 1 }}
            exit={{ height: 0, opacity: 0 }}
            transition={{ duration: 0.22 }}
            className="overflow-hidden"
          >
            {children.map((c) => (
              <TreeItem key={c.id} folder={c} depth={depth + 1} current={current} onPick={onPick} counts={counts} />
            ))}
          </motion.ul>
        )}
      </AnimatePresence>
    </li>
  )
}

/**
 * Pastas: barra lateral com a árvore aninhada e, ao lado, a grade de pastas de vidro (que se
 * abrem em leque) e os arquivos da pasta atual.
 */
export function FoldersScreen({ notes, onOpenNote }: { notes: Note[]; onOpenNote: (n: Note) => void }) {
  const [current, setCurrent] = useState<string | null>(null)
  const [query, setQuery] = useState('')
  const counts = useMemo(() => new Map(folders.map((f) => [f.id, notesUnder(f.id, notes).length])), [notes])
  const subfolders = folders.filter((f) => f.parentId === current)
  const files = notes
    .filter((n) => (current ? n.folderId === current : false) && n.title.toLowerCase().includes(query.toLowerCase()))
    .sort((a, b) => a.editedMin - b.editedMin)
  const path = current ? folderPath(current) : []

  return (
    <div className="flex gap-6">
      <aside className="sticky top-24 hidden h-[calc(100vh-11rem)] w-64 shrink-0 flex-col rounded-[22px] border border-line bg-surface p-3 md:flex">
        <div className="mb-2 flex h-9 items-center gap-2 rounded-xl bg-card px-3 text-sm text-dim ring-1 ring-line">
          <Search size={15} />
          <input
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Buscar nas pastas"
            className="w-full bg-transparent text-ink outline-none placeholder:text-faint"
          />
        </div>
        <p className="mt-2 px-2 pb-1 text-[11px] font-medium uppercase tracking-[0.12em] text-faint">Base de conhecimento</p>
        <ul className="no-scrollbar flex-1 overflow-y-auto">
          {folders
            .filter((f) => f.parentId === null)
            .map((f) => (
              <TreeItem key={f.id} folder={f} depth={0} current={current} onPick={setCurrent} counts={counts} />
            ))}
        </ul>
      </aside>

      <section className="min-w-0 flex-1">
        {/* Caminho da pasta atual. */}
        <div className="mb-5 flex flex-wrap items-center gap-1 text-sm">
          <button onClick={() => setCurrent(null)} className={path.length ? 'text-dim hover:text-ink' : 'font-semibold text-ink'}>
            Todas as pastas
          </button>
          {path.map((f, i) => (
            <span key={f.id} className="flex items-center gap-1">
              <ChevronRight size={14} className="text-faint" />
              <button onClick={() => setCurrent(f.id)} className={i === path.length - 1 ? 'font-semibold text-ink' : 'text-dim hover:text-ink'}>
                {f.name}
              </button>
            </span>
          ))}
        </div>

        {/* Atalhos das pastas raiz no celular, onde a barra lateral não cabe. */}
        <div className="no-scrollbar -mx-1 mb-4 flex gap-2 overflow-x-auto px-1 md:hidden">
          {folders
            .filter((f) => f.parentId === null)
            .map((f) => (
              <button
                key={f.id}
                onClick={() => setCurrent(f.id)}
                className={'whitespace-nowrap rounded-full px-3.5 py-1.5 text-sm ring-1 ' + (current === f.id ? 'bg-ink text-bg ring-ink' : 'bg-card text-dim ring-line')}
              >
                {f.name}
              </button>
            ))}
        </div>

        {subfolders.length > 0 && (
          <>
            <h2 className="mb-3 text-lg font-semibold">Pastas</h2>
            <motion.div layout className="grid grid-cols-1 gap-x-6 gap-y-12 pt-20 sm:grid-cols-2 xl:grid-cols-3">
              {subfolders.map((f) => (
                <FolderCard key={f.id} folder={f} notes={notesUnder(f.id, notes)} onOpenNote={onOpenNote} onOpenFolder={(x) => setCurrent(x.id)} />
              ))}
            </motion.div>
          </>
        )}

        {current && (
          <>
            <h2 className="mb-3 mt-10 text-lg font-semibold">Arquivos</h2>
            {files.length === 0 ? (
              <p className="rounded-[22px] border border-dashed border-line p-8 text-center text-sm text-dim">Nenhuma nota aqui ainda.</p>
            ) : (
              <div className="overflow-hidden rounded-[22px] border border-line bg-card">
                <div className="grid grid-cols-[1fr_auto] gap-4 border-b border-line px-5 py-3 text-xs font-medium uppercase tracking-wider text-faint sm:grid-cols-[1fr_120px_120px]">
                  <span>Nome</span>
                  <span className="hidden sm:block">Páginas</span>
                  <span>Editado</span>
                </div>
                {files.map((n) => (
                  <button
                    key={n.id}
                    onClick={() => onOpenNote(n)}
                    className="grid w-full grid-cols-[1fr_auto] items-center gap-4 border-b border-line px-5 py-3 text-left text-sm last:border-0 hover:bg-card-2 sm:grid-cols-[1fr_120px_120px]"
                  >
                    <span className="flex min-w-0 items-center gap-3">
                      <span
                        className="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg"
                        style={{ background: FOLDER_TONES[folders.find((f) => f.id === n.folderId)?.tone ?? 'fosco'].tab + '33' }}
                      >
                        <FileText size={15} className="text-ink" />
                      </span>
                      <span className="truncate">{n.title}</span>
                    </span>
                    <span className="hidden text-dim sm:block">{n.pages}</span>
                    <span className="text-dim">{ago(n.editedMin)}</span>
                  </button>
                ))}
              </div>
            )}
          </>
        )}
      </section>
    </div>
  )
}
