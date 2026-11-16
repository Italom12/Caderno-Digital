import { animate, useMotionValue, useTransform, motion } from 'framer-motion'
import { useEffect } from 'react'

/** Um número que corre suavemente até o novo valor. [format] escreve o texto. */
export function AnimatedNumber({ value, format = (v) => Math.round(v).toLocaleString('pt-BR'), className = '' }: { value: number; format?: (v: number) => string; className?: string }) {
  const mv = useMotionValue(value)
  const text = useTransform(mv, (v) => format(v))
  useEffect(() => {
    const c = animate(mv, value, { duration: 0.9, ease: [0.22, 1, 0.36, 1] })
    return () => c.stop()
  }, [value, mv])
  return <motion.span className={className}>{text}</motion.span>
}
