import { createContext, useContext, useEffect, useMemo, useState, type ReactNode } from 'react'

/** "system" segue o claro/escuro do aparelho; "light" e "dark" são escolhas manuais. */
export type ThemeChoice = 'system' | 'light' | 'dark'

interface ThemeState {
  choice: ThemeChoice
  /** O tema que está valendo agora, já resolvido. */
  dark: boolean
  setChoice: (c: ThemeChoice) => void
  toggle: () => void
}

const Ctx = createContext<ThemeState | null>(null)
const KEY = 'caderno-tema'

function readChoice(): ThemeChoice {
  try {
    const v = localStorage.getItem(KEY)
    if (v === 'light' || v === 'dark' || v === 'system') return v
  } catch {
    /* armazenamento bloqueado: usa o padrão */
  }
  return 'system'
}

export function ThemeProvider({ children }: { children: ReactNode }) {
  const [choice, setChoiceState] = useState<ThemeChoice>(readChoice)
  const [systemDark, setSystemDark] = useState(() => window.matchMedia('(prefers-color-scheme: dark)').matches)

  useEffect(() => {
    const mq = window.matchMedia('(prefers-color-scheme: dark)')
    const on = (e: MediaQueryListEvent) => setSystemDark(e.matches)
    mq.addEventListener('change', on)
    return () => mq.removeEventListener('change', on)
  }, [])

  const dark = choice === 'system' ? systemDark : choice === 'dark'

  useEffect(() => {
    document.documentElement.classList.toggle('dark', dark)
    document.querySelector('meta[name="theme-color"]')?.setAttribute('content', dark ? '#000000' : '#ffffff')
  }, [dark])

  const value = useMemo<ThemeState>(() => {
    const setChoice = (c: ThemeChoice) => {
      setChoiceState(c)
      try {
        localStorage.setItem(KEY, c)
      } catch {
        /* sem armazenamento: vale só nesta sessão */
      }
    }
    return { choice, dark, setChoice, toggle: () => setChoice(dark ? 'light' : 'dark') }
  }, [choice, dark])

  return <Ctx.Provider value={value}>{children}</Ctx.Provider>
}

export function useTheme(): ThemeState {
  const v = useContext(Ctx)
  if (!v) throw new Error('useTheme fora do ThemeProvider')
  return v
}
