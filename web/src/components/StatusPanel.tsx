import { AnimatePresence, motion } from 'framer-motion'
import { CloudCheck, FileUp, PenLine, RefreshCw, Timer } from 'lucide-react'
import { useEffect, useState } from 'react'
import { AnimatedNumber } from './AnimatedNumber'

type Sync = 'sincronizado' | 'sincronizando'

/**
 * Painel de status rápido: superfície escura com um cartão de prata escovado, o estado da
 * sincronização (que pulsa enquanto envia) e as ações principais em par (escura e clara).
 */
export function StatusPanel({ noteCount, onNew, onFocus }: { noteCount: number; onNew: () => void; onFocus: () => void }) {
  const [sync, setSync] = useState<Sync>('sincronizado')
  const [lastMin, setLastMin] = useState(2)

  useEffect(() => {
    if (sync !== 'sincronizando') return
    const t = setTimeout(() => {
      setSync('sincronizado')
      setLastMin(0)
    }, 2200)
    return () => clearTimeout(t)
  }, [sync])

  return (
    <div className="relative overflow-hidden rounded-[28px] bg-[#0c0c0e] p-5 text-white ring-1 ring-white/10 sm:p-6">
      <div className="pointer-events-none absolute -right-24 -top-24 h-64 w-64 rounded-full bg-blue-500/10 blur-3xl" />
      <div className="relative flex flex-col gap-5 lg:flex-row lg:items-center">
        {/* Cartão de prata escovado com o total de notas. */}
        <motion.div
          whileHover={{ rotateX: 4, rotateY: -6 }}
          transition={{ type: 'spring', stiffness: 200, damping: 18 }}
          style={{ transformPerspective: 800 }}
          className="brushed-silver relative h-36 w-full shrink-0 overflow-hidden rounded-2xl p-4 text-black shadow-[0_18px_40px_rgba(0,0,0,0.5)] sm:w-72"
        >
          <div className="absolute inset-0 bg-gradient-to-tr from-transparent via-white/40 to-transparent opacity-60" />
          <p className="relative text-xs font-semibold uppercase tracking-[0.18em] text-black/55">Caderno Digital</p>
          <p className="relative mt-5 text-4xl font-semibold tabular-nums tracking-tight">
            <AnimatedNumber value={noteCount} />
          </p>
          <p className="relative text-sm text-black/60">notas no aparelho</p>
          <span className="absolute bottom-4 right-4 text-xs font-medium tracking-widest text-black/50">•••• 2026</span>
        </motion.div>

        <div className="flex-1">
          <div className="flex items-center gap-3">
            <AnimatePresence mode="wait" initial={false}>
              {sync === 'sincronizado' ? (
                <motion.span key="ok" initial={{ scale: 0.6, opacity: 0 }} animate={{ scale: 1, opacity: 1 }} exit={{ scale: 0.6, opacity: 0 }} className="relative flex h-10 w-10 items-center justify-center rounded-full bg-emerald-400/15 text-emerald-300">
                  <CloudCheck size={20} />
                  <span className="absolute inset-0 animate-ping rounded-full bg-emerald-400/20 [animation-duration:2.4s]" />
                </motion.span>
              ) : (
                <motion.span key="sync" initial={{ scale: 0.6, opacity: 0 }} animate={{ scale: 1, opacity: 1 }} exit={{ scale: 0.6, opacity: 0 }} className="flex h-10 w-10 items-center justify-center rounded-full bg-sky-400/15 text-sky-300">
                  <motion.span animate={{ rotate: 360 }} transition={{ repeat: Infinity, duration: 1, ease: 'linear' }}>
                    <RefreshCw size={18} />
                  </motion.span>
                </motion.span>
              )}
            </AnimatePresence>
            <div>
              <p className="font-semibold">{sync === 'sincronizado' ? 'Tudo salvo no Google Drive' : 'Enviando alterações…'}</p>
              <p className="text-sm text-white/55">
                {sync === 'sincronizado' ? (lastMin === 0 ? 'Último backup agora mesmo' : `Último backup há ${lastMin} min`) : 'Juntando com o backup, sem apagar nada'}
              </p>
            </div>
          </div>
          {/* Barra de progresso do envio. */}
          <div className="mt-4 h-1.5 overflow-hidden rounded-full bg-white/10">
            <motion.div
              className="h-full rounded-full bg-gradient-to-r from-sky-400 to-emerald-300"
              animate={{ width: sync === 'sincronizando' ? ['8%', '92%'] : '100%' }}
              transition={{ duration: sync === 'sincronizando' ? 2.1 : 0.4, ease: 'easeInOut' }}
            />
          </div>
          <div className="mt-5 flex flex-wrap gap-2">
            <ActionButton dark onClick={onNew} icon={<PenLine size={16} />}>Nova nota</ActionButton>
            <ActionButton onClick={() => setSync('sincronizando')} icon={<RefreshCw size={16} />}>Sincronizar</ActionButton>
            <ActionButton onClick={onFocus} icon={<Timer size={16} />}>Modo foco</ActionButton>
            <ActionButton onClick={() => undefined} icon={<FileUp size={16} />}>Importar PDF</ActionButton>
          </div>
        </div>
      </div>
    </div>
  )
}

function ActionButton({ children, icon, onClick, dark }: { children: React.ReactNode; icon: React.ReactNode; onClick: () => void; dark?: boolean }) {
  return (
    <motion.button
      whileTap={{ scale: 0.95 }}
      whileHover={{ y: -1 }}
      onClick={onClick}
      className={
        'flex h-10 items-center gap-2 rounded-full px-4 text-sm font-medium transition-colors ' +
        (dark ? 'bg-white text-black hover:bg-white/90' : 'bg-white/8 text-white ring-1 ring-white/15 hover:bg-white/15')
      }
    >
      {icon}
      {children}
    </motion.button>
  )
}
