import type { Note } from '../data/mock'
import { useTheme } from '../theme/ThemeContext'

/** Gera um número estável a partir do id, para os rabiscos serem sempre os mesmos. */
function hash(s: string): number {
  let h = 2166136261
  for (const c of s) h = Math.imul(h ^ c.charCodeAt(0), 16777619)
  return h >>> 0
}

/**
 * Miniatura de uma nota: a folha na cor do papel, com pauta suave e linhas de "escrita à mão"
 * desenhadas na cor da tinta. Desenho próprio, gerado a partir do id da nota.
 */
export function NoteThumb({ note, className = '' }: { note: Note; className?: string }) {
  // No tema escuro a folha fica grafite e a tinta muito escura clareia, para não ofuscar.
  const { dark } = useTheme()
  const paper = dark ? '#17171a' : note.paper
  const ink = dark && luminance(note.ink) < 0.25 ? '#d4d4d8' : note.ink
  let seed = hash(note.id)
  const rnd = () => {
    seed = (Math.imul(seed, 1664525) + 1013904223) >>> 0
    return seed / 4294967296
  }
  const lines = Array.from({ length: 7 }, (_, i) => {
    const y = 26 + i * 12
    const len = 40 + rnd() * 44
    let d = `M 10 ${y}`
    for (let x = 10; x < 10 + len; x += 6) d += ` q 3 ${(rnd() - 0.5) * 6} 6 0`
    return { d, y }
  })
  return (
    <svg viewBox="0 0 100 130" className={className} preserveAspectRatio="xMidYMin slice" aria-hidden>
      <rect width="100" height="130" fill={paper} />
      {Array.from({ length: 9 }, (_, i) => (
        <line key={i} x1="8" x2="92" y1={22 + i * 12} y2={22 + i * 12} stroke="#94a3b8" strokeOpacity="0.18" strokeWidth="0.6" />
      ))}
      <text x="10" y="15" fontSize="7.5" fontWeight="700" fill={ink} fontFamily="ui-sans-serif, system-ui">
        {note.title.slice(0, 22)}
      </text>
      {lines.map((l, i) => (
        <path key={i} d={l.d} fill="none" stroke={ink} strokeOpacity={0.75} strokeWidth="1.1" strokeLinecap="round" />
      ))}
      {note.kind === 'pdf' && <rect x="62" y="96" width="30" height="24" rx="3" fill={ink} fillOpacity="0.12" />}
    </svg>
  )
}

/** Luminância aproximada (0 a 1) de uma cor #rrggbb. */
function luminance(hex: string): number {
  const n = parseInt(hex.slice(1), 16)
  return (0.299 * ((n >> 16) & 255) + 0.587 * ((n >> 8) & 255) + 0.114 * (n & 255)) / 255
}
