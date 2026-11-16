# Notas+ — Especificação completa

App de notas para Android (foco em tablet com caneta, ex.: Xiaomi Pad 7), com código e visual próprios.
Objetivo: ter **tudo o que o Samsung Notes tem** + os pedidos da comunidade + as melhorias listadas aqui.

Regras gerais de produto:
- **Visual limpo e organizado**: barra de ferramentas enxuta; funções avançadas escondidas até serem usadas;
  configurações divididas por seções (menu lateral no tablet, lista no celular).
- **Offline primeiro**: tudo funciona sem internet e sem conta.
- **IA 100% no aparelho**: gratuita, ilimitada, sem enviar dados para fora.
- **Nada é apagado sem confirmação**; importações e restaurações **juntam**, não substituem (salvo escolha explícita).
- Não copiar código, desenhos, ícones ou marcas do Samsung Notes ou de outros apps.

---

## 1. Organização

### 1.1 Pastas
- Pastas e subpastas ilimitadas; ordem manual (arrastar) ou por nome/data/cor; fixar no topo.
- Personalização: **cor** (paleta + cor livre/hex), **ícone** (biblioteca ou emoji), imagem de fundo opcional.
- Subpasta herda ou não a cor/ícone da pasta-mãe.
- Pasta bloqueada (senha/biometria).
- Capa padrão por pasta: notas novas nascem com a capa/cor da pasta.
- Cor da pasta aparece na lista, na barra lateral e nas abas.

### 1.2 Capas das notas
- Cor sólida ou gradiente; galeria de capas próprias (couro, tecido, kraft, aquarela, minimalistas...).
- Imagem do usuário (galeria/câmera) com recorte, posição, escurecer/clarear, desfoque, filtro.
- Bancos de fotos gratuitos (Unsplash e Pixabay, com chave de API).
- Primeira página como capa (padrão para PDF).
- Título/subtítulo na capa (fonte, cor, posição) e etiqueta/adesivo.
- Formato caderno (lombada/sombra) ou plano; aplicar capa em várias notas; salvar capa personalizada.

### 1.3 Tela inicial e navegação
- Seção **"Continuar lendo"** (últimos documentos + página onde parou + progresso).
- Visualizações: grade, galeria, lista, colunas, **linha do tempo**.
- Favoritos com duas abas: **notas favoritas** e **páginas favoritas**.
- Etiquetas (#hashtags), busca global (texto digitado, escrita à mão reconhecida, OCR de imagens/PDF, transcrições).
- Lixeira com restauração; arquivar.
- **Galeria de conteúdo**: todas as fotos, áudios, PDFs, links e adesivos de todas as notas, com filtros.
- **Abas** de notas abertas (estilo navegador) e **várias janelas** (tela dividida/janela flutuante do Android).
- **Duas notas diferentes lado a lado** dentro do app, arrastando conteúdo entre elas.
- **Gerenciamento em massa**: selecionar várias notas/pastas e mover, copiar, etiquetar, mudar capa, exportar ou excluir de uma vez;
  navegação de arquivos embutida (caminho/breadcrumb), arrastar notas entre pastas.
- **Compartilhar** qualquer nota, caderno, página ou seleção por qualquer app do aparelho (PDF, imagem, texto, Word).

### 1.4 Segurança
- Bloquear notas, pastas e **o app inteiro** (biometria/PIN); bloquear após X min em segundo plano;
  esconder conteúdo na tela de apps recentes.
- Notas bloqueadas nunca aparecem em widget, papel de parede, notificação ou exportação sem desbloquear.

---

## 2. Tipos de nota

### 2.1 Caderno (escrita à mão, páginas, PDF)
Ver seções 3 a 6.

### 2.2 Nota rápida (estilo Google Keep)
- Grade de cartões de tamanhos variados (ou lista); fixar; cores e fundos; etiquetas; arquivar; lixeira.
- **Listas com checkbox**: item marcado vai para "concluídos" (recolhível); arrastar para reordenar;
  recuo (subitens); desmarcar todos / apagar concluídos; barra de progresso no cartão;
  converter texto ↔ lista.
- **Lembretes** por data/hora com repetição; tela central com **todos os lembretes** (editar/adiar/cancelar em lote).
- Imagens, desenho rápido, gravação de voz (com transcrição local).
- Compartilhar como texto (☐/☑). Converter nota rápida em caderno.
- Criação rápida: botão "+", widget e bloco nas Configurações rápidas do Android.

---

## 3. Escrita e canetas

### 3.1 Ferramentas
- Tipos: caneta, caneta-tinteiro, lápis, pincel, marcador, marca-texto, caligrafia, **neon (brilho)**,
  **tinta que desaparece**, caneta laser (apresentação).
- **Todos os pincéis do modo desenho** (aquarela, óleo, giz de cera, aerógrafo, esfumar...) também disponíveis na escrita normal.
- Borracha: por traço, por área, **rabiscar por cima para apagar** (desligável).
- Laço: selecionar, mover, redimensionar, girar, copiar, recortar; **mudar cor/espessura/transparência de
  traços já escritos**; converter seleção em texto; compartilhar seleção como imagem.
- Desfazer/refazer; desenhar com o dedo liga/desliga; rejeição de palma.

### 3.2 Estabilização e qualidade do traço (referência de qualidade: StarNote)
- Suavização 0–10, aplicada **durante** a escrita (sem "pulo" ao soltar), com **proteção de cantos**.
- Valor por ferramenta.
- **Baixa latência**: renderização em front buffer (androidx.graphics.lowlatency) + **previsão de movimento**
  (MotionEventPredictor) + uso de todos os pontos históricos do MotionEvent.
- Curva de pressão ajustável com gráfico e prévia; espessura mín/máx; afinamento no início/fim.
- Linha reta automática (segurar no fim do traço) e reconhecimento de formas.
- Área de teste ao vivo nas configurações.

### 3.3 Cores e presets
- Paletas personalizadas (salvar/editar/reutilizar em todas as ferramentas), seletor completo, conta-gotas.
- **Presets de caneta** (tipo + cor + espessura) = canetas favoritas.

### 3.4 Menu circular na ponta da caneta (referência: vídeo do Samsung Notes)
- Abre **onde a ponta da caneta está**: botão lateral da caneta, toque longo com a caneta parada (opcional),
  ou pela bolinha de atalhos.
- Disco com a caneta atual no centro + **prévia ao vivo** do traço; ícones para trocar ferramenta; "+" salva preset.
- **Anel de cores** ao redor (cores salvas + seletor livre + conta-gotas + recentes).
- **Arcos na borda**: girar para ajustar **espessura** e **transparência**; etiqueta com o valor numérico.
- **Carrossel em arco** com os tipos de caneta.
- Posição inteligente (longe das bordas e da palma; mão esquerda/direita); tamanho ajustável;
  fecha ao começar a escrever ou tocar fora.

### 3.5 Lupa de escrita (zoom box)
- Faixa ampliada embaixo; escreve grande, entra pequeno na página; avança sozinha; **barra de ferramentas própria**.

### 3.6 Guias inteligentes
- Ao mover/redimensionar elementos: alinhamento com bordas/centros de outros elementos, centro da página,
  margens; **espaçamento igual** com medida; mesmo tamanho; **ímã (snap)**; ângulos 0/45/90 ao girar.
- Ao escrever: pauta temporária em página em branco; linhas retas grudam em H/V/45° e em pontas de outras linhas.
- Liga/desliga; desligar só o ímã; segundo dedo desliga temporariamente; cor/intensidade; grade opcional.
- Nunca aparecem na exportação/impressão.

### 3.7 Régua, esquadro e transferidor.

---

## 4. Conteúdo dentro da página
- Texto digitado com formatação: negrito, itálico, sublinhado, tamanho, cor, alinhamento, listas, checklist,
  **espaçamento entre linhas**; **Markdown que formata enquanto digita** (títulos, **destaques/callouts**, links, quebras de página, **:emoji:**); **fontes personalizadas** (importar TTF/OTF).
- Tabelas; **fórmulas matemáticas (LaTeX)**; **código com destaque de sintaxe**.
- Imagens (galeria, câmera, bancos de fotos), recortar, girar, **espelhar**, transparência.
- **Travar elementos** na página (imagens, adesivos, caixas de texto, fitas).
- **Agrupar e organizar elementos** (agrupar/desagrupar, trazer para frente/enviar para trás, alinhar).
- Formas com preenchimento: sólido, transparente, **degradê, padrões**; editáveis após desenhar.
- **Fita**: decorativa e **fita de estudo** (esconde respostas, revela ao "descolar").
- **Post-its escrevíveis** (cor e tamanho).
- **Adesivos**: biblioteca com pacotes, favoritos, busca, **importação em lote** (PNG/WebP/zip).
- Áudio, arquivos anexos, **vídeo** (gravar/anexar, toca na nota), desenho em tela separada.
- **Gravação da tela da nota com áudio** (aula explicada).
- Recortes da web (compartilhar do navegador → nota com texto, imagens e link).

---

## 5. Páginas

### 5.1 Básico
- Estilos: pautada, quadriculada, pontilhada, em branco, Cornell, duas colunas, **pauta musical**, **isométrico**.
- Vários **tamanhos de papel** (A3/A4/A5/A6, Carta, Ofício, B5, personalizados) e orientação.
- Rolagem **vertical**, **horizontal** (como livro) ou **página a página**; layout de livro (simples, dupla, com capa).
- **Duas páginas lado a lado.**
- **Tela infinita** opcional por caderno.
- Zoom até **1000%**.
- **Modo escuro que inverte o documento** (além da interface); **modo OLED**.
- Girar páginas e PDFs; copiar/mover páginas entre notas; **juntar notas**.
- **Localizador de páginas**: grade de miniaturas (simples ou dupla), reorganizar/copiar/excluir em lote.
- **Barra de rolagem rápida com miniaturas.**
- **Inserir espaço no meio da página** (arrastar para abrir espaço, inclusive no meio de um PDF).

### 5.2 Estender a página para os lados
- Arrastar a borda esquerda/direita de qualquer página (nota ou PDF) para ganhar área em branco.
- O conteúdo original (PDF/escrita) não muda de posição nem de tamanho.
- Extensão por página; recolher se a área estiver vazia; conteúdo escrito na área extra é salvo com a página.
- **PENDENTE (perguntar ao usuário):** também para cima/baixo? Na exportação PDF, incluir a área extra
  (ou perguntar na hora)? Cor da área extra igual ao fundo ou diferente?

### 5.3 Marcadores e leitura
- **Páginas favoritas** (nome e cor), painel de marcadores no documento, viram marcadores do PDF exportado.
- **"Onde eu parei"** automático (página, rolagem, zoom), barra de progresso por PDF.
- **Marcador de leitura manual** (fita de livro) + botão "Ir para o marcador".

### 5.4 Pontos de ligação (links)
- Selecionar trecho (texto do PDF, laço em escrita/desenho/imagem) → **"Criar ponto de ligação"** → navegar → **"Ligar aqui"**.
- Liga trechos na mesma página, em outra página, em outro PDF ou em outra nota. **Bidirecional.**
- Marcador ● na margem; toque abre cartão de prévia (vários links listados); botão "Voltar".
- Nome/cor por ligação; painel "Ligações" por documento; ligações quebradas ficam cinza.
- **Link para site** (URL) em qualquer texto/área/imagem.
- **Links existentes dentro de PDFs importados funcionam** (internos e externos).
- Índice clicável e abas laterais em planejadores usam o mesmo mecanismo.
- Na exportação PDF, links internos viram links clicáveis.

### 5.5 Camadas, índice
- **Camadas**: escrita, imagens e outros conteúdos gerenciados independentemente (mostrar/ocultar/travar/ordem).
- **Índice / sumário** navegável para notas longas.

---

## 6. PDF
- Importar PDF e anotar; **grifar/sublinhar/riscar texto**; **comentários**; busca no texto.
- **Filtros de cor** (inverter, sépia, contraste, brilho) mantendo fotos com cor real.
- PDF com senha: pede uma vez e oferece salvar versão desbloqueada.
- **Desbloquear PDFs em lote** (Ferramentas → Desbloquear PDFs): adicionar arquivos/pastas sem limite,
  uma senha, escolher destino (pasta do aparelho e/ou pasta do app), progresso, relatório (✅/❌/⚠️),
  tentar falhas com outra senha, originais nunca alterados, senha não guardada (opcional: lembrar, criptografada).
  Só com a senha correta (não é quebra de senha).
- Exportação: **PDF vetorial** (texto selecionável, links, marcadores), em **qualidade total**,
  confiável para arquivos grandes (página a página, com progresso); também imagem, texto, Word, PowerPoint.
- Exportação de pastas **em lote**.
- Imprimir (framework de impressão do Android).
- Trechos de PDF colados nas notas.

---

## 7. Modelos e planejadores
- **Galeria de modelos** (ao criar nota ou página): abas Recentes · Favoritos · Planejadores · Produtividade ·
  Finanças · Saúde · Diário · Notas · Meus modelos; miniaturas reais; busca; favoritar.
- Planejadores: diário, semanal, mensal, anual, bloqueio de tempo.
- Produtividade: tarefas, prioridades (matriz), metas, projetos, trabalho, reuniões, cronograma Pomodoro.
- Finanças: orçamento, despesas, economia. Saúde/rotina: hábitos, bem-estar, refeições, rotinas.
- Diário/reflexão: diário, revisão semanal/mensal, gratidão.
- **Datas reais** (mês/ano escolhido, dias da semana, feriados nacionais).
- **Planejadores completos 2026/2027** com índice clicável e abas laterais (links internos).
- Personalização (cor de destaque, claro/escuro, início da semana, tamanho de papel).
- Modelo é fundo da página (borracha não apaga). Salvar página como modelo; importar PDFs de planners.
- Templates editáveis.
- **Loja de modelos** (fase 4): catálogo online de modelos, capas e pacotes de adesivos para baixar dentro do app
  (modelos próprios do projeto e, no futuro, de criadores parceiros com licença).
- **Todos os modelos são criados pelo projeto** (não usar arquivos de terceiros).

---

## 8. Foco (cronômetro)
- Modos: **Pomodoro** (25/5/15 ajustável, predefinições), **cronômetro livre** (conta para frente, voltas,
  sugere pausa), **temporizador** (contagem regressiva).
- Timer flutuante na nota, aba Foco, notificação (inclusive tela de bloqueio), widget.
- Avisos (som/vibração), iniciar próximo ciclo automaticamente, **modo foco** (Não perturbe), funciona em segundo plano.
- Sessão ligada a nota/tarefa; tarefas com estimativa de ciclos (🍅).
- Estatísticas (dia/semana/mês, sequência, por nota/pasta), exportar histórico.

---

## 9. Áudio, voz e leitura
- **Gravação sincronizada com a escrita** (tocar na escrita toca o áudio daquele momento; replay traço a traço).
- **Gravar aula com transcrição ao vivo** (referência: StarNote Pro):
  painel lateral/inferior/flutuante, rolagem automática com botão "ao vivo", marcas de tempo,
  destacar/marcar frases, busca, arrastar frase para a página;
  sincronização áudio ↔ escrita ↔ transcrição; resumo parcial durante a aula;
  ao final: resumo, tópicos, termos, prazos/tarefas (viram lembretes), perguntas (viram flashcards);
  separar quem fala; aba "Aula" anexada à nota; aviso de bateria baixa.
- **Ditado inteligente**: fala → texto na nota, com pontuação, maiúsculas e parágrafos automáticos;
  revisão final por IA local (títulos, listas, remove vícios de fala, corrige), original preservado;
  comandos de voz ("nova linha", "título", "item", "apagar última frase", "negrito", "parar ditado"), desligáveis;
  guardar áudio junto; modo reunião (quem fala) + resumo; vários idiomas; funciona em segundo plano.
- **Áudio do texto (ler em voz alta)**: documento inteiro / a partir desta página / só esta página /
  **selecionar área** (retângulo arrastado, várias áreas em sequência, ou tocar num parágrafo).
  Funciona com PDF de texto, PDF escaneado (OCR), escrita à mão (reconhecida) e texto digitado.
  Player com destaque do trecho lido e rolagem automática, velocidade 0,5x–3x, escolha de voz,
  segundo plano com controles na notificação, tocar numa frase pula para ela, salvar como arquivo de áudio,
  pular cabeçalhos/rodapés/números de página, lembrar onde parou. Usa TextToSpeech do Android.

---

## 10. IA (tudo no aparelho: gratuita, ilimitada, offline)
| Função | Tecnologia |
|---|---|
| Escrita à mão → texto; formas | ML Kit Digital Ink Recognition |
| OCR em imagens/PDF | ML Kit Text Recognition |
| Digitalizar documento | ML Kit Document Scanner |
| Traduzir | ML Kit Translation |
| Remover fundo de imagem | ML Kit Subject Segmentation |
| Transcrição de voz | SpeechRecognizer do Android (on-device) ou Whisper (whisper.cpp) |
| Resumir, corrigir, reescrever, formatar, título, perguntas | LLM local (Gemma via MediaPipe LLM Inference / LiteRT-LM) |
| Solucionador de matemática | reconhecimento local + módulo de cálculo próprio (passo a passo); casos complexos → LLM local |

- **"Pergunte às suas notas"** (estilo NotebookLM): perguntas sobre nota/pasta/todas, resposta com link para o trecho.
- Guia de estudo, resumo, FAQ, linha do tempo, glossário, **flashcards e simulados** (repetição espaçada),
  resumo falado, **mapa mental** editável.
- Melhor limpeza de caligrafia (endireitar linhas, alinhar).
- Busca na escrita à mão (indexação local).
- Modelos de linguagem: download opcional (0,5–3 GB), escolha leve/inteligente, aceitar licença Gemma.
- Botão **"Enviar para o NotebookLM"**: exporta PDF pesquisável e compartilha com o app NotebookLM ou salva no Drive.
  (NotebookLM não tem API gratuita; NÃO usar clientes não oficiais.)
- Opcional e desligado por padrão: Gemini na nuvem.

---

## 11. Tela inicial do Android, bloqueio e atalhos
- **Widget** de nota ou página específica (tamanho ajustável, atualização automática, setas de página,
  toque abre a nota, vários widgets, fundo/tema).
- Widget de lista (marcar itens no widget), widget de Pomodoro, widget "Continuar lendo".
- **Tela de bloqueio**: página como **papel de parede** (bloqueio/inicial/ambos), atualização automática;
  notificação fixa com a página. (Android não permite widget de terceiros na tela de bloqueio.)
- **Bolinha flutuante de atalhos** dentro do app: arrastável, gruda na borda, fica transparente ao escrever,
  menu radial com 4–8 atalhos configuráveis (canetas, borracha, dedo, zoom, Pomodoro, modo escuro do documento,
  marcar página, mais); jogar para o lado esconde e deixa um **traço** na borda (toque traz de volta);
  ocultar de vez; tamanho/transparência; só nas notas ou em todo o app.
- **Gestos configuráveis**: 4 dedos = modo foco (esconde todas as barras); 2 dedos = desfazer; 3 dedos = refazer;
  toque duplo na caneta = borracha. Teclas de volume passam página.
- Barra de ferramentas reorganizável, flutuante ou fixa em qualquer borda.

---

## 12. Backup, sincronização e importação

### 12.1 Cópia de segurança (tela com menu lateral, estilo StarNote)
- **Local**: hora da última cópia, automática diária, manual, importar, caminho `Documentos/<App>/backup`,
  guarda as 5 mais recentes, salvar cópia em outro local.
- **Nuvem — Google Drive**: vincular/desvincular conta Google, automática diária, Wi-Fi ou dados móveis,
  manual "Fazer agora" (sem escolher arquivo), pasta `Meu Drive/<App> Backup`,
  **restaurar mostrando data/hora/tamanho/aparelho do último backup**.
- Outros destinos: **WebDAV** (sem cadastro), Dropbox, OneDrive (exigem registro do app).
- **Restaurar = JUNTAR por padrão**: nota só no backup → adiciona; só no aparelho → mantém;
  mesma nota (mesmo UUID) → fica a versão com modificação mais recente; pastas/etiquetas juntadas;
  opção "Substituir tudo" com dupla confirmação; resumo "X adicionadas, Y atualizadas".
- Toda entidade tem **UUID** e **lastModifiedAt** (necessário para a junção).
- Backup inclui notas, pastas, capas, marcadores, ligações, posição de leitura, histórico Pomodoro, configurações.
- Código de referência que já funcionou: `referencia/backup/`.

### 12.2 Importar de outros apps (assistente com instruções por app)
- Samsung Notes (PDF/Word/PPT/imagem/texto; `.sdocx` best effort), Evernote (`.enex` completo),
  Google Keep (Takeout completo), Notion (Markdown/HTML zip), Obsidian/Joplin/Logseq (Markdown, `.jex`),
  OneNote (PDF/Word), GoodNotes (PDF; `.goodnotes` best effort), Notability (PDF; `.note` best effort),
  Noteshelf/Nebo/Squid/Xodo (PDF/Word), Apple Notes (PDF/texto), Xiaomi Notes/Simplenote/Standard Notes,
  arquivos comuns (PDF, DOCX, PPTX, imagens, TXT, MD, HTML).
- Lote/zip mantendo pastas; importa para pasta nova "Importado de X"; detecta duplicados;
  escrita que vier como imagem pode virar texto (IA local).

### 12.3 Exportar/importar configurações do app.

---

## 13. Extras
- Modo apresentação (TV/projetor, sem barras, caneta laser).
- Histórico de versões da nota.
- Visualização pelo navegador a partir do backup (fase 3).
- Créditos de bibliotecas/projetos de código aberto na tela "Sobre".

## 14. Fora do escopo (por enquanto)
- Colaboração em tempo real (exige servidor).
- Abrir nativamente notas antigas do Samsung Notes (formato fechado; migrar por PDF).
- App para computador (só visualização web, fase 3).
