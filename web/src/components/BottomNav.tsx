import { AnimatePresence, motion } from 'framer-motion'
import { FolderOpen, HardDrive, NotebookPen, Sparkles, User, type LucideIcon } from 'lucide-react'

export type Tab = 'notas' | 'pastas' | 'armazenamento' | 'ia' | 'perfil'

const TABS: { id: Tab; label: string; icon: LucideIcon }[] = [
  { id: 'notas', label: 'Notas', icon: NotebookPen },
  { id: 'pastas', label: 'Pastas', icon: FolderOpen },
  { id: 'armazenamento', label: 'Armazenamento', icon: HardDrive },
  { id: 'ia', label: 'IA', icon: Sparkles },
  { id: 'perfil', label: 'Perfil', icon: User },
]

const spring = { type: 'spring' as const, stiffness: 420, damping: 32, mass: 0.9 }

/** Faíscas que estouram em volta do rótulo quando a aba muda. */
function Sparks({ seed }: { seed: string }) {
  const dots = Array.from({ length: 10 }, (_, i) => {
    const a = (i / 10) * Math.PI * 2 + seed.length
    return { x: Math.cos(a) * (38 + (i % 3) * 10), y: Math.sin(a) * (16 + (i % 2) * 8), d: 0.02 * i }
  })
  return (
    <span className="pointer-events-none absolute inset-0">
      {dots.map((p, i) => (
        <motion.span
          key={`${seed}-${i}`}
          className="absolute left-1/2 top-1/2 h-1 w-1 rounded-full bg-sky-200"
          initial={{ x: 0, y: 0, opacity: 0, scale: 0.4 }}
          animate={{ x: p.x, y: p.y, opacity: [0, 1, 0], scale: [0.4, 1, 0.2] }}
          transition={{ duration: 0.7, delay: p.d, ease: 'easeOut' }}
        />
      ))}
    </span>
  )
}

/**
 * Navegação inferior flutuante: uma pílula preta; o ícone ativo se expande num rótulo
 * arredondado azul iluminado, que desliza entre as abas com física de mola.
 */
export function BottomNav({ tab, onTab }: { tab: Tab; onTab: (t: Tab) => void }) {
  return (
    <nav
      aria-label="Navegação principal"
      className="fixed inset-x-0 bottom-4 z-40 flex justify-center px-4 pb-[env(safe-area-inset-bottom)]"
    >
      <motion.div
        initial={{ y: 80, opacity: 0 }}
        animate={{ y: 0, opacity: 1 }}
        transition={{ ...spring, delay: 0.15 }}
        className="flex items-center gap-1 rounded-full bg-black/95 p-1.5 shadow-[0_12px_40px_rgba(0,0,0,0.35)] ring-1 ring-white/10 backdrop-blur-xl"
      >
        {TABS.map(({ id, label, icon: Icon }) => {
          const active = id === tab
          return (
            <button
              key={id}
              onClick={() => onTab(id)}
              aria-current={active ? 'page' : undefined}
              aria-label={label}
              className="relative flex h-12 items-center justify-center rounded-full px-4 outline-none focus-visible:ring-2 focus-visible:ring-sky-400"
            >
              {active && (
                <motion.span
                  layoutId="nav-pill"
                  transition={spring}
                  className="absolute inset-0 rounded-full bg-gradient-to-b from-[#4d8ff8] to-[#2f6fe6] shadow-[0_0_24px_rgba(59,130,246,0.55),inset_0_1px_0_rgba(255,255,255,0.35)]"
                />
              )}
              {active && <Sparks seed={id} />}
              <motion.span layout transition={spring} className="relative z-10 flex items-center gap-2">
                <Icon size={20} strokeWidth={2.2} className={active ? 'text-white' : 'text-white/55'} />
                <AnimatePresence initial={false}>
                  {active && (
                    <motion.span
                      key="label"
                      initial={{ opacity: 0, width: 0 }}
                      animate={{ opacity: 1, width: 'auto' }}
                      exit={{ opacity: 0, width: 0 }}
                      transition={spring}
                      className="overflow-hidden whitespace-nowrap text-[15px] font-semibold text-white"
                    >
                      {label}
                    </motion.span>
                  )}
                </AnimatePresence>
              </motion.span>
            </button>
          )
        })}
      </motion.div>
    </nav>
  )
}
