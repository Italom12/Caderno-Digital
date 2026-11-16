import { AnimatePresence, motion } from 'framer-motion'
import { ArrowLeft, Bold, Eraser, Highlighter, Italic, Lightbulb, Quote, Sparkles, TriangleAlert, Underline, WandSparkles } from 'lucide-react'
import { useCallback, useEffect, useRef, useState } from 'react'
import { ago, folderPath, type Note } from '../data/mock'
import { AI_LEVELS, BrainSlider } from './BrainSlider'

/** Cores de texto e de marca-texto, nos dois estilos (neon e pastel). */
const INK = ['#ec4899', '#22c55e', '#eab308', '#a855f7', '#3b82f6']
const MARK = {
  neon: ['#ff4fd8', '#39ff88', '#fff200', '#b36bff', '#4fc3ff'],
  pastel: ['#fbcfe8', '#bbf7d0', '#fef08a', '#e9d5ff', '#bfdbfe'],
}

type Mode = 'texto' | 'marca'

/** Monta o conteúdo inicial da nota em parágrafos e um bloco de destaque. */
function initialHtml(n: Note): string {
  return `
    <p>${n.excerpt}</p>
    <p>Pontos que caem na prova: entender <b>quando</b> aplicar cada técnica, e não só decorar a fórmula. Refazer os exercícios 3, 7 e 12 da lista.</p>
    <div class="callout callout-ideia"><b>Ideia:</b> montar um mapa mental ligando esta nota às anteriores do caderno.</div>
    <p>Dúvidas para levar à monitoria: o caso em que a integral volta para ela mesma e como isolar o termo.</p>
    <p>Revisar no domingo à noite, 25 minutos, com o modo foco ligado.</p>`
}

const AI_REPLIES: Record<number, string> = {
  0: 'Em uma linha: a nota explica a técnica e lista o que revisar antes da prova.',
  1: 'Resumo: técnica principal, quando usar, exercícios 3, 7 e 12 para refazer e duas dúvidas para a monitoria.',
  2: 'Explicação: a técnica troca uma integral difícil por outra mais simples. Escolha a parte que fica mais fácil ao derivar e a que você sabe integrar.',
  3: 'Plano de estudo: 1) reler a definição (5 min); 2) refazer 3, 7 e 12 (15 min); 3) criar 5 cartões de memória; 4) revisar no domingo.',
  4: 'Análise: a nota cobre bem o "como", mas falta o "porquê". Sugiro incluir a dedução a partir da regra do produto e um contraexemplo em que a técnica não ajuda.',
}

/**
 * Editor de nota: área de escrita limpa com cor de texto, marca-texto neon/pastel e blocos de
 * destaque. Ao selecionar texto surge uma paleta flutuante de bolinhas coloridas e o resto do
 * texto esmaece. Embaixo, a barra de IA com o controle de nível.
 */
export function NoteEditor({ note, onClose }: { note: Note; onClose: () => void }) {
  const area = useRef<HTMLDivElement>(null)
  const [palette, setPalette] = useState<{ x: number; y: number } | null>(null)
  const [mode, setMode] = useState<Mode>('texto')
  const [markStyle, setMarkStyle] = useState<'neon' | 'pastel'>('pastel')
  const [focusBlock, setFocusBlock] = useState<Element | null>(null)
  const [aiOpen, setAiOpen] = useState(false)
  const [level, setLevel] = useState(1)
  const [reply, setReply] = useState<string | null>(null)
  const [typing, setTyping] = useState('')

  useEffect(() => {
    if (area.current) area.current.innerHTML = initialHtml(note)
  }, [note])

  // Mostra a paleta sobre a seleção e lembra em que parágrafo ela está.
  const onSelect = useCallback(() => {
    const sel = window.getSelection()
    if (!sel || sel.isCollapsed || !area.current || !area.current.contains(sel.anchorNode)) {
      setPalette(null)
      setFocusBlock(null)
      return
    }
    const r = sel.getRangeAt(0).getBoundingClientRect()
    const host = area.current.getBoundingClientRect()
    setPalette({ x: r.left + r.width / 2 - host.left, y: r.top - host.top })
    let node: Node | null = sel.anchorNode
    while (node && node.parentElement !== area.current) node = node.parentNode
    setFocusBlock(node as Element | null)
  }, [])

  useEffect(() => {
    document.addEventListener('selectionchange', onSelect)
    return () => document.removeEventListener('selectionchange', onSelect)
  }, [onSelect])

  // Esmaece os parágrafos que não têm a seleção.
  useEffect(() => {
    const el = area.current
    if (!el) return
    for (const child of Array.from(el.children)) {
      ;(child as HTMLElement).style.opacity = focusBlock && child !== focusBlock ? '0.28' : '1'
    }
  }, [focusBlock])

  const exec = (cmd: string, value?: string) => {
    document.execCommand('styleWithCSS', false, 'true')
    document.execCommand(cmd, false, value)
  }
  const paint = (i: number) => (mode === 'texto' ? exec('foreColor', INK[i]) : exec('hiliteColor', MARK[markStyle][i]))

  const addCallout = (kind: 'ideia' | 'atencao' | 'citacao') => {
    const label = { ideia: 'Ideia:', atencao: 'Atenção:', citacao: '“' }[kind]
    area.current?.insertAdjacentHTML('beforeend', `<div class="callout callout-${kind}"><b>${label}</b> escreva aqui…</div>`)
  }

  const ask = () => {
    const text = AI_REPLIES[level]
    setReply(text)
    setTyping('')
    let i = 0
    const t = setInterval(() => {
      i += 2
      setTyping(text.slice(0, i))
      if (i >= text.length) clearInterval(t)
    }, 18)
  }

  const path = folderPath(note.folderId)

  return (
    <motion.div
      initial={{ opacity: 0 }}
      animate={{ opacity: 1 }}
      exit={{ opacity: 0 }}
      className="fixed inset-0 z-50 overflow-y-auto bg-bg"
    >
      <style>{`
        .editor p { margin: 0 0 14px; transition: opacity .25s ease; }
        .editor .callout { margin: 0 0 14px; padding: 12px 14px; border-radius: 16px; transition: opacity .25s ease; }
        .callout-ideia { background: #fef3c7; color: #422006; }
        .callout-atencao { background: #fee2e2; color: #450a0a; }
        .dark .callout-ideia { background: rgba(253, 230, 138, 0.12); color: #fde68a; }
        .dark .callout-atencao { background: rgba(254, 202, 202, 0.12); color: #fecaca; }
        .callout-citacao { border-left: 3px solid var(--ink); background: var(--card-2); font-style: italic; }
      `}</style>
      <motion.div
        layoutId={`note-${note.id}`}
        initial={{ y: 30, opacity: 0 }}
        animate={{ y: 0, opacity: 1 }}
        transition={{ type: 'spring', stiffness: 300, damping: 30 }}
        className="mx-auto max-w-3xl px-5 pb-48 pt-5"
      >
        <header className="sticky top-0 z-10 -mx-5 mb-6 flex items-center gap-3 bg-bg/80 px-5 py-3 backdrop-blur-xl">
          <motion.button whileTap={{ scale: 0.9 }} onClick={onClose} aria-label="Voltar" className="flex h-10 w-10 items-center justify-center rounded-full bg-card-2 ring-1 ring-line">
            <ArrowLeft size={18} />
          </motion.button>
          <div className="min-w-0 flex-1">
            <p className="truncate text-xs text-dim">{path.map((f) => f.name).join(' / ')}</p>
            <p className="truncate font-semibold">{note.title}</p>
          </div>
          <span className="hidden text-xs text-dim sm:block">Editado {ago(note.editedMin)}</span>
        </header>

        {/* Barra de formatação enxuta. */}
        <div className="no-scrollbar mb-6 flex items-center gap-1 overflow-x-auto rounded-2xl bg-card-2 p-1.5 ring-1 ring-line">
          <ToolButton label="Negrito" onClick={() => exec('bold')}><Bold size={16} /></ToolButton>
          <ToolButton label="Itálico" onClick={() => exec('italic')}><Italic size={16} /></ToolButton>
          <ToolButton label="Sublinhado" onClick={() => exec('underline')}><Underline size={16} /></ToolButton>
          <span className="mx-1 h-5 w-px bg-line" />
          <ToolButton label="Marca-texto" active={mode === 'marca'} onClick={() => setMode(mode === 'marca' ? 'texto' : 'marca')}><Highlighter size={16} /></ToolButton>
          <button
            onClick={() => setMarkStyle(markStyle === 'neon' ? 'pastel' : 'neon')}
            className="h-9 whitespace-nowrap rounded-xl px-3 text-xs font-medium text-dim hover:bg-card hover:text-ink"
          >
            {markStyle === 'neon' ? 'Neon' : 'Pastel'}
          </button>
          <ToolButton label="Limpar formatação" onClick={() => exec('removeFormat')}><Eraser size={16} /></ToolButton>
          <span className="mx-1 h-5 w-px bg-line" />
          <ToolButton label="Bloco de ideia" onClick={() => addCallout('ideia')}><Lightbulb size={16} /></ToolButton>
          <ToolButton label="Bloco de atenção" onClick={() => addCallout('atencao')}><TriangleAlert size={16} /></ToolButton>
          <ToolButton label="Citação" onClick={() => addCallout('citacao')}><Quote size={16} /></ToolButton>
        </div>

        <h1 className="mb-4 text-3xl font-semibold tracking-tight">{note.title}</h1>
        <div className="relative">
          <div
            ref={area}
            contentEditable
            suppressContentEditableWarning
            spellCheck={false}
            className="editor min-h-[50vh] text-[17px] leading-8 text-ink outline-none"
          />
          {/* Paleta flutuante de bolinhas sobre a seleção. */}
          <AnimatePresence>
            {palette && (
              <motion.div
                initial={{ opacity: 0, y: 6, scale: 0.9 }}
                animate={{ opacity: 1, y: 0, scale: 1 }}
                exit={{ opacity: 0, y: 6, scale: 0.9 }}
                transition={{ type: 'spring', stiffness: 500, damping: 30 }}
                onMouseDown={(e) => e.preventDefault()}
                className="absolute z-20 flex -translate-x-1/2 -translate-y-full items-center gap-2 rounded-full bg-[#1c1c1f] px-3 py-2 shadow-[0_10px_30px_rgba(0,0,0,0.35)] ring-1 ring-white/10"
                style={{ left: palette.x, top: palette.y - 10 }}
              >
                {(mode === 'texto' ? INK : MARK[markStyle]).map((c, i) => (
                  <motion.button
                    key={c}
                    whileHover={{ scale: 1.25 }}
                    whileTap={{ scale: 0.9 }}
                    onClick={() => paint(i)}
                    aria-label={`Aplicar cor ${i + 1}`}
                    className="h-6 w-6 rounded-full ring-2 ring-white/15"
                    style={{ background: c, boxShadow: mode === 'marca' && markStyle === 'neon' ? `0 0 12px ${c}` : undefined }}
                  />
                ))}
                <span className="ml-1 text-xs text-white/60">{mode === 'texto' ? 'Texto' : 'Marca'}</span>
              </motion.div>
            )}
          </AnimatePresence>
        </div>
      </motion.div>

      {/* Barra de IA fixa embaixo. */}
      <div className="fixed inset-x-0 bottom-4 z-50 flex justify-center px-4">
        <motion.div layout className="w-full max-w-xl overflow-hidden rounded-[26px] bg-black/90 text-white shadow-[0_16px_50px_rgba(0,0,0,0.4)] ring-1 ring-white/10 backdrop-blur-xl">
          <AnimatePresence initial={false}>
            {aiOpen && (
              <motion.div initial={{ height: 0, opacity: 0 }} animate={{ height: 'auto', opacity: 1 }} exit={{ height: 0, opacity: 0 }} className="px-3 pt-3">
                <BrainSlider value={level} onChange={setLevel} />
                {reply && (
                  <motion.p initial={{ opacity: 0 }} animate={{ opacity: 1 }} className="mt-3 rounded-2xl bg-white/[0.06] p-4 text-sm leading-6 text-white/85">
                    {typing}
                    <span className="ml-0.5 inline-block h-4 w-1.5 animate-pulse bg-violet-300 align-middle" />
                  </motion.p>
                )}
              </motion.div>
            )}
          </AnimatePresence>
          <div className="flex items-center gap-2 p-2">
            <button onClick={() => setAiOpen((v) => !v)} className="flex h-11 flex-1 items-center gap-2 rounded-full px-4 text-left text-sm text-white/70 hover:bg-white/5">
              <Sparkles size={17} className="text-violet-300" />
              {aiOpen ? `Assistente no aparelho · ${AI_LEVELS[level]}` : 'Pergunte à IA sobre esta nota'}
            </button>
            <motion.button whileTap={{ scale: 0.93 }} onClick={() => (aiOpen ? ask() : setAiOpen(true))} className="flex h-11 items-center gap-2 rounded-full bg-white px-4 text-sm font-semibold text-black">
              <WandSparkles size={16} /> {aiOpen ? 'Gerar' : 'Abrir'}
            </motion.button>
          </div>
        </motion.div>
      </div>
    </motion.div>
  )
}

function ToolButton({ children, label, onClick, active }: { children: React.ReactNode; label: string; onClick: () => void; active?: boolean }) {
  return (
    <motion.button
      whileTap={{ scale: 0.9 }}
      onMouseDown={(e) => e.preventDefault()}
      onClick={onClick}
      aria-label={label}
      title={label}
      aria-pressed={active}
      className={'flex h-9 w-9 shrink-0 items-center justify-center rounded-xl transition-colors ' + (active ? 'bg-ink text-bg' : 'text-dim hover:bg-card hover:text-ink')}
    >
      {children}
    </motion.button>
  )
}
