import { motion } from 'framer-motion'
import type { Person } from '../data/mock'

/** Avatares agrupados e sobrepostos (iniciais sobre degradê; sem fotos de pessoas reais). */
export function Avatars({ people, max = 4, size = 30 }: { people: Person[]; max?: number; size?: number }) {
  const shown = people.slice(0, max)
  const rest = people.length - shown.length
  return (
    <div className="flex items-center">
      {shown.map((p, i) => (
        <motion.span
          key={p.id}
          title={p.name}
          initial={{ opacity: 0, x: -8 }}
          animate={{ opacity: 1, x: 0 }}
          transition={{ delay: 0.05 * i }}
          className={`-ml-2 flex items-center justify-center rounded-full bg-gradient-to-br ${p.gradient} font-semibold text-black/70 ring-2 ring-[var(--ring,white)] first:ml-0`}
          style={{ width: size, height: size, fontSize: size * 0.36 }}
        >
          {p.initials}
        </motion.span>
      ))}
      {rest > 0 && (
        <span
          className="-ml-2 flex items-center justify-center rounded-full bg-black/80 font-semibold text-white ring-2 ring-[var(--ring,white)]"
          style={{ width: size, height: size, fontSize: size * 0.34 }}
        >
          +{rest}
        </span>
      )}
    </div>
  )
}
