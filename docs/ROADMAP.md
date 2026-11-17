# Roadmap — ordem de construção

Cada fase termina com um **APK testável**. Não avançar de fase com bugs graves abertos.
Detalhes de cada item: `docs/ESPECIFICACAO.md` (os números entre parênteses são as seções).

## Fase 0 — Fundação (antes de qualquer função)
- [x] Decidir caminho: **B** — o código do xnotes (MIT) virou a base própria do app (sem puxar atualizações dele).
- [x] Projeto Android (Kotlin + Jetpack Compose), minSdk 26, targetSdk 36, Gradle Kotlin DSL; pacote `com.app.cadernodigital`.
- [x] Interface inteira em pt-BR (idioma padrão).
- [x] Modo leitura (mais escuro / amarelado, com intensidade) + atalho na barra lateral.
- [x] Barra lateral nova com ícones, seções e cartão Aparência (ver `docs/DESIGN.md`).
- [x] **UUID + lastModifiedAt** em cada nota e tela infinita (no manifesto do arquivo); a restauração junta pelo UUID.
- [ ] UUID + lastModifiedAt nos demais itens persistidos (pastas, marcadores, etiquetas, lembretes, sessões de foco) quando forem criados.
- [ ] Formato de arquivo das notas (pacote por nota: metadados JSON + traços binários + anexos).
- [x] Assinatura release lida de `keystore.properties` (fora do Git). Falta criar a chave nova.
- [x] Tema (seguir o aparelho/claro/escuro/OLED, cor de destaque, Material You) e navegação base.

## Fase 1 — Base (o app já substitui o uso diário)
> Itens marcados com (xnotes) já vieram prontos da base e só precisam de revisão/ajuste visual.
- [ ] Pastas e subpastas com cor/ícone; lista de notas (grade/lista); busca simples; lixeira;
      seleção em massa (mover/copiar/excluir); compartilhar por qualquer app. (1.1, 1.3)
- [ ] Caderno com páginas: estilos de página, tamanhos de papel, rolagem vertical/horizontal. (5.1) (xnotes)
- [ ] Motor de escrita: pressão, baixa latência, previsão, **estabilização**, borracha (traço/área/rabisco),
      laço com edição de traços, desfazer/refazer, rejeição de palma, dedo liga/desliga. (3.1, 3.2)
- [x] **Menu circular na ponta da caneta**: botão lateral / toque duplo / botão na barra; ferramentas, cores, arcos de espessura e transparência, prévia ao vivo. (3.4)
- [x] Canetas favoritas em carrossel no menu circular, conta-gotas e abrir segurando a caneta parada (opcional). (3.3, 3.4)
- [ ] Zoom até 1000%; barra de rolagem rápida; localizador de páginas. (5.1) (xnotes)
- [ ] Texto digitado básico, imagens, formas simples. (4) (xnotes)
- [x] Importar PDF e anotar; exportar PDF (sempre pergunta a qualidade, máxima por padrão); imprimir. (6) (xnotes)
- [ ] Estender página para os lados; inserir espaço no meio. (5.2, 5.1) (xnotes)
- [x] Favoritos de página, "onde eu parei", marcador de leitura. (5.3)
- [x] Abas de notas abertas. (1.3)
- [x] Backup local com restauração por junção, automático diário, importar/salvar cópia. (12.1)
- [ ] Backup no Google Drive (precisa do ID de cliente OAuth Android do pacote `com.app.cadernodigital`). (12.1)
- [x] Bolinha flutuante de atalhos (arrastável, gruda na borda, esconde como tracinho, transparente ao escrever). (11)
- [x] Escolher os atalhos da bolinha (4 a 8, tamanho); toque com 4 dedos = modo foco (esconde as barras). (11)
- [x] Modo foco/Pomodoro (atalho "Foco" na bolinha). (8)

## Fase 2 — Produtividade e organização
- [x] Notas rápidas estilo Keep + lembretes. (2.2)
- [x] Planejadores com datas reais (anual/mensal/semanal/diário, feriados nacionais); galeria de modelos ao criar nota (xnotes). (7)
- [ ] Planejadores 2026/2027 com índice clicável e abas laterais; salvar página como modelo. (7)
- [x] Pontos de ligação: da seleção do laço ou do texto do PDF para outra página, outra nota (com página) ou site; volta (●) no destino; tocar segue; botão Voltar; painel "Ligações da nota"; ligações quebradas em cinza; links de PDFs importados funcionam (já vinha do xnotes). (5.4)
- [ ] Pontos de ligação: links internos clicáveis no PDF exportado; nome/cor editáveis depois de criada; volta entre notas só aparece quando a outra nota é aberta. (5.4)
- [x] Índice (sumário do PDF e, sem ele, títulos do texto digitado); tela infinita (.xcanvas); duas páginas lado a lado e layout de livro com capa (Exibir → Dupla / Com capa; rolagem horizontal página a página). (5.5, 5.1)
- [ ] Camadas por página (criar, ocultar, travar, reordenar, mover seleção para camada). (5.5)
- [ ] Formas com preenchimento/degradê/padrões; agrupar elementos; guias inteligentes; régua/esquadro/transferidor. (4, 3.6, 3.7)
- [ ] Fita (decorativa e de estudo), post-its, adesivos com importação em lote, travar e espelhar elementos. (4)
- [ ] Lupa de escrita; tinta neon e que desaparece. (3.5, 3.1)
- [x] PDF: grifar/sublinhar/riscar/ondulado no texto, comentário (nota) em cada marcação, filtros de cor só na exibição (inverter, sépia, contraste, brilho, manter imagens) — já vinham do xnotes; desbloquear PDFs em lote (Perfil → Desbloquear PDFs). (6)
- [ ] PDF: ao abrir um PDF com senha, pedir a senha na hora e oferecer salvar a versão desbloqueada; nota adesiva solta no PDF (fora de uma marcação). (6)
- [ ] Capas personalizadas; galeria de conteúdo; linha do tempo; duas notas lado a lado. (1.2, 1.3)
- [x] Cronômetro Foco (Pomodoro/livre/temporizador) + estatísticas. (8)
- [x] Widgets, papel de parede com nota, notificação fixa. (11)
- [x] Exportação em lote; exportar Word/PPT/imagem/texto. (6)
- [x] Bloqueio de app/pasta/nota. (1.4)

## Fase 3 — Voz e IA (tudo no aparelho)
- [x] Gravação sincronizada com a escrita + replay. (9)
- [x] Áudio do texto (TTS) com seleção por área. (9)
- [x] Escrita → texto, formas, OCR, busca na escrita à mão. (10)
- [x] Digitalizar documento com a câmera (ML Kit) → nota PDF. (10)
- [x] Traduzir; remover fundo. (10)
- [x] Ditado inteligente. (9)
- [x] Gravar aula com transcrição ao vivo + resumos. (9)
- [x] LLM local: resumir, corrigir, formatar, "Pergunte às suas notas", flashcards/simulados, mapa mental. (10)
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
