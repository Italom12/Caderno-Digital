# Preparar o PC (Windows) e gerar o APK

## 1. Instalar os programas (uma vez)
1. **Git para Windows** — https://git-scm.com/download/win (pode deixar todas as opções padrão).
2. **Android Studio** — https://developer.android.com/studio
   - Na primeira abertura, escolha a instalação **Standard**: ela baixa o Android SDK, as ferramentas de build
     e o Java (JDK) que o projeto usa.
   - Depois, em *More Actions → SDK Manager → SDK Tools*, confirme que estão marcados
     **Android SDK Platform-Tools** e **Android SDK Command-line Tools**.
3. **Claude Code** — abra o **PowerShell** e rode o instalador oficial
   (confira o comando atual em https://code.claude.com/docs):
   ```powershell
   irm https://claude.ai/install.ps1 | iex
   ```
   Feche e abra o terminal, rode `claude` e faça login com sua conta.

## 2. Variáveis de ambiente (para compilar pelo CMD)
No Windows: *Iniciar → "Editar as variáveis de ambiente do sistema" → Variáveis de Ambiente*:
- `ANDROID_HOME` = `C:\Users\SEU_USUARIO\AppData\Local\Android\Sdk`
- `JAVA_HOME` = `C:\Program Files\Android\Android Studio\jbr`
- No `Path`, adicionar: `%ANDROID_HOME%\platform-tools`
Abra um CMD novo e teste: `adb version` e `java -version`.

## 3. Colocar o projeto no PC
1. Extraia o zip `notas-plus.zip` numa pasta simples, por exemplo `C:\projetos\notas-plus`
   (evite pastas com espaços ou acentos e evite a área de trabalho sincronizada com OneDrive).
2. (Recomendado) Crie um **repositório privado** no GitHub e envie a pasta:
   ```cmd
   cd C:\projetos\notas-plus
   git init
   git add .
   git commit -m "Pacote inicial do projeto"
   git branch -M main
   git remote add origin https://github.com/SEU_USUARIO/notas-plus.git
   git push -u origin main
   ```

## 4. Começar com o Claude Code
```cmd
cd C:\projetos\notas-plus
claude
```
Cole o conteúdo de `PROMPT-INICIAL.md` como primeira mensagem.
O Claude Code lê o `CLAUDE.md` sozinho e já sabe o que é o projeto.

## 5. Chave de assinatura (para o APK final)
- O APK de teste (debug) é assinado automaticamente; não precisa fazer nada.
- Para o APK final (release), crie uma chave **nova** só para este app (o Claude Code pode gerar o comando)
  e guarde-a fora da pasta do projeto, com backup no seu Google Drive.
  O arquivo `keystore.properties` (copiado de `keystore.properties.example`) aponta para ela e **nunca vai para o Git**.
- A chave antiga `notes-assinatura.p12` é do Samsung Notes modificado; não use neste app.

## 6. Gerar e instalar o APK
```cmd
gradlew.bat assembleDebug
```
O APK fica em `app\build\outputs\apk\debug\app-debug.apk`. Para instalar no tablet:
- **Pelo cabo USB (mais rápido para testar):**
  1. No tablet: *Configurações → Sobre o tablet* → toque 7 vezes em **Versão do HyperOS** para liberar o modo desenvolvedor.
  2. *Configurações → Configurações adicionais → Opções do desenvolvedor* → ative **Depuração USB**
     (e **Instalar via USB**, se aparecer).
  3. Conecte no PC, aceite o aviso no tablet e rode:
     `adb install -r app\build\outputs\apk\debug\app-debug.apk`
- **Sem cabo:** copie o `.apk` para o tablet (Google Drive, cabo, Bluetooth) e abra pelo gerenciador de arquivos.

## 7. Google Drive no app novo
O cadastro que você fez no Google Cloud vale só para o Samsung Notes modificado (outro nome de pacote).
Quando chegar a etapa do backup, crie mais um **ID do cliente OAuth → Android** no mesmo projeto,
com o **novo nome de pacote** e o **SHA-1** da chave debug e da chave release
(o Claude Code mostra como obter: `gradlew.bat signingReport`).
