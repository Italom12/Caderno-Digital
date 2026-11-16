import { motion } from 'framer-motion'
import { NotebookPen, Target, Users } from 'lucide-react'
import { people } from '../data/mock'
import { AnimatedNumber } from './AnimatedNumber'
import { Avatars } from './Avatars'

const card = {
  hidden: { opacity: 0, y: 16 },
  show: (i: number) => ({ opacity: 1, y: 0, transition: { delay: 0.06 * i, type: 'spring' as const, stiffness: 260, damping: 24 } }),
}

/**
 * Cartões de métricas em tons pastel: total de notas (azul), cadernos compartilhados com
 * avatares agrupados (rosa) e meta de escrita com anel de progresso (lilás).
 */
export function MetricCards({ total, writtenPages, goalPages }: { total: number; writtenPages: number; goalPages: number }) {
  const pct = Math.min(1, writtenPages / goalPages)
  const R = 30
  const C = 2 * Math.PI * R
  return (
    <div className="grid gap-4 md:grid-cols-[1.4fr_1fr_1fr]">
      <motion.div custom={0} variants={card} initial="hidden" animate="show" className="relative overflow-hidden rounded-[24px] bg-pastel-blue p-5 text-black">
        <div className="flex items-center justify-between">
          <p className="text-sm font-medium text-black/60">Notas escritas este mês</p>
          <span className="rounded-full bg-black px-2.5 py-1 text-xs font-medium text-white">+18% vs. outubro</span>
        </div>
        <p className="mt-8 text-6xl font-semibold tracking-tight tabular-nums">
          <AnimatedNumber value={total} />
        </p>
        <div className="mt-3 flex items-center gap-2 text-sm text-black/60">
          <NotebookPen size={15} /> 7 cadernos ativos · 3 PDFs anotados
        </div>
        {/* Bolhas decorativas, como as de atividade da referência. */}
        <div className="absolute -right-6 bottom-4 hidden gap-2 sm:flex">
          {[56, 40, 72].map((s, i) => (
            <motion.span
              key={i}
              animate={{ y: [0, -6, 0] }}
              transition={{ repeat: Infinity, duration: 3 + i, ease: 'easeInOut' }}
              className="rounded-full bg-white/50 ring-1 ring-white/70"
              style={{ width: s, height: s }}
            />
          ))}
        </div>
      </motion.div>

      <motion.div custom={1} variants={card} initial="hidden" animate="show" className="rounded-[24px] bg-pastel-pink p-5 text-black [--ring:#f6c9dd]">
        <div className="flex items-center gap-2 text-sm font-medium text-black/60">
          <Users size={15} /> Cadernos compartilhados
        </div>
        <p className="mt-6 text-4xl font-semibold tabular-nums">
          <AnimatedNumber value={4} />
        </p>
        <div className="mt-4 flex items-center justify-between">
          <Avatars people={people} max={4} />
          <span className="text-xs text-black/55">5 pessoas</span>
        </div>
      </motion.div>

      <motion.div custom={2} variants={card} initial="hidden" animate="show" className="flex items-center gap-4 rounded-[24px] bg-pastel-lilac p-5 text-black">
        <svg width="84" height="84" viewBox="0 0 84 84" className="shrink-0 -rotate-90">
          <circle cx="42" cy="42" r={R} fill="none" stroke="rgba(0,0,0,0.1)" strokeWidth="9" />
          <motion.circle
            cx="42"
            cy="42"
            r={R}
            fill="none"
            stroke="#111"
            strokeWidth="9"
            strokeLinecap="round"
            strokeDasharray={C}
            initial={{ strokeDashoffset: C }}
            animate={{ strokeDashoffset: C * (1 - pct) }}
            transition={{ duration: 1.2, ease: [0.22, 1, 0.36, 1], delay: 0.3 }}
          />
        </svg>
        <div>
          <div className="flex items-center gap-2 text-sm font-medium text-black/60">
            <Target size={15} /> Meta de escrita
          </div>
          <p className="mt-2 text-3xl font-semibold tabular-nums">
            <AnimatedNumber value={writtenPages} />
            <span className="text-lg text-black/45">/{goalPages}</span>
          </p>
          <p className="text-xs text-black/55">páginas nesta semana</p>
        </div>
      </motion.div>
    </div>
  )
}
