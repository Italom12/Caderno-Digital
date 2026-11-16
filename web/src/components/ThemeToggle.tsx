import { motion } from 'framer-motion'
import { useTheme } from '../theme/ThemeContext'

/** Sol em pixel art (grade 9×9): 1 = pixel aceso. */
const SUN = [
  '000010000',
  '010000010',
  '000111000',
  '001111100',
  '101111101',
  '001111100',
  '000111000',
  '010000010',
  '000010000',
]

/** Lua crescente em pixel art (grade 9×9). */
const MOON = [
  '000111000',
  '001110000',
  '011100000',
  '011100000',
  '011100000',
  '011110000',
  '001111011',
  '000111110',
  '000011100',
]

function PixelIcon({ grid, color }: { grid: string[]; color: string }) {
  return (
    <svg viewBox="0 0 9 9" className="pixelated h-6 w-6" shapeRendering="crispEdges" aria-hidden>
      {grid.flatMap((row, y) =>
        [...row].map((c, x) => (c === '1' ? <rect key={`${x}-${y}`} x={x} y={y} width={1} height={1} fill={color} /> : null)),
      )}
    </svg>
  )
}

/**
 * Alternador de tema tátil: um botão quadrado arredondado, com brilho e relevo, que desliza
 * entre o claro e o escuro. A borda acende em amarelo quente no claro e azul frio no escuro.
 */
export function ThemeToggle({ size = 'md' }: { size?: 'md' | 'lg' }) {
  const { dark, toggle } = useTheme()
  const big = size === 'lg'
  const w = big ? 132 : 92
  const h = big ? 72 : 50
  const knob = h - 10
  const edge = dark ? 'rgba(96,165,250,0.95)' : 'rgba(251,191,36,0.95)'
  const glow = dark ? 'rgba(59,130,246,0.45)' : 'rgba(251,191,36,0.5)'

  return (
    <button
      onClick={toggle}
      role="switch"
      aria-checked={dark}
      aria-label={dark ? 'Mudar para o tema claro' : 'Mudar para o tema escuro'}
      className="relative shrink-0 rounded-[18px] outline-none focus-visible:ring-2 focus-visible:ring-sky-400"
      style={{ width: w, height: h }}
    >
      {/* Trilho afundado, com sombra interna. */}
      <span
        className="absolute inset-0 rounded-[18px] transition-colors duration-500"
        style={{
          background: dark ? 'linear-gradient(180deg,#0b0b0d,#1b1b20)' : 'linear-gradient(180deg,#e9e9ec,#fafafa)',
          boxShadow: dark
            ? 'inset 0 2px 6px rgba(0,0,0,0.9), inset 0 -1px 0 rgba(255,255,255,0.06)'
            : 'inset 0 2px 6px rgba(0,0,0,0.12), inset 0 -1px 0 rgba(255,255,255,0.9)',
        }}
      />
      {/* O botão em relevo que desliza. */}
      <motion.span
        className="absolute top-[5px] flex items-center justify-center rounded-[14px]"
        style={{ width: knob, height: knob }}
        animate={{ left: dark ? w - knob - 5 : 5 }}
        transition={{ type: 'spring', stiffness: 520, damping: 34 }}
      >
        <motion.span
          className="absolute inset-0 rounded-[14px]"
          animate={{
            background: dark
              ? 'linear-gradient(160deg,#3a3a42 0%,#1e1e24 55%,#141418 100%)'
              : 'linear-gradient(160deg,#ffffff 0%,#f2f2f4 55%,#e2e2e6 100%)',
            boxShadow: `0 0 0 1.5px ${edge}, 0 0 22px ${glow}, 0 6px 14px rgba(0,0,0,${dark ? 0.6 : 0.18}), inset 0 1px 0 rgba(255,255,255,${dark ? 0.18 : 1})`,
          }}
          transition={{ duration: 0.45 }}
        />
        {/* Reflexo brilhante no topo (efeito glossy). */}
        <span className="pointer-events-none absolute inset-x-1.5 top-1 h-1/3 rounded-t-[11px] bg-gradient-to-b from-white/60 to-transparent opacity-70" />
        <motion.span
          key={dark ? 'lua' : 'sol'}
          initial={{ rotate: -90, scale: 0.4, opacity: 0 }}
          animate={{ rotate: 0, scale: 1, opacity: 1 }}
          transition={{ type: 'spring', stiffness: 380, damping: 20 }}
          className="relative"
        >
          <PixelIcon grid={dark ? MOON : SUN} color={dark ? '#bfdbfe' : '#f59e0b'} />
        </motion.span>
      </motion.span>
    </button>
  )
}
