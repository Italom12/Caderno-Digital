import { AnimatePresence, motion } from 'framer-motion'
import { Check, Layers, ShieldCheck, Sparkles, WandSparkles } from 'lucide-react'
import { useState } from 'react'
import { AI_LEVELS, BrainSlider } from '../components/BrainSlider'
import type { Note } from '../data/mock'

/** O que cada nível entrega, em itens curtos (simulado). */
function results(level: number, picked: Note[]): { title: string; items: string[] } {
  const names = picked.map((n) => n.title).join(', ')
  const base = [
    { title: 'Resumo em uma linha', items: [`${picked.length} notas: ${names}.`] },
    { title: 'Resumo', items: ['Conceitos principais de cada nota', 'O que revisar primeiro', 'Dúvidas que ficaram em aberto'] },
    { title: 'Explicação', items: ['Cada conceito explicado com um exemplo', 'Ligações entre as notas', 'Erros comuns a evitar'] },
    { title: 'Material de estudo', items: ['12 cartões de memória com repetição espaçada', 'Simulado com 8 questões', 'Mapa mental editável'] },
    { title: 'Análise profunda', items: ['Lacunas no conteúdo e sugestões do que acrescentar', 'Linha do tempo dos assuntos', 'Glossário com 20 termos', 'Plano de estudo de 7 dias'] },
  ]
  return base[level]
}

/** Tela IA: escolher notas, o nível do assistente (cérebro deslizante) e gerar — tudo no aparelho. */
export function AiScreen({ notes }: { notes: Note[] }) {
  const [level, setLevel] = useState(1)
  const [picked, setPicked] = useState<Set<string>>(new Set(notes.slice(0, 2).map((n) => n.id)))
  const [out, setOut] = useState<{ title: string; items: string[] } | null>(null)
  const [busy, setBusy] = useState(false)
  const chosen = notes.filter((n) => picked.has(n.id))

  const run = () => {
    setBusy(true)
    setOut(null)
    setTimeout(() => {
      setOut(results(level, chosen))
      setBusy(false)
    }, 500 + level * 350)
  }

  return (
    <div className="mx-auto max-w-3xl space-y-6">
      <div>
        <h2 className="flex items-center gap-2 text-2xl font-semibold"><Sparkles size={22} className="text-violet-500" /> Assistente de estudo</h2>
        <p className="mt-1 flex items-center gap-1.5 text-sm text-dim"><ShieldCheck size={15} /> Roda no aparelho: suas notas não saem dele.</p>
      </div>

      <div>
        <p className="mb-2 text-sm font-medium text-dim">Notas para usar ({chosen.length})</p>
        <div className="flex flex-wrap gap-2">
          {notes.map((n) => {
            const on = picked.has(n.id)
            return (
              <motion.button
                key={n.id}
                layout
                whileTap={{ scale: 0.95 }}
                onClick={() =>
                  setPicked((s) => {
                    const x = new Set(s)
                    if (on) x.delete(n.id)
                    else x.add(n.id)
                    return x
                  })
                }
                className={'flex items-center gap-1.5 rounded-full px-3.5 py-1.5 text-sm ring-1 transition-colors ' + (on ? 'bg-ink text-bg ring-ink' : 'bg-card text-dim ring-line hover:text-ink')}
              >
                {on && <Check size={14} />}
                {n.title}
              </motion.button>
            )
          })}
        </div>
      </div>

      <BrainSlider value={level} onChange={setLevel} />

      <motion.button
        whileTap={{ scale: 0.97 }}
        disabled={chosen.length === 0 || busy}
        onClick={run}
        className="flex h-12 w-full items-center justify-center gap-2 rounded-full bg-ink font-semibold text-bg disabled:opacity-40"
      >
        <WandSparkles size={18} /> {busy ? 'Pensando…' : `Gerar · ${AI_LEVELS[level]}`}
      </motion.button>

      <AnimatePresence mode="wait">
        {busy && (
          <motion.div key="carregando" initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }} className="space-y-2">
            {[0, 1, 2].map((i) => (
              <motion.div key={i} className="h-4 rounded-full bg-card-2" animate={{ opacity: [0.4, 1, 0.4] }} transition={{ repeat: Infinity, duration: 1.2, delay: i * 0.15 }} style={{ width: `${90 - i * 18}%` }} />
            ))}
          </motion.div>
        )}
        {out && !busy && (
          <motion.div key="resultado" initial={{ opacity: 0, y: 12 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0 }} className="rounded-[22px] border border-line bg-card p-5 shadow-soft">
            <p className="flex items-center gap-2 font-semibold"><Layers size={17} /> {out.title}</p>
            <ul className="mt-3 space-y-2">
              {out.items.map((it, i) => (
                <motion.li key={it} initial={{ opacity: 0, x: -8 }} animate={{ opacity: 1, x: 0 }} transition={{ delay: 0.08 * i }} className="flex gap-2 text-sm text-dim">
                  <span className="mt-2 h-1.5 w-1.5 shrink-0 rounded-full bg-violet-500" /> {it}
                </motion.li>
              ))}
            </ul>
          </motion.div>
        )}
      </AnimatePresence>
    </div>
  )
}
