import { motion } from 'framer-motion'
import { Bell, ChevronRight, Crown, Monitor, Moon, Sun, Timer, type LucideIcon } from 'lucide-react'
import { ThemeToggle } from '../components/ThemeToggle'
import { useTheme, type ThemeChoice } from '../theme/ThemeContext'

const CHOICES: { id: ThemeChoice; label: string; icon: LucideIcon }[] = [
  { id: 'system', label: 'Seguir o aparelho', icon: Monitor },
  { id: 'light', label: 'Claro', icon: Sun },
  { id: 'dark', label: 'Escuro', icon: Moon },
]

/** Perfil: aparência (alternador tátil + seguir o aparelho), plano Pro e modo foco. */
export function ProfileScreen({ name, onPro, onFocus }: { name: string; onPro: () => void; onFocus: () => void }) {
  const { choice, setChoice } = useTheme()
  return (
    <div className="mx-auto max-w-2xl space-y-5">
      <div className="flex items-center gap-4 rounded-[24px] border border-line bg-card p-5 shadow-soft">
        <span className="flex h-14 w-14 items-center justify-center rounded-full bg-gradient-to-br from-sky-300 to-indigo-400 text-lg font-semibold text-black/70">
          {name.split(' ').map((p) => p[0]).join('').slice(0, 2)}
        </span>
        <div className="flex-1">
          <p className="text-lg font-semibold">{name}</p>
          <p className="text-sm text-dim">Sem conta obrigatória · dados no aparelho</p>
        </div>
      </div>

      <section className="rounded-[24px] border border-line bg-card p-5 shadow-soft">
        <div className="flex items-center justify-between gap-4">
          <div>
            <p className="font-semibold">Aparência</p>
            <p className="text-sm text-dim">Fundo branco no claro, preto no escuro.</p>
          </div>
          <ThemeToggle size="lg" />
        </div>
        <div className="relative mt-4 grid grid-cols-3 rounded-2xl bg-card-2 p-1 ring-1 ring-line">
          {CHOICES.map(({ id, label, icon: Icon }) => (
            <button key={id} onClick={() => setChoice(id)} className="relative flex h-10 items-center justify-center gap-1.5 rounded-xl text-sm" aria-pressed={choice === id}>
              {choice === id && <motion.span layoutId="theme-choice" transition={{ type: 'spring', stiffness: 420, damping: 34 }} className="absolute inset-0 rounded-xl bg-card shadow-soft ring-1 ring-line" />}
              <span className={'relative flex items-center gap-1.5 ' + (choice === id ? 'font-medium text-ink' : 'text-dim')}>
                <Icon size={15} /> <span className="hidden sm:inline">{label}</span>
              </span>
            </button>
          ))}
        </div>
      </section>

      <div className="overflow-hidden rounded-[24px] border border-line bg-card shadow-soft">
        <Row icon={Crown} label="Caderno Pro" hint="Ver o cartão de membro" onClick={onPro} />
        <Row icon={Timer} label="Modo foco" hint="Pomodoro com cenário zen" onClick={onFocus} />
        <Row icon={Bell} label="Lembretes" hint="3 para esta semana" onClick={() => undefined} />
      </div>
    </div>
  )
}

function Row({ icon: Icon, label, hint, onClick }: { icon: LucideIcon; label: string; hint: string; onClick: () => void }) {
  return (
    <motion.button whileTap={{ scale: 0.99 }} onClick={onClick} className="flex w-full items-center gap-3 border-b border-line px-5 py-4 text-left last:border-0 hover:bg-card-2">
      <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-card-2 ring-1 ring-line"><Icon size={17} /></span>
      <span className="flex-1">
        <span className="block text-sm font-medium">{label}</span>
        <span className="block text-xs text-dim">{hint}</span>
      </span>
      <ChevronRight size={16} className="text-faint" />
    </motion.button>
  )
}
