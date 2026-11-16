# Roadmap — ordem de construção

Cada fase termina com um **APK testável**. Não avançar de fase com bugs graves abertos.
Detalhes de cada item: `docs/ESPECIFICACAO.md` (os números entre parênteses são as seções).

## Fase 0 — Fundação (antes de qualquer função)
- [ ] Decidir caminho: **A** (do zero) ou **B** (partir do xnotes, MIT: github.com/shardulvs/xnotes-android).
      Para B: clonar, ler a arquitetura, compilar, avaliar se comporta o modelo de dados abaixo.
- [ ] Projeto Android (Kotlin + Jetpack Compose), minSdk 29, targetSdk atual, Gradle Kotlin DSL.
- [ ] Modelo de dados com **UUID + lastModifiedAt** em tudo (Room): pasta, nota, página, camada, traço/elemento,
      ligação, marcador, etiqueta, lembrete, sessão de foco.
- [ ] Formato de arquivo das notas (pacote por nota: metadados JSON + traços binários + anexos).
- [ ] Assinatura release configurada via `keystore.properties` (fora do Git).
- [ ] Tema (claro/escuro/OLED, cor de destaque, Material You) e navegação base.

## Fase 1 — Base (o app já substitui o uso diário)
- [ ] Pastas e subpastas com cor/ícone; lista de notas (grade/lista); busca simples; lixeira;
      seleção em massa (mover/copiar/excluir); compartilhar por qualquer app. (1.1, 1.3)
- [ ] Caderno com páginas: estilos de página, tamanhos de papel, rolagem vertical/horizontal. (5.1)
- [ ] Motor de escrita: pressão, baixa latência, previsão, **estabilização**, borracha (traço/área/rabisco),
      laço com edição de traços, desfazer/refazer, rejeição de palma, dedo liga/desliga. (3.1, 3.2)
- [ ] Canetas, paletas, presets; **menu circular na ponta da caneta**. (3.3, 3.4)
- [ ] Zoom até 1000%; barra de rolagem rápida; localizador de páginas. (5.1)
- [ ] Texto digitado básico, imagens, formas simples. (4)
- [ ] Importar PDF e anotar; exportar PDF em qualidade total; imprimir. (6)
- [ ] Estender página para os lados; inserir espaço no meio. (5.2, 5.1)
- [ ] Favoritos de página, "onde eu parei", marcador de leitura. (5.3)
- [ ] Abas de notas abertas. (1.3)
- [ ] **Backup local + Google Drive com restauração por junção** (reaproveitar `referencia/backup/`). (12.1)
- [ ] Bolinha flutuante de atalhos; gestos básicos; modo foco. (11)

## Fase 2 — Produtividade e organização
- [ ] Notas rápidas estilo Keep + lembretes. (2.2)
- [ ] Galeria de modelos + planejadores com datas reais. (7)
- [ ] Pontos de ligação (bidirecionais, entre PDFs/notas, links para sites, links de PDFs importados). (5.4)
- [ ] Camadas; índice; tela infinita; duas páginas lado a lado; layout de livro. (5.5, 5.1)
- [ ] Formas com preenchimento/degradê/padrões; agrupar elementos; guias inteligentes; régua/esquadro/transferidor. (4, 3.6, 3.7)
- [ ] Fita (decorativa e de estudo), post-its, adesivos com importação em lote, travar e espelhar elementos. (4)
- [ ] Lupa de escrita; tinta neon e que desaparece. (3.5, 3.1)
- [ ] PDF: grifar/sublinhar/riscar texto, comentários, filtros de cor, desbloquear PDFs em lote. (6)
- [ ] Capas personalizadas; galeria de conteúdo; linha do tempo; duas notas lado a lado. (1.2, 1.3)
- [ ] Cronômetro Foco (Pomodoro/livre/temporizador) + estatísticas. (8)
- [ ] Widgets, papel de parede com nota, notificação fixa. (11)
- [ ] Exportação em lote; exportar Word/PPT/imagem/texto. (6)
- [ ] Bloqueio de app/pasta/nota. (1.4)

## Fase 3 — Voz e IA (tudo no aparelho)
- [ ] Gravação sincronizada com a escrita + replay. (9)
- [ ] Áudio do texto (TTS) com seleção por área. (9)
- [ ] Escrita → texto, formas, OCR, busca na escrita à mão. (10)
- [ ] Digitalizar documento; traduzir; remover fundo. (10)
- [ ] Ditado inteligente. (9)
- [ ] Gravar aula com transcrição ao vivo + resumos. (9)
- [ ] LLM local: resumir, corrigir, formatar, "Pergunte às suas notas", flashcards/simulados, mapa mental. (10)
- [ ] Solucionador de matemática; fórmulas LaTeX. (10, 4)
- [ ] Enviar para o NotebookLM. (10)

## Fase 4 — Importação e extras
- [ ] Assistente "Importar de outro app" (Evernote, Keep, Notion, Markdown, PDF/DOCX/PPTX, best effort .sdocx/.goodnotes/.note). (12.2)
- [ ] Backup WebDAV/Dropbox/OneDrive. (12.1)
- [ ] Recortes da web; vídeo na nota; gravação de tela da nota. (4)
- [ ] Fontes personalizadas; Markdown ao digitar; código com destaque. (4)
- [ ] Modo apresentação; histórico de versões; templates editáveis. (13, 7)
- [ ] Bancos de fotos Unsplash/Pixabay. (1.2)
- [ ] Visualização web a partir do backup. (13)
- [ ] Loja de modelos/capas/adesivos (catálogo online). (7)
