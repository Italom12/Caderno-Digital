import { motion, useMotionTemplate, useMotionValue, useSpring, useTransform } from 'framer-motion'
import { NotebookPen, X } from 'lucide-react'

/**
 * Modal escuro do plano Pro: um cartão holográfico com faixas pastel que seguem o mouse,
 * subindo de um slot minimalista, e um botão branco de alto contraste.
 */
export function ProModal({ name, onClose }: { name: string; onClose: () => void }) {
  const mx = useMotionValue(0.5)
  const my = useMotionValue(0.5)
  const sx = useSpring(mx, { stiffness: 150, damping: 18 })
  const sy = useSpring(my, { stiffness: 150, damping: 18 })
  const rotY = useTransform(sx, [0, 1], [-14, 14])
  const rotX = useTransform(sy, [0, 1], [10, -10])
  const bandX = useTransform(sx, [0, 1], [0, 100])
  const bandY = useTransform(sy, [0, 1], [0, 100])
  const holo = useMotionTemplate`linear-gradient(115deg, #fbcfe8 0%, #c7d2fe 18%, #a5f3fc 34%, #fef9c3 50%, #e9d5ff 66%, #fbcfe8 82%, #bae6fd 100%)`
  const pos = useMotionTemplate`${bandX}% ${bandY}%`
  const shine = useMotionTemplate`radial-gradient(circle at ${bandX}% ${bandY}%, rgba(255,255,255,0.75), transparent 45%)`

  return (
    <motion.div initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }} className="fixed inset-0 z-[70] flex items-center justify-center bg-black/70 p-4 backdrop-blur-sm" onClick={onClose}>
      <motion.div
        initial={{ y: 30, scale: 0.96, opacity: 0 }}
        animate={{ y: 0, scale: 1, opacity: 1 }}
        exit={{ y: 30, scale: 0.96, opacity: 0 }}
        transition={{ type: 'spring', stiffness: 260, damping: 26 }}
        onClick={(e) => e.stopPropagation()}
        className="relative w-full max-w-sm overflow-hidden rounded-[28px] bg-[#141416] text-white ring-1 ring-white/10"
      >
        <button onClick={onClose} aria-label="Fechar" className="absolute right-4 top-4 z-20 flex h-8 w-8 items-center justify-center rounded-full text-white/50 hover:bg-white/10 hover:text-white">
          <X size={16} />
        </button>

        {/* Palco do cartão: o cartão sobe de dentro do slot. */}
        <div
          className="relative h-64 overflow-hidden bg-gradient-to-b from-[#1b1b1f] to-[#101012]"
          style={{ perspective: 900 }}
          onPointerMove={(e) => {
            const r = e.currentTarget.getBoundingClientRect()
            mx.set((e.clientX - r.left) / r.width)
            my.set((e.clientY - r.top) / r.height)
          }}
          onPointerLeave={() => {
            mx.set(0.5)
            my.set(0.5)
          }}
        >
          <motion.div
            initial={{ y: 150 }}
            animate={{ y: 0 }}
            transition={{ type: 'spring', stiffness: 120, damping: 16, delay: 0.25 }}
            style={{ rotateX: rotX, rotateY: rotY, transformStyle: 'preserve-3d' }}
            className="absolute left-1/2 top-8 h-40 w-64 -translate-x-1/2"
          >
            <motion.div className="absolute inset-0 overflow-hidden rounded-2xl shadow-[0_20px_50px_rgba(0,0,0,0.55)]" style={{ backgroundImage: holo, backgroundSize: '220% 220%', backgroundPosition: pos }}>
              <motion.div className="absolute inset-0 mix-blend-overlay" style={{ backgroundImage: shine }} />
              <div className="absolute inset-0 bg-[repeating-linear-gradient(90deg,rgba(255,255,255,0.08)_0_2px,transparent_2px_5px)]" />
              <div className="relative flex h-full flex-col justify-between p-4 text-black/80">
                <div className="flex items-center justify-between">
                  <span className="flex h-7 w-7 items-center justify-center rounded-full bg-black/80 text-white">
                    <NotebookPen size={14} />
                  </span>
                  <span className="text-xs font-bold tracking-[0.25em]">PRO</span>
                </div>
                <div className="flex items-end justify-between">
                  <div>
                    <p className="text-sm font-bold uppercase tracking-wide">{name}</p>
                    <p className="text-[11px] text-black/55">Membro desde nov. 2026</p>
                  </div>
                  <p className="text-[11px] font-medium text-black/55">Caderno Digital</p>
                </div>
              </div>
            </motion.div>
          </motion.div>
          {/* O slot. */}
          <div className="absolute inset-x-6 bottom-0 h-16 rounded-t-2xl bg-gradient-to-b from-[#232327] to-[#18181b] shadow-[inset_0_1px_0_rgba(255,255,255,0.08)]">
            <div className="mx-auto mt-3 h-1.5 w-56 rounded-full bg-black shadow-[inset_0_1px_2px_rgba(0,0,0,0.9)]" />
            <span className="absolute bottom-4 right-6 h-1.5 w-1.5 rounded-full bg-emerald-400 shadow-[0_0_8px_#34d399]" />
          </div>
        </div>

        <div className="p-6 pt-5">
          <h2 className="text-2xl font-semibold">Bem-vindo ao Pro, {name.split(' ')[0]}</h2>
          <p className="mt-2 text-sm leading-6 text-white/60">
            Backup automático em mais destinos, modelos e capas exclusivos e o histórico de versões das suas notas.
          </p>
          <motion.button whileTap={{ scale: 0.97 }} whileHover={{ scale: 1.01 }} onClick={onClose} className="mt-5 h-12 w-full rounded-full bg-white font-semibold text-black">
            Começar a explorar
          </motion.button>
          <button onClick={onClose} className="mt-3 w-full text-sm text-white/55 hover:text-white">
            Agora não
          </button>
        </div>
      </motion.div>
    </motion.div>
  )
}
