# Chaves das nuvens — o que o dono precisa criar

O código do backup no **Google Drive** já está pronto no app. Ele só passa a funcionar depois que
o app for registrado no Google Cloud. Não existe nenhum ID ou chave para colar no código: o Google
reconhece o app pelo **nome do pacote + impressão digital SHA-1 da chave de assinatura**.

Enquanto o registro não existir, ao tocar em "Vincular conta Google" o app mostra uma explicação
apontando para este arquivo (o erro do Google é `DEVELOPER_ERROR` / `UNREGISTERED_ON_API_CONSOLE`).

> Dropbox e OneDrive: adiados a pedido do dono.

---

## Google Drive (cliente OAuth Android)

O app pede **só** o escopo `https://www.googleapis.com/auth/drive.file` (enxerga apenas os arquivos
que ele mesmo criou). Os backups vão para `Meu Drive/Caderno Digital Backup`.

### 1. Pegar o SHA-1 das chaves

São duas chaves, e cada uma tem o seu SHA-1:

**Chave de depuração (debug)** — a que o Android Studio/`gradlew assembleDebug` usa. No Prompt de
Comando do Windows:

```
keytool -list -v -keystore %USERPROFILE%\.android\debug.keystore -alias androiddebugkey -storepass android
```

(Se o `keytool` não for encontrado, use o que vem com o Android Studio:
`"C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe"` com os mesmos parâmetros.)

**Chave de lançamento (release)** — a do arquivo `.jks` indicado em `keystore.properties`:

```
keytool -list -v -keystore CAMINHO\DO\ARQUIVO.jks -alias SEU_ALIAS
```

(ele pede a senha do keystore). Em cada saída, copie a linha `SHA1: AA:BB:CC:...`.

Atalho: na pasta do projeto, `gradlew.bat signingReport` mostra o SHA-1 de debug e de release de uma vez.

> Se um dia o app for publicado na Play Store com "Assinatura de apps do Google Play", registre
> também o SHA-1 da **chave de assinatura do app** que aparece no Play Console
> (Configuração → Integridade do app).

### 2. Criar o projeto e ativar a API

1. Abra <https://console.cloud.google.com/> e crie um projeto (ex.: "Caderno Digital").
2. Menu **APIs e serviços → Biblioteca** → procure **Google Drive API** → **Ativar**.

### 3. Tela de consentimento OAuth

1. **APIs e serviços → Tela de consentimento OAuth** (ou "Google Auth Platform → Branding").
2. Tipo de usuário: **Externo**. Preencha nome do app ("Caderno Digital"), e-mail de suporte e e-mail do desenvolvedor.
3. Em **Acesso a dados / Escopos**, adicione `.../auth/drive.file`.
4. Em **Público-alvo**, enquanto o app estiver "Em teste", adicione o seu e-mail (e de quem mais for usar)
   como **usuário de teste**. Só eles conseguem vincular a conta até o app ser publicado.

### 4. Criar os clientes OAuth do tipo Android

**APIs e serviços → Credenciais → Criar credenciais → ID do cliente OAuth → Tipo: Android.**
Crie **dois** clientes (um por pacote, cada um com o seu SHA-1):

| Nome sugerido          | Nome do pacote                  | SHA-1                       |
|------------------------|---------------------------------|-----------------------------|
| Caderno Digital debug  | `com.app.cadernodigital.debug`  | SHA-1 da chave **debug**    |
| Caderno Digital        | `com.app.cadernodigital`        | SHA-1 da chave **release**  |

(O build de depuração usa o sufixo `.debug` no pacote; por isso são dois.)

### 5. Onde colar

**Em lugar nenhum.** O cliente OAuth Android não tem ID no código: o Google casa pacote + SHA-1.
Não é preciso baixar `google-services.json` nem mudar nada no projeto. Pode levar alguns minutos
até o Google reconhecer o registro.

### 6. Testar

1. Instale o app (debug ou release, conforme o cliente criado).
2. Início → Perfil → Cópia de segurança → cartão **Google Drive** → **Vincular conta Google**.
3. Escolha a conta e permita o acesso. Depois toque em **Fazer agora** e confira a pasta
   `Caderno Digital Backup` no seu Drive.

### Problemas comuns

- **"O app não foi registrado no Google Cloud"**: pacote ou SHA-1 diferentes do cliente criado
  (confira se instalou o build debug com o cliente `.debug`, ou o release com o cliente sem sufixo).
- **"A Google Drive API não está ativada"**: faltou o passo 2.
- **"Permissão do Google não concedida"** logo após escolher a conta: o e-mail não está na lista de
  usuários de teste (passo 3.4).

### Segredos

Nada deste processo vai para o Git. As chaves `.jks` e `keystore.properties` continuam fora do
repositório (já estão no `.gitignore`).

# Chaves e endereços opcionais

Algumas funções precisam de chaves ou endereços que **não vão para o Git**. Elas ficam no arquivo
`chaves.properties`, na raiz do projeto (ao lado de `keystore.properties`), já listado no `.gitignore`.
Sem o arquivo, ou sem uma linha dele, o app compila e funciona normalmente; só a função que depende
daquela chave fica desligada.

Formato: uma linha `NOME=valor` por chave, por exemplo:

```properties
LOJA_CATALOGO_URL=https://exemplo.org/caderno/catalogo.json
```

Depois de mudar o arquivo, gere o APK de novo (`gradlew.bat assembleDebug`).

## Loja: catálogo online (`LOJA_CATALOGO_URL`)

- **Para quê:** mostra, na Loja (Perfil → Loja), a seção "Catálogo online" com pacotes de modelos,
  capas e adesivos para baixar. Os pacotes que vêm com o app funcionam sem isso.
- **Valor:** o endereço `https://` de um `catalogo.json` no formato descrito em `docs/LOJA.md`.
  Endereços que não começam com `https://` são ignorados.
- **Sem a chave:** a seção "Catálogo online" não aparece.
- **Custo/limite:** nenhum por parte do app; é só um arquivo estático na hospedagem que você escolher.
