/** Dados de exemplo para o protótipo: tudo funciona sem servidor. */

export type NoteKind = 'escrita' | 'texto' | 'pdf' | 'audio'

export interface Note {
  id: string
  title: string
  excerpt: string
  folderId: string
  kind: NoteKind
  /** Minutos atrás da última edição. */
  editedMin: number
  pages: number
  tags: string[]
  pinned?: boolean
  /** Cor da "folha" na miniatura. */
  paper: string
  /** Traços decorativos da miniatura (simula escrita à mão). */
  ink: string
}

export interface Folder {
  id: string
  name: string
  parentId: string | null
  /** Ilustração dimensional da pasta. */
  tone: 'azul' | 'roxo' | 'fosco'
}

export interface Person {
  id: string
  name: string
  initials: string
  gradient: string
}

export const people: Person[] = [
  { id: 'p1', name: 'Ana Ribeiro', initials: 'AR', gradient: 'from-sky-300 to-indigo-400' },
  { id: 'p2', name: 'Bruno Costa', initials: 'BC', gradient: 'from-rose-300 to-pink-400' },
  { id: 'p3', name: 'Carla Mendes', initials: 'CM', gradient: 'from-amber-200 to-orange-300' },
  { id: 'p4', name: 'Diego Alves', initials: 'DA', gradient: 'from-emerald-200 to-teal-400' },
  { id: 'p5', name: 'Elisa Prado', initials: 'EP', gradient: 'from-violet-300 to-purple-400' },
]

export const folders: Folder[] = [
  { id: 'faculdade', name: 'Faculdade', parentId: null, tone: 'azul' },
  { id: 'calculo', name: 'Cálculo II', parentId: 'faculdade', tone: 'azul' },
  { id: 'fisica', name: 'Física Moderna', parentId: 'faculdade', tone: 'fosco' },
  { id: 'trabalho', name: 'Trabalho', parentId: null, tone: 'roxo' },
  { id: 'reunioes', name: 'Reuniões', parentId: 'trabalho', tone: 'roxo' },
  { id: 'projetos', name: 'Projetos', parentId: 'trabalho', tone: 'fosco' },
  { id: 'pessoal', name: 'Pessoal', parentId: null, tone: 'fosco' },
  { id: 'diario', name: 'Diário', parentId: 'pessoal', tone: 'azul' },
  { id: 'receitas', name: 'Receitas', parentId: 'pessoal', tone: 'roxo' },
]

export const notes: Note[] = [
  { id: 'n1', title: 'Integrais por partes', excerpt: '∫u dv = uv − ∫v du. Escolher u pela regra LIATE e conferir com derivada.', folderId: 'calculo', kind: 'escrita', editedMin: 12, pages: 6, tags: ['prova'], pinned: true, paper: '#ffffff', ink: '#1d4ed8' },
  { id: 'n2', title: 'Séries de Taylor', excerpt: 'Aproximação de sen(x) em torno de 0; erro de Lagrange e raio de convergência.', folderId: 'calculo', kind: 'escrita', editedMin: 95, pages: 4, tags: ['resumo'], paper: '#fffdf5', ink: '#0f172a' },
  { id: 'n3', title: 'Efeito fotoelétrico', excerpt: 'E = hf − φ. Experimento de Lenard e a quantização da luz.', folderId: 'fisica', kind: 'pdf', editedMin: 240, pages: 18, tags: ['aula'], paper: '#ffffff', ink: '#7c3aed' },
  { id: 'n4', title: 'Relatividade restrita', excerpt: 'Dilatação do tempo, contração do comprimento, transformações de Lorentz.', folderId: 'fisica', kind: 'escrita', editedMin: 1440, pages: 9, tags: [], paper: '#f8fafc', ink: '#0f172a' },
  { id: 'n5', title: 'Reunião de planejamento Q1', excerpt: 'Prioridades: lançamento do app, contratação de design, revisão do orçamento.', folderId: 'reunioes', kind: 'audio', editedMin: 30, pages: 2, tags: ['ata'], pinned: true, paper: '#ffffff', ink: '#be185d' },
  { id: 'n6', title: 'Retro da sprint 14', excerpt: 'O que foi bem: entregas no prazo. Melhorar: testes do editor de tinta.', folderId: 'reunioes', kind: 'texto', editedMin: 2880, pages: 1, tags: [], paper: '#ffffff', ink: '#0f172a' },
  { id: 'n7', title: 'Mapa do projeto Caderno', excerpt: 'Fases: base, produtividade, voz e IA, importação. Cada fase com APK testável.', folderId: 'projetos', kind: 'escrita', editedMin: 60, pages: 3, tags: ['roadmap'], paper: '#fbfbff', ink: '#4338ca' },
  { id: 'n8', title: 'Contrato de fornecedor', excerpt: 'Cláusulas de prazo e multa revisadas; pendente assinatura digital.', folderId: 'projetos', kind: 'pdf', editedMin: 4320, pages: 24, tags: ['jurídico'], paper: '#ffffff', ink: '#0f172a' },
  { id: 'n9', title: 'Gratidão — novembro', excerpt: 'Caminhada no parque, café com a Ana, terminei o livro que estava lendo.', folderId: 'diario', kind: 'escrita', editedMin: 180, pages: 2, tags: ['diário'], paper: '#fffaf0', ink: '#b45309' },
  { id: 'n10', title: 'Bolo de cenoura', excerpt: '3 cenouras, 4 ovos, 1 xícara de óleo. Cobertura de chocolate meio amargo.', folderId: 'receitas', kind: 'texto', editedMin: 10080, pages: 1, tags: ['doce'], paper: '#fff7ed', ink: '#c2410c' },
  { id: 'n11', title: 'Ideias para o TCC', excerpt: 'Reconhecimento de escrita à mão offline em tablets; comparar modelos leves.', folderId: 'faculdade', kind: 'escrita', editedMin: 300, pages: 5, tags: ['tcc'], paper: '#ffffff', ink: '#0369a1' },
  { id: 'n12', title: 'Lista de leitura', excerpt: 'Sapiens, O Gene, Pense de Novo, A Biblioteca da Meia-Noite.', folderId: 'pessoal', kind: 'texto', editedMin: 720, pages: 1, tags: [], paper: '#ffffff', ink: '#0f172a' },
]

export interface StorageCategory {
  id: string
  label: string
  /** Em MB. */
  size: number
  color: string
  /** Pode ser apagado pela limpeza (cache e lixeira). */
  clearable?: 'cache' | 'lixeira'
}

export const storage: StorageCategory[] = [
  { id: 'notas', label: 'Notas e cadernos', size: 1840, color: '#60a5fa' },
  { id: 'pdfs', label: 'PDFs', size: 3260, color: '#a78bfa' },
  { id: 'audios', label: 'Áudios de aula', size: 2140, color: '#f472b6' },
  { id: 'imagens', label: 'Imagens', size: 980, color: '#34d399' },
  { id: 'cache', label: 'Cache de miniaturas', size: 1460, color: '#fbbf24', clearable: 'cache' },
  { id: 'lixeira', label: 'Lixeira', size: 720, color: '#f87171', clearable: 'lixeira' },
]

/** Espaço total reservado ao app, em MB. */
export const STORAGE_TOTAL = 16384

/** "há 12 min", "há 3 h", "ontem", "há 5 dias". */
export function ago(min: number): string {
  if (min < 60) return `há ${min} min`
  const h = Math.round(min / 60)
  if (h < 24) return `há ${h} h`
  const d = Math.round(h / 24)
  return d === 1 ? 'ontem' : `há ${d} dias`
}

export function formatSize(mb: number): string {
  return mb >= 1024 ? `${(mb / 1024).toFixed(1).replace('.', ',')} GB` : `${Math.round(mb)} MB`
}

export function folderPath(id: string): Folder[] {
  const out: Folder[] = []
  let f = folders.find((x) => x.id === id)
  while (f) {
    out.unshift(f)
    f = f.parentId ? folders.find((x) => x.id === f!.parentId) : undefined
  }
  return out
}

/** Notas de uma pasta e de todas as subpastas dela. */
export function notesUnder(folderId: string, all: Note[]): Note[] {
  const ids = new Set<string>([folderId])
  let grew = true
  while (grew) {
    grew = false
    for (const f of folders) if (f.parentId && ids.has(f.parentId) && !ids.has(f.id)) {
      ids.add(f.id)
      grew = true
    }
  }
  return all.filter((n) => ids.has(n.folderId))
}
