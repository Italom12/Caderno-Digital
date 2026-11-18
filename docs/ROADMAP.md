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
- [x] UUID + lastModifiedAt nos demais itens persistidos (pastas, marcadores, etiquetas, lembretes, sessões de foco) quando forem criados.
- [x] Formato de arquivo das notas: o `.xnote` já é o pacote por nota — um zip com `manifest.json` (metadados, `uuid`/`lastModifiedAt`, páginas, itens e traços), anexos como entradas próprias (`assets/` imagens, áudios, vídeos, PDF de origem, modelos) e o texto/marcações em entradas à parte. Os traços ficam como amostras numéricas dentro do manifesto comprimido, não num binário separado (decisão mantida: grava em fluxo, sem montar o arquivo na memória).
- [x] Assinatura release lida de `keystore.properties` (fora do Git). Falta criar a chave nova.
- [x] Tema (seguir o aparelho/claro/escuro/OLED, cor de destaque, Material You) e navegação base.

## Fase 1 — Base (o app já substitui o uso diário)
> Itens marcados com (xnotes) já vieram prontos da base e só precisam de revisão/ajuste visual.
- [x] Pastas e subpastas com cor/ícone; lista de notas (grade/lista); busca simples; lixeira;
      seleção em massa (mover/copiar/excluir); compartilhar por qualquer app. (1.1, 1.3)
- [x] Caderno com páginas: estilos de página, tamanhos de papel, rolagem vertical/horizontal. (5.1) (xnotes)
- [x] Motor de escrita: pressão, baixa latência, previsão, **estabilização**, borracha (traço/área/rabisco),
      laço com edição de traços, desfazer/refazer, rejeição de palma, dedo liga/desliga. (3.1, 3.2)
- [x] **Menu circular na ponta da caneta**: botão lateral / toque duplo / botão na barra; ferramentas, cores, arcos de espessura e transparência, prévia ao vivo. (3.4)
- [x] Canetas favoritas em carrossel no menu circular, conta-gotas e abrir segurando a caneta parada (opcional). (3.3, 3.4)
- [x] Zoom até 1000% (vai a 1600%); barra de rolagem rápida; localizador de páginas. (5.1) (xnotes)
- [x] Texto digitado básico, imagens, formas simples. (4) (xnotes)
- [x] Importar PDF e anotar; exportar PDF (sempre pergunta a qualidade, máxima por padrão); imprimir. (6) (xnotes)
- [x] Estender página nas 4 direções (botão Margens) e perguntar na exportação PDF; inserir espaço no meio. (5.2, 5.1) (xnotes)
- [x] Estender a página arrastando a borda (Margens → "Arrastar as bordas": alças nos 4 lados; puxar estende, empurrar recolhe). (5.2)
- [x] Previsão de movimento da caneta (`androidx.input:input-motionprediction`) como opção **experimental desligada por padrão** (Configurações → "Previsão do traço (experimental)"): desenha só a ponta prevista no front buffer, nunca grava pontos previstos; sem a opção o caminho da tinta não muda. Falta medir com o tablet e a caneta em mãos antes de pensar em ligar por padrão. (3.2)
- [x] Favoritos de página, "onde eu parei", marcador de leitura. (5.3)
- [x] Abas de notas abertas. (1.3)
- [x] Backup local com restauração por junção, automático diário, importar/salvar cópia. (12.1)
- [x] Backup no Google Drive: pronto no código (vincular, fazer agora, restaurar juntando com data/tamanho/aparelho, junto do automático, só Wi-Fi); falta só a chave do dono (docs/CHAVES.md). (12.1)
- [x] Bolinha flutuante de atalhos (arrastável, gruda na borda, esconde como tracinho, transparente ao escrever). (11)
- [x] Escolher os atalhos da bolinha (4 a 8, tamanho); toque com 4 dedos = modo foco (esconde as barras). (11)
- [x] Modo foco/Pomodoro (atalho "Foco" na bolinha). (8)

## Fase 2 — Produtividade e organização
- [x] Notas rápidas estilo Keep + lembretes. (2.2)
- [x] Planejadores com datas reais (anual/mensal/semanal/diário, feriados nacionais); galeria de modelos ao criar nota (xnotes). (7)
- [x] Planejador completo do ano (2026, 2027 ou qualquer ano): capa, índice clicável, 12 meses, semanas e dias opcionais, abas laterais dos meses (áreas de toque guardadas no modelo de cada página); salvar página como modelo (menu da página → "Salvar como modelo" → Meus modelos). (7)
- [x] Pontos de ligação: da seleção do laço ou do texto do PDF para outra página, outra nota (com página) ou site; volta (●) no destino; tocar segue; botão Voltar; painel "Ligações da nota"; ligações quebradas em cinza; links de PDFs importados funcionam (já vinha do xnotes). (5.4)
- [x] Pontos de ligação: links clicáveis no PDF exportado (salto para a página e sites); nome/cor editáveis depois (lápis no cartão/painel, as duas pontas da mesma nota); a ponta na outra nota é gravada direto no arquivo dela na hora (a fila no aparelho fica de reserva). (5.4)
- [x] Índice (sumário do PDF e, sem ele, títulos do texto digitado); tela infinita (.xcanvas); duas páginas lado a lado e layout de livro com capa (Exibir → Dupla / Com capa; rolagem horizontal página a página). (5.5, 5.1)
- [x] Camadas por página nas notas com páginas (criar, renomear, ocultar, travar, reordenar arrastando ou por Subir/Descer, apagar com confirmação — os itens vão para a camada de baixo —, camada ativa, "Mover para a camada…" no menu do laço). Painel: Exibir → Camadas, ou toque longo na página → Camadas. Tudo entra no desfazer; arquivos antigos abrem com uma camada só; exportar PDF pergunta se inclui as ocultas. (5.5)
- [ ] Camadas: limites conhecidos — marca-texto é composto ao vivo por cima de toda a tinta (como já era, ignora a ordem das camadas, mas respeita ocultar); inserir/tirar espaço fica bloqueado em página com camada oculta; exportar imagem/Word e compartilhar páginas saem só com as visíveis; tela infinita (.xcanvas) não tem camadas; desenhar com todas as camadas travadas cria traços já travados. (5.5)
- [x] Fita de estudo (descola com um toque) e fita decorativa (não descola, sai na exportação); post-its (cor e tamanho, escrevíveis); adesivos com importação em lote (várias imagens ou um .zip); travar e espelhar elementos (já existiam). (4)
- [x] Biblioteca de adesivos com pacotes, favoritos e busca (Inserir → Adesivos): filtro por pacote e favoritos, busca sem acento por nome/etiquetas, renomear, remover com confirmação, "Mais na loja". (4)
- [x] Capas personalizadas: "Criar capa" (cor sólida, degradê ou imagem com recorte/zoom/posição, desfoque, escurecer/clarear, lombada ou plana, título e subtítulo) e "Mudar capa…" em várias notas de uma vez pelo explorador. (1.2)
- [x] Capas: fonte do título (fontes do app e importadas), cor livre do título e do fundo, posição livre do título (arrastar na prévia ou réguas), filtros da imagem (preto e branco, sépia, contraste). (1.2)
- [ ] Capas: bancos de fotos (Unsplash/Pixabay) — adiado a pedido do dono. (1.2)
- [x] Galeria de conteúdo (Armazenamento → Galeria de conteúdo): imagens, áudios, PDFs e links de todas as notas, com filtros, busca e toque abrindo a nota na página; leitura em segundo plano com cache. (1.3)
- [x] Linha do tempo (aba Notas) e duas notas lado a lado (explorador → selecionar 2 notas → "Abrir lado a lado", tela dividida do editor). (1.3)
- [x] PDF: grifar/sublinhar/riscar/ondulado no texto, comentário (nota) em cada marcação, filtros de cor só na exibição (inverter, sépia, contraste, brilho, manter imagens) — já vinham do xnotes; desbloquear PDFs em lote (Perfil → Desbloquear PDFs). (6)
- [x] PDF com senha ao importar: pede a senha na hora (em vez de recusar), cria a nota com a cópia desbloqueada (original intacto, senha não guardada) e oferece salvar também a cópia sem senha. (6)
- [x] PDF: pede a senha ao inserir páginas de um PDF protegido numa nota (insere a cópia desbloqueada, senha não guardada); nota adesiva solta como item próprio da página (toque longo → "Nota adesiva aqui": ícone que abre o texto, cor, apagar com confirmação, desfazer; sai no PDF exportado como nota). (6)
- [x] Formas com preenchimento liso/transparente (xnotes), **degradê** (linear e radial) e **padrões** (hachura, xadrez, pontos, grade), editáveis depois na seleção; agrupar/desagrupar elementos (xnotes). (4)
- [x] Guias inteligentes: ímã de alinhamento a bordas/centros dos outros elementos e da página ao mover e redimensionar; ângulos de 45° ao girar. (3.6)
- [x] Guias inteligentes: espaçamento igual (com a medida do vão em cm), mesmo tamanho ao redimensionar e margens espelhadas; degradê (linear/radial) e padrões desenhados na tela infinita (GL). (3.6, 4)
- [x] Régua (xnotes), **esquadros de 45° e 30/60°** e **transferidor**: arrastáveis e giratórios, a caneta encosta e traça reto (ou em arco), com medida em cm e graus. (3.7)
- [x] Lupa de escrita nas notas com páginas: faixa ampliada no rodapé, escreve grande e entra pequeno, avanço automático, nova linha, ampliação e barra própria. (3.5)
- [x] Tinta neon (brilho) e tinta que desaparece (xnotes). (3.1)
- [x] Lupa de escrita na tela infinita (item Lupa na barra ou toque longo → Lupa de escrita): faixa ampliada, avanço automático, nova linha, ampliação, rola a tela; a folha é a largura à vista ao abrir. (3.5)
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
- [x] Solucionador de matemática no aparelho: pelo laço (lê a escrita com o ML Kit) ou Inserir → Resolver conta; contas, potências, raízes, trigonometria (graus/radianos), log, %, fatorial e equações de 1º e 2º grau (Bhaskara) com passo a passo em pt-BR; insere como texto ou fórmula. Fórmulas LaTeX: Inserir → Fórmula (LaTeX) com atalhos e prévia (com o cursor no texto digitado vira fórmula editável; fora dele, imagem). (10, 4)
- [x] Solucionador: sistemas lineares 2×2/3×3 (Cramer, com impossível/indeterminado), 3º grau (raiz racional + Briot-Ruffini, ou Cardano com aviso de aproximado), x no denominador (descarta raízes que zeram o denominador); fórmula inserida como imagem guarda o LaTeX e reabre o editor ao ser tocada. (10, 4)
- [ ] Solucionador: grau 4+, x dentro de funções (sen x, √x, 2^x) e casos complexos pelo LLM local. (10)
- [x] Enviar para o NotebookLM (explorador → Compartilhar → "Enviar para o NotebookLM…"): PDF ou texto pelo compartilhamento do Android, direto no app oficial quando instalado; sem API nem cliente não oficial. (10)

## Fase 4 — Importação e extras
- [x] Assistente "Importar de outro app": Keep (Takeout → notas rápidas), Evernote (.enex), Notion/Obsidian/Logseq (Markdown/HTML zip, mantém pastas), Joplin (.jex), PDF, Word, PowerPoint, TXT; pula duplicados. (12.2)
- [x] Importar imagens soltas no assistente: .png/.jpg/.webp viram uma nota com a imagem; num zip, as imagens de uma mesma pasta viram uma nota só, uma por página (ordem natural de nome); pula duplicados. (12.2)
- [ ] Importar anexos; formatos fechados (.sdocx/.goodnotes/.note) — hoje o assistente pede para exportar em PDF. (12.2)
- [x] Backup WebDAV (Nextcloud/ownCloud/Koofr/servidor próprio): endereço/usuário/senha cifrada no Keystore, testar, enviar agora, restaurar juntando, junto do backup automático. (12.1)
- [ ] Backup Dropbox/OneDrive (precisam de chave de app do dono) — adiado a pedido do dono. (12.1)
- [x] Recortes da web: compartilhar link/texto (text/plain) → nota rápida ou caixa de texto com link clicável na nota aberta; imagens (image/*, uma ou várias) → nova nota ou inserir na nota aberta. Só título/URL do compartilhamento, nada é baixado. (4)
- [x] Vídeo na nota (cadernos): Inserir → Vídeo… copia o vídeo para dentro do .xnote (campo opcional `video` na imagem), cartão com o primeiro quadro e a duração, toque com o dedo abre o player em tela cheia (VideoView); limite de 300 MB, aviso acima de 100 MB. (4)
- [ ] Vídeo na tela infinita (.xcanvas): o formato do canvas ainda não guarda o vídeo (um cartão colado lá vira só a imagem). (4)
- [x] Gravação da tela da nota com áudio do microfone (Inserir → Gravar a tela; Android 10+): MediaProjection + MediaRecorder, permissão pedida na hora, salva em Filmes/Caderno Digital, para pela notificação ou pelo menu. Precisa de teste no aparelho. (4)
- [x] Fontes personalizadas (importar TTF/OTF, listar, remover com confirmação); Markdown ao digitar; código com destaque (tree-sitter). (4)
- [x] Modo apresentação: tela cheia, laser, caneta temporária, toque/volume/teclas/botão da caneta, tela externa com controles no tablet. (13)
- [x] Histórico de versões dos cadernos (uma por X min, limites configuráveis, miniatura, "Restaurar como cópia"). (13)
- [x] Histórico de versões e apresentação para telas infinitas (.xcanvas): versões a cada salvamento automático (mesmas regras), miniatura do conteúdo, "Restaurar como cópia"; apresentação com a visão geral e depois um quadro por ponto de navegação. (13)
- [x] Templates editáveis: Perfil → Loja → Editar modelos; nome, cor das linhas e de destaque, espessura e os parâmetros do .xtemplate (espaçamento, quantidades, cores) com prévia; salva como modelo novo (o original não muda). (7)
- [ ] Bancos de fotos Unsplash/Pixabay — adiado a pedido do dono. (1.2)
- [x] Visualização web: Perfil → Exportar site gera um .zip com um site estático das notas escolhidas (index.html com busca, uma página por nota com as páginas em imagem e o texto), abre offline em qualquer navegador; notas bloqueadas não entram. (13)
- [x] Loja (Perfil → Loja): pacotes próprios embutidos (Estudos, Rotina, Finanças, Capas geométricas, Marcadores, Etiquetas, Clima e humor — adesivos desenhados por código); instalar adiciona à biblioteca de modelos/adesivos; suporte a catálogo online opcional (`LOJA_CATALOGO_URL`, formato em docs/LOJA.md). (7)
- [ ] Publicar um catálogo online real da loja (nenhum está no ar ainda). (7)
