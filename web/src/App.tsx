import { AnimatePresence, motion } from 'framer-motion'
import { NotebookPen, Search } from 'lucide-react'
import { useState } from 'react'
import { BottomNav, type Tab } from './components/BottomNav'
import { NoteEditor } from './components/NoteEditor'
import { ProModal } from './components/ProModal'
import { ThemeToggle } from './components/ThemeToggle'
import { ZenFocus } from './components/ZenFocus'
import { notes as seed, type Note } from './data/mock'
import { AiScreen } from './screens/AiScreen'
import { FoldersScreen } from './screens/FoldersScreen'
import { NotesScreen } from './screens/NotesScreen'
import { ProfileScreen } from './screens/ProfileScreen'
import { StorageScreen } from './screens/StorageScreen'

const TITLES: Record<Tab, string> = { notas: 'Notas', pastas: 'Pastas', armazenamento: 'Armazenamento', ia: 'IA', perfil: 'Perfil' }
const USER = 'Marina Souza'

/** Ordem das abas, para a transição deslizar para o lado certo. */
const ORDER: Tab[] = ['notas', 'pastas', 'armazenamento', 'ia', 'perfil']

export default function App() {
  const [tab, setTab] = useState<Tab>('notas')
  const [dir, setDir] = useState(1)
  const [notes, setNotes] = useState<Note[]>(seed)
  const [open, setOpen] = useState<Note | null>(null)
  const [zen, setZen] = useState(false)
  const [pro, setPro] = useState(false)

  const go = (t: Tab) => {
    setDir(ORDER.indexOf(t) > ORDER.indexOf(tab) ? 1 : -1)
    setTab(t)
  }
  const newNote = () => {
    const n: Note = { id: `n${Date.now()}`, title: 'Nova nota', excerpt: 'Comece a escrever aqui…', folderId: 'pessoal', kind: 'texto', editedMin: 0, pages: 1, tags: [], paper: '#ffffff', ink: '#0f172a' }
    setNotes((s) => [n, ...s])
    setOpen(n)
  }

  return (
    <div className="min-h-full bg-bg">
      {/* Barra superior translúcida. */}
      <header className="sticky top-0 z-30 border-b border-line/60 bg-bg/75 backdrop-blur-xl">
        <div className="mx-auto flex h-16 max-w-6xl items-center gap-3 px-4 sm:px-6">
          <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-ink text-bg">
            <NotebookPen size={18} />
          </span>
          <div className="mr-auto leading-tight">
            <p className="text-[11px] text-dim">Caderno Digital</p>
            <AnimatePresence mode="wait" initial={false}>
              <motion.p key={tab} initial={{ opacity: 0, y: 6 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -6 }} transition={{ duration: 0.18 }} className="font-semibold">
                {TITLES[tab]}
              </motion.p>
            </AnimatePresence>
          </div>
          <label className="hidden h-10 w-72 items-center gap-2 rounded-full bg-card-2 px-4 text-sm text-dim ring-1 ring-line focus-within:ring-ink/30 sm:flex">
            <Search size={16} />
            <input placeholder="Buscar notas, PDFs e escrita à mão" className="w-full bg-transparent text-ink outline-none placeholder:text-faint" />
          </label>
          <ThemeToggle />
        </div>
      </header>

      <main className="mx-auto max-w-6xl px-4 pb-32 pt-6 sm:px-6">
        <AnimatePresence mode="wait" custom={dir} initial={false}>
          <motion.div
            key={tab}
            custom={dir}
            initial={{ opacity: 0, x: dir * 28, filter: 'blur(4px)' }}
            animate={{ opacity: 1, x: 0, filter: 'blur(0px)' }}
            exit={{ opacity: 0, x: dir * -28, filter: 'blur(4px)' }}
            transition={{ type: 'spring', stiffness: 320, damping: 32 }}
          >
            {tab === 'notas' && (
              <NotesScreen notes={notes} onOpen={setOpen} onDelete={(id) => setNotes((s) => s.filter((n) => n.id !== id))} onNew={newNote} onFocus={() => setZen(true)} />
            )}
            {tab === 'pastas' && <FoldersScreen notes={notes} onOpenNote={setOpen} />}
            {tab === 'armazenamento' && <StorageScreen />}
            {tab === 'ia' && <AiScreen notes={notes} />}
            {tab === 'perfil' && <ProfileScreen name={USER} onPro={() => setPro(true)} onFocus={() => setZen(true)} />}
          </motion.div>
        </AnimatePresence>
      </main>

      <BottomNav tab={tab} onTab={go} />

      <AnimatePresence>{open && <NoteEditor key={open.id} note={open} onClose={() => setOpen(null)} />}</AnimatePresence>
      <AnimatePresence>{zen && <ZenFocus onClose={() => setZen(false)} />}</AnimatePresence>
      <AnimatePresence>{pro && <ProModal name={USER} onClose={() => setPro(false)} />}</AnimatePresence>
    </div>
  )
}
