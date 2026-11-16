# Notas+ — instruções para o Claude Code

## O que é este projeto
App Android de notas (escrita à mão com caneta, PDF, páginas, organização, voz e IA local),
pensado para tablet (Xiaomi Pad 7, HyperOS/Android 15+) e funcionando também em celular.
O dono do projeto fala **português (Brasil)**: responda, comente e escreva os textos do app em português.

- Especificação completa: `docs/ESPECIFICACAO.md` (fonte da verdade das funções)
- Ordem de construção: `docs/ROADMAP.md` (marque os itens concluídos com [x])
- Código de referência já testado (backup Google Drive/local com junção): `referencia/backup/`

## Regras de produto (não negociáveis)
1. Código, visual, ícones e modelos **próprios**. Não copiar código, layouts, imagens ou marcas do Samsung Notes,
   StarNote, Noteshelf, GoodNotes etc. Código aberto só com licença compatível (MIT/Apache/BSD) e com créditos em "Sobre".
2. **Offline primeiro**, sem conta obrigatória.
3. **IA somente no aparelho** (ML Kit, MediaPipe/LiteRT com Gemma, Whisper). Nada de APIs pagas ou com limite por padrão.
   Não usar clientes não oficiais de serviços (ex.: NotebookLM).
4. Visual limpo: barra enxuta, funções avançadas escondidas até serem usadas, configurações em seções
   (menu lateral no tablet). Nenhum texto em inglês na interface.
5. Nunca apagar dados do usuário sem confirmação. Importar/restaurar = **juntar** por padrão.
6. Toda entidade persistida tem `uuid` (String) e `lastModifiedAt` (Long, epoch ms).

## Stack técnica
- Kotlin, Jetpack Compose (Material 3), Coroutines/Flow, Room, DataStore, WorkManager, Hilt (ou DI manual simples).
- Tinta: renderização própria em Canvas/GL + `androidx.graphics:graphics-core` (front buffer / low latency)
  + `androidx.input:input-motionprediction`. Avaliar `androidx.ink` se estável.
- PDF: `android.graphics.pdf.PdfRenderer` para exibir; biblioteca permissiva (ex.: PdfBox-Android, Apache 2.0)
  para texto/links/senha/exportação vetorial; `PdfDocument` quando suficiente.
- IA: ML Kit (digital ink, text recognition, document scanner, translation, subject segmentation),
  MediaPipe LLM Inference / LiteRT-LM (Gemma), whisper.cpp (JNI) se o SpeechRecognizer não bastar.
- Voz: `TextToSpeech` e `SpeechRecognizer` do Android.
- Google Drive: Google Identity (AuthorizationClient) + Drive REST v3, escopo `drive.file`.
  ATENÇÃO: o app novo tem outro package name → criar **novo ID de cliente OAuth Android** no Google Cloud
  (pacote novo + SHA-1 da chave debug E da chave release).

## Convenções
- Package base: `com.app.cadernodigital`. Um módulo `app` no começo;
  separar `core-ink`, `core-pdf`, `core-data` quando crescer.
- Strings em `res/values/strings.xml` (pt-BR). Sem strings fixas no código de UI.
- Commits pequenos, em português, descrevendo o que mudou.
- Antes de dizer que algo está pronto: compilar (`gradlew assembleDebug`) e rodar os testes.

## Comandos (Windows, na pasta do projeto)
- Compilar debug: `gradlew.bat assembleDebug` → `app\build\outputs\apk\debug\app-debug.apk`
- Compilar release assinado: `gradlew.bat assembleRelease` (precisa de `keystore.properties`)
- Testes: `gradlew.bat test`
- Instalar no tablet via USB: `adb install -r app\build\outputs\apk\debug\app-debug.apk`

## Segredos (NUNCA no Git)
`keystore.properties`, arquivos `.jks`/`.p12`, chaves de API (Unsplash/Pixabay). Já estão no `.gitignore`.

## Decisões tomadas (16/11/2026)
- Nome do app: **Caderno Digital**.
- Caminho **B**: o código do xnotes (MIT) foi importado como base **própria** (sem ligação com o original,
  sem puxar atualizações). Crédito obrigatório em `LICENSE-XNOTES` e na tela Sobre.
- Pacote / applicationId: `com.app.cadernodigital`.
- Modelo de dados **híbrido**: notas continuam como arquivos `.xnote` (zip com `manifest.json`) numa pasta do usuário;
  cada arquivo ganha `uuid` + `lastModifiedAt` no manifest; o que não cabe no arquivo (cor/ícone de pasta, etiquetas,
  favoritos, lembretes, sessões de foco) vai para um banco Room, também com `uuid` + `lastModifiedAt`.
- Textos novos vão em `res/values/strings_caderno.xml` (pt-BR é o idioma padrão do app).
- Direção visual: `docs/DESIGN.md`. Tema segue o aparelho ou é escolhido manualmente; há modo leitura.
- Extensão de página: nas **quatro direções** (lados e cima/baixo); na exportação PDF o app **pergunta na hora**
  se inclui a área extra; a área extra tem a **mesma cor do fundo** da página.
