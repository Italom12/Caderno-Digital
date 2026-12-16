<h1 align="center">Caderno Digital</h1>

<p align="center">
  App Android de notas para <b>tablet com caneta</b>: escrita à mão com baixa latência, PDF,
  organização, voz e <b>IA rodando no próprio aparelho</b>. Funciona offline, não exige conta e é todo em português.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Kotlin-2.2-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin 2.2" />
  <img src="https://img.shields.io/badge/Jetpack_Compose-Material_3-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/C%2B%2B-JNI_(PDFium)-00599C?style=flat-square&logo=cplusplus&logoColor=white" alt="C++ JNI" />
  <img src="https://img.shields.io/badge/IA-ML_Kit_%C2%B7_MediaPipe-FF6F00?style=flat-square&logo=google&logoColor=white" alt="ML Kit e MediaPipe" />
</p>

<!--
## Telas

Adicione os prints em docs/prints/ e descomente:

<p align="center">
  <img src="docs/prints/editor.png" width="90%" alt="Editor com escrita à mão sobre um PDF" />
</p>
<p align="center">
  <img src="docs/prints/inicio.png" width="32%" alt="Tela inicial" />
  <img src="docs/prints/menu-circular.png" width="32%" alt="Menu circular da caneta" />
  <img src="docs/prints/planejador.png" width="32%" alt="Planejador anual" />
</p>
-->

## Funcionalidades

**Escrita**
- Tinta com pressão, baixa latência (front buffer), estabilização do traço e previsão de movimento (experimental).
- Menu circular na ponta da caneta com ferramentas, cores, espessura e canetas favoritas.
- Tinta neon e tinta que desaparece, formas que se ajustam sozinhas, formas com degradê e padrões.
- Régua, esquadros e transferidor. Guias inteligentes de alinhamento, espaçamento e tamanho.
- Lupa de escrita: escreve grande numa faixa ampliada e o texto entra pequeno na página.
- Camadas por página, página que se estende nas quatro direções, tela infinita e zoom até 1600%.

**PDF e documentos**
- Importar e anotar PDF (inclusive com senha), com grifar, sublinhar e comentários. Exportação com links clicáveis.
- Pontos de ligação entre páginas, notas e sites.
- Exportar para PDF, Word, PowerPoint, imagem, texto e site estático.
- Importar do Keep, Evernote, Notion, Obsidian, Logseq e Joplin.

**Organização**
- Pastas com cor e ícone, etiquetas, favoritos, abas, linha do tempo e duas notas lado a lado.
- Planejadores com datas reais e feriados nacionais, notas rápidas com lembretes e Pomodoro.
- Capas personalizadas, biblioteca de adesivos e uma loja com pacotes próprios (desenhados por código).
- Histórico de versões, bloqueio por senha ou biometria, widgets e modo apresentação.

**Voz e IA (tudo no aparelho)**
- Reconhecimento de escrita à mão, OCR, busca na escrita, tradução e remoção de fundo (ML Kit).
- Digitalizar documentos com a câmera.
- Gravação sincronizada com a escrita, transcrição ao vivo e leitura em voz alta.
- LLM local (Gemma via MediaPipe) para resumir, corrigir, gerar flashcards e mapas mentais e responder perguntas sobre as notas.
- Solucionador de matemática: lê a conta escrita à mão e resolve equações de até 3º grau e sistemas 2×2 e 3×3.

**Backup**
- Local, Google Drive (escopo `drive.file`) e WebDAV, sempre **juntando** os dados e nunca substituindo.

## Stack

| Camada | Tecnologias |
|---|---|
| App | Kotlin, Jetpack Compose (Material 3), Coroutines/Flow, WorkManager, Glance (widgets) |
| Tinta | Renderização própria em Canvas/OpenGL, `androidx.graphics` (front buffer), `input-motionprediction` |
| PDF | PDFium via **JNI (C++)**, PdfBox-Android |
| IA no aparelho | ML Kit (digital ink, OCR, scanner, tradução, segmentação), MediaPipe LLM Inference |
| Texto | CommonMark (Markdown), LaTeX, destaque de código com tree-sitter (C/JNI) |
| Nuvem | Google Identity + Drive REST v3, WebDAV |
| Protótipo web | React 19, Vite, Tailwind CSS 4, Framer Motion (`web/`) |

**Formato dos dados:** cada nota é um arquivo `.xnote` (zip com `manifest.json`) numa pasta do usuário.
Pastas, etiquetas, lembretes e o restante ficam num banco à parte. Todo item tem `uuid` e
`lastModifiedAt`, o que permite **restaurar backups juntando** os dados sem duplicar nem perder nada.

## Como compilar

Requisitos: Android Studio (JDK 17+), Android SDK 36 e NDK (para o PDFium).

```bat
gradlew.bat assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
gradlew.bat test
```

Para a versão assinada, copie `keystore.properties.example` para `keystore.properties`. Para o backup
no Google Drive, veja [`docs/CHAVES.md`](docs/CHAVES.md).

## Documentação

- [`docs/ESPECIFICACAO.md`](docs/ESPECIFICACAO.md): especificação completa das funções.
- [`docs/ROADMAP.md`](docs/ROADMAP.md): ordem de construção e o que já foi feito.
- [`docs/DESIGN.md`](docs/DESIGN.md): direção visual e tokens.
- [`docs/LOJA.md`](docs/LOJA.md): loja de modelos, capas e adesivos.

## Créditos

O Caderno Digital foi construído a partir do **[xnotes](https://github.com/shardulvs/xnotes-android)**,
de Shardul Vikram Singh (licença MIT, veja [`LICENSE-XNOTES`](LICENSE-XNOTES)). O xnotes forneceu o
motor de tinta, a importação de PDF e a base do editor. Sobre essa base foram desenvolvidos a tradução
completa para pt-BR, o novo visual, o modelo de dados com junção de backups e a maior parte das funções
listadas acima (camadas, ligações, lupa de escrita, IA no aparelho, solucionador, loja, backup em nuvem,
importadores e outras).

## Autor

Desenvolvido por **Italo Ferreira**.
